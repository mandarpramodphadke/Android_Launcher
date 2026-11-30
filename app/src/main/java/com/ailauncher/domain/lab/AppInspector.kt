package com.ailauncher.domain.lab

import java.util.Locale

/*
 * DEVELOPER_MODE (1.11): the App Inspector. Everything comes from what Android's package manager
 * tells any app about apps it can see (their manifest, versions, permissions). Nothing private
 * of another app (its files, data or settings) is read.
 */

/** A titled group of label/value rows (System Explorer, App Inspector, Android Environment). */
data class LabSection(val title: String, val rows: List<Pair<String, String>>)

data class InstalledApp(
    val packageName: String,
    val label: String,
    val versionName: String?,
    val systemApp: Boolean,
    val launchable: Boolean,
    val updatedAtMillis: Long?,
)

enum class PermissionKind(val label: String) {
    RUNTIME("Asked for at runtime"),
    SPECIAL("Special access (granted in Settings)"),
    NORMAL("Granted at install"),
    SIGNATURE("For system and same-maker apps"),
    OTHER("Other"),
}

data class AppPermission(val name: String, val kind: PermissionKind, val granted: Boolean?)

data class ExportedComponent(val type: String, val name: String, val permission: String?)

data class AppComponents(val activities: Int, val services: Int, val receivers: Int, val providers: Int, val exported: List<ExportedComponent>)

data class AppSizes(val appBytes: Long, val dataBytes: Long, val cacheBytes: Long)

data class AppDetails(
    val packageName: String,
    val label: String,
    val versionName: String?,
    val versionCode: Long,
    val minSdk: Int?,
    val targetSdk: Int,
    val compileSdk: Int?,
    val installedAtMillis: Long?,
    val updatedAtMillis: Long?,
    val systemApp: Boolean,
    val updatedSystemApp: Boolean,
    val enabled: Boolean,
    val debuggable: Boolean,
    /** ApplicationInfo.category (-1 when the app doesn't say). */
    val categoryCode: Int,
    val installerPackage: String?,
    val launcherActivity: String?,
    val permissions: List<AppPermission>,
    val components: AppComponents?,
    /** Null without usage access (Android requires it to read other apps' sizes). */
    val sizes: AppSizes?,
    /** Null when the phone doesn't say. */
    val batteryOptimized: Boolean?,
    val signingSha256: List<String>,
    val splitApks: Int,
)

interface AppInspectorRepository {
    /** The apps this app can see (launchable apps, and system packages Android shows every app). */
    suspend fun apps(): List<InstalledApp>
    suspend fun details(packageName: String): AppDetails?
}

object PermissionNames {
    private val FRIENDLY = mapOf(
        "CAMERA" to "Camera",
        "RECORD_AUDIO" to "Microphone",
        "ACCESS_FINE_LOCATION" to "Precise location",
        "ACCESS_COARSE_LOCATION" to "Approximate location",
        "ACCESS_BACKGROUND_LOCATION" to "Location in the background",
        "READ_CONTACTS" to "Read contacts",
        "WRITE_CONTACTS" to "Change contacts",
        "READ_CALENDAR" to "Read calendar",
        "WRITE_CALENDAR" to "Change calendar",
        "READ_PHONE_STATE" to "Phone status and identity",
        "CALL_PHONE" to "Make phone calls",
        "READ_CALL_LOG" to "Read call log",
        "SEND_SMS" to "Send SMS",
        "READ_SMS" to "Read SMS",
        "RECEIVE_SMS" to "Receive SMS",
        "POST_NOTIFICATIONS" to "Show notifications",
        "READ_MEDIA_IMAGES" to "Photos",
        "READ_MEDIA_VIDEO" to "Videos",
        "READ_MEDIA_AUDIO" to "Music and audio",
        "READ_EXTERNAL_STORAGE" to "Read shared storage",
        "WRITE_EXTERNAL_STORAGE" to "Write shared storage",
        "MANAGE_EXTERNAL_STORAGE" to "All files access",
        "BODY_SENSORS" to "Body sensors",
        "ACTIVITY_RECOGNITION" to "Physical activity",
        "BLUETOOTH_CONNECT" to "Nearby devices (connect)",
        "BLUETOOTH_SCAN" to "Nearby devices (scan)",
        "NEARBY_WIFI_DEVICES" to "Nearby Wi-Fi devices",
        "PACKAGE_USAGE_STATS" to "Usage access",
        "SYSTEM_ALERT_WINDOW" to "Display over other apps",
        "SCHEDULE_EXACT_ALARM" to "Alarms and reminders",
        "REQUEST_INSTALL_PACKAGES" to "Install unknown apps",
        "INTERNET" to "Internet",
        "ACCESS_NETWORK_STATE" to "See network connections",
        "RECEIVE_BOOT_COMPLETED" to "Run at startup",
        "FOREGROUND_SERVICE" to "Run in the foreground",
        "WAKE_LOCK" to "Keep the phone awake",
        "VIBRATE" to "Vibrate",
        "USE_BIOMETRIC" to "Biometrics",
        "QUERY_ALL_PACKAGES" to "See all installed apps",
    )

