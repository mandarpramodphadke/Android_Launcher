package com.ailauncher.presentation.home

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ailauncher.domain.model.BatteryDesign
import com.ailauncher.domain.model.BatteryRules
import com.ailauncher.domain.model.BatteryState
import com.ailauncher.domain.model.BatteryStyle
import com.ailauncher.domain.system.SystemGlance
import com.ailauncher.domain.ui.StatusLevel
import com.ailauncher.presentation.components.StatusColors
import com.ailauncher.presentation.theme.LauncherTheme
import java.util.Locale

/*
 * BATTERY_STUDIO (1.27): the Battery widget in the Battery Studio's style. It shows what Android
 * reports and nothing more; while charging, the charge pulses gently, only when the launcher may
 * draw effects that keep moving (not in battery saver, not at Minimal motion).
 */

/** What the battery styles draw: Android's readings, or the studio's preview values. */
@Immutable
internal data class BatteryReading(
    val percent: Int?,
    val charging: Boolean,
    val powerSaver: Boolean = false,
    val tempC: Float? = null,
    val health: String? = null,
    val plugged: String? = null,
    val voltageMv: Int? = null,
    val cycles: Int? = null,
    val timeToFullMillis: Long? = null,
) {
    companion object {
        fun of(g: SystemGlance): BatteryReading = BatteryReading(
            percent = g.batteryPercent,
            charging = g.charging,
            powerSaver = g.powerSaver,
            tempC = g.batteryTempC,
            health = g.batteryHealth?.takeIf { it.isNotBlank() && !it.equals("Unknown", ignoreCase = true) },
            plugged = g.batteryPlugged,
            voltageMv = g.batteryVoltageMv,
            cycles = g.batteryCycles,
            timeToFullMillis = g.chargeTimeLeftMillis,
        )
    }
}

/** Facts for the Dashboard style, in order, leaving out what isn't reported. */
internal fun batteryFacts(r: BatteryReading, state: BatteryState): List<Pair<String, String>> = listOfNotNull(
    "State" to state.label,
    BatteryRules.timeToFull(r.timeToFullMillis?.takeIf { r.charging })?.let { "Time" to it },
    r.plugged?.let { "Power" to it },
    r.tempC?.let { "Temperature" to "%.1f °C".format(Locale.ROOT, it) },
    r.health?.let { "Health" to it },
    r.voltageMv?.let { "Voltage" to "%.2f V".format(Locale.ROOT, it / 1000f) },
    r.cycles?.let { "Cycles" to "$it" },
    "Battery saver" to if (r.powerSaver) "On" else "Off",
)

/** The Battery widget in [design]'s style. [glance] null: still reading. */
@Composable
internal fun StudioBatteryWidget(glance: SystemGlance?, design: BatteryDesign) {
    if (design.style == BatteryStyle.CLASSIC) {
        BatteryWidget(glance)
        return
    }
    val reading = glance?.let(BatteryReading::of)
    BatteryStyleView(reading, design)
}

