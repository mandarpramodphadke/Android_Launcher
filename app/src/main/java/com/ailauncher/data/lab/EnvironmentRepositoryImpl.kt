package com.ailauncher.data.lab

import android.app.ActivityManager
import android.app.AlarmManager
import android.app.NotificationManager
import android.app.admin.DevicePolicyManager
import android.app.usage.UsageStatsManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.ext.SdkExtensions
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.core.app.NotificationManagerCompat
import com.ailauncher.data.system.DefaultLauncherHelper
import com.ailauncher.data.system.LockScreenAdminReceiver
import com.ailauncher.data.system.SystemGestureController
import com.ailauncher.domain.lab.AccessStatus
import com.ailauncher.domain.lab.AndroidEnvironment
import com.ailauncher.domain.lab.AppInspectorRepository
import com.ailauncher.domain.lab.EnvironmentRepository
import com.ailauncher.domain.lab.PermissionKind
import com.ailauncher.domain.lab.PermissionNames
import com.ailauncher.domain.repository.AppUsageRepository
import com.ailauncher.domain.repository.SystemInfoRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** DEVELOPER_MODE: AI Launcher's own permissions and access, and what Android offers it. */
@Singleton
class EnvironmentRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val apps: AppInspectorRepository,
    private val usage: AppUsageRepository,
    private val gestures: SystemGestureController,
    private val defaultLauncher: DefaultLauncherHelper,
    private val system: SystemInfoRepository,
) : EnvironmentRepository {

    override suspend fun read(): AndroidEnvironment = withContext(Dispatchers.IO) {
        val own = apps.details(context.packageName)
        val pm = context.packageManager
        AndroidEnvironment(
            defaultLauncher = defaultLauncher.isDefaultLauncher,
            runtimePermissions = own?.permissions.orEmpty()
                .filter { it.kind == PermissionKind.RUNTIME }
                .map { AccessStatus(PermissionNames.label(it.name), it.granted) },
            specialAccess = specialAccess(),
            widgetsSupported = pm.hasSystemFeature(PackageManager.FEATURE_APP_WIDGETS),
            widgetProviders = runCatching { AppWidgetManager.getInstance(context)?.installedProviders?.size }.getOrNull(),
            apis = apis(),
        )
    }

    private fun specialAccess(): List<AccessStatus> = buildList {
        add(AccessStatus("Usage access", runCatching { usage.hasUsageAccess() }.getOrNull()))
        add(AccessStatus("All files access", if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Environment.isExternalStorageManager() else null))
        add(AccessStatus("Notification access", NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)))
        add(AccessStatus("Accessibility service", gestures.isAccessibilityServiceEnabled))
        val admin = context.getSystemService(DevicePolicyManager::class.java)
        add(AccessStatus("Device admin (screen lock)", admin?.isAdminActive(ComponentName(context, LockScreenAdminReceiver::class.java))))
        add(AccessStatus("Notifications", NotificationManagerCompat.from(context).areNotificationsEnabled()))
        val alarms = context.getSystemService(AlarmManager::class.java)
        add(AccessStatus("Exact alarms", if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) alarms?.canScheduleExactAlarms() else true))
        add(AccessStatus("Do Not Disturb access", context.getSystemService(NotificationManager::class.java)?.isNotificationPolicyAccessGranted))
        val power = context.getSystemService(PowerManager::class.java)
        add(
            AccessStatus(
                "Unrestricted battery use",
                power?.isIgnoringBatteryOptimizations(context.packageName),
                note = if (power?.isIgnoringBatteryOptimizations(context.packageName) == false) "Android may pause the app in the background" else null,
            ),
        )
        val activity = context.getSystemService(ActivityManager::class.java)
        activity?.let { add(AccessStatus("Background activity", !it.isBackgroundRestricted)) }
        context.getSystemService(UsageStatsManager::class.java)?.let { add(AccessStatus("App standby bucket", null, standbyBucket(it.appStandbyBucket))) }
    }

    private suspend fun apis(): List<Pair<String, String>> = buildList {
        val details = runCatching { system.details() }.getOrNull()
        add("Vulkan" to (details?.gpu?.vulkanVersion ?: "Not supported"))
        details?.gpu?.openGlVersion?.let { add("OpenGL ES" to it.removePrefix("OpenGL ES ")) }
        add("Biometric unlock" to biometrics())
        val tts = runCatching {
            context.packageManager.queryIntentServices(Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE), PackageManager.MATCH_DEFAULT_ONLY).size
        }.getOrNull()
        add("Text-to-speech engines" to (tts?.toString() ?: "—"))
        add("Speech recognition" to if (SpeechRecognizer.isRecognitionAvailable(context)) "Available" else "Not available")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add("On-device speech recognition" to if (SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) "Available" else "Not available")
        }
        val photoPicker = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && SdkExtensions.getExtensionVersion(Build.VERSION_CODES.R) >= 2)
        add("Photo picker" to if (photoPicker) "Available" else "Not available")
        cameraLevel()?.let { add("Camera2 (rear camera)" to it) }
        details?.device?.mediaPerformanceClass?.let { add("Media performance class" to it.toString()) }
        add("Per-app language" to if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) "Available" else "Not available")
    }

    private fun biometrics(): String {
        val manager = context.getSystemService(BiometricManager::class.java) ?: return "Not available"
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            // Android 10 has no biometric classes, only "can authenticate or not".
            @Suppress("DEPRECATION")
            return when (manager.canAuthenticate()) {
                BiometricManager.BIOMETRIC_SUCCESS -> "Available"
                BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> "Supported, none enrolled"
                else -> "Not available"
            }
        }
        fun result(authenticators: Int) = manager.canAuthenticate(authenticators)
        return when {
            result(BiometricManager.Authenticators.BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS -> "Strong (class 3)"
            result(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS -> "Weak (class 2)"
            result(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> "Supported, none enrolled"
            else -> "Not available"
        }
    }

    private fun cameraLevel(): String? = runCatching {
        val manager = context.getSystemService(CameraManager::class.java) ?: return null
        val rear = manager.cameraIdList.firstOrNull { manager.getCameraCharacteristics(it).get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK }
            ?: return null
        when (manager.getCameraCharacteristics(rear).get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL)) {
            CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY -> "Legacy"
            CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED -> "Limited"
            CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> "Full"
            CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_3 -> "Level 3"
            CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_EXTERNAL -> "External"
            else -> null
        }
    }.getOrNull()

    private fun standbyBucket(bucket: Int): String = when (bucket) {
        UsageStatsManager.STANDBY_BUCKET_ACTIVE -> "Active"
        UsageStatsManager.STANDBY_BUCKET_WORKING_SET -> "Working set"
        UsageStatsManager.STANDBY_BUCKET_FREQUENT -> "Frequent"
        UsageStatsManager.STANDBY_BUCKET_RARE -> "Rare"
        UsageStatsManager.STANDBY_BUCKET_RESTRICTED -> "Restricted"
        else -> "Bucket $bucket"
    }
}
