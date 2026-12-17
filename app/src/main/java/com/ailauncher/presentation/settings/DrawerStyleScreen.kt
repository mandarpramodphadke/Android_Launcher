package com.ailauncher.presentation.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.ailauncher.BuildConfig
import com.ailauncher.domain.model.DrawerLabelWeight
import com.ailauncher.domain.model.DrawerLook
import com.ailauncher.domain.model.DrawerOpening
import com.ailauncher.domain.model.DrawerSort
import com.ailauncher.domain.model.DrawerStyle
import com.ailauncher.domain.model.LauncherSettings
import com.ailauncher.domain.repository.SettingsRepository
import com.ailauncher.presentation.drawer.AppDrawerViewModel
import com.ailauncher.presentation.drawer.DrawerCallbacks
import com.ailauncher.presentation.drawer.DrawerContent
import com.ailauncher.presentation.drawer.DrawerUiState
import com.ailauncher.presentation.drawer.drawerStyleIcon
import com.ailauncher.presentation.theme.LauncherTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/*
 * DRAWER_STYLES (1.19): Settings ▸ App drawer ▸ Drawer style. The six styles and their options,
 * with a live preview of the user's own drawer above them. Changes apply at once (they are easy
 * to change back, and the preview already shows them).
 */

@HiltViewModel
class DrawerStyleViewModel @Inject constructor(private val settings: SettingsRepository) : ViewModel() {
    val state: StateFlow<LauncherSettings?> = settings.launcherSettings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun edit(transform: (DrawerLook) -> DrawerLook) {
        viewModelScope.launch { settings.updateLauncherSettings { it.withDrawerLook(transform(it.drawerLook)) } }
    }

    fun setSuggestions(on: Boolean) {
        viewModelScope.launch { settings.updateLauncherSettings { it.copy(showSuggestedApps = on) } }
    }
}

/** What the page's controls can do. */
internal class DrawerStyleActions(
    val edit: ((DrawerLook) -> DrawerLook) -> Unit = {},
    val setSuggestions: (Boolean) -> Unit = {},
    val back: () -> Unit = {},
)

@Composable
fun DrawerStyleScreen(onBack: () -> Unit, viewModel: DrawerStyleViewModel = hiltViewModel(), drawer: AppDrawerViewModel = hiltViewModel()) {
    val settings by viewModel.state.collectAsStateWithLifecycle()
    val drawerState by drawer.uiState.collectAsStateWithLifecycle()
    val current = settings ?: return
    DrawerStyleContent(current, drawerState, DrawerStyleActions(viewModel::edit, viewModel::setSuggestions, onBack))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DrawerStyleContent(settings: LauncherSettings, drawer: DrawerUiState, actions: DrawerStyleActions) {
    val look = settings.drawerLook
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Drawer style") },
                navigationIcon = { IconButton(onClick = actions.back) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } },
                actions = {
                    if (look != DrawerLook()) TextButton(onClick = { actions.edit { DrawerLook() } }) { Text("Reset") }
                },
            )
        },
    ) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
            val previewHeight = (maxHeight * 0.42f).coerceIn(240.dp, 400.dp)
            Column(Modifier.fillMaxSize()) {
                DrawerPreview(drawer, look, previewHeight)
                LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 24.dp)) {
                    item(key = "styles") { StylePicker(look.style) { style -> actions.edit { it.copy(style = style) } } }
                    if (look.style.hasColumns) {
                        item(key = "columns") {
                            ChoiceRow(
                                title = "Columns",
                                // The count is here, not on the chip, so 2 to 6 fit on one row.
                                subtitle = "Auto is the style's own: ${look.style.defaultColumns} columns",
                                options = listOf<Pair<Int?, String>>(null to "Auto") +
                                    (DrawerLook.MIN_COLUMNS..DrawerLook.MAX_COLUMNS).map { it to it.toString() },
                                selected = look.columns,
                                onSelect = { columns -> actions.edit { it.copy(columns = columns) } },
                            )
                        }
                    }
                    if (look.style.grid) {
                        item(key = "labels") {
                            SwitchSetting("Names under icons", "Off shows icons only; long-press an icon for its name and options", look.labels) { on ->
                                actions.edit { it.copy(labels = on) }
                            }
                        }
                    }
                    if (look.style.hasTabs) {
                        item(key = "sort") {
                            ChoiceRow(
                                title = "Order",
                                subtitle = "A to Z keeps the letter headings; the others show one list",
                                options = DrawerSort.entries.map { it to it.label },
                                selected = look.sort,
                                onSelect = { sort -> actions.edit { it.copy(sort = sort) } },
                            )
                        }
                        item(key = "tabs") {
                            SwitchSetting("Tabs", "A–Z, AI Smart and Folders at the top of the drawer", look.tabs) { on -> actions.edit { it.copy(tabs = on) } }
                        }
                        if (look.sort == DrawerSort.NAME) {
                            item(key = "index") {
                                SwitchSetting("Letter index", "The A–Z strip on the right for jumping to a letter", look.letterIndex) { on ->
                                    actions.edit { it.copy(letterIndex = on) }
                                }
                            }
                        }
                    }
                    item(key = "suggested") {
                        SwitchSetting(
                            "Suggested apps",
                            "${suggestionWord(look.suggestionCount)} predictions from your habits, the time of day and connected audio",
                            settings.showSuggestedApps,
                            actions.setSuggestions,
                        )
                    }
                    // 1.22: how many suggestions, how names look, the drawer's own background and how it opens.
                    if (settings.showSuggestedApps) {
                        item(key = "suggestion-count") {
                            ChoiceRow(
                                title = "Number of suggestions",
                                subtitle = null,
                                options = (DrawerLook.MIN_SUGGESTIONS..DrawerLook.MAX_SUGGESTIONS).map { it to it.toString() },
                                selected = look.suggestionCount,
                                onSelect = { count -> actions.edit { it.copy(suggestions = count) } },
                            )
                        }
                    }
                    if (look.style != DrawerStyle.MINIMAL_TEXT) {
                        item(key = "label-weight") {
                            ChoiceRow(
                                title = "App names",
                                subtitle = "How heavy the names are in the drawer",
                                options = DrawerLabelWeight.entries.map { it to it.label },
                                selected = look.labelWeight,
                                onSelect = { weight -> actions.edit { it.copy(labelWeight = weight) } },
                            )
                        }
                    }
                    item(key = "opacity") {
                        ChoiceRow(
                            title = "Background",
                            subtitle = "The drawer's own opacity; the home screen shows through below 100%",
                            options = listOf<Pair<Int?, String>>(null to "Theme's") + DrawerLook.OPACITY_CHOICES.map { it to "$it%" },
                            selected = look.opacity,
                            onSelect = { opacity -> actions.edit { it.copy(opacity = opacity) } },
                        )
                    }
                    item(key = "opening") {
                        ChoiceRow(
                            title = "Opening",
                            subtitle = if (BuildConfig.MOTION_ENGINE) {
                                "Slide up follows your finger; fade in stays in place; depth rises from behind while home steps back. All follow the motion level."
                            } else {
                                "Slide up follows your finger; fade in stays in place. Both follow the motion level in the theme editor."
                            },
                            // MOTION_ENGINE adds Depth.
                            options = DrawerOpening.entries.filter { BuildConfig.MOTION_ENGINE || it != DrawerOpening.DEPTH }.map { it to it.label },
                            selected = look.opening,
                            onSelect = { opening -> actions.edit { it.copy(opening = opening) } },
                        )
                    }
                }
            }
        }
    }
}

