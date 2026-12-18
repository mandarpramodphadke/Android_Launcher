package com.ailauncher.presentation.home

import android.view.SoundEffectConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.ailauncher.domain.model.BatteryGlance
import com.ailauncher.domain.model.ClockAlignment
import com.ailauncher.domain.model.ClockDesign
import com.ailauncher.domain.model.ClockFace
import com.ailauncher.domain.model.ClockFont
import com.ailauncher.domain.model.ClockPlate
import com.ailauncher.domain.model.ClockRules
import com.ailauncher.domain.model.ClockShadow
import com.ailauncher.domain.model.ClockWeight
import com.ailauncher.domain.model.ClockZones
import com.ailauncher.domain.model.Texture
import com.ailauncher.presentation.theme.BackdropPlan
import com.ailauncher.presentation.theme.LauncherStyle
import com.ailauncher.presentation.theme.LauncherTheme
import com.ailauncher.presentation.theme.StudioColors
import com.ailauncher.presentation.theme.TextureLayer
import com.ailauncher.presentation.theme.ThemeBackdrop
import com.ailauncher.presentation.theme.WallpaperTint
import com.ailauncher.presentation.theme.rgb
import kotlinx.coroutines.delay
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/*
 * CLOCK_STUDIO (1.27): the home clock drawn from the Clock Studio's design: fifteen faces in four
 * families, sized, aligned, coloured and optionally set on a card. It redraws once a minute; only
 * with seconds shown, while the launcher is on screen and not keeping still for battery saver,
 * does it redraw every second.
 */

/**
 * The colours a face draws with: [digits] for the time, [content] and [secondary] for the rest,
 * [accent] (and [accent2], a neighbouring hue for gradients) for highlights, [backing] behind
 * dials and pills. [themeBrush] keeps the theme's own clock colours (Colorful's gradient).
 */
@Immutable
internal data class ClockInk(
    val digits: Color,
    val content: Color,
    val secondary: Color,
    val accent: Color,
    val accent2: Color,
    val onAccent: Color,
    val backing: Color,
    val shadow: Shadow?,
    val themeBrush: Boolean,
)

/** The card behind the clock. */
@Immutable
internal data class ClockPlateLook(val color: Color, val edge: Color?)

@Immutable
internal data class ClockLook(val ink: ClockInk, val plate: ClockPlateLook?, val ground: Color)

/** From this opacity up, the card carries the text (its own text colours, no shadow). */
internal const val PLATE_CARRIES_TEXT = 0.6f

private val NearBlack = Color(0xFF101114)
private val Ink = Color(0xFF111111)

/**
 * The clock's colours for [design] over a wallpaper read as [tint]. Every text colour is checked
 * against what is behind it: 4.5 to 1 on a card that carries the text, the accent 3 to 1 (large
 * digits) on the wallpaper or the card.
 */
