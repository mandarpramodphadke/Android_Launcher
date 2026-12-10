package com.ailauncher.presentation.lab

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ailauncher.BuildConfig
import com.ailauncher.domain.lab.AppDetails
import com.ailauncher.domain.lab.LabSection
import com.ailauncher.domain.lab.LogCategory
import com.ailauncher.domain.lab.LogEntry
import com.ailauncher.domain.lab.LogLevel
import com.ailauncher.domain.lab.LogRules
import com.ailauncher.domain.lab.PermissionKind
import com.ailauncher.domain.lab.PermissionNames
import com.ailauncher.domain.system.ReportFormat
import com.ailauncher.domain.util.bestEffort
import com.ailauncher.presentation.components.ThemedSystemBarIcons
import com.ailauncher.presentation.system.CardSegments
import com.ailauncher.presentation.system.CardSwitch
import com.ailauncher.presentation.system.DashCard
import com.ailauncher.presentation.system.Footnote
import com.ailauncher.presentation.system.InfoRow
import com.ailauncher.presentation.theme.LauncherTheme
import kotlinx.coroutines.launch

/*
 * DEVELOPER_MODE (1.11, full version first): Android Lab. Four pages: System Explorer, App
 * Inspector, Log Center and Android Environment, plus AI_CORE's Model Lab and Inference Monitor
 * (1.12, ModelLabScreens.kt). Everything is read on the phone, and nothing on
 * these pages is sent anywhere; copying, sharing and exporting are up to the user.
 */

@Composable
internal fun LabScaffold(
    title: String,
    onBack: () -> Unit,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    actions: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    ThemedSystemBarIcons()
    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } },
                title = { Text(title) },
                actions = { actions() },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        content = content,
    )
}

@Composable
internal fun LabList(padding: PaddingValues, state: LazyListState = rememberLazyListState(), content: LazyListScope.() -> Unit) {
    LazyColumn(
        state = state,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 4.dp, bottom = padding.calculateBottomPadding() + 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
        content = content,
    )
}

private fun LazyListScope.sectionCards(sections: List<LabSection>) {
    items(sections, key = { it.title }) { section ->
        DashCard(section.title) {
            section.rows.forEach { (label, value) ->
                if (value.isEmpty()) {
                    Text(label, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, modifier = Modifier.padding(vertical = 2.dp))
                } else {
                    InfoRow(label, value)
                }
            }
        }
    }
}

private fun copy(context: Context, label: String, text: String) {
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(label, text))
}

// --------------------------------------------------------------------------------------- hub

enum class LabPage(val title: String, val description: String, val icon: ImageVector) {
    SYSTEM("System Explorer", "Android build, device, kernel, ABIs and every declared feature", Icons.Rounded.PhoneAndroid),
    APPS("App Inspector", "Versions, SDKs, permissions, components and sizes of installed apps", Icons.Rounded.Apps),
    LOGS("Log Center", "AI Launcher's own technical log: model loading, inference, downloads, tools, errors", Icons.AutoMirrored.Rounded.ReceiptLong),
    ENVIRONMENT("Android Environment", "AI Launcher's permissions and access, and the system APIs it can use", Icons.Rounded.Tune),
    MODEL("Model Lab", "Compatibility, file check, reply profiles and CPU vs GPU benchmarks of the on-device model", Icons.Rounded.Science),
    INFERENCE("Inference Monitor", "What the on-device model is doing now: speed, first word, memory, temperature", Icons.Rounded.Speed),
    ;

    /** AI_CORE pages exist only where it is on (full version first). */
    val available: Boolean get() = (this != MODEL && this != INFERENCE) || BuildConfig.AI_CORE
}

@Composable
fun AndroidLabScreen(onBack: () -> Unit, onOpen: (LabPage) -> Unit) {
    LabScaffold("Android Lab", onBack) { padding -> AndroidLabContent(padding, onOpen) }
}

