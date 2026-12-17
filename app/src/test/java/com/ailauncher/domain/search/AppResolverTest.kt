package com.ailauncher.domain.search

import com.ailauncher.domain.model.AppCategory
import com.ailauncher.domain.model.AppInfo
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** AI_ACTIONS (1.24): transparent app ranking — words first, use only breaks ties. */
class AppResolverTest {

    private val now = 1_800_000_000_000L
    private val hour = 3_600_000L

    private fun app(
        label: String,
        category: AppCategory? = null,
        launches: Int = 0,
        lastUsed: Long = 0,
        dock: Int? = null,
        aliases: List<String> = emptyList(),
        hidden: Boolean = false,
    ) = AppInfo(
        componentKey = "pkg.${label.lowercase().replace(' ', '_')}/.Main", packageName = "pkg.${label.lowercase().replace(' ', '_')}", activityName = ".Main",
        systemLabel = label, customLabel = null, category = category, categorySource = null, isHidden = hidden, dockPosition = dock,
        launchCount = launches, lastLaunchedAt = lastUsed, isSystemApp = false, installedAt = 0, updatedAt = 0, aliases = aliases,
    )

    @Test
    fun anExactNameBeatsAnAppUsedFarMore() {
        val apps = listOf(
            app("Spotify Lite", launches = 900, lastUsed = now - hour, dock = 0),
            app("Spotify"),
        )
        val ranked = AppResolver.rank("spotify", apps, now)
        assertThat(ranked.map { it.app.label }).containsExactly("Spotify", "Spotify Lite").inOrder()
        assertThat(ranked[0].exact).isTrue()
        assertThat(ranked[0].reasons).containsExactly("exact name")
        assertThat(ranked[1].reasons).containsExactly("name starts with it", "in your dock", "opened 900 times", "used today").inOrder()
        assertThat((AppResolver.pick("Spotify", apps, now) as AppPick.One).match.app.label).isEqualTo("Spotify")
    }

    @Test
    fun useBreaksATieBetweenEquallyGoodNames() {
        val apps = listOf(app("Photo Editor"), app("Photo Studio", launches = 40))
        val ranked = AppResolver.rank("photo", apps, now)
        assertThat(ranked.map { it.app.label }).containsExactly("Photo Studio", "Photo Editor").inOrder()
        // The boost is small: it orders, it never adds more than MAX_BOOST.
        assertThat(ranked[0].score - ranked[0].textScore).isAtMost(AppResolver.MAX_BOOST)
    }

    @Test
    fun twoEquallyGoodNamesWithoutHistoryAskWhichOne() {
        val apps = listOf(app("Notes Pro"), app("Notes Lite"))
        val pick = AppResolver.pick("notes", apps, now)
        assertThat(pick).isInstanceOf(AppPick.Ambiguous::class.java)
        assertThat((pick as AppPick.Ambiguous).matches.map { it.app.label }).containsExactly("Notes Lite", "Notes Pro")
    }

    @Test
    fun aliasesTyposAndKindsOfApp() {
        val apps = listOf(
            app("WhatsApp", AppCategory.COMMUNICATION, aliases = listOf("chats")),
            app("YouTube Music", AppCategory.MEDIA, launches = 5),
            app("Spotify", AppCategory.MEDIA, launches = 50),
            app("Hidden Music", AppCategory.MEDIA, hidden = true),
        )
        assertThat(AppResolver.rank("chats", apps, now).first().reasons.first()).isEqualTo("your name for it")
        assertThat(AppResolver.rank("spotfy", apps, now).first().app.label).isEqualTo("Spotify")
        // "my music app": the music apps, most used first, never the hidden one.
        val music = AppResolver.rank("my music app", apps, now)
        assertThat(music.map { it.app.label }).containsExactly("YouTube Music", "Spotify").inOrder()
        assertThat(music.last().reasons.first()).isEqualTo("a media app")
        // A kind of app is a list to choose from, not something to act on.
        assertThat(AppResolver.pick("banking", apps, now)).isEqualTo(AppPick.NotFound(emptyList()))
    }

    @Test
    fun nothingCloseIsNotFoundWithTheNearestNames() {
        val apps = listOf(app("Calculator"), app("Calendar"))
        assertThat(AppResolver.pick("zzz", apps, now)).isEqualTo(AppPick.NotFound(emptyList()))
        val near = AppResolver.pick("calx", apps, now)
        assertThat(near).isInstanceOf(AppPick.NotFound::class.java)
        assertThat(AppResolver.cleanQuery("the Spotify app")).isEqualTo("Spotify")
    }
}
