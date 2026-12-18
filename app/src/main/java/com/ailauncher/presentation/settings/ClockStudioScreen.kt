package com.ailauncher.presentation.settings

import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ailauncher.BuildConfig
import com.ailauncher.domain.model.BatteryDesign
import com.ailauncher.domain.model.BatteryGlance
import com.ailauncher.domain.model.BatteryRules
import com.ailauncher.domain.model.BatteryStyle
import com.ailauncher.domain.model.BatteryThickness
import com.ailauncher.domain.model.ClockAlignment
import com.ailauncher.domain.model.ClockDesign
import com.ailauncher.domain.model.ClockFace
import com.ailauncher.domain.model.ClockFamily
import com.ailauncher.domain.model.ClockFont
import com.ailauncher.domain.model.ClockPlate
import com.ailauncher.domain.model.ClockRules
import com.ailauncher.domain.model.ClockShadow
import com.ailauncher.domain.model.ClockStudioDraft
import com.ailauncher.domain.model.ClockWeight
import com.ailauncher.domain.model.ClockZones
import com.ailauncher.domain.model.LauncherWidgetConfig
import com.ailauncher.domain.model.LauncherWidgetKind
import com.ailauncher.domain.model.Texture
import com.ailauncher.domain.system.SystemGlance
import com.ailauncher.presentation.home.LauncherWidgetCallbacks
import com.ailauncher.presentation.home.LauncherWidgetData
import com.ailauncher.presentation.home.LauncherWidgetView
import com.ailauncher.presentation.home.StudioClock
import com.ailauncher.presentation.theme.LocalLauncherStyle
import com.ailauncher.presentation.theme.WallpaperTint
import com.ailauncher.presentation.theme.rememberWallpaperTint
import kotlinx.coroutines.delay
import java.time.ZonedDateTime

/** The studio's two pages. */
enum class StudioTab(val title: String) {
    CLOCK("Clock Studio"),
    BATTERY("Battery Studio"),
    ;

    companion object {
        fun fromName(name: String?): StudioTab = entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: CLOCK
    }
}

/**
 * CLOCK_STUDIO and BATTERY_STUDIO (1.27): the home screen clock and the Battery widget, previewed
 * live over your own wallpaper; nothing changes until Apply.
 */
@Composable
fun ClockStudioScreen(initialTab: StudioTab, onBack: () -> Unit, viewModel: ClockStudioViewModel = hiltViewModel()) {
    val loaded by viewModel.state.collectAsStateWithLifecycle()
    val ui = loaded ?: return
    ClockStudioContent(
        ui,
        ClockStudioActions(
            edit = viewModel::edit,
            resetClock = viewModel::resetClock,
            resetBattery = viewModel::resetBattery,
            discard = viewModel::discard,
            apply = viewModel::apply,
            back = onBack,
        ),
        initialTab = initialTab,
    )
}

/** What the studio can do; the defaults do nothing (previews and screenshots). */
data class ClockStudioActions(
    val edit: ((ClockStudioDraft) -> ClockStudioDraft) -> Unit = {},
    val resetClock: () -> Unit = {},
    val resetBattery: () -> Unit = {},
    val discard: () -> Unit = {},
    val apply: () -> Unit = {},
    val back: () -> Unit = {},
)

