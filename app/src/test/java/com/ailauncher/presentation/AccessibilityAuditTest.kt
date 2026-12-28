package com.ailauncher.presentation

import android.app.Application
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ailauncher.BuildConfig
import com.ailauncher.domain.model.AppTheme
import com.ailauncher.domain.model.BatteryGlance
import com.ailauncher.domain.model.ClockStudioDraft
import com.ailauncher.domain.model.CommandCenter
import com.ailauncher.domain.model.LauncherSettings
import com.ailauncher.domain.model.PersonalHistory
import com.ailauncher.domain.model.PersonalLooks
import com.ailauncher.domain.model.PersonalSections
import com.ailauncher.domain.model.ThemeMode
import com.ailauncher.domain.model.WallpaperSupport
import com.ailauncher.presentation.command.CommandCenterInfo
import com.ailauncher.presentation.command.CommandCenterPanel
import com.ailauncher.presentation.drawer.DrawerCallbacks
import com.ailauncher.presentation.drawer.DrawerContent
import com.ailauncher.presentation.drawer.DrawerUiState
import com.ailauncher.presentation.personalization.PersonalizationActions
import com.ailauncher.presentation.privatespace.PrivateSpaceContent
import com.ailauncher.presentation.privatespace.PrivateTab
import com.ailauncher.presentation.personalization.PersonalizationStudioContent
import com.ailauncher.presentation.personalization.PersonalizationUiState
import com.ailauncher.presentation.settings.ClockStudioActions
import com.ailauncher.presentation.settings.ClockStudioContent
import com.ailauncher.presentation.settings.ClockStudioUiState
import com.ailauncher.presentation.settings.StudioTab
import com.ailauncher.presentation.theme.AiLauncherTheme
import com.ailauncher.presentation.wallpaper.WallpaperStudioActions
import com.ailauncher.presentation.wallpaper.WallpaperStudioContent
import com.ailauncher.presentation.wallpaper.WallpaperStudioUiState
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * 1.30 (Phase 8): an accessibility audit of the newest screens, the way TalkBack and Android's
 * Accessibility Scanner see them. Every tappable element needs a name a screen reader can say
 * (its text, or a content description) and a touch target of at least 48 × 48 dp; both at the
 * normal font size and at 200% (Android's largest).
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = Application::class, qualifiers = "w393dp-h851dp-xhdpi")
class AccessibilityAuditTest {

    @get:Rule val compose = createComposeRule()

    private val now: ZonedDateTime = ZonedDateTime.of(2026, 11, 24, 9, 41, 0, 0, ZoneId.of("UTC"))
    private val settings = LauncherSettings(onboardingCompleted = true, appTheme = AppTheme.MATERIAL_YOU, themeMode = ThemeMode.DARK)

    @Test
    fun personalizationStudio() {
        assumeTrue(BuildConfig.PERSONALIZATION_STUDIO)
        listOf(1f, 2f).forEach { scale ->
            audit("Personalization Studio at ${(scale * 100).toInt()}%", scale) {
                val changed = settings.copy(homeGridColumns = 5, hapticFeedback = false)
                val history = listOfNotNull(PersonalHistory.change(1, now.toInstant().toEpochMilli() - 60_000, settings, changed))
                val looks = listOf(PersonalLooks.capture(1, "Work focus", changed, now.toInstant().toEpochMilli(), PersonalSections.ALL))
                PersonalizationStudioContent(
                    PersonalizationUiState(loading = false, settings = changed, customised = PersonalSections.customised(changed), history = history, looks = looks),
                    PersonalizationActions(),
                    nowMillis = now.toInstant().toEpochMilli(),
                )
            }
        }
    }

    @Test
    fun privateSpace() {
        assumeTrue(BuildConfig.PRIVATE_FILES || BuildConfig.APP_CLONES)
        PrivateTab.shown.forEach { tab ->
            listOf(1f, 2f).forEach { scale ->
                audit("Private Space ${tab.label} at ${(scale * 100).toInt()}%", scale) {
                    PrivateSpaceContent(PrivateSpaceFixture.state(), unprotected = false, actions = PrivateSpaceFixture.actions, onBack = {}, onLock = {}, initialTab = tab)
                }
            }
        }
        if (BuildConfig.APP_CLONES) {
            audit("Private Space clone setup", 1f) {
                PrivateSpaceContent(PrivateSpaceFixture.state(clones = PrivateSpaceFixture.noCloneSpace), unprotected = true, actions = PrivateSpaceFixture.actions, onBack = {}, onLock = {}, initialTab = PrivateTab.CLONES)
            }
        }
    }

