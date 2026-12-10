package com.ailauncher.domain.profile

import com.ailauncher.domain.util.bestEffort
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource
import java.io.StringReader
import java.io.StringWriter
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

/** The file formats a profile can be written in. Markdown is for reading only. */
enum class ProfileFormat(val label: String, val extension: String, val mimeType: String, val importable: Boolean) {
    JSON("JSON (recommended, complete)", "json", "application/json", true),
    XML("XML", "xml", "text/xml", true),
    MARKDOWN("Markdown (for reading only)", "md", "text/markdown", false),
}

/** Why a file can't be imported, in words for the user. */
class ProfileException(message: String) : Exception(message)

object ProfileCodec {
    /** Larger files aren't profiles (a full profile with long chat histories is a few MB). */
    const val MAX_BYTES = 20 * 1024 * 1024

    val json = Json {
        prettyPrint = true
        encodeDefaults = true
        explicitNulls = false
        ignoreUnknownKeys = true
    }

    // ------------------------------------------------------------------------------- detect

    enum class Detected { JSON_PROFILE, XML_PROFILE, ENCRYPTED_PROFILE, LEGACY_BACKUP, MARKDOWN, UNKNOWN }

    fun detect(text: String): Detected {
        val t = text.trimStart('\uFEFF', ' ', '\n', '\r', '\t')
        return when {
            t.startsWith("<") -> if (t.contains("<${XML_ROOT}")) Detected.XML_PROFILE else Detected.UNKNOWN
            t.startsWith("{") -> {
                val root = runCatching { Json.parseToJsonElement(t).jsonObject }.getOrNull() ?: return Detected.UNKNOWN
                val format = root["format"]?.jsonPrimitive?.contentOrNull
                when {
                    format == ProfileCrypto.FORMAT -> Detected.ENCRYPTED_PROFILE
                    format == LEGACY_BACKUP_FORMAT -> Detected.LEGACY_BACKUP
                    root["metadata"] is JsonObject -> Detected.JSON_PROFILE
                    else -> Detected.UNKNOWN
                }
            }
            t.startsWith("# ") && t.contains(MARKDOWN_MARK) -> Detected.MARKDOWN
            else -> Detected.UNKNOWN
        }
    }

    const val LEGACY_BACKUP_FORMAT = "ailauncher-backup"

    // --------------------------------------------------------------------------------- JSON

    fun toJson(file: ProfileFile): String = json.encodeToString(ProfileFile.serializer(), file)

    fun toJsonTree(file: ProfileFile): JsonObject = json.encodeToJsonElement(ProfileFile.serializer(), file).jsonObject

    /** Parses, migrates and checks the schema version; content checks are [ProfileValidator]'s. */
    fun fromJson(text: String): ProfileFile {
        if (text.length > MAX_BYTES) throw ProfileException("This file is too large to be an AI Launcher profile.")
        val tree = runCatching { Json.parseToJsonElement(text) }.getOrElse { throw ProfileException("This file isn't valid JSON (it may be damaged or cut short).") }
        return fromTree(tree)
    }

    fun fromTree(tree: JsonElement): ProfileFile {
        val root = tree as? JsonObject ?: throw ProfileException("This isn't an AI Launcher profile.")
        val metadata = root["metadata"] as? JsonObject ?: throw ProfileException("This isn't an AI Launcher profile (it has no metadata).")
        if (metadata["format"]?.jsonPrimitive?.contentOrNull != ProfileMetadata.FORMAT) throw ProfileException("This isn't an AI Launcher profile.")
        val version = metadata["schema_version"]?.jsonPrimitive?.intOrNull ?: throw ProfileException("The profile has no schema version.")
        if (version > ProfileMetadata.SCHEMA_VERSION) {
            throw ProfileException("This profile was made by a newer version of AI Launcher (schema $version). Update AI Launcher to import it.")
        }
        if (version < 1) throw ProfileException("Unsupported profile schema version $version.")
        val migrated = ProfileMigrations.migrate(root, version)
        return runCatching { json.decodeFromJsonElement(ProfileFile.serializer(), migrated) }
            .getOrElse { throw ProfileException("Part of this profile has the wrong shape: ${it.message?.lineSequence()?.firstOrNull()?.take(160)}") }
    }

    // ---------------------------------------------------------------------------------- XML

    const val XML_ROOT = "ailauncher-profile"
    private val XML_NAME = Regex("^[A-Za-z_][A-Za-z0-9_.-]*$")

