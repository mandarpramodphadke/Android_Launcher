package com.ailauncher.presentation.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.BeachAccess
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ailauncher.domain.dayroutine.StepKind
import com.ailauncher.presentation.dayroutine.KindBadge
import com.ailauncher.presentation.theme.LauncherTheme
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

/**
 * ROUTINE_ASSISTANT (1.34): the Daily routine in chat, from manage_routine's display: each
 * schedule with its steps (the one just changed in the accent colour, today's ticks), then "Open
 * Daily routine" and, after a change, "Undo". 1.35, organizing: the question for the day's times
 * with answers to tap, what changes, and "Apply".
 */
@Composable
internal fun RoutineCard(display: JsonObject, callbacks: ToolCardCallbacks) {
    val spacing = LauncherTheme.tokens.spacing
    val sections = display.objects("schedules")
    Column(verticalArrangement = Arrangement.spacedBy(spacing.s)) {
        display.text("ask")?.let { question ->
            Text(question, style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
            FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.s), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                display.texts("replies").forEach { reply ->
                    SuggestionChip(
                        onClick = { callbacks.onSend(reply) },
                        label = { Text(reply.substringAfter(" from ", reply), maxLines = 1) },
                        modifier = Modifier.semantics { contentDescription = reply },
                    )
                }
            }
            Text(
                "Or type your times, like “6 am to 11 pm”.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // ROUTINE_HOLIDAYS (1.38): holidays (added, removed, listed, or today's).
        val holidays = display.objects("holidays")
        val holidaysTitle = display.text("holidaysTitle")
        if (holidays.isNotEmpty() || holidaysTitle != null) {
            HorizontalDivider()
            holidaysTitle?.let { Text(it, style = MaterialTheme.typography.labelLarge, modifier = Modifier.semantics { heading() }) }
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) { holidays.forEach { HolidayRow(it) } }
        }
        sections.forEachIndexed { index, section ->
            HorizontalDivider()
            if (index > 0) Spacer(Modifier.padding(top = spacing.xxs))
            RoutineSection(section)
        }
        val notes = display.texts("notes")
        if (notes.isNotEmpty()) {
            HorizontalDivider()
            Text("What changes", style = MaterialTheme.typography.labelLarge, modifier = Modifier.semantics { heading() })
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                notes.forEach { note ->
                    Text("• $note", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.s)) {
            display.text("apply")?.let { request ->
                Button(onClick = { callbacks.onSend(request) }) {
                    Icon(Icons.Rounded.Check, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(spacing.s))
                    Text("Apply")
                }
            }
            callbacks.onOpenDayRoutine?.let { open ->
                OutlinedButton(onClick = open) {
                    Icon(Icons.Rounded.Repeat, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(spacing.s))
                    Text("Open Daily routine")
                }
            }
            display.text("undo")?.let { request ->
                TextButton(onClick = { callbacks.onSend(request) }) {
                    Icon(Icons.AutoMirrored.Rounded.Undo, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(spacing.s))
                    Text("Undo")
                }
            }
        }
    }
}

@Composable
private fun HolidayRow(holiday: JsonObject) {
    val spacing = LauncherTheme.tokens.spacing
    val name = holiday.text("name").orEmpty()
    val dates = holiday.text("dates").orEmpty()
    val whenText = holiday.text("when")
    val changed = (holiday["changed"] as? JsonPrimitive)?.booleanOrNull == true
    val scheme = MaterialTheme.colorScheme
    val description = listOfNotNull(name, dates, whenText, if (changed) "just added" else null).joinToString(", ")
    Row(
        Modifier.fillMaxWidth().testTag("routine-holiday").clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(24.dp).background(scheme.tertiary, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.BeachAccess, null, Modifier.size(14.dp), tint = scheme.onTertiary)
        }
        Spacer(Modifier.width(spacing.s))
        Column(Modifier.weight(1f)) {
            Text(
                name,
                style = MaterialTheme.typography.bodyMedium,
                color = if (changed) scheme.primary else scheme.onSurface,
                fontWeight = if (changed) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOfNotNull(dates, whenText).joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun RoutineSection(section: JsonObject) {
    val spacing = LauncherTheme.tokens.spacing
    val name = section.text("name").orEmpty()
    val days = section.text("days")
    val progress = section.text("progress")
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            listOfNotNull(name, days).joinToString(" · "),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.weight(1f).semantics { heading() },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        progress?.let {
            Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    val steps = section.objects("steps")
    if (steps.isEmpty()) {
        Text("No steps yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        steps.forEach { RoutineStepRow(it) }
    }
}

@Composable
private fun RoutineStepRow(step: JsonObject) {
    val spacing = LauncherTheme.tokens.spacing
    val time = step.text("time").orEmpty()
    val title = step.text("title").orEmpty()
    val length = step.text("length")
    val state = step.text("state")
    val changed = (step["changed"] as? JsonPrimitive)?.booleanOrNull == true
    val kind = StepKind.fromName(step.text("kind"))
    val stateLabel = when (state) {
        "done" -> "done"
        "now" -> "now"
        "next" -> "next"
        "missed" -> "not ticked off"
        else -> null
    }
    val accent = MaterialTheme.colorScheme.primary
    val description = listOfNotNull(time, title, length, stateLabel, if (changed) "just changed" else null).joinToString(", ")
    Row(
        Modifier.fillMaxWidth().testTag("routine-step").clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            time,
            style = MaterialTheme.typography.labelMedium,
            color = if (changed) accent else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (changed) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.widthIn(min = 64.dp),
            maxLines = 1,
        )
        KindBadge(kind, 24.dp)
        Spacer(Modifier.width(spacing.s))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyMedium,
                color = if (changed) accent else MaterialTheme.colorScheme.onSurface,
                fontWeight = if (changed || state == "now") FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val notes = listOfNotNull(length, stateLabel.takeIf { state != "done" })
            if (notes.isNotEmpty()) {
                Text(
                    notes.joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state == "now" || state == "next") accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        if (state == "done") Icon(Icons.Rounded.CheckCircle, "Done", Modifier.size(20.dp), tint = accent)
    }
}

private fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull
private fun JsonObject.texts(key: String): List<String> = (this[key] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.orEmpty()
private fun JsonObject.objects(key: String): List<JsonObject> = (this[key] as? JsonArray)?.mapNotNull { runCatching { it.jsonObject }.getOrNull() }.orEmpty()
