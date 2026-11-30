package com.ailauncher.domain.memory

import com.ailauncher.domain.model.Memory
import com.ailauncher.domain.model.MemoryCategory
import com.ailauncher.domain.model.MemoryImportance
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/** AI_CORE: memories as a JSON file the user saves or opens (not encrypted: the user chooses where it goes). */
object MemoryExport {
    const val FORMAT = "ai-launcher-memories"

    fun encode(memories: List<Memory>, exportedAt: String): String = buildJsonObject {
        put("format", FORMAT)
        put("schemaVersion", 1)
        put("exportedAt", exportedAt)
        putJsonArray("memories") {
            memories.forEach { m ->
                add(
                    buildJsonObject {
                        put("text", m.text)
                        put("category", m.category.name.lowercase())
                        put("importance", m.importance.name.lowercase())
                        put("createdAt", m.createdAt)
                        m.expiresAt?.let { put("expiresAt", it) }
                    },
                )
            }
        }
    }.toString()

    /** The memories in [json], or null when it isn't a memories file. Unknown fields are ignored. */
    fun decode(json: String): List<Memory>? {
        val root = runCatching { Json.parseToJsonElement(json).jsonObject }.getOrNull() ?: return null
        if (root["format"]?.jsonPrimitive?.contentOrNull != FORMAT) return null
        val items = runCatching { root["memories"]?.jsonArray }.getOrNull() ?: return null
        val now = System.currentTimeMillis()
        return items.mapNotNull { element ->
            val o = element as? JsonObject ?: return@mapNotNull null
            val text = o["text"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val created = o["createdAt"]?.jsonPrimitive?.longOrNull ?: now
            Memory(
                id = 0,
                text = text,
                createdAt = created,
                category = MemoryCategory.entries.firstOrNull { it.name.equals(o["category"]?.jsonPrimitive?.contentOrNull, ignoreCase = true) } ?: MemoryCategory.NOTE,
                importance = MemoryImportance.entries.firstOrNull { it.name.equals(o["importance"]?.jsonPrimitive?.contentOrNull, ignoreCase = true) } ?: MemoryImportance.NORMAL,
                expiresAt = o["expiresAt"]?.jsonPrimitive?.longOrNull,
                updatedAt = created,
            )
        }
    }
}
