package com.ailauncher.presentation.clones

import android.app.Activity
import android.app.PendingIntent
import android.app.admin.DevicePolicyManager
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import androidx.lifecycle.lifecycleScope
import com.ailauncher.data.clones.CloneInstallStatusReceiver
import com.ailauncher.data.clones.CloneProtocol
import com.ailauncher.data.clones.CloneSpaceSetup
import com.ailauncher.domain.model.CloneCommand
import com.ailauncher.domain.model.CloneOutcome
import com.ailauncher.domain.util.bestEffort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * APP_CLONES: runs inside the clone space when Android finishes making it
 * (PROVISIONING_SUCCESSFUL, and ADMIN_POLICY_COMPLIANCE on Android 12+), then closes.
 */
class CloneSpaceSetupActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CloneSpaceSetup.complete(this)
        setResult(RESULT_OK)
        finish()
    }
}

/**
 * APP_CLONES: AI Launcher's helper inside the clone space. The launcher in the main profile
 * starts it with one request ([CloneCommand]) and gets an outcome back. It is disabled in the
 * main profile and protected by a signature permission, so only AI Launcher reaches it.
 *
 * Adding an app copies its installed files into a PackageInstaller session; Android then asks the
 * user to confirm the install (a work profile that isn't company-managed can't install silently).
 */
class CloneSpaceAgentActivity : ComponentActivity() {
    private var status by mutableStateOf("Working…")
    private var finished = false
    private var label = ""

