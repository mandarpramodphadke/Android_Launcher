package com.ailauncher.presentation.theme

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.core.content.ContextCompat
import com.ailauncher.BuildConfig
import com.ailauncher.domain.model.AppCategory
import com.ailauncher.domain.model.AppTheme
import com.ailauncher.domain.model.BatteryDesign
import com.ailauncher.domain.model.ClockDesign
import com.ailauncher.domain.model.ClockFace
import com.ailauncher.domain.model.ClockFont
import com.ailauncher.domain.model.ClockRules
import com.ailauncher.domain.model.DockStyle
import com.ailauncher.domain.model.HomeLayout
import com.ailauncher.domain.model.HomePart
import com.ailauncher.domain.model.HomeTextColor
import com.ailauncher.domain.model.IconShape
import com.ailauncher.domain.model.IconStyle
import com.ailauncher.domain.model.LauncherSettings
import com.ailauncher.domain.model.LowPowerRules
import com.ailauncher.domain.model.MotionLevel
import com.ailauncher.domain.model.MotionRules
import com.ailauncher.domain.model.ThemeLook
import com.ailauncher.domain.model.ThemeMode
import com.ailauncher.domain.model.ThemeStudio
import com.ailauncher.domain.model.TypeStyle
import com.ailauncher.domain.util.bestEffort
import kotlin.math.min

/** Launcher-specific styling that Material's ColorScheme has no slot for. */
@Immutable
data class LauncherStyle(
    val theme: AppTheme = AppTheme.MATERIAL_YOU,
    val dark: Boolean = false,
    /** Text-only home screen and drawer. */
    val minimal: Boolean = false,
    val iconStyle: IconStyle = IconStyle.ORIGINAL,
    val homeTextColor: HomeTextColor = HomeTextColor.AUTO,
    val homeTextShade: Boolean = true,
    /** Accent per [AppCategory] ordinal for themes that colour-code categories, else null. */
    val categoryColors: List<Color>? = null,
    /** Icon pack package (full version), else null. */
    val iconPack: String? = null,
    val iconShape: IconShape = IconShape.SYSTEM,
    /** Multiplies every app icon's size (1 = default). */
    val iconScale: Float = 1f,
    /** Names under icons on the home pages. */
    val homeLabels: Boolean = true,
    val clockFace: ClockFace = ClockFace.CLASSIC,
    val clockFont: ClockFont = ClockFont.DEFAULT,
    val clockBattery: Boolean = false,
    /** CLOCK_STUDIO: the clock's design beyond its face and font (the defaults without the studio). */
    val clockDesign: ClockDesign = ClockDesign(),
    /** BATTERY_STUDIO (1.27): how the Battery widget draws (Classic without the studio). */
    val batteryDesign: BatteryDesign = BatteryDesign(),
    /** Blur behind the drawer, folders and menus. */
    val blur: Boolean = false,
    val wallpaperParallax: Boolean = false,
    /** DOCK_AND_GRID: the dock's look and the command bar inside it. */
    val dockStyle: DockStyle = DockStyle.PILL,
    val commandBarInDock: Boolean = false,
    /** Home rows, [LauncherSettings.AUTO_ROWS] to fit the screen. */
    val homeRows: Int = LauncherSettings.AUTO_ROWS,
    /** Multiplies the size of app and folder names (1 = default). */
    val labelScale: Float = 1f,
    val labelFont: ClockFont = ClockFont.DEFAULT,
    /** TECH_UI: the home layout and the parts of the home screen shown. */
    val homeLayout: HomeLayout = HomeLayout.STANDARD,
    val homeParts: Set<HomePart> = HomeLayout.STANDARD.parts,
    /** TECH_UI: fewer animations (the setting, or Android's animations switched off). */
    val reduceMotion: Boolean = false,
    /** THEME_STUDIO: Liquid Glass (see-through screens and glass cards). */
    val glass: Boolean = false,
    /** THEME_STUDIO: the user's panel opacity (0..1), or null for each panel's own. */
    val panelOpacity: Float? = null,
    /** THEME_STUDIO: the thinnest panel that keeps text readable over anything. */
    val panelFloor: Float = 0f,
    /** The tip on an empty home page (READABLE_TEXT lets the user hide it). */
    val emptyPageTip: Boolean = true,
    /** THEME_STUDIO: the user's look as this build draws it (gradient, texture and contrast included). */
    val studio: ThemeStudio = ThemeStudio(),
) {
    fun categoryColor(category: AppCategory?): Color? = category?.let { categoryColors?.getOrNull(it.ordinal) }

    /** Opacity for a panel drawn over the home screen whose own opacity is [default]. */
    fun panelAlpha(default: Float): Float = panelOpacity?.let { min(default, it).coerceAtLeast(panelFloor) } ?: default
}

