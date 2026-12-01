package com.ailauncher.presentation.automation

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ailauncher.data.actions.DeviceSettingsController
import com.ailauncher.data.reminders.Notifications
import com.ailauncher.domain.automation.Routine
import com.ailauncher.domain.automation.RoutineAction
import com.ailauncher.domain.automation.RoutineEngine
import com.ailauncher.domain.automation.RoutineEvent
import com.ailauncher.domain.automation.RoutineRepository
import com.ailauncher.domain.automation.RoutineRules
import com.ailauncher.domain.automation.RoutineRun
import com.ailauncher.domain.automation.RoutineTrigger
import com.ailauncher.domain.model.AppInfo
import com.ailauncher.domain.repository.AppRepository
import com.ailauncher.domain.repository.FolderRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.ZonedDateTime
import javax.inject.Inject

/** What a routine needs that isn't granted yet, so the editor can say so before it fails. */
data class RoutineNeeds(val notifications: Boolean, val doNotDisturb: Boolean, val calendar: Boolean)

@HiltViewModel
class RoutinesViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: RoutineRepository,
    private val engine: RoutineEngine,
    private val deviceSettings: DeviceSettingsController,
    folderRepository: FolderRepository,
    appRepository: AppRepository,
) : ViewModel() {

    val routines: StateFlow<List<Routine>> = repository.routines.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val history: StateFlow<List<RoutineRun>> = repository.history.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val folders: StateFlow<List<String>> = folderRepository.folders.map { list -> list.map { it.name } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val apps: StateFlow<List<AppInfo>> = appRepository.apps.map { list -> list.filter { !it.isHidden }.distinctBy { it.packageName }.sortedBy { it.label.lowercase() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages: Flow<String> = _messages.receiveAsFlow()

    /** Saves [routine]; returns null on success, or what is wrong with it. */
    fun save(routine: Routine, onDone: () -> Unit) {
        RoutineRules.problem(routine)?.let {
            _messages.trySend(it)
            return
        }
        viewModelScope.launch {
            runCatching { repository.save(routine) }
                .onSuccess {
                    onDone()
                    _messages.send(if (routine.id == 0L) "Routine saved" else "Routine updated")
                }
                .onFailure { _messages.send(it.message ?: "Couldn't save the routine") }
        }
    }

    fun setEnabled(routine: Routine, enabled: Boolean) {
        viewModelScope.launch { repository.setEnabled(routine.id, enabled) }
    }

    fun delete(routine: Routine) {
        viewModelScope.launch {
            repository.delete(routine.id)
            _messages.send("\"${routine.name}\" deleted")
        }
    }

    /** Runs it now: the user started it, so it doesn't ask first, and AI Launcher is on screen. */
    fun runNow(routine: Routine) {
        viewModelScope.launch {
            val run = engine.onEvent(RoutineEvent.Manual(routine.id)).firstOrNull()
            _messages.send(run?.let { "${it.outcome.label}" + (it.detail?.let { d -> ": $d" } ?: "") } ?: "Nothing ran")
        }
    }

    fun clearHistory() {
        viewModelScope.launch { repository.clearHistory() }
    }

    fun needs(routine: Routine): RoutineNeeds = RoutineNeeds(
        notifications = !Notifications.canPost(context) && (routine.askFirst || routine.actions.any(RoutineRules::needsForeground) || routine.actions.any { it is RoutineAction.Notify }),
        doNotDisturb = routine.actions.any { it is RoutineAction.DoNotDisturb } && !deviceSettings.hasDndAccess,
        calendar = routine.trigger is RoutineTrigger.BeforeEvent &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED,
    )

    fun openDndAccess() = deviceSettings.openDndAccessSettings()

    /** When a time routine runs next, for the list ("Next: Mon 09:00"). */
    fun nextRun(routine: Routine): ZonedDateTime? = if (routine.enabled) RoutineRules.nextTime(routine.trigger, ZonedDateTime.now()) else null

    val notificationPermission: String? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) Manifest.permission.POST_NOTIFICATIONS else null
}
