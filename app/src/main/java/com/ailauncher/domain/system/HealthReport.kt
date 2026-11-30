package com.ailauncher.domain.system

import com.ailauncher.domain.ai.HealthTopic
import com.ailauncher.domain.model.LiveSystemStatus
import com.ailauncher.domain.model.StorageBreakdown
import com.ailauncher.domain.model.SystemDetails
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.util.Locale
import kotlin.math.roundToInt

/** What the get_system_health tool reads on the phone before [HealthReport] turns it into an answer. */
data class HealthInputs(
    val details: SystemDetails,
    val live: LiveSystemStatus,
    /** The opt-in battery history (oldest first); empty while it is off. */
    val batterySamples: List<BatterySample> = emptyList(),
    val batteryHistoryOn: Boolean = false,
    /** Shared storage by category, when the app may read it. */
    val storageBreakdown: StorageBreakdown? = null,
    /** The biggest apps (label, bytes); null without usage access. */
    val largestApps: List<Pair<String, Long>>? = null,
    /** Today's screen time per app (label, millis); null without usage access. */
    val screenTimeToday: List<Pair<String, Long>>? = null,
    /** RAM the loaded AI model takes, when it is loaded. */
    val aiModelBytes: Long? = null,
)

/** The tool card's line and the compact JSON the model reads. */
data class HealthReading(val message: String, val data: JsonObject)

/**
 * AI_CORE (1.12): get_system_health's answer, from the phone's own readings. Pure, so tests can
 * check that every finding comes from a reading. Missing readings are named as such (never
 * guessed), and the JSON stays small: it shares the model's 4096-token context with the chat.
 */
object HealthReport {
    const val NOT_AVAILABLE = "not available on this phone"

    /** Below this share of free space, storage is a finding. */
    const val LOW_STORAGE_FRACTION = 0.10f

    fun build(topic: HealthTopic, input: HealthInputs): HealthReading = when (topic) {
        HealthTopic.OVERVIEW -> overview(input)
        HealthTopic.CPU -> cpu(input)
        HealthTopic.MEMORY -> memory(input)
        HealthTopic.BATTERY -> battery(input)
        HealthTopic.THERMAL -> thermal(input)
        HealthTopic.STORAGE -> storage(input)
        HealthTopic.NETWORK -> network(input)
        HealthTopic.CAPABILITIES -> capabilities(input)
    }

    /** Problems worth telling the user about, across every topic (empty when all is well). */
    fun findings(input: HealthInputs): List<String> = buildList {
        val live = input.live
        val battery = live.battery
        val level = live.thermal?.level
        if (ThermalAdvice.isHot(level, battery?.temperatureC)) add("The phone is hot (${thermalText(input)}).")
        MemoryPressure.of(live.memory).advice?.let { add("Memory is short: $it") }
        live.storage.firstOrNull()?.let { s ->
            val total = s.totalBytes
            if (total > 0 && s.freeBytes.toFloat() / total < LOW_STORAGE_FRACTION) add("Storage is nearly full: ${SystemFormat.bytes(s.freeBytes)} free.")
        }
        battery?.health?.takeIf { it.isNotBlank() && !it.equals("Good", true) && !it.equals("Unknown", true) }
            ?.let { add("Android reports the battery's health as \"$it\".") }
        BatteryHistory.dischargeRate(input.batterySamples)?.takeIf { it.percentPerHour >= BatteryAdvice.FAST_DRAIN_PER_HOUR }
            ?.let { add("The battery is running down fast: about ${it.percentPerHour.roundToInt()}% an hour.") }
        if (battery != null && battery.levelPercent != null && battery.levelPercent <= 15 && battery.plugged == null) add("The battery is low (${battery.levelPercent}%).")
        live.network?.let { n ->
            if (n.type != "Offline" && !n.validated) add("Connected to ${n.type}, but the internet isn't reachable through it.")
            val signal = WifiNames.signalLevel(n.wifi?.rssiDbm)
            if (signal != null && signal <= 1) add("The Wi-Fi signal is weak (${n.wifi?.rssiDbm} dBm).")
        }
    }

