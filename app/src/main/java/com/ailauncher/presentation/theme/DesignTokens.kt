package com.ailauncher.presentation.theme

import android.graphics.Typeface
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.ailauncher.BuildConfig
import com.ailauncher.domain.model.CardStyle
import com.ailauncher.domain.model.CornerStyle
import com.ailauncher.domain.model.Density
import com.ailauncher.domain.model.LaunchStyle
import com.ailauncher.domain.model.MotionLevel
import com.ailauncher.domain.model.MotionPlan
import com.ailauncher.domain.model.ThemeLook
import com.ailauncher.domain.model.TypeStyle
import kotlin.math.roundToInt

/*
 * THEME_STUDIO (1.18): the design tokens. Screens take spacing, corners, motion and card treatment
 * from here instead of choosing their own numbers, so a theme or the theme editor changes them all
 * at once. See docs/DESIGN_SYSTEM.md.
 */

/** The spacing scale (a 4 dp rhythm), multiplied by the density. */
@Immutable
data class Spacing(
    val xxs: Dp = 2.dp,
    val xs: Dp = 4.dp,
    val s: Dp = 8.dp,
    val m: Dp = 12.dp,
    val l: Dp = 16.dp,
    val xl: Dp = 24.dp,
    val xxl: Dp = 32.dp,
) {
    companion object {
        fun scaled(scale: Float): Spacing = Spacing(
            xxs = 2.dp,
            xs = (4 * scale).dp,
            s = (8 * scale).dp,
            m = (12 * scale).dp,
            l = (16 * scale).dp,
            xl = (24 * scale).dp,
            xxl = (32 * scale).dp,
        )
    }
}

/** The corner scale, multiplied by the corner style. Chips and pills keep their own full rounding. */
@Immutable
data class Radii(
    val xs: Dp = 4.dp,
    val s: Dp = 8.dp,
    val m: Dp = 12.dp,
    val l: Dp = 16.dp,
    val xl: Dp = 24.dp,
) {
    companion object {
        fun scaled(scale: Float): Radii = Radii((4 * scale).dp, (8 * scale).dp, (12 * scale).dp, (16 * scale).dp, (24 * scale).dp)
    }
}

/**
 * Durations and curves for each [MotionLevel]; Minimal is instant. MOTION_ENGINE (1.26) adds
 * Enhanced (springs with a slight settle and more depth), a [speed] factor, haptics, the app launch
 * style, and [continuous] effects that battery saver can turn off (see MotionRules).
 */
