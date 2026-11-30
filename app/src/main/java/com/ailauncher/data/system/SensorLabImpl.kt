package com.ailauncher.data.system

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.ailauncher.domain.model.SensorReading
import com.ailauncher.domain.repository.SensorLab
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * SYSTEM_DASHBOARD: a sensor's readings while the Sensor lab shows them. The listener is
 * registered when collection starts and removed when it stops (Stop, leaving the page, or the
 * screen turning off), so nothing is read in the background. Readings are not stored.
 */
@Singleton
class SensorLabImpl @Inject constructor(
    @ApplicationContext private val context: Context,
) : SensorLab {

    override fun readings(sensorId: Int): Flow<SensorReading> = callbackFlow {
        val manager = context.getSystemService(SensorManager::class.java)
        val sensor = manager?.getSensorList(Sensor.TYPE_ALL)?.getOrNull(sensorId)
        if (manager == null || sensor == null) {
            close()
            return@callbackFlow
        }
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                trySend(SensorReading(event.values.toList(), event.accuracy, event.timestamp))
            }

            override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
        }
        // SENSOR_DELAY_UI (about 15 a second) is plenty to watch, and needs no high-rate permission.
        if (!manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)) close()
        awaitClose { manager.unregisterListener(listener) }
    }.conflate()
}
