package com.ailauncher.presentation.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ailauncher.domain.dayroutine.DayRoutineRules
import com.ailauncher.domain.dayroutine.DayView
import com.ailauncher.domain.dayroutine.StepState
import com.ailauncher.domain.dayroutine.StepView
import com.ailauncher.domain.ui.StatusLevel
import com.ailauncher.presentation.components.StatusColors
import com.ailauncher.presentation.dayroutine.StateDot

/*
 * DAILY_ROUTINE (1.16): today's routine on the home screen. The header shows the schedule and
 * how much is done; the rows start at what's happening now, and each can be ticked off here.
 */
@Composable
internal fun DayRoutineWidget(view: DayView?, use24Hour: Boolean, callbacks: LauncherWidgetCallbacks) {
    BoxWithConstraints(Modifier.fillMaxSize().padding(start = 18.dp, end = 8.dp, top = 12.dp, bottom = 10.dp)) {
        if (view == null || view.schedule == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                Text(
                    if (view == null) "Your daily routine" else "No routine today. Tap to plan one.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return@BoxWithConstraints
        }
        val compact = maxHeight < 96.dp
        val rows = ((maxHeight - 40.dp) / 32.dp).toInt().coerceAtLeast(1)
        Column(Modifier.fillMaxSize(), verticalArrangement = if (compact) Arrangement.Center else Arrangement.Top) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().height(28.dp).padding(end = 10.dp)) {
                Icon(Icons.Rounded.EventRepeat, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(view.schedule.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1)
                Text("${view.done}/${view.total}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            LinearProgressIndicator(
                progress = { view.fraction },
                color = if (view.total > 0 && view.done == view.total) StatusColors.of(StatusLevel.GOOD) else MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                drawStopIndicator = {},
                modifier = Modifier.fillMaxWidth().padding(end = 10.dp, bottom = 4.dp),
            )
            if (compact) {
                val line = when {
                    view.total > 0 && view.done == view.total -> "All done today"
                    view.current != null -> "Now: ${view.current!!.step.title}"
                    view.next != null -> "Next: ${view.next!!.step.title} at ${DayRoutineRules.timeText(view.next!!.step.startMinutes, use24Hour)}"
                    else -> "Tick off what you did"
                }
                Text(line, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            } else {
                visibleSteps(view, rows).forEach { step -> WidgetStepRow(step, use24Hour, callbacks) }
            }
        }
    }
}

/** From the first step not done that isn't over (or the first missed one), as many as fit. */
internal fun visibleSteps(view: DayView, rows: Int): List<StepView> {
    val start = view.steps.indexOfFirst { it.state == StepState.NOW || it.state == StepState.NEXT }
        .takeIf { it >= 0 } ?: view.steps.indexOfFirst { it.state == StepState.MISSED }.takeIf { it >= 0 } ?: 0
    return view.steps.drop(start).take(rows).ifEmpty { view.steps.takeLast(rows) }
}

@Composable
private fun WidgetStepRow(view: StepView, use24Hour: Boolean, callbacks: LauncherWidgetCallbacks) {
    val done = view.state == StepState.DONE
    Row(Modifier.fillMaxWidth().height(32.dp), verticalAlignment = Alignment.CenterVertically) {
        StateDot(view.state)
        Spacer(Modifier.width(8.dp))
        Text(
            DayRoutineRules.timeText(view.step.startMinutes, use24Hour),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.width(if (use24Hour) 48.dp else 76.dp),
        )
        Text(
            view.step.title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (view.state == StepState.NOW) FontWeight.SemiBold else null,
            textDecoration = if (done) TextDecoration.LineThrough else null,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = { callbacks.onToggleRoutineStep(view.step) }, modifier = Modifier.size(32.dp)) {
            Icon(
                if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = if (done) "Done: ${view.step.title}" else "Tick off ${view.step.title}",
                tint = if (done) StatusColors.of(StatusLevel.GOOD) else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
