package com.ailauncher.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ailauncher.data.system.BatteryMonitor
import com.ailauncher.domain.model.BatteryGlance
import com.ailauncher.domain.model.ClockStudioDraft
import com.ailauncher.domain.model.LauncherSettings
import com.ailauncher.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * CLOCK_STUDIO and BATTERY_STUDIO (1.27): the saved settings, the studio's draft and the phone's
 * battery (for the previews). [preview] is what the draft would look like.
 */
data class ClockStudioUiState(val saved: LauncherSettings, val draft: ClockStudioDraft, val battery: BatteryGlance? = null) {
    val preview: LauncherSettings get() = draft.applyTo(saved)
    val changed: Boolean get() = draft != ClockStudioDraft.from(saved)
}

@HiltViewModel
class ClockStudioViewModel @Inject constructor(
    private val settings: SettingsRepository,
    batteryMonitor: BatteryMonitor,
) : ViewModel() {

    /** Null until the user changes something: the draft is then the saved settings. */
    private val draft = MutableStateFlow<ClockStudioDraft?>(null)

    val state: StateFlow<ClockStudioUiState?> = combine(
        settings.launcherSettings,
        draft,
        // Android's sticky battery broadcast: read while the studio is open, never stored.
        batteryMonitor.battery.onStart { emit(null) },
    ) { saved, d, battery ->
        ClockStudioUiState(saved, d ?: ClockStudioDraft.from(saved), battery)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MILLIS), null)

    fun edit(transform: (ClockStudioDraft) -> ClockStudioDraft) {
        val saved = state.value?.saved ?: return
        draft.update { transform(it ?: ClockStudioDraft.from(saved)) }
    }

    fun resetClock() = edit { it.resetClock() }

    fun resetBattery() = edit { it.resetBattery() }

    /** Throw the draft away. */
    fun discard() {
        draft.value = null
    }

    fun apply() {
        val current = state.value ?: return
        viewModelScope.launch {
            settings.updateLauncherSettings { current.draft.applyTo(it) }
            draft.value = null
        }
    }

    private companion object {
        const val STOP_AFTER_MILLIS = 5_000L
    }
}
