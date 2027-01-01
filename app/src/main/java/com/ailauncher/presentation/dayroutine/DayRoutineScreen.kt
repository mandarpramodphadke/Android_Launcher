package com.ailauncher.presentation.dayroutine

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BeachAccess
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDateRangePickerState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ailauncher.domain.dayroutine.DayRoutineRules
import com.ailauncher.domain.dayroutine.DaySchedule
import com.ailauncher.domain.dayroutine.GridCell
import com.ailauncher.domain.dayroutine.RoutineHoliday
import com.ailauncher.domain.dayroutine.RoutineStep
import com.ailauncher.domain.dayroutine.StepKind
import com.ailauncher.domain.dayroutine.StepState
import com.ailauncher.domain.dayroutine.StepView
import com.ailauncher.domain.ui.StatusLevel
import com.ailauncher.presentation.components.CardEmphasis
import com.ailauncher.presentation.components.ConfirmationDialog
import com.ailauncher.presentation.components.EmptyState
import com.ailauncher.presentation.components.LauncherCard
import com.ailauncher.presentation.components.NoPadding
import com.ailauncher.presentation.components.StatusColors
import com.ailauncher.presentation.components.ThemedSystemBarIcons
import com.ailauncher.presentation.system.DashCard
import com.ailauncher.presentation.theme.LauncherTheme
import com.ailauncher.BuildConfig
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import kotlin.math.roundToInt

/*
 * DAILY_ROUTINE (1.16): Settings-free home of the daily routine. Today (tick steps off), History
 * (the contribution grid, streaks) and Schedules (weekdays, weekends, or any days).
 */

@Composable
fun DayRoutineScreen(initialTab: DayRoutineTab, onBack: () -> Unit, viewModel: DayRoutineViewModel = hiltViewModel()) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(initialTab) }
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) { viewModel.messages.collect { snackbar.showSnackbar(it) } }
    var editing by remember { mutableStateOf<DaySchedule?>(null) }
    var editingHoliday by remember { mutableStateOf<RoutineHoliday?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    ThemedSystemBarIcons()
    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } },
                title = { Text("Daily routine") },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        DayRoutineContent(
            ui = ui,
            tab = tab,
            padding = padding,
            actions = DayRoutineActions(
                onTab = { tab = it },
                onToggle = viewModel::toggle,
                onPick = viewModel::pick,
                onEdit = { editing = it },
                onNew = {
                    val taken = ui.schedules.flatMap { it.days }.toSet()
                    editing = DaySchedule(name = "", days = DayOfWeek.entries.toSet() - taken)
                },
                onRemind = viewModel::setRemind,
                onExamples = viewModel::addExamples,
                onClearHistory = { confirmClear = true },
                onEditHoliday = { editingHoliday = it },
                onNewHoliday = { editingHoliday = RoutineHoliday(start = ui.today.date.plusDays(1)) },
                onHolidayToday = viewModel::holidayToday,
                onEndHolidayToday = viewModel::endHolidayToday,
            ),
        )
    }
    editingHoliday?.let { holiday ->
        HolidayDialog(
            initial = holiday,
            today = ui.today.date,
            onSave = { edited -> viewModel.saveHoliday(edited).also { if (it == null) editingHoliday = null } },
            onDelete = if (holiday.id != 0L) ({ viewModel.deleteHoliday(holiday); editingHoliday = null }) else null,
            onDismiss = { editingHoliday = null },
        )
    }
    editing?.let { schedule ->
        ScheduleEditor(
            initial = schedule,
            others = ui.schedules.filter { it.id != schedule.id },
            use24Hour = ui.use24Hour,
            onSave = { edited -> viewModel.save(edited).also { if (it == null) editing = null } },
            onDelete = if (schedule.id != 0L) ({ viewModel.delete(schedule); editing = null }) else null,
            onDismiss = { editing = null },
        )
    }
    if (confirmClear) {
        ConfirmationDialog(
            title = "Clear the history?",
            text = "What you ticked off and the grid are deleted from the phone. Your schedules stay.",
            confirmLabel = "Clear",
            destructive = true,
            onConfirm = {
                confirmClear = false
                viewModel.clearHistory()
            },
            onDismiss = { confirmClear = false },
        )
    }
}

