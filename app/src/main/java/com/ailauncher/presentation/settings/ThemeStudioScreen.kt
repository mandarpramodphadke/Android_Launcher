package com.ailauncher.presentation.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ailauncher.BuildConfig
import com.ailauncher.domain.model.AccentPalette
import com.ailauncher.domain.model.BackgroundStyle
import com.ailauncher.domain.model.CardStyle
import com.ailauncher.domain.model.ContrastLevel
import com.ailauncher.domain.model.CornerStyle
import com.ailauncher.domain.model.Density
import com.ailauncher.domain.model.IconShape
import com.ailauncher.domain.model.IconStyle
import com.ailauncher.domain.model.LauncherSettings
import com.ailauncher.domain.model.MotionLevel
import com.ailauncher.domain.model.Texture
import com.ailauncher.domain.model.TextureSettings
import com.ailauncher.domain.model.TextureTint
import com.ailauncher.domain.model.ThemeDraft
import com.ailauncher.domain.model.ThemeMode
import com.ailauncher.domain.model.ThemePreset
import com.ailauncher.domain.model.ThemeStudio
import com.ailauncher.domain.model.TypeStyle
import com.ailauncher.domain.model.comfortOf
import com.ailauncher.domain.model.look
import com.ailauncher.presentation.components.CardEmphasis
import com.ailauncher.presentation.components.LauncherCard
import com.ailauncher.presentation.components.SectionHeading
import com.ailauncher.presentation.theme.AiLauncherTheme
import com.ailauncher.presentation.theme.BackdropPlan
import com.ailauncher.presentation.theme.Backdrops
import com.ailauncher.presentation.theme.LauncherColorSchemes
import com.ailauncher.presentation.theme.LauncherTheme
import com.ailauncher.presentation.theme.LocalLauncherStyle
import com.ailauncher.presentation.theme.StudioColors
import com.ailauncher.presentation.theme.TextureLayer
import com.ailauncher.presentation.theme.ThemeBackdrop
import com.ailauncher.presentation.theme.resolveDarkTheme
import com.ailauncher.presentation.theme.rgb
import com.ailauncher.presentation.theme.studioScheme
import java.util.Locale
import kotlin.math.roundToInt

/**
 * THEME_STUDIO (1.18): the theme editor. A live preview of the home screen and of an app screen
 * sits above the controls; nothing changes until Apply.
 */
@Composable
fun ThemeStudioScreen(onBack: () -> Unit, viewModel: ThemeStudioViewModel = hiltViewModel()) {
    val loaded by viewModel.state.collectAsStateWithLifecycle()
    val ui = loaded ?: return
    ThemeStudioContent(
        ui,
        ThemeStudioActions(
            edit = viewModel::edit,
            usePreset = viewModel::usePreset,
            reset = viewModel::resetLook,
            discard = viewModel::discard,
            apply = viewModel::apply,
            back = onBack,
        ),
    )
}

/** What the editor can do; the defaults do nothing (previews and screenshots). */
data class ThemeStudioActions(
    val edit: ((ThemeDraft) -> ThemeDraft) -> Unit = {},
    val usePreset: (ThemePreset) -> Unit = {},
    val reset: () -> Unit = {},
    val discard: () -> Unit = {},
    val apply: () -> Unit = {},
    val back: () -> Unit = {},
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeStudioContent(ui: ThemeStudioUiState, actions: ThemeStudioActions, firstControl: Int = 0) {
    var confirmLeave by remember { mutableStateOf(false) }
    BackHandler(enabled = ui.changed) { confirmLeave = true }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Theme editor") },
                navigationIcon = {
                    IconButton(onClick = { if (ui.changed) confirmLeave = true else actions.back() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = { TextButton(onClick = actions.reset) { Text("Reset look") } },
            )
        },
        bottomBar = { ApplyBar(ui.changed, onDiscard = actions.discard, onApply = actions.apply) },
    ) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
            val previewHeight = (maxHeight * 0.36f).coerceIn(190.dp, 290.dp)
            Column(Modifier.fillMaxSize()) {
                ThemeLivePreview(ui.preview, Modifier.height(previewHeight).padding(horizontal = 16.dp, vertical = 8.dp))
                ThemeControls(ui.draft, actions, firstControl, Modifier.weight(1f))
            }
        }
    }
    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text("Apply your changes?") },
            text = { Text("The preview isn't saved yet.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmLeave = false
                    actions.apply()
                    actions.back()
                }) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = {
                    confirmLeave = false
                    actions.discard()
                    actions.back()
                }) { Text("Discard") }
            },
        )
    }
}

