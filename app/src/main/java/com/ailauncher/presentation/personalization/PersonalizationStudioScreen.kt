package com.ailauncher.presentation.personalization

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SettingsBackupRestore
import androidx.compose.material.icons.rounded.SpaceDashboard
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ailauncher.BuildConfig
import com.ailauncher.domain.model.AccentPalette
import com.ailauncher.domain.model.LauncherSettings
import com.ailauncher.domain.model.LowPowerRules
import com.ailauncher.domain.model.PersonalChange
import com.ailauncher.domain.model.PersonalHistory
import com.ailauncher.domain.model.PersonalLook
import com.ailauncher.domain.model.PersonalLooks
import com.ailauncher.domain.model.PersonalSection
import com.ailauncher.domain.model.PersonalSections
import com.ailauncher.domain.model.ResponseLength
import com.ailauncher.domain.model.SpokenReplies
import com.ailauncher.domain.model.Texture
import com.ailauncher.domain.model.ThemeMode
import com.ailauncher.presentation.settings.themeLabel
import com.ailauncher.presentation.theme.AiLauncherTheme
import com.ailauncher.presentation.theme.Backdrops
import com.ailauncher.presentation.theme.LocalLauncherStyle
import com.ailauncher.presentation.theme.ThemeBackdrop
import java.text.DateFormat
import java.util.Date

/** Where the hub's buttons lead: the existing editors and settings pages. */
enum class PersonalLink(val label: String) {
    THEME_STUDIO("Theme Studio"),
    WALLPAPER_STUDIO("Wallpaper Studio"),
    APPEARANCE_SETTINGS("Icons and more"),
    HOME_SETTINGS("Home screen"),
    DRAWER_STYLE("App drawer"),
    GESTURES("Gestures"),
    MOTION_SETTINGS("Motion and app launch"),
    CLOCK_STUDIO("Clock Studio"),
    BATTERY_STUDIO("Battery Studio"),
    ASSISTANT("Assistant settings"),
    MODEL_LAB("Model Lab"),
    BACKUP("Backup and restore"),
    ;

    /** Whether this build has the page. */
    val available: Boolean
        get() = when (this) {
            THEME_STUDIO -> BuildConfig.THEME_STUDIO
            WALLPAPER_STUDIO -> BuildConfig.WALLPAPER_STUDIO
            CLOCK_STUDIO -> BuildConfig.CLOCK_STUDIO
            BATTERY_STUDIO -> BuildConfig.BATTERY_STUDIO
            MODEL_LAB -> BuildConfig.AI_CORE
            BACKUP -> BuildConfig.USER_PROFILE
            else -> true
        }

    companion object {
        fun forSection(section: PersonalSection): List<PersonalLink> = when (section) {
            PersonalSection.APPEARANCE -> listOf(THEME_STUDIO, WALLPAPER_STUDIO, APPEARANCE_SETTINGS)
            PersonalSection.LAYOUT -> listOf(HOME_SETTINGS, DRAWER_STYLE, GESTURES)
            PersonalSection.MOTION -> listOf(MOTION_SETTINGS)
            PersonalSection.CLOCKS -> listOf(CLOCK_STUDIO, BATTERY_STUDIO)
            PersonalSection.AI -> listOf(ASSISTANT, MODEL_LAB)
        }.filter { it.available }
    }
}

class PersonalizationActions(
    val back: () -> Unit = {},
    val open: (PersonalLink) -> Unit = {},
    val reset: (Set<PersonalSection>) -> Unit = {},
    val undo: (PersonalChange) -> Unit = {},
    val clearHistory: () -> Unit = {},
    val saveLook: (String, Set<PersonalSection>) -> Unit = { _, _ -> },
    val applyLook: (PersonalLook, Set<PersonalSection>) -> Unit = { _, _ -> },
    val updateLook: (Long) -> Unit = {},
    val renameLook: (Long, String) -> Unit = { _, _ -> },
    val deleteLook: (Long) -> Unit = {},
    val restoreLook: (PersonalLook) -> Unit = {},
    val exportLooks: (markdown: Boolean) -> Unit = {},
    val importLooks: () -> Unit = {},
    val messageShown: () -> Unit = {},
)

