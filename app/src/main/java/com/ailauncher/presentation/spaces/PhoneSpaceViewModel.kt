package com.ailauncher.presentation.spaces

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ailauncher.data.spaces.PhoneSpaceRepository
import com.ailauncher.domain.model.SpaceCandidate
import com.ailauncher.domain.model.SpaceEntry
import com.ailauncher.domain.model.SpaceMaker
import com.ailauncher.domain.model.SpaceRules
import com.ailauncher.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** PHONE_SPACES (1.31): what the phone-space sheet shows. */
data class PhoneSpaceState(
    val maker: SpaceMaker? = null,
    /** Null while the phone is still being looked at. */
    val candidates: List<SpaceCandidate>? = null,
    val chosen: SpaceEntry? = null,
) {
    val title: String get() = maker?.spaceName ?: "Phone's private space"
    val scanning: Boolean get() = candidates == null
}

/**
 * PHONE_SPACES (1.31): finds the screens that open the phone maker's private space, tries them
 * and keeps the one the user chose; the gesture and the tools folder open it.
 */
@HiltViewModel
class PhoneSpaceViewModel @Inject constructor(
    private val spaces: PhoneSpaceRepository,
    private val settings: SettingsRepository,
) : ViewModel() {

    private val found = MutableStateFlow<List<SpaceCandidate>?>(null)

    val state: StateFlow<PhoneSpaceState> = combine(found, settings.launcherSettings.map { it.phoneSpace }.distinctUntilChanged()) { candidates, chosen ->
        PhoneSpaceState(spaces.maker, candidates, chosen)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MILLIS), PhoneSpaceState(spaces.maker))

    /** Looks at the phone again each time the sheet opens: an update can add or remove screens. */
    fun scan() {
        viewModelScope.launch { found.value = SpaceRules.candidates(spaces.scan()) }
    }

    /** Opens [entry] to see whether it is the way in; false when Android refused it. */
    fun tryOpen(entry: SpaceEntry): Boolean = spaces.open(entry)

    fun use(entry: SpaceEntry) {
        viewModelScope.launch { settings.updateLauncherSettings { it.copy(phoneSpace = entry) } }
    }

    fun forget() {
        viewModelScope.launch { settings.updateLauncherSettings { it.copy(phoneSpace = null) } }
    }

    fun openSecuritySettings(): Boolean = spaces.openSecuritySettings()

    /** The gesture and the tools folder: opens [chosen]; false when nothing is chosen or it didn't open. */
    fun openChosen(chosen: SpaceEntry?): Boolean = chosen != null && spaces.open(chosen)

    private companion object {
        const val STOP_AFTER_MILLIS = 5_000L
    }
}