    // ================================================================================ topics

    private fun overview(input: HealthInputs): HealthReading {
        val live = input.live
        val battery = live.battery
        val storage = live.storage.firstOrNull()
        val findings = findings(input)
        val data = buildJsonObject {
            put("topic", "overview")
            put("battery", battery?.let { batteryLine(it) } ?: NOT_AVAILABLE)
            put("temperature", thermalText(input))
            put("memory", "${SystemFormat.memory(live.memory.availableBytes)} of ${SystemFormat.installedRam(live.memory.totalBytes)} free (${MemoryPressure.of(live.memory).label.lowercase()} pressure)")
            put("storage", storage?.let { "${SystemFormat.bytes(it.freeBytes)} free of ${SystemFormat.bytes(it.capacityBytes ?: it.totalBytes)}" } ?: NOT_AVAILABLE)
            put("network", live.network?.let { networkLine(it) } ?: NOT_AVAILABLE)
            put("running_for", SystemFormat.duration(live.uptimeMillis))
            putStrings("problems", findings)
            put("all_good", findings.isEmpty())
        }
        val message = if (findings.isEmpty()) "No problems found" else "${findings.size} thing${if (findings.size == 1) "" else "s"} to look at"
        return HealthReading(message, data)
    }

    private fun cpu(input: HealthInputs): HealthReading {
        val cpu = input.details.cpu
        val live = input.live
        val roles = CpuRoles.labels(cpu.clusters)
        // Cores are listed slowest first by index on most chips; match the online ones to clusters by speed.
        val online = live.cpuCores.filter { it.online && it.currentKhz != null }
        val data = buildJsonObject {
            put("topic", "cpu")
            put("chip", cpu.name ?: input.details.device.socModel ?: NOT_AVAILABLE)
            put("cores", cpu.cores)
            putJsonArray("clusters") {
                cpu.clusters.forEachIndexed { i, c ->
                    val now = online.filter { core -> core.maxKhz == c.maxKhz }.mapNotNull { it.currentKhz }
                    add(
                        buildJsonObject {
                            put("cores", c.cores)
                            roles.getOrNull(i)?.let { put("role", it) }
                            c.coreName?.let { put("type", it) }
                            c.maxKhz?.let { put("max", SystemFormat.frequency(it)) }
                            if (now.isNotEmpty()) put("now", SystemFormat.frequency(now.max()))
                        },
                    )
                }
            }
            put("online_cores", "${live.cpuCores.count { it.online }} of ${live.cpuCores.size.coerceAtLeast(cpu.cores)}")
            put("load_average", live.loadAverage?.let { "%.2f / %.2f / %.2f (1, 5, 15 min)".format(Locale.US, it.one, it.five, it.fifteen) } ?: NOT_AVAILABLE)
            put("usage_percent", "Android doesn't let apps read the overall CPU usage; core speeds and load show how busy it is")
            cpu.governor?.let { put("governor", it) }
            put("slowed_by_heat", ThermalAdvice.throttling(live.thermal?.level) ?: NOT_AVAILABLE)
            live.gpuBusyPercent?.let { put("gpu_busy", "$it%") }
            val load = live.loadAverage?.one
            if (load != null && cpu.cores > 0 && load > cpu.cores) putStrings("problems", listOf("The load (${"%.1f".format(Locale.US, load)}) is above the number of cores: something is keeping the processor busy."))
        }
        return HealthReading("${cpu.cores} cores" + (cpu.name?.let { " · $it" } ?: ""), data)
    }

