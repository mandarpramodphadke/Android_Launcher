package com.ailauncher.data.actions

import android.app.AlarmManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.provider.AlarmClock
import com.ailauncher.BuildConfig
import com.ailauncher.domain.action.ActionExecutor
import com.ailauncher.domain.action.ActionResult
import com.ailauncher.domain.action.LauncherDestination
import com.ailauncher.domain.action.LauncherNavigator
import com.ailauncher.domain.action.ToolChecks
import com.ailauncher.domain.action.ToolError
import com.ailauncher.domain.ai.DeviceSetting
import com.ailauncher.domain.ai.MemoryAction
import com.ailauncher.domain.ai.ToolCommand
import com.ailauncher.domain.lab.AppLog
import com.ailauncher.domain.lab.LogCategory
import com.ailauncher.domain.model.AppInfo
import com.ailauncher.domain.model.CategorySource
import com.ailauncher.domain.model.CustomFolder
import com.ailauncher.domain.model.MemorySave
import com.ailauncher.domain.model.ModelFileState
import com.ailauncher.domain.repository.AppRepository
import com.ailauncher.domain.repository.CategorizationScheduler
import com.ailauncher.domain.repository.FolderRepository
import com.ailauncher.domain.repository.MemoryRepository
import com.ailauncher.domain.repository.ModelRepository
import com.ailauncher.domain.repository.ReminderRepository
import com.ailauncher.domain.repository.ReminderScheduleResult
import com.ailauncher.domain.repository.SettingsRepository
import com.ailauncher.domain.repository.SystemInfoRepository
import com.ailauncher.domain.search.AppResolver
import com.ailauncher.domain.search.FuzzyMatcher
import com.ailauncher.domain.system.ModelAdvice
import com.ailauncher.domain.system.SystemFormat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Calendar
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.roundToInt

