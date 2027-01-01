package com.ailauncher.domain.model

import com.ailauncher.domain.ai.CustomSampling
import com.ailauncher.domain.ai.ModelProfile
import kotlinx.serialization.Serializable

@Serializable
enum class ThemeMode { SYSTEM, LIGHT, DARK }

@Serializable
enum class DrawerLayout { GRID, LIST }

@Serializable
enum class DrawerTab { ALPHABETICAL, CATEGORIES, FOLDERS }

/**
 * Colour themes. [supportsLight] is false for themes that are always dark. [darkByDefault] themes
 * (THEME_STUDIO) have a light variant but are dark when the theme mode follows the system; only an
 * explicit "Light" shows their light variant.
 */
@Serializable
enum class AppTheme(val supportsLight: Boolean, val darkByDefault: Boolean = false) {
    /** Colours extracted from the wallpaper (Android 12+), Classic on older versions. */
    MATERIAL_YOU(true),
    CLASSIC(true),
    /** Pure-black surfaces: maximum contrast and battery savings on OLED screens. */
    AMOLED(false),
    /** Vibrant multi-hue palette with per-category colours and a gradient clock. */
    COLORFUL(true),
    /** Deep-night surfaces with glowing cyan / magenta / lime accents. */
    NEON(false),
    /** Black, white and greys only. Pairs well with minimal mode. */
    MONOCHROME(true),

    // TECH_UI (1.15): technical themes. Colour stands for state (good, warning, problem), not decoration.
    /**
     * "Cyber Minimal": graphite and black with cyan, electric blue and lime. Dark unless the user
     * picks Light (THEME_STUDIO added the light variant; before 1.18 it was navy and always dark).
     */
    CYBER_TECH(true, darkByDefault = true),
    /** Graphite surfaces; green, amber and red mean good, warning and problem. */
    SYSTEM_MONITOR(true),
    /** Deep violet surfaces with lavender and cyan accents. */
    AI_CORE(true),
    /** "System Terminal": near-black, terminal green and monospace type; a paper variant in Light (1.18). */
    TERMINAL(true, darkByDefault = true),
    /** Neutral greys and one calm blue accent. */
    GRAPHITE(true),
    /** True black everywhere, dimmed text and one muted accent, for OLED screens at night. Always dark. */
    AMOLED_PRO(false),

    // THEME_STUDIO (1.18)
    /** Translucent layers over the wallpaper, fine edges and wallpaper colours where Android offers them. */
    LIQUID_GLASS(true),
    /** Neutral, spacious and editorial: serif headings, one considered accent, few outlines. */
    STUDIO(true),
    ;

    /** TECH_UI: the technical themes (the other versions show the Classic colours instead). */
    val technical: Boolean get() = this in TECHNICAL

    /** THEME_STUDIO: the 1.18 themes (the other versions show the Classic colours instead). */
    val studio: Boolean get() = this in STUDIO_THEMES

    companion object {
        val TECHNICAL = setOf(CYBER_TECH, SYSTEM_MONITOR, AI_CORE, TERMINAL, GRAPHITE, AMOLED_PRO)
        val STUDIO_THEMES = setOf(LIQUID_GLASS, STUDIO)
    }
}

/** TECH_UI: parts of the home screen that can be shown or hidden. [extended] parts came with DRAWER_STYLES (1.19). */
@Serializable
enum class HomePart(val label: String, val description: String, val extended: Boolean = false) {
    CHIPS("Reminders and suggestions", "Next event, smart pills, music and suggested apps under the clock"),
    STATUS_LINE("Status line", "Battery, memory, free space and the AI model under the clock"),
    PAGE_INDICATOR("Page dots", "Which home page you are on"),
    SWIPE_HINT("Swipe-up hint", "The arrow that opens the app drawer"),
    AGENDA("Today", "Your routine's step now, the next event or plan and open to-dos under the clock", extended = true),
    SYSTEM_READOUT("System readout", "Processor, memory, battery and storage as small bars under the clock", extended = true),
}

