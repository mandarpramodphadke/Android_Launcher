package com.ailauncher.presentation.components

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.ailauncher.BuildConfig
import com.ailauncher.domain.model.MotionLevel
import com.ailauncher.presentation.theme.LauncherTheme
import com.ailauncher.presentation.theme.LocalLauncherStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * MOTION_ENGINE (1.26): a light tick for something opening or snapping into place, when the user
 * has haptics on (and battery saver hasn't lightened effects). Does nothing in other builds.
 */
@Composable
fun rememberMotionTick(): () -> Unit {
    val haptics = LocalHapticFeedback.current
    val on = BuildConfig.MOTION_ENGINE && LauncherTheme.tokens.motion.haptics
    return remember(haptics, on) {
        if (on) {
            { haptics.performHapticFeedback(HapticFeedbackType.ContextClick) }
        } else {
            {}
        }
    }
}

/**
 * The colour of a floating card (a folder, the Command Center): the theme's panel opacity, but
 * never thinner than [MIN_CARD_ALPHA], so the busy home screen behind never shows through its text.
 */
@Composable
@ReadOnlyComposable
fun floatingCardColor(): Color =
    MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = LocalLauncherStyle.current.panelAlpha(1f).coerceAtLeast(MIN_CARD_ALPHA))

private const val MIN_CARD_ALPHA = 0.95f

/** The geometry of an [OriginPopup] at open progress [p] (0 closed, 1 open), apart from Back and dragging. */
internal data class PopupFrame(val scale: Float, val translationX: Float, val translationY: Float, val alpha: Float)

/**
 * Where an [OriginPopup]'s card is drawn while it opens: out of [origin] (an icon's bounds, in the
 * same coordinates as [card]) when there is one, rising a little from below otherwise. Without
 * movement (Reduced and Minimal motion) it only fades. Springs may overshoot past 1 at Enhanced.
 */
internal fun popupFrame(p: Float, origin: Rect?, card: Rect, movement: Boolean): PopupFrame {
    val fade = p.coerceIn(0f, 1f)
    if (!movement || card.width <= 0f) return PopupFrame(1f, 0f, 0f, fade)
    val left = 1f - p
    return if (origin != null && !origin.isEmpty) {
        val start = (origin.width / card.width).coerceIn(MIN_START_SCALE, 1f)
        PopupFrame(
            scale = start + (1f - start) * p,
            translationX = (origin.center.x - card.center.x) * left,
            translationY = (origin.center.y - card.center.y) * left,
            // Fully opaque halfway, so the icon seems to become the card.
            alpha = (fade * 2f).coerceAtMost(1f),
        )
    } else {
        PopupFrame(scale = RISE_SCALE + (1f - RISE_SCALE) * p, translationX = 0f, translationY = card.height * RISE_FRACTION * left, alpha = fade)
    }
}

private const val MIN_START_SCALE = 0.1f
private const val RISE_SCALE = 0.92f
private const val RISE_FRACTION = 0.18f

/** Predictive Back shrinks the card to this scale as the gesture completes (Material's guidance). */
private const val BACK_SCALE = 0.9f

/** Dragged down by this share of its height (or flung), the card closes. */
private const val DISMISS_FRACTION = 0.25f

/** Whether letting go of a card pulled down by [dragged] px (of [height]) at [velocity] closes it. */
internal fun shouldDismiss(dragged: Float, height: Float, velocity: Float, flingVelocity: Float): Boolean =
    dragged > 0f && (dragged > height * DISMISS_FRACTION || velocity > flingVelocity)

/**
 * MOTION_ENGINE: a floating card over a dimmed screen, drawn inside the launcher's own window (no
 * overlay permission). It opens out of [origin] (root coordinates; null: it rises into place),
 * follows a predictive Back gesture and closes back where it came from, and with [dragToDismiss]
 * follows the finger down (from scrolling content pulled past its top) and closes past a quarter
 * of its height or on a downward fling. Tapping the dimmed area closes it
 * too. [content] gets a `dismiss` that plays the closing animation before [onDismissed].
 */