internal fun clockLook(design: ClockDesign, tint: WallpaperTint, scheme: ColorScheme): ClockLook {
    val opacity = design.plateOpacity.coerceIn(ClockDesign.MIN_PLATE_OPACITY, 100) / 100f
    val chosen = design.accent?.let(::rgb)
    val wall = if (tint.darkText) Color.White else NearBlack
    val carries = design.plate != ClockPlate.NONE && opacity >= PLATE_CARRIES_TEXT
    val accentPlate = chosen ?: scheme.primary
    val plate = when (design.plate) {
        ClockPlate.NONE -> null
        ClockPlate.SOFT -> ClockPlateLook(scheme.surfaceContainerHigh.copy(alpha = opacity), null)
        ClockPlate.GLASS -> if (tint.darkText) {
            ClockPlateLook(Color.White.copy(alpha = opacity * 0.62f), Color.Black.copy(alpha = 0.12f))
        } else {
            ClockPlateLook(Color.Black.copy(alpha = opacity * 0.5f), Color.White.copy(alpha = 0.22f))
        }
        ClockPlate.ACCENT -> ClockPlateLook(accentPlate.copy(alpha = opacity), null)
    }
    val ground = when {
        !carries || design.plate == ClockPlate.GLASS -> wall
        design.plate == ClockPlate.SOFT -> scheme.surfaceContainerHigh
        else -> accentPlate
    }
    val onAccentPlate = carries && design.plate == ClockPlate.ACCENT
    val content: Color
    val secondary: Color
    when {
        !carries || design.plate == ClockPlate.GLASS -> {
            content = tint.content
            secondary = tint.secondary
        }
        design.plate == ClockPlate.SOFT -> {
            content = StudioColors.readable(scheme.onSurface, ground)
            secondary = StudioColors.readable(scheme.onSurfaceVariant, ground)
        }
        else -> {
            content = if (ground.luminance() > 0.45f) Ink else Color.White
            secondary = content
        }
    }
    val accent = if (onAccentPlate) content else StudioColors.readable(chosen ?: scheme.primary, ground, ACCENT_CONTRAST)
    val accent2 = if (onAccentPlate) content else StudioColors.readable(shiftHue(accent, GRADIENT_HUE_STEP), ground, ACCENT_CONTRAST)
    val shadow = if (carries) {
        null
    } else {
        when (design.shadow) {
            ClockShadow.AUTO -> tint.shadow
            ClockShadow.NONE -> null
            ClockShadow.STRONG -> if (tint.darkText) {
                Shadow(Color(0xD9FFFFFF), Offset(0f, 1f), 3f)
            } else {
                Shadow(Color(0xE6000000), Offset(0f, 2f), 4f)
            }
        }
    }
    val ink = ClockInk(
        digits = if (chosen != null && !onAccentPlate) accent else content,
        content = content,
        secondary = secondary,
        accent = accent,
        accent2 = accent2,
        onAccent = if (accent.luminance() > 0.45f) Ink else Color.White,
        backing = if (carries) content.copy(alpha = 0.08f) else tint.chip,
        shadow = shadow,
        themeBrush = chosen == null && !carries,
    )
    return ClockLook(ink, plate, ground)
}

private const val ACCENT_CONTRAST = 3.0
private const val GRADIENT_HUE_STEP = 48f

/** [color] with its hue turned by [degrees] (lightness and saturation kept). */
internal fun shiftHue(color: Color, degrees: Float): Color {
    val r = color.red
    val g = color.green
    val b = color.blue
    val hi = max(r, max(g, b))
    val lo = min(r, min(g, b))
    val l = (hi + lo) / 2f
    val d = hi - lo
    if (d == 0f) return color
    val s = d / (1f - abs(2f * l - 1f))
    var h = when (hi) {
        r -> 60f * (((g - b) / d) % 6f)
        g -> 60f * ((b - r) / d + 2f)
        else -> 60f * ((r - g) / d + 4f)
    }
    h = ((h + degrees) % 360f + 360f) % 360f
    return Color.hsl(h, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f), color.alpha)
}

/**
 * Scales its content down (from the top start) when it is taller than the room it has, so a big
 * clock never spills over the apps below it.
 */
internal fun Modifier.fitHeight(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
    val room = constraints.maxHeight
    if (room == Constraints.Infinity || placeable.height <= room) {
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    } else {
        val s = room.toFloat() / placeable.height
        layout((placeable.width * s).roundToInt().coerceAtLeast(constraints.minWidth), room) {
            placeable.placeWithLayer(0, 0) {
                scaleX = s
                scaleY = s
                transformOrigin = TransformOrigin(0f, 0f)
            }
        }
    }
}

/** The time to show: [minute] as the home screen ticks it, or every second while [perSecond]. */
@Composable
private fun rememberClockTime(minute: ZonedDateTime, perSecond: Boolean): ZonedDateTime {
    // Previews and screenshots draw the time they are given.
    if (!perSecond || LocalInspectionMode.current) return minute
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val ticking by produceState(minute, minute, lifecycle) {
        // Only while the launcher is on screen: nothing runs behind another app.
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val now = ZonedDateTime.now(minute.zone)
                value = now
                delay(1_000L - now.nano / 1_000_000L)
            }
        }
    }
    return ticking
}

/**
 * The home clock as the Clock Studio designs it. [live] false (previews, screenshots) draws [now]
 * as given and never ticks.
 */
