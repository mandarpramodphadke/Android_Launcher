package com.ailauncher.data.clones

import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.CrossProfileApps
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.ailauncher.di.ApplicationScope
import com.ailauncher.domain.lab.AppLog
import com.ailauncher.domain.lab.LogCategory
import com.ailauncher.domain.model.AppInfo
import com.ailauncher.domain.model.CloneBlock
import com.ailauncher.domain.model.CloneCommand
import com.ailauncher.domain.model.CloneOutcome
import com.ailauncher.domain.model.CloneSpaceInfo
import com.ailauncher.domain.model.OtherProfile
import com.ailauncher.domain.model.ProfileApp
import com.ailauncher.domain.model.ProfileKind
import com.ailauncher.domain.util.bestEffort
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** What pausing or resuming a profile did. */
enum class PauseResult { DONE, NEEDS_UNLOCK, NOT_HOME_APP, FAILED }

/**
 * APP_CLONES (1.32), the main profile's side: finds the clone space (and any other profile on
 * the phone), lists and opens its apps, pauses it, and builds the requests for its helper
 * (see [CloneProtocol]). WORK_APPS (1.33) uses the same reading, opening and pausing for the app
 * drawer's Work section. Logs counts and outcomes only, never app names.
 */
@Singleton
class CloneSpaceRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    @ApplicationScope private val scope: CoroutineScope,
    private val log: AppLog,
) {
    private val userManager = context.getSystemService(UserManager::class.java)
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val dpm = context.getSystemService(DevicePolicyManager::class.java)
    private val crossProfile = context.getSystemService(CrossProfileApps::class.java)
    private val users = HashMap<Long, UserHandle>()
    private val icons = object : android.util.LruCache<String, Bitmap>(64) {}
    private var listening = false

    private val _info = MutableStateFlow(CloneSpaceInfo())
    val info: StateFlow<CloneSpaceInfo> = _info.asStateFlow()

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) = changed(user)
        override fun onPackageAdded(packageName: String, user: UserHandle) = changed(user)
        override fun onPackageChanged(packageName: String, user: UserHandle) = changed(user)
        override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = changed(user)
        override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = changed(user)
    }

    private val profileReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = refresh()
    }

    private fun changed(user: UserHandle) {
        if (user != Process.myUserHandle()) refresh()
    }

    /** Starts following profile changes (once) and reads the profiles again. */
    fun refresh() {
        if (!listening) {
            listening = true
            bestEffort { launcherApps?.registerCallback(callback, Handler(Looper.getMainLooper())) }
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_MANAGED_PROFILE_ADDED)
                addAction(Intent.ACTION_MANAGED_PROFILE_REMOVED)
                addAction(Intent.ACTION_MANAGED_PROFILE_AVAILABLE)
                addAction(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE)
                addAction(Intent.ACTION_MANAGED_PROFILE_UNLOCKED)
            }
            bestEffort { ContextCompat.registerReceiver(context, profileReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED) }
        }
        scope.launch(Dispatchers.IO) {
            val read = runCatching { read() }.getOrElse { error ->
                log.error(LogCategory.DIAGNOSTIC, "Clones: reading profiles failed", error)
                CloneSpaceInfo(checked = true, block = CloneBlock.NOT_ALLOWED)
            }
            _info.value = read
        }
    }

    private fun read(): CloneSpaceInfo {
        val me = Process.myUserHandle()
        val ours = runCatching { crossProfile?.targetUserProfiles.orEmpty().toSet() }.getOrDefault(emptySet())
        val profiles = userManager?.userProfiles.orEmpty().filter { it != me }.map { user ->
            val serial = userManager?.getSerialNumberForUser(user) ?: -1L
            synchronized(users) { users[serial] = user }
            val apps = runCatching { launcherApps?.getActivityList(null, user).orEmpty() }.getOrDefault(emptyList())
                .filter { it.applicationInfo.packageName != context.packageName }
                .map { ProfileApp(it.applicationInfo.packageName, it.name, it.label?.toString()?.trim().orEmpty().ifEmpty { it.applicationInfo.packageName }, serial) }
            OtherProfile(
                serial = serial,
                kind = kindOf(user, user in ours),
                paused = runCatching { userManager?.isQuietModeEnabled(user) == true }.getOrDefault(false),
                apps = apps,
            )
        }
        val space = profiles.firstOrNull { it.kind == ProfileKind.CLONE_SPACE }
        val supported = context.packageManager.hasSystemFeature(PackageManager.FEATURE_MANAGED_USERS)
        val allowed = supported && runCatching { dpm?.isProvisioningAllowed(DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE) == true }.getOrDefault(false)
        val others = profiles.filter { it.kind != ProfileKind.CLONE_SPACE }
        val block = when {
            space != null -> null
            !supported -> CloneBlock.NOT_SUPPORTED
            allowed -> null
            others.any { it.kind == ProfileKind.WORK || it.kind == ProfileKind.OTHER } -> CloneBlock.PROFILE_EXISTS
            else -> CloneBlock.NOT_ALLOWED
        }
        log.info(LogCategory.DIAGNOSTIC, "Clones: ${profiles.size} other profile(s), clone space ${if (space != null) "found with ${space.apps.size} app(s)" else if (allowed) "can be made" else "not available"}")
        return CloneSpaceInfo(space = space, canCreate = space == null && allowed, block = block, others = others, checked = true)
    }

    private fun kindOf(user: UserHandle, ours: Boolean): ProfileKind {
        if (ours) return ProfileKind.CLONE_SPACE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            val type = runCatching { launcherApps?.getLauncherUserInfo(user)?.userType }.getOrNull()
            return when (type) {
                UserManager.USER_TYPE_PROFILE_MANAGED -> ProfileKind.WORK
                UserManager.USER_TYPE_PROFILE_CLONE -> ProfileKind.CLONE
                UserManager.USER_TYPE_PROFILE_PRIVATE -> ProfileKind.PRIVATE
                else -> ProfileKind.OTHER
            }
        }
        return ProfileKind.OTHER
    }

    private fun user(serial: Long): UserHandle? =
        synchronized(users) { users[serial] } ?: userManager?.getUserForSerialNumber(serial)

    // ------------------------------------------------------------------------------- requests

    /** Android's own "set up a work profile" screens, with AI Launcher as the clone space's owner. */
    fun setupIntent(): Intent = Intent(DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE)
        .putExtra(DevicePolicyManager.EXTRA_PROVISIONING_DEVICE_ADMIN_COMPONENT_NAME, CloneProtocol.admin(context))
        .putExtra(DevicePolicyManager.EXTRA_PROVISIONING_SKIP_EDUCATION_SCREENS, true)
        .apply {
            // No download of a device-policy app: AI Launcher is the admin itself.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) putExtra(DevicePolicyManager.EXTRA_PROVISIONING_ALLOW_OFFLINE, true)
        }

    /** A request for the helper in the clone space (start it for a result). */
    fun commandIntent(command: CloneCommand, app: AppInfo? = null, packageName: String? = null, label: String? = null): Intent {
        val intent = Intent(CloneProtocol.ACTION).putExtra(CloneProtocol.EXTRA_COMMAND, command.code)
        val pkg = app?.packageName ?: packageName
        if (pkg != null) {
            intent.putExtra(CloneProtocol.EXTRA_PACKAGE, pkg)
            intent.putExtra(CloneProtocol.EXTRA_LABEL, app?.label ?: label ?: pkg)
            val info = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    context.packageManager.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0L))
                } else {
                    @Suppress("DEPRECATION")
                    context.packageManager.getApplicationInfo(pkg, 0)
                }
            }.getOrNull()
            if (info != null) {
                intent.putExtra(CloneProtocol.EXTRA_SYSTEM, (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0)
                // The helper copies the app from its installed files (the APK and any splits).
                val apks = listOfNotNull(info.sourceDir) + info.splitSourceDirs.orEmpty().toList()
                intent.putExtra(CloneProtocol.EXTRA_APKS, apks.toTypedArray())
            }
        }
        return intent
    }

    fun outcome(resultCode: Int, data: Intent?): CloneOutcome = when {
        data?.hasExtra(CloneProtocol.EXTRA_OUTCOME) == true -> CloneOutcome.of(data.getStringExtra(CloneProtocol.EXTRA_OUTCOME))
        resultCode == Activity.RESULT_CANCELED -> CloneOutcome.CANCELLED
        else -> CloneOutcome.FAILED
    }

    fun record(command: CloneCommand, outcome: CloneOutcome) {
        log.info(LogCategory.DIAGNOSTIC, "Clones: ${command.code} → ${outcome.code}")
        refresh()
    }

    // ------------------------------------------------------------------------------- apps

    fun launch(app: ProfileApp, bounds: Rect?, options: Bundle?): Boolean {
        val user = user(app.profile) ?: return false
        return runCatching {
            launcherApps?.startMainActivity(ComponentName(app.packageName, app.activityName), user, bounds, options)
            true
        }.getOrElse {
            log.warn(LogCategory.DIAGNOSTIC, "Clones: launch refused (${it.javaClass.simpleName})")
            false
        }
    }

    /** Android's app info page for the copy in the other profile. */
    fun openAppInfo(app: ProfileApp) {
        val user = user(app.profile) ?: return
        bestEffort { launcherApps?.startAppDetailsActivity(ComponentName(app.packageName, app.activityName), user, null, null) }
    }

    /** Pauses (Android's "work apps off") or resumes a profile. Needs AI Launcher to be the home app. */
    fun setPaused(serial: Long, paused: Boolean): PauseResult {
        val user = user(serial) ?: return PauseResult.FAILED
        return try {
            val done = userManager?.requestQuietModeEnabled(paused, user) == true
            refresh()
            when {
                done -> PauseResult.DONE
                // Turning a profile with its own lock back on: Android asks for that lock first.
                !paused -> PauseResult.NEEDS_UNLOCK
                else -> PauseResult.FAILED
            }
        } catch (_: SecurityException) {
            PauseResult.NOT_HOME_APP
        }
    }

    suspend fun icon(app: ProfileApp, sizePx: Int): Bitmap? {
        icons.get(app.key)?.let { return it }
        return withContext(Dispatchers.IO) {
            val user = user(app.profile) ?: return@withContext null
            runCatching {
                val info = launcherApps?.resolveActivity(Intent(Intent.ACTION_MAIN).setComponent(ComponentName(app.packageName, app.activityName)), user)
                info?.getBadgedIcon(context.resources.displayMetrics.densityDpi)?.toBitmap(sizePx, sizePx)
            }.getOrNull()?.also { icons.put(app.key, it) }
        }
    }
}
