package com.ailauncher.domain.ai

import com.ailauncher.domain.dayroutine.DayRoutineRules
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/**
 * ROUTINE_HOLIDAYS (1.38): holidays asked for in chat, worked out on the phone. "tomorrow is a
 * holiday", "mark Friday as a holiday", "add a holiday on 26 January for Republic Day", "I'm on
 * leave from 24 to 28 December", "Diwali holiday on 8 Nov", "take Monday off", "holidays next
 * week"; "remove the holiday on Friday", "tomorrow isn't a holiday"; "show my holidays".
 *
 * Questions ("is 26 January a holiday?") and anything that isn't clearly about the user's own
 * days off are left alone (null), so they reach the model as before. Dates are read the way
 * people plan: without a year, the next one (today included); "12/1" is 12 January (day first).
 */
class HolidayPhrases(private val today: () -> LocalDate = { LocalDate.now() }) {

    /** The holiday request in [input], or null. */
    fun parse(input: String): ToolCommand.ManageRoutine? {
        val text = clean(input)
        if (text.isEmpty() || text.length > MAX_LENGTH || !HOLIDAY_WORD.containsMatchIn(text) && !TAKE_OFF.matches(text)) return null
        if (QUESTION.containsMatchIn(text) && !SHOW.matches(text)) return null
        if (SHOW.matches(text)) return ToolCommand.ManageRoutine(RoutineAction.SHOW_HOLIDAYS)
        NOT_HOLIDAY.matchEntire(text)?.let { m -> return request(RoutineAction.REMOVE_HOLIDAY, m.groupValues[1], needDates = true) }
        REMOVE.matchEntire(text)?.let { m ->
            if (!HOLIDAY_WORD.containsMatchIn(m.groupValues[1])) return null
            // "remove the Diwali holiday" names it; "remove my holiday" alone is the next one.
            return request(RoutineAction.REMOVE_HOLIDAY, m.groupValues[1], needDates = false, allowEmpty = true)
        }
        TAKE_OFF.matchEntire(text)?.let { m -> return request(RoutineAction.ADD_HOLIDAY, m.groupValues[1], needDates = true) }
        IS_HOLIDAY.matchEntire(text)?.let { m ->
            return request(RoutineAction.ADD_HOLIDAY, m.groupValues[1] + " " + m.groupValues[2], needDates = true)
        }
        I_AM_OFF.matchEntire(text)?.let { m -> return request(RoutineAction.ADD_HOLIDAY, m.groupValues[1], needDates = true) }
        ADD.matchEntire(text)?.let { m -> return request(RoutineAction.ADD_HOLIDAY, m.groupValues[1], needDates = true) }
        // "Diwali holiday on 8 Nov", "holiday tomorrow", "holidays from 24 to 28 Dec".
        if (BARE.containsMatchIn(text)) return request(RoutineAction.ADD_HOLIDAY, text, needDates = true)
        return null
    }

    /** The days [text] names (one day or a range), or null. */
    fun dates(text: String): DateSpan? = find(clean(text))?.let { DateSpan(it.start, it.end) }

    private fun request(action: RoutineAction, words: String, needDates: Boolean, allowEmpty: Boolean = false): ToolCommand.ManageRoutine? {
        val found = find(words)
        if (found == null && needDates) return null
        val rest = found?.ranges?.sortedByDescending { it.first }?.fold(words) { s, r -> s.replaceRange(r, " ") } ?: words
        // A second date ("on 24 Dec and 31 Dec"): more than one holiday, left to the model.
        if (found != null && ATOM.findAll(rest).any { day(it.value, today()) != null }) return null
        val name = name(rest) ?: run {
            if (leftover(rest)) return null
            null
        }
        if (found == null && name == null && !allowEmpty) return null
        return ToolCommand.ManageRoutine(action, title = name, holidayStart = found?.start, holidayEnd = found?.end)
    }

    // ---------------------------------------------------------------------------------- dates

    /** The days found and where they were said (to take them out of the name). */
    private data class Found(val start: LocalDate, val end: LocalDate, val ranges: List<IntRange>) {
        constructor(start: LocalDate, end: LocalDate, range: IntRange) : this(start, end, listOf(range))
    }

