package com.ailauncher.domain.ai

import com.ailauncher.domain.model.GenerationParams
import com.ailauncher.domain.model.GenerationStats
import com.ailauncher.domain.model.InferenceMode
import com.ailauncher.domain.model.ModelSpec
import com.ailauncher.domain.system.SystemFormat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.util.Locale

/*
 * AI_CORE (1.12, full version first): the Model Lab's benchmarks and the Inference Monitor's live
 * view of the engine. Everything is measured on the phone; nothing is sent anywhere.
 */

/** One benchmark run: the same fixed prompt, loaded fresh, on the CPU or the GPU (Vulkan). */
data class BenchmarkResult(
    val id: Long = 0,
    val atMillis: Long,
    val modelId: String,
    val modelName: String,
    /** "CPU" or the GPU the layers ran on ("GPU · Adreno (TM) 740 · 29 layers"). */
    val backend: String,
    val contextSize: Int,
    val threads: Int,
    val loadMillis: Long,
    val promptTokens: Int,
    val promptMillis: Long,
    /** From the start of the request to the first generated token. */
    val firstTokenMillis: Long?,
    val generatedTokens: Int,
    val generationMillis: Long,
    /** AI Launcher's memory (PSS) at its highest during the run, where Android reports it. */
    val peakRamBytes: Long?,
    /** PowerManager thermal level (0..6) before and after. */
    val thermalStart: Int?,
    val thermalEnd: Int?,
    /** Why the run failed, if it did (no GPU, not enough memory, too hot…). */
    val error: String? = null,
) {
    val promptTokensPerSecond: Float? get() = if (promptMillis > 0 && promptTokens > 0) promptTokens * 1000f / promptMillis else null
    val generationTokensPerSecond: Float? get() = if (generationMillis > 0 && generatedTokens > 0) generatedTokens * 1000f / generationMillis else null
    val onGpu: Boolean get() = backend.startsWith("GPU")
}

interface BenchmarkRepository {
    /** Newest first. */
    val results: Flow<List<BenchmarkResult>>
    suspend fun save(result: BenchmarkResult): Long
    suspend fun clear()
}

enum class InferencePhase(val label: String) {
    IDLE("Idle"),
    LOADING("Loading the model"),
    READING("Reading the prompt"),
    GENERATING("Writing"),
}

/** What the engine is doing now, and how the last request went (the Inference Monitor). */
data class InferenceSnapshot(
    val phase: InferencePhase = InferencePhase.IDLE,
    val foreground: Boolean = true,
    /** SystemClock.elapsedRealtime of the request's start. */
    val startedAt: Long? = null,
    val firstTokenAfterMillis: Long? = null,
    val generatedTokens: Int = 0,
    /** Live speed since the first token. */
    val tokensPerSecond: Float? = null,
    val last: GenerationStats? = null,
    val lastDurationMillis: Long? = null,
    val lastFirstTokenMillis: Long? = null,
    /** "Finished", "Stopped", "Failed: …" */
    val lastOutcome: String? = null,
    val requests: Int = 0,
) {
    companion object {
        val IDLE: StateFlow<InferenceSnapshot> = MutableStateFlow(InferenceSnapshot())
    }
}

/** Why inference may be slow, from the readings (pure; the assistant and the Model Lab use it). */
object InferenceAdvice {
    fun tips(
        tokensPerSecond: Float?,
        onGpu: Boolean,
        gpuAvailable: Boolean,
        thermalLevel: Int?,
        modelTooBigForRam: Boolean,
        powerSaver: Boolean,
        contextSize: Int?,
    ): List<String> = buildList {
        if ((thermalLevel ?: 0) >= 2) add("The phone is warm, so Android is slowing the processor down; let it cool and AI replies speed up.")
        if (powerSaver) add("Battery saver is on, which slows the processor; replies are faster with it off.")
        if (modelTooBigForRam) add("The model is large for this phone's memory; a smaller model answers faster.")
        if (!onGpu && gpuAvailable) add("GPU offload (Vulkan) is off; on some phones it is faster. Compare both in Model Lab ▸ Benchmark.")
        if ((contextSize ?: 0) > 4096) add("A context longer than 4096 tokens uses more memory and time per reply.")
        if (tokensPerSecond != null && tokensPerSecond < 4f) add("Replies are being written at under 4 tokens a second; the Fast profile and a smaller model help.")
    }
}

