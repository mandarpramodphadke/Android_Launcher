package com.ailauncher.domain.system

import com.ailauncher.domain.model.LiveSystemStatus
import com.ailauncher.domain.ui.StatusLevel
import kotlin.math.roundToInt

/*
 * TECH_UI (1.15): the few numbers the home screen's dashboard widgets show, worked out from the
 * live readings System info already takes. Pure, so the thresholds are tested.
 */

/** A home-screen summary of the phone right now. Null fields are readings the phone doesn't give. */
data class SystemGlance(
    /** Average CPU clock against its maximum, in percent (what "busy" can mean without root). */
    val cpuPercent: Int?,
    val ramUsedPercent: Int,
    val ramFreeBytes: Long,
    val lowMemory: Boolean,
    val batteryPercent: Int?,
    val charging: Boolean,
    val batteryTempC: Float?,
    val batteryHealth: String?,
    val storageFreeBytes: Long?,
    val storageUsedPercent: Int?,
    /** Android's thermal status, 0 (none) to 6 (shutdown). */
    val thermalLevel: Int,
    val thermalLabel: String?,
    val powerSaver: Boolean,
    /** BATTERY_STUDIO (1.27): "USB", "AC charger", "Wireless", "Dock" while plugged in. */
    val batteryPlugged: String? = null,
    val batteryVoltageMv: Int? = null,
    /** Charge cycles, where Android reports them (Android 14 and later, some phones). */
    val batteryCycles: Int? = null,
    /** Android's estimate of the time to full while charging (Android 9 and later), else null. */
    val chargeTimeLeftMillis: Long? = null,
)

/** One line of the device health widget: what it means and how serious it is. */
data class HealthFinding(val level: StatusLevel, val text: String)

object SystemGlanceRules {
    const val RAM_WARNING = 85
    const val RAM_PROBLEM = 93
    const val STORAGE_WARNING = 85
    const val STORAGE_PROBLEM = 95
    const val BATTERY_LOW = 20
    const val BATTERY_CRITICAL = 10
    const val TEMP_WARM = 40f
    const val TEMP_HOT = 45f

    fun from(live: LiveSystemStatus): SystemGlance {
        val online = live.cpuCores.filter { it.online && it.currentKhz != null && (it.maxKhz ?: 0) > 0 }
        val cpu = if (online.isEmpty()) null else (online.sumOf { it.currentKhz!!.toDouble() / it.maxKhz!! } / online.size * 100).toInt().coerceIn(0, 100)
        val internal = live.storage.firstOrNull { !it.removable } ?: live.storage.firstOrNull()
        val battery = live.battery
        return SystemGlance(
            cpuPercent = cpu,
            ramUsedPercent = (live.memory.usedFraction * 100).toInt().coerceIn(0, 100),
            ramFreeBytes = live.memory.availableBytes,
            lowMemory = live.memory.lowMemory,
            batteryPercent = battery?.levelPercent,
            charging = battery?.plugged != null,
            batteryTempC = battery?.temperatureC,
            batteryHealth = battery?.health,
            storageFreeBytes = internal?.freeBytes,
            storageUsedPercent = internal?.let { (it.usedFraction * 100).toInt().coerceIn(0, 100) },
            thermalLevel = live.thermal?.level ?: 0,
            thermalLabel = live.thermal?.status,
            powerSaver = live.thermal?.powerSaver == true,
            batteryPlugged = battery?.plugged,
            batteryVoltageMv = battery?.voltageMv,
            batteryCycles = battery?.cycleCount,
            chargeTimeLeftMillis = battery?.chargeTimeRemainingMillis,
        )
    }

    fun ramLevel(g: SystemGlance): StatusLevel = when {
        g.lowMemory || g.ramUsedPercent >= RAM_PROBLEM -> StatusLevel.PROBLEM
        g.ramUsedPercent >= RAM_WARNING -> StatusLevel.WARNING
        else -> StatusLevel.GOOD
    }

    fun storageLevel(g: SystemGlance): StatusLevel = when (val used = g.storageUsedPercent) {
        null -> StatusLevel.NEUTRAL
        in STORAGE_PROBLEM..100 -> StatusLevel.PROBLEM
        in STORAGE_WARNING until STORAGE_PROBLEM -> StatusLevel.WARNING
        else -> StatusLevel.GOOD
    }

    fun batteryLevel(g: SystemGlance): StatusLevel {
        val pct = g.batteryPercent ?: return StatusLevel.NEUTRAL
        return when {
            g.charging -> StatusLevel.GOOD
            pct <= BATTERY_CRITICAL -> StatusLevel.PROBLEM
            pct <= BATTERY_LOW -> StatusLevel.WARNING
            else -> StatusLevel.GOOD
        }
    }

    fun temperatureLevel(g: SystemGlance): StatusLevel {
        val t = g.batteryTempC
        return when {
            g.thermalLevel >= 3 || (t != null && t >= TEMP_HOT) -> StatusLevel.PROBLEM
            g.thermalLevel >= 2 || (t != null && t >= TEMP_WARM) -> StatusLevel.WARNING
            t == null && g.thermalLevel == 0 -> StatusLevel.NEUTRAL
            else -> StatusLevel.GOOD
        }
    }

    /** What the health widget says, worst first; always at least one line. */
    fun findings(g: SystemGlance): List<HealthFinding> = buildList {
        val temp = temperatureLevel(g)
        val tempText = g.batteryTempC?.let { "${it.roundToInt()} °C" }
        when (temp) {
            StatusLevel.PROBLEM -> add(HealthFinding(temp, "Hot${tempText?.let { " ($it)" } ?: ""}: let it cool, avoid charging and heavy apps"))
            StatusLevel.WARNING -> add(HealthFinding(temp, "Warm${tempText?.let { " ($it)" } ?: ""}"))
            StatusLevel.GOOD -> add(HealthFinding(temp, "Temperature normal${tempText?.let { " ($it)" } ?: ""}"))
            else -> Unit
        }
        val storage = storageLevel(g)
        g.storageUsedPercent?.let { used ->
            add(
                HealthFinding(
                    storage,
                    when (storage) {
                        StatusLevel.PROBLEM -> "Storage $used% full: free some space"
                        StatusLevel.WARNING -> "Storage $used% full"
                        else -> "Storage $used% used"
                    },
                ),
            )
        }
        val ram = ramLevel(g)
        add(HealthFinding(ram, if (ram == StatusLevel.GOOD) "Memory OK (${g.ramUsedPercent}% used)" else "Memory ${g.ramUsedPercent}% used: close apps you don't need"))
        val battery = batteryLevel(g)
        g.batteryPercent?.let { pct ->
            val health = g.batteryHealth?.takeIf { it.isNotBlank() && !it.equals("Good", true) && !it.equals("Unknown", true) }
            add(
                HealthFinding(
                    if (health != null) StatusLevel.WARNING else battery,
                    buildString {
                        append("Battery $pct%")
                        if (g.charging) append(", charging")
                        if (g.powerSaver) append(", battery saver on")
                        health?.let { append(" · health: $it") }
                    },
                ),
            )
        }
    }.sortedBy { it.level.severity }

    /** The worst of the findings, for the widget's headline dot. */
    fun overall(g: SystemGlance): StatusLevel = findings(g).minByOrNull { it.level.severity }?.level ?: StatusLevel.NEUTRAL
}
