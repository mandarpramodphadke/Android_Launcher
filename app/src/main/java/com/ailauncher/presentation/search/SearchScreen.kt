package com.ailauncher.presentation.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NotificationAdd
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ailauncher.domain.model.AppInfo
import com.ailauncher.domain.model.LauncherSettings
import com.ailauncher.domain.search.QueryKind
import com.ailauncher.domain.search.SearchFilter
import com.ailauncher.domain.search.SearchHit
import com.ailauncher.domain.search.SearchKind
import com.ailauncher.domain.util.bestEffort
import com.ailauncher.presentation.components.LauncherTextField
import com.ailauncher.presentation.components.ThemedSystemBarIcons
import com.ailauncher.presentation.components.categoryName
import com.ailauncher.presentation.system.CardSwitch
import com.ailauncher.presentation.system.DashCard
import com.ailauncher.presentation.system.Footnote

/*
 * UNIVERSAL_SEARCH (1.13, full version first): one search over apps, people, to-dos, the planner,
 * reminders, files, assistant chats, memories, settings and the notification digest, read on the
 * phone. Search history is off unless the user turns it on, and turning it off deletes it.
 */

@Composable
fun SearchScreen(
    initialQuery: String?,
    onBack: () -> Unit,
    onDestination: (SearchDestination) -> Unit,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val recent by viewModel.recent.collectAsStateWithLifecycle()
    val suggested by viewModel.suggested.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        viewModel.start(initialQuery)
        bestEffort { focus.requestFocus() }
    }
    LaunchedEffect(viewModel) { viewModel.destinations.collect(onDestination) }
    LaunchedEffect(viewModel) { viewModel.messages.collect { snackbar.showSnackbar(it) } }
    ThemedSystemBarIcons()
    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.padding(start = 4.dp, end = 12.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                LauncherTextField(
                    state = viewModel.queryState,
                    placeholder = "Search apps, people, tasks, files, chats…",
                    leadingContent = { Icon(Icons.Rounded.Search, null) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    onKeyboardAction = { state.hits.firstOrNull()?.let(viewModel::open) ?: viewModel.askAssistant() },
                    modifier = Modifier.weight(1f).focusRequester(focus),
                )
            }
            SearchContent(
                state = state,
                recent = recent,
                suggested = suggested,
                settings = settings,
                padding = padding,
                actions = SearchActions(
                    onFilter = viewModel::setFilter,
                    onOpen = viewModel::open,
                    onAsk = viewModel::askAssistant,
                    onRecent = viewModel::useRecent,
                    onForget = viewModel::forget,
                    onClearHistory = viewModel::clearHistory,
                    onLaunch = viewModel::launch,
                    onSettings = viewModel::updateSettings,
                ),
            )
        }
    }
}

internal data class SearchActions(
    val onFilter: (SearchFilter) -> Unit = {},
    val onOpen: (SearchHit) -> Unit = {},
    val onAsk: () -> Unit = {},
    val onRecent: (String) -> Unit = {},
    val onForget: (String) -> Unit = {},
    val onClearHistory: () -> Unit = {},
    val onLaunch: (AppInfo) -> Unit = {},
    val onSettings: ((LauncherSettings) -> LauncherSettings) -> Unit = {},
)

