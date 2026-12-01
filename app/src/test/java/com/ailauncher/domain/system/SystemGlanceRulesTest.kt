package com.ailauncher.domain.system

import com.ailauncher.domain.model.BatteryStatus
import com.ailauncher.domain.model.CpuCoreStatus
import com.ailauncher.domain.model.LiveSystemStatus
import com.ailauncher.domain.model.MemoryStatus
import com.ailauncher.domain.model.StorageStatus
import com.ailauncher.domain.model.ThermalStatus
import com.ailauncher.domain.ui.StatusLevel
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SystemGlanceRulesTest {

    private val gb = 1_000_000_000L

    private fun glance(
        ram: Int = 50,
        storage: Int? = 50,
        battery: Int? = 80,
        charging: Boolean = false,
        temp: Float? = 32f,
        thermal: Int = 0,
        health: String? = "Good",
    ) = SystemGlance(
        cpuPercent = 20, ramUsedPercent = ram, ramFreeBytes = 2 * gb, lowMemory = false, batteryPercent = battery, charging = charging,
        batteryTempC = temp, batteryHealth = health, storageFreeBytes = storage?.let { (100 - it) * gb }, storageUsedPercent = storage,
        thermalLevel = thermal, thermalLabel = null, powerSaver = false,
    )

    @Test
    fun readsTheLiveStatus() {
        val live = LiveSystemStatus(
            battery = BatteryStatus(levelPercent = 64, state = "Discharging", plugged = null, health = "Good", temperatureC = 33f, voltageMv = 3900, technology = "Li-ion", currentMilliAmps = null, chargeCounterMah = null, cycleCount = null, chargeTimeRemainingMillis = null),
            memory = MemoryStatus(totalBytes = 8 * gb, availableBytes = 2 * gb, lowMemoryThresholdBytes = gb / 2, lowMemory = false, swapTotalBytes = null, swapFreeBytes = null, appHeapLimitBytes = 512_000_000),
            storage = listOf(StorageStatus("SD card", 64 * gb, 60 * gb, removable = true), StorageStatus("Internal", 128 * gb, 32 * gb, removable = false)),
            cpuCores = listOf(
                CpuCoreStatus(0, true, 1_000_000, 300_000, 2_000_000),
                CpuCoreStatus(1, true, 2_000_000, 300_000, 2_000_000),
                CpuCoreStatus(2, false, null, null, null),
            ),
            gpuBusyPercent = null,
            gpuClockMhz = null,
            thermal = ThermalStatus(status = "Moderate", headroom = null, powerSaver = true, level = 2),
            network = null,
            uptimeMillis = 1_000,
        )
        val g = SystemGlanceRules.from(live)
        assertThat(g.cpuPercent).isEqualTo(75)
        assertThat(g.ramUsedPercent).isEqualTo(75)
        assertThat(g.batteryPercent).isEqualTo(64)
        assertThat(g.charging).isFalse()
        // The phone's own storage, not the SD card.
        assertThat(g.storageFreeBytes).isEqualTo(32 * gb)
        assertThat(g.storageUsedPercent).isEqualTo(75)
        assertThat(g.thermalLevel).isEqualTo(2)
        assertThat(g.powerSaver).isTrue()
    }

    @Test
    fun missingReadingsStayMissing() {
        val live = LiveSystemStatus(
            battery = null,
            memory = MemoryStatus(8 * gb, 4 * gb, gb, false, null, null, 0),
            storage = emptyList(),
            cpuCores = listOf(CpuCoreStatus(0, true, null, null, null)),
            gpuBusyPercent = null, gpuClockMhz = null, thermal = null, network = null, uptimeMillis = 0,
        )
        val g = SystemGlanceRules.from(live)
        assertThat(g.cpuPercent).isNull()
        assertThat(g.batteryPercent).isNull()
        assertThat(g.storageUsedPercent).isNull()
        assertThat(SystemGlanceRules.storageLevel(g)).isEqualTo(StatusLevel.NEUTRAL)
        assertThat(SystemGlanceRules.batteryLevel(g)).isEqualTo(StatusLevel.NEUTRAL)
        assertThat(SystemGlanceRules.temperatureLevel(g)).isEqualTo(StatusLevel.NEUTRAL)
    }

    @Test
    fun thresholds() {
        assertThat(SystemGlanceRules.ramLevel(glance(ram = 70))).isEqualTo(StatusLevel.GOOD)
        assertThat(SystemGlanceRules.ramLevel(glance(ram = 86))).isEqualTo(StatusLevel.WARNING)
        assertThat(SystemGlanceRules.ramLevel(glance(ram = 95))).isEqualTo(StatusLevel.PROBLEM)
        assertThat(SystemGlanceRules.storageLevel(glance(storage = 84))).isEqualTo(StatusLevel.GOOD)
        assertThat(SystemGlanceRules.storageLevel(glance(storage = 90))).isEqualTo(StatusLevel.WARNING)
        assertThat(SystemGlanceRules.storageLevel(glance(storage = 97))).isEqualTo(StatusLevel.PROBLEM)
        assertThat(SystemGlanceRules.batteryLevel(glance(battery = 15))).isEqualTo(StatusLevel.WARNING)
        assertThat(SystemGlanceRules.batteryLevel(glance(battery = 8))).isEqualTo(StatusLevel.PROBLEM)
        assertThat(SystemGlanceRules.batteryLevel(glance(battery = 8, charging = true))).isEqualTo(StatusLevel.GOOD)
        assertThat(SystemGlanceRules.temperatureLevel(glance(temp = 41f))).isEqualTo(StatusLevel.WARNING)
        assertThat(SystemGlanceRules.temperatureLevel(glance(temp = 46f))).isEqualTo(StatusLevel.PROBLEM)
        assertThat(SystemGlanceRules.temperatureLevel(glance(temp = 30f, thermal = 3))).isEqualTo(StatusLevel.PROBLEM)
    }

    @Test
    fun findingsPutTheWorstFirst() {
        val g = glance(ram = 60, storage = 97, temp = 42f)
        val findings = SystemGlanceRules.findings(g)
        assertThat(findings.first().text).contains("Storage 97% full")
        assertThat(findings.first().level).isEqualTo(StatusLevel.PROBLEM)
        assertThat(findings.map { it.level.severity }).isInOrder()
        assertThat(SystemGlanceRules.overall(g)).isEqualTo(StatusLevel.PROBLEM)
        assertThat(findings.joinToString { it.text }).contains("Warm (42 °C)")
    }

    @Test
    fun aHealthyPhoneIsAllGood() {
        val g = glance()
        assertThat(SystemGlanceRules.overall(g)).isEqualTo(StatusLevel.GOOD)
        assertThat(SystemGlanceRules.findings(g).map { it.text }).containsAtLeast("Temperature normal (32 °C)", "Memory OK (50% used)", "Battery 80%")
    }

    @Test
    fun aBatteryThatIsNotGoodIsMentioned() {
        val finding = SystemGlanceRules.findings(glance(health = "Overheat")).first { it.text.startsWith("Battery") }
        assertThat(finding.level).isEqualTo(StatusLevel.WARNING)
        assertThat(finding.text).contains("health: Overheat")
    }
}
