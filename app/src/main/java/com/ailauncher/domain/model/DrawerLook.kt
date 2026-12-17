package com.ailauncher.domain.model

import kotlinx.serialization.Serializable

/** DRAWER_STYLES (1.19): how the app drawer presents your apps. */
@Serializable
enum class DrawerStyle(val label: String, val description: String, val grid: Boolean, val defaultColumns: Int) {
    CLASSIC_GRID("Classic grid", "Icons with names, A to Z with letter headings", grid = true, defaultColumns = 4),
    COMPACT_GRID("Compact grid", "More apps per row, smaller icons and names", grid = true, defaultColumns = 5),
    LIST("List", "One app per row, with its category", grid = false, defaultColumns = 1),
    CATEGORY_CARDS("Category cards", "A card for each category and folder, most used apps first", grid = true, defaultColumns = 4),
    SMART("Smart", "Suggested now, recently used and new apps first, then everything", grid = true, defaultColumns = 4),
    MINIMAL_TEXT("Minimal text", "Names only, large and calm, no icons", grid = false, defaultColumns = 1),
    ;

    /** Styles that show the A–Z, AI Smart and Folders tabs (cards and Smart arrange everything themselves). */
    val hasTabs: Boolean get() = this != CATEGORY_CARDS && this != SMART

    /** Styles with a column count the user can change. */
    val hasColumns: Boolean get() = this == CLASSIC_GRID || this == COMPACT_GRID || this == SMART
}

/** DRAWER_STYLES: the order of apps in the A–Z view. */
@Serializable
enum class DrawerSort(val label: String) {
    NAME("A to Z"),
    MOST_USED("Most used"),
    RECENTLY_USED("Recently used"),
    NEWEST("Newest"),
}

/** DRAWER_STYLES (1.22): how heavy app names are in the drawer; [THEME] keeps the theme's own. */
@Serializable
enum class DrawerLabelWeight(val label: String) {
    THEME("Theme's"),
    REGULAR("Regular"),
    MEDIUM("Medium"),
    BOLD("Bold"),
}

/** DRAWER_STYLES (1.22): how the drawer appears: sliding up with the finger, or fading in place. */
@Serializable
enum class DrawerOpening(val label: String) {
    SLIDE("Slide up"),
    FADE("Fade in"),

    /** MOTION_ENGINE (1.26): the drawer comes forward as the home screen steps back. */
    DEPTH("Depth"),
}

/**
 * DRAWER_STYLES: the drawer's look. [columns] null follows the style's default; [labels] shows
 * names under grid icons; [tabs] shows the A–Z, AI Smart and Folders tabs; [letterIndex] shows
 * the A–Z scroller on the right (only when sorted by name).
 *
 * 1.22: [suggestions] is how many suggested apps the row shows, [labelWeight] how heavy names are,
 * [opacity] the drawer's own background opacity in percent (null follows the theme's panels) and
 * [opening] how it appears. Profiles and settings saved before 1.22 read with the defaults.
 */
@Serializable
data class DrawerLook(
    val style: DrawerStyle = DrawerStyle.CLASSIC_GRID,
    val columns: Int? = null,
    val labels: Boolean = true,
    val sort: DrawerSort = DrawerSort.NAME,
    val tabs: Boolean = true,
    val letterIndex: Boolean = true,
    val suggestions: Int = DEFAULT_SUGGESTIONS,
    val labelWeight: DrawerLabelWeight = DrawerLabelWeight.THEME,
    val opacity: Int? = null,
    val opening: DrawerOpening = DrawerOpening.SLIDE,
) {
    val gridColumns: Int get() = (columns ?: style.defaultColumns).coerceIn(MIN_COLUMNS, MAX_COLUMNS)

    /** Whether the tab row shows: only for styles that have tabs, and only if the user wants them. */
    val showsTabs: Boolean get() = style.hasTabs && tabs

    /** The A–Z scroller only makes sense for name order. */
    val showsLetterIndex: Boolean get() = letterIndex && sort == DrawerSort.NAME

    /** The legacy two-way layout this look matches (kept in step for older code paths and profiles). */
    val layout: DrawerLayout get() = if (style.grid) DrawerLayout.GRID else DrawerLayout.LIST

    fun cleaned(): DrawerLook = copy(
        columns = columns?.coerceIn(MIN_COLUMNS, MAX_COLUMNS),
        suggestions = suggestions.coerceIn(MIN_SUGGESTIONS, MAX_SUGGESTIONS),
        opacity = opacity?.coerceIn(MIN_OPACITY, 100),
    )

    /** The suggested apps to show, kept in range. */
    val suggestionCount: Int get() = suggestions.coerceIn(MIN_SUGGESTIONS, MAX_SUGGESTIONS)

    /**
     * Whether this look agrees with the older grid-or-list [layout] and four-or-five [columns]. When an
     * older path changed only those (the drawer's grid/list button without DRAWER_STYLES, the columns
     * setting, a profile from before 1.19), they win and the look follows them.
     */
    fun inStepWith(layout: DrawerLayout, columns: Int): Boolean =
        this.layout == layout && (!style.grid || gridColumns.coerceIn(4, 5) == columns.coerceIn(4, 5))

    companion object {
        /** AI_ACTIONS (1.24) lowered it from 3, for "switch the drawer to 2 columns". */
        const val MIN_COLUMNS = 2
        const val MAX_COLUMNS = 6
        const val DEFAULT_SUGGESTIONS = 5
        const val MIN_SUGGESTIONS = 3
        const val MAX_SUGGESTIONS = 6

        /** Below this the names stop being readable over a busy home screen. */
        const val MIN_OPACITY = 55
        val OPACITY_CHOICES = listOf(100, 85, 70, MIN_OPACITY)

        /** The look of a drawer set up before 1.19: grid or list, four or five columns. */
        fun legacy(layout: DrawerLayout, columns: Int): DrawerLook = when (layout) {
            DrawerLayout.GRID -> DrawerLook(DrawerStyle.CLASSIC_GRID, columns = columns.takeIf { it != DrawerStyle.CLASSIC_GRID.defaultColumns })
            DrawerLayout.LIST -> DrawerLook(DrawerStyle.LIST)
        }
    }
}
