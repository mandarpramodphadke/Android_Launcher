package com.ailauncher.presentation.home

import com.ailauncher.domain.dayroutine.DaySchedule
import com.ailauncher.domain.dayroutine.DayView
import com.ailauncher.domain.dayroutine.RoutineStep
import com.ailauncher.domain.dayroutine.StepState
import com.ailauncher.domain.dayroutine.StepView
import com.ailauncher.domain.model.HomeLayout
import com.ailauncher.domain.model.HomePart
import com.ailauncher.domain.model.LauncherSettings
import com.ailauncher.domain.model.PlannerBlock
import com.ailauncher.domain.model.UpcomingEvent
import com.ailauncher.presentation.TechFixture
import com.google.common.truth.Truth.assertThat
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import org.junit.Test

class HomePartsTest {

    private val now = ZonedDateTime.of(2026, 12, 10, 9, 0, 0, 0, ZoneId.of("UTC")) // a Thursday
    private val millis = now.toInstant().toEpochMilli()

    private fun day(vararg steps: Pair<RoutineStep, StepState>) = DayView(
        date = now.toLocalDate(),
        schedule = DaySchedule(name = "Weekdays", days = setOf(DayOfWeek.THURSDAY)),
        steps = steps.map { (step, state) -> StepView(step, state) },
    )

    private fun agenda(
        routine: DayView? = null,
        block: PlannerBlock? = null,
        upcoming: UpcomingEvent? = null,
        open: Int = 0,
        urgent: Int = 0,
        use24Hour: Boolean = true,
    ) = agendaItems(routine, block, upcoming, open, urgent, now, use24Hour, Locale.US)

    @Test
    fun todayShowsTheRoutineStepNowThenPlansAlarmsAndToDos() {
        val routine = day(
            RoutineStep(title = "Wake up", startMinutes = 7 * 60) to StepState.DONE,
            RoutineStep(title = "Gym", startMinutes = 8 * 60 + 30, durationMinutes = 60) to StepState.NOW,
            RoutineStep(title = "Work", startMinutes = 10 * 60) to StepState.NEXT,
        )
        val block = PlannerBlock(1, now.toLocalDate(), 11 * 60, 30, "Review", linkedTodoId = null, completed = false)
        val alarm = UpcomingEvent(UpcomingEvent.Kind.ALARM, "Call", millis + 3 * 3_600_000)
        val items = agenda(routine, block, alarm, open = 4, urgent = 1)

        assertThat(items.map { it.label }).containsExactly("Now", "Plan", "Alarm", "To-dos").inOrder()
        assertThat(items[0].text).isEqualTo("Gym · until 09:30")
        assertThat(items[0].target).isEqualTo(AgendaTarget.ROUTINE)
        assertThat(items[1].text).isEqualTo("Review · 11:00")
        assertThat(items[2].text).isEqualTo("Call · 12:00")
        assertThat(items[2].target).isEqualTo(AgendaTarget.CLOCK)
        assertThat(items[3].text).isEqualTo("4 open · 1 urgent")
        assertThat(items[3].target).isEqualTo(AgendaTarget.TODOS)
    }

    @Test
    fun theRoutineSaysWhatIsNextOrThatTheDayIsDone() {
        val next = day(RoutineStep(title = "Study", startMinutes = 18 * 60) to StepState.NEXT)
        assertThat(agenda(next).single()).isEqualTo(AgendaItem("Next", "Study · 18:00", AgendaTarget.ROUTINE))
        assertThat(agenda(next, use24Hour = false).single().text).isEqualTo("Study · 6:00 PM")

        val done = day(
            RoutineStep(title = "Wake up", startMinutes = 7 * 60) to StepState.DONE,
            RoutineStep(title = "Bed", startMinutes = 23 * 60) to StepState.DONE,
        )
        assertThat(agenda(done).single()).isEqualTo(AgendaItem("Routine", "All 2 steps done", AgendaTarget.ROUTINE))

        // A step that runs to midnight ends at 00:00, not 23:00.
        val late = day(RoutineStep(title = "Night shift", startMinutes = 22 * 60, durationMinutes = 120) to StepState.NOW)
        assertThat(agenda(late).single().text).isEqualTo("Night shift · until 00:00")
    }

