package com.ailauncher.domain.system

import java.util.Locale

/*
 * AI_CORE (1.12): advice the troubleshooting tools give the assistant, from the phone's own
 * readings. Pure and rule-based, so the model explains real findings instead of guessing; when a
 * reading is missing the rule stays silent rather than assuming.
 */

object BatteryAdvice {
    /** Discharge faster than this (% an hour) with the screen in normal use is worth a look. */
    const val FAST_DRAIN_PER_HOUR = 8f

    fun tips(
        levelPercent: Int?,
        charging: Boolean,
        temperatureC: Float?,
        drainPerHour: Float?,
        powerSaver: Boolean,
        brightness: Int?,
        autoBrightness: Boolean?,
    ): List<String> = buildList {
        if (temperatureC != null && temperatureC >= ThermalAdvice.HOT_BATTERY_C) {
            add("The battery is hot (${"%.0f".format(Locale.US, temperatureC)} °C); heat wears a battery out faster, so let it cool.")
        }
        if (drainPerHour != null && drainPerHour >= FAST_DRAIN_PER_HOUR && !charging) {
            add("It has been running down at about ${"%.0f".format(Locale.US, drainPerHour)}% an hour, which is fast; look for an app or game using the screen or the processor heavily.")
        }
        if (!powerSaver && !charging && levelPercent != null && levelPercent <= 20) add("Battery saver would stretch the remaining ${levelPercent}%.")
        if (brightness != null && brightness >= 200 && autoBrightness == false) add("The screen is very bright on manual brightness; adaptive brightness saves battery.")
        add("Dark theme helps on OLED screens, and so do fewer widgets refreshing on the home screen.")
        if (charging) add("Charging to 80–90% rather than 100% and avoiding heat while charging helps the battery last longer.")
    }
}

object GamingFit {
    data class Assessment(val verdict: String, val reasons: List<String>)

    /**
     * A rough, stated guess from RAM, Vulkan, the screen's refresh rate and cooling headroom; it
     * says which reading each part comes from and never names benchmark scores it doesn't have.
     */
    fun assess(totalRamBytes: Long, vulkan: String?, maxRefreshHz: Float?, fastestCoreKhz: Long?, thermalHeadroom: Float?): Assessment {
        val gib = totalRamBytes / (1024.0 * 1024 * 1024)
        var points = 0
        val reasons = ArrayList<String>()
        when {
            gib >= 7.5 -> { points += 2; reasons += "${SystemFormat.installedRam(totalRamBytes)} RAM is plenty for big games" }
            gib >= 5.5 -> { points += 1; reasons += "${SystemFormat.installedRam(totalRamBytes)} RAM is enough for most games" }
            else -> reasons += "${SystemFormat.installedRam(totalRamBytes)} RAM suits lighter games"
        }
        if (vulkan != null) {
            points += 1
            reasons += "Vulkan $vulkan is supported (modern games use it)"
        } else {
            reasons += "no Vulkan support, so some newer games won't run"
        }
        if (fastestCoreKhz != null) {
            if (fastestCoreKhz >= 2_800_000) {
                points += 1
                reasons += "the fastest CPU core reaches ${SystemFormat.frequency(fastestCoreKhz)}"
            } else {
                reasons += "the fastest CPU core reaches ${SystemFormat.frequency(fastestCoreKhz)}, a mid-range speed"
            }
        }
        if (maxRefreshHz != null && maxRefreshHz >= 90f) {
            points += 1
            reasons += "the screen goes up to ${maxRefreshHz.toInt()} Hz for smoother play"
        }
        if (thermalHeadroom != null && thermalHeadroom > 0.7f) reasons += "it is already warm, so long sessions may slow down"
        val verdict = when {
            points >= 4 -> "well suited to demanding games"
            points >= 2 -> "fine for most games, at medium settings for the heaviest ones"
            else -> "best for lighter games"
        }
        return Assessment(verdict, reasons)
    }
}
