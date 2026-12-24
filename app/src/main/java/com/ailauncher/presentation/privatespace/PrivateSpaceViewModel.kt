package com.ailauncher.presentation.privatespace

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ailauncher.BuildConfig
import com.ailauncher.data.clones.CloneSpaceRepository
import com.ailauncher.data.clones.PauseResult
import com.ailauncher.data.packages.AppLauncher
import com.ailauncher.data.vault.PrivateFilesRepository
import com.ailauncher.domain.model.AppInfo
import com.ailauncher.domain.model.CloneCommand
import com.ailauncher.domain.model.CloneOutcome
import com.ailauncher.domain.model.CloneRules
import com.ailauncher.domain.model.CloneSpaceInfo
import com.ailauncher.domain.model.ProfileApp
import com.ailauncher.domain.repository.AppRepository
import com.ailauncher.domain.vault.PrivateFile
import com.ailauncher.domain.vault.PrivateFilesState
import com.ailauncher.domain.vault.PrivateImportProgress
import com.ailauncher.presentation.components.LaunchRequest
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The tabs of Private Space (Clones and Files only where their feature is on). */
enum class PrivateTab(val label: String) {
    APPS("Apps"),
    CLONES("Clones"),
    FILES("Files"),
    ;

    companion object {
        val shown: List<PrivateTab> get() = entries.filter {
            when (it) {
                APPS -> true
                CLONES -> BuildConfig.APP_CLONES
                FILES -> BuildConfig.PRIVATE_FILES
            }
        }
    }
}

data class PrivateSpaceState(
    val hiddenApps: List<AppInfo> = emptyList(),
    val clones: CloneSpaceInfo = CloneSpaceInfo(),
    /** Apps of the main profile that can be cloned. */
    val cloneCandidates: List<AppInfo> = emptyList(),
    val files: PrivateFilesState = PrivateFilesState.Loading,
    val importing: PrivateImportProgress? = null,
)

/** A request sent to the clone space, waiting for its answer. */
data class PendingClone(val command: CloneCommand, val label: String)

/**
 * Private Space (1.32): hidden apps, clones (APP_CLONES) and private files (PRIVATE_FILES).
 * The screen unlocks with the phone's fingerprint, face or PIN each time it opens; leaving it
 * (Home, the screen turning off, or Lock) locks the files again ([onCleared]).
 */
