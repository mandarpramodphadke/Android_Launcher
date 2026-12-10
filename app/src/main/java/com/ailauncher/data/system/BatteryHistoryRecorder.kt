package com.ailauncher.data.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager
import androidx.core.content.ContextCompat
import com.ailauncher.BuildConfig
import com.ailauncher.data.reminders.Notifications
import com.ailauncher.di.ApplicationScope
import com.ailauncher.domain.repository.SettingsRepository
import com.ailauncher.domain.system.BatteryHistory
import com.ailauncher.domain.system.BatterySample
import com.ailauncher.domain.system.ThermalAdvice
import com.ailauncher.domain.util.bestEffort
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * SYSTEM_DASHBOARD: records the battery history and warns about overheating, only while the user
 * has turned one of them on in System info. It listens to the battery broadcast and Android's
 * thermal status inside the launcher's own process (which runs anyway, being the home screen):
 * no background job, no wake-ups, no permission.
 */
@Singleton
class BatteryHistoryRecorder @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
    private val history: BatteryHistoryRepositoryImpl,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val batteryManager = context.getSystemService(BatteryManager::class.java)
    private val powerManager = context.getSystemService(PowerManager::class.java)

    private var lastRecorded: BatterySample? = null
    private var lastWarningAt = 0L

    fun start() {
        if (!BuildConfig.SYSTEM_DASHBOARD) return
        scope.launch {
            settings.launcherSettings
                .map { it.batteryHistory to it.overheatWarnings }
                .distinctUntilChanged()
                .collectLatest { (record, warn) ->
                    if (!record && !warn) return@collectLatest
                    lastRecorded = if (record) history.latest() else null
                    samples().collect { sample ->
                        if (record && BatteryHistory.shouldRecord(lastRecorded, sample)) {
                            history.record(sample)
                            lastRecorded = sample
                        }
                        if (warn) warnIfHot(sample)
                    }
                }
        }
    }

    /** A sample on every battery broadcast and thermal change, while collected. */
    private fun samples(): Flow<BatterySample> = callbackFlow {
        var lastIntent: Intent? = null
        fun emit() {
            val intent = lastIntent ?: return
            val status = BatteryReader.status(intent, batteryManager)
            trySend(
                BatterySample(
                    takenAtMillis = System.currentTimeMillis(),
                    levelPercent = status.levelPercent,
                    charging = status.plugged != null,
                    plugged = status.plugged,
                    temperatureC = status.temperatureC,
                    voltageMv = status.voltageMv,
                    currentMilliAmps = status.currentMilliAmps,
                    thermalLevel = powerManager?.currentThermalStatus,
                ),
            )
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                lastIntent = intent
                emit()
            }
        }
        // Sticky: registering delivers the current state at once.
        lastIntent = ContextCompat.registerReceiver(context, receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)
        emit()
        val thermalListener = PowerManager.OnThermalStatusChangedListener { emit() }
        powerManager?.addThermalStatusListener(context.mainExecutor, thermalListener)
        awaitClose {
            bestEffort { context.unregisterReceiver(receiver) }
            powerManager?.removeThermalStatusListener(thermalListener)
        }
    }.conflate()

    /** A notification when the phone gets hot, at most every half hour while it stays hot. */
    private fun warnIfHot(sample: BatterySample) {
        val hot = ThermalAdvice.isHot(sample.thermalLevel, sample.temperatureC)
        val now = sample.takenAtMillis
        if (hot && now - lastWarningAt >= WARNING_INTERVAL_MILLIS) {
            val temperature = sample.temperatureC?.let { String.format(Locale.US, "Battery at %.1f °C. ", it) }.orEmpty()
            Notifications.showOverheating(context, temperature + "Close heavy apps and unplug a fast charger until it cools down.")
            lastWarningAt = now
        }
    }

    private companion object {
        const val WARNING_INTERVAL_MILLIS = 30L * 60_000
    }
}
