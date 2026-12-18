package com.ailauncher.presentation.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ailauncher.BuildConfig
import com.ailauncher.domain.model.LaunchStyle
import com.ailauncher.domain.model.LauncherSettings
import com.ailauncher.domain.model.LowPowerRules
import com.ailauncher.domain.model.LowPowerVisuals
import com.ailauncher.domain.model.MotionLevel
import com.ailauncher.domain.model.MotionSettings
import com.ailauncher.domain.model.MotionSpeed
import com.ailauncher.presentation.theme.LauncherTheme

/**
 * MOTION_ENGINE (1.26), Settings ▸ Appearance ▸ Motion: the motion level (shared with the theme
 * editor and the older Reduce motion switch), how apps open, speed, folders from the icon,
 * haptics and battery saver. Android's "Remove animations" still means Minimal.
 */
internal fun LazyListScope.motionSettings(settings: LauncherSettings, onUpdate: ((LauncherSettings) -> LauncherSettings) -> Unit) {
    val motion = settings.motion
    fun edit(change: (MotionSettings) -> MotionSettings) = onUpdate { it.copy(motion = change(it.motion)) }
    if (BuildConfig.THEME_STUDIO) {
        item(key = "motion-level") {
            ChoiceSetting(
                title = "Motion",
                options = MotionLevel.entries.map { it to "${it.label}: ${it.description}" },
                selected = settings.studio.motion,
                onSelect = { level -> onUpdate { it.copy(studio = it.studio.copy(motion = level), reduceMotion = level.reduced) } },
            )
        }
    }
    item(key = "motion-launch") {
        ChoiceSetting(
            title = "How apps open",
            options = LaunchStyle.entries.map { it to "${it.label}: ${it.description}" },
            selected = motion.launch,
            onSelect = { launch -> edit { it.copy(launch = launch) } },
        )
    }
    item(key = "motion-speed") {
        ChoiceSetting(
            title = "Animation speed",
            options = MotionSpeed.entries.map { it to it.label },
            selected = motion.speed,
            onSelect = { speed -> edit { it.copy(speed = speed) } },
        )
    }
    item(key = "motion-folders") {
        SwitchSetting(
            "Folders open from the icon",
            "A folder grows out of the icon you tap, over the dimmed home screen. Off: it opens as a sheet from the bottom.",
            motion.foldersFromIcon,
        ) { on -> edit { it.copy(foldersFromIcon = on) } }
    }
    item(key = "motion-haptics") {
        SwitchSetting(
            "Haptics",
            "A light tick when panels and folders open, and when you long-press. Off: AI Launcher doesn't vibrate.",
            settings.hapticFeedback,
        ) { on -> onUpdate { it.copy(hapticFeedback = on) } }
    }
    if (BuildConfig.LOW_POWER_VISUALS) {
        // LOW_POWER_VISUALS (1.30): three choices in place of the battery-saver switch.
        item(key = "motion-low-power") {
            val mode = LowPowerRules.mode(motion)
            val onNow = LauncherTheme.tokens.motion.lowPower
            ChoiceSetting(
                title = if (onNow) "Low-power look · on now" else "Low-power look",
                options = LowPowerVisuals.entries.map { it to "${it.label}: ${it.description}" },
                selected = mode,
                onSelect = { choice -> edit { LowPowerRules.choose(it, choice) } },
            )
        }
        item(key = "motion-low-power-note") {
            Text(
                "The low-power look uses short fades, and turns off haptics, blur, wallpaper motion, gradients, " +
                    "textures, pulsing indicators and the clock's seconds. Your choices come back when it ends.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
    } else {
        item(key = "motion-battery") {
            SwitchSetting(
                "Lighter in battery saver",
                "While battery saver is on: Enhanced plays as Standard, and haptics, blur and pulsing indicators stop.",
                motion.lighterInBatterySaver,
            ) { on -> edit { it.copy(lighterInBatterySaver = on) } }
        }
    }
}
