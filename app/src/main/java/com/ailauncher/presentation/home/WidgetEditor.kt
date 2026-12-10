package com.ailauncher.presentation.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ailauncher.domain.home.WidgetApplyScope
import com.ailauncher.domain.home.WidgetSizing
import com.ailauncher.domain.model.LauncherWidgetConfig
import com.ailauncher.domain.model.LauncherWidgetKind
import com.ailauncher.domain.model.WidgetBackground
import com.ailauncher.domain.model.WidgetBorder
import com.ailauncher.domain.model.WidgetDensity
import com.ailauncher.domain.model.WidgetPadding
import com.ailauncher.domain.model.WidgetShape
import com.ailauncher.domain.model.WidgetStyle
import com.ailauncher.domain.model.WidgetTextSize
import com.ailauncher.presentation.components.HomeGridMetrics
import com.ailauncher.presentation.system.CardSegments
import com.ailauncher.presentation.theme.StudioColors
import com.ailauncher.presentation.theme.WallpaperTint
import java.time.ZonedDateTime
import kotlin.math.roundToInt

/**
 * WIDGET_KIT (1.20): the widget editor. It shows the widget live at the sizes it can be placed at
 * (its smallest, its usual and a large one) and changes them as options change; nothing is saved
 * until Apply, which goes to this widget, the widgets of its group or every launcher widget.
 */
@Composable
internal fun WidgetEditorDialog(
    config: LauncherWidgetConfig,
    data: LauncherWidgetData,
    now: ZonedDateTime,
    use24Hour: Boolean,
    tint: WallpaperTint,
    onApply: (WidgetStyle, WidgetApplyScope) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        WidgetEditor(config, data, now, use24Hour, tint, onApply, onDismiss)
    }
}

/** The editor itself (outside a dialog for screenshots). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WidgetEditor(
    config: LauncherWidgetConfig,
    data: LauncherWidgetData,
    now: ZonedDateTime,
    use24Hour: Boolean,
    tint: WallpaperTint,
    onApply: (WidgetStyle, WidgetApplyScope) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var style by remember(config) { mutableStateOf(config.style) }
    // The colour options keep their own text and slider state; a reset starts them afresh.
    var resets by remember { mutableIntStateOf(0) }
    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxSize()) {
            TopAppBar(
                title = { Text("Edit ${config.kind.label.lowercase()} widget") },
                navigationIcon = { IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "Close without saving") } },
                actions = {
                    TextButton(
                        onClick = {
                            style = WidgetStyle()
                            resets++
                        },
                        enabled = !style.isDefault,
                    ) { Text("Reset") }
                },
            )
            WidgetPreviews(config.copy(style = style), data, now, use24Hour, tint)
            HorizontalDivider()
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                WidgetEditorOptions(config.kind, style, resets) { style = it }
            }
            HorizontalDivider()
            ApplyBar(config.kind, onApply = { scope -> onApply(style, scope) })
        }
    }
}

/** Every option of a widget's look, grouped: layout, surface, text and what to show. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WidgetEditorOptions(kind: LauncherWidgetKind, style: WidgetStyle, resets: Int, onChange: (WidgetStyle) -> Unit) {
    SectionTitle("Layout")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        WidgetDensity.entries.forEach { density ->
            FilterChip(
                selected = style.density == density,
                onClick = { onChange(style.copy(density = density)) },
                label = { Text(density.label) },
            )
        }
    }
    Text(
        style.density.description + if (style.density == WidgetDensity.AUTO) "." else ", where there is room; smaller sizes step down.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    SectionTitle("Corners")
    CardSegments(WidgetShape.entries.map { it to if (it == WidgetShape.SOFT) "Slight" else it.label }, style.shape, { onChange(style.copy(shape = it)) })

    SectionTitle("Background")
    CardSegments(WidgetBackground.entries.map { it to it.label }, style.background, { onChange(style.copy(background = it)) }, checkMark = false)
    if (style.background == WidgetBackground.COLOR) {
        androidx.compose.runtime.key(resets) { WidgetColourOptions(style, style.opacity, onChange) }
    }

    SectionTitle("Border")
    CardSegments(WidgetBorder.entries.map { it to it.label }, style.border, { onChange(style.copy(border = it)) })

    SectionTitle("Padding")
    CardSegments(WidgetPadding.entries.map { it to it.label }, style.padding, { onChange(style.copy(padding = it)) })

    SectionTitle("Text size")
    CardSegments(WidgetTextSize.entries.map { it to it.label }, style.textSize, { onChange(style.copy(textSize = it)) })

    SectionTitle("Accent")
    Text(
        "Buttons, ticks and meters. Made darker or lighter where needed so they stay readable.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = style.accent == null, onClick = { onChange(style.copy(accent = null)) }, label = { Text("Theme's") })
        StudioColors.ACCENTS.forEach { rgb ->
            AccentSwatch(rgb, style.accent == rgb) { onChange(style.copy(accent = rgb)) }
        }
    }

    SectionTitle("Show")
    ShowSwitch("Title", "The widget's name above its content", style.showTitle) { onChange(style.copy(showTitle = it)) }
    ShowSwitch("Icons", "Small icons beside titles and lines", style.showIcons) { onChange(style.copy(showIcons = it)) }
    ShowSwitch(
        "Graphs and bars",
        if (kind.readsSystem) "Meters for CPU, memory, storage and battery" else "Meters in the system widgets",
        style.showGraphs,
    ) { onChange(style.copy(showGraphs = it)) }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 6.dp).semantics { heading() },
    )
}

@Composable
private fun ShowSwitch(title: String, detail: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun AccentSwatch(rgb: Int, selected: Boolean, onClick: () -> Unit) {
    val color = Color(0xFF000000 or rgb.toLong())
    Box(
        Modifier
            .size(32.dp)
            .background(color, CircleShape)
            .border(if (selected) 3.dp else 1.dp, if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant, CircleShape)
            .semantics {
                role = Role.RadioButton
                this.selected = selected
                contentDescription = "Accent #%06X".format(java.util.Locale.ROOT, rgb)
            }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Icon(Icons.Rounded.Check, null, Modifier.size(16.dp), tint = if (color.luminance() > 0.5f) Color.Black else Color.White)
    }
}

/** Apply to this widget, or (from a menu) to its group or to every launcher widget. */
@Composable
private fun ApplyBar(kind: LauncherWidgetKind, onApply: (WidgetApplyScope) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            OutlinedButton(onClick = { menu = true }) { Text("Apply to…") }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text("All ${kind.group.label.lowercase()} widgets") },
                    onClick = {
                        menu = false
                        onApply(WidgetApplyScope.GROUP)
                    },
                )
                DropdownMenuItem(
                    text = { Text("All launcher widgets") },
                    onClick = {
                        menu = false
                        onApply(WidgetApplyScope.ALL)
                    },
                )
            }
        }
        Spacer(Modifier.weight(1f))
        Button(onClick = { onApply(WidgetApplyScope.THIS) }) { Text("Apply") }
    }
}

