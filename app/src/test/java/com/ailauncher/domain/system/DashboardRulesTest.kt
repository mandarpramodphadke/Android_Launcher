package com.ailauncher.domain.system

import com.ailauncher.domain.model.CpuCluster
import com.ailauncher.domain.model.MemoryStatus
import com.ailauncher.domain.model.ThermalZoneReading
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class DashboardRulesTest {

    private val gib = 1024L * 1024 * 1024

    @Test
    fun namesCoreGroupsBySpeed() {
        val tensor = listOf(CpuCluster("Cortex-X3", 1, 2_910_000), CpuCluster("Cortex-A715", 4, 2_370_000), CpuCluster("Cortex-A510", 4, 1_700_000))
        assertThat(CpuRoles.labels(tensor)).containsExactly("Prime", "Performance", "Efficiency").inOrder()
        val twoGroups = listOf(CpuCluster("Cortex-A76", 4, 2_400_000), CpuCluster("Cortex-A55", 4, 1_800_000))
        assertThat(CpuRoles.labels(twoGroups)).containsExactly("Performance", "Efficiency").inOrder()
        // One group, or speeds the phone doesn't report: no labels rather than guesses.
        assertThat(CpuRoles.labels(listOf(CpuCluster("Cortex-A53", 8, 2_000_000)))).containsExactly(null)
        assertThat(CpuRoles.labels(listOf(CpuCluster(null, 4, null), CpuCluster(null, 4, 1_800_000)))).containsExactly(null, null)
    }

    @Test
    fun readsTheLoadAverageOrNothing() {
        val load = LoadAverageParser.parse("1.23 0.98 0.75 2/1234 5678\n")
        assertThat(load?.one).isEqualTo(1.23f)
        assertThat(load?.fifteen).isEqualTo(0.75f)
        assertThat(LoadAverageParser.parse(null)).isNull()
        assertThat(LoadAverageParser.parse("")).isNull()
        assertThat(LoadAverageParser.parse("permission denied")).isNull()
    }

    @Test
    fun memoryPressureFollowsWhatAndroidKeepsFree() {
        fun memory(available: Long, low: Boolean = false) = MemoryStatus(8 * gib, available, 512L * 1024 * 1024, low, null, null, 512L * 1024 * 1024)
        assertThat(MemoryPressure.of(memory(3 * gib))).isEqualTo(MemoryPressure.NORMAL)
        assertThat(MemoryPressure.of(memory(gib + gib / 2))).isEqualTo(MemoryPressure.MODERATE)
        assertThat(MemoryPressure.of(memory(800L * 1024 * 1024))).isEqualTo(MemoryPressure.HIGH)
        assertThat(MemoryPressure.of(memory(400L * 1024 * 1024))).isEqualTo(MemoryPressure.CRITICAL)
        assertThat(MemoryPressure.of(memory(3 * gib, low = true))).isEqualTo(MemoryPressure.CRITICAL)
        assertThat(MemoryPressure.NORMAL.advice).isNull()
        assertThat(MemoryPressure.HIGH.advice).contains("smaller AI model")
    }

    @Test
    fun describesWifiWithoutItsName() {
        assertThat(WifiNames.band(2437)).isEqualTo("2.4 GHz")
        assertThat(WifiNames.band(5180)).isEqualTo("5 GHz")
        assertThat(WifiNames.band(6115)).isEqualTo("6 GHz")
        assertThat(WifiNames.band(null)).isNull()
        assertThat(WifiNames.standard(6, 5180)).isEqualTo("Wi-Fi 6 (802.11ax)")
        assertThat(WifiNames.standard(6, 6115)).isEqualTo("Wi-Fi 6E (802.11ax)")
        assertThat(WifiNames.standard(8, 5180)).isEqualTo("Wi-Fi 7 (802.11be)")
        assertThat(WifiNames.standard(0, 5180)).isNull()
        assertThat(WifiNames.signalLevel(-50)).isEqualTo(4)
        assertThat(WifiNames.signalLevel(-70)).isEqualTo(2)
        assertThat(WifiNames.signalLevel(-95)).isEqualTo(0)
        // -127 is Android's "no reading", not a very weak signal.
        assertThat(WifiNames.signalLevel(-127)).isNull()
        assertThat(WifiNames.signalLabel(3)).isEqualTo("Good")
    }

    @Test
    fun namesDisplayFormats() {
        assertThat(listOf(2, 3, 4, 1).mapNotNull(DisplayNames::hdrType)).containsExactly("HDR10", "HLG", "HDR10+", "Dolby Vision").inOrder()
        assertThat(DisplayNames.hdrType(9)).isNull()
        assertThat(DisplayNames.refreshRates(listOf(120f, 60.000004f, 90f, 59.94f))).isEqualTo("60, 90, 120 Hz")
        assertThat(DisplayNames.refreshRates(emptyList())).isNull()
    }

    @Test
    fun thermalZonesKeepOnlyPlausibleReadings() {
        assertThat(ThermalZones.reading("cpu-0-0-usr", 45200)?.celsius).isEqualTo(45.2f)
        assertThat(ThermalZones.reading("battery", 31)?.celsius).isEqualTo(31f)
        // Disconnected sensors report nonsense; they are left out rather than shown.
        assertThat(ThermalZones.reading("pa-therm0", -273_000)).isNull()
        assertThat(ThermalZones.reading("xo-therm", 999_999)).isNull()
        assertThat(ThermalZones.reading("  ", 40_000)).isNull()
        assertThat(ThermalZones.reading("gpu", null)).isNull()
        val groups = ThermalZones.summarize(
            listOf(
                ThermalZoneReading("gpu0-usr", 41f),
                ThermalZoneReading("cpu-1-0", 47.5f),
                ThermalZoneReading("cpu-0-0", 44f),
                ThermalZoneReading("skin-therm", 33f),
                ThermalZoneReading("battery", 30f),
                ThermalZoneReading("pa-therm0", 35f),
            ),
        )
        assertThat(groups.map { it.name }).containsExactly("Processor", "Graphics", "Battery", "Case (skin)", "Modem").inOrder()
        assertThat(groups.first().celsius).isEqualTo(47.5f)
        assertThat(groups.first().sensors).isEqualTo(2)
    }

    @Test
    fun overheatingAdviceOnlyWhenHot() {
        assertThat(ThermalAdvice.isHot(level = 1, batteryC = 38f)).isFalse()
        assertThat(ThermalAdvice.isHot(level = 3, batteryC = 38f)).isTrue()
        assertThat(ThermalAdvice.isHot(level = 0, batteryC = 46f)).isTrue()
        assertThat(ThermalAdvice.recommendations(level = 0, batteryC = 35f, charging = true)).isEmpty()
        val hot = ThermalAdvice.recommendations(level = 3, batteryC = 47f, charging = true)
        assertThat(hot.joinToString(" ")).contains("Unplug the charger")
        assertThat(ThermalAdvice.recommendations(level = 3, batteryC = 47f, charging = false).joinToString(" ")).doesNotContain("Unplug")
        assertThat(ThermalAdvice.throttling(0)).isEqualTo("No")
        assertThat(ThermalAdvice.throttling(2)).startsWith("Likely")
        assertThat(ThermalAdvice.throttling(null)).isNull()
    }
}
