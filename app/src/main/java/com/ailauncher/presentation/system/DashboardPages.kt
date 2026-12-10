package com.ailauncher.presentation.system

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.ailauncher.BuildConfig
import com.ailauncher.domain.ai.InferenceAdvice
import com.ailauncher.domain.ai.InferencePhase
import com.ailauncher.domain.model.EngineState
import com.ailauncher.domain.model.LauncherSettings
import com.ailauncher.domain.system.AiPerformance
import com.ailauncher.domain.system.BatteryHistory
import com.ailauncher.domain.system.BatterySample
import com.ailauncher.domain.system.CpuClusters
import com.ailauncher.domain.system.CpuRoles
import com.ailauncher.domain.system.InfoSection
import com.ailauncher.domain.system.MemoryPressure
import com.ailauncher.domain.system.MetricStatus
import com.ailauncher.domain.system.MetricStatuses
import com.ailauncher.domain.system.SectionKey
import com.ailauncher.domain.system.StatusLevel
import com.ailauncher.domain.system.SystemFormat
import com.ailauncher.domain.system.ThermalAdvice
import com.ailauncher.domain.system.Trend
import com.ailauncher.domain.system.Trends
import com.ailauncher.presentation.components.LauncherCard
import com.ailauncher.presentation.components.NoPadding
import com.ailauncher.presentation.theme.LauncherTheme
import com.ailauncher.presentation.theme.motionFold
import com.ailauncher.presentation.theme.motionUnfold
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** SYSTEM_DASHBOARD (1.10): the pages behind the System info cards. */
enum class DashboardPage(val title: String, val action: String) {
    CPU("Processor", "Per-core monitor"),
    GPU("Graphics", "Extensions and limits"),
    MEMORY("Memory", "Memory monitor"),
    BATTERY("Battery lab", "Battery lab"),
    THERMAL("Temperature", "Thermal monitor"),
    STORAGE("Storage analyser", "Storage analyser"),
    SENSORS("Sensor lab", "Sensor lab"),

    /** DASHBOARD_INSIGHTS: the assistant's model, speed, memory and heat. */
    AI("AI performance", "AI performance"),
    ;

    companion object {
        fun of(key: SectionKey): DashboardPage? = when (key) {
            SectionKey.CPU -> CPU
            SectionKey.GPU -> GPU
            SectionKey.MEMORY -> MEMORY
            SectionKey.BATTERY -> BATTERY
            SectionKey.THERMAL -> THERMAL
            SectionKey.STORAGE -> STORAGE
            SectionKey.SENSORS -> SENSORS
            else -> null
        }
    }
}

/** What a page can change; all no-ops in the screenshot test. */
internal class DashboardActions(
    val onRefresh: (Int) -> Unit = {},
    val onBatteryHistory: (Boolean) -> Unit = {},
    val onOverheatWarnings: (Boolean) -> Unit = {},
    /** DASHBOARD_INSIGHTS: opens another page (the AI performance page from the memory page). */
    val onOpenPage: (DashboardPage) -> Unit = {},
)

/** One dashboard page: its own top bar (Back returns to System info) and a list of cards. */
@Composable
internal fun DashboardPageContent(
    page: DashboardPage,
    state: SystemInfoUiState,
    actions: DashboardActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    listState: LazyListState = rememberLazyListState(),
) {
    BackHandler(onBack = onBack)
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back to System info") } },
                title = { Text(page.title) },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        when (page) {
            DashboardPage.STORAGE -> StorageAnalyzerPage(state, padding)
            DashboardPage.SENSORS -> SensorLabPage(state, padding)
            else -> LazyColumn(
                state = listState,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 4.dp, bottom = padding.calculateBottomPadding() + 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                when (page) {
                    DashboardPage.CPU -> cpuPage(state, actions)
                    DashboardPage.GPU -> gpuPage(state)
                    DashboardPage.MEMORY -> memoryPage(state, actions)
                    DashboardPage.AI -> aiPage(state)
                    DashboardPage.BATTERY -> batteryPage(state, actions)
                    DashboardPage.THERMAL -> thermalPage(state, actions)
                }
                item(key = "footer") { Footnote("Read on this phone only. Nothing is sent anywhere.") }
            }
        }
    }
}

