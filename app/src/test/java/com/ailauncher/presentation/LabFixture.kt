package com.ailauncher.presentation

import com.ailauncher.domain.ai.BenchmarkResult
import com.ailauncher.domain.ai.CustomSampling
import com.ailauncher.domain.ai.InferencePhase
import com.ailauncher.domain.ai.InferenceSnapshot
import com.ailauncher.domain.ai.ModelCompatibility
import com.ailauncher.domain.ai.ModelProfile
import com.ailauncher.domain.lab.AccessStatus
import com.ailauncher.domain.lab.AndroidEnvironment
import com.ailauncher.domain.lab.AppComponents
import com.ailauncher.domain.lab.AppDetails
import com.ailauncher.domain.lab.AppPermission
import com.ailauncher.domain.lab.AppReport
import com.ailauncher.domain.lab.AppSizes
import com.ailauncher.domain.lab.EnvironmentSections
import com.ailauncher.domain.lab.ExportedComponent
import com.ailauncher.domain.lab.LogCategory
import com.ailauncher.domain.lab.LogEntry
import com.ailauncher.domain.lab.LogLevel
import com.ailauncher.domain.lab.PermissionKind
import com.ailauncher.domain.model.EngineState
import com.ailauncher.domain.model.GenerationStats
import com.ailauncher.domain.model.ModelConfig
import com.ailauncher.domain.model.ModelRuntimeInfo
import com.ailauncher.domain.model.ModelSpec
import com.ailauncher.domain.model.StopReason
import com.ailauncher.domain.system.SystemFormat
import com.ailauncher.presentation.lab.AppInspectorUi
import com.ailauncher.presentation.lab.InferenceMonitorUi
import com.ailauncher.presentation.lab.IntegrityState
import com.ailauncher.presentation.lab.LogCenterUi
import com.ailauncher.presentation.lab.ModelLabUi
import com.ailauncher.presentation.lab.SectionsUi

/** Made-up Android Lab content for the screenshots. */
object LabFixture {
    private val notes = AppDetails(
        packageName = "com.example.notes", label = "Notes", versionName = "4.2.0", versionCode = 420, minSdk = 26, targetSdk = 35, compileSdk = 35,
        installedAtMillis = 1_760_000_000_000, updatedAtMillis = 1_764_000_000_000, systemApp = false, updatedSystemApp = false, enabled = true,
        debuggable = false, categoryCode = 7, installerPackage = "com.android.vending", launcherActivity = "com.example.notes.MainActivity",
        permissions = listOf(
            AppPermission("android.permission.CAMERA", PermissionKind.RUNTIME, true),
            AppPermission("android.permission.RECORD_AUDIO", PermissionKind.RUNTIME, false),
            AppPermission("android.permission.POST_NOTIFICATIONS", PermissionKind.RUNTIME, true),
            AppPermission("android.permission.SCHEDULE_EXACT_ALARM", PermissionKind.SPECIAL, null),
            AppPermission("android.permission.INTERNET", PermissionKind.NORMAL, null),
            AppPermission("android.permission.RECEIVE_BOOT_COMPLETED", PermissionKind.NORMAL, null),
        ),
        components = AppComponents(24, 5, 7, 2, listOf(ExportedComponent("Activity", "com.example.notes.ShareActivity", null), ExportedComponent("Receiver", "com.example.notes.WidgetProvider", null))),
        sizes = AppSizes(84_000_000, 212_000_000, 31_000_000), batteryOptimized = true,
        signingSha256 = listOf("3A5F09C1D2E4B6A8F0C1D3E5A7B9C2D4E6F8A0B1C3D5E7F9A2B4C6D8E0F1A3B5"), splitApks = 3,
    )

    val inspector = AppInspectorUi(loading = false, details = notes, sections = AppReport.sections(notes, { "2026-11-24 09:41" }, SystemFormat::bytes))

    private val now = System.currentTimeMillis()
    val logs = LogCenterUi(
        total = 6,
        shown = listOf(
            LogEntry(6, now - 20_000, LogLevel.INFO, LogCategory.AI, "Reply: 142 tokens at 18.6 tok/s · prompt 1733 tokens (1701 cached) in 410 ms · end"),
            LogEntry(5, now - 25_000, LogLevel.INFO, LogCategory.TOOL, "set_timer: done in 38 ms"),
            LogEntry(4, now - 60_000, LogLevel.INFO, LogCategory.MODEL, "Loaded Qwen3 1.7B (1056 MB) in 2345 ms · GPU · Adreno (TM) 740 · 4 threads · context 4096 · KV q8_0"),
            LogEntry(3, now - 90_000, LogLevel.WARN, LogCategory.NATIVE, "Loading on the GPU failed; trying the CPU: IllegalStateException: vk::DeviceLostError"),
            LogEntry(2, now - 3_600_000, LogLevel.ERROR, LogCategory.DOWNLOAD, "Calendar refresh failed: IOException: Unable to resolve host <link>"),
            LogEntry(1, now - 7_200_000, LogLevel.INFO, LogCategory.DIAGNOSTIC, "AI Launcher 1.11.0 started · Android 16 (API 36)"),
        ),
        recording = true,
    )

