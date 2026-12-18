package com.ailauncher.presentation.wallpaper

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ailauncher.BuildConfig
import com.ailauncher.domain.model.AccentPalette
import com.ailauncher.domain.model.ClockFont
import com.ailauncher.domain.model.LockTextPosition
import com.ailauncher.domain.model.LockTextSize
import com.ailauncher.domain.model.ScreenArea
import com.ailauncher.domain.model.Texture
import com.ailauncher.domain.model.TextureSettings
import com.ailauncher.domain.model.WallpaperAreas
import com.ailauncher.domain.model.WallpaperBackup
import com.ailauncher.domain.model.WallpaperEdit
import com.ailauncher.domain.model.WallpaperPreview
import com.ailauncher.domain.model.WallpaperTarget
import com.ailauncher.presentation.components.SpecialAccess
import com.ailauncher.presentation.settings.AccentChoice
import com.ailauncher.presentation.settings.ChoiceRow
import com.ailauncher.presentation.settings.LabeledSlider
import com.ailauncher.presentation.settings.TextureTile
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** The studio's pages. */
enum class WallpaperTab(val title: String) {
    PICTURE("Picture"),
    ADJUST("Adjust"),
    TEXT("Lock text"),
    COLOURS("Colours"),
}

/** What the studio's controls do; defaults do nothing (previews and screenshots). */
class WallpaperStudioActions(
    val back: () -> Unit = {},
    val pickPicture: () -> Unit = {},
    val phonePicker: () -> Unit = {},
    val edit: ((WallpaperEdit) -> WallpaperEdit) -> Unit = {},
    val move: (Float, Float, Float) -> Unit = { _, _, _ -> },
    val centre: () -> Unit = {},
    val undoAdjustments: () -> Unit = {},
    val forgetPicture: () -> Unit = {},
    val apply: (WallpaperTarget) -> Unit = {},
    val restore: () -> Unit = {},
    val forgetBackup: () -> Unit = {},
    val useAccent: (Int) -> Unit = {},
    val undoAccent: () -> Unit = {},
    /** Opens Android's all-files access page (null where this version doesn't ask for it). */
    val allowFullAccess: (() -> Unit)? = null,
    val messageShown: () -> Unit = {},
)

/**
 * WALLPAPER_STUDIO (1.28): pick a picture, place and adjust it, add lock-screen text, preview it
 * on the home and lock screens, then set it with Android's WallpaperManager.
 */