/** What get_model_performance reads before [ModelPerformanceReport] answers. */
data class ModelPerformanceInputs(
    val modelName: String,
    val modelBytes: Long,
    /** "best", "good", "tight" or "too big" for this phone ([com.ailauncher.domain.system.ModelAdvice]). */
    val fit: String?,
    val contextSize: Int,
    val gpuOffloadSetting: Boolean,
    val gpuAvailable: Boolean,
    /** Where the layers run now ("CPU", "GPU · …"), when the model is loaded. */
    val loadedOn: String?,
    val snapshot: InferenceSnapshot,
    /** Newest first. */
    val benchmarks: List<BenchmarkResult>,
    val thermalLevel: Int?,
    val powerSaver: Boolean,
)

/**
 * AI_CORE (1.12): get_model_performance's answer ("why is the AI slow?"), from the engine's own
 * measurements and the Model Lab's benchmarks. Pure; nothing here is estimated from elsewhere.
 */
object ModelPerformanceReport {
    fun build(input: ModelPerformanceInputs): Pair<String, JsonObject> {
        val last = input.snapshot.last
        val latestCpu = input.benchmarks.firstOrNull { !it.onGpu && it.error == null }
        val latestGpu = input.benchmarks.firstOrNull { it.onGpu && it.error == null }
        val speed = last?.tokensPerSecond?.takeIf { it > 0f }
        val data = buildJsonObject {
            put("model", "${input.modelName} (${input.modelBytes / 1_000_000} MB)")
            input.fit?.let { put("fit_for_this_phone", it) }
            put("context", "${input.contextSize} tokens")
            put("state", input.loadedOn?.let { "loaded, running on $it" } ?: "not loaded (it loads with the next message)")
            put("gpu_offload", if (input.gpuOffloadSetting) "on" else if (input.gpuAvailable) "off (Vulkan is available)" else "off (no Vulkan GPU)")
            if (last != null) {
                put("last_reply_speed", speed?.let { "%.1f tokens/s".format(Locale.US, it) } ?: "too short to measure")
                if (last.promptEvalMillis > 0 && last.promptTokens > last.cachedPromptTokens) {
                    put("last_prompt_reading", "%.0f tokens/s".format(Locale.US, (last.promptTokens - last.cachedPromptTokens) * 1000f / last.promptEvalMillis))
                }
                input.snapshot.lastFirstTokenMillis?.let { put("last_wait_for_first_word", "%.1f s".format(Locale.US, it / 1000f)) }
                put("prompt_reused_from_cache", "${last.cachedPromptTokens} of ${last.promptTokens} tokens")
            } else {
                put("last_reply_speed", "no reply measured since the app started")
            }
            latestCpu?.generationTokensPerSecond?.let { put("benchmark_cpu", "%.1f tokens/s".format(Locale.US, it)) }
            latestGpu?.generationTokensPerSecond?.let { put("benchmark_gpu", "%.1f tokens/s".format(Locale.US, it)) }
            if (latestCpu == null && latestGpu == null) put("benchmarks", "none yet (Settings ▸ Model Lab ▸ Benchmark)")
            val tips = InferenceAdvice.tips(
                tokensPerSecond = speed,
                onGpu = input.loadedOn?.startsWith("GPU") ?: input.gpuOffloadSetting,
                gpuAvailable = input.gpuAvailable,
                thermalLevel = input.thermalLevel,
                modelTooBigForRam = input.fit == "tight" || input.fit == "too big",
                powerSaver = input.powerSaver,
                contextSize = input.contextSize,
            )
            if (tips.isNotEmpty()) putJsonArray("why_slower") { tips.forEach { add(it) } }
            put("note", "Speed depends on the phone's processor; the first reply after loading is slower")
        }
        val message = listOfNotNull(input.modelName, speed?.let { "%.1f tok/s".format(Locale.US, it) }, input.loadedOn).joinToString(" · ")
        return message to data
    }
}

