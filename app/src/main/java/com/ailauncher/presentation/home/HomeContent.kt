package com.ailauncher.presentation.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VideoCall
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ailauncher.BuildConfig
import com.ailauncher.data.media.NowPlaying
import com.ailauncher.data.widgets.LauncherWidgetHost
import com.ailauncher.domain.clipboard.ClipAction
import com.ailauncher.domain.clipboard.ClipInsight
import com.ailauncher.domain.home.GridSpec
import com.ailauncher.domain.model.AppInfo
import com.ailauncher.domain.model.AppTheme
import com.ailauncher.domain.model.AssistantProfile
import com.ailauncher.domain.model.BatteryGlance
import com.ailauncher.domain.model.ClockFace
import com.ailauncher.domain.model.CustomFolder
import com.ailauncher.domain.model.DockEntry
import com.ailauncher.domain.model.DockStyle
import com.ailauncher.domain.model.HomeItem
import com.ailauncher.domain.model.HomeLayout
import com.ailauncher.domain.model.HomePart
import com.ailauncher.domain.model.SmartExtraction
import com.ailauncher.domain.model.SmartPill
import com.ailauncher.domain.model.UpcomingEvent
import com.ailauncher.domain.system.SystemFormat
import com.ailauncher.domain.system.SystemGlance
import com.ailauncher.presentation.components.AppGridTile
import com.ailauncher.presentation.components.FolderTile
import com.ailauncher.presentation.components.IconBounds
import com.ailauncher.presentation.components.LauncherCommandBar
import com.ailauncher.presentation.components.brushTint
import com.ailauncher.presentation.components.sharedCommandBar
import com.ailauncher.presentation.components.trackBounds
import com.ailauncher.presentation.theme.LauncherColorSchemes
import com.ailauncher.presentation.theme.LauncherStyle
import com.ailauncher.presentation.theme.LocalLauncherStyle
import com.ailauncher.presentation.theme.WallpaperTint
import com.ailauncher.presentation.theme.motionFadeIn
import com.ailauncher.presentation.theme.motionFadeOut
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.abs

/** Everything the home content can ask for (wired to the ViewModel by [LauncherHomeScreen]). */
@Stable
class HomeCallbacks(
    val onLaunch: (AppInfo, Rect) -> Unit = { _, _ -> },
    val onAppLongPress: (AppInfo, HomeItem?) -> Unit = { _, _ -> },
    val onOpenFolder: (CustomFolder) -> Unit = {},
    val onFolderLongPress: (CustomFolder, HomeItem?) -> Unit = { _, _ -> },
    val onWidgetLongPress: (HomeItem) -> Unit = {},
    val onResizeWidget: (HomeItem, Int, Int) -> Unit = { _, _, _ -> },
    val onRemoveItem: (HomeItem) -> Unit = {},
    val onMoveItem: (HomeItem, Int) -> Unit = { _, _ -> },
    val onDoneEditing: () -> Unit = {},
    val onOpenClock: () -> Unit = {},
    val onSubmitQuery: (String) -> Unit = {},
    val onOpenChat: () -> Unit = {},
    val onVoice: (() -> Unit)? = null,
    val onOpenDrawer: () -> Unit = {},
    val onOpenPlanner: () -> Unit = {},
    val onPillAction: (SmartPill) -> Unit = {},
    val onPillDismiss: (SmartPill) -> Unit = {},
    /** SMART_ROUTINES: an app a routine suggested, and dismissing the suggestion. */
    val onContextApp: (AppInfo) -> Unit = {},
    val onContextDismiss: () -> Unit = {},
    val onClipAction: (ClipInsight, ClipAction) -> Unit = { _, _ -> },
    val onClipDismiss: () -> Unit = {},
    val onCommandBarFocus: (Boolean) -> Unit = {},
    val onGridMeasured: (GridSpec, Float, Float) -> Unit = { _, _, _ -> },
    val onPageChanged: (Int) -> Unit = {},
    /** Swipe left past the last page: open the assistant. */
    val onSwipePastLastPage: () -> Unit = {},
    /** Long-press and drag apps and folders around the pages (off: long press only opens menus). */
    val dragEnabled: Boolean = false,
    /** A dragged app or folder was let go over [DropTarget] (null: nowhere it can go). */
    val onDropItem: (HomeItem, DropTarget?) -> Unit = { _, _ -> },
    /** Dragging past the last page adds a page. */
    val onAddPage: () -> Unit = {},
    /** READABLE_TEXT: the empty-page tip's close button (null: the tip has none). */
    val onHideEmptyPageTip: (() -> Unit)? = null,
    val onConfigureWidget: (HomeItem) -> Unit = {},
    /** CLOCK_STUDIO: a long press on the clock opens the Clock Studio (null: none). */
    val onOpenClockStudio: (() -> Unit)? = null,
    /** WIDGET_STYLES: open a launcher widget's style dialog (null when this build doesn't have it). */
    val onStyleWidget: ((HomeItem) -> Unit)? = null,
    val widgets: LauncherWidgetCallbacks = LauncherWidgetCallbacks(),
)

