package com.ailauncher.domain.model

import com.ailauncher.domain.search.FuzzyMatcher

/**
 * COMMAND_CENTER (1.26): what the Command Center shows, worked out without Android. It lives in
 * the launcher's own window (no overlay permission); its shortcuts open Android's own panels and
 * settings pages, because apps can't switch Wi-Fi or Bluetooth themselves.
 */
object CommandCenter {
    const val MAX_FAVOURITES = 5
    const val MAX_RECENTS = 5
    const val MAX_MATCHES = 5

    enum class Shortcut(val label: String) {
        INTERNET("Internet"),
        BLUETOOTH("Bluetooth"),
        DISPLAY("Display"),
        BATTERY("Battery"),
        SOUND("Sound"),
        WALLPAPER("Wallpaper"),
        CLOCK("Clock style"),
        THEME("Theme"),
    }

    /** The shortcuts this build has ([themeEditor]: the theme editor exists). */
    fun shortcuts(themeEditor: Boolean): List<Shortcut> = Shortcut.entries.filter { it != Shortcut.THEME || themeEditor }

    /** The dock's apps, in the dock's order. */
    fun favourites(dock: List<AppInfo>): List<AppInfo> = dock.filter { !it.isHidden }.distinctBy { it.componentKey }.take(MAX_FAVOURITES)

    /** Apps opened from the launcher, latest first, leaving out [favourites]. */
    fun recents(apps: Collection<AppInfo>, favourites: List<AppInfo>): List<AppInfo> {
        val shown = favourites.mapTo(HashSet()) { it.componentKey }
        return apps.asSequence()
            .filter { !it.isHidden && it.lastLaunchedAt > 0 && it.componentKey !in shown }
            .sortedByDescending { it.lastLaunchedAt }
            .take(MAX_RECENTS)
            .toList()
    }

    /** The names an app is found by: its label, Android's label, the end of its package, your names for it. */
    fun names(app: AppInfo): List<String> = listOf(app.label, app.systemLabel, app.packageName.substringAfterLast('.')) + app.aliases

    /** Apps matching what is typed (names, your names for them, typos), best first. */
    fun matches(query: String, apps: Collection<AppInfo>, names: (AppInfo) -> List<String> = ::names): List<AppInfo> {
        if (query.isBlank()) return emptyList()
        return FuzzyMatcher.rank(query.trim(), apps.filter { !it.isHidden }, names).take(MAX_MATCHES).map { it.first }
    }

    /** "82%", or "82% · Charging"; null when the level isn't known. */
    fun batteryText(battery: BatteryGlance?): String? = battery?.let { if (it.charging) "${it.percent}% · Charging" else "${it.percent}%" }
}