/**
 * PERSONALIZATION_STUDIO (1.29): one place for how the launcher looks and behaves. Each section
 * shows what is set, opens its editors and can be reset; every change (from here or any editor)
 * goes to Recent changes and can be undone; looks save and switch whole sets of choices.
 */
@Composable
fun PersonalizationStudioScreen(onBack: () -> Unit, onOpen: (PersonalLink) -> Unit, viewModel: PersonalizationViewModel = hiltViewModel()) {
    val ui by viewModel.state.collectAsStateWithLifecycle()
    var exportMarkdown by remember { mutableStateOf(false) }
    val exportJson = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let { viewModel.exportLooks(it, markdown = false) }
    }
    val exportMd = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri ->
        uri?.let { viewModel.exportLooks(it, markdown = true) }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(viewModel::importLooks) }
    PersonalizationStudioContent(
        ui = ui,
        actions = PersonalizationActions(
            back = onBack,
            open = onOpen,
            reset = viewModel::reset,
            undo = viewModel::undo,
            clearHistory = viewModel::clearHistory,
            saveLook = viewModel::saveLook,
            applyLook = viewModel::applyLook,
            updateLook = viewModel::updateLook,
            renameLook = viewModel::renameLook,
            deleteLook = viewModel::deleteLook,
            restoreLook = viewModel::restoreLook,
            exportLooks = { markdown ->
                exportMarkdown = markdown
                val launched = runCatching {
                    if (markdown) exportMd.launch("ai-launcher-looks.md") else exportJson.launch("ai-launcher-looks.json")
                }
                if (launched.isFailure) viewModel.showMessage("No file picker is available")
            },
            importLooks = {
                runCatching { importer.launch(arrayOf("application/json", "text/markdown", "text/plain", "application/octet-stream")) }
                    .onFailure { viewModel.showMessage("No file picker is available") }
            },
            messageShown = viewModel::messageShown,
        ),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonalizationStudioContent(
    ui: PersonalizationUiState,
    actions: PersonalizationActions,
    nowMillis: Long = System.currentTimeMillis(),
    listState: LazyListState = rememberLazyListState(),
) {
    val snackbar = remember { SnackbarHostState() }
    var resetting by rememberSaveable { mutableStateOf<PersonalSection?>(null) }
    var saving by rememberSaveable { mutableStateOf(false) }
    var applying by remember { mutableStateOf<PersonalLook?>(null) }
    var renaming by remember { mutableStateOf<PersonalLook?>(null) }
    var allChanges by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(ui.message) {
        val m = ui.message ?: return@LaunchedEffect
        val undoable = m.change != null || m.deletedLook != null
        val result = snackbar.showSnackbar(m.text, actionLabel = if (undoable) "Undo" else null, duration = if (undoable) SnackbarDuration.Long else SnackbarDuration.Short)
        if (result == SnackbarResult.ActionPerformed) {
            m.change?.let(actions.undo)
            m.deletedLook?.let(actions.restoreLook)
        }
        actions.messageShown()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Personalization Studio") },
                navigationIcon = { IconButton(onClick = actions.back) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } },
                actions = {
                    val last = ui.history.firstOrNull()
                    IconButton(onClick = { last?.let(actions.undo) }, enabled = last != null) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, if (last != null) "Undo: ${last.label}" else "Nothing to undo")
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            state = listState,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "look") { CurrentLook(ui, onSave = { saving = true }, onUndo = actions.undo) }
            if (ui.history.isNotEmpty()) {
                item(key = "changes") {
                    RecentChanges(ui.history, allChanges, nowMillis, onToggle = { allChanges = !allChanges }, onUndo = actions.undo, onClear = actions.clearHistory)
                }
            }
            items(PersonalSection.entries, key = { it.name }) { section ->
                SectionCard(section, ui.settings, section in ui.customised, actions.open) { resetting = section }
            }
            item(key = "looks") {
                LooksCard(
                    ui = ui,
                    onSave = { saving = true },
                    onApply = { applying = it },
                    onUpdate = actions.updateLook,
                    onRename = { renaming = it },
                    onDelete = actions.deleteLook,
                    onExport = actions.exportLooks,
                    onImport = actions.importLooks,
                )
            }
            item(key = "backup") { BackupCard(actions.open) }
        }
    }

    resetting?.let { section ->
        AlertDialog(
            onDismissRequest = { resetting = null },
            title = { Text("Reset ${section.label.lowercase()}?") },
            text = {
                Text(
                    "${section.description} go back to how AI Launcher comes. Other sections, your apps, widgets and " +
                        "privacy choices stay as they are. You can undo it.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    actions.reset(setOf(section))
                    resetting = null
                }) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { resetting = null }) { Text("Cancel") } },
        )
    }
    if (saving) {
        SaveLookDialog(
            suggestedName = "Look ${ui.looks.size + 1}",
            onDismiss = { saving = false },
            onSave = { name, sections ->
                actions.saveLook(name, sections)
                saving = false
            },
        )
    }
    applying?.let { look ->
        ApplyLookDialog(look, ui.settings, onDismiss = { applying = null }) { sections ->
            actions.applyLook(look, sections)
            applying = null
        }
    }
    renaming?.let { look ->
        RenameDialog(look.name, onDismiss = { renaming = null }) { name ->
            actions.renameLook(look.id, name)
            renaming = null
        }
    }
}

