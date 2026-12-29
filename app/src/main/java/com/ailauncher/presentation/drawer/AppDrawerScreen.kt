package com.ailauncher.presentation.drawer

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.DeveloperMode
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ailauncher.BuildConfig
import com.ailauncher.domain.model.AppInfo
import com.ailauncher.domain.model.CustomFolder
import com.ailauncher.domain.model.DrawerLabelWeight
import com.ailauncher.domain.model.DrawerLayout
import com.ailauncher.domain.model.DrawerLook
import com.ailauncher.domain.model.DrawerStyle
import com.ailauncher.domain.model.DrawerTab
import com.ailauncher.domain.model.ProfileApp
import com.ailauncher.presentation.components.AppGridTile
import com.ailauncher.presentation.components.AppListRow
import com.ailauncher.presentation.components.FolderIcon
import com.ailauncher.presentation.components.IconBounds
import com.ailauncher.presentation.components.LauncherTextField
import com.ailauncher.presentation.components.LocalFolderOrigin
import com.ailauncher.presentation.components.LocalLabelWeight
import com.ailauncher.presentation.components.categoryName
import com.ailauncher.presentation.components.trackBounds
import com.ailauncher.presentation.theme.LocalLauncherStyle
import com.ailauncher.presentation.theme.motionFadeIn
import com.ailauncher.presentation.theme.motionFadeOut
import kotlinx.coroutines.launch

/** What the drawer can ask for; wired up by the home screen, which hosts the drawer as an overlay. */
class DrawerCallbacks(
    val onLaunch: (AppInfo, Rect) -> Unit = { _, _ -> },
    val onLongPress: (AppInfo) -> Unit = {},
    val onToggleLayout: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onSelectTab: (DrawerTab) -> Unit = {},
    val onOrganize: () -> Unit = {},
    val onOpenFolder: (CustomFolder) -> Unit = {},
    val onCreateFolder: () -> Unit = {},
    val onOpenPrivateSpace: () -> Unit = {},
    val onOpenPlanner: () -> Unit = {},
    /** DEVELOPER_MODE: searching "lab", "developer" or "logs" offers Android Lab. */
    val onOpenAndroidLab: (() -> Unit)? = null,
    /** DRAWER_STYLES: the style menu in the drawer's top bar. */
    val onSetStyle: (DrawerStyle) -> Unit = {},
    /** DRAWER_STYLES: "More options" in the style menu (the drawer style page). */
    val onCustomizeDrawer: (() -> Unit)? = null,
    /** WORK_APPS: Personal or Work at the top of the drawer. */
    val onShowWork: (Boolean) -> Unit = {},
    /** WORK_APPS: opens a work app (with the tapped icon's bounds, in root coordinates). */
    val onLaunchWork: (ProfileApp, Rect) -> Unit = { _, _ -> },
    val onWorkAppInfo: (ProfileApp) -> Unit = {},
    /** WORK_APPS: the work apps on/off switch; true turns them off. */
    val onSetWorkPaused: (Boolean) -> Unit = {},
    /** WORK_APPS: Android's icon for a work app, with the work badge. */
    val workIcon: suspend (ProfileApp, Int) -> Bitmap? = { _, _ -> null },
)

/** Searching for the launcher's own planner ("todo", "planner", "tasks") offers it first. */
private val PLANNER_QUERY = Regex("""^(to-?do|todo|plan|task|agenda|sched)""", RegexOption.IGNORE_CASE)

/** DEVELOPER_MODE: "android lab", "developer", "dev mode", "logs", "inspect". */
private val LAB_QUERY = Regex("""^(android ?lab|lab\b|dev(eloper)?\b|dev ?mode|logs?\b|log center|inspect)""", RegexOption.IGNORE_CASE)

/**
 * The app drawer's visible content: drag handle, search, tabs (A–Z, AI Smart Categories, Custom
 * Folders), the predicted-apps strip and the app lists. Stateless (screenshot-testable); the home
 * screen drives its open/close drag and hosts its sheets.
 */
