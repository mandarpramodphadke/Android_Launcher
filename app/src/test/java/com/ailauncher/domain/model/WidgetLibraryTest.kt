package com.ailauncher.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

/** WIDGET_LIBRARY (1.27): the Apps widget's sources, the quick actions and the Date widget's month. */
class WidgetLibraryTest {

    private fun app(label: String, launches: Int = 0, launched: Long = 0, dock: Int? = null, hidden: Boolean = false) = AppInfo(
        componentKey = "pkg.$label/.Main",
        packageName = "com.example.${label.lowercase()}",
        activityName = ".Main",
        systemLabel = label,
        customLabel = null,
        category = null,
        categorySource = null,
        isHidden = hidden,
        dockPosition = dock,
        launchCount = launches,
        lastLaunchedAt = launched,
        isSystemApp = false,
        installedAt = 0,
        updatedAt = 0,
    )

    private val phone = app("Phone", launches = 40, launched = 100, dock = 0)
    private val chat = app("Chat", launches = 90, launched = 300, dock = 2)
    private val maps = app("Maps", launches = 12, launched = 900)
    private val notes = app("Notes")
    private val secret = app("Secret", launches = 500, launched = 999, dock = 1, hidden = true)
    private val all = listOf(maps, notes, secret, chat, phone)

    @Test
    fun eachSourcePicksItsAppsInItsOrderWithoutHiddenOnes() {
        assertThat(WidgetLibrary.apps(AppsSource.FAVOURITES, all)).containsExactly(phone, chat).inOrder()
        assertThat(WidgetLibrary.apps(AppsSource.FREQUENT, all)).containsExactly(chat, phone, maps).inOrder()
        assertThat(WidgetLibrary.apps(AppsSource.RECENT, all)).containsExactly(maps, chat, phone).inOrder()
        assertThat(WidgetLibrary.apps(AppsSource.FREQUENT, all, max = 2)).containsExactly(chat, phone).inOrder()
    }

    @Test
    fun anEmptyDockFallsBackToTheMostUsed() {
        val undocked = listOf(maps.copy(dockPosition = null), chat.copy(dockPosition = null), notes)
        assertThat(WidgetLibrary.apps(AppsSource.FAVOURITES, undocked)).containsExactly(chat.copy(dockPosition = null), maps).inOrder()
        assertThat(WidgetLibrary.apps(AppsSource.RECENT, listOf(notes))).isEmpty()
    }

    @Test
    fun theSourceIsReadFromTheWidgetsOption() {
        assertThat(AppsSource.fromKey(null)).isEqualTo(AppsSource.FAVOURITES)
        assertThat(AppsSource.fromKey("RECENT")).isEqualTo(AppsSource.RECENT)
        assertThat(AppsSource.fromKey("frequent")).isEqualTo(AppsSource.FREQUENT)
        assertThat(AppsSource.fromKey("Shopping")).isEqualTo(AppsSource.FAVOURITES)
    }

    @Test
    fun quickActionsAreAndroidsPanelsAndTheWallpaperPicker() {
        assertThat(WidgetLibrary.QUICK_ACTIONS).containsNoDuplicates()
        // Editors of the launcher itself stay in the Command Center.
        assertThat(WidgetLibrary.QUICK_ACTIONS).containsNoneOf(CommandCenter.Shortcut.THEME, CommandCenter.Shortcut.CLOCK)
        assertThat(WidgetLibrary.QUICK_ACTIONS.first()).isEqualTo(CommandCenter.Shortcut.INTERNET)
    }

    @Test
    fun theMonthStartsOnTheChosenDayAndCoversEveryDay() {
        // November 2026 starts on a Sunday and has 30 days.
        val monday = WidgetLibrary.month(LocalDate.of(2026, 11, 24), DayOfWeek.MONDAY)
        assertThat(monday.first()).containsExactly(null, null, null, null, null, null, 1).inOrder()
        assertThat(monday.flatten().filterNotNull()).isEqualTo((1..30).toList())
        assertThat(monday.all { it.size == 7 }).isTrue()
        assertThat(monday).hasSize(6)
        val sunday = WidgetLibrary.month(LocalDate.of(2026, 11, 1), DayOfWeek.SUNDAY)
        assertThat(sunday.first().first()).isEqualTo(1)
        assertThat(sunday).hasSize(5)
        // February 2026 starts on a Sunday too: exactly four weeks from Sunday.
        assertThat(WidgetLibrary.month(LocalDate.of(2026, 2, 10), DayOfWeek.SUNDAY)).hasSize(4)
    }

    @Test
    fun theNewWidgetsAreTheLibrarysAndFitTheirMinimums() {
        val library = LauncherWidgetKind.entries.filter { it.library }
        assertThat(library).containsExactly(LauncherWidgetKind.DATE, LauncherWidgetKind.APPS, LauncherWidgetKind.QUICK_ACTIONS, LauncherWidgetKind.SEARCH)
        library.forEach {
            assertThat(it.kit).isFalse()
            assertThat(it.defaultSpanX).isAtLeast(it.minSpanX)
            assertThat(it.defaultSpanY).isAtLeast(it.minSpanY)
            assertThat(LauncherWidgetKind.fromKey(it.key)).isEqualTo(it)
        }
        assertThat(LauncherWidgetConfig.decode(LauncherWidgetConfig(LauncherWidgetKind.APPS, "recent").encode()))
            .isEqualTo(LauncherWidgetConfig(LauncherWidgetKind.APPS, "recent"))
    }
}
