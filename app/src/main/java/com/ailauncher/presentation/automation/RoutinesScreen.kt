package com.ailauncher.presentation.automation

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ailauncher.domain.automation.AudioDeviceKind
import com.ailauncher.domain.automation.Routine
import com.ailauncher.domain.automation.RoutineAction
import com.ailauncher.domain.automation.RoutineRules
import com.ailauncher.domain.automation.RoutineRun
import com.ailauncher.domain.automation.RoutineTrigger
import com.ailauncher.domain.automation.RunOutcome
import com.ailauncher.domain.model.AppCategory
import com.ailauncher.domain.model.AppInfo
import com.ailauncher.presentation.components.ThemedSystemBarIcons
import com.ailauncher.presentation.system.CardSegments
import com.ailauncher.presentation.system.DashCard
import com.ailauncher.presentation.system.Footnote
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

/*
 * SMART_ROUTINES (1.13, full version first): the list of routines, their history, and the editor.
 */

@Composable
fun RoutinesScreen(onBack: () -> Unit, viewModel: RoutinesViewModel = hiltViewModel()) {
    val routines by viewModel.routines.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val apps by viewModel.apps.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var editing by remember { mutableStateOf<Routine?>(null) }
    var showTemplates by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(viewModel) { viewModel.messages.collect { snackbar.showSnackbar(it) } }
    BackHandler(enabled = editing != null) { editing = null }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val calendarPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    ThemedSystemBarIcons()
    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = { if (editing != null) editing = null else onBack() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                },
                title = { Text(if (editing == null) "Smart Routines" else if (editing?.id == 0L) "New routine" else "Edit routine") },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            if (editing == null) {
                ExtendedFloatingActionButton(onClick = { showTemplates = true }, icon = { Icon(Icons.Rounded.Add, null) }, text = { Text("New routine") })
            }
        },
    ) { padding ->
        val draft = editing
        if (draft == null) {
            RoutinesContent(
                routines = routines,
                history = history,
                padding = padding,
                nextRun = viewModel::nextRun,
                onToggle = viewModel::setEnabled,
                onOpen = { editing = it },
                onRun = viewModel::runNow,
                onClearHistory = viewModel::clearHistory,
            )
        } else {
            RoutineEditorContent(
                draft = draft,
                onChange = { editing = it },
                folders = folders,
                apps = apps,
                needs = viewModel.needs(draft),
                padding = padding,
                actions = RoutineEditorActions(
                    onSave = { viewModel.save(draft) { editing = null } },
                    onDelete = {
                        viewModel.delete(draft)
                        editing = null
                    },
                    onRun = { viewModel.runNow(draft) },
                    onGrantNotifications = { viewModel.notificationPermission?.let(notificationPermission::launch) },
                    onGrantDnd = viewModel::openDndAccess,
                    onGrantCalendar = { calendarPermission.launch(Manifest.permission.READ_CALENDAR) },
                ),
            )
        }
    }
    if (showTemplates) {
        TemplatePicker(
            onPick = {
                editing = it
                showTemplates = false
            },
            onDismiss = { showTemplates = false },
        )
    }
}