    /** The first date or range in [text]. */
    private fun find(text: String): Found? {
        val now = today()
        // "24 to 28 December", "December 24-28": one month for both days.
        DAYS_MONTH.find(text)?.let { m ->
            val month = monthOf(m.groupValues[3]) ?: return@let
            return span(m.groupValues[1], m.groupValues[2], month, m.groupValues[4], m.range, now)
        }
        MONTH_DAYS.find(text)?.let { m ->
            val month = monthOf(m.groupValues[1]) ?: return@let
            return span(m.groupValues[2], m.groupValues[3], month, m.groupValues[4], m.range, now)
        }
        WEEKS.find(text)?.let { m -> return week(m.value, m.range, now) }
        val atoms = ATOM.findAll(text).mapNotNull { m -> day(m.value, now)?.let { Triple(m, it, hasYear(m.value)) } }.toList()
        if (atoms.isEmpty()) {
            // "for 3 days": from today.
            return LENGTH.find(text)?.let { m -> length(m)?.let { n -> Found(now, now.plusDays(n - 1), m.range) } }
        }
        val (first, start, _) = atoms[0]
        val second = atoms.getOrNull(1)
        val join = second?.let { JOIN.matchEntire(text.substring(first.range.last + 1, it.first.range.first)) }
        val between = FROM_BEFORE.find(text.substring(0, first.range.first))
        // "and" joins a range only after "between" ("on 24 Dec and 31 Dec" are two days).
        if (second != null && join != null && (join.groupValues[1].lowercase(Locale.ROOT) != "and" || between?.value?.trim()?.lowercase(Locale.ROOT) == "between")) {
            var end = second.second
            if (end.isBefore(start)) {
                end = when {
                    second.third -> end
                    WEEKDAY_ONLY.matches(second.first.value.trim()) -> end.plusWeeks(((start.toEpochDay() - end.toEpochDay()) / 7) + 1)
                    else -> end.plusYears(1)
                }
            }
            if (end.isBefore(start)) return null
            val from = between?.let { first.range.first - it.value.length } ?: first.range.first
            return Found(start, end, from..second.first.range.last)
        }
        // "tomorrow for 3 days", "for a week from Monday".
        val from = between?.let { first.range.first - it.value.length } ?: first.range.first
        LENGTH.find(text)?.let { m ->
            length(m)?.let { n -> return Found(start, start.plusDays(n - 1), listOf(from..first.range.last, m.range)) }
        }
        return Found(start, start, from..first.range.last)
    }

    private fun span(fromDay: String, toDay: String, month: Month, yearText: String, range: IntRange, now: LocalDate): Found? {
        val a = fromDay.toIntOrNull() ?: return null
        val b = toDay.toIntOrNull() ?: return null
        val year = yearText.toIntOrNull()
        fun at(y: Int, d: Int) = runCatching { LocalDate.of(y, month, d) }.getOrNull()
        var end = at(year ?: now.year, b) ?: return null
        if (year == null && end.isBefore(now)) end = at(now.year + 1, b) ?: return null
        val start = at(end.year, a) ?: return null
        return if (start.isAfter(end)) null else Found(start, end, range)
    }

