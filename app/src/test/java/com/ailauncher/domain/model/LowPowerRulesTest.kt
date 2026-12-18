package com.ailauncher.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** LOW_POWER_VISUALS (1.30): when the light look applies and what it turns off. */
class LowPowerRulesTest {

    private fun plan(
        level: MotionLevel = MotionLevel.STANDARD,
        settings: MotionSettings = MotionSettings(),
        powerSave: Boolean = false,
        lowPowerVisuals: Boolean = true,
    ) = MotionRules.plan(level, settings, haptics = true, powerSave = powerSave, engine = true, lowPowerVisuals = lowPowerVisuals)

    @Test
    fun byDefaultItFollowsBatterySaver() {
        assertThat(MotionSettings().lowPower).isEqualTo(LowPowerVisuals.WITH_BATTERY_SAVER)
        assertThat(plan().lowPower).isFalse()
        val saving = plan(MotionLevel.ENHANCED, powerSave = true)
        assertThat(saving.lowPower).isTrue()
        assertThat(saving.level).isEqualTo(MotionLevel.REDUCED)
        assertThat(saving.haptics).isFalse()
        assertThat(saving.continuousEffects).isFalse()
        // Reduced motion fades; a launch style the user turned off or left to the phone stays.
        assertThat(saving.launch).isEqualTo(LaunchStyle.FADE)
        assertThat(plan(settings = MotionSettings(launch = LaunchStyle.NONE), powerSave = true).launch).isEqualTo(LaunchStyle.NONE)
        assertThat(plan(settings = MotionSettings(launch = LaunchStyle.SYSTEM), powerSave = true).launch).isEqualTo(LaunchStyle.SYSTEM)
    }

    @Test
    fun alwaysAndOffDoWhatTheySay() {
        val always = MotionSettings(lowPower = LowPowerVisuals.ALWAYS)
        assertThat(plan(settings = always).lowPower).isTrue()
        assertThat(plan(settings = always).level).isEqualTo(MotionLevel.REDUCED)
        val off = MotionSettings(lowPower = LowPowerVisuals.OFF)
        val saving = plan(MotionLevel.ENHANCED, off, powerSave = true)
        assertThat(saving.lowPower).isFalse()
        // Off means battery saver changes nothing, not even the 1.26 lighter mode.
        assertThat(saving.level).isEqualTo(MotionLevel.ENHANCED)
        assertThat(saving.haptics).isTrue()
        assertThat(saving.continuousEffects).isTrue()
    }

    @Test
    fun itNeverAddsMotion() {
        assertThat(plan(MotionLevel.MINIMAL, MotionSettings(lowPower = LowPowerVisuals.ALWAYS)).level).isEqualTo(MotionLevel.MINIMAL)
        assertThat(plan(MotionLevel.REDUCED, MotionSettings(lowPower = LowPowerVisuals.ALWAYS)).level).isEqualTo(MotionLevel.REDUCED)
    }

    @Test
    fun turningOffTheOlderSwitchMeansOff() {
        val older = MotionSettings(lighterInBatterySaver = false)
        assertThat(LowPowerRules.mode(older)).isEqualTo(LowPowerVisuals.OFF)
        assertThat(plan(settings = older, powerSave = true).lowPower).isFalse()
        // Choosing keeps the two in step.
        val chosen = LowPowerRules.choose(older, LowPowerVisuals.WITH_BATTERY_SAVER)
        assertThat(chosen.lighterInBatterySaver).isTrue()
        assertThat(LowPowerRules.mode(chosen)).isEqualTo(LowPowerVisuals.WITH_BATTERY_SAVER)
        val off = LowPowerRules.choose(MotionSettings(), LowPowerVisuals.OFF)
        assertThat(off.lighterInBatterySaver).isFalse()
        assertThat(LowPowerRules.mode(off)).isEqualTo(LowPowerVisuals.OFF)
        assertThat(LowPowerRules.choose(MotionSettings(), LowPowerVisuals.WITH_BATTERY_SAVER).isDefault).isTrue()
    }

    @Test
    fun withoutTheFeatureBatterySaverWorksAsIn126() {
        val saving = plan(MotionLevel.ENHANCED, MotionSettings(lowPower = LowPowerVisuals.ALWAYS), powerSave = true, lowPowerVisuals = false)
        assertThat(saving.lowPower).isFalse()
        assertThat(saving.level).isEqualTo(MotionLevel.STANDARD)
        assertThat(saving.continuousEffects).isFalse()
        assertThat(plan(MotionLevel.ENHANCED, MotionSettings(lowPower = LowPowerVisuals.ALWAYS), lowPowerVisuals = false).level).isEqualTo(MotionLevel.ENHANCED)
    }

    @Test
    fun theLightThemeDropsOnlyTheDrawnLayers() {
        val studio = ThemeStudio(accent = 0x3B82F6, gradient = 60, texture = TextureSettings(texture = Texture.GRAIN, opacity = 40), motion = MotionLevel.ENHANCED)
        val light = LowPowerRules.studio(studio)
        assertThat(light.hasBackdrop).isFalse()
        assertThat(light.accent).isEqualTo(0x3B82F6)
        assertThat(light.texture.opacity).isEqualTo(40)
        // The user's own motion choice is kept; the plan lowers it while the light look is on.
        assertThat(light.motion).isEqualTo(MotionLevel.ENHANCED)
    }
}
