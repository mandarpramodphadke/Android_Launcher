package com.ailauncher.presentation.components

import android.app.ActivityOptions
import com.ailauncher.domain.model.LaunchStyle
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** MOTION_ENGINE (1.26): folders and the Command Center opening, and the app launch styles. */
class OriginPopupTest {

    private val card = androidx.compose.ui.geometry.Rect(100f, 600f, 900f, 1400f)
    private val icon = androidx.compose.ui.geometry.Rect(150f, 1700f, 250f, 1800f)

    @Test
    fun opensOutOfTheIconAndEndsInPlace() {
        val start = popupFrame(0f, icon, card, movement = true)
        // At the start the card is the icon's size, centred on the icon.
        assertThat(start.scale).isWithin(0.001f).of(icon.width / card.width)
        assertThat(card.center.x + start.translationX).isWithin(0.01f).of(icon.center.x)
        assertThat(card.center.y + start.translationY).isWithin(0.01f).of(icon.center.y)
        assertThat(start.alpha).isEqualTo(0f)
        val open = popupFrame(1f, icon, card, movement = true)
        assertThat(open.scale).isEqualTo(1f)
        assertThat(open.translationX).isWithin(0.001f).of(0f)
        assertThat(open.translationY).isWithin(0.001f).of(0f)
        assertThat(open.alpha).isEqualTo(1f)
        // Opaque halfway, so the icon seems to become the card.
        assertThat(popupFrame(0.5f, icon, card, movement = true).alpha).isEqualTo(1f)
    }

    @Test
    fun withoutAnIconItRisesAndWithoutMovementItOnlyFades() {
        val rising = popupFrame(0f, null, card, movement = true)
        assertThat(rising.translationX).isEqualTo(0f)
        assertThat(rising.translationY).isGreaterThan(0f)
        assertThat(rising.scale).isLessThan(1f)
        val reduced = popupFrame(0.3f, icon, card, movement = false)
        assertThat(reduced).isEqualTo(PopupFrame(1f, 0f, 0f, 0.3f))
        // Before the card has been measured, nothing jumps.
        assertThat(popupFrame(0.3f, icon, androidx.compose.ui.geometry.Rect.Zero, movement = true).scale).isEqualTo(1f)
    }

    @Test
    fun anEnhancedOvershootNeverTurnsInsideOut() {
        val over = popupFrame(1.05f, icon, card, movement = true)
        assertThat(over.scale).isGreaterThan(1f)
        assertThat(over.alpha).isEqualTo(1f)
        // A tiny icon still starts at a visible size.
        val dot = androidx.compose.ui.geometry.Rect(10f, 10f, 11f, 11f)
        assertThat(popupFrame(0f, dot, card, movement = true).scale).isAtLeast(0.1f)
    }

    @Test
    fun aPulledDownCardClosesPastAQuarterOrOnAFling() {
        assertThat(shouldDismiss(dragged = 210f, height = 800f, velocity = 0f, flingVelocity = 2000f)).isTrue()
        assertThat(shouldDismiss(dragged = 150f, height = 800f, velocity = 0f, flingVelocity = 2000f)).isFalse()
        assertThat(shouldDismiss(dragged = 40f, height = 800f, velocity = 2500f, flingVelocity = 2000f)).isTrue()
        // Not pulled at all: a fling only scrolls the content.
        assertThat(shouldDismiss(dragged = 0f, height = 800f, velocity = 5000f, flingVelocity = 2000f)).isFalse()
    }

    @Test
    fun launchStylesPickAndroidsAnimation() {
        val fromIcon: (LaunchStyle) -> ActivityOptions = { error("not drawn in this test") }
        assertThat(launchOptions(LaunchStyle.SYSTEM, iconKnown = true, fromIcon)).isNull()
        // The icon styles need the icon; without it Android's own animation plays, as before 1.26.
        assertThat(launchOptions(LaunchStyle.FROM_ICON, iconKnown = false, fromIcon)).isNull()
        assertThat(launchOptions(LaunchStyle.ZOOM, iconKnown = false, fromIcon)).isNull()
        assertThat(launchOptions(LaunchStyle.FROM_ICON, iconKnown = true, fromIcon)).isNotNull()
        listOf(LaunchStyle.SUBTLE, LaunchStyle.FADE, LaunchStyle.SLIDE_UP, LaunchStyle.NONE).forEach { style ->
            assertThat(launchOptions(style, iconKnown = false, fromIcon)).isNotNull()
        }
    }
}
