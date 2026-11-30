package com.ailauncher.domain.system

import kotlin.math.abs

/**
 * SYSTEM_DASHBOARD: one moment of the opt-in battery history, recorded on the phone when the level,
 * the charger or the thermal state changes (and at least every [BatteryHistory.MAX_GAP_MILLIS]).
 */
data class BatterySample(
    val takenAtMillis: Long,
    val levelPercent: Int?,
    val charging: Boolean,
    /** "USB", "AC charger", "Wireless", "Dock" or null. */
    val plugged: String?,
    val temperatureC: Float?,
    val voltageMv: Int?,
    val currentMilliAmps: Int?,
    /** PowerManager's thermal level, 0..6. */
    val thermalLevel: Int?,
)

/** A stretch of charging: from plugging in (or the first sample) to unplugging (or now). */
data class ChargingSession(
    val startMillis: Long,
    val endMillis: Long,
    val startLevel: Int?,
    val endLevel: Int?,
    val source: String?,
    val maxTemperatureC: Float?,
    val ongoing: Boolean,
) {
    val durationMillis: Long get() = (endMillis - startMillis).coerceAtLeast(0)

    /** Percent gained per hour, when the session is long enough to say. */
    val percentPerHour: Float?
        get() {
            val gained = (endLevel ?: return null) - (startLevel ?: return null)
            val hours = durationMillis / 3_600_000f
            return if (hours >= 0.1f && gained > 0) gained / hours else null
        }
}

/** How fast the battery runs down on the latest stretch off the charger. */
data class DischargeRate(val percentPerHour: Float, val sinceMillis: Long, val hoursLeft: Float?)

object BatteryHistory {
    const val RETENTION_MILLIS = 7L * 24 * 3_600_000
    const val MAX_GAP_MILLIS = 10L * 60_000

    /** A gap this long (the phone was off, or the app was stopped) ends a session. */
    private const val SESSION_BREAK_MILLIS = 2L * 3_600_000

    /** Whether [next] is worth storing after [last]: something changed, or it has been a while. */
    fun shouldRecord(last: BatterySample?, next: BatterySample): Boolean {
        last ?: return true
        if (next.takenAtMillis - last.takenAtMillis >= MAX_GAP_MILLIS) return true
        if (next.levelPercent != last.levelPercent) return true
        if (next.charging != last.charging || next.plugged != last.plugged) return true
        if (next.thermalLevel != last.thermalLevel) return true
        val t1 = last.temperatureC
        val t2 = next.temperatureC
        return t1 != null && t2 != null && abs(t2 - t1) >= 2f
    }

    /** Charging sessions, newest first. */
    fun sessions(samples: List<BatterySample>): List<ChargingSession> {
        val sorted = samples.sortedBy { it.takenAtMillis }
        val sessions = ArrayList<ChargingSession>()
        var run = ArrayList<BatterySample>()
        fun close(ongoing: Boolean) {
            if (run.isEmpty()) return
            sessions += ChargingSession(
                startMillis = run.first().takenAtMillis,
                endMillis = run.last().takenAtMillis,
                startLevel = run.first().levelPercent,
                endLevel = run.last().levelPercent,
                source = run.mapNotNull { it.plugged }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key,
                maxTemperatureC = run.mapNotNull { it.temperatureC }.maxOrNull(),
                ongoing = ongoing,
            )
            run = ArrayList()
        }
        sorted.forEachIndexed { index, sample ->
            val previous = sorted.getOrNull(index - 1)
            if (run.isNotEmpty() && previous != null && sample.takenAtMillis - previous.takenAtMillis > SESSION_BREAK_MILLIS) close(ongoing = false)
            if (sample.charging) run += sample else close(ongoing = false)
        }
        close(ongoing = sorted.lastOrNull()?.charging == true)
        return sessions.reversed()
    }

    /**
     * The discharge rate since the phone was last unplugged, from at least 30 minutes and 2 % of
     * drop (shorter stretches say little). [hoursLeft] is an estimate at that rate.
     */
    fun dischargeRate(samples: List<BatterySample>): DischargeRate? {
        val sorted = samples.sortedBy { it.takenAtMillis }
        val last = sorted.lastOrNull() ?: return null
        if (last.charging) return null
        var start = sorted.lastIndex
        while (start > 0) {
            val previous = sorted[start - 1]
            if (previous.charging || sorted[start].takenAtMillis - previous.takenAtMillis > SESSION_BREAK_MILLIS) break
            start--
        }
        val first = sorted[start]
        val startLevel = first.levelPercent ?: return null
        val endLevel = last.levelPercent ?: return null
        val drop = startLevel - endLevel
        val hours = (last.takenAtMillis - first.takenAtMillis) / 3_600_000f
        if (hours < 0.5f || drop < 2) return null
        val rate = drop / hours
        return DischargeRate(rate, first.takenAtMillis, endLevel / rate)
    }

    /** The highest battery temperature in [samples], with its time. */
    fun hottest(samples: List<BatterySample>): BatterySample? = samples.filter { it.temperatureC != null }.maxByOrNull { it.temperatureC ?: 0f }
}
