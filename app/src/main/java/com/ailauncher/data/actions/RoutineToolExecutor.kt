package com.ailauncher.data.actions

import android.content.Context
import android.text.format.DateFormat
import com.ailauncher.BuildConfig
import com.ailauncher.domain.action.ActionResult
import com.ailauncher.domain.action.ToolError
import com.ailauncher.domain.ai.RoutineAction
import com.ailauncher.domain.ai.ToolCommand
import com.ailauncher.domain.dayroutine.DayRoutineRepository
import com.ailauncher.domain.dayroutine.DayRoutineRules
import com.ailauncher.domain.dayroutine.DaySchedule
import com.ailauncher.domain.dayroutine.DayView
import com.ailauncher.domain.dayroutine.RoutineCards
import com.ailauncher.domain.dayroutine.RoutineChange
import com.ailauncher.domain.dayroutine.RoutineDays
import com.ailauncher.domain.dayroutine.RoutineEdit
import com.ailauncher.domain.dayroutine.RoutineEditOutcome
import com.ailauncher.domain.dayroutine.RoutineEdits
import com.ailauncher.domain.dayroutine.RoutineStep
import com.ailauncher.domain.repository.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ROUTINE_ASSISTANT (1.34): manage_routine, on the Daily routine the user keeps in AI Launcher.
 * Edits are saved through [DayRoutineRepository] like edits made on the routine screen, so its
 * reminders, the routine widget and today's progress follow; each save is read back.
 */
