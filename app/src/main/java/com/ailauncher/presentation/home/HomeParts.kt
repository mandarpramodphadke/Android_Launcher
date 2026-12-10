package com.ailauncher.presentation.home

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ailauncher.domain.dayroutine.DayView
import com.ailauncher.domain.model.PlannerBlock
import com.ailauncher.domain.model.UpcomingEvent
import com.ailauncher.domain.system.SystemGlance
import com.ailauncher.presentation.theme.LauncherTheme
import com.ailauncher.presentation.theme.WallpaperTint
import java.time.Instant
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * DRAWER_STYLES (1.19): the parts under the clock that the Productivity and Technical layouts add.
 * Today: the routine's step now (or next), the next plan block, the next alarm or reminder and
 * open to-dos. System readout: processor, memory, battery and storage as small bars.
 */

/** Where tapping an item of the Today part goes. */
internal enum class AgendaTarget { ROUTINE, PLANNER, CLOCK, TODOS }

internal data class AgendaItem(val label: String, val text: String, val target: AgendaTarget)

/** The Today part's items, most immediate first; never empty (an invitation when nothing is planned). */
internal fun agendaItems(
    routine: DayView?,
    nextBlock: PlannerBlock?,
    upcoming: UpcomingEvent?,
    openTodos: Int,
    urgentTodos: Int,
    now: ZonedDateTime,
    use24Hour: Boolean,
    locale: Locale = Locale.getDefault(),
    /** WIDGET_KIT: also the routine step after the current one, and the routine's progress (Expanded Up next). */
    detailed: Boolean = false,
): List<AgendaItem> {
    val format = DateTimeFormatter.ofPattern(if (use24Hour) "HH:mm" else "h:mm a", locale)
    // A step that ends at midnight ends at minute 1440: shown as 00:00, not 23:00.
    fun time(minutes: Int): String = Math.floorMod(minutes, 24 * 60).let { LocalTime.of(it / 60, it % 60) }.format(format)
    return buildList {
        routine?.let { day ->
            val current = day.current
            val next = day.next
            when {
                current != null -> add(
                    AgendaItem("Now", if (current.step.durationMinutes > 0) "${current.step.title} · until ${time(current.step.endMinutes)}" else current.step.title, AgendaTarget.ROUTINE),
                )
                next != null -> add(AgendaItem("Next", "${next.step.title} · ${time(next.step.startMinutes)}", AgendaTarget.ROUTINE))
                day.total > 0 && day.done == day.total -> add(AgendaItem("Routine", if (day.total == 1) "1 step done" else "All ${day.total} steps done", AgendaTarget.ROUTINE))
            }
            if (detailed && current != null && next != null) add(AgendaItem("Next", "${next.step.title} · ${time(next.step.startMinutes)}", AgendaTarget.ROUTINE))
            if (detailed && day.total > 0 && day.done < day.total) add(AgendaItem("Routine", "${day.done} of ${day.total} steps done", AgendaTarget.ROUTINE))
        }
        nextBlock?.let { add(AgendaItem("Plan", "${it.title} · ${time(it.startMinutes)}", AgendaTarget.PLANNER)) }
        upcoming?.takeIf { it.triggerAtMillis >= now.toInstant().toEpochMilli() }?.let { event ->
            val at = Instant.ofEpochMilli(event.triggerAtMillis).atZone(now.zone)
            val label = if (event.kind == UpcomingEvent.Kind.ALARM) "Alarm" else "Reminder"
            val day = if (at.toLocalDate() == now.toLocalDate()) "" else if (at.toLocalDate() == now.toLocalDate().plusDays(1)) "tomorrow " else at.format(DateTimeFormatter.ofPattern("EEE ", locale))
            add(AgendaItem(label, "${event.title} · $day${at.format(format)}", AgendaTarget.CLOCK))
        }
        if (openTodos > 0) {
            add(AgendaItem("To-dos", "$openTodos open${if (urgentTodos > 0) " · $urgentTodos urgent" else ""}", AgendaTarget.TODOS))
        }
        if (isEmpty()) add(AgendaItem("Today", "Nothing planned yet", AgendaTarget.PLANNER))
    }
}

@Composable
internal fun AgendaStrip(items: List<AgendaItem>, tint: WallpaperTint, onOpen: (AgendaTarget) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { item ->
            Surface(
                onClick = { onOpen(item.target) },
                shape = RoundedCornerShape(LauncherTheme.tokens.radii.m),
                color = tint.chip,
                contentColor = tint.content,
                modifier = Modifier.semantics(mergeDescendants = true) {},
            ) {
                Column(Modifier.widthIn(max = 220.dp).padding(horizontal = 12.dp, vertical = 6.dp)) {
                    Text(item.label.uppercase(LocalConfiguration.current.locales[0]), style = MaterialTheme.typography.labelSmall, color = tint.secondary, maxLines = 1)
                    Text(item.text, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** One reading of the System readout: a short name, the value and a 0..1 fill (null when unknown). */
internal data class Reading(val name: String, val value: String, val fill: Float?)

internal fun readings(system: SystemGlance): List<Reading> = listOf(
    Reading("CPU", system.cpuPercent?.let { "$it%" } ?: "—", system.cpuPercent?.let { it / 100f }),
    Reading("RAM", "${system.ramUsedPercent}%", system.ramUsedPercent / 100f),
    Reading("BAT", system.batteryPercent?.let { "$it%${if (system.charging) "+" else ""}" } ?: "—", system.batteryPercent?.let { it / 100f }),
    Reading("DISK", system.storageUsedPercent?.let { "$it%" } ?: "—", system.storageUsedPercent?.let { it / 100f }),
)

@Composable
internal fun SystemReadout(system: SystemGlance?, tint: WallpaperTint, onClick: () -> Unit) {
    val spoken = system?.let { readings(it).joinToString(", ") { r -> "${r.name} ${r.value}" } } ?: "Reading the phone"
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(LauncherTheme.tokens.radii.m),
        color = tint.chip,
        contentColor = tint.content,
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "System: $spoken. Opens System info" },
    ) {
        if (system == null) {
            Text("Reading the phone…", style = MaterialTheme.typography.labelLarge, fontFamily = FontFamily.Monospace, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
            return@Surface
        }
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            readings(system).forEach { reading ->
                Column(Modifier.weight(1f)) {
                    Row {
                        Text(reading.name, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = tint.secondary, maxLines = 1)
                        Spacer(Modifier.weight(1f))
                        Text(reading.value, style = MaterialTheme.typography.labelMedium, fontFamily = FontFamily.Monospace, maxLines = 1)
                    }
                    Spacer(Modifier.height(4.dp))
                    Box(Modifier.fillMaxWidth().height(3.dp).background(tint.content.copy(alpha = 0.25f), RoundedCornerShape(50))) {
                        reading.fill?.let { fill ->
                            Box(Modifier.fillMaxWidth(fill.coerceIn(0f, 1f)).height(3.dp).background(tint.content, RoundedCornerShape(50)))
                        }
                    }
                }
            }
        }
    }
}
