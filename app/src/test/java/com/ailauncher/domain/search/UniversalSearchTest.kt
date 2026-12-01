package com.ailauncher.domain.search

import com.ailauncher.domain.model.AppCategory
import com.ailauncher.domain.model.AppInfo
import com.ailauncher.domain.model.AudioRoute
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.ZoneOffset
import java.time.ZonedDateTime

/** UNIVERSAL_SEARCH: what a query is, how results score and rank, and what is suggested now. */
class UniversalSearchTest {

    @Test
    fun queriesAreClassified() {
        assertThat(QueryClassifier.classify("")).isEqualTo(QueryKind.EMPTY)
        assertThat(QueryClassifier.classify("15% of 2400")).isEqualTo(QueryKind.CALCULATION)
        assertThat(QueryClassifier.classify("5 km in miles")).isEqualTo(QueryKind.CALCULATION)
        assertThat(QueryClassifier.classify("+91 98765 43210")).isEqualTo(QueryKind.PHONE_NUMBER)
        assertThat(QueryClassifier.classify("how do I free up space")).isEqualTo(QueryKind.QUESTION)
        assertThat(QueryClassifier.classify("battery?")).isEqualTo(QueryKind.QUESTION)
        assertThat(QueryClassifier.classify("set an alarm for 7")).isEqualTo(QueryKind.COMMAND)
        assertThat(QueryClassifier.classify("spotify")).isEqualTo(QueryKind.TEXT)
        // One word that starts like a command is still a search.
        assertThat(QueryClassifier.classify("open")).isEqualTo(QueryKind.TEXT)
    }

    @Test
    fun scoringPrefersCloseMatchesAndRecentThings() {
        val now = 1_800_000_000_000L
        val exact = SearchScoring.score("dentist", listOf("Dentist"), nowMillis = now)!!
        val prefix = SearchScoring.score("dent", listOf("Dentist appointment"), nowMillis = now)!!
        val inside = SearchScoring.score("appoint", listOf("Dentist appointment"), nowMillis = now)!!
        assertThat(exact).isGreaterThan(prefix)
        assertThat(prefix).isGreaterThan(inside)
        assertThat(SearchScoring.score("xyz", listOf("Dentist"), nowMillis = now)).isNull()
        // A missed letter still finds it.
        assertThat(SearchScoring.score("dentst", listOf("Dentist"), nowMillis = now)).isNotNull()
        // Something from this week beats the same thing from last month.
        val recent = SearchScoring.score("report", listOf("Quarterly report"), atMillis = now - 86_400_000, nowMillis = now)!!
        val old = SearchScoring.score("report", listOf("Quarterly report"), atMillis = now - 40L * 86_400_000, nowMillis = now)!!
        assertThat(recent).isGreaterThan(old)
        // Long text (a chat message) matches whole words, not letters scattered across it.
        val message = "Sure! Here is a simple three day vegetarian meal plan with breakfast, lunch and dinner for each day of the week."
        assertThat(SearchScoring.score("vegetarian", listOf(message), nowMillis = now)).isNotNull()
        assertThat(SearchScoring.score("vgtrn", listOf(message), nowMillis = now)).isNull()
        assertThat(SearchScoring.snippet(message, "dinner", 40)).contains("dinner")
        assertThat(SearchScoring.snippet(message, "dinner", 40)).startsWith("…")
    }

    private fun hit(kind: SearchKind, title: String, score: Double) = SearchHit(kind, title, title, score = score)

