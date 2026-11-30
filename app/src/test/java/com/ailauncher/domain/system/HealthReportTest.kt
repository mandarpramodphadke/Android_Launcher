package com.ailauncher.domain.system

import com.ailauncher.domain.ai.AppAspect
import com.ailauncher.domain.ai.BenchmarkResult
import com.ailauncher.domain.ai.HealthTopic
import com.ailauncher.domain.ai.InferencePhase
import com.ailauncher.domain.ai.InferenceSnapshot
import com.ailauncher.domain.ai.ModelPerformanceInputs
import com.ailauncher.domain.ai.ModelPerformanceReport
import com.ailauncher.domain.lab.AppDetails
import com.ailauncher.domain.lab.AppPermission
import com.ailauncher.domain.lab.AppSizes
import com.ailauncher.domain.lab.AppToolReport
import com.ailauncher.domain.lab.PermissionKind
import com.ailauncher.domain.model.GenerationStats
import com.ailauncher.domain.model.MemoryStatus
import com.ailauncher.domain.model.StopReason
import com.ailauncher.domain.model.StorageStatus
import com.ailauncher.domain.model.ThermalStatus
import com.ailauncher.domain.model.WifiStatus
import com.ailauncher.presentation.SystemFixture
import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import java.time.ZoneOffset

/** AI_CORE: the troubleshooting tools answer from readings, say what they can't read, and stay small. */
class HealthReportTest {

    private val healthy = HealthInputs(SystemFixture.dashboardDetails, SystemFixture.dashboardLive)

    private fun text(reading: HealthReading, key: String) = reading.data[key]?.jsonPrimitive?.content

    private fun list(reading: HealthReading, key: String) = (reading.data[key] as? JsonArray)?.map { it.jsonPrimitive.content }.orEmpty()

    @Test
    fun aHealthyPhoneHasNoProblems() {
        val overview = HealthReport.build(HealthTopic.OVERVIEW, healthy)
        assertThat(overview.message).isEqualTo("No problems found")
        assertThat((overview.data["all_good"] as JsonPrimitive).content).isEqualTo("true")
        assertThat(overview.data["problems"]).isNull()
        assertThat(text(overview, "battery")).isEqualTo("76%, charging, 33 °C, health good")
    }

    @Test
    fun problemsComeFromReadings() {
        val sick = healthy.copy(
            live = SystemFixture.hotLive.copy(
                memory = MemoryStatus(8_000_000_000, 200_000_000, 300_000_000, true, null, null, 536_870_912),
                storage = listOf(StorageStatus("Internal storage", 128_000_000_000, 6_000_000_000, removable = false)),
                network = SystemFixture.dashboardLive.network?.copy(validated = false, wifi = WifiStatus(-85, 24, 2437, 4)),
            ),
        )
        val problems = list(HealthReport.build(HealthTopic.OVERVIEW, sick), "problems")
        assertThat(problems.joinToString("\n")).contains("The phone is hot (thermal state hot (severe), battery 46 °C)")
        assertThat(problems.any { it.startsWith("Memory is short") }).isTrue()
        assertThat(problems.any { it.startsWith("Storage is nearly full: 6 GB free") }).isTrue()
        assertThat(problems.any { it.contains("internet isn't reachable") }).isTrue()
        assertThat(problems.any { it.contains("Wi-Fi signal is weak (-85 dBm)") }).isTrue()
    }

    @Test
    fun thermalAnswerHasTheStateAndAdvice() {
        val hot = HealthReport.build(HealthTopic.THERMAL, healthy.copy(live = SystemFixture.hotLive))
        assertThat(text(hot, "hot")).isEqualTo("true")
        assertThat(text(hot, "battery_temperature")).isEqualTo("46 °C")
        assertThat(text(hot, "slowed_by_heat")).startsWith("Likely")
        assertThat(text(hot, "sensors")).isEqualTo("Processor 41 °C, Graphics 38 °C, Battery 33 °C, Case (skin) 33 °C")
        assertThat(list(hot, "tips")).contains("Unplug the charger, or use a slower one, until the phone cools down.")
        val cool = HealthReport.build(HealthTopic.THERMAL, healthy)
        assertThat(text(cool, "hot")).isEqualTo("false")
        assertThat(cool.data["tips"]).isNull()
    }

    @Test
    fun batteryDrainNeedsHistoryAndSaysSo() {
        val unplugged = SystemFixture.dashboardLive.copy(battery = SystemFixture.live.battery?.copy(state = "Discharging", plugged = null, levelPercent = 40))
        val noHistory = HealthReport.build(HealthTopic.BATTERY, healthy.copy(live = unplugged))
        assertThat(text(noHistory, "drain")).contains("battery history is off")
        assertThat(text(noHistory, "per_app_battery")).contains("Settings ▸ Battery")

        val now = System.currentTimeMillis()
        val samples = (0..12).map { i -> BatterySample(now - (12 - i) * 10 * 60_000L, 60 - i * 2, false, null, 31f, 4000, null, 0) }
        val draining = HealthReport.build(
            HealthTopic.BATTERY,
            healthy.copy(live = unplugged, batterySamples = samples, batteryHistoryOn = true, screenTimeToday = listOf("YouTube" to 7_200_000L, "Chrome" to 1_800_000L)),
        )
        assertThat(text(draining, "drain")).isEqualTo("about 12.0% an hour since unplugged")
        assertThat(text(draining, "most_screen_time_today")).isEqualTo("YouTube 2 h 0 min, Chrome 30 min")
        assertThat(list(draining, "tips").first()).startsWith("It has been running down at about 12% an hour")
    }

