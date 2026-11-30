package com.ailauncher.presentation.system

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ailauncher.domain.model.SensorReading
import com.ailauncher.domain.repository.SensorLab
import com.ailauncher.domain.system.SensorUnits
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class SensorWatch(
    val sensorId: Int? = null,
    val latest: SensorReading? = null,
    /** The value graphed (a 3-axis vector's length), oldest first. */
    val history: List<Float> = emptyList(),
)

/**
 * SYSTEM_DASHBOARD: live readings of the one sensor the user picked. The sensor is listened to
 * only while the page is on screen ([SharingStarted.WhileSubscribed] with no delay), so turning
 * the screen off or leaving the page stops it at once. Nothing is stored.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SensorLabViewModel @Inject constructor(private val lab: SensorLab) : ViewModel() {

    private val selected = MutableStateFlow<Int?>(null)

    val watch: StateFlow<SensorWatch> = selected.flatMapLatest { id ->
        if (id == null) {
            flowOf(SensorWatch())
        } else {
            lab.readings(id).runningFold(SensorWatch(id)) { acc, reading ->
                val value = SensorUnits.magnitude(reading.values)
                SensorWatch(id, reading, if (value == null) acc.history else (acc.history + value).takeLast(HISTORY))
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(0), SensorWatch())

    fun watch(sensorId: Int) {
        selected.value = sensorId
    }

    fun stop() {
        selected.value = null
    }

    private companion object {
        const val HISTORY = 120
    }
}
