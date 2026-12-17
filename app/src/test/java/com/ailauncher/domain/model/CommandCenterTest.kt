package com.ailauncher.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** COMMAND_CENTER (1.26): the apps, battery line and shortcuts the panel shows. */
class CommandCenterTest {

    private fun app(label: String, launched: Long = 0, hidden: Boolean = false, aliases: List<String> = emptyList()) = AppInfo(
        componentKey = "pkg.$label/.Main",
        packageName = "com.example.${label.lowercase()}",
        activityName = ".Main",
        systemLabel = label,
        customLabel = null,
        category = null,
        categorySource = null,
        isHidden = hidden,
        dockPosition = null,
        launchCount = 0,
        lastLaunchedAt = launched,
        isSystemApp = false,
        installedAt = 0,
        updatedAt = 0,
        aliases = aliases,
    )

    private val maps = app("Maps", launched = 30)
    private val mail = app("Mail", launched = 50)
    private val camera = app("Camera", launched = 10)
    private val notes = app("Notes")
    private val secret = app("Secret", launched = 90, hidden = true)
    private val all = listOf(maps, mail, camera, notes, secret)

    @Test
    fun favouritesAreTheDockWithoutHiddenOrRepeatedApps() {
        val dock = listOf(mail, secret, maps, mail) + List(6) { app("Dock$it") }
        val favourites = CommandCenter.favourites(dock)
        assertThat(favourites.first()).isEqualTo(mail)
        assertThat(favourites).doesNotContain(secret)
        assertThat(favourites.count { it == mail }).isEqualTo(1)
        assertThat(favourites).hasSize(CommandCenter.MAX_FAVOURITES)
    }

    @Test
    fun recentsAreLatestFirstAndLeaveOutFavourites() {
        assertThat(CommandCenter.recents(all, favourites = listOf(mail))).containsExactly(maps, camera).inOrder()
        // Never opened from the launcher, or hidden: not recent.
        assertThat(CommandCenter.recents(all, emptyList())).containsNoneOf(notes, secret)
        val many = List(9) { app("App$it", launched = it + 1L) }
        assertThat(CommandCenter.recents(many, emptyList())).hasSize(CommandCenter.MAX_RECENTS)
    }

    @Test
    fun typingFindsAppsByNameAliasAndTypo() {
        assertThat(CommandCenter.matches("map", all).first()).isEqualTo(maps)
        assertThat(CommandCenter.matches("camra", all)).contains(camera)
        val withAlias = all + app("Gmail", aliases = listOf("inbox"))
        assertThat(CommandCenter.matches("inbox", withAlias).map { it.label }).contains("Gmail")
        assertThat(CommandCenter.matches("secret", all)).isEmpty()
        assertThat(CommandCenter.matches("  ", all)).isEmpty()
    }

    @Test
    fun batteryLineSaysWhenCharging() {
        assertThat(CommandCenter.batteryText(BatteryGlance(82, charging = false))).isEqualTo("82%")
        assertThat(CommandCenter.batteryText(BatteryGlance(40, charging = true))).isEqualTo("40% · Charging")
        assertThat(CommandCenter.batteryText(null)).isNull()
    }

    @Test
    fun shortcutsOpenAndroidPanelsAndTheLaunchersEditors() {
        assertThat(CommandCenter.shortcuts(themeEditor = true)).hasSize(CommandCenter.Shortcut.entries.size)
        assertThat(CommandCenter.shortcuts(themeEditor = false)).doesNotContain(CommandCenter.Shortcut.THEME)
        assertThat(CommandCenter.shortcuts(themeEditor = false)).containsAtLeast(
            CommandCenter.Shortcut.INTERNET, CommandCenter.Shortcut.BLUETOOTH, CommandCenter.Shortcut.DISPLAY,
            CommandCenter.Shortcut.BATTERY, CommandCenter.Shortcut.SOUND, CommandCenter.Shortcut.WALLPAPER, CommandCenter.Shortcut.CLOCK,
        )
    }
}
