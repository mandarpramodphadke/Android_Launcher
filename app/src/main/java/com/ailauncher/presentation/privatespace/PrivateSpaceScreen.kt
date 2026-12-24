package com.ailauncher.presentation.privatespace

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.net.Uri
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ailauncher.domain.model.AppInfo
import com.ailauncher.domain.model.CloneCommand
import com.ailauncher.domain.model.OtherProfile
import com.ailauncher.domain.model.ProfileApp
import com.ailauncher.domain.util.bestEffort
import com.ailauncher.domain.vault.PrivateFile
import com.ailauncher.domain.vault.PrivateFilesState
import com.ailauncher.presentation.components.AppGridTile
import com.ailauncher.presentation.components.LaunchRequest
import com.ailauncher.presentation.components.findActivity
import com.ailauncher.presentation.components.rememberLaunchRequestFactory
import com.ailauncher.presentation.drawer.PrivateSpaceAuth
import com.ailauncher.presentation.drawer.authenticatePrivateSpace

/** Everything the Private Space content can ask for. */
class PrivateSpaceActions(
    val onLaunchHidden: (AppInfo, Rect) -> Unit = { _, _ -> },
    val onUnhide: (AppInfo) -> Unit = {},
    val onCreateSpace: () -> Unit = {},
    val onAddClone: () -> Unit = {},
    val onOpenClone: (ProfileApp, Rect) -> Unit = { _, _ -> },
    val onRemoveClone: (ProfileApp) -> Unit = {},
    val onCloneInfo: (ProfileApp) -> Unit = {},
    val onPause: (OtherProfile, Boolean) -> Unit = { _, _ -> },
    val onSetLock: () -> Unit = {},
    val onDeleteSpace: () -> Unit = {},
    val cloneIcon: suspend (ProfileApp) -> Bitmap? = { null },
    val onAddFiles: () -> Unit = {},
    /** Opens [file] in the viewer, which swipes through the files shown with it. */
    val onOpenFile: (file: PrivateFile, shown: List<PrivateFile>) -> Unit = { _, _ -> },
    val onDeleteFiles: (Set<String>) -> Unit = {},
    val onExportFiles: (List<PrivateFile>, Boolean) -> Unit = { _, _ -> },
    val thumbnail: suspend (PrivateFile) -> Bitmap? = { null },
)

/**
 * Private Space (1.32): opens locked and asks for the phone's fingerprint, face or PIN. While it
 * is open, screenshots and the recents preview are blocked; it closes and locks on Home, when
 * the screen turns off, and with the lock button.
 */
