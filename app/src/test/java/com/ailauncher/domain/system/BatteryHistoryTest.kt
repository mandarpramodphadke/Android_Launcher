package com.ailauncher.domain.system

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class BatteryHistoryTest {

    private val hour = 3_600_000L

    private fun sample(atHours: Double, level: Int, charging: Boolean, temperature: Float = 30f, plugged: String? = if (charging) "AC charger" else null, thermal: Int = 0) =
        BatterySample((atHours * hour).toLong(), level, charging, plugged, temperature, 4000, null, thermal)

    @Test
    fun recordsChangesAndAtLeastEveryTenMinutes() {
        val first = sample(0.0, 50, charging = false)
        assertThat(BatteryHistory.shouldRecord(null, first)).isTrue()
        // A broadcast with nothing new a minute later is skipped.
        assertThat(BatteryHistory.shouldRecord(first, first.copy(takenAtMillis = 60_000, temperatureC = 30.5f))).isFalse()
        assertThat(BatteryHistory.shouldRecord(first, first.copy(takenAtMillis = 60_000, levelPercent = 49))).isTrue()
        assertThat(BatteryHistory.shouldRecord(first, first.copy(takenAtMillis = 60_000, charging = true, plugged = "USB"))).isTrue()
        assertThat(BatteryHistory.shouldRecord(first, first.copy(takenAtMillis = 60_000, thermalLevel = 2))).isTrue()
        assertThat(BatteryHistory.shouldRecord(first, first.copy(takenAtMillis = 60_000, temperatureC = 32.5f))).isTrue()
        assertThat(BatteryHistory.shouldRecord(first, first.copy(takenAtMillis = BatteryHistory.MAX_GAP_MILLIS))).isTrue()
    }

    @Test
    fun findsChargingSessionsNewestFirst() {
        val samples = listOf(
            sample(0.0, 20, charging = true, temperature = 33f),
            sample(0.5, 45, charging = true, temperature = 38f),
            sample(1.0, 70, charging = true, temperature = 36f),
            sample(1.2, 70, charging = false),
            sample(5.0, 55, charging = false),
            sample(6.0, 55, charging = true, plugged = "Wireless"),
            sample(6.5, 65, charging = true, plugged = "Wireless"),
        )
        val sessions = BatteryHistory.sessions(samples.shuffled())
        assertThat(sessions).hasSize(2)
        val latest = sessions[0]
        assertThat(latest.ongoing).isTrue()
        assertThat(latest.source).isEqualTo("Wireless")
        assertThat(latest.percentPerHour).isWithin(0.01f).of(20f)
        val earlier = sessions[1]
        assertThat(earlier.ongoing).isFalse()
        assertThat(earlier.startLevel).isEqualTo(20)
        assertThat(earlier.endLevel).isEqualTo(70)
        assertThat(earlier.maxTemperatureC).isEqualTo(38f)
        assertThat(earlier.percentPerHour).isWithin(0.01f).of(50f)
    }

    @Test
    fun aLongGapEndsASession() {
        // The phone was off overnight while plugged in: two sessions, not one ten hours long.
        val samples = listOf(sample(0.0, 30, true), sample(0.5, 50, true), sample(10.0, 90, true), sample(10.5, 100, true))
        assertThat(BatteryHistory.sessions(samples)).hasSize(2)
    }

    @Test
    fun dischargeRateNeedsEnoughData() {
        val unplugged = listOf(sample(0.0, 90, true), sample(1.0, 100, true), sample(1.1, 100, false), sample(3.1, 90, false))
        val rate = BatteryHistory.dischargeRate(unplugged)
        assertThat(rate?.percentPerHour).isWithin(0.01f).of(5f)
        assertThat(rate?.hoursLeft).isWithin(0.01f).of(18f)
        // Charging now, too short, or no drop: no estimate.
        assertThat(BatteryHistory.dischargeRate(unplugged + sample(3.2, 90, true))).isNull()
        assertThat(BatteryHistory.dischargeRate(listOf(sample(0.0, 80, false), sample(0.2, 75, false)))).isNull()
        assertThat(BatteryHistory.dischargeRate(listOf(sample(0.0, 80, false), sample(2.0, 79, false)))).isNull()
        assertThat(BatteryHistory.dischargeRate(emptyList())).isNull()
    }

    @Test
    fun hottestSample() {
        val samples = listOf(sample(0.0, 50, false, 30f), sample(1.0, 49, false, 41.5f), sample(2.0, 48, false, 35f))
        assertThat(BatteryHistory.hottest(samples)?.temperatureC).isEqualTo(41.5f)
        assertThat(BatteryHistory.hottest(emptyList())).isNull()
    }
}
