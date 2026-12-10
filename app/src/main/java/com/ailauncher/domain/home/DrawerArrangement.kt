package com.ailauncher.domain.home

import com.ailauncher.domain.model.AppInfo
import com.ailauncher.domain.model.DrawerSort

/**
 * DRAWER_STYLES (1.19): ordering and sections for the app drawer's styles. Pure, so the rules
 * are unit-tested; the drawer's view model feeds it the apps (already in name order).
 */
object DrawerArrangement {
    /** Apps per Smart section and per category card before "+N". */
    const val SECTION_SIZE = 8
    const val RECENT_WINDOW_MILLIS = 3L * 24 * 60 * 60 * 1000
    const val NEW_WINDOW_MILLIS = 7L * 24 * 60 * 60 * 1000

    /**
     * More "new" apps than this means the phone was just set up or restored, not that the user
     * installed something; the New section then stays hidden.
     */
    const val MAX_NEW_BEFORE_RESTORE = 20

    /** [byName] in [sort] order. The sorts are stable, so ties stay in name order. */
    fun sorted(byName: List<AppInfo>, sort: DrawerSort): List<AppInfo> = when (sort) {
        DrawerSort.NAME -> byName
        DrawerSort.MOST_USED -> byName.sortedByDescending { it.launchCount }
        DrawerSort.RECENTLY_USED -> byName.sortedByDescending { it.lastLaunchedAt }
        DrawerSort.NEWEST -> byName.sortedByDescending { it.installedAt }
    }

    /** Apps opened in the last three days, most recent first, one entry per app, leaving out [exclude] (package names). */
    fun recentlyUsed(apps: List<AppInfo>, nowMillis: Long, exclude: Set<String> = emptySet(), limit: Int = SECTION_SIZE): List<AppInfo> =
        apps.asSequence()
            .filter { it.lastLaunchedAt > 0 && nowMillis - it.lastLaunchedAt in 0..RECENT_WINDOW_MILLIS && it.packageName !in exclude }
            .sortedByDescending { it.lastLaunchedAt }
            .distinctBy { it.packageName }
            .take(limit)
            .toList()

    /**
     * Apps the user installed in the last week (not the phone's own apps), newest first. Empty when
     * more than [MAX_NEW_BEFORE_RESTORE] qualify, because then the phone was set up or restored.
     */
    fun newlyInstalled(apps: List<AppInfo>, nowMillis: Long, exclude: Set<String> = emptySet(), limit: Int = SECTION_SIZE): List<AppInfo> {
        val fresh = apps
            .filter { !it.isSystemApp && it.installedAt > 0 && nowMillis - it.installedAt in 0..NEW_WINDOW_MILLIS }
            .distinctBy { it.packageName }
        if (fresh.size > MAX_NEW_BEFORE_RESTORE) return emptyList()
        return fresh.filter { it.packageName !in exclude }.sortedByDescending { it.installedAt }.take(limit)
    }

    /** The first [max] items, and how many more there are. */
    fun <T> preview(items: List<T>, max: Int = SECTION_SIZE): Pair<List<T>, Int> =
        if (items.size <= max) items to 0 else items.take(max - 1) to items.size - (max - 1)
}
