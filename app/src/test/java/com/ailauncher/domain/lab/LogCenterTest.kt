package com.ailauncher.domain.lab

import com.ailauncher.domain.system.ReportFormat
import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import java.io.IOException

class LogCenterTest {

    @Test
    fun personalDetailsNeverReachTheLog() {
        val raw = "Failed for jane.doe+test@example.co.uk at https://cal.example.com/feed.ics?token=abc " +
            "with content://media/external/images/1234 and /storage/emulated/0/DCIM/IMG_20261130.jpg, " +
            "call +91 98765 43210 or (555) 123-4567, card 4111 1111 1111 1111"
        val safe = LogText.safe(raw)
        listOf("jane", "example", "token", "IMG_2026", "DCIM", "98765", "123-4567", "4111").forEach { assertThat(safe).doesNotContain(it) }
        assertThat(safe).contains("<email>")
        assertThat(safe).contains("<link>")
        assertThat(safe).contains("<file>")
        assertThat(safe).contains("<number>")
    }

    @Test
    fun technicalDetailsSurvive() {
        val message = "Loaded Qwen3 1.7B (1056 MB) in 2345 ms · GPU · 4 threads · context 4096 · API 34 · v1.11.0 · 18.4 tok/s"
        assertThat(LogText.safe(message)).isEqualTo(message)
    }

    @Test
    fun messagesAreOneLineAndBounded() {
        assertThat(LogText.safe("line one\n\n  line two\t")).isEqualTo("line one line two")
        val long = LogText.safe("x".repeat(5_000))
        assertThat(long.length).isEqualTo(LogText.MAX_CHARS)
        assertThat(long).endsWith("…")
    }

    @Test
    fun errorsShowTheirTypeAndACleanMessage() {
        assertThat(LogText.describe(IOException("timeout reading https://huggingface.co/model.gguf"))).isEqualTo("IOException: timeout reading <link>")
        assertThat(LogText.describe(IllegalStateException())).isEqualTo("IllegalStateException")
    }

    private val entries = listOf(
        LogEntry(1, 1_000, LogLevel.INFO, LogCategory.MODEL, "Loaded Qwen3 1.7B in 2345 ms"),
        LogEntry(2, 2_000, LogLevel.INFO, LogCategory.AI, "Reply: 120 tokens at 18.4 tok/s"),
        LogEntry(3, 3_000, LogLevel.WARN, LogCategory.TOOL, "set_alarm: not done (12 ms)"),
        LogEntry(4, 4_000, LogLevel.ERROR, LogCategory.DOWNLOAD, "Qwen3 4B: download interrupted | IOException"),
    )

    @Test
    fun filtersBySearchCategoryAndLevel() {
        assertThat(LogFilter().apply(entries)).hasSize(4)
        assertThat(LogFilter(query = "tok/s").apply(entries).map { it.id }).containsExactly(2L)
        // The category's name is searchable too.
        assertThat(LogFilter(query = "downloads").apply(entries).map { it.id }).containsExactly(4L)
        assertThat(LogFilter(categories = setOf(LogCategory.MODEL, LogCategory.AI)).apply(entries).map { it.id }).containsExactly(1L, 2L)
        assertThat(LogFilter(minLevel = LogLevel.WARN).apply(entries).map { it.id }).containsExactly(3L, 4L)
        assertThat(LogFilter(minLevel = LogLevel.ERROR, query = "alarm").apply(entries)).isEmpty()
    }

    @Test
    fun exportsOldestFirstInThreeFormats() {
        val time: (Long) -> String = { "t$it" }
        val text = LogExport.render(ReportFormat.TEXT, entries.reversed(), "2026-11-30 10:00", "1.11.0", time)
        val lines = text.lines().filter { it.isNotBlank() }
        assertThat(lines.first()).startsWith("AI Launcher technical log · 4 entries")
        assertThat(lines[1]).startsWith("t1000  INFO ")
        assertThat(lines.last()).contains("ERROR")

        val markdown = LogExport.render(ReportFormat.MARKDOWN, entries, "2026-11-30 10:00", "1.11.0", time)
        assertThat(markdown).contains("| t4000 | Error | Downloads | Qwen3 4B: download interrupted \\| IOException |")

        val json = Json.parseToJsonElement(LogExport.render(ReportFormat.JSON, entries, "2026-11-30 10:00", "1.11.0", time)).jsonObject
        val first = json["entries"]!!.jsonArray[0].jsonObject
        assertThat(first["level"]!!.jsonPrimitive.content).isEqualTo("info")
        assertThat(first["category"]!!.jsonPrimitive.content).isEqualTo("model")
        assertThat(json["entries"]!!.jsonArray).hasSize(4)
        assertThat(LogExport.fileName(ReportFormat.JSON, "2026-11-30")).isEqualTo("ai-launcher-logs-2026-11-30.json")
    }
}