/**
 * AI_CORE: how the assistant writes. Profiles change only the sampling and the reply length, never
 * the context size or the tool set, so the cached prompt prefix and tool calling stay the same.
 */
@Serializable
enum class ModelProfile(val label: String, val description: String) {
    FAST("Fast", "Shorter replies that finish sooner"),
    BALANCED("Balanced", "Qwen3's recommended settings"),
    QUALITY("Quality", "Longer, more complete replies"),
    CUSTOM("Custom", "Your own temperature, top-p, top-k and length"),
}

/** The CUSTOM profile's values, kept in range. */
@Serializable
data class CustomSampling(
    val temperature: Float = 0.7f,
    val topP: Float = 0.8f,
    val topK: Int = 20,
    val maxTokens: Int = 512,
) {
    fun clamped() = CustomSampling(
        temperature = temperature.coerceIn(MIN_TEMPERATURE, MAX_TEMPERATURE),
        topP = topP.coerceIn(MIN_TOP_P, 1f),
        topK = topK.coerceIn(1, MAX_TOP_K),
        maxTokens = maxTokens.coerceIn(MIN_TOKENS, MAX_TOKENS),
    )

    companion object {
        const val MIN_TEMPERATURE = 0.1f
        const val MAX_TEMPERATURE = 1.5f
        const val MIN_TOP_P = 0.5f
        const val MAX_TOP_K = 100
        const val MIN_TOKENS = 64
        const val MAX_TOKENS = 2048
    }
}

object ModelProfiles {
    /**
     * The sampling for one reply. Reasoning keeps Qwen3's thinking settings in every profile
     * (greedy or cold sampling makes thinking loop); only its length changes.
     */
    fun params(mode: InferenceMode, profile: ModelProfile, custom: CustomSampling = CustomSampling()): GenerationParams {
        val base = GenerationParams.forMode(mode)
        return when (mode) {
            InferenceMode.FAST_ACTION -> when (profile) {
                ModelProfile.FAST -> base.copy(maxTokens = 256)
                ModelProfile.BALANCED -> base
                ModelProfile.QUALITY -> base.copy(maxTokens = 768)
                ModelProfile.CUSTOM -> custom.clamped().let { c -> base.copy(temperature = c.temperature, topP = c.topP, topK = c.topK, maxTokens = c.maxTokens) }
            }
            InferenceMode.REASONING -> when (profile) {
                ModelProfile.FAST -> base.copy(maxTokens = 1024)
                ModelProfile.BALANCED -> base
                ModelProfile.QUALITY -> base.copy(maxTokens = 3072)
                ModelProfile.CUSTOM -> base.copy(maxTokens = (custom.clamped().maxTokens * 4).coerceIn(1024, 4096))
            }
        }
    }
}

enum class CheckResult { OK, WARNING, PROBLEM }

data class CompatibilityCheck(val name: String, val result: CheckResult, val detail: String)