@HiltViewModel
class PrivateSpaceViewModel @Inject constructor(
    private val appRepository: AppRepository,
    private val appLauncher: AppLauncher,
    private val clones: CloneSpaceRepository,
    private val files: PrivateFilesRepository,
) : ViewModel() {

    private val _unlocked = MutableStateFlow(false)
    val unlocked: StateFlow<Boolean> = _unlocked.asStateFlow()

    /** True when the phone has no screen lock, so nothing protects the space. */
    private val _unprotected = MutableStateFlow(false)
    val unprotected: StateFlow<Boolean> = _unprotected.asStateFlow()

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages: Flow<String> = _messages.receiveAsFlow()
    val fileMessages: Flow<String> = files.messages

    private var pending: PendingClone? = null

    val state: StateFlow<PrivateSpaceState> = combine(
        appRepository.apps,
        clones.info,
        files.state,
        files.importing,
    ) { apps, cloneInfo, fileState, importing ->
        val hidden = apps.filter { it.isHidden }.sortedBy { it.label.lowercase() }
        PrivateSpaceState(
            hiddenApps = hidden,
            clones = cloneInfo,
            cloneCandidates = if (BuildConfig.APP_CLONES) CloneRules.candidates(apps, cloneInfo.space, BuildConfig.APPLICATION_ID) else emptyList(),
            files = fileState,
            importing = importing,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PrivateSpaceState())

    fun onUnlocked(unprotected: Boolean) {
        _unprotected.value = unprotected
        _unlocked.value = true
        if (BuildConfig.APP_CLONES) clones.refresh()
        if (BuildConfig.PRIVATE_FILES) files.refresh()
    }

    fun lock() {
        _unlocked.value = false
        files.lock()
    }

    override fun onCleared() {
        files.lock()
    }

    private fun say(text: String) {
        _messages.trySend(text)
    }

    // -------------------------------------------------------------------------------- apps

    fun launch(request: LaunchRequest) {
        viewModelScope.launch {
            if (!appLauncher.launch(request.app, request.sourceBounds, request.options)) say("${request.app.label} could not be opened")
        }
    }

    fun unhide(app: AppInfo) {
        viewModelScope.launch { appRepository.setHidden(app.componentKey, false) }
    }

    // -------------------------------------------------------------------------------- clones

    fun refreshClones() = clones.refresh()

    fun setupIntent(): Intent = clones.setupIntent()

    fun onSetupResult(ok: Boolean) {
        clones.refresh()
        if (!ok) say("The clone space wasn't made. You can try again any time.")
    }

    /** The request for [command]; remember it so its answer can be described. */
    fun commandIntent(command: CloneCommand, app: AppInfo? = null, profileApp: ProfileApp? = null): Intent {
        pending = PendingClone(command, app?.label ?: profileApp?.label ?: "")
        return clones.commandIntent(command, app, profileApp?.packageName, profileApp?.label)
    }

    fun onCommandResult(resultCode: Int, data: Intent?) {
        val request = pending ?: return
        pending = null
        val outcome = clones.outcome(resultCode, data)
        clones.record(request.command, outcome)
        when (request.command) {
            CloneCommand.CLONE -> say(CloneRules.cloneMessage(outcome, request.label))
            CloneCommand.REMOVE -> say(CloneRules.removeMessage(outcome, request.label))
            CloneCommand.SET_LOCK -> if (outcome == CloneOutcome.DONE) say("The clone space has its own lock now.")
            CloneCommand.DELETE_SPACE, CloneCommand.STATUS -> Unit
        }
    }

    fun onCommandUnavailable() {
        pending = null
        say("The clone space didn't answer. If it was made by another app, AI Launcher can't change it.")
    }

    fun launchClone(app: ProfileApp, bounds: android.graphics.Rect?, options: android.os.Bundle?) {
        if (!clones.launch(app, bounds, options)) say("${app.label} could not be opened")
    }

    fun cloneInfo(app: ProfileApp) = clones.openAppInfo(app)

    fun setPaused(serial: Long, paused: Boolean) {
        when (clones.setPaused(serial, paused)) {
            PauseResult.DONE -> say(if (paused) "Clones are paused: they can't run or notify you." else "Clones are on.")
            PauseResult.NEEDS_UNLOCK -> Unit // Android asks for the clone space's own lock.
            PauseResult.NOT_HOME_APP -> say("Make AI Launcher your home app to pause and resume clones.")
            PauseResult.FAILED -> say("Android didn't allow that right now.")
        }
    }

    suspend fun cloneIcon(app: ProfileApp, sizePx: Int): Bitmap? = clones.icon(app, sizePx)

    // -------------------------------------------------------------------------------- files

    fun importFiles(uris: List<Uri>, removeOriginals: Boolean) = files.import(uris, removeOriginals)

    suspend fun thumbnail(file: PrivateFile): Bitmap? = files.thumbnail(file)

    suspend fun image(file: PrivateFile, maxSide: Int): Bitmap? = files.image(file, maxSide)

    suspend fun text(file: PrivateFile): String? = files.text(file)

    fun reader(file: PrivateFile) = files.openReader(file.id)

    fun descriptor(file: PrivateFile) = files.openDescriptor(file.id)

    fun shareUri(file: PrivateFile): Uri = files.shareUri(file)

    fun delete(ids: Collection<String>) {
        viewModelScope.launch {
            files.delete(ids)
            say(if (ids.size == 1) "Deleted" else "${ids.size} files deleted")
        }
    }

    fun rename(file: PrivateFile, name: String) {
        viewModelScope.launch {
            if (!files.rename(file.id, name)) say("That name can't be used")
        }
    }

    fun exportOne(file: PrivateFile, target: Uri, removeAfter: Boolean) {
        viewModelScope.launch {
            val ok = files.exportTo(file, target, removeAfter)
            say(
                when {
                    !ok -> "${file.name} couldn't be saved"
                    removeAfter -> "${file.name} is back on the phone and out of Private Space"
                    else -> "A copy of ${file.name} is saved on the phone"
                },
            )
        }
    }

    fun exportMany(selected: List<PrivateFile>, tree: Uri, removeAfter: Boolean) {
        viewModelScope.launch {
            val result = files.exportAll(selected, tree, removeAfter)
            val parts = mutableListOf("${result.saved} saved to the folder")
            if (result.removed > 0) parts += "${result.removed} taken out of Private Space"
            if (result.failed > 0) parts += "${result.failed} failed"
            say(parts.joinToString(" · "))
        }
    }
}
