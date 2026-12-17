package com.ailauncher.domain.search

import com.ailauncher.domain.model.AppCategory
import com.ailauncher.domain.model.AppInfo
import kotlin.math.ln
import kotlin.math.roundToInt

/** One app that matches a request, with its score and the reasons, as the result card shows them. */
data class AppMatch(
    val app: AppInfo,
    /** How well the words match (FuzzyMatcher's scale; 1000 = the exact name). */
    val textScore: Int,
    /** [textScore] plus the small boosts from use and the dock; only orders the list. */
    val score: Int,
    val reasons: List<String>,
) {
    val exact: Boolean get() = textScore >= FuzzyMatcher.EXACT
}

/** What a request that changes something should act on. */
sealed interface AppPick {
    data class One(val match: AppMatch) : AppPick

    /** Two apps match equally well and neither is the exact name: the user picks. */
    data class Ambiguous(val matches: List<AppMatch>) : AppPick

    /** Nothing matches well enough; [near] are the closest, if any. */
    data class NotFound(val near: List<AppMatch>) : AppPick
}

/**
 * AI_ACTIONS (1.24): ranks installed apps for a request, transparently.
 *
 * - The words decide first: an exact name or alias always comes first, whatever was used more.
 * - Use breaks ties and orders near matches: a little for being in the dock, for how often the app
 *   is opened (log-scaled) and for being used today. These boosts are small (at most [MAX_BOOST])
 *   so history never lifts a weak match above a better one by more than a typo's worth.
 * - Kinds of app ("a music app", "my banking app") match the app's category.
 * - Acting needs a confident match (FuzzyMatcher.CONFIDENT_MATCH on the words alone); two equally
 *   good non-exact matches that use doesn't tell apart ask the user instead of guessing.
 */
object AppResolver {
    const val MAX_BOOST = 90

    /** Names this close are equally good ("Notes Pro" and "Notes Lite" for "notes"). */
    private const val TIE_MARGIN = 15
    private const val DOCK_BOOST = 30
    private const val TODAY_BOOST = 20
    private const val USE_BOOST_PER_LOG = 8
    private const val MAX_USE_BOOST = 40

    /** A category match scores as a fair, not a confident, word match. */
    const val CATEGORY_SCORE = 520
    private const val DAY_MILLIS = 24 * 60 * 60 * 1000L

    fun rank(query: String, apps: List<AppInfo>, now: Long, limit: Int = 5): List<AppMatch> {
        val wanted = cleanQuery(query)
        if (wanted.isEmpty()) return emptyList()
        val q = FuzzyMatcher.normalize(wanted)
        val category = categoryFor(q)
        return apps.asSequence()
            .filter { !it.isHidden }
            .distinctBy { it.componentKey }
            .mapNotNull { app -> match(q, category, app, now) }
            .sortedWith(compareByDescending<AppMatch> { it.exact }.thenByDescending { it.score }.thenBy { it.app.label.lowercase() })
            .take(limit)
            .toList()
    }

    /** The app a request that changes something should act on (see the class notes). */
    fun pick(query: String, apps: List<AppInfo>, now: Long): AppPick {
        val ranked = rank(query, apps, now, limit = 5)
        val best = ranked.firstOrNull { it.textScore >= FuzzyMatcher.CONFIDENT_MATCH } ?: return AppPick.NotFound(ranked.take(3))
        if (best.exact) return AppPick.One(best)
        val tied = ranked.filter { it !== best && best.textScore - it.textScore <= TIE_MARGIN && it.app.packageName != best.app.packageName }
        return if (tied.isEmpty() || best.score - tied.first().score >= DOCK_BOOST) AppPick.One(best) else AppPick.Ambiguous(listOf(best) + tied.take(2))
    }

    private fun match(q: String, category: AppCategory?, app: AppInfo, now: Long): AppMatch? {
        val names = buildList {
            add(app.label to null)
            if (app.systemLabel != app.label) add(app.systemLabel to null)
            app.aliases.forEach { add(it to "your name for it") }
        }
        var text = FuzzyMatcher.NO_MATCH
        var why: String? = null
        for ((name, note) in names) {
            val s = FuzzyMatcher.score(q, FuzzyMatcher.normalize(name))
            if (s > text) {
                text = s
                why = note ?: wordReason(s)
            }
        }
        if (category != null && app.category == category && text < CATEGORY_SCORE) {
            text = CATEGORY_SCORE
            why = "a ${category.displayName.lowercase()} app"
        }
        if (text == FuzzyMatcher.NO_MATCH) return null
        val reasons = mutableListOf(why ?: "close to the name")
        var boost = 0
        if (app.isInDock) {
            boost += DOCK_BOOST
            reasons += "in your dock"
        }
        if (app.launchCount > 0) {
            boost += (ln(app.launchCount.toDouble() + 1) * USE_BOOST_PER_LOG).roundToInt().coerceAtMost(MAX_USE_BOOST)
            reasons += if (app.launchCount == 1) "opened once" else "opened ${app.launchCount} times"
        }
        val last = app.lastLaunchedAt
        if (last > 0 && now - last in 0 until DAY_MILLIS) {
            boost += TODAY_BOOST
            reasons += "used today"
        }
        return AppMatch(app, text, text + boost.coerceAtMost(MAX_BOOST), reasons)
    }

