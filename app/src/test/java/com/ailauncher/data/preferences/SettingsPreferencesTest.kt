package com.ailauncher.data.preferences

import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.preferencesOf
import com.ailauncher.domain.model.AppTheme
import com.ailauncher.domain.model.AssistantProfile
import com.ailauncher.domain.model.AssistantTone
import com.ailauncher.domain.model.BackgroundStyle
import com.ailauncher.domain.model.BatteryDesign
import com.ailauncher.domain.model.BatteryStyle
import com.ailauncher.domain.model.BatteryThickness
import com.ailauncher.domain.model.CardStyle
import com.ailauncher.domain.model.ChatBackground
import com.ailauncher.domain.model.ClockAlignment
import com.ailauncher.domain.model.ClockDesign
import com.ailauncher.domain.model.ClockFace
import com.ailauncher.domain.model.ClockFont
import com.ailauncher.domain.model.ClockPlate
import com.ailauncher.domain.model.ClockWeight
import com.ailauncher.domain.model.ContrastLevel
import com.ailauncher.domain.model.CornerStyle
import com.ailauncher.domain.model.Density
import com.ailauncher.domain.model.DockStyle
import com.ailauncher.domain.model.DrawerLabelWeight
import com.ailauncher.domain.model.DrawerLayout
import com.ailauncher.domain.model.DrawerLook
import com.ailauncher.domain.model.DrawerOpening
import com.ailauncher.domain.model.DrawerSort
import com.ailauncher.domain.model.DrawerStyle
import com.ailauncher.domain.model.GestureAction
import com.ailauncher.domain.model.HomeLayout
import com.ailauncher.domain.model.HomePart
import com.ailauncher.domain.model.HomeTextColor
import com.ailauncher.domain.model.IconShape
import com.ailauncher.domain.model.IconStyle
import com.ailauncher.domain.model.LabelSize
import com.ailauncher.domain.model.LaunchStyle
import com.ailauncher.domain.model.LauncherSettings
import com.ailauncher.domain.model.MotionLevel
import com.ailauncher.domain.model.MotionSettings
import com.ailauncher.domain.model.MotionSpeed
import com.ailauncher.domain.model.ResponseLength
import com.ailauncher.domain.model.SpokenReplies
import com.ailauncher.domain.model.Texture
import com.ailauncher.domain.model.TextureSettings
import com.ailauncher.domain.model.TextureTint
import com.ailauncher.domain.model.ThemeMode
import com.ailauncher.domain.model.ThemeStudio
import com.ailauncher.domain.model.TypeStyle
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SettingsPreferencesTest {

    @Test
    fun emptyStoreGivesDefaults() {
        assertThat(emptyPreferences().toLauncherSettings()).isEqualTo(LauncherSettings())
    }

    @Test
    fun roundTripsTheLooksOf17() {
        val settings = LauncherSettings(
            iconPackPackage = "com.example.pack",
            iconShape = IconShape.TEARDROP,
            iconSizePercent = 110,
            showHomeLabels = false,
            clockFace = ClockFace.ANALOG,
            clockFont = ClockFont.SERIF,
            clockShowsBattery = false,
            blurEffects = false,
            wallpaperParallax = false,
            mediaControls = false,
            instantSearch = false,
        )
        val prefs = mutablePreferencesOf().apply { writeLauncherSettings(settings) }
        assertThat(prefs.toLauncherSettings()).isEqualTo(settings)
    }

    @Test
    fun roundTripsTheEmptyPageTipOf123() {
        assertThat(LauncherSettings().emptyPageTip).isTrue()
        val hidden = LauncherSettings(emptyPageTip = false)
        val prefs = mutablePreferencesOf().apply { writeLauncherSettings(hidden) }
        assertThat(prefs.toLauncherSettings()).isEqualTo(hidden)
        prefs.apply { writeLauncherSettings(hidden.copy(emptyPageTip = true)) }
        assertThat(prefs.toLauncherSettings().emptyPageTip).isTrue()
    }

    @Test
    fun roundTripsTheAssistantAndGestureSettingsOf18() {
        val settings = LauncherSettings(
            assistantMemory = false,
            spokenReplies = SpokenReplies.ALWAYS,
            swipeDownAction = GestureAction.SEARCH,
            doubleTapAction = GestureAction.OPEN_APP,
            doubleTapApp = "com.spotify.music/.MainActivity",
            twoFingerSwipeAction = GestureAction.FLASHLIGHT,
            dockStyle = DockStyle.GLASS,
            commandBarInDock = true,
            homeRows = 6,
            labelSize = LabelSize.LARGE,
            labelFont = ClockFont.MONO,
        )
        val prefs = mutablePreferencesOf().apply { writeLauncherSettings(settings) }
        assertThat(prefs.toLauncherSettings()).isEqualTo(settings)
        // Choosing again clears what is no longer set.
        prefs.writeLauncherSettings(settings.copy(swipeDownAction = null, doubleTapAction = GestureAction.LOCK, doubleTapApp = null))
        val read = prefs.toLauncherSettings()
        assertThat(read.swipeDownAction).isNull()
        assertThat(read.doubleTapApp).isNull()
        // A row count outside the choices reads as automatic.
        prefs.writeLauncherSettings(settings.copy(homeRows = 12))
        assertThat(prefs.toLauncherSettings().homeRows).isEqualTo(LauncherSettings.AUTO_ROWS)
    }

    @Test
    fun roundTripsTheThemeStudioOf118() {
        val studio = ThemeStudio(
            accent = 0x1E88E5,
            secondaryAccent = 0x84CC16,
            background = BackgroundStyle.DEEP,
            surfaceOpacity = 72,
            cards = CardStyle.GLASS,
            corners = CornerStyle.SHARP,
            type = TypeStyle.EDITORIAL,
            motion = MotionLevel.MINIMAL,
            density = Density.SPACIOUS,
        )
        val settings = LauncherSettings(appTheme = AppTheme.LIQUID_GLASS, studio = studio)
        val prefs = mutablePreferencesOf().apply { writeLauncherSettings(settings) }
        assertThat(prefs.toLauncherSettings()).isEqualTo(settings)
        // Back to the theme's own: the key goes away.
        prefs.writeLauncherSettings(settings.copy(studio = ThemeStudio()))
        assertThat(prefs.asMap().keys.map { it.name }).doesNotContain("theme_studio")
        assertThat(prefs.toLauncherSettings().studio).isEqualTo(ThemeStudio())
    }

    @Test
    fun roundTripsTheDrawerLookOf119() {
        val look = DrawerLook(DrawerStyle.SMART, columns = 6, labels = false, sort = DrawerSort.MOST_USED, tabs = false, letterIndex = false)
        val settings = LauncherSettings().withDrawerLook(look)
        val prefs = mutablePreferencesOf().apply { writeLauncherSettings(settings) }
        assertThat(prefs.toLauncherSettings()).isEqualTo(settings)
        assertThat(prefs.toLauncherSettings().drawerLook).isEqualTo(look)

        // A look the older settings say on their own stores nothing extra.
        prefs.writeLauncherSettings(settings.withDrawerLook(DrawerLook(DrawerStyle.LIST)))
        assertThat(prefs.asMap().keys.map { it.name }).doesNotContain("drawer_look")
        assertThat(prefs.toLauncherSettings().drawerLook).isEqualTo(DrawerLook(DrawerStyle.LIST))
        prefs.writeLauncherSettings(settings.withDrawerLook(DrawerLook(DrawerStyle.CLASSIC_GRID, columns = 5)))
        assertThat(prefs.asMap().keys.map { it.name }).doesNotContain("drawer_look")
        assertThat(prefs.toLauncherSettings().drawerLook).isEqualTo(DrawerLook(DrawerStyle.CLASSIC_GRID, columns = 5))
    }

    @Test
    fun roundTripsTheDrawerOptionsOf122() {
        val look = DrawerLook(
            DrawerStyle.LIST,
            suggestions = 4,
            labelWeight = DrawerLabelWeight.BOLD,
            opacity = 70,
            opening = DrawerOpening.FADE,
        )
        val settings = LauncherSettings().withDrawerLook(look)
        val prefs = mutablePreferencesOf().apply { writeLauncherSettings(settings) }
        assertThat(prefs.toLauncherSettings().drawerLook).isEqualTo(look)

        // A look saved by 1.19 to 1.21 reads with the defaults; values out of range are pulled in.
        assertThat(decodeDrawerLook("""{"style":"SMART","columns":6}""")).isEqualTo(DrawerLook(DrawerStyle.SMART, columns = 6))
        val wild = decodeDrawerLook("""{"style":"SMART","suggestions":40,"opacity":5,"opening":"SPIN","labelWeight":"HEAVY"}""")
        assertThat(wild?.suggestions).isEqualTo(DrawerLook.MAX_SUGGESTIONS)
        assertThat(wild?.opacity).isEqualTo(DrawerLook.MIN_OPACITY)
        assertThat(wild?.opening).isEqualTo(DrawerOpening.SLIDE)
        assertThat(wild?.labelWeight).isEqualTo(DrawerLabelWeight.THEME)
    }

    @Test
    fun aDrawerFromBeforeDrawerStylesKeepsItsLook() {
        val list = preferencesOf(SettingsKeys.DRAWER_LAYOUT to "LIST", SettingsKeys.GRID_COLUMNS to 5).toLauncherSettings()
        assertThat(list.drawerLook).isEqualTo(DrawerLook(DrawerStyle.LIST))
        val grid = preferencesOf(SettingsKeys.GRID_COLUMNS to 5).toLauncherSettings()
        assertThat(grid.drawerLook).isEqualTo(DrawerLook(DrawerStyle.CLASSIC_GRID, columns = 5))
    }

    @Test
    fun theOlderDrawerSettingsWinWhenOnlyTheyChanged() {
        // The grid/list button of a version without drawer styles flips only the older setting.
        val smart = LauncherSettings().withDrawerLook(DrawerLook(DrawerStyle.SMART))
        val prefs = mutablePreferencesOf().apply { writeLauncherSettings(smart) }
        prefs.writeLauncherSettings(prefs.toLauncherSettings().copy(drawerLayout = DrawerLayout.LIST))
        assertThat(prefs.asMap().keys.map { it.name }).doesNotContain("drawer_look")
        assertThat(prefs.toLauncherSettings().drawerLook).isEqualTo(DrawerLook(DrawerStyle.LIST))

        // A stored look that disagrees with the older settings (written by another path) is not used.
        assertThat(readDrawerLook(encodeDrawerLook(DrawerLook(DrawerStyle.COMPACT_GRID)), DrawerLayout.GRID, 4))
            .isEqualTo(DrawerLook())
        assertThat(readDrawerLook(encodeDrawerLook(DrawerLook(DrawerStyle.COMPACT_GRID)), DrawerLayout.GRID, 5))
            .isEqualTo(DrawerLook(DrawerStyle.COMPACT_GRID))
    }

    @Test
    fun unreadableDrawerLookFallsBackToTheOlderSettings() {
        assertThat(decodeDrawerLook("not json")).isNull()
        assertThat(decodeDrawerLook(null)).isNull()
        assertThat(readDrawerLook("{", DrawerLayout.LIST, 4)).isEqualTo(DrawerLook(DrawerStyle.LIST))
        // A newer version's style is unknown here: the older settings decide.
        assertThat(readDrawerLook("""{"style":"HOLOGRAM"}""", DrawerLayout.GRID, 5)).isEqualTo(DrawerLook(DrawerStyle.CLASSIC_GRID, columns = 5))
        // Unknown fields are ignored and columns brought into range.
        assertThat(decodeDrawerLook("""{"style":"SMART","columns":99,"sparkle":true}"""))
            .isEqualTo(DrawerLook(DrawerStyle.SMART, columns = DrawerLook.MAX_COLUMNS))
    }

    @Test
    fun roundTripsTheBackdropOf125() {
        val studio = ThemeStudio(
            accent = 0x0F9D8F,
            secondaryAccent = 0x7C4DFF,
            gradient = 60,
            contrast = ContrastLevel.HIGH,
            texture = TextureSettings(Texture.BRUSHED_METAL, opacity = 22, scale = 150, softness = 2, tint = TextureTint.SECONDARY),
            backdropOnScreens = false,
            type = TypeStyle.BOLD,
        )
        val settings = LauncherSettings(appTheme = AppTheme.AI_CORE, studio = studio)
        val prefs = mutablePreferencesOf().apply { writeLauncherSettings(settings) }
        assertThat(prefs.toLauncherSettings()).isEqualTo(settings)
        // A 1.24 theme reads with no gradient, standard contrast and no texture.
        val older = decodeStudio("""{"accent":1999845,"cards":"GLASS","motion":"MINIMAL"}""")
        assertThat(older.gradient).isEqualTo(0)
        assertThat(older.contrast).isEqualTo(ContrastLevel.STANDARD)
        assertThat(older.texture).isEqualTo(TextureSettings())
        assertThat(older.backdropOnScreens).isTrue()
        // Out of range or unknown: brought back, never a crash.
        val odd = decodeStudio("""{"gradient":400,"contrast":"ULTRA","texture":{"texture":"MARBLE","opacity":90}}""")
        assertThat(odd.gradient).isEqualTo(ThemeStudio.MAX_GRADIENT)
        assertThat(odd.contrast).isEqualTo(ContrastLevel.STANDARD)
        assertThat(odd.texture.texture).isEqualTo(Texture.NONE)
        assertThat(odd.texture.opacity).isEqualTo(TextureSettings.MAX_OPACITY)
    }

    @Test
    fun roundTripsTheMotionOf126() {
        val motion = MotionSettings(launch = LaunchStyle.SLIDE_UP, speed = MotionSpeed.BRISK, foldersFromIcon = false, lighterInBatterySaver = false)
        val settings = LauncherSettings(motion = motion, hapticFeedback = false, studio = ThemeStudio(motion = MotionLevel.ENHANCED))
        val prefs = mutablePreferencesOf().apply { writeLauncherSettings(settings) }
        assertThat(prefs.toLauncherSettings()).isEqualTo(settings)
        // The defaults are not stored, so an older version reads nothing new.
        val plain = mutablePreferencesOf().apply { writeLauncherSettings(LauncherSettings()) }
        assertThat(plain.asMap().keys.map { it.name }).doesNotContain("motion_settings")
        // Unknown or unreadable: the defaults, never a crash.
        assertThat(decodeMotion("""{"launch":"TELEPORT","speed":"BRISK","sparkle":1}""")).isEqualTo(MotionSettings(speed = MotionSpeed.BRISK))
        assertThat(decodeMotion("not json")).isEqualTo(MotionSettings())
        assertThat(decodeMotion(null)).isEqualTo(MotionSettings())
        assertThat(decodeMotion(encodeMotion(motion))).isEqualTo(motion)
    }

    @Test
    fun roundTripsTheClockAndBatteryStudioOf127() {
        val clock = ClockDesign(
            seconds = true,
            showDay = false,
            secondZone = "Europe/London",
            weight = ClockWeight.THIN,
            size = 120,
            alignment = ClockAlignment.CENTER,
            accent = 0x1E88E5,
            plate = ClockPlate.GLASS,
            plateOpacity = 40,
            texture = Texture.GRAIN,
            flipSound = true,
        )
        val battery = BatteryDesign(style = BatteryStyle.RING, colorByLevel = false, accent = 0x43A047, low = 30, critical = 15, thickness = BatteryThickness.THICK, pulse = false)
        val settings = LauncherSettings(clockFace = ClockFace.FLIP, clockDesign = clock, batteryDesign = battery)
        val prefs = mutablePreferencesOf().apply { writeLauncherSettings(settings) }
        assertThat(prefs.toLauncherSettings()).isEqualTo(settings)
        // The defaults are not stored, so an older version reads nothing new.
        val plain = mutablePreferencesOf().apply { writeLauncherSettings(LauncherSettings()) }
        assertThat(plain.asMap().keys.map { it.name }).containsNoneOf("clock_design", "battery_design")
        // Unknown or unreadable: the defaults, never a crash; values brought into range.
        assertThat(decodeClockDesign("not json")).isEqualTo(ClockDesign())
        assertThat(decodeClockDesign(null)).isEqualTo(ClockDesign())
        val odd = decodeClockDesign("""{"size":999,"plate":"HOLOGRAM","secondZone":"Mars/Olympus","sparkle":1}""")
        assertThat(odd.size).isEqualTo(ClockDesign.MAX_SIZE)
        assertThat(odd.plate).isEqualTo(ClockPlate.NONE)
        assertThat(odd.secondZone).isNull()
        assertThat(decodeBatteryDesign("""{"style":"LAVA_LAMP","low":90,"critical":95}""")).isEqualTo(BatteryDesign(low = 50, critical = 49))
        assertThat(decodeBatteryDesign(null)).isEqualTo(BatteryDesign())
        assertThat(decodeClockDesign(encodeClockDesign(clock))).isEqualTo(clock)
        assertThat(decodeBatteryDesign(encodeBatteryDesign(battery))).isEqualTo(battery)
    }

    @Test
    fun unreadableThemeStudioFallsBackSafely() {
        assertThat(decodeStudio("not json")).isEqualTo(ThemeStudio())
        assertThat(decodeStudio(null)).isEqualTo(ThemeStudio())
        // A newer version's field and value: ignored, the rest kept, values brought into range.
        val read = decodeStudio("""{"accent":-1,"cards":"HOLOGRAM","corners":"SHARP","surfaceOpacity":5,"sparkle":true}""")
        assertThat(read.cards).isNull()
        assertThat(read.corners).isEqualTo(CornerStyle.SHARP)
        assertThat(read.surfaceOpacity).isEqualTo(ThemeStudio.MIN_OPACITY)
        assertThat(read.accent).isEqualTo(0xFFFFFF)
    }

    @Test
    fun roundTripsTheNotificationControlsOf19() {
        val settings = LauncherSettings(
            digestRetentionHours = 72,
            digestPaused = true,
            digestBlockedApps = setOf("com.whatsapp", "com.tinder"),
        )
        val prefs = mutablePreferencesOf().apply { writeLauncherSettings(settings) }
        assertThat(prefs.toLauncherSettings()).isEqualTo(settings)
        // Letting every app back in stores an empty set, not the old one.
        prefs.writeLauncherSettings(settings.copy(digestBlockedApps = emptySet()))
        assertThat(prefs.toLauncherSettings().digestBlockedApps).isEmpty()
        // A retention outside the choices (an edited or future backup) reads as 24 hours.
        prefs.writeLauncherSettings(settings.copy(digestRetentionHours = 1000))
        assertThat(prefs.toLauncherSettings().digestRetentionHours).isEqualTo(LauncherSettings.DEFAULT_DIGEST_HOURS)
    }

    @Test
    fun iconSizeIsClampedAndNoPackIsStoredAsAbsent() {
        val prefs = mutablePreferencesOf().apply { writeLauncherSettings(LauncherSettings(iconSizePercent = 300, iconPackPackage = "")) }
        val read = prefs.toLauncherSettings()
        assertThat(read.iconSizePercent).isEqualTo(LauncherSettings.MAX_ICON_SIZE)
        assertThat(read.iconPackPackage).isNull()
    }

    @Test
    fun roundTripsEveryAppearanceSetting() {
        val settings = LauncherSettings(
            themeMode = ThemeMode.DARK,
            appTheme = AppTheme.NEON,
            minimalMode = true,
            homeTextColor = HomeTextColor.DARK,
            homeTextShade = false,
            iconStyle = IconStyle.THEMED,
            use24HourClock = true,
        )
        val prefs = mutablePreferencesOf().apply { writeLauncherSettings(settings) }
        assertThat(prefs.toLauncherSettings()).isEqualTo(settings)
    }

    @Test
    fun roundTripsTheHomeLayoutOf115() {
        val settings = LauncherSettings(
            appTheme = AppTheme.TERMINAL,
            homeLayout = HomeLayout.DASHBOARD,
            homeParts = setOf(HomePart.STATUS_LINE, HomePart.PAGE_INDICATOR),
            reduceMotion = true,
        )
        val prefs = mutablePreferencesOf().apply { writeLauncherSettings(settings) }
        assertThat(prefs.toLauncherSettings()).isEqualTo(settings)
        // Back to the layout's own parts: the stored set is removed.
        val reset = settings.copy(homeParts = null)
        prefs.apply { writeLauncherSettings(reset) }
        assertThat(prefs.toLauncherSettings()).isEqualTo(reset)
        assertThat(prefs.toLauncherSettings().visibleHomeParts()).isEqualTo(HomeLayout.DASHBOARD.parts)
    }

    @Test
    fun roundTripsChatAssistantAndCalendarSettings() {
        val settings = LauncherSettings(
            chatBackground = ChatBackground.PHOTO,
            chatBackgroundDim = 0.7f,
            assistant = AssistantProfile("Nova", ResponseLength.SHORT, AssistantTone.PLAYFUL, "Use metric units."),
            hiddenCalendarIds = setOf(3L, 12L),
            reminderCalendarId = 7L,
        )
        val prefs = mutablePreferencesOf().apply { writeLauncherSettings(settings) }
        assertThat(prefs.toLauncherSettings()).isEqualTo(settings)
        // Back to "automatic" removes the stored calendar.
        prefs.writeLauncherSettings(settings.copy(reminderCalendarId = null))
        assertThat(prefs.toLauncherSettings().reminderCalendarId).isNull()
    }

    @Test
    fun migratesTheOldWallpaperColoursSwitch() {
        // 1.0 had a single "Wallpaper colours" switch; turning it off meant the built-in palette.
        assertThat(preferencesOf(SettingsKeys.DYNAMIC_COLOR to false).toLauncherSettings().appTheme).isEqualTo(AppTheme.CLASSIC)
        assertThat(preferencesOf(SettingsKeys.DYNAMIC_COLOR to true).toLauncherSettings().appTheme).isEqualTo(AppTheme.MATERIAL_YOU)
        // Once a theme has been chosen the legacy flag is ignored, and the next write drops it.
        val chosen = mutablePreferencesOf(SettingsKeys.DYNAMIC_COLOR to false, SettingsKeys.APP_THEME to "COLORFUL")
        assertThat(chosen.toLauncherSettings().appTheme).isEqualTo(AppTheme.COLORFUL)
        chosen.writeLauncherSettings(chosen.toLauncherSettings())
        assertThat(chosen[SettingsKeys.DYNAMIC_COLOR]).isNull()
    }

    @Test
    fun unknownValuesFallBackToDefaults() {
        val prefs = preferencesOf(
            SettingsKeys.APP_THEME to "VAPORWAVE",
            SettingsKeys.ICON_STYLE to "",
            SettingsKeys.GRID_COLUMNS to 42,
        )
        val settings = prefs.toLauncherSettings()
        assertThat(settings.appTheme).isEqualTo(AppTheme.MATERIAL_YOU)
        assertThat(settings.iconStyle).isEqualTo(IconStyle.ORIGINAL)
        assertThat(settings.gridColumns).isEqualTo(5)
    }
}
