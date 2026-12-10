package com.ailauncher.domain.system

import com.ailauncher.domain.ai.InferencePhase
import com.ailauncher.domain.ai.InferenceSnapshot
import com.ailauncher.domain.model.BatteryStatus
import com.ailauncher.domain.model.EngineState
import com.ailauncher.domain.model.GenerationStats
import com.ailauncher.domain.model.ModelRuntimeInfo
import com.ailauncher.domain.model.StopReason
import com.ailauncher.domain.model.StorageStatus
import com.ailauncher.domain.model.ThermalStatus
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** DASHBOARD_INSIGHTS: trends, status labels and the AI performance readings. */
class DashboardInsightsTest {

    @Test
    fun trendComparesTheNewestThirdWithTheOldest() {
        assertThat(Trends.of(listOf(0.2f, 0.2f, 0.3f, 0.4f, 0.5f, 0.6f))).isEqualTo(Trend.RISING)
        assertThat(Trends.of(listOf(0.6f, 0.6f, 0.5f, 0.4f, 0.3f, 0.2f))).isEqualTo(Trend.FALLING)
        assertThat(Trends.of(listOf(0.5f, 0.52f, 0.49f, 0.51f, 0.5f, 0.52f))).isEqualTo(Trend.STEADY)
        // Too few readings, or unreadable ones, say nothing.
        assertThat(Trends.of(listOf(0.1f, 0.9f, 0.9f))).isNull()
        assertThat(Trends.of(List(10) { Float.NaN })).isNull()
        // The margin keeps small wobbles steady.
        assertThat(Trends.of(listOf(0.50f, 0.50f, 0.51f, 0.52f, 0.53f, 0.53f), margin = 0.05f)).isEqualTo(Trend.STEADY)
        assertThat(Trends.of(listOf(0.50f, 0.50f, 0.51f, 0.52f, 0.53f, 0.53f), margin = 0.02f)).isEqualTo(Trend.RISING)
    }

    @Test
    fun statusesNeedAReading() {
        assertThat(MetricStatuses.processor(null)).isNull()
        assertThat(MetricStatuses.processor(Float.NaN)).isNull()
        assertThat(MetricStatuses.thermal(null, null)).isNull()
        assertThat(MetricStatuses.battery(null)).isNull()
        assertThat(MetricStatuses.battery(battery(level = null))).isNull()
        assertThat(MetricStatuses.storage(null)).isNull()
        assertThat(MetricStatuses.storage(StorageStatus("Internal", totalBytes = 0, freeBytes = 0, removable = false))).isNull()
        assertThat(MetricStatuses.aiSpeed(null)).isNull()
        assertThat(MetricStatuses.aiSpeed(0f)).isNull()
    }

    @Test
    fun statusLevels() {
        assertThat(MetricStatuses.processor(0.3f)?.level).isEqualTo(StatusLevel.GOOD)
        assertThat(MetricStatuses.processor(0.7f)?.label).isEqualTo("Busy")
        assertThat(MetricStatuses.processor(0.9f)?.level).isEqualTo(StatusLevel.WARNING)
        assertThat(MetricStatuses.memory(MemoryPressure.CRITICAL).level).isEqualTo(StatusLevel.CRITICAL)
        // The worse of Android's level and the battery's temperature counts.
        assertThat(MetricStatuses.thermal(ThermalStatus("None", null, false, level = 0), 31f)?.label).isEqualTo("Cool")
        assertThat(MetricStatuses.thermal(ThermalStatus("None", null, false, level = 0), 46f)?.label).isEqualTo("Hot")
        assertThat(MetricStatuses.thermal(ThermalStatus("Critical", null, false, level = 4), 30f)?.level).isEqualTo(StatusLevel.CRITICAL)
        assertThat(MetricStatuses.thermal(null, 41f)?.label).isEqualTo("Warm")
        assertThat(MetricStatuses.battery(battery(level = 4))?.level).isEqualTo(StatusLevel.CRITICAL)
        assertThat(MetricStatuses.battery(battery(level = 4, plugged = "USB"))?.label).isEqualTo("Charging")
        assertThat(MetricStatuses.battery(battery(level = 64))?.label).isEqualTo("Good")
        val gb = 1_000_000_000L
        assertThat(MetricStatuses.storage(StorageStatus("Internal", 100 * gb, 3 * gb, false))?.level).isEqualTo(StatusLevel.CRITICAL)
        assertThat(MetricStatuses.storage(StorageStatus("Internal", 100 * gb, 40 * gb, false))?.level).isEqualTo(StatusLevel.GOOD)
        assertThat(MetricStatuses.aiSpeed(12f)?.label).isEqualTo("Fast")
        assertThat(MetricStatuses.aiSpeed(2.5f)?.label).isEqualTo("Slow")
    }