@Immutable
data class MotionTokens(
    val level: MotionLevel = MotionLevel.STANDARD,
    /** Multiplies durations; springs slow down to match. */
    val speed: Float = 1f,
    /** A light tick when something opens or snaps into place. */
    val haptics: Boolean = false,
    /** Blur, pulsing indicators and other effects that keep drawing. */
    val continuous: Boolean = true,
    val launch: LaunchStyle = LaunchStyle.FROM_ICON,
    /** Folders open out of their icon instead of as a sheet. */
    val foldersFromIcon: Boolean = false,
    /** LOW_POWER_VISUALS: the light look is on now. */
    val lowPower: Boolean = false,
) {
    val short: Int get() = scaled(when (level) { MotionLevel.ENHANCED, MotionLevel.STANDARD -> 120; MotionLevel.REDUCED -> 90; MotionLevel.MINIMAL -> 0 })
    val medium: Int get() = scaled(when (level) { MotionLevel.ENHANCED, MotionLevel.STANDARD -> 220; MotionLevel.REDUCED -> 140; MotionLevel.MINIMAL -> 0 })
    val long: Int get() = scaled(when (level) { MotionLevel.ENHANCED -> 400; MotionLevel.STANDARD -> 360; MotionLevel.REDUCED -> 200; MotionLevel.MINIMAL -> 0 })

    private fun scaled(millis: Int): Int = (millis * speed).roundToInt()

    /** Slides, scale and springs only at Enhanced and Standard; the other levels fade or cut. */
    val movement: Boolean get() = !level.reduced

    /** How far the home screen steps back behind a screen or panel (1 = not at all). */
    val depthScale: Float get() = when (level) { MotionLevel.ENHANCED -> 0.92f; MotionLevel.STANDARD -> HOME_SCALE; else -> 1f }

    fun <T> standard(): FiniteAnimationSpec<T> = if (medium == 0) snap() else tween(medium, easing = FastOutSlowInEasing)
    fun <T> quick(): FiniteAnimationSpec<T> = if (short == 0) snap() else tween(short, easing = FastOutSlowInEasing)

    /** Springs slow down with [speed] the way durations stretch (stiffness goes with 1/time²). */
    private val stiffness: Float get() = Spring.StiffnessMediumLow / (speed * speed)

    /** A gentle spring at Standard (a slight settle at Enhanced), a short tween otherwise. */
    fun <T> settle(): FiniteAnimationSpec<T> = when (level) {
        MotionLevel.ENHANCED -> spring(dampingRatio = ENHANCED_DAMPING, stiffness = stiffness)
        MotionLevel.STANDARD -> spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = stiffness)
        MotionLevel.REDUCED -> tween(short)
        MotionLevel.MINIMAL -> snap()
    }

    // MOTION_SYSTEM (1.22): the motion language for transitions. Only Enhanced settles with a slight bounce.

    /** Something moving or resizing into place (drawer, panels, app launch, a card opening). */
    fun <T> spatial(visibilityThreshold: T? = null): FiniteAnimationSpec<T> = when (level) {
        MotionLevel.ENHANCED -> spring(dampingRatio = ENHANCED_DAMPING, stiffness = stiffness, visibilityThreshold = visibilityThreshold)
        MotionLevel.STANDARD -> spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = stiffness, visibilityThreshold = visibilityThreshold)
        MotionLevel.REDUCED -> tween(medium, easing = FastOutSlowInEasing)
        MotionLevel.MINIMAL -> snap()
    }

    /** A loading indicator may pulse, except at Minimal and while battery saver lightens effects. */
    val pulses: Boolean get() = level != MotionLevel.MINIMAL && continuous

    /** A screen opening: from the end edge ([slide]) or fading while moving, fading at Reduced, at once at Minimal. */
    fun screenEnter(slide: Boolean): EnterTransition = when (level) {
        MotionLevel.ENHANCED, MotionLevel.STANDARD ->
            if (slide) slideInHorizontally(spatial(IntOffset.VisibilityThreshold)) { it } + fadeIn(tween(medium)) else fadeIn(tween(medium))
        MotionLevel.REDUCED -> fadeIn(tween(short))
        MotionLevel.MINIMAL -> EnterTransition.None
    }

    /** A screen closing: back to the end edge ([slide]) or fading. */
    fun screenExit(slide: Boolean): ExitTransition = when (level) {
        MotionLevel.ENHANCED, MotionLevel.STANDARD ->
            if (slide) slideOutHorizontally(spatial(IntOffset.VisibilityThreshold)) { it } + fadeOut(tween(medium)) else fadeOut(tween(short))
        MotionLevel.REDUCED -> fadeOut(tween(short))
        MotionLevel.MINIMAL -> ExitTransition.None
    }

    /** The home screen stepping back a little while another screen opens over it. */
    fun homeExit(): ExitTransition = when (level) {
        MotionLevel.ENHANCED, MotionLevel.STANDARD -> fadeOut(tween(medium)) + scaleOut(spatial(), targetScale = depthScale)
        MotionLevel.REDUCED -> fadeOut(tween(short))
        MotionLevel.MINIMAL -> ExitTransition.None
    }

    /** ... and coming forward again. */
    fun homeEnter(): EnterTransition = when (level) {
        MotionLevel.ENHANCED, MotionLevel.STANDARD -> fadeIn(tween(medium)) + scaleIn(spatial(), initialScale = depthScale)
        MotionLevel.REDUCED -> fadeIn(tween(short))
        MotionLevel.MINIMAL -> EnterTransition.None
    }

    /** Content appearing in place (search results, a hint): a short fade, none at Minimal. */
    fun enterFade(): EnterTransition = if (level == MotionLevel.MINIMAL) EnterTransition.None else fadeIn(tween(short))

    fun exitFade(): ExitTransition = if (level == MotionLevel.MINIMAL) ExitTransition.None else fadeOut(tween(short))

    /** A panel unfolding (a card's details, a menu): it grows while moving, fades at Reduced. */
    fun unfold(): EnterTransition = when (level) {
        MotionLevel.ENHANCED, MotionLevel.STANDARD -> fadeIn(tween(short)) + expandVertically(spatial(IntSize.VisibilityThreshold))
        MotionLevel.REDUCED -> fadeIn(tween(short))
        MotionLevel.MINIMAL -> EnterTransition.None
    }

    fun fold(): ExitTransition = when (level) {
        MotionLevel.ENHANCED, MotionLevel.STANDARD -> fadeOut(tween(short)) + shrinkVertically(spatial(IntSize.VisibilityThreshold))
        MotionLevel.REDUCED -> fadeOut(tween(short))
        MotionLevel.MINIMAL -> ExitTransition.None
    }

    /** A card or list changing size. */
    fun resize(): FiniteAnimationSpec<IntSize> = spatial(IntSize.VisibilityThreshold)

    companion object {
        private const val HOME_SCALE = 0.96f

        /** Enhanced springs settle with one small overshoot. */
        const val ENHANCED_DAMPING = 0.8f

        fun of(plan: MotionPlan): MotionTokens =
            MotionTokens(plan.level, plan.speed, plan.haptics, plan.continuousEffects, plan.launch, plan.foldersFromIcon, plan.lowPower)
    }
}

/** Elevation steps; Material's tonal elevation does the rest. */
object Elevation {
    val none: Dp = 0.dp
    val low: Dp = 1.dp
    val mid: Dp = 3.dp
    val high: Dp = 6.dp
}