    private fun memory(input: HealthInputs): HealthReading {
        val m = input.live.memory
        val pressure = MemoryPressure.of(m)
        val data = buildJsonObject {
            put("topic", "memory")
            put("installed", SystemFormat.installedRam(m.totalBytes))
            put("free_now", SystemFormat.memory(m.availableBytes))
            put("in_use", "${SystemFormat.memory(m.usedBytes)} (${SystemFormat.percent(m.usedFraction)})")
            put("pressure", pressure.label)
            pressure.advice?.let { put("meaning", it) }
            val swap = m.swapTotalBytes
            if (swap != null && swap > 0) put("swap", "${SystemFormat.memory(swap - (m.swapFreeBytes ?: 0))} of ${SystemFormat.memory(swap)} used")
            input.live.appMemoryBytes?.let { put("ai_launcher_uses", SystemFormat.memory(it)) }
            input.aiModelBytes?.let { put("ai_model_loaded", "${SystemFormat.memory(it)} (it frees itself after a few idle minutes)") }
            put("note", "Android keeps RAM full on purpose to open apps faster; low free RAM alone is normal")
        }
        return HealthReading("${SystemFormat.memory(m.availableBytes)} free · ${pressure.label.lowercase()} pressure", data)
    }

    private fun battery(input: HealthInputs): HealthReading {
        val b = input.live.battery
        val rate = BatteryHistory.dischargeRate(input.batterySamples)
        val data = buildJsonObject {
            put("topic", "battery")
            if (b == null) {
                put("battery", NOT_AVAILABLE)
                return@buildJsonObject
            }
            put("level", b.levelPercent?.let { "$it%" } ?: NOT_AVAILABLE)
            put("state", b.state + (b.plugged?.let { " ($it)" } ?: ""))
            put("health", b.health ?: NOT_AVAILABLE)
            put("temperature", b.temperatureC?.let { "${it.roundToInt()} °C" } ?: NOT_AVAILABLE)
            b.cycleCount?.let { put("charge_cycles", it) }
            b.estimatedCapacityMah?.let { put("estimated_capacity", "$it mAh") }
            b.chargeTimeRemainingMillis?.takeIf { it > 0 }?.let { put("full_in", SystemFormat.duration(it)) }
            put("battery_saver", if (input.live.thermal?.powerSaver == true) "on" else "off")
            when {
                rate != null -> {
                    put("drain", "about ${"%.1f".format(Locale.US, rate.percentPerHour)}% an hour since unplugged")
                    rate.hoursLeft?.let { put("time_left_estimate", SystemFormat.duration((it * 3_600_000).toLong())) }
                }
                input.batteryHistoryOn -> put("drain", "not enough history yet (needs 30 minutes off the charger)")
                else -> put("drain", "unknown: battery history is off (System info ▸ Battery)")
            }
            input.screenTimeToday?.takeIf { it.isNotEmpty() }?.let { apps ->
                put("most_screen_time_today", apps.take(3).joinToString(", ") { (label, ms) -> "$label ${SystemFormat.duration(ms)}" })
            }
            put("per_app_battery", "Android shows each app's battery use only in Settings ▸ Battery; screen time is the closest clue here")
            putStrings(
                "tips",
                BatteryAdvice.tips(
                    levelPercent = b.levelPercent,
                    charging = b.plugged != null,
                    temperatureC = b.temperatureC,
                    drainPerHour = rate?.percentPerHour,
                    powerSaver = input.live.thermal?.powerSaver == true,
                    brightness = input.live.display?.brightness,
                    autoBrightness = input.live.display?.autoBrightness,
                ),
            )
        }
        return HealthReading(b?.let { batteryLine(it) } ?: "Battery not readable", data)
    }

