package com.ailauncher.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** MOTION_ENGINE (1.26): what the launcher does from the motion choices, Android's settings and battery saver. */
class MotionRulesTest {

    private fun plan(
        level: MotionLevel = MotionLevel.STANDARD,
        settings: MotionSettings = MotionSettings(),
        haptics: Boolean = true,
        powerSave: Boolean = false,
        engine: Boolean = true,
    ) = MotionRules.plan(level, settings, haptics, powerSave, engine)

    @Test
    fun withoutTheEngineTheLauncherMovesAsBefore() {
        val older = plan(MotionLevel.ENHANCED, MotionSettings(LaunchStyle.SLIDE_UP, MotionSpeed.BRISK), powerSave = true, engine = false)
        assertThat(older).isEqualTo(MotionPlan(MotionLevel.STANDARD, 1f, haptics = false, LaunchStyle.FROM_ICON, continuousEffects = true, foldersFromIcon = false))
        assertThat(plan(MotionLevel.MINIMAL, engine = false).level).isEqualTo(MotionLevel.MINIMAL)
    }

    @Test
    fun theDefaultsKeepStandardMotionFromTheIcon() {
        val standard = plan()
        assertThat(standard.level).isEqualTo(MotionLevel.STANDARD)
        assertThat(standard.launch).isEqualTo(LaunchStyle.FROM_ICON)
        assertThat(standard.speed).isEqualTo(1f)
        assertThat(standard.haptics).isTrue()
        assertThat(standard.continuousEffects).isTrue()
        assertThat(standard.foldersFromIcon).isTrue()
        assertThat(MotionSettings().isDefault).isTrue()
    }

    @Test
    fun batterySaverLightensOnlyWhenAllowed() {
        val saving = plan(MotionLevel.ENHANCED, powerSave = true)
        assertThat(saving.level).isEqualTo(MotionLevel.STANDARD)
        assertThat(saving.haptics).isFalse()
        assertThat(saving.continuousEffects).isFalse()
        // The launch style and speed are the user's either way.
        assertThat(saving.launch).isEqualTo(LaunchStyle.FROM_ICON)

        val allowed = plan(MotionLevel.ENHANCED, MotionSettings(lighterInBatterySaver = false), powerSave = true)
        assertThat(allowed.level).isEqualTo(MotionLevel.ENHANCED)
        assertThat(allowed.haptics).isTrue()
        assertThat(allowed.continuousEffects).isTrue()
    }

    @Test
    fun calmerLevelsPickACalmerLaunch() {
        val zoom = MotionSettings(launch = LaunchStyle.ZOOM, speed = MotionSpeed.RELAXED)
        assertThat(plan(MotionLevel.REDUCED, zoom).launch).isEqualTo(LaunchStyle.FADE)
        val minimal = plan(MotionLevel.MINIMAL, zoom)
        assertThat(minimal.launch).isEqualTo(LaunchStyle.NONE)
        assertThat(minimal.speed).isEqualTo(1f)
        assertThat(minimal.haptics).isFalse()
        // None and the phone's own are kept at every level.
        assertThat(plan(MotionLevel.REDUCED, MotionSettings(launch = LaunchStyle.SYSTEM)).launch).isEqualTo(LaunchStyle.SYSTEM)
        assertThat(plan(MotionLevel.REDUCED, MotionSettings(launch = LaunchStyle.NONE)).launch).isEqualTo(LaunchStyle.NONE)
        assertThat(plan(MotionLevel.ENHANCED, zoom).launch).isEqualTo(LaunchStyle.ZOOM)
    }

    @Test
    fun speedAndHapticsFollowTheChoices() {
        assertThat(plan(settings = MotionSettings(speed = MotionSpeed.BRISK)).speed).isLessThan(1f)
        assertThat(plan(settings = MotionSettings(speed = MotionSpeed.RELAXED)).speed).isGreaterThan(1f)
        assertThat(plan(haptics = false).haptics).isFalse()
        assertThat(plan(settings = MotionSettings(foldersFromIcon = false)).foldersFromIcon).isFalse()
    }

    @Test
    fun enhancedIsOnlyInBuildsWithTheEngine() {
        assertThat(MotionLevel.ENHANCED.reduced).isFalse()
        assertThat(MotionLevel.STANDARD.reduced).isFalse()
        assertThat(MotionLevel.REDUCED.reduced).isTrue()
        assertThat(MotionLevel.MINIMAL.reduced).isTrue()
        val enhanced = ThemeStudio(motion = MotionLevel.ENHANCED)
        assertThat(enhanced.forBuild(presets2 = true, textures = true, motionEngine = false).motion).isEqualTo(MotionLevel.STANDARD)
        assertThat(enhanced.forBuild(presets2 = true, textures = true, motionEngine = true).motion).isEqualTo(MotionLevel.ENHANCED)
        // Choosing Enhanced in the theme editor doesn't switch on the older Reduce motion.
        val draft = ThemeDraft.from(LauncherSettings()).let { it.copy(studio = it.studio.copy(motion = MotionLevel.ENHANCED)) }
        assertThat(draft.applyTo(LauncherSettings()).reduceMotion).isFalse()
        assertThat(ThemeDraft.from(LauncherSettings(studio = enhanced)).studio.motion).isEqualTo(MotionLevel.ENHANCED)
    }

    @Test
    fun launchStylesFromTheIcon() {
        assertThat(LaunchStyle.entries.filter { it.fromIcon }).containsExactly(LaunchStyle.FROM_ICON, LaunchStyle.ZOOM)
    }
}