/** AI_CORE: can this phone run [ModelSpec] well, and why (Model Lab ▸ Compatibility). */
object ModelCompatibility {
    fun check(
        spec: ModelSpec,
        fit: String?,
        totalRamBytes: Long,
        downloaded: Boolean,
        freeStorageBytes: Long?,
        abis: List<String>,
        cpuFeatures: List<String>,
        vulkanVersion: String?,
    ): List<CompatibilityCheck> = buildList {
        val features = cpuFeatures.map { it.lowercase(Locale.ROOT) }.toSet()
        add(
            if ("arm64-v8a" in abis) CompatibilityCheck("64-bit Arm processor", CheckResult.OK, "Needed by the on-device engine")
            else CompatibilityCheck("64-bit Arm processor", CheckResult.PROBLEM, "The engine needs a 64-bit Arm phone (this one reports ${abis.joinToString().ifEmpty { "none" }})"),
        )
        val ram = SystemFormat.installedRam(totalRamBytes)
        add(
            when (fit) {
                "best", "good" -> CompatibilityCheck("Memory (RAM)", CheckResult.OK, "Enough RAM for this model ($ram)")
                "tight" -> CompatibilityCheck("Memory (RAM)", CheckResult.WARNING, "Tight: it runs, but other apps may close and replies are slower")
                else -> CompatibilityCheck("Memory (RAM)", CheckResult.PROBLEM, "Needs more RAM than this phone has; pick a smaller model")
            },
        )
        add(
            when {
                downloaded -> CompatibilityCheck("Storage", CheckResult.OK, "Downloaded (${spec.sizeBytes / 1_000_000} MB)")
                freeStorageBytes == null -> CompatibilityCheck("Storage", CheckResult.WARNING, "Free space unknown; the download needs ${spec.sizeBytes / 1_000_000} MB")
                freeStorageBytes > spec.sizeBytes + STORAGE_MARGIN -> CompatibilityCheck("Storage", CheckResult.OK, "Room for the ${spec.sizeBytes / 1_000_000} MB download")
                else -> CompatibilityCheck("Storage", CheckResult.PROBLEM, "Not enough free space for the ${spec.sizeBytes / 1_000_000} MB download")
            },
        )
        add(
            if ("asimddp" in features || "dotprod" in features) CompatibilityCheck("Dot-product instructions", CheckResult.OK, "Faster prompt reading and writing")
            else CompatibilityCheck("Dot-product instructions", CheckResult.WARNING, "Not found: the model runs, roughly half as fast"),
        )
        add(
            if ("i8mm" in features) CompatibilityCheck("Int8 matrix instructions (i8mm)", CheckResult.OK, "Faster prompt reading")
            else CompatibilityCheck("Int8 matrix instructions (i8mm)", CheckResult.WARNING, "Not found: prompt reading is a little slower"),
        )
        add(
            if (vulkanVersion != null) CompatibilityCheck("GPU (Vulkan $vulkanVersion)", CheckResult.OK, "GPU offload can be tried; compare it with the CPU in Benchmark")
            else CompatibilityCheck("GPU (Vulkan)", CheckResult.WARNING, "No Vulkan GPU: the model runs on the CPU"),
        )
    }

    private const val STORAGE_MARGIN = 500L * 1024 * 1024
}

object BenchmarkSummary {
    /** Which backend writes faster on this phone, from the latest good run of each; null until both ran. */
    fun compare(results: List<BenchmarkResult>): String? {
        val cpu = results.firstOrNull { !it.onGpu && it.error == null }?.generationTokensPerSecond ?: return null
        val gpu = results.firstOrNull { it.onGpu && it.error == null }?.generationTokensPerSecond ?: return null
        val ratio = maxOf(cpu, gpu) / minOf(cpu, gpu)
        val numbers = String.format(Locale.US, "%.1f vs %.1f tokens/s", maxOf(cpu, gpu), minOf(cpu, gpu))
        return when {
            ratio < 1.1f -> String.format(Locale.US, "CPU and GPU write about as fast here (%.1f and %.1f tokens/s); the CPU is the safer choice.", cpu, gpu)
            gpu > cpu -> String.format(Locale.US, "The GPU writes %.1f× faster here (%s): GPU offload is worth turning on.", ratio, numbers)
            else -> String.format(Locale.US, "The CPU writes %.1f× faster here (%s): keep GPU offload off.", ratio, numbers)
        }
    }
}
