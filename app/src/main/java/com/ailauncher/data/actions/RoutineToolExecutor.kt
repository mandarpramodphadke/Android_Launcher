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
import com.ailauncher.domain.dayroutine.OrganizeOutcome
import com.ailauncher.domain.dayroutine.RoutineCards
import com.ailauncher.domain.dayroutine.RoutineChange
import com.ailauncher.domain.dayroutine.RoutineDays
import com.ailauncher.domain.dayroutine.RoutineEdit
import com.ailauncher.domain.dayroutine.RoutineEditOutcome
import com.ailauncher.domain.dayroutine.RoutineEdits
import com.ailauncher.domain.dayroutine.RoutineHoliday
import com.ailauncher.domain.dayroutine.RoutineOrganizer
import com.ailauncher.domain.dayroutine.RoutineStep
import com.ailauncher.domain.repository.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters
import java.util.Locale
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
        if (command.action.holiday && !BuildConfig.ROUTINE_HOLIDAYS) {
            return ActionResult.fail("That isn't in this version of the app.", ToolError.UNAVAILABLE)
        }
        val schedules = routines.schedules()
        return when (command.action) {
            RoutineAction.SHOW -> show(command, schedules, today, nowMinutes, use24Hour)
            RoutineAction.MARK_DONE -> markDone(command, schedules, today, nowMinutes, use24Hour)
            RoutineAction.ADD_HOLIDAY -> addHoliday(command, schedules, today)
            RoutineAction.REMOVE_HOLIDAY -> removeHoliday(command, schedules, today)
            RoutineAction.SHOW_HOLIDAYS -> showHolidays(today)
            RoutineAction.ADD_STEP -> edit(command, RoutineChange.ADD, schedules, today, nowMinutes, use24Hour)
            RoutineAction.CHANGE_STEP -> edit(command, RoutineChange.CHANGE, schedules, today, nowMinutes, use24Hour)
            RoutineAction.REMOVE_STEP -> edit(command, RoutineChange.REMOVE, schedules, today, nowMinutes, use24Hour)
            RoutineAction.ORGANIZE -> organize(command, schedules, today, use24Hour)
            RoutineAction.APPLY_ORGANIZE -> applyOrganized(command, schedules, today, nowMinutes, use24Hour)
            RoutineAction.UNDO_ORGANIZE -> undoOrganized(schedules, use24Hour)
        }
    }

    /** 1.35: schedules as they were ([before]; null: made by organizing) and as organized ([after]). */
    private data class Organized(val before: List<DaySchedule?>, val after: List<DaySchedule>)

    /** The organized routine on screen, waiting for Apply. */
    @Volatile
    private var preview: Organized? = null

    /** The organized routine last saved, for Undo. */
    @Volatile
    private var applied: Organized? = null

    /**
     * ORGANIZE: works out the organized routine and shows it with what changed; nothing is saved
     * until Apply. Without a wake-up and bedtime (in the routine or the request), it asks for them.
     */
    private fun organize(c: ToolCommand.ManageRoutine, schedules: List<DaySchedule>, today: LocalDate, use24Hour: Boolean): ActionResult {
        preview = null
        val existing = RoutineEdits.targets(schedules, c.days, today)
        val targets = existing.ifEmpty {
            if (schedules.size >= DayRoutineRules.MAX_SCHEDULES) {
                return ActionResult.fail("You have ${DayRoutineRules.MAX_SCHEDULES} schedules already. Say which one to organize.", ToolError.INVALID)
            }
            listOf(
                RoutineEdits.newSchedule(c.days, schedules, today)
                    ?: return ActionResult.fail("Every day already has a schedule. Say which one to organize, e.g. “organize my weekday routine”.", ToolError.INVALID),
            )
        }
        val outcomes = targets.map { RoutineOrganizer.organize(it, c.wakeMinutes, c.bedMinutes, use24Hour) }
        outcomes.firstNotNullOfOrNull { it as? OrganizeOutcome.Problem }?.let { return ActionResult.fail(it.message, ToolError.INVALID) }
        outcomes.firstNotNullOfOrNull { it as? OrganizeOutcome.NeedsWindow }?.let { ask ->
            val missing = when {
                ask.wake == null && ask.bed == null -> "a wake-up time or a bedtime"
                ask.wake == null -> "a wake-up time"
                else -> "a bedtime"
            }
            val question = "What time does your day start and end?"
            val name = if (ask.schedule.id == 0L) "Your routine" else "Your ${ask.schedule.name} routine"
            return ActionResult.ok(
                "$name has no $missing yet.",
                RoutineCards.data(targets.map { it to null }, use24Hour, status = RoutineCards.STATUS_ASK, notes = listOf("Ask the user: $question")),
                RoutineCards.display(
                    sections = targets.filter { it.steps.isNotEmpty() }.map { RoutineCards.section(it, use24Hour) },
                    ask = question,
                    replies = RoutineCards.dayWindowReplies(c.days, ask.wake, ask.bed),
                ),
            )
        }
        val organized = outcomes.map { it as OrganizeOutcome.Organized }
        organized.firstNotNullOfOrNull { DayRoutineRules.problem(it.schedule, schedules) }?.let { return ActionResult.fail(it, ToolError.INVALID) }
        val notes = organized.flatMap { result ->
            if (organized.size > 1) result.notes.map { "${result.schedule.name}: $it" } else result.notes
        }
        val sections = organized.map { RoutineCards.section(it.schedule, use24Hour, marked = it.changed) }
        if (notes.isEmpty()) {
            return ActionResult.ok(
                "${RoutineEdits.names(targets)} already has every regular step, with no overlaps or idle time. Nothing to change.",
                RoutineCards.data(organized.map { it.schedule to null }, use24Hour, status = "already_organized"),
                RoutineCards.display(sections),
            )
        }
        preview = Organized(existing.ifEmpty { listOf(null) }, organized.map { it.schedule })
        val count = notes.size
        return ActionResult.ok(
            "Here is ${RoutineEdits.names(organized.map { it.schedule })} organized ($count ${if (count == 1) "change" else "changes"}). Nothing is saved until you tap Apply.",
            RoutineCards.data(organized.map { it.schedule to null }, use24Hour, status = RoutineCards.STATUS_PREVIEW, notes = notes),
            RoutineCards.display(sections, notes = notes, apply = RoutineCards.APPLY_REQUEST),
        )
    }

    /** APPLY_ORGANIZE: saves the organized routine that was shown, if the routine hasn't changed since. */
    private suspend fun applyOrganized(c: ToolCommand.ManageRoutine, schedules: List<DaySchedule>, today: LocalDate, nowMinutes: Int, use24Hour: Boolean): ActionResult {
        val shown = preview ?: return ActionResult.fail("There's no organized routine waiting. Say “organize my routine” first.", ToolError.NOT_FOUND)
        val current = schedules.associateBy { it.id }
        val unchanged = shown.before.all { before -> before == null || current[before.id]?.let { same(it, before) } == true }
        if (!unchanged) {
            preview = null
            return ActionResult.fail("Your routine changed after it was organized. Say “organize my routine” again.", ToolError.INVALID)
        }
        val ids = shown.after.map { routines.save(it) }
        val stored = routines.schedules().associateBy { it.id }
        val saved = ids.mapNotNull(stored::get)
        if (saved.size != shown.after.size || saved.zip(shown.after).any { (s, a) -> !same(s, a) }) {
            return ActionResult.fail("The routine didn't save. Try again, or change it in Daily routine.", ToolError.FAILED)
        }
        preview = null
        applied = Organized(shown.before, saved)
        val views = saved.map { schedule -> schedule to todayView(schedule, c, today, nowMinutes) }
        return ActionResult.ok(
            "Saved: ${RoutineEdits.names(saved)} is organized",
            RoutineCards.data(views, use24Hour, status = "saved"),
            RoutineCards.display(views.map { (schedule, view) -> RoutineCards.section(schedule, use24Hour, view) }, undo = RoutineCards.UNDO_ORGANIZE_REQUEST),
        )
    }

    /** UNDO_ORGANIZE: puts back the routine as it was, if nothing changed after organizing. */
    private suspend fun undoOrganized(schedules: List<DaySchedule>, use24Hour: Boolean): ActionResult {
        val last = applied ?: return ActionResult.fail("There's nothing to undo. Change steps in Daily routine instead.", ToolError.NOT_FOUND)
        val current = schedules.associateBy { it.id }
        if (!last.after.all { after -> current[after.id]?.let { same(it, after) } == true }) {
            applied = null
            return ActionResult.fail("Your routine changed after it was organized, so undoing would lose those changes. Change it in Daily routine.", ToolError.INVALID)
        }
        last.before.zip(last.after).forEach { (before, after) -> if (before == null) routines.delete(after.id) else routines.save(before) }
        applied = null
        val restored = routines.schedules().let { all -> last.before.filterNotNull().mapNotNull { b -> all.firstOrNull { it.id == b.id } } }
        if (restored.size != last.before.count { it != null } || restored.zip(last.before.filterNotNull()).any { (r, b) -> !same(r, b) }) {
            return ActionResult.fail("The routine couldn't be put back. Check it in Daily routine.", ToolError.FAILED)
        }
        val message = if (restored.isEmpty()) "Undone: the schedule made by organizing is deleted" else "Undone: ${RoutineEdits.names(restored)} is back as it was"
        return ActionResult.ok(
            message,
            RoutineCards.data(restored.map { it to null }, use24Hour, status = "restored"),
            RoutineCards.display(restored.map { RoutineCards.section(it, use24Hour) }),
        )
    }

    /** The same name, days and steps (names, kinds, times and lengths; not ids). */
    private fun same(a: DaySchedule, b: DaySchedule): Boolean {
        fun steps(s: DaySchedule) = DayRoutineRules.sorted(s.steps).map { listOf(it.title.trim(), it.kind, it.startMinutes, it.durationMinutes) }
        return a.name.trim() == b.name.trim() && a.days == b.days && steps(a) == steps(b)
    }

    private suspend fun show(c: ToolCommand.ManageRoutine, schedules: List<DaySchedule>, today: LocalDate, nowMinutes: Int, use24Hour: Boolean): ActionResult {
        if (schedules.isEmpty()) {
            return ActionResult.ok(
                "Your Daily routine is empty. Say “add wake up at 6:30 am to my routine”, or open Daily routine to start from an example.",
                RoutineCards.data(emptyList(), use24Hour, status = "empty"),
                RoutineCards.display(emptyList()),
            )
        }
        // ROUTINE_HOLIDAYS: a holiday on the day asked about (today, or the next such weekday) leaves it blank.
        val holidays = routines.holidays()
        val day = when {
            c.days == null -> today
            c.days.size == 1 -> today.with(TemporalAdjusters.nextOrSame(c.days.single()))
            else -> null
        }
        day?.let { DayRoutineRules.holidayOn(it, holidays) }?.let { holiday ->
            val which = if (day == today) "Today" else DayRoutineRules.datesText(RoutineHoliday(start = day, end = day), today)
            val skipped = DayRoutineRules.scheduleFor(day, schedules)
            val message = "$which is a holiday (${holiday.label}), so your routine is blank" + (if (day == today) " today" else " that day") +
                (skipped?.let { ": no ${it.name} steps and no reminders." } ?: ".")
            return ActionResult.ok(
                message,
                RoutineCards.holidayData(listOf(holiday), today, status = "holiday", message = message),
                RoutineCards.display(emptyList(), holidays = listOf(RoutineCards.holiday(holiday, today)), holidaysTitle = "$which is a holiday"),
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
        DayRoutineRules.holidayOn(today, routines.holidays())?.let { holiday ->
            return ActionResult.fail("Today is a holiday (${holiday.label}), so there's nothing to tick off.", ToolError.INVALID)
        }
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

    // ------------------------------------------------------------------------------- holidays

    /** ADD_HOLIDAY: saves it and reads it back; days already a holiday are said, not an error. */
    private suspend fun addHoliday(c: ToolCommand.ManageRoutine, schedules: List<DaySchedule>, today: LocalDate): ActionResult {
        val start = c.holidayStart ?: return ActionResult.fail("Which day is the holiday?", ToolError.INVALID)
        val holiday = RoutineHoliday(name = c.title.orEmpty().trim(), start = start, end = maxOf(start, c.holidayEnd ?: start))
        val existing = routines.holidays()
        val covering = existing.firstOrNull { !holiday.start.isBefore(it.start) && !holiday.end.isAfter(it.end) }
        if (covering != null) {
            val message = DayRoutineRules.alreadyText(holiday, covering, today)
            return ActionResult.ok(
                message,
                RoutineCards.holidayData(listOf(covering), today, status = "already_holiday", message = message),
                RoutineCards.display(emptyList(), holidays = listOf(RoutineCards.holiday(covering, today))),
            )
        }
        DayRoutineRules.holidayProblem(holiday, existing, today)?.let { return ActionResult.fail(it, ToolError.INVALID) }
        val id = routines.saveHoliday(holiday)
        val saved = routines.holidays().firstOrNull { it.id == id && it.start == holiday.start && it.end == holiday.end }
            ?: return ActionResult.fail("The holiday didn't save. Try again, or add it in Daily routine.", ToolError.FAILED)
        val dates = DayRoutineRules.datesText(saved, today)
        val one = saved.days == 1L
        val skipped = generateSequence(saved.start) { it.plusDays(1) }.takeWhile { !it.isAfter(saved.end) }
            .mapNotNull { DayRoutineRules.scheduleFor(it, schedules)?.name }.distinct().toList()
        val named = if (saved.name.isBlank()) "" else " (${saved.name})"
        val message = "$dates ${if (one) "is now a holiday" else "are now holidays"}$named: your routine is blank " +
            (if (one) "that day" else "on those days") +
            (if (skipped.isEmpty()) "." else ", with no ${skipped.joinToString(" or ")} steps and no reminders.")
        return ActionResult.ok(
            message,
            RoutineCards.holidayData(listOf(saved), today, status = "holiday_added", message = message),
            RoutineCards.display(
                emptyList(),
                undo = RoutineCards.undoHoliday(saved, today),
                holidays = listOf(RoutineCards.holiday(saved, today, changed = true)),
            ),
        )
    }

    /**
     * REMOVE_HOLIDAY: the days asked about stop being holidays (a longer holiday around them is
     * shortened or split); or the holiday named; or the only upcoming one. Read back after.
     */
    private suspend fun removeHoliday(c: ToolCommand.ManageRoutine, schedules: List<DaySchedule>, today: LocalDate): ActionResult {
        val all = routines.holidays()
        if (all.isEmpty()) return ActionResult.fail("You have no holidays in your Daily routine.", ToolError.NOT_FOUND)
        val start = c.holidayStart
        val (from, to) = when {
            start != null -> start to maxOf(start, c.holidayEnd ?: start)
            else -> {
                val name = c.title?.trim()?.lowercase(Locale.ROOT)
                val upcoming = DayRoutineRules.upcoming(all, today)
                val match = if (name.isNullOrEmpty()) {
                    upcoming.singleOrNull()
                } else {
                    (upcoming + DayRoutineRules.past(all, today)).firstOrNull { it.label.lowercase(Locale.ROOT) == name }
                        ?: upcoming.firstOrNull { name in it.label.lowercase(Locale.ROOT) }
                }
                if (match == null) {
                    val list = upcoming.take(5).joinToString("; ") { "${it.label} (${DayRoutineRules.datesText(it, today)})" }
                    val ask = if (name.isNullOrEmpty()) "Which holiday?" else "There's no holiday called “${c.title}”."
                    return ActionResult.fail(
                        if (list.isEmpty()) "$ask You have no upcoming holidays." else "$ask Your upcoming holidays: $list.",
                        ToolError.NOT_FOUND,
                        "Say the day, e.g. “remove the holiday on Friday”.",
                    )
                }
                match.start to match.end
            }
        }
        val asked = RoutineHoliday(start = from, end = to)
        val cut = DayRoutineRules.cut(all, from, to)
        if (cut.isEmpty) {
            val dates = DayRoutineRules.datesText(asked, today)
            return ActionResult.fail("$dates ${if (asked.days == 1L) "isn't a holiday" else "aren't holidays"}.", ToolError.NOT_FOUND)
        }
        // What is taken out, for Undo: the asked days within each holiday, with its name.
        val removed = all.filter { !it.end.isBefore(from) && !it.start.isAfter(to) }
            .map { it.copy(id = 0, start = maxOf(it.start, from), end = minOf(it.end, to)) }
        cut.delete.forEach { routines.deleteHoliday(it.id) }
        cut.save.forEach { routines.saveHoliday(it) }
        val after = routines.holidays()
        if (after.any { !it.end.isBefore(from) && !it.start.isAfter(to) }) {
            return ActionResult.fail("The holiday couldn't be removed. Try again in Daily routine.", ToolError.FAILED)
        }
        val dates = DayRoutineRules.datesText(asked, today)
        val back = generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(to) }
            .mapNotNull { DayRoutineRules.scheduleFor(it, schedules)?.name }.distinct().toList()
        val message = "$dates ${if (asked.days == 1L) "is no longer a holiday" else "are no longer holidays"}" +
            (if (back.isEmpty()) "." else ": your ${back.joinToString(" and ")} routine is back.")
        return ActionResult.ok(
            message,
            RoutineCards.holidayData(removed, today, status = "holiday_removed", message = message),
            RoutineCards.display(
                emptyList(),
                undo = removed.singleOrNull()?.let { RoutineCards.undoRemovedHoliday(it, today) },
                holidays = DayRoutineRules.upcoming(after, today).take(MAX_HOLIDAYS_SHOWN).map { RoutineCards.holiday(it, today) },
                holidaysTitle = if (DayRoutineRules.upcoming(after, today).isEmpty()) "No upcoming holidays" else "Upcoming holidays",
            ),
        )
    }

    /** SHOW_HOLIDAYS: the upcoming ones, soonest first. */
    private suspend fun showHolidays(today: LocalDate): ActionResult {
        val upcoming = DayRoutineRules.upcoming(routines.holidays(), today)
        if (upcoming.isEmpty()) {
            val message = "You have no upcoming holidays. Say “mark 26 January as a holiday”, or add one in Daily routine."
            return ActionResult.ok(
                message,
                RoutineCards.holidayData(emptyList(), today, status = "no_holidays"),
                RoutineCards.display(emptyList(), holidaysTitle = "No upcoming holidays"),
            )
        }
        val next = upcoming.first()
        val count = upcoming.size
        val message = "You have $count upcoming ${if (count == 1) "holiday" else "holidays"}. " +
            "Next: ${next.label}, ${DayRoutineRules.datesText(next, today)}" + (DayRoutineRules.whenText(next, today)?.let { " ($it)" } ?: "") + "."
        return ActionResult.ok(
            message,
            RoutineCards.holidayData(upcoming, today, status = "holidays"),
            RoutineCards.display(
                emptyList(),
                holidays = upcoming.take(MAX_HOLIDAYS_SHOWN).map { RoutineCards.holiday(it, today) },
                holidaysTitle = if (count > MAX_HOLIDAYS_SHOWN) "Upcoming holidays (first $MAX_HOLIDAYS_SHOWN of $count)" else "Upcoming holidays",
            ),
        )
    }

    /** Today's ticks, when [schedule] is today's and the request was about today (or days including it). */
    private suspend fun todayView(schedule: DaySchedule, c: ToolCommand.ManageRoutine, today: LocalDate, nowMinutes: Int): DayView? {
        if (today.dayOfWeek !in schedule.days) return null
        if (c.days != null && today.dayOfWeek !in c.days) return null
        return DayRoutineRules.dayView(today, schedule, routines.checks(today).first(), nowMinutes)
    }

    private companion object {
        /** Holidays listed on a chat card at most. */
        const val MAX_HOLIDAYS_SHOWN = 10
    }
}