@Composable
fun WallpaperStudioScreen(onBack: () -> Unit, viewModel: WallpaperStudioViewModel = hiltViewModel()) {
    val ui by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // Android's photo picker: no storage permission, only the picture the user chooses.
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let(viewModel::pick) }
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    val actions = remember(viewModel, picker) {
        WallpaperStudioActions(
            back = onBack,
            pickPicture = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            phonePicker = {
                runCatching { context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Choose wallpaper")) }
                    .onFailure { viewModel.showMessage("This phone has no wallpaper picker") }
            },
            edit = viewModel::edit,
            move = viewModel::move,
            centre = viewModel::centre,
            undoAdjustments = viewModel::undoAdjustments,
            forgetPicture = viewModel::forgetPicture,
            apply = viewModel::apply,
            restore = viewModel::restore,
            forgetBackup = viewModel::forgetBackup,
            useAccent = viewModel::useAccent,
            undoAccent = viewModel::undoAccent,
            allowFullAccess = if (BuildConfig.BROAD_FILE_ACCESS) {
                { SpecialAccess.open(context, SpecialAccess.allFilesAccessIntent(context)) }
            } else {
                null
            },
            messageShown = viewModel::messageShown,
        )
    }
    WallpaperStudioContent(ui, actions)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WallpaperStudioContent(
    ui: WallpaperStudioUiState,
    actions: WallpaperStudioActions,
    initialTab: WallpaperTab = WallpaperTab.PICTURE,
    initialPreview: WallpaperPreview = WallpaperPreview.HOME,
) {
    var tab by rememberSaveable { mutableStateOf(initialTab) }
    var preview by rememberSaveable { mutableStateOf(initialPreview) }
    var guides by rememberSaveable { mutableStateOf(true) }
    var choosingTarget by rememberSaveable { mutableStateOf(false) }
    var confirmRestore by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(ui.message) {
        val message = ui.message ?: return@LaunchedEffect
        val undo = ui.accentUndoable
        val result = snackbar.showSnackbar(message, actionLabel = if (undo) "Undo" else null, duration = SnackbarDuration.Short)
        actions.messageShown()
        if (undo && result == SnackbarResult.ActionPerformed) actions.undoAccent()
    }
    // The lock-screen text shows only on the lock screen's preview.
    LaunchedEffect(tab) { if (tab == WallpaperTab.TEXT) preview = WallpaperPreview.LOCK }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Wallpaper Studio") },
                navigationIcon = {
                    IconButton(onClick = actions.back) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
                },
                actions = { TextButton(onClick = actions.phonePicker) { Text("Phone's picker") } },
            )
        },
        bottomBar = { SetBar(ui) { choosingTarget = true } },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
            val previewHeight = (maxHeight * PREVIEW_SHARE).coerceIn(MIN_PREVIEW, MAX_PREVIEW)
            Column(Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxWidth().height(previewHeight).padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        PhonePreview(ui, preview, guides, actions)
                    }
                    Text(
                        when {
                            preview == WallpaperPreview.LOCK -> "Preview only · your phone draws its own lock screen"
                            ui.hasPicture -> "Preview · drag to move, pinch to zoom"
                            else -> "Preview"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.padding(top = 4.dp, start = 16.dp, end = 16.dp),
                    )
                }
                PreviewSwitch(preview, { preview = it }, guides, { guides = it })
                Surface(
                    Modifier.weight(1f).fillMaxWidth(),
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Column {
                        PrimaryTabRow(selectedTabIndex = tab.ordinal, containerColor = Color.Transparent) {
                            WallpaperTab.entries.forEach { option ->
                                Tab(
                                    selected = tab == option,
                                    onClick = { tab = option },
                                    text = { Text(option.title, maxLines = 1) },
                                    icon = { Icon(option.icon(), null) },
                                )
                            }
                        }
                        LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(bottom = 24.dp)) {
                            when (tab) {
                                WallpaperTab.PICTURE -> pictureControls(ui, actions) { confirmRestore = true }
                                WallpaperTab.ADJUST -> adjustControls(ui, actions)
                                WallpaperTab.TEXT -> textControls(ui, actions)
                                WallpaperTab.COLOURS -> colourControls(ui, actions)
                            }
                        }
                    }
                }
            }
        }
    }
    if (choosingTarget) {
        TargetDialog(ui, onDismiss = { choosingTarget = false }) { target ->
            choosingTarget = false
            actions.apply(target)
        }
    }
    if (confirmRestore) {
        ui.backup?.let { backup ->
            AlertDialog(
                onDismissRequest = { confirmRestore = false },
                title = { Text("Put the earlier wallpaper back?") },
                text = { Text("This sets the ${screens(backup.target)} wallpaper you had before the studio first changed it. The studio's picture stays here.") },
                confirmButton = {
                    TextButton(onClick = {
                        confirmRestore = false
                        actions.restore()
                    }) { Text("Restore") }
                },
                dismissButton = { TextButton(onClick = { confirmRestore = false }) { Text("Cancel") } },
            )
        } ?: run { confirmRestore = false }
    }
    ui.busy?.let { BusyDialog(it) }
}

private fun WallpaperTab.icon() = when (this) {
    WallpaperTab.PICTURE -> Icons.Rounded.Photo
    WallpaperTab.ADJUST -> Icons.Rounded.Tune
    WallpaperTab.TEXT -> Icons.Rounded.TextFields
    WallpaperTab.COLOURS -> Icons.Rounded.Palette
}

private fun screens(target: WallpaperTarget): String = when (target) {
    WallpaperTarget.HOME -> "home-screen"
    WallpaperTarget.LOCK -> "lock-screen"
    WallpaperTarget.BOTH -> "home and lock-screen"
}

