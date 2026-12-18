package com.ailauncher.presentation.wallpaper

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ailauncher.data.wallpaper.WallpaperOutcome
import com.ailauncher.data.wallpaper.WallpaperRepository
import com.ailauncher.domain.model.AccentPalette
import com.ailauncher.domain.model.WallpaperBackup
import com.ailauncher.domain.model.WallpaperEdit
import com.ailauncher.domain.model.WallpaperFraming
import com.ailauncher.domain.model.WallpaperSupport
import com.ailauncher.domain.model.WallpaperTarget
import com.ailauncher.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * WALLPAPER_STUDIO (1.28): what the studio shows. [preview] is the picture as the home screen will
 * show it and [lockPreview] with the lock-screen text; both are small copies drawn the same way as
 * the wallpaper that will be set.
 */
data class WallpaperStudioUiState(
    val loading: Boolean = true,
    val hasPicture: Boolean = false,
    val pictureWidth: Int = 0,
    val pictureHeight: Int = 0,
    val screenWidth: Int = 1080,
    val screenHeight: Int = 2400,
    val edit: WallpaperEdit = WallpaperEdit(),
    val preview: ImageBitmap? = null,
    val lockPreview: ImageBitmap? = null,
    val palette: List<Int> = emptyList(),
    val suggestedAccent: Int? = null,
    val homeAdvice: List<String> = emptyList(),
    val lockAdvice: List<String> = emptyList(),
    val support: WallpaperSupport = WallpaperSupport(),
    val backup: WallpaperBackup? = null,
    /** What the studio is busy with ("Setting the wallpaper…"), or null. */
    val busy: String? = null,
    /** A one-off message for the snackbar. */
    val message: String? = null,
    /** The launcher's accent before "Use as accent", for Undo. */
    val previousAccent: Int? = null,
    val accentUndoable: Boolean = false,
)

/** This state showing [set]'s pictures, palette and readability advice. */
fun WallpaperStudioUiState.showing(set: WallpaperPreviewSet) = copy(
    preview = set.home.asImageBitmap(),
    lockPreview = set.lock.asImageBitmap(),
    palette = set.palette,
    suggestedAccent = set.accent,
    homeAdvice = set.homeAdvice,
    lockAdvice = set.lockAdvice,
)

