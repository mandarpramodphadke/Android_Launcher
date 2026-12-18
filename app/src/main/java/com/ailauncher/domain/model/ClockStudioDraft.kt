package com.ailauncher.domain.model

/**
 * CLOCK_STUDIO and BATTERY_STUDIO (1.27): what the Clock and Battery Studio edits. Nothing is saved
 * until Apply; Discard drops the draft and Reset puts the defaults back into it (still a preview).
 */
data class ClockStudioDraft(
    val face: ClockFace = ClockFace.CLASSIC,
    val font: ClockFont = ClockFont.DEFAULT,
    /** Null follows the phone's 12/24-hour setting. */
    val use24Hour: Boolean? = null,
    val showsBattery: Boolean = true,
    val clock: ClockDesign = ClockDesign(),
    val battery: BatteryDesign = BatteryDesign(),
) {
    /** The draft written into [settings]; the rest of the settings stay as they are. */
    fun applyTo(settings: LauncherSettings): LauncherSettings = settings.copy(
        clockFace = face,
        clockFont = font,
        use24HourClock = use24Hour,
        clockShowsBattery = showsBattery,
        clockDesign = clock.cleaned(),
        batteryDesign = battery.cleaned(),
    )

    /** The clock's defaults, keeping the battery as it is. */
    fun resetClock(): ClockStudioDraft = copy(
        face = ClockFace.CLASSIC,
        font = ClockFont.DEFAULT,
        use24Hour = null,
        showsBattery = LauncherSettings().clockShowsBattery,
        clock = ClockDesign(),
    )

    /** The battery widget's defaults, keeping the clock as it is. */
    fun resetBattery(): ClockStudioDraft = copy(battery = BatteryDesign())

    companion object {
        fun from(settings: LauncherSettings): ClockStudioDraft = ClockStudioDraft(
            face = settings.clockFace,
            font = settings.clockFont,
            use24Hour = settings.use24HourClock,
            showsBattery = settings.clockShowsBattery,
            clock = settings.clockDesign.cleaned(),
            battery = settings.batteryDesign.cleaned(),
        )
    }
}
