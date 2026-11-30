package com.ailauncher.domain.memory

import com.ailauncher.domain.model.Memory
import com.ailauncher.domain.model.MemoryCategory
import com.ailauncher.domain.model.MemoryImportance
import java.time.DayOfWeek
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/**
 * AI_CORE (1.12, full version first): contextual memory. Pure, so what is saved, replaced, kept
 * private or shown to the model can be tested. Only the memories relevant to a request go into
 * the prompt, instead of every memory in every prompt.
 */
object MemoryRules {

    private val WORD = Regex("""[\p{L}\p{N}']+""")
    private val NUMBER = Regex("""\d+(?:[.,:]\d+)?""")

    private val STOPWORDS = setOf(
        "the", "a", "an", "my", "me", "i", "is", "are", "was", "were", "that", "this", "it", "to", "of", "on", "in", "at", "and", "or",
        "about", "for", "with", "you", "your", "what", "where", "when", "which", "who", "how", "has", "have", "had", "be", "do", "does", "did",
        "can", "could", "should", "would", "will", "please", "tell", "know", "remember", "again", "there", "here", "so", "just", "also",
        "am", "im", "i'm", "its", "it's", "from", "by", "as", "but", "not", "no", "yes", "any", "some", "one",
    )

    /** Words that mean the same thing for finding a memory ("where did I park?" ↔ "my car is on level 3"). */
    private val SYNONYMS: List<Set<String>> = listOf(
        setOf("park", "parked", "parking", "car", "garage", "level"),
        setOf("birthday", "born", "bday", "anniversary"),
        setOf("wife", "husband", "partner", "spouse"),
        setOf("work", "office", "job", "boss", "colleague", "meeting", "manager", "shift"),
        setOf("eat", "food", "diet", "vegetarian", "vegan", "meal", "recipe", "allergic", "allergy", "dinner", "lunch", "breakfast", "cook"),
        setOf("gym", "workout", "exercise", "run", "running", "fitness"),
        setOf("doctor", "dentist", "appointment", "medicine", "pill", "pills"),
        setOf("kid", "kids", "son", "daughter", "child", "children", "school"),
        setOf("phone", "battery", "charge", "charging", "storage", "wifi", "bluetooth"),
        setOf("music", "song", "songs", "playlist", "spotify"),
    )

    private val SECRET = Regex(
        """\b(?:password|passcode|passphrase|cvv|cvc|otp|one[- ]time (?:code|password)|security code|card number|bank account|account number|seed phrase|recovery phrase)\b""" +
            // A PIN, but not "pin the recipe to my home screen".
            """|\b(?:my|the|bank|atm|sim|card|phone|debit|credit|door)\s+pin\b|\bpin\s*(?:code|number|is\b|:)""",
        RegexOption.IGNORE_CASE,
    )
    private val LONG_DIGITS = Regex("""(?:\d[\s-]?){12,}""")

    /** Passwords, PINs, card and account numbers stay out of memory (and out of prompts). */
    fun isSecret(text: String): Boolean = SECRET.containsMatchIn(text) || LONG_DIGITS.containsMatchIn(text)

    private val CATEGORY_WORDS: List<Pair<MemoryCategory, Regex>> = listOf(
        MemoryCategory.TEMPORARY to Regex("""\b(?:today|tonight|this (?:morning|afternoon|evening|week|weekend)|for now|right now|parked|parking|until tomorrow)\b"""),
        MemoryCategory.WORK to Regex("""\b(?:work|office|job|boss|colleague|manager|meeting|client|shift|desk|team|project)\b"""),
        MemoryCategory.DEVICE to Regex("""\b(?:phone|battery|charger|wi-?fi|bluetooth|storage|screen|headphones|earbuds|sim)\b"""),
        MemoryCategory.APPS to Regex("""\b(?:app|apps|spotify|whatsapp|instagram|youtube|gmail|chrome|maps|telegram|netflix)\b"""),
        MemoryCategory.PRODUCTIVITY to Regex("""\b(?:routine|schedule|morning|habit|focus|plan|planner|to-?do|deadline|remind|wake up|alarm)\b"""),
        MemoryCategory.PERSONAL to Regex("""\b(?:i like|i love|i prefer|i hate|i don'?t like|favou?rite|vegetarian|vegan|allergic|birthday|wife|husband|partner|son|daughter|mom|mum|dad|my name|i am|i'm|born)\b"""),
    )

    fun categorize(text: String): MemoryCategory {
        val t = text.lowercase(Locale.ROOT)
        return CATEGORY_WORDS.firstOrNull { (_, regex) -> regex.containsMatchIn(t) }?.first ?: MemoryCategory.NOTE
    }