/** TECH_UI: how the home screen is arranged; each layout is a set of [HomePart]s. [extended] layouts came with DRAWER_STYLES (1.19). */
@Serializable
enum class HomeLayout(val label: String, val description: String, val parts: Set<HomePart>, val extended: Boolean = false) {
    STANDARD("Standard", "Clock, reminders and suggestions at the top, then your pages.", setOf(HomePart.CHIPS, HomePart.PAGE_INDICATOR, HomePart.SWIPE_HINT)),
    DASHBOARD(
        "Dashboard",
        "Adds a live status line (battery, memory, free space, AI) under the clock. Add dashboard widgets from the home screen's menu.",
        setOf(HomePart.CHIPS, HomePart.STATUS_LINE, HomePart.PAGE_INDICATOR, HomePart.SWIPE_HINT),
    ),
    FOCUS("Minimal", "A larger clock and nothing else above your apps.", emptySet()),
    PRODUCTIVITY(
        "Productivity",
        "Today under the clock: your routine's step now, the next event or plan and open to-dos.",
        setOf(HomePart.AGENDA, HomePart.PAGE_INDICATOR, HomePart.SWIPE_HINT),
        extended = true,
    ),
    TECHNICAL(
        "Technical",
        "Live bars for processor, memory, battery and storage under the clock (read every few seconds while the home screen shows).",
        setOf(HomePart.SYSTEM_READOUT, HomePart.PAGE_INDICATOR),
        extended = true,
    ),
}

/** Colour of text drawn directly on the wallpaper (home screen clock, favourites). */
@Serializable
enum class HomeTextColor { AUTO, LIGHT, DARK }

@Serializable
enum class IconStyle {
    ORIGINAL,
    /** Android 13-style monochrome icons tinted with the theme; desaturated when an app has none. */
    THEMED,
    GRAYSCALE,
}

/** Shape of adaptive app icons (full version: ICON_CUSTOMIZATION). [SYSTEM] keeps the phone's own mask. */
@Serializable
enum class IconShape { SYSTEM, CIRCLE, SQUIRCLE, ROUNDED_SQUARE, TEARDROP }

/**
 * Face of the home screen clock (full version: CLOCK_STYLES). The faces marked [studio] came with
 * the Clock Studio (CLOCK_STUDIO, 1.27); a build without it draws [CLASSIC] for them. Stored by
 * name, so the first five keep their names.
 */
@Serializable
enum class ClockFace(val family: ClockFamily, val label: String, val studio: Boolean = false) {
    /** Large time with the date below (the original clock). */
    CLASSIC(ClockFamily.DIGITAL, "Clean"),
    /** Hours above minutes in big digits. */
    STACKED(ClockFamily.DIGITAL, "Vertical"),
    /** A dial with hands, the date beside it. */
    ANALOG(ClockFamily.ANALOG, "Classic dial"),
    /** The time in words: "Twenty past four". */
    WORDS(ClockFamily.CREATIVE, "Typography"),
    /** One thin line: time and date. */
    SLIM(ClockFamily.DIGITAL, "Minimal"),
    /** Heavy, tightly set digits. */
    BOLD(ClockFamily.DIGITAL, "Bold", studio = true),
    /** The hours, a rule, then the minutes over the date. */
    SPLIT(ClockFamily.DIGITAL, "Split", studio = true),
    /** Four dots and two hands, no ring. */
    DIAL_MINIMAL(ClockFamily.ANALOG, "Minimal dial", studio = true),
    /** A rounded square with bars for the hours. */
    DIAL_GEOMETRIC(ClockFamily.ANALOG, "Geometric", studio = true),
    /** A hairline ring with a tick for every minute. */
    DIAL_THIN(ClockFamily.ANALOG, "Thin line", studio = true),
    /** A dial filled with the accent colour. */
    DIAL_ACCENT(ClockFamily.ANALOG, "Colour accent", studio = true),
    /** Two cards whose digits flip over as the minutes change. */
    FLIP(ClockFamily.FLIP, "Flip", studio = true),
    /** Digits filled with a gradient of the accent. */
    GRADIENT(ClockFamily.CREATIVE, "Gradient", studio = true),
    /** The time inside a ring that fills as the hour goes by. */
    CIRCULAR(ClockFamily.CREATIVE, "Circular", studio = true),
    /** Digits that seem to float over the wallpaper, the date on a small glass pill. */
    FLOATING(ClockFamily.CREATIVE, "Floating", studio = true),
}

