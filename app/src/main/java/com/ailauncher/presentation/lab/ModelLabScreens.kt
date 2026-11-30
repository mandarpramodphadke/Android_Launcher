package com.ailauncher.presentation.lab

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ailauncher.domain.ai.BenchmarkResult
import com.ailauncher.domain.ai.BenchmarkSummary
import com.ailauncher.domain.ai.CheckResult
import com.ailauncher.domain.ai.CustomSampling
import com.ailauncher.domain.ai.InferencePhase
import com.ailauncher.domain.ai.ModelProfile
import com.ailauncher.domain.model.EngineState
import com.ailauncher.domain.system.SystemFormat
import com.ailauncher.presentation.system.BigValue
import com.ailauncher.presentation.system.CardSegments
import com.ailauncher.presentation.system.DashCard
import com.ailauncher.presentation.system.Footnote
import com.ailauncher.presentation.system.InfoRow
import com.ailauncher.presentation.system.Sparkline
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.roundToInt

// ------------------------------------------------------------------------------- Model Lab

@Composable
fun ModelLabScreen(onBack: () -> Unit, onOpenMonitor: () -> Unit, viewModel: ModelLabViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LabScaffold("Model Lab", onBack) { padding ->
        ModelLabContent(
            state = state,
            padding = padding,
            actions = ModelLabActions(
                onProfile = viewModel::setProfile,
                onCustom = viewModel::setCustom,
                onVerify = viewModel::verifyIntegrity,
                onRedownload = viewModel::redownload,
                onBenchmark = viewModel::runBenchmark,
                onClearBenchmarks = viewModel::clearBenchmarks,
                onOpenMonitor = onOpenMonitor,
            ),
        )
    }
}

internal data class ModelLabActions(
    val onProfile: (ModelProfile) -> Unit = {},
    val onCustom: (CustomSampling) -> Unit = {},
    val onVerify: () -> Unit = {},
    val onRedownload: () -> Unit = {},
    val onBenchmark: (Boolean) -> Unit = {},
    val onClearBenchmarks: () -> Unit = {},
    val onOpenMonitor: () -> Unit = {},
)