/** Per-element progress of the unlock entrance (1 = settled). */
data class HomeEntrance(val clock: Float = 1f, val pages: Float = 1f, val dock: Float = 1f, val bar: Float = 1f)

private fun Modifier.entrance(progress: Float): Modifier = graphicsLayer {
    alpha = progress
    translationY = (1f - progress) * 48f
    val scale = 0.96f + 0.04f * progress
    scaleX = scale
    scaleY = scale
}

/**
 * The home screen's visible content, drawn over the wallpaper: a pager of home pages (page 0 has
 * the clock), the page indicator, the dock and the AI command bar. Stateless (gestures, sheets and
 * dialogs live in [LauncherHomeScreen]), so screenshot tests render it directly.
 */
@Composable
internal fun HomeContent(
    state: HomeUiState,
    tint: WallpaperTint,
    style: LauncherStyle,
    pagerState: PagerState,
    queryState: TextFieldState,
    clip: ClipInsight?,
    widgetHost: LauncherWidgetHost?,
    editingWidgetId: Long?,
    callbacks: HomeCallbacks,
    modifier: Modifier = Modifier,
    entrance: HomeEntrance = HomeEntrance(),
    /** Receives the pager's leftover sideways drag (the assistant panel follows it). */
    pagerNestedScroll: NestedScrollConnection? = null,
    /** Sideways drag on the minimal home screen (it has no pager). */
    panelDrag: Modifier = Modifier,
    /** What's playing (full version: MEDIA_CONTROLS). */
    nowPlaying: NowPlaying? = null,
    /** Instant answers for the command bar's text (full version: INSTANT_SEARCH). */
    instant: InstantResults = InstantResults(),
    extras: HomeExtrasCallbacks = HomeExtrasCallbacks(),
) {
    val drag = remember { HomeDragState() }
    Box(modifier.fillMaxSize().onGloballyPositioned { drag.root = it }) {
        if (style.homeTextShade) ReadabilityScrims(tint, style.minimal)
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = if (style.minimal) 28.dp else 12.dp),
        ) {
            if (style.minimal) {
                Box(panelDrag) { MinimalHome(state, tint, style, queryState, clip, callbacks, entrance, nowPlaying, instant, extras) }
            } else {
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .entrance(entrance.pages)
                        .onGloballyPositioned { drag.pager = it }
                        .then(pagerNestedScroll?.let { Modifier.nestedScroll(it) } ?: Modifier)
                        .swipePastLastPage(pagerState, { drag.isDragging }, callbacks.onSwipePastLastPage),
                ) {
                    // While dragging, every page stays composed so the dragged tile's gesture survives page flips.
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize(),
                        beyondViewportPageCount = if (drag.isDragging) state.pageCount else 1,
                    ) { page ->
                        HomePage(page, state, tint, style, widgetHost, editingWidgetId, callbacks, entrance, drag, nowPlaying, extras)
                    }
                }
                if (callbacks.dragEnabled) DragPageFlipper(drag, pagerState, state, callbacks.onAddPage)
                LaunchedEffect(pagerState.currentPage) { callbacks.onPageChanged(pagerState.currentPage) }
                if (HomePart.PAGE_INDICATOR in style.homeParts) {
                    PageIndicator(state.pageCount, pagerState.currentPage, tint, Modifier.align(Alignment.CenterHorizontally).padding(vertical = 6.dp))
                } else {
                    Spacer(Modifier.height(6.dp))
                }
                AnimatedVisibility(visible = !instant.isEmpty && queryState.text.isNotBlank(), enter = motionFadeIn(), exit = motionFadeOut()) {
                    InstantResultsCard(instant, extras, border = themedOutline(), modifier = Modifier.padding(bottom = 6.dp))
                }
                AnimatedVisibility(visible = state.searchResults.isNotEmpty(), enter = motionFadeIn(), exit = motionFadeOut()) {
                    SearchResultsRow(state.searchResults, callbacks)
                }
                Spacer(Modifier.height(8.dp))
                // DOCK_AND_GRID: the command bar can sit inside the dock.
                val barInDock = style.commandBarInDock && state.settings.showAiCommandBar
                DockBar(
                    state,
                    callbacks,
                    Modifier
                        .entrance(entrance.dock)
                        .onGloballyPositioned { drag.dock = it },
                    dropHere = drag.isDragging && drag.target == DropTarget.Dock,
                    dockStyle = style.dockStyle,
                    inner = if (barInDock) {
                        { CommandBarArea(queryState, clip, callbacks, Modifier.entrance(entrance.bar), state.assistantName) }
                    } else {
                        null
                    },
                )
                Spacer(Modifier.height(10.dp))
                if (state.settings.showAiCommandBar && !barInDock) {
                    CommandBarArea(queryState, clip, callbacks, Modifier.entrance(entrance.bar), state.assistantName)
                }
                if (HomePart.SWIPE_HINT in style.homeParts) SwipeUpHint(tint, onClick = callbacks.onOpenDrawer)
            }
        }
        DragGhost(drag, state, tint)
    }
}

