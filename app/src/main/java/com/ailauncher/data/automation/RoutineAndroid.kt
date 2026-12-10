package com.ailauncher.data.automation

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.UiModeManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.ailauncher.BuildConfig
import com.ailauncher.R
import com.ailauncher.data.actions.DeviceSettingsController
import com.ailauncher.data.reminders.CalendarDataSource
import com.ailauncher.data.reminders.Notifications
import com.ailauncher.di.ApplicationScope
import com.ailauncher.domain.action.LauncherDestination
import com.ailauncher.domain.action.LauncherNavigator
import com.ailauncher.domain.ai.ToggleState
import com.ailauncher.domain.automation.ActionOutcome
import com.ailauncher.domain.automation.AudioDeviceKind
import com.ailauncher.domain.automation.Routine
import com.ailauncher.domain.automation.RoutineAction
import com.ailauncher.domain.automation.RoutineDevice
import com.ailauncher.domain.automation.RoutineEngine
import com.ailauncher.domain.automation.RoutineEvent
import com.ailauncher.domain.automation.RoutineRepository
import com.ailauncher.domain.automation.RoutineRules
import com.ailauncher.domain.automation.RoutineScheduler
import com.ailauncher.domain.automation.RoutineTrigger
import com.ailauncher.domain.lab.AppLog
import com.ailauncher.domain.lab.LogCategory
import com.ailauncher.domain.model.AppCategory
import com.ailauncher.domain.repository.FolderRepository
import com.ailauncher.domain.repository.SettingsRepository
import com.ailauncher.domain.util.bestEffort
import com.ailauncher.presentation.MainActivity
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton

/** Whether AI Launcher's activity is on screen (set by MainActivity), so routines may open things. */
@Singleton
class AppVisibility @Inject constructor() {
    @Volatile var onScreen: Boolean = false
}

/** Apps the user opens from AI Launcher, for "when I open …" routines. */
@Singleton
class LaunchSignals @Inject constructor() {
    private val flow = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val launches: SharedFlow<String> = flow.asSharedFlow()
    fun opened(packageName: String) {
        flow.tryEmit(packageName)
    }
}

/** A category of apps a routine suggests, shown on the home screen for a while (contextual suggestions). */
data class SuggestedCategory(val category: AppCategory, val reason: String, val untilMillis: Long)

@Singleton
class RoutineSuggestions @Inject constructor() {
    private val state = MutableStateFlow<SuggestedCategory?>(null)
    val current: StateFlow<SuggestedCategory?> = state.asStateFlow()
    fun suggest(category: AppCategory, reason: String, forMillis: Long = 30 * 60_000L) {
        state.value = SuggestedCategory(category, reason, System.currentTimeMillis() + forMillis)
    }
    fun dismiss() {
        state.value = null
    }
}

/**
 * SMART_ROUTINES: what a routine can do on the phone. Opening things needs AI Launcher on screen
 * (Android blocks background activity starts); the engine sends those routines as a notification
 * otherwise.
 */
@Singleton
class AndroidRoutineDevice @Inject constructor(
    @ApplicationContext private val context: Context,
    private val visibility: AppVisibility,
    private val navigator: LauncherNavigator,
    private val folders: FolderRepository,
    private val settings: SettingsRepository,
    private val deviceSettings: DeviceSettingsController,
    private val suggestions: RoutineSuggestions,
) : RoutineDevice {

    override val onScreen: Boolean get() = visibility.onScreen

    override suspend fun perform(action: RoutineAction): ActionOutcome = when (action) {
        is RoutineAction.OpenFolder -> {
            val folder = folders.findByName(action.folderName)
            if (folder == null) {
                ActionOutcome(false, "No folder with that name")
            } else {
                navigator.navigate(LauncherDestination.Folder(folder.id))
                ActionOutcome(true, "Folder opened")
            }
        }
        is RoutineAction.OpenApp -> {
            val intent = context.packageManager.getLaunchIntentForPackage(action.packageName)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (intent != null && start(intent)) ActionOutcome(true, "App opened") else ActionOutcome(false, "The app isn't installed or can't be opened")
        }
        is RoutineAction.SuggestApps -> {
            suggestions.suggest(action.category, "Suggested")
            ActionOutcome(true, "${action.category.displayName} apps suggested on the home screen")
        }
        is RoutineAction.MinimalHome -> {
            settings.updateLauncherSettings { it.copy(minimalMode = action.on) }
            ActionOutcome(true, if (action.on) "Minimal home on" else "Minimal home off")
        }
        is RoutineAction.DoNotDisturb -> when (deviceSettings.setDoNotDisturb(if (action.on) ToggleState.ON else ToggleState.OFF)) {
            null -> ActionOutcome(false, "Do Not Disturb access isn't granted")
            else -> if (deviceSettings.doNotDisturbOn() == action.on) ActionOutcome(true, "Do Not Disturb ${if (action.on) "on" else "off"}")
            else ActionOutcome(false, "Android didn't change Do Not Disturb")
        }
        is RoutineAction.Notify -> if (RoutineNotifier.notify(context, action.text)) ActionOutcome(true, "Notification shown") else ActionOutcome(false, "Notifications are off")
        RoutineAction.ShowAgenda -> {
            navigator.navigate(LauncherDestination.Planner)
            ActionOutcome(true, "Agenda opened")
        }
        RoutineAction.BatterySaverSettings ->
            if (start(Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))) ActionOutcome(true, "Battery saver settings opened")
            else ActionOutcome(false, "Battery saver settings aren't available")
    }

    override fun ask(routine: Routine, why: String): Boolean = RoutineNotifier.ask(context, routine, why)

    override fun deliver(routine: Routine, why: String): Boolean = RoutineNotifier.deliver(context, routine, why)

    private suspend fun start(intent: Intent): Boolean = withContext(Dispatchers.Main) {
        runCatching { context.startActivity(intent) }.isSuccess
    }
}

