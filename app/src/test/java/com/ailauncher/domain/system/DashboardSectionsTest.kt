package com.ailauncher.domain.system

import com.ailauncher.presentation.SystemFixture
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class DashboardSectionsTest {

    private fun rows(sections: List<InfoSection>, key: SectionKey): Map<String, String> =
        sections.first { it.key == key }.rows.toMap()

    @Test
    fun saysNotAvailableInsteadOfHidingOrShowingZero() {
        val private = SystemFixture.dashboardLive.copy(gpuBusyPercent = null, gpuClockMhz = null, thermalZones = emptyList(), loadAverage = null)
        val dashboard = SystemInfoSections.build(SystemFixture.dashboardDetails, private, dashboard = true)
        assertThat(rows(dashboard, SectionKey.GPU)["Load"]).isEqualTo(SystemInfoSections.NOT_AVAILABLE)
        assertThat(rows(dashboard, SectionKey.GPU)["Clock"]).isEqualTo(SystemInfoSections.NOT_AVAILABLE)
        assertThat(rows(dashboard, SectionKey.CPU)["Load average"]).isEqualTo(SystemInfoSections.NOT_AVAILABLE)
        assertThat(rows(dashboard, SectionKey.THERMAL)["Chip temperatures"]).isEqualTo(SystemInfoSections.NOT_AVAILABLE)
        // Without the dashboard (System info as in 1.5) unknown values are simply left out.
        val plain = SystemInfoSections.build(SystemFixture.dashboardDetails, private)
        assertThat(rows(plain, SectionKey.GPU)).doesNotContainKey("Load")
        assertThat(rows(plain, SectionKey.CPU)).doesNotContainKey("Load average")
    }

    @Test
    fun addsTheDashboardRows() {
        val sections = SystemInfoSections.build(SystemFixture.dashboardDetails, SystemFixture.dashboardLive, dashboard = true)
        val cpu = rows(sections, SectionKey.CPU)
        assertThat(cpu["1 × Cortex-X3"]).endsWith("· Prime")
        assertThat(cpu["4 × Cortex-A510"]).endsWith("· Efficiency")
        assertThat(rows(sections, SectionKey.MEMORY)["Memory pressure"]).isEqualTo("Normal")
        val display = rows(sections, SectionKey.DISPLAY)
        assertThat(display["Refresh rates"]).isEqualTo("60, 90, 120 Hz")
        assertThat(display["HDR"]).isEqualTo("HDR10, HLG, HDR10+")
        assertThat(display["Wide colour"]).isEqualTo("Display P3")
        assertThat(display["Brightness"]).isEqualTo("55% · automatic")
        val network = rows(sections, SectionKey.NETWORK)
        assertThat(network["Wi-Fi signal"]).isEqualTo("Good · -58 dBm")
        assertThat(network["Wi-Fi band"]).isEqualTo("5 GHz · 5500 MHz")
        assertThat(network["Wi-Fi standard"]).isEqualTo("Wi-Fi 6 (802.11ax)")
        assertThat(network["Network name"]).startsWith("Hidden")
        val thermal = rows(sections, SectionKey.THERMAL)
        assertThat(thermal["Processor"]).isEqualTo("41.3 °C (hottest of 2)")
        assertThat(thermal["Battery"]).isEqualTo("32.5 °C")
        assertThat(thermal["Slowing down to cool"]).isEqualTo("No")
    }

    @Test
    fun theDiagnosticReportIsThePageItself() {
        val sections = SystemInfoSections.build(SystemFixture.dashboardDetails, SystemFixture.dashboardLive, dashboard = true)
        val text = DiagnosticReport.render(ReportFormat.TEXT, sections, "2026-11-30 10:15", "1.10.0")
        sections.forEach { section -> section.rows.forEach { (label, value) -> assertThat(text).contains("$label: $value") } }
        // Nothing that identifies the phone or its owner.
        listOf("serial", "IMEI", "SSID", "BSSID", "MAC", "Android ID").forEach { assertThat(text).doesNotContain(it) }
        // No email address ("@" alone appears in GPU driver versions such as "V@0746.0").
        assertThat(text).doesNotContainMatch("[\\w.+-]+@[\\w-]+\\.[a-z]{2,}")
    }
}