    private fun wordReason(score: Int): String = when {
        score >= FuzzyMatcher.EXACT -> "exact name"
        score >= 800 -> "name starts with it"
        score >= 750 -> "initials match"
        score >= 600 -> "name contains it"
        else -> "close spelling"
    }

    /** "the Spotify app", "my bank app" → "spotify", "bank". */
    fun cleanQuery(query: String): String = query.trim()
        .replace(LEADING, "")
        .replace(TRAILING, "")
        .trim()

    /** The category a kind-of-app request names ("music", "banking", "maps"), if any. */
    fun categoryFor(normalizedQuery: String): AppCategory? {
        val words = normalizedQuery.split(' ').filter { it.isNotEmpty() }
        if (words.isEmpty() || words.size > 3) return null
        return CATEGORY_WORDS.entries.firstOrNull { (word, _) -> words.any { it == word } }?.value
    }

    private val LEADING = Regex("^(?:(?:the|my|a|an)\\s+)+", RegexOption.IGNORE_CASE)
    private val TRAILING = Regex("\\s+(?:app|application)$", RegexOption.IGNORE_CASE)

    private val CATEGORY_WORDS: Map<String, AppCategory> = linkedMapOf(
        "music" to AppCategory.MEDIA, "songs" to AppCategory.MEDIA, "podcast" to AppCategory.MEDIA, "podcasts" to AppCategory.MEDIA,
        "video" to AppCategory.MEDIA, "videos" to AppCategory.MEDIA, "streaming" to AppCategory.MEDIA, "movies" to AppCategory.MEDIA,
        "camera" to AppCategory.PHOTOGRAPHY, "photo" to AppCategory.PHOTOGRAPHY, "photos" to AppCategory.PHOTOGRAPHY, "gallery" to AppCategory.PHOTOGRAPHY,
        "bank" to AppCategory.FINANCE, "banking" to AppCategory.FINANCE, "payment" to AppCategory.FINANCE, "payments" to AppCategory.FINANCE,
        "upi" to AppCategory.FINANCE, "wallet" to AppCategory.FINANCE, "finance" to AppCategory.FINANCE,
        "chat" to AppCategory.COMMUNICATION, "messaging" to AppCategory.COMMUNICATION, "messenger" to AppCategory.COMMUNICATION,
        "sms" to AppCategory.COMMUNICATION, "phone" to AppCategory.COMMUNICATION, "dialer" to AppCategory.COMMUNICATION,
        "social" to AppCategory.SOCIAL,
        "shopping" to AppCategory.SHOPPING, "shop" to AppCategory.SHOPPING, "delivery" to AppCategory.SHOPPING, "food" to AppCategory.SHOPPING,
        "game" to AppCategory.GAMES, "games" to AppCategory.GAMES, "gaming" to AppCategory.GAMES,
        "maps" to AppCategory.TRAVEL, "map" to AppCategory.TRAVEL, "navigation" to AppCategory.TRAVEL, "travel" to AppCategory.TRAVEL, "taxi" to AppCategory.TRAVEL,
        "fitness" to AppCategory.HEALTH, "health" to AppCategory.HEALTH, "workout" to AppCategory.HEALTH, "meditation" to AppCategory.HEALTH,
        "learning" to AppCategory.EDUCATION, "education" to AppCategory.EDUCATION, "dictionary" to AppCategory.EDUCATION,
        "news" to AppCategory.NEWS, "weather" to AppCategory.NEWS, "reading" to AppCategory.NEWS,
        "notes" to AppCategory.PRODUCTIVITY, "email" to AppCategory.PRODUCTIVITY, "mail" to AppCategory.PRODUCTIVITY,
        "office" to AppCategory.PRODUCTIVITY, "productivity" to AppCategory.PRODUCTIVITY, "work" to AppCategory.PRODUCTIVITY,
        "browser" to AppCategory.UTILITIES, "files" to AppCategory.UTILITIES, "calculator" to AppCategory.UTILITIES, "utility" to AppCategory.UTILITIES,
    )
}
