package com.ailauncher.presentation.system

import android.content.ClipData
import android.content.ClipboardManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ailauncher.BuildConfig
import com.ailauncher.domain.model.CpuCoreStatus
import com.ailauncher.domain.system.AiPerformance
import com.ailauncher.domain.system.CpuClusters
import com.ailauncher.domain.system.InfoSection
import com.ailauncher.domain.system.MemoryPressure
import com.ailauncher.domain.system.MetricStatus
import com.ailauncher.domain.system.MetricStatuses
import com.ailauncher.domain.system.ReportFormat
import com.ailauncher.domain.system.SectionKey
import com.ailauncher.domain.system.StatusLevel
import com.ailauncher.domain.system.SystemFormat
import com.ailauncher.domain.system.Trend
import com.ailauncher.domain.system.Trends
import com.ailauncher.presentation.components.LauncherCard
import com.ailauncher.presentation.components.NoPadding
import com.ailauncher.presentation.components.SwipeDirection
import com.ailauncher.presentation.components.ThemedSystemBarIcons
import com.ailauncher.presentation.components.horizontalSwipe
import com.ailauncher.presentation.components.rememberSwipeAction
import com.ailauncher.presentation.theme.LauncherTheme
import com.ailauncher.presentation.theme.motionResize
import kotlinx.coroutines.launch

/**
 * The page after the AI chat: battery, memory, storage, processor, graphics, display, device and
 * software details, live while it is open. Swipe right (or Back) to return to the chat.
 */
@Composable
fun SystemInfoScreen(
    onBack: () -> Unit,
    /** Shown as a panel beside the assistant: the panel handles swipes and status-bar icons. */
    asPanel: Boolean = false,
    viewModel: SystemInfoViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    if (!asPanel) ThemedSystemBarIcons()
    val swipeBack = rememberSwipeAction(onBack)
    // Swipe right (the way you came) goes back to the assistant.
    val modifier = if (asPanel) Modifier else Modifier.horizontalSwipe(SwipeDirection.RIGHT, swipeBack)
    LaunchedEffect(viewModel) { viewModel.messages.collect { snackbar.showSnackbar(it) } }

    // SYSTEM_DASHBOARD: a module page in place of the list, and the diagnostic report.
    var page by rememberSaveable { mutableStateOf<DashboardPage?>(null) }
    var showReport by rememberSaveable { mutableStateOf(false) }
    var savingFormat by rememberSaveable { mutableStateOf(ReportFormat.TEXT) }
    val saveText = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ReportFormat.TEXT.mimeType)) { uri -> uri?.let { viewModel.saveReport(it.toString(), savingFormat) } }
    val saveMarkdown = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ReportFormat.MARKDOWN.mimeType)) { uri -> uri?.let { viewModel.saveReport(it.toString(), savingFormat) } }
    val saveJson = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ReportFormat.JSON.mimeType)) { uri -> uri?.let { viewModel.saveReport(it.toString(), savingFormat) } }

    val current = page
    if (BuildConfig.SYSTEM_DASHBOARD && current != null) {
        DashboardPageContent(
            page = current,
            state = state,
            actions = DashboardActions(
                onRefresh = viewModel::setRefresh,
                onBatteryHistory = viewModel::setBatteryHistory,
                onOverheatWarnings = viewModel::setOverheatWarnings,
                onOpenPage = { page = it },
            ),
            onBack = { page = null },
            snackbar = snackbar,
            modifier = modifier,
        )
    } else {
        SystemInfoContent(
            state = state,
            onBack = onBack,
            onCopy = {
                context.getSystemService(ClipboardManager::class.java)
                    ?.setPrimaryClip(ClipData.newPlainText("System info", viewModel.reportText()))
                scope.launch { snackbar.showSnackbar("System info copied") }
            },
            snackbar = snackbar,
            modifier = modifier,
            onOpen = if (BuildConfig.SYSTEM_DASHBOARD) ({ page = it }) else null,
            onReport = if (BuildConfig.SYSTEM_DASHBOARD) ({ showReport = true }) else null,
        )
    }
    if (showReport) {
        DiagnosticReportDialog(
            onSave = { format ->
                showReport = false
                savingFormat = format
                val name = viewModel.reportFileName(format)
                runCatching {
                    when (format) {
                        ReportFormat.TEXT -> saveText.launch(name)
                        ReportFormat.MARKDOWN -> saveMarkdown.launch(name)
                        ReportFormat.JSON -> saveJson.launch(name)
                    }
                }.onFailure { scope.launch { snackbar.showSnackbar("No file picker is available") } }
            },
            onDismiss = { showReport = false },
        )
    }
}