/** Swipe left past the last page opens the assistant (horizontal swipes otherwise belong to the pager). */
private fun Modifier.swipePastLastPage(pagerState: PagerState, dragging: () -> Boolean, onSwipe: () -> Unit): Modifier = pointerInput(pagerState) {
    val threshold = 96.dp.toPx()
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val startedOnLast = pagerState.currentPage == pagerState.pageCount - 1 && abs(pagerState.currentPageOffsetFraction) < 0.01f
        var dx = 0f
        var dy = 0f
        var draggedItem = false
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            dx = change.position.x - down.position.x
            dy = change.position.y - down.position.y
            // Dragging an app towards the edge is not a swipe.
            if (dragging()) draggedItem = true
            if (!change.pressed) break
        }
        if (startedOnLast && !draggedItem && dx < -threshold && abs(dx) > abs(dy) * 1.5f) onSwipe()
    }
}

@Composable
private fun HomePage(
    page: Int,
    state: HomeUiState,
    tint: WallpaperTint,
    style: LauncherStyle,
    widgetHost: LauncherWidgetHost?,
    editingWidgetId: Long?,
    callbacks: HomeCallbacks,
    entrance: HomeEntrance,
    drag: HomeDragState,
    nowPlaying: NowPlaying?,
    extras: HomeExtrasCallbacks,
) {
    // DOCK_AND_GRID: a fixed row count, never fewer than the home items on any page use.
    val usedRows = remember(state.homeItems) { state.homeItems.maxOfOrNull { it.position.y + it.position.spanY } ?: 0 }
    MeasuredPage(state.settings.homeGridColumns, rows = style.homeRows, usedRows = usedRows) { metrics ->
        LaunchedEffect(metrics) {
            callbacks.onGridMeasured(GridSpec(metrics.columns, metrics.rows, HEADER_ROWS), metrics.cellWidth.value, metrics.cellHeight.value)
        }
        val items = state.homeItems.filter { it.position.page == page }
        Box(Modifier.fillMaxSize()) {
            if (page == 0) {
                Column(Modifier.fillMaxWidth().height(metrics.cellHeight * HEADER_ROWS).padding(horizontal = 8.dp).entrance(entrance.clock)) {
                    Spacer(Modifier.height(12.dp))
                    // TECH_UI: the layout decides which parts show under the clock.
                    val chips = HomePart.CHIPS in style.homeParts
                    val statusLine = HomePart.STATUS_LINE in style.homeParts
                    // CLOCK_STUDIO: a big clock shrinks to leave the parts under it their room.
                    val header = metrics.cellHeight * HEADER_ROWS
                    val parts = chips || statusLine || HomePart.AGENDA in style.homeParts || HomePart.SYSTEM_READOUT in style.homeParts
                    ClockWidget(
                        state.now,
                        state.use24Hour,
                        tint,
                        style,
                        onClick = callbacks.onOpenClock,
                        battery = state.battery,
                        onLongClick = callbacks.onOpenClockStudio,
                        modifier = Modifier.heightIn(max = if (parts) header * CLOCK_SHARE_WITH_PARTS else header - CLOCK_HEADER_GAPS),
                    )
                    Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (chips || statusLine) HeaderChips(state, tint, callbacks, nowPlaying, extras, chips = chips, statusLine = statusLine)
                        // DRAWER_STYLES: the Productivity and Technical layouts' parts.
                        if (HomePart.AGENDA in style.homeParts) {
                            val locale = LocalConfiguration.current.locales[0]
                            val items = agendaItems(state.widgetData.routine, state.glance.nextBlock, state.upcoming, state.glance.openTodos, state.glance.urgentTodos, state.now, state.use24Hour, locale)
                            AgendaStrip(items, tint) { target ->
                                when (target) {
                                    AgendaTarget.ROUTINE -> callbacks.widgets.onOpenRoutine()
                                    AgendaTarget.PLANNER -> callbacks.onOpenPlanner()
                                    AgendaTarget.CLOCK -> callbacks.onOpenClock()
                                    AgendaTarget.TODOS -> callbacks.widgets.onOpenTodos()
                                }
                            }
                        }
                        if (HomePart.SYSTEM_READOUT in style.homeParts) SystemReadout(state.widgetData.system, tint, callbacks.widgets.onOpenSystemInfo)
                    }
                }
            } else if (items.isEmpty() && style.emptyPageTip) {
                EmptyPageHint(tint, onClose = callbacks.onHideEmptyPageTip)
            }
            HomeGrid(
                items = items,
                metrics = metrics,
                firstRow = 0,
                apps = state.apps,
                folders = state.folders,
                appsOfFolder = state::appsOf,
                badges = state::badgeFor,
                tint = tint,
                widgetHost = widgetHost,
                editingWidgetId = editingWidgetId,
                actions = HomeGridActions(
                    onLaunch = callbacks.onLaunch,
                    onAppLongPress = { item, app -> callbacks.onAppLongPress(app, item) },
                    onOpenFolder = callbacks.onOpenFolder,
                    onFolderLongPress = { item, folder -> callbacks.onFolderLongPress(folder, item) },
                    onWidgetLongPress = callbacks.onWidgetLongPress,
                    onConfigureWidget = callbacks.onConfigureWidget,
                    onStyleWidget = callbacks.onStyleWidget,
                ),
                onResizeWidget = callbacks.onResizeWidget,
                onRemoveItem = callbacks.onRemoveItem,
                onMoveItem = callbacks.onMoveItem,
                onDoneEditing = callbacks.onDoneEditing,
                pageCount = state.pageCount,
                page = page,
                drag = if (callbacks.dragEnabled) {
                    HomeGridDrag(
                        state = drag,
                        onStart = drag::start,
                        onMove = drag::move,
                        onEnd = { drag.finish()?.let { (item, target) -> callbacks.onDropItem(item, target) } },
                        onCancel = drag::cancel,
                    )
                } else {
                    null
                },
                launcherWidget = { item, config ->
                    LauncherWidgetView(
                        config = config,
                        data = state.widgetData,
                        now = state.now,
                        use24Hour = state.use24Hour,
                        callbacks = callbacks.widgets,
                        onLongPress = { callbacks.onWidgetLongPress(item) },
                        tint = tint,
                    )
                },
            )
        }
    }
}