@Composable
private fun PreviewSwitch(preview: WallpaperPreview, onPreview: (WallpaperPreview) -> Unit, guides: Boolean, onGuides: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SingleChoiceSegmentedButtonRow(Modifier.weight(1f)) {
            WallpaperPreview.entries.forEachIndexed { index, option ->
                SegmentedButton(
                    selected = preview == option,
                    onClick = { onPreview(option) },
                    shape = SegmentedButtonDefaults.itemShape(index, WallpaperPreview.entries.size),
                ) { Text(option.label, maxLines = 1) }
            }
        }
        FilterChip(selected = guides, onClick = { onGuides(!guides) }, label = { Text("Guides") })
    }
}

/** A phone-shaped preview: the rendered picture with the screen's usual furniture, labelled as a preview. */
@Composable
private fun PhonePreview(ui: WallpaperStudioUiState, mode: WallpaperPreview, guides: Boolean, actions: WallpaperStudioActions) {
    val aspect = ui.screenWidth.toFloat() / ui.screenHeight.coerceAtLeast(1)
    val shape = RoundedCornerShape(22.dp)
    val move by rememberUpdatedState(actions.move)
    val gestures = if (ui.hasPicture) {
        Modifier.pointerInput(Unit) {
            detectTransformGestures { _, pan, zoom, _ -> move(pan.x / size.width, pan.y / size.height, zoom) }
        }
    } else {
        Modifier
    }
    BoxWithConstraints(
        Modifier
            .fillMaxHeight()
            .aspectRatio(aspect)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFF2B3550), Color(0xFF151A26))))
            .border(2.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .then(gestures)
            .semantics {
                contentDescription = if (ui.hasPicture) {
                    "Preview of the ${mode.label.lowercase()}. Drag to move the picture, pinch to zoom."
                } else {
                    "Preview of the ${mode.label.lowercase()}"
                }
            },
    ) {
        val image = if (mode == WallpaperPreview.LOCK) ui.lockPreview else ui.preview
        val w = maxWidth
        val h = maxHeight
        if (image != null) {
            Image(image, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
            StatusBar(w)
            when (mode) {
                WallpaperPreview.HOME -> HomeFurniture(w, h)
                WallpaperPreview.LOCK -> LockFurniture(w, h)
            }
            if (guides) WallpaperAreas.forPreview(mode).forEach { Guide(it, w, h) }
        } else if (!ui.loading) {
            // No picture yet: the whole phone is the button.
            Column(
                Modifier.fillMaxSize().clickable(onClickLabel = "Choose a picture", onClick = actions.pickPicture).padding(12.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(Icons.Rounded.AddPhotoAlternate, null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(32.dp))
                Spacer(Modifier.height(6.dp))
                Text("Choose a picture", color = Color.White, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
            }
        }
    }
}

private val furnitureShadow = Shadow(Color.Black.copy(alpha = 0.45f), blurRadius = 4f)

@Composable
private fun StatusBar(w: Dp) {
    // Inset past the preview's rounded corners.
    Row(Modifier.fillMaxWidth().padding(horizontal = w * 0.11f, vertical = w * 0.03f), verticalAlignment = Alignment.CenterVertically) {
        val size = (w.value * 0.05f).sp
        Text("9:41", color = Color.White, style = TextStyle(fontSize = size, lineHeight = size * 1.15f, shadow = furnitureShadow))
        Spacer(Modifier.weight(1f))
        repeat(3) { Box(Modifier.padding(start = 2.dp).size(w * 0.03f).background(Color.White.copy(alpha = 0.85f), CircleShape)) }
    }
}

@Composable
private fun HomeFurniture(w: Dp, h: Dp) {
    val icon = w * 0.13f
    Column(Modifier.fillMaxWidth().offset(y = h * WallpaperAreas.HOME_CLOCK.top + h * 0.02f).padding(horizontal = w * 0.08f)) {
        Text("9:41", color = Color.White, fontSize = (w.value * 0.17f).sp, fontWeight = FontWeight.Light, style = TextStyle(shadow = furnitureShadow))
        Text("Tuesday, 24 November", color = Color.White, fontSize = (w.value * 0.045f).sp, style = TextStyle(shadow = furnitureShadow))
    }
    Column(
        Modifier.fillMaxWidth().offset(y = h * 0.56f).padding(horizontal = w * 0.08f),
        verticalArrangement = Arrangement.spacedBy(h * 0.035f),
    ) {
        repeat(2) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                repeat(4) { Box(Modifier.size(icon).background(Color.White.copy(alpha = 0.82f), CircleShape)) }
            }
        }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .offset(y = h * WallpaperAreas.HOME_DOCK.top)
            .padding(horizontal = w * 0.05f)
            .background(Color.White.copy(alpha = 0.22f), RoundedCornerShape(50))
            .padding(horizontal = w * 0.05f, vertical = w * 0.025f),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        repeat(4) { Box(Modifier.size(icon).background(Color.White.copy(alpha = 0.9f), CircleShape)) }
    }
}

