package com.ailauncher.domain.home

import com.ailauncher.domain.model.AppInfo
import com.ailauncher.domain.model.CategorySource
import com.ailauncher.domain.model.DrawerSort
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class DrawerArrangementTest {

    private val day = 24L * 60 * 60 * 1000
    private val now = 100 * day

    private fun app(
        name: String,
        launches: Int = 0,
        lastLaunched: Long = 0,
        installed: Long = 0,
        system: Boolean = false,
        activity: String = ".Main",
    ) = AppInfo(
        componentKey = "com.example.$name/$activity",
        packageName = "com.example.$name",
        activityName = activity,
        systemLabel = name.replaceFirstChar { it.uppercase() },
        customLabel = null,
        category = null,
        categorySource = CategorySource.HEURISTIC,
        isHidden = false,
        dockPosition = null,
        launchCount = launches,
        lastLaunchedAt = lastLaunched,
        isSystemApp = system,
        installedAt = installed,
        updatedAt = installed,
    )

    @Test
    fun sortsKeepNameOrderForTies() {
        val byName = listOf(
            app("alpha", launches = 3, lastLaunched = 5, installed = 1),
            app("bravo", launches = 9, lastLaunched = 0, installed = 7),
            app("charlie", launches = 3, lastLaunched = 9, installed = 7),
            app("delta", launches = 0, lastLaunched = 5, installed = 2),
        )
        fun names(sort: DrawerSort) = DrawerArrangement.sorted(byName, sort).map { it.packageName.removePrefix("com.example.") }

        assertThat(names(DrawerSort.NAME)).containsExactly("alpha", "bravo", "charlie", "delta").inOrder()
        assertThat(names(DrawerSort.MOST_USED)).containsExactly("bravo", "alpha", "charlie", "delta").inOrder()
        assertThat(names(DrawerSort.RECENTLY_USED)).containsExactly("charlie", "alpha", "delta", "bravo").inOrder()
        assertThat(names(DrawerSort.NEWEST)).containsExactly("bravo", "charlie", "delta", "alpha").inOrder()
    }

    @Test
    fun recentlyUsedIsTheLastThreeDaysOncePerApp() {
        val apps = listOf(
            app("maps", lastLaunched = now - 2 * day),
            app("mail", lastLaunched = now - 60_000),
            app("old", lastLaunched = now - 4 * day),
            app("never"),
            // Two launchers of one app (e.g. Phone and Contacts): one entry.
            app("mail", lastLaunched = now - 120_000, activity = ".Compose"),
            app("chat", lastLaunched = now - 3_600_000),
        )
        val recent = DrawerArrangement.recentlyUsed(apps, now)
        assertThat(recent.map { it.packageName }).containsExactly("com.example.mail", "com.example.chat", "com.example.maps").inOrder()
        assertThat(recent.first().activityName).isEqualTo(".Main")

        // Suggested apps are not repeated, and the limit holds.
        assertThat(DrawerArrangement.recentlyUsed(apps, now, exclude = setOf("com.example.mail"), limit = 1).map { it.packageName })
            .containsExactly("com.example.chat")
        // A launch "in the future" (a changed clock) doesn't count.
        assertThat(DrawerArrangement.recentlyUsed(listOf(app("x", lastLaunched = now + day)), now)).isEmpty()
    }

    @Test
    fun newAppsAreTheUsersOwnFromThisWeek() {
        val apps = listOf(
            app("game", installed = now - day),
            app("bank", installed = now - 6 * day),
            app("settings", installed = now - day, system = true),
            app("notes", installed = now - 10 * day),
            app("unknown", installed = 0),
        )
        assertThat(DrawerArrangement.newlyInstalled(apps, now).map { it.packageName })
            .containsExactly("com.example.game", "com.example.bank").inOrder()
        assertThat(DrawerArrangement.newlyInstalled(apps, now, exclude = setOf("com.example.game")).map { it.packageName })
            .containsExactly("com.example.bank")
    }

    @Test
    fun aRestoredPhoneShowsNoNewApps() {
        val restored = (1..DrawerArrangement.MAX_NEW_BEFORE_RESTORE + 1).map { app("app$it", installed = now - day) }
        assertThat(DrawerArrangement.newlyInstalled(restored, now)).isEmpty()
        assertThat(DrawerArrangement.newlyInstalled(restored.drop(1), now)).hasSize(DrawerArrangement.SECTION_SIZE)
    }

    @Test
    fun previewLeavesRoomForTheMoreTile() {
        assertThat(DrawerArrangement.preview((1..4).toList(), 4)).isEqualTo(listOf(1, 2, 3, 4) to 0)
        assertThat(DrawerArrangement.preview((1..5).toList(), 4)).isEqualTo(listOf(1, 2, 3) to 2)
        assertThat(DrawerArrangement.preview(emptyList<Int>(), 4)).isEqualTo(emptyList<Int>() to 0)
    }
}
