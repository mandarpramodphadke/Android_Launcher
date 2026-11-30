package com.ailauncher.domain.system

import com.ailauncher.domain.files.FileTypes
import com.ailauncher.domain.model.DuplicateGroup
import com.ailauncher.domain.model.FileEntry
import com.ailauncher.domain.model.FileTypeFilter
import com.ailauncher.domain.model.StorageCategory
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.util.Locale
import kotlin.math.sqrt

/* SYSTEM_DASHBOARD (1.10): storage categories, duplicates, sensor units and diagnostic reports. */

object StorageCategories {
    /** MediaStore's MEDIA_TYPE values for images, audio and video. */
    private const val MEDIA_IMAGE = 1
    private const val MEDIA_AUDIO = 2
    private const val MEDIA_VIDEO = 3

    fun of(mimeType: String?, name: String, mediaType: Int?): StorageCategory {
        val mime = mimeType?.lowercase(Locale.ROOT)
        return when {
            mediaType == MEDIA_IMAGE || mime?.startsWith("image/") == true -> StorageCategory.IMAGES
            mediaType == MEDIA_VIDEO || mime?.startsWith("video/") == true -> StorageCategory.VIDEOS
            mediaType == MEDIA_AUDIO || mime?.startsWith("audio/") == true -> StorageCategory.AUDIO
            mime == "application/vnd.android.package-archive" || name.lowercase(Locale.ROOT).endsWith(".apk") -> StorageCategory.APPS
            FileTypes.matches(mimeType, name, FileTypeFilter.ARCHIVE) -> StorageCategory.ARCHIVES
            FileTypes.matches(mimeType, name, FileTypeFilter.DOCUMENT) -> StorageCategory.DOCUMENTS
            else -> StorageCategory.OTHER
        }
    }
}

object DuplicateFinder {
    /** Smaller files cost little space; hashing them is not worth the battery. */
    const val MIN_BYTES = 1_000_000L

    /** Files hashed in one scan are capped so a scan never runs for ages on a full phone. */
    const val MAX_FILE_BYTES = 2_000_000_000L

    /** Files sharing a size with at least one other (the only ones that can be copies), biggest first. */
    fun candidates(files: List<FileEntry>): List<List<FileEntry>> = files
        .filter { it.sizeBytes >= MIN_BYTES }
        .distinctBy { it.uri }
        .groupBy { it.sizeBytes }
        .values
        .filter { it.size >= 2 }
        .sortedByDescending { it.first().sizeBytes }

    /** Groups of identical content from [hashes] (uri → SHA-256), most wasted space first. */
    fun groups(files: List<FileEntry>, hashes: Map<String, String>): List<DuplicateGroup> = files
        .filter { hashes[it.uri] != null }
        .groupBy { it.sizeBytes to hashes.getValue(it.uri) }
        .values
        .filter { it.size >= 2 }
        // The oldest copy first: it is the one to keep.
        .map { copies -> DuplicateGroup(copies.first().sizeBytes, copies.sortedBy { it.addedAtMillis ?: it.modifiedAtMillis ?: Long.MAX_VALUE }) }
        .sortedByDescending { it.wastedBytes }
}

/** Names and units of a sensor's values, by Android's Sensor.TYPE_* number. */
object SensorUnits {
    private const val ACCELEROMETER = 1
    private const val MAGNETIC_FIELD = 2
    private const val GYROSCOPE = 4
    private const val LIGHT = 5
    private const val PRESSURE = 6
    private const val PROXIMITY = 8
    private const val GRAVITY = 9
    private const val LINEAR_ACCELERATION = 10
    private const val ROTATION_VECTOR = 11
    private const val RELATIVE_HUMIDITY = 12
    private const val AMBIENT_TEMPERATURE = 13
    private const val MAGNETIC_FIELD_UNCALIBRATED = 14
    private const val GAME_ROTATION_VECTOR = 15
    private const val GYROSCOPE_UNCALIBRATED = 16
    private const val STEP_DETECTOR = 18
    private const val STEP_COUNTER = 19
    private const val GEOMAGNETIC_ROTATION_VECTOR = 20
    private const val HEART_RATE = 21
    private const val ACCELEROMETER_UNCALIBRATED = 35

    /** Types Android only reports to apps holding a permission this app doesn't ask for. */
    fun needsPermission(typeId: Int): Boolean = typeId == STEP_DETECTOR || typeId == STEP_COUNTER || typeId == HEART_RATE

    /** The sensors most people look for first. */
    fun isCommon(typeId: Int): Boolean = typeId in setOf(ACCELEROMETER, MAGNETIC_FIELD, GYROSCOPE, LIGHT, PRESSURE, PROXIMITY, RELATIVE_HUMIDITY, AMBIENT_TEMPERATURE)