/** SMART_ROUTINES: the routines notification channel and its two kinds of notification. */
object RoutineNotifier {
    const val CHANNEL = "routines"
    const val EXTRA_ROUTINE_ID = "com.ailauncher.extra.ROUTINE_ID"
    const val ACTION_SKIP = "com.ailauncher.action.ROUTINE_SKIP"
    private const val ID_BASE = 40_000
    private const val NOTE_ID = 39_999

    fun createChannel(context: Context) {
        context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.channel_routines_name), NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = context.getString(R.string.channel_routines_description) },
        )
    }

    /** "Run Bedtime?" with Run and Skip. Running opens AI Launcher, which runs it on screen. */
    fun ask(context: Context, routine: Routine, why: String): Boolean {
        if (!Notifications.canPost(context)) return false
        val skip = PendingIntent.getBroadcast(
            context,
            ID_BASE + routine.id.toInt() * 2 + 1,
            Intent(context, RoutineActionReceiver::class.java).setAction(ACTION_SKIP).putExtra(EXTRA_ROUTINE_ID, routine.id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_sparkle)
            .setContentTitle("Run \"${routine.name}\"?")
            .setContentText(why)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$why\n" + routine.actions.joinToString("\n") { "• " + RoutineRules.describe(it) }))
            .setContentIntent(runIntent(context, routine.id))
            .addAction(0, "Run", runIntent(context, routine.id))
            .addAction(0, "Skip", skip)
            .setAutoCancel(true)
            .build()
        return post(context, notificationId(routine.id), notification)
    }

    /** A routine that needs AI Launcher on screen: tapping it opens AI Launcher and runs it. */
    fun deliver(context: Context, routine: Routine, why: String): Boolean {
        if (!Notifications.canPost(context)) return false
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_sparkle)
            .setContentTitle(routine.name)
            .setContentText("Tap to " + routine.actions.joinToString(", ") { RoutineRules.describe(it).replaceFirstChar { c -> c.lowercase() } })
            .setSubText(why)
            .setContentIntent(runIntent(context, routine.id))
            .setAutoCancel(true)
            .build()
        return post(context, notificationId(routine.id), notification)
    }

    /** The "Remind me" action. */
    fun notify(context: Context, text: String): Boolean {
        if (!Notifications.canPost(context)) return false
        val open = PendingIntent.getActivity(
            context,
            NOTE_ID,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_sparkle)
            .setContentTitle(text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        return post(context, NOTE_ID, notification)
    }

    fun cancel(context: Context, routineId: Long) = NotificationManagerCompat.from(context).cancel(notificationId(routineId))

    private fun runIntent(context: Context, routineId: Long): PendingIntent = PendingIntent.getActivity(
        context,
        ID_BASE + routineId.toInt() * 2,
        Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(EXTRA_ROUTINE_ID, routineId),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun notificationId(routineId: Long) = ID_BASE + routineId.toInt()

    private fun post(context: Context, id: Int, notification: Notification): Boolean = try {
        NotificationManagerCompat.from(context).notify(id, notification)
        true
    } catch (_: SecurityException) {
        false
    }
}

/**
 * SMART_ROUTINES: alarms for time and calendar triggers. Exact when Android allows it (the app
 * already may for reminders), otherwise inexact (Doze may delay it by a few minutes).
 */
@Singleton
class AlarmRoutineScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val calendar: CalendarDataSource,
) : RoutineScheduler {

    private val alarms: AlarmManager? get() = context.getSystemService(AlarmManager::class.java)

    override suspend fun reschedule(routines: List<Routine>) = withContext(Dispatchers.IO) {
        val now = ZonedDateTime.now()
        val nextEvents by lazy { upcomingEventStarts(now) }
        for (routine in routines) {
            cancel(routine.id)
            if (!routine.enabled) continue
            when (val trigger = routine.trigger) {
                is RoutineTrigger.AtTime -> RoutineRules.nextTime(trigger, now)?.let { arm(routine.id, it.toInstant().toEpochMilli(), recheck = false) }
                is RoutineTrigger.BeforeEvent -> {
                    val lead = trigger.minutes * 60_000L
                    val at = nextEvents.map { it - lead }.firstOrNull { it > System.currentTimeMillis() + 30_000 }
                    // No meeting in the next day (or no calendar access): look again in 6 hours.
                    if (at != null) arm(routine.id, at, recheck = false) else arm(routine.id, System.currentTimeMillis() + RECHECK_MILLIS, recheck = true)
                }
                else -> Unit
            }
        }
    }

    fun cancel(routineId: Long) {
        alarms?.cancel(pending(routineId, recheck = false))
        alarms?.cancel(pending(routineId, recheck = true))
    }

    private fun upcomingEventStarts(now: ZonedDateTime): List<Long> {
        if (!calendar.canRead()) return emptyList()
        val from = now.toInstant().toEpochMilli()
        return runCatching { calendar.eventsBetween(from, from + 26 * 3_600_000L) }.getOrDefault(emptyList())
            .filter { !it.allDay }
            .map { it.startMillis }
            .sorted()
    }

    private fun arm(routineId: Long, atMillis: Long, recheck: Boolean) {
        val manager = alarms ?: return
        val operation = pending(routineId, recheck)
        try {
            val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()
            if (exact && !recheck) {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, operation)
            } else {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, operation)
            }
        } catch (_: SecurityException) {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, operation)
        }
    }

    private fun pending(routineId: Long, recheck: Boolean): PendingIntent = PendingIntent.getBroadcast(
        context,
        ALARM_BASE + routineId.toInt() * 2 + if (recheck) 1 else 0,
        Intent(context, RoutineAlarmReceiver::class.java)
            .putExtra(RoutineNotifier.EXTRA_ROUTINE_ID, routineId)
            .putExtra(RoutineAlarmReceiver.EXTRA_RECHECK, recheck),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private companion object {
        const val ALARM_BASE = 60_000
        const val RECHECK_MILLIS = 6 * 3_600_000L
    }
}