@Singleton
class RoutineToolExecutor @Inject constructor(
    @ApplicationContext private val context: Context,
    private val routines: DayRoutineRepository,
    private val settings: SettingsRepository,
) {
    suspend fun run(command: ToolCommand.ManageRoutine): ActionResult {
        if (!BuildConfig.ROUTINE_ASSISTANT || !BuildConfig.DAILY_ROUTINE) {
            return ActionResult.fail("That isn't in this version of the app.", ToolError.UNAVAILABLE)
        }
        val now = ZonedDateTime.now()
        val today = now.toLocalDate()
        val nowMinutes = now.hour * 60 + now.minute
        val use24Hour = settings.launcherSettings.first().use24HourClock ?: DateFormat.is24HourFormat(context)
        val schedules = routines.schedules()
        return when (command.action) {
            RoutineAction.SHOW -> show(command, schedules, today, nowMinutes, use24Hour)
            RoutineAction.MARK_DONE -> markDone(command, schedules, today, nowMinutes, use24Hour)
            RoutineAction.ADD_STEP -> edit(command, RoutineChange.ADD, schedules, today, nowMinutes, use24Hour)
            RoutineAction.CHANGE_STEP -> edit(command, RoutineChange.CHANGE, schedules, today, nowMinutes, use24Hour)
            RoutineAction.REMOVE_STEP -> edit(command, RoutineChange.REMOVE, schedules, today, nowMinutes, use24Hour)
        }
    }

    private suspend fun show(c: ToolCommand.ManageRoutine, schedules: List<DaySchedule>, today: LocalDate, nowMinutes: Int, use24Hour: Boolean): ActionResult {
        if (schedules.isEmpty()) {
            return ActionResult.ok(
                "Your Daily routine is empty. Say “add wake up at 6:30 am to my routine”, or open Daily routine to start from an example.",
                RoutineCards.data(emptyList(), use24Hour, status = "empty"),
                RoutineCards.display(emptyList()),
            )
        }
        val targets = RoutineEdits.targets(schedules, c.days, today)
        if (targets.isEmpty()) {
            val asked = c.days?.let(RoutineDays::phrase) ?: "today (${DayRoutineRules.dayName(today.dayOfWeek)})"
            val have = schedules.joinToString(", ") { "${it.name} (${DayRoutineRules.daysText(it.days)})" }
            return ActionResult.ok(
                "There's no routine for $asked. Your schedules: $have.",
                RoutineCards.data(schedules.map { it to null }, use24Hour, status = "no_schedule_for_day"),
                RoutineCards.display(emptyList()),
            )
        }
        val shown = targets.map { it to todayView(it, c, today, nowMinutes) }
        val first = shown.first()
        val message = when {
            shown.size > 1 -> "Your routine for ${c.days?.let(RoutineDays::phrase) ?: "today"}: ${RoutineEdits.names(targets)}"
            first.second != null -> "Today's routine (${first.first.name}): ${first.second!!.done} of ${first.second!!.total} done" +
                (first.second!!.next?.let { " · next ${it.step.title} at ${DayRoutineRules.timeText(it.step.startMinutes, use24Hour)}" } ?: "")
            else -> "${first.first.name} (${DayRoutineRules.daysText(first.first.days)}): ${first.first.steps.size} steps"
        }
        return ActionResult.ok(
            message,
            RoutineCards.data(shown, use24Hour),
            RoutineCards.display(shown.map { (schedule, view) -> RoutineCards.section(schedule, use24Hour, view) }),
        )
    }

    private suspend fun markDone(c: ToolCommand.ManageRoutine, schedules: List<DaySchedule>, today: LocalDate, nowMinutes: Int, use24Hour: Boolean): ActionResult {
        val days = c.days
        if (days != null && today.dayOfWeek !in days) return ActionResult.fail("Only today's steps can be ticked off.", ToolError.INVALID)
        val schedule = DayRoutineRules.scheduleFor(today, schedules)
            ?: return ActionResult.fail("There's no routine for today, so there's nothing to tick off.", ToolError.NOT_FOUND)
        val name = c.title.orEmpty()
        val step = RoutineEdits.step(schedule, name) ?: return ActionResult.fail(
            "There's no step called “$name” in today's routine (${schedule.name}).",
            ToolError.NOT_FOUND,
            "Say “show my routine” to see its steps.",
        )
        val before = routines.checks(today).first()
        if (step.id !in before) routines.setDone(today, step, done = true)
        val after = routines.checks(today).first()
        if (step.id !in after) return ActionResult.fail("“${step.title}” couldn't be ticked off. Try again in Daily routine.", ToolError.FAILED)
        val view = DayRoutineRules.dayView(today, schedule, after, nowMinutes)
        val message = if (step.id in before) "“${step.title}” is already ticked off today" else "Ticked off “${step.title}”: ${view.done} of ${view.total} done today"
        return ActionResult.ok(
            message,
            RoutineCards.data(listOf(schedule to view), use24Hour, status = "done"),
            RoutineCards.display(listOf(RoutineCards.section(schedule, use24Hour, view, changed = step))),
        )
    }

    private suspend fun edit(
        c: ToolCommand.ManageRoutine,
        change: RoutineChange,
        schedules: List<DaySchedule>,
        today: LocalDate,
        nowMinutes: Int,
        use24Hour: Boolean,
    ): ActionResult {
        val edit = RoutineEdit(change, c.days, c.title.orEmpty(), c.startMinutes, c.durationMinutes, c.newTitle)
        val save = when (val outcome = RoutineEdits.apply(edit, schedules, today, use24Hour)) {
            is RoutineEditOutcome.Problem -> return ActionResult.fail(outcome.message, if (outcome.notFound) ToolError.NOT_FOUND else ToolError.INVALID)
            is RoutineEditOutcome.Save -> outcome
        }
        val ids = save.schedules.map { schedule -> routines.save(schedule) }
        // Read back what was saved: the routine screen, its reminders and widget show the same.
        val stored = routines.schedules().associateBy { it.id }
        val saved = ids.mapNotNull(stored::get)
        if (saved.size != save.schedules.size || !saved.all { savedAsAsked(it, change, save.before, save.after) }) {
            return ActionResult.fail("The routine didn't save. Try again, or change it in Daily routine.", ToolError.FAILED)
        }
        val shown = saved.map { schedule -> schedule to todayView(schedule, c, today, nowMinutes) }
        val undo = RoutineCards.undo(change, save.before, save.after, saved.flatMap { it.days }.toSet())
        return ActionResult.ok(
            save.message,
            RoutineCards.data(shown, use24Hour, status = "saved"),
            RoutineCards.display(shown.map { (schedule, view) -> RoutineCards.section(schedule, use24Hour, view, changed = save.after) }, undo),
        )
    }

    private fun savedAsAsked(schedule: DaySchedule, change: RoutineChange, before: RoutineStep?, after: RoutineStep?): Boolean = when (change) {
        RoutineChange.REMOVE -> before != null &&
            schedule.steps.none { it.title == before.title && it.startMinutes == before.startMinutes && it.durationMinutes == before.durationMinutes }
        RoutineChange.ADD, RoutineChange.CHANGE -> after != null &&
            schedule.steps.any { it.title == after.title && it.startMinutes == after.startMinutes && it.durationMinutes == after.durationMinutes }
    }

    /** Today's ticks, when [schedule] is today's and the request was about today (or days including it). */
    private suspend fun todayView(schedule: DaySchedule, c: ToolCommand.ManageRoutine, today: LocalDate, nowMinutes: Int): DayView? {
        if (today.dayOfWeek !in schedule.days) return null
        if (c.days != null && today.dayOfWeek !in c.days) return null
        return DayRoutineRules.dayView(today, schedule, routines.checks(today).first(), nowMinutes)
    }
}
