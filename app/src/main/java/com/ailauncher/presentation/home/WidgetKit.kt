package com.ailauncher.presentation.home

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Upcoming
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ailauncher.BuildConfig
import com.ailauncher.domain.dayroutine.DayView
import com.ailauncher.domain.model.ClockFace
import com.ailauncher.domain.model.ClockFamily
import com.ailauncher.domain.model.ClockZones
import com.ailauncher.domain.model.UpcomingEvent
import com.ailauncher.domain.model.WidgetDensity
import com.ailauncher.domain.system.SystemFormat
import com.ailauncher.domain.system.SystemGlance
import com.ailauncher.domain.system.SystemGlanceRules
import com.ailauncher.domain.ui.StatusLevel
import com.ailauncher.presentation.components.StatusColors
import com.ailauncher.presentation.theme.LauncherTheme
import com.ailauncher.presentation.theme.LocalLauncherStyle
import com.ailauncher.presentation.theme.StudioColors
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/*
 * WIDGET_KIT (1.20): densities for every launcher widget, and four new widgets: Clock, Battery,
 * Ask AI and Up next. Every value shown is read from the phone or the launcher's own data;
 * what the phone doesn't report is shown as "—", never guessed.
 */

/** What a widget shows at its size and in its style ([density] is never AUTO here). */
@Immutable
internal data class WidgetSpec(
    val density: WidgetDensity = WidgetDensity.STANDARD,
    val showTitle: Boolean = true,
    val showIcons: Boolean = true,
    val showGraphs: Boolean = true,
) {
    val minimal: Boolean get() = density == WidgetDensity.MINIMAL
    val compact: Boolean get() = density == WidgetDensity.COMPACT
    val expanded: Boolean get() = density == WidgetDensity.EXPANDED

    /** Titles show from Standard up, unless switched off. */
    val header: Boolean get() = showTitle && density.rank >= WidgetDensity.STANDARD.rank
}

/** The spec of the widget being drawn (the defaults are the look before 1.20). */
internal val LocalWidgetSpec = staticCompositionLocalOf { WidgetSpec() }

/** The one line a Minimal widget shows (and what TalkBack reads for it). */
internal object WidgetSummaries {
    fun todos(listName: String?, open: Int, dueToday: Int): String {
        val title = listName ?: "To-dos"
        return when {
            open == 0 -> "$title · all done"
            dueToday > 0 -> "$title · $open open · $dueToday due today"
            else -> "$title · $open open"
        }
    }

    fun system(g: SystemGlance?): String = g?.let {
        listOfNotNull(
            it.cpuPercent?.let { c -> "CPU $c%" },
            "RAM ${it.ramUsedPercent}%",
            it.batteryPercent?.let { b -> "BAT $b%${if (it.charging) "+" else ""}" },
            it.storageUsedPercent?.let { s -> "DISK $s%" },
        ).joinToString(" · ")
    } ?: "Reading the phone…"

    fun ai(a: AiGlance?): String = a?.let { "${it.modelName ?: "AI model"} · ${it.status}" } ?: "No model yet"

    fun health(g: SystemGlance?): String {
        if (g == null) return "Reading the phone…"
        val worst = SystemGlanceRules.findings(g).first()
        return when (SystemGlanceRules.overall(g)) {
            StatusLevel.PROBLEM -> "Needs attention: ${worst.text}"
            StatusLevel.WARNING -> "Worth a look: ${worst.text}"
            else -> "All good"
        }
    }

    fun routine(view: DayView?): String = when {
        view == null -> "Your daily routine"
        view.holiday != null -> "Holiday today: ${view.holiday.label}"
        view.schedule == null || view.total == 0 -> "No routine today"
        view.current != null -> "Now: ${view.current!!.step.title} · ${view.done} of ${view.total} done"
        view.next != null -> "Next: ${view.next!!.step.title} · ${view.done} of ${view.total} done"
        view.done == view.total -> "All ${view.total} steps done"
        else -> "${view.done} of ${view.total} done"
    }

    fun battery(g: SystemGlance?): String {
        if (g == null) return "Reading the battery…"
        val pct = g.batteryPercent ?: return "Battery level not reported"
        return "$pct% · ${batteryState(g)}"
    }

    fun batteryState(g: SystemGlance): String = when {
        g.charging -> "Charging"
        g.powerSaver -> "Battery saver on"
        else -> "On battery"
    }