// ------------------------------------------------------------------------------------- cards

@Composable
internal fun DashCard(
    title: String?,
    icon: ImageVector? = null,
    /** DASHBOARD_INSIGHTS: a status label and a trend arrow beside the title. */
    status: MetricStatus? = null,
    trend: Trend? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    LauncherCard(contentPadding = NoPadding) {
        Column(Modifier.fillMaxWidth().padding(horizontal = LauncherTheme.tokens.spacing.l, vertical = LauncherTheme.tokens.spacing.m + 2.dp)) {
            if (title != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (icon != null) {
                        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(10.dp))
                    }
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    if (status != null || trend != null) StatusAndTrend(status, trend, Modifier.padding(start = LauncherTheme.tokens.spacing.s))
                }
                Spacer(Modifier.height(10.dp))
            }
            content()
        }
    }
}

@Composable
internal fun Footnote(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier)
}

@Composable
internal fun BigValue(value: String, caption: String) {
    Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
    Text(caption, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** A title with a value on its right, and a line of details under it. */
@Composable
internal fun TwoLineRow(title: String, value: String, details: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        }
        if (details.isNotEmpty()) Text(details, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Segmented buttons that fill a card's width. */
@Composable
internal fun <T> CardSegments(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, checkMark: Boolean = true) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (value, label) ->
            SegmentedButton(
                selected = value == selected,
                onClick = { onSelect(value) },
                shape = SegmentedButtonDefaults.itemShape(index, options.size),
                // Four or more labels only fit without the check mark.
                icon = { if (checkMark) SegmentedButtonDefaults.Icon(value == selected) },
            ) { Text(label, maxLines = 1, style = if (options.size >= 4) MaterialTheme.typography.labelMedium else LocalTextStyle.current) }
        }
    }
}

/** A switch row inside a card; the whole row toggles. */
@Composable
internal fun CardSwitch(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(value = checked, role = Role.Switch, onValueChange = onChange).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

private fun LazyListScope.sectionRows(state: SystemInfoUiState, key: SectionKey, title: String? = null, status: MetricStatus? = null) {
    val section: InfoSection = state.sections.firstOrNull { it.key == key } ?: return
    item(key = "rows-$key") {
        DashCard(title ?: section.title, status = status) {
            // DASHBOARD_INSIGHTS: long lists of details open on request.
            if (BuildConfig.DASHBOARD_INSIGHTS && section.rows.size > DETAIL_ROWS + 1) {
                ExpandableRows(section.rows, key.name)
            } else {
                section.rows.forEach { (label, value) -> InfoRow(label, value) }
            }
        }
    }
}

/** The first [DETAIL_ROWS] rows, then the rest behind "Show all". */
@Composable
private fun ColumnScope.ExpandableRows(rows: List<Pair<String, String>>, saveKey: String) {
    var open by rememberSaveable(saveKey) { mutableStateOf(false) }
    rows.take(DETAIL_ROWS).forEach { (label, value) -> InfoRow(label, value) }
    AnimatedVisibility(open, enter = motionUnfold(), exit = motionFold()) {
        Column { rows.drop(DETAIL_ROWS).forEach { (label, value) -> InfoRow(label, value) } }
    }
    TextButton(onClick = { open = !open }, contentPadding = PaddingValues(horizontal = 0.dp, vertical = LauncherTheme.tokens.spacing.s)) {
        Text(if (open) "Show fewer" else "Show all ${rows.size}")
        Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, Modifier.padding(start = LauncherTheme.tokens.spacing.xs).size(18.dp))
    }
}

/** A status label in its colour, with the trend arrow before it. */
@Composable
internal fun StatusAndTrend(status: MetricStatus?, trend: Trend?, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (trend != null) {
            Text(
                "${trend.arrow} ${trend.label}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier.semantics { contentDescription = "Trend: ${trend.label}" },
            )
        }
        if (status != null) {
            if (trend != null) Spacer(Modifier.width(LauncherTheme.tokens.spacing.s))
            StatusPill(status)
        }
    }
}