    @Test
    fun rankingKeepsEverySourceVisible() {
        val hits = List(10) { hit(SearchKind.FILE, "file $it", 0.95) } +
            hit(SearchKind.APP, "Files by Google", 0.8) +
            hit(SearchKind.CHAT, "about my files", 0.6) +
            hit(SearchKind.ANSWER, "42", 1.0)
        val all = SearchScoring.rank(hits, SearchFilter.ALL)
        // Ten files don't push the app and the chat out.
        assertThat(all.count { it.kind == SearchKind.FILE }).isEqualTo(4)
        assertThat(all.map { it.kind }).containsAtLeast(SearchKind.APP, SearchKind.CHAT, SearchKind.ANSWER)
        assertThat(all.first().kind).isEqualTo(SearchKind.ANSWER)
        // A filter shows all of its kind (and the instant answer).
        val files = SearchScoring.rank(hits, SearchFilter.FILES)
        assertThat(files.count { it.kind == SearchKind.FILE }).isEqualTo(10)
        assertThat(files.none { it.kind == SearchKind.APP }).isTrue()
        // A phone number puts contacts first.
        val number = listOf(hit(SearchKind.CONTACT, "Asha", 0.6), hit(SearchKind.FILE, "98765.pdf", 0.7))
        assertThat(SearchScoring.rank(number, SearchFilter.ALL, queryKind = QueryKind.PHONE_NUMBER).first().kind).isEqualTo(SearchKind.CONTACT)
    }

    @Test
    fun launcherSettingsAreFoundByWhatPeopleCallThem() {
        assertThat(LauncherSettingsIndex.search("dark mode").first().title).isEqualTo("Theme and colours")
        assertThat(LauncherSettingsIndex.search("routines").first().ref).isEqualTo(LauncherSettingsIndex.ROUTINES)
        assertThat(LauncherSettingsIndex.search("benchmark").first().ref).isEqualTo(LauncherSettingsIndex.MODEL_LAB)
        assertThat(LauncherSettingsIndex.search("qqqq")).isEmpty()
    }

    private fun app(label: String, category: AppCategory, launches: Int = 0) = AppInfo(
        componentKey = "$label/.Main", packageName = "pkg.${label.lowercase()}", activityName = ".Main", systemLabel = label, customLabel = null,
        category = category, categorySource = null, isHidden = false, dockPosition = null, launchCount = launches, lastLaunchedAt = 0, isSystemApp = false,
        installedAt = 0, updatedAt = 0,
    )

    @Test
    fun suggestionsFollowTheMoment() {
        val now = ZonedDateTime.of(2026, 12, 1, 9, 0, 0, 0, ZoneOffset.UTC)
        val apps = listOf(app("Maps", AppCategory.TRAVEL, 10), app("Waze", AppCategory.TRAVEL, 2), app("Spotify", AppCategory.MEDIA, 5), app("Teams", AppCategory.PRODUCTIVITY, 3))
        val car = ContextualSuggestions.hint(SuggestionSignals(now, AudioRoute.CAR))!!
        assertThat(car.reason).isEqualTo("In the car")
        assertThat(ContextualSuggestions.apps(car, apps).map { it.label }).containsExactly("Maps", "Waze", "Spotify").inOrder()
        assertThat(ContextualSuggestions.hint(SuggestionSignals(now, AudioRoute.HEADPHONES))!!.categories).containsExactly(AppCategory.MEDIA)
        assertThat(ContextualSuggestions.hint(SuggestionSignals(now, minutesToNextEvent = 12))!!.reason).isEqualTo("Meeting in 12 min")
        assertThat(ContextualSuggestions.hint(SuggestionSignals(now, batteryPercent = 9))!!.reason).isEqualTo("Battery low")
        assertThat(ContextualSuggestions.hint(SuggestionSignals(now, batteryPercent = 9, charging = true))).isNull()
        assertThat(ContextualSuggestions.hint(SuggestionSignals(now, minutesToNextEvent = 50))).isNull()
        // A routine's suggestion comes first.
        assertThat(ContextualSuggestions.hint(SuggestionSignals(now, AudioRoute.CAR, routineCategory = AppCategory.MEDIA))!!.categories).containsExactly(AppCategory.MEDIA)
        assertThat(ContextualSuggestions.hint(SuggestionSignals(now))).isNull()
    }
}
