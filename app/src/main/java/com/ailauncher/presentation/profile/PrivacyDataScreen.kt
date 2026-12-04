package com.ailauncher.presentation.profile

import android.app.ActivityManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.ailauncher.BuildConfig
import com.ailauncher.data.local.AppDatabase
import com.ailauncher.data.search.UniversalSearchRepository
import com.ailauncher.domain.automation.RoutineRepository
import com.ailauncher.domain.lab.LogRepository
import com.ailauncher.domain.repository.MemoryRepository
import com.ailauncher.domain.repository.NotificationDigestRepository
import com.ailauncher.domain.repository.SettingsRepository
import com.ailauncher.domain.system.SystemFormat
import com.ailauncher.presentation.components.ConfirmationDialog
import com.ailauncher.presentation.components.ThemedSystemBarIcons
import com.ailauncher.presentation.system.CardSwitch
import com.ailauncher.presentation.system.DashCard
import com.ailauncher.presentation.system.Footnote
import com.ailauncher.presentation.system.InfoRow
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/*
 * USER_PROFILE (1.14): Settings ▸ Privacy & data. What AI Launcher keeps on the phone, controls to
 * clear each part, the user profile, and deleting everything. Nothing here is sent anywhere.
 */

data class StoredData(
    val databaseBytes: Long = 0,
    val chats: Int = 0,
    val memories: Int = 0,
    val digest: Int = 0,
    val searches: Int = 0,
    val logs: Int = 0,
    val routineRuns: Int = 0,
    /** DAILY_ROUTINE: days in the routine history. */
    val routineDays: Int = 0,
)

@HiltViewModel
class PrivacyDataViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: AppDatabase,
    private val memories: MemoryRepository,
    private val digest: NotificationDigestRepository,
    private val search: UniversalSearchRepository,
    private val logs: LogRepository,
    private val routines: RoutineRepository,
    settingsRepository: SettingsRepository,
) : ViewModel() {
    private val _stored = MutableStateFlow(StoredData())
    val stored: StateFlow<StoredData> = _stored.asStateFlow()
    val settings = settingsRepository.launcherSettings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    private val settingsRepo = settingsRepository
    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages: Flow<String> = _messages.receiveAsFlow()

    fun refresh() {
        viewModelScope.launch {
            _stored.value = withContext(Dispatchers.IO) {
                val d = db.profileDao()
                StoredData(
                    databaseBytes = listOf("", "-wal", "-shm").sumOf { context.getDatabasePath(AppDatabase.NAME + it).length() },
                    chats = d.chatCount(),
                    memories = d.memoryCount(),
                    digest = d.digestCount(),
                    searches = d.searchCount(),
                    logs = d.logCount(),
                    routineRuns = d.routineRunCount(),
                    routineDays = if (BuildConfig.DAILY_ROUTINE) d.dayRecordCount() else 0,
                )
            }
        }
    }

    fun clear(what: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            runCatching { block() }
                .onSuccess { _messages.send("$what cleared") }
                .onFailure { _messages.send("Couldn't clear ${what.lowercase()}") }
            refresh()
        }
    }

    fun clearChats() = clear("Assistant chats") { db.profileDao().clearChats() }
    fun clearMemories() = clear("Memories") { memories.clear() }
    fun clearDigest() = clear("Notification digest") { digest.clear() }
    fun clearSearches() = clear("Search history") { search.clearHistory() }
    fun clearLogs() = clear("Technical log") { logs.clear() }
    fun clearRoutineHistory() = clear("Routine history") { routines.clearHistory() }
    fun clearDayRoutineHistory() = clear("Daily routine history") { db.dayRoutineDao().clearHistory() }

    fun setMemory(on: Boolean) {
        viewModelScope.launch { settingsRepo.updateLauncherSettings { it.copy(assistantMemory = on) } }
    }

    /** Android's own "Clear storage": every file, database and setting of AI Launcher goes, and the app closes. */
    fun deleteEverything() {
        context.getSystemService(ActivityManager::class.java)?.clearApplicationUserData()
    }
}