/** Maps validated [ToolCommand]s onto Android system APIs. */
@Singleton
class AndroidActionExecutor @Inject constructor(
    @ApplicationContext private val context: Context,
    private val appRepository: AppRepository,
    private val reminderRepository: ReminderRepository,
    private val categorizationScheduler: CategorizationScheduler,
    private val deviceSettings: DeviceSettingsController,
    private val agendaProvider: AgendaProvider,
    private val launcherTools: LauncherToolExecutor,
    private val folderRepository: FolderRepository,
    private val navigator: LauncherNavigator,
    private val systemInfo: SystemInfoRepository,
    private val models: ModelRepository,
    private val settings: SettingsRepository,
    private val memories: MemoryRepository,
    private val appLog: AppLog,
    private val diagnostics: DiagnosticsToolExecutor,
    private val daily: DailyAssistantToolExecutor,
    private val launcherActions: LauncherActionExecutor,
    private val routine: RoutineToolExecutor,
) : ActionExecutor {

    /** Runs a tool. The Log Center gets its name, outcome and time, never its arguments. */
    override suspend fun execute(command: ToolCommand): ActionResult {
        val started = SystemClock.elapsedRealtime()
        val result = if (BuildConfig.AI_CORE) {
            guarded(command)
        } else {
            try {
                dispatch(command)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                appLog.error(LogCategory.TOOL, "${command.toolName} threw", e)
                throw e
            }
        }
        val millis = SystemClock.elapsedRealtime() - started
        if (result.success) {
            appLog.info(LogCategory.TOOL, "${command.toolName}: done in $millis ms")
        } else {
            appLog.warn(LogCategory.TOOL, "${command.toolName}: not done ($millis ms)")
        }
        return result
    }

    /**
     * AI_CORE: a time limit per tool, one more try for a reading tool that failed, and failures
     * as codes the model can explain ([ToolError]) instead of an exception's text.
     */
    private suspend fun guarded(command: ToolCommand): ActionResult {
        var retried = false
        while (true) {
            try {
                return withTimeoutOrNull(ToolChecks.timeoutMillis(command)) { dispatch(command) } ?: run {
                    appLog.warn(LogCategory.TOOL, "${command.toolName}: stopped after ${ToolChecks.timeoutMillis(command)} ms")
                    ActionResult.fail("That took too long, so I stopped it.", ToolError.TIMEOUT, "Try again in a moment.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!retried && ToolChecks.mayRetry(command, e)) {
                    retried = true
                    appLog.warn(LogCategory.TOOL, "${command.toolName}: ${e.javaClass.simpleName}, trying once more")
                    delay(RETRY_DELAY_MILLIS)
                    continue
                }
                appLog.error(LogCategory.TOOL, "${command.toolName} threw", e)
                return when (val error = ToolError.of(e)) {
                    ToolError.PERMISSION -> ActionResult.fail(
                        "Android didn't allow that: AI Launcher needs a permission first.",
                        error,
                        "Allow it in Settings ▸ Apps ▸ AI Launcher ▸ Permissions, then try again.",
                    )
                    ToolError.UNAVAILABLE -> ActionResult.fail("This phone can't do that.", error)
                    ToolError.INVALID -> ActionResult.fail("That request didn't make sense to the phone.", error)
                    else -> ActionResult.fail("That didn't work (${e.javaClass.simpleName}).", error)
                }
            }
        }
    }

    private suspend fun dispatch(command: ToolCommand): ActionResult = when (command) {
        is ToolCommand.SetAlarm -> setAlarm(command)
        is ToolCommand.SetTimer -> setTimer(command)
        is ToolCommand.CreateReminder -> createReminder(command)
        is ToolCommand.LaunchApp -> launchApp(command)
        is ToolCommand.ToggleSetting -> toggle(command)
        ToolCommand.SortApps -> sortApps()
        ToolCommand.GetTodayAgenda -> agenda()
        ToolCommand.GetDeviceInfo -> deviceInfo()
        is ToolCommand.ManageMemory -> memory(command)
        is ToolCommand.ListUnusedApps -> launcherTools.listUnusedApps(command)
        is ToolCommand.FindLargestFiles -> launcherTools.findLargestFiles(command)
        is ToolCommand.QueryFilesByActivity -> launcherTools.queryFiles(command)
        is ToolCommand.ManageTodo -> launcherTools.manageTodo(command)
        is ToolCommand.ManagePlanner -> launcherTools.managePlanner(command)
        is ToolCommand.SummarizeNotifications -> launcherTools.summarizeNotifications(command)
        is ToolCommand.ContactAction -> launcherTools.contactAction(command)
        is ToolCommand.GetSystemHealth -> diagnostics.systemHealth(command)
        is ToolCommand.GetAppDetails -> diagnostics.appDetails(command)
        ToolCommand.GetModelPerformance -> diagnostics.modelPerformance()
        ToolCommand.PlanNextStep -> daily.nextStep()
        ToolCommand.PrepareWorkMode -> daily.workMode()
        is ToolCommand.ManageRoutine -> routine.run(command)
        is ToolCommand.FindApp -> launcherActions.findApp(command)
        is ToolCommand.PinApp -> launcherActions.pinApp(command)
        is ToolCommand.AddAppToFolder -> launcherActions.addToFolder(command)
        is ToolCommand.ChangeLook -> launcherActions.changeLook(command)
        is ToolCommand.OpenSettingsScreen -> launcherActions.openSettings(command)
    }

    private suspend fun setAlarm(c: ToolCommand.SetAlarm): ActionResult {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM)
            .putExtra(AlarmClock.EXTRA_HOUR, c.hour)
            .putExtra(AlarmClock.EXTRA_MINUTES, c.minute)
            .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
        c.label?.let { intent.putExtra(AlarmClock.EXTRA_MESSAGE, it) }
        val days = c.days.filter { it in Calendar.SUNDAY..Calendar.SATURDAY }
        if (days.isNotEmpty()) intent.putIntegerArrayListExtra(AlarmClock.EXTRA_DAYS, ArrayList(days))
        val time = java.time.LocalTime.of(c.hour, c.minute).format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
        if (!BuildConfig.AI_CORE) {
            return if (start(intent)) ActionResult.ok("Alarm set for $time") else ActionResult.fail("No clock app on this phone can set alarms.")
        }
        if (!start(intent)) return ActionResult.fail("No clock app on this phone can set alarms.", ToolError.UNAVAILABLE)
        // AI_CORE: say "set" only when Android's next alarm shows it; otherwise say what was done.
        return if (alarmConfirmed(c.hour, c.minute)) {
            ActionResult.ok("Alarm set for $time")
        } else {
            ActionResult.ok("Asked the Clock app to set an alarm for $time")
        }
    }

    /** Waits briefly for the clock app to register the alarm with Android. */
    private suspend fun alarmConfirmed(hour: Int, minute: Int): Boolean {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return false
        repeat(ALARM_CHECKS) {
            val next = runCatching { alarms.nextAlarmClock?.triggerTime }.getOrNull()
            if (ToolChecks.alarmMatches(next, hour, minute, System.currentTimeMillis())) return true
            delay(ALARM_CHECK_MILLIS)
        }
        return false
    }

    private suspend fun setTimer(c: ToolCommand.SetTimer): ActionResult {
        val intent = Intent(AlarmClock.ACTION_SET_TIMER)
            .putExtra(AlarmClock.EXTRA_LENGTH, c.seconds)
            .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
        c.label?.let { intent.putExtra(AlarmClock.EXTRA_MESSAGE, it) }
        val minutes = c.seconds / 60
        val seconds = c.seconds % 60
        val label = when {
            minutes == 0 -> "$seconds s"
            seconds == 0 -> "$minutes min"
            else -> "$minutes min $seconds s"
        }
        return if (start(intent)) ActionResult.ok("Timer started for $label") else ActionResult.fail("No clock app on this phone can start timers.")
    }

    private suspend fun createReminder(c: ToolCommand.CreateReminder): ActionResult {
        val at = Instant.ofEpochMilli(c.timestampMillis).atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT))
        return when (val result = reminderRepository.schedule(c.title, c.timestampMillis)) {
            is ReminderScheduleResult.InCalendar -> ActionResult.ok("Added to your calendar for $at")
            is ReminderScheduleResult.Local -> ActionResult.ok(
                if (result.exact) "I'll remind you at $at" else "I'll remind you around $at (allow \"Alarms & reminders\" for exact timing)",
            )
        }
    }

    private suspend fun launchApp(c: ToolCommand.LaunchApp): ActionResult {
        // "open my Work folder" names a custom folder; a plain name prefers an app, then a folder.
        val folder = folderRepository.findByName(c.appName)
        if (folder != null && c.appName.contains("folder", ignoreCase = true)) return openFolder(folder)
        val apps = appRepository.apps.first().filter { !it.isHidden }
        // AI_ACTIONS: the exact name first, then use breaks ties (AppResolver); before, the words alone.
        val ranked = if (BuildConfig.AI_ACTIONS) {
            AppResolver.rank(c.appName, apps, System.currentTimeMillis()).map { it.app to it.textScore }
        } else {
            FuzzyMatcher.rank(c.appName, apps) { app -> listOf(app.label, app.systemLabel) + app.aliases }
        }
        val best = ranked.firstOrNull { it.second >= FuzzyMatcher.CONFIDENT_MATCH }
        if (best == null) {
            if (folder != null) return openFolder(folder)
            // The launcher's own To-do & Daily Planner screen.
            if (PLANNER_NAME.containsMatchIn(c.appName)) {
                val todos = TODO_NAME.containsMatchIn(c.appName)
                navigator.navigate(if (todos) LauncherDestination.Todos else LauncherDestination.Planner)
                return ActionResult.ok(if (todos) "Opened your to-dos" else "Opened your planner")
            }
            val suggestions = ranked.take(3).joinToString { it.first.label }
            return ActionResult.fail(
                if (suggestions.isEmpty()) "I couldn't find an app called \"${c.appName}\"."
                else "I couldn't find \"${c.appName}\". Did you mean $suggestions?",
            )
        }
        val app: AppInfo = best.first
        // Per spec, prefer the package's launch intent, then the exact launcher activity.
        val launched = withContext(Dispatchers.Main) {
            context.packageManager.getLaunchIntentForPackage(app.packageName)
                ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                ?.let { runCatching { context.startActivity(it) }.isSuccess } == true
        } || appRepository.launch(app)
        return if (launched) ActionResult.ok("Opening ${app.label}") else ActionResult.fail("${app.label} could not be opened.")
    }

    private fun openFolder(folder: CustomFolder): ActionResult {
        navigator.navigate(LauncherDestination.Folder(folder.id))
        return ActionResult.ok("Opened your ${folder.name} folder")
    }

    private fun toggle(c: ToolCommand.ToggleSetting): ActionResult = when (c.setting) {
        DeviceSetting.FLASHLIGHT -> when (val on = deviceSettings.setTorch(c.state)) {
            null -> if (BuildConfig.AI_CORE) ActionResult.fail("This phone has no flashlight.", ToolError.UNAVAILABLE) else ActionResult.fail("This phone has no flashlight.")
            else -> ActionResult.ok(if (on) "Flashlight on" else "Flashlight off")
        }
        DeviceSetting.WIFI ->
            if (deviceSettings.openInternetPanel()) ActionResult.ok("Opened the Wi-Fi panel — Android only lets you switch Wi-Fi yourself.")
            else ActionResult.fail("Couldn't open Wi-Fi settings.")
        DeviceSetting.BLUETOOTH ->
            if (deviceSettings.openBluetoothSettings()) ActionResult.ok("Opened Bluetooth settings.")
            else ActionResult.fail("Couldn't open Bluetooth settings.")
        DeviceSetting.DND -> when (val on = deviceSettings.setDoNotDisturb(c.state)) {
            null -> {
                deviceSettings.openDndAccessSettings()
                ActionResult.fail("Allow AI Launcher to control Do Not Disturb, then try again.")
            }
            else -> when {
                // AI_CORE: read the state back rather than assume the change happened.
                BuildConfig.AI_CORE && deviceSettings.doNotDisturbOn() != on ->
                    ActionResult.fail("Android didn't change Do Not Disturb; a schedule or another app may control it.", ToolError.FAILED)
                else -> ActionResult.ok(if (on) "Do Not Disturb is on" else "Do Not Disturb is off")
            }
        }
    }

    private suspend fun sortApps(): ActionResult {
        val apps = appRepository.apps.first().distinctBy { it.packageName }
        val pending = apps.count {
            it.categorySource == null || it.categorySource == CategorySource.HEURISTIC ||
                // DETAILED_CATEGORIES: sorted before 1.35 into one of the 13 broad categories.
                (BuildConfig.DETAILED_CATEGORIES && it.detailed == null && it.category != null && it.categorySource != CategorySource.USER)
        }
        if (pending == 0) {
            return ActionResult.ok("Your ${apps.size} apps are already organized. Long-press an app to change its category.")
        }
        categorizationScheduler.schedule(force = false)
        return ActionResult.ok("Organizing $pending apps in the background — check the Smart Categories tab.")
    }

    private suspend fun agenda(): ActionResult {
        val agenda = agendaProvider.today()
        return ActionResult.ok(agenda.summary, agenda.data)
    }

    /**
     * This phone's specs and status for the assistant (read on the device, never sent anywhere),
     * with a verdict for each downloadable AI model: "which model can I run?" gets a real answer.
     */
    private suspend fun deviceInfo(): ActionResult {
        val details = systemInfo.details()
        val live = systemInfo.live().first()
        val config = settings.modelConfig.first()
        val device = details.device
        val phone = listOf(device.brand, device.model).filter { it.isNotBlank() }.distinct().joinToString(" ").ifEmpty { "This phone" }
        val ram = SystemFormat.installedRam(live.memory.totalBytes)
        val storage = live.storage.firstOrNull()
        val battery = live.battery
        val active = models.spec
        val fits = ModelAdvice.forDevice(models.catalog, live.memory.totalBytes, storage?.freeBytes, config.activeModelId)
        val downloaded = models.options.first().filter { it.state is ModelFileState.Ready }.map { it.spec.id }.toSet()
        val cpu = buildString {
            append(details.cpu.cores).append(" cores")
            if (details.cpu.clusters.isNotEmpty()) {
                append(": ")
                append(
                    details.cpu.clusters.joinToString(", ") { c ->
                        "${c.cores}×${c.coreName ?: "core"}" + (c.maxKhz?.let { " ${SystemFormat.frequency(it)}" } ?: "")
                    },
                )
            }
        }
        val data = buildJsonObject {
            put("phone", phone)
            put("android", "${device.androidVersion} (API ${device.sdkInt})")
            details.cpu.name?.let { put("chip", it) }
            put("cpu", cpu)
            details.gpu.renderer?.let { put("gpu", it) }
            put("ram", "$ram total, ${SystemFormat.memory(live.memory.availableBytes)} free now")
            storage?.let { put("storage", "${SystemFormat.bytes(it.capacityBytes ?: it.totalBytes)} (${SystemFormat.bytes(it.freeBytes)} free)") }
            battery?.let { b ->
                put(
                    "battery",
                    listOfNotNull(b.levelPercent?.let { "$it%" }, b.state.lowercase(), b.health?.let { "health ${it.lowercase()}" }, b.temperatureC?.let { "${it.roundToInt()} °C" })
                        .joinToString(", "),
                )
            }
            put("ai_model_in_use", "${active.displayName} (${SystemFormat.bytes(active.sizeBytes)}), ${config.resolvedContextSize(live.memory.totalBytes)}-token context, ${if (config.gpuOffload) "GPU" else "CPU"}")
            putJsonArray("ai_models") {
                fits.forEach { fit ->
                    add(
                        buildJsonObject {
                            put("name", fit.spec.displayName)
                            put("download", SystemFormat.bytes(fit.spec.sizeBytes))
                            put("fit", fit.verdict)
                            put(
                                "note",
                                fit.note +
                                    when {
                                        fit.inUse -> " (in use)"
                                        fit.spec.id in downloaded -> " (downloaded)"
                                        else -> " (not downloaded yet)"
                                    } +
                                    (if (!fit.enoughStorage) "; not enough free storage" else ""),
                            )
                        },
                    )
                }
            }
            put("switch_models", "Settings ▸ AI model: download a model or switch to it")
        }
        val message = listOfNotNull(
            phone,
            "Android ${device.androidVersion}",
            "$ram RAM",
            storage?.let { "${SystemFormat.bytes(it.freeBytes)} free" },
            battery?.levelPercent?.let { "battery $it%" },
        ).joinToString(" · ")
        return ActionResult.ok(message, data)
    }

    /** ASSISTANT_MEMORY: what the user asked to be remembered, on the phone only. */
    private suspend fun memory(command: ToolCommand.ManageMemory): ActionResult = when (command.action) {
        MemoryAction.SAVE -> if (BuildConfig.AI_CORE) {
            saveMemory(command.text.orEmpty())
        } else {
            val saved = command.text?.let { memories.remember(it) }
            if (saved == null) {
                ActionResult.fail("There was nothing to remember")
            } else {
                ActionResult.ok("Remembered: ${saved.text}", buildJsonObject { put("saved", saved.text) })
            }
        }
        MemoryAction.LIST -> {
            val all = memories.all()
            val message = when (all.size) {
                0 -> "Nothing saved yet"
                1 -> "1 thing remembered"
                else -> "${all.size} things remembered"
            }
            ActionResult.ok(message, buildJsonObject { putJsonArray("memories") { all.forEach { add(it.text) } } })
        }
        MemoryAction.FORGET -> {
            val query = command.text.orEmpty()
            val gone = memories.forget(query)
            if (gone.isEmpty()) {
                ActionResult.fail("Nothing saved matches \"$query\"")
            } else {
                val message = if (gone.size == 1) "Forgot: ${gone.single().text}" else "Forgot ${gone.size} things"
                ActionResult.ok(message, buildJsonObject { putJsonArray("forgotten") { gone.forEach { add(it.text) } } })
            }
        }
    }

    /** AI_CORE: saving says what happened: a duplicate refreshed, an older fact replaced, an expiry, or a refused secret. */
    private suspend fun saveMemory(text: String): ActionResult = when (val result = memories.save(text)) {
        MemorySave.Empty -> ActionResult.fail("There was nothing to remember")
        MemorySave.RefusedSecret -> ActionResult.fail(
            "I don't keep passwords, PINs or card numbers. A password manager is the safe place for them.",
        )
        is MemorySave.Duplicate -> ActionResult.ok("Already remembered: ${result.memory.text}", buildJsonObject { put("saved", result.memory.text) })
        is MemorySave.Saved -> {
            val m = result.memory
            val until = m.expiresAt?.let {
                " · until " + Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault()))
            }.orEmpty()
            val replaced = result.replaced?.let { " (replaces \"${it.text}\")" }.orEmpty()
            ActionResult.ok(
                "Remembered: ${m.text}$replaced$until",
                buildJsonObject {
                    put("saved", m.text)
                    result.replaced?.let { put("replaced", it.text) }
                },
            )
        }
    }

    private suspend fun start(intent: Intent): Boolean = withContext(Dispatchers.Main) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (intent.resolveActivity(context.packageManager) == null) return@withContext false
        try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    private companion object {
        val PLANNER_NAME = Regex("""\b(planner|day plan|daily plan|schedule|agenda|to-?dos?|to-do list|task list|tasks)\b""", RegexOption.IGNORE_CASE)
        val TODO_NAME = Regex("""\b(to-?dos?|to-do list|task list|tasks)\b""", RegexOption.IGNORE_CASE)
        const val RETRY_DELAY_MILLIS = 300L
        const val ALARM_CHECKS = 6
        const val ALARM_CHECK_MILLIS = 250L
    }
}