@Composable
internal fun RoutinesContent(
    routines: List<Routine>,
    history: List<RoutineRun>,
    padding: PaddingValues,
    nextRun: (Routine) -> ZonedDateTime?,
    onToggle: (Routine, Boolean) -> Unit,
    onOpen: (Routine) -> Unit,
    onRun: (Routine) -> Unit,
    onClearHistory: () -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 4.dp, bottom = padding.calculateBottomPadding() + 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "intro") {
            Footnote(
                "When something happens on your phone, a routine does what you chose. It runs on the phone, and asks first unless you turn that off. " +
                    "Android doesn't let apps open things from the background, so those arrive as a notification to tap.",
                Modifier.padding(horizontal = 8.dp),
            )
        }
        if (routines.isEmpty()) {
            item(key = "empty") {
                DashCard("No routines yet") {
                    Text("Tap New routine to start from an example: work time, the car, headphones, low battery, bedtime or before meetings.", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        items(routines, key = { it.id }) { routine ->
            DashCard(null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).clickable(onClickLabel = "Edit") { onOpen(routine) }) {
                        Text(routine.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(RoutineRules.preview(routine), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        val next = nextRun(routine)?.let { "Next: " + nextRunText(it) }
                        val last = routine.lastRunAt?.let { "Last run: " + shortTime(it) }
                        listOfNotNull(next, last).takeIf { it.isNotEmpty() }?.let {
                            Text(it.joinToString(" · "), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                    Switch(checked = routine.enabled, onCheckedChange = { onToggle(routine, it) })
                }
                Row(Modifier.padding(top = 4.dp)) {
                    TextButton(onClick = { onRun(routine) }) { Text("Run now") }
                    TextButton(onClick = { onOpen(routine) }) { Text("Edit") }
                }
            }
        }
        item(key = "history") {
            DashCard("History") {
                if (history.isEmpty()) {
                    Footnote("What your routines did appears here, on this phone only.")
                } else {
                    history.take(HISTORY_SHOWN).forEach { run -> HistoryRow(run) }
                    TextButton(onClick = onClearHistory) { Text("Clear history") }
                }
            }
        }
    }
}

@Composable
private fun HistoryRow(run: RoutineRun) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row {
            Text(run.routineName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Text(
                run.outcome.label,
                style = MaterialTheme.typography.labelMedium,
                color = when (run.outcome) {
                    RunOutcome.DONE -> MaterialTheme.colorScheme.primary
                    RunOutcome.FAILED -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
        Text(
            listOfNotNull(shortTime(run.atMillis), run.trigger, run.detail).joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Outside composables: the locale is read when formatting, not cached in composition. */
private fun nextRunText(at: ZonedDateTime): String = at.format(DateTimeFormatter.ofPattern("EEE HH:mm"))

private fun dayName(day: DayOfWeek): String = day.getDisplayName(TextStyle.SHORT, Locale.getDefault())

private fun shortTime(millis: Long): String =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT).format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))

private const val HISTORY_SHOWN = 30

// ------------------------------------------------------------------------------------ editor

internal data class RoutineEditorActions(
    val onSave: () -> Unit = {},
    val onDelete: () -> Unit = {},
    val onRun: () -> Unit = {},
    val onGrantNotifications: () -> Unit = {},
    val onGrantDnd: () -> Unit = {},
    val onGrantCalendar: () -> Unit = {},
)

private enum class TriggerKind(val label: String) {
    TIME("Time"),
    BATTERY("Battery low"),
    CHARGER("Charger"),
    AUDIO("Headphones, Bluetooth, car"),
    EVENT("Before a meeting"),
    APP("App opened"),
    MANUAL("Only when I run it"),
}

private fun RoutineTrigger.kind(): TriggerKind = when (this) {
    is RoutineTrigger.AtTime -> TriggerKind.TIME
    is RoutineTrigger.BatteryBelow -> TriggerKind.BATTERY
    is RoutineTrigger.Charger -> TriggerKind.CHARGER
    is RoutineTrigger.AudioDevice -> TriggerKind.AUDIO
    is RoutineTrigger.BeforeEvent -> TriggerKind.EVENT
    is RoutineTrigger.AppOpened -> TriggerKind.APP
    RoutineTrigger.Manual -> TriggerKind.MANUAL
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RoutineEditorContent(
    draft: Routine,
    onChange: (Routine) -> Unit,
    folders: List<String>,
    apps: List<AppInfo>,
    needs: RoutineNeeds,
    padding: PaddingValues,
    actions: RoutineEditorActions,
) {
    var picking by remember { mutableStateOf<Picker?>(null) }
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 4.dp, bottom = padding.calculateBottomPadding() + 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "name") {
            OutlinedTextField(
                value = draft.name,
                onValueChange = { onChange(draft.copy(name = it.take(Routine.MAX_NAME))) },
                label = { Text("Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item(key = "trigger") {
            DashCard("When") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TriggerKind.entries.forEach { kind ->
                        FilterChip(selected = draft.trigger.kind() == kind, onClick = { onChange(draft.copy(trigger = defaultTrigger(kind, apps))) }, label = { Text(kind.label) })
                    }
                }
                Spacer(Modifier.padding(4.dp))
                TriggerDetails(draft.trigger, apps, onChange = { onChange(draft.copy(trigger = it)) }, onPickApp = { picking = Picker.TRIGGER_APP })
            }
        }
        item(key = "actions") {
            DashCard("Do") {
                draft.actions.forEachIndexed { index, action ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(RoutineRules.describe(action), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        IconButton(onClick = { onChange(draft.copy(actions = draft.actions.filterIndexed { i, _ -> i != index })) }) {
                            Icon(Icons.Rounded.Close, "Remove \"${RoutineRules.describe(action)}\"")
                        }
                    }
                    HorizontalDivider()
                }
                if (draft.actions.size < Routine.MAX_ACTIONS) {
                    TextButton(onClick = { picking = Picker.ACTION }) { Text("Add an action") }
                }
            }
        }
        item(key = "ask") {
            DashCard(null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Ask first", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "A notification asks before the routine runs. Turn it off to run it straight away (opening things still needs a tap unless AI Launcher is on screen).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = draft.askFirst, onCheckedChange = { onChange(draft.copy(askFirst = it)) })
                }
            }
        }
        if (needs.notifications || needs.doNotDisturb || needs.calendar) {
            item(key = "needs") {
                DashCard("Needed for this routine") {
                    if (needs.notifications) NeedRow("Notifications are off, so it can't ask or remind you.", "Allow", actions.onGrantNotifications)
                    if (needs.doNotDisturb) NeedRow("Changing Do Not Disturb needs your permission.", "Open settings", actions.onGrantDnd)
                    if (needs.calendar) NeedRow("Calendar access, to know when your next meeting starts.", "Allow", actions.onGrantCalendar)
                }
            }
        }
        item(key = "preview") {
            DashCard("Preview") { Text(RoutineRules.preview(draft), style = MaterialTheme.typography.bodyMedium) }
        }
        item(key = "buttons") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = actions.onSave) { Text("Save") }
                if (draft.id != 0L) {
                    OutlinedButton(onClick = actions.onRun) { Text("Run now") }
                    TextButton(onClick = actions.onDelete) { Text("Delete") }
                }
            }
        }
    }
    when (picking) {
        Picker.ACTION -> ActionPicker(
            folders = folders,
            apps = apps,
            onPick = {
                onChange(draft.copy(actions = draft.actions + it))
                picking = null
            },
            onDismiss = { picking = null },
        )
        Picker.TRIGGER_APP -> AppPicker(
            apps = apps,
            onPick = { app ->
                onChange(draft.copy(trigger = RoutineTrigger.AppOpened(app.packageName, app.label)))
                picking = null
            },
            onDismiss = { picking = null },
        )
        null -> Unit
    }
}

@Composable
private fun NeedRow(text: String, button: String, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        TextButton(onClick = onClick) { Text(button) }
    }
}