@Composable
internal fun ModelLabContent(state: ModelLabUi, padding: PaddingValues, actions: ModelLabActions, firstItem: Int = 0) {
    LabList(padding, rememberLazyListState(firstItem)) {
        item(key = "model") {
            DashCard("Model") {
                val spec = state.spec
                InfoRow("Model", spec?.displayName ?: "—")
                spec?.let { InfoRow("File", SystemFormat.bytes(it.sizeBytes) + if (state.downloaded) " · downloaded" else " · not downloaded") }
                state.contextSize?.let { InfoRow("Context", "$it tokens") }
                InfoRow("Running on", state.loadedOn ?: if (state.config.gpuOffload) "GPU when loaded" else "CPU when loaded")
                InfoRow("Profile", state.config.profile.label)
                TextButton(onClick = actions.onOpenMonitor, modifier = Modifier.padding(top = 4.dp)) { Text("Open Inference Monitor") }
            }
        }
        item(key = "compat") {
            DashCard("Compatibility") {
                if (state.checks.isEmpty()) Footnote("Reading this phone…")
                state.checks.forEach { check ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.Top) {
                        val (icon, tint) = when (check.result) {
                            CheckResult.OK -> Icons.Rounded.CheckCircle to MaterialTheme.colorScheme.primary
                            CheckResult.WARNING -> Icons.Rounded.Warning to MaterialTheme.colorScheme.tertiary
                            CheckResult.PROBLEM -> Icons.Rounded.Error to MaterialTheme.colorScheme.error
                        }
                        Icon(icon, check.result.name.lowercase(), tint = tint, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(check.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(check.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        item(key = "integrity") {
            DashCard("File integrity") {
                val (text, busy) = when (state.integrity) {
                    IntegrityState.NotChecked -> "Compare the model file with its published SHA-256 checksum." to false
                    IntegrityState.Checking -> "Reading the whole file…" to true
                    IntegrityState.Intact -> "Intact: the file matches its published checksum." to false
                    IntegrityState.Damaged -> "Damaged: the file doesn't match its checksum. Download it again." to false
                    IntegrityState.NoChecksum -> "Imported models have no published checksum to compare with." to false
                    IntegrityState.NotDownloaded -> "The model isn't downloaded yet." to false
                }
                Text(text, style = MaterialTheme.typography.bodyMedium)
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = actions.onVerify, enabled = !busy) { Text("Check file") }
                    if (busy) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
                    if (state.integrity == IntegrityState.Damaged) Button(onClick = actions.onRedownload) { Text("Download again") }
                }
            }
        }
        item(key = "profile") {
            DashCard("Profile") {
                CardSegments(ModelProfile.entries.map { it to it.label }, state.config.profile, actions.onProfile, checkMark = false)
                Footnote(state.config.profile.description, Modifier.padding(top = 8.dp))
                if (state.config.profile == ModelProfile.CUSTOM) CustomSamplingEditor(state.config.custom, actions.onCustom)
                Footnote(
                    "Profiles change how replies are sampled and how long they may be, never the context or the tools. " +
                        "Reasoning mode keeps Qwen3's thinking settings in every profile.",
                    Modifier.padding(top = 8.dp),
                )
            }
        }
        item(key = "bench") { BenchmarkCard(state, actions) }
    }
}

@Composable
private fun CustomSamplingEditor(custom: CustomSampling, onChange: (CustomSampling) -> Unit) {
    val temperature = remember(custom) { SliderState(custom.temperature, 0, CustomSampling.MIN_TEMPERATURE..CustomSampling.MAX_TEMPERATURE) }
    val topP = remember(custom) { SliderState(custom.topP, 0, CustomSampling.MIN_TOP_P..1f) }
    val topK = remember(custom) { SliderState(custom.topK.toFloat(), 0, 1f..CustomSampling.MAX_TOP_K.toFloat()) }
    val tokens = remember(custom) { SliderState(custom.maxTokens.toFloat(), 0, CustomSampling.MIN_TOKENS.toFloat()..CustomSampling.MAX_TOKENS.toFloat()) }
    // Saved when the finger lifts, not on every step of the drag.
    val save = { onChange(CustomSampling(temperature.value, topP.value, topK.value.roundToInt(), tokens.value.roundToInt())) }
    Column(Modifier.padding(top = 8.dp)) {
        SliderRow("Temperature", String.format(Locale.US, "%.2f", temperature.value), temperature, save)
        SliderRow("Top-p", String.format(Locale.US, "%.2f", topP.value), topP, save)
        SliderRow("Top-k", topK.value.roundToInt().toString(), topK, save)
        SliderRow("Longest reply", "${tokens.value.roundToInt()} tokens", tokens, save)
        Footnote("Lower temperature and top-p give steadier answers; higher ones more varied answers and more mistakes in tool calls.")
    }
}

@Composable
private fun SliderRow(label: String, value: String, state: SliderState, onDone: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
    Slider(state = state, onValueChange = { state.value = it }, onValueChangeFinished = onDone)
}

@Composable
private fun BenchmarkCard(state: ModelLabUi, actions: ModelLabActions) {
    DashCard("Benchmark") {
        Footnote("Loads the model fresh and writes 64 tokens for the same fixed prompt, on the CPU or the GPU (Vulkan). Takes about a minute; the phone may get warm.")
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FilledTonalButton(onClick = { actions.onBenchmark(false) }, enabled = state.running == null && state.downloaded) { Text("Run on CPU") }
            FilledTonalButton(onClick = { actions.onBenchmark(true) }, enabled = state.running == null && state.downloaded && state.vulkan) { Text("Run on GPU") }
            if (state.running != null) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
        }
        if (state.running != null) Footnote("Running on the ${state.running}…", Modifier.padding(top = 6.dp))
        if (!state.vulkan) Footnote("This phone has no Vulkan GPU, so only the CPU can be measured.", Modifier.padding(top = 6.dp))
        BenchmarkSummary.compare(state.benchmarks)?.let { Text(it, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 10.dp)) }
        state.benchmarks.take(MAX_SHOWN).forEach { BenchmarkRow(it) }
        if (state.benchmarks.isNotEmpty()) {
            TextButton(onClick = actions.onClearBenchmarks) { Text("Clear results") }
        }
    }
}

@Composable
private fun BenchmarkRow(result: BenchmarkResult) {
    val time = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT).format(Instant.ofEpochMilli(result.atMillis).atZone(ZoneId.systemDefault()))
    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Text("${result.backend} · $time", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (result.error != null) {
            Text("Didn't finish: ${result.error}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            return@Column
        }
        result.generationTokensPerSecond?.let { InfoRow("Writing", String.format(Locale.US, "%.1f tokens/s", it)) }
        result.promptTokensPerSecond?.let { InfoRow("Reading the prompt", String.format(Locale.US, "%.0f tokens/s", it)) }
        result.firstTokenMillis?.let { InfoRow("First word after", String.format(Locale.US, "%.1f s", it / 1000f)) }
        InfoRow("Loading", String.format(Locale.US, "%.1f s", result.loadMillis / 1000f))
        result.peakRamBytes?.let { InfoRow("Memory at its highest", SystemFormat.memory(it)) }
        if (result.thermalStart != null && result.thermalEnd != null && result.thermalEnd > result.thermalStart) {
            InfoRow("Temperature", "warmer during the run (level ${result.thermalStart} → ${result.thermalEnd})")
        }
    }
}

private const val MAX_SHOWN = 6

// ------------------------------------------------------------------------ Inference Monitor

@Composable
fun InferenceMonitorScreen(onBack: () -> Unit, viewModel: InferenceMonitorViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.start()
        onPauseOrDispose { viewModel.pause() }
    }
    LabScaffold("Inference Monitor", onBack) { padding -> InferenceMonitorContent(state, padding, onStop = viewModel::stop) }
}

@Composable
internal fun InferenceMonitorContent(state: InferenceMonitorUi, padding: PaddingValues, onStop: () -> Unit) {
    val s = state.snapshot
    LabList(padding) {
        item(key = "now") {
            DashCard("Now") {
                BigValue(s.phase.label, if (s.phase == InferencePhase.IDLE) "Waiting for a message" else "On this phone")
                if (s.phase == InferencePhase.GENERATING || s.phase == InferencePhase.READING) {
                    s.tokensPerSecond?.let { InfoRow("Writing speed", String.format(Locale.US, "%.1f tokens/s", it)) }
                    InfoRow("Tokens written", s.generatedTokens.toString())
                    s.firstTokenAfterMillis?.let { InfoRow("First word after", String.format(Locale.US, "%.1f s", it / 1000f)) }
                    OutlinedButton(onClick = onStop, modifier = Modifier.padding(top = 8.dp)) { Text("Stop") }
                }
                if (state.speedHistory.size >= 2) {
                    Sparkline(state.speedHistory, Modifier.fillMaxWidth().height(56.dp).padding(top = 8.dp), capacity = 60)
                    Footnote("Writing speed over the last minute")
                }
            }
        }
        item(key = "last") {
            DashCard("Last reply") {
                val last = s.last
                if (last == null) {
                    Footnote("Nothing measured since the app started. Ask the assistant something and come back.")
                } else {
                    s.lastOutcome?.let { InfoRow("Outcome", it) }
                    InfoRow("Writing", String.format(Locale.US, "%.1f tokens/s (%d tokens)", last.tokensPerSecond, last.generatedTokens))
                    val fresh = last.promptTokens - last.cachedPromptTokens
                    InfoRow("Prompt", "${last.promptTokens} tokens, ${last.cachedPromptTokens} reused from the cache")
                    if (fresh > 0 && last.promptEvalMillis > 0) InfoRow("Reading the prompt", String.format(Locale.US, "%.0f tokens/s", fresh * 1000f / last.promptEvalMillis))
                    s.lastFirstTokenMillis?.let { InfoRow("First word after", String.format(Locale.US, "%.1f s", it / 1000f)) }
                    s.lastDurationMillis?.let { InfoRow("Whole reply", String.format(Locale.US, "%.1f s", it / 1000f)) }
                    InfoRow("Requests since start", s.requests.toString())
                }
            }
        }
        item(key = "engine") {
            DashCard("Engine") {
                when (val e = state.engine) {
                    is EngineState.Ready -> EngineRows(e.info.name, e.info.accelerator, e.info.contextSize, e.info.threads, e.info.kvCacheType)
                    is EngineState.Generating -> EngineRows(e.info.name, e.info.accelerator, e.info.contextSize, e.info.threads, e.info.kvCacheType)
                    is EngineState.Loading -> InfoRow("State", "Loading (${(e.progress * 100).roundToInt()}%)")
                    EngineState.Unloaded -> InfoRow("State", "Not in memory (loads with the next message)")
                    EngineState.NoModel -> InfoRow("State", "No model downloaded")
                    is EngineState.Error -> InfoRow("State", "Error: ${e.message}")
                    else -> InfoRow("State", e.javaClass.simpleName)
                }
                state.appMemoryBytes?.let { InfoRow("AI Launcher's memory", SystemFormat.memory(it)) }
                state.thermal?.let { InfoRow("Thermal state", it) }
            }
        }
        item(key = "note") {
            Footnote(
                "Measured on the phone while this page is open. Prompts and replies are never shown or stored here.",
                Modifier.padding(horizontal = 8.dp),
            )
        }
    }
}

@Composable
private fun EngineRows(name: String, accelerator: String, context: Int, threads: Int, kv: String) {
    InfoRow("Model", name)
    InfoRow("Running on", accelerator)
    InfoRow("Context", "$context tokens")
    InfoRow("Threads", threads.toString())
    InfoRow("KV cache", kv)
}