/**
 * SMART_ROUTINES: listens, only while a routine needs it, to the battery, the charger and audio
 * devices (no permission needed), and to apps opened from AI Launcher. A home app's process is
 * normally kept running; if Android stops it, these triggers wait until it starts again.
 */
@Singleton
class RoutineEventSource @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: RoutineRepository,
    private val engine: RoutineEngine,
    private val scheduler: RoutineScheduler,
    private val launches: LaunchSignals,
    private val appLog: AppLog,
) {
    private var scope: CoroutineScope? = null
    private var batteryReceiver: BroadcastReceiver? = null
    private var chargerReceiver: BroadcastReceiver? = null
    private var audioCallback: AudioDeviceCallback? = null

    fun start(scope: CoroutineScope) {
        if (!BuildConfig.SMART_ROUTINES || this.scope != null) return
        this.scope = scope
        RoutineNotifier.createChannel(context)
        scope.launch {
            repository.routines
                .map { routines -> routines.filter { it.enabled }.map { it.trigger::class }.toSet() }
                .distinctUntilChanged()
                .collect { kinds ->
                    listenBattery(RoutineTrigger.BatteryBelow::class in kinds)
                    listenCharger(RoutineTrigger.Charger::class in kinds)
                    listenAudio(RoutineTrigger.AudioDevice::class in kinds)
                }
        }
        scope.launch { repository.routines.collect { scheduler.reschedule(it) } }
        scope.launch { launches.launches.collect { fire(RoutineEvent.AppOpened(it)) } }
    }

    fun fire(event: RoutineEvent) {
        val s = scope ?: return
        s.launch {
            val runs = runCatching { engine.onEvent(event) }.getOrElse {
                appLog.error(LogCategory.TOOL, "Routine engine failed", it)
                emptyList()
            }
            runs.forEach { appLog.info(LogCategory.TOOL, "Routine ${it.routineId}: ${it.outcome.name} (${event.javaClass.simpleName})") }
        }
    }

    private fun listenBattery(on: Boolean) {
        if (on == (batteryReceiver != null)) return
        if (on) {
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(c: Context, intent: Intent) {
                    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                    val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
                    if (level >= 0 && scale > 0) fire(RoutineEvent.Battery(level * 100 / scale, plugged))
                }
            }
            ContextCompat.registerReceiver(context, receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)
            batteryReceiver = receiver
        } else {
            bestEffort { context.unregisterReceiver(batteryReceiver) }
            batteryReceiver = null
        }
    }

    private fun listenCharger(on: Boolean) {
        if (on == (chargerReceiver != null)) return
        if (on) {
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(c: Context, intent: Intent) {
                    fire(RoutineEvent.ChargerChanged(intent.action == Intent.ACTION_POWER_CONNECTED))
                }
            }
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_POWER_CONNECTED)
                addAction(Intent.ACTION_POWER_DISCONNECTED)
            }
            ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            chargerReceiver = receiver
        } else {
            bestEffort { context.unregisterReceiver(chargerReceiver) }
            chargerReceiver = null
        }
    }

    private fun listenAudio(on: Boolean) {
        val audio = context.getSystemService(AudioManager::class.java) ?: return
        if (on == (audioCallback != null)) return
        if (on) {
            val callback = object : AudioDeviceCallback() {
                // Android first reports the devices already connected: those aren't new connections.
                private var initial = true

                override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
                    if (initial) {
                        initial = false
                        return
                    }
                    val carMode = context.getSystemService(UiModeManager::class.java)?.currentModeType == Configuration.UI_MODE_TYPE_CAR
                    addedDevices.filter { it.isSink }.forEach { device ->
                        val kind = RoutineRules.audioKind(device.type in BLUETOOTH, device.type in WIRED, device.productName?.toString(), carMode)
                        if (kind != null) fire(RoutineEvent.AudioConnected(kind, device.productName?.toString()))
                    }
                }
            }
            audio.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper()))
            audioCallback = callback
        } else {
            audio.unregisterAudioDeviceCallback(audioCallback)
            audioCallback = null
        }
    }

    private companion object {
        val BLUETOOTH: Set<Int> = buildSet {
            add(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(AudioDeviceInfo.TYPE_BLE_HEADSET)
                add(AudioDeviceInfo.TYPE_BLE_SPEAKER)
            }
        }
        val WIRED = setOf(AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_USB_HEADSET)
    }
}