/** Everything a component needs to draw itself in the current look. */
@Immutable
data class DesignTokens(
    val spacing: Spacing = Spacing(),
    val radii: Radii = Radii(),
    val motion: MotionTokens = MotionTokens(),
    val cards: CardStyle = CardStyle.FILLED,
    val type: TypeStyle = TypeStyle.STANDARD,
    val density: Density = Density.COMFORTABLE,
    val corners: CornerStyle = CornerStyle.ROUNDED,
    /** Hairline separators and outlines. */
    val hairline: Dp = 1.dp,
) {
    companion object {
        fun of(look: ThemeLook, motion: MotionLevel): DesignTokens = of(look, MotionTokens(motion))

        fun of(look: ThemeLook, motion: MotionTokens): DesignTokens = DesignTokens(
            spacing = Spacing.scaled(look.density.scale),
            radii = Radii.scaled(look.corners.scale),
            motion = motion,
            cards = look.cards,
            type = look.type,
            density = look.density,
            corners = look.corners,
        )
    }
}

val LocalTokens = staticCompositionLocalOf { DesignTokens() }

/** `LauncherTheme.tokens.spacing.l` and so on, next to MaterialTheme. */
object LauncherTheme {
    val tokens: DesignTokens
        @Composable @ReadOnlyComposable
        get() = LocalTokens.current

    /** MOTION_SYSTEM: the motion tokens, or null without the feature (callers keep their 1.21 motion). */
    val motion: MotionTokens?
        @Composable @ReadOnlyComposable
        get() = if (BuildConfig.MOTION_SYSTEM) LocalTokens.current.motion else null
}

/** Material's shape scale for a corner style (dialogs, cards, menus, text fields). */
fun shapesFor(corners: CornerStyle): Shapes {
    val k = corners.scale
    return Shapes(
        extraSmall = RoundedCornerShape((4 * k).dp),
        small = RoundedCornerShape((8 * k).dp),
        medium = RoundedCornerShape((12 * k).dp),
        large = RoundedCornerShape((16 * k).dp),
        extraLarge = RoundedCornerShape((28 * k).dp),
    )
}

/** The type scale for a [TypeStyle]. Only Android's own font families: nothing is downloaded. */
fun typographyFor(type: TypeStyle): Typography = when (type) {
    TypeStyle.STANDARD -> Typography()
    TypeStyle.MONO -> monospaceTypography
    TypeStyle.TECHNICAL -> technicalTypography
    TypeStyle.EDITORIAL -> editorialTypography
    TypeStyle.CONDENSED -> condensedTypography
    TypeStyle.BOLD -> boldTypography
}

private fun Typography.map(
    display: (TextStyle) -> TextStyle = { it },
    title: (TextStyle) -> TextStyle = { it },
    body: (TextStyle) -> TextStyle = { it },
    label: (TextStyle) -> TextStyle = { it },
): Typography = copy(
    displayLarge = display(displayLarge), displayMedium = display(displayMedium), displaySmall = display(displaySmall),
    headlineLarge = display(headlineLarge), headlineMedium = display(headlineMedium), headlineSmall = display(headlineSmall),
    titleLarge = title(titleLarge), titleMedium = title(titleMedium), titleSmall = title(titleSmall),
    bodyLarge = body(bodyLarge), bodyMedium = body(bodyMedium), bodySmall = body(bodySmall),
    labelLarge = label(labelLarge), labelMedium = label(labelMedium), labelSmall = label(labelSmall),
)

private val monospaceTypography: Typography by lazy {
    val mono: (TextStyle) -> TextStyle = { it.copy(fontFamily = FontFamily.Monospace) }
    Typography().map(mono, mono, mono, mono)
}

/** Technical: sans-serif text, monospace labels and figures (status lines, metrics, chips). */
private val technicalTypography: Typography by lazy {
    Typography().map(
        display = { it.copy(fontWeight = FontWeight.Light) },
        label = { it.copy(fontFamily = FontFamily.Monospace, letterSpacing = 0.02.em) },
    )
}

/** Editorial: serif display and titles, roomy line height for reading. */
private val editorialTypography: Typography by lazy {
    Typography().map(
        display = { it.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Normal) },
        title = { it.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Medium) },
        body = { it.copy(lineHeight = it.lineHeight * 1.08f) },
    )
}

/** THEME_PRESETS_2 (1.25): heavy display and titles, plain body text, firm labels. */
private val boldTypography: Typography by lazy {
    Typography().map(
        display = { it.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.01).em) },
        title = { it.copy(fontWeight = FontWeight.Bold) },
        label = { it.copy(fontWeight = FontWeight.SemiBold) },
    )
}

private val condensedTypography: Typography by lazy {
    val condensed = FontFamily(Typeface.create("sans-serif-condensed", Typeface.NORMAL))
    val apply: (TextStyle) -> TextStyle = { it.copy(fontFamily = condensed) }
    Typography().map(apply, apply, apply, apply)
}