@Composable
internal fun ApplyBar(changed: Boolean, onDiscard: () -> Unit, onApply: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                if (changed) "Previewing your changes" else "This is your current look",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(onClick = onDiscard, enabled = changed) { Text("Discard") }
            Button(onClick = onApply, enabled = changed) { Text("Apply") }
        }
    }
}

// ------------------------------------------------------------------------------- preview //

/** A wallpaper stand-in, so glass and panel opacity have something to show through. */
private val SampleWallpaper = Brush.linearGradient(listOf(Color(0xFF1D3557), Color(0xFF457B9D), Color(0xFFE9C46A), Color(0xFFE76F51)))

/** Two miniature screens drawn with [preview]'s theme: the home screen and an app screen. */
@Composable
internal fun ThemeLivePreview(preview: LauncherSettings, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = "Preview of the theme" }, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        AiLauncherTheme(preview) {
            PreviewFrame(Modifier.weight(1f)) { HomeMini() }
            PreviewFrame(Modifier.weight(1f)) { ScreenMini() }
        }
    }
}

@Composable
private fun PreviewFrame(modifier: Modifier, content: @Composable () -> Unit) {
    val frame = RoundedCornerShape(20.dp)
    Box(
        modifier
            .fillMaxHeight()
            .clip(frame)
            .background(SampleWallpaper)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, frame),
    ) { content() }
}