    @Test
    fun workApps() {
        assumeTrue(BuildConfig.WORK_APPS)
        val callbacks = DrawerCallbacks(workIcon = { app, size -> PrivateSpaceFixture.workIcon(app, size) })
        listOf(false, true).forEach { paused ->
            listOf(1f, 2f).forEach { scale ->
                audit("Drawer Work side${if (paused) ", off" else ""} at ${(scale * 100).toInt()}%", scale) {
                    DrawerContent(
                        state = DrawerUiState(loading = false, columns = 4, work = PrivateSpaceFixture.work(paused), showingWork = true),
                        queryState = rememberTextFieldState(),
                        minimal = false,
                        callbacks = callbacks,
                    )
                }
            }
        }
    }

    @Test
    fun clockStudio() {
        assumeTrue(BuildConfig.CLOCK_STUDIO)
        listOf(1f, 2f).forEach { scale ->
            audit("Clock Studio at ${(scale * 100).toInt()}%", scale) {
                ClockStudioContent(ClockStudioUiState(settings, ClockStudioDraft.from(settings), BatteryGlance(76, false)), ClockStudioActions(), StudioTab.CLOCK, now = now)
            }
        }
    }

    @Test
    fun wallpaperStudio() {
        assumeTrue(BuildConfig.WALLPAPER_STUDIO)
        listOf(1f, 2f).forEach { scale ->
            audit("Wallpaper Studio at ${(scale * 100).toInt()}%", scale) {
                WallpaperStudioContent(WallpaperStudioUiState(loading = false, support = WallpaperSupport(canKeepCopy = true)), WallpaperStudioActions())
            }
        }
    }

    @Test
    fun commandCenter() {
        assumeTrue(BuildConfig.COMMAND_CENTER)
        listOf(1f, 2f).forEach { scale ->
            audit("Command Center at ${(scale * 100).toInt()}%", scale) {
                CommandCenterPanel(
                    info = CommandCenterInfo(
                        now = now,
                        use24Hour = false,
                        battery = CommandCenter.batteryText(BatteryGlance(82, charging = false)),
                        charging = false,
                        favourites = emptyList(),
                        recents = emptyList(),
                        apps = emptyList(),
                        shortcuts = CommandCenter.shortcuts(themeEditor = true),
                    ),
                    onLaunch = { _, _ -> },
                    onAsk = {},
                    onShortcut = {},
                    onDismissed = {},
                    query = rememberTextFieldState(),
                )
            }
        }
    }

    // ------------------------------------------------------------------------------------ audit

    private var started = false
    private val fontScale = mutableFloatStateOf(1f)
    private val screen = mutableStateOf<(@Composable () -> Unit)?>(null)

    private fun audit(name: String, scale: Float, content: @Composable () -> Unit) {
        fontScale.floatValue = scale
        screen.value = content
        if (!started) {
            started = true
            compose.setContent {
                val base = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale.floatValue), LocalInspectionMode provides true) {
                    AiLauncherTheme(settings) { screen.value?.invoke() }
                }
            }
        }
        compose.waitForIdle()
        val tappable = compose.onAllNodes(hasClickAction()).fetchSemanticsNodes()
        // The audit must have something to look at (a screen that drew nothing would pass).
        assertWithMessage("$name: tappable elements found").that(tappable.size).isAtLeast(MIN_CHECKED)
        val problems = tappable.mapNotNull { node -> problem(node) }
        println("Accessibility audit, $name: ${tappable.size} tappable elements, ${problems.size} problems")
        assertWithMessage("$name: tappable elements without a name or smaller than 48 dp").that(problems).isEmpty()
    }

    /** What is wrong with [node] for TalkBack and touch, or null. Partly scrolled-off elements are skipped. */
    private fun problem(node: SemanticsNode): String? {
        val bounds = node.boundsInRoot
        if (bounds.width < node.size.width - 1 || bounds.height < node.size.height - 1) return null
        val config = node.config
        val label = listOfNotNull(
            config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(" "),
            config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text },
            config.getOrNull(SemanticsProperties.EditableText)?.text,
        ).joinToString(" ").trim()
        val minPx = with(compose.density) { MIN_TARGET.toPx() } - 1f
        val touch = node.touchBoundsInRoot
        val small = touch.width < minPx || touch.height < minPx
        if (label.isNotEmpty() && !small) return null
        val size = with(compose.density) { "${touch.width.toDp().value.toInt()}×${touch.height.toDp().value.toInt()} dp" }
        return "\"${label.ifEmpty { "(no name)" }}\" $size at ${bounds.left.toInt()},${bounds.top.toInt()}"
    }

    private companion object {
        val MIN_TARGET = 48.dp
        const val MIN_CHECKED = 4
    }
}
