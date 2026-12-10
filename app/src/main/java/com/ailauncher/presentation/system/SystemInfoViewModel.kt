package com.ailauncher.presentation.system

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ailauncher.BuildConfig
import com.ailauncher.domain.ai.InferenceSnapshot
import com.ailauncher.domain.ai.LlmEngine
import com.ailauncher.domain.model.EngineState
import com.ailauncher.domain.model.LauncherSettings
import com.ailauncher.domain.model.LiveSystemStatus
import com.ailauncher.domain.model.ModelRuntimeInfo
import com.ailauncher.domain.model.SystemDetails
import com.ailauncher.domain.repository.BatteryHistoryRepository
import com.ailauncher.domain.repository.DocumentWriter
import com.ailauncher.domain.repository.ModelRepository
import com.ailauncher.domain.repository.SettingsRepository
import com.ailauncher.domain.repository.SystemInfoRepository
import com.ailauncher.domain.system.BatterySample
import com.ailauncher.domain.system.CpuClusters
import com.ailauncher.domain.system.DiagnosticReport
import com.ailauncher.domain.system.InfoSection
import com.ailauncher.domain.system.ModelAdvice
import com.ailauncher.domain.system.ModelFit
import com.ailauncher.domain.system.ReportFormat
import com.ailauncher.domain.system.SystemInfoSections
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject

/** The System info page: fixed details, live values and the last minute of CPU and RAM load. */
data class SystemInfoUiState(
    val details: SystemDetails? = null,
    val live: LiveSystemStatus? = null,
    /** Clock load (0..1) per reading, oldest first, up to [HISTORY] points. */
    val cpuHistory: List<Float> = emptyList(),
    /** RAM in use (0..1) per reading, oldest first. */
    val ramHistory: List<Float> = emptyList(),
    val sections: List<InfoSection> = emptyList(),
    /** SYSTEM_DASHBOARD: each core's speed against its maximum (0..1), by core index. */
    val coreHistory: Map<Int, List<Float>> = emptyMap(),
    val settings: LauncherSettings = LauncherSettings(),
    /** The opt-in battery history, oldest first (empty while it is off). */
    val batterySamples: List<BatterySample> = emptyList(),
    val modelFits: List<ModelFit> = emptyList(),
    /** The AI model in RAM right now, if any. */
    val loadedModel: ModelRuntimeInfo? = null,
    /** DASHBOARD_INSIGHTS: the engine's state and its own measurements (AI performance page). */
    val engine: EngineState = EngineState.Unloaded,
    val inference: InferenceSnapshot = InferenceSnapshot(),
) {
    val loading: Boolean get() = details == null && live == null

    /** How much time the graphs cover, at the chosen refresh interval. */
    val historySeconds: Int get() = HISTORY * settings.dashboardRefreshMillis / 1000

    companion object {
        const val HISTORY = 60
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SystemInfoViewModel @Inject constructor(
    repository: SystemInfoRepository,
    private val settingsRepository: SettingsRepository,
    private val batteryHistory: BatteryHistoryRepository,
    private val models: ModelRepository,
    private val documents: DocumentWriter,
    engine: LlmEngine,
) : ViewModel() {

    private data class LiveWithHistory(
        val live: LiveSystemStatus?,
        val cpu: List<Float>,
        val ram: List<Float>,
        val cores: Map<Int, List<Float>>,
    )

    private val details = flow<SystemDetails?> { emit(repository.details()) }.onStart { emit(null) }

    private val settings = settingsRepository.launcherSettings

    /** Readings at the chosen interval (SYSTEM_DASHBOARD), or every second. */
    private val live = settings
        .map { if (BuildConfig.SYSTEM_DASHBOARD) it.dashboardRefreshMillis else LauncherSettings.DEFAULT_DASHBOARD_REFRESH }
        .distinctUntilChanged()
        .flatMapLatest { interval -> repository.live(interval.toLong()) }
        .runningFold(LiveWithHistory(null, emptyList(), emptyList(), emptyMap())) { acc, status ->
            val cpu = CpuClusters.clockLoad(status.cpuCores)?.let { (acc.cpu + it).takeLast(SystemInfoUiState.HISTORY) } ?: acc.cpu
            val ram = (acc.ram + status.memory.usedFraction).takeLast(SystemInfoUiState.HISTORY)
            val cores = if (BuildConfig.SYSTEM_DASHBOARD) {
                status.cpuCores.associate { core ->
                    val reading = core.currentKhz?.let { current -> core.maxKhz?.takeIf { it > 0 }?.let { (current.toFloat() / it).coerceIn(0f, 1f) } }
                    val load = if (!core.online) 0f else reading ?: if (BuildConfig.DASHBOARD_INSIGHTS) null else 0f
                    // DASHBOARD_INSIGHTS: a speed the phone didn't report adds no point (it isn't 0).
                    val past = acc.cores[core.index].orEmpty()
                    core.index to (if (load == null) past else (past + load).takeLast(SystemInfoUiState.HISTORY))
                }
            } else {
                emptyMap()
            }
            LiveWithHistory(status, cpu, ram, cores)
        }

    private val samples: Flow<List<BatterySample>> = if (BuildConfig.SYSTEM_DASHBOARD) {
        settings.map { it.batteryHistory }.distinctUntilChanged().flatMapLatest { on -> if (on) batteryHistory.samples else flowOf(emptyList()) }
    } else {
        flowOf(emptyList())
    }

    private data class AiView(val engine: EngineState, val inference: InferenceSnapshot) {
        val loadedModel: ModelRuntimeInfo?
            get() = when (engine) {
                is EngineState.Ready -> engine.info
                is EngineState.Generating -> engine.info
                else -> null
            }
    }

    /** The engine (DASHBOARD_INSIGHTS: with its measurements; otherwise only the loaded model matters). */
    private val ai: Flow<AiView> = if (BuildConfig.DASHBOARD_INSIGHTS) {
        combine(engine.state, engine.monitor) { state, snapshot -> AiView(state, snapshot) }.conflate()
    } else {
        engine.state.map { AiView(it, InferenceSnapshot()) }.distinctUntilChanged { a, b -> a.loadedModel == b.loadedModel }
    }

    /** Reads only while the page is visible (and a few seconds after, for rotation). */
    val uiState: StateFlow<SystemInfoUiState> = combine(details, live, settings, samples, ai) { d, l, s, history, aiView ->
        val dashboard = BuildConfig.SYSTEM_DASHBOARD
        SystemInfoUiState(
            details = d,
            live = l.live,
            cpuHistory = l.cpu,
            ramHistory = l.ram,
            sections = SystemInfoSections.build(d, l.live, dashboard = dashboard),
            coreHistory = l.cores,
            settings = s,
            batterySamples = history,
            modelFits = if (dashboard) {
                l.live?.memory?.let { m -> ModelAdvice.forDevice(models.catalog, m.totalBytes, l.live.storage.firstOrNull()?.freeBytes, models.spec.id) }.orEmpty()
            } else {
                emptyList()
            },
            loadedModel = aiView.loadedModel,
            engine = if (BuildConfig.DASHBOARD_INSIGHTS) aiView.engine else EngineState.Unloaded,
            inference = aiView.inference,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(3_000), SystemInfoUiState())

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages: Flow<String> = _messages.receiveAsFlow()

    fun reportText(): String = SystemInfoSections.asText(uiState.value.sections)

    // ------------------------------------------------------------------ SYSTEM_DASHBOARD

    fun setRefresh(millis: Int) {
        viewModelScope.launch { settingsRepository.updateLauncherSettings { it.copy(dashboardRefreshMillis = millis) } }
    }

    /** Turning the history off deletes what it recorded. */
    fun setBatteryHistory(on: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateLauncherSettings { it.copy(batteryHistory = on) }
            if (!on) {
                batteryHistory.clear()
                _messages.send("Battery history off. What it recorded was deleted")
            }
        }
    }

    fun setOverheatWarnings(on: Boolean) {
        viewModelScope.launch { settingsRepository.updateLauncherSettings { it.copy(overheatWarnings = on) } }
    }

    fun reportFileName(format: ReportFormat): String = DiagnosticReport.fileName(format, LocalDate.now().toString())

    fun report(format: ReportFormat): String = DiagnosticReport.render(
        format = format,
        sections = uiState.value.sections,
        generatedAt = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")),
        appVersion = BuildConfig.VERSION_NAME,
    )

    /** Writes the report to the file the user just created with the file picker. */
    fun saveReport(uri: String, format: ReportFormat) {
        val text = report(format)
        viewModelScope.launch {
            _messages.send(if (documents.writeText(uri, text)) "Report saved" else "Couldn't save the report")
        }
    }
}