    /** Label/value rows for one reading. */
    fun describe(typeId: Int, values: List<Float>): List<Pair<String, String>> {
        fun v(i: Int) = values.getOrNull(i)
        fun xyz(unit: String, decimals: Int = 2) = listOf("X", "Y", "Z").mapIndexedNotNull { i, axis -> v(i)?.let { axis to fmt(it, decimals) + " " + unit } }
        return when (typeId) {
            ACCELEROMETER, LINEAR_ACCELERATION, GRAVITY, ACCELEROMETER_UNCALIBRATED -> xyz("m/s²") + magnitude(values, "m/s²")
            GYROSCOPE, GYROSCOPE_UNCALIBRATED -> xyz("rad/s") + magnitude(values, "rad/s")
            MAGNETIC_FIELD, MAGNETIC_FIELD_UNCALIBRATED -> xyz("µT", 1) + magnitude(values, "µT")
            LIGHT -> listOfNotNull(v(0)?.let { "Light" to fmt(it, 0) + " lx" })
            PRESSURE -> listOfNotNull(v(0)?.let { "Air pressure" to fmt(it, 1) + " hPa" })
            PROXIMITY -> listOfNotNull(v(0)?.let { "Distance" to fmt(it, 1) + " cm" })
            RELATIVE_HUMIDITY -> listOfNotNull(v(0)?.let { "Humidity" to fmt(it, 0) + " %" })
            AMBIENT_TEMPERATURE -> listOfNotNull(v(0)?.let { "Temperature" to fmt(it, 1) + " °C" })
            ROTATION_VECTOR, GAME_ROTATION_VECTOR, GEOMAGNETIC_ROTATION_VECTOR ->
                listOf("X", "Y", "Z").mapIndexedNotNull { i, axis -> v(i)?.let { axis to fmt(it, 3) } }
            else -> values.take(6).mapIndexed { i, value -> "Value ${i + 1}" to fmt(value, 3) }
        }
    }

    /** One number to graph: the length of a 3-axis vector, or the single value. */
    fun magnitude(values: List<Float>): Float? = when {
        values.size >= 3 -> sqrt(values[0] * values[0] + values[1] * values[1] + values[2] * values[2])
        values.isNotEmpty() -> values[0]
        else -> null
    }

    private fun magnitude(values: List<Float>, unit: String): List<Pair<String, String>> =
        if (values.size >= 3) listOfNotNull(magnitude(values)?.let { "Total" to fmt(it, 2) + " " + unit }) else emptyList()

    private fun fmt(value: Float, decimals: Int) = String.format(Locale.US, "%.${decimals}f", value)
}

enum class ReportFormat(val extension: String, val mimeType: String, val label: String) {
    TEXT("txt", "text/plain", "Plain text (.txt)"),
    MARKDOWN("md", "text/markdown", "Markdown (.md)"),
    JSON("json", "application/json", "JSON (.json)"),
}

/**
 * The diagnostic report: the System info sections, written on the phone and saved only where the
 * user chooses. It has no account, phone number, serial number or other identifier, and no
 * personal content (no apps, files, messages or locations).
 */
object DiagnosticReport {
    const val TITLE = "AI Launcher diagnostic report"

    fun fileName(format: ReportFormat, date: String): String = "ai-launcher-diagnostics-$date.${format.extension}"

    fun render(format: ReportFormat, sections: List<InfoSection>, generatedAt: String, appVersion: String): String = when (format) {
        ReportFormat.TEXT -> buildString {
            appendLine(TITLE)
            appendLine("Generated $generatedAt · AI Launcher $appVersion")
            sections.forEach { section ->
                appendLine()
                appendLine(section.title.uppercase(Locale.ROOT))
                section.rows.forEach { (label, value) -> appendLine("$label: $value") }
            }
        }
        ReportFormat.MARKDOWN -> buildString {
            appendLine("# $TITLE")
            appendLine()
            appendLine("Generated $generatedAt · AI Launcher $appVersion")
            sections.forEach { section ->
                appendLine()
                appendLine("## ${section.title}")
                appendLine()
                appendLine("| Item | Value |")
                appendLine("|---|---|")
                section.rows.forEach { (label, value) -> appendLine("| ${cell(label)} | ${cell(value)} |") }
            }
        }
        ReportFormat.JSON -> json(sections, generatedAt, appVersion).toString()
    }

    fun json(sections: List<InfoSection>, generatedAt: String, appVersion: String): JsonObject = buildJsonObject {
        put("report", TITLE)
        put("schemaVersion", 1)
        put("generatedAt", generatedAt)
        put("appVersion", appVersion)
        putJsonArray("sections") {
            sections.forEach { section ->
                add(
                    buildJsonObject {
                        put("id", section.key.name.lowercase(Locale.ROOT))
                        put("title", section.title)
                        putJsonObject("values") {
                            // Labels can repeat (two sensors with one name): later ones get a number.
                            val seen = HashMap<String, Int>()
                            section.rows.forEach { (label, value) ->
                                val n = seen.merge(label, 1, Int::plus) ?: 1
                                put(if (n == 1) label else "$label ($n)", value)
                            }
                        }
                    },
                )
            }
        }
    }

    /** A Markdown table cell: pipes and line breaks would break the table. */
    private fun cell(text: String) = text.replace("|", "\\|").replace("\n", " ")
}