val LocalLauncherStyle = staticCompositionLocalOf { LauncherStyle() }

/** Dark-only themes (AMOLED, Neon) ignore the light/dark setting; dark-by-default ones need an explicit Light. */
fun resolveDarkTheme(theme: AppTheme, mode: ThemeMode, systemDark: Boolean): Boolean = when {
    !theme.supportsLight -> true
    mode == ThemeMode.LIGHT -> false
    mode == ThemeMode.DARK -> true
    theme.darkByDefault -> true
    else -> systemDark
}

/** The theme to draw: the technical themes are TECH_UI's and the 1.18 ones THEME_STUDIO's (other versions show Classic instead). */
fun effectiveTheme(theme: AppTheme, techUi: Boolean = BuildConfig.TECH_UI, studio: Boolean = BuildConfig.THEME_STUDIO): AppTheme = when {
    theme.technical && !techUi -> AppTheme.CLASSIC
    theme.studio && !studio -> AppTheme.CLASSIC
    else -> theme
}

/** The look before THEME_STUDIO: Material's defaults, monospace for Terminal (TECH_UI). */
private fun legacyLook(theme: AppTheme): ThemeLook = ThemeLook(type = if (theme == AppTheme.TERMINAL) TypeStyle.MONO else TypeStyle.STANDARD)

/** THEME_STUDIO: the theme's colours with the user's accents, background and (Liquid Glass) see-through surfaces. */
fun studioScheme(base: ColorScheme, theme: AppTheme, dark: Boolean, studio: ThemeStudio): ColorScheme {
    var scheme = StudioColors.withAccents(base, dark, studio.accent?.let(::rgb), studio.secondaryAccent?.let(::rgb))
    scheme = StudioColors.withBackground(scheme, dark, studio.background)
    // THEME_PRESETS_2: high contrast (studio is already cut to what this build has, see forBuild).
    scheme = StudioColors.withContrast(scheme, studio.contrast)
    if (theme == AppTheme.LIQUID_GLASS) {
        val ratio = studio.contrast.ratio
        val veil = studio.surfaceOpacity?.div(100f) ?: StudioColors.defaultGlassVeil(scheme, ratio)
        scheme = StudioColors.glassify(scheme, veil, ratio)
    }
    return scheme
}

/** An opaque colour from 0xRRGGBB. */
fun rgb(value: Int): Color = Color(0xFF000000 or (value.toLong() and 0xFFFFFF))

/**
 * The motion level to use: the theme editor's choice, the older Reduce motion switch, and Android's
 * "Remove animations", whichever asks for the least movement.
 */
fun motionLevel(settings: LauncherSettings, systemRemovedAnimations: Boolean, studioOn: Boolean = BuildConfig.THEME_STUDIO, techUi: Boolean = BuildConfig.TECH_UI): MotionLevel {
    val levels = buildList {
        if (studioOn) add(settings.studio.motion)
        if (techUi && settings.reduceMotion) add(MotionLevel.REDUCED)
        if ((techUi || studioOn) && systemRemovedAnimations) add(if (studioOn) MotionLevel.MINIMAL else MotionLevel.REDUCED)
    }
    return levels.maxByOrNull { it.ordinal } ?: MotionLevel.STANDARD
}

