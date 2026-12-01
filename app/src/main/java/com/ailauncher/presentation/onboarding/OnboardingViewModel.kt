package com.ailauncher.presentation.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ailauncher.domain.model.LauncherSettings
import com.ailauncher.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class OnboardingUiState(val finished: Boolean = false)

/** The welcome screen. There is no account: the launcher works fully offline from the start. */
@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    /** TECH_UI: the choices the onboarding steps make, saved as they are made. */
    val settings: StateFlow<LauncherSettings> = settingsRepository.launcherSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LauncherSettings())

    fun update(transform: (LauncherSettings) -> LauncherSettings) {
        viewModelScope.launch { settingsRepository.updateLauncherSettings(transform) }
    }

    fun start() {
        viewModelScope.launch {
            settingsRepository.updateLauncherSettings { it.copy(onboardingCompleted = true) }
            _uiState.update { it.copy(finished = true) }
        }
    }
}