/** Alarm / reminder, smart pills (OTP, meeting link, tracking number) and the planner glance. */
@Composable
private fun HeaderChips(
    state: HomeUiState,
    tint: WallpaperTint,
    callbacks: HomeCallbacks,
    nowPlaying: NowPlaying?,
    extras: HomeExtrasCallbacks,
    chips: Boolean = true,
    statusLine: Boolean = false,
) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (statusLine) {
            WallpaperChip(
                icon = { Icon(Icons.Rounded.Speed, null, Modifier.size(18.dp)) },
                text = statusLineText(state.widgetData.system, state.widgetData.ai),
                tint = tint,
                onClick = callbacks.widgets.onOpenSystemInfo,
            )
        }
        if (!chips) return@Row
        nowPlaying?.let { MediaChip(it, tint, extras) }
        state.upcoming?.let { UpcomingPill(it, state.now, state.use24Hour, tint, plain = false, onClick = callbacks.onOpenClock) }
        state.pills.forEach { pill -> SmartPillChip(pill, tint, callbacks) }
        state.contextApps?.let { suggestion ->
            suggestion.apps.forEachIndexed { index, app ->
                WallpaperChip(
                    icon = { Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(18.dp)) },
                    text = if (index == 0) "${suggestion.reason} · ${app.label}" else app.label,
                    tint = tint,
                    onClick = { callbacks.onContextApp(app) },
                    onDismiss = if (index == suggestion.apps.lastIndex) callbacks.onContextDismiss else null,
                )
            }
        }
        val glance = state.glance
        if (glance.openTodos > 0 || glance.nextBlock != null) {
            val text = buildList {
                if (glance.openTodos > 0) add("${glance.openTodos} to-do${if (glance.openTodos == 1) "" else "s"}")
                glance.nextBlock?.let { add("${it.title} ${it.startTime.format(DateTimeFormatter.ofPattern(if (state.use24Hour) "HH:mm" else "h:mm a"))}") }
            }.joinToString(" · ")
            WallpaperChip(icon = { Icon(Icons.Rounded.Checklist, null, Modifier.size(18.dp)) }, text = text, tint = tint, onClick = callbacks.onOpenPlanner)
        }
    }
}

