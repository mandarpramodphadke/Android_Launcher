package com.ailauncher.presentation.home

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ailauncher.domain.model.AppInfo
import com.ailauncher.domain.model.AppsSource
import com.ailauncher.domain.model.CommandCenter
import com.ailauncher.domain.model.WidgetLibrary
import com.ailauncher.presentation.command.icon
import com.ailauncher.presentation.components.AppGridTile
import java.time.DayOfWeek
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields

/*
 * WIDGET_LIBRARY (1.27): the Date, Apps, Quick actions and Search widgets. They are launcher
 * widgets like the rest: theme-aware, resizable, styled from the widget menu, and they follow the
 * size they have (a calendar page, a week or the month; one row of icons or two, with or without
 * labels). Android's own app widgets keep working next to them.
 */

/** The Date widget: today as a calendar page, a week strip when wide and short, the month when big. */
@Composable
internal fun DateWidget(now: ZonedDateTime) {
    val spec = LocalWidgetSpec.current
    val locale = LocalConfiguration.current.locales[0]
    val spoken = now.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", locale))
    BoxWithConstraints(Modifier.fillMaxSize().clearAndSetSemantics { contentDescription = spoken }, contentAlignment = Alignment.Center) {
        val firstDay = WeekFields.of(locale).firstDayOfWeek
        val boxWidth = maxWidth
        val boxHeight = maxHeight
        val bigEnough = maxHeight >= MONTH_MIN_HEIGHT && (maxWidth >= MONTH_MIN_WIDTH || maxHeight >= MONTH_TALL || spec.expanded)
        when {
            // Minimal by choice (or one short line): the date in words. A 1 × 1 widget is Minimal
            // only for being narrow, and keeps a small calendar page.
            spec.minimal && (maxHeight < ONE_LINE || maxWidth >= NARROW) ->
                MinimalLine(Icons.Rounded.CalendarMonth, now.format(DateTimeFormatter.ofPattern("EEE d MMMM", locale)))
            bigEnough && !spec.compact && !spec.minimal -> Box(Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                MonthGrid(now, firstDay, boxWidth - 16.dp, boxHeight - 12.dp)
            }
            maxWidth >= WEEK_MIN_WIDTH && maxHeight < PAGE_MIN_HEIGHT -> Box(Modifier.padding(horizontal = 10.dp)) { WeekStrip(now, firstDay) }
            else -> CalendarPage(now, small = maxHeight < PAGE_MIN_HEIGHT || maxWidth < NARROW)
        }
    }
}