@Composable
private fun HomeMini() {
    val style = LocalLauncherStyle.current
    val scheme = MaterialTheme.colorScheme
    val tokens = LauncherTheme.tokens
    // The sample wallpaper is dark enough for the white text, as Auto would choose on the phone.
    ThemeBackdrop(remember(scheme, style.studio) { Backdrops.home(scheme, style.studio, lightText = true) }, Modifier.fillMaxSize())
    Column(Modifier.fillMaxSize().padding(tokens.spacing.m), verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs)) {
        Text("9:41", style = MaterialTheme.typography.headlineMedium, color = Color.White, fontWeight = FontWeight.Light)
        Text("Thu 10 Dec · 82%", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.9f))
        Surface(shape = CircleShape, color = scheme.surface.copy(alpha = style.panelAlpha(0.74f))) {
            Text("Gym at 7:00", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp), maxLines = 1)
        }
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
            listOf(scheme.primary, scheme.secondary, scheme.tertiary, Color(0xFF8D99AE)).forEach { color ->
                val tint = if (style.iconStyle == IconStyle.GRAYSCALE) Color(0xFF9E9E9E) else color
                Box(Modifier.size((22 * style.iconScale).dp).background(tint, iconShapeFor(style.iconShape)))
            }
        }
        Surface(shape = RoundedCornerShape(tokens.radii.xl), color = scheme.surface.copy(alpha = style.panelAlpha(0.74f))) {
            Text(
                "Ask anything…",
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ScreenMini() {
    val scheme = MaterialTheme.colorScheme
    val tokens = LauncherTheme.tokens
    val studio = LocalLauncherStyle.current.studio
    Box(Modifier.fillMaxSize().background(scheme.background)) {
        if (studio.backdropOnScreens) ThemeBackdrop(remember(scheme, studio) { Backdrops.screen(scheme, studio) }, Modifier.fillMaxSize())
        ScreenMiniContent()
    }
}

@Composable
private fun ScreenMiniContent() {
    val scheme = MaterialTheme.colorScheme
    val tokens = LauncherTheme.tokens
    Column(
        Modifier.fillMaxSize().padding(horizontal = tokens.spacing.s, vertical = tokens.spacing.xs),
        verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs),
    ) {
        SectionHeading("Today")
        LauncherCard(emphasis = CardEmphasis.RAISED, modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(tokens.spacing.s)) {
            Text("Next step", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1)
            Text("Deep work", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            LinearProgressIndicator(progress = { 0.6f }, drawStopIndicator = {}, modifier = Modifier.fillMaxWidth())
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Glass", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f), maxLines = 1)
            Switch(checked = true, onCheckedChange = null)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(tokens.spacing.xs)) {
            Surface(shape = RoundedCornerShape(tokens.radii.s), color = scheme.primary) {
                Text("Apply", style = MaterialTheme.typography.labelSmall, color = scheme.onPrimary, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
            }
            Surface(shape = RoundedCornerShape(tokens.radii.s), color = scheme.secondaryContainer) {
                Text("Later", style = MaterialTheme.typography.labelSmall, color = scheme.onSecondaryContainer, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
            }
        }
    }
}

/** The preview's stand-in for the app icon shapes. */
private fun iconShapeFor(shape: IconShape): Shape = when (shape) {
    IconShape.SYSTEM -> RoundedCornerShape(28)
    IconShape.CIRCLE -> CircleShape
    IconShape.SQUIRCLE -> RoundedCornerShape(36)
    IconShape.ROUNDED_SQUARE -> RoundedCornerShape(20)
    IconShape.TEARDROP -> RoundedCornerShape(topStartPercent = 50, topEndPercent = 50, bottomEndPercent = 12, bottomStartPercent = 50)
}

// ------------------------------------------------------------------------------ controls //

@Composable
private fun ThemeControls(draft: ThemeDraft, actions: ThemeStudioActions, firstControl: Int, modifier: Modifier) {
    val edit = actions.edit
    val studio = draft.studio
    val own = draft.theme.look
    fun setStudio(change: (ThemeStudio) -> ThemeStudio) = edit { it.copy(studio = change(it.studio)) }
    LazyColumn(modifier.fillMaxWidth(), state = rememberLazyListState(initialFirstVisibleItemIndex = firstControl), contentPadding = PaddingValues(bottom = 24.dp)) {
        item(key = "presets") { PresetRow(draft, actions.usePreset) }
        item(key = "theme") { ThemePicker(selected = draft.theme, mode = draft.mode) { theme -> edit { it.copy(theme = theme) } } }
        item(key = "mode") {
            ChoiceRow(
                "Light or dark",
                when {
                    !draft.theme.supportsLight -> "This theme is always dark"
                    draft.theme.darkByDefault -> "System keeps this theme dark; Light shows its light version"
                    else -> null
                },
                listOf(ThemeMode.SYSTEM to "System", ThemeMode.LIGHT to "Light", ThemeMode.DARK to "Dark"),
                draft.mode,
                enabled = draft.theme.supportsLight,
            ) { mode -> edit { it.copy(mode = mode) } }
        }
        item(key = "accent") { AccentChoice("Accent", "Buttons, links, switches and highlights", studio.accent) { c -> setStudio { it.copy(accent = c) } } }
        item(key = "second") { AccentChoice("Second accent", "Chips, secondary buttons and charts", studio.secondaryAccent) { c -> setStudio { it.copy(secondaryAccent = c) } } }
        if (BuildConfig.THEME_PRESETS_2) {
            item(key = "gradient") { GradientChoice(studio.gradient) { g -> setStudio { it.copy(gradient = g) } } }
            item(key = "contrast") {
                ChoiceRow("Contrast", studio.contrast.description, ContrastLevel.entries.map { it to it.label }, studio.contrast) { c -> setStudio { it.copy(contrast = c) } }
            }
        }
        if (BuildConfig.TEXTURES) item(key = "texture") { TextureChoices(studio.texture) { t -> setStudio { it.copy(texture = t) } } }
        if ((BuildConfig.THEME_PRESETS_2 || BuildConfig.TEXTURES) && studio.hasBackdrop) {
            item(key = "where") {
                ChoiceRow(
                    "Gradient and texture on",
                    if (studio.backdropOnScreens) "Over the wallpaper and behind the launcher's screens" else "Over the wallpaper only",
                    listOf(false to "Home screen", true to "Home and screens"),
                    studio.backdropOnScreens,
                ) { on -> setStudio { it.copy(backdropOnScreens = on) } }
            }
        }
        item(key = "background") {
            ChoiceRow("Background", studio.background.description, BackgroundStyle.entries.map { it to it.label }, studio.background) { b -> setStudio { it.copy(background = b) } }
        }
        item(key = "panels") { PanelOpacity(draft) { value -> setStudio { it.copy(surfaceOpacity = value) } } }
        item(key = "cards") {
            ChoiceRow("Cards", (studio.cards ?: own.cards).description, themeOwn<CardStyle>(own.cards.label) + CardStyle.entries.map { it to it.label }, studio.cards) { c -> setStudio { it.copy(cards = c) } }
        }
        item(key = "corners") {
            ChoiceRow("Corners", null, themeOwn<CornerStyle>(own.corners.label) + CornerStyle.entries.map { it to it.label }, studio.corners) { c -> setStudio { it.copy(corners = c) } }
        }
        item(key = "type") { TypeChoice(own.type, studio.type) { t -> setStudio { it.copy(type = t) } } }
        item(key = "density") {
            ChoiceRow(
                "Density",
                "Spacing on the home screen, in the drawer and in lists",
                themeOwn<Density>(own.density.label) + Density.entries.map { it to it.label },
                studio.density,
            ) { d -> setStudio { it.copy(density = d) } }
        }
        item(key = "icons") { IconChoices(draft, edit) }
        item(key = "motion") {
            ChoiceRow(
                "Animation",
                studio.motion.description + ". Android's \"Remove animations\" always means Minimal.",
                // MOTION_ENGINE adds Enhanced.
                MotionLevel.entries.filter { BuildConfig.MOTION_ENGINE || it != MotionLevel.ENHANCED }.map { it to it.label },
                studio.motion,
            ) { m -> setStudio { it.copy(motion = m) } }
        }
    }
}

private fun <T> themeOwn(label: String): List<Pair<T?, String>> = listOf(null to "Theme's ($label)")

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T> ChoiceRow(
    title: String,
    subtitle: String?,
    options: List<Pair<T, String>>,
    selected: T,
    enabled: Boolean = true,
    onSelect: (T) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
            options.forEach { (value, label) ->
                FilterChip(selected = value == selected, onClick = { onSelect(value) }, label = { Text(label) }, enabled = enabled)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TypeChoice(own: TypeStyle, selected: TypeStyle?, onSelect: (TypeStyle?) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text("Typography", style = MaterialTheme.typography.titleSmall)
        Text((selected ?: own).description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
            FilterChip(selected = selected == null, onClick = { onSelect(null) }, label = { Text("Theme's (${own.label})") })
            TypeStyle.entries.filter { BuildConfig.THEME_PRESETS_2 || it != TypeStyle.BOLD }.forEach { type ->
                val family = when (type) {
                    TypeStyle.MONO, TypeStyle.TECHNICAL -> FontFamily.Monospace
                    TypeStyle.EDITORIAL -> FontFamily.Serif
                    else -> null
                }
                FilterChip(selected = selected == type, onClick = { onSelect(type) }, label = { Text(type.label, fontFamily = family) })
            }
        }
    }
}

@Composable
private fun PresetRow(draft: ThemeDraft, onPick: (ThemePreset) -> Unit) {
    Column(Modifier.padding(top = 8.dp)) {
        Text("Presets", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(horizontal = 16.dp))
        val presets = remember { ThemePreset.available(BuildConfig.THEME_PRESETS_2).filter { BuildConfig.TECH_UI || !it.theme.technical } }
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(presets, key = { it.id }) { preset ->
                val chosen = draft.theme == preset.theme && draft.studio == preset.studio.comfortOf(draft.studio)
                PresetCard(preset, chosen, draft.mode) { onPick(preset) }
            }
        }
    }
}

@Composable
private fun PresetCard(preset: ThemePreset, chosen: Boolean, mode: ThemeMode, onClick: () -> Unit) {
    val dark = resolveDarkTheme(preset.theme, preset.mode ?: mode, systemDark = true)
    val look = remember(preset) { preset.studio.forBuild(BuildConfig.THEME_PRESETS_2, BuildConfig.TEXTURES) }
    // The preset's own colours (accents and background), opaque, as its screens would look.
    val scheme = remember(preset, dark) {
        studioScheme(LauncherColorSchemes.forTheme(preset.theme, dark), preset.theme, dark, look).let { it.copy(background = it.background.copy(alpha = 1f), surface = it.surface.copy(alpha = 1f)) }
    }
    val backdrop = remember(scheme, look) { Backdrops.screen(scheme, look) }
    val shape = RoundedCornerShape(16.dp)
    Box(
        Modifier
            .width(132.dp)
            .clip(shape)
            .background(scheme.surface)
            .border(if (chosen) 2.dp else 1.dp, if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, shape)
            .semantics {
                role = Role.RadioButton
                selected = chosen
            }
            .clickable(onClick = onClick),
    ) {
        ThemeBackdrop(backdrop, Modifier.matchParentSize())
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(scheme.primary, scheme.secondary, scheme.tertiary).forEach { Box(Modifier.size(14.dp).background(it, CircleShape)) }
            }
            Text(preset.name, style = MaterialTheme.typography.labelLarge, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(preset.description, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** The editor's swatches: THEME_PRESETS_2's named accents, or the 1.18 swatches (named by their code). */
private val swatches: List<Pair<Int, String>> by lazy {
    if (BuildConfig.THEME_PRESETS_2) AccentPalette.NAMED.map { it.rgb to it.name } else StudioColors.ACCENTS.map { it to "Colour ${ThemeStudio.hex(it)}" }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AccentChoice(title: String, subtitle: String, value: Int?, defaultLabel: String = "Theme's", onPick: (Int?) -> Unit) {
    var editing by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        // THEME_PRESETS_2: the chosen colour by name ("Electric Blue", or its code).
        val chosen = if (BuildConfig.THEME_PRESETS_2 && value != null) "${AccentPalette.nameOf(value)} · " else ""
        Text(chosen + subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
            FilterChip(selected = value == null, onClick = { onPick(null) }, label = { Text(defaultLabel) })
            swatches.forEach { (swatch, name) -> Swatch(swatch, name, value == swatch) { onPick(swatch) } }
            val custom = value?.takeIf { v -> swatches.none { it.first == v } }
            Box(
                Modifier
                    .size(32.dp)
                    .background(custom?.let(::rgb) ?: MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape)
                    .border(if (custom != null) 3.dp else 1.dp, if (custom != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, CircleShape)
                    .semantics {
                        role = Role.Button
                        contentDescription = "Any colour by its hex code"
                    }
                    .clickable { editing = true },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Tag, null, Modifier.size(16.dp), tint = custom?.let { if (rgb(it).luminance() > 0.5f) Color.Black else Color.White } ?: MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    if (editing) HexDialog(value, onDismiss = { editing = false }) { picked ->
        editing = false
        onPick(picked)
    }
}

@Composable
private fun Swatch(rgbValue: Int, name: String, selected: Boolean, onClick: () -> Unit) {
    val color = rgb(rgbValue)
    Box(
        Modifier
            .size(32.dp)
            .background(color, CircleShape)
            .border(if (selected) 3.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, CircleShape)
            .semantics {
                role = Role.RadioButton
                this.selected = selected
                contentDescription = name
            }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Icon(Icons.Rounded.Check, null, Modifier.size(16.dp), tint = if (color.luminance() > 0.5f) Color.Black else Color.White)
    }
}

@Composable
private fun HexDialog(initial: Int?, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    var text by rememberSaveable { mutableStateOf(initial?.let { ThemeStudio.hex(it).removePrefix("#") } ?: "") }
    val parsed = ThemeStudio.parseHex(text)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Any colour") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { input -> text = input.uppercase(Locale.ROOT).filter { it in "0123456789ABCDEF" }.take(6) },
                    label = { Text("Hex code, e.g. 1E88E5") },
                    prefix = { Text("#") },
                    singleLine = true,
                )
                Text(
                    "If a colour is hard to read on your background, the launcher darkens or lightens it a little.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                parsed?.let { Box(Modifier.fillMaxWidth().height(28.dp).background(rgb(it), RoundedCornerShape(8.dp))) }
            }
        },
        confirmButton = { TextButton(onClick = { parsed?.let(onPick) }, enabled = parsed != null) { Text("Use") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** THEME_PRESETS_2 (1.25): how strongly the two accents wash the background. */
@Composable
private fun GradientChoice(value: Int, onChange: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Gradient", style = MaterialTheme.typography.titleSmall)
                Text(
                    "A soft wash of your two accents over the wallpaper and behind screens",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FilterChip(selected = value == 0, onClick = { onChange(0) }, label = { Text("Off") })
        }
        val slider = remember { SliderState(value.toFloat(), 9, 0f..ThemeStudio.MAX_GRADIENT.toFloat()) }
        LaunchedEffect(value) { slider.value = value.toFloat() }
        Slider(state = slider, onValueChange = { slider.value = it; onChange(it.roundToInt()) }, modifier = Modifier.semantics { contentDescription = "Gradient strength" })
        Text(
            if (value == 0) "Off" else "Strength $value%. It never takes text below the contrast you chose.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** TEXTURES (1.25): the texture, then its opacity, size, softness and colour. */
@Composable
private fun TextureChoices(value: TextureSettings, onChange: (TextureSettings) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            Text("Texture", style = MaterialTheme.typography.titleSmall)
            Text(
                "A faint pattern over the wallpaper and behind screens, never stronger than text allows",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // Opens with the chosen texture in view.
        val row = rememberLazyListState(initialFirstVisibleItemIndex = (value.texture.ordinal - 1).coerceAtLeast(0))
        LazyRow(state = row, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(Texture.entries, key = { it.name }) { texture ->
                TextureTile(texture, selected = value.texture == texture) { onChange(value.copy(texture = texture)) }
            }
        }
        if (value.texture == Texture.NONE) return@Column
        LabeledSlider("Opacity ${value.opacity}%", value.opacity, TextureSettings.MIN_OPACITY..TextureSettings.MAX_OPACITY, steps = 6) { onChange(value.copy(opacity = it)) }
        LabeledSlider("Size ${value.scale}%", value.scale, TextureSettings.MIN_SCALE..TextureSettings.MAX_SCALE, steps = 5) { onChange(value.copy(scale = it)) }
        ChoiceRow("Softness", null, listOf(0 to "Sharp", 1 to "Soft", 2 to "Softer", 3 to "Blurred"), value.softness) { s -> onChange(value.copy(softness = s)) }
        ChoiceRow("Colour", if (value.tint == TextureTint.NEUTRAL) "Light on dark backgrounds, dark on light ones" else null, TextureTint.entries.map { it to it.label }, value.tint) { t ->
            onChange(value.copy(tint = t))
        }
    }
}

@Composable
internal fun TextureTile(texture: Texture, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.width(64.dp)) {
        Box(
            Modifier
                .size(56.dp)
                .clip(shape)
                .background(scheme.surfaceContainerHigh)
                .border(if (selected) 2.dp else 1.dp, if (selected) scheme.primary else scheme.outlineVariant, shape)
                .semantics {
                    role = Role.RadioButton
                    this.selected = selected
                    contentDescription = "${texture.label} texture"
                }
                .clickable(onClick = onClick),
        ) {
            if (texture != Texture.NONE) {
                val plan = remember(texture, scheme.onSurface) { BackdropPlan(texture = TextureLayer(texture, scheme.onSurface, 0.6f, 1f, 0)) }
                ThemeBackdrop(plan, Modifier.matchParentSize())
            }
        }
        Text(texture.label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun LabeledSlider(label: String, value: Int, range: IntRange, steps: Int, onChange: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall)
        val slider = remember { SliderState(value.toFloat(), steps, range.first.toFloat()..range.last.toFloat()) }
        LaunchedEffect(value) { slider.value = value.toFloat() }
        Slider(state = slider, onValueChange = { slider.value = it; onChange(it.roundToInt()) }, modifier = Modifier.semantics { contentDescription = label })
    }
}

@Composable
private fun PanelOpacity(draft: ThemeDraft, onChange: (Int?) -> Unit) {
    val value = draft.studio.surfaceOpacity
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Surface transparency", style = MaterialTheme.typography.titleSmall)
                Text(
                    "How see-through the drawer, folders and menus are" + if (draft.theme == com.ailauncher.domain.model.AppTheme.LIQUID_GLASS) ", and the screens of Liquid Glass" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FilterChip(selected = value == null, onClick = { onChange(null) }, label = { Text("Theme's") })
        }
        val slider = remember { SliderState((value ?: ThemeStudio.MAX_OPACITY).toFloat(), 11, ThemeStudio.MIN_OPACITY.toFloat()..ThemeStudio.MAX_OPACITY.toFloat()) }
        LaunchedEffect(value) { slider.value = (value ?: ThemeStudio.MAX_OPACITY).toFloat() }
        Slider(state = slider, onValueChange = { slider.value = it; onChange(it.roundToInt()) })
        Text(
            if (value == null) "The theme's own" else "Opaque: $value%. It never gets thinner than text needs to stay readable.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun IconChoices(draft: ThemeDraft, edit: ((ThemeDraft) -> ThemeDraft) -> Unit) {
    ChoiceRow(
        "App icons",
        null,
        listOf(IconStyle.ORIGINAL to "Original", IconStyle.THEMED to "Themed", IconStyle.GRAYSCALE to "Greyscale"),
        draft.iconStyle,
    ) { s -> edit { it.copy(iconStyle = s) } }
    if (BuildConfig.ICON_CUSTOMIZATION) {
        ChoiceRow(
            "Icon shape",
            null,
            listOf(IconShape.SYSTEM to "Phone's", IconShape.CIRCLE to "Circle", IconShape.SQUIRCLE to "Squircle", IconShape.ROUNDED_SQUARE to "Rounded square", IconShape.TEARDROP to "Teardrop"),
            draft.iconShape,
        ) { s -> edit { it.copy(iconShape = s) } }
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text("Icon size ${draft.iconSizePercent}%", style = MaterialTheme.typography.titleSmall)
            val slider = remember { SliderState(draft.iconSizePercent.toFloat(), 7, LauncherSettings.MIN_ICON_SIZE.toFloat()..LauncherSettings.MAX_ICON_SIZE.toFloat()) }
            Slider(state = slider, onValueChange = { v -> slider.value = v; edit { it.copy(iconSizePercent = v.roundToInt()) } })
        }
    }
}
