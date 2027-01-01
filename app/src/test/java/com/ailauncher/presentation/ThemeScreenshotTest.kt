package com.ailauncher.presentation

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import coil3.annotation.ExperimentalCoilApi
import coil3.asImage
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler
import com.ailauncher.BuildConfig
import com.ailauncher.data.download.ModelCatalog
import com.ailauncher.data.media.NowPlaying
import com.ailauncher.data.packages.AppIconData
import com.ailauncher.domain.ai.InferencePhase
import com.ailauncher.domain.ai.InferenceSnapshot
import com.ailauncher.domain.ai.ModelImportCheck
import com.ailauncher.domain.ai.ModelImports
import com.ailauncher.domain.ai.ToolNames
import com.ailauncher.domain.home.DrawerArrangement
import com.ailauncher.domain.model.AppCategory
import com.ailauncher.domain.model.AppInfo
import com.ailauncher.domain.model.AppTheme
import com.ailauncher.domain.model.AppsSource
import com.ailauncher.domain.model.AssistantProfile
import com.ailauncher.domain.model.AssistantTone
import com.ailauncher.domain.model.BackgroundStyle
import com.ailauncher.domain.model.BatteryDesign
import com.ailauncher.domain.model.BatteryGlance
import com.ailauncher.domain.model.BatteryStyle
import com.ailauncher.domain.model.BatteryThickness
import com.ailauncher.domain.model.CalendarFeed
import com.ailauncher.domain.model.CardStyle
import com.ailauncher.domain.model.CategorizationProgress
import com.ailauncher.domain.model.CategorySource
import com.ailauncher.domain.model.ChatBackground
import com.ailauncher.domain.model.ChatFormat
import com.ailauncher.domain.model.ChatMessage
import com.ailauncher.domain.model.ChatRole
import com.ailauncher.domain.model.ClockAlignment
import com.ailauncher.domain.model.ClockDesign
import com.ailauncher.domain.model.ClockFace
import com.ailauncher.domain.model.ClockFamily
import com.ailauncher.domain.model.ClockFont
import com.ailauncher.domain.model.ClockPlate
import com.ailauncher.domain.model.ClockStudioDraft
import com.ailauncher.domain.model.ClockWeight
import com.ailauncher.domain.model.CommandCenter
import com.ailauncher.domain.model.ContactMatch
import com.ailauncher.domain.model.ContrastLevel
import com.ailauncher.domain.model.CornerStyle
import com.ailauncher.domain.model.CustomFolder
import com.ailauncher.domain.model.DetailedCategory
import com.ailauncher.domain.model.DeviceCalendar
import com.ailauncher.domain.model.DockEntry
import com.ailauncher.domain.model.DockStyle
import com.ailauncher.domain.model.DrawerLabelWeight
import com.ailauncher.domain.model.DrawerLayout
import com.ailauncher.domain.model.DrawerLook
import com.ailauncher.domain.model.DrawerSort
import com.ailauncher.domain.model.DrawerStyle
import com.ailauncher.domain.model.DrawerTab
import com.ailauncher.domain.model.DuplicateGroup
import com.ailauncher.domain.model.DuplicateScan
import com.ailauncher.domain.model.EngineState
import com.ailauncher.domain.model.FileAccessLevel
import com.ailauncher.domain.model.FileEntry
import com.ailauncher.domain.model.FolderAccent
import com.ailauncher.domain.model.FolderRule
import com.ailauncher.domain.model.GenerationStats
import com.ailauncher.domain.model.GgufDetails
import com.ailauncher.domain.model.GridPosition
import com.ailauncher.domain.model.HomeItem
import com.ailauncher.domain.model.HomeItemContent
import com.ailauncher.domain.model.HomeLayout
import com.ailauncher.domain.model.IconShape
import com.ailauncher.domain.model.IconStyle
import com.ailauncher.domain.model.InferenceMode
import com.ailauncher.domain.model.LabelSize
import com.ailauncher.domain.model.LaunchStyle
import com.ailauncher.domain.model.LauncherSettings
import com.ailauncher.domain.model.LauncherWidgetConfig
import com.ailauncher.domain.model.LauncherWidgetKind
import com.ailauncher.domain.model.LiveSystemStatus
import com.ailauncher.domain.model.LockTextSize
import com.ailauncher.domain.model.LowPowerVisuals
import com.ailauncher.domain.model.MessageStatus
import com.ailauncher.domain.model.ModelRuntimeInfo
import com.ailauncher.domain.model.MotionLevel
import com.ailauncher.domain.model.MotionSettings
import com.ailauncher.domain.model.MotionSpeed
import com.ailauncher.domain.model.PersonalHistory
import com.ailauncher.domain.model.PersonalLooks
import com.ailauncher.domain.model.PersonalSection
import com.ailauncher.domain.model.PersonalSections
import com.ailauncher.domain.model.PlannerBlock
import com.ailauncher.domain.model.ResponseLength
import com.ailauncher.domain.model.SensorReading
import com.ailauncher.domain.model.SmartExtraction
import com.ailauncher.domain.model.SmartPill
import com.ailauncher.domain.model.StopReason
import com.ailauncher.domain.model.StorageBreakdown
import com.ailauncher.domain.model.StorageCategory
import com.ailauncher.domain.model.StorageCategoryUsage
import com.ailauncher.domain.model.Texture
import com.ailauncher.domain.model.TextureSettings
import com.ailauncher.domain.model.ThemeDraft
import com.ailauncher.domain.model.ThemeMode
import com.ailauncher.domain.model.ThemePreset
import com.ailauncher.domain.model.ThemeStudio
import com.ailauncher.domain.model.TodoItem
import com.ailauncher.domain.model.TodoPriority
import com.ailauncher.domain.model.ToolInvocation
import com.ailauncher.domain.model.ToolStatus
import com.ailauncher.domain.model.TypeStyle
import com.ailauncher.domain.model.UpcomingEvent
import com.ailauncher.domain.model.WallpaperBackup
import com.ailauncher.domain.model.WallpaperEdit
import com.ailauncher.domain.model.WallpaperPreview
import com.ailauncher.domain.model.WallpaperSupport
import com.ailauncher.domain.model.WallpaperTarget
import com.ailauncher.domain.model.WidgetBackground
import com.ailauncher.domain.model.WidgetBorder
import com.ailauncher.domain.model.WidgetDensity
import com.ailauncher.domain.model.WidgetPadding
import com.ailauncher.domain.model.WidgetShape
import com.ailauncher.domain.model.WidgetStyle
import com.ailauncher.domain.model.WidgetTextSize
import com.ailauncher.domain.model.WorkAppRules
import com.ailauncher.domain.model.WorkApps
import com.ailauncher.domain.search.FuzzyMatcher
import com.ailauncher.domain.search.QuickAnswers
import com.ailauncher.domain.search.SettingsShortcuts
import com.ailauncher.domain.system.ModelAdvice
import com.ailauncher.domain.system.SystemInfoSections
import com.ailauncher.domain.ui.SettingsCatalog
import com.ailauncher.domain.ui.SettingsSection
import com.ailauncher.domain.usecase.DetailedCategorizer
import com.ailauncher.domain.vault.PrivateFilesState
import com.ailauncher.domain.vault.PrivateImportProgress
import com.ailauncher.presentation.automation.RoutineEditorActions
import com.ailauncher.presentation.automation.RoutineEditorContent
import com.ailauncher.presentation.automation.RoutinesContent
import com.ailauncher.presentation.calendars.CalendarsContent
import com.ailauncher.presentation.calendars.CalendarsUiState
import com.ailauncher.presentation.chat.ChatBackdrop
import com.ailauncher.presentation.chat.ChatCustomizeContent
import com.ailauncher.presentation.chat.ChatInput
import com.ailauncher.presentation.chat.ChatMessageList
import com.ailauncher.presentation.chat.ChatMessageUi
import com.ailauncher.presentation.chat.ChatUiState
import com.ailauncher.presentation.chat.ToolCardCallbacks
import com.ailauncher.presentation.command.CommandCenterInfo
import com.ailauncher.presentation.command.CommandCenterPanel
import com.ailauncher.presentation.components.EngineStatusChip
import com.ailauncher.presentation.dayroutine.DayRoutineActions
import com.ailauncher.presentation.dayroutine.DayRoutineContent
import com.ailauncher.presentation.dayroutine.DayRoutineTab
import com.ailauncher.presentation.drawer.AlphaSection
import com.ailauncher.presentation.drawer.CategorySection
import com.ailauncher.presentation.drawer.DrawerCallbacks
import com.ailauncher.presentation.drawer.DrawerContent
import com.ailauncher.presentation.drawer.DrawerUiState
import com.ailauncher.presentation.folders.FolderEditorContent
import com.ailauncher.presentation.folders.FolderPresentation
import com.ailauncher.presentation.folders.FolderSheet
import com.ailauncher.presentation.home.Glance
import com.ailauncher.presentation.home.HomeCallbacks
import com.ailauncher.presentation.home.HomeContent
import com.ailauncher.presentation.home.HomeUiState
import com.ailauncher.presentation.home.InstantResults
import com.ailauncher.presentation.home.LauncherWidgetCallbacks
import com.ailauncher.presentation.home.LauncherWidgetData
import com.ailauncher.presentation.home.LauncherWidgetView
import com.ailauncher.presentation.home.StudioClock
import com.ailauncher.presentation.home.WidgetEditor
import com.ailauncher.presentation.hub.FeatureHubContent
import com.ailauncher.presentation.lab.AndroidLabContent
import com.ailauncher.presentation.lab.AppInspectorActions
import com.ailauncher.presentation.lab.AppInspectorContent
import com.ailauncher.presentation.lab.InferenceMonitorContent
import com.ailauncher.presentation.lab.LogCenterContent
import com.ailauncher.presentation.lab.ModelLabActions
import com.ailauncher.presentation.lab.ModelLabContent
import com.ailauncher.presentation.lab.SectionsContent
import com.ailauncher.presentation.model.ModelImportCheckContent
import com.ailauncher.presentation.onboarding.OnboardingActions
import com.ailauncher.presentation.onboarding.OnboardingStep
import com.ailauncher.presentation.personalization.PersonalizationActions
import com.ailauncher.presentation.privatespace.PrivateSpaceContent
import com.ailauncher.presentation.privatespace.PrivateSpaceState
import com.ailauncher.presentation.privatespace.PrivateTab
import com.ailauncher.presentation.personalization.PersonalizationStudioContent
import com.ailauncher.presentation.personalization.PersonalizationUiState
import com.ailauncher.presentation.profile.ImportUi
import com.ailauncher.presentation.profile.PrivacyClearActions
import com.ailauncher.presentation.profile.PrivacyDataContent
import com.ailauncher.presentation.profile.ProfileActions
import com.ailauncher.presentation.profile.ProfileContent
import com.ailauncher.presentation.quick.QuickActions
import com.ailauncher.presentation.quick.QuickControlsContent
import com.ailauncher.presentation.search.SearchActions
import com.ailauncher.presentation.search.SearchContent
import com.ailauncher.presentation.settings.ActionSetting
import com.ailauncher.presentation.settings.ChoiceSetting
import com.ailauncher.presentation.settings.ClockStudioActions
import com.ailauncher.presentation.settings.ClockStudioContent
import com.ailauncher.presentation.settings.ClockStudioUiState
import com.ailauncher.presentation.settings.DrawerStyleActions
import com.ailauncher.presentation.settings.DrawerStyleContent
import com.ailauncher.presentation.settings.HomeLayoutChoice
import com.ailauncher.presentation.settings.HomeLayoutPreview
import com.ailauncher.presentation.settings.OverheatSwitch
import com.ailauncher.presentation.settings.SectionTitle
import com.ailauncher.presentation.settings.SettingBlocks
import com.ailauncher.presentation.settings.SettingsSearchField
import com.ailauncher.presentation.settings.StudioTab
import com.ailauncher.presentation.settings.SwitchSetting
import com.ailauncher.presentation.settings.ThemePicker
import com.ailauncher.presentation.settings.ThemeStudioActions
import com.ailauncher.presentation.settings.ThemeStudioContent
import com.ailauncher.presentation.settings.ThemeStudioUiState
import com.ailauncher.presentation.settings.WidgetsHelp
import com.ailauncher.presentation.settings.digestOnSubtitle
import com.ailauncher.presentation.settings.looksSettings
import com.ailauncher.presentation.settings.motionSettings
import com.ailauncher.presentation.settings.notificationControlSettings
import com.ailauncher.presentation.settings.refreshLabel
import com.ailauncher.presentation.settings.searchResults
import com.ailauncher.presentation.settings.sectionList
import com.ailauncher.presentation.settings.sectionSettings
import com.ailauncher.presentation.settings.sectionSummary
import com.ailauncher.presentation.system.DashboardActions
import com.ailauncher.presentation.system.DashboardPage
import com.ailauncher.presentation.system.DashboardPageContent
import com.ailauncher.presentation.system.SensorLabContent
import com.ailauncher.presentation.system.SensorWatch
import com.ailauncher.presentation.system.StorageAnalyzerContent
import com.ailauncher.presentation.system.StorageAnalyzerUiState
import com.ailauncher.presentation.system.SystemInfoContent
import com.ailauncher.presentation.system.SystemInfoUiState
import com.ailauncher.presentation.theme.AiLauncherTheme
import com.ailauncher.presentation.theme.BackdropPlan
import com.ailauncher.presentation.theme.Backdrops
import com.ailauncher.presentation.theme.LocalLauncherStyle
import com.ailauncher.presentation.theme.ScreenBackdrop
import com.ailauncher.presentation.theme.TextureLayer
import com.ailauncher.presentation.theme.ThemeBackdrop
import com.ailauncher.presentation.theme.WallpaperTint
import com.ailauncher.presentation.wallpaper.WallpaperRenderer
import com.ailauncher.presentation.wallpaper.WallpaperStudioActions
import com.ailauncher.presentation.wallpaper.WallpaperStudioContent
import com.ailauncher.presentation.wallpaper.WallpaperStudioUiState
import com.ailauncher.presentation.wallpaper.WallpaperTab
import com.ailauncher.presentation.wallpaper.showing
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.sin

/**
 * Renders the home screen, drawer and theme picker in every theme (Robolectric native graphics),
 * failing on any crash or blank frame, and writes the PNGs to build/outputs/screenshots for review.
 */
@OptIn(ExperimentalCoilApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = Application::class, qualifiers = "w393dp-h851dp-xhdpi")
class ThemeScreenshotTest {

    @get:Rule val compose = createComposeRule()

    private class Shot(val name: String, val content: @Composable () -> Unit)