/** The page itself, stateless (the screenshot test renders it with fixed values). */
@Composable
internal fun SystemInfoContent(
    state: SystemInfoUiState,
    onBack: () -> Unit,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    listState: LazyListState = rememberLazyListState(),
    /** SYSTEM_DASHBOARD: opens a module page; null hides the buttons. */
    onOpen: ((DashboardPage) -> Unit)? = null,
    /** SYSTEM_DASHBOARD: the diagnostic report. */
    onReport: (() -> Unit)? = null,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back to the assistant") } },
                title = { Text("System info") },
                actions = {
                    if (onReport != null) {
                        IconButton(onClick = onReport, enabled = state.sections.isNotEmpty()) { Icon(Icons.Rounded.Summarize, "Diagnostic report") }
                    }
                    IconButton(onClick = onCopy, enabled = state.sections.isNotEmpty()) { Icon(Icons.Rounded.ContentCopy, "Copy all") }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        if (state.loading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("Reading your phone…", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return@Scaffold
        }
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 4.dp, bottom = padding.calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "overview") { Overview(state) }
            // DASHBOARD_INSIGHTS: the assistant at a glance, with its own page.
            if (BuildConfig.DASHBOARD_INSIGHTS && onOpen != null) item(key = "ai") { AiGlance(state, onOpen) }
            items(state.sections, key = { it.key.name }) { section -> SectionCard(section, state, onOpen) }
            item(key = "footer") {
                Text(
                    "Read on this phone only. Nothing is saved or sent anywhere.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                )
            }
        }
    }
}

/** Device name, Android version and chip, with battery, RAM and storage rings. */
@Composable
private fun Overview(state: SystemInfoUiState) {
    val device = state.details?.device
    val live = state.live
    Surface(shape = RoundedCornerShape(LauncherTheme.tokens.radii.xl), color = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer) {
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Smartphone, null, Modifier.size(28.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        device?.let { listOf(it.brand, it.model).distinct().joinToString(" ") } ?: "This phone",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val subtitle = listOfNotNull(
                        device?.let { "Android ${it.androidVersion}" },
                        state.details?.cpu?.name,
                    ).joinToString(" · ")
                    if (subtitle.isNotEmpty()) Text(subtitle, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                val insights = BuildConfig.DASHBOARD_INSIGHTS
                val battery = live?.battery
                Ring(
                    status = if (insights) MetricStatuses.battery(battery) else null,
                    fraction = battery?.levelPercent?.div(100f),
                    value = battery?.levelPercent?.let { "$it%" } ?: "—",
                    label = when {
                        battery == null -> "Battery"
                        // DASHBOARD_INSIGHTS: the status under the ring says "Charging".
                        battery.state == "Charging" && !insights -> "Charging"
                        else -> "Battery"
                    },
                )
                val memory = live?.memory
                Ring(
                    status = if (insights) memory?.let { MetricStatuses.memory(MemoryPressure.of(it)) } else null,
                    fraction = memory?.usedFraction,
                    value = memory?.let { SystemFormat.percent(it.usedFraction) } ?: "—",
                    label = memory?.let { "RAM · ${SystemFormat.installedRam(it.totalBytes)}" } ?: "RAM",
                )
                val storage = live?.storage?.firstOrNull()
                Ring(
                    status = if (insights) MetricStatuses.storage(storage) else null,
                    fraction = storage?.usedFraction,
                    value = storage?.let { SystemFormat.percent(it.usedFraction) } ?: "—",
                    label = storage?.let { "Storage · ${SystemFormat.bytes(it.capacityBytes ?: it.totalBytes)}" } ?: "Storage",
                )
            }
        }
    }
}