// ------------------------------------------------------------------------------ current look

@Composable
private fun CurrentLook(ui: PersonalizationUiState, onSave: () -> Unit, onUndo: (PersonalChange) -> Unit) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LookPreview(Modifier.width(104.dp))
            Column(Modifier.weight(1f)) {
                Text("Your look", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                val changed = ui.customised.size
                Text(
                    when (changed) {
                        0 -> "Everything is as AI Launcher comes."
                        PersonalSection.entries.size -> "You've made every section your own."
                        else -> "$changed of ${PersonalSection.entries.size} sections changed: " + ui.customised.joinToString(", ") { it.label.lowercase() } + "."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                FilledTonalButton(onClick = onSave) { Text("Save as a look") }
                ui.history.firstOrNull()?.let { last ->
                    TextButton(onClick = { onUndo(last) }, contentPadding = PaddingValues(horizontal = 0.dp)) {
                        Text("Undo: ${last.label.lowercase()}", maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

/**
 * A small home screen in the current theme: its backdrop and texture, accent, cards and shapes
 * over a sample wallpaper. Wrapped in [AiLauncherTheme] with other settings, it previews them.
 */
@Composable
internal fun LookPreview(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val studio = LocalLauncherStyle.current.studio
    BoxWithConstraints(
        modifier
            .aspectRatio(PREVIEW_ASPECT)
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF34406A), Color(0xFF1B2134))))
            .semantics { contentDescription = "Preview of the look" },
    ) {
        // Drawn for a 104 dp phone and scaled, so small previews keep the same proportions.
        val k = (maxWidth / PREVIEW_WIDTH).coerceIn(MIN_PREVIEW_SCALE, 1.5f)
        ThemeBackdrop(Backdrops.home(scheme, studio, lightText = true), Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize().padding(8.dp * k)) {
            Text("9:41", color = Color.White, fontSize = 22.sp * k, fontWeight = FontWeight.Light, lineHeight = 24.sp * k, maxLines = 1, softWrap = false)
            if (k >= DATE_MIN_SCALE) Text("Tue 24 Nov", color = Color.White.copy(alpha = 0.85f), fontSize = 8.sp * k, lineHeight = 10.sp * k, maxLines = 1)
            Spacer(Modifier.height(6.dp * k))
            Surface(shape = MaterialTheme.shapes.small, color = scheme.surfaceContainerHigh.copy(alpha = 0.92f), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(6.dp * k), verticalArrangement = Arrangement.spacedBy(3.dp * k)) {
                    Box(Modifier.fillMaxWidth(0.55f).height(5.dp * k).background(scheme.primary, CircleShape))
                    Box(Modifier.fillMaxWidth(0.85f).height(4.dp * k).background(scheme.onSurfaceVariant.copy(alpha = 0.5f), CircleShape))
                }
            }
            Spacer(Modifier.weight(1f))
            repeat(2) {
                Row(Modifier.fillMaxWidth().padding(bottom = 6.dp * k), horizontalArrangement = Arrangement.SpaceBetween) {
                    repeat(4) { Box(Modifier.size(14.dp * k).background(scheme.primary, CircleShape)) }
                }
            }
            Row(
                Modifier.fillMaxWidth().background(Color.White.copy(alpha = 0.2f), RoundedCornerShape(50)).padding(horizontal = 6.dp * k, vertical = 4.dp * k),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                repeat(4) { Box(Modifier.size(12.dp * k).background(scheme.secondary, CircleShape)) }
            }
        }
    }
}

// --------------------------------------------------------------------------- recent changes

@Composable
private fun RecentChanges(history: List<PersonalChange>, all: Boolean, nowMillis: Long, onToggle: () -> Unit, onUndo: (PersonalChange) -> Unit, onClear: () -> Unit) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 12.dp)) {
            CardTitle(Icons.Rounded.History, "Recent changes", "Changes made here or in any editor. Undo puts back only that change.")
            val shown = if (all) history else history.take(COLLAPSED_CHANGES)
            shown.forEach { change ->
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(change.label, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(PersonalHistory.ago(change.atMillis, nowMillis), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { onUndo(change) }) { Text("Undo") }
                }
            }
            Row(Modifier.padding(horizontal = 8.dp)) {
                if (history.size > COLLAPSED_CHANGES) TextButton(onClick = onToggle) { Text(if (all) "Show fewer" else "Show all ${history.size}") }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onClear) { Text("Clear") }
            }
        }
    }
}

