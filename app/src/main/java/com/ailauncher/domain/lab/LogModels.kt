package com.ailauncher.domain.lab

import com.ailauncher.domain.system.ReportFormat
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.util.Locale

/*
 * DEVELOPER_MODE (1.11, full version first): the Log Center. The app keeps its own technical log
 * (Android doesn't let ordinary apps read the system's Logcat): model loading, inference timings,
 * downloads, which tools ran, errors. It is bounded, stays on the phone, and never holds what the
 * user wrote or received: no chats, prompts, contacts, notification text, memories or file names.
 */

enum class LogLevel(val label: String) { DEBUG("Debug"), INFO("Info"), WARN("Warning"), ERROR("Error") }

enum class LogCategory(val label: String) {
    AI("AI inference"),
    MODEL("Model loading"),
    DOWNLOAD("Downloads"),
    TOOL("Tools"),
    ERROR("App errors"),
    NATIVE("Native (llama.cpp)"),
    DIAGNOSTIC("Diagnostics"),
}

data class LogEntry(val id: Long, val atMillis: Long, val level: LogLevel, val category: LogCategory, val message: String)

/** Records a technical event. Never blocks; a no-op while logging is off. */
interface AppLog {
    fun log(level: LogLevel, category: LogCategory, message: String)

    fun info(category: LogCategory, message: String) = log(LogLevel.INFO, category, message)
    fun warn(category: LogCategory, message: String) = log(LogLevel.WARN, category, message)

    /** The error's type and a cleaned-up message (see [LogText.describe]). */
    fun error(category: LogCategory, message: String, error: Throwable? = null) =
        log(LogLevel.ERROR, category, if (error == null) message else "$message: ${LogText.describe(error)}")

    companion object {
        val NONE: AppLog = object : AppLog {
            override fun log(level: LogLevel, category: LogCategory, message: String) = Unit
        }
    }
}

interface LogRepository {
    /** The newest entries first, at most [LogRules.MAX_ROWS]. */
    val entries: Flow<List<LogEntry>>
    suspend fun clear()
}

/** Keeps personal details out of the log, whatever a caller or an exception message contains. */
object LogText {
    const val MAX_CHARS = 400

    private val URL = Regex("""\b(?:https?|webcal|content|file|ftp)://\S+""", RegexOption.IGNORE_CASE)
    private val EMAIL = Regex("""[\w.+-]+@[\w-]+(?:\.[\w-]+)+""")
    private val PATH = Regex("""/(?:storage|sdcard|mnt|data/user|data/media)/\S*""")

    /** Seven or more digits, with spaces, dashes or brackets between them: phone, card and account numbers, long codes. */
    private val LONG_NUMBER = Regex("""(?<![\w.])\+?\d(?:[\s()-]*\d){6,}(?![\w.])""")
    private val WHITESPACE = Regex("""\s+""")

    fun safe(message: String): String = message
        .replace(URL, "<link>")
        .replace(EMAIL, "<email>")
        .replace(PATH, "<file>")
        .replace(LONG_NUMBER, "<number>")
        .replace(WHITESPACE, " ")
        .trim()
        .let { if (it.length > MAX_CHARS) it.take(MAX_CHARS - 1) + "…" else it }

    /** "IOException: timeout" — the type, and the message cleaned by [safe] and kept short. */
    fun describe(error: Throwable): String {
        val type = error::class.simpleName ?: "Error"
        val message = error.message?.let(::safe)?.take(200)
        return if (message.isNullOrBlank()) type else "$type: $message"
    }
}

object LogRules {
    /** The store keeps the newest this many entries, and nothing older than [MAX_AGE_MILLIS]. */
    const val MAX_ROWS = 3_000
    const val MAX_AGE_MILLIS = 14L * 24 * 3_600_000
}

/** What the Log Center shows: text search, chosen categories, and a minimum level. */
data class LogFilter(
    val query: String = "",
    val categories: Set<LogCategory> = emptySet(),
    val minLevel: LogLevel = LogLevel.DEBUG,
) {
    fun apply(entries: List<LogEntry>): List<LogEntry> {
        val q = query.trim()
        return entries.filter { entry ->
            entry.level >= minLevel &&
                (categories.isEmpty() || entry.category in categories) &&
                (q.isEmpty() || entry.message.contains(q, ignoreCase = true) || entry.category.label.contains(q, ignoreCase = true))
        }
    }
}

object LogExport {
    fun fileName(format: ReportFormat, date: String): String = "ai-launcher-logs-$date.${format.extension}"

    /** Oldest first, as logs are read. [time] formats a timestamp. */
    fun render(format: ReportFormat, entries: List<LogEntry>, generatedAt: String, appVersion: String, time: (Long) -> String): String {
        val ordered = entries.sortedBy { it.atMillis }
        return when (format) {
            ReportFormat.TEXT -> buildString {
                appendLine("AI Launcher technical log · ${ordered.size} entries · exported $generatedAt · AI Launcher $appVersion")
                ordered.forEach { appendLine("${time(it.atMillis)}  ${it.level.name.padEnd(5)}  ${it.category.name.padEnd(10)}  ${it.message}") }
            }
            ReportFormat.MARKDOWN -> buildString {
                appendLine("# AI Launcher technical log")
                appendLine()
                appendLine("${ordered.size} entries · exported $generatedAt · AI Launcher $appVersion")
                appendLine()
                appendLine("| Time | Level | Category | Message |")
                appendLine("|---|---|---|---|")
                ordered.forEach { appendLine("| ${time(it.atMillis)} | ${it.level.label} | ${it.category.label} | ${it.message.replace("|", "\\|")} |") }
            }
            ReportFormat.JSON -> buildJsonObject {
                put("log", "AI Launcher technical log")
                put("schemaVersion", 1)
                put("exportedAt", generatedAt)
                put("appVersion", appVersion)
                putJsonArray("entries") {
                    ordered.forEach { e ->
                        add(
                            buildJsonObject {
                                put("time", time(e.atMillis))
                                put("epochMillis", e.atMillis)
                                put("level", e.level.name.lowercase(Locale.ROOT))
                                put("category", e.category.name.lowercase(Locale.ROOT))
                                put("message", e.message)
                            },
                        )
                    }
                }
            }.toString()
        }
    }
}