    @Test
    fun theExpandedUpNextAlsoShowsTheNextStepAndTheRoutinesProgress() {
        val routine = day(
            RoutineStep(title = "Wake up", startMinutes = 7 * 60) to StepState.DONE,
            RoutineStep(title = "Gym", startMinutes = 8 * 60 + 30, durationMinutes = 60) to StepState.NOW,
            RoutineStep(title = "Work", startMinutes = 10 * 60) to StepState.NEXT,
        )
        val detailed = agendaItems(routine, null, null, 2, 0, now, true, Locale.US, detailed = true)
        assertThat(detailed.map { it.label }).containsExactly("Now", "Next", "Routine", "To-dos").inOrder()
        assertThat(detailed[1].text).isEqualTo("Work · 10:00")
        assertThat(detailed[2].text).isEqualTo("1 of 3 steps done")
        // Not detailed: as before. A finished day doesn't repeat its count.
        assertThat(agenda(routine, open = 2).map { it.label }).containsExactly("Now", "To-dos").inOrder()
        val done = day(RoutineStep(title = "Wake up", startMinutes = 7 * 60) to StepState.DONE)
        assertThat(agendaItems(done, null, null, 0, 0, now, true, Locale.US, detailed = true).single().text).isEqualTo("1 step done")
    }

    @Test
    fun laterRemindersSayTheDayAndPastOnesAreLeftOut() {
        val tomorrow = UpcomingEvent(UpcomingEvent.Kind.REMINDER, "Dentist", now.plusDays(1).withHour(8).toInstant().toEpochMilli())
        assertThat(agenda(upcoming = tomorrow).single()).isEqualTo(AgendaItem("Reminder", "Dentist · tomorrow 08:00", AgendaTarget.CLOCK))

        val saturday = UpcomingEvent(UpcomingEvent.Kind.ALARM, "Hike", now.plusDays(2).withHour(6).toInstant().toEpochMilli())
        assertThat(agenda(upcoming = saturday).single().text).isEqualTo("Hike · Sat 06:00")

        val past = UpcomingEvent(UpcomingEvent.Kind.ALARM, "Earlier", millis - 60_000)
        assertThat(agenda(upcoming = past).single().label).isEqualTo("Today")
    }

    @Test
    fun anEmptyDayInvitesToPlan() {
        assertThat(agenda()).containsExactly(AgendaItem("Today", "Nothing planned yet", AgendaTarget.PLANNER))
        assertThat(agenda(open = 2).single().text).isEqualTo("2 open")
        // A day without a schedule adds nothing for the routine.
        assertThat(agenda(DayView(now.toLocalDate(), null, emptyList())).single().label).isEqualTo("Today")
    }

    @Test
    fun theReadoutHasFourBarsAndSaysWhatItCannotRead() {
        val read = readings(TechFixture.glance)
        assertThat(read.map { it.name }).containsExactly("CPU", "RAM", "BAT", "DISK").inOrder()
        assertThat(read.map { it.value }).containsExactly("38%", "71%", "64%", "88%").inOrder()
        assertThat(read[0].fill).isWithin(0.001f).of(0.38f)

        val unknown = readings(TechFixture.glance.copy(cpuPercent = null, batteryPercent = null, storageUsedPercent = null))
        assertThat(unknown.map { it.value }).containsExactly("—", "71%", "—", "—").inOrder()
        assertThat(unknown.map { it.fill }.filterNotNull()).hasSize(1)
        assertThat(readings(TechFixture.glance.copy(charging = true))[2].value).isEqualTo("64%+")
    }

    @Test
    fun newLayoutsAndPartsStayOutOfVersionsWithoutThem() {
        val technical = LauncherSettings(homeLayout = HomeLayout.TECHNICAL)
        assertThat(technical.homeLayoutIn(extended = true)).isEqualTo(HomeLayout.TECHNICAL)
        assertThat(technical.visibleHomeParts(extended = true)).containsExactly(HomePart.SYSTEM_READOUT, HomePart.PAGE_INDICATOR)
        // Without DRAWER_STYLES (e.g. a profile from the full app imported into the Play app): Standard.
        assertThat(technical.homeLayoutIn(extended = false)).isEqualTo(HomeLayout.STANDARD)
        assertThat(technical.visibleHomeParts(extended = false)).isEqualTo(HomeLayout.STANDARD.parts)

        val chosen = LauncherSettings(homeParts = setOf(HomePart.AGENDA, HomePart.CHIPS))
        assertThat(chosen.visibleHomeParts(extended = true)).containsExactly(HomePart.AGENDA, HomePart.CHIPS)
        assertThat(chosen.visibleHomeParts(extended = false)).containsExactly(HomePart.CHIPS)

        HomeLayout.entries.filterNot { it.extended }.forEach { layout ->
            assertThat(layout.parts.none { it.extended }).isTrue()
            assertThat(LauncherSettings(homeLayout = layout).homeLayoutIn(extended = false)).isEqualTo(layout)
        }
    }
}
