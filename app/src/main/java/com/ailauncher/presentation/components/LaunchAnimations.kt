package com.ailauncher.presentation.components

import android.app.ActivityOptions
import android.content.Context
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalView
import com.ailauncher.BuildConfig
import com.ailauncher.R
import com.ailauncher.domain.model.AppInfo
import com.ailauncher.domain.model.LaunchStyle
import com.ailauncher.presentation.theme.LauncherTheme
import kotlin.math.roundToInt

/**
 * Turns a tapped icon's bounds (in root coordinates, from onGloballyPositioned) into a
 * [LaunchRequest] whose ActivityOptions reveal the app from the icon (clip reveal, falling back to
 * a scale-up), plus the screen-space source bounds LauncherApps expects. MOTION_ENGINE (1.26): the
 * user's app launch style instead (see [launchOptions]).
 */
@Composable
fun rememberLaunchRequestFactory(): (AppInfo, Rect) -> LaunchRequest {
    val target = rememberLaunchTargetFactory()
    return remember(target) {
        { app, bounds ->
            val (screenBounds, options) = target(bounds)
            LaunchRequest(app, screenBounds, options)
        }
    }
}

/** Where a launch starts on screen (null when the icon's bounds are unknown) and its ActivityOptions. */
data class LaunchTarget(val sourceBounds: android.graphics.Rect?, val options: android.os.Bundle?)

/**
 * The same as [rememberLaunchRequestFactory] for apps that aren't an [AppInfo] (WORK_APPS: an
 * app in the work profile): the screen bounds and the launch animation for a tapped icon.
 */
@Composable
fun rememberLaunchTargetFactory(): (Rect) -> LaunchTarget {
    val view = LocalView.current
    val style = if (BuildConfig.MOTION_ENGINE) LauncherTheme.tokens.motion.launch else LaunchStyle.FROM_ICON
    return remember(view, style) {
        { bounds ->
            val left = bounds.left.roundToInt()
            val top = bounds.top.roundToInt()
            val width = bounds.width.roundToInt().coerceAtLeast(1)
            val height = bounds.height.roundToInt().coerceAtLeast(1)
            val location = IntArray(2).also { view.getLocationOnScreen(it) }
            val screenBounds = android.graphics.Rect(location[0] + left, location[1] + top, location[0] + left + width, location[1] + top + height)
            val iconKnown = !bounds.isEmpty
            val options = launchOptions(style, iconKnown) { kind ->
                when (kind) {
                    LaunchStyle.FROM_ICON -> ActivityOptions.makeClipRevealAnimation(view, left, top, width, height)
                    else -> ActivityOptions.makeScaleUpAnimation(view, left, top, width, height)
                }
            }?.let { make -> runCatching { make(view.context) }.getOrNull()?.toBundle() }
            LaunchTarget(if (iconKnown) screenBounds else null, options)
        }
    }
}

/**
 * MOTION_ENGINE: the ActivityOptions for a launch [style], or null to leave the animation to
 * Android (Phone's own, or an icon style when the icon's bounds are unknown, as before). From the
 * icon falls back to Zoom where a phone refuses a clip reveal. [fromIcon] builds the icon-based ones.
 */
internal fun launchOptions(
    style: LaunchStyle,
    iconKnown: Boolean,
    fromIcon: (LaunchStyle) -> ActivityOptions,
): ((Context) -> ActivityOptions)? = when (style) {
    LaunchStyle.FROM_ICON, LaunchStyle.ZOOM ->
        if (!iconKnown) {
            null
        } else {
            { _ -> runCatching { fromIcon(style) }.getOrElse { fromIcon(LaunchStyle.ZOOM) } }
        }
    LaunchStyle.SUBTLE -> { context -> ActivityOptions.makeCustomAnimation(context, R.anim.launch_subtle_enter, R.anim.launch_hold) }
    LaunchStyle.FADE -> { context -> ActivityOptions.makeCustomAnimation(context, R.anim.launch_fade_enter, R.anim.launch_hold) }
    LaunchStyle.SLIDE_UP -> { context -> ActivityOptions.makeCustomAnimation(context, R.anim.launch_slide_up_enter, R.anim.launch_hold) }
    LaunchStyle.NONE -> { context -> ActivityOptions.makeCustomAnimation(context, 0, 0) }
    LaunchStyle.SYSTEM -> null
}

/** Provided by the nav host so the home command bar can morph into the chat input bar. */
val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }
val LocalNavAnimatedVisibilityScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

const val COMMAND_BAR_SHARED_KEY = "ai-command-bar"

/** Shared bounds between the home AI command bar and the chat input bar (no-op without a nav host). */
@Composable
fun Modifier.sharedCommandBar(): Modifier {
    val shared = LocalSharedTransitionScope.current ?: return this
    val visibility = LocalNavAnimatedVisibilityScope.current ?: return this
    val motion = LauncherTheme.motion
    return with(shared) {
        this@sharedCommandBar.sharedBounds(
            sharedContentState = rememberSharedContentState(COMMAND_BAR_SHARED_KEY),
            animatedVisibilityScope = visibility,
            boundsTransform = BoundsTransform { _, _ -> motion?.spatial(Rect.VisibilityThreshold) ?: spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow) },
            resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
        )
    }
}