@Composable
private fun Ring(fraction: Float?, value: String, label: String, status: MetricStatus? = null) {
    val track = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.18f)
    val progress = MaterialTheme.colorScheme.primary
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.semantics { contentDescription = "$label $value" }) {
        Box(Modifier.size(84.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round)
                val inset = stroke.width / 2
                val arcSize = androidx.compose.ui.geometry.Size(size.width - stroke.width, size.height - stroke.width)
                drawArc(track, startAngle = 135f, sweepAngle = 270f, useCenter = false, topLeft = Offset(inset, inset), size = arcSize, style = stroke)
                if (fraction != null) {
                    drawArc(progress, startAngle = 135f, sweepAngle = 270f * fraction.coerceIn(0f, 1f), useCenter = false, topLeft = Offset(inset, inset), size = arcSize, style = stroke)
                }
            }
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        // DASHBOARD_INSIGHTS: what the number means; the dot's colour repeats the word.
        if (status != null) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                Box(Modifier.size(6.dp).background(statusColor(status.level), CircleShape))
                Spacer(Modifier.width(4.dp))
                Text(status.label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** A status level's colour, for small marks next to a word that says the same. */
@Composable
private fun statusColor(level: StatusLevel): Color = when (level) {
    StatusLevel.GOOD -> MaterialTheme.colorScheme.primary
    StatusLevel.NOTICE -> MaterialTheme.colorScheme.tertiary
    StatusLevel.WARNING, StatusLevel.CRITICAL -> MaterialTheme.colorScheme.error
}

/** DASHBOARD_INSIGHTS: the on-device model's state and speed, and the way to its page. */
@Composable
private fun AiGlance(state: SystemInfoUiState, onOpen: (DashboardPage) -> Unit) {
    val speed = AiPerformance.writingSpeed(state.inference)
    DashCard("On-device AI", icon = Icons.Rounded.Psychology, status = MetricStatuses.aiSpeed(speed)) {
        InfoRow("Model", state.loadedModel?.let { "${it.name} · ${it.accelerator}" } ?: "Not in memory")
        InfoRow("State", AiPerformance.state(state.engine, state.inference))
        InfoRow("Writing speed", AiPerformance.tokensPerSecond(speed))
        PageLink(DashboardPage.AI, onOpen)
    }
}

private val SectionKey.icon: ImageVector
    get() = when (this) {
        SectionKey.BATTERY -> Icons.Rounded.BatteryChargingFull
        SectionKey.CPU -> Icons.Rounded.Memory
        SectionKey.GPU -> Icons.Rounded.ViewInAr
        SectionKey.MEMORY -> Icons.Rounded.DeveloperBoard
        SectionKey.STORAGE -> Icons.Rounded.SdStorage
        SectionKey.DISPLAY -> Icons.Rounded.Tv
        SectionKey.DEVICE -> Icons.Rounded.PhoneAndroid
        SectionKey.SOFTWARE -> Icons.Rounded.Storage
        SectionKey.NETWORK -> Icons.Rounded.NetworkCheck
        SectionKey.THERMAL -> Icons.Rounded.Thermostat
        SectionKey.CAMERAS -> Icons.Rounded.CameraAlt
        SectionKey.SENSORS -> Icons.Rounded.Sensors
        SectionKey.FEATURES -> Icons.Rounded.Widgets
    }

@Composable
private fun SectionCard(section: InfoSection, state: SystemInfoUiState, onOpen: ((DashboardPage) -> Unit)?) {
    var expanded by rememberSaveable(section.key) { mutableStateOf(false) }
    val collapsible = section.key == SectionKey.SENSORS && section.rows.size > COLLAPSED_ROWS
    LauncherCard(contentPadding = NoPadding, modifier = Modifier.animateContentSize(motionResize())) {
        Column(Modifier.fillMaxWidth().padding(horizontal = LauncherTheme.tokens.spacing.l, vertical = LauncherTheme.tokens.spacing.m + 2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(section.key.icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text(section.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                if (BuildConfig.DASHBOARD_INSIGHTS) {
                    val (status, trend) = sectionInsight(section.key, state)
                    StatusAndTrend(status, trend)
                }
            }
            Spacer(Modifier.height(10.dp))
            when (section.key) {
                SectionKey.CPU -> state.live?.cpuCores?.takeIf { cores -> cores.any { it.currentKhz != null } }?.let { cores ->
                    CpuCores(cores, state.cpuHistory)
                    Spacer(Modifier.height(10.dp))
                }
                SectionKey.MEMORY -> state.live?.memory?.let {
                    UsageBar(it.usedFraction, "${SystemFormat.memory(it.usedBytes)} of ${SystemFormat.memory(it.totalBytes)} in use")
                    Sparkline(state.ramHistory, Modifier.fillMaxWidth().height(36.dp).padding(top = 6.dp))
                    Spacer(Modifier.height(10.dp))
                }
                SectionKey.STORAGE -> state.live?.storage?.forEach {
                    UsageBar(it.usedFraction, "${it.name}: ${SystemFormat.bytes(it.usedBytes)} used, ${SystemFormat.bytes(it.freeBytes)} free")
                    Spacer(Modifier.height(10.dp))
                }
                SectionKey.BATTERY -> state.live?.battery?.levelPercent?.let {
                    UsageBar(it / 100f, null)
                    Spacer(Modifier.height(10.dp))
                }
                else -> Unit
            }
            val rows = if (collapsible && !expanded) section.rows.take(COLLAPSED_ROWS) else section.rows
            rows.forEach { (label, value) -> InfoRow(label, value) }
            val page = onOpen?.let { DashboardPage.of(section.key) }
            if (collapsible || page != null) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (collapsible) {
                        TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Show fewer" else "Show all ${section.rows.size}") }
                    }
                    Spacer(Modifier.weight(1f))
                    if (page != null) {
                        TextButton(onClick = { onOpen(page) }) {
                            Text(page.action)
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.Top) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.42f).padding(end = 12.dp),
        )
        Text(value, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.End, modifier = Modifier.weight(0.58f))
    }
}

@Composable
private fun UsageBar(fraction: Float, caption: String?) {
    Column {
        LinearProgressIndicator(
            progress = { fraction.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(8.dp),
            drawStopIndicator = {},
            gapSize = 0.dp,
        )
        if (caption != null) {
            Text(caption, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

/** Each core's current speed against its maximum, and the last minute of clock load. */
@Composable
private fun CpuCores(cores: List<CpuCoreStatus>, history: List<Float>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CpuClusters.clockLoad(cores)?.let { load ->
            Text("Clock load ${SystemFormat.percent(load)} · last minute", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        Sparkline(history, Modifier.fillMaxWidth().height(40.dp))
        cores.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { core -> CoreBar(core, Modifier.weight(1f)) }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun CoreBar(core: CpuCoreStatus, modifier: Modifier = Modifier) {
    val current = core.currentKhz
    val max = core.maxKhz
    Column(modifier) {
        Row {
            Text("CPU ${core.index}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text(
                when {
                    !core.online -> "Off"
                    current != null -> SystemFormat.frequency(current)
                    else -> "—"
                },
                style = MaterialTheme.typography.labelMedium,
            )
        }
        LinearProgressIndicator(
            progress = { if (core.online && current != null && max != null && max > 0) (current.toFloat() / max).coerceIn(0f, 1f) else 0f },
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(6.dp),
            drawStopIndicator = {},
            gapSize = 0.dp,
        )
    }
}

private const val COLLAPSED_ROWS = 6

/** DASHBOARD_INSIGHTS: the status and trend shown on a section's card, where there is one. */
private fun sectionInsight(key: SectionKey, state: SystemInfoUiState): Pair<MetricStatus?, Trend?> {
    val live = state.live
    return when (key) {
        SectionKey.CPU -> MetricStatuses.processor(live?.cpuCores?.let(CpuClusters::clockLoad)) to Trends.of(state.cpuHistory)
        SectionKey.MEMORY -> live?.memory?.let { MetricStatuses.memory(MemoryPressure.of(it)) } to Trends.of(state.ramHistory, margin = 0.02f)
        SectionKey.BATTERY -> MetricStatuses.battery(live?.battery) to null
        SectionKey.THERMAL -> MetricStatuses.thermal(live?.thermal, live?.battery?.temperatureC) to null
        SectionKey.STORAGE -> MetricStatuses.storage(live?.storage?.firstOrNull()) to null
        else -> null to null
    }
}