/** The user's own drawer in the chosen look, scaled down, not touchable. */
@Composable
private fun DrawerPreview(drawer: DrawerUiState, look: DrawerLook, height: Dp) {
    val shape = RoundedCornerShape(LauncherTheme.tokens.radii.l)
    val query = remember { TextFieldState() }
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .height(height)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), shape)
            .clearAndSetSemantics { contentDescription = "Preview of your app drawer as ${look.style.label}" }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val scale = PREVIEW_SCALE
        Box(
            Modifier
                .requiredSize(maxWidth / scale, maxHeight / scale)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .consumeWindowInsets(WindowInsets.systemBars.union(WindowInsets.ime)),
        ) {
            // The chosen look at once, without waiting for the drawer's settings to come back round.
            DrawerContent(
                state = drawer.copy(query = "", look = look, layout = look.layout, columns = look.gridColumns),
                queryState = query,
                minimal = false,
                callbacks = DrawerCallbacks(),
            )
        }
    }
}

private const val PREVIEW_SCALE = 0.72f

@Composable
private fun StylePicker(selected: DrawerStyle, onSelect: (DrawerStyle) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Style", style = MaterialTheme.typography.titleSmall)
        DrawerStyle.entries.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { style -> StyleCard(style, style == selected, { onSelect(style) }, Modifier.weight(1f)) }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun StyleCard(style: DrawerStyle, chosen: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(LauncherTheme.tokens.radii.m)
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier
            .clip(shape)
            .background(if (chosen) scheme.secondaryContainer else scheme.surfaceContainerLow)
            .border(if (chosen) 2.dp else 1.dp, if (chosen) scheme.primary else scheme.outlineVariant, shape)
            .semantics {
                role = Role.RadioButton
                selected = chosen
            }
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(drawerStyleIcon(style), null, Modifier.size(20.dp), tint = if (chosen) scheme.onSecondaryContainer else scheme.primary)
            Spacer(Modifier.width(8.dp))
            Text(style.label, style = MaterialTheme.typography.labelLarge, color = if (chosen) scheme.onSecondaryContainer else scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(
            style.description,
            style = MaterialTheme.typography.bodySmall,
            color = if (chosen) scheme.onSecondaryContainer else scheme.onSurfaceVariant,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun suggestionWord(count: Int): String = when (count) {
    3 -> "Three"
    4 -> "Four"
    5 -> "Five"
    6 -> "Six"
    else -> count.toString()
}
