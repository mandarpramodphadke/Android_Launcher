package com.ailauncher.data.llm

import android.content.ComponentCallbacks2
import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.ailauncher.di.ApplicationScope
import com.ailauncher.domain.ai.LlmEngine
import com.ailauncher.domain.lab.AppLog
import com.ailauncher.domain.lab.LogCategory
import com.ailauncher.domain.model.EngineState
import com.ailauncher.domain.model.GenerationEvent
import com.ailauncher.domain.model.GenerationParams
import com.ailauncher.domain.model.GenerationStats
import com.ailauncher.domain.model.LlmException
import com.ailauncher.domain.model.LlmPriority
import com.ailauncher.domain.model.ModelConfig
import com.ailauncher.domain.model.ModelFileState
import com.ailauncher.domain.model.ModelRuntimeInfo
import com.ailauncher.domain.model.StopReason
import com.ailauncher.domain.model.ThermalLevel
import com.ailauncher.domain.repository.ModelRepository
import com.ailauncher.domain.repository.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.io.File
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Production wrapper around the llama.cpp JNI bridge.
 *
 *  * **Lazy loading** - the GGUF is memory-mapped on the first request (or [preload]).
 *  * **Single inference thread** - every native call runs on one dedicated thread with a large
 *    stack; llama.cpp contexts are not thread-safe.
 *  * **Auto-unload watchdog** - after `autoUnloadMinutes` (default 3) without requests the model
 *    and KV cache are freed, so the launcher does not become a large Low-Memory-Killer target
 *    while the user is in other apps. `onTrimMemory` frees it immediately under pressure.
 *  * **RAM / thermal guards** - refuses to load without enough free memory and throttles the
 *    thread count when the SoC is hot or in battery saver.
 *  * **Priorities** - a foreground (chat) request pre-empts background work (app sorting),
 *    which receives [LlmException.Preempted] and retries later.
 */