// --------------------------------------------------------------------------------- sections

private fun PersonalSection.icon(): ImageVector = when (this) {
    PersonalSection.APPEARANCE -> Icons.Rounded.Palette
    PersonalSection.LAYOUT -> Icons.Rounded.SpaceDashboard
    PersonalSection.MOTION -> Icons.Rounded.Animation
    PersonalSection.CLOCKS -> Icons.Rounded.Schedule
    PersonalSection.AI -> Icons.Rounded.AutoAwesome
}

/** What a section is set to now, in a few short lines. */
internal fun summary(section: PersonalSection, s: LauncherSettings): List<String> = when (section) {
    PersonalSection.APPEARANCE -> listOfNotNull(
        themeLabel(s.appTheme) + when (s.themeMode) {
            ThemeMode.SYSTEM -> " · light or dark with the phone"
            ThemeMode.LIGHT -> " · light"
            ThemeMode.DARK -> " · dark"
        },
        "Accent: ${AccentPalette.nameOf(s.studio.accent)}" + (s.studio.texture.texture.takeIf { it != Texture.NONE }?.let { " · texture: ${it.label.lowercase()}" } ?: ""),
        "Icon size ${s.iconSizePercent}%" + (if (s.iconPackPackage != null) " from an icon pack" else "") + (if (s.minimalMode) " · minimal mode" else ""),
    )
    PersonalSection.LAYOUT -> listOf(
        "${s.homeLayout.label} home · ${s.homeGridColumns} columns" + (if (s.homeRows == LauncherSettings.AUTO_ROWS) "" else " × ${s.homeRows} rows"),
        "Drawer: ${s.drawerLook.style.label} · dock: ${s.dockStyle.name.lowercase()}",
        if (s.showHomeLabels) "App names shown" else "App names hidden",
    )
    PersonalSection.MOTION -> listOf(
        "${s.studio.motion.label} · apps open: ${s.motion.launch.label.lowercase()}",
        "Speed: ${s.motion.speed.label.lowercase()} · haptics ${if (s.hapticFeedback) "on" else "off"}" + (if (s.reduceMotion) " · fewer animations" else ""),
    ) + listOfNotNull(
        // LOW_POWER_VISUALS (1.30)
        "Low-power look: ${LowPowerRules.mode(s.motion).label.lowercase()}".takeIf { BuildConfig.LOW_POWER_VISUALS },
    )
    PersonalSection.CLOCKS -> listOf(
        "Clock: ${s.clockFace.label}" + when (s.use24HourClock) {
            null -> ""
            true -> " · 24-hour"
            false -> " · 12-hour"
        },
        "Battery widget: ${s.batteryDesign.style.label}",
    )
    PersonalSection.AI -> listOfNotNull(
        "${s.assistant.displayName} · ${s.assistant.tone.name.lowercase()} · " + when (s.assistant.length) {
            ResponseLength.SHORT -> "short replies"
            ResponseLength.BALANCED -> "balanced replies"
            ResponseLength.DETAILED -> "detailed replies"
        },
        "Spoken replies: " + when (s.spokenReplies) {
            SpokenReplies.OFF -> "off"
            SpokenReplies.AFTER_VOICE -> "after you speak"
            SpokenReplies.ALWAYS -> "always"
        },
        "Your instructions are set".takeIf { s.assistant.instructions.isNotBlank() },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SectionCard(section: PersonalSection, settings: LauncherSettings, customised: Boolean, onOpen: (PersonalLink) -> Unit, onReset: () -> Unit) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 12.dp)) {
            CardTitle(section.icon(), section.label, section.description, badge = if (customised) "Changed" else null)
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                summary(section, settings).forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
            }
            Spacer(Modifier.height(8.dp))
            FlowRow(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PersonalLink.forSection(section).forEachIndexed { i, link ->
                    if (i == 0) FilledTonalButton(onClick = { onOpen(link) }) { Text(link.label) } else OutlinedButton(onClick = { onOpen(link) }) { Text(link.label) }
                }
                TextButton(onClick = onReset, enabled = customised) { Text("Reset") }
            }
        }
    }
}