    private fun thermal(input: HealthInputs): HealthReading {
        val live = input.live
        val level = live.thermal?.level
        val batteryC = live.battery?.temperatureC
        val hottestRecent = BatteryHistory.hottest(input.batterySamples)
        val data = buildJsonObject {
            put("topic", "thermal")
            put("android_thermal_state", live.thermal?.status ?: NOT_AVAILABLE)
            live.thermal?.headroom?.let { put("headroom", "${(it * 100).roundToInt()}% of the way to slowing down") }
            put("battery_temperature", batteryC?.let { "${it.roundToInt()} °C" } ?: NOT_AVAILABLE)
            val groups = ThermalZones.summarize(live.thermalZones)
            if (groups.isNotEmpty()) {
                put("sensors", groups.filter { it.name != "Other" }.take(4).joinToString(", ") { "${it.name} ${it.celsius.roundToInt()} °C" })
            }
            put("slowed_by_heat", ThermalAdvice.throttling(level) ?: NOT_AVAILABLE)
            put("charging", live.battery?.plugged != null)
            hottestRecent?.temperatureC?.let { put("hottest_battery_last_7_days", "${it.roundToInt()} °C") }
            put("hot", ThermalAdvice.isHot(level, batteryC))
            putStrings("tips", ThermalAdvice.recommendations(level, batteryC, live.battery?.plugged != null))
        }
        return HealthReading(thermalText(input), data)
    }

    private fun storage(input: HealthInputs): HealthReading {
        val volumes = input.live.storage
        val main = volumes.firstOrNull()
        val data = buildJsonObject {
            put("topic", "storage")
            putJsonArray("volumes") {
                volumes.forEach { s ->
                    add(
                        buildJsonObject {
                            put("name", s.name)
                            put("size", SystemFormat.bytes(s.capacityBytes ?: s.totalBytes))
                            put("free", SystemFormat.bytes(s.freeBytes))
                            put("used", SystemFormat.percent(s.usedFraction))
                        },
                    )
                }
            }
            input.storageBreakdown?.let { b ->
                put(
                    "files_by_type",
                    b.categories.filter { it.bytes > 0 }.sortedByDescending { it.bytes }.take(5)
                        .joinToString(", ") { "${it.category.label} ${SystemFormat.bytes(it.bytes)}" }.ifEmpty { "none found" },
                )
                if (b.downloadsBytes > 0) put("downloads_folder", SystemFormat.bytes(b.downloadsBytes))
            }
            when (val apps = input.largestApps) {
                null -> put("largest_apps", "needs usage access (Settings ▸ Apps ▸ Special access ▸ Usage access) to read app sizes")
                else -> put("largest_apps", apps.take(5).joinToString(", ") { (label, bytes) -> "$label ${SystemFormat.bytes(bytes)}" }.ifEmpty { "none found" })
            }
            if (main != null && main.totalBytes > 0 && main.freeBytes.toFloat() / main.totalBytes < LOW_STORAGE_FRACTION) {
                putStrings("problems", listOf("Less than ${(LOW_STORAGE_FRACTION * 100).roundToInt()}% of storage is free; Android and apps slow down when storage is nearly full."))
            }
            put("free_up_space", "System info ▸ Storage shows big files and exact duplicates to delete")
        }
        return HealthReading(main?.let { "${SystemFormat.bytes(it.freeBytes)} free of ${SystemFormat.bytes(it.capacityBytes ?: it.totalBytes)}" } ?: "Storage not readable", data)
    }

    private fun network(input: HealthInputs): HealthReading {
        val n = input.live.network
        val data = buildJsonObject {
            put("topic", "network")
            if (n == null) {
                put("network", NOT_AVAILABLE)
                return@buildJsonObject
            }
            put("connection", n.type)
            put("internet_works", n.validated)
            put("metered", n.metered)
            if (n.vpn) put("vpn", true)
            n.wifi?.let { w ->
                val level = WifiNames.signalLevel(w.rssiDbm)
                put("wifi_signal", listOfNotNull(WifiNames.signalLabel(level), w.rssiDbm?.let { "$it dBm" }).joinToString(", ").ifEmpty { NOT_AVAILABLE })
                WifiNames.band(w.frequencyMhz)?.let { put("wifi_band", it) }
                WifiNames.standard(w.standard, w.frequencyMhz)?.let { put("wifi_standard", it) }
                w.linkSpeedMbps?.let { put("link_speed", "$it Mbps") }
            }
            n.downstreamKbps?.let { put("estimated_download", speed(it)) }
            n.upstreamKbps?.let { put("estimated_upload", speed(it)) }
            n.privateDns?.let { put("private_dns", it) }
            put("note", "Speeds are Android's estimate, not a speed test; the Wi-Fi name needs location access, which AI Launcher doesn't ask for")
        }
        return HealthReading(n?.let { networkLine(it) } ?: "Network not readable", data)
    }