@Singleton
class LocalLlmEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val modelRepository: ModelRepository,
    private val settingsRepository: SettingsRepository,
    private val deviceResources: DeviceResources,
    private val gpuGuard: GpuOffloadGuard,
    @ApplicationScope private val scope: CoroutineScope,
    /** DEVELOPER_MODE: the Log Center (timings and errors only, never prompts or replies). */
    private val appLog: AppLog,
) : LlmEngine {

    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(null, runnable, "llama-inference", NATIVE_STACK_BYTES).apply { isDaemon = true }
    }
    private val inferenceDispatcher = executor.asCoroutineDispatcher()
    private val mutex = Mutex()
    private val json = Json { ignoreUnknownKeys = true }

    private val _state = MutableStateFlow<EngineState>(EngineState.Unloaded)
    override val state: StateFlow<EngineState> = _state.asStateFlow()

    @Volatile private var handle = 0L
    @Volatile private var loadedConfig: ModelConfig? = null
    @Volatile private var runtimeInfo: ModelRuntimeInfo? = null
    @Volatile private var configuredContext = ModelConfig().resolvedContextSize(deviceResources.memoryInfo().totalMem)
    @Volatile private var autoUnloadMinutes = ModelConfig().autoUnloadMinutes
    @Volatile private var watchdog: Job? = null
    /** The loaded model runs on the GPU but hasn't completed a generation yet (crash guard armed). */
    @Volatile private var gpuUnverified = false

    private val pendingForeground = AtomicInteger(0)
    @Volatile private var backgroundRunning = false
    @Volatile private var preempted = false

    override val contextSize: Int get() = loadedConfig?.effectiveContext() ?: configuredContext

    init {
        scope.launch {
            // The GPU driver crashed the process last time: stay on the CPU from now on.
            if (gpuGuard.consumeCrashMarker()) {
                Log.w(TAG, "GPU offload crashed the previous session; switching to CPU-only")
                appLog.warn(LogCategory.NATIVE, "The GPU driver crashed during the last session; GPU offload turned off")
                gpuGuard.lastFallbackReason = "GPU offload was turned off because the graphics driver crashed. The CPU is used instead."
                settingsRepository.updateModelConfig { it.copy(gpuOffload = false) }
            }
        }
        scope.launch {
            settingsRepository.modelConfig.collect { config ->
                // Another model (or CPU/GPU) was chosen: free the loaded one now, it reloads on next use.
                val loaded = loadedConfig
                if (handle != 0L && loaded != null && loaded.requiresReload(config) && !mutex.isLocked) {
                    scope.launch { if (mutex.tryLock()) try { unloadLocked() } finally { mutex.unlock() } }
                }
                configuredContext = config.effectiveContext()
                if (autoUnloadMinutes != config.autoUnloadMinutes) {
                    autoUnloadMinutes = config.autoUnloadMinutes
                    if (handle != 0L && !mutex.isLocked) scheduleWatchdog()
                }
            }
        }
        scope.launch {
            modelRepository.fileState.collect { file ->
                if (handle == 0L && !mutex.isLocked) {
                    _state.value = if (file is ModelFileState.Ready) EngineState.Unloaded else EngineState.NoModel
                }
                if (file is ModelFileState.Missing && handle != 0L) unload()
            }
        }
    }

    // ------------------------------------------------------------------------------------------ //
    //  Generation
    // ------------------------------------------------------------------------------------------ //

    override fun generate(
        prompt: String,
        params: GenerationParams,
        priority: LlmPriority,
    ): Flow<GenerationEvent> = channelFlow {
        val foreground = priority == LlmPriority.FOREGROUND
        if (foreground) {
            pendingForeground.incrementAndGet()
            if (backgroundRunning) {
                preempted = true
                LlamaNative.stopGeneration()
            }
        }
        var waiting = foreground
        try {
            mutex.withLock {
                if (waiting) {
                    pendingForeground.decrementAndGet()
                    waiting = false
                }
                if (!foreground && pendingForeground.get() > 0) throw LlmException.Preempted()
                cancelWatchdog()

                val engine = ensureLoadedLocked()
                // Loading takes seconds: if the user asked something meanwhile, let them go first.
                if (!foreground && pendingForeground.get() > 0) {
                    scheduleWatchdog()
                    throw LlmException.Preempted()
                }
                val thermal = deviceResources.thermalLevel()
                if (thermal == ThermalLevel.CRITICAL || (!foreground && thermal >= ThermalLevel.SEVERE)) {
                    scheduleWatchdog()
                    throw LlmException.Overheated()
                }
                val threads = deviceResources.recommendedThreads(loadedConfig?.threads ?: 0)
                val info = runtimeInfo?.copy(threads = threads)
                info?.let { _state.value = EngineState.Generating(it) }
                if (!foreground) {
                    backgroundRunning = true
                    preempted = false
                }
                val verifyingGpu = gpuUnverified
                if (verifyingGpu) gpuGuard.begin()
                try {
                    val raw = runNativeCancellable {
                        LlamaNative.setThreads(engine, threads)
                        LlamaNative.generateStream(
                            handle = engine,
                            prompt = prompt.toByteArray(Charsets.UTF_8),
                            temperature = params.temperature,
                            topP = params.topP,
                            topK = params.topK,
                            minP = params.minP,
                            presencePenalty = params.presencePenalty,
                            repeatPenalty = params.repeatPenalty,
                            maxTokens = params.maxTokens,
                            seed = params.seed,
                            grammar = params.grammar?.toByteArray(Charsets.UTF_8),
                            callback = { bytes -> trySend(GenerationEvent.Token(String(bytes, Charsets.UTF_8))).isSuccess },
                        )
                    }
                    val stats = raw.toStats()
                    if (verifyingGpu) {
                        gpuUnverified = false
                        gpuGuard.end()
                    }
                    if (!foreground && preempted && stats.stopReason == StopReason.CANCELLED) throw LlmException.Preempted()
                    if (stats.stopReason == StopReason.CONTEXT_FULL && stats.generatedTokens == 0) throw LlmException.ContextOverflow()
                    send(GenerationEvent.Completed(stats))
                    appLog.info(
                        LogCategory.AI,
                        "${if (foreground) "Reply" else "Background task"}: ${stats.generatedTokens} tokens at " +
                            String.format(Locale.US, "%.1f", stats.tokensPerSecond) + " tok/s · prompt ${stats.promptTokens} tokens " +
                            "(${stats.cachedPromptTokens} cached) in ${stats.promptEvalMillis} ms · ${stats.stopReason.name.lowercase(Locale.ROOT)}",
                    )
                } catch (e: IllegalStateException) {
                    appLog.error(LogCategory.NATIVE, "Generation failed", e)
                    throw LlmException.GenerationFailed(e.message ?: "Generation failed", e)
                } finally {
                    // A Kotlin-side failure is not a driver crash: disarm the guard.
                    if (verifyingGpu && gpuUnverified) gpuGuard.end()
                    if (!foreground) backgroundRunning = false
                    scheduleWatchdog()
                }
            }
        } finally {
            if (waiting) pendingForeground.decrementAndGet()
        }
    }.buffer(Channel.UNLIMITED)

    override fun stop() {
        if (LlamaNative.isInitialized) LlamaNative.stopGeneration()
    }

    override suspend fun preload(): Result<Unit> = runCatching {
        mutex.withLock {
            ensureLoadedLocked()
            scheduleWatchdog()
        }
    }

    override suspend fun unload() {
        mutex.withLock { unloadLocked() }
    }

    override suspend fun countTokens(text: String): Int? {
        val engine = handle.takeIf { it != 0L } ?: return null
        return withContext(inferenceDispatcher) {
            if (handle == engine) LlamaNative.countTokens(engine, text.toByteArray(Charsets.UTF_8)).takeIf { it >= 0 } else null
        }
    }

    override fun onTrimMemory(level: Int) {
        if (handle == 0L) return
        @Suppress("DEPRECATION")
        val background = level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND
        val hiddenAndLow = level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN && deviceResources.memoryInfo().lowMemory
        if (background || hiddenAndLow) {
            scope.launch {
                if (mutex.tryLock()) {
                    try {
                        Log.i(TAG, "Freeing model on memory pressure (level=$level)")
                        appLog.info(LogCategory.MODEL, "Model freed: Android is short of memory (trim level $level)")
                        unloadLocked()
                    } finally {
                        mutex.unlock()
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------------------------------ //
    //  Loading
    // ------------------------------------------------------------------------------------------ //

    private suspend fun ensureLoadedLocked(): Long {
        val config = settingsRepository.modelConfig.first()
        val current = loadedConfig
        if (handle != 0L && current != null) {
            if (!current.requiresReload(config)) {
                loadedConfig = config
                return handle
            }
            unloadLocked()
        }

        try {
            LlamaNative.initialize(context.applicationInfo.nativeLibraryDir)
        } catch (e: Throwable) {
            appLog.error(LogCategory.NATIVE, "The llama.cpp library could not be loaded", e)
            _state.value = EngineState.Unsupported("On-device AI is not supported on this device.")
            throw LlmException.NativeLibraryUnavailable(e)
        }

        val file = modelRepository.activeModelFile() ?: run {
            _state.value = EngineState.NoModel
            throw LlmException.ModelNotAvailable()
        }

        val available = deviceResources.memoryInfo().availMem
        val required = estimateRequiredBytes(file, config)
        if (available < required) {
            appLog.warn(LogCategory.MODEL, "Not loaded: ${mib(required)} needed, ${mib(available)} free")
            _state.value = EngineState.Unloaded
            throw LlmException.InsufficientMemory(available, required)
        }
        if (deviceResources.thermalLevel() >= ThermalLevel.CRITICAL) {
            appLog.warn(LogCategory.MODEL, "Not loaded: the phone is too hot")
            throw LlmException.Overheated()
        }
        val loadStarted = SystemClock.elapsedRealtime()

        _state.value = EngineState.Loading(0f)
        val threads = deviceResources.recommendedThreads(config.threads)
        // Never cancel a load half-way: the native handle would leak ~1.3 GB.
        suspend fun loadWith(gpuLayers: Int): Long = withContext(inferenceDispatcher + NonCancellable) {
            LlamaNative.loadModel(
                path = file.absolutePath,
                nCtx = config.effectiveContext(),
                nThreads = threads,
                nBatch = N_BATCH,
                useMmap = config.useMmap,
                quantizeKvCache = config.quantizeKvCache,
                nGpuLayers = gpuLayers,
                progress = { progress ->
                    _state.value = EngineState.Loading(progress)
                    true
                },
            )
        }

        // GPU Offload (Vulkan): opt-in, guarded against driver crashes, and always able to fall
        // back to the CPU path, which is the safe default.
        var gpuLayers = 0
        if (config.gpuOffload) {
            gpuGuard.begin()
            val device = withContext(inferenceDispatcher + NonCancellable) { runCatching { LlamaNative.enableGpu() }.getOrDefault("") }
            if (device.isBlank()) {
                gpuGuard.end()
                gpuGuard.lastFallbackReason = "No Vulkan GPU is available on this phone, so the CPU is used."
            } else {
                gpuLayers = GPU_ALL_LAYERS
            }
        }
        val newHandle = try {
            loadWith(gpuLayers)
        } catch (e: IllegalStateException) {
            if (gpuLayers > 0) {
                Log.w(TAG, "GPU load failed, falling back to CPU", e)
                appLog.error(LogCategory.NATIVE, "Loading on the GPU failed; trying the CPU", e)
                gpuGuard.end()
                gpuGuard.lastFallbackReason = "Loading on the GPU failed (${e.message}), so the CPU is used."
                gpuLayers = 0
                try {
                    loadWith(0)
                } catch (cpu: IllegalStateException) {
                    appLog.error(LogCategory.MODEL, "Loading the model failed", cpu)
                    _state.value = EngineState.Error(cpu.message ?: "Failed to load the model")
                    throw LlmException.LoadFailed(cpu.message ?: "Failed to load the model", cpu)
                }
            } else {
                appLog.error(LogCategory.MODEL, "Loading the model failed", e)
                _state.value = EngineState.Error(e.message ?: "Failed to load the model")
                throw LlmException.LoadFailed(e.message ?: "Failed to load the model", e)
            }
        }

        handle = newHandle
        loadedConfig = config
        val description = withContext(inferenceDispatcher + NonCancellable) { LlamaNative.describe(newHandle) }
        runtimeInfo = parseRuntimeInfo(description, threads, file)
        val onGpu = runtimeInfo?.accelerator?.startsWith("GPU") == true
        if (onGpu) {
            gpuGuard.lastFallbackReason = null
            gpuUnverified = true // the guard stays armed until the first generation succeeds
        } else {
            gpuUnverified = false
            if (gpuLayers > 0) gpuGuard.lastFallbackReason = "The GPU could not run this model, so the CPU is used."
            gpuGuard.end()
        }
        Log.i(TAG, "Model loaded: $description")
        runtimeInfo?.let { info ->
            appLog.info(
                LogCategory.MODEL,
                "Loaded ${info.name} (${mib(info.sizeBytes)}) in ${SystemClock.elapsedRealtime() - loadStarted} ms · " +
                    "${info.accelerator} · ${info.threads} threads · context ${info.contextSize} · KV ${info.kvCacheType}",
            )
        }
        _state.value = EngineState.Ready(runtimeInfo!!, null)
        return newHandle
    }

    private suspend fun unloadLocked() {
        cancelWatchdog()
        val engine = handle
        if (engine == 0L) return
        handle = 0L
        runtimeInfo = null
        loadedConfig = null
        withContext(inferenceDispatcher + NonCancellable) { LlamaNative.unloadModel(engine) }
        _state.value = if (modelRepository.readyModelFile() != null) EngineState.Unloaded else EngineState.NoModel
        Log.i(TAG, "Model unloaded")
        appLog.info(LogCategory.MODEL, "Model unloaded")
    }

    /** Auto resolves from the phone's total RAM (stable for the device). */
    private fun ModelConfig.effectiveContext(): Int = resolvedContextSize(deviceResources.memoryInfo().totalMem)

    private fun ModelConfig.requiresReload(other: ModelConfig) =
        contextSize != other.contextSize || useMmap != other.useMmap || quantizeKvCache != other.quantizeKvCache ||
            activeModelId != other.activeModelId || gpuOffload != other.gpuOffload

    /**
     * Weights are memory-mapped, so part of the file can be paged out under pressure; the KV cache
     * and compute buffers are anonymous memory and must fit.
     */
    private fun estimateRequiredBytes(file: File, config: ModelConfig): Long {
        val weights = if (config.useMmap) (file.length() * 0.8).toLong() else file.length()
        val kvPerToken = maxOf(QWEN3_1_7B_KV_BYTES_PER_TOKEN, file.length() / 9_600)
        val kv = (kvPerToken * config.effectiveContext() * if (config.quantizeKvCache) 0.53 else 1.0).toLong()
        return weights + kv + COMPUTE_BUFFER_BYTES + SAFETY_MARGIN_BYTES
    }

    // ------------------------------------------------------------------------------------------ //
    //  Watchdog
    // ------------------------------------------------------------------------------------------ //

    private fun scheduleWatchdog() {
        cancelWatchdog()
        val info = runtimeInfo ?: return
        if (handle == 0L) return
        val minutes = autoUnloadMinutes
        if (minutes <= 0) {
            _state.value = EngineState.Ready(info, null)
            return
        }
        val delayMs = minutes * 60_000L
        _state.value = EngineState.Ready(info, System.currentTimeMillis() + delayMs)
        watchdog = scope.launch {
            delay(delayMs)
            watchdog = null
            if (mutex.tryLock()) {
                try {
                    Log.i(TAG, "Auto-unloading model after $minutes idle minute(s)")
                    appLog.info(LogCategory.MODEL, "Unloading after $minutes idle minute(s)")
                    unloadLocked()
                } finally {
                    mutex.unlock()
                }
            }
        }
    }

    private fun cancelWatchdog() {
        watchdog?.cancel()
        watchdog = null
    }

    // ------------------------------------------------------------------------------------------ //

    /**
     * Runs a blocking native call on the inference thread. If the calling coroutine is cancelled
     * the native code is told to stop, and the coroutine resumes immediately; the single-thread
     * executor guarantees the next native call still waits for this one to return.
     */
    private suspend fun <T> runNativeCancellable(block: () -> T): T = suspendCancellableCoroutine { cont ->
        executor.execute {
            try {
                cont.resume(block())
            } catch (t: Throwable) {
                cont.resumeWithException(t)
            }
        }
        cont.invokeOnCancellation { LlamaNative.stopGeneration() }
    }

    private fun LongArray.toStats() = GenerationStats(
        stopReason = when (getOrElse(0) { 0L }.toInt()) {
            0 -> StopReason.END_OF_TURN
            1 -> StopReason.MAX_TOKENS
            2 -> StopReason.CANCELLED
            else -> StopReason.CONTEXT_FULL
        },
        promptTokens = getOrElse(1) { 0L }.toInt(),
        cachedPromptTokens = getOrElse(2) { 0L }.toInt(),
        generatedTokens = getOrElse(3) { 0L }.toInt(),
        promptEvalMillis = getOrElse(4) { 0L } / 1000,
        generationMillis = getOrElse(5) { 0L } / 1000,
    )

    private fun parseRuntimeInfo(description: String, threads: Int, file: File): ModelRuntimeInfo {
        val obj = runCatching { json.parseToJsonElement(description).jsonObject }.getOrNull()
        fun str(key: String) = obj?.get(key)?.jsonPrimitive?.contentOrNull
        return ModelRuntimeInfo(
            name = str("name")?.takeIf { it.isNotBlank() } ?: file.nameWithoutExtension,
            description = str("description").orEmpty(),
            contextSize = obj?.get("context")?.jsonPrimitive?.intOrNull ?: contextSize,
            threads = threads,
            kvCacheType = str("kvCacheType") ?: "f16",
            sizeBytes = obj?.get("sizeBytes")?.jsonPrimitive?.longOrNull ?: file.length(),
            parameterCount = obj?.get("parameters")?.jsonPrimitive?.longOrNull ?: 0L,
            accelerator = obj?.get("gpuLayers")?.jsonPrimitive?.intOrNull?.takeIf { it > 0 }?.let { layers ->
                val device = str("gpuDevice").orEmpty().substringAfter('(', "").removeSuffix(")").ifBlank { str("gpuDevice").orEmpty() }
                "GPU · ${device.ifBlank { "Vulkan" }} · $layers layers"
            } ?: "CPU",
        )
    }

    private companion object {
        const val TAG = "LocalLlmEngine"
        const val NATIVE_STACK_BYTES = 16L * 1024 * 1024
        const val N_BATCH = 512
        /** More than any supported model has: offload every layer. */
        const val GPU_ALL_LAYERS = 99
        const val QWEN3_1_7B_KV_BYTES_PER_TOKEN = 114_688L // 28 layers x 8 KV heads x 128 x (K+V) x f16
        const val COMPUTE_BUFFER_BYTES = 160L * 1024 * 1024
        const val SAFETY_MARGIN_BYTES = 128L * 1024 * 1024
    }

    private fun mib(bytes: Long): String = "${bytes / (1024 * 1024)} MB"
}