@Composable
internal fun SearchContent(
    state: SearchUi,
    recent: List<String>,
    suggested: Pair<String, List<AppInfo>>?,
    settings: LauncherSettings,
    padding: PaddingValues,
    actions: SearchActions,
) {
    var showOptions by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        if (state.searching) LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp))
        if (state.query.isNotBlank()) {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(SearchFilter.entries.filter { it == SearchFilter.ALL || it == state.filter || it in state.filtersWithHits }) { f ->
                    FilterChip(selected = state.filter == f, onClick = { actions.onFilter(f) }, label = { Text(f.label) })
                }
            }
        }
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = padding.calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.weight(1f),
        ) {
            if (state.query.isBlank()) {
                suggested?.let { (reason, apps) ->
                    item(key = "suggested") {
                        DashCard("Suggested · $reason") {
                            apps.forEach { app -> HitRow(Icons.Rounded.Apps, app.label, app.categoryName, onClick = { actions.onLaunch(app) }) }
                        }
                    }
                }
                if (recent.isNotEmpty()) {
                    item(key = "recent") {
                        DashCard("Recent searches") {
                            recent.forEach { q ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    HitRow(Icons.Rounded.History, q, null, onClick = { actions.onRecent(q) }, modifier = Modifier.weight(1f))
                                    IconButton(onClick = { actions.onForget(q) }) { Icon(Icons.Rounded.Close, "Forget \"$q\"") }
                                }
                            }
                            TextButton(onClick = actions.onClearHistory) { Text("Clear search history") }
                        }
                    }
                }
                item(key = "options") {
                    DashCard(null) {
                        Row(Modifier.clickable { showOptions = !showOptions }.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Tune, null)
                            Spacer(Modifier.width(12.dp))
                            Text("What search looks at", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        }
                        if (showOptions) {
                            CardSwitch("Assistant chats", "Your conversations with the assistant", settings.searchChats) { on -> actions.onSettings { it.copy(searchChats = on) } }
                            CardSwitch("Memories", "What you asked the assistant to remember", settings.searchMemories) { on -> actions.onSettings { it.copy(searchMemories = on) } }
                            CardSwitch(
                                "Notification digest",
                                if (settings.notificationDigestEnabled) "The last 7 days of notifications it kept" else "The digest is off",
                                settings.searchNotifications,
                            ) { on -> actions.onSettings { it.copy(searchNotifications = on) } }
                            CardSwitch("Remember searches", "Keep your recent searches on this phone; turning this off deletes them", settings.searchHistory) { on ->
                                actions.onSettings { it.copy(searchHistory = on) }
                            }
                            Footnote("Apps, contacts (with permission), to-dos, the planner, reminders, files (with file access) and settings are always searched. Everything is read on the phone.")
                        }
                    }
                }
            } else {
                if (state.kind == QueryKind.QUESTION || state.kind == QueryKind.COMMAND || (state.hits.isEmpty() && !state.searching)) {
                    item(key = "ask") {
                        HitRow(Icons.Rounded.AutoAwesome, "Ask the assistant", "\"${state.query}\"", onClick = actions.onAsk, emphasized = true)
                    }
                }
                val groups = state.hits.groupBy { it.kind }
                groups.forEach { (kind, hits) ->
                    item(key = "h-${kind.name}") {
                        Text(
                            kind.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 4.dp, top = 10.dp, bottom = 2.dp),
                        )
                    }
                    items(hits, key = { "${it.kind.name}-${it.ref}-${it.title.hashCode()}" }) { hit ->
                        HitRow(iconFor(hit.kind), hit.title, hit.subtitle, onClick = { actions.onOpen(hit) })
                    }
                }
                if (state.hits.isEmpty() && !state.searching) {
                    item(key = "none") { Footnote("Nothing found on the phone for \"${state.query}\".", Modifier.padding(8.dp)) }
                }
            }
        }
    }
}

@Composable
private fun HitRow(icon: ImageVector, title: String, subtitle: String?, onClick: () -> Unit, modifier: Modifier = Modifier, emphasized: Boolean = false) {
    Row(
        modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(22.dp), tint = if (emphasized) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = if (emphasized) FontWeight.SemiBold else FontWeight.Normal, maxLines = 2, overflow = TextOverflow.Ellipsis)
            subtitle?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

private fun iconFor(kind: SearchKind): ImageVector = when (kind) {
    SearchKind.ANSWER -> Icons.Rounded.Calculate
    SearchKind.APP -> Icons.Rounded.Apps
    SearchKind.CONTACT -> Icons.Rounded.Person
    SearchKind.TODO -> Icons.Rounded.CheckBoxOutlineBlank
    SearchKind.PLANNER -> Icons.Rounded.Event
    SearchKind.REMINDER -> Icons.Rounded.NotificationAdd
    SearchKind.FILE -> Icons.AutoMirrored.Rounded.InsertDriveFile
    SearchKind.CHAT -> Icons.AutoMirrored.Rounded.Chat
    SearchKind.MEMORY -> Icons.Rounded.Bookmark
    SearchKind.LAUNCHER_SETTING, SearchKind.PHONE_SETTING -> Icons.Rounded.Settings
    SearchKind.NOTIFICATION -> Icons.Rounded.Notifications
}
