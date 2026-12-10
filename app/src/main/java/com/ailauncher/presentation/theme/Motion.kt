package com.ailauncher.presentation.theme

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.unit.IntSize

// MOTION_SYSTEM (1.22): transitions that follow the motion level. Without the feature each one is
// Compose's default, which is what these places used up to 1.21.

/** A section or panel opening in a column. */
@Composable
@ReadOnlyComposable
fun motionUnfold(): EnterTransition = LauncherTheme.motion?.unfold() ?: (fadeIn() + expandVertically())

@Composable
@ReadOnlyComposable
fun motionFold(): ExitTransition = LauncherTheme.motion?.fold() ?: (fadeOut() + shrinkVertically())

/** Content appearing in place, such as search results. */
@Composable
@ReadOnlyComposable
fun motionFadeIn(): EnterTransition = LauncherTheme.motion?.enterFade() ?: fadeIn()

@Composable
@ReadOnlyComposable
fun motionFadeOut(): ExitTransition = LauncherTheme.motion?.exitFade() ?: fadeOut()

/** For `animateContentSize`: a card or list changing size. */
@Composable
@ReadOnlyComposable
fun motionResize(): FiniteAnimationSpec<IntSize> =
    LauncherTheme.motion?.resize() ?: spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntSize.VisibilityThreshold)

/** A tile lifting under the finger (long press, drag). */
@Composable
@ReadOnlyComposable
fun motionLift(): FiniteAnimationSpec<Float> = LauncherTheme.motion?.spatial() ?: spring()
