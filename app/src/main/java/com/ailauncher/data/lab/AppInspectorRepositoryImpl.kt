package com.ailauncher.data.lab

import android.annotation.SuppressLint
import android.app.usage.StorageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.os.storage.StorageManager
import com.ailauncher.domain.lab.AppComponents
import com.ailauncher.domain.lab.AppDetails
import com.ailauncher.domain.lab.AppInspectorRepository
import com.ailauncher.domain.lab.AppPermission
import com.ailauncher.domain.lab.AppSizes
import com.ailauncher.domain.lab.ExportedComponent
import com.ailauncher.domain.lab.InstalledApp
import com.ailauncher.domain.lab.PermissionKind
import com.ailauncher.domain.lab.PermissionNames
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * DEVELOPER_MODE: the App Inspector's reader. Only the package manager's public view of an app
 * (its manifest, versions, permission grants, signing certificate) is used; another app's files
 * and data are never read. Sizes need usage access, which Android requires for them.
 */
@Singleton
class AppInspectorRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
) : AppInspectorRepository {

    private val pm: PackageManager get() = context.packageManager

    override suspend fun apps(): List<InstalledApp> = withContext(Dispatchers.IO) {
        val launchable = launcherActivities().mapTo(HashSet()) { it.activityInfo.packageName }
        installedPackages().map { info ->
            val app = info.applicationInfo
            InstalledApp(
                packageName = info.packageName,
                label = app?.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() } ?: info.packageName,
                versionName = info.versionName,
                systemApp = app != null && app.flags and ApplicationInfo.FLAG_SYSTEM != 0,
                launchable = info.packageName in launchable,
                updatedAtMillis = info.lastUpdateTime.takeIf { it > 0 },
            )
        }.sortedBy { it.label.lowercase(Locale.getDefault()) }
    }

    override suspend fun details(packageName: String): AppDetails? = withContext(Dispatchers.IO) {
        val full = PackageManager.GET_PERMISSIONS or PackageManager.GET_ACTIVITIES or PackageManager.GET_SERVICES or
            PackageManager.GET_RECEIVERS or PackageManager.GET_PROVIDERS or PackageManager.GET_SIGNING_CERTIFICATES
        // Apps with thousands of components can exceed a binder transaction: fall back to less.
        val info = runCatching { packageInfo(packageName, full) }
            .recoverCatching { packageInfo(packageName, PackageManager.GET_PERMISSIONS or PackageManager.GET_SIGNING_CERTIFICATES) }
            .getOrNull() ?: return@withContext null
        val app = info.applicationInfo ?: return@withContext null
        val withComponents = info.activities != null || info.services != null || info.receivers != null || info.providers != null
        AppDetails(
            packageName = packageName,
            label = app.loadLabel(pm).toString(),
            versionName = info.versionName,
            versionCode = info.longVersionCode,
            minSdk = app.minSdkVersion,
            targetSdk = app.targetSdkVersion,
            compileSdk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) app.compileSdkVersion else null,
            installedAtMillis = info.firstInstallTime.takeIf { it > 0 },
            updatedAtMillis = info.lastUpdateTime.takeIf { it > 0 },
            systemApp = app.flags and ApplicationInfo.FLAG_SYSTEM != 0,
            updatedSystemApp = app.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP != 0,
            enabled = app.enabled,
            debuggable = app.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0,
            categoryCode = app.category,
            installerPackage = runCatching { installer(packageName) }.getOrNull(),
            launcherActivity = runCatching { pm.getLaunchIntentForPackage(packageName)?.component?.className }.getOrNull(),
            permissions = permissions(info),
            components = if (withComponents) components(info) else null,
            sizes = runCatching { sizes(packageName) }.getOrNull(),
            batteryOptimized = runCatching { context.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(packageName)?.not() }.getOrNull(),
            signingSha256 = runCatching { signing(info) }.getOrDefault(emptyList()),
            splitApks = app.splitSourceDirs?.size ?: 0,
        )
    }

    private fun permissions(info: PackageInfo): List<AppPermission> {
        val names = info.requestedPermissions ?: return emptyList()
        val flags = info.requestedPermissionsFlags
        return names.mapIndexed { i, name ->
            val permission = runCatching { pm.getPermissionInfo(name, 0) }.getOrNull()
            val kind = PermissionNames.kind(permission?.protection, permission?.protectionFlags ?: 0)
            // The grant flag only means something for runtime permissions; special access lives elsewhere.
            val granted = if (kind == PermissionKind.RUNTIME) flags?.getOrNull(i)?.let { it and PackageInfo.REQUESTED_PERMISSION_GRANTED != 0 } else null
            AppPermission(name, kind, granted)
        }.distinctBy { it.name }.sortedWith(compareBy<AppPermission> { it.kind.ordinal }.thenBy { PermissionNames.label(it.name) })
    }

    private fun components(info: PackageInfo): AppComponents {
        val exported = buildList {
            info.activities.orEmpty().filter { it.exported }.forEach { add(ExportedComponent("Activity", it.name, it.permission)) }
            info.services.orEmpty().filter { it.exported }.forEach { add(ExportedComponent("Service", it.name, it.permission)) }
            info.receivers.orEmpty().filter { it.exported }.forEach { add(ExportedComponent("Receiver", it.name, it.permission)) }
            info.providers.orEmpty().filter { it.exported }.forEach { add(ExportedComponent("Provider", it.name, it.readPermission ?: it.writePermission)) }
        }
        return AppComponents(
            activities = info.activities?.size ?: 0,
            services = info.services?.size ?: 0,
            receivers = info.receivers?.size ?: 0,
            providers = info.providers?.size ?: 0,
            exported = exported,
        )
    }

    /** Throws SecurityException without usage access. */
    private fun sizes(packageName: String): AppSizes? {
        val stats = context.getSystemService(StorageStatsManager::class.java)
            ?.queryStatsForPackage(StorageManager.UUID_DEFAULT, packageName, Process.myUserHandle()) ?: return null
        return AppSizes(stats.appBytes, stats.dataBytes, stats.cacheBytes)
    }

    private fun signing(info: PackageInfo): List<String> {
        val signing = info.signingInfo ?: return emptyList()
        val certificates = if (signing.hasMultipleSigners()) signing.apkContentsSigners else signing.signingCertificateHistory?.takeLast(1)?.toTypedArray()
        return certificates.orEmpty().map { cert ->
            MessageDigest.getInstance("SHA-256").digest(cert.toByteArray()).joinToString("") { "%02X".format(it) }
        }
    }

    private fun installer(packageName: String): String? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        pm.getInstallSourceInfo(packageName).installingPackageName
    } else {
        @Suppress("DEPRECATION")
        pm.getInstallerPackageName(packageName)
    }

    private fun packageInfo(packageName: String, flags: Int): PackageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(flags.toLong()))
    } else {
        @Suppress("DEPRECATION")
        pm.getPackageInfo(packageName, flags)
    }

    /**
     * The packages Android lets this app see: launchable apps (the launcher's `<queries>`) and
     * system packages visible to every app. That is deliberate: the App Inspector doesn't ask for
     * QUERY_ALL_PACKAGES, which Google Play restricts, and the page says what it can't see.
     */
    @SuppressLint("QueryPermissionsNeeded")
    private fun installedPackages(): List<PackageInfo> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(0))
    } else {
        @Suppress("DEPRECATION")
        pm.getInstalledPackages(0)
    }

    private fun launcherActivities(): List<ResolveInfo> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
    }
}
