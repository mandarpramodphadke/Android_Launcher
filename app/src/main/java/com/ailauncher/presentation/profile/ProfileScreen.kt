package com.ailauncher.presentation.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ailauncher.data.profile.SnapshotInfo
import com.ailauncher.domain.profile.CategoryOutcome
import com.ailauncher.domain.profile.ImportMode
import com.ailauncher.domain.profile.ProfileCategory
import com.ailauncher.domain.profile.ProfileFormat
import com.ailauncher.presentation.components.LauncherSecureTextField
import com.ailauncher.presentation.components.PassphraseDialog
import com.ailauncher.presentation.components.ThemedSystemBarIcons
import com.ailauncher.presentation.system.CardSegments
import com.ailauncher.presentation.system.CardSwitch
import com.ailauncher.presentation.system.DashCard
import com.ailauncher.presentation.system.Footnote
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/*
 * USER_PROFILE (1.14, full version first): Settings ▸ Privacy & data ▸ User profile. Export to a
 * file the user picks, import with a preview, recovery snapshots, and resetting settings.
 */

@Composable
fun ProfileScreen(onBack: () -> Unit, viewModel: ProfileViewModel = hiltViewModel()) {
    val export by viewModel.export.collectAsStateWithLifecycle()
    val import by viewModel.import.collectAsStateWithLifecycle()
    val snapshots by viewModel.snapshots.collectAsStateWithLifecycle()
    val recent by viewModel.recent.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var exportPassphrase by remember { mutableStateOf<CharArray?>(null) }
    LaunchedEffect(viewModel) { viewModel.messages.collect { snackbar.showSnackbar(it) } }

    val createLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        if (uri != null) viewModel.exportTo(uri, exportPassphrase)
        exportPassphrase = null
    }
    val openLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(viewModel::load) }
    var askExportPassphrase by remember { mutableStateOf(false) }

    ThemedSystemBarIcons()
    Scaffold(
        topBar = {
            TopAppBar(navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } }, title = { Text("User profile") })
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        ProfileContent(
            export = export,
            import = import,
            snapshots = snapshots,
            recent = recent,
            padding = padding,
            actions = ProfileActions(
                onExportChange = viewModel::updateExport,
                onExport = {
                    if (export.encrypt && export.format.importable) askExportPassphrase = true
                    else createLauncher.launch(viewModel.suggestedFileName())
                },
                onChooseFile = { openLauncher.launch(arrayOf("*/*")) },
                onUnlock = viewModel::unlock,
                onToggle = viewModel::toggle,
                onMode = viewModel::setMode,
                onImport = viewModel::runImport,
                onCloseImport = viewModel::closeImport,
                onRestore = viewModel::restore,
                onDeleteSnapshot = viewModel::deleteSnapshot,
                onReset = viewModel::resetConfiguration,
                onDeleteExport = viewModel::deleteExport,
            ),
        )
    }
    if (askExportPassphrase) {
        PassphraseDialog(
            title = "Encrypt the profile",
            confirm = true,
            message = "The file is encrypted on this phone with this passphrase. It isn't saved anywhere: without it the file can't be opened, by you or anyone.",
            onSubmit = { passphrase ->
                askExportPassphrase = false
                exportPassphrase = passphrase
                createLauncher.launch(viewModel.suggestedFileName())
            },
            onDismiss = { askExportPassphrase = false },
        )
    }
}

internal data class ProfileActions(
    val onExportChange: ((ExportUi) -> ExportUi) -> Unit = {},
    val onExport: () -> Unit = {},
    val onChooseFile: () -> Unit = {},
    val onUnlock: (CharArray) -> Unit = {},
    val onToggle: (ProfileCategory) -> Unit = {},
    val onMode: (ImportMode) -> Unit = {},
    val onImport: () -> Unit = {},
    val onCloseImport: () -> Unit = {},
    val onRestore: (SnapshotInfo) -> Unit = {},
    val onDeleteSnapshot: (SnapshotInfo) -> Unit = {},
    val onReset: () -> Unit = {},
    val onDeleteExport: (RecentExport) -> Unit = {},
)

