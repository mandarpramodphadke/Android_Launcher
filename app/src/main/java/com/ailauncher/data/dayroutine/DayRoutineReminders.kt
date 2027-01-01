package com.ailauncher.data.dayroutine

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.annotation.RequiresPermission
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.ailauncher.BuildConfig
import com.ailauncher.R
import com.ailauncher.data.reminders.Notifications
import com.ailauncher.di.ApplicationScope
import com.ailauncher.domain.dayroutine.DayRoutineRepository
import com.ailauncher.domain.dayroutine.DayRoutineRules
import com.ailauncher.domain.dayroutine.DaySchedule
import com.ailauncher.domain.dayroutine.RoutineHoliday
import com.ailauncher.domain.dayroutine.RoutineStep
import com.ailauncher.domain.util.bestEffort
import com.ailauncher.presentation.MainActivity
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton

/*
 * DAILY_ROUTINE (1.16): a notification when each step starts, for the schedules where the user
 * turned it on. Only one alarm is set at a time (the next step); when it rings, the next one is
 * set. Nothing is armed when no schedule has reminders on.
 */

/** The next step that should ring, after [now], within a week. Pure, so it is tested. */
object DayRoutineAlarms {
    data class Next(val date: LocalDate, val step: RoutineStep, val atMillis: Long)

    /** ROUTINE_HOLIDAYS: nothing rings on a holiday; the search goes on past them (a holiday can be long). */
    fun next(schedules: List<DaySchedule>, now: ZonedDateTime, holidays: List<RoutineHoliday> = emptyList()): Next? {
        if (schedules.none { it.remind && it.steps.isNotEmpty() }) return null
        val nowMinutes = now.hour * 60 + now.minute
        val last = 7 + holidays.sumOf { it.days }.coerceAtMost(DayRoutineRules.MAX_HOLIDAY_DAYS.toLong() * 2).toInt()
        for (offset in 0..last) {
            val date = now.toLocalDate().plusDays(offset.toLong())
            val schedule = DayRoutineRules.scheduleOn(date, schedules, holidays)?.takeIf { it.remind } ?: continue
            val step = schedule.steps.sortedBy { it.startMinutes }.firstOrNull { offset > 0 || it.startMinutes > nowMinutes } ?: continue
            val at = date.atStartOfDay(now.zone).plusMinutes(step.startMinutes.toLong())
            return Next(date, step, at.toInstant().toEpochMilli())
        }
        return null
    }
}