    @Test
    fun rendersEveryThemeAndLayout() {
        val shots = buildList {
            AppTheme.entries.forEach { theme ->
                add(Shot("home-${theme.slug}-dark-wallpaper") { Home(settings(theme), DarkWallpaper, WallpaperTint.Light) })
            }
            add(Shot("home-material-you-light-wallpaper") { Home(settings(AppTheme.MATERIAL_YOU), LightWallpaper, WallpaperTint.Dark) })
            add(Shot("home-colourful-light-wallpaper") { Home(settings(AppTheme.COLORFUL), LightWallpaper, WallpaperTint.Dark) })
            add(Shot("home-neon-light-wallpaper") { Home(settings(AppTheme.NEON), LightWallpaper, WallpaperTint.Dark) })
            // The reported bug: a mostly light wallpaper (so the system asks for dark text) with a
            // dark band behind the clock. "before" reproduces the old rendering: no halo, no shade.
            add(Shot("bug-before-dark-text-on-dark-band") {
                Home(
                    settings(AppTheme.CLASSIC).copy(homeTextShade = false),
                    BandedWallpaper,
                    WallpaperTint.Dark.copy(shadow = Shadow.None, chip = Color(0x22000000)),
                )
            })
            add(Shot("bug-after-dark-text-on-dark-band") { Home(settings(AppTheme.CLASSIC), BandedWallpaper, WallpaperTint.Dark) })
            add(Shot("home-minimal-mono-dark-wallpaper") { Home(settings(AppTheme.MONOCHROME).copy(minimalMode = true), DarkWallpaper, WallpaperTint.Light) })
            add(Shot("home-minimal-amoled-light-wallpaper") { Home(settings(AppTheme.AMOLED).copy(minimalMode = true), LightWallpaper, WallpaperTint.Dark) })
            add(Shot("home-neon-themed-icons") { Home(settings(AppTheme.NEON).copy(iconStyle = IconStyle.THEMED), DarkWallpaper, WallpaperTint.Light) })

            add(Shot("home-material-you-page-2") { Home(settings(AppTheme.MATERIAL_YOU), DarkWallpaper, WallpaperTint.Light, page = 1) })
            add(Shot("home-classic-5-columns") { Home(settings(AppTheme.CLASSIC).copy(homeGridColumns = 5), LightWallpaper, WallpaperTint.Dark) })

            add(Shot("drawer-neon-categories") { Drawer(settings(AppTheme.NEON), DrawerTab.CATEGORIES, DrawerLayout.GRID) })
            add(Shot("drawer-material-you-folders") { Drawer(settings(AppTheme.MATERIAL_YOU, ThemeMode.DARK), DrawerTab.FOLDERS, DrawerLayout.GRID) })
            add(Shot("drawer-colourful-light-folders") { Drawer(settings(AppTheme.COLORFUL, ThemeMode.LIGHT), DrawerTab.FOLDERS, DrawerLayout.GRID) })
            add(Shot("drawer-colourful-light-categories") { Drawer(settings(AppTheme.COLORFUL, ThemeMode.LIGHT), DrawerTab.CATEGORIES, DrawerLayout.LIST) })
            // 1.35 (full version): the owner's detailed categories.
            add(Shot("drawer-detailed-categories-material-you-dark") {
                Drawer(settings(AppTheme.MATERIAL_YOU, ThemeMode.DARK), DrawerTab.CATEGORIES, DrawerLayout.LIST, detailed = true)
            })
            add(Shot("drawer-detailed-categories-colourful-grid") {
                Drawer(settings(AppTheme.COLORFUL, ThemeMode.LIGHT), DrawerTab.CATEGORIES, DrawerLayout.GRID, detailed = true)
            })
            add(Shot("drawer-colourful-dark-grid") { Drawer(settings(AppTheme.COLORFUL, ThemeMode.DARK), DrawerTab.ALPHABETICAL, DrawerLayout.GRID) })
            add(Shot("drawer-amoled-list") { Drawer(settings(AppTheme.AMOLED), DrawerTab.ALPHABETICAL, DrawerLayout.LIST) })
            add(Shot("drawer-classic-dark-list") { Drawer(settings(AppTheme.CLASSIC, ThemeMode.DARK), DrawerTab.ALPHABETICAL, DrawerLayout.LIST) })
            add(Shot("drawer-minimal-mono-light") { Drawer(settings(AppTheme.MONOCHROME, ThemeMode.LIGHT).copy(minimalMode = true), DrawerTab.CATEGORIES, DrawerLayout.GRID) })
            add(Shot("drawer-monochrome-greyscale-icons") { Drawer(settings(AppTheme.MONOCHROME, ThemeMode.DARK).copy(iconStyle = IconStyle.GRAYSCALE), DrawerTab.ALPHABETICAL, DrawerLayout.GRID) })

            // Store listing renders: a full first page of apps instead of the test's widget placeholders.
            add(Shot("store-home-material-you") { Home(settings(AppTheme.MATERIAL_YOU), DarkWallpaper, WallpaperTint.Light, items = StoreHomeItems) })
            add(Shot("store-home-neon") { Home(settings(AppTheme.NEON), DarkWallpaper, WallpaperTint.Light, items = StoreHomeItems) })
            add(Shot("chat-material-you-unused-apps") { Chat(settings(AppTheme.MATERIAL_YOU, ThemeMode.DARK), UnusedAppsConversation) })
            add(Shot("chat-classic-light-day-plan") { Chat(settings(AppTheme.CLASSIC, ThemeMode.LIGHT), DayPlanConversation) })

            // 1.4: the launcher's to-do widgets and smart folders.
            // 1.7 looks (full version): clock faces with the battery, icon shapes, music, instant search.
            add(Shot("home-clock-stacked-material-you") { Home(settings(AppTheme.MATERIAL_YOU).copy(clockFace = ClockFace.STACKED), DarkWallpaper, WallpaperTint.Light, battery = Battery) })
            add(Shot("home-clock-analog-classic-light") { Home(settings(AppTheme.CLASSIC).copy(clockFace = ClockFace.ANALOG), LightWallpaper, WallpaperTint.Dark, battery = Battery) })
            add(Shot("home-clock-words-neon") { Home(settings(AppTheme.NEON).copy(clockFace = ClockFace.WORDS, clockFont = ClockFont.SERIF), DarkWallpaper, WallpaperTint.Light, battery = Battery) })
            add(Shot("home-clock-slim-bold-colourful") { Home(settings(AppTheme.COLORFUL).copy(clockFace = ClockFace.SLIM, clockFont = ClockFont.BOLD), DarkWallpaper, WallpaperTint.Light, battery = Battery) })
            // 1.8 (DOCK_AND_GRID): glass dock with the command bar inside, large serif names, 5 rows; no dock, small names.
            add(Shot("home-dock-glass-bar-inside") { Home(settings(AppTheme.MATERIAL_YOU).copy(dockStyle = DockStyle.GLASS, commandBarInDock = true, labelSize = LabelSize.LARGE, labelFont = ClockFont.SERIF, homeRows = 5), DarkWallpaper, WallpaperTint.Light) })
            add(Shot("home-dock-none-small-names-light") { Home(settings(AppTheme.CLASSIC).copy(dockStyle = DockStyle.NONE, labelSize = LabelSize.SMALL), LightWallpaper, WallpaperTint.Dark) })
            add(Shot("home-icons-no-labels-large") { Home(settings(AppTheme.MATERIAL_YOU).copy(showHomeLabels = false, iconSizePercent = 120, iconShape = IconShape.CIRCLE), DarkWallpaper, WallpaperTint.Light) })
            add(Shot("home-music-material-you") { Home(settings(AppTheme.MATERIAL_YOU), DarkWallpaper, WallpaperTint.Light, nowPlaying = Playing) })
            add(Shot("home-music-minimal") { Home(settings(AppTheme.MONOCHROME).copy(minimalMode = true), DarkWallpaper, WallpaperTint.Light, nowPlaying = Playing) })
            add(Shot("home-instant-sum-material-you") { Home(settings(AppTheme.MATERIAL_YOU), DarkWallpaper, WallpaperTint.Light, query = "15% of 2400", instant = InstantResults(answer = QuickAnswers.answer("15% of 2400"))) })
            add(Shot("home-instant-results-classic-light") {
                Home(
                    settings(AppTheme.CLASSIC, ThemeMode.LIGHT),
                    LightWallpaper,
                    WallpaperTint.Dark,
                    query = "blue",
                    instant = InstantResults(
                        settings = SettingsShortcuts.search("blue"),
                        contacts = listOf(ContactMatch("Blue Tailors", "+44 20 7946 0000", "Work")),
                        files = listOf(FileEntry("content://x/1", "blueprint.pdf", "application/pdf", 2_400_000, null, null, "Download/", true)),
                    ),
                )
            })
            add(Shot("home-widgets-material-you") { Home(settings(AppTheme.MATERIAL_YOU), DarkWallpaper, WallpaperTint.Light, items = WidgetHomeItems, widgets = true) })
            add(Shot("home-widgets-amoled") { Home(settings(AppTheme.AMOLED), DarkWallpaper, WallpaperTint.Light, items = WidgetHomeItems, widgets = true) })
            add(Shot("home-widgets-colourful-light-page-2") {
                Home(settings(AppTheme.COLORFUL, ThemeMode.LIGHT), LightWallpaper, WallpaperTint.Dark, page = 1, items = WidgetHomeItems, widgets = true)
            })
            add(Shot("home-widgets-neon-page-2") { Home(settings(AppTheme.NEON), DarkWallpaper, WallpaperTint.Light, page = 1, items = WidgetHomeItems, widgets = true) })
            add(Shot("drawer-smart-folders") {
                Drawer(settings(AppTheme.MATERIAL_YOU, ThemeMode.DARK), DrawerTab.FOLDERS, DrawerLayout.GRID, folders = AllFolders)
            })
            add(Shot("folder-editor-smart-dark") { FolderEditor(settings(AppTheme.MATERIAL_YOU, ThemeMode.DARK), NewAppsFolder) })
            add(Shot("folder-editor-category-light") {
                FolderEditor(settings(AppTheme.CLASSIC, ThemeMode.LIGHT), NewAppsFolder.copy(name = "Games", rule = FolderRule.Category(AppCategory.GAMES)))
            })
            add(Shot("folder-editor-new-light") { FolderEditor(settings(AppTheme.COLORFUL, ThemeMode.LIGHT), null) })

            // 1.5: System info, the page after the assistant.
            add(Shot("system-info-material-you-dark") { SystemInfo(settings(AppTheme.MATERIAL_YOU, ThemeMode.DARK), firstItem = 0) })
            add(Shot("system-info-material-you-dark-cpu") { SystemInfo(settings(AppTheme.MATERIAL_YOU, ThemeMode.DARK), firstItem = 2) })
            add(Shot("system-info-colourful-light-memory") { SystemInfo(settings(AppTheme.COLORFUL, ThemeMode.LIGHT), firstItem = 4) })
            add(Shot("system-info-amoled-device") { SystemInfo(settings(AppTheme.AMOLED), firstItem = 7) })

            // 1.6: compact chat input, chat over the wallpaper, customization and calendars.
            add(Shot("chat-neon-wallpaper-background") { Chat(settings(AppTheme.NEON), DayPlanConversation, wallpaper = true) })
            add(Shot("chat-customize-material-you-dark") { Customize(settings(AppTheme.MATERIAL_YOU, ThemeMode.DARK)) })
            add(Shot("calendars-classic-light") { Calendars(settings(AppTheme.CLASSIC, ThemeMode.LIGHT)) })

            // 1.10 (full version): the device dashboard.
            if (BuildConfig.SYSTEM_DASHBOARD) {
                add(Shot("dashboard-overview-material-you-dark") { DashboardList(settings(AppTheme.MATERIAL_YOU, ThemeMode.DARK), firstItem = 1) })
                add(Shot("dashboard-cpu-neon") { Dashboard(settings(AppTheme.NEON), DashboardPage.CPU) })
                add(Shot("dashboard-memory-classic-light") { Dashboard(settings(AppTheme.CLASSIC, ThemeMode.LIGHT), DashboardPage.MEMORY) })
                add(Shot("dashboard-battery-lab-material-you-dark") {
                    Dashboard(settings(AppTheme.MATERIAL_YOU, ThemeMode.DARK).copy(batteryHistory = true), DashboardPage.BATTERY, firstItem = 2)
                })
                add(Shot("dashboard-thermal-hot-colourful-light") {
                    Dashboard(settings(AppTheme.COLORFUL, ThemeMode.LIGHT).copy(batteryHistory = true), DashboardPage.THERMAL, live = SystemFixture.hotLive)
                })
                add(Shot("dashboard-storage-amoled") { Storage(settings(AppTheme.AMOLED)) })
                add(Shot("dashboard-sensors-material-you-light") { Sensors(settings(AppTheme.MATERIAL_YOU, ThemeMode.LIGHT)) })
            }

            // 1.11 (full version): Android Lab.
            if (BuildConfig.DEVELOPER_MODE) {
                add(Shot("lab-hub-material-you-dark") { Lab(settings(AppTheme.MATERIAL_YOU, ThemeMode.DARK)) { AndroidLabContent(it) {} } })
                add(Shot("lab-app-inspector-classic-light") { Lab(settings(AppTheme.CLASSIC, ThemeMode.LIGHT)) { AppInspectorContent(LabFixture.inspector, it, AppInspectorActions()) } })
                add(Shot("lab-log-center-amoled") {
                    Lab(settings(AppTheme.AMOLED)) { LogCenterContent(LabFixture.logs, it, {}, {}, {}, {}, {}) }
                })
                add(Shot("lab-environment-colourful-light") { Lab(settings(AppTheme.COLORFUL, ThemeMode.LIGHT)) { SectionsContent(LabFixture.environment, it) } })
            }

            // 1.17 (full version): widget styles.
            if (BuildConfig.WIDGET_STYLES) {
                add(Shot("home-widget-glass-square-material-you") {
                    Home(
                        settings(AppTheme.MATERIAL_YOU, ThemeMode.DARK),
                        DarkWallpaper,
                        WallpaperTint.Light,
                        items = DayRoutineFixture.styled(WidgetStyle(WidgetShape.SQUARE, WidgetBackground.GLASS), todo = true),
                        data = DayRoutineFixture.widgetData,
                    )
                })
                add(Shot("home-widget-colour-soft-classic-light") {
                    Home(
                        settings(AppTheme.CLASSIC, ThemeMode.LIGHT),
                        LightWallpaper,
                        WallpaperTint.Dark,
                        items = DayRoutineFixture.styled(WidgetStyle(WidgetShape.SOFT, WidgetBackground.COLOR, 0xE7E0D3, 95), todo = true),
                        data = DayRoutineFixture.widgetData,
                    )
                })
                add(Shot("home-widget-none-cyber-tech") {
                    Home(
                        settings(AppTheme.CYBER_TECH),
                        DarkWallpaper,
                        WallpaperTint.Light,
                        items = DayRoutineFixture.styled(WidgetStyle(WidgetShape.SQUARE, WidgetBackground.TRANSPARENT)),
                        data = DayRoutineFixture.widgetData,
                    )
                })
                add(Shot("home-widget-colour-navy-graphite") {
                    Home(
                        settings(AppTheme.GRAPHITE, ThemeMode.LIGHT),
                        LightWallpaper,
                        WallpaperTint.Dark,
                        items = DayRoutineFixture.styled(WidgetStyle(WidgetShape.SQUARE, WidgetBackground.COLOR, 0x1E3A5F, 100)),
                        data = DayRoutineFixture.widgetData,
                    )
                })
            }

            // 1.16 (full version): the daily routine.
            if (BuildConfig.DAILY_ROUTINE) {
                add(Shot("day-routine-today-material-you-dark") {
                    Lab(settings(AppTheme.MATERIAL_YOU, ThemeMode.DARK)) { DayRoutineContent(DayRoutineFixture.ui, DayRoutineTab.TODAY, it, DayRoutineActions()) }
                })
                add(Shot("day-routine-history-classic-light") {
                    Lab(settings(AppTheme.CLASSIC, ThemeMode.LIGHT)) { DayRoutineContent(DayRoutineFixture.history, DayRoutineTab.HISTORY, it, DayRoutineActions()) }
                })
                add(Shot("day-routine-history-cyber-tech") {
                    Lab(settings(AppTheme.CYBER_TECH)) { DayRoutineContent(DayRoutineFixture.ui, DayRoutineTab.HISTORY, it, DayRoutineActions()) }
                })
                add(Shot("day-routine-schedules-graphite") {
                    Lab(settings(AppTheme.GRAPHITE)) { DayRoutineContent(DayRoutineFixture.ui, DayRoutineTab.SCHEDULES, it, DayRoutineActions()) }
                })
                add(Shot("home-day-routine-widget-amoled") {
                    Home(settings(AppTheme.AMOLED), DarkWallpaper, WallpaperTint.Light, items = DayRoutineFixture.homeItems, data = DayRoutineFixture.widgetData)
                })
                // 1.38 (full version): holidays, when the routine is blank.
                if (BuildConfig.ROUTINE_HOLIDAYS) {
                    add(Shot("day-routine-holidays-material-you-dark") {
                        Lab(settings(AppTheme.MATERIAL_YOU, ThemeMode.DARK)) { DayRoutineContent(DayRoutineFixture.holidaysUi, DayRoutineTab.HOLIDAYS, it, DayRoutineActions()) }
                    })
                    add(Shot("day-routine-holidays-large-text") {
                        LargeText {
                            Lab(settings(AppTheme.CLASSIC, ThemeMode.LIGHT)) { DayRoutineContent(DayRoutineFixture.holidaysUi, DayRoutineTab.HOLIDAYS, it, DayRoutineActions()) }
                        }
                    })
                    add(Shot("day-routine-holiday-soon-classic-light") {
                        Lab(settings(AppTheme.CLASSIC, ThemeMode.LIGHT)) { DayRoutineContent(DayRoutineFixture.holidaysUi, DayRoutineTab.TODAY, it, DayRoutineActions()) }
                    })
                    add(Shot("day-routine-holiday-today-graphite") {
                        Lab(settings(AppTheme.GRAPHITE)) { DayRoutineContent(DayRoutineFixture.holidayToday, DayRoutineTab.TODAY, it, DayRoutineActions()) }
                    })
                    add(Shot("day-routine-holiday-history-cyber-tech") {
                        Lab(settings(AppTheme.CYBER_TECH)) { DayRoutineContent(DayRoutineFixture.holidayToday, DayRoutineTab.HISTORY, it, DayRoutineActions()) }
                    })
                    add(Shot("home-day-routine-widget-holiday-amoled") {
                        Home(settings(AppTheme.AMOLED), DarkWallpaper, WallpaperTint.Light, items = DayRoutineFixture.homeItems, data = DayRoutineFixture.holidayWidgetData)
                    })
                }
            }

            // 1.15 (full version): technical themes, home layouts, dashboard widgets, quick controls,
            // Feature Hub and onboarding.
            if (BuildConfig.TECH_UI) {
                add(Shot("home-dashboard-cyber-tech") {
                    Home(settings(AppTheme.CYBER_TECH).copy(homeLayout = HomeLayout.DASHBOARD), DarkWallpaper, WallpaperTint.Light, items = TechFixture.homeItems, data = TechFixture.widgetData)
                })
                add(Shot("home-dashboard-page-2-monitor-light") {
                    Home(
                        settings(AppTheme.SYSTEM_MONITOR, ThemeMode.LIGHT).copy(homeLayout = HomeLayout.DASHBOARD),
                        LightWallpaper,
                        WallpaperTint.Dark,
                        page = 1,
                        items = TechFixture.homeItems,
                        data = TechFixture.widgetData,
                    )
                })
                add(Shot("home-focus-graphite") { Home(settings(AppTheme.GRAPHITE).copy(homeLayout = HomeLayout.FOCUS), DarkWallpaper, WallpaperTint.Light) })
                add(Shot("feature-hub-ai-core-dark") {
                    Lab(settings(AppTheme.AI_CORE, ThemeMode.DARK)) { FeatureHubContent(rememberTextFieldState(), it, {}) }
                })
                add(Shot("quick-controls-terminal") {
                    Lab(settings(AppTheme.TERMINAL)) { padding ->
                        Box(Modifier.padding(padding)) { QuickControlsContent(TechFixture.quick, QuickActions()) }
                    }
                })
                add(Shot("onboarding-look-amoled-pro") {
                    Lab(settings(AppTheme.AMOLED_PRO)) { OnboardingStep(1, settings(AppTheme.AMOLED_PRO).copy(homeLayout = HomeLayout.DASHBOARD), OnboardingActions()) }
                })
                add(Shot("onboarding-privacy-graphite-light") {
                    Lab(settings(AppTheme.GRAPHITE, ThemeMode.LIGHT)) { OnboardingStep(2, settings(AppTheme.GRAPHITE, ThemeMode.LIGHT), OnboardingActions()) }
                })
            }

            // 1.14 (full version): user profile and Privacy & data.
            if (BuildConfig.USER_PROFILE) {
                add(Shot("profile-material-you-dark") {
                    Lab(settings(AppTheme.MATERIAL_YOU, ThemeMode.DARK)) {
                        ProfileContent(ProfileFixture.export, ImportUi(), ProfileFixture.snapshots, ProfileFixture.recent, it, ProfileActions())
                    }
                })
                add(Shot("profile-import-preview-classic-light") {
                    Lab(settings(AppTheme.CLASSIC, ThemeMode.LIGHT)) {
                        ProfileContent(ProfileFixture.export, ProfileFixture.preview, ProfileFixture.snapshots, emptyList(), it, ProfileActions())
                    }
                })
                add(Shot("privacy-data-amoled") {
                    Lab(settings(AppTheme.AMOLED)) {
                        PrivacyDataContent(ProfileFixture.stored, true, it, {}, {}, {}, { _, _ -> }, PrivacyClearActions(), {})
                    }
                })
            }

            // 1.13 (full version): Smart Routines and universal search.
            if (BuildConfig.SMART_ROUTINES) {
                add(Shot("routines-material-you-dark") {
                    Lab(settings(AppTheme.MATERIAL_YOU, ThemeMode.DARK)) {
                        RoutinesContent(AutomationFixture.routines, AutomationFixture.history, it, { null }, { _, _ -> }, {}, {}, {})
                    }
                })
                add(Shot("routine-editor-classic-light") {
                    Lab(settings(AppTheme.CLASSIC, ThemeMode.LIGHT)) {
                        RoutineEditorContent(AutomationFixture.editing, {}, listOf("Work", "Travel"), emptyList(), AutomationFixture.needs, it, RoutineEditorActions())
                    }
                })
            }
            if (BuildConfig.UNIVERSAL_SEARCH) {
                add(Shot("search-results-amoled") {
                    Lab(settings(AppTheme.AMOLED)) { SearchContent(AutomationFixture.search, emptyList(), null, settings(AppTheme.AMOLED), it, SearchActions()) }
                })
            }

            // 1.12 (full version): Model Lab and Inference Monitor.
            if (BuildConfig.AI_CORE) {
                add(Shot("model-lab-material-you-dark") { Lab(settings(AppTheme.MATERIAL_YOU, ThemeMode.DARK)) { ModelLabContent(LabFixture.modelLab, it, ModelLabActions()) } })
                add(Shot("model-lab-benchmarks-classic-light") {
                    Lab(settings(AppTheme.CLASSIC, ThemeMode.LIGHT)) {
                        ModelLabContent(LabFixture.modelLab.copy(config = LabFixture.modelLab.config.copy(profile = com.ailauncher.domain.ai.ModelProfile.BALANCED)), it, ModelLabActions(), firstItem = 3)
                    }
                })
                add(Shot("inference-monitor-amoled") { Lab(settings(AppTheme.AMOLED)) { InferenceMonitorContent(LabFixture.monitor, it) {} } })
            }

            // 1.9 (full version): the notification digest's controls.
            if (BuildConfig.NOTIFICATION_CONTROLS) {
                add(Shot("settings-notifications-material-you-dark") {
                    NotificationControls(settings(AppTheme.MATERIAL_YOU, ThemeMode.DARK).copy(digestRetentionHours = 72, digestBlockedApps = setOf("com.bank")))
                })
                add(Shot("settings-notifications-paused-classic-light") {
                    NotificationControls(settings(AppTheme.CLASSIC, ThemeMode.LIGHT).copy(digestRetentionHours = 6, digestPaused = true))
                })
            }
            // 1.18 (full version): the four signature looks and the theme editor.
            if (BuildConfig.THEME_STUDIO) {
                listOf(AppTheme.CYBER_TECH, AppTheme.LIQUID_GLASS, AppTheme.STUDIO, AppTheme.TERMINAL).forEach { theme ->
                    listOf(ThemeMode.DARK, ThemeMode.LIGHT).forEach { mode ->
                        val name = "studio-${theme.slug}-${mode.name.lowercase()}"
                        add(Shot("$name-dashboard") { OnWallpaper(if (mode == ThemeMode.DARK) DarkWallpaper else LightWallpaper) { DashboardList(settings(theme, mode), 0) } })
                        add(Shot("$name-routine") { OnWallpaper(if (mode == ThemeMode.DARK) DarkWallpaper else LightWallpaper) { Routine(settings(theme, mode)) } })
                    }
                }
                add(Shot("studio-custom-accent-deep-sharp") {
                    DashboardList(
                        settings(AppTheme.GRAPHITE, ThemeMode.DARK).copy(
                            studio = ThemeStudio(accent = 0xF97316, background = BackgroundStyle.DEEP, corners = CornerStyle.SHARP, cards = CardStyle.OUTLINED, type = TypeStyle.TECHNICAL),
                        ),
                        0,
                    )
                })
                add(Shot("theme-editor-studio-light") { Editor(settings(AppTheme.STUDIO, ThemeMode.LIGHT), ThemePreset.byId("liquid_glass")) })
                add(Shot("theme-editor-cyber-dark") { Editor(settings(AppTheme.CYBER_TECH, ThemeMode.DARK), null) })
                add(Shot("home-liquid-glass-light-wallpaper") { Home(settings(AppTheme.LIQUID_GLASS, ThemeMode.LIGHT), LightWallpaper, WallpaperTint.Dark) })
            }
            // 1.23 (full version): the empty-page tip on a card with a close button, and crisp text
            // (no glow) on a mostly dark wallpaper with big light letters, as the owner reported.
            if (BuildConfig.READABLE_TEXT) {
                val emptySecondPage = HomeItems.filter { it.position.page == 0 }
                add(Shot("bug-before-glow-text-empty-page") {
                    Home(
                        settings(AppTheme.MATERIAL_YOU),
                        LetteredWallpaper,
                        WallpaperTint.Dark.copy(shadow = Shadow(Color(0xD9FFFFFF), blurRadius = 16f)),
                        page = 1,
                        items = emptySecondPage,
                        tipCloses = false,
                    )
                })
                add(Shot("bug-after-glow-text-empty-page") { Home(settings(AppTheme.MATERIAL_YOU), LetteredWallpaper, WallpaperTint.Light, page = 1, items = emptySecondPage) })
                add(Shot("home-empty-page-tip-liquid-glass-light") {
                    Home(settings(AppTheme.LIQUID_GLASS, ThemeMode.LIGHT), LightWallpaper, WallpaperTint.Dark, page = 1, items = emptySecondPage)
                })
                add(Shot("home-lettered-wallpaper-neon") { Home(settings(AppTheme.NEON), LetteredWallpaper, WallpaperTint.Light) })
            }
            // 1.25 (full version): the seven new presets, gradients, textures and high contrast.
            if (BuildConfig.THEME_PRESETS_2 && BuildConfig.TEXTURES) {
                add(Shot("theme-editor-presets-aurora") { Editor(settings(AppTheme.AI_CORE), ThemePreset.byId("aurora")) })
                add(Shot("theme-editor-texture-controls-solar-pop") { Editor(settings(AppTheme.STUDIO, ThemeMode.LIGHT), ThemePreset.byId("solar_pop"), firstControl = 4) })
                add(Shot("theme-editor-texture-controls-cyber-violet") { Editor(settings(AppTheme.AI_CORE), ThemePreset.byId("cyber_violet"), firstControl = 5) })
                add(Shot("home-preset-aurora") { Home(preset("aurora"), DarkWallpaper, WallpaperTint.Light) })
                add(Shot("home-preset-midnight-neon") { Home(preset("midnight_neon"), DarkWallpaper, WallpaperTint.Light) })
                add(Shot("home-preset-solar-pop-light-wallpaper") { Home(preset("solar_pop"), LightWallpaper, WallpaperTint.Dark) })
                add(Shot("home-preset-creative-minimal-paper") { Home(preset("creative_minimal"), LightWallpaper, WallpaperTint.Dark) })
                add(Shot("home-preset-frosted-glass") { Home(preset("frosted_glass"), DarkWallpaper, WallpaperTint.Light) })
                add(Shot("settings-backdrop-cyber-violet") { SettingsSections(preset("cyber_violet")) })
                add(Shot("settings-backdrop-fresh-mint") { SettingsSections(preset("fresh_mint")) })
                add(Shot("dashboard-backdrop-aurora") { DashboardList(preset("aurora"), 0) })
                add(Shot("settings-high-contrast-classic-light") {
                    SettingsSections(settings(AppTheme.CLASSIC, ThemeMode.LIGHT).copy(studio = ThemeStudio(contrast = ContrastLevel.HIGH)))
                })
                add(Shot("settings-high-contrast-liquid-glass-dark") {
                    OnWallpaper(DarkWallpaper) { SettingsSections(settings(AppTheme.LIQUID_GLASS, ThemeMode.DARK).copy(studio = ThemeStudio(contrast = ContrastLevel.HIGH))) }
                })
                add(Shot("texture-gallery") { TextureGallery() })
            }
            // 1.19 (full version): the six drawer styles, the Drawer style page and the new home layouts.
            if (BuildConfig.DRAWER_STYLES) {
                add(Shot("drawer-style-classic-grid-material-you") { StyledDrawer(settings(AppTheme.MATERIAL_YOU, ThemeMode.DARK), DrawerLook(DrawerStyle.CLASSIC_GRID)) })
                add(Shot("drawer-style-compact-grid-cyber-tech") { StyledDrawer(settings(AppTheme.CYBER_TECH), DrawerLook(DrawerStyle.COMPACT_GRID, labels = false)) })
                add(Shot("drawer-style-list-most-used-classic-light") {
                    StyledDrawer(settings(AppTheme.CLASSIC, ThemeMode.LIGHT), DrawerLook(DrawerStyle.LIST, sort = DrawerSort.MOST_USED))
                })
                add(Shot("drawer-style-category-cards-liquid-glass") { StyledDrawer(settings(AppTheme.LIQUID_GLASS, ThemeMode.DARK), DrawerLook(DrawerStyle.CATEGORY_CARDS)) })
                add(Shot("drawer-style-smart-studio-light") { StyledDrawer(settings(AppTheme.STUDIO, ThemeMode.LIGHT), DrawerLook(DrawerStyle.SMART)) })
                add(Shot("drawer-style-minimal-text-terminal") { StyledDrawer(settings(AppTheme.TERMINAL), DrawerLook(DrawerStyle.MINIMAL_TEXT, tabs = false)) })
                // 1.22: four suggestions, bold names and a 70% background over the wallpaper.
                add(Shot("drawer-options-bold-70-cyber-tech") {
                    StyledDrawer(settings(AppTheme.CYBER_TECH), DrawerLook(DrawerStyle.CLASSIC_GRID, suggestions = 4, labelWeight = DrawerLabelWeight.BOLD, opacity = 70))
                })
                add(Shot("settings-drawer-style-material-you-dark") { DrawerStylePage(settings(AppTheme.MATERIAL_YOU, ThemeMode.DARK), DrawerLook(DrawerStyle.SMART)) })
                add(Shot("settings-drawer-style-classic-light") { DrawerStylePage(settings(AppTheme.CLASSIC, ThemeMode.LIGHT), DrawerLook(DrawerStyle.CLASSIC_GRID, columns = 5)) })
                add(Shot("home-productivity-material-you") {
                    Home(settings(AppTheme.MATERIAL_YOU).copy(homeLayout = HomeLayout.PRODUCTIVITY), DarkWallpaper, WallpaperTint.Light, data = DayRoutineFixture.widgetData)
                })
                add(Shot("home-productivity-studio-light-wallpaper") {
                    Home(settings(AppTheme.STUDIO, ThemeMode.LIGHT).copy(homeLayout = HomeLayout.PRODUCTIVITY), LightWallpaper, WallpaperTint.Dark, data = DayRoutineFixture.widgetData)
                })
                add(Shot("home-technical-cyber-tech") {
                    Home(settings(AppTheme.CYBER_TECH).copy(homeLayout = HomeLayout.TECHNICAL), DarkWallpaper, WallpaperTint.Light, data = TechFixture.widgetData)
                })
                add(Shot("home-technical-terminal") {
                    Home(settings(AppTheme.TERMINAL).copy(homeLayout = HomeLayout.TECHNICAL), DarkWallpaper, WallpaperTint.Light, data = TechFixture.widgetData)
                })
                add(Shot("settings-home-layouts-graphite") { LayoutPreviews(settings(AppTheme.GRAPHITE)) })
            }
            // 1.20 (full version): the widget kit, densities and the widget editor.
            if (BuildConfig.WIDGET_KIT) {
                add(Shot("home-widget-kit-material-you") {
                    Home(settings(AppTheme.MATERIAL_YOU, ThemeMode.DARK), DarkWallpaper, WallpaperTint.Light, items = KitPageOne, data = KitData)
                })
                add(Shot("home-widget-kit-page-two-classic-light") {
                    Home(settings(AppTheme.CLASSIC, ThemeMode.LIGHT), LightWallpaper, WallpaperTint.Dark, page = 1, items = KitPageTwo, data = KitData)
                })
                add(Shot("home-widget-densities-up-next-cyber-tech") {
                    Home(settings(AppTheme.CYBER_TECH), DarkWallpaper, WallpaperTint.Light, page = 1, items = densities(LauncherWidgetKind.UP_NEXT), data = KitData)
                })
                add(Shot("home-widget-densities-system-terminal") {
                    Home(settings(AppTheme.TERMINAL), DarkWallpaper, WallpaperTint.Light, page = 1, items = densities(LauncherWidgetKind.SYSTEM_STATUS), data = KitData)
                })
                add(Shot("home-widget-kit-styled-liquid-glass") {
                    Home(settings(AppTheme.LIQUID_GLASS, ThemeMode.DARK), DarkWallpaper, WallpaperTint.Light, items = KitStyled, data = KitData)
                })
                add(Shot("widget-editor-up-next-material-you-dark") {
                    WidgetEditorPage(settings(AppTheme.MATERIAL_YOU, ThemeMode.DARK), LauncherWidgetConfig(LauncherWidgetKind.UP_NEXT, style = WidgetStyle(background = WidgetBackground.GLASS)))
                })
                add(Shot("widget-editor-battery-colour-classic-light") {
                    WidgetEditorPage(
                        settings(AppTheme.CLASSIC, ThemeMode.LIGHT),
                        LauncherWidgetConfig(
                            LauncherWidgetKind.BATTERY,
                            style = WidgetStyle(
                                WidgetShape.SOFT,
                                WidgetBackground.COLOR,
                                0x1E3A5F,
                                95,
                                border = WidgetBorder.ACCENT,
                                textSize = WidgetTextSize.LARGE,
                                accent = 0xF59E0B,
                            ),
                        ),
                    )
                })
            }
            // 1.21 (full version): the daily assistant's cards, copy and regenerate, the suggestions.
            // 1.22 (full version): settings in 14 sections, search, a section page.
            if (BuildConfig.SETTINGS_SECTIONS) {
                add(Shot("settings-sections-material-you-dark") { SettingsSections(settings(AppTheme.MATERIAL_YOU, ThemeMode.DARK)) })
                add(Shot("settings-search-battery-classic-light") { SettingsSections(settings(AppTheme.CLASSIC, ThemeMode.LIGHT), query = "battery") })
                add(Shot("settings-section-dashboard-cyber-tech") {
                    SettingsSections(settings(AppTheme.CYBER_TECH).copy(batteryHistory = true), section = SettingsSection.DASHBOARD)
                })
            }
            // 1.22 (full version): dashboard status labels and trends, the AI performance page.
            if (BuildConfig.DASHBOARD_INSIGHTS) {
                add(Shot("dashboard-insights-overview-cyber-tech") { DashboardList(settings(AppTheme.CYBER_TECH), firstItem = 0, ai = AiFixture.writing) })
                add(Shot("dashboard-ai-performance-material-you-dark") { Dashboard(settings(AppTheme.MATERIAL_YOU, ThemeMode.DARK), DashboardPage.AI, ai = AiFixture.measured) })
                add(Shot("dashboard-ai-not-measured-classic-light") { Dashboard(settings(AppTheme.CLASSIC, ThemeMode.LIGHT), DashboardPage.AI, ai = AiFixture.cold) })
                add(Shot("dashboard-thermal-hot-insights-amoled") {
                    Dashboard(settings(AppTheme.AMOLED), DashboardPage.THERMAL, live = SystemFixture.hotLive)
                })
            }
            if (BuildConfig.AI_ACTIONS) {
                add(Shot("chat-action-plan-material-you-dark") { Chat(settings(AppTheme.MATERIAL_YOU, ThemeMode.DARK), ActionPlanConversation) })
            }
            if (BuildConfig.DAILY_ASSISTANT) {
                add(Shot("chat-daily-next-step-material-you") { Chat(settings(AppTheme.MATERIAL_YOU, ThemeMode.DARK), DailyAssistantFixture.nextStep) })
                add(Shot("chat-daily-work-mode-classic-light") { Chat(settings(AppTheme.CLASSIC, ThemeMode.LIGHT), DailyAssistantFixture.workMode) })
                if (BuildConfig.ROUTINE_ASSISTANT) {
                    val routineCards = ToolCardCallbacks(onOpenDayRoutine = {})
                    add(Shot("chat-routine-material-you-dark") { Chat(settings(AppTheme.MATERIAL_YOU, ThemeMode.DARK), DailyAssistantFixture.routine, cardCallbacks = routineCards) })
                    add(Shot("chat-routine-classic-light") { Chat(settings(AppTheme.CLASSIC, ThemeMode.LIGHT), DailyAssistantFixture.routine, cardCallbacks = routineCards) })
                    // 1.35: organizing the routine (asking for the day's times, then the preview with Apply).
                    add(Shot("chat-routine-organize-ask-material-you-dark") {
                        Chat(settings(AppTheme.MATERIAL_YOU, ThemeMode.DARK), DailyAssistantFixture.routineOrganize.take(2), cardCallbacks = routineCards)
                    })
                    add(Shot("chat-routine-organize-preview-classic-light") {
                        Chat(settings(AppTheme.CLASSIC, ThemeMode.LIGHT), DailyAssistantFixture.routineOrganize.drop(2), cardCallbacks = routineCards)
                    })
                    add(Shot("chat-routine-organize-preview-amoled") {
                        Chat(settings(AppTheme.AMOLED, ThemeMode.DARK), DailyAssistantFixture.routineOrganize.drop(2), cardCallbacks = routineCards)
                    })
                    // 1.38: "tomorrow is a holiday", "show my holidays".
                    if (BuildConfig.ROUTINE_HOLIDAYS) {
                        add(Shot("chat-routine-holidays-material-you-dark") {
                            Chat(settings(AppTheme.MATERIAL_YOU, ThemeMode.DARK), DailyAssistantFixture.routineHolidays, cardCallbacks = routineCards)
                        })
                        add(Shot("chat-routine-holidays-classic-light") {
                            Chat(settings(AppTheme.CLASSIC, ThemeMode.LIGHT), DailyAssistantFixture.routineHolidays, cardCallbacks = routineCards)
                        })
                    }
                }
                add(Shot("chat-daily-phone-slow-cyber-tech") {
                    Chat(settings(AppTheme.CYBER_TECH), DailyAssistantFixture.phoneSlow, regenerableId = DailyAssistantFixture.REGENERABLE_ID)
                })
            }
            // 1.26 (full version): the Command Center, folders out of their icon, the motion settings.
            if (BuildConfig.COMMAND_CENTER) {
                add(Shot("command-center-material-you-dark") { CommandCenterScene(settings(AppTheme.MATERIAL_YOU, ThemeMode.DARK), DarkWallpaper, WallpaperTint.Light) })
                add(Shot("command-center-typing-classic-light") { CommandCenterScene(settings(AppTheme.CLASSIC, ThemeMode.LIGHT), LightWallpaper, WallpaperTint.Dark, query = "ma") })
                add(Shot("command-center-liquid-glass") { CommandCenterScene(settings(AppTheme.LIQUID_GLASS, ThemeMode.DARK), DarkWallpaper, WallpaperTint.Light) })
            }
            if (BuildConfig.MOTION_ENGINE) {
                add(Shot("folder-from-icon-cyber-tech") { FolderPopupScene(settings(AppTheme.CYBER_TECH), DarkWallpaper, WallpaperTint.Light) })
                add(Shot("folder-from-icon-classic-light") { FolderPopupScene(settings(AppTheme.CLASSIC, ThemeMode.LIGHT), LightWallpaper, WallpaperTint.Dark) })
                add(Shot("settings-motion-material-you-dark") {
                    val chosen = settings(AppTheme.MATERIAL_YOU, ThemeMode.DARK)
                    SettingsSections(
                        chosen.copy(studio = chosen.studio.copy(motion = MotionLevel.ENHANCED), motion = MotionSettings(launch = LaunchStyle.ZOOM, speed = MotionSpeed.BRISK)),
                        query = "app launch",
                    )
                })
            }
            // 1.27 (full version): Clock Studio, Battery Studio and the widget library.
            if (BuildConfig.CLOCK_STUDIO) {
                add(Shot("home-clock-flip-material-you") {
                    Home(settings(AppTheme.MATERIAL_YOU, ThemeMode.DARK).copy(clockFace = ClockFace.FLIP, clockDesign = ClockDesign(alignment = ClockAlignment.CENTER)), DarkWallpaper, WallpaperTint.Light)
                })
                add(Shot("home-clock-geometric-glass-classic-light") {
                    Home(
                        settings(AppTheme.CLASSIC, ThemeMode.LIGHT).copy(clockFace = ClockFace.DIAL_GEOMETRIC, clockDesign = ClockDesign(plate = ClockPlate.GLASS, secondZone = "Asia/Tokyo")),
                        LightWallpaper,
                        WallpaperTint.Dark,
                    )
                })
                add(Shot("home-clock-split-accent-cyber-tech") {
                    Home(
                        settings(AppTheme.CYBER_TECH).copy(
                            clockFace = ClockFace.SPLIT,
                            clockDesign = ClockDesign(seconds = true, weight = ClockWeight.THIN, size = 120, accent = 0x22D3EE, secondZone = "Europe/London"),
                        ),
                        DarkWallpaper,
                        WallpaperTint.Light,
                    )
                })
                add(Shot("home-clock-circular-card-texture-liquid-glass") {
                    Home(
                        settings(AppTheme.LIQUID_GLASS, ThemeMode.DARK).copy(
                            clockFace = ClockFace.CIRCULAR,
                            clockDesign = ClockDesign(plate = ClockPlate.SOFT, plateOpacity = 80, texture = Texture.GRAIN, alignment = ClockAlignment.CENTER),
                        ),
                        DarkWallpaper,
                        WallpaperTint.Light,
                    )
                })
                add(Shot("clock-faces-digital-and-flip") {
                    ClockGallery(settings(AppTheme.MATERIAL_YOU, ThemeMode.DARK), DarkWallpaper, WallpaperTint.Light, ClockFace.entries.filter { it.family == ClockFamily.DIGITAL || it.family == ClockFamily.FLIP })
                })
                add(Shot("clock-faces-analog-and-creative") {
                    ClockGallery(settings(AppTheme.CLASSIC, ThemeMode.LIGHT), LightWallpaper, WallpaperTint.Dark, ClockFace.entries.filter { it.family == ClockFamily.ANALOG || it.family == ClockFamily.CREATIVE })
                })
                add(Shot("clock-studio-flip-material-you-dark") {
                    val chosen = settings(AppTheme.MATERIAL_YOU, ThemeMode.DARK)
                    StudioScene(chosen, StudioTab.CLOCK, ClockStudioDraft.from(chosen).copy(face = ClockFace.FLIP, clock = ClockDesign(alignment = ClockAlignment.CENTER, plate = ClockPlate.GLASS)))
                })
            }
            if (BuildConfig.BATTERY_STUDIO) {
                add(Shot("battery-styles-material-you-dark") { BatteryGallery(settings(AppTheme.MATERIAL_YOU, ThemeMode.DARK), DarkWallpaper, WallpaperTint.Light) })
                add(Shot("battery-styles-classic-light") { BatteryGallery(settings(AppTheme.CLASSIC, ThemeMode.LIGHT), LightWallpaper, WallpaperTint.Dark) })
                add(Shot("battery-studio-ring-classic-light") {
                    val chosen = settings(AppTheme.CLASSIC, ThemeMode.LIGHT)
                    StudioScene(chosen, StudioTab.BATTERY, ClockStudioDraft.from(chosen).copy(battery = BatteryDesign(style = BatteryStyle.RING, thickness = BatteryThickness.THICK)), LightWallpaper, WallpaperTint.Dark)
                })
            }
            if (BuildConfig.WIDGET_LIBRARY) {
                add(Shot("home-widget-library-material-you") {
                    Home(settings(AppTheme.MATERIAL_YOU, ThemeMode.DARK), DarkWallpaper, WallpaperTint.Light, page = 1, items = LibraryPageOne, data = LibraryData)
                })
                add(Shot("home-widget-library-month-classic-light") {
                    Home(settings(AppTheme.CLASSIC, ThemeMode.LIGHT), LightWallpaper, WallpaperTint.Dark, page = 1, items = LibraryPageTwo, data = LibraryData)
                })
            }
            // 1.28 (full version): Wallpaper & Lock Screen Studio, with the real renderer on a sample picture.
            if (BuildConfig.WALLPAPER_STUDIO) {
                add(Shot("wallpaper-studio-home-material-you-dark") {
                    WallpaperScene(
                        settings(AppTheme.MATERIAL_YOU, ThemeMode.DARK),
                        WallpaperEdit(),
                        backup = WallpaperBackup(WallpaperTarget.BOTH, 0, homeWasDefault = true, lockWasShared = true),
                    )
                })
                add(Shot("wallpaper-studio-lock-text-classic-light") {
                    WallpaperScene(
                        settings(AppTheme.CLASSIC, ThemeMode.LIGHT),
                        WallpaperEdit(zoom = 140, centerY = 0.58f, text = "Make today count", textFont = ClockFont.SERIF, textSize = LockTextSize.LARGE),
                        WallpaperTab.TEXT,
                        WallpaperPreview.LOCK,
                    )
                })
                add(Shot("wallpaper-studio-adjust-liquid-glass") {
                    WallpaperScene(
                        settings(AppTheme.LIQUID_GLASS, ThemeMode.DARK),
                        WallpaperEdit(brightness = -20, blur = 6, vignette = 45, tint = 0x3B82F6, texture = Texture.GRAIN),
                        WallpaperTab.ADJUST,
                    )
                })
                add(Shot("wallpaper-studio-colours-cyber-tech") {
                    WallpaperScene(settings(AppTheme.CYBER_TECH), WallpaperEdit(saturation = 130), WallpaperTab.COLOURS)
                })
                add(Shot("wallpaper-studio-empty-live-wallpaper-studio-light") {
                    WallpaperScene(settings(AppTheme.STUDIO, ThemeMode.LIGHT), null, support = WallpaperSupport(liveHome = true))
                })
            }
            // 1.29 (full version): Personalization Studio, with recent changes and saved looks.
            if (BuildConfig.PERSONALIZATION_STUDIO) {
                add(Shot("personalization-studio-material-you-dark") { PersonalScene(settings(AppTheme.MATERIAL_YOU, ThemeMode.DARK), customised = true) })
                add(Shot("personalization-studio-sections-cyber-tech") { PersonalScene(settings(AppTheme.CYBER_TECH), customised = true, scrollTo = 3) })
                add(Shot("personalization-studio-looks-liquid-glass") { PersonalScene(settings(AppTheme.LIQUID_GLASS, ThemeMode.DARK), customised = true, scrollTo = 7) })
                add(Shot("personalization-studio-new-material-you-light") { PersonalScene(LauncherSettings(onboardingCompleted = true), customised = false) })
            }
            // 1.30 (full version): the low-power look, and settings at Android's largest text size.
            if (BuildConfig.LOW_POWER_VISUALS) {
                add(Shot("settings-low-power-material-you-dark") {
                    val chosen = settings(AppTheme.MATERIAL_YOU, ThemeMode.DARK)
                    SettingsSections(chosen.copy(motion = MotionSettings(lowPower = LowPowerVisuals.ALWAYS)), query = "low power")
                })
                if (BuildConfig.THEME_PRESETS_2 && BuildConfig.TEXTURES) {
                    add(Shot("home-low-power-aurora") { Home(preset("aurora").copy(motion = MotionSettings(lowPower = LowPowerVisuals.ALWAYS)), DarkWallpaper, WallpaperTint.Light) })
                }
                add(Shot("settings-motion-text-200-classic-light") {
                    LargeText { SettingsSections(settings(AppTheme.CLASSIC, ThemeMode.LIGHT), query = "low power") }
                })
            }
            // 1.33 (full version): Personal and Work in the app drawer, for a work profile.
            if (BuildConfig.WORK_APPS) {
                add(Shot("drawer-work-material-you-dark") {
                    Drawer(settings(AppTheme.MATERIAL_YOU, ThemeMode.DARK), DrawerTab.ALPHABETICAL, DrawerLayout.GRID, work = PrivateSpaceFixture.work(), showingWork = true)
                })
                add(Shot("drawer-work-paused-classic-light") {
                    Drawer(settings(AppTheme.CLASSIC, ThemeMode.LIGHT), DrawerTab.ALPHABETICAL, DrawerLayout.GRID, work = PrivateSpaceFixture.work(paused = true), showingWork = true)
                })
                add(Shot("drawer-work-empty-studio-light") {
                    Drawer(settings(AppTheme.STUDIO, ThemeMode.LIGHT), DrawerTab.ALPHABETICAL, DrawerLayout.GRID, work = PrivateSpaceFixture.work(apps = emptyList()), showingWork = true)
                })
                add(Shot("drawer-work-list-amoled") {
                    Drawer(settings(AppTheme.AMOLED), DrawerTab.ALPHABETICAL, DrawerLayout.LIST, work = PrivateSpaceFixture.work(), showingWork = true)
                })
                add(Shot("drawer-personal-with-work-tabs-colorful-dark") {
                    Drawer(settings(AppTheme.COLORFUL, ThemeMode.DARK), DrawerTab.ALPHABETICAL, DrawerLayout.GRID, work = PrivateSpaceFixture.work())
                })
                add(Shot("drawer-search-work-match-cyber-tech") {
                    Drawer(settings(AppTheme.CYBER_TECH), DrawerTab.ALPHABETICAL, DrawerLayout.GRID, work = PrivateSpaceFixture.work(), query = "o")
                })
                add(Shot("drawer-work-minimal-mono-light") {
                    Drawer(settings(AppTheme.MONOCHROME, ThemeMode.LIGHT).copy(minimalMode = true), DrawerTab.ALPHABETICAL, DrawerLayout.GRID, work = PrivateSpaceFixture.work(), showingWork = true)
                })
                add(Shot("drawer-work-text-200-classic-light") {
                    LargeText { Drawer(settings(AppTheme.CLASSIC, ThemeMode.LIGHT), DrawerTab.ALPHABETICAL, DrawerLayout.GRID, work = PrivateSpaceFixture.work(), showingWork = true) }
                })
            }
            // 1.32 (full version): Private Space with hidden apps, clones and private files.
            if (BuildConfig.PRIVATE_FILES || BuildConfig.APP_CLONES) {
                add(Shot("private-space-apps-material-you-dark") {
                    PrivateSpaceScene(settings(AppTheme.MATERIAL_YOU, ThemeMode.DARK), PrivateSpaceFixture.state(), PrivateTab.APPS)
                })
                add(Shot("private-space-apps-unprotected-classic-light") {
                    PrivateSpaceScene(settings(AppTheme.CLASSIC, ThemeMode.LIGHT), PrivateSpaceFixture.state(hidden = emptyList()), PrivateTab.APPS, unprotected = true)
                })
            }
            if (BuildConfig.APP_CLONES) {
                add(Shot("private-space-clones-material-you-dark") {
                    PrivateSpaceScene(settings(AppTheme.MATERIAL_YOU, ThemeMode.DARK), PrivateSpaceFixture.state(), PrivateTab.CLONES)
                })
                add(Shot("private-space-clones-setup-cyber-tech") {
                    PrivateSpaceScene(settings(AppTheme.CYBER_TECH), PrivateSpaceFixture.state(clones = PrivateSpaceFixture.noCloneSpace), PrivateTab.CLONES)
                })
                add(Shot("private-space-clones-work-profile-studio-light") {
                    PrivateSpaceScene(settings(AppTheme.STUDIO, ThemeMode.LIGHT), PrivateSpaceFixture.state(clones = PrivateSpaceFixture.workProfileOnly), PrivateTab.CLONES)
                })
            }
            if (BuildConfig.PRIVATE_FILES) {
                add(Shot("private-space-files-material-you-dark") {
                    PrivateSpaceScene(settings(AppTheme.MATERIAL_YOU, ThemeMode.DARK), PrivateSpaceFixture.state(), PrivateTab.FILES)
                })
                add(Shot("private-space-files-importing-liquid-glass") {
                    PrivateSpaceScene(
                        settings(AppTheme.LIQUID_GLASS, ThemeMode.DARK),
                        PrivateSpaceFixture.state(importing = PrivateImportProgress(done = 2, total = 5, bytesDone = 30_000_000, bytesTotal = 80_000_000)),
                        PrivateTab.FILES,
                    )
                })
                add(Shot("private-space-files-empty-colorful-light") {
                    PrivateSpaceScene(settings(AppTheme.COLORFUL, ThemeMode.LIGHT), PrivateSpaceFixture.state(files = PrivateFilesState.Ready(emptyList(), 0)), PrivateTab.FILES)
                })
                add(Shot("private-space-files-text-200-classic-light") {
                    LargeText { PrivateSpaceScene(settings(AppTheme.CLASSIC, ThemeMode.LIGHT), PrivateSpaceFixture.state(), PrivateTab.FILES) }
                })
            }
            add(Shot("settings-theme-picker-light") { Picker(settings(AppTheme.COLORFUL, ThemeMode.LIGHT)) })
            add(Shot("settings-theme-picker-dark") { Picker(settings(AppTheme.NEON, ThemeMode.DARK)) })
            if (BuildConfig.CUSTOM_MODELS) {
                // 1.37: the "Import this model?" check, for a Llama model and for a vision projector.
                add(Shot("model-import-llama-material-dark") { ImportCheckScene(settings(AppTheme.MATERIAL_YOU, ThemeMode.DARK), ImportFixture.llama) })
                add(Shot("model-import-llama-classic-light") { ImportCheckScene(settings(AppTheme.CLASSIC, ThemeMode.LIGHT), ImportFixture.llama) })
                add(Shot("model-import-mmproj-amoled-dark") { ImportCheckScene(settings(AppTheme.AMOLED, ThemeMode.DARK), ImportFixture.projector) })
                add(Shot("model-import-llama-text-200-classic-light") { LargeText { ImportCheckScene(settings(AppTheme.CLASSIC, ThemeMode.LIGHT), ImportFixture.llama) } })
            }
        }

        val outDir = File(System.getProperty("screenshotDir") ?: "build/outputs/screenshots").apply { mkdirs() }
        var current by mutableStateOf(shots.first())
        compose.setContent {
            CompositionLocalProvider(LocalInspectionMode provides true, LocalAsyncImagePreviewHandler provides FakeIcons) {
                current.content()
            }
        }
        shots.forEach { shot ->
            current = shot
            compose.waitForIdle()
            val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
            assertWithMessage("${shot.name} drew real content").that(distinctColours(bitmap)).isAtLeast(64)
            File(outDir, "${shot.name}.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    // ------------------------------------------------------------------------------------ scenes

    @Composable
    private fun Home(
        settings: LauncherSettings,
        wallpaper: Brush,
        tint: WallpaperTint,
        page: Int = 0,
        items: List<HomeItem> = HomeItems,
        widgets: Boolean = false,
        battery: BatteryGlance? = null,
        nowPlaying: NowPlaying? = null,
        query: String = "",
        instant: InstantResults = InstantResults(),
        data: LauncherWidgetData? = null,
        tipCloses: Boolean = BuildConfig.READABLE_TEXT,
    ) {
        AiLauncherTheme(settings) {
            Box(Modifier.fillMaxSize().background(wallpaper)) {
                // As LauncherHomeScreen: the theme's gradient and texture over the wallpaper.
                ThemeBackdrop(Backdrops.home(MaterialTheme.colorScheme, LocalLauncherStyle.current.studio, lightText = !tint.darkText), Modifier.fillMaxSize())
                HomeContent(
                    state = HomeUiState(
                        now = Now,
                        use24Hour = false,
                        upcoming = UpcomingEvent(UpcomingEvent.Kind.ALARM, "Gym", Now.plusHours(21).toInstant().toEpochMilli()),
                        dock = Apps.filter { it.isInDock }.sortedBy { it.dockPosition }.take(4).map { DockEntry.App(it) } +
                            DockEntry.Folder(WorkFolder.copy(dockPosition = 4)),
                        apps = Apps.associateBy { it.componentKey },
                        homeItems = items,
                        pageCount = 2,
                        folders = AllFolders.associateBy { it.id },
                        pills = listOf(SmartPill("otp", "Bank", SmartExtraction.Otp("482913"), Now.toInstant().toEpochMilli())),
                        badges = mapOf(Apps[1].packageName to 3),
                        glance = Glance(
                            openTodos = 3,
                            urgentTodos = 1,
                            nextBlock = PlannerBlock(1, Now.toLocalDate(), 10 * 60, 90, "Deep work", null, false),
                        ),
                        settings = settings,
                        widgetData = data ?: if (widgets) WidgetData else LauncherWidgetData(),
                        battery = battery,
                    ),
                    tint = tint,
                    style = LocalLauncherStyle.current,
                    pagerState = rememberPagerState(initialPage = page) { 2 },
                    queryState = rememberTextFieldState(query),
                    clip = null,
                    widgetHost = null,
                    editingWidgetId = null,
                    callbacks = HomeCallbacks(dragEnabled = true, onHideEmptyPageTip = if (tipCloses) ({}) else null),
                    nowPlaying = nowPlaying,
                    instant = instant,
                )
            }
        }
    }

    /** CLOCK_STUDIO (1.27): [faces] two to a row, each with its name, as the home screen draws them. */
    @Composable
    private fun ClockGallery(settings: LauncherSettings, wallpaper: Brush, tint: WallpaperTint, faces: List<ClockFace>) {
        AiLauncherTheme(settings) {
            Box(Modifier.fillMaxSize().background(wallpaper)) {
                Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 28.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    faces.chunked(2).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { face ->
                                Column(Modifier.weight(1f)) {
                                    val style = LocalLauncherStyle.current.copy(
                                        clockFace = face,
                                        clockBattery = true,
                                        clockDesign = ClockDesign(size = 70, secondZone = "Europe/London".takeIf { face == ClockFace.FLOATING }),
                                    )
                                    CompositionLocalProvider(LocalLauncherStyle provides style) {
                                        StudioClock(Now, false, tint, style, BatteryGlance(76, false), onClick = {}, modifier = Modifier.height(140.dp), live = false)
                                    }
                                    Text("${face.family.label} · ${face.label}", style = MaterialTheme.typography.labelMedium, color = tint.secondary)
                                }
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }

    /** BATTERY_STUDIO (1.27): every Battery widget style at a few levels, as on the home screen. */
    @Composable
    private fun BatteryGallery(settings: LauncherSettings, wallpaper: Brush, tint: WallpaperTint) {
        AiLauncherTheme(settings) {
            Box(Modifier.fillMaxSize().background(wallpaper)) {
                Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 28.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    BatteryCase(BatteryStyle.RING, 64, true, 4, 1, tint)
                    BatteryCase(BatteryStyle.BAR, 18, false, 4, 1, tint)
                    BatteryCase(BatteryStyle.DASHBOARD, 82, true, 4, 2, tint)
                    Row {
                        BatteryCase(BatteryStyle.PERCENT, 100, true, 2, 1, tint)
                        BatteryCase(BatteryStyle.VERTICAL, 7, false, 2, 1, tint)
                    }
                    Row {
                        BatteryCase(BatteryStyle.ICON, 45, false, 2, 1, tint)
                        BatteryCase(BatteryStyle.CLASSIC, 45, false, 2, 1, tint)
                    }
                }
            }
        }
    }

    @Composable
    private fun BatteryCase(style: BatteryStyle, level: Int, charging: Boolean, spanX: Int, spanY: Int, tint: WallpaperTint) {
        val glance = TechFixture.glance.copy(
            batteryPercent = level,
            charging = charging,
            batteryPlugged = if (charging) "USB" else null,
            batteryVoltageMv = 4_180,
            chargeTimeLeftMillis = if (charging && level < 100) 85 * 60_000L else null,
        )
        val base = LocalLauncherStyle.current
        CompositionLocalProvider(LocalLauncherStyle provides base.copy(batteryDesign = BatteryDesign(style = style))) {
            Box(Modifier.size(92.dp * spanX, 96.dp * spanY)) {
                LauncherWidgetView(
                    config = LauncherWidgetConfig(LauncherWidgetKind.BATTERY),
                    data = LauncherWidgetData(system = glance),
                    now = Now,
                    use24Hour = false,
                    callbacks = LauncherWidgetCallbacks(),
                    onLongPress = {},
                    tint = tint,
                )
            }
        }
    }

    /** CLOCK_STUDIO / BATTERY_STUDIO (1.27): the studio over a sample wallpaper, with [draft] previewed. */
    @Composable
    private fun StudioScene(settings: LauncherSettings, tab: StudioTab, draft: ClockStudioDraft, wallpaper: Brush = DarkWallpaper, tint: WallpaperTint = WallpaperTint.Light) {
        AiLauncherTheme(settings) {
            ClockStudioContent(
                ui = ClockStudioUiState(settings, draft, BatteryGlance(76, false)),
                actions = ClockStudioActions(),
                initialTab = tab,
                now = Now,
                previewTint = tint,
                previewBackground = wallpaper,
            )
        }
    }

    /** WALLPAPER_STUDIO (1.28): the studio with [edit] of [SamplePhoto] drawn by the real renderer ([edit] null: no picture yet). */
    @Composable
    private fun WallpaperScene(
        settings: LauncherSettings,
        edit: WallpaperEdit?,
        tab: WallpaperTab = WallpaperTab.PICTURE,
        preview: WallpaperPreview = WallpaperPreview.HOME,
        support: WallpaperSupport = WallpaperSupport(canKeepCopy = true),
        backup: WallpaperBackup? = null,
    ) {
        val empty = WallpaperStudioUiState(loading = false, support = support, backup = backup)
        val ui = if (edit == null) {
            empty
        } else {
            empty.copy(hasPicture = true, pictureWidth = SamplePhoto.width, pictureHeight = SamplePhoto.height, edit = edit)
                .showing(WallpaperRenderer.preview(SamplePhoto, edit, empty.screenWidth, empty.screenHeight))
        }
        AiLauncherTheme(settings) {
            WallpaperStudioContent(ui, WallpaperStudioActions(), initialTab = tab, initialPreview = preview)
        }
    }

    /**
     * PERSONALIZATION_STUDIO (1.29): the hub over [base]; [customised] adds changes, recent
     * changes and saved looks; [scrollTo] is the first list item shown.
     */
    @Composable
    private fun PersonalScene(base: LauncherSettings, customised: Boolean, scrollTo: Int = 0) {
        val now = 1_766_000_000_000L
        val minute = 60_000L
        val current = if (customised) {
            base.copy(
                studio = base.studio.copy(accent = 0x3B82F6, texture = TextureSettings(texture = Texture.GRAIN)),
                homeGridColumns = 5,
                clockFace = ClockFace.SPLIT,
                hapticFeedback = false,
                assistant = AssistantProfile(name = "Aura", tone = AssistantTone.PROFESSIONAL, length = ResponseLength.SHORT),
            )
        } else {
            base
        }
        val history = if (customised) {
            listOfNotNull(
                PersonalHistory.change(4, now - 2 * minute, current.copy(hapticFeedback = true), current),
                PersonalHistory.change(3, now - 45 * minute, current.copy(clockFace = ClockFace.CLASSIC), current, "Applied the look “Work focus”"),
                PersonalHistory.change(2, now - 5 * 60 * minute, current.copy(homeGridColumns = 4), current),
                PersonalHistory.change(1, now - 26 * 60 * minute, base, current, "Reset motion"),
            )
        } else {
            emptyList()
        }
        val looks = if (customised) {
            listOf(
                PersonalLooks.capture(1, "Work focus", current, now - 3 * 24 * 60 * minute, PersonalSections.ALL - PersonalSection.AI),
                PersonalLooks.capture(
                    2, "Evening",
                    settings(AppTheme.AMOLED, ThemeMode.DARK).copy(studio = ThemeStudio(accent = 0xF59E0B), clockFace = ClockFace.DIAL_THIN),
                    now - 9 * 24 * 60 * minute,
                    setOf(PersonalSection.APPEARANCE, PersonalSection.CLOCKS),
                ),
                PersonalLooks.capture(
                    3, "Weekend",
                    settings(AppTheme.COLORFUL, ThemeMode.LIGHT).copy(homeGridColumns = 4),
                    now - 20 * 24 * 60 * minute,
                    PersonalSections.ALL,
                ),
            )
        } else {
            emptyList()
        }
        val ui = PersonalizationUiState(
            loading = false,
            settings = current,
            customised = PersonalSections.customised(current),
            history = history,
            looks = looks,
        )
        AiLauncherTheme(current) {
            PersonalizationStudioContent(ui, PersonalizationActions(), nowMillis = now, listState = rememberLazyListState(initialFirstVisibleItemIndex = scrollTo))
        }
    }

    /** PRIVATE_FILES / APP_CLONES (1.32): Private Space, unlocked, on [tab]. */
    @Composable
    private fun PrivateSpaceScene(settings: LauncherSettings, state: PrivateSpaceState, tab: PrivateTab, unprotected: Boolean = false) {
        AiLauncherTheme(settings) {
            PrivateSpaceContent(
                state = state,
                unprotected = unprotected,
                actions = PrivateSpaceFixture.actions,
                onBack = {},
                onLock = {},
                initialTab = tab,
            )
        }
    }

    /** COMMAND_CENTER: the panel over the home screen ([query]: something typed). */
    @Composable
    private fun CommandCenterScene(settings: LauncherSettings, wallpaper: Brush, tint: WallpaperTint, query: String = "") {
        Box(Modifier.fillMaxSize()) {
            Home(settings, wallpaper, tint)
            AiLauncherTheme(settings) {
                val favourites = CommandCenter.favourites(Apps.filter { it.isInDock }.sortedBy { it.dockPosition })
                val opened = Apps.filter { !it.isInDock }.take(4).mapIndexed { i, app -> app.copy(lastLaunchedAt = 100L - i) }
                CommandCenterPanel(
                    info = CommandCenterInfo(
                        now = Now,
                        use24Hour = false,
                        battery = CommandCenter.batteryText(BatteryGlance(82, charging = false)),
                        charging = false,
                        favourites = favourites,
                        recents = CommandCenter.recents(opened, favourites),
                        apps = Apps,
                        shortcuts = CommandCenter.shortcuts(themeEditor = true),
                    ),
                    onLaunch = { _, _ -> },
                    onAsk = {},
                    onShortcut = {},
                    onDismissed = {},
                    query = rememberTextFieldState(query),
                )
            }
        }
    }

    /** MOTION_ENGINE: the Work folder opened out of its icon (bottom left of the home grid) over the dimmed home screen. */
    @Composable
    private fun FolderPopupScene(settings: LauncherSettings, wallpaper: Brush, tint: WallpaperTint) {
        Box(Modifier.fillMaxSize()) {
            Home(settings, wallpaper, tint)
            AiLauncherTheme(settings) {
                val byPackage = Apps.associateBy { it.packageName }
                FolderSheet(
                    folder = WorkFolder,
                    apps = WorkFolder.packageNames.mapNotNull { byPackage[it] },
                    columns = 4,
                    onLaunch = {},
                    onEditDetails = {},
                    onEditApps = {},
                    onRemoveApp = {},
                    onAddToHome = {},
                    onToggleDock = {},
                    onDelete = {},
                    onDismiss = {},
                    presentation = FolderPresentation.FromIcon(androidx.compose.ui.geometry.Rect(60f, 1300f, 160f, 1400f)),
                )
            }
        }
    }

    /** The folder editor sheet's content, as it opens (smart mode for a smart folder). */
    @Composable
    private fun FolderEditor(settings: LauncherSettings, folder: CustomFolder?) {
        AiLauncherTheme(settings) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxSize()) {
                Box(Modifier.statusBarsPadding().padding(top = 16.dp)) {
                    FolderEditorContent(
                        existing = folder,
                        allApps = Apps.sortedBy { it.label },
                        initialSelection = folder?.packageNames ?: listOf(Apps[5].packageName, Apps[6].packageName),
                        onSave = { _, _, _, _, _ -> },
                        onDismiss = {},
                        smartFolders = true,
                        previewCount = { rule -> if (rule == FolderRule.LauncherTools) 8 else 3 },
                    )
                }
            }
        }
    }

    @Composable
    private fun Drawer(
        settings: LauncherSettings,
        tab: DrawerTab,
        layout: DrawerLayout,
        folders: List<CustomFolder> = listOf(WorkFolder, TravelFolder),
        /** WORK_APPS: the phone's work profile, the Work side showing, and a search. */
        work: WorkApps? = null,
        showingWork: Boolean = false,
        query: String = "",
        /** DETAILED_CATEGORIES: sections from the owner's detailed list. */
        detailed: Boolean = false,
    ) {
        AiLauncherTheme(settings) {
            Box(Modifier.fillMaxSize().background(DarkWallpaper)) {
                val drawn = drawerState(tab, if (settings.minimalMode) DrawerLayout.LIST else layout, folders)
                val base = if (detailed) drawn.copy(categories = detailedSections()) else drawn
                val searching = query.isNotBlank()
                DrawerContent(
                    state = base.copy(
                        work = work,
                        showingWork = showingWork && work != null,
                        query = query,
                        searchResults = if (searching) FuzzyMatcher.rank(query, Apps) { listOf(it.label) }.map { it.first } else emptyList(),
                        workResults = WorkAppRules.search(query, work),
                    ),
                    queryState = rememberTextFieldState(query),
                    minimal = settings.minimalMode,
                    callbacks = DrawerCallbacks(workIcon = { app, size -> PrivateSpaceFixture.workIcon(app, size) }),
                )
            }
        }
    }

    /** WIDGET_KIT (1.20): the widget editor, as its full-screen dialog shows it. */
    @Composable
    private fun WidgetEditorPage(settings: LauncherSettings, config: LauncherWidgetConfig) {
        AiLauncherTheme(settings) {
            WidgetEditor(config, KitData, Now, use24Hour = false, tint = WallpaperTint.Light, onApply = { _, _ -> }, onDismiss = {})
        }
    }

    /** DRAWER_STYLES (1.19): the drawer in [look], as the view model fills it for that style. */
    @Composable
    private fun StyledDrawer(settings: LauncherSettings, look: DrawerLook) {
        AiLauncherTheme(settings) {
            Box(Modifier.fillMaxSize().background(DarkWallpaper)) {
                DrawerContent(
                    // As the view model fills it: as many suggestions as the look asks for.
                    state = styledDrawerState(look).let { it.copy(suggestions = it.suggestions.take(look.suggestionCount)) },
                    queryState = rememberTextFieldState(),
                    minimal = false,
                    callbacks = DrawerCallbacks(onCustomizeDrawer = {}),
                )
            }
        }
    }

    /** DRAWER_STYLES (1.19): the Drawer style page with its live preview. */
    @Composable
    private fun DrawerStylePage(settings: LauncherSettings, look: DrawerLook) {
        AiLauncherTheme(settings) {
            DrawerStyleContent(settings.withDrawerLook(look), styledDrawerState(look), DrawerStyleActions())
        }
    }

    /** DRAWER_STYLES (1.19): the layout choice and the four layouts' sketches. */
    @Composable
    private fun LayoutPreviews(settings: LauncherSettings) {
        AiLauncherTheme(settings) {
            Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                Column(Modifier.statusBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    HomeLayoutChoice(HomeLayout.TECHNICAL) {}
                    listOf(HomeLayout.PRODUCTIVITY to HomeLayout.TECHNICAL, HomeLayout.FOCUS to HomeLayout.DASHBOARD).forEach { (left, right) ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            HomeLayoutPreview(left, left.parts, Modifier.weight(1f))
                            HomeLayoutPreview(right, right.parts, Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }

    private fun styledDrawerState(look: DrawerLook): DrawerUiState {
        val byName = Apps.sortedBy { it.label }
        val used = byName.mapIndexed { i, app -> app.copy(launchCount = (i * 7919) % 23, lastLaunchedAt = ((i * 31) % 11).toLong()) }
        return drawerState(DrawerTab.ALPHABETICAL, look.layout, listOf(WorkFolder, TravelFolder)).copy(
            columns = look.gridColumns,
            look = look,
            sorted = if (look.sort == DrawerSort.NAME || !look.style.hasTabs) emptyList() else DrawerArrangement.sorted(used, look.sort),
            recent = if (look.style == DrawerStyle.SMART) byName.drop(5).take(4) else emptyList(),
            newApps = if (look.style == DrawerStyle.SMART) byName.takeLast(2) else emptyList(),
            allByName = if (look.style == DrawerStyle.SMART) byName else emptyList(),
        )
    }

    /** DETAILED_CATEGORIES: the fixture apps sorted the way the instant sorter does, in the owner's order. */
    private fun detailedSections(): List<CategorySection> {
        val sorted = Apps.map { app ->
            val detailed = DetailedCategorizer.known(app.packageName) ?: DetailedCategorizer.guess(app.packageName, app.label)
                ?: app.category?.let(DetailedCategory::forGroup)
            app.copy(category = detailed?.group ?: app.category, detailed = detailed)
        }.groupBy { it.detailed }
        return DetailedCategory.entries.mapNotNull { detailed ->
            sorted[detailed]?.let { CategorySection(detailed.group, it.sortedBy { app -> app.label }, detailed) }
        } + sorted[null]?.let { listOf(CategorySection(null, it)) }.orEmpty()
    }

    private fun drawerState(tab: DrawerTab, layout: DrawerLayout, folders: List<CustomFolder>) = DrawerUiState(
        loading = false,
        tab = tab,
        layout = layout,
        columns = 4,
        alphabetical = Apps.sortedBy { it.label }.groupBy { it.label.first().uppercase() }
            .map { (letter, apps) -> AlphaSection(letter, apps) },
        categories = Apps.groupBy { it.category }.toSortedMap(compareBy<AppCategory?> { it?.ordinal ?: Int.MAX_VALUE })
            .map { (category, apps) -> CategorySection(category, apps.sortedBy { it.label }) },
        totalApps = Apps.size,
        notSortedByAi = 0,
        progress = CategorizationProgress(running = false, categorized = 0, total = 0),
        modelReady = true,
        folders = folders,
        appsByPackage = Apps.groupBy { it.packageName },
        suggestions = Apps.take(5),
        badges = mapOf(Apps[1].packageName to 2),
    )

    /** The assistant screen as the app draws it (top bar, conversation, input with quick actions). */
    @Composable
    private fun Chat(
        settings: LauncherSettings,
        conversation: List<ChatMessageUi>,
        wallpaper: Boolean = false,
        regenerableId: Long? = null,
        cardCallbacks: ToolCardCallbacks = ToolCardCallbacks(),
    ) {
        AiLauncherTheme(settings) {
            Box(Modifier.fillMaxSize().then(if (wallpaper) Modifier.background(DarkWallpaper) else Modifier)) {
            if (wallpaper) ChatBackdrop(ChatBackground.WALLPAPER, null, null, 0.55f)
            Scaffold(
                containerColor = if (wallpaper) Color.Transparent else MaterialTheme.colorScheme.background,
                topBar = {
                    TopAppBar(
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Aura")
                                Spacer(Modifier.width(12.dp))
                                EngineStatusChip(EngineState.Ready(RuntimeInfo, null), null, onClick = {})
                            }
                        },
                    )
                },
                bottomBar = {
                    ChatInput(
                        state = rememberTextFieldState(),
                        busy = false,
                        reasoning = false,
                        onToggleReasoning = {},
                        onSend = {},
                        onStop = {},
                        onQuickAction = {},
                        compactThinking = true,
                        translucent = wallpaper,
                    )
                },
            ) { padding ->
                ChatMessageList(
                    state = ChatUiState(messages = conversation, engine = EngineState.Ready(RuntimeInfo, null), regenerableId = regenerableId),
                    shared = null,
                    listState = rememberLazyListState(),
                    padding = padding,
                    cardCallbacks = cardCallbacks,
                    onConfirm = { _, _ -> },
                    onCancel = { _, _ -> },
                    onReport = {},
                    onSharedAction = {},
                    onSharedDismiss = {},
                    onOpenModelSetup = {},
                )
            }
            }
        }
    }

    @Composable
    private fun Customize(settings: LauncherSettings) {
        AiLauncherTheme(settings) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxSize()) {
                Box(Modifier.statusBarsPadding().padding(top = 16.dp)) {
                    ChatCustomizeContent(
                        state = ChatUiState(
                            assistant = AssistantProfile("Nova", ResponseLength.SHORT, AssistantTone.FRIENDLY, "Reply in Hindi when I write in Hindi. Use metric units."),
                            background = ChatBackground.WALLPAPER,
                            backgroundDim = 0.55f,
                        ),
                        onBackground = {},
                        onPickPhoto = {},
                        onDim = {},
                        onSaveAssistant = { _, _ -> },
                        promptFor = { "" },
                    )
                }
            }
        }
    }

    @Composable
    private fun Calendars(settings: LauncherSettings) {
        AiLauncherTheme(settings) {
            CalendarsContent(
                state = CalendarsUiState(
                    canRead = true,
                    deviceCalendars = listOf(
                        DeviceCalendar(1, "Personal", "you@gmail.com", "com.google", 0xFF4285F4.toInt(), writable = true, primary = true),
                        DeviceCalendar(2, "Holidays in India", "you@gmail.com", "com.google", 0xFF0B8043.toInt(), writable = false, primary = false),
                        DeviceCalendar(3, "Calendar", "you@company.com", "com.microsoft.office.outlook.USER_ACCOUNT", 0xFF0078D4.toInt(), writable = true, primary = false),
                        DeviceCalendar(4, "My calendar", "On this phone", "LOCAL", 0xFFE67C73.toInt(), writable = true, primary = false),
                    ),
                    hiddenIds = setOf(2L),
                    reminderCalendarId = 3L,
                    feeds = listOf(
                        CalendarFeed(1, "School timetable", "https://example.com/school.ics", 0xFF009688.toInt(), System.currentTimeMillis() - 2 * 3_600_000L, null, 128),
                        CalendarFeed(2, "Cricket fixtures", null, 0xFFFF9800.toInt(), System.currentTimeMillis(), null, 24),
                    ),
                ),
                onBack = {},
                onGrant = {},
                onShown = { _, _ -> },
                onPickReminderCalendar = {},
                onAddLink = {},
                onImport = {},
                onRefresh = {},
                onRemove = {},
            )
        }
    }

    @Composable
    private fun SystemInfo(settings: LauncherSettings, firstItem: Int) {
        AiLauncherTheme(settings) {
            SystemInfoContent(
                state = SystemInfoUiState(
                    details = SystemFixture.details,
                    live = SystemFixture.live,
                    cpuHistory = SystemFixture.history,
                    ramHistory = SystemFixture.history.map { 0.55f + it * 0.15f },
                    sections = SystemInfoSections.build(SystemFixture.details, SystemFixture.live),
                ),
                onBack = {},
                onCopy = {},
                listState = rememberLazyListState(initialFirstVisibleItemIndex = firstItem),
            )
        }
    }

    /** The engine as the AI performance page sees it. */
    private data class AiView(val engine: EngineState, val inference: InferenceSnapshot) {
        val loaded: ModelRuntimeInfo? get() = (engine as? EngineState.Ready)?.info ?: (engine as? EngineState.Generating)?.info
    }

    private object AiFixture {
        private val info = ModelRuntimeInfo("Qwen3 1.7B", "", 4096, 6, "q8_0", 1_280_000_000, 1_700_000_000, "GPU · Adreno (TM) 740 · 29 layers")
        private val last = GenerationStats(StopReason.END_OF_TURN, 1_480, 1_190, 212, 1_350, 17_800)
        val measured = AiView(
            EngineState.Ready(info, null),
            InferenceSnapshot(last = last, lastDurationMillis = 19_400, lastFirstTokenMillis = 1_420, lastOutcome = "Finished", requests = 7),
        )
        val writing = AiView(
            EngineState.Generating(info),
            InferenceSnapshot(phase = InferencePhase.GENERATING, firstTokenAfterMillis = 1_310, generatedTokens = 64, tokensPerSecond = 11.6f, last = last, requests = 8),
        )
        val cold = AiView(EngineState.Unloaded, InferenceSnapshot())
    }

    private fun dashboardState(settings: LauncherSettings, live: LiveSystemStatus = SystemFixture.dashboardLive, ai: AiView? = null) = SystemInfoUiState(
        details = SystemFixture.dashboardDetails,
        live = live,
        cpuHistory = SystemFixture.history,
        ramHistory = SystemFixture.history.map { 0.55f + it * 0.15f },
        sections = SystemInfoSections.build(SystemFixture.dashboardDetails, live, dashboard = true),
        coreHistory = live.cpuCores.associate { core -> core.index to SystemFixture.history.map { (it + core.index * 0.07f) % 1f } },
        settings = settings,
        batterySamples = if (settings.batteryHistory) SystemFixture.batterySamples else emptyList(),
        modelFits = ModelAdvice.forDevice(ModelCatalog.all, live.memory.totalBytes, live.storage.first().freeBytes, ModelCatalog.DEFAULT.id),
        loadedModel = ai?.loaded,
        engine = ai?.engine ?: EngineState.Unloaded,
        inference = ai?.inference ?: InferenceSnapshot(),
    )

    @Composable
    private fun DashboardList(settings: LauncherSettings, firstItem: Int, ai: AiView? = null) {
        AiLauncherTheme(settings) {
            ScreenBackdrop {
                SystemInfoContent(
                    state = dashboardState(settings, ai = ai),
                    onBack = {},
                    onCopy = {},
                    listState = rememberLazyListState(initialFirstVisibleItemIndex = firstItem),
                    onOpen = {},
                    onReport = {},
                )
            }
        }
    }

    @Composable
    private fun Dashboard(settings: LauncherSettings, page: DashboardPage, firstItem: Int = 0, live: LiveSystemStatus = SystemFixture.dashboardLive, ai: AiView? = null) {
        AiLauncherTheme(settings) {
            DashboardPageContent(page, dashboardState(settings, live, ai), DashboardActions(), onBack = {}, listState = rememberLazyListState(initialFirstVisibleItemIndex = firstItem))
        }
    }

    @Composable
    private fun Storage(settings: LauncherSettings) {
        fun file(name: String, size: Long, path: String, added: Long = 0) =
            FileEntry("content://media/$name", name, null, size, null, added, path, isDownload = path.startsWith("Download"))
        val copies = listOf(file("VID_20260412.mp4", 812_000_000, "DCIM/Camera/", 1), file("VID_20260412(1).mp4", 812_000_000, "Download/", 2))
        AiLauncherTheme(settings) {
            Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
                StorageAnalyzerContent(
                    state = StorageAnalyzerUiState(
                        loading = false,
                        access = FileAccessLevel.ALL_FILES,
                        breakdown = StorageBreakdown(
                            listOf(
                                StorageCategoryUsage(StorageCategory.IMAGES, 21_400_000_000, 8_412),
                                StorageCategoryUsage(StorageCategory.VIDEOS, 38_900_000_000, 361),
                                StorageCategoryUsage(StorageCategory.AUDIO, 2_100_000_000, 540),
                                StorageCategoryUsage(StorageCategory.DOCUMENTS, 900_000_000, 1_204),
                                StorageCategoryUsage(StorageCategory.ARCHIVES, 3_200_000_000, 37),
                                StorageCategoryUsage(StorageCategory.APPS, 1_100_000_000, 9),
                                StorageCategoryUsage(StorageCategory.OTHER, 4_300_000_000, 2_980),
                            ),
                            downloadsBytes = 6_800_000_000,
                            downloadsFiles = 412,
                            access = FileAccessLevel.ALL_FILES,
                        ),
                        largest = listOf(copies[0], file("Goa trip.zip", 1_900_000_000, "Download/"), file("VID_20251231.mp4", 1_400_000_000, "DCIM/Camera/")),
                        duplicates = DuplicateScan.Done(listOf(DuplicateGroup(812_000_000, copies)), checked = 46, skippedLarge = 0, access = FileAccessLevel.ALL_FILES),
                    ),
                    system = dashboardState(settings),
                    padding = PaddingValues(top = 32.dp),
                    onOpen = {},
                    onDelete = {},
                    onFindDuplicates = {},
                    onStopScan = {},
                )
            }
        }
    }

    @Composable
    private fun Sensors(settings: LauncherSettings) {
        val wave = (0 until 120).map { 9.81f + 2.5f * sin(it / 7f) }
        AiLauncherTheme(settings) {
            Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
                SensorLabContent(
                    sensors = SystemFixture.dashboardDetails.sensors,
                    watch = SensorWatch(sensorId = 0, latest = SensorReading(listOf(0.42f, 3.18f, 9.27f), 3, 0L), history = wave),
                    padding = PaddingValues(top = 32.dp),
                    onWatch = {},
                    onStop = {},
                )
            }
        }
    }

    @Composable
    private fun Lab(settings: LauncherSettings, content: @Composable (PaddingValues) -> Unit) {
        AiLauncherTheme(settings) {
            Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) { content(PaddingValues(top = 32.dp)) }
        }
    }

