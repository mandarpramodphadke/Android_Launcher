package com.ailauncher.domain.model

import kotlinx.serialization.Serializable

/** MOTION_ENGINE (1.26): how an app opens when it is started from the launcher. */
@Serializable
enum class LaunchStyle(val label: String, val description: String) {
    FROM_ICON("From the icon", "The app opens out of its icon"),
    ZOOM("Zoom", "The app scales up from its icon"),
    SUBTLE("Subtle scale", "A small scale and fade, the same from anywhere"),
    FADE("Fade", "The app fades in"),
    SLIDE_UP("Slide up", "The app rises from the bottom of the screen"),
    SYSTEM("Phone's own", "Your phone's usual animation"),
    NONE("None", "The app appears at once"),
    ;

    /** Starts from the tapped icon (the others look the same from anywhere). */
    val fromIcon: Boolean get() = this == FROM_ICON || this == ZOOM
}

/** MOTION_ENGINE: how long animations take, as a factor of their normal length. */
@Serializable
enum class MotionSpeed(val label: String, val factor: Float) {
    RELAXED("Relaxed", 1.3f),
    NORMAL("Normal", 1f),
    BRISK("Brisk", 0.75f),
}

/**
 * LOW_POWER_VISUALS (1.30): when the launcher draws as lightly as it can: Reduced motion, no haptics,
 * blur, wallpaper motion, gradients, textures, pulsing or ticking seconds.
 */
@Serializable
enum class LowPowerVisuals(val label: String, val description: String) {
    OFF("Off", "Battery saver doesn't change how the launcher looks and moves"),
    WITH_BATTERY_SAVER("With battery saver", "Lighter while Android's battery saver is on"),
    ALWAYS("Always", "Always lighter: short fades, no effects that keep drawing"),
}

/** MOTION_ENGINE: the motion choices beyond the level (Settings ▸ Appearance ▸ Motion). */
@Serializable
data class MotionSettings(
    val launch: LaunchStyle = LaunchStyle.FROM_ICON,
    val speed: MotionSpeed = MotionSpeed.NORMAL,
    /** Folders open out of their icon, over a dimmed home screen (off: as a sheet from the bottom). */
    val foldersFromIcon: Boolean = true,
    /** In battery saver: Enhanced plays as Standard, and haptics, blur and pulsing indicators stop. */
    val lighterInBatterySaver: Boolean = true,
    /**
     * LOW_POWER_VISUALS (1.30). Before 1.30 there was only [lighterInBatterySaver]; turning that off
     * still means battery saver changes nothing ([LowPowerRules.mode]).
     */
    val lowPower: LowPowerVisuals = LowPowerVisuals.WITH_BATTERY_SAVER,
) {
    val isDefault: Boolean get() = this == MotionSettings()
}

/** What the launcher actually does, from the user's choices, Android's settings and battery saver. */
data class MotionPlan(
    val level: MotionLevel,
    /** Multiplies durations (and slows springs to match). */
    val speed: Float,
    val haptics: Boolean,
    val launch: LaunchStyle,
    /** Blur behind sheets and folders, pulsing indicators and other effects that keep drawing. */
    val continuousEffects: Boolean,
    val foldersFromIcon: Boolean,
    /** LOW_POWER_VISUALS: the light look is on (no gradients, textures, blur or wallpaper motion either). */
    val lowPower: Boolean = false,
)

/** LOW_POWER_VISUALS (1.30): when the low-power look applies, and what it changes in the theme. */
object LowPowerRules {

    /** The user's choice; turning off "Lighter in battery saver" before 1.30 means [LowPowerVisuals.OFF]. */
    fun mode(settings: MotionSettings): LowPowerVisuals =
        if (!settings.lighterInBatterySaver && settings.lowPower == LowPowerVisuals.WITH_BATTERY_SAVER) LowPowerVisuals.OFF else settings.lowPower

    fun active(settings: MotionSettings, powerSave: Boolean): Boolean = when (mode(settings)) {
        LowPowerVisuals.OFF -> false
        LowPowerVisuals.WITH_BATTERY_SAVER -> powerSave
        LowPowerVisuals.ALWAYS -> true
    }

    /** [settings] set to [mode], keeping the older switch in step (Off turns it off, the others on). */
    fun choose(settings: MotionSettings, mode: LowPowerVisuals): MotionSettings =
        settings.copy(lowPower = mode, lighterInBatterySaver = mode != LowPowerVisuals.OFF)

    /** The theme without the layers that cost drawing time: no gradient, no texture. */
    fun studio(studio: ThemeStudio): ThemeStudio = studio.copy(gradient = 0, texture = studio.texture.copy(texture = Texture.NONE))
}

object MotionRules {

    /**
     * The motion to use for [level] (already lowered for Android's "Remove animations" and the
     * older Reduce motion switch). Without the motion engine ([engine] false) the launcher moves as
     * 1.25 did. In battery saver, when the user allows it, Enhanced plays as Standard and the
     * effects that keep drawing stop; Reduced and Minimal fade or cut, so the launch style follows.
     */
    fun plan(level: MotionLevel, settings: MotionSettings, haptics: Boolean, powerSave: Boolean, engine: Boolean = true, lowPowerVisuals: Boolean = false): MotionPlan {
        if (!engine) {
            val older = if (level == MotionLevel.ENHANCED) MotionLevel.STANDARD else level
            return MotionPlan(older, 1f, haptics = false, LaunchStyle.FROM_ICON, continuousEffects = true, foldersFromIcon = false)
        }
        // LOW_POWER_VISUALS: the user's three-way choice replaces the battery-saver switch.
        val lowPower = lowPowerVisuals && LowPowerRules.active(settings, powerSave)
        val lighter = if (lowPowerVisuals) lowPower else powerSave && settings.lighterInBatterySaver
        val effective = when {
            lowPower && !level.reduced -> MotionLevel.REDUCED
            lighter && level == MotionLevel.ENHANCED -> MotionLevel.STANDARD
            else -> level
        }
        val launch = when {
            effective == MotionLevel.MINIMAL -> LaunchStyle.NONE
            settings.launch == LaunchStyle.NONE || settings.launch == LaunchStyle.SYSTEM -> settings.launch
            effective == MotionLevel.REDUCED -> LaunchStyle.FADE
            else -> settings.launch
        }
        return MotionPlan(
            level = effective,
            speed = if (effective == MotionLevel.MINIMAL) 1f else settings.speed.factor,
            haptics = haptics && effective != MotionLevel.MINIMAL && !lighter,
            launch = launch,
            continuousEffects = !lighter,
            foldersFromIcon = settings.foldersFromIcon,
            lowPower = lowPower,
        )
    }
}
