package com.ailauncher.domain.ai

import com.ailauncher.domain.model.GenerationParams
import com.ailauncher.domain.model.InferenceMode
import com.ailauncher.domain.model.ModelSpec
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** AI_CORE: Model Lab profiles change sampling only, the compatibility checks name their reasons, benchmarks compare honestly. */
class ModelLabTest {

    @Test
    fun profilesChangeSamplingAndLengthOnly() {
        assertThat(ModelProfiles.params(InferenceMode.FAST_ACTION, ModelProfile.BALANCED)).isEqualTo(GenerationParams.fastAction())
        assertThat(ModelProfiles.params(InferenceMode.REASONING, ModelProfile.BALANCED)).isEqualTo(GenerationParams.reasoning())
        assertThat(ModelProfiles.params(InferenceMode.FAST_ACTION, ModelProfile.FAST).maxTokens).isEqualTo(256)
        assertThat(ModelProfiles.params(InferenceMode.FAST_ACTION, ModelProfile.QUALITY).maxTokens).isEqualTo(768)
        val custom = ModelProfiles.params(InferenceMode.FAST_ACTION, ModelProfile.CUSTOM, CustomSampling(0.3f, 0.9f, 40, 300))
        assertThat(listOf(custom.temperature, custom.topP)).containsExactly(0.3f, 0.9f).inOrder()
        assertThat(custom.topK).isEqualTo(40)
        assertThat(custom.maxTokens).isEqualTo(300)
        // Out-of-range values are pulled back; reasoning keeps Qwen3's thinking sampling.
        val wild = CustomSampling(9f, 0.1f, 999, 1).clamped()
        assertThat(wild).isEqualTo(CustomSampling(CustomSampling.MAX_TEMPERATURE, CustomSampling.MIN_TOP_P, CustomSampling.MAX_TOP_K, CustomSampling.MIN_TOKENS))
        val thinking = ModelProfiles.params(InferenceMode.REASONING, ModelProfile.CUSTOM, CustomSampling(0.1f, 0.5f, 1, 2048))
        assertThat(thinking.temperature).isEqualTo(GenerationParams.reasoning().temperature)
        assertThat(thinking.maxTokens).isEqualTo(4096)
    }

    private val spec = ModelSpec("qwen3-1.7b-q4_k_m", "Qwen3 1.7B", "q.gguf", "https://example.com/q.gguf", 1_100_000_000, "ab", "Apache-2.0", recommendedRamBytes = 5_500_000_000)

    @Test
    fun compatibilityChecksExplainThemselves() {
        val good = ModelCompatibility.check(spec, "best", 11_800_000_000, downloaded = true, freeStorageBytes = 50_000_000_000, abis = listOf("arm64-v8a"), cpuFeatures = listOf("asimddp", "i8mm"), vulkanVersion = "1.3.128")
        assertThat(good.map { it.result }.toSet()).containsExactly(CheckResult.OK)
        assertThat(good.first { it.name.startsWith("Memory") }.detail).isEqualTo("Enough RAM for this model (12 GB)")

        val old = ModelCompatibility.check(spec, "too big", 3_800_000_000, downloaded = false, freeStorageBytes = 600_000_000, abis = listOf("armeabi-v7a"), cpuFeatures = emptyList(), vulkanVersion = null)
        assertThat(old.filter { it.result == CheckResult.PROBLEM }.map { it.name }).containsExactly("64-bit Arm processor", "Memory (RAM)", "Storage").inOrder()
        assertThat(old.filter { it.result == CheckResult.WARNING }.map { it.name }).containsExactly("Dot-product instructions", "Int8 matrix instructions (i8mm)", "GPU (Vulkan)").inOrder()
    }

    private fun run(backend: String, tokensPerSecond: Float, error: String? = null) = BenchmarkResult(
        atMillis = 1, modelId = spec.id, modelName = spec.displayName, backend = backend, contextSize = 4096, threads = 4, loadMillis = 900,
        promptTokens = 120, promptMillis = 1_000, firstTokenMillis = 1_100, generatedTokens = 64, generationMillis = (64_000 / tokensPerSecond).toLong(),
        peakRamBytes = null, thermalStart = 0, thermalEnd = 0, error = error,
    )

    @Test
    fun benchmarksCompareTheLatestGoodRuns() {
        assertThat(BenchmarkSummary.compare(listOf(run("CPU", 8f)))).isNull()
        assertThat(BenchmarkSummary.compare(listOf(run("GPU · Adreno (TM) 740 · 29 layers", 12f), run("CPU", 8f))))
            .isEqualTo("The GPU writes 1.5× faster here (12.0 vs 8.0 tokens/s): GPU offload is worth turning on.")
        assertThat(BenchmarkSummary.compare(listOf(run("GPU · Mali-G615 · 29 layers", 4f), run("CPU", 8f))))
            .isEqualTo("The CPU writes 2.0× faster here (8.0 vs 4.0 tokens/s): keep GPU offload off.")
        assertThat(BenchmarkSummary.compare(listOf(run("GPU · X", 8.3f), run("CPU", 8f)))).startsWith("CPU and GPU write about as fast here")
        // A run that failed doesn't count.
        assertThat(BenchmarkSummary.compare(listOf(run("GPU · X", 0f, error = "Vulkan failed"), run("CPU", 8f)))).isNull()
    }
}