private enum class Picker { ACTION, TRIGGER_APP }

private fun defaultTrigger(kind: TriggerKind, apps: List<AppInfo>): RoutineTrigger = when (kind) {
    TriggerKind.TIME -> RoutineTrigger.AtTime(9, 0, RoutineRules.WEEKDAYS)
    TriggerKind.BATTERY -> RoutineTrigger.BatteryBelow(20)
    TriggerKind.CHARGER -> RoutineTrigger.Charger(true)
    TriggerKind.AUDIO -> RoutineTrigger.AudioDevice(AudioDeviceKind.ANY)
    TriggerKind.EVENT -> RoutineTrigger.BeforeEvent(10)
    TriggerKind.APP -> apps.firstOrNull()?.let { RoutineTrigger.AppOpened(it.packageName, it.label) } ?: RoutineTrigger.Manual
    TriggerKind.MANUAL -> RoutineTrigger.Manual
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TriggerDetails(trigger: RoutineTrigger, apps: List<AppInfo>, onChange: (RoutineTrigger) -> Unit, onPickApp: () -> Unit) {
    when (trigger) {
        is RoutineTrigger.AtTime -> {
            var editTime by remember { mutableStateOf(false) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("At ${trigger.hour.toString().padStart(2, '0')}:${trigger.minute.toString().padStart(2, '0')}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = { editTime = true }) { Text("Change time") }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                DayOfWeek.entries.forEach { day ->
                    val on = trigger.days.isEmpty() || day in trigger.days
                    FilterChip(
                        selected = on,
                        onClick = {
                            val current = trigger.days.ifEmpty { DayOfWeek.entries.toSet() }
                            val next = if (day in current) current - day else current + day
                            onChange(trigger.copy(days = if (next.size == 7) emptySet() else next.ifEmpty { setOf(day) }))
                        },
                        label = { Text(dayName(day)) },
                    )
                }
            }
            if (editTime) {
                TimeDialog(trigger.hour, trigger.minute, onDone = { h, m ->
                    onChange(trigger.copy(hour = h, minute = m))
                    editTime = false
                }, onDismiss = { editTime = false })
            }
        }
        is RoutineTrigger.BatteryBelow -> {
            Text("Below ${trigger.percent}%", style = MaterialTheme.typography.titleMedium)
            val state = remember(trigger.percent) { SliderState(trigger.percent.toFloat(), 16, 5f..90f) }
            Slider(state = state, onValueChange = { state.value = it }, onValueChangeFinished = { onChange(RoutineTrigger.BatteryBelow(state.value.roundToInt())) })
            Footnote("Runs once when the level drops below this while not charging.")
        }
        is RoutineTrigger.Charger -> CardSegments(listOf(true to "Plugged in", false to "Unplugged"), trigger.connected, { onChange(RoutineTrigger.Charger(it)) })
        is RoutineTrigger.AudioDevice -> {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AudioDeviceKind.entries.forEach { kind ->
                    FilterChip(selected = trigger.kind == kind, onClick = { onChange(trigger.copy(kind = kind)) }, label = { Text(kind.label) })
                }
            }
            OutlinedTextField(
                value = trigger.nameContains.orEmpty(),
                onValueChange = { onChange(trigger.copy(nameContains = it.take(40).ifBlank { null })) },
                label = { Text("Device name contains (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Footnote("A car is recognised by car mode or a Bluetooth name such as \"Car\" or the maker's name.")
        }
        is RoutineTrigger.BeforeEvent -> {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(5, 10, 15, 30, 60).forEach { minutes ->
                    FilterChip(selected = trigger.minutes == minutes, onClick = { onChange(RoutineTrigger.BeforeEvent(minutes)) }, label = { Text("$minutes min") })
                }
            }
            Footnote("Before events in your phone's calendars that aren't all-day.")
        }
        is RoutineTrigger.AppOpened -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(trigger.label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = onPickApp, enabled = apps.isNotEmpty()) { Text("Pick app") }
            }
            Footnote("Only when you open it from AI Launcher: Android doesn't tell apps about other launches.")
        }
        RoutineTrigger.Manual -> Footnote("Runs only when you tap Run now.")
    }
}

