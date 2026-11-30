package com.ailauncher.domain.lab

import com.ailauncher.domain.model.CpuDetails
import com.ailauncher.domain.model.DeviceDetails
import com.ailauncher.domain.model.GpuDetails
import com.ailauncher.domain.model.SystemDetails
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AppInspectorTest {

    @Test
    fun namesPermissions() {
        assertThat(PermissionNames.label("android.permission.ACCESS_FINE_LOCATION")).isEqualTo("Precise location")
        assertThat(PermissionNames.label("android.permission.RECORD_AUDIO")).isEqualTo("Microphone")
        assertThat(PermissionNames.label("android.permission.READ_PHONE_NUMBERS")).isEqualTo("Read phone numbers")
        // An app's own permission keeps its full name, so it can be looked up.
        assertThat(PermissionNames.label("com.whatsapp.permission.MAPS_RECEIVE")).isEqualTo("Maps receive (com.whatsapp.permission.MAPS_RECEIVE)")
    }

    @Test
    fun sortsPermissionsByHowTheyAreGranted() {
        assertThat(PermissionNames.kind(1, 0)).isEqualTo(PermissionKind.RUNTIME)
        assertThat(PermissionNames.kind(0, 0)).isEqualTo(PermissionKind.NORMAL)
        // Signature permissions that users grant in Settings (usage access, all files) are "special".
        assertThat(PermissionNames.kind(2, 0x40)).isEqualTo(PermissionKind.SPECIAL)
        assertThat(PermissionNames.kind(2, 0x10)).isEqualTo(PermissionKind.SIGNATURE)
        assertThat(PermissionNames.kind(null, 0)).isEqualTo(PermissionKind.OTHER)
    }

    @Test
    fun namesVersionsAndInstallers() {
        assertThat(AndroidVersions.describe(34)).isEqualTo("API 34 (Android 14)")
        assertThat(AndroidVersions.describe(32)).isEqualTo("API 32 (Android 12L)")
        assertThat(AndroidVersions.describe(99)).isEqualTo("API 99")
        assertThat(AppNames.installer("com.android.vending", systemApp = false)).isEqualTo("Google Play Store")
        assertThat(AppNames.installer(null, systemApp = true)).isEqualTo("Preinstalled")
        assertThat(AppNames.installer("com.example.store", systemApp = false)).isEqualTo("com.example.store")
        assertThat(AppNames.category(7)).isEqualTo("Productivity")
        assertThat(AppNames.category(-1)).isNull()
    }

    private val details = AppDetails(
        packageName = "com.example.notes", label = "Notes", versionName = "4.2.0", versionCode = 420, minSdk = 26, targetSdk = 35, compileSdk = 35,
        installedAtMillis = 1_000, updatedAtMillis = 2_000, systemApp = false, updatedSystemApp = false, enabled = true, debuggable = false,
        categoryCode = 7, installerPackage = "com.android.vending", launcherActivity = "com.example.notes.MainActivity",
        permissions = listOf(
            AppPermission("android.permission.CAMERA", PermissionKind.RUNTIME, granted = true),
            AppPermission("android.permission.RECORD_AUDIO", PermissionKind.RUNTIME, granted = false),
            AppPermission("android.permission.INTERNET", PermissionKind.NORMAL, granted = null),
        ),
        components = AppComponents(12, 3, 4, 1, listOf(ExportedComponent("Activity", "com.example.notes.ShareActivity", null))),
        sizes = null, batteryOptimized = true, signingSha256 = listOf("AB12CD"), splitApks = 2,
    )

    @Test
    fun describesAnApp() {
        val sections = AppReport.sections(details, { "d$it" }, { "${it}B" }).associate { it.title to it.rows.toMap() }
        val app = sections.getValue("App")
        assertThat(app["Version"]).isEqualTo("4.2.0 · code 420")
        assertThat(app["Installed from"]).isEqualTo("Google Play Store")
        assertThat(app["Updated"]).isEqualTo("d2000")
        assertThat(app["Opens with"]).isEqualTo("MainActivity")
        assertThat(sections.getValue("Android versions")["Target"]).isEqualTo("API 35 (Android 15)")
        // Sizes need usage access: said so, never shown as 0.
        assertThat(sections.getValue("Storage and battery")["App size"]).isEqualTo("Needs usage access")
        val permissions = sections.getValue("Permissions (3)")
        assertThat(permissions["Camera"]).isEqualTo("Allowed")
        assertThat(permissions["Microphone"]).isEqualTo("Not allowed")
        assertThat(permissions[PermissionKind.NORMAL.label]).isEqualTo("1")
        assertThat(sections.getValue("Components")["Open to other apps (exported)"]).isEqualTo("1")
        assertThat(sections.getValue("Signing certificate")["SHA-256"]).isEqualTo("AB:12:CD")
        assertThat(AppReport.text(details, { "d$it" }, { "${it}B" })).startsWith("App\nName: Notes\nPackage: com.example.notes")
    }

    @Test
    fun explorerAndEnvironment() {
        val system = SystemDetails(
            device = DeviceDetails(
                "Example", "Example", "Phone 8", "falcon", "kalama", "qcom", "Qualcomm", "SM8550", "16", 36, "2026-11-05", "BP2A.250605", "6.1.99",
                null, listOf("arm64-v8a"), "ART 2.1.0", 34, fingerprint = "example/falcon/falcon:16/BP2A/1:user/release-keys", buildType = "user",
                buildTags = "release-keys", incremental = "1", buildTimeMillis = 5_000, radioVersion = "g5300",
            ),
            cpu = CpuDetails("SM8550", 8, emptyList(), "aarch64", emptyList(), null),
            gpu = GpuDetails(null, null, null, null, null),
            display = null, cameras = emptyList(), sensors = emptyList(), features = emptyList(),
            allFeatures = listOf("android.hardware.nfc", "android.hardware.vulkan.level"),
        )
        val explorer = ExplorerSections.build(system, uptimeMillis = 3_600_000, date = { "d$it" }).associate { it.title to it.rows.toMap() }
        assertThat(explorer.getValue("Android")["Fingerprint"]).isEqualTo("example/falcon/falcon:16/BP2A/1:user/release-keys")
        assertThat(explorer.getValue("Android")["Build type"]).isEqualTo("user · release-keys")
        assertThat(explorer.getValue("Runtime")["Up time"]).isEqualTo("1 h 0 min")
        assertThat(explorer.getValue("Features (2)")).containsKey("android.hardware.nfc")
        val text = explorer.toString()
        listOf("IMEI", "serial", "Android ID", "MAC").forEach { assertThat(text).doesNotContain(it) }

        val env = EnvironmentSections.build(
            AndroidEnvironment(
                defaultLauncher = true,
                runtimePermissions = listOf(AccessStatus("Read contacts", false)),
                specialAccess = listOf(AccessStatus("Usage access", true), AccessStatus("Unrestricted battery use", false, "Android may pause the app in the background")),
                widgetsSupported = true,
                widgetProviders = 37,
                apis = listOf("Vulkan" to "1.3.128"),
            ),
        ).associate { it.title to it.rows.toMap() }
        assertThat(env.getValue("AI Launcher")["Widgets"]).isEqualTo("Supported · 37 widget providers installed")
        assertThat(env.getValue("Permissions")["Read contacts"]).isEqualTo("Not allowed")
        assertThat(env.getValue("Special access")["Unrestricted battery use"]).isEqualTo("Not allowed · Android may pause the app in the background")
        assertThat(env.getValue("System APIs")["Vulkan"]).isEqualTo("1.3.128")
    }
}