@Composable
private fun CardTitle(icon: ImageVector, title: String, description: String, badge: String? = null) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f, fill = false))
                badge?.let {
                    Spacer(Modifier.width(8.dp))
                    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.secondaryContainer) {
                        Text(it, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                    }
                }
            }
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ------------------------------------------------------------------------------------ looks

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LooksCard(
    ui: PersonalizationUiState,
    onSave: () -> Unit,
    onApply: (PersonalLook) -> Unit,
    onUpdate: (Long) -> Unit,
    onRename: (PersonalLook) -> Unit,
    onDelete: (Long) -> Unit,
    onExport: (Boolean) -> Unit,
    onImport: () -> Unit,
) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 12.dp)) {
            CardTitle(
                Icons.Rounded.Bookmarks,
                "Saved looks",
                "Keep a set of choices and switch back to it later. Looks stay on this phone; export them to keep a copy.",
            )
            if (ui.looks.isEmpty()) {
                Text(
                    "No looks yet. Save your current look to start.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            ui.looks.forEachIndexed { i, look ->
                if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                LookRow(look, ui.settings, onApply, onUpdate, onRename, onDelete)
            }
            var exportMenu by remember { mutableStateOf(false) }
            FlowRow(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = onSave, enabled = ui.looks.size < PersonalLooks.MAX_LOOKS) { Text("Save current look") }
                OutlinedButton(onClick = onImport) { Text("Import") }
                Box {
                    OutlinedButton(onClick = { exportMenu = true }, enabled = ui.looks.isNotEmpty()) { Text("Export") }
                    DropdownMenu(expanded = exportMenu, onDismissRequest = { exportMenu = false }) {
                        DropdownMenuItem(text = { Text("JSON (to import again)") }, onClick = {
                            exportMenu = false
                            onExport(false)
                        })
                        DropdownMenuItem(text = { Text("Markdown (to read, and import again)") }, onClick = {
                            exportMenu = false
                            onExport(true)
                        })
                    }
                }
            }
            if (ui.looks.any { PersonalSection.AI in it.sections }) {
                Text(
                    "Looks with AI behaviour include your instructions to the assistant, also in exported files.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }
    }
}

@Composable
private fun LookRow(look: PersonalLook, current: LauncherSettings, onApply: (PersonalLook) -> Unit, onUpdate: (Long) -> Unit, onRename: (PersonalLook) -> Unit, onDelete: (Long) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val applied = remember(look, current) { PersonalLooks.apply(look, current) }
    val inUse = remember(current, applied) { PersonalSections.differences(current, applied).isEmpty() }
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        AiLauncherTheme(applied) { LookPreview(Modifier.width(52.dp)) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(look.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                look.sections.joinToString(" · ") { it.label } + " · " + DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(look.savedAtMillis)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (inUse) {
                Text("In use now", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
        }
        TextButton(onClick = { onApply(look) }) { Text("Apply") }
        Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "More for ${look.name}") }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Update with current settings") }, onClick = {
                    menu = false
                    onUpdate(look.id)
                })
                DropdownMenuItem(text = { Text("Rename") }, onClick = {
                    menu = false
                    onRename(look)
                })
                DropdownMenuItem(text = { Text("Delete") }, onClick = {
                    menu = false
                    onDelete(look.id)
                })
            }
        }
    }
}