@Composable
internal fun StatusPill(status: MetricStatus) {
    val scheme = MaterialTheme.colorScheme
    val (background, content) = when (status.level) {
        StatusLevel.GOOD -> scheme.secondaryContainer to scheme.onSecondaryContainer
        StatusLevel.NOTICE -> scheme.tertiaryContainer to scheme.onTertiaryContainer
        StatusLevel.WARNING -> scheme.errorContainer to scheme.onErrorContainer
        StatusLevel.CRITICAL -> scheme.error to scheme.onError
    }
    Surface(color = background, contentColor = content, shape = RoundedCornerShape(LauncherTheme.tokens.radii.xl)) {
        Text(
            status.label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            modifier = Modifier
                .padding(horizontal = LauncherTheme.tokens.spacing.s + 2.dp, vertical = 3.dp)
                .semantics { contentDescription = "Status: ${status.label}" },
        )
    }
}

// --------------------------------------------------------------------------------------- CPU

private fun LazyListScope.cpuPage(state: SystemInfoUiState, actions: DashboardActions) {
    val cores = state.live?.cpuCores.orEmpty()
    item(key = "clock") {
        val load = CpuClusters.clockLoad(cores)
        val insights = BuildConfig.DASHBOARD_INSIGHTS
        DashCard(
            "Clock speed",
            status = if (insights) MetricStatuses.processor(load) else null,
            trend = if (insights) Trends.of(state.cpuHistory) else null,
        ) {
            BigValue(load?.let { SystemFormat.percent(it) } ?: "Not available", "of top speed, averaged over the cores · last ${state.historySeconds} s")
            Sparkline(state.cpuHistory, Modifier.fillMaxWidth().height(96.dp).padding(top = 10.dp))
            Spacer(Modifier.height(8.dp))
            Footnote(
                "Android hasn't let apps read how busy the processor is since Android 8, so this shows how fast the cores run " +
                    "compared with their top speed. Phones speed up under load, so it follows the load closely.",
            )
        }
    }
    if (cores.isNotEmpty()) {
        item(key = "cores") {
            val clusters = state.details?.cpu?.clusters.orEmpty()
            val roleBySpeed = clusters.zip(CpuRoles.labels(clusters)).associate { (cluster, role) -> cluster.maxKhz to role }
            DashCard("Each core") {
                cores.forEach { core ->
                    val current = core.currentKhz
                    val role = roleBySpeed[core.maxKhz]
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(0.42f)) {
                            Text("CPU ${core.index}", style = MaterialTheme.typography.labelLarge)
                            role?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                        Sparkline(state.coreHistory[core.index].orEmpty(), Modifier.weight(0.34f).height(28.dp))
                        Text(
                            when {
                                !core.online -> "Off"
                                current != null -> SystemFormat.frequency(current)
                                else -> "—"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.weight(0.24f).padding(start = 8.dp),
                        )
                    }
                }
            }
        }
    }
    item(key = "refresh") {
        DashCard("Read every") {
            CardSegments(
                options = LauncherSettings.DASHBOARD_REFRESH_CHOICES.map { it to if (it == 500) "½ s" else "${it / 1000} s" },
                selected = state.settings.dashboardRefreshMillis,
                onSelect = actions.onRefresh,
            )
            Footnote("Faster is smoother; slower uses less battery while System info is open.", Modifier.padding(top = 8.dp))
        }
    }
    sectionRows(state, SectionKey.CPU)
}

// --------------------------------------------------------------------------------------- GPU

private fun LazyListScope.gpuPage(state: SystemInfoUiState) {
    sectionRows(state, SectionKey.GPU)
    item(key = "gpu-note") {
        Footnote(
            "Load and clock come from the graphics driver, and only some phones (mostly Snapdragon) let apps read them. " +
                "\"Not available\" means the phone keeps it private, not that the GPU is idle.",
            Modifier.padding(horizontal = 8.dp),
        )
    }
    val extensions = state.details?.gpu?.extensionNames.orEmpty()
    if (extensions.isNotEmpty()) {
        item(key = "extensions") {
            var expanded by rememberSaveable { mutableStateOf(false) }
            DashCard("OpenGL ES extensions (${extensions.size})") {
                val shown = if (expanded) extensions else extensions.take(12)
                shown.forEach { Text(it, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, modifier = Modifier.padding(vertical = 2.dp)) }
                if (extensions.size > 12) TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Show fewer" else "Show all ${extensions.size}") }
            }
        }
    }
}

