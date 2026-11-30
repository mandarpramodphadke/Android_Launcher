package com.ailauncher.domain.system

import com.ailauncher.domain.model.CpuCluster
import com.ailauncher.domain.model.LoadAverage
import com.ailauncher.domain.model.MemoryStatus
import com.ailauncher.domain.model.ThermalZoneReading
import java.util.Locale

/*
 * SYSTEM_DASHBOARD (1.10, full version first): the rules behind the device dashboard. Pure, so the
 * page, the diagnostic report and the tests agree. Nothing here guesses a value the phone didn't
 * report: unknown inputs give null, and the page says "Not available".
 */

/** What each group of cores is for, by speed: the fastest do the heavy work. */
object CpuRoles {
    /** One label per cluster, in the order given (fastest first, as [CpuClusters.group] sorts them). */
    fun labels(clusters: List<CpuCluster>): List<String?> {
        if (clusters.size <= 1) return clusters.map { null }
        if (clusters.any { it.maxKhz == null }) return clusters.map { null }
        val speeds = clusters.map { it.maxKhz ?: 0L }
        val fastest = speeds.max()
        val slowest = speeds.min()
        if (fastest == slowest) return clusters.map { null }
        return clusters.mapIndexed { index, cluster ->
            val speed = cluster.maxKhz ?: 0L
            when {
                speed == slowest -> "Efficiency"
                // A small, fastest group above other fast cores is the "prime" core of today's chips.
                speed == fastest && clusters.size >= 3 && index == 0 && cluster.cores <= 2 -> "Prime"
                else -> "Performance"
            }
        }
    }
}

object LoadAverageParser {
    /** "1.23 0.98 0.75 2/1234 5678" → 1.23, 0.98, 0.75. */
    fun parse(text: String?): LoadAverage? {
        val parts = text?.trim()?.split(Regex("\\s+")) ?: return null
        if (parts.size < 3) return null
        val values = parts.take(3).map { it.toFloatOrNull() ?: return null }
        if (values.any { it < 0f || it.isNaN() }) return null
        return LoadAverage(values[0], values[1], values[2])
    }
}

enum class MemoryPressure(val label: String) {
    NORMAL("Normal"),
    MODERATE("Moderate"),
    HIGH("High"),
    CRITICAL("Critical");

    /** What it means for the user; null when all is well. */
    val advice: String?
        get() = when (this) {
            NORMAL -> null
            MODERATE -> "Apps in the background may be closed sooner than usual."
            HIGH -> "Android is closing background apps to free memory. A smaller AI model would leave more room."
            CRITICAL -> "Android is low on memory and may close apps you are using. Close apps you don't need."
        }

    companion object {
        fun of(memory: MemoryStatus): MemoryPressure {
            if (memory.totalBytes <= 0) return NORMAL
            val available = memory.availableBytes
            val threshold = memory.lowMemoryThresholdBytes
            return when {
                memory.lowMemory || (threshold > 0 && available <= threshold) -> CRITICAL
                threshold > 0 && available < threshold * 2 -> HIGH
                available < memory.totalBytes / 5 -> MODERATE
                else -> NORMAL
            }
        }
    }
}

object WifiNames {
    fun band(frequencyMhz: Int?): String? = when (frequencyMhz) {
        null -> null
        in 2400..2500 -> "2.4 GHz"
        in 4900..5899 -> "5 GHz"
        in 5925..7125 -> "6 GHz"
        in 57_000..71_000 -> "60 GHz"
        else -> null
    }

    /** Android's WIFI_STANDARD_* values (11 = legacy, 4 = n, 5 = ac, 6 = ax, 7 = ad, 8 = be). */
    fun standard(code: Int?, frequencyMhz: Int?): String? = when (code) {
        1 -> "802.11a/b/g"
        4 -> "Wi-Fi 4 (802.11n)"
        5 -> "Wi-Fi 5 (802.11ac)"
        6 -> if (band(frequencyMhz) == "6 GHz") "Wi-Fi 6E (802.11ax)" else "Wi-Fi 6 (802.11ax)"
        7 -> "WiGig (802.11ad)"
        8 -> "Wi-Fi 7 (802.11be)"
        else -> null
    }