@Composable
internal fun DrawerContent(
    state: DrawerUiState,
    queryState: TextFieldState,
    minimal: Boolean,
    callbacks: DrawerCallbacks,
    modifier: Modifier = Modifier,
    handleModifier: Modifier = Modifier,
    listModifier: Modifier = Modifier,
    /** CUSTOM_GESTURES: a gesture set to "Search" opens the drawer and focuses its search field. */
    searchFocus: FocusRequester? = null,
) {
    // Minimal mode is text-only, which only the list layout can show.
    val layout = if (minimal) DrawerLayout.LIST else state.layout
    val effective = state.copy(layout = layout)
    // DRAWER_STYLES: the look decides the presentation (minimal mode keeps its own text list).
    val styled = BuildConfig.DRAWER_STYLES && !minimal
    val look = state.look
    val textOnly = minimal || (styled && look.style == DrawerStyle.MINIMAL_TEXT)
    val tab = if (styled && !look.showsTabs) DrawerTab.ALPHABETICAL else state.tab
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = drawerAlpha(look, styled)),
        // Explicit: Material can't infer a content colour for a translucent surface (it fell back to black).
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        // DRAWER_STYLES (1.22): the chosen weight for app names.
        CompositionLocalProvider(LocalLabelWeight provides if (styled) look.labelWeight.fontWeight() else null) {
            Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
                // Grab here (or pull down at the top of the list) to close.
                Box(handleModifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(width = 36.dp, height = 4.dp).background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f), RoundedCornerShape(50)))
                }
                DrawerTopBar(
                    queryState = queryState,
                    layout = layout,
                    onToggleLayout = callbacks.onToggleLayout.takeUnless { minimal || BuildConfig.DRAWER_STYLES },
                    onOpenPrivateSpace = callbacks.onOpenPrivateSpace,
                    onOpenSettings = callbacks.onOpenSettings,
                    searchFocus = searchFocus,
                    styleMenu = if (styled) StyleMenu(look.style, callbacks.onSetStyle, callbacks.onCustomizeDrawer) else null,
                )
                val queryText = queryState.text.toString()
                val searching = queryText.isNotBlank()
                // WORK_APPS: Personal and Work, while the phone has a work profile.
                val work = BuildConfig.WORK_APPS && state.work != null
                val showingWork = work && state.showingWork
                if (work) WorkProfileTabs(showingWork, callbacks.onShowWork)
                if (!searching && !showingWork && (!styled || look.showsTabs)) {
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                        val tabs = listOf(
                            Triple(DrawerTab.ALPHABETICAL, "A–Z", Icons.Rounded.SortByAlpha),
                            Triple(DrawerTab.CATEGORIES, "AI Smart", Icons.Rounded.AutoAwesome),
                            Triple(DrawerTab.FOLDERS, "Folders", Icons.Rounded.Folder),
                        )
                        tabs.forEachIndexed { index, (tab, label, icon) ->
                            SegmentedButton(
                                selected = state.tab == tab,
                                onClick = { callbacks.onSelectTab(tab) },
                                shape = SegmentedButtonDefaults.itemShape(index, tabs.size),
                                icon = { Icon(icon, null, Modifier.size(18.dp)) },
                            ) { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        }
                    }
                }
                Box(Modifier.weight(1f).then(listModifier)) {
                    when {
                        state.loading -> Unit
                        showingWork -> WorkAppsContent(effective, textOnly, callbacks)
                        // Results trail the field by a frame; don't flash "no match" while they catch up.
                        searching -> SearchResults(effective, queryText, current = state.query == queryText, textOnly, callbacks)
                        styled && look.style == DrawerStyle.CATEGORY_CARDS -> CategoryCardsContent(effective, callbacks)
                        styled && look.style == DrawerStyle.SMART -> SmartContent(effective, callbacks)
                        tab == DrawerTab.ALPHABETICAL -> AlphabeticalContent(effective, textOnly, callbacks, large = styled && look.style == DrawerStyle.MINIMAL_TEXT)
                        tab == DrawerTab.FOLDERS -> FoldersContent(effective, callbacks)
                        else -> CategoryContent(
                            state = effective,
                            minimal = textOnly,
                            onLaunch = callbacks.onLaunch,
                            onLongPress = callbacks.onLongPress,
                            onOrganize = callbacks.onOrganize,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerTopBar(
    queryState: TextFieldState,
    layout: DrawerLayout,
    onToggleLayout: (() -> Unit)?,
    onOpenPrivateSpace: () -> Unit,
    onOpenSettings: () -> Unit,
    searchFocus: FocusRequester? = null,
    styleMenu: StyleMenu? = null,
) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        LauncherTextField(
            state = queryState,
            placeholder = "Search apps",
            leadingContent = { Icon(Icons.Rounded.Search, null, Modifier.padding(start = 14.dp, end = 8.dp)) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            modifier = Modifier.weight(1f).then(searchFocus?.let { Modifier.focusRequester(it) } ?: Modifier),
        )
        if (onToggleLayout != null) {
            IconButton(onClick = onToggleLayout) {
                Icon(
                    if (layout == DrawerLayout.GRID) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                    contentDescription = if (layout == DrawerLayout.GRID) "Show as list" else "Show as grid",
                )
            }
        }
        styleMenu?.let { DrawerStyleButton(it) }
        IconButton(onClick = onOpenPrivateSpace) { Icon(Icons.Rounded.Lock, "Private Space") }
        IconButton(onClick = onOpenSettings) { Icon(Icons.Rounded.Settings, "Launcher settings") }
    }
}

/** DRAWER_STYLES: what the top bar's style button needs. */
internal class StyleMenu(val current: DrawerStyle, val onSet: (DrawerStyle) -> Unit, val onCustomize: (() -> Unit)?)

internal fun drawerStyleIcon(style: DrawerStyle): ImageVector = when (style) {
    DrawerStyle.CLASSIC_GRID -> Icons.Rounded.GridView
    DrawerStyle.COMPACT_GRID -> Icons.Rounded.Apps
    DrawerStyle.LIST -> Icons.AutoMirrored.Rounded.ViewList
    DrawerStyle.CATEGORY_CARDS -> Icons.Rounded.Dashboard
    DrawerStyle.SMART -> Icons.Rounded.AutoAwesome
    DrawerStyle.MINIMAL_TEXT -> Icons.Rounded.TextFields
}

@Composable
private fun DrawerStyleButton(menu: StyleMenu) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) { Icon(drawerStyleIcon(menu.current), "Drawer style: ${menu.current.label}") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DrawerStyle.entries.forEach { style ->
                DropdownMenuItem(
                    text = { Text(style.label) },
                    leadingIcon = { Icon(drawerStyleIcon(style), null) },
                    trailingIcon = if (style == menu.current) {
                        { Icon(Icons.Rounded.Check, "In use") }
                    } else {
                        null
                    },
                    onClick = {
                        open = false
                        menu.onSet(style)
                    },
                )
            }
            menu.onCustomize?.let { customize ->
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text("More options") },
                    leadingIcon = { Icon(Icons.Rounded.Tune, null) },
                    onClick = {
                        open = false
                        customize()
                    },
                )
            }
        }
    }
}