@Composable
internal fun StudioClock(
    now: ZonedDateTime,
    use24Hour: Boolean,
    tint: WallpaperTint,
    style: LauncherStyle,
    battery: BatteryGlance?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    live: Boolean = true,
) {
    val design = style.clockDesign
    val motion = LauncherTheme.tokens.motion
    val perSecond = ClockRules.everySecond(design, motion.pulses)
    val time = if (live) rememberClockTime(now, perSecond) else now
    val scheme = MaterialTheme.colorScheme
    val look = remember(design, tint, scheme) { clockLook(design, tint, scheme) }
    val locale = LocalConfiguration.current.locales[0]
    val zone = design.secondZone?.let { ClockZones.line(time, it, use24Hour, locale) }
    val shownBattery = battery?.takeIf { style.clockBattery }
    val spoken = listOfNotNull(
        time.format(DateTimeFormatter.ofPattern(if (use24Hour) "HH:mm" else "h:mm a", locale)),
        ClockRules.datePattern(design, short = false)?.let { time.format(DateTimeFormatter.ofPattern(it, locale)) },
        shownBattery?.let { if (it.charging) "battery ${it.percent}% charging" else "battery ${it.percent}%" },
        zone,
    ).joinToString(", ")
    val align = when (design.alignment) {
        ClockAlignment.START -> Alignment.TopStart
        ClockAlignment.CENTER -> Alignment.TopCenter
        ClockAlignment.END -> Alignment.TopEnd
    }
    val horizontal = when (design.alignment) {
        ClockAlignment.START -> Alignment.Start
        ClockAlignment.CENTER -> Alignment.CenterHorizontally
        ClockAlignment.END -> Alignment.End
    }
    val shape = RoundedCornerShape(26.dp)
    Box(modifier.fillMaxWidth(), contentAlignment = align) {
        Box(
            Modifier
                .fitHeight()
                .then(
                    look.plate?.let { plate ->
                        Modifier
                            .clip(shape)
                            .background(plate.color)
                            .then(plate.edge?.let { Modifier.border(1.dp, it, shape) } ?: Modifier)
                    } ?: Modifier,
                )
                .combinedClickable(
                    onClickLabel = "Open clock",
                    onLongClickLabel = if (onLongClick != null) "Style the clock" else null,
                    onLongClick = onLongClick,
                    onClick = onClick,
                )
                .semantics { contentDescription = spoken },
        ) {
            if (look.plate != null && design.texture != Texture.NONE) {
                val texture = remember(design.texture, look.ink.content) {
                    BackdropPlan(texture = TextureLayer(design.texture, look.ink.content, PLATE_TEXTURE_ALPHA, 1f, 0))
                }
                ThemeBackdrop(texture, Modifier.matchParentSize())
            }
            ClockFaceBody(
                face = style.clockFace,
                time = time,
                use24Hour = use24Hour,
                look = look,
                style = style,
                tint = tint,
                design = design,
                battery = shownBattery,
                zone = zone,
                seconds = perSecond || (!live && design.seconds),
                horizontal = horizontal,
                animate = motion.movement && live,
                modifier = Modifier
                    .then(if (look.plate != null) Modifier.padding(horizontal = 18.dp, vertical = 12.dp) else Modifier)
                    .clearAndSetSemantics { },
            )
        }
    }
}

private const val PLATE_TEXTURE_ALPHA = 0.32f

private fun TextStyle.withWeight(weight: ClockWeight?): TextStyle = weight?.let { copy(fontWeight = FontWeight(it.weight)) } ?: this

private fun DateTimeFormatter.formatted(time: ZonedDateTime): String = time.format(this)

private fun pattern(p: String, locale: Locale): DateTimeFormatter = DateTimeFormatter.ofPattern(p, locale)