@Composable
private fun CalendarPage(now: ZonedDateTime, small: Boolean) {
    val locale = LocalConfiguration.current.locales[0]
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            now.dayOfWeek.getDisplayName(if (small) TextStyle.SHORT else TextStyle.FULL, locale).uppercase(locale),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
        )
        Text(
            now.dayOfMonth.toString(),
            fontSize = if (small) 30.sp else 54.sp,
            lineHeight = if (small) 32.sp else 56.sp,
            fontWeight = FontWeight.Light,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
        if (!small) {
            Text(
                now.format(DateTimeFormatter.ofPattern("MMMM yyyy", locale)),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun WeekStrip(now: ZonedDateTime, firstDay: DayOfWeek) {
    val locale = LocalConfiguration.current.locales[0]
    val start = now.toLocalDate().with(TemporalAdjusters.previousOrSame(firstDay))
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.padding(start = 4.dp, end = 12.dp)) {
            Text(
                now.format(DateTimeFormatter.ofPattern("EEEE", locale)),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
            )
            Text(
                now.format(DateTimeFormatter.ofPattern("d MMMM", locale)),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceBetween) {
            (0L until 7L).map { start.plusDays(it) }.forEach { day ->
                val today = day == now.toLocalDate()
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        day.dayOfWeek.getDisplayName(TextStyle.NARROW, locale),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    DayCell(day.dayOfMonth, today, 26.dp)
                }
            }
        }
    }
}

@Composable
private fun MonthGrid(now: ZonedDateTime, firstDay: DayOfWeek, width: Dp, height: Dp) {
    val locale = LocalConfiguration.current.locales[0]
    val weeks = remember(now.toLocalDate(), firstDay) { WidgetLibrary.month(now.toLocalDate(), firstDay) }
    // The header and the weekday letters take about two rows; the weeks share the rest.
    val cell = minOf(width / 7, (height - 44.dp) / weeks.size, 34.dp)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            now.format(DateTimeFormatter.ofPattern("MMMM yyyy", locale)),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, bottom = 2.dp),
            maxLines = 1,
        )
        Row(Modifier.fillMaxWidth()) {
            (0L until 7L).map { firstDay.plus(it) }.forEach { day ->
                Text(
                    day.getDisplayName(TextStyle.NARROW, locale),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        weeks.forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                week.forEach { day ->
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        if (day != null) DayCell(day, day == now.dayOfMonth, cell)
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(day: Int, today: Boolean, size: Dp) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .size(size)
            .then(if (today) Modifier.clip(CircleShape).background(scheme.primary) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            day.toString(),
            fontSize = if (size < 24.dp) 10.sp else 12.sp,
            fontWeight = if (today) FontWeight.Bold else FontWeight.Normal,
            color = if (today) scheme.onPrimary else scheme.onSurface,
            maxLines = 1,
        )
    }
}

/** The Apps widget: the favourite, most used or recent apps in one or more rows. */
@Composable
internal fun AppsWidget(source: AppsSource, apps: List<AppInfo>, onLaunch: (AppInfo, Rect) -> Unit, onLongPress: () -> Unit) {
    val spec = LocalWidgetSpec.current
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
        val labels = !spec.minimal && !spec.compact && maxHeight >= LABELLED_ROW
        val rowHeight = if (labels) LABELLED_ROW else ICON_ROW
        val columns = (maxWidth / APP_CELL).toInt().coerceIn(1, WidgetLibrary.MAX_APPS)
        val rows = if (spec.minimal) 1 else (maxHeight / rowHeight).toInt().coerceIn(1, 2)
        val shown = remember(source, apps, columns, rows) { WidgetLibrary.apps(source, apps, minOf(columns * rows, WidgetLibrary.MAX_APPS)) }
        if (shown.isEmpty()) {
            MinimalLine(
                Icons.Rounded.Apps,
                when (source) {
                    AppsSource.FAVOURITES -> "Add apps to the dock to see them here"
                    AppsSource.FREQUENT, AppsSource.RECENT -> "Apps you open show here"
                },
                MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@BoxWithConstraints
        }
        val iconSize = minOf(48.dp, rowHeight - if (labels) 30.dp else 10.dp, maxWidth / columns - 10.dp)
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
            shown.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    row.forEach { app ->
                        AppGridTile(
                            app = app,
                            onClick = { bounds -> onLaunch(app, bounds) },
                            onLongClick = onLongPress,
                            iconSize = iconSize,
                            showLabel = labels,
                            labelColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** The Quick actions widget: Android's own Internet, Bluetooth, sound, display and battery pages. */
@Composable
internal fun QuickActionsWidget(actions: List<CommandCenter.Shortcut>, onAction: (CommandCenter.Shortcut) -> Unit, onLongPress: () -> Unit) {
    val spec = LocalWidgetSpec.current
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
        val labels = !spec.minimal && !spec.compact && maxHeight >= ACTION_WITH_LABEL
        val rowHeight = if (labels) ACTION_WITH_LABEL else ACTION_BUTTON
        val rows = if (!spec.minimal && maxHeight >= rowHeight * 2 && actions.size > 3) 2 else 1
        val perRow = (maxWidth / ACTION_CELL).toInt().coerceAtLeast(1)
        val shown = actions.take(perRow * rows)
        val columns = if (rows == 2) (shown.size + 1) / 2 else shown.size
        val button = minOf(44.dp, (maxHeight / rows) - if (labels) 26.dp else 4.dp).coerceAtLeast(28.dp)
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
            shown.chunked(columns.coerceAtLeast(1)).forEach { row ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    row.forEach { action -> QuickActionButton(action, labels, button, { onAction(action) }, onLongPress, Modifier.weight(1f)) }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun QuickActionButton(action: CommandCenter.Shortcut, label: Boolean, size: Dp, onClick: () -> Unit, onLongPress: () -> Unit, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(role = Role.Button, onClickLabel = "Open ${action.label}", onClick = onClick, onLongClick = onLongPress)
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(size).clip(CircleShape).background(scheme.primary.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            Icon(action.icon, contentDescription = if (label) null else action.label, tint = scheme.primary, modifier = Modifier.size(size * 0.5f))
        }
        if (label) {
            Spacer(Modifier.height(4.dp))
            Text(action.label, style = MaterialTheme.typography.labelSmall, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** The Search widget: a bar that opens the launcher's search, ready to type. */
@Composable
internal fun SearchWidget(onSearch: () -> Unit, onLongPress: () -> Unit) {
    val spec = LocalWidgetSpec.current
    Box(Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 6.dp), contentAlignment = Alignment.Center) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(if (spec.minimal) 36.dp else 44.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .combinedClickable(role = Role.Button, onClickLabel = "Search", onClick = onSearch, onLongClick = onLongPress)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (spec.showIcons) {
                Icon(Icons.Rounded.Search, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
            }
            Text(
                if (spec.minimal || spec.compact) "Search" else "Search apps, contacts, settings…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private val MONTH_MIN_WIDTH = 220.dp
private val MONTH_MIN_HEIGHT = 170.dp
private val MONTH_TALL = 260.dp
private val ONE_LINE = 56.dp
private val NARROW = 110.dp
private val WEEK_MIN_WIDTH = 230.dp
private val PAGE_MIN_HEIGHT = 110.dp
private val APP_CELL = 60.dp
private val LABELLED_ROW = 80.dp
private val ICON_ROW = 52.dp
private val ACTION_CELL = 56.dp
private val ACTION_BUTTON = 40.dp
private val ACTION_WITH_LABEL = 66.dp