@Composable
fun PrivacyDataScreen(onBack: () -> Unit, onOpenProfile: () -> Unit, onOpenLogs: (() -> Unit)?, viewModel: PrivacyDataViewModel = hiltViewModel()) {
    val stored by viewModel.stored.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) { viewModel.messages.collect { snackbar.showSnackbar(it) } }
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    var confirm by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    var deleteAll by remember { mutableStateOf(false) }
    ThemedSystemBarIcons()
    Scaffold(
        topBar = { TopAppBar(navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } }, title = { Text("Privacy & data") }) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        PrivacyDataContent(
            stored = stored,
            memoryOn = settings?.assistantMemory ?: true,
            padding = padding,
            onOpenProfile = onOpenProfile,
            onOpenLogs = onOpenLogs,
            onMemory = viewModel::setMemory,
            onClear = { label, action -> confirm = label to action },
            actions = PrivacyClearActions(
                chats = viewModel::clearChats,
                memories = viewModel::clearMemories,
                digest = viewModel::clearDigest,
                searches = viewModel::clearSearches,
                logs = viewModel::clearLogs,
                routineRuns = viewModel::clearRoutineHistory,
                routineDays = viewModel::clearDayRoutineHistory,
            ),
            onDeleteAll = { deleteAll = true },
        )
    }
    confirm?.let { (label, action) ->
        ConfirmationDialog(
            title = "Clear ${label.lowercase()}?",
            text = "This deletes it from the phone and can't be undone (export your profile first if you want a copy).",
            confirmLabel = "Clear",
            destructive = true,
            onConfirm = {
                confirm = null
                action()
            },
            onDismiss = { confirm = null },
        )
    }
    if (deleteAll) {
        var typed by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { deleteAll = false },
            title = { Text("Delete all AI Launcher data?") },
            text = {
                Column {
                    Text("Every setting, chat, memory, to-do, routine, downloaded AI model and snapshot is deleted, and AI Launcher closes and starts fresh. This can't be undone. Type DELETE to confirm.")
                    OutlinedTextField(value = typed, onValueChange = { typed = it }, singleLine = true, modifier = Modifier.padding(top = 8.dp))
                }
            },
            confirmButton = {
                TextButton(enabled = typed.trim() == "DELETE", onClick = {
                    deleteAll = false
                    viewModel.deleteEverything()
                }) { Text("Delete everything") }
            },
            dismissButton = { TextButton(onClick = { deleteAll = false }) { Text("Cancel") } },
        )
    }
}

internal data class PrivacyClearActions(
    val chats: () -> Unit = {},
    val memories: () -> Unit = {},
    val digest: () -> Unit = {},
    val searches: () -> Unit = {},
    val logs: () -> Unit = {},
    val routineRuns: () -> Unit = {},
    val routineDays: () -> Unit = {},
)

@Composable
internal fun PrivacyDataContent(
    stored: StoredData,
    memoryOn: Boolean,
    padding: PaddingValues,
    onOpenProfile: () -> Unit,
    onOpenLogs: (() -> Unit)?,
    onMemory: (Boolean) -> Unit,
    onClear: (String, () -> Unit) -> Unit,
    actions: PrivacyClearActions,
    onDeleteAll: () -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 4.dp, bottom = padding.calculateBottomPadding() + 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "intro") {
            Footnote(
                "AI Launcher keeps everything on this phone, in its private storage, out of Android's cloud backup. It has no account, analytics or ads, and sends nothing unless you start it.",
                Modifier.padding(horizontal = 8.dp),
            )
        }
        item(key = "profile") {
            DashCard("Your data") {
                Text("Export your settings and data to a file, import a profile, or go back to a recovery snapshot.", style = MaterialTheme.typography.bodyMedium)
                Button(onClick = onOpenProfile, modifier = Modifier.padding(top = 8.dp)) { Text("User profile") }
            }
        }
        item(key = "stored") {
            DashCard("Stored on this phone") {
                InfoRow("Database", SystemFormat.bytes(stored.databaseBytes))
                ClearRow("Assistant chats", "${stored.chats} message(s)", stored.chats > 0) { onClear("Assistant chats", actions.chats) }
                ClearRow("Memories", "${stored.memories} memor${if (stored.memories == 1) "y" else "ies"}", stored.memories > 0) { onClear("Memories", actions.memories) }
                ClearRow("Notification digest", "${stored.digest} notification(s)", stored.digest > 0) { onClear("Notification digest", actions.digest) }
                ClearRow("Search history", "${stored.searches} search(es)", stored.searches > 0) { onClear("Search history", actions.searches) }
                ClearRow("Routine history", "${stored.routineRuns} run(s)", stored.routineRuns > 0) { onClear("Routine history", actions.routineRuns) }
                if (BuildConfig.DAILY_ROUTINE) {
                    ClearRow("Daily routine history", "${stored.routineDays} day(s)", stored.routineDays > 0) { onClear("Daily routine history", actions.routineDays) }
                }
                ClearRow("Technical log", "${stored.logs} entr${if (stored.logs == 1) "y" else "ies"}", stored.logs > 0) { onClear("Technical log", actions.logs) }
                onOpenLogs?.let { TextButton(onClick = it) { Text("Open the Log Center") } }
            }
        }
        item(key = "memory") {
            DashCard(null) {
                CardSwitch("Assistant memory", "The assistant saves what you ask it to remember, on this phone.", memoryOn, onMemory)
            }
        }
        item(key = "danger") {
            DashCard("Delete everything") {
                Text("Deletes all of AI Launcher's data on this phone, including downloaded AI models, and restarts it as new.", style = MaterialTheme.typography.bodyMedium)
                Button(
                    onClick = onDeleteAll,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError),
                    modifier = Modifier.padding(top = 8.dp),
                ) { Text("Delete all data…") }
            }
        }
    }
}

@Composable
private fun ClearRow(title: String, value: String, enabled: Boolean, onClear: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        TextButton(onClick = onClear, enabled = enabled) { Text("Clear") }
    }
}