@Singleton
class DayRoutineReminders @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: DayRoutineRepository,
) {
    private var started = false

    /** Keeps the next alarm in step with the schedules (called once, from the Application). */
    fun start(scope: CoroutineScope) {
        if (!BuildConfig.DAILY_ROUTINE || started) return
        started = true
        createChannel(context)
        scope.launch {
            fun timing(list: List<DaySchedule>) = list.map { s -> Triple(s.days, s.remind, s.steps.map { it.id to it.startMinutes }) }
            combine(repository.schedules, repository.holidays) { list, holidays -> list to holidays }
                .distinctUntilChanged { a, b -> timing(a.first) == timing(b.first) && a.second == b.second }
                .collect { (list, holidays) -> arm(list, holidays) }
        }
    }

    suspend fun rearm() = arm(repository.schedules(), repository.holidays())

    private fun arm(schedules: List<DaySchedule>, holidays: List<RoutineHoliday>) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val operation = pending(null)
        alarms.cancel(operation)
        val next = DayRoutineAlarms.next(schedules, ZonedDateTime.now(), holidays) ?: return
        val intent = pending(next)
        try {
            val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()
            if (exact) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.atMillis, intent) else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.atMillis, intent)
        } catch (_: SecurityException) {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.atMillis, intent)
        }
    }

    private fun pending(next: DayRoutineAlarms.Next?): PendingIntent = PendingIntent.getBroadcast(
        context,
        ALARM_REQUEST,
        Intent(context, DayRoutineAlarmReceiver::class.java).apply {
            next?.let {
                putExtra(EXTRA_DAY, it.date.toEpochDay())
                putExtra(EXTRA_STEP, it.step.id)
            }
        },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    companion object {
        const val CHANNEL = "daily_routine"
        const val EXTRA_DAY = "com.ailauncher.extra.ROUTINE_DAY"
        const val EXTRA_STEP = "com.ailauncher.extra.ROUTINE_STEP"
        const val ACTION_DONE = "com.ailauncher.action.ROUTINE_STEP_DONE"
        private const val ALARM_REQUEST = 46_000
        private const val NOTE_ID = 46_001

        fun createChannel(context: Context) {
            context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
                NotificationChannel(CHANNEL, context.getString(R.string.channel_daily_routine_name), NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = context.getString(R.string.channel_daily_routine_description) },
            )
        }

        /** "7:00 · Gym" with a Done button; tapping it opens AI Launcher. */
        @SuppressLint("MissingPermission")
        fun notify(context: Context, date: LocalDate, step: RoutineStep) {
            if (!Notifications.canPost(context)) return
            val done = PendingIntent.getBroadcast(
                context,
                NOTE_ID,
                Intent(context, DayRoutineActionReceiver::class.java).setAction(ACTION_DONE).putExtra(EXTRA_DAY, date.toEpochDay()).putExtra(EXTRA_STEP, step.id),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val open = PendingIntent.getActivity(
                context,
                NOTE_ID,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val time = DayRoutineRules.timeText(step.startMinutes, use24Hour = true)
            val until = if (step.durationMinutes > 0) " – " + DayRoutineRules.timeText(step.endMinutes, use24Hour = true) else ""
            val notification = NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_sparkle)
                .setContentTitle(step.title)
                .setContentText("$time$until · your daily routine")
                .setContentIntent(open)
                .addAction(0, "Done", done)
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .build()
            post(context, notification)
        }

        @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
        private fun post(context: Context, notification: android.app.Notification) {
            bestEffort { NotificationManagerCompat.from(context).notify(NOTE_ID, notification) }
        }

        fun cancelNotification(context: Context) = NotificationManagerCompat.from(context).cancel(NOTE_ID)
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface DayRoutineEntryPoint {
    fun dayRoutineRepository(): DayRoutineRepository
    fun dayRoutineReminders(): DayRoutineReminders

    @ApplicationScope
    fun appScope(): CoroutineScope
}

/** The next step's alarm: notify, then set the one after. */
class DayRoutineAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!BuildConfig.DAILY_ROUTINE) return
        val entry = EntryPointAccessors.fromApplication(context.applicationContext, DayRoutineEntryPoint::class.java)
        val pending = goAsync()
        entry.appScope().launch {
            try {
                val day = intent.getLongExtra(DayRoutineReminders.EXTRA_DAY, Long.MIN_VALUE)
                val stepId = intent.getLongExtra(DayRoutineReminders.EXTRA_STEP, -1)
                val date = LocalDate.ofEpochDay(day.takeIf { it != Long.MIN_VALUE } ?: LocalDate.now().toEpochDay())
                val repository = entry.dayRoutineRepository()
                // ROUTINE_HOLIDAYS: a holiday added after the alarm was set keeps it quiet.
                val step = DayRoutineRules.scheduleOn(date, repository.schedules(), repository.holidays())?.takeIf { it.remind }?.steps?.firstOrNull { it.id == stepId }
                if (step != null) DayRoutineReminders.notify(context, date, step)
                entry.dayRoutineReminders().rearm()
            } finally {
                pending.finish()
            }
        }
    }
}

/** "Done" on a step's notification. */
class DayRoutineActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!BuildConfig.DAILY_ROUTINE || intent.action != DayRoutineReminders.ACTION_DONE) return
        val entry = EntryPointAccessors.fromApplication(context.applicationContext, DayRoutineEntryPoint::class.java)
        val pending = goAsync()
        entry.appScope().launch {
            try {
                val date = LocalDate.ofEpochDay(intent.getLongExtra(DayRoutineReminders.EXTRA_DAY, LocalDate.now().toEpochDay()))
                val stepId = intent.getLongExtra(DayRoutineReminders.EXTRA_STEP, -1)
                val step = entry.dayRoutineRepository().schedules().flatMap { it.steps }.firstOrNull { it.id == stepId }
                if (step != null) entry.dayRoutineRepository().setDone(date, step, done = true)
                DayRoutineReminders.cancelNotification(context)
            } finally {
                pending.finish()
            }
        }
    }
}
