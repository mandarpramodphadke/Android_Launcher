package com.ailauncher.domain.system

import com.ailauncher.domain.ai.InferencePhase
import com.ailauncher.domain.ai.InferenceSnapshot
import com.ailauncher.domain.model.BatteryStatus
import com.ailauncher.domain.model.EngineState
import com.ailauncher.domain.model.GenerationStats
import com.ailauncher.domain.model.StorageStatus
import com.ailauncher.domain.model.ThermalStatus
import java.util.Locale
import kotlin.math.roundToInt

/*
 * DASHBOARD_INSIGHTS (1.22, full version first): status labels, trends and the AI performance
 * readings of the device dashboard. Pure, so the page and the tests agree. A reading the phone
 * didn't give (or the engine hasn't measured yet) gives null, never 0.
 */

/** Which way a reading is heading over the graph's time span. */
enum class Trend(val arrow: String, val label: String) {
    RISING("↑", "Rising"),
    STEADY("→", "Steady"),
    FALLING("↓", "Falling"),
}

object Trends {
    /** Fewer readings than this say nothing about a direction. */
    const val MIN_POINTS = 6

    /**
     * Compares the average of the newest third of [history] (oldest first) with the oldest third.
     * [margin] is in the history's units: 0.05 is five points of a 0..1 reading.
     */
    fun of(history: List<Float>, margin: Float = 0.05f): Trend? {
        val points = history.filter { it.isFinite() }
        if (points.size < MIN_POINTS) return null
        val third = points.size / 3
        val old = points.take(third).average()
        val new = points.takeLast(third).average()
        return when {
            new - old > margin -> Trend.RISING
            old - new > margin -> Trend.FALLING
            else -> Trend.STEADY
        }
    }
}

/** How a reading is doing, from fine to needing attention now. */
enum class StatusLevel { GOOD, NOTICE, WARNING, CRITICAL }

/** A short label for a metric card ("Normal", "Hot") and its level, which sets the colour. */
data class MetricStatus(val level: StatusLevel, val label: String)

object MetricStatuses {
    fun memory(pressure: MemoryPressure): MetricStatus = when (pressure) {
        MemoryPressure.NORMAL -> MetricStatus(StatusLevel.GOOD, "Normal")
        MemoryPressure.MODERATE -> MetricStatus(StatusLevel.NOTICE, "Moderate")
        MemoryPressure.HIGH -> MetricStatus(StatusLevel.WARNING, "High pressure")
        MemoryPressure.CRITICAL -> MetricStatus(StatusLevel.CRITICAL, "Critical")
    }

    /** From the clock load (0..1, how fast the cores run against their top speed). */
    fun processor(clockLoad: Float?): MetricStatus? = when {
        clockLoad == null || !clockLoad.isFinite() -> null
        clockLoad >= 0.85f -> MetricStatus(StatusLevel.WARNING, "Working hard")
        clockLoad >= 0.6f -> MetricStatus(StatusLevel.NOTICE, "Busy")
        else -> MetricStatus(StatusLevel.GOOD, "Light load")
    }

    /** From Android's thermal level and the battery's temperature, whichever is worse. */
    fun thermal(thermal: ThermalStatus?, batteryC: Float?): MetricStatus? {
        val level = thermal?.level
        if (level == null && batteryC == null) return null
        val l = level ?: 0
        val c = batteryC ?: 0f
        return when {
            l >= 4 || c >= 50f -> MetricStatus(StatusLevel.CRITICAL, "Too hot")
            l >= 3 || c >= ThermalAdvice.HOT_BATTERY_C -> MetricStatus(StatusLevel.WARNING, "Hot")
            l >= 1 || c >= WARM_BATTERY_C -> MetricStatus(StatusLevel.NOTICE, "Warm")
            else -> MetricStatus(StatusLevel.GOOD, "Cool")
        }
    }

    fun battery(battery: BatteryStatus?): MetricStatus? {
        val level = battery?.levelPercent ?: return null
        val charging = battery.plugged != null
        return when {
            charging -> MetricStatus(StatusLevel.GOOD, if (battery.state == "Full") "Full" else "Charging")
            level <= 5 -> MetricStatus(StatusLevel.CRITICAL, "Almost empty")
            level <= 15 -> MetricStatus(StatusLevel.WARNING, "Low")
            level <= 30 -> MetricStatus(StatusLevel.NOTICE, "Getting low")
            else -> MetricStatus(StatusLevel.GOOD, "Good")
        }
    }