@Composable
fun AiLauncherTheme(settings: LauncherSettings, content: @Composable () -> Unit) {
    val theme = effectiveTheme(settings.appTheme)
    val dark = resolveDarkTheme(theme, settings.themeMode, isSystemInDarkTheme())
    val context = LocalContext.current
    val dynamic = if (LauncherColorSchemes.usesWallpaperColors(theme) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        null
    }
    val studioOn = BuildConfig.THEME_STUDIO
    // Android's "Remove animations" (animator duration scale 0) counts as reduce motion too.
    val systemReducedMotion = rememberAnimationsRemoved(context, live = BuildConfig.MOTION_SYSTEM)
    // MOTION_ENGINE: speed, haptics and launch style, lighter while battery saver is on.
    val powerSave = rememberPowerSave(context, live = BuildConfig.MOTION_ENGINE)
    val plan = MotionRules.plan(
        motionLevel(settings, systemReducedMotion),
        settings.motion,
        settings.hapticFeedback,
        powerSave,
        BuildConfig.MOTION_ENGINE,
        lowPowerVisuals = BuildConfig.LOW_POWER_VISUALS,
    )
    val motion = plan.level
    val chosen = if (studioOn) settings.studio.forBuild(BuildConfig.THEME_PRESETS_2, BuildConfig.TEXTURES, BuildConfig.MOTION_ENGINE) else ThemeStudio()
    // LOW_POWER_VISUALS: no gradient or texture layers while the light look is on.
    val studio = if (plan.lowPower) LowPowerRules.studio(chosen) else chosen
    val base = LauncherColorSchemes.forTheme(theme, dark, dynamic)
    val scheme = if (studioOn) studioScheme(base, theme, dark, studio) else base
    val look = if (studioOn) studio.resolve(theme) else legacyLook(theme)
    val glass = studioOn && theme == AppTheme.LIQUID_GLASS
    val style = LauncherStyle(
        theme = theme,
        dark = dark,
        minimal = settings.minimalMode,
        iconStyle = settings.iconStyle,
        homeTextColor = settings.homeTextColor,
        homeTextShade = settings.homeTextShade,
        categoryColors = LauncherColorSchemes.categoryColors(theme, dark),
    ).withLooks(settings).let { if (plan.continuousEffects) it else it.copy(blur = false) }
        .let { if (plan.lowPower) it.copy(wallpaperParallax = false) else it }.copy(
        reduceMotion = motion.reduced,
        glass = glass,
        panelOpacity = studio.surfaceOpacity?.div(100f) ?: if (glass) StudioColors.defaultGlassVeil(base, studio.contrast.ratio) else null,
        panelFloor = if (studioOn) StudioColors.minVeil(base.surface, scheme.onSurface, studio.contrast.ratio) else 0f,
        studio = studio,
    )
    MaterialTheme(colorScheme = scheme, typography = typographyFor(look.type), shapes = shapesFor(look.corners)) {
        // Material infers content colour only for exact scheme colours; anything drawn on a
        // translucent surface would otherwise fall back to black, even in dark themes.
        CompositionLocalProvider(
            LocalLauncherStyle provides style,
            LocalTokens provides DesignTokens.of(look, MotionTokens.of(plan)),
            LocalContentColor provides scheme.onSurface,
            // MOTION_ENGINE: the Haptics switch silences the launcher's own vibrations too, and so does
            // the low-power look (LOW_POWER_VISUALS) while it is on.
            LocalHapticFeedback provides if (BuildConfig.MOTION_ENGINE && (!settings.hapticFeedback || plan.lowPower)) NoHaptics else LocalHapticFeedback.current,
            content = content,
        )
    }
}

/**
 * The 1.7 and 1.8 look settings, each only where its feature is on in this build (full version first);
 * elsewhere the launcher looks as before, even if a backup from the full version set them.
 */
