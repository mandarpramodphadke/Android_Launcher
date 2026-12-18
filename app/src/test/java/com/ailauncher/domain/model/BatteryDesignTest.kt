package com.ailauncher.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** BATTERY_STUDIO (1.27): thresholds, states, the charging pulse and the words used. */
class BatteryDesignTest {

    @Test
    fun statesFollowTheThresholds() {
        val design = BatteryDesign(low = 30, critical = 15)
        assertThat(BatteryRules.state(80, charging = false, design)).isEqualTo(BatteryState.NORMAL)
        assertThat(BatteryRules.state(31, charging = false, design)).isEqualTo(BatteryState.NORMAL)
        assertThat(BatteryRules.state(30, charging = false, design)).isEqualTo(BatteryState.LOW)
        assertThat(BatteryRules.state(15, charging = false, design)).isEqualTo(BatteryState.CRITICAL)
        assertThat(BatteryRules.state(0, charging = false, design)).isEqualTo(BatteryState.CRITICAL)
        // Charging wins over a low level; full once it reaches 100.
        assertThat(BatteryRules.state(5, charging = true, design)).isEqualTo(BatteryState.CHARGING)
        assertThat(BatteryRules.state(100, charging = true, design)).isEqualTo(BatteryState.FULL)
        assertThat(BatteryRules.state(100, charging = false, design)).isEqualTo(BatteryState.NORMAL)
        // The defaults are Android's usual 20 and 10.
        assertThat(BatteryRules.state(20, charging = false, BatteryDesign())).isEqualTo(BatteryState.LOW)
        assertThat(BatteryRules.state(10, charging = false, BatteryDesign())).isEqualTo(BatteryState.CRITICAL)
    }

    @Test
    fun theDesignStaysInRangeWithCriticalBelowLow() {
        val clean = BatteryDesign(low = 90, critical = 95, trackOpacity = 300, accent = 0x1000000).cleaned()
        assertThat(clean.low).isEqualTo(BatteryDesign.MAX_LOW)
        assertThat(clean.critical).isLessThan(clean.low)
        assertThat(clean.trackOpacity).isEqualTo(100)
        assertThat(clean.accent).isNull()
        val tiny = BatteryDesign(low = 0, critical = 0).cleaned()
        assertThat(tiny.low).isEqualTo(BatteryDesign.MIN_LOW)
        assertThat(tiny.critical).isEqualTo(BatteryDesign.MIN_CRITICAL)
        assertThat(BatteryDesign().cleaned()).isEqualTo(BatteryDesign())
        // A pair out of range still gives sensible states (low 50, critical 49).
        assertThat(BatteryRules.state(50, charging = false, BatteryDesign(low = 90, critical = 95))).isEqualTo(BatteryState.LOW)
        assertThat(BatteryRules.state(49, charging = false, BatteryDesign(low = 90, critical = 95))).isEqualTo(BatteryState.CRITICAL)
    }

    @Test
    fun thePulsePlaysOnlyWhileChargingAndWhenEffectsMayRun() {
        val on = BatteryDesign()
        assertThat(BatteryRules.pulses(BatteryState.CHARGING, on, continuous = true)).isTrue()
        assertThat(BatteryRules.pulses(BatteryState.FULL, on, continuous = true)).isFalse()
        assertThat(BatteryRules.pulses(BatteryState.NORMAL, on, continuous = true)).isFalse()
        assertThat(BatteryRules.pulses(BatteryState.CHARGING, on.copy(pulse = false), continuous = true)).isFalse()
        // Battery saver or Minimal motion: still.
        assertThat(BatteryRules.pulses(BatteryState.CHARGING, on, continuous = false)).isFalse()
    }

    @Test
    fun wordsSayOnlyWhatAndroidReports() {
        assertThat(BatteryRules.spoken(82, BatteryState.CHARGING)).isEqualTo("Battery 82 percent, charging")
        assertThat(BatteryRules.spoken(null, null)).isEqualTo("Battery level not reported")
        assertThat(BatteryRules.timeToFull(85 * 60_000L)).isEqualTo("1 h 25 min to full")
        assertThat(BatteryRules.timeToFull(40 * 60_000L)).isEqualTo("40 min to full")
        assertThat(BatteryRules.timeToFull(2 * 3_600_000L)).isEqualTo("2 h to full")
        assertThat(BatteryRules.timeToFull(30_000L)).isEqualTo("1 min to full")
        assertThat(BatteryRules.timeToFull(null)).isNull()
        assertThat(BatteryRules.timeToFull(-1)).isNull()
        assertThat(BatteryRules.fraction(140)).isEqualTo(1f)
        assertThat(BatteryRules.fraction(-3)).isEqualTo(0f)
    }

    @Test
    fun everyStyleIsNamedAndClassicIsTheDefault() {
        assertThat(BatteryDesign().style).isEqualTo(BatteryStyle.CLASSIC)
        assertThat(BatteryStyle.entries.map { it.label }.toSet()).hasSize(BatteryStyle.entries.size)
        assertThat(BatteryStyle.entries.map { it.name }).containsAtLeast("RING", "BAR", "PERCENT", "VERTICAL", "ICON", "DASHBOARD")
    }
}