/**
 * The studio. [now], [previewTint] and [previewBackground] are for screenshots: a fixed time, the
 * text colours for the sample wallpaper and the sample wallpaper itself (on the phone the screen is
 * see-through, so the preview sits on the real wallpaper).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClockStudioContent(
    ui: ClockStudioUiState,
    actions: ClockStudioActions,
    initialTab: StudioTab = StudioTab.CLOCK,
    now: ZonedDateTime? = null,
    previewTint: WallpaperTint? = null,
    previewBackground: Brush? = null,
    firstControl: Int = 0,
) {
    val tabs = StudioTab.entries.filter { if (it == StudioTab.CLOCK) BuildConfig.CLOCK_STUDIO else BuildConfig.BATTERY_STUDIO }
    var tab by rememberSaveable { mutableStateOf(initialTab.takeIf { it in tabs } ?: tabs.firstOrNull() ?: StudioTab.CLOCK) }
    var confirmLeave by remember { mutableStateOf(false) }
    BackHandler(enabled = ui.changed) { confirmLeave = true }
    val time by produceState(now ?: ZonedDateTime.now(), now) {
        if (now != null) return@produceState
        while (true) {
            delay(MINUTE_MILLIS - System.currentTimeMillis() % MINUTE_MILLIS)
            value = ZonedDateTime.now()
        }
    }
    Box(Modifier.fillMaxSize()) {
        previewBackground?.let { Box(Modifier.matchParentSize().background(it)) }
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = { Text(tab.title) },
                    navigationIcon = {
                        IconButton(onClick = { if (ui.changed) confirmLeave = true else actions.back() }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        TextButton(onClick = if (tab == StudioTab.CLOCK) actions.resetClock else actions.resetBattery) { Text("Reset") }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = BAR_ALPHA)),
                )
            },
            bottomBar = { ApplyBar(ui.changed, onDiscard = actions.discard, onApply = actions.apply) },
        ) { padding ->
            BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
                val previewHeight = (maxHeight * PREVIEW_SHARE).coerceIn(170.dp, 300.dp)
                val screenWidth = maxWidth
                var previewLevel by rememberSaveable { mutableStateOf<Int?>(null) }
                var previewCharging by rememberSaveable { mutableStateOf<Boolean?>(null) }
                val level = previewLevel ?: ui.battery?.percent ?: SAMPLE_LEVEL
                val charging = previewCharging ?: ui.battery?.charging ?: false
                Column(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxWidth().height(previewHeight), contentAlignment = Alignment.Center) {
                        when (tab) {
                            StudioTab.CLOCK -> ClockPreview(ui, time, previewTint, previewHeight)
                            StudioTab.BATTERY -> BatteryPreview(ui.draft.battery, level, charging, time, previewTint, screenWidth)
                        }
                    }
                    Surface(
                        Modifier.weight(1f).fillMaxWidth(),
                        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                        color = MaterialTheme.colorScheme.surface,
                    ) {
                        Column {
                            if (tabs.size > 1) {
                                PrimaryTabRow(selectedTabIndex = tabs.indexOf(tab), containerColor = Color.Transparent) {
                                    tabs.forEach { option ->
                                        Tab(
                                            selected = tab == option,
                                            onClick = { tab = option },
                                            text = { Text(if (option == StudioTab.CLOCK) "Clock" else "Battery") },
                                            icon = { Icon(if (option == StudioTab.CLOCK) Icons.Rounded.Schedule else Icons.Rounded.BatteryChargingFull, null) },
                                        )
                                    }
                                }
                            }
                            when (tab) {
                                StudioTab.CLOCK -> ClockControls(ui.draft, actions.edit, firstControl)
                                StudioTab.BATTERY -> BatteryControls(
                                    draft = ui.draft.battery,
                                    edit = { change -> actions.edit { it.copy(battery = change(it.battery)) } },
                                    level = level,
                                    charging = charging,
                                    onLevel = { previewLevel = it },
                                    onCharging = { previewCharging = it },
                                    firstControl = firstControl,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text("Apply your changes?") },
            text = { Text("The preview isn't saved yet.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmLeave = false
                    actions.apply()
                    actions.back()
                }) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = {
                    confirmLeave = false
                    actions.discard()
                    actions.back()
                }) { Text("Discard") }
            },
        )
    }
}

// ------------------------------------------------------------------------------ previews //

@Composable
private fun ClockPreview(ui: ClockStudioUiState, now: ZonedDateTime, previewTint: WallpaperTint?, height: Dp) {
    val base = LocalLauncherStyle.current
    val draft = ui.draft
    val style = base.copy(
        clockFace = ClockRules.faceFor(draft.face, BuildConfig.CLOCK_STUDIO),
        clockFont = draft.font,
        clockBattery = draft.showsBattery,
        clockDesign = ClockRules.designFor(draft.clock, BuildConfig.CLOCK_STUDIO),
    )
    val tint = previewTint ?: rememberWallpaperTint(base.homeTextColor)
    val context = LocalContext.current
    val use24Hour = draft.use24Hour ?: remember(context) { DateFormat.is24HourFormat(context) }
    CompositionLocalProvider(LocalLauncherStyle provides style) {
        StudioClock(
            now = now,
            use24Hour = use24Hour,
            tint = tint,
            style = style,
            battery = if (draft.showsBattery) ui.battery ?: BatteryGlance(SAMPLE_LEVEL, false) else null,
            onClick = {},
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp).height(height - 24.dp),
            live = previewTint == null,
        )
    }
}

@Composable
private fun BatteryPreview(design: BatteryDesign, level: Int, charging: Boolean, now: ZonedDateTime, previewTint: WallpaperTint?, width: Dp) {
    val base = LocalLauncherStyle.current
    val tint = previewTint ?: rememberWallpaperTint(base.homeTextColor)
    // Wide styles show at 4 × 1, the dashboard at 4 × 2, the small ones at 2 × 1.
    val cell = (width - 32.dp) / 4
    val (spanX, spanY) = when (design.style) {
        BatteryStyle.DASHBOARD -> 4 to 2
        BatteryStyle.RING, BatteryStyle.BAR, BatteryStyle.CLASSIC -> 4 to 1
        BatteryStyle.PERCENT, BatteryStyle.VERTICAL, BatteryStyle.ICON -> 2 to 1
    }
    val glance = remember(level, charging) { previewGlance(level, charging) }
    val widgetWidth = cell * spanX
    val widgetHeight = cell * PREVIEW_CELL_ASPECT * spanY
    val state = BatteryRules.state(level, charging, design.cleaned())
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        CompositionLocalProvider(LocalLauncherStyle provides base.copy(batteryDesign = design)) {
            Box(
                Modifier
                    .requiredSize(widgetWidth, widgetHeight)
                    .clearAndSetSemantics { contentDescription = "Preview: ${BatteryRules.spoken(level, state)}" },
            ) {
                LauncherWidgetView(
                    config = LauncherWidgetConfig(LauncherWidgetKind.BATTERY),
                    data = LauncherWidgetData(system = glance),
                    now = now,
                    use24Hour = true,
                    callbacks = PreviewCallbacks,
                    onLongPress = {},
                    tint = tint,
                )
            }
        }
        Text(
            "$spanX × $spanY · preview at $level%" + if (charging) ", charging" else "",
            style = MaterialTheme.typography.labelSmall,
            color = tint.secondary,
            modifier = Modifier.padding(top = 4.dp).clearAndSetSemantics {},
        )
    }
}

/** Only the level and charging: the preview never makes up a temperature, health or cycle count. */
private fun previewGlance(level: Int, charging: Boolean) = SystemGlance(
    cpuPercent = null,
    ramUsedPercent = 0,
    ramFreeBytes = 0,
    lowMemory = false,
    batteryPercent = level,
    charging = charging,
    batteryTempC = null,
    batteryHealth = null,
    storageFreeBytes = null,
    storageUsedPercent = null,
    thermalLevel = 0,
    thermalLabel = null,
    powerSaver = false,
)

