package com.ailauncher.data.spaces

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import com.ailauncher.domain.lab.AppLog
import com.ailauncher.domain.lab.LogCategory
import com.ailauncher.domain.model.FoundScreen
import com.ailauncher.domain.model.SpaceEntry
import com.ailauncher.domain.model.SpaceMaker
import com.ailauncher.domain.model.SpaceRules
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * PHONE_SPACES (1.31): finds the screens of the phone maker's private-space apps (and of Settings)
 * that other apps may open, and opens the one the user chose. Switching to another Android user is
 * only for system apps, so this never enters a space itself: the maker's screen does, after the
 * phone asks for its own password. The space apps are visible to this app through the full
 * version's `<queries>`.
 */
@Singleton
class PhoneSpaceRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val appLog: AppLog,
) {

    private val pm: PackageManager get() = context.packageManager

    /** The maker of this phone, when the launcher knows where its space lives. */
    val maker: SpaceMaker? = SpaceRules.makerFor(Build.MANUFACTURER)

    /** The exported screens of the space apps, and Settings screens whose names mention a space. */
    suspend fun scan(): List<FoundScreen> = withContext(Dispatchers.IO) {
        val started = System.currentTimeMillis()
        val settings = pm.resolveActivity(Intent(Settings.ACTION_SETTINGS), 0)?.activityInfo?.packageName
        val packages = (SpaceRules.SPACE_PACKAGES + listOfNotNull(settings)).distinct()
        val found = packages.flatMap { pkg -> screensOf(pkg, all = pkg in SpaceRules.SPACE_PACKAGES) }
        appLog.info(LogCategory.DIAGNOSTIC, "Phone space scan: ${found.size} screens in ${System.currentTimeMillis() - started} ms")
        found
    }

    private fun screensOf(packageName: String, all: Boolean): List<FoundScreen> {
        val info = runCatching { packageInfo(packageName) }.getOrNull() ?: return emptyList()
        val appEnabled = info.applicationInfo?.enabled != false
        return info.activities.orEmpty()
            .filter { all || SpaceRules.mentionsSpace(it.name) }
            .map { activity -> screen(activity, appEnabled) }
    }

    private fun screen(activity: ActivityInfo, appEnabled: Boolean): FoundScreen {
        val permission = activity.permission
        return FoundScreen(
            packageName = activity.packageName,
            className = activity.name,
            label = runCatching { activity.loadLabel(pm).toString() }.getOrDefault("").takeIf { it != activity.name }.orEmpty(),
            exported = activity.exported,
            enabled = appEnabled && activity.enabled,
            locked = permission != null && context.checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED,
        )
    }

    private fun packageInfo(packageName: String): PackageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(PackageManager.GET_ACTIVITIES.toLong()))
    } else {
        @Suppress("DEPRECATION")
        pm.getPackageInfo(packageName, PackageManager.GET_ACTIVITIES)
    }

    /**
     * Opens [entry]; false when Android refuses it (gone, not allowed). It is tried as a main
     * screen first and then without an action, since screens declare different ways in.
     */
    fun open(entry: SpaceEntry): Boolean {
        val attempts = listOf(Intent.ACTION_MAIN, null)
        val opened = attempts.any { action ->
            val intent = Intent(action).setClassName(entry.packageName, entry.className).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(intent)
                true
            } catch (_: ActivityNotFoundException) {
                false
            } catch (_: SecurityException) {
                false
            } catch (_: IllegalArgumentException) {
                false
            }
        }
        appLog.info(LogCategory.DIAGNOSTIC, if (opened) "Phone space screen opened" else "Phone space screen refused")
        return opened
    }

    /** Android's security settings, where phones list their private space; false if there is no such page. */
    fun openSecuritySettings(): Boolean = listOf(Settings.ACTION_SECURITY_SETTINGS, Settings.ACTION_PRIVACY_SETTINGS, Settings.ACTION_SETTINGS).any { action ->
        try {
            context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }
}