@Composable
private fun TimeDialog(hour: Int, minute: Int, onDone: (Int, Int) -> Unit, onDismiss: () -> Unit) {
    val state = rememberTimePickerState(hour, minute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = { onDone(state.hour, state.minute) }) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        text = { TimePicker(state = state) },
    )
}

@Composable
private fun ActionPicker(folders: List<String>, apps: List<AppInfo>, onPick: (RoutineAction) -> Unit, onDismiss: () -> Unit) {
    var step by remember { mutableStateOf<String?>(null) }
    var text by remember { mutableStateOf("") }
    when (step) {
        "folder" -> ListDialog(
            if (folders.isEmpty()) "No folders yet: make one on the home screen first" else "Open which folder?",
            folders,
            { it },
            { onPick(RoutineAction.OpenFolder(it)) },
            onDismiss,
        )
        "app" -> AppPicker(apps, { onPick(RoutineAction.OpenApp(it.packageName, it.label)) }, onDismiss)
        "suggest" -> ListDialog("Suggest which apps?", AppCategory.entries, { it.displayName }, { onPick(RoutineAction.SuggestApps(it)) }, onDismiss)
        "notify" -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Remind me") },
            text = { OutlinedTextField(value = text, onValueChange = { text = it.take(200) }, label = { Text("Notification text") }) },
            confirmButton = { TextButton(enabled = text.isNotBlank(), onClick = { onPick(RoutineAction.Notify(text.trim())) }) { Text("Add") } },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        )
        else -> ListDialog(
            "Add an action",
            ACTION_CHOICES,
            { it.first },
            { (_, key) ->
                when (key) {
                    "minimal_on" -> onPick(RoutineAction.MinimalHome(true))
                    "minimal_off" -> onPick(RoutineAction.MinimalHome(false))
                    "dnd_on" -> onPick(RoutineAction.DoNotDisturb(true))
                    "dnd_off" -> onPick(RoutineAction.DoNotDisturb(false))
                    "agenda" -> onPick(RoutineAction.ShowAgenda)
                    "battery" -> onPick(RoutineAction.BatterySaverSettings)
                    else -> step = key
                }
            },
            onDismiss,
        )
    }
}

private val ACTION_CHOICES = listOf(
    "Open a folder" to "folder",
    "Open an app" to "app",
    "Suggest apps on the home screen" to "suggest",
    "Remind me with a notification" to "notify",
    "Show today's agenda" to "agenda",
    "Switch to the minimal home screen" to "minimal_on",
    "Switch back to the full home screen" to "minimal_off",
    "Turn Do Not Disturb on" to "dnd_on",
    "Turn Do Not Disturb off" to "dnd_off",
    "Open battery saver settings" to "battery",
)

@Composable
private fun AppPicker(apps: List<AppInfo>, onPick: (AppInfo) -> Unit, onDismiss: () -> Unit) =
    ListDialog("Pick an app", apps, { it.label }, onPick, onDismiss)

@Composable
private fun <T> ListDialog(title: String, items: List<T>, label: (T) -> String, onPick: (T) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items(items) { item ->
                    Text(
                        label(item),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.fillMaxWidth().clickable { onPick(item) }.padding(vertical = 12.dp),
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun TemplatePicker(onPick: (Routine) -> Unit, onDismiss: () -> Unit) {
    val choices = RoutineRules.templates() + Routine(name = "", trigger = RoutineTrigger.Manual, actions = emptyList())
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Start from") },
        text = {
            LazyColumn(Modifier.heightIn(max = 460.dp)) {
                items(choices) { template ->
                    Column(Modifier.fillMaxWidth().clickable { onPick(template) }.padding(vertical = 10.dp)) {
                        Text(template.name.ifEmpty { "A blank routine" }, style = MaterialTheme.typography.titleSmall)
                        if (template.actions.isNotEmpty()) {
                            Text(RoutineRules.preview(template), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