/**
 * DRAWER_STYLES (1.22): the drawer's background opacity, its own or the theme's panels'; the
 * theme's floor still applies, so names stay readable over any wallpaper.
 */
@Composable
@ReadOnlyComposable
internal fun drawerAlpha(look: DrawerLook, styled: Boolean = BuildConfig.DRAWER_STYLES): Float {
    val style = LocalLauncherStyle.current
    val own = look.opacity?.takeIf { styled }?.let { it / 100f } ?: return style.panelAlpha(0.97f)
    return own.coerceAtLeast(style.panelFloor)
}

/** DRAWER_STYLES (1.22): the font weight for the drawer's app names. */
internal fun DrawerLabelWeight.fontWeight(): FontWeight? = when (this) {
    DrawerLabelWeight.THEME -> null
    DrawerLabelWeight.REGULAR -> FontWeight.Normal
    DrawerLabelWeight.MEDIUM -> FontWeight.Medium
    DrawerLabelWeight.BOLD -> FontWeight.Bold
}

/** Predicted apps (usage habits, time of day, connected audio): five, or the drawer style's choice. */
@Composable
internal fun SuggestedRow(state: DrawerUiState, callbacks: DrawerCallbacks) {
    if (state.suggestions.isEmpty()) return
    Column(Modifier.padding(horizontal = 4.dp)) {
        Text(
            state.suggestionReason?.let { "Suggested · $it" } ?: "Suggested",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 2.dp),
        )
        Row(Modifier.fillMaxWidth()) {
            state.suggestions.forEach { app ->
                AppGridTile(
                    app = app,
                    onClick = { bounds -> callbacks.onLaunch(app, bounds) },
                    onLongClick = { callbacks.onLongPress(app) },
                    iconSize = 48.dp,
                    // DRAWER_STYLES: "Names under icons" off hides them here too (list styles keep them).
                    showLabel = !state.look.style.grid || state.look.labels,
                    badgeCount = state.badges[app.packageName] ?: 0,
                    modifier = Modifier.weight(1f),
                )
            }
            val slots = if (BuildConfig.DRAWER_STYLES) state.look.suggestionCount else 5
            repeat((slots - state.suggestions.size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun SearchResults(state: DrawerUiState, query: String, current: Boolean, minimal: Boolean, callbacks: DrawerCallbacks) {
    // The launcher's own pages that match the search, shown above the apps.
    val shortcuts = buildList {
        if (PLANNER_QUERY.containsMatchIn(query.trim())) add(DrawerShortcut("planner", Icons.Rounded.Checklist, "To-dos & planner", "Your lists and today's time blocks", callbacks.onOpenPlanner))
        val lab = callbacks.onOpenAndroidLab
        if (lab != null && LAB_QUERY.containsMatchIn(query.trim())) {
            add(DrawerShortcut("lab", Icons.Rounded.DeveloperMode, "Android Lab", "Developer Mode: System Explorer, App Inspector, Log Center", lab))
        }
    }
    // WORK_APPS: work apps that match, after the personal ones.
    val work = state.work
    val workMatches = if (BuildConfig.WORK_APPS && work != null) state.workResults else emptyList()
    if (state.searchResults.isEmpty() && workMatches.isEmpty()) {
        if (!current) return
        if (shortcuts.isNotEmpty()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { shortcuts.forEach { ShortcutCard(it) } }
            return
        }
        Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.TopCenter) {
            Text("No apps match \"$query\"", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    if (minimal) {
        LazyColumn(contentPadding = PaddingValues(8.dp), modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            items(shortcuts, key = { it.key }, contentType = { "shortcut" }) { ShortcutCard(it, Modifier.padding(bottom = 8.dp)) }
            items(state.searchResults, key = { it.componentKey }, contentType = { "app" }) { app ->
                AppListRow(app = app, onClick = { bounds -> callbacks.onLaunch(app, bounds) }, onLongClick = { callbacks.onLongPress(app) }, showIcon = false)
            }
            if (workMatches.isNotEmpty()) {
                item(key = "work-header", contentType = { "header" }) { SectionHeader("Work apps") }
                items(workMatches, key = { "work-${it.key}" }, contentType = { "work-app" }) { app -> WorkRow(app, work?.paused == true, showIcon = false, callbacks) }
            }
        }
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(state.columns),
        contentPadding = PaddingValues(12.dp),
        modifier = Modifier.fillMaxSize().navigationBarsPadding(),
    ) {
        items(shortcuts, key = { it.key }, span = { GridItemSpan(maxLineSpan) }, contentType = { "shortcut" }) { ShortcutCard(it, Modifier.padding(bottom = 8.dp)) }
        items(state.searchResults, key = { it.componentKey }, contentType = { "app" }) { app -> DrawerTile(state, app, callbacks) }
        if (workMatches.isNotEmpty()) {
            item(key = "work-header", span = { GridItemSpan(maxLineSpan) }, contentType = { "header" }) { SectionHeader("Work apps") }
            items(workMatches, key = { "work-${it.key}" }, contentType = { "work-app" }) { app -> WorkTile(state, app, work?.paused == true, callbacks) }
        }
    }
}

@Composable
private fun AlphabeticalContent(state: DrawerUiState, minimal: Boolean, callbacks: DrawerCallbacks, large: Boolean = false) {
    // DRAWER_STYLES: another order than A to Z shows one flat list, without letters.
    if (state.sorted.isNotEmpty()) {
        SortedContent(state, minimal, large, callbacks)
        return
    }
    val gridState = rememberLazyGridState()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    // Index of each section header in the lazy list (one suggestions item, then headers + apps).
    val headerIndex = remember(state.alphabetical) {
        var index = 1
        state.alphabetical.associate { section ->
            val at = index
            index += 1 + section.apps.size
            section.key to at
        }
    }
    Row(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
            if (state.layout == DrawerLayout.GRID) {
                AlphabeticalGrid(state, gridState, callbacks)
            } else {
                AlphabeticalList(state, minimal, listState, callbacks, large)
            }
        }
        if (state.look.showsLetterIndex) FastScroller(
            letters = state.alphabetical.map { it.key },
            onLetter = { letter ->
                val index = headerIndex[letter] ?: return@FastScroller
                scope.launch {
                    if (state.layout == DrawerLayout.GRID) gridState.scrollToItem(index) else listState.scrollToItem(index)
                }
            },
            modifier = Modifier.fillMaxHeight().navigationBarsPadding(),
        )
    }
}

@Composable
private fun AlphabeticalGrid(state: DrawerUiState, gridState: LazyGridState, callbacks: DrawerCallbacks) {
    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Fixed(state.columns),
        contentPadding = PaddingValues(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 96.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "suggested", span = { GridItemSpan(maxLineSpan) }) { SuggestedRow(state, callbacks) }
        state.alphabetical.forEach { section ->
            item(key = "header-${section.key}", span = { GridItemSpan(maxLineSpan) }) { SectionHeader(section.key) }
            items(section.apps, key = { it.componentKey }, contentType = { "app" }) { app -> DrawerTile(state, app, callbacks) }
        }
    }
}

/** A grid tile in the drawer's look: smaller in the compact grid, names on or off. */
@Composable
internal fun DrawerTile(state: DrawerUiState, app: AppInfo, callbacks: DrawerCallbacks, modifier: Modifier = Modifier) {
    AppGridTile(
        app = app,
        onClick = { bounds -> callbacks.onLaunch(app, bounds) },
        onLongClick = { callbacks.onLongPress(app) },
        iconSize = if (state.look.style == DrawerStyle.COMPACT_GRID) COMPACT_ICON else 52.dp,
        showLabel = state.look.labels,
        badgeCount = state.badges[app.packageName] ?: 0,
        modifier = modifier,
    )
}

internal val COMPACT_ICON = 44.dp

/** DRAWER_STYLES: every app in the chosen order (most used, recently used or newest), no letters. */
@Composable
private fun SortedContent(state: DrawerUiState, minimal: Boolean, large: Boolean, callbacks: DrawerCallbacks) {
    if (state.layout == DrawerLayout.GRID) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(state.columns),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 96.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "suggested", span = { GridItemSpan(maxLineSpan) }) { SuggestedRow(state, callbacks) }
            item(key = "order", span = { GridItemSpan(maxLineSpan) }) { SectionHeader(state.look.sort.label) }
            items(state.sorted, key = { it.componentKey }, contentType = { "app" }) { app -> DrawerTile(state, app, callbacks) }
        }
    } else {
        LazyColumn(contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 96.dp), modifier = Modifier.fillMaxSize()) {
            item(key = "suggested") { if (!minimal) SuggestedRow(state, callbacks) }
            item(key = "order") { SectionHeader(state.look.sort.label) }
            items(state.sorted, key = { it.componentKey }, contentType = { "app" }) { app ->
                AppListRow(
                    app = app,
                    onClick = { bounds -> callbacks.onLaunch(app, bounds) },
                    onLongClick = { callbacks.onLongPress(app) },
                    supportingText = app.categoryName.takeUnless { minimal },
                    showIcon = !minimal,
                    badgeCount = state.badges[app.packageName] ?: 0,
                    large = large,
                )
            }
        }
    }
}