    fun storage(storage: StorageStatus?): MetricStatus? {
        if (storage == null || storage.totalBytes <= 0) return null
        val free = storage.freeBytes.toFloat() / storage.totalBytes
        return when {
            free < 0.05f -> MetricStatus(StatusLevel.CRITICAL, "Almost full")
            free < 0.10f -> MetricStatus(StatusLevel.WARNING, "Low on space")
            free < 0.20f -> MetricStatus(StatusLevel.NOTICE, "Filling up")
            else -> MetricStatus(StatusLevel.GOOD, "Plenty of space")
        }
    }

    /** The assistant's writing speed, in tokens a second. */
    fun aiSpeed(tokensPerSecond: Float?): MetricStatus? = when {
        tokensPerSecond == null || !tokensPerSecond.isFinite() || tokensPerSecond <= 0f -> null
        tokensPerSecond >= 8f -> MetricStatus(StatusLevel.GOOD, "Fast")
        tokensPerSecond >= 4f -> MetricStatus(StatusLevel.NOTICE, "Usable")
        else -> MetricStatus(StatusLevel.WARNING, "Slow")
    }

    private const val WARM_BATTERY_C = 40f
}

/** The AI performance page's readings, from the engine's own measurements. */
object AiPerformance {
    const val NOT_MEASURED = "Not measured yet"

    /** What the engine is doing, in words. */
    fun state(engine: EngineState, snapshot: InferenceSnapshot): String = when (engine) {
        EngineState.NoModel -> "No model downloaded"
        EngineState.Unloaded -> "Not in memory (loads with the next message)"
        is EngineState.Loading -> "Loading (${(engine.progress.coerceIn(0f, 1f) * 100).roundToInt()}%)"
        is EngineState.Ready -> "Ready"
        is EngineState.Generating -> if (snapshot.phase == InferencePhase.READING) "Reading the prompt" else "Writing a reply"
        is EngineState.Error -> "Stopped after an error"
        is EngineState.Unsupported -> "Can't run on this phone"
    }

    /** The writing speed now (while writing) or of the last reply; null before anything was measured. */
    fun writingSpeed(snapshot: InferenceSnapshot): Float? {
        val live = snapshot.tokensPerSecond?.takeIf { snapshot.phase == InferencePhase.GENERATING && it.isFinite() && it > 0f }
        return live ?: lastWritingSpeed(snapshot.last)
    }

    fun lastWritingSpeed(stats: GenerationStats?): Float? =
        stats?.takeIf { it.generatedTokens > 0 && it.generationMillis > 0 }?.tokensPerSecond

    /** How fast the last prompt was read (tokens not already in the cache); null when all of it was cached. */
    fun promptSpeed(stats: GenerationStats?): Float? {
        stats ?: return null
        val fresh = stats.promptTokens - stats.cachedPromptTokens
        if (fresh <= 0 || stats.promptEvalMillis <= 0) return null
        return fresh * 1000f / stats.promptEvalMillis
    }

    /** Time to the first word: the request running now, or the last one. */
    fun firstTokenMillis(snapshot: InferenceSnapshot): Long? =
        (snapshot.firstTokenAfterMillis ?: snapshot.lastFirstTokenMillis)?.takeIf { it > 0 }

    fun tokensPerSecond(value: Float?): String = value?.let { String.format(Locale.US, "%.1f tokens/s", it) } ?: NOT_MEASURED

    fun seconds(millis: Long?): String = millis?.let { String.format(Locale.US, "%.1f s", it / 1000f) } ?: NOT_MEASURED

    /** Share of the prompt reused from the cache, as "84%"; null with no prompt measured. */
    fun cacheReuse(stats: GenerationStats?): String? {
        stats ?: return null
        if (stats.promptTokens <= 0) return null
        return SystemFormat.percent(stats.cachedPromptTokens.coerceAtLeast(0).toFloat() / stats.promptTokens)
    }
}