    /** "android.permission.ACCESS_FINE_LOCATION" → "Precise location"; others are tidied up. */
    fun label(name: String): String {
        val short = name.substringAfterLast('.')
        if (name.startsWith("android.permission.")) FRIENDLY[short]?.let { return it }
        val words = short.replace('_', ' ').lowercase(Locale.ROOT).trim()
        val tidy = words.replaceFirstChar { it.uppercaseChar() }
        return if (name.startsWith("android.permission.") || name.startsWith("com.android.")) tidy else "$tidy ($name)"
    }

    private const val PROTECTION_NORMAL = 0
    private const val PROTECTION_DANGEROUS = 1
    private const val PROTECTION_SIGNATURE = 2
    private const val PROTECTION_INTERNAL = 4
    private const val FLAG_APPOP = 0x40

    /** From PermissionInfo's protection and protection flags (Android 9+). */
    fun kind(protection: Int?, protectionFlags: Int): PermissionKind = when {
        protection == null -> PermissionKind.OTHER
        protection == PROTECTION_DANGEROUS -> PermissionKind.RUNTIME
        protectionFlags and FLAG_APPOP != 0 -> PermissionKind.SPECIAL
        protection == PROTECTION_NORMAL -> PermissionKind.NORMAL
        protection == PROTECTION_SIGNATURE || protection == PROTECTION_INTERNAL -> PermissionKind.SIGNATURE
        else -> PermissionKind.OTHER
    }
}

object AndroidVersions {
    private val NAMES = mapOf(
        21 to "5.0", 22 to "5.1", 23 to "6", 24 to "7.0", 25 to "7.1", 26 to "8.0", 27 to "8.1", 28 to "9", 29 to "10",
        30 to "11", 31 to "12", 32 to "12L", 33 to "13", 34 to "14", 35 to "15", 36 to "16", 37 to "17",
    )

    /** 34 → "API 34 (Android 14)". */
    fun describe(api: Int): String = NAMES[api]?.let { "API $api (Android $it)" } ?: "API $api"
}

object AppNames {
    private val STORES = mapOf(
        "com.android.vending" to "Google Play Store",
        "com.sec.android.app.samsungapps" to "Galaxy Store",
        "com.huawei.appmarket" to "Huawei AppGallery",
        "com.xiaomi.market" to "Xiaomi GetApps",
        "com.heytap.market" to "OPPO App Market",
        "com.amazon.venezia" to "Amazon Appstore",
        "org.fdroid.fdroid" to "F-Droid",
        "com.aurora.store" to "Aurora Store",
        "com.google.android.packageinstaller" to "Package installer (installed from a file)",
        "com.android.packageinstaller" to "Package installer (installed from a file)",
        "com.android.shell" to "ADB (a computer)",
    )

    fun installer(packageName: String?, systemApp: Boolean): String = when {
        packageName == null -> if (systemApp) "Preinstalled" else "Unknown"
        else -> STORES[packageName] ?: packageName
    }

