package com.ailauncher.presentation.lab

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ailauncher.data.download.ModelDownloadWorker
import com.ailauncher.data.llm.DeviceResources
import com.ailauncher.domain.ai.BenchmarkRepository
import com.ailauncher.domain.ai.BenchmarkResult
import com.ailauncher.domain.ai.CompatibilityCheck
import com.ailauncher.domain.ai.CustomSampling
import com.ailauncher.domain.ai.InferenceSnapshot
import com.ailauncher.domain.ai.LlmEngine
import com.ailauncher.domain.ai.ModelCompatibility
import com.ailauncher.domain.ai.ModelProfile
import com.ailauncher.domain.lab.AppLog
import com.ailauncher.domain.lab.LogCategory
import com.ailauncher.domain.model.EngineState
import com.ailauncher.domain.model.ModelConfig
import com.ailauncher.domain.model.ModelFileState
import com.ailauncher.domain.model.ModelSpec
import com.ailauncher.domain.repository.ModelRepository
import com.ailauncher.domain.repository.SettingsRepository
import com.ailauncher.domain.repository.SystemInfoRepository
import com.ailauncher.domain.system.ModelAdvice
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/*
 * AI_CORE (1.12, full version first): the Model Lab and the Inference Monitor. Everything is
 * measured on the phone; benchmark results stay in the app's database.
 */

sealed interface IntegrityState {
    data object NotChecked : IntegrityState
    data object Checking : IntegrityState
    data object Intact : IntegrityState
    data object Damaged : IntegrityState
    /** Imported models have no published checksum. */
    data object NoChecksum : IntegrityState
    data object NotDownloaded : IntegrityState
}

data class ModelLabUi(
    val spec: ModelSpec? = null,
    val config: ModelConfig = ModelConfig(),
    val downloaded: Boolean = false,
    val contextSize: Int? = null,
    val loadedOn: String? = null,
    val checks: List<CompatibilityCheck> = emptyList(),
    val vulkan: Boolean = false,
    val integrity: IntegrityState = IntegrityState.NotChecked,
    val benchmarks: List<BenchmarkResult> = emptyList(),
    /** "CPU" or "GPU" while a benchmark runs. */
    val running: String? = null,
)