internal data class DayRoutineActions(
    val onTab: (DayRoutineTab) -> Unit = {},
    val onToggle: (RoutineStep) -> Unit = {},
    val onPick: (LocalDate?) -> Unit = {},
    val onEdit: (DaySchedule) -> Unit = {},
    val onNew: () -> Unit = {},
    val onRemind: (DaySchedule, Boolean) -> Unit = { _, _ -> },
    val onExamples: () -> Unit = {},
    val onClearHistory: () -> Unit = {},
    /** ROUTINE_HOLIDAYS. */
    val onEditHoliday: (RoutineHoliday) -> Unit = {},
    val onNewHoliday: () -> Unit = {},
    val onHolidayToday: () -> Unit = {},
    val onEndHolidayToday: () -> Unit = {},
)

@Composable
internal fun DayRoutineContent(ui: DayRoutineUi, tab: DayRoutineTab, padding: PaddingValues, actions: DayRoutineActions) {
    Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
        val tabs = DayRoutineTab.shown()
        val shown = tab.takeIf { it in tabs } ?: DayRoutineTab.TODAY
        val tabItems: @Composable () -> Unit = {
            tabs.forEach { t -> Tab(selected = t == shown, onClick = { actions.onTab(t) }, text = { Text(t.label, maxLines = 1, softWrap = false) }) }
        }
        // ROUTINE_HOLIDAYS: four tabs scroll instead of squeezing when the text is large.
        if (tabs.size > 3 && LocalDensity.current.fontScale > 1.3f) {
            PrimaryScrollableTabRow(selectedTabIndex = tabs.indexOf(shown), edgePadding = 8.dp) { tabItems() }
        } else {
            PrimaryTabRow(selectedTabIndex = tabs.indexOf(shown)) { tabItems() }
        }
        val listPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = padding.calculateBottomPadding() + 32.dp)
        when (shown) {
            DayRoutineTab.TODAY -> TodayTab(ui, listPadding, actions)
            DayRoutineTab.HISTORY -> HistoryTab(ui, listPadding, actions)
            DayRoutineTab.SCHEDULES -> SchedulesTab(ui, listPadding, actions)
            DayRoutineTab.HOLIDAYS -> HolidaysTab(ui, listPadding, actions)
        }
    }
}

// ------------------------------------------------------------------------------------- today

