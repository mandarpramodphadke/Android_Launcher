package com.ailauncher.presentation.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ailauncher.domain.dayroutine.DayRoutineRules
import com.ailauncher.domain.dayroutine.DayView
import com.ailauncher.domain.dayroutine.StepState
import com.ailauncher.domain.dayroutine.StepView
import com.ailauncher.domain.ui.StatusLevel
import com.ailauncher.presentation.components.StatusColors
import com.ailauncher.presentation.dayroutine.KindBadge
import com.ailauncher.presentation.dayroutine.accent
import com.ailauncher.presentation.theme.LocalLauncherStyle
import java.time.format.DateTimeFormatter

/*
 * DAILY_ROUTINE (1.16, timeline look 1.17): today's routine on the home screen as a simple
 * timeline — a coloured badge per step joined by a line, the time span and the name, and a round
 * tick in the step's colour. It starts at what's happening now and shows as many steps as fit.
 */

private val RowHeight = 52.dp
private val Badge = 32.dp

@Composable
internal fun DayRoutineWidget(view: DayView?, use24Hour: Boolean, callbacks: LauncherWidgetCallbacks) {
    BoxWithConstraints(Modifier.fillMaxSize().padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 8.dp)) {
        if (view == null || view.schedule == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                Text(
                    when {
                        view == null -> "Your daily routine"
                        // ROUTINE_HOLIDAYS: the routine is blank on a holiday.
                        view.holiday != null -> "Holiday today: ${view.holiday.label}. Nothing in your routine."
                        else -> "No routine today. Tap to plan one."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return@BoxWithConstraints
        }
        val compact = maxHeight < 100.dp
        val rows = ((maxHeight - 34.dp) / RowHeight).toInt().coerceAtLeast(1)
        Column(Modifier.fillMaxSize(), verticalArrangement = if (compact) Arrangement.Center else Arrangement.Top) {
            Header(view)
            if (compact) {
                val step = view.current ?: view.next ?: visibleSteps(view, 1).firstOrNull()
                step?.let { TimelineRow(it, use24Hour, callbacks, first = true, last = true) }
            } else {
                val steps = visibleSteps(view, rows)
                steps.forEachIndexed { i, step -> TimelineRow(step, use24Hour, callbacks, first = i == 0, last = i == steps.lastIndex) }
            }
        }
    }
}

@Composable
private fun Header(view: DayView) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().height(22.dp)) {
        Text(
            view.date.format(DateTimeFormatter.ofPattern("EEE d")) + " · " + view.schedule?.name,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text("${view.done}/${view.total}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    LinearProgressIndicator(
        progress = { view.fraction },
        color = if (view.total > 0 && view.done == view.total) StatusColors.of(StatusLevel.GOOD) else MaterialTheme.colorScheme.primary,
        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        drawStopIndicator = {},
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 6.dp).height(3.dp),
    )
}

/** From the step happening now (or the next, or the first missed), as many as fit. */
internal fun visibleSteps(view: DayView, rows: Int): List<StepView> {
    val start = view.steps.indexOfFirst { it.state == StepState.NOW || it.state == StepState.NEXT }
        .takeIf { it >= 0 } ?: view.steps.indexOfFirst { it.state == StepState.MISSED }.takeIf { it >= 0 } ?: 0
    return view.steps.drop(start).take(rows).ifEmpty { view.steps.takeLast(rows) }
}

@Composable
private fun TimelineRow(view: StepView, use24Hour: Boolean, callbacks: LauncherWidgetCallbacks, first: Boolean, last: Boolean) {
    val step = view.step
    val done = view.state == StepState.DONE
    val now = view.state == StepState.NOW
    val dark = LocalLauncherStyle.current.dark
    val accent = step.kind.accent(dark)
    Row(Modifier.fillMaxWidth().height(RowHeight), verticalAlignment = Alignment.CenterVertically) {
        // The badge on a line that runs through the steps.
        Box(Modifier.width(Badge).fillMaxHeight(), contentAlignment = Alignment.Center) {
            Column(Modifier.fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.width(2.dp).weight(1f).background(if (first) Color.Transparent else accent.copy(alpha = 0.6f)))
                Box(Modifier.width(2.dp).weight(1f).background(if (last) Color.Transparent else accent.copy(alpha = 0.6f)))
            }
            KindBadge(step.kind, Badge, ring = if (now) MaterialTheme.colorScheme.onSurface else null, edge = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            val span = buildString {
                append(DayRoutineRules.timeText(step.startMinutes, use24Hour))
                if (step.durationMinutes > 0) {
                    append(" – ").append(DayRoutineRules.timeText(step.endMinutes, use24Hour))
                    append(" (").append(DayRoutineRules.durationText(step.durationMinutes)).append(")")
                }
                if (now) append(" · now")
            }
            Text(span, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                step.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (now) FontWeight.Bold else FontWeight.SemiBold,
                color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        RoundTick(done, accent, step.title) { callbacks.onToggleRoutineStep(step) }
    }
}

/** A circle in the step's colour; filled with a tick when done. Large enough to hit (40 dp). */
@Composable
private fun RoundTick(done: Boolean, color: Color, title: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics {
                role = Role.Checkbox
                contentDescription = title
                stateDescription = if (done) "Done" else "Not done"
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(24.dp)
                .then(if (done) Modifier.background(color, CircleShape) else Modifier.border(2.dp, color, CircleShape)),
            contentAlignment = Alignment.Center,
        ) {
            if (done) Icon(Icons.Rounded.Check, null, Modifier.size(16.dp), tint = Color.White)
        }
    }
}
