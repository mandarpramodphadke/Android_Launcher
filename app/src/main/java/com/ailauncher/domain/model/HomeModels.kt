package com.ailauncher.domain.model

/** A rectangle of cells on one home screen page. Page 0 is the page with the clock. */
data class GridPosition(
    val page: Int,
    val x: Int,
    val y: Int,
    val spanX: Int = 1,
    val spanY: Int = 1,
) {
    fun overlaps(other: GridPosition): Boolean =
        page == other.page &&
            x < other.x + other.spanX && other.x < x + spanX &&
            y < other.y + other.spanY && other.y < y + spanY
}

sealed interface HomeItemContent {
    /** A launcher activity, by [AppInfo.componentKey]. */
    data class App(val componentKey: String) : HomeItemContent

    data class Folder(val folderId: Long) : HomeItemContent

    /** A bound AppWidget; [provider] is the flattened provider ComponentName (kept for restore). */
    data class Widget(val appWidgetId: Int, val provider: String) : HomeItemContent

    /** A widget the launcher draws itself (to-do list, Today, add a to-do). */
    data class LauncherWidget(val config: LauncherWidgetConfig) : HomeItemContent
}

/** The launcher's own widgets, with their default and minimum sizes in cells. */
enum class LauncherWidgetKind(
    val key: String,
    val label: String,
    val description: String,
    val defaultSpanX: Int,
    val defaultSpanY: Int,
    val minSpanX: Int,
    val minSpanY: Int,
    /** WIDGET_KIT (1.20): the group a widget belongs to (pickers and "apply to the group"). */
    val group: WidgetGroup = WidgetGroup.PRODUCTIVITY,
    /** WIDGET_KIT: a widget that came with the 1.20 widget kit. */
    val kit: Boolean = false,
    /** WIDGET_LIBRARY: a widget that came with the 1.27 widget library. */
    val library: Boolean = false,
) {
    TODO_LIST("todo_list", "To-do list", "Your open to-dos. Tick them off or add new ones.", 4, 2, 2, 2),
    TODAY("today", "Today", "What's on your plan now and next, and what's due today.", 4, 2, 2, 1),
    QUICK_ADD("todo_add", "Add a to-do", "A bar that adds a to-do with one tap.", 4, 1, 2, 1),

    // TECH_UI (1.15): dashboard widgets, live while the home screen is on screen.
    SYSTEM_STATUS("system_status", "System status", "CPU, memory, battery and storage, live.", 4, 2, 4, 1, WidgetGroup.SYSTEM),
    AI_STATUS("ai_status", "AI status", "Whether the model is loaded, which one, and how fast its last reply was.", 4, 1, 3, 1, WidgetGroup.AI),
    DEVICE_HEALTH("device_health", "Device health", "Temperature, storage, memory and battery, with what to look at.", 4, 2, 3, 2, WidgetGroup.SYSTEM),

    // DAILY_ROUTINE (1.16)
    DAY_ROUTINE("day_routine", "Daily routine", "Today's steps: what's now and next, ticked off right here.", 4, 2, 2, 1),

    // WIDGET_KIT (1.20)
    CLOCK("clock", "Clock", "The time and date, with your next alarm or reminder.", 4, 1, 2, 1, WidgetGroup.DAILY, kit = true),
    BATTERY("battery", "Battery", "Charge, charging, temperature and battery health, live.", 2, 1, 2, 1, WidgetGroup.SYSTEM, kit = true),
    ASK_AI("ask_ai", "Ask AI", "Ask the assistant something, or tap a suggested question.", 4, 1, 3, 1, WidgetGroup.AI, kit = true),
    UP_NEXT("up_next", "Up next", "Your routine's step, the next plan block, alarm and to-dos in one list.", 4, 2, 2, 1, kit = true),

    // WIDGET_LIBRARY (1.27)
    DATE("date", "Date", "Today as a calendar page; bigger sizes show the month.", 2, 2, 1, 1, WidgetGroup.DAILY, library = true),
    APPS("apps", "Apps", "Your favourite, most used or recent apps, one tap away.", 4, 1, 2, 1, WidgetGroup.DAILY, library = true),
    QUICK_ACTIONS("quick_actions", "Quick actions", "Internet, Bluetooth, sound, display and more: Android's own panels, one tap away.", 4, 1, 2, 1, WidgetGroup.SYSTEM, library = true),
    SEARCH("search", "Search", "A search bar for apps, contacts, settings, to-dos and files.", 4, 1, 2, 1, WidgetGroup.DAILY, library = true),
    ;

    /** TECH_UI: a dashboard widget (reads the phone's live state). */
    val dashboard: Boolean get() = this == SYSTEM_STATUS || this == AI_STATUS || this == DEVICE_HEALTH

    /** Widgets that need the live system readings (taken only while one shows). */
    val readsSystem: Boolean get() = this == SYSTEM_STATUS || this == DEVICE_HEALTH || this == BATTERY

    companion object {
        fun fromKey(key: String?): LauncherWidgetKind? = entries.firstOrNull { it.key == key }
    }
}