@Composable
private fun AlphabeticalList(state: DrawerUiState, minimal: Boolean, listState: LazyListState, callbacks: DrawerCallbacks, large: Boolean = false) {
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 96.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "suggested") { if (!minimal) SuggestedRow(state, callbacks) }
        state.alphabetical.forEach { section ->
            item(key = "header-${section.key}") { SectionHeader(section.key) }
            items(section.apps, key = { it.componentKey }, contentType = { "app" }) { app ->
                AppListRow(
                    app = app,
                    onClick = { bounds -> callbacks.onLaunch(app, bounds) },
                    onLongClick = { callbacks.onLongPress(app) },
                    supportingText = app.categoryName.takeUnless { minimal },
                    showIcon = !minimal,
                    badgeCount = state.badges[app.packageName] ?: 0,
                    large = large,
                )
            }
        }
    }
}

/** Custom folders: name, description and a preview of their apps. */
@Composable
private fun FoldersContent(state: DrawerUiState, callbacks: DrawerCallbacks) {
    LazyColumn(
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "planner") { PlannerShortcut(callbacks.onOpenPlanner) }
        item(key = "new") {
            FilledTonalButton(onClick = callbacks.onCreateFolder, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Add, null)
                Spacer(Modifier.width(8.dp))
                Text("New folder")
            }
        }
        if (state.folders.isEmpty()) {
            item(key = "empty") {
                Text(
                    "Group apps your way, e.g. \"Work: apps for my job\". Then say \"open my Work folder\" to the assistant.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
        items(state.folders, key = { "folder-${it.id}" }, contentType = { "folder" }) { folder ->
            val apps = state.appsOf(folder)
            val origin = LocalFolderOrigin.current
            val bounds = remember { IconBounds() }
            Card(
                onClick = {
                    origin?.tapped(bounds.rect)
                    callbacks.onOpenFolder(folder)
                },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    FolderIcon(folder, apps, 52.dp, if (origin != null) Modifier.trackBounds(bounds) else Modifier)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(folder.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            folder.description ?: folder.rule?.summary ?: "${apps.size} app${if (apps.size == 1) "" else "s"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun SectionHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 12.dp, top = 12.dp, bottom = 4.dp),
    )
}

/** Draggable A–Z rail; jumps the list to the touched letter and shows a preview bubble. */
@Composable
private fun FastScroller(letters: List<String>, onLetter: (String) -> Unit, modifier: Modifier = Modifier) {
    if (letters.size < 2) return
    val haptics = LocalHapticFeedback.current
    var height by remember { mutableIntStateOf(1) }
    var active by remember { mutableStateOf<String?>(null) }
    val currentOnLetter by rememberUpdatedState(onLetter)

    fun select(y: Float) {
        val index = ((y / height.coerceAtLeast(1)) * letters.size).toInt().coerceIn(0, letters.lastIndex)
        val letter = letters[index]
        if (letter != active) {
            active = letter
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            currentOnLetter(letter)
        }
    }

    Box(modifier) {
        Column(
            Modifier
                .fillMaxHeight()
                .width(28.dp)
                .padding(vertical = 8.dp)
                .onSizeChanged { height = it.height }
                .pointerInput(letters) {
                    detectVerticalDragGestures(
                        onDragStart = { select(it.y) },
                        onDragEnd = { active = null },
                        onDragCancel = { active = null },
                    ) { change, _ ->
                        change.consume()
                        select(change.position.y)
                    }
                }
                .pointerInput(letters) {
                    detectTapGestures(onPress = {
                        select(it.y)
                        tryAwaitRelease()
                        active = null
                    })
                },
            verticalArrangement = Arrangement.SpaceEvenly,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            letters.forEach { letter ->
                Text(
                    letter,
                    fontSize = 11.sp,
                    fontWeight = if (letter == active) FontWeight.Bold else FontWeight.Medium,
                    color = if (letter == active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        AnimatedVisibility(visible = active != null, modifier = Modifier.align(Alignment.Center), enter = motionFadeIn() + scaleIn(), exit = motionFadeOut() + scaleOut()) {
            Box(
                Modifier
                    .padding(end = 48.dp)
                    .size(64.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(active.orEmpty(), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
    }
}

@Composable
private fun CategoryContent(
    state: DrawerUiState,
    minimal: Boolean,
    onLaunch: (AppInfo, Rect) -> Unit,
    onLongPress: (AppInfo) -> Unit,
    onOrganize: () -> Unit,
) {
    val style = LocalLauncherStyle.current
    LazyColumn(
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(if (minimal) 0.dp else 8.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "banner") { CategorizationBanner(state, onOrganize) }
        state.categories.forEach { section ->
            val title = section.title
            // Colorful and Neon colour-code categories; other themes use the regular text colour.
            val accent = style.categoryColor(section.category)
            item(key = "cat-${section.key}") {
                if (minimal) {
                    Column {
                        CategoryHeader(title, section.apps.size, accent ?: MaterialTheme.colorScheme.primary, Modifier.padding(top = 12.dp))
                        section.apps.forEach { app ->
                            AppListRow(app = app, onClick = { bounds -> onLaunch(app, bounds) }, onLongClick = { onLongPress(app) }, showIcon = false)
                        }
                    }
                    return@item
                }
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                    Column(Modifier.padding(vertical = 8.dp)) {
                        CategoryHeader(title, section.apps.size, accent)
                        if (state.layout == DrawerLayout.LIST) {
                            section.apps.forEach { app ->
                                AppListRow(app = app, onClick = { bounds -> onLaunch(app, bounds) }, onLongClick = { onLongPress(app) }, badgeCount = state.badges[app.packageName] ?: 0)
                            }
                        } else {
                            section.apps.chunked(state.columns).forEach { row ->
                                Row(Modifier.padding(horizontal = 4.dp)) {
                                    row.forEach { app ->
                                        AppGridTile(
                                            app = app,
                                            onClick = { bounds -> onLaunch(app, bounds) },
                                            onLongClick = { onLongPress(app) },
                                            badgeCount = state.badges[app.packageName] ?: 0,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    repeat(state.columns - row.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryHeader(title: String, count: Int, accent: Color?, modifier: Modifier = Modifier) {
    Row(modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (accent != null) {
            Box(Modifier.size(8.dp).background(accent, CircleShape))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = accent ?: MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Text("$count", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun CategorizationBanner(state: DrawerUiState, onOrganize: () -> Unit) {
    val progress = state.progress
    when {
        progress.running -> Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        if (progress.total > 0) "AI is organizing your apps… ${progress.categorized}/${progress.total}"
                        else "AI is organizing your apps…",
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Spacer(Modifier.size(8.dp))
                if (progress.total > 0) {
                    LinearProgressIndicator(
                        progress = { progress.categorized.toFloat() / progress.total },
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            }
        }
        state.notSortedByAi > 0 -> Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "${state.notSortedByAi} apps use quick-guess categories",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    Text(
                        if (state.modelReady) "Let the on-device AI sort them - nothing leaves your phone."
                        else "Download the on-device model for smarter sorting.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
                if (state.modelReady) {
                    Spacer(Modifier.width(12.dp))
                    Button(onClick = onOrganize) { Text("Organize") }
                }
            }
        }
        else -> Unit
    }
}

/** The launcher's own To-dos & Daily Planner screen. */
@Composable
private fun PlannerShortcut(onClick: () -> Unit, modifier: Modifier = Modifier) {
    ShortcutCard(DrawerShortcut("planner", Icons.Rounded.Checklist, "To-dos & planner", "Your lists and today's time blocks", onClick), modifier)
}

/** One of the launcher's own pages, offered by the drawer's search. */
private class DrawerShortcut(val key: String, val icon: ImageVector, val title: String, val subtitle: String, val onClick: () -> Unit)

@Composable
private fun ShortcutCard(shortcut: DrawerShortcut, modifier: Modifier = Modifier) {
    Card(
        onClick = shortcut.onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(shortcut.icon, null)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(shortcut.title, style = MaterialTheme.typography.titleMedium)
                Text(shortcut.subtitle, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