/** [reading] drawn in [design]'s style (also the studio's preview). */
@Composable
internal fun BatteryStyleView(reading: BatteryReading?, design: BatteryDesign) {
    val spec = LocalWidgetSpec.current
    val percent = reading?.percent
    if (reading == null || percent == null) {
        MinimalLine(Icons.Rounded.BatteryStd, if (reading == null) "Reading the battery…" else "Battery level not reported")
        return
    }
    val d = design.cleaned()
    val state = BatteryRules.state(percent, reading.charging, d)
    // Previews and screenshots keep still.
    val pulsing = BatteryRules.pulses(state, d, LauncherTheme.tokens.motion.pulses) && !LocalInspectionMode.current
    val glow = if (pulsing) {
        rememberInfiniteTransition(label = "charging").animateFloat(
            initialValue = PULSE_LOW,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(PULSE_MILLIS, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "charge",
        ).value
    } else {
        1f
    }
    val ink = batteryInk(state, d)
    val fill = ink.fill.copy(alpha = ink.fill.alpha * glow)
    val fraction = BatteryRules.fraction(percent)
    val spoken = BatteryRules.spoken(percent, state)
    val stateLine = buildList {
        add(state.label)
        if (reading.charging) BatteryRules.timeToFull(reading.timeToFullMillis)?.let(::add)
        if (!reading.charging && reading.powerSaver) add("Battery saver")
    }.joinToString(" · ")
    val style = if (spec.minimal) BatteryStyle.ICON else d.style
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .clearAndSetSemantics { contentDescription = spoken },
        contentAlignment = Alignment.CenterStart,
    ) {
        val boxWidth = maxWidth
        val boxHeight = maxHeight
        val thick = d.thickness.dp.dp
        when (style) {
            BatteryStyle.RING, BatteryStyle.DASHBOARD -> {
                val dashboard = style == BatteryStyle.DASHBOARD && boxHeight >= DASHBOARD_MIN_HEIGHT && boxWidth >= DASHBOARD_MIN_WIDTH
                val ring = (boxHeight - 4.dp).coerceIn(40.dp, if (dashboard) 112.dp else 104.dp)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(ring), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.fillMaxSize()) {
                            val stroke = thick.toPx().coerceAtMost(size.minDimension / 5f)
                            val inset = stroke / 2f
                            val arc = Size(size.width - stroke, size.height - stroke)
                            if (ink.track.alpha > 0f) drawArc(ink.track, -90f, 360f, false, Offset(inset, inset), arc, style = Stroke(stroke))
                            drawArc(fill, -90f, 360f * fraction, false, Offset(inset, inset), arc, style = Stroke(stroke, cap = StrokeCap.Round))
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (reading.charging && ring >= 64.dp) Icon(Icons.Rounded.Bolt, null, Modifier.size(ring * 0.16f), tint = ink.fill)
                            Text("$percent%", fontSize = (ring.value * 0.22f).sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                    if (dashboard) {
                        Spacer(Modifier.width(14.dp))
                        FactsGrid(batteryFacts(reading, state).take(if (spec.expanded) 8 else 6), Modifier.weight(1f))
                    } else if (boxWidth >= ring + 72.dp) {
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(state.label, style = MaterialTheme.typography.titleMedium, color = ink.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val more = listOfNotNull(
                                if (reading.charging) BatteryRules.timeToFull(reading.timeToFullMillis) else null,
                                reading.tempC?.takeIf { !spec.compact }?.let { "%.1f °C".format(Locale.ROOT, it) },
                                if (reading.powerSaver) "Battery saver on" else null,
                            )
                            more.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        }
                    }
                }
            }
            BatteryStyle.BAR -> Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.Center) {
                val barHeight = (thick * 2.6f).coerceIn(18.dp, 40.dp).coerceAtMost(boxHeight - 4.dp)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(barHeight)
                        .clip(RoundedCornerShape(50))
                        .background(ink.track),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(fraction).clip(RoundedCornerShape(50)).background(fill))
                    val onFill = fraction > BAR_TEXT_ON_FILL
                    Row(Modifier.padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (reading.charging) Icon(Icons.Rounded.Bolt, null, Modifier.size(barHeight * 0.6f), tint = if (onFill) onColor(ink.fill) else ink.fill)
                        Text(
                            "$percent%",
                            fontSize = (barHeight.value * 0.5f).coerceIn(11f, 18f).sp,
                            fontWeight = FontWeight.Bold,
                            color = if (onFill) onColor(ink.fill) else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                    }
                }
                if (boxHeight >= barHeight + 22.dp) {
                    Text(stateLine, style = MaterialTheme.typography.labelMedium, color = ink.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                }
            }
            BatteryStyle.PERCENT -> Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.Center) {
                val size = (boxHeight.value * 0.5f).coerceIn(22f, 64f)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (reading.charging) Icon(Icons.Rounded.Bolt, null, Modifier.size((size * 0.7f).dp), tint = fill)
                    Text("$percent%", fontSize = size.sp, fontWeight = FontWeight.Light, color = fill, maxLines = 1)
                }
                if (boxHeight >= (size + 26f).dp) Text(stateLine, style = MaterialTheme.typography.labelMedium, color = ink.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            BatteryStyle.VERTICAL -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                val height = (boxHeight - 4.dp).coerceIn(36.dp, 120.dp)
                VerticalBattery(fraction, fill, ink.track, thick, Modifier.height(height).width(height * 0.5f))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (reading.charging) Icon(Icons.Rounded.Bolt, null, Modifier.size(20.dp), tint = ink.fill)
                        Text("$percent%", style = if (height >= 80.dp) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                    Text(stateLine, style = MaterialTheme.typography.labelMedium, color = ink.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            BatteryStyle.ICON, BatteryStyle.CLASSIC -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                HorizontalBattery(fraction, fill, ink.track, Modifier.width(30.dp).height(15.dp))
                Spacer(Modifier.width(8.dp))
                if (reading.charging) Icon(Icons.Rounded.Bolt, null, Modifier.size(16.dp), tint = ink.fill)
                Text("$percent%", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
                if (boxWidth >= ICON_STATE_WIDTH) {
                    Text(" · $stateLine", style = MaterialTheme.typography.labelLarge, color = ink.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** The fill, the empty track and the state text's colours for [state]. */
@Immutable
private data class BatteryInk(val fill: Color, val track: Color, val text: Color)

@Composable
private fun batteryInk(state: BatteryState, design: BatteryDesign): BatteryInk {
    val scheme = MaterialTheme.colorScheme
    val accent = design.accent?.let { widgetAccent(it, scheme.surfaceContainer) } ?: scheme.primary
    val fill = if (!design.colorByLevel) {
        accent
    } else {
        when (state) {
            BatteryState.CHARGING, BatteryState.FULL -> StatusColors.of(StatusLevel.GOOD)
            BatteryState.LOW -> StatusColors.of(StatusLevel.WARNING)
            BatteryState.CRITICAL -> StatusColors.of(StatusLevel.PROBLEM)
            BatteryState.NORMAL -> accent
        }
    }
    val track = scheme.onSurface.copy(alpha = design.trackOpacity / 100f * TRACK_MAX_ALPHA)
    val text = when (state) {
        BatteryState.LOW, BatteryState.CRITICAL -> if (design.colorByLevel) fill else scheme.onSurfaceVariant
        else -> scheme.onSurfaceVariant
    }
    return BatteryInk(fill, track, text)
}

private fun onColor(color: Color): Color = if (color.luminance() > 0.45f) Color(0xFF111111) else Color.White

@Composable
private fun FactsGrid(facts: List<Pair<String, String>>, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        facts.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { (label, value) ->
                    Column(Modifier.weight(1f)) {
                        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(value, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** An upright battery filling from the bottom, with a cap on top. */
@Composable
private fun VerticalBattery(fraction: Float, fill: Color, track: Color, outline: Dp, modifier: Modifier) {
    val edge = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
    Canvas(modifier) {
        val cap = size.height * 0.07f
        val line = (outline.toPx() / 3f).coerceIn(1.5.dp.toPx(), 3.dp.toPx())
        val body = Size(size.width, size.height - cap)
        val radius = CornerRadius(size.width * 0.18f)
        drawRoundRect(edge, topLeft = Offset(size.width * 0.3f, 0f), size = Size(size.width * 0.4f, cap + line), cornerRadius = CornerRadius(line))
        drawRoundRect(track, topLeft = Offset(0f, cap), size = body, cornerRadius = radius)
        val gap = line * 2f
        val inner = Size(body.width - gap * 2, (body.height - gap * 2) * fraction)
        drawRoundRect(fill, topLeft = Offset(gap, size.height - gap - inner.height), size = inner, cornerRadius = CornerRadius(radius.x * 0.6f))
        drawRoundRect(edge, topLeft = Offset(0f, cap), size = body, cornerRadius = radius, style = Stroke(line))
    }
}

/** A small battery lying on its side, filled from the left. */
@Composable
private fun HorizontalBattery(fraction: Float, fill: Color, track: Color, modifier: Modifier) {
    val edge = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
    Canvas(modifier) {
        val cap = size.width * 0.08f
        val line = 1.5.dp.toPx()
        val body = Size(size.width - cap, size.height)
        val radius = CornerRadius(size.height * 0.25f)
        drawRoundRect(track, size = body, cornerRadius = radius)
        val gap = line * 1.6f
        drawRoundRect(fill, topLeft = Offset(gap, gap), size = Size((body.width - gap * 2) * fraction, body.height - gap * 2), cornerRadius = CornerRadius(radius.x * 0.6f))
        drawRoundRect(edge, size = body, cornerRadius = radius, style = Stroke(line))
        drawRoundRect(edge, topLeft = Offset(body.width, size.height * 0.3f), size = Size(cap, size.height * 0.4f), cornerRadius = CornerRadius(line))
    }
}

private const val PULSE_LOW = 0.55f
private const val PULSE_MILLIS = 1_100
private const val TRACK_MAX_ALPHA = 0.6f
private const val BAR_TEXT_ON_FILL = 0.22f
private val DASHBOARD_MIN_HEIGHT = 96.dp
private val DASHBOARD_MIN_WIDTH = 240.dp
private val ICON_STATE_WIDTH = 150.dp