@Composable
internal fun ProfileContent(
    export: ExportUi,
    import: ImportUi,
    snapshots: List<SnapshotInfo>,
    recent: List<RecentExport>,
    padding: PaddingValues,
    actions: ProfileActions,
) {
    var confirmImport by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var confirmRestore by remember { mutableStateOf<SnapshotInfo?>(null) }
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 4.dp, bottom = padding.calculateBottomPadding() + 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "intro") {
            Footnote(
                "Save AI Launcher's settings and your data to a file you choose, and restore it here or on another phone. " +
                    "Everything happens on the phone: nothing is uploaded, and no account is needed.",
                Modifier.padding(horizontal = 8.dp),
            )
        }
        item(key = "import") { ImportCard(import, actions) { confirmImport = true } }
        item(key = "export") { ExportCard(export, actions) }
        if (recent.isNotEmpty()) {
            item(key = "recent") {
                DashCard("Your exports") {
                    recent.forEach { r ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(r.name, style = MaterialTheme.typography.bodyMedium)
                                Text("${r.format} · ${time(r.atMillis)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = { actions.onDeleteExport(r) }) { Text("Delete file") }
                        }
                    }
                }
            }
        }
        item(key = "snapshots") {
            DashCard("Recovery snapshots") {
                Footnote("Saved on this phone before every import and reset (the newest three, encrypted with a key kept in Android's keystore).")
                if (snapshots.isEmpty()) Text("None yet.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp))
                snapshots.forEach { s ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(s.reason, style = MaterialTheme.typography.bodyMedium)
                            Text("${time(s.atMillis)} · ${s.sizeBytes / 1024} KB", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { confirmRestore = s }) { Text("Restore") }
                        TextButton(onClick = { actions.onDeleteSnapshot(s) }) { Text("Delete") }
                    }
                }
            }
        }
        item(key = "reset") {
            DashCard("Reset settings") {
                Text("Puts every AI Launcher setting back to how it was at install. Your home screen, folders, to-dos, memories and chats stay.", style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(onClick = { confirmReset = true }, modifier = Modifier.padding(top = 8.dp)) { Text("Reset settings") }
            }
        }
    }
    if (confirmImport) {
        AlertDialog(
            onDismissRequest = { confirmImport = false },
            title = { Text("Import ${import.selected.size} categor${if (import.selected.size == 1) "y" else "ies"}?") },
            text = {
                Text(
                    "${import.mode.description}\n\nA recovery snapshot of what is here now is saved first, so you can go back. " +
                        "Imported routines start switched off, and no permission is granted by the import.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmImport = false
                    actions.onImport()
                }) { Text("Import") }
            },
            dismissButton = { TextButton(onClick = { confirmImport = false }) { Text("Cancel") } },
        )
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset settings?") },
            text = { Text("Every setting goes back to its default. A recovery snapshot is saved first.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmReset = false
                    actions.onReset()
                }) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } },
        )
    }
    confirmRestore?.let { s ->
        AlertDialog(
            onDismissRequest = { confirmRestore = null },
            title = { Text("Restore this snapshot?") },
            text = { Text("Everything goes back to how it was ${time(s.atMillis)}. A new snapshot of now is saved first.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmRestore = null
                    actions.onRestore(s)
                }) { Text("Restore") }
            },
            dismissButton = { TextButton(onClick = { confirmRestore = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun ExportCard(export: ExportUi, actions: ProfileActions) {
    DashCard("Export") {
        OutlinedTextField(
            value = export.name,
            onValueChange = { v -> actions.onExportChange { it.copy(name = v.take(100)) } },
            label = { Text("Profile name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Text("Format", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
        CardSegments(ProfileFormat.entries.map { it to it.label.substringBefore(" (") }, export.format, { f -> actions.onExportChange { it.copy(format = f) } })
        Footnote(export.format.label, Modifier.padding(top = 4.dp))
        Text("What to include", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 10.dp))
        ProfileCategory.entries.forEach { c ->
            CategoryRow(
                checked = c in export.categories,
                title = c.label + if (c.personal) " · personal" else "",
                subtitle = c.description,
                onToggle = { actions.onExportChange { e -> e.copy(categories = if (c in e.categories) e.categories - c else e.categories + c) } },
            )
        }
        if (ProfileCategory.SEARCH_PREFERENCES in export.categories) {
            CardSwitch("Include recent searches", "Only if search history is on", export.includeSearchHistory) { on -> actions.onExportChange { it.copy(includeSearchHistory = on) } }
        }
        if (export.format.importable) {
            CardSwitch(
                "Encrypt with a passphrase",
                if (export.encrypt) "AES-256-GCM; without the passphrase the file can't be read" else "Not encrypted: anyone with the file can read what it holds",
                export.encrypt,
            ) { on -> actions.onExportChange { it.copy(encrypt = on) } }
        }
        val personal = export.categories.filter { it.personal }
        if (personal.isNotEmpty() && (!export.encrypt || !export.format.importable)) {
            Text(
                "This file will hold personal information (${personal.joinToString { it.label.lowercase() }}) that anyone with the file can read. Keep it somewhere safe.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = actions.onExport, enabled = !export.busy && export.categories.isNotEmpty()) { Text("Export…") }
            if (export.busy) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
        }
    }
}

@Composable
private fun ImportCard(import: ImportUi, actions: ProfileActions, onConfirm: () -> Unit) {
    DashCard("Import or check a file") {
        when (import.stage) {
            ImportStage.IDLE -> {
                Text("Pick a profile (JSON, XML or encrypted) or a backup from an earlier version. You'll see what it holds before anything changes.", style = MaterialTheme.typography.bodyMedium)
                import.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp)) }
                OutlinedButton(onClick = actions.onChooseFile, modifier = Modifier.padding(top = 8.dp)) { Text("Choose a file…") }
            }
            ImportStage.NEEDS_PASSPHRASE -> {
                Text("${import.sourceLabel}${import.profileName?.let { ": $it" } ?: ""}", style = MaterialTheme.typography.titleSmall)
                val passphrase = rememberTextFieldState()
                LauncherSecureTextField(
                    state = passphrase,
                    placeholder = "Passphrase",
                    isError = import.error != null,
                    onKeyboardAction = { if (passphrase.text.isNotEmpty()) actions.onUnlock(passphrase.text.toString().toCharArray()) },
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                )
                import.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp)) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                    Button(onClick = { actions.onUnlock(passphrase.text.toString().toCharArray()) }, enabled = passphrase.text.isNotEmpty()) { Text("Open") }
                    TextButton(onClick = actions.onCloseImport) { Text("Cancel") }
                }
            }
            ImportStage.PREVIEW -> {
                Text(import.profileName ?: "Profile", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text("${import.sourceLabel} · exported ${import.exportedAt?.take(16)?.replace('T', ' ') ?: "?"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                import.error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 6.dp)) }
                import.previews.forEach { p ->
                    CategoryRow(
                        checked = p.category in import.selected,
                        enabled = p.importable,
                        title = p.category.label,
                        subtitle = p.summary,
                        onToggle = { actions.onToggle(p.category) },
                    )
                    (p.changes.take(MAX_CHANGES) + listOfNotNull(if (p.changes.size > MAX_CHANGES) "…and ${p.changes.size - MAX_CHANGES} more" else null) + p.notes).forEach { line ->
                        Text("• $line", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 48.dp, bottom = 2.dp))
                    }
                }
                Text("How", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
                CardSegments(ImportMode.entries.map { it to it.label }, import.mode, actions.onMode)
                Footnote(import.mode.description, Modifier.padding(top = 4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 10.dp)) {
                    Button(onClick = onConfirm, enabled = import.selected.isNotEmpty() || import.mode == ImportMode.RESTORE) { Text("Import…") }
                    TextButton(onClick = actions.onCloseImport) { Text("Close") }
                }
            }
            ImportStage.APPLYING -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
                Text("Saving a snapshot, importing and checking…", modifier = Modifier.padding(start = 12.dp))
            }
            ImportStage.REPORT -> {
                val report = import.report
                Text(
                    when {
                        report == null -> "Nothing was imported."
                        report.rolledBack -> "The import didn't finish, so everything was put back as it was."
                        report.ok -> "Imported and checked on the phone."
                        else -> "Imported, with problems below."
                    },
                    style = MaterialTheme.typography.titleSmall,
                )
                report?.results?.forEach { r ->
                    Row(verticalAlignment = Alignment.Top, modifier = Modifier.padding(top = 6.dp)) {
                        val (icon, tint) = when (r.outcome) {
                            CategoryOutcome.IMPORTED -> Icons.Rounded.CheckCircle to MaterialTheme.colorScheme.primary
                            CategoryOutcome.PARTLY, CategoryOutcome.SKIPPED -> Icons.Rounded.Info to MaterialTheme.colorScheme.tertiary
                            CategoryOutcome.FAILED -> Icons.Rounded.Error to MaterialTheme.colorScheme.error
                        }
                        Icon(icon, r.outcome.label, tint = tint, modifier = Modifier.size(20.dp))
                        Column(Modifier.padding(start = 10.dp)) {
                            Text("${r.category.label}: ${r.outcome.label}", style = MaterialTheme.typography.bodyMedium)
                            Text(r.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Footnote("The snapshot from just before is under Recovery snapshots if you want to go back.", Modifier.padding(top = 8.dp))
                TextButton(onClick = actions.onCloseImport) { Text("Done") }
            }
        }
    }
}

@Composable
private fun CategoryRow(checked: Boolean, title: String, subtitle: String, onToggle: () -> Unit, enabled: Boolean = true) {
    Row(Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onToggle).padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
        Checkbox(checked = checked && enabled, onCheckedChange = { onToggle() }, enabled = enabled)
        Column(Modifier.weight(1f).padding(top = 10.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun time(millis: Long): String = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))

private const val MAX_CHANGES = 6
