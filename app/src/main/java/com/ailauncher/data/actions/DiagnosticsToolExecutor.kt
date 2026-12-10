package com.ailauncher.data.actions

import com.ailauncher.BuildConfig
import com.ailauncher.domain.action.ActionResult
import com.ailauncher.domain.action.ToolError
import com.ailauncher.domain.ai.BenchmarkRepository
import com.ailauncher.domain.ai.HealthTopic
import com.ailauncher.domain.ai.LlmEngine
import com.ailauncher.domain.ai.ModelPerformanceInputs
import com.ailauncher.domain.ai.ModelPerformanceReport
import com.ailauncher.domain.ai.ToolCommand
import com.ailauncher.domain.assistant.AssistantCards
import com.ailauncher.domain.lab.AppInspectorRepository
import com.ailauncher.domain.lab.AppToolReport
import com.ailauncher.domain.model.EngineState
import com.ailauncher.domain.repository.AppRepository
import com.ailauncher.domain.repository.AppUsageRepository
import com.ailauncher.domain.repository.BatteryHistoryRepository
import com.ailauncher.domain.repository.ModelRepository
import com.ailauncher.domain.repository.SettingsRepository
import com.ailauncher.domain.repository.StorageAnalyzer
import com.ailauncher.domain.repository.SystemInfoRepository
import com.ailauncher.domain.search.FuzzyMatcher
import com.ailauncher.domain.system.HealthInputs
import com.ailauncher.domain.system.HealthReport
import com.ailauncher.domain.system.ModelAdvice
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * AI_CORE (1.12): the read-only troubleshooting tools. They read the phone (the same readers as
 * System info and the App Inspector), and [HealthReport], [AppToolReport] and
 * [ModelPerformanceReport] turn the readings into findings, so the assistant explains measured
 * facts instead of guessing. Nothing is changed and nothing leaves the phone.
 */
