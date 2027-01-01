package com.ailauncher.data.actions

import android.app.AlarmManager
import android.content.Context
import android.text.format.DateFormat
import com.ailauncher.BuildConfig
import com.ailauncher.domain.action.ActionResult
import com.ailauncher.domain.action.ToolError
import com.ailauncher.domain.assistant.AssistantCards
import com.ailauncher.domain.assistant.DailyAssistant
import com.ailauncher.domain.assistant.DayInputs
import com.ailauncher.domain.dayroutine.DayRoutineRepository
import com.ailauncher.domain.dayroutine.DayRoutineRules
import com.ailauncher.domain.repository.AppRepository
import com.ailauncher.domain.repository.PlannerRepository
import com.ailauncher.domain.repository.ReminderRepository
import com.ailauncher.domain.repository.SettingsRepository
import com.ailauncher.domain.repository.TodoRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton

/**
 * DAILY_ASSISTANT (1.21): plan_next_step and prepare_work_mode. Reads the user's day on the phone
 * (routine, calendar, planner, reminders, next alarm, to-dos, apps) and hands it to the pure
 * [DailyAssistant]; nothing leaves the device and nothing is changed.
 */
@Singleton
class DailyAssistantToolExecutor @Inject constructor(
    @ApplicationContext private val context: Context,
    private val agenda: AgendaProvider,
    private val planner: PlannerRepository,
    private val todos: TodoRepository,
    private val reminders: ReminderRepository,
    private val dayRoutines: DayRoutineRepository,
    private val apps: AppRepository,
    private val settings: SettingsRepository,
    private val deviceSettings: DeviceSettingsController,
) {
    suspend fun nextStep(): ActionResult {
        if (!BuildConfig.DAILY_ASSISTANT) return notInThisVersion()
        val day = day()
        val use24Hour = use24Hour()
        val step = DailyAssistant.nextStep(day, use24Hour)
        return ActionResult.ok(step.headline, AssistantCards.nextStepData(step, use24Hour), AssistantCards.nextStepDisplay(step, use24Hour))
    }

    suspend fun workMode(): ActionResult {
        if (!BuildConfig.DAILY_ASSISTANT) return notInThisVersion()
        val day = day()
        val use24Hour = use24Hour()
        val dnd = deviceSettings.doNotDisturbOn()
        val plan = DailyAssistant.workPlan(apps.apps.first(), day, use24Hour, dnd)
        return ActionResult.ok(plan.headline, AssistantCards.workData(plan, use24Hour, dnd), AssistantCards.workDisplay(plan, use24Hour, dnd))
    }

    private suspend fun day(): DayInputs = withContext(Dispatchers.IO) {
        val now = ZonedDateTime.now()
        val date = now.toLocalDate()
        val start = date.atStartOfDay(now.zone).toInstant().toEpochMilli()
        val end = date.plusDays(1).atStartOfDay(now.zone).toInstant().toEpochMilli()
        val routine = if (BuildConfig.DAILY_ROUTINE) {
            // ROUTINE_HOLIDAYS: nothing from the routine on a holiday.
            val schedule = DayRoutineRules.scheduleOn(date, dayRoutines.schedules(), dayRoutines.holidays())
            schedule?.let { DayRoutineRules.dayView(date, it, dayRoutines.checks(date).first(), DailyAssistant.minutesOf(now)) }
        } else {
            null
        }
        DayInputs(
            now = now,
            routine = routine,
            events = agenda.eventsOn(date),
            blocks = planner.blocksOn(date),
            reminders = reminders.remindersBetween(start, end),
            nextAlarmMillis = context.getSystemService(AlarmManager::class.java)?.nextAlarmClock?.triggerTime,
            todos = todos.all().filter { !it.completed },
        )
    }

    private suspend fun use24Hour(): Boolean = settings.launcherSettings.first().use24HourClock ?: DateFormat.is24HourFormat(context)

    private fun notInThisVersion() = ActionResult.fail("That isn't in this version of the app.", ToolError.UNAVAILABLE)
}