    /**
     * When temporary information should be forgotten: "today"/"tonight" at the end of the day,
     * "this week" in seven days, "this weekend" on Monday, a parking spot after a week.
     */
    fun expiresAt(text: String, now: ZonedDateTime): Long? {
        val t = text.lowercase(Locale.ROOT)
        val endOfDay = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
        val at = when {
            Regex("""\b(?:today|tonight|this (?:morning|afternoon|evening)|right now)\b""").containsMatchIn(t) -> endOfDay
            Regex("""\buntil tomorrow\b""").containsMatchIn(t) -> endOfDay.plusDays(1)
            Regex("""\bthis weekend\b""").containsMatchIn(t) -> now.toLocalDate().with(TemporalAdjusters.next(DayOfWeek.MONDAY)).atStartOfDay(now.zone)
            Regex("""\b(?:this week|for now)\b""").containsMatchIn(t) -> endOfDay.plusDays(6)
            Regex("""\b(?:parked|parking)\b""").containsMatchIn(t) -> endOfDay.plusDays(6)
            else -> null
        }
        return at?.toInstant()?.toEpochMilli()
    }

    /** Meaningful words, lightly stemmed ("parked" → "park"), with their synonyms. */
    fun words(text: String, expand: Boolean = true): Set<String> {
        val base = WORD.findAll(text.lowercase(Locale.ROOT))
            .map { it.value.removeSuffix("'s").removeSuffix("’s").trim('\'') }
            // Bare numbers say nothing about the subject ("a 3-day plan" isn't about "level 3").
            .filter { it.length >= 2 && it !in STOPWORDS && !it.all(Char::isDigit) }
            .map(::stem)
            .toSet()
        if (!expand) return base
        return base + SYNONYMS.filter { group -> group.any { stem(it) in base } }.flatten().map(::stem)
    }

    private fun stem(word: String): String = when {
        word.length > 5 && word.endsWith("ing") -> word.dropLast(3)
        word.length > 4 && word.endsWith("ed") -> word.dropLast(2)
        word.length > 3 && word.endsWith("s") && !word.endsWith("ss") -> word.dropLast(1)
        else -> word
    }

    private fun numbers(text: String): Set<String> = NUMBER.findAll(text).map { it.value }.toSet()

    /** An existing memory that says the same thing in other words (same meaningful words). */
    fun duplicateOf(existing: List<Memory>, text: String): Memory? {
        val wanted = words(text, expand = false)
        if (wanted.isEmpty()) return null
        return existing.firstOrNull { m ->
            val have = words(m.text, expand = false)
            val shared = (have intersect wanted).size
            val union = (have union wanted).size
            union > 0 && shared.toDouble() / union >= 0.85 && numbers(m.text) == numbers(text)
        }
    }

    /**
     * An existing memory [text] replaces: about the same thing (two or more meaningful words in
     * common) with different numbers ("my car is on level 3" → "my car is on level 5").
     */
    fun conflictWith(existing: List<Memory>, text: String): Memory? {
        val wanted = words(text, expand = false)
        val newNumbers = numbers(text)
        if (newNumbers.isEmpty()) return null
        return existing.firstOrNull { m ->
            val oldNumbers = numbers(m.text)
            oldNumbers.isNotEmpty() && oldNumbers != newNumbers &&
                (words(m.text, expand = false) intersect wanted).size >= 2
        }
    }

    /** How much [memory] has to do with [request]; 0 when nothing at all. */
    fun relevance(memory: Memory, request: String): Double {
        val shared = (words(memory.text) intersect words(request)).size
        if (shared == 0) return 0.0
        val importance = when (memory.importance) {
            MemoryImportance.HIGH -> 0.5
            MemoryImportance.NORMAL -> 0.0
            MemoryImportance.LOW -> -0.5
        }
        return shared + importance
    }

    /**
     * The memories to give the model for [request]: the "Always" ones (a few), then the most
     * relevant others, newest first among equals, within [maxChars]. "Only when asked" memories
     * need two words in common with the request. Expired ones never go.
     */
    fun select(memories: List<Memory>, request: String, now: Long, max: Int = MAX_IN_PROMPT, maxChars: Int = MAX_PROMPT_CHARS): List<Memory> {
        val live = memories.filterNot { it.expired(now) }
        val always = live.filter { it.importance == MemoryImportance.HIGH }.sortedByDescending { it.updatedAt }.take(MAX_ALWAYS)
        val scored = live.filter { it !in always }
            .map { it to relevance(it, request) }
            .filter { (m, score) -> score >= if (m.importance == MemoryImportance.LOW) 1.5 else 1.0 }
            .sortedWith(compareByDescending<Pair<Memory, Double>> { it.second }.thenByDescending { it.first.updatedAt })
            .map { it.first }
        var used = 0
        return (always + scored).take(max).takeWhile { m ->
            used += m.text.length + 3
            used <= maxChars
        }
    }

    const val MAX_IN_PROMPT = 5
    const val MAX_ALWAYS = 3
    const val MAX_PROMPT_CHARS = 600
}
