package com.ailauncher.presentation.home

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ailauncher.domain.system.SystemGlance
import com.ailauncher.domain.system.SystemGlanceRules
import com.ailauncher.domain.system.SystemFormat
import com.ailauncher.domain.ui.StatusLevel
import com.ailauncher.presentation.components.StatusColors
import kotlin.math.roundToInt

/*
 * TECH_UI (1.15): the dashboard widgets drawn by the launcher. They read the same live values as
 * System info, every few seconds and only while the home screen is on screen with one of them on
 * it. A reading the phone doesn't give is shown as "—", never guessed.
 */

/** What the AI status widget shows. */
data class AiGlance(
    val modelName: String?,
    val status: String,
    val level: StatusLevel,
    val tokensPerSecond: Float?,
    val accelerator: String?,
)

@Composable
internal fun SystemStatusWidget(glance: SystemGlance?) {
    val spec = LocalWidgetSpec.current
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 8.dp)) {
        // WIDGET_KIT: Compact chosen (or Auto in one row) shows the numbers in a row.
        val compact = spec.compact || maxHeight < 96.dp
        if (glance == null) {
            WaitingLine("Reading the phone…")
            return@BoxWithConstraints
        }
        val meters = listOf(
            Meter("CPU", glance.cpuPercent?.let { "$it%" } ?: "—", glance.cpuPercent?.div(100f), if ((glance.cpuPercent ?: 0) >= 90) StatusLevel.WARNING else StatusLevel.NEUTRAL),
            Meter("RAM", "${glance.ramUsedPercent}%", glance.ramUsedPercent / 100f, SystemGlanceRules.ramLevel(glance)),
            Meter(
                "Battery",
                glance.batteryPercent?.let { "$it%${if (glance.charging) "+" else ""}" } ?: "—",
                glance.batteryPercent?.div(100f),
                SystemGlanceRules.batteryLevel(glance),
            ),
            Meter("Storage", glance.storageFreeBytes?.let { "${SystemFormat.bytes(it)} free" } ?: "—", glance.storageUsedPercent?.div(100f), SystemGlanceRules.storageLevel(glance)),
        )
        if (compact) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                meters.forEach { CompactMeter(it) }
            }
        } else {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
                if (spec.header) WidgetTitle(Icons.Rounded.Speed, "System", null)
                meters.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) { pair.forEach { MeterView(it, Modifier.weight(1f), bar = spec.showGraphs) } }
                }
                if (spec.expanded) {
                    Text(systemDetails(glance), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
internal fun AiStatusWidget(ai: AiGlance?) {
    val spec = LocalWidgetSpec.current
    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 8.dp), verticalArrangement = Arrangement.Center) {
        if (ai == null) {
            WaitingLine("No model yet")
            return@Column
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (spec.showIcons) {
                Icon(Icons.Rounded.Memory, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
            }
            Text(ai.modelName ?: "AI model", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Dot(ai.level)
            Spacer(Modifier.width(6.dp))
            Text(ai.status, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        val parts = listOfNotNull(ai.tokensPerSecond?.let { "last reply ${(it * 10).roundToInt() / 10f} tokens/s" }, ai.accelerator?.let { if (spec.expanded) "Runs on $it" else it })
        // WIDGET_KIT Expanded: one detail per line.
        val details = if (spec.expanded) parts else listOf(parts.joinToString(" · ")).filter { it.isNotEmpty() }
        details.forEach { line ->
            Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

@Composable
internal fun DeviceHealthWidget(glance: SystemGlance?) {
    val spec = LocalWidgetSpec.current
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 8.dp)) {
        if (glance == null) {
            WaitingLine("Reading the phone…")
            return@BoxWithConstraints
        }
        val findings = SystemGlanceRules.findings(glance)
        val overall = SystemGlanceRules.overall(glance)
        val fit = ((maxHeight - if (spec.header) 28.dp else 0.dp) / 22.dp).toInt().coerceIn(1, findings.size)
        // WIDGET_KIT Compact: the headline and the worst finding.
        val lines = if (spec.compact) 1 else fit
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
            if (spec.header) WidgetTitle(
                Icons.Rounded.MonitorHeart,
                "Device health",
                when (overall) {
                    StatusLevel.PROBLEM -> "Needs attention"
                    StatusLevel.WARNING -> "Worth a look"
                    else -> "All good"
                },
                overall,
            )
            findings.take(lines).forEach { f ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.height(22.dp)) {
                    Dot(f.level)
                    Spacer(Modifier.width(8.dp))
                    Text(f.text, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

private data class Meter(val label: String, val value: String, val fraction: Float?, val level: StatusLevel)

@Composable
private fun MeterView(m: Meter, modifier: Modifier, bar: Boolean = true) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(m.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text(m.value, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
        if (bar) LinearProgressIndicator(
            progress = { (m.fraction ?: 0f).coerceIn(0f, 1f) },
            color = StatusColors.of(m.level),
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            drawStopIndicator = {},
            modifier = Modifier.fillMaxWidth().padding(top = 3.dp),
        )
    }
}

@Composable
private fun CompactMeter(m: Meter) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(m.value.substringBefore(" free"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = if (m.level == StatusLevel.PROBLEM || m.level == StatusLevel.WARNING) StatusColors.of(m.level) else MaterialTheme.colorScheme.onSurface, maxLines = 1)
        Text(m.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

@Composable
private fun WidgetTitle(icon: ImageVector, title: String, trailing: String?, level: StatusLevel? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().height(24.dp)) {
        if (LocalWidgetSpec.current.showIcons) {
            Icon(icon, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
        }
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        level?.let {
            Dot(it)
            Spacer(Modifier.width(6.dp))
        }
        trailing?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun Dot(level: StatusLevel) {
    Box(Modifier.size(8.dp).background(StatusColors.of(level), CircleShape))
}

@Composable
private fun WaitingLine(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
