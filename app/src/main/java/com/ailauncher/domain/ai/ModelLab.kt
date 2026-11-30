package com.ailauncher.domain.ai

import com.ailauncher.domain.model.GenerationStats
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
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