// ----------------------------------------------------------------------------- controls //

@Composable
private fun ClockControls(draft: ClockStudioDraft, edit: ((ClockStudioDraft) -> ClockStudioDraft) -> Unit, firstControl: Int) {
    val design = draft.clock
    fun setDesign(change: (ClockDesign) -> ClockDesign) = edit { it.copy(clock = change(it.clock)) }
    val faces = ClockRules.faces(BuildConfig.CLOCK_STUDIO)
    val face = ClockRules.faceFor(draft.face, BuildConfig.CLOCK_STUDIO)
    var pickingZone by remember { mutableStateOf(false) }
    val locale = LocalConfiguration.current.locales[0]
    LazyColumn(Modifier.fillMaxWidth(), state = rememberLazyListState(initialFirstVisibleItemIndex = firstControl), contentPadding = PaddingValues(bottom = 24.dp)) {
        item(key = "family") {
            ChoiceRow("Kind", null, ClockFamily.entries.map { it to it.label }, face.family) { family ->
                if (family != face.family) faces.firstOrNull { it.family == family }?.let { first -> edit { it.copy(face = first) } }
            }
        }
        item(key = "face") {
            ChoiceRow("Face", null, faces.filter { it.family == face.family }.map { it to it.label }, face) { picked -> edit { it.copy(face = picked) } }
        }
        item(key = "font") {
            ChoiceRow(
                "Font",
                null,
                listOf(ClockFont.DEFAULT to "Default", ClockFont.CONDENSED to "Condensed", ClockFont.SERIF to "Serif", ClockFont.MONO to "Monospace", ClockFont.BOLD to "Bold"),
                draft.font,
            ) { font -> edit { it.copy(font = font) } }
        }
        item(key = "weight") {
            ChoiceRow("Weight", null, listOf<Pair<ClockWeight?, String>>(null to "Face's own") + ClockWeight.entries.map { it to it.label }, design.weight) { w ->
                setDesign { it.copy(weight = w) }
            }
        }
        item(key = "size") {
            LabeledSlider("Size ${design.size}%", design.size, ClockDesign.MIN_SIZE..ClockDesign.MAX_SIZE, steps = SIZE_STEPS) { s -> setDesign { it.copy(size = s) } }
            Text(
                "A big clock shrinks to fit above your apps, never over them.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        item(key = "align") {
            ChoiceRow("Position", null, ClockAlignment.entries.map { it to it.label }, design.alignment) { a -> setDesign { it.copy(alignment = a) } }
        }
        item(key = "accent") {
            AccentChoice(
                "Colour",
                if (design.accent == null) "The wallpaper's text colour, with the theme's accent for hands and rules" else "Darkened or lightened a little where the wallpaper needs it",
                design.accent,
                defaultLabel = "Automatic",
            ) { c -> setDesign { it.copy(accent = c) } }
        }
        item(key = "plate") {
            ChoiceRow("Background", null, ClockPlate.entries.map { it to it.label }, design.plate) { p -> setDesign { it.copy(plate = p) } }
        }
        if (design.plate != ClockPlate.NONE) {
            item(key = "opacity") {
                LabeledSlider("Background opacity ${design.plateOpacity}%", design.plateOpacity, ClockDesign.MIN_PLATE_OPACITY..100, steps = OPACITY_STEPS) { o ->
                    setDesign { it.copy(plateOpacity = o) }
                }
            }
            item(key = "texture") {
                Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Text("Texture", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(horizontal = 16.dp))
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(Texture.entries, key = { it.name }) { texture ->
                            TextureTile(texture, selected = design.texture == texture) { setDesign { it.copy(texture = texture) } }
                        }
                    }
                }
            }
        }
        item(key = "shadow") {
            ChoiceRow("Shadow", "Under a clock on the wallpaper", ClockShadow.entries.map { it to it.label }, design.shadow) { s -> setDesign { it.copy(shadow = s) } }
        }
        item(key = "hours") {
            ChoiceRow("Time format", null, listOf<Pair<Boolean?, String>>(null to "Phone's", false to "12-hour", true to "24-hour"), draft.use24Hour) { h ->
                edit { it.copy(use24Hour = h) }
            }
        }
        item(key = "seconds") {
            SwitchSetting(
                "Seconds",
                "Tick only while the home screen is on screen; minutes only in battery saver or with Minimal animation",
                design.seconds,
            ) { on -> setDesign { it.copy(seconds = on) } }
        }
        item(key = "date") { SwitchSetting("Date", null, design.showDate) { on -> setDesign { it.copy(showDate = on) } } }
        item(key = "day") { SwitchSetting("Day of the week", null, design.showDay) { on -> setDesign { it.copy(showDay = on) } } }
        item(key = "battery") {
            SwitchSetting("Battery by the date", "The battery level, and charging, under the clock", draft.showsBattery) { on -> edit { it.copy(showsBattery = on) } }
        }
        item(key = "zone") {
            val zone = design.secondZone
            ActionSetting(
                "Second time zone",
                zone?.let { id -> ClockZones.line(ZonedDateTime.now(), id, draft.use24Hour ?: true, locale) } ?: "Off",
            ) { pickingZone = true }
        }
        if (face.family == ClockFamily.FLIP) {
            item(key = "flip") {
                SwitchSetting(
                    "Flip sound",
                    "A soft click as the cards turn. Only when Android's touch sounds are on",
                    design.flipSound,
                ) { on -> setDesign { it.copy(flipSound = on) } }
            }
        }
    }
    if (pickingZone) {
        ZoneDialog(design.secondZone, onDismiss = { pickingZone = false }) { id ->
            pickingZone = false
            setDesign { it.copy(secondZone = id) }
        }
    }
}