    private val lockSetup = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        finishWith(if (it.resultCode == RESULT_OK) CloneOutcome.DONE else CloneOutcome.CANCELLED)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val context = LocalContext.current
            val dark = isSystemInDarkTheme()
            val scheme = when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
                dark -> darkColorScheme()
                else -> lightColorScheme()
            }
            MaterialTheme(colorScheme = scheme) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Card(Modifier.padding(32.dp)) {
                        Row(Modifier.padding(24.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(Modifier.size(28.dp))
                            Text(status, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        }
        lifecycleScope.launch {
            CloneInstallStatusReceiver.events.collect(::onInstallStatus)
        }
        // After a rotation the request is already running; its answer still arrives above.
        if (savedInstanceState == null) handle(intent)
    }

    private val dpm by lazy { getSystemService(DevicePolicyManager::class.java) }
    private val admin by lazy { CloneProtocol.admin(this) }

    private fun handle(request: Intent) {
        val command = CloneCommand.of(request.getStringExtra(CloneProtocol.EXTRA_COMMAND))
        if (command == null) return finishWith(CloneOutcome.FAILED)
        val owner = dpm?.isProfileOwnerApp(packageName) == true
        if (command == CloneCommand.STATUS) return finishWith(if (owner) CloneOutcome.DONE else CloneOutcome.NOT_OWNER)
        if (!owner) return finishWith(CloneOutcome.NOT_OWNER)
        val pkg = request.getStringExtra(CloneProtocol.EXTRA_PACKAGE)
        label = request.getStringExtra(CloneProtocol.EXTRA_LABEL) ?: pkg.orEmpty()
        when (command) {
            CloneCommand.CLONE -> clone(
                pkg ?: return finishWith(CloneOutcome.FAILED),
                system = request.getBooleanExtra(CloneProtocol.EXTRA_SYSTEM, false),
                apks = request.getStringArrayExtra(CloneProtocol.EXTRA_APKS).orEmpty().toList(),
            )
            CloneCommand.REMOVE -> remove(pkg ?: return finishWith(CloneOutcome.FAILED))
            CloneCommand.SET_LOCK -> runCatching { lockSetup.launch(Intent(DevicePolicyManager.ACTION_SET_NEW_PASSWORD)) }
                .onFailure { finishWith(CloneOutcome.FAILED) }
            CloneCommand.DELETE_SPACE -> runCatching {
                // Android removes the whole work profile, its apps and their data.
                dpm?.wipeData(0)
            }.onFailure { finishWith(CloneOutcome.FAILED) }
            CloneCommand.STATUS -> Unit
        }
    }

    private fun installedHere(pkg: String): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(pkg, 0)
        }
        true
    }.getOrDefault(false)

    private fun clone(pkg: String, system: Boolean, apks: List<String>) {
        if (runCatching { dpm?.isApplicationHidden(admin, pkg) == true }.getOrDefault(false)) {
            val shown = runCatching { dpm?.setApplicationHidden(admin, pkg, false) == true }.getOrDefault(false)
            return finishWith(if (shown) CloneOutcome.DONE else CloneOutcome.FAILED)
        }
        if (installedHere(pkg)) return finishWith(CloneOutcome.ALREADY)
        if (system) {
            // Apps that came with the phone are already on it: the space only needs to switch them on.
            bestEffort { dpm?.enableSystemApp(admin, pkg) }
            if (installedHere(pkg)) return finishWith(CloneOutcome.DONE)
        }
        // Silent where Android allows it (a profile tied to a company-managed phone). A personal
        // clone space refuses, and the copy below asks the user to confirm instead.
        if (runCatching { dpm?.installExistingPackage(admin, pkg) == true }.getOrDefault(false) && installedHere(pkg)) {
            return finishWith(CloneOutcome.DONE)
        }
        if (apks.isEmpty()) return finishWith(CloneOutcome.CANT_READ)
        status = "Copying $label…"
        lifecycleScope.launch {
            val committed = withContext(Dispatchers.IO) { runCatching { install(pkg, apks) } }
            committed.onFailure { finishWith(if (it is IOException) CloneOutcome.CANT_READ else CloneOutcome.FAILED) }
            committed.onSuccess { status = "Waiting for you to confirm…" }
        }
    }

    private fun install(pkg: String, apks: List<String>) {
        val installer = packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(pkg)
            setInstallReason(PackageManager.INSTALL_REASON_USER)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            apks.forEachIndexed { i, path ->
                val file = File(path)
                val name = file.name.takeIf { it.endsWith(".apk") } ?: "part$i.apk"
                file.inputStream().use { input ->
                    session.openWrite(name, 0, file.length()).use { out ->
                        input.copyTo(out, 1 shl 16)
                        session.fsync(out)
                    }
                }
            }
            session.commit(statusSender(id))
        }
    }

    private fun remove(pkg: String) {
        if (!installedHere(pkg)) return finishWith(CloneOutcome.ALREADY)
        val info = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                packageManager.getApplicationInfo(pkg, 0)
            }
        }.getOrNull()
        val system = info != null && (info.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0
        if (system) {
            // A phone app can't be uninstalled from the space; it is switched off there instead.
            val hidden = runCatching { dpm?.setApplicationHidden(admin, pkg, true) == true }.getOrDefault(false)
            return finishWith(if (hidden) CloneOutcome.DONE else CloneOutcome.FAILED)
        }
        status = "Removing the clone of $label…"
        runCatching { packageManager.packageInstaller.uninstall(pkg, statusSender(pkg.hashCode())) }
            .onFailure { finishWith(CloneOutcome.FAILED) }
    }

    private fun statusSender(requestCode: Int) = PendingIntent.getBroadcast(
        this,
        requestCode,
        Intent(this, CloneInstallStatusReceiver::class.java).setAction(CloneInstallStatusReceiver.ACTION),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
    ).intentSender

    private fun onInstallStatus(result: Intent) {
        when (result.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = IntentCompat.getParcelableExtra(result, Intent.EXTRA_INTENT, Intent::class.java)
                if (confirm == null || runCatching { startActivity(confirm) }.isFailure) finishWith(CloneOutcome.FAILED)
            }
            PackageInstaller.STATUS_SUCCESS -> finishWith(CloneOutcome.DONE)
            PackageInstaller.STATUS_FAILURE_ABORTED -> finishWith(CloneOutcome.CANCELLED)
            else -> finishWith(CloneOutcome.FAILED)
        }
    }

    private fun finishWith(outcome: CloneOutcome) {
        if (finished) return
        finished = true
        setResult(
            RESULT_OK,
            Intent()
                .putExtra(CloneProtocol.EXTRA_OUTCOME, outcome.code)
                .putExtra(CloneProtocol.EXTRA_OWNER, dpm?.isProfileOwnerApp(packageName) == true),
        )
        finish()
    }
}