    @Test
    fun aiReadingsAreNeverZeroBeforeTheyAreMeasured() {
        val fresh = InferenceSnapshot()
        assertThat(AiPerformance.writingSpeed(fresh)).isNull()
        assertThat(AiPerformance.tokensPerSecond(AiPerformance.writingSpeed(fresh))).isEqualTo(AiPerformance.NOT_MEASURED)
        assertThat(AiPerformance.seconds(AiPerformance.firstTokenMillis(fresh))).isEqualTo(AiPerformance.NOT_MEASURED)
        assertThat(AiPerformance.promptSpeed(null)).isNull()
        assertThat(AiPerformance.cacheReuse(null)).isNull()
        // A stopped request with nothing written has no speed (GenerationStats would say 0).
        val cancelled = stats(generated = 0, generationMillis = 0)
        assertThat(cancelled.tokensPerSecond).isEqualTo(0f)
        assertThat(AiPerformance.lastWritingSpeed(cancelled)).isNull()
        // A fully cached prompt has no reading speed to report.
        assertThat(AiPerformance.promptSpeed(stats(prompt = 400, cached = 400, promptMillis = 30))).isNull()
    }

    @Test
    fun aiReadingsFromTheEngine() {
        val last = stats(prompt = 500, cached = 300, promptMillis = 1_000, generated = 120, generationMillis = 10_000)
        assertThat(AiPerformance.lastWritingSpeed(last)).isWithin(0.01f).of(12f)
        assertThat(AiPerformance.promptSpeed(last)).isWithin(0.01f).of(200f)
        assertThat(AiPerformance.cacheReuse(last)).isEqualTo("60%")
        // While writing, the live speed wins over the last reply's.
        val writing = InferenceSnapshot(phase = InferencePhase.GENERATING, tokensPerSecond = 7.5f, firstTokenAfterMillis = 900, last = last)
        assertThat(AiPerformance.writingSpeed(writing)).isEqualTo(7.5f)
        assertThat(AiPerformance.seconds(AiPerformance.firstTokenMillis(writing))).isEqualTo("0.9 s")
        assertThat(AiPerformance.writingSpeed(writing.copy(phase = InferencePhase.IDLE))).isWithin(0.01f).of(12f)
        assertThat(AiPerformance.tokensPerSecond(12f)).isEqualTo("12.0 tokens/s")
    }

    @Test
    fun engineStateInWords() {
        val info = ModelRuntimeInfo("Qwen3 1.7B", "", 4096, 4, "q8_0", 1_000_000_000, 1_700_000_000)
        val idle = InferenceSnapshot()
        assertThat(AiPerformance.state(EngineState.Loading(0.42f), idle)).isEqualTo("Loading (42%)")
        assertThat(AiPerformance.state(EngineState.Ready(info, null), idle)).isEqualTo("Ready")
        assertThat(AiPerformance.state(EngineState.Generating(info), InferenceSnapshot(phase = InferencePhase.READING))).isEqualTo("Reading the prompt")
        assertThat(AiPerformance.state(EngineState.Generating(info), InferenceSnapshot(phase = InferencePhase.GENERATING))).isEqualTo("Writing a reply")
        assertThat(AiPerformance.state(EngineState.NoModel, idle)).isEqualTo("No model downloaded")
    }

    private fun battery(level: Int?, plugged: String? = null) = BatteryStatus(
        levelPercent = level,
        state = if (plugged != null) "Charging" else "Discharging",
        plugged = plugged,
        health = "Good",
        temperatureC = 30f,
        voltageMv = 3900,
        technology = "Li-ion",
        currentMilliAmps = null,
        chargeCounterMah = null,
        cycleCount = null,
        chargeTimeRemainingMillis = null,
    )

    private fun stats(prompt: Int = 100, cached: Int = 0, promptMillis: Long = 500, generated: Int = 50, generationMillis: Long = 5_000) =
        GenerationStats(StopReason.END_OF_TURN, prompt, cached, generated, promptMillis, generationMillis)
}