@Composable
private fun ZoneDialog(selected: String?, onDismiss: () -> Unit, onPick: (String?) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Second time zone") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                (listOf<Pair<String?, String>>(null to "Off") + ClockZones.CITIES).forEach { (id, name) ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .selectable(selected = id == selected, role = Role.RadioButton) { onPick(id) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = id == selected, onClick = null)
                        Spacer(Modifier.width(12.dp))
                        Text(name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun BatteryControls(
    draft: BatteryDesign,
    edit: ((BatteryDesign) -> BatteryDesign) -> Unit,
    level: Int,
    charging: Boolean,
    onLevel: (Int) -> Unit,
    onCharging: (Boolean) -> Unit,
    firstControl: Int,
) {
    val shaped = draft.style == BatteryStyle.RING || draft.style == BatteryStyle.DASHBOARD || draft.style == BatteryStyle.BAR || draft.style == BatteryStyle.VERTICAL
    LazyColumn(Modifier.fillMaxWidth(), state = rememberLazyListState(initialFirstVisibleItemIndex = firstControl), contentPadding = PaddingValues(bottom = 24.dp)) {
        item(key = "style") {
            ChoiceRow("Style", draft.style.description, BatteryStyle.entries.map { it to it.label }, draft.style) { s -> edit { it.copy(style = s) } }
        }
        item(key = "level-colours") {
            SwitchSetting("Colour by charge", "Green, then amber below your low level, red below very low", draft.colorByLevel) { on -> edit { it.copy(colorByLevel = on) } }
        }
        if (!draft.colorByLevel) {
            item(key = "accent") {
                AccentChoice("Colour", "The bar, ring and level in one colour", draft.accent) { c -> edit { it.copy(accent = c) } }
            }
        }
        item(key = "low") {
            LabeledSlider("Low below ${draft.low}%", draft.low, LOW_RANGE, steps = LOW_STEPS) { v -> edit { it.copy(low = v).cleaned() } }
        }
        item(key = "critical") {
            LabeledSlider("Very low below ${draft.critical}%", draft.critical, CRITICAL_RANGE, steps = CRITICAL_STEPS) { v -> edit { it.copy(critical = v).cleaned() } }
        }
        if (shaped) {
            item(key = "thickness") {
                ChoiceRow("Thickness", null, BatteryThickness.entries.map { it to it.label }, draft.thickness) { t -> edit { it.copy(thickness = t) } }
            }
            item(key = "track") {
                LabeledSlider("Track ${draft.trackOpacity}%", draft.trackOpacity, 0..100, steps = TRACK_STEPS) { v -> edit { it.copy(trackOpacity = v) } }
            }
        }
        item(key = "pulse") {
            SwitchSetting(
                "Charging glow",
                "A slow pulse while charging. It keeps still in battery saver and with Minimal animation",
                draft.pulse,
            ) { on -> edit { it.copy(pulse = on) } }
        }
        item(key = "preview-heading") {
            Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp)) {
                Text("Preview only", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                Text(
                    "See how the widget looks at other levels. This changes nothing on the phone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item(key = "preview-level") {
            LabeledSlider("Preview level $level%", level, 0..100, steps = 0) { onLevel(it) }
        }
        item(key = "preview-charging") {
            SwitchSetting("Preview charging", null, charging) { onCharging(it) }
        }
        item(key = "note") {
            Text(
                "The Battery widget reads Android's own battery broadcast. It shows temperature, health, voltage and " +
                    "charge cycles only where Android reports them, and it can't change the battery icon in the status bar.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

private val PreviewCallbacks = LauncherWidgetCallbacks()
private const val MINUTE_MILLIS = 60_000L
private const val BAR_ALPHA = 0.92f
private const val PREVIEW_SHARE = 0.34f
private const val PREVIEW_CELL_ASPECT = 1.1f
private const val SAMPLE_LEVEL = 76
private const val SIZE_STEPS = 6
private const val OPACITY_STEPS = 15
private val LOW_RANGE = 10..50
private const val LOW_STEPS = 7
private val CRITICAL_RANGE = 5..30
private const val CRITICAL_STEPS = 4
private const val TRACK_STEPS = 19