    @Test
    fun storageNamesWhatNeedsUsageAccess() {
        val without = HealthReport.build(HealthTopic.STORAGE, healthy)
        assertThat(text(without, "largest_apps")).contains("needs usage access")
        val with = HealthReport.build(HealthTopic.STORAGE, healthy.copy(largestApps = listOf("Genshin Impact" to 32_000_000_000L, "WhatsApp" to 4_100_000_000L)))
        assertThat(text(with, "largest_apps")).isEqualTo("Genshin Impact 32 GB, WhatsApp 4.1 GB")
        assertThat(with.message).isEqualTo("141 GB free of 256 GB")
    }

    @Test
    fun missingReadingsAreNamedNotGuessed() {
        val bare = healthy.copy(live = SystemFixture.live.copy(battery = null, thermal = null, network = null, loadAverage = null))
        assertThat(text(HealthReport.build(HealthTopic.BATTERY, bare), "battery")).isEqualTo(HealthReport.NOT_AVAILABLE)
        assertThat(text(HealthReport.build(HealthTopic.NETWORK, bare), "network")).isEqualTo(HealthReport.NOT_AVAILABLE)
        val cpu = HealthReport.build(HealthTopic.CPU, bare)
        assertThat(text(cpu, "load_average")).isEqualTo(HealthReport.NOT_AVAILABLE)
        assertThat(text(cpu, "usage_percent")).contains("doesn't let apps read")
        assertThat(text(HealthReport.build(HealthTopic.THERMAL, bare), "android_thermal_state")).isEqualTo(HealthReport.NOT_AVAILABLE)
    }

    @Test
    fun capabilitiesJudgeGamingFromReadings() {
        val caps = HealthReport.build(HealthTopic.CAPABILITIES, healthy)
        assertThat(text(caps, "gaming")).isEqualTo("well suited to demanding games")
        assertThat(text(caps, "speedups_for_this_assistant_only")).isEqualTo("dot product (dotprod), half floats (fp16)")
        val small = HealthReport.build(
            HealthTopic.CAPABILITIES,
            healthy.copy(
                details = SystemFixture.details.copy(gpu = SystemFixture.details.gpu.copy(vulkanVersion = null), display = SystemFixture.details.display?.copy(maxRefreshRateHz = 60f)),
                live = SystemFixture.live.copy(memory = SystemFixture.live.memory.copy(totalBytes = 3_800_000_000)),
            ),
        )
        assertThat(text(small, "gaming")).isEqualTo("best for lighter games")
    }

    @Test
    fun cpuAnswerHasClustersAndLoad() {
        val cpu = HealthReport.build(HealthTopic.CPU, healthy.copy(live = SystemFixture.dashboardLive.copy(loadAverage = com.ailauncher.domain.model.LoadAverage(9.4f, 6f, 4f))))
        val clusters = cpu.data["clusters"].toString()
        assertThat(clusters).contains("\"role\":\"Prime\"")
        assertThat(clusters).contains("\"now\":\"2.98 GHz\"")
        assertThat(text(cpu, "online_cores")).isEqualTo("7 of 8")
        assertThat(list(cpu, "problems").single()).contains("above the number of cores")
    }

    @Test
    fun everyAnswerFitsTheContextBudget() {
        val worst = healthy.copy(
            live = SystemFixture.hotLive.copy(thermal = ThermalStatus("Critical", 1f, powerSaver = true, level = 4)),
            largestApps = List(5) { "Some very long app name number $it" to 9_000_000_000L },
            screenTimeToday = List(3) { "Another long app name $it" to 3_600_000L },
            batteryHistoryOn = true,
        )
        HealthTopic.entries.forEach { topic ->
            // About 4 characters a token: under ~300 tokens of the 4096-token context.
            assertThat(HealthReport.build(topic, worst).data.toString().length).isLessThan(1_300)
        }
    }