/**
 * The widget at each preview size, laid out as on the home screen (real cell sizes, so the
 * density each one resolves to is the real one) and scaled down to fit. Previews can't be touched.
 */
@Composable
private fun WidgetPreviews(config: LauncherWidgetConfig, data: LauncherWidgetData, now: ZonedDateTime, use24Hour: Boolean, tint: WallpaperTint) {
    val kind = config.kind
    val spans = if (kind == LauncherWidgetKind.QUICK_ADD) {
        listOf(kind.defaultSpanX to kind.defaultSpanY)
    } else {
        WidgetSizing.previewSpans(kind.minSpanX, kind.minSpanY, kind.defaultSpanX, kind.defaultSpanY, HomeGridMetrics.spec.columns.coerceIn(4, 5))
    }
    val cellWidth = HomeGridMetrics.cellWidthDp.coerceIn(60f, 140f)
    val cellHeight = HomeGridMetrics.cellHeightDp.coerceIn(70f, 160f)
    val strip = Brush.linearGradient(listOf(Color(0xFF1B2A3A), Color(0xFF6B8CA8), Color(0xFFE8E2D6)))
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val maxPreviewWidth = maxWidth.value * 0.8f
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(PaddingValues(horizontal = 16.dp, vertical = 12.dp)),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            spans.forEach { (spanX, spanY) ->
                val realWidth = cellWidth * spanX
                val realHeight = if (kind == LauncherWidgetKind.QUICK_ADD) cellHeight else cellHeight * spanY
                val scale = minOf(1f, PREVIEW_MAX_HEIGHT / realHeight, maxPreviewWidth / realWidth)
                val outer = config.style.padding.outerDp + config.style.padding.innerDp
                val shown = WidgetSizing.resolve(
                    config.style.density,
                    (realWidth - 2 * outer).roundToInt(),
                    (realHeight - 2 * outer).roundToInt(),
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier
                            .size((realWidth * scale).dp, (realHeight * scale).dp)
                            .background(strip, RoundedCornerShape(12.dp))
                            .clearAndSetSemantics { contentDescription = "Preview at $spanX by $spanY cells: ${shown.label}" }
                            .pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier
                                .requiredSize(realWidth.dp, realHeight.dp)
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                },
                        ) {
                            LauncherWidgetView(
                                config = config,
                                data = data,
                                now = now,
                                use24Hour = use24Hour,
                                callbacks = PREVIEW_CALLBACKS,
                                onLongPress = {},
                                tint = tint,
                            )
                        }
                    }
                    Text(
                        "$spanX × $spanY · ${shown.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp).clearAndSetSemantics {},
                    )
                }
            }
        }
    }
}

private const val PREVIEW_MAX_HEIGHT = 180f
private val PREVIEW_CALLBACKS = LauncherWidgetCallbacks()