@Composable
private fun LockFurniture(w: Dp, h: Dp) {
    val clock = WallpaperAreas.LOCK_CLOCK
    Column(
        Modifier.fillMaxWidth().offset(y = h * clock.top + h * 0.04f),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Tue 24 Nov", color = Color.White, fontSize = (w.value * 0.05f).sp, style = TextStyle(shadow = furnitureShadow))
        Text("9:41", color = Color.White, fontSize = (w.value * 0.24f).sp, fontWeight = FontWeight.Light, style = TextStyle(shadow = furnitureShadow))
    }
    Column(
        Modifier.fillMaxWidth().offset(y = h * WallpaperAreas.LOCK_NOTIFICATIONS.top + h * 0.02f).padding(horizontal = w * 0.06f),
        verticalArrangement = Arrangement.spacedBy(h * 0.012f),
    ) {
        repeat(2) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Color.White.copy(alpha = 0.78f), RoundedCornerShape(w * 0.05f))
                    .padding(w * 0.04f),
                verticalArrangement = Arrangement.spacedBy(w * 0.02f),
            ) {
                Box(Modifier.fillMaxWidth(0.45f).height(w * 0.03f).background(Color(0xFF5F6368), RoundedCornerShape(50)))
                Box(Modifier.fillMaxWidth(0.8f).height(w * 0.025f).background(Color(0xFF9AA0A6), RoundedCornerShape(50)))
            }
        }
    }
    Row(
        Modifier.fillMaxWidth().offset(y = h * WallpaperAreas.LOCK_SHORTCUTS.top + h * 0.05f).padding(horizontal = w * 0.07f),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val small = w * 0.11f
        Box(Modifier.size(small).background(Color.Black.copy(alpha = 0.35f), CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.FlashlightOn, null, tint = Color.White, modifier = Modifier.size(small * 0.55f))
        }
        Icon(Icons.Rounded.Fingerprint, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(small))
        Box(Modifier.size(small).background(Color.Black.copy(alpha = 0.35f), CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.CameraAlt, null, tint = Color.White, modifier = Modifier.size(small * 0.55f))
        }
    }
}

/** A dashed band where the phone draws something, with its name. */
@Composable
private fun Guide(area: ScreenArea, w: Dp, h: Dp) {
    val density = LocalDensity.current
    val dash = with(density) { PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())) }
    Box(
        Modifier
            .offset(x = w * 0.03f, y = h * area.top)
            .width(w * 0.94f)
            .height(h * (area.bottom - area.top))
            .drawBehind {
                drawRoundRect(
                    color = Color(0xFFFFD54F),
                    cornerRadius = CornerRadius(6.dp.toPx()),
                    style = Stroke(width = 1.dp.toPx(), pathEffect = dash),
                )
            },
    ) {
        // On the band's top edge at the end, where the phone's own clock and icons don't sit.
        val size = (w.value * 0.04f).sp
        Text(
            area.label,
            color = Color.Black,
            style = TextStyle(fontSize = size, lineHeight = size * 1.15f),
            maxLines = 1,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = (-6).dp, y = -(w * 0.035f))
                .background(Color(0xFFFFD54F), RoundedCornerShape(3.dp))
                .padding(horizontal = 3.dp, vertical = 1.dp),
        )
    }
}