/** Typeface of the home screen clock. */
@Serializable
enum class ClockFont { DEFAULT, CONDENSED, SERIF, MONO, BOLD }

/** DOCK_AND_GRID: the dock's background. */
enum class DockStyle { PILL, GLASS, NONE }

/** DOCK_AND_GRID: the size of app and folder names, as a factor of the default. */
enum class LabelSize(val scale: Float) { SMALL(0.88f), MEDIUM(1f), LARGE(1.15f) }

/**
 * Assistant features that depend on the build (full first, Google Play later). Provided from
 * BuildConfig by the app module, so the domain layer stays free of Android.
 */
data class AssistantFeatures(
    /** The general-knowledge system prompt and the get_device_info tool. */
    val betterAnswers: Boolean = false,
    /** Memories the user asks for: the manage_memory tool, quick commands and the prompt section. */
    val memory: Boolean = false,
    /** Replies read aloud with the phone's text-to-speech. */
    val spokenReplies: Boolean = false,
    /**
     * AI_CORE: only relevant memories, next to the request; the device troubleshooting tools;
     * timeouts, structured errors and verified results for tools.
     */
    val aiCore: Boolean = false,
    /**
     * DAILY_ASSISTANT: "what should I do next?" and "prepare work mode" from the user's own day,
     * timeline, work-mode and device cards, and regenerating the last answer.
     */
    val dailyAssistant: Boolean = false,
    /**
     * AI_ACTIONS (1.24): launcher actions in chat (find an app, favourites, folders, looks, Android
     * settings screens), several steps in one request, and "it" for the app just mentioned.
     */
    val actions: Boolean = false,
    /**
     * ROUTINE_ASSISTANT (1.34): the Daily routine in chat (show it, add, move, rename or remove a
     * step, tick one off) through manage_routine, instead of the calendar or the day planner.
     */
    val routine: Boolean = false,
    /**
     * DETAILED_CATEGORIES (1.35): apps are sorted into the detailed list ([DetailedCategory]) by a
     * table of well-known apps, keyword rules and the model, instead of the 13 broad categories.
     */
    val detailedCategories: Boolean = false,
    /**
     * CHAT_CONTEXT (1.36): follow-up questions keep the conversation. The last five questions and
     * answers always reach the model (older tool results cut to their message), older ones are
     * folded five at a time into one line each, and the static prompt is counted by the model's
     * own tokenizer instead of guessed.
     */
    val chatContext: Boolean = false,
    /**
     * ROUTINE_HOLIDAYS (1.38, with [routine]): holidays in the Daily routine through chat ("tomorrow
     * is a holiday", "show my holidays"), and manage_routine's holiday actions for the model.
     */
    val routineHolidays: Boolean = false,
)

/** When the assistant reads its replies aloud (SPOKEN_REPLIES). */
enum class SpokenReplies { OFF, AFTER_VOICE, ALWAYS }

/** What is drawn behind the assistant's messages. */
@Serializable
enum class ChatBackground { DEFAULT, WALLPAPER, PHOTO }

@Serializable
enum class ResponseLength { SHORT, BALANCED, DETAILED }

@Serializable
enum class AssistantTone { FRIENDLY, PROFESSIONAL, PLAYFUL }

/**
 * How the assistant behaves: its name, how long its answers are, its tone and the user's own
 * instructions. The default profile produces exactly the built-in system prompt.
 */
@Serializable
data class AssistantProfile(
    val name: String = DEFAULT_NAME,
    val length: ResponseLength = ResponseLength.BALANCED,
    val tone: AssistantTone = AssistantTone.FRIENDLY,
    /** The user's own instructions, added to the end of the system prompt. */
    val instructions: String = "",
) {
    val displayName: String get() = name.trim().take(MAX_NAME).ifEmpty { DEFAULT_NAME }
    val isDefault: Boolean get() = displayName == DEFAULT_NAME && length == ResponseLength.BALANCED && tone == AssistantTone.FRIENDLY && instructions.isBlank()

    companion object {
        const val DEFAULT_NAME = "Aura"
        const val MAX_NAME = 24
        const val MAX_INSTRUCTIONS = 600
    }
}

