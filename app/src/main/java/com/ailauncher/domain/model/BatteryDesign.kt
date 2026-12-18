package com.ailauncher.domain.model

import kotlinx.serialization.Serializable

/*
 * BATTERY_STUDIO (1.27): how the Battery widget draws the charge. Every number comes from
 * Android's battery broadcast or BatteryManager; what a phone doesn't report is left out, never
 * estimated. The status bar's battery icon belongs to Android and is not touched.
 */

@Serializable
enum class BatteryStyle(val label: String, val description: String) {
    CLASSIC("Classic", "An icon, the percentage and a thin bar (the 1.20 widget)"),
    RING("Ring", "A circle that fills with the charge"),
    BAR("Bar", "A wide bar with the percentage inside"),
    PERCENT("Percentage", "Just the number, large"),
    VERTICAL("Vertical", "An upright battery that fills from the bottom"),
    ICON("Compact", "A small battery and the number, on one line"),
    DASHBOARD("Dashboard", "A ring and what Android reports: state, temperature, health and more"),
}

@Serializable
enum class BatteryThickness(val label: String, val dp: Int) {
    THIN("Thin", 4),
    REGULAR("Regular", 8),
    THICK("Thick", 14),
}

/**
 * The Battery Studio's choices. [colorByLevel] colours the charge green while charging, amber at
 * [low] and red at [critical] (off: [accent], or the theme's, all the time); [trackOpacity] is how
 * strongly the empty part shows (percent); [pulse] lets the charge pulse gently while charging.
 */
@Serializable
data class BatteryDesign(
    val style: BatteryStyle = BatteryStyle.CLASSIC,
    val colorByLevel: Boolean = true,
    val accent: Int? = null,
    val low: Int = DEFAULT_LOW,
    val critical: Int = DEFAULT_CRITICAL,
    val thickness: BatteryThickness = BatteryThickness.REGULAR,
    val trackOpacity: Int = DEFAULT_TRACK,
    val pulse: Boolean = true,
) {
    val isDefault: Boolean get() = this == BatteryDesign()

    /** In range, with [critical] below [low]. */
    fun cleaned(): BatteryDesign {
        val low = low.coerceIn(MIN_LOW, MAX_LOW)
        return copy(
            low = low,
            critical = critical.coerceIn(MIN_CRITICAL, low - 1),
            trackOpacity = trackOpacity.coerceIn(0, 100),
            accent = accent?.takeIf { it in 0..0xFFFFFF },
        )
    }

    companion object {
        const val DEFAULT_LOW = 20
        const val DEFAULT_CRITICAL = 10
        const val MIN_LOW = 5
        const val MAX_LOW = 50
        const val MIN_CRITICAL = 1
        const val DEFAULT_TRACK = 25
    }
}

/** What the battery is doing, as the widget names and colours it. */
enum class BatteryState(val label: String) {
    CHARGING("Charging"),
    FULL("Charged"),
    NORMAL("On battery"),
    LOW("Low"),
    CRITICAL("Very low"),
}

object BatteryRules {

    fun state(percent: Int, charging: Boolean, design: BatteryDesign): BatteryState {
        val d = design.cleaned()
        return when {
            charging && percent >= 100 -> BatteryState.FULL
            charging -> BatteryState.CHARGING
            percent <= d.critical -> BatteryState.CRITICAL
            percent <= d.low -> BatteryState.LOW
            else -> BatteryState.NORMAL
        }
    }

    /** The share of the ring or bar to fill. */
    fun fraction(percent: Int): Float = percent.coerceIn(0, 100) / 100f

    /**
     * Whether the charge pulses: only while it is charging (not once full), with the pulse on, and
     * when the launcher may draw effects that keep moving (not in battery saver, not at Minimal).
     */
    fun pulses(state: BatteryState, design: BatteryDesign, continuous: Boolean): Boolean =
        state == BatteryState.CHARGING && design.pulse && continuous

    /** What TalkBack reads: "82 percent, charging". */
    fun spoken(percent: Int?, state: BatteryState?): String =
        if (percent == null) "Battery level not reported" else "Battery $percent percent" + (state?.let { ", ${it.label.lowercase()}" } ?: "")

    /** "1 h 25 min to full", "40 min to full", or null when Android doesn't say. */
    fun timeToFull(millis: Long?): String? {
        val minutes = millis?.takeIf { it > 0 }?.let { (it + 59_999) / 60_000 } ?: return null
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h == 0L -> "$m min to full"
            m == 0L -> "$h h to full"
            else -> "$h h $m min to full"
        }
    }
}