    private fun capabilities(input: HealthInputs): HealthReading {
        val d = input.details
        val live = input.live
        val fastestCore = d.cpu.clusters.mapNotNull { it.maxKhz }.maxOrNull()
        val gaming = GamingFit.assess(live.memory.totalBytes, d.gpu.vulkanVersion, d.display?.maxRefreshRateHz, fastestCore, live.thermal?.headroom)
        val data = buildJsonObject {
            put("topic", "capabilities")
            put("chip", d.cpu.name ?: d.device.socModel ?: NOT_AVAILABLE)
            put("ram", SystemFormat.installedRam(live.memory.totalBytes))
            put("gpu", d.gpu.renderer ?: NOT_AVAILABLE)
            put("vulkan", d.gpu.vulkanVersion ?: "not supported")
            d.display?.let { put("screen", "${it.widthPx}×${it.heightPx}, up to ${it.maxRefreshRateHz.roundToInt()} Hz" + if (it.hdr) ", HDR" else "") }
            if (d.cameras.isNotEmpty()) {
                put("cameras", d.cameras.joinToString(", ") { c -> c.facing + (c.megapixels?.let { " ${it.roundToInt()} MP" } ?: "") })
            }
            put("sensors", d.sensors.size)
            d.device.mediaPerformanceClass?.takeIf { it > 0 }?.let { put("media_performance_class", it) }
            put("ai_speedups", aiFeatures(d.cpu.features))
            put("gaming", gaming.verdict)
            putStrings("gaming_reasons", gaming.reasons)
        }
        return HealthReading("Gaming: ${gaming.verdict}", data)
    }

    // ================================================================================ helpers

    /** The Arm instructions llama.cpp uses for faster on-device AI. */
    fun aiFeatures(features: List<String>): String {
        val set = features.map { it.lowercase() }.toSet()
        val found = listOfNotNull(
            "dot product (dotprod)".takeIf { "asimddp" in set || "dotprod" in set },
            "int8 matrix (i8mm)".takeIf { "i8mm" in set },
            "half floats (fp16)".takeIf { "fphp" in set || "asimdhp" in set },
            "SVE".takeIf { "sve" in set },
        )
        return if (found.isEmpty()) "none found (on-device AI runs, just slower)" else found.joinToString(", ")
    }

    private fun batteryLine(b: com.ailauncher.domain.model.BatteryStatus): String = listOfNotNull(
        b.levelPercent?.let { "$it%" },
        b.state.lowercase(),
        b.temperatureC?.let { "${it.roundToInt()} °C" },
        b.health?.let { "health ${it.lowercase()}" },
    ).joinToString(", ")

    private fun thermalText(input: HealthInputs): String {
        val status = input.live.thermal?.status
        val c = input.live.battery?.temperatureC
        return listOfNotNull(status?.let { "thermal state ${it.lowercase()}" }, c?.let { "battery ${it.roundToInt()} °C" })
            .joinToString(", ").ifEmpty { NOT_AVAILABLE }
    }

    private fun networkLine(n: com.ailauncher.domain.model.NetworkStatus): String = buildString {
        append(n.type)
        if (n.type != "Offline") append(if (n.validated) ", internet works" else ", no internet")
        WifiNames.signalLabel(WifiNames.signalLevel(n.wifi?.rssiDbm))?.let { append(", signal ").append(it.lowercase()) }
    }

    private fun speed(kbps: Int): String = if (kbps >= 1000) "${(kbps / 1000f).roundToInt()} Mbps" else "$kbps kbps"

    private fun JsonObjectBuilder.putStrings(key: String, values: List<String>) {
        if (values.isEmpty()) return
        putJsonArray(key) { values.forEach { add(it) } }
    }
}