    /** "next week" (Monday to Sunday), "this week" (today to Sunday), "this weekend", "next weekend". */
    private fun week(phrase: String, range: IntRange, now: LocalDate): Found {
        val p = phrase.lowercase(Locale.ROOT)
        val nextMonday = now.with(TemporalAdjusters.next(DayOfWeek.MONDAY))
        val comingSaturday = if (now.dayOfWeek == DayOfWeek.SUNDAY) now else now.with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY))
        return when {
            "weekend" in p && "next" in p -> Found(nextMonday.plusDays(5), nextMonday.plusDays(6), range)
            "weekend" in p -> Found(comingSaturday, now.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)), range)
            "next" in p -> Found(nextMonday, nextMonday.plusDays(6), range)
            else -> Found(now, now.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)), range)
        }
    }

    /** One day: "tomorrow", "Friday", "next Monday", "26 Jan", "January 26th 2027", "2027-01-26", "26/1". */
    private fun day(atom: String, now: LocalDate): LocalDate? {
        val t = LEADING_WEEKDAY.replace(atom.trim().lowercase(Locale.ROOT).removePrefix("on ").trim(), "")
        NUMERIC.matchEntire(t)?.let { m ->
            val d = m.groupValues[1].toInt()
            val mo = m.groupValues[2].toInt()
            val y = m.groupValues[3].takeIf { it.isNotEmpty() }?.toInt()?.let { if (it < 100) 2000 + it else it }
            val date = runCatching { LocalDate.of(y ?: now.year, mo, d) }.getOrNull() ?: return null
            return if (y == null && date.isBefore(now)) date.plusYears(1) else date
        }
        return DateRangeParser.parseDay(t, now, preferFuture = true)
    }

    private fun hasYear(atom: String) = YEAR.containsMatchIn(atom)

    private fun length(m: MatchResult): Long? {
        val n = m.groupValues[1].let { it.toLongOrNull() ?: NUMBERS[it.lowercase(Locale.ROOT)] } ?: return null
        val days = if (m.groupValues[2].lowercase(Locale.ROOT).startsWith("w")) n * 7 else n
        return days.takeIf { it in 1..DayRoutineRules.MAX_HOLIDAY_DAYS.toLong() }
    }

    private fun monthOf(text: String): Month? {
        val t = text.trim().lowercase(Locale.ROOT).removeSuffix(".")
        if (t.length < 3) return null
        return Month.entries.firstOrNull { it.getDisplayName(TextStyle.FULL, Locale.ENGLISH).lowercase(Locale.ROOT).startsWith(t) }
    }

    // ----------------------------------------------------------------------------------- name

    /** The holiday's name in what is left ("for Republic Day", "Diwali", "my family trip"), or null. */
    private fun name(rest: String): String? {
        var s = rest.replace(SPACES, " ").trim()
        s = HOLIDAY_PHRASE.replace(s, " ")
        s = ROUTINE_WORDS.replace(s, " ")
        s = WHOLE_DAY.replace(s, " ")
        val words = s.replace(PUNCTUATION, " ").split(SPACES).filter { it.isNotEmpty() }
        val kept = words.dropWhile { it.lowercase(Locale.ROOT) in FILLER }.dropLastWhile { it.lowercase(Locale.ROOT) in FILLER }
        if (kept.isEmpty() || kept.size > MAX_NAME_WORDS) return null
        if (kept.any { it.lowercase(Locale.ROOT) in NOT_A_NAME }) return null
        val name = kept.joinToString(" ").trim('"', '“', '”', '\'', '‘', '’').take(DayRoutineRules.MAX_NAME).trim()
        return name.takeIf { it.isNotEmpty() }?.replaceFirstChar { it.titlecase(Locale.ROOT) }
    }

    /** Words left that aren't a name: something other than a holiday was asked for. */
    private fun leftover(rest: String): Boolean {
        val s = WHOLE_DAY.replace(ROUTINE_WORDS.replace(HOLIDAY_PHRASE.replace(rest, " "), " "), " ")
        val words = s.replace(PUNCTUATION, " ").split(SPACES).filter { it.isNotEmpty() }.map { it.lowercase(Locale.ROOT) }
        return words.any { it !in FILLER }
    }

    private fun clean(input: String): String {
        var t = input.trim().trimEnd('!', '.').trim().replace(SPACES, " ")
        t = LEAD.replace(t, "")
        t = ASK.replace(t, "")
        t = LEAD.replace(t, "")
        return TAIL.replace(t, "").trim().trimEnd('!', '.', ',').trim()
    }

    private companion object {
        const val MAX_LENGTH = 160
        const val MAX_NAME_WORDS = 5
        val I = setOf(RegexOption.IGNORE_CASE)
        val SPACES = Regex("""\s+""")
        val PUNCTUATION = Regex("""[,;:!?()\[\]]""")

        const val HOLIDAY_NOUN = """(?:holidays?|vacations?|days?\s+off|(?:(?:on|a|my)\s+)leave|leave\s+days?)"""
        val HOLIDAY_WORD = Regex("""\b$HOLIDAY_NOUN\b""", I)
        /** "as a holiday", "a holiday", "my day off", "holidays", "on leave". */
        val HOLIDAY_PHRASE = Regex("""\b(?:as\s+)?(?:an?\s+|my\s+|the\s+|our\s+)?(?:public\s+|bank\s+|national\s+)?$HOLIDAY_NOUN(?:'s)?\b""", I)
        val ROUTINE_WORDS = Regex("""\b(?:(?:to|in|into|on|for|from)\s+)?(?:my\s+|the\s+)?(?:daily\s+)?routine\b""", I)
        val LEAD = Regex("""^(?:(?:please|pls|hey|hi|ok|okay|aura|so|also|and)[,\s]+)+""", I)
        val ASK = Regex(
            """^(?:(?:can|could|would|will)\s+you\s+(?:please\s+)?|(?:kindly|i\s+want\s+to|i'd\s+like\s+to|i\s+would\s+like\s+to|let's|lets|i\s+need\s+to|help\s+me)\s+)""",
            I,
        )
        val TAIL = Regex("""[,\s]+(?:please|pls|thanks|thank\s+you)$""", I)
        val WHOLE_DAY = Regex("""\b(?:the\s+)?(?:whole|full|entire|all)\s+days?\b""", I)

        /** A question that isn't "show my holidays": left to the model. */
        val QUESTION = Regex("""\?\s*$|^(?:is|are|was|were|will|does|do|did|when|what|which|how|why|who|should|can|could)\b""", I)
        val SHOW = Regex(
            """^(?:(?:show|list|see|view|check|open|display|tell)(?:\s+me)?(?:\s+all)?\s+(?:my|the|upcoming|next|coming)\s+(?:upcoming\s+|next\s+|coming\s+)?(?:holidays?|days\s+off|vacations?)(?:\s+(?:in|of|from)\s+(?:my\s+)?(?:daily\s+)?routine)?""" +
                """|(?:what|which|when)(?:'s|\s+is|\s+are)?(?:\s+are)?\s+my\s+(?:upcoming\s+|next\s+|coming\s+)?(?:holidays?|days\s+off|vacations?)""" +
                """|(?:do|have)\s+i\s+(?:have|got)\s+(?:any\s+)?(?:upcoming\s+)?(?:holidays?|days\s+off)(?:\s+(?:coming(?:\s+up)?|soon|planned|saved|in\s+my\s+routine))?""" +
                """|(?:my\s+)?(?:upcoming\s+)?holidays(?:\s+in\s+my\s+routine)?)\s*\??$""",
            I,
        )
        val REMOVE = Regex("""^(?:remove|delete|cancel|clear|drop|undo|unmark|call\s+off)\s+(.+)$""", I)
        /** "tomorrow is not a holiday", "Friday isn't my day off any more". */
        val NOT_HOLIDAY = Regex(
            """^(.+?)\s+(?:is\s+not|isn't|isnt|is\s+no\s+longer|are\s+not|aren't|won't\s+be|will\s+not\s+be)\s+(?:an?\s+|my\s+)?$HOLIDAY_NOUN(?:\s+any\s*more|\s+anymore)?$""",
            I,
        )
        /** "tomorrow is a holiday", "26 Jan is a holiday for Republic Day", "24 to 28 Dec are my holidays". */
        val IS_HOLIDAY = Regex("""^(.+?)(?:\s+(?:is|are|will\s+be)|['’]s)\s+(?:an?\s+|my\s+|our\s+)?(?:public\s+|bank\s+)?$HOLIDAY_NOUN\b(.*)$""", I)
        /** "I'm on holiday from 24 to 28 Dec", "I have a day off tomorrow", "I'll be on leave next week". */
        val I_AM_OFF = Regex(
            """^(?:i\s+am|i'm|im|i\s+will\s+be|i'll\s+be|i\s+have|i've\s+got|i\s+got|i\s+have\s+got|i\s+am\s+taking|i'm\s+taking|i\s+take|we\s+have|we're|we\s+are)\s+(?:on\s+)?(?:an?\s+)?$HOLIDAY_NOUN\b(.*)$""",
            I,
        )
        val ADD = Regex("""^(?:add|mark|set|make|put|save|create|book|plan|schedule|keep|take|enter|note)\s+(.+)$""", I)
        /** "take Friday off", "taking tomorrow off". */
        val TAKE_OFF = Regex("""^(?:take|taking|i'm\s+taking|i\s+am\s+taking|i\s+will\s+take|i'll\s+take)\s+(.+?)\s+off$""", I)
        /** No verb: "holiday tomorrow", "Diwali holiday on 8 Nov". */
        val BARE = Regex("""^(?:(?:my|a|the)\s+)?(?:[a-z][\w'-]*\s+){0,3}$HOLIDAY_NOUN\s+(?:on|from|for|tomorrow|today|next|this|in|between|\d)""", I)

        const val MONTH_NAME = """(?:jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|june?|july?|aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)\.?"""
        const val WEEKDAY = """(?:mon|tue|tues|wed|thu|thur|thurs|fri|sat|sun)(?:day)?"""
        const val ORD = """(?:st|nd|rd|th)?"""
        const val TO = """(?:-|–|to|till|until|through|thru)"""
        val DAYS_MONTH = Regex("""\b(?:from\s+|between\s+)?(\d{1,2})$ORD\s*$TO\s*(\d{1,2})$ORD\s+(?:of\s+)?($MONTH_NAME)(?:,?\s+(\d{4}))?\b""", I)
        val MONTH_DAYS = Regex("""\b(?:from\s+|between\s+)?($MONTH_NAME)\s+(\d{1,2})$ORD\s*$TO\s*(\d{1,2})$ORD(?:,?\s+(\d{4}))?\b""", I)
        val WEEKS = Regex("""\b(?:(?:for|during)\s+)?(?:the\s+)?(?:next|this|coming)\s+(?:week|weekend)\b|\b(?:on\s+|for\s+|over\s+)?the\s+weekend\b|\bthis\s+weekend\b""", I)
        /** One day, longest forms first. */
        val ATOM = Regex(
            """\b(?:on\s+)?(?:""" +
                """\d{4}-\d{1,2}-\d{1,2}""" +
                """|(?:$WEEKDAY,?\s+)?\d{1,2}$ORD\s+(?:of\s+)?$MONTH_NAME(?:,?\s+\d{4})?""" +
                """|(?:$WEEKDAY,?\s+)?$MONTH_NAME\s+\d{1,2}$ORD(?:,?\s+\d{4})?""" +
                """|\d{1,2}/\d{1,2}(?:/\d{2,4})?""" +
                """|(?:the\s+)?day\s+after\s+tomorrow|today|tomorrow|tmrw|yesterday""" +
                """|(?:next|this|last)\s+$WEEKDAY|$WEEKDAY""" +
                """|in\s+\d{1,2}\s+days""" +
                """)\b""",
            I,
        )
        val LEADING_WEEKDAY = Regex("""^$WEEKDAY,?\s+(?=\d|$MONTH_NAME)""", I)
        val NUMERIC = Regex("""^(\d{1,2})/(\d{1,2})(?:/(\d{2,4}))?$""")
        val WEEKDAY_ONLY = Regex("""^(?:on\s+)?(?:next\s+|this\s+)?$WEEKDAY$""", I)
        val YEAR = Regex("""\d{4}""")
        val JOIN = Regex("""^\s*(-|–|to|till|until|through|thru|and)\s*$""", I)
        val FROM_BEFORE = Regex("""(?:from|between)\s+$""", I)
        val LENGTH = Regex("""\bfor\s+(?:the\s+)?(?:next\s+)?(\d{1,2}|an?|one|two|three|four|five|six|seven|ten|fourteen)\s+(days?|weeks?)\b""", I)
        val NUMBERS = mapOf(
            "a" to 1L, "an" to 1L, "one" to 1L, "two" to 2L, "three" to 3L, "four" to 4L, "five" to 5L, "six" to 6L, "seven" to 7L,
            "ten" to 10L, "fourteen" to 14L,
        )

        /** Words that don't make a name. */
        val FILLER = setOf(
            "a", "an", "the", "my", "our", "on", "from", "for", "as", "is", "are", "be", "will", "it", "it's", "its", "this", "that", "of",
            "to", "at", "in", "and", "off", "i", "i'm", "im", "am", "me", "we", "us", "please", "pls", "also", "too", "all", "starting",
            "start", "because", "due", "called", "named", "-", "–", "new", "one", "so", "there", "any", "no", "routine", "schedule",
            "'s", "’s", "s", "till", "until", "through",
        )
        /** Words that say something other than a holiday was meant ("add a holiday reminder …"). */
        val NOT_A_NAME = setOf(
            "reminder", "remind", "alarm", "timer", "event", "events", "calendar", "meeting", "todo", "to-do", "task", "tasks", "note",
            "message", "email", "call", "text", "playlist", "photo", "photos", "song", "music", "movie", "wallpaper", "theme", "folder",
            "app", "apps", "step", "steps", "gym", "work", "study", "plan", "planner", "agenda", "list", "what", "when", "which", "how",
            "why", "who", "is", "was", "not",
        )
    }
}
