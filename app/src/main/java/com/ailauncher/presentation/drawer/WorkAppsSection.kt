package com.ailauncher.presentation.drawer

import android.graphics.Bitmap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LeadingIconTab
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ailauncher.domain.model.DrawerLayout
import com.ailauncher.domain.model.DrawerStyle
import com.ailauncher.domain.model.ProfileApp
import com.ailauncher.domain.model.WorkAppRules
import com.ailauncher.domain.model.WorkApps
import com.ailauncher.presentation.components.IconBounds
import com.ailauncher.presentation.components.TileLabel
import com.ailauncher.presentation.components.trackBounds
import com.ailauncher.presentation.theme.LocalLauncherStyle

/**
 * WORK_APPS (1.33): Personal and Work at the top of the drawer, shown only while the phone has a
 * work profile (one that Company Portal or another employer app set up).
 */
@Composable
internal fun WorkProfileTabs(showingWork: Boolean, onShowWork: (Boolean) -> Unit) {
    PrimaryTabRow(
        selectedTabIndex = if (showingWork) 1 else 0,
        containerColor = Color.Transparent,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        LeadingIconTab(
            selected = !showingWork,
            onClick = { onShowWork(false) },
            selectedContentColor = MaterialTheme.colorScheme.primary,
            unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            text = { Text("Personal") },
            icon = { Icon(Icons.Rounded.Person, null, Modifier.size(18.dp)) },
        )
        LeadingIconTab(
            selected = showingWork,
            onClick = { onShowWork(true) },
            selectedContentColor = MaterialTheme.colorScheme.primary,
            unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            text = { Text("Work") },
            icon = { Icon(Icons.Rounded.Work, null, Modifier.size(18.dp)) },
        )
    }
}

/** The Work side: the on/off switch, a note when work apps are off, and the work apps (or the matches of the search). */
@Composable
internal fun WorkAppsContent(state: DrawerUiState, textOnly: Boolean, callbacks: DrawerCallbacks) {
    val work = state.work ?: return
    val searching = state.query.isNotBlank()
    val apps = if (searching) state.workResults else work.apps
    val grid = state.layout == DrawerLayout.GRID && !textOnly
    LazyVerticalGrid(
        columns = GridCells.Fixed(if (grid) state.columns else 1),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 96.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        if (!searching) item(key = "work-header", span = { GridItemSpan(maxLineSpan) }) { WorkHeader(work, callbacks.onSetWorkPaused) }
        if (work.paused) item(key = "work-paused", span = { GridItemSpan(maxLineSpan) }) { WorkPausedNote { callbacks.onSetWorkPaused(false) } }
        val note = when {
            work.apps.isEmpty() -> "No work apps yet. They appear here as Company Portal (or your company's app) installs them."
            apps.isEmpty() -> "No work apps match \"${state.query}\""
            else -> null
        }
        if (note != null) {
            item(key = "work-note", span = { GridItemSpan(maxLineSpan) }) {
                Text(note, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 12.dp, vertical = 24.dp))
            }
        }
        items(apps, key = { it.key }, contentType = { "work-app" }) { app ->
            if (grid) WorkTile(state, app, work.paused, callbacks) else WorkRow(app, work.paused, showIcon = !textOnly, callbacks)
        }
    }
}

@Composable
private fun WorkHeader(work: WorkApps, onSetPaused: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Work apps", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
            Text(WorkAppRules.summary(work), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = !work.paused,
            onCheckedChange = { on -> onSetPaused(!on) },
            modifier = Modifier.semantics { contentDescription = "Work apps on" },
        )
    }
}

@Composable
private fun WorkPausedNote(onTurnOn: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Work apps are off. They can't run or send notifications until you turn them on.", style = MaterialTheme.typography.bodyMedium)
            Button(onClick = onTurnOn) { Text("Turn on work apps") }
        }
    }
}

/** A work app as a drawer tile: Android's icon with the briefcase badge, dimmed while work apps are off. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun WorkTile(state: DrawerUiState, app: ProfileApp, paused: Boolean, callbacks: DrawerCallbacks, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    val bounds = remember { IconBounds() }
    var menu by remember { mutableStateOf(false) }
    val size = (if (state.look.style == DrawerStyle.COMPACT_GRID) COMPACT_ICON else 52.dp) * LocalLauncherStyle.current.iconScale
    Box(modifier) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .combinedClickable(
                    role = Role.Button,
                    onClickLabel = "Open ${app.label}",
                    onLongClickLabel = "App options",
                    onClick = { callbacks.onLaunchWork(app, bounds.rect) },
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        menu = true
                    },
                )
                .semantics { contentDescription = "${app.label}, work app${if (paused) ", off" else ""}" }
                .padding(vertical = 6.dp, horizontal = 2.dp)
                .alpha(if (paused) PAUSED_ALPHA else 1f),
        ) {
            WorkIcon(app, size, callbacks, Modifier.trackBounds(bounds))
            if (state.look.labels) {
                Spacer(Modifier.height(4.dp))
                TileLabel(app.label, MaterialTheme.colorScheme.onSurface, null)
            }
        }
        WorkAppMenu(menu, app, callbacks) { menu = false }
    }
}

/** A work app as a row (list styles; text only in minimal mode). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun WorkRow(app: ProfileApp, paused: Boolean, showIcon: Boolean, callbacks: DrawerCallbacks) {
    val haptics = LocalHapticFeedback.current
    val bounds = remember { IconBounds() }
    var menu by remember { mutableStateOf(false) }
    Box {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .combinedClickable(
                    role = Role.Button,
                    onClickLabel = "Open ${app.label}",
                    onLongClickLabel = "App options",
                    onClick = { callbacks.onLaunchWork(app, bounds.rect) },
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        menu = true
                    },
                )
                .semantics { contentDescription = "${app.label}, work app${if (paused) ", off" else ""}" }
                .trackBounds(bounds)
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .alpha(if (paused) PAUSED_ALPHA else 1f),
        ) {
            if (showIcon) {
                WorkIcon(app, 40.dp, callbacks)
                Spacer(Modifier.width(16.dp))
            }
            Text(app.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            if (!showIcon) Icon(Icons.Rounded.Work, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        WorkAppMenu(menu, app, callbacks) { menu = false }
    }
}

@Composable
private fun WorkIcon(app: ProfileApp, size: Dp, callbacks: DrawerCallbacks, modifier: Modifier = Modifier) {
    val px = with(LocalDensity.current) { size.roundToPx() }
    val icon by produceState<Bitmap?>(null, app.key, px) { value = callbacks.workIcon(app, px) }
    val bitmap = icon
    if (bitmap != null) {
        Image(bitmap.asImageBitmap(), null, modifier.size(size))
    } else {
        // Until Android's icon loads (or if it can't be read): the first letter.
        Surface(shape = RoundedCornerShape(size * 0.3f), color = MaterialTheme.colorScheme.secondaryContainer, modifier = modifier.size(size)) {
            Box(contentAlignment = Alignment.Center) { Text(app.label.take(1).uppercase(), style = MaterialTheme.typography.titleMedium) }
        }
    }
}

@Composable
private fun WorkAppMenu(expanded: Boolean, app: ProfileApp, callbacks: DrawerCallbacks, onDismiss: () -> Unit) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(text = { Text("App info") }, onClick = {
            onDismiss()
            callbacks.onWorkAppInfo(app)
        })
    }
}

private const val PAUSED_ALPHA = 0.45f
