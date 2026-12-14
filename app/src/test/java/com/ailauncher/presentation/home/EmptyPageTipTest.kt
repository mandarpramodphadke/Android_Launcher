package com.ailauncher.presentation.home

import android.app.Application
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ailauncher.domain.model.LauncherSettings
import com.ailauncher.presentation.theme.AiLauncherTheme
import com.ailauncher.presentation.theme.LocalLauncherStyle
import com.ailauncher.presentation.theme.WallpaperTint
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * READABLE_TEXT (1.23): the tip on an empty home page sits on a card with a close button; the
 * button hides it, and with the setting off an empty page shows only the wallpaper.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = Application::class, qualifiers = "w393dp-h851dp-xhdpi")
class EmptyPageTipTest {

    @get:Rule val compose = createComposeRule()

    private var hidden = 0

    private fun show(tip: Boolean, closable: Boolean = true) {
        compose.setContent {
            AiLauncherTheme(LauncherSettings()) {
                HomeContent(
                    state = HomeUiState(pageCount = 2, settings = LauncherSettings()),
                    tint = WallpaperTint.Light,
                    style = LocalLauncherStyle.current.copy(emptyPageTip = tip),
                    pagerState = rememberPagerState(initialPage = 1) { 2 },
                    queryState = rememberTextFieldState(),
                    clip = null,
                    widgetHost = null,
                    editingWidgetId = null,
                    callbacks = HomeCallbacks(onHideEmptyPageTip = if (closable) ({ hidden++ }) else null),
                )
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun theTipIsOnACardAndItsCloseButtonHidesIt() {
        show(tip = true)
        compose.onNodeWithTag("empty-page-tip").assertIsDisplayed()
        compose.onNodeWithText(TIP, substring = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("Hide this tip").performClick()
        compose.waitForIdle()
        assertThat(hidden).isEqualTo(1)
    }

    @Test
    fun turnedOffAnEmptyPageShowsNothing() {
        show(tip = false)
        compose.onNodeWithTag("empty-page-tip").assertDoesNotExist()
        compose.onNodeWithText(TIP, substring = true).assertDoesNotExist()
    }

    @Test
    fun withoutTheFeatureTheTipHasNoCard() {
        show(tip = true, closable = false)
        compose.onNodeWithTag("empty-page-tip").assertDoesNotExist()
        compose.onNodeWithText(TIP, substring = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("Hide this tip").assertDoesNotExist()
    }

    @Test
    fun theFirstPageHasNoTip() {
        show(tip = true)
        compose.onNodeWithTag("empty-page-tip").performTouchInput { swipeRight() }
        compose.waitForIdle()
        // The pager may keep the second page composed off screen; nothing of it is in view.
        val width = compose.onRoot().fetchSemanticsNode().size.width
        val inView = compose.onAllNodesWithTag("empty-page-tip").fetchSemanticsNodes().filter { it.boundsInRoot.left < width && it.boundsInRoot.right > 0 }
        assertThat(inView).isEmpty()
    }

    private companion object {
        const val TIP = "Long-press an app or the wallpaper"
    }
}
