package com.ailauncher.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ailauncher.domain.model.LauncherSettings
import com.ailauncher.domain.model.ThemeDraft
import com.ailauncher.domain.model.ThemePreset
import com.ailauncher.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** THEME_STUDIO: the saved settings and the editor's draft; [preview] is what the draft would look like. */
data class ThemeStudioUiState(val saved: LauncherSettings, val draft: ThemeDraft) {
    val preview: LauncherSettings get() = draft.applyTo(saved)
    val changed: Boolean get() = draft != ThemeDraft.from(saved)
}

@HiltViewModel
class ThemeStudioViewModel @Inject constructor(private val settings: SettingsRepository) : ViewModel() {

    /** Null until the user changes something: the draft is then the saved settings. */
    private val draft = MutableStateFlow<ThemeDraft?>(null)

    val state: StateFlow<ThemeStudioUiState?> = combine(settings.launcherSettings, draft) { saved, d ->
        ThemeStudioUiState(saved, d ?: ThemeDraft.from(saved))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun edit(transform: (ThemeDraft) -> ThemeDraft) {
        val saved = state.value?.saved ?: return
        draft.update { transform(it ?: ThemeDraft.from(saved)) }
    }

    fun usePreset(preset: ThemePreset) = edit { it.with(preset) }

    fun resetLook() = edit { it.reset() }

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
}
