package com.ailauncher.presentation.system

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** A small line chart of 0..1 values, the newest on the right, with room for [capacity] points. */
@Composable
internal fun Sparkline(values: List<Float>, modifier: Modifier = Modifier, capacity: Int = SystemInfoUiState.HISTORY, color: Color = MaterialTheme.colorScheme.primary) {
    val fill = color.copy(alpha = 0.14f)
    Canvas(modifier) {
        if (values.size < 2) return@Canvas
        val step = size.width / (capacity - 1).coerceAtLeast(1)
        val start = size.width - step * (values.size - 1)
        val points = values.mapIndexed { i, v -> Offset(start + i * step, size.height * (1f - v.coerceIn(0f, 1f))) }
        val stroke = Path().apply {
            moveTo(points.first().x, points.first().y)
            points.drop(1).forEach { lineTo(it.x, it.y) }
        }
        val area = Path().apply {
            addPath(stroke)
            lineTo(points.last().x, size.height)
            lineTo(points.first().x, size.height)
            close()
        }
        drawPath(area, fill)
        drawPath(stroke, color, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
    }
}

/**
 * A chart of values over time (the battery history): a line from [startMillis] to [endMillis],
 * broken where no reading was taken for longer than [gapMillis] (the phone was off), with the
 * value range on the left and the time range below.
 */
@Composable
internal fun TimeChart(
    points: List<Pair<Long, Float>>,
    startMillis: Long,
    endMillis: Long,
    minY: Float,
    maxY: Float,
    yLabel: (Float) -> String,
    startLabel: String,
    description: String,
    modifier: Modifier = Modifier,
    gapMillis: Long = 2L * 3_600_000,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    val grid = MaterialTheme.colorScheme.outlineVariant
    val labelStyle = MaterialTheme.typography.labelSmall
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    Column(modifier.semantics { contentDescription = description }) {
        Row(Modifier.fillMaxWidth().height(120.dp)) {
            Column(Modifier.width(44.dp).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                Text(yLabel(maxY), style = labelStyle, color = labelColor)
                Text(yLabel((minY + maxY) / 2), style = labelStyle, color = labelColor)
                Text(yLabel(minY), style = labelStyle, color = labelColor)
            }
            Box(Modifier.weight(1f).fillMaxHeight().padding(vertical = 6.dp)) {
                Canvas(Modifier.fillMaxWidth().fillMaxHeight()) {
                    listOf(0f, 0.5f, 1f).forEach { f ->
                        val y = size.height * f
                        drawLine(grid, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                    }
                    val span = (endMillis - startMillis).coerceAtLeast(1L).toFloat()
                    val range = (maxY - minY).takeIf { it > 0f } ?: 1f
                    fun at(t: Long, v: Float) = Offset(
                        size.width * ((t - startMillis) / span).coerceIn(0f, 1f),
                        size.height * (1f - ((v - minY) / range).coerceIn(0f, 1f)),
                    )
                    val sorted = points.filter { it.first in startMillis..endMillis }.sortedBy { it.first }
                    val line = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                    var path: Path? = null
                    var last = Long.MIN_VALUE
                    for ((t, v) in sorted) {
                        val p = at(t, v)
                        val current = path
                        if (current != null && t - last <= gapMillis) {
                            current.lineTo(p.x, p.y)
                        } else {
                            current?.let { drawPath(it, color, style = line) }
                            path = Path().apply { moveTo(p.x, p.y) }
                        }
                        last = t
                    }
                    path?.let { drawPath(it, color, style = line) }
                    // A lone reading shows as a dot.
                    if (sorted.size == 1) drawCircle(color, 3.dp.toPx(), at(sorted[0].first, sorted[0].second))
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = 44.dp)) {
            Text(startLabel, style = labelStyle, color = labelColor, modifier = Modifier.weight(1f))
            Text("now", style = labelStyle, color = labelColor, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
        }
    }
}

/** One bar split into coloured parts (the storage categories), with no gaps. */
@Composable
internal fun StackedBar(parts: List<Pair<Float, Color>>, modifier: Modifier = Modifier) {
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Canvas(modifier.height(14.dp).fillMaxWidth()) {
        drawRect(track)
        val total = parts.sumOf { it.first.toDouble() }.toFloat().takeIf { it > 0f } ?: return@Canvas
        var x = 0f
        parts.forEach { (value, color) ->
            val w = size.width * value / total
            drawRect(color, topLeft = Offset(x, 0f), size = Size(w, size.height))
            x += w
        }
    }
}
