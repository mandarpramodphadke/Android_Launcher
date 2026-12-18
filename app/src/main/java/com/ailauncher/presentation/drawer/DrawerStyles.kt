package com.ailauncher.presentation.drawer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ailauncher.domain.home.DrawerArrangement
import com.ailauncher.domain.model.AppInfo
import com.ailauncher.domain.model.CustomFolder
import com.ailauncher.presentation.components.AppGridTile
import com.ailauncher.presentation.components.CardEmphasis
import com.ailauncher.presentation.components.LauncherCard
import com.ailauncher.presentation.theme.LauncherTheme
import com.ailauncher.presentation.theme.LocalLauncherStyle

/*
 * DRAWER_STYLES (1.19): the two drawer styles that arrange everything themselves, without tabs.
 * Category cards: a card per suggestion set, folder and category, four apps each until opened.
 * Smart: suggested now, recently used and new apps, folders, then every app A to Z.
 */

private const val CARD_PREVIEW = 4
private const val OPEN_COLUMNS = 4

/** One card of the Category cards style. */
private data class AppCard(val key: String, val title: String, val apps: List<AppInfo>, val accent: Color?, val folder: CustomFolder?)

@Composable
internal fun CategoryCardsContent(state: DrawerUiState, callbacks: DrawerCallbacks) {
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    val style = LocalLauncherStyle.current
    val cards = buildList {
        if (state.suggestions.isNotEmpty()) {
            add(AppCard("suggested", state.suggestionReason?.let { "Suggested · $it" } ?: "Suggested", state.suggestions, null, null))
        }
        state.folders.forEach { folder -> add(AppCard("folder-${folder.id}", folder.name, state.appsOf(folder), null, folder)) }
        state.categories.forEach { section ->
            add(AppCard("cat-${section.category?.name ?: "none"}", section.category?.displayName ?: "Not sorted yet", section.apps, style.categoryColor(section.category), null))
        }
    }.filter { it.apps.isNotEmpty() }
    val gap = LauncherTheme.tokens.spacing.m
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        contentPadding = PaddingValues(start = gap, end = gap, top = 8.dp, bottom = 96.dp),
        horizontalArrangement = Arrangement.spacedBy(gap),
        verticalArrangement = Arrangement.spacedBy(gap),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "banner", span = { GridItemSpan(maxLineSpan) }) { CategorizationBanner(state, callbacks.onOrganize) }
        cards.forEach { card ->
            val expanded = open == card.key
            item(key = card.key, span = { GridItemSpan(if (expanded) maxLineSpan else 1) }) {
                AppCardView(card, expanded, state, callbacks, onToggle = { open = if (expanded) null else card.key })
            }
        }
        item(key = "new-folder", span = { GridItemSpan(maxLineSpan) }) {
            TextButton(onClick = callbacks.onCreateFolder) {
                Icon(Icons.Rounded.Add, null)
                Spacer(Modifier.width(8.dp))
                Text("New folder")
            }
        }
    }
}

@Composable
private fun AppCardView(card: AppCard, expanded: Boolean, state: DrawerUiState, callbacks: DrawerCallbacks, onToggle: () -> Unit) {
    LauncherCard(emphasis = CardEmphasis.QUIET, contentPadding = PaddingValues(vertical = 8.dp, horizontal = 4.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(LauncherTheme.tokens.radii.s))
                .clickable(role = Role.Button, onClickLabel = if (expanded) "Show fewer" else "Show all") { onToggle() }
                .semantics { stateDescription = if (expanded) "Open" else "Closed" }
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (card.folder != null) {
                Icon(Icons.Rounded.Folder, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(6.dp))
            } else if (card.accent != null) {
                Box(Modifier.size(8.dp).background(card.accent, CircleShape))
                Spacer(Modifier.width(6.dp))
            }
            Text(
                card.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = card.accent ?: MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text("${card.apps.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (expanded) {
            card.apps.chunked(OPEN_COLUMNS).forEach { row ->
                Row {
                    row.forEach { app -> DrawerTile(state, app, callbacks, Modifier.weight(1f)) }
                    repeat(OPEN_COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        } else {
            val (shown, more) = DrawerArrangement.preview(card.apps, CARD_PREVIEW)
            val cells: List<AppInfo?> = shown + if (more > 0) listOf(null) else emptyList()
            cells.chunked(2).forEach { row ->
                Row {
                    row.forEach { app ->
                        if (app != null) {
                            AppGridTile(
                                app = app,
                                onClick = { bounds -> callbacks.onLaunch(app, bounds) },
                                onLongClick = { callbacks.onLongPress(app) },
                                iconSize = 48.dp,
                                showLabel = false,
                                badgeCount = state.badges[app.packageName] ?: 0,
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            MoreTile(more, card.title, onToggle, Modifier.weight(1f))
                        }
                    }
                    repeat(2 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** "+N": opens the card to show all of its apps. */
@Composable
private fun MoreTile(more: Int, title: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(LauncherTheme.tokens.radii.m))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = "Show all apps in $title, $more more" },
            contentAlignment = Alignment.Center,
        ) {
            Text("+$more", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
internal fun SmartContent(state: DrawerUiState, callbacks: DrawerCallbacks) {
    val gap = LauncherTheme.tokens.spacing.m
    LazyVerticalGrid(
        columns = GridCells.Fixed(state.columns),
        contentPadding = PaddingValues(start = gap, end = gap, top = 4.dp, bottom = 96.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "suggested", span = { GridItemSpan(maxLineSpan) }) { SuggestedRow(state, callbacks) }
        if (state.recent.isNotEmpty()) {
            item(key = "h-recent", span = { GridItemSpan(maxLineSpan) }) { SectionHeader("Recently used") }
            items(state.recent, key = { "recent-${it.componentKey}" }, contentType = { "app" }) { app -> DrawerTile(state, app, callbacks) }
        }
        if (state.newApps.isNotEmpty()) {
            item(key = "h-new", span = { GridItemSpan(maxLineSpan) }) { SectionHeader("New this week") }
            items(state.newApps, key = { "new-${it.componentKey}" }, contentType = { "app" }) { app -> DrawerTile(state, app, callbacks) }
        }
        item(key = "folders", span = { GridItemSpan(maxLineSpan) }) { FolderChips(state, callbacks) }
        item(key = "h-all", span = { GridItemSpan(maxLineSpan) }) { SectionHeader("All apps") }
        items(state.allByName, key = { "all-${it.componentKey}" }, contentType = { "app" }) { app -> DrawerTile(state, app, callbacks) }
    }
}

/** Smart style: folders as chips, and a chip for a new one. */
@Composable
private fun FolderChips(state: DrawerUiState, callbacks: DrawerCallbacks) {
    Column {
        SectionHeader("Folders")
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            state.folders.forEach { folder ->
                AssistChip(
                    onClick = { callbacks.onOpenFolder(folder) },
                    label = { Text(folder.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = { Icon(Icons.Rounded.Folder, null, Modifier.size(18.dp)) },
                )
            }
            AssistChip(
                onClick = callbacks.onCreateFolder,
                label = { Text("New folder") },
                leadingIcon = { Icon(Icons.Rounded.Add, null, Modifier.size(18.dp)) },
            )
        }
    }
}
