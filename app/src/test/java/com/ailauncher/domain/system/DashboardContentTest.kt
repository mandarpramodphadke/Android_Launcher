package com.ailauncher.domain.system

import com.ailauncher.domain.model.FileEntry
import com.ailauncher.domain.model.StorageCategory
import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test

class DashboardContentTest {

    private fun file(uri: String, size: Long, added: Long = 0, name: String = "$uri.bin") =
        FileEntry(uri, name, null, size, modifiedAtMillis = null, addedAtMillis = added, relativePath = null, isDownload = false)

    @Test
    fun sortsFilesIntoCategories() {
        assertThat(StorageCategories.of("image/jpeg", "IMG_1.jpg", 1)).isEqualTo(StorageCategory.IMAGES)
        assertThat(StorageCategories.of(null, "clip.mp4", 3)).isEqualTo(StorageCategory.VIDEOS)
        assertThat(StorageCategories.of("audio/mpeg", "song.mp3", 0)).isEqualTo(StorageCategory.AUDIO)
        assertThat(StorageCategories.of("application/pdf", "bill.pdf", 0)).isEqualTo(StorageCategory.DOCUMENTS)
        assertThat(StorageCategories.of("application/zip", "photos.zip", 0)).isEqualTo(StorageCategory.ARCHIVES)
        assertThat(StorageCategories.of(null, "backup.7z", null)).isEqualTo(StorageCategory.ARCHIVES)
        assertThat(StorageCategories.of("application/vnd.android.package-archive", "game.apk", 0)).isEqualTo(StorageCategory.APPS)
        assertThat(StorageCategories.of(null, "weird.dat", null)).isEqualTo(StorageCategory.OTHER)
    }

    @Test
    fun onlySameSizeFilesAreHashedAndOnlyEqualHashesAreCopies() {
        val big = 5_000_000L
        val files = listOf(
            file("a", big, added = 3), file("b", big, added = 1), file("c", big, added = 2),
            file("d", 7_000_000), file("tiny1", 10), file("tiny2", 10),
        )
        val candidates = DuplicateFinder.candidates(files)
        assertThat(candidates.map { group -> group.map { it.uri }.toSet() }).containsExactly(setOf("a", "b", "c"))
        // a and b are identical, c only shares their size.
        val groups = DuplicateFinder.groups(candidates.flatten(), mapOf("a" to "h1", "b" to "h1", "c" to "h2"))
        assertThat(groups).hasSize(1)
        // The oldest copy is listed first: it is the one to keep.
        assertThat(groups[0].files.map { it.uri }).containsExactly("b", "a").inOrder()
        assertThat(groups[0].wastedBytes).isEqualTo(big)
        assertThat(DuplicateFinder.groups(candidates.flatten(), emptyMap())).isEmpty()
    }

    @Test
    fun sensorValuesWithUnits() {
        val accelerometer = SensorUnits.describe(1, listOf(0f, 0f, 9.81f))
        assertThat(accelerometer).containsExactly("X" to "0.00 m/s²", "Y" to "0.00 m/s²", "Z" to "9.81 m/s²", "Total" to "9.81 m/s²").inOrder()
        assertThat(SensorUnits.describe(5, listOf(312.4f))).containsExactly("Light" to "312 lx")
        assertThat(SensorUnits.describe(6, listOf(1013.25f))).containsExactly("Air pressure" to "1013.3 hPa")
        assertThat(SensorUnits.describe(8, listOf(5f))).containsExactly("Distance" to "5.0 cm")
        assertThat(SensorUnits.describe(999, listOf(1f, 2f))).containsExactly("Value 1" to "1.000", "Value 2" to "2.000").inOrder()
        assertThat(SensorUnits.magnitude(listOf(3f, 4f, 0f))).isEqualTo(5f)
        assertThat(SensorUnits.magnitude(emptyList())).isNull()
        assertThat(SensorUnits.needsPermission(19)).isTrue()
        assertThat(SensorUnits.needsPermission(1)).isFalse()
    }

    private val sections = listOf(
        InfoSection(SectionKey.BATTERY, "Battery", listOf("Level" to "82%", "Health" to "Good")),
        InfoSection(SectionKey.SENSORS, "Sensors (2)", listOf("LSM6DSO | accel" to "Accelerometer", "LSM6DSO | accel" to "Accelerometer (wake-up)")),
    )

    @Test
    fun reportsInThreeFormats() {
        val text = DiagnosticReport.render(ReportFormat.TEXT, sections, "2026-11-30 10:15", "1.10.0")
        assertThat(text).startsWith("AI Launcher diagnostic report\nGenerated 2026-11-30 10:15 · AI Launcher 1.10.0")
        assertThat(text).contains("BATTERY\nLevel: 82%\nHealth: Good")

        val markdown = DiagnosticReport.render(ReportFormat.MARKDOWN, sections, "2026-11-30 10:15", "1.10.0")
        assertThat(markdown).contains("## Battery\n\n| Item | Value |\n|---|---|\n| Level | 82% |")
        // A pipe in a sensor's name would break the table.
        assertThat(markdown).contains("| LSM6DSO \\| accel | Accelerometer |")

        val json = Json.parseToJsonElement(DiagnosticReport.render(ReportFormat.JSON, sections, "2026-11-30 10:15", "1.10.0")).jsonObject
        assertThat(json["appVersion"]!!.jsonPrimitive.content).isEqualTo("1.10.0")
        val battery = json["sections"]!!.jsonArray[0].jsonObject
        assertThat(battery["id"]!!.jsonPrimitive.content).isEqualTo("battery")
        assertThat(battery["values"]!!.jsonObject["Level"]!!.jsonPrimitive.content).isEqualTo("82%")
        // Repeated labels are both kept.
        val sensors = json["sections"]!!.jsonArray[1].jsonObject["values"]!!.jsonObject
        assertThat(sensors.keys).containsExactly("LSM6DSO | accel", "LSM6DSO | accel (2)")
        assertThat(DiagnosticReport.fileName(ReportFormat.MARKDOWN, "2026-11-30")).isEqualTo("ai-launcher-diagnostics-2026-11-30.md")
    }
}