@Singleton
class DiagnosticsToolExecutor @Inject constructor(
    private val systemInfo: SystemInfoRepository,
    private val batteryHistory: BatteryHistoryRepository,
    private val storageAnalyzer: StorageAnalyzer,
    private val usage: AppUsageRepository,
    private val appRepository: AppRepository,
    private val inspector: AppInspectorRepository,
    private val engine: LlmEngine,
    private val benchmarks: BenchmarkRepository,
    private val models: ModelRepository,
    private val settings: SettingsRepository,
) {
    suspend fun systemHealth(c: ToolCommand.GetSystemHealth): ActionResult {
        val details = systemInfo.details()
        val live = systemInfo.live().first()
        val historyOn = settings.launcherSettings.first().batteryHistory
        val needsHistory = c.topic == HealthTopic.BATTERY || c.topic == HealthTopic.THERMAL || c.topic == HealthTopic.OVERVIEW
        val input = HealthInputs(
            details = details,
            live = live,
            batterySamples = if (needsHistory && historyOn) batteryHistory.samples.first() else emptyList(),
            batteryHistoryOn = historyOn,
            storageBreakdown = if (c.topic == HealthTopic.STORAGE) withTimeoutOrNull(SLOW_READ_MILLIS) { runCatching { storageAnalyzer.breakdown() }.getOrNull() } else null,
            largestApps = if (c.topic == HealthTopic.STORAGE) withTimeoutOrNull(SLOW_READ_MILLIS) { largestApps() } else null,
            screenTimeToday = if (c.topic == HealthTopic.BATTERY) screenTimeToday() else null,
            aiModelBytes = (engine.state.value as? EngineState.Ready)?.info?.sizeBytes,
        )
        val reading = HealthReport.build(c.topic, input)
        // DAILY_ASSISTANT: the readings as a card too, so the answer can be checked at a glance.
        val card = if (BuildConfig.DAILY_ASSISTANT) AssistantCards.deviceDisplay(c.topic.label, reading.data) else null
        return ActionResult.ok(reading.message, reading.data, card)
    }

    suspend fun appDetails(c: ToolCommand.GetAppDetails): ActionResult {
        val apps = appRepository.apps.first()
        val ranked = FuzzyMatcher.rank(c.appName, apps) { app -> listOf(app.label, app.systemLabel) + app.aliases }
        val best = ranked.firstOrNull()
        if (best == null || best.second < FuzzyMatcher.CONFIDENT_MATCH) {
            val suggestions = ranked.take(3).joinToString { it.first.label }
            return ActionResult.fail(
                if (suggestions.isEmpty()) "I couldn't find an app called \"${c.appName}\"."
                else "I couldn't find \"${c.appName}\". Did you mean $suggestions?",
                ToolError.NOT_FOUND,
            )
        }
        val app = best.first
        val details = inspector.details(app.packageName)
            ?: return ActionResult.fail("Android didn't share ${app.label}'s details with AI Launcher.", ToolError.UNAVAILABLE)
        val lastUsed = runCatching { usage.lastUsedTimes(System.currentTimeMillis() - LAST_USED_WINDOW_MILLIS)[app.packageName] }.getOrNull()
        val reading = AppToolReport.build(details.copy(label = app.label), c.aspect, lastUsed)
        return ActionResult.ok(reading.message, reading.data)
    }

    suspend fun modelPerformance(): ActionResult {
        val config = settings.modelConfig.first()
        val details = systemInfo.details()
        val live = systemInfo.live().first()
        val spec = models.spec
        val fit = ModelAdvice.forDevice(models.catalog, live.memory.totalBytes, null, config.activeModelId).firstOrNull { it.spec.id == spec.id }
        val loadedOn = when (val state = engine.state.value) {
            is EngineState.Ready -> state.info.accelerator
            is EngineState.Generating -> state.info.accelerator
            else -> null
        }
        val (message, data) = ModelPerformanceReport.build(
            ModelPerformanceInputs(
                modelName = spec.displayName,
                modelBytes = spec.sizeBytes,
                fit = fit?.verdict,
                contextSize = config.resolvedContextSize(live.memory.totalBytes),
                gpuOffloadSetting = config.gpuOffload,
                gpuAvailable = details.gpu.vulkanVersion != null,
                loadedOn = loadedOn,
                snapshot = engine.monitor.value,
                benchmarks = benchmarks.results.first().filter { it.modelId == spec.id },
                thermalLevel = live.thermal?.level,
                powerSaver = live.thermal?.powerSaver == true,
            ),
        )
        return ActionResult.ok(message, data)
    }

    /** The biggest launchable apps by app + data + cache, when usage access allows reading sizes. */
    private suspend fun largestApps(): List<Pair<String, Long>>? {
        if (!usage.hasUsageAccess()) return null
        return appRepository.apps.first()
            .distinctBy { it.packageName }
            .mapNotNull { app -> usage.appSizeBytes(app.packageName)?.let { app.label to it } }
            .sortedByDescending { it.second }
            .take(5)
    }

    private suspend fun screenTimeToday(): List<Pair<String, Long>>? {
        if (!usage.hasUsageAccess()) return null
        val since = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val times = usage.foregroundTimes(since)
        if (times.isEmpty()) return emptyList()
        val labels = appRepository.apps.first().associate { it.packageName to it.label }
        // Only apps the user can open (not system services that hold the screen).
        return times.mapNotNull { (pkg, ms) -> labels[pkg]?.let { it to ms } }
            .filter { it.second >= MIN_SCREEN_TIME_MILLIS }
            .sortedByDescending { it.second }
            .take(3)
    }

    private companion object {
        /** Storage category totals and app sizes can be slow on a full phone; answer without them. */
        const val SLOW_READ_MILLIS = 8_000L
        const val LAST_USED_WINDOW_MILLIS = 90L * 24 * 3_600_000
        const val MIN_SCREEN_TIME_MILLIS = 60_000L
    }
}