@Composable
fun PrivateSpaceScreen(onBack: () -> Unit, viewModel: PrivateSpaceViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val unlocked by viewModel.unlocked.collectAsStateWithLifecycle()
    val unprotected by viewModel.unprotected.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var authError by remember { mutableStateOf<String?>(null) }

    val close = {
        viewModel.lock()
        onBack()
    }
    fun unlock() {
        authError = null
        authenticatePrivateSpace(context.findActivity() ?: context, onCancel = { if (!viewModel.unlocked.value) onBack() }) { result ->
            when (result) {
                PrivateSpaceAuth.Granted -> viewModel.onUnlocked(unprotected = false)
                PrivateSpaceAuth.NoScreenLock -> viewModel.onUnlocked(unprotected = true)
                is PrivateSpaceAuth.Failed -> authError = result.message
            }
        }
    }
    LaunchedEffect(Unit) { if (!viewModel.unlocked.value) unlock() }

    SecureWindow()
    ScreenOffEffect { if (viewModel.unlocked.value) close() }
    BackHandler(onBack = close)

    LaunchedEffect(viewModel) { viewModel.messages.collect { snackbar.showSnackbar(it) } }
    LaunchedEffect(viewModel) { viewModel.fileMessages.collect { snackbar.showSnackbar(it) } }

    if (!unlocked) {
        LockedGate(error = authError, onUnlock = ::unlock, onBack = onBack)
        return
    }

    // --- activity results ---------------------------------------------------------------
    val setupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        viewModel.onSetupResult(it.resultCode == Activity.RESULT_OK)
    }
    val commandLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        viewModel.onCommandResult(it.resultCode, it.data)
    }
    fun send(command: CloneCommand, app: AppInfo? = null, profileApp: ProfileApp? = null) {
        val intent = viewModel.commandIntent(command, app, profileApp)
        try {
            commandLauncher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            viewModel.onCommandUnavailable()
        }
    }
    var pickedUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    val pickFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) pickedUris = uris
    }
    var exporting by remember { mutableStateOf<Pair<List<PrivateFile>, Boolean>?>(null) }
    val saveOne = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        val (files, remove) = exporting ?: return@rememberLauncherForActivityResult
        exporting = null
        if (uri != null) viewModel.exportOne(files.first(), uri, remove)
    }
    val saveMany = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        val (files, remove) = exporting ?: return@rememberLauncherForActivityResult
        exporting = null
        if (uri != null) viewModel.exportMany(files, uri, remove)
    }

    var showSetup by remember { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }
    var confirmDeleteSpace by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf<ProfileApp?>(null) }
    var viewing by remember { mutableStateOf<Pair<List<String>, Int>?>(null) }
    val launchFactory = rememberLaunchRequestFactory()

    val actions = PrivateSpaceActions(
        // Start the app first: closing clears this screen's view model and its work.
        onLaunchHidden = { app, bounds ->
            val request: LaunchRequest = launchFactory(app, bounds)
            viewModel.launch(request)
            close()
        },
        onUnhide = viewModel::unhide,
        onCreateSpace = { showSetup = true },
        onAddClone = { showPicker = true },
        onOpenClone = { app, _ ->
            viewModel.launchClone(app, null, null)
            close()
        },
        onRemoveClone = { removing = it },
        onCloneInfo = viewModel::cloneInfo,
        onPause = { profile, paused -> viewModel.setPaused(profile.serial, paused) },
        onSetLock = { send(CloneCommand.SET_LOCK) },
        onDeleteSpace = { confirmDeleteSpace = true },
        cloneIcon = { viewModel.cloneIcon(it, CLONE_ICON_PX) },
        onAddFiles = { bestEffort { pickFiles.launch(arrayOf("*/*")) } },
        onOpenFile = { file, shown -> viewing = shown.map { it.id } to shown.indexOfFirst { it.id == file.id }.coerceAtLeast(0) },
        onDeleteFiles = viewModel::delete,
        onExportFiles = { files, remove ->
            exporting = files to remove
            bestEffort { if (files.size == 1) saveOne.launch(files.first().name) else saveMany.launch(null) }
        },
        thumbnail = viewModel::thumbnail,
    )

    Box(Modifier.fillMaxSize()) {
        PrivateSpaceContent(
            state = state,
            unprotected = unprotected,
            actions = actions,
            onBack = close,
            onLock = close,
            snackbar = snackbar,
        )
        viewing?.let { (ids, start) ->
            // Look the files up again so a rename, delete or move-out shows at once.
            val all = (state.files as? PrivateFilesState.Ready)?.files.orEmpty().associateBy { it.id }
            val files = ids.mapNotNull { all[it] }
            if (files.isEmpty()) {
                LaunchedEffect(Unit) { viewing = null }
            } else {
                val first = ids.getOrNull(start)
                PrivateFileViewer(
                    files = files,
                    start = files.indexOfFirst { it.id == first }.coerceAtLeast(0),
                    viewModel = viewModel,
                    onExport = { file, remove -> actions.onExportFiles(listOf(file), remove) },
                    onDelete = { file -> viewModel.delete(listOf(file.id)) },
                    onClose = { viewing = null },
                )
            }
        }
    }

    if (showSetup) {
        CloneSetupDialog(
            onConfirm = {
                showSetup = false
                try {
                    setupLauncher.launch(viewModel.setupIntent())
                } catch (_: ActivityNotFoundException) {
                    viewModel.onSetupResult(false)
                }
            },
            onDismiss = { showSetup = false },
        )
    }
    if (showPicker) {
        ClonePickerSheet(
            apps = state.cloneCandidates,
            onPick = { app ->
                showPicker = false
                send(CloneCommand.CLONE, app = app)
            },
            onDismiss = { showPicker = false },
        )
    }
    removing?.let { app ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text("Remove the clone of ${app.label}?") },
            text = { Text("The clone and everything signed in to it are deleted from the clone space. The original app stays as it is.") },
            confirmButton = {
                TextButton(onClick = {
                    removing = null
                    send(CloneCommand.REMOVE, profileApp = app)
                }) { Text("Remove clone") }
            },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("Cancel") } },
        )
    }
    if (confirmDeleteSpace) {
        AlertDialog(
            onDismissRequest = { confirmDeleteSpace = false },
            title = { Text("Delete the clone space?") },
            text = { Text("Every cloned app and all its data and accounts are deleted. Your original apps stay as they are. This can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDeleteSpace = false
                    send(CloneCommand.DELETE_SPACE)
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteSpace = false }) { Text("Cancel") } },
        )
    }
    if (pickedUris.isNotEmpty()) {
        ImportChoiceDialog(
            count = pickedUris.size,
            onChoose = { remove ->
                viewModel.importFiles(pickedUris, remove)
                pickedUris = emptyList()
            },
            onDismiss = { pickedUris = emptyList() },
        )
    }
}

private const val CLONE_ICON_PX = 144