@Composable
private fun SectionChecks(available: Set<PersonalSection>, chosen: Set<PersonalSection>, onChange: (Set<PersonalSection>) -> Unit, note: (PersonalSection) -> String? = { null }) {
    Column {
        available.forEach { section ->
            val checked = section in chosen
            Row(
                Modifier
                    .fillMaxWidth()
                    .toggleable(value = checked, role = Role.Checkbox) { onChange(if (it) chosen + section else chosen - section) }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = checked, onCheckedChange = null)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(section.label, style = MaterialTheme.typography.bodyLarge)
                    note(section)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
    }
}

@Composable
private fun SaveLookDialog(suggestedName: String, onDismiss: () -> Unit, onSave: (String, Set<PersonalSection>) -> Unit) {
    var name by rememberSaveable { mutableStateOf(suggestedName) }
    // The assistant's instructions are personal, so AI behaviour is left out unless chosen.
    var sections by remember { mutableStateOf(PersonalSections.ALL - PersonalSection.AI) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Save as a look") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(PersonalLooks.MAX_NAME) },
                    label = { Text("Name") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                Text("What it keeps", style = MaterialTheme.typography.titleSmall)
                SectionChecks(PersonalSections.ALL, sections, { sections = it }) { if (it == PersonalSection.AI) "Includes your instructions to the assistant" else null }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(name, sections) }, enabled = sections.isNotEmpty()) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun ApplyLookDialog(look: PersonalLook, current: LauncherSettings, onDismiss: () -> Unit, onApply: (Set<PersonalSection>) -> Unit) {
    var sections by remember(look) { mutableStateOf(look.sections) }
    val after = remember(look, current, sections) { PersonalLooks.apply(look, current, sections) }
    val changes = remember(current, after) { PersonalSections.differences(current, after) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Apply “${look.name}”?") },
        text = {
            Column {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        LookPreview(Modifier.width(84.dp))
                        Text("Now", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 4.dp))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        AiLauncherTheme(after) { LookPreview(Modifier.width(84.dp)) }
                        Text("With this look", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 4.dp))
                    }
                }
                Spacer(Modifier.height(12.dp))
                SectionChecks(look.sections, sections, { sections = it })
                Spacer(Modifier.height(8.dp))
                Text(
                    if (changes.isEmpty()) "Nothing would change." else "Changes: " + changes.joinToString(", ") { it.label.lowercase() } + ". You can undo it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = { onApply(sections) }, enabled = changes.isNotEmpty()) { Text("Apply") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun RenameDialog(current: String, onDismiss: () -> Unit, onRename: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename look") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(PersonalLooks.MAX_NAME) },
                label = { Text("Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = { TextButton(onClick = { onRename(name) }, enabled = name.isNotBlank()) { Text("Rename") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

// ----------------------------------------------------------------------------------- backup

@Composable
private fun BackupCard(onOpen: (PersonalLink) -> Unit) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 12.dp)) {
            CardTitle(
                Icons.Rounded.SettingsBackupRestore,
                "Backup and profiles",
                "Export everything (settings, home screen, widgets, clocks, gestures, AI settings and, if you choose, memories) " +
                    "as JSON, XML or Markdown, optionally encrypted, and import it on this or another phone.",
            )
            if (PersonalLink.BACKUP.available) {
                FilledTonalButton(onClick = { onOpen(PersonalLink.BACKUP) }, modifier = Modifier.padding(horizontal = 16.dp)) { Text(PersonalLink.BACKUP.label) }
            }
            Text(
                "Saved looks and recent changes are never in Google Drive backups. A phone-to-phone transfer brings your looks along.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
            )
        }
    }
}

private const val PREVIEW_ASPECT = 0.56f
private val PREVIEW_WIDTH = 104.dp
private const val MIN_PREVIEW_SCALE = 0.4f
private const val DATE_MIN_SCALE = 0.6f
private const val COLLAPSED_CHANGES = 3
