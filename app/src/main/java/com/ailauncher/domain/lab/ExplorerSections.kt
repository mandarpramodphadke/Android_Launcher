package com.ailauncher.domain.lab

import com.ailauncher.domain.model.SystemDetails
import com.ailauncher.domain.system.SystemFormat

/*
 * DEVELOPER_MODE (1.11): the System Explorer and Android Environment pages. Neither shows nor
 * exports anything that identifies the phone itself: no IMEI, serial number, Android ID or MAC
 * address is read anywhere in the app.
 */

object ExplorerSections {
    fun build(details: SystemDetails, uptimeMillis: Long?, date: (Long) -> String): List<LabSection> {
        val d = details.device
        return buildList {
            add(
                LabSection(
                    "Android",
                    listOfNotNull(
                        "Version" to "Android ${d.androidVersion}",
                        "API level" to d.sdkInt.toString(),
                        d.securityPatch?.let { "Security patch" to it },
                        "Build number" to d.buildNumber,
                        d.incremental?.let { "Incremental" to it },
                        d.buildTimeMillis?.let { "Built" to date(it) },
                        listOfNotNull(d.buildType, d.buildTags).takeIf { it.isNotEmpty() }?.let { "Build type" to it.joinToString(" · ") },
                        d.fingerprint?.let { "Fingerprint" to it },
                    ),
                ),
            )
            add(
                LabSection(
                    "Device",
                    listOfNotNull(
                        "Manufacturer" to d.manufacturer,
                        "Brand" to d.brand,
                        "Model" to d.model,
                        "Code name" to d.device,
                        "Board" to d.board,
                        "Hardware" to d.hardware,
                        d.socModel?.let { "SoC" to listOfNotNull(d.socManufacturer, it).joinToString(" ") },
                    ),
                ),
            )
            add(
                LabSection(
                    "Runtime",
                    listOfNotNull(
                        d.kernel?.let { "Kernel" to it },
                        d.javaVm?.let { "Runtime" to it },
                        details.cpu.architecture?.let { "CPU architecture" to it },
                        "ABIs" to d.abis.joinToString(", ").ifEmpty { "—" },
                        d.bootloader?.let { "Bootloader" to it },
                        d.radioVersion?.let { "Radio (baseband)" to it },
                        d.mediaPerformanceClass?.let { "Media performance class" to it.toString() },
                        uptimeMillis?.let { "Up time" to SystemFormat.duration(it) },
                    ),
                ),
            )
            if (details.allFeatures.isNotEmpty()) {
                add(LabSection("Features (${details.allFeatures.size})", details.allFeatures.map { it to "" }))
            }
        }
    }
}

/** One permission or special access of AI Launcher itself, as the Environment page lists it. */
data class AccessStatus(val name: String, val granted: Boolean?, val note: String? = null)

/** What the Android Environment page shows (read by the data layer). */
data class AndroidEnvironment(
    val defaultLauncher: Boolean,
    val runtimePermissions: List<AccessStatus>,
    val specialAccess: List<AccessStatus>,
    val widgetsSupported: Boolean,
    val widgetProviders: Int?,
    /** Label → value ("Vulkan" → "1.3.128"). */
    val apis: List<Pair<String, String>>,
)

interface EnvironmentRepository {
    suspend fun read(): AndroidEnvironment
}

object EnvironmentSections {
    fun build(env: AndroidEnvironment): List<LabSection> = buildList {
        add(
            LabSection(
                "AI Launcher",
                listOf(
                    "Default home app" to yesNo(env.defaultLauncher),
                    "Widgets" to when {
                        !env.widgetsSupported -> "Not supported"
                        env.widgetProviders != null -> "Supported · ${env.widgetProviders} widget providers installed"
                        else -> "Supported"
                    },
                ),
            ),
        )
        if (env.runtimePermissions.isNotEmpty()) add(LabSection("Permissions", env.runtimePermissions.map { it.name to status(it) }))
        if (env.specialAccess.isNotEmpty()) add(LabSection("Special access", env.specialAccess.map { it.name to status(it) }))
        if (env.apis.isNotEmpty()) add(LabSection("System APIs", env.apis))
    }

    private fun status(a: AccessStatus): String = listOfNotNull(
        when (a.granted) {
            true -> "Allowed"
            false -> "Not allowed"
            null -> "—"
        },
        a.note,
    ).joinToString(" · ")

    private fun yesNo(value: Boolean) = if (value) "Yes" else "No"
}