@Composable
fun OriginPopup(
    origin: Rect?,
    onDismissed: () -> Unit,
    modifier: Modifier = Modifier,
    alignment: Alignment = Alignment.Center,
    dragToDismiss: Boolean = false,
    scrim: Color = Color.Black.copy(alpha = 0.4f),
    content: @Composable BoxScope.(dismiss: () -> Unit) -> Unit,
) {
    val motion = LauncherTheme.tokens.motion
    val tick = rememberMotionTick()
    val scope = rememberCoroutineScope()
    val open = remember { Animatable(0f) }
    var back by remember { mutableFloatStateOf(0f) }
    var dragY by remember { mutableFloatStateOf(0f) }
    var closing by remember { mutableStateOf(false) }
    var card by remember { mutableStateOf(Rect.Zero) }
    val currentDismissed by rememberUpdatedState(onDismissed)
    val fling = with(LocalDensity.current) { 900.dp.toPx() }

    LaunchedEffect(Unit) {
        tick()
        open.animateTo(1f, motion.spatial())
    }
    val dismiss: () -> Unit = {
        if (!closing) {
            closing = true
            scope.launch {
                // Closing never overshoots (Enhanced's spring would bounce it past closed).
                open.animateTo(0f, if (motion.level == MotionLevel.MINIMAL) motion.quick() else motion.standard())
                currentDismissed()
            }
        }
    }
    PredictiveBackHandler(enabled = !closing) { events ->
        try {
            events.collect { back = it.progress }
            dismiss()
        } catch (e: CancellationException) {
            back = 0f
            throw e
        }
    }

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer {
                    val dragFade = if (card.height > 0f) (dragY / card.height).coerceIn(0f, 1f) else 0f
                    alpha = open.value.coerceIn(0f, 1f) * (1f - dragFade) * (1f - 0.5f * back)
                }
                .background(scrim)
                .pointerInput(Unit) { detectTapGestures { dismiss() } },
        )
        // The card's content scrolls, so its drags arrive as nested scrolling: what the content
        // doesn't use (pulling down at its top) moves the card, and letting go decides.
        val currentDismiss by rememberUpdatedState(dismiss)
        val settleSpec by rememberUpdatedState(motion.spatial<Float>())
        val pullDown = remember {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    // Moving up while the card is pulled down: the card comes back first.
                    if (available.y >= 0f || dragY <= 0f || source != NestedScrollSource.UserInput) return Offset.Zero
                    val used = maxOf(available.y, -dragY)
                    dragY += used
                    return Offset(0f, used)
                }

                override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                    if (available.y <= 0f || closing || source != NestedScrollSource.UserInput) return Offset.Zero
                    dragY += available.y
                    return Offset(0f, available.y)
                }

                override suspend fun onPreFling(available: Velocity): Velocity {
                    if (dragY <= 0f) return Velocity.Zero
                    if (shouldDismiss(dragY, card.height, available.y, fling)) {
                        currentDismiss()
                    } else {
                        animate(dragY, 0f, animationSpec = settleSpec) { value, _ -> dragY = value }
                    }
                    return available
                }
            }
        }
        val drag = if (dragToDismiss) Modifier.nestedScroll(pullDown) else Modifier
        Box(
            modifier
                .align(alignment)
                // Before the layer, so these are the card's bounds without the opening transform.
                .onGloballyPositioned { card = it.boundsInRoot() }
                .graphicsLayer {
                    val frame = popupFrame(open.value, origin, card, motion.movement)
                    val shrink = 1f - (1f - BACK_SCALE) * back
                    scaleX = frame.scale * shrink
                    scaleY = frame.scale * shrink
                    translationX = frame.translationX
                    translationY = frame.translationY + dragY
                    alpha = frame.alpha
                }
                .then(drag),
        ) {
            content(dismiss)
        }
    }
}