@Composable
private fun ClockFaceBody(
    face: ClockFace,
    time: ZonedDateTime,
    use24Hour: Boolean,
    look: ClockLook,
    style: LauncherStyle,
    tint: WallpaperTint,
    design: ClockDesign,
    battery: BatteryGlance?,
    zone: String?,
    seconds: Boolean,
    horizontal: Alignment.Horizontal,
    animate: Boolean,
    modifier: Modifier,
) {
    val ink = look.ink
    val locale = LocalConfiguration.current.locales[0]
    val scale = design.scale
    val font = style.clockFont
    val hhmm = pattern(if (use24Hour) "HH:mm" else "h:mm", locale).formatted(time)
    val meridiem = if (use24Hour) null else pattern("a", locale).formatted(time)
    val ss = pattern("ss", locale).formatted(time)
    val batteryText = battery?.let { if (it.charging) "${it.percent}% charging" else "${it.percent}%" }
    fun dateText(short: Boolean): String? = listOfNotNull(
        ClockRules.datePattern(design, short)?.let { pattern(it, locale).formatted(time) },
        batteryText,
    ).joinToString(" · ").ifEmpty { null }
    val shadow = ink.shadow ?: Shadow.None
    val dateStyle = MaterialTheme.typography.titleMedium.copy(
        shadow = shadow,
        fontWeight = FontWeight.Medium,
        fontSize = MaterialTheme.typography.titleMedium.fontSize * subScale(scale),
        color = ink.secondary,
    )
    val zoneStyle = MaterialTheme.typography.labelLarge.copy(shadow = shadow, color = ink.secondary, fontSize = MaterialTheme.typography.labelLarge.fontSize * subScale(scale))
    val textAlign = when (horizontal) {
        Alignment.CenterHorizontally -> TextAlign.Center
        Alignment.End -> TextAlign.End
        else -> TextAlign.Start
    }

    @Composable
    fun SubLines(date: String?, top: Dp = 0.dp) {
        if (date == null && zone == null) return
        Column(Modifier.padding(top = top), horizontalAlignment = horizontal) {
            date?.let { Text(it, style = dateStyle, textAlign = textAlign) }
            zone?.let { Text(it, style = zoneStyle, textAlign = textAlign) }
        }
    }

    @Composable
    fun Seconds(size: Float, bottom: Dp) {
        if (!seconds) return
        Text(
            ":$ss",
            style = TextStyle(fontSize = size.sp, color = ink.secondary, shadow = shadow, fontWeight = FontWeight.Light).withClockFont(font),
            modifier = Modifier.padding(bottom = bottom),
        )
    }

    when (face) {
        ClockFace.CLASSIC -> Column(modifier, horizontalAlignment = horizontal) {
            val base = clockTextStyle(tint, style)
            val digits = base.copy(fontSize = base.fontSize * scale, shadow = shadow)
                .withClockFont(font)
                .withWeight(design.weight)
                .let { if (ink.themeBrush) it else it.copy(color = ink.digits) }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(hhmm, style = digits)
                Seconds(base.fontSize.value * scale * 0.34f, bottom = (if (style.minimal) 11.dp else 14.dp) * scale)
                meridiem?.let {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        it,
                        style = TextStyle(fontSize = (20 * scale).sp, color = ink.secondary, shadow = shadow),
                        modifier = Modifier.padding(bottom = (if (style.minimal) 11.dp else 14.dp) * scale),
                    )
                }
            }
            SubLines(dateText(short = false))
        }
        ClockFace.BOLD -> Column(modifier, horizontalAlignment = horizontal) {
            val digits = TextStyle(
                fontSize = (84 * scale).sp,
                lineHeight = (84 * scale).sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-3 * scale).sp,
                color = ink.digits,
                shadow = shadow,
            ).withClockFont(font).withWeight(design.weight)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(hhmm, style = digits)
                Seconds(28 * scale, bottom = 12.dp * scale)
                meridiem?.let { Text(" $it", style = TextStyle(fontSize = (20 * scale).sp, fontWeight = FontWeight.Bold, color = ink.secondary, shadow = shadow), modifier = Modifier.padding(bottom = 12.dp * scale)) }
            }
            dateText(short = true)?.let {
                Text(
                    it.uppercase(locale),
                    style = dateStyle.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp, fontSize = dateStyle.fontSize * 0.9f),
                    textAlign = textAlign,
                )
            }
            zone?.let { Text(it, style = zoneStyle, textAlign = textAlign) }
        }
        ClockFace.SLIM -> Column(modifier, horizontalAlignment = horizontal) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    hhmm,
                    style = TextStyle(fontSize = (40 * scale).sp, fontWeight = FontWeight.Thin, color = ink.digits, shadow = shadow).withClockFont(font).withWeight(design.weight),
                )
                Seconds(16 * scale, bottom = 6.dp * scale)
                meridiem?.let { Text(" $it", style = TextStyle(fontSize = (14 * scale).sp, color = ink.secondary, shadow = shadow), modifier = Modifier.padding(bottom = 7.dp * scale)) }
                dateText(short = true)?.let {
                    Spacer(Modifier.width(12.dp))
                    Text(it, style = dateStyle, modifier = Modifier.padding(bottom = 7.dp * scale))
                }
            }
            zone?.let { Text(it, style = zoneStyle, textAlign = textAlign) }
        }
        ClockFace.STACKED -> Column(modifier, horizontalAlignment = horizontal) {
            val digits = TextStyle(
                fontSize = (54 * scale).sp,
                lineHeight = (52 * scale).sp,
                fontWeight = FontWeight.Light,
                letterSpacing = (-1).sp,
                color = ink.content,
                shadow = shadow,
            ).withClockFont(font).withWeight(design.weight)
            Text(pattern(if (use24Hour) "HH" else "hh", locale).formatted(time), style = digits)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(pattern("mm", locale).formatted(time), style = digits.copy(color = if (design.accent != null) ink.accent else ink.secondary))
                Seconds(22 * scale, bottom = 8.dp * scale)
                meridiem?.let { Text(" $it", style = TextStyle(fontSize = (16 * scale).sp, color = ink.secondary, shadow = shadow), modifier = Modifier.padding(bottom = 8.dp * scale)) }
            }
            SubLines(dateText(short = true))
        }
        ClockFace.SPLIT -> Row(modifier, verticalAlignment = Alignment.CenterVertically) {
            Text(
                pattern(if (use24Hour) "HH" else "h", locale).formatted(time),
                style = TextStyle(fontSize = (76 * scale).sp, lineHeight = (76 * scale).sp, fontWeight = FontWeight.Light, letterSpacing = (-2).sp, color = ink.content, shadow = shadow)
                    .withClockFont(font).withWeight(design.weight),
            )
            Spacer(Modifier.width(12.dp * scale))
            Box(Modifier.width(3.dp).height(64.dp * scale).clip(RoundedCornerShape(2.dp)).background(ink.accent))
            Spacer(Modifier.width(14.dp * scale))
            Column {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        pattern("mm", locale).formatted(time),
                        style = TextStyle(fontSize = (36 * scale).sp, lineHeight = (38 * scale).sp, fontWeight = FontWeight.Medium, color = ink.accent, shadow = shadow).withClockFont(font),
                    )
                    Seconds(16 * scale, bottom = 4.dp * scale)
                    meridiem?.let { Text(" $it", style = TextStyle(fontSize = (14 * scale).sp, color = ink.secondary, shadow = shadow), modifier = Modifier.padding(bottom = 5.dp * scale)) }
                }
                dateText(short = true)?.let { Text(it, style = dateStyle) }
                zone?.let { Text(it, style = zoneStyle) }
            }
        }
        ClockFace.ANALOG, ClockFace.DIAL_MINIMAL, ClockFace.DIAL_GEOMETRIC, ClockFace.DIAL_THIN, ClockFace.DIAL_ACCENT ->
            Row(modifier, verticalAlignment = Alignment.CenterVertically) {
                StudioDial(face, time, ink, seconds, Modifier.size(104.dp * scale))
                val day = if (design.showDay) pattern("EEEE", locale).formatted(time) else null
                val date = if (design.showDate) pattern("d MMMM", locale).formatted(time) else null
                if (day != null || date != null || batteryText != null || zone != null) {
                    Spacer(Modifier.width(18.dp))
                    Column {
                        day?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    shadow = shadow,
                                    fontWeight = FontWeight.Medium,
                                    color = ink.content,
                                    fontSize = MaterialTheme.typography.headlineSmall.fontSize * subScale(scale),
                                ).withClockFont(font),
                            )
                        }
                        date?.let { Text(it, style = dateStyle) }
                        batteryText?.let { Text(it, style = dateStyle) }
                        zone?.let { Text(it, style = zoneStyle) }
                    }
                }
            }
        ClockFace.FLIP -> Column(modifier, horizontalAlignment = horizontal) {
            val card = if (design.accent != null) ink.accent else FlipCardColor
            val onCard = if (design.accent != null) ink.onAccent else Color.White
            val digits = TextStyle(fontSize = (60 * scale).sp, lineHeight = (60 * scale).sp, fontWeight = FontWeight.Bold, color = onCard).withClockFont(font).withWeight(design.weight)
            val size = Size(78f * scale, 96f * scale)
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp * scale)) {
                FlipCard(pattern(if (use24Hour) "HH" else "hh", locale).formatted(time), size, digits, card, animate, sound = false)
                FlipCard(pattern("mm", locale).formatted(time), size, digits, card, animate, sound = design.flipSound)
                if (seconds || meridiem != null) {
                    Column(Modifier.padding(bottom = 4.dp)) {
                        meridiem?.let { Text(it, style = TextStyle(fontSize = (15 * scale).sp, fontWeight = FontWeight.Bold, color = ink.secondary, shadow = shadow)) }
                        if (seconds) Text(ss, style = TextStyle(fontSize = (20 * scale).sp, fontWeight = FontWeight.Medium, color = ink.secondary, shadow = shadow).withClockFont(font))
                    }
                }
            }
            SubLines(dateText(short = false), top = 8.dp)
        }
        ClockFace.WORDS -> Column(modifier, horizontalAlignment = horizontal) {
            val (hour, minutes) = timeInWords(time)
            val words = TextStyle(fontSize = (36 * scale).sp, lineHeight = (40 * scale).sp, color = ink.content, shadow = shadow).withClockFont(font)
            Text(hour, style = words.copy(color = ink.digits, fontWeight = if (font == ClockFont.BOLD) FontWeight.Black else FontWeight.SemiBold).withWeight(design.weight), textAlign = textAlign)
            Text(minutes, style = words.copy(fontWeight = if (font == ClockFont.BOLD) FontWeight.Bold else FontWeight.Light, color = ink.secondary), textAlign = textAlign)
            SubLines(dateText(short = false), top = 2.dp)
        }
        ClockFace.GRADIENT -> Column(modifier, horizontalAlignment = horizontal) {
            val digits = TextStyle(
                fontSize = (80 * scale).sp,
                lineHeight = (82 * scale).sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-2).sp,
                brush = Brush.linearGradient(listOf(ink.accent, ink.accent2)),
                shadow = shadow,
            ).withClockFont(font).withWeight(design.weight)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(hhmm, style = digits)
                Seconds(26 * scale, bottom = 14.dp * scale)
                meridiem?.let { Text(" $it", style = TextStyle(fontSize = (20 * scale).sp, color = ink.secondary, shadow = shadow), modifier = Modifier.padding(bottom = 14.dp * scale)) }
            }
            SubLines(dateText(short = false))
        }
        ClockFace.CIRCULAR -> Column(modifier, horizontalAlignment = horizontal) {
            val progress = if (seconds) time.second / 60f else (time.minute + time.second / 60f) / 60f
            Box(Modifier.size(150.dp * scale), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = 7.dp.toPx() * scale
                    val inset = stroke / 2f
                    val arcSize = Size(size.width - stroke, size.height - stroke)
                    drawCircle(ink.backing, radius = size.minDimension / 2f - stroke)
                    drawArc(ink.content.copy(alpha = 0.22f), -90f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
                    drawArc(ink.accent, -90f, 360f * progress, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        hhmm,
                        style = TextStyle(fontSize = (40 * scale).sp, lineHeight = (42 * scale).sp, fontWeight = FontWeight.Light, color = ink.digits, shadow = shadow)
                            .withClockFont(font).withWeight(design.weight),
                    )
                    val under = listOfNotNull(meridiem, if (seconds) ss else null).joinToString(" ")
                    if (under.isNotEmpty()) Text(under, style = TextStyle(fontSize = (14 * scale).sp, color = ink.secondary, shadow = shadow))
                }
            }
            SubLines(dateText(short = false), top = 6.dp)
        }
        ClockFace.FLOATING -> Column(modifier, horizontalAlignment = horizontal) {
            val lift = with(LocalDensity.current) { (10.dp * scale).toPx() }
            val float = Shadow(Color.Black.copy(alpha = if (tint.darkText) 0.22f else 0.42f), Offset(0f, lift), FLOAT_BLUR)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    hhmm,
                    style = TextStyle(fontSize = (78 * scale).sp, lineHeight = (80 * scale).sp, fontWeight = FontWeight.Light, letterSpacing = (-2).sp, color = ink.digits, shadow = float)
                        .withClockFont(font).withWeight(design.weight),
                )
                Seconds(26 * scale, bottom = 14.dp * scale)
                meridiem?.let { Text(" $it", style = TextStyle(fontSize = (20 * scale).sp, color = ink.secondary, shadow = shadow), modifier = Modifier.padding(bottom = 14.dp * scale)) }
            }
            val pill = listOfNotNull(dateText(short = true), zone).joinToString(" · ")
            if (pill.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    pill,
                    style = dateStyle.copy(shadow = Shadow.None, color = ink.content, fontSize = dateStyle.fontSize * 0.92f),
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(ink.backing).padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
        }
    }
}