@HiltViewModel
class ModelLabViewModel @Inject constructor(
    private val engine: LlmEngine,
    private val models: ModelRepository,
    private val settings: SettingsRepository,
    private val systemInfo: SystemInfoRepository,
    private val benchmarks: BenchmarkRepository,
    private val appLog: AppLog,
) : ViewModel() {

    private val local = MutableStateFlow(ModelLabUi())

    val state: StateFlow<ModelLabUi> = combine(local, settings.modelConfig, benchmarks.results, engine.state, models.fileState) { ui, config, results, engineState, file ->
        val spec = models.spec
        ui.copy(
            spec = spec,
            config = config,
            downloaded = file is ModelFileState.Ready,
            loadedOn = when (engineState) {
                is EngineState.Ready -> engineState.info.accelerator
                is EngineState.Generating -> engineState.info.accelerator
                else -> null
            },
            benchmarks = results.filter { it.modelId == spec.id },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ModelLabUi())

    init {
        viewModelScope.launch { refreshChecks() }
    }

    private suspend fun refreshChecks() {
        val details = runCatching { systemInfo.details() }.getOrNull() ?: return
        val live = runCatching { systemInfo.live().first() }.getOrNull() ?: return
        val config = settings.modelConfig.first()
        val spec = models.spec
        val fit = ModelAdvice.forDevice(models.catalog, live.memory.totalBytes, live.storage.firstOrNull()?.freeBytes, config.activeModelId)
            .firstOrNull { it.spec.id == spec.id }?.verdict ?: if (spec.imported) "good" else null
        val downloaded = models.fileState.first() is ModelFileState.Ready
        local.update {
            it.copy(
                contextSize = config.resolvedContextSize(live.memory.totalBytes),
                vulkan = details.gpu.vulkanVersion != null,
                checks = ModelCompatibility.check(
                    spec = spec,
                    fit = fit,
                    totalRamBytes = live.memory.totalBytes,
                    downloaded = downloaded,
                    freeStorageBytes = live.storage.firstOrNull()?.freeBytes,
                    abis = details.device.abis,
                    cpuFeatures = details.cpu.features,
                    vulkanVersion = details.gpu.vulkanVersion,
                ),
            )
        }
    }

    fun setProfile(profile: ModelProfile) {
        viewModelScope.launch { settings.updateModelConfig { it.copy(profile = profile) } }
    }

    fun setCustom(custom: CustomSampling) {
        viewModelScope.launch { settings.updateModelConfig { it.copy(custom = custom.clamped()) } }
    }

    /** Reads the whole file (about a second per 500 MB) and compares it with the published SHA-256. */
    fun verifyIntegrity() {
        if (local.value.integrity == IntegrityState.Checking) return
        viewModelScope.launch {
            val spec = models.spec
            val file = models.activeModelFile()
            local.update {
                it.copy(
                    integrity = when {
                        file == null -> IntegrityState.NotDownloaded
                        spec.sha256 == null -> IntegrityState.NoChecksum
                        else -> IntegrityState.Checking
                    },
                )
            }
            if (file == null || spec.sha256 == null) return@launch
            val actual = withContext(Dispatchers.IO) { runCatching { ModelDownloadWorker.sha256(file) }.getOrNull() }
            val intact = actual.equals(spec.sha256, ignoreCase = true)
            appLog.info(LogCategory.MODEL, "Model file check: ${if (intact) "intact" else "damaged"}")
            local.update { it.copy(integrity = if (intact) IntegrityState.Intact else IntegrityState.Damaged) }
        }
    }

    /** Loads the model fresh on the CPU or the GPU and runs the fixed benchmark prompt. */
    fun runBenchmark(useGpu: Boolean) {
        if (local.value.running != null) return
        local.update { it.copy(running = if (useGpu) "GPU" else "CPU") }
        viewModelScope.launch {
            try {
                val result = engine.benchmark(useGpu)
                benchmarks.save(result)
            } catch (e: UnsupportedOperationException) {
                appLog.warn(LogCategory.MODEL, "Benchmark not available: ${e.javaClass.simpleName}")
            } finally {
                local.update { it.copy(running = null) }
            }
        }
    }

    fun clearBenchmarks() {
        viewModelScope.launch { benchmarks.clear() }
    }

    fun redownload() {
        models.startDownload()
    }
}

data class InferenceMonitorUi(
    val snapshot: InferenceSnapshot = InferenceSnapshot(),
    val engine: EngineState = EngineState.Unloaded,
    /** AI Launcher's own memory (RSS), sampled every second. */
    val appMemoryBytes: Long? = null,
    val thermal: String? = null,
    /** Writing speed while generating, one sample a second (for the sparkline). */
    val speedHistory: List<Float> = emptyList(),
)

@HiltViewModel
class InferenceMonitorViewModel @Inject constructor(
    private val engine: LlmEngine,
    private val resources: DeviceResources,
) : ViewModel() {

    private val sampled = MutableStateFlow(InferenceMonitorUi())
    val state: StateFlow<InferenceMonitorUi> = combine(sampled, engine.monitor, engine.state) { ui, snapshot, engineState ->
        ui.copy(snapshot = snapshot, engine = engineState)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InferenceMonitorUi())

    private var sampler: Job? = null

    /** Samples memory, temperature and speed while the page is visible. */
    fun start() {
        if (sampler?.isActive == true) return
        sampler = viewModelScope.launch {
            while (isActive) {
                val speed = engine.monitor.value.tokensPerSecond
                val rss = withContext(Dispatchers.IO) { resources.processRssBytes() }
                sampled.update { ui ->
                    ui.copy(
                        appMemoryBytes = rss.takeIf { it > 0 },
                        thermal = resources.thermalLevel().name.lowercase().replaceFirstChar(Char::uppercaseChar),
                        speedHistory = if (speed != null) (ui.speedHistory + speed).takeLast(HISTORY) else ui.speedHistory,
                    )
                }
                delay(1_000)
            }
        }
    }

    fun pause() {
        sampler?.cancel()
        sampler = null
    }

    fun stop() = engine.stop()

    private companion object {
        const val HISTORY = 60
    }
}