@Composable
private fun SmartPillChip(pill: SmartPill, tint: WallpaperTint, callbacks: HomeCallbacks) {
    val (icon, text) = when (val e = pill.extraction) {
        is SmartExtraction.Otp -> Icons.Rounded.ContentCopy to "Code ${e.code} · ${pill.appLabel}"
        is SmartExtraction.MeetingLink -> Icons.Rounded.VideoCall to "Join ${e.provider}"
        is SmartExtraction.TrackingNumber -> Icons.Rounded.LocalShipping to "Track ${e.carrier} parcel"
    }
    WallpaperChip(
        icon = { Icon(icon, null, Modifier.size(18.dp)) },
        text = text,
        tint = tint,
        onClick = { callbacks.onPillAction(pill) },
        onDismiss = { callbacks.onPillDismiss(pill) },
    )
}

/** A chip drawn straight on the wallpaper, with a backing of the opposite polarity. */
@Composable
private fun WallpaperChip(icon: @Composable () -> Unit, text: String, tint: WallpaperTint, onClick: () -> Unit, onDismiss: (() -> Unit)? = null) {
    Surface(onClick = onClick, shape = RoundedCornerShape(50), color = tint.chip, contentColor = tint.content) {
        Row(Modifier.padding(start = 12.dp, end = if (onDismiss != null) 2.dp else 14.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            icon()
            Spacer(Modifier.width(8.dp))
            Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (onDismiss != null) {
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) { Icon(Icons.Rounded.Close, "Dismiss", Modifier.size(16.dp)) }
            }
        }
    }
}

// ------------------------------------------------------------------------------------- minimal

@Composable
private fun MinimalHome(
    state: HomeUiState,
    tint: WallpaperTint,
    style: LauncherStyle,
    queryState: TextFieldState,
    clip: ClipInsight?,
    callbacks: HomeCallbacks,
    entrance: HomeEntrance,
    nowPlaying: NowPlaying?,
    instant: InstantResults,
    extras: HomeExtrasCallbacks,
) {
    Column(Modifier.fillMaxSize()) {
        Spacer(Modifier.height(72.dp))
        Box(Modifier.entrance(entrance.clock)) {
            ClockWidget(state.now, state.use24Hour, tint, style, onClick = callbacks.onOpenClock, battery = state.battery, onLongClick = callbacks.onOpenClockStudio)
        }
        state.upcoming?.let { event ->
            Spacer(Modifier.height(12.dp))
            UpcomingPill(event, state.now, state.use24Hour, tint, plain = true, onClick = callbacks.onOpenClock)
        }
        nowPlaying?.let {
            Spacer(Modifier.height(4.dp))
            MinimalMediaLine(it, tint, extras)
        }
        Spacer(Modifier.weight(1f))
        AnimatedVisibility(visible = !instant.isEmpty && queryState.text.isNotBlank(), enter = motionFadeIn(), exit = motionFadeOut()) {
            InstantResultsCard(instant, extras, modifier = Modifier.padding(bottom = 12.dp))
        }
        Box(Modifier.entrance(entrance.dock)) {
            MinimalAppList(
                entries = if (queryState.text.isBlank()) state.dock else state.searchResults.map { DockEntry.App(it) },
                searching = queryState.text.isNotBlank(),
                state = state,
                tint = tint,
                callbacks = callbacks,
            )
        }
        Spacer(Modifier.height(20.dp))
        if (state.settings.showAiCommandBar) CommandBarArea(queryState, clip, callbacks, Modifier.entrance(entrance.bar), state.assistantName)
        Spacer(Modifier.height(16.dp))
    }
}

/** Minimal mode's favourites (or live search results): large words straight on the wallpaper. */
@Composable
private fun MinimalAppList(entries: List<DockEntry>, searching: Boolean, state: HomeUiState, tint: WallpaperTint, callbacks: HomeCallbacks) {
    val haptics = LocalHapticFeedback.current
    val labelStyle = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Light, shadow = tint.shadow)
    Column(Modifier.fillMaxWidth()) {
        if (entries.isEmpty()) {
            Text(
                if (searching) "No matching apps · press enter to ask the assistant"
                else "Long-press an app in the drawer and add it to the dock to list it here",
                style = MaterialTheme.typography.bodyMedium.copy(shadow = tint.shadow),
                color = tint.secondary,
            )
        }
        entries.forEach { entry ->
            val label = when (entry) {
                is DockEntry.App -> entry.app.label
                is DockEntry.Folder -> entry.folder.name
            }
            val bounds = remember { IconBounds() }
            Text(
                label,
                style = labelStyle,
                color = tint.content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .trackBounds(bounds)
                    .combinedClickable(
                        role = Role.Button,
                        onClickLabel = "Open $label",
                        onLongClickLabel = "Options",
                        onClick = {
                            when (entry) {
                                is DockEntry.App -> callbacks.onLaunch(entry.app, bounds.rect)
                                is DockEntry.Folder -> callbacks.onOpenFolder(entry.folder)
                            }
                        },
                        onLongClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            when (entry) {
                                is DockEntry.App -> callbacks.onAppLongPress(entry.app, null)
                                is DockEntry.Folder -> callbacks.onFolderLongPress(entry.folder, null)
                            }
                        },
                    )
                    .padding(vertical = 8.dp),
            )
        }
    }
}