    /**
     * The JSON tree as XML: an object's members are child elements named by their key (or
     * `<entry key="…">` when the key isn't a valid XML name), an array's items are `<item>`
     * elements, and every element says its JSON type, so XML → JSON gives back the same tree.
     */
    fun toXml(file: ProfileFile): String {
        val out = StringWriter()
        out.write("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        out.write("<!-- AI Launcher user profile, schema ${file.metadata.schemaVersion}. The JSON file is the canonical form; this XML holds the same data. -->\n")
        writeElement(out, XML_ROOT, toJsonTree(file), 0, root = true)
        return out.toString()
    }

    private fun writeElement(out: StringWriter, name: String, value: JsonElement, depth: Int, root: Boolean = false) {
        val indent = "  ".repeat(depth)
        val (tag, keyAttr) = if (XML_NAME.matches(name)) name to "" else "entry" to " key=\"${escape(name)}\""
        val type = typeOf(value)
        out.write("$indent<$tag$keyAttr type=\"$type\"${if (root) " schema_version=\"${ProfileMetadata.SCHEMA_VERSION}\"" else ""}")
        when (value) {
            is JsonObject -> if (value.isEmpty()) out.write("/>\n") else {
                out.write(">\n")
                value.forEach { (k, v) -> writeElement(out, k, v, depth + 1) }
                out.write("$indent</$tag>\n")
            }
            is JsonArray -> if (value.isEmpty()) out.write("/>\n") else {
                out.write(">\n")
                value.forEach { writeElement(out, "item", it, depth + 1) }
                out.write("$indent</$tag>\n")
            }
            JsonNull -> out.write("/>\n")
            is JsonPrimitive -> out.write(">${escape(value.content)}</$tag>\n")
        }
    }

    private fun typeOf(value: JsonElement): String = when (value) {
        is JsonObject -> "object"
        is JsonArray -> "array"
        JsonNull -> "null"
        is JsonPrimitive -> when {
            value.isString -> "string"
            value.booleanOrNull != null -> "boolean"
            else -> "number"
        }
    }

    private fun escape(text: String): String = buildString(text.length) {
        for (c in text) {
            when (c) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                // Control characters XML 1.0 can't carry (JSON can) are written as \uXXXX, and a
                // backslash as two, so the reader can turn both back exactly.
                '\\' -> append("\\\\")
                in '\u0000'..'\u0008', '\u000B', '\u000C', in '\u000E'..'\u001F' -> append("\\u").append(c.code.toString(16).padStart(4, '0'))
                else -> append(c)
            }
        }
    }