/** Time and calendar alarms. */
class RoutineAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!BuildConfig.SMART_ROUTINES) return
        val id = intent.getLongExtra(RoutineNotifier.EXTRA_ROUTINE_ID, -1)
        if (id < 0) return
        val entry = EntryPointAccessors.fromApplication(context.applicationContext, RoutineEntryPoint::class.java)
        val pending = goAsync()
        entry.appScope().launch {
            try {
                if (intent.getBooleanExtra(EXTRA_RECHECK, false)) {
                    entry.scheduler().reschedule(entry.repository().all())
                } else {
                    entry.engine().onEvent(RoutineEvent.Scheduled(id))
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val EXTRA_RECHECK = "com.ailauncher.extra.ROUTINE_RECHECK"
    }
}

/** "Skip" on a routine that asked first. */
class RoutineActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!BuildConfig.SMART_ROUTINES || intent.action != RoutineNotifier.ACTION_SKIP) return
        val id = intent.getLongExtra(RoutineNotifier.EXTRA_ROUTINE_ID, -1)
        if (id < 0) return
        RoutineNotifier.cancel(context, id)
        val entry = EntryPointAccessors.fromApplication(context.applicationContext, RoutineEntryPoint::class.java)
        val pending = goAsync()
        entry.appScope().launch {
            try {
                entry.engine().skip(id)
            } finally {
                pending.finish()
            }
        }
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface RoutineEntryPoint {
    fun engine(): RoutineEngine
    fun repository(): RoutineRepository
    fun scheduler(): RoutineScheduler

    @ApplicationScope
    fun appScope(): CoroutineScope
}
