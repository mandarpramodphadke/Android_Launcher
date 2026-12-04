package com.ailauncher.presentation.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.ailauncher.domain.model.WidgetBackground
import com.ailauncher.domain.model.WidgetShape
import com.ailauncher.domain.model.WidgetStyle
import com.ailauncher.presentation.system.CardSegments
import com.ailauncher.presentation.theme.LocalLauncherStyle
import com.ailauncher.presentation.theme.WallpaperTint
import kotlin.math.roundToInt

/*
 * WIDGET_STYLES (1.17): how a launcher widget is drawn — its corners and what is behind it — and
 * text colours that stay readable on that background. On glass and no background the text
 * follows the wallpaper (WallpaperTint), like the clock does.
 */

/** The shape, the background and whether the text on it is light. */
@Immutable
internal data class WidgetLook(
    val shape: Shape,
    val fill: Brush?,
    val edge: Color?,
    val lightContent: Boolean?,
    val shadow: Shadow?,
    /** The solid colour behind the text when it is known (a mostly opaque chosen colour). */
    val ground: Color? = null,
)

private val Ink = Color(0xFF15161A)

internal fun widgetShape(style: WidgetStyle, pill: Boolean): Shape = when {
    style.shape == WidgetShape.SQUARE -> RectangleShape
    pill && style.shape == WidgetShape.ROUNDED -> RoundedCornerShape(50)
    else -> RoundedCornerShape(style.shape.cornerDp.dp)
}

/** [lightContent] null keeps the theme's own colours (the THEME background). */
internal fun widgetLook(style: WidgetStyle, tint: WallpaperTint, pill: Boolean, themeSurface: Color): WidgetLook {
    val shape = widgetShape(style, pill)
    val wallpaperIsDark = !tint.darkText
    return when (style.background) {
        WidgetBackground.THEME -> WidgetLook(shape, Brush.linearGradient(listOf(themeSurface, themeSurface)), null, null, null)
        WidgetBackground.COLOR -> {
            val color = Color(0xFF000000 or style.color.toLong())
            val alpha = style.opacity / 100f
            // Mostly see-through: the wallpaper decides; otherwise whichever ink reads better on the colour.
            val opaque = alpha >= 0.5f
            val light = if (!opaque) wallpaperIsDark else contrast(Color.White, color) >= contrast(Ink, color)
            WidgetLook(
                shape,
                Brush.linearGradient(listOf(color.copy(alpha = alpha), color.copy(alpha = alpha))),
                null,
                light,
                if (opaque) null else tint.shadow,
                ground = if (alpha >= 0.85f) color else null,
            )
        }
        WidgetBackground.GLASS -> if (wallpaperIsDark) {
            WidgetLook(shape, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.18f), Color.White.copy(alpha = 0.08f))), Color.White.copy(alpha = 0.30f), true, null)
        } else {
            WidgetLook(shape, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.62f), Color.White.copy(alpha = 0.42f))), Color.White.copy(alpha = 0.75f), false, null)
        }
        WidgetBackground.TRANSPARENT -> WidgetLook(shape, null, null, wallpaperIsDark, tint.shadow)
    }
}

/** The widget's frame: shape, background, edge, and (for custom looks) readable colours inside. */
@Composable
internal fun StyledWidgetFrame(look: WidgetLook, modifier: Modifier, content: @Composable () -> Unit) {
    var m = modifier
    look.fill?.let { m = m.background(it, look.shape) }
    look.edge?.let { m = m.border(1.dp, it, look.shape) }
    Box(m) {
        val light = look.lightContent
        if (light == null) {
            content()
        } else {
            val base = MaterialTheme.colorScheme
            val scheme = contentScheme(base, light, look.ground)
            val style = LocalLauncherStyle.current
            MaterialTheme(colorScheme = scheme, typography = look.shadow?.let { withShadow(MaterialTheme.typography, it) } ?: MaterialTheme.typography) {
                CompositionLocalProvider(LocalContentColor provides scheme.onSurface, LocalLauncherStyle provides style.copy(dark = light), content = content)
            }
        }
    }
}

/**
 * Text and accents for a light or dark background the theme doesn't know about. [background] is
 * the solid colour behind the text when known; otherwise the darkest or lightest it could be.
 */
internal fun contentScheme(base: ColorScheme, light: Boolean, background: Color? = null): ColorScheme {
    val ink = if (light) Color.White else Ink
    // The theme's accent where it stands out enough, else the ink itself.
    val ground = background ?: if (light) Ink else Color.White
    val accent = if (contrast(base.primary, ground) >= 3.0) base.primary else ink
    return base.copy(
        onSurface = ink,
        onSurfaceVariant = ink.copy(alpha = 0.78f),
        primary = accent,
        onPrimary = if (accent.luminance() > 0.5f) Color(0xFF15161A) else Color.White,
        surfaceContainerHighest = ink.copy(alpha = if (light) 0.22f else 0.14f),
        outline = ink.copy(alpha = 0.6f),
        outlineVariant = ink.copy(alpha = 0.3f),
    )
}