@Composable
internal fun AndroidLabContent(padding: PaddingValues, onOpen: (LabPage) -> Unit) {
    LabList(padding) {
        item(key = "intro") {
            Footnote(
                "Developer Mode: what Android tells AI Launcher about this phone and its apps. " +
                    "Read on the phone only; nothing here is sent anywhere.",
                Modifier.padding(horizontal = 8.dp),
            )
        }
        items(LabPage.entries.filter { it.available }, key = { it.name }) { page ->
            Surface(
                shape = RoundedCornerShape(LauncherTheme.tokens.radii.xl),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth().clickable { onOpen(page) },
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(page.icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(page.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(page.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null)
                }
            }
        }
    }
}

// ------------------------------------------------------------- System Explorer, Environment

@Composable
fun SystemExplorerScreen(onBack: () -> Unit, viewModel: SystemExplorerViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    SectionsScreen("System Explorer", state, onBack)
}

@Composable
fun EnvironmentScreen(onBack: () -> Unit, viewModel: EnvironmentViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    SectionsScreen("Android Environment", state, onBack)
}

@Composable
private fun SectionsScreen(title: String, state: SectionsUi, onBack: () -> Unit) {
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    LabScaffold(
        title,
        onBack,
        snackbar,
        actions = {
            IconButton(onClick = {
                copy(context, title, sectionsText(title, state.sections))
                scope.launch { snackbar.showSnackbar("Copied") }
            }, enabled = state.sections.isNotEmpty()) { Icon(Icons.Rounded.ContentCopy, "Copy all") }
        },
    ) { padding -> SectionsContent(state, padding) }
}

@Composable
internal fun SectionsContent(state: SectionsUi, padding: PaddingValues) {
    LabList(padding) {
        if (state.loading) item(key = "loading") { Footnote("Reading…", Modifier.padding(8.dp)) }
        sectionCards(state.sections)
        item(key = "footer") { Footnote("No IMEI, serial number, Android ID or MAC address is read.", Modifier.padding(horizontal = 8.dp)) }
    }
}

// ----------------------------------------------------------------------------- App Inspector

@Composable
fun AppListScreen(onBack: () -> Unit, onOpenApp: (String) -> Unit, viewModel: AppListViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LabScaffold("App Inspector", onBack) { padding ->
        AppListContent(state, padding, viewModel::setQuery, viewModel::setShowSystem, onOpenApp)
    }
}

@Composable
internal fun AppListContent(state: AppListUi, padding: PaddingValues, onQuery: (String) -> Unit, onShowSystem: (Boolean) -> Unit, onOpenApp: (String) -> Unit) {
    LabList(padding) {
        item(key = "search") {
            Column {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = onQuery,
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    placeholder = { Text("Search by name or package") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                    FilterChip(selected = state.showSystem, onClick = { onShowSystem(!state.showSystem) }, label = { Text("System packages") })
                    Spacer(Modifier.weight(1f))
                    Footnote(if (state.loading) "Reading…" else "${state.apps.size} of ${state.total}")
                }
            }
        }
        items(state.apps, key = { it.packageName }) { app ->
            Surface(
                shape = RoundedCornerShape(LauncherTheme.tokens.radii.l),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth().clickable { onOpenApp(app.packageName) },
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Text(app.label, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull(app.packageName, app.versionName, "system".takeIf { app.systemApp }).joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        item(key = "visibility") {
            Footnote(
                "Android shows apps only the apps they need to see. AI Launcher sees every app you can open, " +
                    "plus the system packages Android shows to all apps.",
                Modifier.padding(horizontal = 8.dp),
            )
        }
    }
}

@Composable
fun AppInspectorScreen(packageName: String, onBack: () -> Unit, viewModel: AppInspectorViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    // Reloads after Settings or the uninstall dialog.
    LifecycleResumeEffect(packageName) {
        viewModel.load(packageName)
        onPauseOrDispose { }
    }
    LabScaffold(state.details?.label ?: "App Inspector", onBack, snackbar) { padding ->
        AppInspectorContent(
            state = state,
            padding = padding,
            actions = AppInspectorActions(
                onOpen = { context.packageManager.getLaunchIntentForPackage(packageName)?.let { bestEffort { context.startActivity(it) } } },
                onSettings = { viewModel.openSettings(packageName) },
                onShare = {
                    viewModel.shareText()?.let { text ->
                        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                        bestEffort { context.startActivity(Intent.createChooser(send, "Share app details")) }
                    }
                },
                onCopyPackage = {
                    copy(context, "Package name", packageName)
                    scope.launch { snackbar.showSnackbar("Package name copied") }
                },
                onUninstall = { viewModel.uninstall(packageName) },
            ),
        )
    }
}

internal class AppInspectorActions(
    val onOpen: () -> Unit = {},
    val onSettings: () -> Unit = {},
    val onShare: () -> Unit = {},
    val onCopyPackage: () -> Unit = {},
    val onUninstall: () -> Unit = {},
)

@Composable
internal fun AppInspectorContent(state: AppInspectorUi, padding: PaddingValues, actions: AppInspectorActions) {
    val details = state.details
    LabList(padding) {
        when {
            state.loading -> item(key = "loading") { Footnote("Reading…", Modifier.padding(8.dp)) }
            details == null -> item(key = "gone") { Footnote("This app is no longer installed, or Android doesn't show it to AI Launcher.", Modifier.padding(8.dp)) }
            else -> {
                item(key = "actions") { AppActionsCard(details, actions) }
                sectionCards(state.sections.filterNot { it.title.startsWith("Permissions") })
                item(key = "permissions") { PermissionsCard(details) }
                details.components?.exported?.takeIf { it.isNotEmpty() }?.let { exported ->
                    item(key = "exported") {
                        var all by rememberSaveable { mutableStateOf(false) }
                        DashCard("Open to other apps (${exported.size})") {
                            (if (all) exported else exported.take(12)).forEach { c ->
                                InfoRow(c.type, c.name.removePrefix(details.packageName).ifEmpty { c.name } + (c.permission?.let { "\nneeds ${it.substringAfterLast('.')}" } ?: ""))
                            }
                            if (exported.size > 12) TextButton(onClick = { all = !all }) { Text(if (all) "Show fewer" else "Show all ${exported.size}") }
                        }
                    }
                }
                item(key = "note") {
                    Footnote(
                        "From what Android tells every app about installed apps. Their files and data are never read.",
                        Modifier.padding(horizontal = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun AppActionsCard(details: AppDetails, actions: AppInspectorActions) {
    DashCard(null) {
        Text(details.label, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text(details.packageName, style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (details.launcherActivity != null) OutlinedButton(onClick = actions.onOpen) { Text("Open") }
            OutlinedButton(onClick = actions.onSettings) { Text("App settings") }
            OutlinedButton(onClick = actions.onShare) { Text("Share") }
            OutlinedButton(onClick = actions.onCopyPackage) { Text("Copy package") }
            if (!details.systemApp) OutlinedButton(onClick = actions.onUninstall) { Text("Uninstall") }
        }
    }
}

@Composable
private fun PermissionsCard(details: AppDetails) {
    var expanded by rememberSaveable(details.packageName) { mutableStateOf(false) }
    DashCard("Permissions (${details.permissions.size})") {
        if (details.permissions.isEmpty()) {
            Footnote("This app asks for no permissions.")
            return@DashCard
        }
        val runtime = details.permissions.filter { it.kind == PermissionKind.RUNTIME }
        if (runtime.isNotEmpty()) {
            Text("Asked for at runtime", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            runtime.forEach { p -> InfoRow(PermissionNames.label(p.name), if (p.granted == true) "Allowed" else "Not allowed") }
        }
        val others = details.permissions.filter { it.kind != PermissionKind.RUNTIME }
        if (others.isNotEmpty()) {
            if (expanded) {
                PermissionKind.entries.filter { it != PermissionKind.RUNTIME }.forEach { kind ->
                    val list = others.filter { it.kind == kind }
                    if (list.isNotEmpty()) {
                        Text(kind.label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp))
                        list.forEach { p -> Text(PermissionNames.label(p.name), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 2.dp)) }
                    }
                }
            }
            TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Hide the other ${others.size}" else "Show the other ${others.size}") }
        }
    }
}

// -------------------------------------------------------------------------------- Log Center

@Composable
fun LogCenterScreen(onBack: () -> Unit, viewModel: LogCenterViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var confirmClear by remember { mutableStateOf(false) }
    var pickFormat by remember { mutableStateOf(false) }
    LaunchedEffect(viewModel) { viewModel.messages.collect { snackbar.showSnackbar(it) } }
    val saveText = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ReportFormat.TEXT.mimeType)) { uri -> uri?.let { viewModel.export(it.toString(), ReportFormat.TEXT) } }
    val saveMarkdown = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ReportFormat.MARKDOWN.mimeType)) { uri -> uri?.let { viewModel.export(it.toString(), ReportFormat.MARKDOWN) } }
    val saveJson = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ReportFormat.JSON.mimeType)) { uri -> uri?.let { viewModel.export(it.toString(), ReportFormat.JSON) } }

    LabScaffold(
        "Log Center",
        onBack,
        snackbar,
        actions = {
            IconButton(onClick = { pickFormat = true }, enabled = state.shown.isNotEmpty()) { Icon(Icons.Rounded.Download, "Export logs") }
            IconButton(onClick = { confirmClear = true }, enabled = state.total > 0) { Icon(Icons.Rounded.DeleteSweep, "Clear logs") }
        },
    ) { padding ->
        LogCenterContent(
            state = state,
            padding = padding,
            onQuery = viewModel::setQuery,
            onToggleCategory = viewModel::toggleCategory,
            onAllCategories = viewModel::clearCategories,
            onMinLevel = viewModel::setMinLevel,
            onRecording = viewModel::setRecording,
        )
    }
    if (pickFormat) {
        AlertDialog(
            onDismissRequest = { pickFormat = false },
            title = { Text("Export ${state.shown.size} entries") },
            text = { Text("What the filters show now, saved where you choose. Logs hold no chats, contacts, notifications or file names.") },
            confirmButton = {
                Row {
                    ReportFormat.entries.forEach { format ->
                        TextButton(onClick = {
                            pickFormat = false
                            val name = viewModel.exportFileName(format)
                            bestEffort {
                                when (format) {
                                    ReportFormat.TEXT -> saveText.launch(name)
                                    ReportFormat.MARKDOWN -> saveMarkdown.launch(name)
                                    ReportFormat.JSON -> saveJson.launch(name)
                                }
                            }
                        }) { Text(format.extension.uppercase()) }
                    }
                }
            },
            dismissButton = { TextButton(onClick = { pickFormat = false }) { Text("Cancel") } },
        )
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear the log?") },
            text = { Text("All ${state.total} entries are deleted.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    viewModel.clear()
                }) { Text("Clear") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
        )
    }
}

@Composable
internal fun LogCenterContent(
    state: LogCenterUi,
    padding: PaddingValues,
    onQuery: (String) -> Unit,
    onToggleCategory: (LogCategory) -> Unit,
    onAllCategories: () -> Unit,
    onMinLevel: (LogLevel) -> Unit,
    onRecording: (Boolean) -> Unit,
) {
    LabList(padding) {
        item(key = "filters") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = state.filter.query,
                    onValueChange = onQuery,
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    placeholder = { Text("Search the log") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { FilterChip(selected = state.filter.categories.isEmpty(), onClick = onAllCategories, label = { Text("All") }) }
                    items(LogCategory.entries) { category ->
                        FilterChip(selected = category in state.filter.categories, onClick = { onToggleCategory(category) }, label = { Text(category.label) })
                    }
                }
                CardSegments(
                    options = listOf(LogLevel.DEBUG to "Everything", LogLevel.WARN to "Warnings", LogLevel.ERROR to "Errors"),
                    selected = if (state.filter.minLevel == LogLevel.INFO) LogLevel.DEBUG else state.filter.minLevel,
                    onSelect = onMinLevel,
                )
                Footnote("${state.shown.size} of ${state.total} entries · kept 14 days, newest ${LogRules.MAX_ROWS}")
            }
        }
        if (state.shown.isEmpty()) {
            item(key = "empty") {
                Footnote(
                    if (state.total == 0) "Nothing recorded yet. Load a model, ask the assistant something or download a model to see entries." else "No entries match.",
                    Modifier.padding(8.dp),
                )
            }
        }
        items(state.shown, key = { it.id }) { entry -> LogRow(entry) }
        item(key = "recording") {
            DashCard(null) {
                CardSwitch(
                    "Record technical logs",
                    "Timings, model and download events, tool names and errors, on this phone only. " +
                        "Never chats, prompts, contacts, notifications, memories or file names. Turning this off deletes the log.",
                    state.recording,
                    onRecording,
                )
            }
        }
    }
}

@Composable
private fun LogRow(entry: LogEntry) {
    val color = when (entry.level) {
        LogLevel.ERROR -> MaterialTheme.colorScheme.error
        LogLevel.WARN -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(shape = RoundedCornerShape(LauncherTheme.tokens.radii.m), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(entry.level.label.uppercase(), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = color)
                Spacer(Modifier.width(8.dp))
                Text(entry.category.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                Text(logTime(entry.atMillis), style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(entry.message, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, modifier = Modifier.padding(top = 2.dp))
        }
    }
}