/** The unlocked Private Space: tabs for hidden apps, clones and files. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivateSpaceContent(
    state: PrivateSpaceState,
    unprotected: Boolean,
    actions: PrivateSpaceActions,
    onBack: () -> Unit,
    onLock: () -> Unit,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    initialTab: PrivateTab = PrivateTab.APPS,
) {
    val tabs = PrivateTab.shown
    var tabName by rememberSaveable { mutableStateOf(initialTab.name) }
    val tab = tabs.firstOrNull { it.name == tabName } ?: tabs.first()
    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("Private Space") },
                    navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } },
                    actions = { IconButton(onClick = onLock) { Icon(Icons.Rounded.Lock, "Lock Private Space") } },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                )
                if (tabs.size > 1) {
                    PrimaryTabRow(selectedTabIndex = tabs.indexOf(tab), containerColor = MaterialTheme.colorScheme.surface) {
                        tabs.forEach { t ->
                            Tab(selected = t == tab, onClick = { tabName = t.name }, text = { Text(t.label) })
                        }
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (unprotected) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(
                        "This phone has no screen lock, so anyone can open Private Space. Set a PIN, pattern or password to protect it with your fingerprint or face.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
            when (tab) {
                PrivateTab.APPS -> HiddenAppsTab(state.hiddenApps, actions)
                PrivateTab.CLONES -> ClonesTab(state.clones, actions)
                PrivateTab.FILES -> PrivateFilesTab(state.files, state.importing, actions)
            }
        }
    }
}

@Composable
private fun HiddenAppsTab(apps: List<AppInfo>, actions: PrivateSpaceActions) {
    var unhiding by remember { mutableStateOf<AppInfo?>(null) }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(84.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }, contentType = "about") {
            Text(
                "Hidden from the drawer, search, suggestions and the assistant. Long-press an app to move it out.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(4.dp, 8.dp, 4.dp, 12.dp),
            )
        }
        if (apps.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }, contentType = "empty") {
                EmptyNote("No hidden apps yet. Long-press any app and choose \"Move to Private Space\".")
            }
        }
        items(apps, key = { it.componentKey }, contentType = { "app" }) { app ->
            AppGridTile(
                app = app,
                onClick = { bounds -> actions.onLaunchHidden(app, bounds) },
                onLongClick = { unhiding = app },
                iconSize = 48.dp,
            )
        }
    }
    unhiding?.let { app ->
        AlertDialog(
            onDismissRequest = { unhiding = null },
            icon = { Icon(Icons.Rounded.LockOpen, null, Modifier.size(24.dp)) },
            title = { Text("Move ${app.label} out?") },
            text = { Text("It will show up in the app drawer, search and suggestions again.") },
            confirmButton = {
                TextButton(onClick = {
                    actions.onUnhide(app)
                    unhiding = null
                }) { Text("Move out") }
            },
            dismissButton = { TextButton(onClick = { unhiding = null }) { Text("Cancel") } },
        )
    }
}

@Composable
internal fun EmptyNote(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp),
    )
}

@Composable
private fun LockedGate(error: String?, onUnlock: () -> Unit, onBack: () -> Unit) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Rounded.Lock, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(16.dp))
            Text("Private Space is locked", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            error?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(24.dp))
            Button(onClick = onUnlock) { Text("Unlock") }
            TextButton(onClick = onBack) { Text("Back") }
        }
    }
}

@Composable
private fun ImportChoiceDialog(count: Int, onChoose: (removeOriginals: Boolean) -> Unit, onDismiss: () -> Unit) {
    val what = if (count == 1) "this file" else "these $count files"
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add $what to Private Space") },
        text = {
            Text(
                "Move: the file is encrypted into Private Space and deleted from the phone's gallery and folders.\n\n" +
                    "Copy: the original stays where it is.\n\n" +
                    "Private files stay on this phone only. Take them out before you reset the phone or uninstall AI Launcher.",
            )
        },
        confirmButton = { TextButton(onClick = { onChoose(true) }) { Text("Move") } },
        dismissButton = {
            Row {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                TextButton(onClick = { onChoose(false) }) { Text("Copy") }
            }
        },
    )
}

/** Blocks screenshots, screen recording and the recents preview while Private Space is open. */
@Composable
private fun SecureWindow() {
    val context = LocalContext.current
    DisposableEffect(context) {
        val window = context.findActivity()?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
}

@Composable
private fun ScreenOffEffect(onScreenOff: () -> Unit) {
    val context = LocalContext.current
    val current by rememberUpdatedState(onScreenOff)
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = current()
        }
        ContextCompat.registerReceiver(context, receiver, IntentFilter(Intent.ACTION_SCREEN_OFF), ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { bestEffort { context.unregisterReceiver(receiver) } }
    }
}