@Composable
private fun SetBar(ui: WallpaperStudioUiState, onSet: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                when {
                    !ui.support.canApply -> "This phone doesn't let apps set wallpapers"
                    !ui.hasPicture -> "Choose a picture to start"
                    else -> "Nothing changes until you set it"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Button(onClick = onSet, enabled = ui.hasPicture && ui.support.canApply && ui.busy == null) { Text("Set wallpaper") }
        }
    }
}

@Composable
private fun TargetDialog(ui: WallpaperStudioUiState, onDismiss: () -> Unit, onSet: (WallpaperTarget) -> Unit) {
    var target by rememberSaveable { mutableStateOf(WallpaperTarget.BOTH) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Set as wallpaper") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                WallpaperTarget.entries.forEach { option ->
                    Row(
                        Modifier.fillMaxWidth().selectable(selected = target == option, role = Role.RadioButton) { target = option }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = target == option, onClick = null)
                        Spacer(Modifier.width(8.dp))
                        Text(option.label)
                    }
                }
                val notes = buildList {
                    if (target == WallpaperTarget.HOME && ui.edit.lockText.isNotBlank()) add("The lock-screen text is left out on the home screen.")
                    addAll(ui.support.notes(target))
                    add("If Android can't set it, your current wallpaper stays as it is.")
                }
                notes.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        },
        confirmButton = { TextButton(onClick = { onSet(target) }) { Text("Set wallpaper") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun BusyDialog(text: String) {
    Dialog(onDismissRequest = {}, properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)) {
        Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Row(Modifier.padding(24.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                CircularProgressIndicator(Modifier.size(28.dp))
                Text(text)
            }
        }
    }
}

@Composable
private fun Note(text: String, warning: Boolean = false, action: Pair<String, () -> Unit>? = null) {
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (warning) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(text, style = MaterialTheme.typography.bodySmall, color = if (warning) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant)
            action?.let { (label, onClick) -> TextButton(onClick = onClick, modifier = Modifier.align(Alignment.End)) { Text(label) } }
        }
    }
}

@Composable
private fun Hint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

private fun LazyListScope.pictureControls(ui: WallpaperStudioUiState, actions: WallpaperStudioActions, onRestore: () -> Unit) {
    ui.support.blockedReason?.let { reason -> item(key = "blocked") { Note(reason, warning = true) } }
    item(key = "pick") {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = actions.pickPicture) {
                Icon(Icons.Rounded.AddPhotoAlternate, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (ui.hasPicture) "Choose another" else "Choose a picture")
            }
            if (ui.hasPicture) TextButton(onClick = actions.centre) { Text("Centre it") }
        }
    }
    item(key = "privacy") {
        Hint("AI Launcher keeps a smaller copy of the picture on this phone so you can come back to it. It's never backed up or shared.")
    }
    if (ui.hasPicture) {
        item(key = "zoom") {
            LabeledSlider("Zoom ${ui.edit.zoom}%", ui.edit.zoom, WallpaperEdit.MIN_ZOOM..WallpaperEdit.MAX_ZOOM, steps = ZOOM_STEPS) { z -> actions.edit { it.copy(zoom = z) } }
        }
        item(key = "drag") { Hint("Drag the preview to move the picture, pinch to zoom.") }
        item(key = "forget") {
            TextButton(onClick = actions.forgetPicture, modifier = Modifier.padding(horizontal = 8.dp)) { Text("Delete the studio's copy") }
        }
    }
    ui.backup?.let { backup -> item(key = "backup") { BackupCard(backup, onRestore, actions.forgetBackup) } }
    val allow = actions.allowFullAccess
    if (ui.support.canApply && !ui.support.canKeepCopy && allow != null) {
        item(key = "access") {
            Note(
                "To offer Restore, AI Launcher keeps a copy of your current wallpaper before changing it. Android allows reading it only with all-files access.",
                action = "Allow" to allow,
            )
        }
    }
}

