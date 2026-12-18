package com.ailauncher.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ClockStudioDraftTest {

    private val saved = LauncherSettings(
        clockFace = ClockFace.DIAL_GEOMETRIC,
        clockFont = ClockFont.SERIF,
        use24HourClock = false,
        clockShowsBattery = false,
        clockDesign = ClockDesign(seconds = true, plate = ClockPlate.SOFT),
        batteryDesign = BatteryDesign(style = BatteryStyle.BAR, low = 25),
        gridColumns = 5,
    )

    @Test
    fun theDraftStartsAsTheSavedSettingsAndWritesBackOnlyItsOwnFields() {
        val draft = ClockStudioDraft.from(saved)
        assertThat(draft.applyTo(saved)).isEqualTo(saved)
        val changed = draft.copy(face = ClockFace.FLIP, use24Hour = null, battery = draft.battery.copy(style = BatteryStyle.RING))
        val applied = changed.applyTo(saved)
        assertThat(applied.clockFace).isEqualTo(ClockFace.FLIP)
        assertThat(applied.use24HourClock).isNull()
        assertThat(applied.batteryDesign.style).isEqualTo(BatteryStyle.RING)
        // Everything the studio doesn't edit stays as it was.
        assertThat(applied.gridColumns).isEqualTo(5)
        assertThat(applied.copy(clockFace = saved.clockFace, use24HourClock = false, batteryDesign = saved.batteryDesign)).isEqualTo(saved)
    }

    @Test
    fun applyingBringsValuesIntoRange() {
        val wild = ClockStudioDraft(clock = ClockDesign(size = 500, plateOpacity = 1), battery = BatteryDesign(low = 3, critical = 40))
        val applied = wild.applyTo(LauncherSettings())
        assertThat(applied.clockDesign.size).isEqualTo(ClockDesign.MAX_SIZE)
        assertThat(applied.clockDesign.plateOpacity).isEqualTo(ClockDesign.MIN_PLATE_OPACITY)
        assertThat(applied.batteryDesign.critical).isLessThan(applied.batteryDesign.low)
    }

    @Test
    fun eachResetKeepsTheOtherPage() {
        val draft = ClockStudioDraft.from(saved)
        val clockReset = draft.resetClock()
        assertThat(clockReset.face).isEqualTo(ClockFace.CLASSIC)
        assertThat(clockReset.font).isEqualTo(ClockFont.DEFAULT)
        assertThat(clockReset.use24Hour).isNull()
        assertThat(clockReset.showsBattery).isEqualTo(LauncherSettings().clockShowsBattery)
        assertThat(clockReset.clock).isEqualTo(ClockDesign())
        assertThat(clockReset.battery).isEqualTo(draft.battery)
        val batteryReset = draft.resetBattery()
        assertThat(batteryReset.battery).isEqualTo(BatteryDesign())
        assertThat(batteryReset.copy(battery = draft.battery)).isEqualTo(draft)
    }
}