/** Launcher-wide user preferences (persisted in DataStore, included in backups). */
@Serializable
data class LauncherSettings(
    val onboardingCompleted: Boolean = false,
    val modelSetupSeen: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val appTheme: AppTheme = AppTheme.MATERIAL_YOU,
    /** Text-only, distraction-free home screen and app drawer. */
    val minimalMode: Boolean = false,
    val homeTextColor: HomeTextColor = HomeTextColor.AUTO,
    /** Soft gradient behind home text so it stays readable on busy wallpapers. */
    val homeTextShade: Boolean = true,
    val iconStyle: IconStyle = IconStyle.ORIGINAL,
    val drawerLayout: DrawerLayout = DrawerLayout.GRID,
    val drawerTab: DrawerTab = DrawerTab.ALPHABETICAL,
    /** App drawer grid columns (4 or 5). */
    val gridColumns: Int = 4,
    /** Home screen page grid columns (4 or 5). */
    val homeGridColumns: Int = 4,
    /** Default for "apps I haven't used": the list_unused_apps tool and storage insights. */
    val unusedAppThresholdDays: Int = 30,
    /** Default for "old files": query_files_by_activity(unused_since). */
    val staleFileThresholdDays: Int = 90,
    /** Opt-in: keep notifications (on this phone only, 24 h) for the digest, badges and smart pills. */
    val notificationDigestEnabled: Boolean = false,
    val notificationBadges: Boolean = true,
    /** Predicted apps strip at the top of the drawer. */
    val showSuggestedApps: Boolean = true,
    val use24HourClock: Boolean? = null,
    val doubleTapToLock: Boolean = true,
    val swipeDownForNotifications: Boolean = true,
    val showAiCommandBar: Boolean = true,
    val autoConfirmAppLaunch: Boolean = false,
    val saveRemindersToCalendar: Boolean = true,
    val hapticFeedback: Boolean = true,
    val chatBackground: ChatBackground = ChatBackground.DEFAULT,
    /** How strongly the chat background is veiled (0..1) so messages stay readable. */
    val chatBackgroundDim: Float = DEFAULT_CHAT_DIM,
    val assistant: AssistantProfile = AssistantProfile(),
    /** Device calendars (CalendarContract ids) the assistant and planner leave out. */
    val hiddenCalendarIds: Set<Long> = emptySet(),
    /** Calendar new reminders go to; null picks the primary synced calendar. */
    val reminderCalendarId: Long? = null,
    /** Package of the icon pack in use; null uses the apps' own icons. */
    val iconPackPackage: String? = null,
    val iconShape: IconShape = IconShape.SYSTEM,
    /** App icon size in percent of the default (80..120). */
    val iconSizePercent: Int = 100,
    /** App and folder names under icons on the home pages. */
    val showHomeLabels: Boolean = true,
    val clockFace: ClockFace = ClockFace.CLASSIC,
    val clockFont: ClockFont = ClockFont.DEFAULT,
    /** Battery level next to the date under the clock. */
    val clockShowsBattery: Boolean = true,
    /** Blur the home screen behind the app drawer, folders and menus (Android 12+). */
    val blurEffects: Boolean = true,
    /** Move the wallpaper a little as you swipe between home pages. */
    val wallpaperParallax: Boolean = true,
    /** What's playing, with play / pause and skip, on the home screen (needs notification access). */
    val mediaControls: Boolean = true,
    /** Contacts, settings, to-dos, files, sums and unit conversions as you type in the command bar. */
    val instantSearch: Boolean = true,
    /** UNIVERSAL_SEARCH: keep what the user searched for (on the phone, deletable); off by default. */
    val searchHistory: Boolean = false,
    /** UNIVERSAL_SEARCH: include assistant chats in search results. */
    val searchChats: Boolean = true,
    /** UNIVERSAL_SEARCH: include saved memories in search results. */
    val searchMemories: Boolean = true,
    /** UNIVERSAL_SEARCH: include the notification digest (when it is on) in search results. */
    val searchNotifications: Boolean = true,
    /** The assistant saves what the user asks it to remember, and uses it in its answers. */
    val assistantMemory: Boolean = true,
    /** Read replies aloud: never, after the user spoke, or always. */
    val spokenReplies: SpokenReplies = SpokenReplies.AFTER_VOICE,
    /** CUSTOM_GESTURES: what swipe down does; null follows [swipeDownForNotifications] (see actionFor). */
    val swipeDownAction: GestureAction? = null,
    /** CUSTOM_GESTURES: what double-tap does; null follows [doubleTapToLock]. */
    val doubleTapAction: GestureAction? = null,
    val twoFingerSwipeAction: GestureAction = GestureAction.QUICK_SETTINGS,
    /** The apps (component keys) the gestures open when set to [GestureAction.OPEN_APP]. */
    val swipeDownApp: String? = null,
    val doubleTapApp: String? = null,
    val twoFingerApp: String? = null,
    /** DOCK_AND_GRID: the dock's look, and the AI command bar inside it. */
    val dockStyle: DockStyle = DockStyle.PILL,
    val commandBarInDock: Boolean = false,
    /** DOCK_AND_GRID: rows on the home pages, [AUTO_ROWS] to fit as many as the screen holds. */
    val homeRows: Int = AUTO_ROWS,
    val labelSize: LabelSize = LabelSize.MEDIUM,
    /** DOCK_AND_GRID: the typeface of app names (the clock's choices). */
    val labelFont: ClockFont = ClockFont.DEFAULT,
    /** NOTIFICATION_CONTROLS: how long the digest keeps notifications, in hours ([DIGEST_HOUR_CHOICES]). */
    val digestRetentionHours: Int = DEFAULT_DIGEST_HOURS,
    /** NOTIFICATION_CONTROLS: stop recording new notifications, keeping what is already there. */
    val digestPaused: Boolean = false,
    /** NOTIFICATION_CONTROLS: packages whose notifications are never recorded. */
    val digestBlockedApps: Set<String> = emptySet(),
    /** SYSTEM_DASHBOARD: how often the System info page reads live values ([DASHBOARD_REFRESH_CHOICES]). */
    val dashboardRefreshMillis: Int = DEFAULT_DASHBOARD_REFRESH,
    /** SYSTEM_DASHBOARD: keep a 7-day battery and temperature history on the phone (opt-in). */
    val batteryHistory: Boolean = false,
    /** SYSTEM_DASHBOARD: a notification when the phone overheats (opt-in). */
    val overheatWarnings: Boolean = false,
    /** DEVELOPER_MODE: keep the Log Center's technical log (on the phone, bounded). */
    val technicalLogs: Boolean = true,
    /** TECH_UI: how the home screen is arranged. */
    val homeLayout: HomeLayout = HomeLayout.STANDARD,
    /** TECH_UI: the parts the user switched on or off; null shows [homeLayout]'s own. */
    val homeParts: Set<HomePart>? = null,
    /** TECH_UI: fewer animations (also when Android's animations are off). */
    val reduceMotion: Boolean = false,
    /** THEME_STUDIO: accents, background, panels, cards, corners, type, motion and density. */
    val studio: ThemeStudio = ThemeStudio(),
    /** DRAWER_STYLES: the app drawer's style and options ([drawerLayout] and [gridColumns] follow it). */
    val drawerLook: DrawerLook = DrawerLook(),
    /** READABLE_TEXT: the tip on an empty home page; its close button turns it off. */
    val emptyPageTip: Boolean = true,
    /** MOTION_ENGINE: app launch style, speed, folders from the icon, battery saver. */
    val motion: MotionSettings = MotionSettings(),
    /** CLOCK_STUDIO: the clock's design beyond its face and font (Clock Studio). */
    val clockDesign: ClockDesign = ClockDesign(),
    /** BATTERY_STUDIO: how the Battery widget draws the charge (Battery Studio). */
    val batteryDesign: BatteryDesign = BatteryDesign(),
) {
    /** TECH_UI: the home screen parts to show. */
    fun visibleHomeParts(): Set<HomePart> = homeParts ?: homeLayout.parts

    /** The layout to show; without the [extended] (1.19) layouts in this version, Standard stands in for them. */
    fun homeLayoutIn(extended: Boolean): HomeLayout = homeLayout.takeIf { extended || !it.extended } ?: HomeLayout.STANDARD

    /** The parts to show, leaving out [extended] (1.19) parts when this version doesn't have them. */
    fun visibleHomeParts(extended: Boolean): Set<HomePart> =
        (homeParts ?: homeLayoutIn(extended).parts).filterTo(LinkedHashSet()) { extended || !it.extended }

    /** DRAWER_STYLES: [look] as the drawer's look, with the older grid-or-list settings kept in step. */
    fun withDrawerLook(look: DrawerLook): LauncherSettings {
        val clean = look.cleaned()
        return copy(drawerLook = clean, drawerLayout = clean.layout, gridColumns = if (clean.style.grid) clean.gridColumns.coerceIn(4, 5) else gridColumns)
    }

    companion object {
        const val DEFAULT_CHAT_DIM = 0.55f
        const val MIN_ICON_SIZE = 80
        const val MAX_ICON_SIZE = 120
        const val AUTO_ROWS = 0
        val HOME_ROW_CHOICES = 4..7
        const val DEFAULT_DIGEST_HOURS = 24
        val DIGEST_HOUR_CHOICES = listOf(6, 24, 72)
        const val DEFAULT_DASHBOARD_REFRESH = 1_000
        val DASHBOARD_REFRESH_CHOICES = listOf(500, 1_000, 2_000, 5_000)
    }
}