// ----------------------------------------------------------------------------- bottom area

@Composable
private fun CommandBarArea(
    queryState: TextFieldState,
    clip: ClipInsight?,
    callbacks: HomeCallbacks,
    modifier: Modifier = Modifier,
    assistantName: String = AssistantProfile.DEFAULT_NAME,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val onFocus by rememberUpdatedState(callbacks.onCommandBarFocus)
    LaunchedEffect(focused) { onFocus(focused) }
    Column(modifier) {
        AnimatedVisibility(visible = focused && clip != null, enter = motionFadeIn(), exit = motionFadeOut()) {
            clip?.let { ClipboardChips(it, callbacks) }
        }
        val style = LocalLauncherStyle.current
        LauncherCommandBar(
            state = queryState,
            placeholder = "Ask $assistantName or search apps",
            onSubmit = callbacks.onSubmitQuery,
            onOpenChat = callbacks.onOpenChat,
            onVoice = callbacks.onVoice,
            interactionSource = interactionSource,
            sparkleModifier = accentBrush()?.let { Modifier.brushTint(it) } ?: Modifier,
            unfocusedBorder = if (style.theme == AppTheme.NEON) neonBrush() else null,
            modifier = Modifier.fillMaxWidth().sharedCommandBar(),
        )
    }
}

/** Contextual actions for what's on the clipboard (read only when the bar is focused). */
@Composable
private fun ClipboardChips(clip: ClipInsight, callbacks: HomeCallbacks) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.96f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.ContentCopy, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(8.dp))
                Text(
                    clip.preview,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = callbacks.onClipDismiss, modifier = Modifier.size(28.dp)) { Icon(Icons.Rounded.Close, "Dismiss", Modifier.size(16.dp)) }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                clip.actions.forEach { action -> AssistChip(onClick = { callbacks.onClipAction(clip, action) }, label = { Text(action.label) }) }
            }
        }
    }
}

@Composable
private fun DockBar(
    state: HomeUiState,
    callbacks: HomeCallbacks,
    modifier: Modifier = Modifier,
    dropHere: Boolean = false,
    /** DOCK_AND_GRID: pill (the default), see-through glass, or no background. */
    dockStyle: DockStyle = DockStyle.PILL,
    /** DOCK_AND_GRID: shown under the dock's icons (the command bar). */
    inner: (@Composable () -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val (color, border) = when {
        dropHere -> scheme.primaryContainer.copy(alpha = 0.92f) to BorderStroke(2.dp, scheme.primary)
        dockStyle == DockStyle.GLASS -> scheme.surface.copy(alpha = 0.3f) to BorderStroke(1.dp, Color.White.copy(alpha = if (LocalLauncherStyle.current.dark) 0.16f else 0.45f))
        dockStyle == DockStyle.NONE -> Color.Transparent to null
        else -> scheme.surface.copy(alpha = LocalLauncherStyle.current.panelAlpha(0.74f)) to themedOutline()
    }
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = color,
        contentColor = scheme.onSurface,
        border = border,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column {
            DockIcons(state, callbacks)
            inner?.let { content ->
                Box(Modifier.padding(start = 8.dp, end = 8.dp, bottom = 8.dp)) { content() }
            }
        }
    }
}