    @Test
    fun appDetailsAndPermissions() {
        val details = AppDetails(
            packageName = "com.whatsapp", label = "WhatsApp", versionName = "2.26.21.7", versionCode = 262107, minSdk = 21, targetSdk = 35,
            compileSdk = 35, installedAtMillis = 1_700_000_000_000, updatedAtMillis = 1_795_000_000_000, systemApp = false, updatedSystemApp = false,
            enabled = true, debuggable = false, categoryCode = 4, installerPackage = "com.android.vending", launcherActivity = "com.whatsapp.Main",
            permissions = listOf(
                AppPermission("android.permission.CAMERA", PermissionKind.RUNTIME, true),
                AppPermission("android.permission.READ_CONTACTS", PermissionKind.RUNTIME, true),
                AppPermission("android.permission.ACCESS_FINE_LOCATION", PermissionKind.RUNTIME, false),
                AppPermission("android.permission.INTERNET", PermissionKind.NORMAL, null),
                AppPermission("android.permission.SYSTEM_ALERT_WINDOW", PermissionKind.SPECIAL, null),
            ),
            components = null, sizes = AppSizes(180_000_000, 2_400_000_000, 300_000_000), batteryOptimized = true,
            signingSha256 = listOf("AB"), splitApks = 2,
        )
        val info = AppToolReport.build(details, AppAspect.DETAILS, lastUsedMillis = 1_795_100_000_000, zone = ZoneOffset.UTC)
        assertThat(info.message).isEqualTo("WhatsApp · 2.26.21.7 · 2.9 GB")
        assertThat(text(info, "from")).isEqualTo("Google Play Store")
        assertThat(text(info, "sensitive_access")).isEqualTo("Camera, Read contacts")
        assertThat(text(info, "last_used")).isEqualTo("19 Nov 2026")
        assertThat(text(info, "category")).isEqualTo("Social")
        // No signing certificate or package internals: the user asked about the app, not its build.
        assertThat(info.data.toString()).doesNotContain("AB")

        val perms = AppToolReport.build(details, AppAspect.PERMISSIONS, null)
        assertThat(list(perms, "granted")).containsExactly("Camera", "Read contacts").inOrder()
        assertThat(list(perms, "asked_but_not_granted")).containsExactly("Precise location")
        assertThat(list(perms, "special_access_requested")).containsExactly("Display over other apps")
        assertThat(perms.message).isEqualTo("WhatsApp: 2 permissions granted")

        val noAccess = AppToolReport.build(details.copy(sizes = null), AppAspect.DETAILS, null)
        assertThat(text(noAccess, "size")).isEqualTo("needs usage access to read")
        assertThat(text(noAccess, "last_used")).isEqualTo("unknown")
    }

    @Test
    fun modelPerformanceExplainsSlownessFromMeasurements() {
        val stats = GenerationStats(StopReason.END_OF_TURN, promptTokens = 2200, cachedPromptTokens = 2100, generatedTokens = 62, promptEvalMillis = 2_000, generationMillis = 20_000)
        val bench = BenchmarkResult(
            atMillis = 1, modelId = "m", modelName = "Qwen3 1.7B", backend = "CPU", contextSize = 4096, threads = 4, loadMillis = 900,
            promptTokens = 120, promptMillis = 1_000, firstTokenMillis = 1_100, generatedTokens = 64, generationMillis = 8_000, peakRamBytes = null,
            thermalStart = 0, thermalEnd = 1,
        )
        val (message, data) = ModelPerformanceReport.build(
            ModelPerformanceInputs(
                modelName = "Qwen3 1.7B · Q4_K_M", modelBytes = 1_100_000_000, fit = "good", contextSize = 4096, gpuOffloadSetting = false,
                gpuAvailable = true, loadedOn = "CPU",
                snapshot = InferenceSnapshot(phase = InferencePhase.IDLE, last = stats, lastFirstTokenMillis = 2_300, requests = 3),
                benchmarks = listOf(bench), thermalLevel = 2, powerSaver = true,
            ),
        )
        assertThat(message).isEqualTo("Qwen3 1.7B · Q4_K_M · 3.1 tok/s · CPU")
        assertThat(data["last_reply_speed"]?.jsonPrimitive?.content).isEqualTo("3.1 tokens/s")
        assertThat(data["last_prompt_reading"]?.jsonPrimitive?.content).isEqualTo("50 tokens/s")
        assertThat(data["benchmark_cpu"]?.jsonPrimitive?.content).isEqualTo("8.0 tokens/s")
        val why = (data["why_slower"] as JsonArray).map { it.jsonPrimitive.content }
        assertThat(why.joinToString("\n")).contains("The phone is warm")
        assertThat(why.joinToString("\n")).contains("Battery saver is on")
        assertThat(why.joinToString("\n")).contains("GPU offload (Vulkan) is off")
        assertThat(why.joinToString("\n")).contains("under 4 tokens a second")

        val fresh = ModelPerformanceReport.build(
            ModelPerformanceInputs("Qwen3 1.7B · Q4_K_M", 1_100_000_000, "best", 4096, false, false, null, InferenceSnapshot(), emptyList(), 0, false),
        ).second
        assertThat(fresh["state"]?.jsonPrimitive?.content).isEqualTo("not loaded (it loads with the next message)")
        assertThat(fresh["last_reply_speed"]?.jsonPrimitive?.content).isEqualTo("no reply measured since the app started")
        assertThat(fresh["benchmarks"]?.jsonPrimitive?.content).contains("Model Lab")
        assertThat(fresh["why_slower"]).isNull()
    }
}