    /** Reads XML written by [toXml] without DTDs or external entities (no XXE). */
    fun fromXml(text: String): ProfileFile {
        if (text.length > MAX_BYTES) throw ProfileException("This file is too large to be an AI Launcher profile.")
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false
            isExpandEntityReferences = false
            isXIncludeAware = false
            bestEffort { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            bestEffort { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            bestEffort { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            bestEffort { setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true) }
        }
        if (Regex("<!DOCTYPE", RegexOption.IGNORE_CASE).containsMatchIn(text)) throw ProfileException("This XML file declares a document type, which profiles never do.")
        val document = runCatching { factory.newDocumentBuilder().parse(InputSource(StringReader(text))) }
            .getOrElse { throw ProfileException("This file isn't valid XML (it may be damaged or cut short).") }
        val root = document.documentElement
        if (root.tagName != XML_ROOT) throw ProfileException("This isn't an AI Launcher profile.")
        return fromTree(readElement(root))
    }

    private fun readElement(element: Element): JsonElement = when (element.getAttribute("type")) {
        "object" -> JsonObject(childElements(element).associate { child -> (if (child.hasAttribute("key")) unescapeControls(child.getAttribute("key")) else child.tagName) to readElement(child) })
        "array" -> JsonArray(childElements(element).map(::readElement))
        "null" -> JsonNull
        "boolean" -> JsonPrimitive(
            when (element.textContent.trim()) {
                "true" -> true
                "false" -> false
                else -> throw ProfileException("A yes/no value in the XML isn't true or false.")
            },
        )
        "number" -> element.textContent.trim().let { raw ->
            raw.toLongOrNull()?.let(::JsonPrimitive) ?: raw.toDoubleOrNull()?.let(::JsonPrimitive) ?: throw ProfileException("A number in the XML isn't a number.")
        }
        "string", "" -> JsonPrimitive(unescapeControls(element.textContent))
        else -> throw ProfileException("Unknown value type \"${element.getAttribute("type")}\" in the XML.")
    }

    private fun unescapeControls(text: String): String = Regex("""\\(\\|u[0-9a-fA-F]{4})""").replace(text) { m ->
        val code = m.groupValues[1]
        if (code == "\\") "\\" else code.substring(1).toInt(16).toChar().toString()
    }

    private fun childElements(element: Element): List<Element> {
        val children = element.childNodes
        return (0 until children.length).map { children.item(it) }.filter { it.nodeType == Node.ELEMENT_NODE }.map { it as Element }
    }

    // ----------------------------------------------------------------------------- Markdown

    const val MARKDOWN_MARK = "<!-- ailauncher-profile-markdown -->"

    /** A readable summary. It can't be imported: use the JSON or XML file to restore. */
    fun toMarkdown(file: ProfileFile): String = buildString {
        val m = file.metadata
        appendLine("# ${m.profileName}")
        appendLine()
        appendLine(MARKDOWN_MARK)
        appendLine("AI Launcher profile, exported ${m.exportedAt} by AI Launcher ${m.exportVersion} (schema ${m.schemaVersion}).")
        appendLine()
        appendLine("> This Markdown file is for reading. To restore, import the JSON (or XML) export: Markdown can't hold every value exactly.")
        val c = file.categories
        fun settingsTable(title: String, values: JsonObject?) {
            values ?: return
            appendLine()
            appendLine("## $title")
            appendLine()
            if (values.isEmpty()) {
                appendLine("_Nothing._")
                return
            }
            appendLine("| Setting | Value |")
            appendLine("|---|---|")
            values.forEach { (k, v) -> appendLine("| ${cell(k)} | ${cell(display(v))} |") }
        }
        c.launcher?.let { l ->
            settingsTable("Home screen and drawer", l.settings)
            appendLine()
            appendLine("${l.pages} page(s), ${l.homeItems.size} item(s) on the home screen, ${l.apps.count { it.hidden }} hidden app(s), ${l.apps.count { it.dockPosition != null }} in the dock.")
            if (l.folders.isNotEmpty()) {
                appendLine()
                appendLine("### Folders")
                appendLine()
                l.folders.forEach { f -> appendLine("- **${md(f.name)}**${f.description?.let { " — ${md(it)}" } ?: ""} (${f.packages.size} apps${f.smartRule?.let { ", smart: $it" } ?: ""})") }
            }
        }
        settingsTable("Appearance", c.appearance)
        settingsTable("Gestures", c.gestures)
        c.aiConfiguration?.let { a ->
            settingsTable("AI settings", a.settings)
            settingsTable("AI model", a.model)
        }
        c.aiMemories?.let { list ->
            appendLine()
            appendLine("## Memories (${list.size})")
            appendLine()
            list.forEach { appendLine("- ${md(it.text)} _(${it.category.lowercase()}, ${it.importance.lowercase()})_") }
        }
        c.assistantHistory?.let { list ->
            appendLine()
            appendLine("## Assistant chats (${list.size} messages)")
            appendLine()
            list.forEach { appendLine("- **${if (it.role == "user") "You" else "Assistant"}:** ${md(it.text.take(500))}") }
        }
        c.productivity?.let { p ->
            settingsTable("To-dos and planner settings", p.settings)
            appendLine()
            appendLine("## To-dos (${p.todos.size})")
            appendLine()
            p.todos.forEach { appendLine("- [${if (it.completed) "x" else " "}] ${md(it.title)} _(${md(it.list)}, ${it.priority})_") }
            appendLine()
            appendLine("## Planner (${p.planner.size})")
            appendLine()
            p.planner.forEach { appendLine("- ${it.date} ${it.start}, ${it.durationMinutes} min: ${md(it.title)}") }
            if (p.reminders.isNotEmpty()) {
                appendLine()
                appendLine("## Reminders (${p.reminders.size})")
                appendLine()
                p.reminders.forEach { appendLine("- ${md(it.title)} (${java.time.Instant.ofEpochMilli(it.at)})") }
            }
        }
        c.automation?.let { list ->
            appendLine()
            appendLine("## Smart Routines (${list.size})")
            appendLine()
            list.forEach { appendLine("- **${md(it.name)}**: ${md(it.trigger.toString())} → ${md(it.actions.toString())}") }
        }
        c.appOrganization?.let { o ->
            appendLine()
            appendLine("## App organisation")
            appendLine()
            appendLine("${o.categories.size} app categories, ${o.aliases.size} nicknames.")
            o.aliases.forEach { appendLine("- \"${md(it.alias)}\" → ${md(it.app)}") }
        }
        c.searchPreferences?.let { s ->
            settingsTable("Search", s.settings)
            s.history?.let { h ->
                appendLine()
                appendLine("Recent searches: " + h.joinToString(", ") { md(it) })
            }
        }
        settingsTable("Privacy preferences", c.privacyPreferences)
    }

    private fun display(v: JsonElement): String = when (v) {
        is JsonPrimitive -> v.contentOrNull ?: "—"
        else -> v.toString()
    }

    private fun cell(text: String) = text.replace("|", "\\|").replace("\n", " ")
    private fun md(text: String) = text.replace("\n", " ").replace("*", "\\*").replace("_", "\\_")
}

/**
 * Upgrades older profiles to the current schema. Schema 1 is the first, so there is nothing to do
 * yet; a future schema 2 adds `1 -> 2` here, and old files keep importing.
 */
object ProfileMigrations {
    fun migrate(root: JsonObject, fromVersion: Int): JsonObject {
        var current = root
        for (version in fromVersion until ProfileMetadata.SCHEMA_VERSION) current = step(version, current)
        return current
    }

    @Suppress("UNUSED_PARAMETER")
    private fun step(version: Int, tree: JsonObject): JsonObject = throw ProfileException("No migration from profile schema $version.")
}