@HiltViewModel
class WallpaperStudioViewModel @Inject constructor(
    private val repository: WallpaperRepository,
    private val settings: SettingsRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(WallpaperStudioUiState())
    val state: StateFlow<WallpaperStudioUiState> = _state.asStateFlow()

    /** The picture at its opened size; only ever replaced, never changed. */
    @Volatile private var source: Bitmap? = null

    /** Render requests: the worker draws the latest edit, skipping any it fell behind on. */
    private val renders = Channel<Unit>(Channel.CONFLATED)
    private var saveJob: Job? = null

    init {
        viewModelScope.launch(Dispatchers.Default) {
            while (true) {
                renders.receive()
                runCatching { renderPreview() }
                    .onFailure { _state.update { s -> s.copy(message = "The preview couldn't be drawn") } }
            }
        }
        viewModelScope.launch {
            val (sw, sh) = withContext(Dispatchers.Default) { repository.screenSize() }
            val support = repository.support()
            val backup = repository.backup()
            val picture = repository.loadPicture()
            val edit = picture?.let { repository.loadEdit() } ?: WallpaperEdit()
            source = picture
            _state.update {
                it.copy(
                    loading = false,
                    hasPicture = picture != null,
                    pictureWidth = picture?.width ?: 0,
                    pictureHeight = picture?.height ?: 0,
                    screenWidth = sw,
                    screenHeight = sh,
                    edit = edit,
                    support = support,
                    backup = backup,
                )
            }
            renders.trySend(Unit)
        }
    }

    /** Reads again what Android allows (after the user comes back from its settings). */
    fun refresh() {
        if (_state.value.loading) return
        viewModelScope.launch {
            val support = repository.support()
            val backup = repository.backup()
            _state.update { it.copy(support = support, backup = backup) }
        }
    }

    /** Opens a picture the user picked. */
    fun pick(uri: Uri) {
        viewModelScope.launch {
            _state.update { it.copy(busy = "Opening the picture…") }
            val picture = repository.importPicture(uri)
            if (picture == null) {
                _state.update { it.copy(busy = null, message = "That picture couldn't be opened. Try another one.") }
                return@launch
            }
            source = picture
            _state.update {
                it.copy(busy = null, hasPicture = true, pictureWidth = picture.width, pictureHeight = picture.height, edit = WallpaperEdit(text = it.edit.text, textFont = it.edit.textFont, textSize = it.edit.textSize, textPosition = it.edit.textPosition))
            }
            renders.trySend(Unit)
            save()
        }
    }

    fun edit(transform: (WallpaperEdit) -> WallpaperEdit) {
        _state.update { it.copy(edit = transform(it.edit).cleaned()) }
        renders.trySend(Unit)
        save()
    }

    /** A drag of [dx]×[dy] preview widths and heights, and a pinch of [scale]. */
    fun move(dx: Float, dy: Float, scale: Float) {
        val s = _state.value
        if (!s.hasPicture) return
        edit { WallpaperFraming.moved(it, s.pictureWidth, s.pictureHeight, s.screenWidth, s.screenHeight, dx, dy, scale) }
    }

    fun centre() = edit { it.copy(zoom = WallpaperEdit.MIN_ZOOM, centerX = 0.5f, centerY = 0.5f) }

    fun undoAdjustments() = edit { it.withoutAdjustments() }

    private fun save() {
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(SAVE_DELAY_MILLIS)
            if (_state.value.hasPicture) repository.saveEdit(_state.value.edit)
        }
    }

    private fun renderPreview() {
        val picture = source ?: return
        val s = _state.value
        val set = WallpaperRenderer.preview(picture, s.edit, s.screenWidth, s.screenHeight)
        // A newer edit is already waiting: its own render follows.
        _state.update { if (it.edit != s.edit) it else it.showing(set) }
    }

    /** Draws the wallpaper at the screen's size and asks Android to set it on [target]'s screens. */
    fun apply(target: WallpaperTarget) {
        val picture = source ?: return
        val s = _state.value
        if (s.busy != null) return
        viewModelScope.launch {
            _state.update { it.copy(busy = "Setting the wallpaper…") }
            val outcome = runCatching {
                val (home, lock) = withContext(Dispatchers.Default) {
                    val base = WallpaperRenderer.render(picture, s.edit, s.screenWidth, s.screenHeight)
                    base.bitmap to if (target.lock) WallpaperRenderer.withLockText(base, s.edit) else base.bitmap
                }
                repository.apply(home, lock, target)
            }.getOrElse { WallpaperOutcome.Failed("The wallpaper couldn't be drawn (not enough memory?). Your current wallpaper is unchanged.") }
            val backup = repository.backup()
            _state.update {
                it.copy(
                    busy = null,
                    backup = backup,
                    message = when (outcome) {
                        is WallpaperOutcome.Done -> outcome.message
                        is WallpaperOutcome.Failed -> outcome.message
                    },
                )
            }
        }
    }

    /** Puts back the wallpapers the studio kept before its first change. */
    fun restore() {
        if (_state.value.busy != null) return
        viewModelScope.launch {
            _state.update { it.copy(busy = "Putting the earlier wallpaper back…") }
            val outcome = repository.restore()
            val backup = repository.backup()
            _state.update {
                it.copy(
                    busy = null,
                    backup = backup,
                    message = when (outcome) {
                        is WallpaperOutcome.Done -> outcome.message
                        is WallpaperOutcome.Failed -> outcome.message
                    },
                )
            }
        }
    }

    fun forgetBackup() {
        viewModelScope.launch {
            repository.forgetBackup()
            _state.update { it.copy(backup = null, message = "The kept wallpaper was deleted") }
        }
    }

    /** Deletes the studio's copy of the picture and starts over. */
    fun forgetPicture() {
        viewModelScope.launch {
            saveJob?.cancel()
            repository.forgetPicture()
            source = null
            _state.update {
                it.copy(hasPicture = false, pictureWidth = 0, pictureHeight = 0, edit = WallpaperEdit(), preview = null, lockPreview = null, palette = emptyList(), suggestedAccent = null, homeAdvice = emptyList(), lockAdvice = emptyList(), message = "The picture's copy was deleted")
            }
        }
    }

    /** Makes [rgb] the launcher's accent (the theme editor's main accent). */
    fun useAccent(rgb: Int) {
        viewModelScope.launch {
            val before = settings.launcherSettings.first().studio.accent
            settings.updateLauncherSettings { it.copy(studio = it.studio.copy(accent = rgb)) }
            _state.update { it.copy(previousAccent = before, accentUndoable = true, message = "Accent set to ${AccentPalette.nameOf(rgb)}") }
        }
    }

    fun undoAccent() {
        val before = _state.value.previousAccent
        viewModelScope.launch {
            settings.updateLauncherSettings { it.copy(studio = it.studio.copy(accent = before)) }
            _state.update { it.copy(accentUndoable = false, message = "Accent put back") }
        }
    }

    fun showMessage(text: String) = _state.update { it.copy(message = text) }

    fun messageShown() = _state.update { it.copy(message = null, accentUndoable = false) }

    private companion object {
        const val SAVE_DELAY_MILLIS = 600L
    }
}
