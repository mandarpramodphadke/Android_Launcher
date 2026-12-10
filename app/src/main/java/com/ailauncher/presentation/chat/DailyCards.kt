package com.ailauncher.presentation.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.ViewTimeline
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.ailauncher.data.packages.AppIconData
import com.ailauncher.presentation.planner.PlannerTab
import com.ailauncher.presentation.theme.LauncherTheme
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

/*
 * DAILY_ASSISTANT (1.21): the chat cards of "what should I do next?" (a timeline of the rest of
 * today), "prepare work mode" (apps, tasks, the next meeting) and the phone health check (its
 * readings). Every button does something real: open an app, the to-dos or the planner, or send a
 * request that comes back as a card asking to confirm (a focus timer).
 */

/** The focus timer the cards offer; sent as a request, so it is confirmed like any other timer. */
internal const val FOCUS_TIMER_REQUEST = "Set a timer for 25 minutes"

@Composable
internal fun TimelineCard(display: JsonObject, callbacks: ToolCardCallbacks) {
    val items = display.objects("items")
    Column(verticalArrangement = Arrangement.spacedBy(LauncherTheme.tokens.spacing.s)) {
        display.text("detail")?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        display.obj("task")?.let { task ->
            SuggestionRow(
                icon = Icons.Rounded.Lightbulb,
                title = task.text("title").orEmpty(),
                note = task.text("reason"),
            )
        }
        val facts = listOfNotNull(display.text("free")?.let { "$it free" }, display.text("routine"), display.text("missed"))
        if (facts.isNotEmpty()) {
            Text(
                facts.joinToString(" · "),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (items.isNotEmpty()) {
            HorizontalDivider()
            Text("Rest of today", style = MaterialTheme.typography.labelLarge, modifier = Modifier.semantics { heading() })
            items.forEachIndexed { i, item -> TimelineRow(item, last = i == items.lastIndex) }
        }
        CardActions(callbacks, focus = display.obj("task") != null, planner = true)
    }
}

@Composable
internal fun WorkModeCard(display: JsonObject, callbacks: ToolCardCallbacks) {
    val apps = display.objects("apps")
    val tasks = display.objects("tasks")
    Column(verticalArrangement = Arrangement.spacedBy(LauncherTheme.tokens.spacing.s)) {
        display.text("detail")?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        // What's on now (the routine step) above what comes next.
        display.obj("routine_step")?.let { TimelineRow(it, last = true) }
        display.obj("focus")?.let { TimelineRow(it, last = true) }
        if (apps.isNotEmpty()) {
            HorizontalDivider()
            Text("Work apps", style = MaterialTheme.typography.labelLarge, modifier = Modifier.semantics { heading() })
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(LauncherTheme.tokens.spacing.xs)) {
                apps.forEach { json ->
                    val app = workApp(json) ?: return@forEach
                    WorkAppButton(app, onOpen = { callbacks.onOpenApp(app) }, modifier = Modifier.weight(1f))
                }
                repeat((WORK_APP_SLOTS - apps.size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (tasks.isNotEmpty()) {
            HorizontalDivider()
            Text("Work tasks", style = MaterialTheme.typography.labelLarge, modifier = Modifier.semantics { heading() })
            tasks.forEach { task ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(6.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
                    Spacer(Modifier.width(LauncherTheme.tokens.spacing.s + LauncherTheme.tokens.spacing.xxs))
                    Text(task.text("title").orEmpty(), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    if (task.text("priority") == "high") {
                        Text("High", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
        CardActions(callbacks, focus = true, planner = false)
    }
}

@Composable
internal fun DeviceCard(display: JsonObject) {
    val rows = display.objects("rows")
    val problems = display.strings("problems")
    val tips = display.strings("tips")
    Column(verticalArrangement = Arrangement.spacedBy(LauncherTheme.tokens.spacing.xs + LauncherTheme.tokens.spacing.xxs)) {
        HorizontalDivider()
        rows.forEach { row ->
            val label = row.text("label").orEmpty()
            val value = row.text("value").orEmpty()
            Row(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "$label: $value" }) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(DEVICE_LABEL_WIDTH),
                )
                Text(value, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
            }
        }
        if (problems.isNotEmpty()) {
            HorizontalDivider()
            problems.forEach { problem ->
                Row(verticalAlignment = Alignment.Top) {
                    Icon(Icons.Rounded.WarningAmber, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(LauncherTheme.tokens.spacing.s))
                    Text(problem, style = MaterialTheme.typography.bodySmall)
                }
            }
        } else if (display.text("all_good") == "true") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CheckCircle, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(LauncherTheme.tokens.spacing.s))
                Text("Nothing in these readings is slowing the phone down.", style = MaterialTheme.typography.bodySmall)
            }
        }
        tips.forEach { tip ->
            Row(verticalAlignment = Alignment.Top) {
                Icon(Icons.Rounded.Lightbulb, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(LauncherTheme.tokens.spacing.s))
                Text(tip, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

// ------------------------------------------------------------------------------------- parts

/**
 * The buttons under a daily card: a 25-minute focus timer (sent as a chat request, so it goes through
 * the usual timer tool), to-dos and the planner. Compact padding keeps all three on one line on a phone.
 */
@Composable
private fun CardActions(callbacks: ToolCardCallbacks, focus: Boolean, planner: Boolean) {
    val spacing = LauncherTheme.tokens.spacing
    // Outlined, not tonal: a tonal fill matches the card's own colour in several themes.
    val focusPadding = PaddingValues(horizontal = spacing.m, vertical = spacing.s)
    val padding = PaddingValues(horizontal = spacing.s, vertical = spacing.s)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        if (focus) {
            OutlinedButton(
                onClick = { callbacks.onSend(FOCUS_TIMER_REQUEST) },
                contentPadding = focusPadding,
                border = BorderStroke(LauncherTheme.tokens.hairline, MaterialTheme.colorScheme.outline),
            ) {
                Icon(Icons.Rounded.Timer, null, Modifier.size(ACTION_ICON_SIZE))
                Spacer(Modifier.width(spacing.xs))
                Text("Focus 25 min", maxLines = 1)
            }
        }
        TextButton(onClick = { callbacks.onOpenPlanner(PlannerTab.TODOS) }, contentPadding = padding) {
            Icon(Icons.Rounded.Checklist, null, Modifier.size(ACTION_ICON_SIZE))
            Spacer(Modifier.width(spacing.xs))
            Text("To-dos", maxLines = 1)
        }
        if (planner) {
            TextButton(onClick = { callbacks.onOpenPlanner(PlannerTab.PLAN) }, contentPadding = padding) {
                Icon(Icons.Rounded.ViewTimeline, null, Modifier.size(ACTION_ICON_SIZE))
                Spacer(Modifier.width(spacing.xs))
                Text("Planner", maxLines = 1)
            }
        }
    }
}

/** One item of the day: time, a dot on a line, the title and where it comes from. */
@Composable
private fun TimelineRow(item: JsonObject, last: Boolean) {
    val state = item.text("state")
    val now = state == "now"
    val next = state == "next"
    val time = item.text("time").orEmpty()
    val end = item.text("end")
    val title = item.text("title").orEmpty()
    val source = item.text("source")
    val sourceLabel = sourceLabel(source)
    val accent = MaterialTheme.colorScheme.primary
    val description = listOfNotNull(
        when (state) {
            "now" -> "Now"
            "next" -> "Next"
            else -> null
        },
        if (end != null) "$time to $end" else time,
        title,
        sourceLabel,
    ).joinToString(", ")
    Row(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description }, verticalAlignment = Alignment.Top) {
        Text(
            time,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (now || next) FontWeight.SemiBold else FontWeight.Normal,
            color = if (now) accent else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.width(TIME_WIDTH).padding(top = 2.dp),
        )
        // A fixed-width dot column keeps the titles lined up whether the dot is the larger "now" dot or not.
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = LauncherTheme.tokens.spacing.s).width(DOT_COLUMN_WIDTH),
        ) {
            Box(
                Modifier
                    .padding(top = 5.dp)
                    .size(if (now) 10.dp else 8.dp)
                    .background(if (now || next) accent else MaterialTheme.colorScheme.outline, CircleShape),
            )
            if (!last) Box(Modifier.width(2.dp).height(22.dp).background(MaterialTheme.colorScheme.outlineVariant))
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (now) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(sourceIcon(source), null, Modifier.size(12.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(LauncherTheme.tokens.spacing.xs))
                Text(
                    listOfNotNull(sourceLabel, end?.let { "until $it" }, if (now) "now" else if (next) "next" else null).joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (now) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun SuggestionRow(icon: ImageVector, title: String, note: String?) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(LauncherTheme.tokens.radii.m),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(horizontal = LauncherTheme.tokens.spacing.m, vertical = LauncherTheme.tokens.spacing.s + LauncherTheme.tokens.spacing.xxs), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(LauncherTheme.tokens.spacing.s + LauncherTheme.tokens.spacing.xxs))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
}

@Composable
private fun WorkAppButton(app: UnusedAppEntry, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .widthIn(min = 48.dp)
            .clickable(onClickLabel = "Open ${app.label}", role = Role.Button, onClick = onOpen)
            .padding(vertical = LauncherTheme.tokens.spacing.xs + LauncherTheme.tokens.spacing.xxs),
    ) {
        val icon = remember(app.componentKey) { AppIconData(app.packageName, app.componentKey.substringAfter('/', ""), 0L) }
        AsyncImage(model = icon, contentDescription = null, modifier = Modifier.size(40.dp))
        Spacer(Modifier.height(LauncherTheme.tokens.spacing.xs))
        Text(app.label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private fun sourceLabel(source: String?): String? = when (source) {
    "event" -> "Calendar"
    "planner" -> "Planner"
    "routine" -> "Routine"
    "reminder" -> "Reminder"
    "alarm" -> "Alarm"
    else -> null
}

private fun sourceIcon(source: String?): ImageVector = when (source) {
    "event" -> Icons.Rounded.Event
    "planner" -> Icons.Rounded.ViewTimeline
    "routine" -> Icons.Rounded.Repeat
    "reminder" -> Icons.Rounded.NotificationsActive
    "alarm" -> Icons.Rounded.Alarm
    else -> Icons.Rounded.CalendarToday
}

private fun workApp(json: JsonObject): UnusedAppEntry? {
    val key = json.text("componentKey") ?: return null
    return UnusedAppEntry(
        componentKey = key,
        packageName = json.text("packageName") ?: key.substringBefore('/'),
        label = json.text("label") ?: key,
        lastUsedAt = null,
        sizeBytes = null,
    )
}

private val TIME_WIDTH = 64.dp
private val DOT_COLUMN_WIDTH = 10.dp
private val ACTION_ICON_SIZE = 18.dp
private val DEVICE_LABEL_WIDTH = 96.dp
private const val WORK_APP_SLOTS = 4

private fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull
private fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject
private fun JsonObject.objects(key: String): List<JsonObject> = (this[key] as? JsonArray)?.mapNotNull { runCatching { it.jsonObject }.getOrNull() }.orEmpty()
private fun JsonObject.strings(key: String): List<String> = (this[key] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.orEmpty()