/** On-device model runtime configuration (persisted in DataStore, included in backups). */
@Serializable
data class ModelConfig(
    /**
     * llama.cpp n_ctx, or [AUTO_CONTEXT]: 4096 on phones with ~6 GB of RAM or more (the full tool
     * set needs it), 2048 below that. 2048 keeps the KV cache ~120 MB (q8_0); 4096 doubles it.
     */
    val contextSize: Int = DEFAULT_CONTEXT,
    /** 0 = auto-detect the performance cores (usually 4). */
    val threads: Int = 0,
    /** Free the model from RAM after this many idle minutes. 0 = keep loaded. */
    val autoUnloadMinutes: Int = 3,
    val useMmap: Boolean = true,
    val quantizeKvCache: Boolean = true,
    /** Start chats in Reasoning (thinking) mode instead of Fast Action mode. */
    val reasoningByDefault: Boolean = false,
    /** Catalog id (e.g. "qwen3-1.7b-q4_k_m") or "imported:<file name>" of the model to run. */
    val activeModelId: String = DEFAULT_MODEL_ID,
    /**
     * Offload layers to the GPU through Vulkan. Off by default (CPU only is the safe choice):
     * mobile GPU drivers vary a lot, so the engine falls back to the CPU if Vulkan fails.
     */
    val gpuOffload: Boolean = false,
    /** AI_CORE (Model Lab): how replies are sampled and how long they may be. */
    val profile: ModelProfile = ModelProfile.BALANCED,
    /** AI_CORE: the Custom profile's values. */
    val custom: CustomSampling = CustomSampling(),
) {
    /** The n_ctx to load with on a phone that has [totalRamBytes] of RAM. */
    fun resolvedContextSize(totalRamBytes: Long): Int = when {
        contextSize != AUTO_CONTEXT -> contextSize
        totalRamBytes >= LARGE_CONTEXT_MIN_RAM_BYTES -> 4096
        else -> 2048
    }

    companion object {
        const val DEFAULT_MODEL_ID = "qwen3-1.7b-q4_k_m"
        const val AUTO_CONTEXT = 0
        const val DEFAULT_CONTEXT = AUTO_CONTEXT
        val CONTEXT_OPTIONS = listOf(AUTO_CONTEXT, 2048, 4096)

        /** RAM from which Auto picks the 4096-token context ("6 GB" phones report a little less). */
        const val LARGE_CONTEXT_MIN_RAM_BYTES = 5_500_000_000L
        val AUTO_UNLOAD_OPTIONS = listOf(1, 3, 5, 10, 0)
    }
}