/** Text under the time grows more slowly than the digits. */
private fun subScale(scale: Float): Float = 0.8f + 0.2f * scale

internal val FlipCardColor = Color(0xEB1E1F24)
private const val FLOAT_BLUR = 18f
private const val FLIP_MILLIS = 560

/**
 * One card of the flip clock. When [value] changes, the old value's top half folds down and the
 * new value's bottom half lands, as on a split-flap clock; with movement off it changes at once.
 * [sound] plays Android's click (silent unless touch sounds are on).
 */
@Composable
internal fun FlipCard(value: String, size: Size, style: TextStyle, card: Color, animate: Boolean, sound: Boolean) {
    var shown by remember { mutableStateOf(value) }
    var previous by remember { mutableStateOf(value) }
    val turn = remember { Animatable(1f) }
    val view = LocalView.current
    LaunchedEffect(value) {
        if (value == shown) return@LaunchedEffect
        previous = shown
        shown = value
        if (sound) view.playSoundEffect(SoundEffectConstants.CLICK)
        if (animate) {
            turn.snapTo(0f)
            turn.animateTo(1f, tween(FLIP_MILLIS, easing = FastOutSlowInEasing))
        } else {
            turn.snapTo(1f)
        }
    }
    val p = turn.value
    val shape = RoundedCornerShape(12.dp)
    val density = LocalDensity.current.density
    Box(Modifier.size(size.width.dp, size.height.dp)) {
        FlipHalf(shown, top = true, style, card, shape)
        FlipHalf(if (p >= 1f) shown else previous, top = false, style, card, shape)
        if (p < 0.5f) {
            FlipHalf(previous, top = true, style, card, shape, Modifier.graphicsLayer {
                rotationX = -180f * p
                cameraDistance = 16f * density
            })
        } else if (p < 1f) {
            FlipHalf(shown, top = false, style, card, shape, Modifier.graphicsLayer {
                rotationX = 180f * (1f - p)
                cameraDistance = 16f * density
            })
        }
        // The hinge between the halves.
        Box(Modifier.align(Alignment.Center).fillMaxWidth().height(1.5.dp).background(Color.Black.copy(alpha = 0.4f)))
    }
}