// ------------------------------------------------------------------------------------ memory

private fun LazyListScope.memoryPage(state: SystemInfoUiState, actions: DashboardActions) {
    val memory = state.live?.memory ?: return
    val pressure = MemoryPressure.of(memory)
    val insights = BuildConfig.DASHBOARD_INSIGHTS
    item(key = "ram") {
        DashCard(
            "In use",
            status = if (insights) MetricStatuses.memory(pressure) else null,
            trend = if (insights) Trends.of(state.ramHistory, margin = 0.02f) else null,
        ) {
            BigValue(SystemFormat.memory(memory.usedBytes), "of ${SystemFormat.memory(memory.totalBytes)} · ${SystemFormat.memory(memory.availableBytes)} available")
            Sparkline(state.ramHistory, Modifier.fillMaxWidth().height(96.dp).padding(top = 10.dp))
            Footnote("Last ${state.historySeconds} s")
            Spacer(Modifier.height(10.dp))
            if (!insights) InfoRow("Memory pressure", pressure.label)
            pressure.advice?.let { advice ->
                Text(advice, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
    item(key = "model") {
        DashCard("AI model") {
            val model = state.loadedModel
            if (model != null) {
                InfoRow("In memory", model.name)
                InfoRow("Model file", SystemFormat.memory(model.sizeBytes))
                InfoRow("Runs on", model.accelerator)
            } else {
                InfoRow("In memory", "Not loaded (it loads when you ask the assistant something)")
            }
            state.live.appMemoryBytes?.let { InfoRow("AI Launcher uses", SystemFormat.memory(it)) }
            Footnote("AI Launcher's own memory includes the parts of the model Android keeps in RAM; Android loads them as they are needed.")
            if (insights) PageLink(DashboardPage.AI, actions.onOpenPage)
        }
    }
    if (state.modelFits.isNotEmpty()) {
        item(key = "fits") {
            DashCard("Which models suit this phone") {
                state.modelFits.forEach { fit ->
                    val needs = fit.spec.recommendedRamBytes.takeIf { it > 0 }?.let { "best with ${SystemFormat.installedRam(it)} RAM" }
                    TwoLineRow(
                        fit.spec.displayName,
                        if (fit.inUse) "in use" else "",
                        listOfNotNull(fit.verdict.replaceFirstChar(Char::uppercaseChar) + ": " + fit.note, needs).joinToString(" · "),
                    )
                }
            }
        }
    }
    sectionRows(state, SectionKey.MEMORY, "Details")
}

// ----------------------------------------------------------------------------------- battery

private fun LazyListScope.batteryPage(state: SystemInfoUiState, actions: DashboardActions) {
    sectionRows(state, SectionKey.BATTERY, "Now", status = if (BuildConfig.DASHBOARD_INSIGHTS) MetricStatuses.battery(state.live?.battery) else null)
    item(key = "battery-note") {
        Footnote(
            "Capacity is an estimate from the charge counter. Current is as the phone reports it; makers differ in sign and accuracy. " +
                "Charge cycles need Android 14 or later.",
            Modifier.padding(horizontal = 8.dp),
        )
    }
    item(key = "history") { BatteryHistoryCard(state, actions) }
    val samples = state.batterySamples
    if (state.settings.batteryHistory && samples.isNotEmpty()) {
        val sessions = BatteryHistory.sessions(samples)
        item(key = "sessions") {
            DashCard("Charging sessions") {
                if (sessions.isEmpty()) {
                    Footnote("No charging recorded yet.")
                } else {
                    sessions.take(8).forEach { s ->
                        val levels = if (s.startLevel != null && s.endLevel != null) "${s.startLevel} → ${s.endLevel}%" else "—"
                        val details = listOfNotNull(
                            if (s.ongoing) "charging now" else SystemFormat.duration(s.durationMillis),
                            s.source,
                            s.percentPerHour?.let { "≈${it.toInt()}%/h" },
                            s.maxTemperatureC?.let { String.format(Locale.US, "max %.1f °C", it) },
                        ).joinToString(" · ")
                        TwoLineRow(dayTime(s.startMillis), levels, details)
                    }
                }
            }
        }
    }
}

@Composable
private fun BatteryHistoryCard(state: SystemInfoUiState, actions: DashboardActions) {
    var week by rememberSaveable { mutableStateOf(false) }
    DashCard("History") {
        val samples = state.batterySamples
        if (state.settings.batteryHistory) {
            if (samples.isEmpty()) {
                Footnote("Recording. The first readings appear within a few minutes.")
            } else {
                val now = samples.last().takenAtMillis.coerceAtLeast(System.currentTimeMillis())
                val span = if (week) BatteryHistory.RETENTION_MILLIS else 24L * 3_600_000
                CardSegments(options = listOf(false to "24 hours", true to "7 days"), selected = week, onSelect = { week = it })
                Text("Level", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 12.dp))
                TimeChart(
                    points = samples.mapNotNull { s -> s.levelPercent?.let { s.takenAtMillis to it.toFloat() } },
                    startMillis = now - span,
                    endMillis = now,
                    minY = 0f,
                    maxY = 100f,
                    yLabel = { "${it.toInt()}%" },
                    startLabel = if (week) "7 days ago" else "24 h ago",
                    description = "Battery level over the last ${if (week) "7 days" else "24 hours"}",
                )
                TemperatureChart(samples, now, span, if (week) "7 days ago" else "24 h ago")
                BatteryHistory.dischargeRate(samples)?.let { rate ->
                    Spacer(Modifier.height(8.dp))
                    InfoRow("Running down at", String.format(Locale.US, "≈%.1f%% an hour since %s", rate.percentPerHour, dayTime(rate.sinceMillis)))
                    rate.hoursLeft?.let { InfoRow("At that rate", "about ${SystemFormat.duration((it * 3_600_000).toLong())} left (estimate)") }
                }
            }
            Spacer(Modifier.height(8.dp))
        } else {
            Footnote("Charging and discharge history, charging sessions and temperature over time.")
        }
        CardSwitch(
            "Keep a battery history",
            "Level, charging and temperature when they change, on this phone only. Kept 7 days; turning this off deletes it.",
            state.settings.batteryHistory,
            actions.onBatteryHistory,
        )
    }
}

@Composable
private fun TemperatureChart(samples: List<BatterySample>, now: Long, span: Long, startLabel: String) {
    val temperatures = samples.mapNotNull { s -> s.temperatureC?.let { s.takenAtMillis to it } }
    if (temperatures.isEmpty()) return
    val low = minOf(20f, temperatures.minOf { it.second } - 2f).let { kotlin.math.floor(it / 5f) * 5f }
    val high = maxOf(45f, temperatures.maxOf { it.second } + 2f).let { kotlin.math.ceil(it / 5f) * 5f }
    Text("Battery temperature", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
    TimeChart(
        points = temperatures,
        startMillis = now - span,
        endMillis = now,
        minY = low,
        maxY = high,
        yLabel = { "${it.toInt()} °C" },
        startLabel = startLabel,
        description = "Battery temperature over time",
        color = MaterialTheme.colorScheme.tertiary,
    )
}

// ----------------------------------------------------------------------------------- thermal

private fun LazyListScope.thermalPage(state: SystemInfoUiState, actions: DashboardActions) {
    val thermal = state.live?.thermal
    val battery = state.live?.battery
    item(key = "thermal-now") {
        DashCard("Now", status = if (BuildConfig.DASHBOARD_INSIGHTS) MetricStatuses.thermal(thermal, battery?.temperatureC) else null) {
            BigValue(thermal?.status ?: "Unknown", "Android's thermal state")
            thermal?.headroom?.let { headroom ->
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(progress = { headroom.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(8.dp), drawStopIndicator = {}, gapSize = 0.dp)
                Footnote("${SystemFormat.percent(1f - headroom.coerceIn(0f, 1f))} headroom before the phone slows down to cool off", Modifier.padding(top = 6.dp))
            }
        }
    }
    val advice = ThermalAdvice.recommendations(thermal?.level, battery?.temperatureC, charging = battery?.plugged != null)
    if (advice.isNotEmpty()) {
        item(key = "advice") {
            DashCard("Cooling down") { advice.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 2.dp)) } }
        }
    }
    sectionRows(state, SectionKey.THERMAL, "Readings")
    val zones = state.live?.thermalZones.orEmpty()
    item(key = "zones") {
        DashCard("Temperature sensors") {
            if (zones.isEmpty()) {
                Footnote(
                    "This phone doesn't let apps read its chip temperature sensors, only the battery's. " +
                        "Android's thermal state above still says when it is getting hot.",
                )
            } else {
                zones.sortedByDescending { it.celsius }.take(24).forEach { InfoRow(it.type, String.format(Locale.US, "%.1f °C", it.celsius)) }
                if (zones.size > 24) Footnote("and ${zones.size - 24} more")
            }
        }
    }
    item(key = "thermal-history") {
        DashCard("History") {
            val samples = state.batterySamples
            if (state.settings.batteryHistory && samples.isNotEmpty()) {
                val now = samples.last().takenAtMillis.coerceAtLeast(System.currentTimeMillis())
                TemperatureChart(samples, now, 24L * 3_600_000, "24 h ago")
                BatteryHistory.hottest(samples)?.let { hot ->
                    InfoRow("Hottest in 7 days", String.format(Locale.US, "%.1f °C · %s", hot.temperatureC ?: 0f, dayTime(hot.takenAtMillis)))
                }
            } else {
                Footnote("Turn on the battery history to see the temperature over the last 7 days.")
                CardSwitch("Keep a battery history", "On this phone only, kept 7 days", state.settings.batteryHistory, actions.onBatteryHistory)
            }
        }
    }
    item(key = "warnings") { OverheatWarningsCard(state.settings.overheatWarnings, actions.onOverheatWarnings) }
}

@Composable
private fun OverheatWarningsCard(on: Boolean, onChange: (Boolean) -> Unit) {
    val context = LocalContext.current
    // Android 13+ asks before an app may post notifications.
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (granted) onChange(true) }
    DashCard(null) {
        CardSwitch(
            "Warn me when the phone overheats",
            "A notification when the battery passes ${ThermalAdvice.HOT_BATTERY_C.toInt()} °C or Android reports severe heat, at most every 30 minutes",
            on,
        ) { checked ->
            val needsPermission = checked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            if (needsPermission) permission.launch(Manifest.permission.POST_NOTIFICATIONS) else onChange(checked)
        }
    }
}

// ---------------------------------------------------------------------------- AI performance

/** DASHBOARD_INSIGHTS: the assistant's own measurements; nothing here is shown as 0 before it is measured. */
private fun LazyListScope.aiPage(state: SystemInfoUiState) {
    val snapshot = state.inference
    val last = snapshot.last
    val speed = AiPerformance.writingSpeed(snapshot)
    val writingNow = snapshot.phase == InferencePhase.GENERATING
    item(key = "ai-now") {
        DashCard("Assistant", status = MetricStatuses.aiSpeed(speed)) {
            BigValue(
                AiPerformance.tokensPerSecond(speed),
                when {
                    writingNow -> "writing speed now"
                    speed != null -> "writing speed of the last reply"
                    else -> "Ask the assistant something; its speed shows here"
                },
            )
            Spacer(Modifier.height(10.dp))
            InfoRow("State", AiPerformance.state(state.engine, snapshot))
            (state.engine as? EngineState.Loading)?.let { loading ->
                LinearProgressIndicator(progress = { loading.progress.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).height(6.dp), drawStopIndicator = {}, gapSize = 0.dp)
            }
        }
    }
    item(key = "ai-speed") {
        DashCard("Speed") {
            InfoRow("Writing", AiPerformance.tokensPerSecond(AiPerformance.lastWritingSpeed(last)))
            InfoRow("Reading the prompt", AiPerformance.promptSpeed(last)?.let { String.format(Locale.US, "%.0f tokens/s", it) } ?: AiPerformance.NOT_MEASURED)
            InfoRow("First word after", AiPerformance.seconds(AiPerformance.firstTokenMillis(snapshot)))
            InfoRow("Whole reply", AiPerformance.seconds(snapshot.lastDurationMillis?.takeIf { it > 0 }))
            AiPerformance.cacheReuse(last)?.let { InfoRow("Prompt reused from the cache", it) }
            InfoRow("Replies since the app started", snapshot.requests.toString())
            Footnote("Measured by the engine on this phone. Prompts and replies are never shown or stored here.", Modifier.padding(top = 6.dp))
        }
    }
    item(key = "ai-model") {
        DashCard("Model") {
            val model = state.loadedModel
            if (model != null) {
                InfoRow("Model", model.name)
                InfoRow("File size", SystemFormat.memory(model.sizeBytes))
                InfoRow("Runs on", model.accelerator)
                InfoRow("Context", "${model.contextSize} tokens")
                InfoRow("Threads", model.threads.toString())
            } else {
                InfoRow("Model", "Not in memory")
                state.modelFits.firstOrNull { it.inUse }?.let { InfoRow("Chosen model", it.spec.displayName) }
                Footnote("The model loads with the next message, and Android gets the memory back when it unloads.")
            }
        }
    }
    item(key = "ai-resources") {
        val memory = state.live?.memory
        val thermal = state.live?.thermal
        DashCard("Memory and heat") {
            InfoRow("AI Launcher uses", state.live?.appMemoryBytes?.let { SystemFormat.memory(it) } ?: "Not available on this phone")
            memory?.let { InfoRow("Phone memory", "${SystemFormat.percent(it.usedFraction)} in use · ${MemoryPressure.of(it).label.lowercase(Locale.ROOT)} pressure") }
            InfoRow("Thermal state", thermal?.status ?: "Not available on this phone")
            if (thermal?.powerSaver == true) InfoRow("Battery saver", "On (slows the processor)")
            Footnote("AI Launcher's memory includes the parts of the model Android keeps in RAM.", Modifier.padding(top = 6.dp))
        }
    }
    val tips = InferenceAdvice.tips(
        tokensPerSecond = AiPerformance.lastWritingSpeed(last),
        onGpu = state.loadedModel?.accelerator?.startsWith("GPU") == true,
        gpuAvailable = false,
        thermalLevel = state.live?.thermal?.level,
        modelTooBigForRam = state.modelFits.any { it.inUse && it.verdict == "too big" },
        powerSaver = state.live?.thermal?.powerSaver == true,
        contextSize = state.loadedModel?.contextSize,
    )
    if (tips.isNotEmpty()) {
        item(key = "ai-tips") {
            DashCard("Why it may be slow") { tips.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 2.dp)) } }
        }
    }
}

/** A button to another dashboard page, at the end of a card. */
@Composable
internal fun PageLink(page: DashboardPage, onOpen: (DashboardPage) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        TextButton(onClick = { onOpen(page) }) {
            Text(page.action)
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, Modifier.size(18.dp))
        }
    }
}

/** Rows shown before "Show all" on a long details card. */
private const val DETAIL_ROWS = 5

/** "Today 08:10" or "Mon 21:40", in the language the phone uses now. */
internal fun dayTime(millis: Long): String {
    val zone = ZoneId.systemDefault()
    val at = Instant.ofEpochMilli(millis).atZone(zone)
    val locale = Locale.getDefault()
    return if (at.toLocalDate() == LocalDate.now(zone)) {
        "Today " + at.format(DateTimeFormatter.ofPattern("HH:mm", locale))
    } else {
        at.format(DateTimeFormatter.ofPattern("EEE HH:mm", locale))
    }
}