@Composable
private fun DockIcons(state: HomeUiState, callbacks: HomeCallbacks) {
    if (state.dock.isEmpty()) {
        Text(
            if (callbacks.dragEnabled) "Drag an app here, or long-press one in the drawer, to pin it" else "Long-press any app in the drawer to pin it here",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(20.dp),
        )
    } else {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            state.dock.forEach { entry ->
                when (entry) {
                    is DockEntry.App -> AppGridTile(
                        app = entry.app,
                        onClick = { bounds -> callbacks.onLaunch(entry.app, bounds) },
                        onLongClick = { callbacks.onAppLongPress(entry.app, null) },
                        showLabel = false,
                        iconSize = 52.dp,
                        badgeCount = state.badgeFor(entry.app),
                        modifier = Modifier.weight(1f),
                    )
                    is DockEntry.Folder -> FolderTile(
                        folder = entry.folder,
                        apps = state.appsOf(entry.folder),
                        onClick = { callbacks.onOpenFolder(entry.folder) },
                        onLongClick = { callbacks.onFolderLongPress(entry.folder, null) },
                        showLabel = false,
                        iconSize = 52.dp,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchResultsRow(apps: List<AppInfo>, callbacks: HomeCallbacks) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = LocalLauncherStyle.current.panelAlpha(0.92f)),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = themedOutline(),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(horizontal = 4.dp, vertical = 4.dp)) {
            apps.forEach { app ->
                AppGridTile(
                    app = app,
                    onClick = { bounds -> callbacks.onLaunch(app, bounds) },
                    onLongClick = { callbacks.onAppLongPress(app, null) },
                    iconSize = 44.dp,
                    modifier = Modifier.weight(1f),
                )
            }
            repeat(5 - apps.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun SwipeUpHint(tint: WallpaperTint, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(top = 2.dp), contentAlignment = Alignment.Center) {
        IconButton(onClick = onClick) {
            Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "All apps", tint = tint.secondary)
        }
    }
}

// ------------------------------------------------------------------------------ wallpaper text

/**
 * Gradients at the top and bottom of the home screen in the text's opposite polarity (dark behind
 * light text, light behind dark text), so the clock and labels stay readable when the part of the
 * wallpaper behind them differs from the image as a whole.
 */
@Composable
private fun ReadabilityScrims(tint: WallpaperTint, minimal: Boolean) {
    // Same polarity as the text's backing, so on a typical wallpaper (which already suits the
    // text) the shade is barely visible; it only does real work over a mismatched region.
    val edge = tint.scrim.copy(alpha = 0.50f)
    val mid = tint.scrim.copy(alpha = 0.24f)
    Column(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxWidth()
                .weight(0.38f)
                .background(Brush.verticalGradient(0f to edge, 0.55f to mid, 1f to Color.Transparent)),
        )
        Spacer(Modifier.weight(if (minimal) 0.10f else 0.27f))
        Box(
            Modifier
                .fillMaxWidth()
                .weight(if (minimal) 0.52f else 0.35f)
                .background(Brush.verticalGradient(0f to Color.Transparent, 0.45f to mid, 1f to edge)),
        )
    }
}

@Composable
internal fun ClockWidget(
    now: ZonedDateTime,
    use24Hour: Boolean,
    tint: WallpaperTint,
    style: LauncherStyle,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    battery: BatteryGlance? = null,
    /** CLOCK_STUDIO: a long press opens the Clock Studio (null: no long press). */
    onLongClick: (() -> Unit)? = null,
) {
    if (BuildConfig.CLOCK_STUDIO) {
        StudioClock(now, use24Hour, tint, style, battery, onClick, modifier, onLongClick)
        return
    }
    if (style.clockFace != ClockFace.CLASSIC) {
        StyledClock(now, use24Hour, tint, style, battery?.takeIf { style.clockBattery }, onClick)
        return
    }
    val locale = LocalConfiguration.current.locales[0]
    val time = now.format(DateTimeFormatter.ofPattern(if (use24Hour) "HH:mm" else "h:mm", locale))
    val meridiem = if (use24Hour) null else now.format(DateTimeFormatter.ofPattern("a", locale))
    val date = dateLine(now, locale, battery?.takeIf { style.clockBattery })
    Column(Modifier.clickable(onClick = onClick, onClickLabel = "Open clock")) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(time, style = clockTextStyle(tint, style).withClockFont(style.clockFont))
            meridiem?.let {
                Spacer(Modifier.width(6.dp))
                Text(
                    it,
                    style = TextStyle(fontSize = 20.sp, color = tint.secondary, shadow = tint.shadow),
                    modifier = Modifier.padding(bottom = if (style.minimal) 11.dp else 14.dp),
                )
            }
        }
        Text(date, style = MaterialTheme.typography.titleMedium.copy(shadow = tint.shadow, fontWeight = FontWeight.Medium), color = tint.secondary)
    }
}

private val NeonCyan = Color(0xFF00E5FF)

/** CLOCK_STUDIO: the share of the header a clock may take when parts sit under it, and the gaps around it. */
private const val CLOCK_SHARE_WITH_PARTS = 0.66f
private val CLOCK_HEADER_GAPS = 24.dp