@Composable
private fun BackupCard(backup: WallpaperBackup, onRestore: () -> Unit, onForget: () -> Unit) {
    val date = remember(backup.takenAtMillis) {
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).format(Instant.ofEpochMilli(backup.takenAtMillis).atZone(ZoneId.systemDefault()))
    }
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text("Your earlier wallpaper is kept", style = MaterialTheme.typography.titleSmall)
            Text(
                "Kept on $date. Restore puts back the ${screens(backup.target)} wallpaper you had before the studio first changed it." +
                    if (backup.restorable) "" else " Android didn't let AI Launcher keep all of it, so only part comes back.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                TextButton(onClick = onForget) { Text("Delete it") }
                FilledTonalButton(onClick = onRestore) { Text("Restore") }
            }
        }
    }
}

private fun LazyListScope.adjustControls(ui: WallpaperStudioUiState, actions: WallpaperStudioActions) {
    if (!ui.hasPicture) {
        item(key = "first") { Note("Choose a picture first, on the Picture page.") }
        return
    }
    val edit = ui.edit
    item(key = "brightness") {
        val sign = if (edit.brightness > 0) "+" else ""
        LabeledSlider("Brightness $sign${edit.brightness}%", edit.brightness, WallpaperEdit.MIN_BRIGHTNESS..WallpaperEdit.MAX_BRIGHTNESS, steps = BRIGHTNESS_STEPS) { v -> actions.edit { it.copy(brightness = v) } }
    }
    item(key = "saturation") {
        LabeledSlider("Colour ${edit.saturation}%", edit.saturation, 0..WallpaperEdit.MAX_SATURATION, steps = SATURATION_STEPS) { v -> actions.edit { it.copy(saturation = v) } }
    }
    item(key = "blur") {
        LabeledSlider(if (edit.blur == 0) "Blur off" else "Blur ${edit.blur}", edit.blur, 0..WallpaperEdit.MAX_BLUR, steps = WallpaperEdit.MAX_BLUR - 1) { v -> actions.edit { it.copy(blur = v) } }
    }
    item(key = "vignette") {
        LabeledSlider(if (edit.vignette == 0) "Darker corners off" else "Darker corners ${edit.vignette}%", edit.vignette, 0..WallpaperEdit.MAX_VIGNETTE, steps = VIGNETTE_STEPS) { v -> actions.edit { it.copy(vignette = v) } }
    }
    item(key = "tint") {
        AccentChoice("Tint", "A wash of colour over the picture", edit.tint, defaultLabel = "None") { rgb -> actions.edit { it.copy(tint = rgb) } }
    }
    if (edit.tint != null) {
        item(key = "tintStrength") {
            LabeledSlider("Tint ${edit.tintStrength}%", edit.tintStrength, WallpaperEdit.MIN_TINT..WallpaperEdit.MAX_TINT, steps = TINT_STEPS) { v -> actions.edit { it.copy(tintStrength = v) } }
        }
    }
    item(key = "texture") {
        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Text("Texture", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(horizontal = 16.dp))
            Text(
                "The launcher's textures, drawn into the picture",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(Texture.entries) { texture -> TextureTile(texture, edit.texture == texture) { actions.edit { it.copy(texture = texture) } } }
            }
        }
    }
    if (edit.texture != Texture.NONE) {
        item(key = "textureOpacity") {
            LabeledSlider("Texture ${edit.textureOpacity}%", edit.textureOpacity, TextureSettings.MIN_OPACITY..TextureSettings.MAX_OPACITY, steps = TEXTURE_STEPS) { v ->
                actions.edit { it.copy(textureOpacity = v) }
            }
        }
    }
    if (edit.adjusted) {
        item(key = "undo") { TextButton(onClick = actions.undoAdjustments, modifier = Modifier.padding(horizontal = 8.dp)) { Text("Undo all adjustments") } }
    }
}