/** WIDGET_KIT (1.20): the groups of launcher widgets. */
enum class WidgetGroup(val label: String) {
    PRODUCTIVITY("Productivity"),
    AI("AI"),
    SYSTEM("System"),
    DAILY("Daily"),
}

/**
 * WIDGET_KIT (1.20): how much a widget shows. [AUTO] follows the space it has; the others are a
 * choice, which still steps down when the widget is too small for it ([rank] orders them).
 */
enum class WidgetDensity(val label: String, val description: String) {
    AUTO("Auto", "Follows the widget's size"),
    MINIMAL("Minimal", "One line: the one thing that matters"),
    COMPACT("Compact", "The essentials, no title"),
    STANDARD("Standard", "Title and the usual details"),
    EXPANDED("Expanded", "Everything there is room for"),
    ;

    val rank: Int get() = ordinal
}

/** WIDGET_KIT: a line around the widget. */
enum class WidgetBorder(val label: String) {
    NONE("None"),
    HAIRLINE("Hairline"),
    ACCENT("Accent"),
}

/** WIDGET_KIT: room around and inside the widget. [outerDp] is the gap to the cell's edge, [innerDp] extra space inside. */
enum class WidgetPadding(val label: String, val outerDp: Int, val innerDp: Int) {
    TIGHT("Tight", 0, 0),
    NORMAL("Normal", 4, 0),
    ROOMY("Roomy", 4, 8),
}

/** WIDGET_KIT: the size of the widget's text. */
enum class WidgetTextSize(val label: String, val scale: Float) {
    SMALL("Small", 0.9f),
    NORMAL("Normal", 1f),
    LARGE("Large", 1.15f),
}

/** WIDGET_STYLES (1.17): the corners of a launcher widget. */
enum class WidgetShape(val label: String, val cornerDp: Int) {
    ROUNDED("Rounded", 24),
    SOFT("Slightly rounded", 10),
    SQUARE("Square", 0),
}

/** WIDGET_STYLES: what is drawn behind a launcher widget. */
enum class WidgetBackground(val label: String) {
    /** The theme's surface (as before 1.17). */
    THEME("Theme"),
    /** Frosted: a light veil and a fine edge over the wallpaper. */
    GLASS("Glass"),
    /** A colour the user picks, at an opacity they pick. */
    COLOR("Colour"),
    /** Nothing: the text sits on the wallpaper. */
    TRANSPARENT("None"),
}

/**
 * WIDGET_STYLES: one widget's look. [color] is RGB (0xRRGGBB); [opacity] is 10..100 (COLOR only).
 * WIDGET_KIT (1.20) adds the density, border, padding, text size, an accent (RGB, null = the
 * theme's) and what to show.
 */
data class WidgetStyle(
    val shape: WidgetShape = WidgetShape.ROUNDED,
    val background: WidgetBackground = WidgetBackground.THEME,
    val color: Int = DEFAULT_COLOR,
    val opacity: Int = 90,
    val density: WidgetDensity = WidgetDensity.AUTO,
    val border: WidgetBorder = WidgetBorder.NONE,
    val padding: WidgetPadding = WidgetPadding.NORMAL,
    val textSize: WidgetTextSize = WidgetTextSize.NORMAL,
    val accent: Int? = null,
    val showTitle: Boolean = true,
    val showIcons: Boolean = true,
    val showGraphs: Boolean = true,
) {
    val isDefault: Boolean get() = this == WidgetStyle()

    /** "s=SQUARE,b=COLOR,c=1F2933,o=80,d=COMPACT,h=0" (only what differs from the default). */
    fun encode(): String = buildList {
        if (shape != WidgetShape.ROUNDED) add("s=${shape.name}")
        if (background != WidgetBackground.THEME) add("b=${background.name}")
        if (background == WidgetBackground.COLOR) {
            add("c=%06X".format(java.util.Locale.ROOT, color and 0xFFFFFF))
            add("o=${opacity.coerceIn(MIN_OPACITY, 100)}")
        }
        if (density != WidgetDensity.AUTO) add("d=${density.name}")
        if (border != WidgetBorder.NONE) add("e=${border.name}")
        if (padding != WidgetPadding.NORMAL) add("p=${padding.name}")
        if (textSize != WidgetTextSize.NORMAL) add("t=${textSize.name}")
        accent?.let { add("a=%06X".format(java.util.Locale.ROOT, it and 0xFFFFFF)) }
        if (!showTitle) add("h=0")
        if (!showIcons) add("i=0")
        if (!showGraphs) add("g=0")
    }.joinToString(",")

    companion object {
        const val DEFAULT_COLOR = 0x1F2933
        const val MIN_OPACITY = 10

        /** Unknown or broken parts fall back to the default, never fail. */
        fun decode(text: String): WidgetStyle {
            var style = WidgetStyle()
            text.split(',').forEach { part ->
                val key = part.substringBefore('=').trim()
                val value = part.substringAfter('=', "").trim()
                style = when (key) {
                    "s" -> WidgetShape.entries.firstOrNull { it.name == value }?.let { style.copy(shape = it) } ?: style
                    "b" -> WidgetBackground.entries.firstOrNull { it.name == value }?.let { style.copy(background = it) } ?: style
                    "c" -> value.toIntOrNull(16)?.takeIf { it in 0..0xFFFFFF }?.let { style.copy(color = it) } ?: style
                    "o" -> value.toIntOrNull()?.let { style.copy(opacity = it.coerceIn(MIN_OPACITY, 100)) } ?: style
                    "d" -> WidgetDensity.entries.firstOrNull { it.name == value }?.let { style.copy(density = it) } ?: style
                    "e" -> WidgetBorder.entries.firstOrNull { it.name == value }?.let { style.copy(border = it) } ?: style
                    "p" -> WidgetPadding.entries.firstOrNull { it.name == value }?.let { style.copy(padding = it) } ?: style
                    "t" -> WidgetTextSize.entries.firstOrNull { it.name == value }?.let { style.copy(textSize = it) } ?: style
                    "a" -> value.toIntOrNull(16)?.takeIf { it in 0..0xFFFFFF }?.let { style.copy(accent = it) } ?: style
                    "h" -> style.copy(showTitle = value != "0")
                    "i" -> style.copy(showIcons = value != "0")
                    "g" -> style.copy(showGraphs = value != "0")
                    else -> style
                }
            }
            return style
        }
    }
}

