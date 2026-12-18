package com.ailauncher.presentation.personalization

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ailauncher.data.personalization.LooksOutcome
import com.ailauncher.data.personalization.PersonalizationRepository
import com.ailauncher.domain.model.LauncherSettings
import com.ailauncher.domain.model.PersonalChange
import com.ailauncher.domain.model.PersonalLook
import com.ailauncher.domain.model.PersonalSection
import com.ailauncher.domain.model.PersonalSections
import com.ailauncher.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** A one-off message, with what its Undo puts back (a change, or a deleted look). */
data class PersonalMessage(val text: String, val change: PersonalChange? = null, val deletedLook: PersonalLook? = null)

/** PERSONALIZATION_STUDIO (1.29): what the hub shows. */
data class PersonalizationUiState(
    val loading: Boolean = true,
    val settings: LauncherSettings = LauncherSettings(),
    /** The sections changed from how AI Launcher comes. */
    val customised: Set<PersonalSection> = emptySet(),
    /** Newest first. */
    val history: List<PersonalChange> = emptyList(),
    val looks: List<PersonalLook> = emptyList(),
    val message: PersonalMessage? = null,
)

@HiltViewModel
class PersonalizationViewModel @Inject constructor(
    private val repository: PersonalizationRepository,
    settings: SettingsRepository,
) : ViewModel() {

    private val message = MutableStateFlow<PersonalMessage?>(null)

    val state: StateFlow<PersonalizationUiState> = combine(settings.launcherSettings, repository.history, repository.looks, message) { s, history, looks, m ->
        PersonalizationUiState(loading = false, settings = s, customised = PersonalSections.customised(s), history = history, looks = looks, message = m)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MILLIS), PersonalizationUiState())

    init {
        viewModelScope.launch { repository.load() }
    }

    private fun show(text: String, change: PersonalChange? = null, deletedLook: PersonalLook? = null) {
        message.value = PersonalMessage(text, change, deletedLook)
    }

    fun reset(sections: Set<PersonalSection>) {
        viewModelScope.launch {
            val change = repository.reset(sections)
            if (change == null) show("Already as AI Launcher comes") else show(change.label, change)
        }
    }

    fun undo(change: PersonalChange) {
        viewModelScope.launch {
            show(if (repository.undo(change)) "Undone" else "Nothing to undo: it's already like that")
        }
    }

    fun applyLook(look: PersonalLook, sections: Set<PersonalSection>) {
        viewModelScope.launch {
            val change = repository.applyLook(look, sections)
            if (change == null) show("You already have this look") else show("Applied “${look.name}”", change)
        }
    }

    fun saveLook(name: String, sections: Set<PersonalSection>) {
        viewModelScope.launch { report(repository.saveLook(name, sections)) }
    }

    fun updateLook(id: Long) {
        viewModelScope.launch { report(repository.updateLook(id)) }
    }

    fun renameLook(id: Long, name: String) {
        viewModelScope.launch { repository.renameLook(id, name) }
    }

    fun deleteLook(id: Long) {
        viewModelScope.launch {
            repository.deleteLook(id)?.let { show("Deleted “${it.name}”", deletedLook = it) }
        }
    }

    fun restoreLook(look: PersonalLook) {
        viewModelScope.launch { repository.restoreLook(look) }
    }

    fun exportLooks(uri: Uri, markdown: Boolean) {
        viewModelScope.launch { report(repository.exportLooks(uri, markdown)) }
    }

    fun importLooks(uri: Uri) {
        viewModelScope.launch { report(repository.importLooks(uri)) }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
            show("Recent changes cleared")
        }
    }

    fun showMessage(text: String) = show(text)

    fun messageShown() {
        message.value = null
    }

    private fun report(outcome: LooksOutcome) = when (outcome) {
        is LooksOutcome.Done -> show(outcome.message)
        is LooksOutcome.Failed -> show(outcome.message)
    }

    private companion object {
        const val STOP_MILLIS = 5_000L
    }
}