    /** Temperature and health, leaving out what the phone doesn't report. */
    fun batteryDetails(g: SystemGlance): String = listOfNotNull(
        g.batteryTempC?.let { "%.1f °C".format(Locale.ROOT, it) },
        g.batteryHealth?.takeIf { it.isNotBlank() && !it.equals("Unknown", true) }?.let { "health $it" },
    ).joinToString(" · ").ifEmpty { "Temperature not reported" }
}

/** Questions the Ask AI widget offers; each is sent to the assistant as typed. */
private val CLOCK_SIDE_ALARM_WIDTH = 240.dp
private val BATTERY_STATE_BESIDE_WIDTH = 200.dp

internal val ASK_SUGGESTIONS = listOf("Summarize my day", "What did I miss?", "Why is my phone slow?")

/** [scale]d text sizes (WIDGET_KIT text size). */
internal fun Typography.scaled(scale: Float): Typography {
    if (scale == 1f) return this
    fun TextStyle.s() = copy(fontSize = fontSize * scale, lineHeight = if (lineHeight.isSp) lineHeight * scale else lineHeight)
    return copy(
        displayLarge = displayLarge.s(), displayMedium = displayMedium.s(), displaySmall = displaySmall.s(),
        headlineLarge = headlineLarge.s(), headlineMedium = headlineMedium.s(), headlineSmall = headlineSmall.s(),
        titleLarge = titleLarge.s(), titleMedium = titleMedium.s(), titleSmall = titleSmall.s(),
        bodyLarge = bodyLarge.s(), bodyMedium = bodyMedium.s(), bodySmall = bodySmall.s(),
        labelLarge = labelLarge.s(), labelMedium = labelMedium.s(), labelSmall = labelSmall.s(),
    )
}

/** The chosen accent, moved until it stands out on [ground] (3:1, as for icons and large text). */
internal fun widgetAccent(rgb: Int, ground: Color): Color = StudioColors.readable(Color(0xFF000000 or rgb.toLong()), ground, 3.0)

