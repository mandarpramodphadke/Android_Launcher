package com.ailauncher.presentation.system

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ailauncher.domain.model.SensorDetails
import com.ailauncher.domain.system.SensorUnits
import kotlin.math.abs

/** SYSTEM_DASHBOARD: the phone's sensors, and live readings of one while the page is open. */
@Composable
internal fun SensorLabPage(system: SystemInfoUiState, padding: PaddingValues, viewModel: SensorLabViewModel = hiltViewModel()) {
    val watch by viewModel.watch.collectAsStateWithLifecycle()
    // Leaving the page ends the watch for good: coming back doesn't start the sensor again.
    DisposableEffect(viewModel) { onDispose { viewModel.stop() } }
    SensorLabContent(system.details?.sensors.orEmpty(), watch, padding, onWatch = viewModel::watch, onStop = viewModel::stop)
}

/** Stateless, for the screenshot test. */
@Composable
internal fun SensorLabContent(
    sensors: List<SensorDetails>,
    watch: SensorWatch,
    padding: PaddingValues,
    onWatch: (Int) -> Unit,
    onStop: () -> Unit,
) {
    // The sensors people look for first (motion, light, pressure…), then the rest.
    val ordered = sensors.sortedWith(compareByDescending<SensorDetails> { SensorUnits.isCommon(it.typeId) }.thenBy { it.type })
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 4.dp, bottom = padding.calculateBottomPadding() + 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        val watching = watch.sensorId?.let { id -> sensors.firstOrNull { it.id == id } }
        item(key = "live") {
            DashCard(watching?.let { "${it.type} · live" } ?: "Live readings") {
                if (watching == null) {
                    Footnote("Pick a sensor below to watch its readings. They stop when you leave this page or turn the screen off, and nothing is saved.")
                } else {
                    Text(watching.name, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val reading = watch.latest
                    if (reading == null) {
                        Footnote("Waiting for the sensor… Some only report when something changes (cover the proximity sensor, or move the phone).", Modifier.padding(top = 6.dp))
                    } else {
                        SensorUnits.describe(watching.typeId, reading.values).forEach { (label, value) -> InfoRow(label, value) }
                    }
                    if (watch.history.size >= 2) {
                        val peak = watch.history.maxOf { abs(it) }.takeIf { it > 0f } ?: 1f
                        Sparkline(watch.history.map { (it / peak).coerceIn(0f, 1f) }, Modifier.fillMaxWidth().height(64.dp).padding(top = 8.dp), capacity = 120)
                    }
                    Button(onClick = onStop, modifier = Modifier.padding(top = 8.dp)) { Text("Stop") }
                }
            }
        }
        item(key = "count") { Footnote("${sensors.size} sensors", Modifier.padding(horizontal = 8.dp)) }
        items(ordered, key = { "${it.id}-${it.name}-${it.type}" }) { sensor ->
            DashCard(null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(sensor.type, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            listOf(sensor.name, sensor.vendor).filter(String::isNotBlank).joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    when {
                        SensorUnits.needsPermission(sensor.typeId) -> Footnote("Needs a permission\nAI Launcher doesn't ask for")
                        !sensor.streams || sensor.id < 0 -> Footnote("Reports once")
                        sensor.id == watch.sensorId -> TextButton(onClick = onStop) { Text("Stop") }
                        else -> TextButton(onClick = { onWatch(sensor.id) }) { Text("Watch") }
                    }
                }
            }
        }
    }
}
