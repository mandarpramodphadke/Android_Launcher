package com.ailauncher.presentation.theme

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import com.ailauncher.domain.model.MotionLevel
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

/**
 * MOTION_SYSTEM: the motion levels. Only Enhanced (MOTION_ENGINE, 1.26) settles with a slight
 * bounce, Reduced fades instead of moving, and Minimal (also chosen by Android's "Remove
 * animations") changes things at once.
 */
class MotionTokensTest {

    @Test
    fun standardMovesWithoutBouncing() {
        val motion = MotionTokens(MotionLevel.STANDARD)
        listOf(motion.spatial<Float>(), motion.settle<Float>(), motion.resize()).forEach { spec ->
            assertThat(spec).isInstanceOf(SpringSpec::class.java)
            assertWithMessage("damping").that((spec as SpringSpec<*>).dampingRatio).isEqualTo(Spring.DampingRatioNoBouncy)
        }
        assertThat(motion.movement).isTrue()
        assertThat(motion.pulses).isTrue()
        assertThat(motion.screenEnter(slide = true)).isNotEqualTo(EnterTransition.None)
        assertThat(motion.homeExit()).isNotEqualTo(ExitTransition.None)
    }

    @Test
    fun reducedFadesInsteadOfMoving() {
        val motion = MotionTokens(MotionLevel.REDUCED)
        val spatial = motion.spatial<Float>()
        assertThat(spatial).isInstanceOf(TweenSpec::class.java)
        assertThat((spatial as TweenSpec).durationMillis).isEqualTo(motion.medium)
        assertThat(motion.movement).isFalse()
        assertThat(motion.pulses).isTrue()
        // Screens still fade, so a change is never invisible.
        assertThat(motion.screenEnter(slide = true)).isNotEqualTo(EnterTransition.None)
        assertThat(motion.screenExit(slide = true)).isNotEqualTo(ExitTransition.None)
        assertThat(motion.unfold()).isNotEqualTo(EnterTransition.None)
    }

    @Test
    fun minimalChangesThingsAtOnce() {
        val motion = MotionTokens(MotionLevel.MINIMAL)
        listOf(motion.spatial<Float>(), motion.standard<Float>(), motion.quick<Float>(), motion.settle<Float>(), motion.resize()).forEach { spec ->
            assertThat(spec).isInstanceOf(SnapSpec::class.java)
        }
        listOf(motion.screenEnter(true), motion.screenEnter(false), motion.homeEnter(), motion.enterFade(), motion.unfold()).forEach {
            assertThat(it).isEqualTo(EnterTransition.None)
        }
        listOf(motion.screenExit(true), motion.screenExit(false), motion.homeExit(), motion.exitFade(), motion.fold()).forEach {
            assertThat(it).isEqualTo(ExitTransition.None)
        }
        assertThat(motion.pulses).isFalse()
    }

    @Test
    fun calmerLevelsAreNeverSlower() {
        val (standard, reduced, minimal) = listOf(MotionLevel.STANDARD, MotionLevel.REDUCED, MotionLevel.MINIMAL).map { MotionTokens(it) }
        for (pick in listOf(MotionTokens::short, MotionTokens::medium, MotionTokens::long)) {
            assertThat(pick(reduced)).isAtMost(pick(standard))
            assertThat(pick(minimal)).isEqualTo(0)
        }
    }

    @Test
    fun enhancedSettlesWithASmallBounceAndMoreDepth() {
        val enhanced = MotionTokens(MotionLevel.ENHANCED)
        val spec = enhanced.spatial<Float>()
        assertThat(spec).isInstanceOf(SpringSpec::class.java)
        val damping = (spec as SpringSpec<*>).dampingRatio
        assertThat(damping).isLessThan(Spring.DampingRatioNoBouncy)
        assertThat(damping).isAtLeast(0.7f)
        assertThat(enhanced.movement).isTrue()
        assertThat(enhanced.depthScale).isLessThan(MotionTokens(MotionLevel.STANDARD).depthScale)
        assertThat(MotionTokens(MotionLevel.REDUCED).depthScale).isEqualTo(1f)
        assertThat(enhanced.medium).isEqualTo(MotionTokens(MotionLevel.STANDARD).medium)
    }

    @Test
    fun speedStretchesDurationsAndSlowsSprings() {
        val normal = MotionTokens(MotionLevel.STANDARD)
        val relaxed = MotionTokens(MotionLevel.STANDARD, speed = 1.3f)
        val brisk = MotionTokens(MotionLevel.STANDARD, speed = 0.75f)
        assertThat(relaxed.medium).isGreaterThan(normal.medium)
        assertThat(brisk.medium).isLessThan(normal.medium)
        val stiffness = { tokens: MotionTokens -> (tokens.spatial<Float>() as SpringSpec<*>).stiffness }
        assertThat(stiffness(relaxed)).isLessThan(stiffness(normal))
        assertThat(stiffness(brisk)).isGreaterThan(stiffness(normal))
        // Minimal stays instant at any speed.
        assertThat(MotionTokens(MotionLevel.MINIMAL, speed = 1.3f).long).isEqualTo(0)
    }

    @Test
    fun batterySaverStopsPulsing() {
        assertThat(MotionTokens(MotionLevel.STANDARD, continuous = false).pulses).isFalse()
        assertThat(MotionTokens(MotionLevel.STANDARD, continuous = true).pulses).isTrue()
    }
}