/** A Minimal widget: an icon and one line. */
@Composable
internal fun MinimalLine(icon: ImageVector?, text: String, color: Color = MaterialTheme.colorScheme.onSurface) {
    val spec = LocalWidgetSpec.current
    Row(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null && spec.showIcons) {
            Icon(icon, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.titleSmall, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun ClockKitWidget(now: ZonedDateTime, use24Hour: Boolean, upcoming: UpcomingEvent?) {
    val spec = LocalWidgetSpec.current
    val locale = LocalConfiguration.current.locales[0]
    val time = now.format(DateTimeFormatter.ofPattern(if (use24Hour) "HH:mm" else "h:mm", locale))
    val amPm = if (use24Hour) null else now.format(DateTimeFormatter.ofPattern("a", locale))
    val date = now.format(DateTimeFormatter.ofPattern(if (spec.expanded) "EEEE d MMMM" else "EEE d MMM", locale))
    val next = agendaItems(null, null, upcoming, 0, 0, now, use24Hour, locale).firstOrNull { it.target == AgendaTarget.CLOCK }
    // CLOCK_STUDIO: the widget follows the studio's analog and flip faces and its second time zone.
    val studio = LocalLauncherStyle.current.takeIf { BuildConfig.CLOCK_STUDIO }
    val zone = studio?.clockDesign?.secondZone?.let { ClockZones.line(now, it, use24Hour, locale) }
    val spoken = listOfNotNull("$time${amPm?.let { " $it" } ?: ""}", date, zone, next?.let { "${it.label} ${it.text}" }).joinToString(", ")
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 6.dp).clearAndSetSemantics { contentDescription = spoken }, contentAlignment = Alignment.CenterStart) {
        val family = studio?.clockFace?.family
        if (!spec.minimal && studio != null && (family == ClockFamily.ANALOG || family == ClockFamily.FLIP)) {
            StudioClockKit(studio.clockFace, now, use24Hour, date, zone, next?.text?.takeIf { !spec.compact }, maxHeight, studio.clockDesign.accent != null)
            return@BoxWithConstraints
        }
        if (spec.minimal) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(time, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Light, maxLines = 1)
                amPm?.let { Text(" $it", style = MaterialTheme.typography.labelMedium, maxLines = 1) }
                Spacer(Modifier.width(10.dp))
                Text(date, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            return@BoxWithConstraints
        }
        val big = when (spec.density) {
            WidgetDensity.COMPACT -> MaterialTheme.typography.headlineLarge
            WidgetDensity.EXPANDED -> MaterialTheme.typography.displayMedium
            else -> MaterialTheme.typography.displaySmall
        }
        // One row: the next alarm or reminder sits beside the time where there is room.
        if (spec.compact && next != null && maxWidth >= CLOCK_SIDE_ALARM_WIDTH) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(time, style = big, fontWeight = FontWeight.Light, maxLines = 1)
                        amPm?.let { Text(" $it", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(bottom = 4.dp), maxLines = 1) }
                    }
                    Text(date, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (spec.showIcons) {
                            Icon(Icons.Rounded.Alarm, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(next.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, maxLines = 1)
                    }
                    Text(next.text, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End)
                }
            }
            return@BoxWithConstraints
        }
        Column {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(time, style = big, fontWeight = FontWeight.Light, maxLines = 1)
                amPm?.let { Text(" $it", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(bottom = 4.dp), maxLines = 1) }
            }
            Text(date, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            if (!spec.compact && zone != null) {
                Text(zone, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (!spec.compact && next != null) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                    if (spec.showIcons) {
                        Icon(Icons.Rounded.Alarm, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(next.text, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** CLOCK_STUDIO: the Clock widget with the studio's dial or flip cards, sized to the widget. */
@Composable
private fun StudioClockKit(face: ClockFace, now: ZonedDateTime, use24Hour: Boolean, date: String, zone: String?, next: String?, room: Dp, accentCards: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val ink = ClockInk(
        digits = scheme.onSurface,
        content = scheme.onSurface,
        secondary = scheme.onSurfaceVariant,
        accent = scheme.primary,
        accent2 = scheme.primary,
        onAccent = scheme.onPrimary,
        backing = scheme.surfaceContainerHighest,
        shadow = null,
        themeBrush = false,
    )
    val locale = LocalConfiguration.current.locales[0]
    val side = (room - 4.dp).coerceIn(40.dp, 128.dp)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (face.family == ClockFamily.FLIP) {
            val height = side.coerceAtMost(72.dp)
            val cardSize = Size(height.value * 0.82f, height.value)
            val digits = TextStyle(fontSize = (height.value * 0.6f).sp, lineHeight = (height.value * 0.6f).sp, fontWeight = FontWeight.Bold, color = if (accentCards) scheme.onPrimary else Color.White)
            val card = if (accentCards) scheme.primary else FlipCardColor
            val animate = LauncherTheme.tokens.motion.movement
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                FlipCard(now.format(DateTimeFormatter.ofPattern(if (use24Hour) "HH" else "hh", locale)), cardSize, digits, card, animate, sound = false)
                FlipCard(now.format(DateTimeFormatter.ofPattern("mm", locale)), cardSize, digits, card, animate, sound = false)
            }
        } else {
            StudioDial(face, now, ink, seconds = false, modifier = Modifier.size(side))
            Spacer(Modifier.width(4.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            if (face.family == ClockFamily.ANALOG) {
                Text(now.format(DateTimeFormatter.ofPattern(if (use24Hour) "HH:mm" else "h:mm a", locale)), style = MaterialTheme.typography.titleLarge, maxLines = 1)
            }
            Text(date, style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            zone?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            next?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = scheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    }
}

@Composable
internal fun BatteryWidget(glance: SystemGlance?) {
    val spec = LocalWidgetSpec.current
    if (glance == null || spec.minimal) {
        MinimalLine(Icons.Rounded.BatteryStd, WidgetSummaries.battery(glance))
        return
    }
    val pct = glance.batteryPercent
    val level = SystemGlanceRules.batteryLevel(glance)
    val icon = when {
        glance.charging -> Icons.Rounded.BatteryChargingFull
        level == StatusLevel.PROBLEM || level == StatusLevel.WARNING -> Icons.Rounded.BatteryAlert
        else -> Icons.Rounded.BatteryStd
    }
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 8.dp), contentAlignment = Alignment.CenterStart) {
        // Narrow (2 × 1): the state goes under the bar rather than being cut short beside the number.
        val beside = maxWidth >= BATTERY_STATE_BESIDE_WIDTH
        val state = WidgetSummaries.batteryState(glance)
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.Center) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (spec.showIcons) {
                    Icon(icon, null, Modifier.size(if (spec.expanded) 28.dp else 22.dp), tint = if (level == StatusLevel.GOOD || level == StatusLevel.NEUTRAL) MaterialTheme.colorScheme.primary else StatusColors.of(level))
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    pct?.let { "$it%" } ?: "—",
                    style = if (spec.expanded) MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
                if (beside) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        state,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
            }
            if (spec.showGraphs && pct != null) {
                LinearProgressIndicator(
                    progress = { pct / 100f },
                    color = StatusColors.of(level),
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    drawStopIndicator = {},
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                )
            }
            if (!beside) {
                Text(state, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
            }
            if (!spec.compact) {
                Text(
                    WidgetSummaries.batteryDetails(glance),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            if (spec.expanded) {
                val extra = listOfNotNull(glance.thermalLabel?.let { "Thermal: $it" }, "Battery saver ${if (glance.powerSaver) "on" else "off"}").joinToString(" · ")
                Text(extra, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
internal fun AskAiWidget(name: String, onAsk: (String?) -> Unit, onLongPress: () -> Unit) {
    val spec = LocalWidgetSpec.current
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 6.dp), contentAlignment = Alignment.Center) {
        // Room for a row of questions under the bar: only from Standard up, and when it fits.
        val questions = when {
            spec.minimal || spec.compact || maxHeight < 96.dp -> 0
            spec.expanded -> ASK_SUGGESTIONS.size
            else -> 2
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(if (spec.minimal) 36.dp else 44.dp)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .combinedClickable(role = Role.Button, onClickLabel = "Ask $name", onClick = { onAsk(null) }, onLongClick = onLongPress)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (spec.showIcons) {
                    Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                }
                Text(
                    if (spec.minimal) "Ask $name" else "Ask $name anything…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (questions > 0) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ASK_SUGGESTIONS.take(questions).forEach { question ->
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                                .combinedClickable(role = Role.Button, onClickLabel = "Ask: $question", onClick = { onAsk(question) }, onLongClick = onLongPress)
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                        ) {
                            Text(question, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun UpNextWidget(items: List<AgendaItem>, onOpen: (AgendaTarget) -> Unit, onLongPress: () -> Unit) {
    val spec = LocalWidgetSpec.current
    if (spec.minimal) {
        val first = items.first()
        MinimalLine(Icons.Rounded.Upcoming, "${first.label} · ${first.text}")
        return
    }
    BoxWithConstraints(Modifier.fillMaxSize().padding(start = 12.dp, end = 8.dp, top = 4.dp, bottom = 4.dp)) {
        val header = spec.header
        val rowHeight = 36.dp
        val capacity = ((maxHeight - if (header) 36.dp else 0.dp) / rowHeight).toInt().coerceIn(1, items.size)
        Column(Modifier.fillMaxSize(), verticalArrangement = if (header) Arrangement.Top else Arrangement.Center) {
            if (header) {
                Row(Modifier.fillMaxWidth().height(36.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (spec.showIcons) {
                        Icon(Icons.Rounded.Upcoming, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text("Up next", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                }
            }
            items.take(if (spec.compact) minOf(capacity, 2) else capacity).forEach { item ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(rowHeight)
                        .clip(RoundedCornerShape(12.dp))
                        .combinedClickable(onClickLabel = "Open", onClick = { onOpen(item.target) }, onLongClick = onLongPress)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        item.label.uppercase(LocalConfiguration.current.locales[0]),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        modifier = Modifier.widthIn(min = 64.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(item.text, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** A widget kind that this version doesn't offer (e.g. from a profile made with the full version). */
@Composable
internal fun UnavailableWidget(label: String) {
    MinimalLine(null, "$label isn't in this version", MaterialTheme.colorScheme.onSurfaceVariant)
}

/** The System status widget's Expanded line: what the four meters don't say. */
internal fun systemDetails(g: SystemGlance): String = listOfNotNull(
    g.batteryTempC?.let { "Battery ${it.roundToInt()} °C" },
    g.thermalLabel?.let { "Thermal: $it" },
    "${SystemFormat.bytes(g.ramFreeBytes)} memory free",
).joinToString(" · ")