@Composable
private fun TodayTab(ui: DayRoutineUi, padding: PaddingValues, actions: DayRoutineActions) {
    val view = ui.today
    LazyColumn(contentPadding = padding, verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
        when {
            !ui.loaded -> Unit
            ui.schedules.isEmpty() -> item(key = "start") {
                EmptyState(
                    Icons.Rounded.EventRepeat,
                    "Plan your day once",
                    "Make a schedule for weekdays and one for weekends — wake up, gym, work, study, bed — and tick each step off as you go. No calendar needed.",
                    actionLabel = "Start from an example",
                    onAction = actions.onExamples,
                )
                TextButton(onClick = actions.onNew, modifier = Modifier.fillMaxWidth()) { Text("Or make your own") }
            }
            view.holiday != null -> item(key = "holiday") {
                EmptyState(
                    Icons.Rounded.BeachAccess,
                    "Holiday today" + if (view.holiday.name.isBlank()) "" else ": ${view.holiday.name}",
                    "Your routine is blank today: nothing to tick off and no reminders, and your streak is safe." +
                        (DayRoutineRules.whenText(view.holiday, view.date)?.takeIf { it.startsWith("now") }?.let { " The holiday lasts until ${it.removePrefix("now, until ")}." } ?: ""),
                    actionLabel = "It's not a holiday",
                    onAction = actions.onEndHolidayToday,
                )
            }
            view.schedule == null -> item(key = "free") {
                EmptyState(
                    Icons.Rounded.EventRepeat,
                    "No routine on ${DayRoutineRules.dayName(view.date.dayOfWeek)}s",
                    "Add ${DayRoutineRules.dayName(view.date.dayOfWeek)} to a schedule if you want one.",
                    actionLabel = "Schedules",
                    onAction = { actions.onTab(DayRoutineTab.SCHEDULES) },
                )
            }
            else -> {
                item(key = "summary") { TodaySummary(ui) }
                items(view.steps, key = { it.step.id }) { step -> StepRow(step, ui.use24Hour) { actions.onToggle(step.step) } }
                if (BuildConfig.ROUTINE_HOLIDAYS) {
                    item(key = "take-off") {
                        TextButton(onClick = actions.onHolidayToday) {
                            Icon(Icons.Rounded.BeachAccess, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Mark today as a holiday")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TodaySummary(ui: DayRoutineUi) {
    val view = ui.today
    DashCard(null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(view.date.format(DateTimeFormatter.ofPattern("EEEE d MMMM")), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text("${view.schedule?.name} · ${view.done} of ${view.total} done", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (ui.stats.currentStreak > 0) StreakBadge(ui.stats.currentStreak)
        }
        LinearProgressIndicator(
            progress = { view.fraction },
            color = if (view.done == view.total && view.total > 0) StatusColors.of(StatusLevel.GOOD) else MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            drawStopIndicator = {},
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
        )
        val line = when {
            view.total > 0 && view.done == view.total -> "Everything done today."
            view.current != null -> "Now: ${view.current!!.step.title}" + (view.next?.let { " · next ${it.step.title} at ${DayRoutineRules.timeText(it.step.startMinutes, ui.use24Hour)}" } ?: "")
            view.next != null -> "Next: ${view.next!!.step.title} at ${DayRoutineRules.timeText(view.next!!.step.startMinutes, ui.use24Hour)}"
            else -> "That's the day. Tick off what you did."
        }
        Text(line, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
        // ROUTINE_HOLIDAYS: a holiday coming up this week.
        ui.soonHoliday?.let { h ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                Icon(Icons.Rounded.BeachAccess, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.tertiary)
                Spacer(Modifier.width(6.dp))
                Text(
                    "${h.label} ${DayRoutineRules.whenText(h, view.date)} (${DayRoutineRules.datesText(h, view.date)})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun StreakBadge(days: Int) {
    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.LocalFireDepartment, null, Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("$days-day streak", style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun StepRow(view: StepView, use24Hour: Boolean, onToggle: () -> Unit) {
    val step = view.step
    val done = view.state == StepState.DONE
    val now = view.state == StepState.NOW
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onToggle,
        shape = RoundedCornerShape(LauncherTheme.tokens.radii.l),
        color = if (now) scheme.primaryContainer else scheme.surfaceContainerHigh,
        contentColor = if (now) scheme.onPrimaryContainer else scheme.onSurface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.width(64.dp)) {
                Text(DayRoutineRules.timeText(step.startMinutes, use24Hour), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                if (step.durationMinutes > 0) {
                    Text(DayRoutineRules.durationText(step.durationMinutes), style = MaterialTheme.typography.labelSmall, color = if (now) scheme.onPrimaryContainer else scheme.onSurfaceVariant)
                }
            }
            KindBadge(step.kind, 34.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    step.title,
                    style = MaterialTheme.typography.bodyLarge,
                    textDecoration = if (done) TextDecoration.LineThrough else null,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                stateLabel(view.state)?.let { (label, level) ->
                    Text(label, style = MaterialTheme.typography.labelMedium, color = if (now) scheme.onPrimaryContainer else StatusColors.of(level))
                }
            }
            Checkbox(checked = done, onCheckedChange = { onToggle() })
        }
    }
}

private fun stateLabel(state: StepState): Pair<String, StatusLevel>? = when (state) {
    StepState.DONE -> "Done" to StatusLevel.GOOD
    StepState.NOW -> "Now" to StatusLevel.NEUTRAL
    StepState.NEXT -> "Next" to StatusLevel.NEUTRAL
    StepState.MISSED -> "Not ticked off" to StatusLevel.WARNING
    StepState.LATER -> null
}

/** Each kind's colour (white icons on it reach 3:1). */
internal val StepKind.color: Color
    get() = Color(
        when (this) {
            StepKind.WAKE -> 0xFFD9625A
            StepKind.EXERCISE -> 0xFF557CA6
            StepKind.WORK -> 0xFF2D4A6E
            StepKind.BREAK -> 0xFF8E4A6B
            StepKind.STUDY -> 0xFF2E7D78
            StepKind.MEAL -> 0xFFB0582C
            StepKind.HOME -> 0xFF9A6A12
            StepKind.FREE -> 0xFF4C8A3B
            StepKind.BED -> 0xFF4A4A8C
            StepKind.OTHER -> 0xFF5E6B78
        },
    )

/** The kind's colour as a line or ring on the background: lifted on dark backgrounds so it shows. */
internal fun StepKind.accent(dark: Boolean): Color = if (dark) lerp(color, Color.White, 0.38f) else color

/** A round badge in the step's colour with its icon. */
@Composable
internal fun KindBadge(kind: StepKind, size: Dp, modifier: Modifier = Modifier, ring: Color? = null, edge: Color? = null) {
    Box(
        modifier
            .size(size)
            .then(if (ring != null) Modifier.border(2.dp, ring, CircleShape).padding(3.dp) else Modifier)
            .background(kind.color, CircleShape)
            .then(if (edge != null) Modifier.border(1.dp, edge, CircleShape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(kind.icon, null, Modifier.size(size * 0.5f), tint = Color.White)
    }
}

internal val StepKind.icon: ImageVector
    get() = when (this) {
        StepKind.WAKE -> Icons.Rounded.WbSunny
        StepKind.EXERCISE -> Icons.Rounded.FitnessCenter
        StepKind.WORK -> Icons.Rounded.Work
        StepKind.BREAK -> Icons.Rounded.Coffee
        StepKind.STUDY -> Icons.AutoMirrored.Rounded.MenuBook
        StepKind.MEAL -> Icons.Rounded.Restaurant
        StepKind.HOME -> Icons.Rounded.Home
        StepKind.FREE -> Icons.Rounded.SportsEsports
        StepKind.BED -> Icons.Rounded.Bedtime
        StepKind.OTHER -> Icons.Rounded.Schedule
    }

// ----------------------------------------------------------------------------------- history

@Composable
private fun HistoryTab(ui: DayRoutineUi, padding: PaddingValues, actions: DayRoutineActions) {
    LazyColumn(contentPadding = padding, verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
        item(key = "grid") {
            DashCard("Last ${DayRoutineRules.GRID_WEEKS} weeks") {
                ContributionGrid(ui.grid, ui.picked?.date, actions.onPick)
                Legend()
                ui.picked?.let { picked ->
                    val record = picked.record
                    val text = when {
                        picked.holiday != null -> "Holiday: ${picked.holiday.label}. No routine that day."
                        record == null || record.total == 0 -> "No routine that day."
                        else -> "${record.scheduleName}: ${record.done} of ${record.total} done"
                    }
                    Text(picked.date.format(DateTimeFormatter.ofPattern("EEEE d MMMM")), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp))
                    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (picked.doneTitles.isNotEmpty()) {
                        Text("✓ " + picked.doneTitles.joinToString(" · "), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp))
                    }
                }
            }
        }
        item(key = "stats") {
            val s = ui.stats
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("Current streak", "${s.currentStreak}", if (s.currentStreak == 1) "day" else "days", Modifier.weight(1f))
                StatTile("Longest streak", "${s.longestStreak}", if (s.longestStreak == 1) "day" else "days", Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("Last 30 days", s.completion?.let { "${(it * 100).roundToInt()}%" } ?: "—", "of steps done", Modifier.weight(1f))
                StatTile("Perfect days", "${s.perfectDays}", "of ${s.trackedDays} in 30 days", Modifier.weight(1f))
            }
        }
        item(key = "clear") {
            TextButton(onClick = actions.onClearHistory) { Text("Clear the history") }
        }
    }
}

@Composable
private fun StatTile(title: String, value: String, unit: String, modifier: Modifier) {
    LauncherCard(contentPadding = NoPadding, emphasis = CardEmphasis.RAISED, modifier = modifier.semantics(mergeDescendants = true) { contentDescription = "$title: $value $unit" }) {
        Column(Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Text(unit, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** GitHub-style: one square per day, a column per week, darker when more was done. */
@Composable
internal fun ContributionGrid(weeks: List<List<GridCell?>>, picked: LocalDate?, onPick: (LocalDate?) -> Unit) {
    if (weeks.isEmpty()) return
    val locale = LocalConfiguration.current.locales[0]
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val labelWidth = 28.dp
        val gap = 3.dp
        val cell: Dp = ((maxWidth - labelWidth - gap * (weeks.size - 1)) / weeks.size).coerceIn(6.dp, 16.dp)
        Column {
            // Month names above the first week of each month.
            Row(Modifier.padding(start = labelWidth)) {
                var lastMonth = -1
                weeks.forEachIndexed { i, week ->
                    val first = week.firstOrNull()?.date
                    val month = first?.monthValue ?: -1
                    Box(Modifier.width(cell + if (i < weeks.lastIndex) gap else 0.dp).height(16.dp)) {
                        if (month != lastMonth && first != null && first.dayOfMonth <= 7) {
                            // Wider than its week: the label may run over the next columns.
                            Text(
                                first.month.getDisplayName(TextStyle.SHORT, locale),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.wrapContentWidth(Alignment.Start, unbounded = true),
                            )
                        }
                    }
                    if (first != null) lastMonth = month
                }
            }
            (0 until 7).forEach { d ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = if (d < 6) gap else 0.dp)) {
                    Box(Modifier.width(labelWidth)) {
                        if (d % 2 == 0) {
                            Text(
                                DayOfWeek.MONDAY.plus(d.toLong()).getDisplayName(TextStyle.SHORT, locale),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    weeks.forEachIndexed { w, week ->
                        val c = week.getOrNull(d)
                        Box(
                            Modifier
                                .padding(end = if (w < weeks.lastIndex) gap else 0.dp)
                                .size(cell)
                                .then(if (c != null) Modifier.gridCell(c, c.date == picked, onPick) else Modifier),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Modifier.gridCell(cell: GridCell, selected: Boolean, onPick: (LocalDate?) -> Unit): Modifier {
    val shape = RoundedCornerShape(2.dp)
    val holiday = cell.holiday?.takeIf { cell.level < 0 }
    val color = if (holiday != null) holidayColor() else levelColor(cell.level)
    val r = cell.record
    val description = cell.date.format(DateTimeFormatter.ofPattern("EEE d MMM")) + ": " + when {
        holiday != null -> "holiday, ${holiday.label}"
        r == null || r.total == 0 -> "no routine"
        else -> "${r.done} of ${r.total} done"
    }
    return this
        .background(color, shape)
        .then(if (cell.level < 0 && holiday == null) Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape) else Modifier)
        .then(if (selected) Modifier.border(1.5.dp, MaterialTheme.colorScheme.onSurface, shape) else Modifier)
        .semantics { contentDescription = description }
        .clickable { onPick(cell.date) }
}

@Composable
private fun levelColor(level: Int): Color {
    val scheme = MaterialTheme.colorScheme
    return when (level) {
        -1 -> Color.Transparent
        0 -> scheme.surfaceContainerHighest
        1 -> scheme.primary.copy(alpha = 0.3f)
        2 -> scheme.primary.copy(alpha = 0.5f)
        3 -> scheme.primary.copy(alpha = 0.75f)
        else -> scheme.primary
    }
}

/** ROUTINE_HOLIDAYS: a holiday's square, apart from the levels. */
@Composable
private fun holidayColor(): Color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)

@Composable
private fun Legend() {
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
        if (BuildConfig.ROUTINE_HOLIDAYS) {
            Box(Modifier.size(11.dp).background(holidayColor(), RoundedCornerShape(2.dp)))
            Text("Holiday", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
            Spacer(Modifier.weight(1f))
        }
        Text("Less", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        (0..4).forEach { level -> Box(Modifier.padding(start = 3.dp).size(11.dp).background(levelColor(level), RoundedCornerShape(2.dp))) }
        Text("More", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
    }
}

// --------------------------------------------------------------------------------- schedules

@Composable
private fun SchedulesTab(ui: DayRoutineUi, padding: PaddingValues, actions: DayRoutineActions) {
    val free = DayOfWeek.entries.toSet() - ui.schedules.flatMap { it.days }.toSet()
    LazyColumn(contentPadding = padding, verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
        items(ui.schedules, key = { it.id }) { schedule -> ScheduleCard(schedule, ui.use24Hour, actions) }
        item(key = "add") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (free.isNotEmpty() && ui.schedules.size < DayRoutineRules.MAX_SCHEDULES) {
                    Button(onClick = actions.onNew) {
                        Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("New schedule")
                    }
                    Text(
                        "Days without a schedule: " + free.sorted().joinToString(", ") { DayRoutineRules.shortDay(it) },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (ui.schedules.isEmpty()) OutlinedButton(onClick = actions.onExamples) { Text("Start from the weekday and weekend examples") }
            }
        }
    }
}

@Composable
private fun ScheduleCard(schedule: DaySchedule, use24Hour: Boolean, actions: DayRoutineActions) {
    LauncherCard(onClick = { actions.onEdit(schedule) }, contentPadding = NoPadding) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(schedule.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("${DayRoutineRules.daysText(schedule.days)} · ${schedule.steps.size} step${if (schedule.steps.size == 1) "" else "s"}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = { actions.onEdit(schedule) }) { Text("Edit") }
            }
            schedule.steps.take(MAX_PREVIEW_STEPS).forEach { step ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                    Text(DayRoutineRules.timeText(step.startMinutes, use24Hour), style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(72.dp))
                    KindBadge(step.kind, 22.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(step.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (schedule.steps.size > MAX_PREVIEW_STEPS) {
                Text("+ ${schedule.steps.size - MAX_PREVIEW_STEPS} more", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                Text("Remind me when each step starts", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Switch(checked = schedule.remind, onCheckedChange = { actions.onRemind(schedule, it) })
            }
        }
    }
}

private const val MAX_PREVIEW_STEPS = 4

/** Full-screen editor: name, days, reminders and the steps. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ScheduleEditor(
    initial: DaySchedule,
    others: List<DaySchedule>,
    use24Hour: Boolean,
    onSave: (DaySchedule) -> String?,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    var draft by remember(initial) { mutableStateOf(initial) }
    var problem by remember { mutableStateOf<String?>(null) }
    var stepEdit by remember { mutableStateOf<Pair<Int, RoutineStep>?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    val taken = others.flatMap { o -> o.days.map { it to o.name } }.toMap()
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize()) {
                TopAppBar(
                    navigationIcon = { IconButton(onClick = onDismiss) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Cancel") } },
                    title = { Text(if (initial.id == 0L) "New schedule" else "Edit schedule") },
                    actions = { TextButton(onClick = { problem = onSave(draft.copy(steps = DayRoutineRules.sorted(draft.steps))) }) { Text("Save") } },
                )
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f)) {
                    item(key = "name") {
                        OutlinedTextField(
                            value = draft.name,
                            onValueChange = { draft = draft.copy(name = it.take(DayRoutineRules.MAX_NAME)) },
                            label = { Text("Name (e.g. Weekdays)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    item(key = "days") {
                        Text("Days", style = MaterialTheme.typography.titleSmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            DayOfWeek.entries.forEach { day ->
                                val other = taken[day]
                                FilterChip(
                                    selected = day in draft.days,
                                    onClick = { draft = draft.copy(days = if (day in draft.days) draft.days - day else draft.days + day) },
                                    enabled = other == null,
                                    label = { Text(DayRoutineRules.shortDay(day)) },
                                )
                            }
                        }
                        if (taken.isNotEmpty()) {
                            Text(
                                "Greyed-out days are in another schedule.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                            listOf("Weekdays" to DayRoutineRules.WEEKDAYS, "Weekends" to DayRoutineRules.WEEKEND, "Every day" to DayOfWeek.entries.toSet()).forEach { (label, set) ->
                                val available = set - taken.keys
                                TextButton(onClick = { draft = draft.copy(days = available) }, enabled = available.isNotEmpty()) { Text(label) }
                            }
                        }
                    }
                    item(key = "remind") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Remind me when each step starts", style = MaterialTheme.typography.bodyLarge)
                                Text("A notification with a Done button", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = draft.remind, onCheckedChange = { draft = draft.copy(remind = it) })
                        }
                    }
                    item(key = "steps-title") { Text("Steps", style = MaterialTheme.typography.titleSmall) }
                    val sorted = DayRoutineRules.sorted(draft.steps)
                    items(sorted.size, key = { i -> "step-$i-${sorted[i].id}-${sorted[i].startMinutes}-${sorted[i].title}" }) { i ->
                        val step = sorted[i]
                        Surface(
                            onClick = { stepEdit = draft.steps.indexOf(step) to step },
                            shape = RoundedCornerShape(LauncherTheme.tokens.radii.l),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(DayRoutineRules.timeText(step.startMinutes, use24Hour), style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(72.dp))
                                KindBadge(step.kind, 28.dp)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(step.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (step.durationMinutes > 0) Text(DayRoutineRules.durationText(step.durationMinutes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    item(key = "add-step") {
                        OutlinedButton(
                            onClick = {
                                val last = draft.steps.maxOfOrNull { it.endMinutes } ?: (7 * 60)
                                stepEdit = -1 to RoutineStep(title = "", startMinutes = last.coerceAtMost(DayRoutineRules.MINUTES_PER_DAY - 1))
                            },
                            enabled = draft.steps.size < DayRoutineRules.MAX_STEPS,
                        ) {
                            Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add a step")
                        }
                    }
                    problem?.let { p -> item(key = "problem") { Text(p, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) } }
                    if (onDelete != null) {
                        item(key = "delete") { TextButton(onClick = { confirmDelete = true }) { Text("Delete this schedule", color = MaterialTheme.colorScheme.error) } }
                    }
                }
            }
        }
    }
    stepEdit?.let { (index, step) ->
        StepDialog(
            initial = step,
            use24Hour = use24Hour,
            onDone = { edited ->
                draft = draft.copy(steps = if (index < 0) draft.steps + edited else draft.steps.toMutableList().also { it[index] = edited })
                stepEdit = null
            },
            onDelete = if (index >= 0) ({ draft = draft.copy(steps = draft.steps.toMutableList().also { it.removeAt(index) }); stepEdit = null }) else null,
            onDismiss = { stepEdit = null },
        )
    }
    if (confirmDelete && onDelete != null) {
        ConfirmationDialog(
            title = "Delete \"${initial.name}\"?",
            text = "Its steps go too. The history of the days you already had stays in the grid.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = {
                confirmDelete = false
                onDelete()
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

// ---------------------------------------------------------------------- holidays (1.38)

/** ROUTINE_HOLIDAYS: upcoming holidays, Add, and the past ones. */
@Composable
private fun HolidaysTab(ui: DayRoutineUi, padding: PaddingValues, actions: DayRoutineActions) {
    val today = ui.today.date
    var showPast by rememberSaveable { mutableStateOf(false) }
    LazyColumn(contentPadding = padding, verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
        if (ui.holidays.isEmpty()) {
            item(key = "empty") {
                EmptyState(
                    Icons.Rounded.BeachAccess,
                    "No holidays yet",
                    "Add your days off (a festival, leave, a trip) and your routine is blank on them: nothing to tick off, no reminders, and your streak is safe.",
                    actionLabel = "Add a holiday",
                    onAction = actions.onNewHoliday,
                )
            }
            return@LazyColumn
        }
        item(key = "intro") {
            Text(
                "On a holiday your routine is blank: nothing to tick off, no reminders, and your streak is safe. You can also tell the assistant “tomorrow is a holiday”.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item(key = "add") {
            Button(onClick = actions.onNewHoliday, enabled = ui.holidays.size < DayRoutineRules.MAX_HOLIDAYS) {
                Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add a holiday")
            }
        }
        val upcoming = ui.upcomingHolidays
        item(key = "upcoming-title") {
            Text(if (upcoming.isEmpty()) "No upcoming holidays" else "Upcoming", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp))
        }
        items(upcoming, key = { "h-${it.id}" }) { h -> HolidayRow(h, today, past = false) { actions.onEditHoliday(h) } }
        val past = ui.pastHolidays
        if (past.isNotEmpty()) {
            item(key = "past-title") {
                TextButton(onClick = { showPast = !showPast }) { Text(if (showPast) "Hide past holidays" else "Past holidays (${past.size})") }
            }
            if (showPast) items(past.take(MAX_PAST_HOLIDAYS), key = { "p-${it.id}" }) { h -> HolidayRow(h, today, past = true) { actions.onEditHoliday(h) } }
        }
    }
}

private const val MAX_PAST_HOLIDAYS = 30

@Composable
internal fun HolidayRow(holiday: RoutineHoliday, today: LocalDate, past: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val now = today in holiday
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(LauncherTheme.tokens.radii.l),
        color = if (now) scheme.tertiaryContainer else scheme.surfaceContainerHigh,
        contentColor = if (now) scheme.onTertiaryContainer else scheme.onSurface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(36.dp).background(if (past) scheme.surfaceContainerHighest else scheme.tertiary, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.BeachAccess, null, Modifier.size(20.dp), tint = if (past) scheme.onSurfaceVariant else scheme.onTertiary)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(holiday.label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val days = if (holiday.days > 1) " · ${holiday.days} days" else ""
                val whenText = DayRoutineRules.whenText(holiday, today)?.let { " · " + it.replaceFirstChar { c -> c.uppercase() } } ?: ""
                Text(
                    DayRoutineRules.datesText(holiday, today) + days + whenText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (now) scheme.onTertiaryContainer else scheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Name (optional), the days (one or several), Save; Delete for one that exists. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun HolidayDialog(
    initial: RoutineHoliday,
    today: LocalDate,
    onSave: (RoutineHoliday) -> String?,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    var draft by remember(initial) { mutableStateOf(initial) }
    var problem by remember { mutableStateOf<String?>(null) }
    var picking by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id == 0L) "New holiday" else "Edit holiday") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = draft.name,
                    onValueChange = { draft = draft.copy(name = it.take(DayRoutineRules.MAX_NAME)) },
                    label = { Text("Name (optional, e.g. Diwali)") },
                    singleLine = true,
                )
                Text("Days", style = MaterialTheme.typography.labelLarge)
                OutlinedButton(onClick = { picking = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(DayRoutineRules.datesText(draft, today) + if (draft.days > 1) " · ${draft.days} days" else "")
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Today" to today, "Tomorrow" to today.plusDays(1)).forEach { (label, day) ->
                        FilterChip(
                            selected = draft.start == day && draft.end == day,
                            onClick = { draft = draft.copy(start = day, end = day) },
                            label = { Text(label) },
                        )
                    }
                }
                Text(
                    "Your routine is blank on these days: nothing to tick off and no reminders.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                problem?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = { TextButton(onClick = { problem = onSave(draft.copy(name = draft.name.trim())) }) { Text("Save") } },
        dismissButton = {
            Row {
                onDelete?.let { TextButton(onClick = { confirmDelete = true }) { Text("Delete", color = MaterialTheme.colorScheme.error) } }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
    if (picking) {
        fun millis(day: LocalDate) = day.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        fun day(millis: Long) = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
        val state = rememberDateRangePickerState(initialSelectedStartDateMillis = millis(draft.start), initialSelectedEndDateMillis = millis(draft.end))
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(
                    enabled = state.selectedStartDateMillis != null,
                    onClick = {
                        state.selectedStartDateMillis?.let { start ->
                            val from = day(start)
                            draft = draft.copy(start = from, end = state.selectedEndDateMillis?.let(::day) ?: from)
                        }
                        picking = false
                    },
                ) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Cancel") } },
        ) {
            DateRangePicker(
                state = state,
                title = { Text("Pick one day, or the first and last day", Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp)) },
                modifier = Modifier.weight(1f),
            )
        }
    }
    if (confirmDelete && onDelete != null) {
        ConfirmationDialog(
            title = "Delete \"${initial.label}\"?",
            text = "Your routine comes back on these days.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = {
                confirmDelete = false
                onDelete()
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

private val DURATIONS = listOf(0, 15, 30, 45, 60, 90, 120, 180, 240, 300, 480)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StepDialog(initial: RoutineStep, use24Hour: Boolean, onDone: (RoutineStep) -> Unit, onDelete: (() -> Unit)?, onDismiss: () -> Unit) {
    var step by remember(initial) { mutableStateOf(initial) }
    var pickingTime by remember { mutableStateOf(false) }
    val problem = if (step.title.isBlank()) null else DayRoutineRules.stepProblem(step)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.title.isBlank()) "New step" else "Edit step") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = step.title,
                    onValueChange = { step = step.copy(title = it.take(DayRoutineRules.MAX_TITLE)) },
                    label = { Text("What (e.g. Gym)") },
                    singleLine = true,
                )
                OutlinedButton(onClick = { pickingTime = true }) { Text("Starts at ${DayRoutineRules.timeText(step.startMinutes, use24Hour)}") }
                Text("How long", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DURATIONS.forEach { d ->
                        FilterChip(selected = step.durationMinutes == d, onClick = { step = step.copy(durationMinutes = d) }, label = { Text(if (d == 0) "Just a moment" else DayRoutineRules.durationText(d)) })
                    }
                }
                Text("Kind", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StepKind.entries.forEach { kind ->
                        FilterChip(
                            selected = step.kind == kind,
                            onClick = { step = step.copy(kind = kind, title = step.title.ifBlank { kind.label }) },
                            leadingIcon = { Icon(kind.icon, null, Modifier.size(16.dp)) },
                            label = { Text(kind.label) },
                        )
                    }
                }
                problem?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = { TextButton(enabled = step.title.isNotBlank() && problem == null, onClick = { onDone(step.copy(title = step.title.trim())) }) { Text("OK") } },
        dismissButton = {
            Row {
                onDelete?.let { TextButton(onClick = it) { Text("Delete", color = MaterialTheme.colorScheme.error) } }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
    if (pickingTime) {
        val state = rememberTimePickerState(step.startMinutes / 60, step.startMinutes % 60, is24Hour = use24Hour)
        AlertDialog(
            onDismissRequest = { pickingTime = false },
            confirmButton = {
                TextButton(onClick = {
                    step = step.copy(startMinutes = state.hour * 60 + state.minute)
                    pickingTime = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickingTime = false }) { Text("Cancel") } },
            text = { TimePicker(state = state) },
        )
    }
}