@Composable
private fun FlipHalf(text: String, top: Boolean, style: TextStyle, card: Color, shape: Shape, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxSize()
            .drawWithContent {
                val half = size.height / 2f
                clipRect(top = if (top) 0f else half, bottom = if (top) half else size.height) { this@drawWithContent.drawContent() }
            }
            .background(card, shape),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = style, textAlign = TextAlign.Center)
    }
}

/** The dials of the analog faces, in [ink]'s colours; a second hand when [seconds]. */
@Composable
internal fun StudioDial(face: ClockFace, time: ZonedDateTime, ink: ClockInk, seconds: Boolean, modifier: Modifier) {
    Canvas(modifier) {
        val r = size.minDimension / 2f
        val c = center
        val hands = if (face == ClockFace.DIAL_ACCENT) ink.onAccent else ink.digits
        when (face) {
            ClockFace.DIAL_MINIMAL -> {
                for (i in 0 until 4) drawCircle(ink.content, radius = 3.dp.toPx(), center = c + polar(i * PI / 2, r - 6.dp.toPx()))
            }
            ClockFace.DIAL_GEOMETRIC -> {
                drawRoundRect(ink.backing, cornerRadius = CornerRadius(r * 0.32f))
                for (i in 0 until 12) {
                    val quarter = i % 3 == 0
                    tick(c, i * PI / 6, r - 8.dp.toPx(), if (quarter) 12.dp.toPx() else 6.dp.toPx(), if (quarter) 4.dp.toPx() else 2.dp.toPx(), if (quarter) ink.accent else ink.secondary)
                }
            }
            ClockFace.DIAL_THIN -> {
                drawCircle(ink.content.copy(alpha = 0.7f), radius = r - 0.5.dp.toPx(), style = Stroke(1.dp.toPx()))
                for (i in 0 until 60) {
                    val five = i % 5 == 0
                    tick(c, i * PI / 30, r - 3.dp.toPx(), if (five) 8.dp.toPx() else 4.dp.toPx(), if (five) 1.5.dp.toPx() else 0.8.dp.toPx(), if (five) ink.content else ink.secondary.copy(alpha = 0.7f))
                }
            }
            ClockFace.DIAL_ACCENT -> {
                drawCircle(ink.accent, radius = r)
                for (i in 0 until 12) drawCircle(ink.onAccent.copy(alpha = if (i % 3 == 0) 0.95f else 0.55f), radius = (if (i % 3 == 0) 3 else 2).dp.toPx(), center = c + polar(i * PI / 6, r - 9.dp.toPx()))
            }
            else -> {
                // The 1.7 dial.
                drawCircle(ink.backing, radius = r)
                drawCircle(ink.content.copy(alpha = 0.55f), radius = r - 1.dp.toPx(), style = Stroke(1.5.dp.toPx()))
                for (i in 0 until 12) {
                    val quarter = i % 3 == 0
                    tick(c, i * PI / 6, r - 6.dp.toPx(), if (quarter) 8.dp.toPx() else 4.dp.toPx(), if (quarter) 2.5.dp.toPx() else 1.5.dp.toPx(), if (quarter) ink.content else ink.secondary)
                }
            }
        }
        val thin = face == ClockFace.DIAL_THIN
        val minutes = time.minute + time.second / 60.0
        val hours = (time.hour % 12) + minutes / 60.0
        hand(c, hours * PI / 6, r * 0.5f, if (thin) 2.dp.toPx() else 4.dp.toPx(), hands)
        hand(c, minutes * PI / 30, r * 0.74f, if (thin) 1.5.dp.toPx() else 2.5.dp.toPx(), if (face == ClockFace.DIAL_MINIMAL || face == ClockFace.DIAL_THIN) ink.accent else hands)
        if (seconds) {
            val second = if (face == ClockFace.DIAL_ACCENT) ink.onAccent else ink.accent
            hand(c, time.second * PI / 30, r * 0.84f, 1.dp.toPx(), second)
        }
        drawCircle(hands, radius = (if (thin) 2.5 else 3.5).dp.toPx(), center = c)
    }
}

private fun DrawScope.tick(center: Offset, angle: Double, outer: Float, length: Float, width: Float, color: Color) {
    drawLine(color, start = center + polar(angle, outer - length), end = center + polar(angle, outer), strokeWidth = width, cap = StrokeCap.Round)
}

private fun DrawScope.hand(center: Offset, angle: Double, length: Float, width: Float, color: Color) {
    drawLine(color, start = center, end = center + polar(angle, length), strokeWidth = width, cap = StrokeCap.Round)
}
