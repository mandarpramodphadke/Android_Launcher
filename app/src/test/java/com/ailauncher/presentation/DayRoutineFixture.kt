package com.ailauncher.presentation

import com.ailauncher.domain.dayroutine.DayRecord
import com.ailauncher.domain.dayroutine.DayRoutineRules
import com.ailauncher.domain.dayroutine.DaySchedule
import com.ailauncher.domain.dayroutine.RoutineHoliday
import com.ailauncher.domain.model.GridPosition
import com.ailauncher.domain.model.HomeItem
import com.ailauncher.domain.model.HomeItemContent
import com.ailauncher.domain.model.LauncherWidgetConfig
import com.ailauncher.domain.model.LauncherWidgetKind
import com.ailauncher.domain.model.WidgetStyle
import com.ailauncher.presentation.dayroutine.DayRoutineUi
import com.ailauncher.presentation.dayroutine.PickedDay
import com.ailauncher.presentation.home.LauncherWidgetData
import java.time.LocalDate

/** A made-up daily routine for the 1.16 screenshots: Thursday 3 December, 7:20. */
object DayRoutineFixture {
    val today: LocalDate = LocalDate.of(2026, 12, 3)
    private const val NOW = 7 * 60 + 20

    private val templates = DayRoutineRules.templates()
    val schedules: List<DaySchedule> = templates.mapIndexed { i, t ->
        t.copy(id = i + 1L, steps = t.steps.mapIndexed { j, s -> s.copy(id = (i + 1) * 100L + j) }, remind = i == 0)
    }
    private val weekdays = schedules.first()

    /** Wake-up ticked, the gym under way. */
    val todayView = DayRoutineRules.dayView(today, weekdays, mapOf(weekdays.steps[0].id to 1L), NOW)

    /** Half a year of days: mostly good weekdays, lighter weekends, a lapse in early autumn. */
    val records: Map<LocalDate, DayRecord> = (1L..182L).associate { back ->
        val date = today.minusDays(back)
        val schedule = DayRoutineRules.scheduleFor(date, schedules)!!
        val total = schedule.steps.size
        val seed = ((date.toEpochDay() * 2_654_435_761L) ushr 7).toInt() and 0xFF
        val done = when {
            back in 60L..72L -> seed % 3
            back < 9 -> total
            else -> (total * (0.35 + (seed / 255.0) * 0.75)).toInt().coerceAtMost(total)
        }
        date to DayRecord(date, schedule.name, total, done)
    } + (today to DayRecord(today, weekdays.name, weekdays.steps.size, 1))

    val ui = DayRoutineUi(
        loaded = true,
        today = todayView,
        schedules = schedules,
        grid = DayRoutineRules.grid(records, today),
        stats = DayRoutineRules.stats(records, today),
        use24Hour = true,
    )

    val history = ui.copy(picked = PickedDay(today.minusDays(2), records[today.minusDays(2)], listOf("Wake up", "Gym", "Work", "Lunch break", "Work")))

    val widgetData = LauncherWidgetData(routine = todayView)

    // ROUTINE_HOLIDAYS (1.38)
    private val diwali = RoutineHoliday(1, "Diwali", LocalDate.of(2026, 11, 8), LocalDate.of(2026, 11, 9))
    private val friday = RoutineHoliday(2, "", today.plusDays(1))
    private val christmas = RoutineHoliday(3, "Christmas break", LocalDate.of(2026, 12, 24), LocalDate.of(2026, 12, 31))
    private val republic = RoutineHoliday(4, "Republic Day", LocalDate.of(2027, 1, 26))
    private val offToday = RoutineHoliday(5, "Family wedding", today, today.plusDays(2))
    val holidays = listOf(diwali, friday, christmas, republic)

    /** The holidays past and upcoming (Friday off tomorrow). */
    val holidaysUi = ui.copy(holidays = holidays)

    /** Today is a holiday: the routine is blank; past holidays in the grid. */
    private val holidayRecords = records + listOf(diwali.start, diwali.end, today).associateWith { DayRecord(it, "", 0, 0) }
    val holidayToday = ui.copy(
        today = DayRoutineRules.dayView(today, schedules, holidays + offToday, emptyMap(), NOW),
        grid = DayRoutineRules.grid(holidayRecords, today, holidays = holidays + offToday),
        stats = DayRoutineRules.stats(holidayRecords, today),
        holidays = holidays + offToday,
        picked = PickedDay(diwali.start, holidayRecords[diwali.start], emptyList(), diwali),
    )

    val holidayWidgetData = LauncherWidgetData(routine = holidayToday.today)

    val homeItems = styled(WidgetStyle())

    /** The routine widget in [style], with a square to-do list under it in the same style. */
    fun styled(style: WidgetStyle, todo: Boolean = false) = listOfNotNull(
        HomeItem(1, GridPosition(page = 0, x = 0, y = 2, spanX = 4, spanY = 3), HomeItemContent.LauncherWidget(LauncherWidgetConfig(LauncherWidgetKind.DAY_ROUTINE, style = style))),
        if (todo) HomeItem(2, GridPosition(page = 0, x = 0, y = 5, spanX = 4, spanY = 1), HomeItemContent.LauncherWidget(LauncherWidgetConfig(LauncherWidgetKind.QUICK_ADD, style = style))) else null,
    )
}