/**
 * Settings of one launcher widget. [listName] limits a to-do widget to one list (null = all
 * lists); [style] is its look (WIDGET_STYLES). Stored in `home_items.launcherWidget` as "kind",
 * "kind:list name", or with a style "kind~s=SQUARE,b=GLASS:list name" (the style sits before the
 * first ':' so any list name still works).
 */
data class LauncherWidgetConfig(val kind: LauncherWidgetKind, val listName: String? = null, val style: WidgetStyle = WidgetStyle()) {
    fun encode(): String {
        val head = if (style.isDefault) kind.key else "${kind.key}~${style.encode()}"
        return listName?.takeIf { it.isNotBlank() }?.let { "$head:$it" } ?: head
    }

    companion object {
        fun decode(value: String?): LauncherWidgetConfig? {
            if (value.isNullOrBlank()) return null
            val head = value.substringBefore(':')
            val kind = LauncherWidgetKind.fromKey(head.substringBefore('~')) ?: return null
            val style = head.substringAfter('~', "").takeIf { it.isNotBlank() }?.let(WidgetStyle::decode) ?: WidgetStyle()
            return LauncherWidgetConfig(kind, value.substringAfter(':', "").takeIf { it.isNotBlank() }, style)
        }
    }
}

/** Something placed on a home screen page. */
data class HomeItem(
    val id: Long,
    val position: GridPosition,
    val content: HomeItemContent,
)

/** Accent colours a custom folder can use; the key is what Room stores. */
enum class FolderAccent {
    INDIGO, TEAL, AMBER, ROSE, GREEN, SKY, VIOLET, SLATE;

    val key: String get() = name.lowercase()

    companion object {
        fun fromKey(key: String?): FolderAccent = entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: INDIGO
    }
}

/**
 * A user-made folder: a name, an optional purpose ("apps for my job"), and an ordered list of
 * packages. It can be opened from the drawer, pinned on a home page or placed in the dock.
 *
 * A smart folder has a [rule] and fills itself: its [packageNames] are worked out from the rule
 * (new apps, a category, apps not used lately…) and can't be edited by hand.
 */
data class CustomFolder(
    val id: Long,
    val name: String,
    val description: String?,
    val accent: FolderAccent,
    val sortOrder: Int,
    val packageNames: List<String>,
    /** Slot in the 5-slot dock shared with pinned apps, or null. */
    val dockPosition: Int?,
    val rule: FolderRule? = null,
) {
    val isInDock: Boolean get() = dockPosition != null
    val isSmart: Boolean get() = rule != null

    /** The launcher features a "launcher tools" folder holds (empty for every other folder). */
    val tools: List<LauncherTool> get() = if (rule == FolderRule.LauncherTools) LauncherTool.entries else emptyList()
}

/** A slot of the persistent dock: an app or a folder. */
sealed interface DockEntry {
    val position: Int

    data class App(val app: AppInfo) : DockEntry {
        override val position: Int get() = app.dockPosition ?: 0
    }

    data class Folder(val folder: CustomFolder) : DockEntry {
        override val position: Int get() = folder.dockPosition ?: 0
    }
}

/** An `android.content.pm.ShortcutInfo`, reduced to what the long-press menu shows. */
data class AppShortcut(
    val id: String,
    val packageName: String,
    val shortLabel: String,
    val longLabel: String?,
)

/** The phone's battery, for the line under the home screen clock. */
data class BatteryGlance(val percent: Int, val charging: Boolean)