    @Composable
    private fun SettingsSections(settings: LauncherSettings, query: String = "", section: SettingsSection? = null) {
        AiLauncherTheme(settings) { ScreenBackdrop {
            // Every setting as a plain row, and the real controls for the ones these shots show.
            val blocks = SettingBlocks()
            SettingsCatalog.entries.forEach { entry -> blocks.add(entry.id) { item { ActionSetting(entry.title, null) {} } } }
            blocks.add("system_info") { item { ActionSetting("System info", "Processor, graphics, memory, battery, temperature, storage, sensors and the AI model") {} } }
            blocks.add("dashboard_refresh") { item { ChoiceSetting("Live readings refresh every", LauncherSettings.DASHBOARD_REFRESH_CHOICES.map { it to refreshLabel(it) }, settings.dashboardRefreshMillis) {} } }
            blocks.add("battery_history") {
                item { SwitchSetting("Battery and temperature history", "Level, charging and temperature when they change, on this phone only. Kept 7 days; turning this off deletes it.", settings.batteryHistory) {} }
            }
            blocks.add("overheat_warnings") { item { OverheatSwitch(settings.overheatWarnings) {} } }
            blocks.add("looks") { looksSettings(settings, emptyList(), onUpdate = {}, onFindIconPacks = {}) }
            blocks.add("motion") { motionSettings(settings) {} }
            blocks.add("widgets_help") { item { WidgetsHelp() } }
            val field = rememberTextFieldState(query)
            Scaffold(topBar = { TopAppBar(title = { Text(section?.title ?: "Settings") }) }) { padding ->
                LazyColumn(Modifier.padding(padding)) {
                    when {
                        section != null -> sectionSettings(section, blocks)
                        query.isNotBlank() -> {
                            item { SettingsSearchField(field) }
                            searchResults(query, blocks)
                        }
                        else -> {
                            item { SettingsSearchField(field) }
                            sectionList(SettingsCatalog.sections(blocks.ids), summary = { sectionSummary(it, settings, "Qwen3 1.7B") }, onOpen = {})
                        }
                    }
                }
            }
        } }
    }

