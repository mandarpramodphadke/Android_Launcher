package com.ailauncher.data.clones

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.UserManager
import com.ailauncher.domain.util.bestEffort
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * APP_CLONES (1.32): how the clone space works.
 *
 * Android has one way for an app outside the system to run a second copy of another app: a
 * work profile, where AI Launcher is the profile owner. Android's own setup screens make it
 * (the same as for a work account), and installs a copy of AI Launcher inside it, which is only
 * a helper: it has no icon there and does nothing on its own. The launcher in the main profile
 * asks the helper to add or remove apps by sending it one intent (a cross-profile intent filter
 * the helper adds at setup), protected by a signature permission, so only AI Launcher can send it.
 */
object CloneProtocol {
    const val ACTION = "com.ailauncher.action.CLONE_SPACE"
    const val EXTRA_COMMAND = "command"
    const val EXTRA_PACKAGE = "package"
    const val EXTRA_LABEL = "label"
    const val EXTRA_SYSTEM = "system"
    const val EXTRA_APKS = "apks"
    const val EXTRA_OUTCOME = "outcome"
    const val EXTRA_OWNER = "owner"
    const val PROFILE_NAME = "Clone space"

    fun admin(context: Context) = ComponentName(context, CloneSpaceAdminReceiver::class.java)

    /** True in the copy of AI Launcher that runs inside its own clone space. */
    fun isHelper(context: Context): Boolean = runCatching {
        context.getSystemService(DevicePolicyManager::class.java)?.isProfileOwnerApp(context.packageName) == true
    }.getOrDefault(false)
}

/** Finishes the clone space once Android has made it (runs inside the new profile). */
object CloneSpaceSetup {
    fun complete(context: Context) {
        val dpm = context.getSystemService(DevicePolicyManager::class.java) ?: return
        if (!dpm.isProfileOwnerApp(context.packageName)) return
        val admin = CloneProtocol.admin(context)
        bestEffort { dpm.setProfileName(admin, CloneProtocol.PROFILE_NAME) }
        // Clones are installed from copies of the apps on the phone, so the clone space must
        // allow installs that aren't from an app store (Android still asks before each one).
        bestEffort { dpm.clearUserRestriction(admin, UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES) }
        // The main profile's request reaches the helper here. Android names this direction
        // "managed can access parent": intents sent in the parent resolve in the managed profile.
        bestEffort {
            dpm.addCrossProfileIntentFilter(
                admin,
                IntentFilter(CloneProtocol.ACTION).apply { addCategory(Intent.CATEGORY_DEFAULT) },
                DevicePolicyManager.FLAG_MANAGED_CAN_ACCESS_PARENT,
            )
        }
        val pm = context.packageManager
        // The helper answers requests only in the clone space (it is off in the main profile,
        // so the request resolves to the clone space alone, without a chooser).
        pm.setComponentEnabledSetting(
            ComponentName(context, "com.ailauncher.presentation.clones.CloneSpaceAgentActivity"),
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP,
        )
        // No AI Launcher icon inside the clone space: the home screen stays the main one.
        bestEffort {
            pm.setComponentEnabledSetting(
                ComponentName(context, "com.ailauncher.presentation.MainActivity"),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
        }
        bestEffort { dpm.setProfileEnabled(admin) }
    }
}

/** The clone space's profile owner (declared in the full manifest only). */
class CloneSpaceAdminReceiver : DeviceAdminReceiver() {
    override fun onProfileProvisioningComplete(context: Context, intent: Intent) {
        CloneSpaceSetup.complete(context)
    }
}

/** Results of installs and removals inside the clone space, passed on to the helper screen. */
class CloneInstallStatusReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        statuses.tryEmit(intent)
    }

    companion object {
        const val ACTION = "com.ailauncher.action.CLONE_INSTALL_STATUS"
        private val statuses = MutableSharedFlow<Intent>(extraBufferCapacity = 8)
        val events: SharedFlow<Intent> = statuses.asSharedFlow()
    }
}
