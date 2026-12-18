package com.ailauncher.domain.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/*
 * WIDGET_LIBRARY (1.27): the rules behind the Date, Apps, Quick actions and Search widgets. The
 * Apps widget keeps its source in the widget's option text (where the to-do widgets keep their list).
 */

/** Which apps the Apps widget shows. */
enum class AppsSource(val key: String, val label: String, val description: String) {
    FAVOURITES("favourites", "Favourites", "The apps in your dock"),
    FREQUENT("frequent", "Most used", "The apps you open most from the launcher"),
    RECENT("recent", "Recent", "The apps you opened last, latest first"),
    ;

    companion object {
        /** Favourites unless the option names another source. */
        fun fromKey(key: String?): AppsSource = entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: FAVOURITES
    }
}

object WidgetLibrary {

    const val MAX_APPS = 8

    /**
     * The apps for [source], at most [max], never hidden ones. Favourites follow the dock's order;
     * with an empty dock they fall back to the most used, so the widget is never blank while there
     * are apps to show.
     */
    fun apps(source: AppsSource, apps: Collection<AppInfo>, max: Int = MAX_APPS): List<AppInfo> {
        val visible = apps.filter { !it.isHidden }.distinctBy { it.componentKey }
        val frequent = visible.filter { it.launchCount > 0 }.sortedWith(compareByDescending<AppInfo> { it.launchCount }.thenByDescending { it.lastLaunchedAt }.thenBy { it.label.lowercase() })
        val picked = when (source) {
            AppsSource.FAVOURITES -> visible.filter { it.isInDock }.sortedBy { it.dockPosition }.ifEmpty { frequent }
            AppsSource.FREQUENT -> frequent
            AppsSource.RECENT -> visible.filter { it.lastLaunchedAt > 0 }.sortedByDescending { it.lastLaunchedAt }
        }
        return picked.take(max.coerceAtLeast(0))
    }

    /** The Quick actions widget's buttons: Android's own panels and the wallpaper picker. */
    val QUICK_ACTIONS: List<CommandCenter.Shortcut> = listOf(
        CommandCenter.Shortcut.INTERNET,
        CommandCenter.Shortcut.BLUETOOTH,
        CommandCenter.Shortcut.SOUND,
        CommandCenter.Shortcut.DISPLAY,
        CommandCenter.Shortcut.BATTERY,
        CommandCenter.Shortcut.WALLPAPER,
    )

    /**
     * The month around [today] for the Date widget, as weeks of seven days starting on
     * [firstDay]; days of the next and previous month are null.
     */
    fun month(today: LocalDate, firstDay: DayOfWeek): List<List<Int?>> {
        val first = today.withDayOfMonth(1)
        val start = first.with(TemporalAdjusters.previousOrSame(firstDay))
        val weeks = mutableListOf<List<Int?>>()
        var day = start
        while (day <= today.with(TemporalAdjusters.lastDayOfMonth()) || weeks.isEmpty()) {
            weeks += (0 until 7).map { offset -> day.plusDays(offset.toLong()).takeIf { it.month == today.month }?.dayOfMonth }
            day = day.plusWeeks(1)
        }
        return weeks
    }
}