private fun LazyListScope.textControls(ui: WallpaperStudioUiState, actions: WallpaperStudioActions) {
    val edit = ui.edit
    item(key = "about") {
        Hint("Words drawn on the lock-screen picture only, never the home screen's. Anyone who picks up your phone can read them, so leave out private details.")
    }
    item(key = "text") {
        OutlinedTextField(
            value = edit.text,
            onValueChange = { v -> actions.edit { it.copy(text = v) } },
            label = { Text("Lock-screen text") },
            placeholder = { Text("A word, a quote or a name") },
            singleLine = true,
            supportingText = { Text("${edit.text.length} / ${WallpaperEdit.MAX_TEXT}") },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
    if (edit.lockText.isNotBlank()) {
        item(key = "font") {
            ChoiceRow(
                "Font",
                null,
                listOf(ClockFont.DEFAULT to "Default", ClockFont.CONDENSED to "Condensed", ClockFont.SERIF to "Serif", ClockFont.MONO to "Monospace", ClockFont.BOLD to "Bold"),
                edit.textFont,
            ) { f -> actions.edit { it.copy(textFont = f) } }
        }
        item(key = "size") { ChoiceRow("Size", null, LockTextSize.entries.map { it to it.label }, edit.textSize) { s -> actions.edit { it.copy(textSize = s) } } }
        item(key = "position") {
            ChoiceRow("Position", "Under the clock and above the shortcuts stay clear; notifications can cover the middle", LockTextPosition.entries.map { it to it.label }, edit.textPosition) { p ->
                actions.edit { it.copy(textPosition = p) }
            }
        }
        item(key = "colour") { Hint("The colour follows the picture: light on dark parts, dark on light ones.") }
    }
    item(key = "clock") {
        Note("Android draws the lock-screen clock, notifications and shortcuts itself, and apps can't move or restyle them. Some phones let you change the clock in their own lock-screen or wallpaper settings.")
    }
}

@OptIn(ExperimentalLayoutApi::class)
private fun LazyListScope.colourControls(ui: WallpaperStudioUiState, actions: WallpaperStudioActions) {
    if (!ui.hasPicture) {
        item(key = "first") { Note("Choose a picture first, on the Picture page.") }
        return
    }
    item(key = "palette") {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text("Colours in this picture", style = MaterialTheme.typography.titleSmall)
            Text(
                "Tap one to make it the launcher's accent. Material You and Liquid Glass follow the wallpaper's own colours once it's set.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 10.dp)) {
                ui.palette.forEach { rgb -> PaletteSwatch(rgb, suggested = rgb == ui.suggestedAccent) { actions.useAccent(rgb) } }
            }
            ui.suggestedAccent?.let { Text("Suggested accent: ${AccentPalette.nameOf(it)}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp)) }
        }
    }
    item(key = "readability") {
        Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Text("Readability", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(horizontal = 16.dp))
            val lock = ui.lockAdvice.map { "Lock screen · $it" }
            val home = ui.homeAdvice.map { "Home screen · $it" }
            if (lock.isEmpty() && home.isEmpty()) {
                Hint("Text on both screens should be easy to read over this picture.")
            } else {
                (lock + home).forEach { Note(it) }
            }
        }
    }
}

@Composable
private fun PaletteSwatch(rgb: Int, suggested: Boolean, onClick: () -> Unit) {
    val name = AccentPalette.nameOf(rgb)
    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(Color(0xFF000000.toInt() or rgb))
            .border(if (suggested) 3.dp else 1.dp, if (suggested) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, CircleShape)
            .clickable(onClickLabel = "Use as accent", role = Role.Button, onClick = onClick)
            .semantics { contentDescription = if (suggested) "$name, suggested" else name },
    )
}

private const val PREVIEW_SHARE = 0.42f
private val MIN_PREVIEW = 220.dp
private val MAX_PREVIEW = 380.dp
private const val ZOOM_STEPS = 29
private const val BRIGHTNESS_STEPS = 19
private const val SATURATION_STEPS = 15
private const val VIGNETTE_STEPS = 7
private const val TINT_STEPS = 12
private const val TEXTURE_STEPS = 6