fun LauncherStyle.withLooks(settings: LauncherSettings): LauncherStyle {
    val icons = BuildConfig.ICON_CUSTOMIZATION
    val clock = BuildConfig.CLOCK_STYLES
    val effects = BuildConfig.BLUR_EFFECTS
    val dock = BuildConfig.DOCK_AND_GRID
    return copy(
        iconPack = if (icons) settings.iconPackPackage else null,
        iconShape = if (icons) settings.iconShape else IconShape.SYSTEM,
        iconScale = if (icons) settings.iconSizePercent.coerceIn(LauncherSettings.MIN_ICON_SIZE, LauncherSettings.MAX_ICON_SIZE) / 100f else 1f,
        homeLabels = !icons || settings.showHomeLabels,
        clockFace = if (clock) ClockRules.faceFor(settings.clockFace, BuildConfig.CLOCK_STUDIO) else ClockFace.CLASSIC,
        clockDesign = ClockRules.designFor(settings.clockDesign, BuildConfig.CLOCK_STUDIO),
        batteryDesign = if (BuildConfig.BATTERY_STUDIO) settings.batteryDesign else BatteryDesign(),
        clockFont = if (clock) settings.clockFont else ClockFont.DEFAULT,
        clockBattery = clock && settings.clockShowsBattery,
        blur = effects && settings.blurEffects && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
        wallpaperParallax = effects && settings.wallpaperParallax,
        dockStyle = if (dock) settings.dockStyle else DockStyle.PILL,
        commandBarInDock = dock && settings.commandBarInDock,
        homeRows = if (dock) settings.homeRows else LauncherSettings.AUTO_ROWS,
        labelScale = if (dock) settings.labelSize.scale else 1f,
        labelFont = if (dock) settings.labelFont else ClockFont.DEFAULT,
        homeLayout = if (BuildConfig.TECH_UI) settings.homeLayoutIn(BuildConfig.DRAWER_STYLES) else HomeLayout.STANDARD,
        homeParts = if (BuildConfig.TECH_UI) settings.visibleHomeParts(BuildConfig.DRAWER_STYLES) else HomeLayout.STANDARD.parts,
        reduceMotion = BuildConfig.TECH_UI && settings.reduceMotion,
        emptyPageTip = !BuildConfig.READABLE_TEXT || settings.emptyPageTip,
    )
}

/**
 * Whether Android's "Remove animations" is on. MOTION_SYSTEM ([live]): follows the setting while the
 * launcher runs, so turning it on in Developer options or Accessibility applies without a restart.
 */
@Composable
private fun rememberAnimationsRemoved(context: Context, live: Boolean): Boolean {
    val resolver = context.contentResolver
    fun read(): Boolean = runCatching { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false)
    var removed by remember(context) { mutableStateOf(read()) }
    if (live) {
        DisposableEffect(resolver) {
            val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    removed = read()
                }
            }
            val registered = runCatching {
                resolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, observer)
            }.isSuccess
            removed = read()
            onDispose { if (registered) resolver.unregisterContentObserver(observer) }
        }
    }
    return removed
}

/** MOTION_ENGINE: no vibration at all, for the Haptics switch. */
private object NoHaptics : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = Unit
}

/**
 * MOTION_ENGINE: whether battery saver is on, followed while the launcher runs ([live]); false
 * without the feature, so nothing listens.
 */
@Composable
private fun rememberPowerSave(context: Context, live: Boolean): Boolean {
    val power = remember(context) { context.getSystemService(PowerManager::class.java) }
    fun read(): Boolean = live && runCatching { power?.isPowerSaveMode == true }.getOrDefault(false)
    var saving by remember(context) { mutableStateOf(read()) }
    if (live) {
        DisposableEffect(context) {
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    saving = read()
                }
            }
            val registered = runCatching {
                ContextCompat.registerReceiver(context, receiver, IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)
            }.isSuccess
            saving = read()
            onDispose { if (registered) bestEffort { context.unregisterReceiver(receiver) } }
        }
    }
    return saving
}