    /** 0 (very weak) to 4 (excellent), by the usual dBm steps. */
    fun signalLevel(rssiDbm: Int?): Int? = when {
        rssiDbm == null || rssiDbm >= 0 || rssiDbm <= -127 -> null
        rssiDbm >= -55 -> 4
        rssiDbm >= -66 -> 3
        rssiDbm >= -77 -> 2
        rssiDbm >= -88 -> 1
        else -> 0
    }

    fun signalLabel(level: Int?): String? = when (level) {
        4 -> "Excellent"
        3 -> "Good"
        2 -> "Fair"
        1 -> "Weak"
        0 -> "Very weak"
        else -> null
    }
}

object DisplayNames {
    /** Display.HdrCapabilities.HDR_TYPE_* values. */
    fun hdrType(code: Int): String? = when (code) {
        1 -> "Dolby Vision"
        2 -> "HDR10"
        3 -> "HLG"
        4 -> "HDR10+"
        else -> null
    }

    /** 60, 90, 120 → "60, 90, 120 Hz". */
    fun refreshRates(rates: List<Float>): String? =
        rates.map { Math.round(it) }.distinct().sorted().takeIf { it.isNotEmpty() }?.joinToString(", ", postfix = " Hz")
}

/** A group of thermal sensors and its hottest reading. */
data class ThermalGroup(val name: String, val celsius: Float, val sensors: Int)

object ThermalZones {
    /**
     * A sysfs reading in °C: most phones report millidegrees ("45200"), a few whole degrees.
     * Values outside what a phone can reach are dropped rather than shown.
     */
    fun reading(type: String, raw: Long?): ThermalZoneReading? {
        raw ?: return null
        val celsius = if (raw > 1000 || raw < -1000) raw / 1000f else raw.toFloat()
        if (celsius < -30f || celsius > 150f) return null
        val name = type.trim().takeIf { it.isNotEmpty() } ?: return null
        return ThermalZoneReading(name, celsius)
    }

    /** CPU, GPU, battery, case and other sensors, each with its hottest reading. */
    fun summarize(readings: List<ThermalZoneReading>): List<ThermalGroup> = readings
        .groupBy { group(it.type) }
        .map { (name, list) -> ThermalGroup(name, list.maxOf { it.celsius }, list.size) }
        .sortedBy { GROUP_ORDER.indexOf(it.name) }

    fun group(type: String): String {
        val t = type.lowercase(Locale.ROOT)
        return when {
            listOf("cpu", "cpuss", "apc", "cluster", "big", "little", "mid", "prime").any { it in t } -> "Processor"
            "gpu" in t -> "Graphics"
            "batt" in t || t == "bms" -> "Battery"
            listOf("modem", "mdm", "pa-", "pa_", "mmw", "5g").any { it in t } -> "Modem"
            listOf("skin", "case", "back", "quiet", "xo-therm", "xo_therm").any { it in t } -> "Case (skin)"
            else -> "Other"
        }
    }

    private val GROUP_ORDER = listOf("Processor", "Graphics", "Battery", "Case (skin)", "Modem", "Other")
}

/** What to do when the phone runs hot (thermal level from PowerManager, battery in °C). */
object ThermalAdvice {
    const val HOT_BATTERY_C = 45f

    fun isHot(level: Int?, batteryC: Float?): Boolean = (level ?: 0) >= 3 || (batteryC ?: 0f) >= HOT_BATTERY_C

    fun throttling(level: Int?): String? = when {
        level == null -> null
        level >= 4 -> "Yes: the phone is slowing down hard to cool off"
        level >= 2 -> "Likely: the phone may run slower to cool off"
        else -> "No"
    }

    fun recommendations(level: Int?, batteryC: Float?, charging: Boolean): List<String> {
        if (!isHot(level, batteryC) && (level ?: 0) < 2) return emptyList()
        return buildList {
            add("Close games, the camera and video calls for a while.")
            if (charging) add("Unplug the charger, or use a slower one, until the phone cools down.")
            add("Take the phone out of a thick case and out of the sun.")
            add("The assistant's AI model uses a lot of power: let it unload, or pick a smaller model.")
            if ((batteryC ?: 0f) >= 50f || (level ?: 0) >= 4) add("If it stays this hot, turn the phone off for a few minutes.")
        }
    }
}