    val environment = SectionsUi(
        loading = false,
        sections = EnvironmentSections.build(
            AndroidEnvironment(
                defaultLauncher = true,
                runtimePermissions = listOf(AccessStatus("Read contacts", true), AccessStatus("Read calendar", true), AccessStatus("Photos", false), AccessStatus("Show notifications", true)),
                specialAccess = listOf(
                    AccessStatus("Usage access", true), AccessStatus("All files access", false), AccessStatus("Notification access", true),
                    AccessStatus("Accessibility service", false), AccessStatus("Exact alarms", true),
                    AccessStatus("Unrestricted battery use", false, "Android may pause the app in the background"),
                    AccessStatus("App standby bucket", null, "Active"),
                ),
                widgetsSupported = true,
                widgetProviders = 37,
                apis = listOf("Vulkan" to "1.3.128", "OpenGL ES" to "3.2", "Biometric unlock" to "Strong (class 3)", "Speech recognition" to "Available", "Photo picker" to "Available"),
            ),
        ),
    )

    // ------------------------------------------------------------------ AI_CORE (1.12)

    private val qwen = ModelSpec("qwen3-1.7b-q4_k_m", "Qwen3 1.7B · Q4_K_M", "q.gguf", "https://example.com/q.gguf", 1_107_000_000, "ab", "Apache-2.0", recommendedRamBytes = 5_500_000_000)

    private fun bench(backend: String, minutesAgo: Long, genMillis: Long, promptMillis: Long, peak: Long, thermalEnd: Int) = BenchmarkResult(
        atMillis = 1_795_000_000_000 - minutesAgo * 60_000, modelId = qwen.id, modelName = qwen.displayName, backend = backend, contextSize = 4096,
        threads = 4, loadMillis = 1_900, promptTokens = 118, promptMillis = promptMillis, firstTokenMillis = promptMillis + 140, generatedTokens = 64,
        generationMillis = genMillis, peakRamBytes = peak, thermalStart = 0, thermalEnd = thermalEnd,
    )

    val modelLab = ModelLabUi(
        spec = qwen,
        config = ModelConfig(profile = ModelProfile.CUSTOM, custom = CustomSampling(0.5f, 0.85f, 30, 640)),
        downloaded = true,
        contextSize = 4096,
        loadedOn = "CPU",
        checks = ModelCompatibility.check(qwen, "good", 11_800_000_000, true, 141_000_000_000, listOf("arm64-v8a"), listOf("asimddp", "fphp"), "1.3.128"),
        vulkan = true,
        integrity = IntegrityState.Intact,
        benchmarks = listOf(
            bench("GPU · Adreno (TM) 740 · 29 layers", 3, 5_300, 610, 1_640_000_000, 1),
            bench("CPU", 6, 6_900, 1_480, 1_520_000_000, 0),
        ),
    )

    val monitor = InferenceMonitorUi(
        snapshot = InferenceSnapshot(
            phase = InferencePhase.GENERATING,
            startedAt = 0,
            firstTokenAfterMillis = 1_240,
            generatedTokens = 87,
            tokensPerSecond = 9.4f,
            last = GenerationStats(StopReason.END_OF_TURN, 2_212, 2_125, 46, 2_050, 4_900),
            lastDurationMillis = 7_300,
            lastFirstTokenMillis = 2_190,
            lastOutcome = "Finished",
            requests = 6,
        ),
        engine = EngineState.Generating(ModelRuntimeInfo("Qwen3-1.7B", "qwen3 1.7B Q4_K - Medium", 4096, 4, "q8_0", 1_107_000_000, 1_720_000_000, "CPU")),
        appMemoryBytes = 1_620_000_000,
        thermal = "Light",
        // A minute of replies: writing, then idle between messages.
        speedHistory = List(60) { i -> if (i % 20 < 12) 8.6f + (i % 5) * 0.3f - (i % 20) * 0.04f else 0f },
    )
}