internal fun contrast(a: Color, b: Color): Double {
    val la = a.compositeOver(b).luminance() + 0.05
    val lb = b.luminance() + 0.05
    return if (la > lb) la / lb else lb / la
}

private fun withShadow(t: Typography, shadow: Shadow): Typography {
    fun TextStyle.s() = copy(shadow = shadow)
    return t.copy(
        displayLarge = t.displayLarge.s(), displayMedium = t.displayMedium.s(), displaySmall = t.displaySmall.s(),
        headlineLarge = t.headlineLarge.s(), headlineMedium = t.headlineMedium.s(), headlineSmall = t.headlineSmall.s(),
        titleLarge = t.titleLarge.s(), titleMedium = t.titleMedium.s(), titleSmall = t.titleSmall.s(),
        bodyLarge = t.bodyLarge.s(), bodyMedium = t.bodyMedium.s(), bodySmall = t.bodySmall.s(),
        labelLarge = t.labelLarge.s(), labelMedium = t.labelMedium.s(), labelSmall = t.labelSmall.s(),
    )
}

/** Colours offered for a widget's background (any other one by its hex code). */
internal val WIDGET_SWATCHES = listOf(
    0x000000, 0x1F2933, 0x334155, 0x1E3A5F, 0x2563EB, 0x0F766E, 0x15803D, 0x4D7C0F, 0xB45309,
    0xEA580C, 0xDC2626, 0xE11D48, 0xDB2777, 0x7C3AED, 0x4338CA, 0x78350F, 0xE7E0D3, 0xFFFFFF,
)

/**
 * Picks a widget's corners and background, with a preview on a dark-to-light strip (to show how
 * see-through looks work on any wallpaper). [onApply]'s flag is "every launcher widget".
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WidgetStyleDialog(initial: WidgetStyle, tint: WallpaperTint, onApply: (WidgetStyle, Boolean) -> Unit, onDismiss: () -> Unit) {
    var style by remember(initial) { mutableStateOf(initial) }
    var hex by remember(initial) { mutableStateOf("%06X".format(java.util.Locale.ROOT, initial.color)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Widget style") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                WidgetStylePreview(style, tint)
                Text("Corners", style = MaterialTheme.typography.labelLarge)
                CardSegments(WidgetShape.entries.map { it to if (it == WidgetShape.SOFT) "Slight" else it.label }, style.shape, { style = style.copy(shape = it) })
                Text("Background", style = MaterialTheme.typography.labelLarge)
                CardSegments(WidgetBackground.entries.map { it to it.label }, style.background, { style = style.copy(background = it) }, checkMark = false)
                if (style.background == WidgetBackground.COLOR) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        WIDGET_SWATCHES.forEach { rgb ->
                            val selected = style.color == rgb
                            val color = Color(0xFF000000 or rgb.toLong())
                            Box(
                                Modifier
                                    .size(30.dp)
                                    .background(color, CircleShape)
                                    .border(if (selected) 3.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                    .semantics {
                                        role = Role.RadioButton
                                        this.selected = selected
                                        contentDescription = "Colour #%06X".format(java.util.Locale.ROOT, rgb)
                                    }
                                    .clickable {
                                        style = style.copy(color = rgb)
                                        hex = "%06X".format(java.util.Locale.ROOT, rgb)
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (selected) Icon(Icons.Rounded.Check, null, Modifier.size(16.dp), tint = if (color.luminance() > 0.5f) Color.Black else Color.White)
                            }
                        }
                    }
                    androidx.compose.material3.OutlinedTextField(
                        value = hex,
                        onValueChange = { text ->
                            hex = text.uppercase().filter { it in "0123456789ABCDEF" }.take(6)
                            hex.takeIf { it.length == 6 }?.toIntOrNull(16)?.let { style = style.copy(color = it) }
                        },
                        label = { Text("Any colour (hex, e.g. 1F2933)") },
                        prefix = { Text("#") },
                        singleLine = true,
                    )
                    Text("Opacity ${style.opacity}%", style = MaterialTheme.typography.labelLarge)
                    val slider = remember { SliderState(initial.opacity.toFloat(), 8, WidgetStyle.MIN_OPACITY.toFloat()..100f) }
                    Slider(
                        state = slider,
                        onValueChange = {
                            slider.value = it
                            style = style.copy(opacity = it.roundToInt())
                        },
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = { onApply(style, false) }) { Text("Apply") } },
        dismissButton = {
            Row {
                TextButton(onClick = { onApply(style, true) }) { Text("Apply to all") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

@Composable
private fun WidgetStylePreview(style: WidgetStyle, tint: WallpaperTint) {
    val strip = Brush.horizontalGradient(listOf(Color(0xFF1B2A3A), Color(0xFF6B8CA8), Color(0xFFE8E2D6)))
    Box(Modifier.fillMaxWidth().height(96.dp).background(strip, RoundedCornerShape(12.dp)).padding(12.dp)) {
        val look = widgetLook(style, tint, pill = false, themeSurface = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.94f))
        StyledWidgetFrame(look, Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(28.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("7:00 – 8:00 · 1 h", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Gym", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}