    @Composable
    private fun NotificationControls(settings: LauncherSettings) {
        val digestOn = settings.copy(notificationDigestEnabled = true)
        AiLauncherTheme(digestOn) {
            Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
                LazyColumn(Modifier.statusBarsPadding()) {
                    item { SectionTitle("Notifications") }
                    item { SwitchSetting("Notification digest", digestOnSubtitle(digestOn), checked = true) {} }
                    item { SwitchSetting("Unread badges", "Counts on app icons", checked = true) {} }
                    notificationControlSettings(digestOn, onRetention = {}, onPause = {}, onPickApps = {})
                    item { ActionSetting("Clear digest now", null) {} }
                }
            }
        }
    }

    /** The import check as its dialog shows it (a dialog is a window of its own, which a capture of the screen leaves out). */
    @Composable
    private fun ImportCheckScene(settings: LauncherSettings, check: ModelImportCheck) {
        AiLauncherTheme(settings) {
            Surface(color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f), modifier = Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                        Column(Modifier.padding(24.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            Text(check.title, style = MaterialTheme.typography.headlineSmall)
                            ModelImportCheckContent(check)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = {}) { Text(if (check.canImport) "Cancel" else "Close") }
                                if (check.canImport) TextButton(onClick = {}) { Text("Import anyway") }
                            }
                        }
                    }
                }
            }
        }
    }

    private object ImportFixture {
        private const val GIB = 1024L * 1024 * 1024
        val llama = ModelImports.check(
            details = GgufDetails(
                architecture = "llama",
                name = "Llama 3.2 1B Instruct",
                type = "model",
                parameters = 1_235_814_432,
                fileType = 15,
                contextLength = 131072,
                chatTemplate = "<|start_header_id|>{{ role }}<|end_header_id|>",
            ),
            format = ChatFormat.LLAMA3,
            fileName = "Llama-3.2-1B-Instruct-Q4_K_M.gguf",
            fileBytes = 807_694_464,
            totalRamBytes = 8 * GIB,
            freeStorageBytes = 40 * GIB,
        )
        val projector = ModelImports.check(
            details = GgufDetails(architecture = "clip", name = "Gemma 3 4B mmproj", type = "mmproj", parameters = 419_000_000, fileType = 1),
            format = ChatFormat.UNKNOWN,
            fileName = "mmproj-gemma-3-4b-f16.gguf",
            fileBytes = 851_000_000,
            totalRamBytes = 4 * GIB,
            freeStorageBytes = 40 * GIB,
        )
    }

    /** Android's largest text size (200%), the way a phone set to it lays the screen out. */
    @Composable
    private fun LargeText(content: @Composable () -> Unit) {
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 2f)) { content() }
    }

    /** A wallpaper behind a screen, so Liquid Glass has something to show through. */
    @Composable
    private fun OnWallpaper(wallpaper: Brush, content: @Composable () -> Unit) {
        Box(Modifier.fillMaxSize().background(wallpaper)) { content() }
    }

    @Composable
    private fun Routine(settings: LauncherSettings) {
        Lab(settings) { DayRoutineContent(DayRoutineFixture.ui, DayRoutineTab.HISTORY, it, DayRoutineActions()) }
    }

    /** The theme editor with [draftPreset] tried on top of [settings] (null: nothing changed yet). */
    @Composable
    private fun Editor(settings: LauncherSettings, draftPreset: ThemePreset?, firstControl: Int = 0) {
        val draft = ThemeDraft.from(settings).let { if (draftPreset != null) it.with(draftPreset) else it }
        AiLauncherTheme(settings) {
            ThemeStudioContent(ThemeStudioUiState(settings, draft), ThemeStudioActions(), firstControl)
        }
    }

    /** The launcher with the preset [id] applied, as Settings ▸ Theme applies it. */
    private fun preset(id: String): LauncherSettings {
        val base = LauncherSettings(onboardingCompleted = true)
        return ThemeDraft.from(base).with(checkNotNull(ThemePreset.byId(id))).applyTo(base)
    }

    /** Every texture at its strongest, over a dark and a light background, in neutral and accent colours. */
    @Composable
    private fun TextureGallery() {
        val rows = listOf(
            Triple(Color(0xFF15131C), Color.White, Color.White),
            Triple(Color(0xFFF6F2EA), Color.Black, Color(0xFF1F1B16)),
            Triple(Color(0xFF100C1F), Color(0xFF7C4DFF), Color.White),
        )
        AiLauncherTheme(settings(AppTheme.CLASSIC, ThemeMode.DARK)) {
            Column(Modifier.fillMaxSize().background(Color(0xFF2A2833)).statusBarsPadding().padding(8.dp)) {
                Texture.entries.drop(1).forEach { texture ->
                    Row(Modifier.weight(1f).padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        rows.forEach { (background, ink, label) ->
                            Box(Modifier.weight(1f).fillMaxSize().background(background)) {
                                val layer = TextureLayer(texture, ink, TextureSettings.MAX_OPACITY / 100f, 1f, if (texture == Texture.FROSTED) 1 else 0)
                                ThemeBackdrop(BackdropPlan(texture = layer), Modifier.fillMaxSize())
                                Text(texture.label, color = label, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(4.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun Picker(settings: LauncherSettings) {
        AiLauncherTheme(settings) {
            Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
                Box(Modifier.statusBarsPadding()) {
                    ThemePicker(selected = settings.appTheme, mode = settings.themeMode, onSelect = {})
                }
            }
        }
    }

    // -------------------------------------------------------------------------------- fixtures

    private val AppTheme.slug get() = name.lowercase().replace('_', '-')

    private fun settings(theme: AppTheme, mode: ThemeMode = ThemeMode.SYSTEM) =
        LauncherSettings(onboardingCompleted = true, appTheme = theme, themeMode = mode)

    private fun distinctColours(bitmap: Bitmap): Int {
        val colours = HashSet<Int>()
        for (y in 0 until bitmap.height step 4) for (x in 0 until bitmap.width step 4) colours += bitmap.getPixel(x, y)
        return colours.size
    }

    private companion object {
        val Now: ZonedDateTime = ZonedDateTime.of(2026, 11, 24, 9, 41, 0, 0, ZoneId.of("UTC"))

        val Battery = BatteryGlance(82, charging = true)

        /** WALLPAPER_STUDIO: a sample 3:4 "photo" (a sunset over hills and a lake) for the studio scenes. */
        val SamplePhoto: Bitmap by lazy {
            val w = 1200
            val h = 1600
            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.shader = LinearGradient(0f, 0f, 0f, h * 0.62f, intArrayOf(0xFF1E3A8A.toInt(), 0xFF9D4EDD.toInt(), 0xFFF97316.toInt(), 0xFFFDBA74.toInt()), floatArrayOf(0f, 0.45f, 0.8f, 1f), Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, w.toFloat(), h * 0.62f, paint)
            paint.shader = null
            paint.color = 0xFFFDE68A.toInt()
            canvas.drawCircle(w * 0.68f, h * 0.53f, w * 0.12f, paint)
            fun ridge(color: Int, base: Float, vararg peaks: Pair<Float, Float>) {
                val path = Path().apply {
                    moveTo(0f, h * base)
                    peaks.forEach { (x, y) -> lineTo(w * x, h * y) }
                    lineTo(w.toFloat(), h * base)
                    lineTo(w.toFloat(), h * 0.62f)
                    lineTo(0f, h * 0.62f)
                    close()
                }
                paint.color = color
                canvas.drawPath(path, paint)
            }
            ridge(0xFF6D28D9.toInt(), 0.5f, 0.18f to 0.41f, 0.36f to 0.49f, 0.55f to 0.38f, 0.8f to 0.5f, 0.92f to 0.44f)
            ridge(0xFF312E81.toInt(), 0.57f, 0.12f to 0.5f, 0.3f to 0.56f, 0.5f to 0.52f, 0.72f to 0.58f, 0.88f to 0.53f)
            paint.shader = LinearGradient(0f, h * 0.62f, 0f, h.toFloat(), intArrayOf(0xFFF59E0B.toInt(), 0xFF7C3AED.toInt(), 0xFF0F172A.toInt()), floatArrayOf(0f, 0.35f, 1f), Shader.TileMode.CLAMP)
            canvas.drawRect(0f, h * 0.62f, w.toFloat(), h.toFloat(), paint)
            paint.shader = null
            paint.color = 0x66FDE68A
            for (i in 0 until 9) canvas.drawRect(w * (0.6f - i * 0.004f), h * (0.64f + i * 0.03f), w * (0.76f + i * 0.004f), h * (0.645f + i * 0.03f), paint)
            paint.color = 0xFF0B1020.toInt()
            canvas.drawRect(0f, h * 0.88f, w.toFloat(), h.toFloat(), paint)
            bitmap
        }
        val Playing = NowPlaying(
            packageName = "com.example.music",
            appLabel = "Music",
            title = "Midnight City",
            artist = "M83",
            art = null,
            isPlaying = true,
            canSkipNext = true,
            canSkipPrevious = true,
            sessionToken = "session",
        )

        val DarkWallpaper = Brush.linearGradient(
            listOf(Color(0xFF0F2027), Color(0xFF203A43), Color(0xFF3A2C5A)),
            start = Offset.Zero,
            end = Offset(800f, 1700f),
        )
        val LightWallpaper = Brush.linearGradient(
            listOf(Color(0xFFFDFBF7), Color(0xFFF1E4D8), Color(0xFFDCE6F2)),
            start = Offset.Zero,
            end = Offset(800f, 1700f),
        )
        /** 1.23: mostly dark, with big light strokes across it (like large letters on a poster). */
        val LetteredWallpaper = Brush.horizontalGradient(
            0f to Color(0xFF101113),
            0.30f to Color(0xFF16171A),
            0.30f to Color(0xFFC9C9C9),
            0.42f to Color(0xFFB5B5B5),
            0.42f to Color(0xFF121315),
            0.58f to Color(0xFF121315),
            0.58f to Color(0xFFD0D0D0),
            0.68f to Color(0xFFBEBEBE),
            0.68f to Color(0xFF0E0F11),
            1f to Color(0xFF1A1B1E),
        )

        /** Bright overall (the system hint says "dark text"), but dark where the clock sits. */
        val BandedWallpaper = Brush.verticalGradient(
            0f to Color(0xFF1C1F26),
            0.30f to Color(0xFF2B303A),
            0.40f to Color(0xFFE9E6E1),
            1f to Color(0xFFF7F5F1),
        )

        fun app(label: String, category: AppCategory?, dock: Int? = null) = AppInfo(
            componentKey = "com.example.${label.lowercase()}/.Main",
            packageName = "com.example.${label.lowercase().filter { it.isLetter() }}",
            activityName = ".Main",
            systemLabel = label,
            customLabel = null,
            category = category,
            categorySource = CategorySource.AI,
            isHidden = false,
            dockPosition = dock,
            launchCount = 0,
            lastLaunchedAt = 0,
            isSystemApp = false,
            installedAt = 0,
            updatedAt = 0,
        )

        val WorkFolder = CustomFolder(
            id = 1,
            name = "Work",
            description = "Apps for my job",
            accent = FolderAccent.TEAL,
            sortOrder = 0,
            packageNames = listOf("com.example.calendar", "com.example.gmail", "com.example.keepnotes", "com.example.notion"),
            dockPosition = null,
        )
        val TravelFolder = CustomFolder(
            id = 2,
            name = "Travel",
            description = null,
            accent = FolderAccent.AMBER,
            sortOrder = 1,
            packageNames = listOf("com.example.maps", "com.example.chrome"),
            dockPosition = null,
        )

        val NewAppsFolder = CustomFolder(
            id = 3,
            name = "New apps",
            description = null,
            accent = FolderAccent.SKY,
            sortOrder = 2,
            packageNames = listOf("com.example.duolingo", "com.example.notion", "com.example.chess"),
            dockPosition = null,
            rule = FolderRule.RecentlyInstalled(14),
        )
        val ToolsFolder = CustomFolder(
            id = 4,
            name = "AI Launcher",
            description = null,
            accent = FolderAccent.VIOLET,
            sortOrder = 3,
            packageNames = emptyList(),
            dockPosition = null,
            rule = FolderRule.LauncherTools,
        )
        val UnusedFolder = CustomFolder(
            id = 5,
            name = "Not used lately",
            description = "Clean these up",
            accent = FolderAccent.ROSE,
            sortOrder = 4,
            packageNames = listOf("com.example.reddit", "com.example.amazon", "com.example.news", "com.example.fit"),
            dockPosition = null,
            rule = FolderRule.NotUsedFor(30),
        )
        val AllFolders = listOf(WorkFolder, TravelFolder, NewAppsFolder, ToolsFolder, UnusedFolder)

        private fun todo(id: Long, title: String, list: String = TodoItem.DEFAULT_LIST, priority: TodoPriority = TodoPriority.MEDIUM, dueHour: Int? = null, dueDays: Long = 0, done: Boolean = false) =
            TodoItem(
                id = id,
                title = title,
                notes = null,
                listName = list,
                priority = priority,
                dueAtMillis = dueHour?.let { Now.toLocalDate().plusDays(dueDays).atTime(it, 0).atZone(Now.zone).toInstant().toEpochMilli() },
                completed = done,
                createdAt = id,
                completedAt = if (done) Now.minusMinutes(2).toInstant().toEpochMilli() else null,
            )

        /** WIDGET_KIT (1.20): a launcher widget of [kind] at [x], [y] on [page]. */
        fun kitWidget(id: Long, kind: LauncherWidgetKind, page: Int, x: Int, y: Int, w: Int, h: Int, style: WidgetStyle = WidgetStyle()) =
            HomeItem(id, GridPosition(page, x, y, w, h), HomeItemContent.LauncherWidget(LauncherWidgetConfig(kind, style = style)))

        /** Ask AI and Up next under the clock. */
        val KitPageOne by lazy {
            listOf(
                kitWidget(1, LauncherWidgetKind.ASK_AI, 0, 0, 2, 4, 1),
                kitWidget(2, LauncherWidgetKind.UP_NEXT, 0, 0, 3, 4, 2),
            )
        }

        /** A full page: Clock, Battery beside Today, System status with an accent, device health. */
        val KitPageTwo by lazy {
            listOf(
                kitWidget(1, LauncherWidgetKind.CLOCK, 1, 0, 0, 4, 1),
                kitWidget(2, LauncherWidgetKind.BATTERY, 1, 0, 1, 2, 1),
                kitWidget(3, LauncherWidgetKind.TODAY, 1, 2, 1, 2, 1),
                kitWidget(4, LauncherWidgetKind.SYSTEM_STATUS, 1, 0, 2, 4, 2, WidgetStyle(border = WidgetBorder.HAIRLINE, accent = 0x14B8A6)),
                kitWidget(5, LauncherWidgetKind.DEVICE_HEALTH, 1, 0, 4, 4, 1),
            )
        }

        /** Ask AI and Up next in glass, with an accent border, large text and roomy padding. */
        val KitStyled by lazy {
            val glass = WidgetStyle(WidgetShape.SOFT, WidgetBackground.GLASS, border = WidgetBorder.ACCENT, accent = 0xA855F7)
            listOf(
                kitWidget(1, LauncherWidgetKind.ASK_AI, 0, 0, 2, 4, 1, glass.copy(textSize = WidgetTextSize.LARGE)),
                kitWidget(2, LauncherWidgetKind.UP_NEXT, 0, 0, 3, 4, 2, glass.copy(padding = WidgetPadding.ROOMY, showIcons = false)),
            )
        }

        /** WIDGET_LIBRARY (1.27): Search, Date and Quick actions side by side, favourite apps. */
        val LibraryPageOne by lazy {
            listOf(
                kitWidget(1, LauncherWidgetKind.SEARCH, 1, 0, 0, 4, 1),
                kitWidget(2, LauncherWidgetKind.DATE, 1, 0, 1, 2, 2),
                kitWidget(3, LauncherWidgetKind.QUICK_ACTIONS, 1, 2, 1, 2, 2),
                kitWidget(4, LauncherWidgetKind.APPS, 1, 0, 3, 4, 1),
            )
        }

        /** The month, the most used apps with names, and Quick actions in one row. */
        val LibraryPageTwo by lazy {
            listOf(
                kitWidget(1, LauncherWidgetKind.DATE, 1, 0, 0, 4, 2),
                HomeItem(2, GridPosition(1, 0, 2, 4, 2), HomeItemContent.LauncherWidget(LauncherWidgetConfig(LauncherWidgetKind.APPS, listName = AppsSource.FREQUENT.key))),
                kitWidget(3, LauncherWidgetKind.QUICK_ACTIONS, 1, 0, 4, 4, 1),
            )
        }

        val LibraryData by lazy {
            KitData.copy(apps = Apps.mapIndexed { index, app -> app.copy(launchCount = 60 - index * 2, lastLaunchedAt = Now.toInstant().toEpochMilli() - index * 60_000L) })
        }

        /** [kind] as Minimal and Compact in one row each, and Expanded in three rows. */
        fun densities(kind: LauncherWidgetKind) = listOf(
            kitWidget(1, kind, 1, 0, 0, 4, 1, WidgetStyle(density = WidgetDensity.MINIMAL)),
            kitWidget(2, kind, 1, 0, 1, 4, 1, WidgetStyle(density = WidgetDensity.COMPACT)),
            kitWidget(3, kind, 1, 0, 2, 4, 3, WidgetStyle(density = WidgetDensity.EXPANDED)),
        )

        val KitData by lazy {
            WidgetData.copy(
                system = TechFixture.glance,
                ai = TechFixture.ai,
                routine = DayRoutineFixture.todayView,
                upcoming = UpcomingEvent(UpcomingEvent.Kind.ALARM, "Gym", Now.plusHours(21).toInstant().toEpochMilli()),
                glance = Glance(openTodos = 3, urgentTodos = 1, nextBlock = PlannerBlock(1, Now.toLocalDate(), 10 * 60, 90, "Deep work", null, false)),
                assistantName = "Aura",
            )
        }

        val WidgetData = LauncherWidgetData(
            todos = listOf(
                todo(1, "Send the Q4 report", list = "Work", priority = TodoPriority.HIGH, dueHour = 8),
                todo(2, "Call the electrician", dueHour = 18),
                todo(3, "Book flight to Pune", priority = TodoPriority.HIGH),
                todo(4, "Renew car insurance", dueHour = 10, dueDays = 1),
                todo(5, "Milk and eggs", list = "Shopping"),
                todo(6, "Rice, 5 kg", list = "Shopping"),
                todo(7, "Water the plants", done = true),
                todo(8, "Plan the weekend", priority = TodoPriority.LOW, dueHour = 12, dueDays = 4),
            ),
            todayBlocks = listOf(
                PlannerBlock(1, Now.toLocalDate(), 9 * 60, 90, "Deep work", null, false),
                PlannerBlock(2, Now.toLocalDate(), 13 * 60, 60, "Gym", null, false),
            ),
        )

        val Apps = listOf(
            app("Phone", AppCategory.COMMUNICATION, dock = 0),
            app("Messages", AppCategory.COMMUNICATION, dock = 1),
            app("Chrome", AppCategory.UTILITIES, dock = 2),
            app("Camera", AppCategory.PHOTOGRAPHY, dock = 3),
            app("Spotify", AppCategory.MEDIA, dock = 4),
            app("Calendar", AppCategory.PRODUCTIVITY),
            app("Gmail", AppCategory.PRODUCTIVITY),
            app("Keep Notes", AppCategory.PRODUCTIVITY),
            app("WhatsApp", AppCategory.COMMUNICATION),
            app("Instagram", AppCategory.SOCIAL),
            app("Reddit", AppCategory.SOCIAL),
            app("GPay", AppCategory.FINANCE),
            app("Amazon", AppCategory.SHOPPING),
            app("YouTube", AppCategory.MEDIA),
            app("Photos", AppCategory.PHOTOGRAPHY),
            app("Chess", AppCategory.GAMES),
            app("Maps", AppCategory.TRAVEL),
            app("Fit", AppCategory.HEALTH),
            app("Duolingo", AppCategory.EDUCATION),
            app("News", AppCategory.NEWS),
            app("Clock", AppCategory.UTILITIES),
            app("Files", AppCategory.UTILITIES),
            app("Settings", AppCategory.UTILITIES),
            app("Notion", null),
        )

        /** Page 1: smart folders, a to-do list and the quick-add bar; page 2: Today and a Shopping list. */
        val WidgetHomeItems = listOf(
            HomeItem(1, GridPosition(page = 0, x = 0, y = 2), HomeItemContent.Folder(NewAppsFolder.id)),
            HomeItem(2, GridPosition(page = 0, x = 1, y = 2), HomeItemContent.Folder(ToolsFolder.id)),
            HomeItem(3, GridPosition(page = 0, x = 2, y = 2), HomeItemContent.Folder(WorkFolder.id)),
            HomeItem(4, GridPosition(page = 0, x = 3, y = 2), HomeItemContent.App(Apps[8].componentKey)),
            HomeItem(5, GridPosition(page = 0, x = 0, y = 3, spanX = 4, spanY = 2), HomeItemContent.LauncherWidget(LauncherWidgetConfig(LauncherWidgetKind.TODO_LIST))),
            HomeItem(6, GridPosition(page = 1, x = 0, y = 0, spanX = 4, spanY = 2), HomeItemContent.LauncherWidget(LauncherWidgetConfig(LauncherWidgetKind.TODAY))),
            HomeItem(7, GridPosition(page = 1, x = 0, y = 2, spanX = 2, spanY = 2), HomeItemContent.LauncherWidget(LauncherWidgetConfig(LauncherWidgetKind.TODO_LIST, "Shopping"))),
            HomeItem(8, GridPosition(page = 1, x = 2, y = 2), HomeItemContent.Folder(UnusedFolder.id)),
            HomeItem(9, GridPosition(page = 1, x = 3, y = 2), HomeItemContent.App(Apps[16].componentKey)),
            HomeItem(10, GridPosition(page = 1, x = 0, y = 4, spanX = 4, spanY = 1), HomeItemContent.LauncherWidget(LauncherWidgetConfig(LauncherWidgetKind.QUICK_ADD))),
        )

        val StoreHomeItems = buildList {
            add(HomeItem(1, GridPosition(page = 0, x = 0, y = 2), HomeItemContent.Folder(WorkFolder.id)))
            add(HomeItem(2, GridPosition(page = 0, x = 1, y = 2), HomeItemContent.Folder(TravelFolder.id)))
            // Calendar, WhatsApp, Instagram, YouTube, Photos, Maps, Fit, Duolingo, News, Files.
            listOf(5, 8, 9, 13, 14, 16, 17, 18, 19, 21).forEachIndexed { index, app ->
                val cell = index + 2
                add(HomeItem(10L + index, GridPosition(page = 0, x = cell % 4, y = 2 + cell / 4), HomeItemContent.App(Apps[app].componentKey)))
            }
        }

        /** Page 1: a folder, apps and a 4×2 widget under the clock; page 2: a folder, an app and a widget. */
        val HomeItems = listOf(
            HomeItem(1, GridPosition(page = 0, x = 0, y = 2), HomeItemContent.Folder(WorkFolder.id)),
            HomeItem(2, GridPosition(page = 0, x = 1, y = 2), HomeItemContent.App(Apps[5].componentKey)),
            HomeItem(3, GridPosition(page = 0, x = 2, y = 2), HomeItemContent.App(Apps[8].componentKey)),
            HomeItem(4, GridPosition(page = 0, x = 3, y = 2), HomeItemContent.App(Apps[13].componentKey)),
            HomeItem(5, GridPosition(page = 0, x = 0, y = 3, spanX = 4, spanY = 2), HomeItemContent.Widget(7, "com.example.clock/.Widget")),
            HomeItem(6, GridPosition(page = 1, x = 0, y = 0), HomeItemContent.Folder(TravelFolder.id)),
            HomeItem(7, GridPosition(page = 1, x = 1, y = 0), HomeItemContent.App(Apps[16].componentKey)),
            HomeItem(8, GridPosition(page = 1, x = 0, y = 1, spanX = 2, spanY = 2), HomeItemContent.Widget(8, "com.example.notes/.Widget")),
        )

        val RuntimeInfo = ModelRuntimeInfo(
            name = "Qwen3-1.7B",
            description = "qwen3 1.7B Q4_K - Medium",
            contextSize = 4096,
            threads = 4,
            kvCacheType = "q8_0",
            sizeBytes = 1_101_457_408,
            parameterCount = 1_720_574_976,
        )

        private fun message(id: Long, role: ChatRole, content: String, tools: List<ToolInvocation> = emptyList(), tps: Float? = null) =
            ChatMessageUi(
                ChatMessage(
                    id = id,
                    conversationId = "default",
                    role = role,
                    content = content,
                    thinking = null,
                    toolCalls = tools,
                    status = MessageStatus.COMPLETE,
                    mode = if (role == ChatRole.ASSISTANT) InferenceMode.FAST_ACTION else null,
                    tokensPerSecond = tps,
                    createdAt = 0,
                ),
            )

        private fun unusedApp(label: String, daysAgo: Long, mb: Long) = buildJsonObject {
            val pkg = "com.example.${label.lowercase().filter { it.isLetter() }}"
            put("componentKey", "$pkg/.Main")
            put("packageName", pkg)
            put("label", label)
            put("lastUsedAt", Now.minusDays(daysAgo).toInstant().toEpochMilli())
            put("sizeBytes", mb * 1_000_000)
        }

        val UnusedAppsConversation = listOf(
            message(1, ChatRole.USER, "Which apps haven't I used in a month?"),
            message(
                2,
                ChatRole.ASSISTANT,
                "You haven't opened these 4 apps in over 30 days. Together they take about 1.2 GB.",
                listOf(
                    ToolInvocation(
                        id = "t1",
                        name = ToolNames.LIST_UNUSED_APPS,
                        arguments = buildJsonObject { put("inactiveDays", 30) },
                        status = ToolStatus.SUCCEEDED,
                        summary = "Not opened for 30+ days",
                        resultMessage = "4 apps unused for 30+ days",
                        displayData = buildJsonObject {
                            put("kind", "unused_apps")
                            put("inactive_days", 30)
                            putJsonArray("apps") {
                                add(unusedApp("Duolingo", 64, 312))
                                add(unusedApp("Reddit", 47, 401))
                                add(unusedApp("Chess", 39, 96))
                                add(unusedApp("Amazon", 33, 388))
                            }
                        },
                    ),
                ),
                tps = 11.4f,
            ),
        )

        private fun step(id: String, name: String, summary: String, result: String, display: JsonObject? = null) = ToolInvocation(
            id = id,
            name = name,
            arguments = buildJsonObject { },
            status = ToolStatus.SUCCEEDED,
            summary = summary,
            resultMessage = result,
            displayData = display,
        )

        private fun undo(request: String) = buildJsonObject {
            put("kind", "undo")
            put("undo", request)
        }

        /** AI_ACTIONS (1.24): two requests of several steps, answered on the phone. */
        val ActionPlanConversation = listOf(
            message(1, ChatRole.USER, "Find Spotify, add it to favorites, and put it in my Music folder"),
            message(
                2,
                ChatRole.ASSISTANT,
                "Done: all 3 steps.",
                listOf(
                    step(
                        "p1", ToolNames.FIND_APP, "Find Spotify", "Best match: Spotify, and 1 more",
                        buildJsonObject {
                            put("kind", "app_matches")
                            putJsonArray("apps") {
                                add(buildJsonObject { put("componentKey", "com.spotify.music/.Main"); put("packageName", "com.spotify.music"); put("label", "Spotify"); put("reasons", "exact name · opened 42 times · used today") })
                                add(buildJsonObject { put("componentKey", "com.spotify.lite/.Main"); put("packageName", "com.spotify.lite"); put("label", "Spotify Lite"); put("reasons", "name starts with it") })
                            }
                        },
                    ),
                    step("p2", ToolNames.PIN_APP, "Add Spotify to favourites", "Added Spotify to your favourites (the dock).", undo("remove Spotify from favourites")),
                    step("p3", ToolNames.ADD_APP_TO_FOLDER, "Put Spotify in the Music folder", "Made a Music folder with Spotify in it. It's in the drawer's Folders tab."),
                ),
            ),
            message(3, ChatRole.USER, "Change accent color to blue and switch drawer to 2 columns"),
            message(
                4,
                ChatRole.ASSISTANT,
                "Done: both steps.",
                listOf(
                    step("p4", ToolNames.CHANGE_LOOK, "Accent colour: Electric Blue", "The accent colour is now Electric Blue.", undo("reset the accent colour")),
                    step("p5", ToolNames.CHANGE_LOOK, "App drawer: 2 columns", "The app drawer now has 2 columns.", undo("set the drawer to 4 columns")),
                ),
            ),
        )

        private fun block(id: String, title: String, time: String, message: String) = ToolInvocation(
            id = id,
            name = ToolNames.MANAGE_PLANNER,
            arguments = buildJsonObject { put("action", "schedule_block"); put("title", title) },
            status = ToolStatus.SUCCEEDED,
            summary = "$title · $time",
            resultMessage = message,
            displayData = buildJsonObject { put("kind", "planner"); put("date", "2026-11-24") },
        )

        val DayPlanConversation = listOf(
            message(1, ChatRole.USER, "Summarize my day"),
            message(
                2,
                ChatRole.ASSISTANT,
                "You have a team stand-up at 9:30, a dentist reminder at 4:00 PM and 2 urgent to-dos: **send the invoice** and **book train tickets**. You're free 11:00 to 1:00.",
                tps = 10.8f,
            ),
            message(3, ChatRole.USER, "Block 2 to 4 for the slides and the gym at 6"),
            message(
                4,
                ChatRole.ASSISTANT,
                "Done. Slides from 2:00 to 4:00 PM and the gym from 6:00 to 7:00 PM.",
                listOf(
                    block("p1", "Slides", "2:00 PM – 4:00 PM", "Planned “Slides” today 14:00-16:00"),
                    block("p2", "Gym", "6:00 PM – 7:00 PM", "Planned “Gym” today 18:00-19:00"),
                ),
                tps = 10.2f,
            ),
        )

        /** Stand-in launcher icons (no PackageManager in tests), honouring the icon style. */
        val FakeIcons = AsyncImagePreviewHandler { request ->
            val data = request.data as? AppIconData ?: return@AsyncImagePreviewHandler createBitmap(1, 1).asImage()
            val size = 144
            val bitmap = createBitmap(size, size)
            val canvas = Canvas(bitmap)
            val hue = ((data.packageName.hashCode() and 0x7fffffff) % 360).toFloat()
            val (background, foreground) = when (data.style) {
                IconStyle.ORIGINAL -> android.graphics.Color.HSVToColor(floatArrayOf(hue, 0.6f, 0.85f)) to android.graphics.Color.WHITE
                IconStyle.GRAYSCALE -> android.graphics.Color.HSVToColor(floatArrayOf(0f, 0f, 0.55f + (hue % 30) / 100f)) to android.graphics.Color.WHITE
                IconStyle.THEMED -> data.themedBackground to data.themedForeground
            }
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = background }
            canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)
            paint.color = foreground
            paint.textSize = 66f
            paint.textAlign = Paint.Align.CENTER
            paint.typeface = Typeface.DEFAULT_BOLD
            val letter = data.packageName.substringAfterLast('.').first().uppercase()
            canvas.drawText(letter, size / 2f, size / 2f + 24f, paint)
            bitmap.asImage()
        }
    }
}