    /** ApplicationInfo.CATEGORY_* values. */
    fun category(code: Int): String? = when (code) {
        0 -> "Game"
        1 -> "Audio"
        2 -> "Video"
        3 -> "Image"
        4 -> "Social"
        5 -> "News"
        6 -> "Maps"
        7 -> "Productivity"
        8 -> "Accessibility"
        else -> null
    }
}

object AppReport {
    /** The App Inspector as sections; [date] formats a timestamp, [size] a byte count. */
    fun sections(d: AppDetails, date: (Long) -> String, size: (Long) -> String): List<LabSection> = buildList {
        add(
            LabSection(
                "App",
                listOfNotNull(
                    "Name" to d.label,
                    "Package" to d.packageName,
                    "Version" to listOfNotNull(d.versionName, "code ${d.versionCode}").joinToString(" · "),
                    AppNames.category(d.categoryCode)?.let { "Category" to it },
                    "Installed from" to AppNames.installer(d.installerPackage, d.systemApp),
                    d.installedAtMillis?.let { "Installed" to date(it) },
                    d.updatedAtMillis?.takeIf { it != d.installedAtMillis }?.let { "Updated" to date(it) },
                    "Type" to when {
                        d.updatedSystemApp -> "System app (updated)"
                        d.systemApp -> "System app"
                        else -> "Installed by you"
                    },
                    if (!d.enabled) "State" to "Disabled" else null,
                    d.launcherActivity?.let { "Opens with" to it.substringAfterLast('.') },
                ),
            ),
        )
        add(
            LabSection(
                "Android versions",
                listOfNotNull(
                    "Target" to AndroidVersions.describe(d.targetSdk),
                    d.minSdk?.let { "Minimum" to AndroidVersions.describe(it) },
                    d.compileSdk?.takeIf { it > 0 }?.let { "Built with" to AndroidVersions.describe(it) },
                    if (d.splitApks > 0) "Split APKs" to d.splitApks.toString() else null,
                    if (d.debuggable) "Debuggable" to "Yes" else null,
                ),
            ),
        )
        add(
            LabSection(
                "Storage and battery",
                listOf(
                    "App size" to (d.sizes?.let { size(it.appBytes) } ?: "Needs usage access"),
                    "Data" to (d.sizes?.let { size(it.dataBytes) } ?: "Needs usage access"),
                    "Cache" to (d.sizes?.let { size(it.cacheBytes) } ?: "Needs usage access"),
                    "Battery optimisation" to when (d.batteryOptimized) {
                        true -> "Optimised"
                        false -> "Not optimised (unrestricted)"
                        null -> "Not available"
                    },
                ),
            ),
        )
        val runtime = d.permissions.filter { it.kind == PermissionKind.RUNTIME }
        if (d.permissions.isNotEmpty()) {
            add(
                LabSection(
                    "Permissions (${d.permissions.size})",
                    PermissionKind.entries.mapNotNull { kind ->
                        val list = d.permissions.filter { it.kind == kind }
                        if (list.isEmpty()) null else kind.label to list.size.toString()
                    } + runtime.map { p ->
                        PermissionNames.label(p.name) to when (p.granted) {
                            true -> "Allowed"
                            false -> "Not allowed"
                            null -> "—"
                        }
                    },
                ),
            )
        }
        d.components?.let { c ->
            add(
                LabSection(
                    "Components",
                    listOf(
                        "Activities" to c.activities.toString(),
                        "Services" to c.services.toString(),
                        "Broadcast receivers" to c.receivers.toString(),
                        "Content providers" to c.providers.toString(),
                        "Open to other apps (exported)" to c.exported.size.toString(),
                    ),
                ),
            )
        }
        if (d.signingSha256.isNotEmpty()) {
            add(LabSection("Signing certificate", d.signingSha256.mapIndexed { i, sha -> (if (d.signingSha256.size > 1) "SHA-256 ${i + 1}" else "SHA-256") to sha.chunked(2).joinToString(":") }))
        }
    }

    /** Plain text to copy or share; the user decides where it goes. */
    fun text(d: AppDetails, date: (Long) -> String, size: (Long) -> String): String =
        sections(d, date, size).joinToString("\n\n") { s -> s.title + "\n" + s.rows.joinToString("\n") { (k, v) -> "$k: $v" } }
}