/** The big clock, styled per theme: gradient (Colorful), glow (Neon, before READABLE_TEXT), hairline (Monochrome, minimal). */
internal fun clockTextStyle(tint: WallpaperTint, style: LauncherStyle): TextStyle {
    val base = TextStyle(
        // TECH_UI: the Focus layout's larger clock.
        fontSize = when {
            style.minimal -> 60.sp
            style.homeLayout == HomeLayout.FOCUS -> 92.sp
            // DRAWER_STYLES: room for Today or the system readout under the clock.
            style.homeLayout == HomeLayout.PRODUCTIVITY || style.homeLayout == HomeLayout.TECHNICAL -> 64.sp
            else -> 72.sp
        },
        fontWeight = if (style.minimal || style.theme == AppTheme.MONOCHROME) FontWeight.Thin else FontWeight.Light,
        letterSpacing = (-2).sp,
        color = tint.content,
        shadow = tint.shadow,
    )
    return when (style.theme) {
        AppTheme.COLORFUL -> {
            // Accents of the variant that suits the wallpaper: deep tones on light, pastels on dark.
            val accents = LauncherColorSchemes.colorful(dark = !tint.darkText)
            base.copy(brush = Brush.linearGradient(listOf(accents.primary, accents.secondary, accents.tertiary)))
        }
        // READABLE_TEXT (1.23): no cyan glow; it blurred the digits on busy and light wallpapers.
        AppTheme.NEON -> if (BuildConfig.READABLE_TEXT) {
            base
        } else if (tint.darkText) {
            base.copy(shadow = Shadow(NeonCyan, blurRadius = 22f))
        } else {
            base.copy(color = Color(0xFFE6FDFF), shadow = Shadow(NeonCyan, blurRadius = 26f))
        }
        else -> base
    }
}

@Composable
internal fun UpcomingPill(event: UpcomingEvent, now: ZonedDateTime, use24Hour: Boolean, tint: WallpaperTint, plain: Boolean, onClick: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val at = Instant.ofEpochMilli(event.triggerAtMillis).atZone(now.zone)
    val time = at.format(DateTimeFormatter.ofPattern(if (use24Hour) "HH:mm" else "h:mm a", locale))
    val day = when (at.toLocalDate()) {
        now.toLocalDate() -> ""
        now.toLocalDate().plusDays(1) -> "Tomorrow "
        else -> at.format(DateTimeFormatter.ofPattern("EEE ", locale))
    }
    val label: @Composable () -> Unit = {
        Row(
            Modifier.padding(horizontal = if (plain) 0.dp else 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                if (event.kind == UpcomingEvent.Kind.ALARM) Icons.Rounded.Alarm else Icons.Rounded.NotificationsActive,
                contentDescription = null,
                tint = if (plain) tint.secondary else tint.content,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "$day$time · ${event.title}",
                style = MaterialTheme.typography.labelLarge.copy(shadow = if (plain) tint.shadow else null),
                color = if (plain) tint.secondary else tint.content,
                maxLines = 1,
            )
        }
    }
    if (plain) {
        Box(Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick)) { label() }
    } else {
        // The chip's backing has the opposite polarity of its text, so it reads on any wallpaper.
        Surface(onClick = onClick, shape = RoundedCornerShape(50), color = tint.chip, contentColor = tint.content) { label() }
    }
}

/** Glowing outline that the Neon theme gives its floating surfaces. */
@Composable
private fun themedOutline(): BorderStroke? {
    if (LocalLauncherStyle.current.theme != AppTheme.NEON) return null
    return BorderStroke(1.dp, neonBrush())
}

@Composable
private fun neonBrush(): Brush {
    val scheme = MaterialTheme.colorScheme
    return Brush.horizontalGradient(listOf(scheme.primary.copy(alpha = 0.85f), scheme.secondary.copy(alpha = 0.85f)))
}

/** Multi-hue brush for accent icons in the Colorful and Neon themes. */
@Composable
private fun accentBrush(): Brush? {
    val theme = LocalLauncherStyle.current.theme
    if (theme != AppTheme.COLORFUL && theme != AppTheme.NEON) return null
    val scheme = MaterialTheme.colorScheme
    return Brush.linearGradient(listOf(scheme.primary, scheme.secondary, scheme.tertiary))
}

/** TECH_UI: "Battery 82% · RAM 61% · 24 GB free · AI loaded", from what the phone gives. */
internal fun statusLineText(system: SystemGlance?, ai: AiGlance?): String {
    val parts = buildList {
        system?.batteryPercent?.let { add("Battery $it%${if (system.charging) "+" else ""}") }
        system?.let { add("RAM ${it.ramUsedPercent}%") }
        system?.storageFreeBytes?.let { add("${SystemFormat.bytes(it)} free") }
        ai?.let { add("AI ${it.status.lowercase()}") }
    }
    return parts.joinToString(" · ").ifEmpty { "Reading the phone…" }
}
