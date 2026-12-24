package com.ailauncher

import android.app.Application
import android.os.Build
import android.os.StrictMode
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.memory.MemoryCache
import com.ailauncher.data.automation.RoutineEventSource
import com.ailauncher.data.backup.LegacyCloudData
import com.ailauncher.data.clones.CloneProtocol
import com.ailauncher.data.dayroutine.DayRoutineReminders
import com.ailauncher.data.lab.LogRepositoryImpl
import com.ailauncher.data.notifications.NotificationDigestRepositoryImpl
import com.ailauncher.data.packages.AppIconFetcher
import com.ailauncher.data.packages.IconPackRepository
import com.ailauncher.data.packages.PackageChangeReceiver
import com.ailauncher.data.packages.PackageRepository
import com.ailauncher.data.personalization.PersonalizationRepository
import com.ailauncher.data.packages.ShortcutIconFetcher
import com.ailauncher.data.packages.ShortcutRepositoryImpl
import com.ailauncher.data.reminders.Notifications
import com.ailauncher.data.system.BatteryHistoryRecorder
import com.ailauncher.di.ApplicationScope
import com.ailauncher.domain.ai.LlmEngine
import com.ailauncher.domain.lab.LogCategory
import com.ailauncher.domain.repository.ChatRepository
import com.ailauncher.domain.repository.MemoryRepository
import com.ailauncher.domain.repository.ReminderRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.HiltAndroidApp
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class AiLauncherApp : Application(), Configuration.Provider, SingletonImageLoader.Factory {

    @Inject lateinit var packageRepository: PackageRepository
    @Inject lateinit var chatRepository: ChatRepository
    @Inject lateinit var reminderRepository: ReminderRepository
    @Inject lateinit var llmEngine: LlmEngine
    @Inject lateinit var shortcutRepository: ShortcutRepositoryImpl
    @Inject lateinit var notificationDigest: NotificationDigestRepositoryImpl
    @Inject lateinit var batteryHistory: BatteryHistoryRecorder
    @Inject lateinit var logs: LogRepositoryImpl
    @Inject lateinit var memories: MemoryRepository
    @Inject lateinit var iconPacks: IconPackRepository
    @Inject lateinit var routineEvents: RoutineEventSource

    @Inject lateinit var dayRoutineReminders: DayRoutineReminders
    @Inject lateinit var personalization: PersonalizationRepository

    @Inject @ApplicationScope
    lateinit var appScope: CoroutineScope

    /**
     * Resolved through an entry point rather than a field: field injection itself constructs
     * singletons that call WorkManager.getInstance(), which re-enters this getter before an
     * injected field would be guaranteed to be set.
     */
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface WorkerFactoryEntryPoint {
        fun workerFactory(): HiltWorkerFactory
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(EntryPointAccessors.fromApplication(this, WorkerFactoryEntryPoint::class.java).workerFactory())
            .setMinimumLoggingLevel(if (BuildConfig.DEBUG) android.util.Log.INFO else android.util.Log.ERROR)
            .build()

    override fun onCreate() {
        super.onCreate()
        // APP_CLONES: inside the clone space AI Launcher is only a helper (adds and removes
        // clones), so none of the launcher's own work starts there.
        if (BuildConfig.APP_CLONES && CloneProtocol.isHelper(this)) return
        // Debug builds report main-thread disk/network access and leaked resources to Logcat.
        if (BuildConfig.DEBUG) {
            StrictMode.setThreadPolicy(StrictMode.ThreadPolicy.Builder().detectAll().penaltyLog().build())
            StrictMode.setVmPolicy(StrictMode.VmPolicy.Builder().detectAll().penaltyLog().build())
        }
        Notifications.createChannels(this)

        // Implicit package broadcasts only reach runtime-registered receivers on Android 8+.
        ContextCompat.registerReceiver(
            this,
            PackageChangeReceiver { _, _ -> packageRepository.requestSync() },
            PackageChangeReceiver.intentFilter(),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )

        // SYSTEM_DASHBOARD: only listens while the user has turned battery history or warnings on.
        batteryHistory.start()
        // DEVELOPER_MODE: crashes and each start go to the Log Center (on the phone only).
        logs.installCrashHandler()
        logs.info(LogCategory.DIAGNOSTIC, "AI Launcher ${BuildConfig.VERSION_NAME} started · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        // SMART_ROUTINES: re-arms time and calendar alarms and listens only for triggers in use.
        if (BuildConfig.SMART_ROUTINES) routineEvents.start(appScope)
        // DAILY_ROUTINE: one alarm, for the next step of a schedule with reminders on (none otherwise).
        if (BuildConfig.DAILY_ROUTINE) dayRoutineReminders.start(appScope)
        // PERSONALIZATION_STUDIO: records changes to the look for the hub's undo (waits for setting changes only).
        if (BuildConfig.PERSONALIZATION_STUDIO) personalization.start(appScope)

        appScope.launch {
            chatRepository.recoverInterruptedMessages()
            packageRepository.sync() // catch up on changes made while the process was dead
            packageRepository.ensureDefaultDock()
            reminderRepository.rescheduleAll()
            notificationDigest.purgeExpired()
            // AI_CORE: temporary memories ("I parked on level 3") go once their time has passed.
            if (BuildConfig.AI_CORE) memories.purgeExpired()
            LegacyCloudData.delete(this@AiLauncherApp)
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        llmEngine.onTrimMemory(level)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components {
                add(AppIconFetcher.Factory(packageManager, iconPacks, resources.displayMetrics.densityDpi))
                add(AppIconFetcher.Key())
                // Long-press menu shortcut icons (LauncherApps.getShortcutIconDrawable).
                add(ShortcutIconFetcher.Factory(shortcutRepository))
                add(ShortcutIconFetcher.Key())
            }
            .memoryCache {
                MemoryCache.Builder().maxSizePercent(context, 0.15).build()
            }
            .build()
}
