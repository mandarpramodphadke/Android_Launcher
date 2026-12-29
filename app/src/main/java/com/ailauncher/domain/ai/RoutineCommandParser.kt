package com.ailauncher.domain.ai

import com.ailauncher.domain.dayroutine.DayRoutineRules
import com.ailauncher.domain.dayroutine.RoutineDays
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale

/**
 * ROUTINE_ASSISTANT (1.34): requests about the Daily routine, worked out on the phone so they never
 * reach the calendar or the day planner: "add gym at 7 am to my weekday routine", "move lunch to
 * 1:30 in my routine", "remove study from my weekend routine", "mark gym done in my routine",
 * "what's my routine tomorrow?". Only messages that say "routine" (and not Smart Routines, which
 * are automations) are taken; anything else, or a routine request it can't read, goes on as before.
 *
 * 1.35: "organize my routine", "update my routine if anything is missing", "fix the overlaps in
 * my routine", "organize my routine from 6:30 am to 10:30 pm"; and the answers that follow it
 * ([reply]): the day's times when they were asked for, or "apply it" after the preview.
 *
 * 1.36: "see my routine and check if anything is missing", "is anything missing in my routine?";
 * and a follow-up that names other days only ([followUp]): "what about weekends?".
 */
class RoutineCommandParser(private val today: () -> LocalDate = { LocalDate.now() }) {

    /** The steps [input] asks for (several for "add gym at 7 and study at 8 to my routine"), or null. */
    fun parse(input: String): List<ToolCommand.ManageRoutine>? {
        val text = input.trim().trimEnd('?', '!', '.').trim()
        if (text.isEmpty() || !mentionsRoutine(text)) return null
        val days = RoutineDays.parse(selector(text), today())
        val core = strip(text)
        if (core.isEmpty() || SHOW.matches(core)) return listOf(ToolCommand.ManageRoutine(RoutineAction.SHOW, days))
        if (APPLY.matches(core)) return listOf(ToolCommand.ManageRoutine(RoutineAction.APPLY_ORGANIZE, days))
        if (UNDO.matches(core)) return listOf(ToolCommand.ManageRoutine(RoutineAction.UNDO_ORGANIZE, days))
        organize(core, days)?.let { return listOf(it) }
        DONE.matchEntire(core)?.let { m ->
            val title = stepName(m.groupValues[1]) ?: return null
            return listOf(ToolCommand.ManageRoutine(RoutineAction.MARK_DONE, days, title = title))
        }
        RENAME.matchEntire(core)?.let { m ->
            val title = stepName(m.groupValues[1]) ?: return null
            val newTitle = name(m.groupValues[2]) ?: return null
            return listOf(ToolCommand.ManageRoutine(RoutineAction.CHANGE_STEP, days, title = title, newTitle = newTitle))
        }
        REMOVE.matchEntire(core)?.let { m ->
            val title = stepName(m.groupValues[1]) ?: return null
            return listOf(ToolCommand.ManageRoutine(RoutineAction.REMOVE_STEP, days, title = title))
        }
        LENGTH.matchEntire(core)?.let { m ->
            val title = stepName(m.groupValues[1]) ?: return null
            val minutes = duration(m.groupValues[2]) ?: return null
            return listOf(ToolCommand.ManageRoutine(RoutineAction.CHANGE_STEP, days, title = title, durationMinutes = minutes))
        }
        CHANGE.matchEntire(core)?.let { m ->
            val title = stepName(m.groupValues[1]) ?: return null
            val target = m.groupValues[2].trim()
            val timing = timing(target, title, bareHour = true)
            if (timing.start == null && timing.duration == null) {
                // "change gym to workout": a new name.
                val newTitle = name(target) ?: return null
                return listOf(ToolCommand.ManageRoutine(RoutineAction.CHANGE_STEP, days, title = title, newTitle = newTitle))
            }
            return listOf(ToolCommand.ManageRoutine(RoutineAction.CHANGE_STEP, days, title = title, startMinutes = timing.start, durationMinutes = timing.duration))
        }
        ADD.matchEntire(core)?.let { m ->
            val rest = m.groupValues[1]
            val parts = rest.split(LIST).map { it.trim() }.filter { it.isNotEmpty() }
            if (parts.size > 1) {
                val steps = parts.map { part -> addStep(part, days) }
                if (steps.all { it != null }) return steps.filterNotNull()
            }
            // Not a list of timed steps ("add rock and roll at 7"): one step, named by all of it.
            return addStep(rest, days)?.let(::listOf)
        }
        return null
    }

    /**
     * The answer to the routine's last question: with [askedForTimes], the day's start and end
     * ("6 am to 11 pm", "I wake up at 6:30 and sleep at 11") for [pending]; after a preview, "apply
     * it" or "yes, save". Null for anything else, which is read as a new request.
     */
    fun reply(input: String, pending: ToolCommand.ManageRoutine, askedForTimes: Boolean): ToolCommand.ManageRoutine? {
        val text = input.trim().trimEnd('?', '!', '.').trim()
        if (askedForTimes) {
            val (wake, bed) = dayWindow(text) ?: return null
            return pending.copy(action = RoutineAction.ORGANIZE, wakeMinutes = wake, bedMinutes = bed)
        }
        return if (APPLY_REPLY.matches(text)) ToolCommand.ManageRoutine(RoutineAction.APPLY_ORGANIZE, pending.days) else null
    }

    /**
     * A message right after the routine request [last] that only names other days: "what about
     * weekends?", "and for Saturday?", "same for weekdays", "weekends too", "now the weekend", or
     * just "weekends?". [last] again for those days (and the day's own wake-up and bedtime, when it
     * was an organize with times); null for anything else, which is read as a new request.
     */
    fun followUp(input: String, last: ToolCommand.ManageRoutine): ToolCommand.ManageRoutine? {
        if (last.action !in FOLLOWABLE) return null
        val text = input.trim().trimEnd('?', '!', '.').trim()
        val said = FOLLOW_UP.matchEntire(text)?.groupValues?.drop(1)?.firstOrNull { it.isNotBlank() } ?: return null
        val days = RoutineDays.parse(said, today()) ?: return null
        val words = said.lowercase(Locale.ROOT).replace(PUNCTUATION, " ").split(SPACES).filter { it.isNotEmpty() }
        if (!words.all { it in DAY_ONLY_WORDS || DAY_NAME.matches(it) }) return null
        if (days == last.days) return null
        return last.copy(days = days, wakeMinutes = null, bedMinutes = null)
    }

    /**
     * When the day starts and ends, in minutes after midnight: "from 6:30 am to 10:30 pm", "6 to
     * 11", "I wake up at 6 and sleep at 11:30". Without am or pm a start is in the morning and an
     * end in the evening (12 to 4 at night after midnight).
     */
    fun dayWindow(input: String): Pair<Int, Int>? {
        val text = input.trim()
        val wake = WAKE_AT.find(text)?.let { dayClock(it.groupValues[1], it.groupValues[2], it.groupValues[3], start = true) }
        val bed = BED_AT.find(text)?.let { dayClock(it.groupValues[1], it.groupValues[2], it.groupValues[3], start = false) }
        if (wake != null && bed != null) return wake to bed
        val range = RANGE.find(text) ?: return null
        val start = dayClock(range.groupValues[1], range.groupValues[2], range.groupValues[3], start = true) ?: return null
        val end = dayClock(range.groupValues[4], range.groupValues[5], range.groupValues[6], start = false) ?: return null
        return (wake ?: start) to (bed ?: end)
    }

    private fun dayClock(hourText: String, minuteText: String, meridiem: String, start: Boolean): Int? {
        var hour = hourText.toIntOrNull() ?: return null
        val minute = minuteText.ifEmpty { "0" }.toIntOrNull() ?: return null
        when (meridiem.lowercase(Locale.ROOT).replace(".", "")) {
            "pm" -> if (hour in 1..11) hour += 12
            "am" -> if (hour == 12) hour = 0
            else -> when {
                hourText.length == 2 && hourText.startsWith("0") -> Unit
                start -> Unit
                hour == 12 -> hour = 0
                hour in 5..11 -> hour += 12
            }
        }
        return if (hour in 0..23 && minute in 0..59) hour * 60 + minute else null
    }

    /** "organize", "tidy up", "update if anything is missing", "fix the overlaps": the whole day, not one step. */
    private fun organize(core: String, days: Set<DayOfWeek>?): ToolCommand.ManageRoutine? {
        val window = dayWindow(core)
        val all = listOf(RANGE, WAKE_AT, BED_AT, MY_DAY).fold(core) { s, regex -> regex.replace(s, " ") }.replace(SPACES, " ").trim()
        // "See my routine and check if anything is missing": the preview shows it anyway.
        val rest = SHOW_AND.matchEntire(all)?.groupValues?.get(1)?.trim() ?: all
        val ok = MISSING.matches(rest).takeIf { it }
            ?: ORGANIZE_STRONG.find(rest)?.let { m -> aboutTheDay(rest.removeRange(m.range), strong = true) }
            ?: ORGANIZE_WEAK.matchEntire(rest)?.let { m -> aboutTheDay(m.groupValues[1], strong = false) }
            // "my day is 6 am to 11 pm" (said with "routine"): the times alone.
            ?: (window != null && rest.isEmpty())
        if (!ok) return null
        return ToolCommand.ManageRoutine(RoutineAction.ORGANIZE, days, wakeMinutes = window?.first, bedMinutes = window?.second)
    }

    /**
     * Whether the words after "update" (or around "organize") are about the whole day: none,
     * filler ("it properly", "if anything is missing"), the problems ("the gaps and overlaps"),
     * or the regular steps it fills in ("with lunch, dinner and study"); not a step and a time.
     */
    private fun aboutTheDay(words: String, strong: Boolean): Boolean {
        val rest = words.lowercase(Locale.ROOT).replace(PUNCTUATION, " ").replace(SPACES, " ").trim()
        if (rest.isEmpty()) return true
        if (STEP_CHANGE.containsMatchIn(rest)) return false
        val tokens = rest.split(' ')
        if (tokens.all { it in FILLER }) return true
        if (PROBLEMS.containsMatchIn(rest)) return true
        val listing = strong || LISTING.containsMatchIn(rest)
        return listing && tokens.all { it in FILLER || it in REGULAR_WORDS || it in LISTING_WORDS }
    }

    /** Says "routine" (my, daily, weekday … routine) and isn't about Smart Routines. */
    fun mentionsRoutine(text: String): Boolean = ROUTINE.containsMatchIn(text) && !SMART.containsMatchIn(text)

    private fun addStep(part: String, days: Set<DayOfWeek>?): ToolCommand.ManageRoutine? {
        val title = stepName(part) ?: return null
        val timing = timing(part, title, bareHour = false)
        // Without a time the model asks for one: nothing is added at a made-up time.
        val start = timing.start ?: return null
        return ToolCommand.ManageRoutine(RoutineAction.ADD_STEP, days, title = title, startMinutes = start, durationMinutes = timing.duration)
    }

    /** The words that say which schedule: "weekday routine", "routine for weekends", "on mondays". */
    private fun selector(text: String): String =
        (ROUTINE_PHRASE.findAll(text) + DAYS_PHRASE.findAll(text)).joinToString(" ") { it.value }

    /** [text] without the routine, its days and polite words: "add gym at 7 am for an hour". */
    private fun strip(text: String): String {
        var s = ROUTINE_PHRASE.replace(text, " ")
        s = DAYS_PHRASE.replace(s, " ")
        s = POLITE.replace(s.replace(SPACES, " ").trim(), "")
        return s.replace(SPACES, " ").trim().trim(',', '.', ':', '-').trim()
    }

    /** The step named in [text] without its time and length ("gym at 7 am for an hour" → "gym"). */
    private fun stepName(text: String): String? = name(TIMING_WORDS.fold(text) { s, regex -> regex.replace(s, " ") })

    /** A step's name: no quotes, articles or "step" ("the gym step" → "gym"); null when nothing is left. */
    private fun name(text: String): String? {
        val cleaned = text.replace(SPACES, " ").trim()
            .trim(',', '.', ':', '"', '“', '”', '\'', '‘', '’').trim()
            .replace(ARTICLE, "").replace(STEP_WORD, "").replace(TRAILING_LINK, "")
            .trim().trim('"', '“', '”', '\'', '‘', '’').trim()
        return cleaned.take(DayRoutineRules.MAX_TITLE).trim().takeIf { it.isNotEmpty() && !TIME_ONLY.matches(it) }
    }

    private data class Timing(val start: Int?, val duration: Int?)

    /** "at 7 am", "7:30", "from 7 to 8 am", "for 45 minutes", "for an hour"; [bareHour]: "to 7". */
    private fun timing(text: String, title: String, bareHour: Boolean): Timing {
        RANGE.find(text)?.let { m ->
            val endMeridiem = m.groupValues[6]
            val start = clock(m.groupValues[1], m.groupValues[2], m.groupValues[3].ifEmpty { endMeridiem }, title)
            val end = clock(m.groupValues[4], m.groupValues[5], endMeridiem, title)
            if (start != null && end != null) {
                val length = Math.floorMod(end - start, DayRoutineRules.MINUTES_PER_DAY)
                return Timing(start, length.takeIf { it in 1..DayRoutineRules.MAX_DURATION })
            }
        }
        val duration = DURATION.find(text)?.let { duration(it.value) }
        val rest = DURATION.replace(text, " ")
        val start = when {
            NOON.containsMatchIn(rest) -> 12 * 60
            MIDNIGHT.containsMatchIn(rest) -> 0
            else -> {
                val m = MERIDIEM.find(rest) ?: CLOCK.find(rest) ?: AT_HOUR.find(rest)
                    ?: if (bareHour) BARE_HOUR.matchEntire(rest.trim()) else null
                m?.let { clock(it.groupValues[1], it.groupValues.getOrElse(2) { "" }, it.groupValues.getOrElse(3) { "" }, title) }
            }
        }
        return Timing(start, duration)
    }

    /**
     * Minutes after midnight. Without am or pm a bare hour is read the way a day usually goes: 1
     * to 6 in the afternoon (waking up and exercise excepted), 7 to 11 in the morning (dinner, bed
     * and the evening excepted). The card shows the time before anything is saved.
     */
    private fun clock(hourText: String, minuteText: String, meridiem: String, title: String): Int? {
        var hour = hourText.toIntOrNull() ?: return null
        val minute = minuteText.ifEmpty { "0" }.toIntOrNull() ?: return null
        val lower = title.lowercase(Locale.ROOT)
        when (meridiem.lowercase(Locale.ROOT).replace(".", "")) {
            "pm" -> if (hour in 1..11) hour += 12
            "am" -> if (hour == 12) hour = 0
            else -> when {
                hourText.length == 2 && hourText.startsWith("0") -> Unit
                hour in 1..6 && !EARLY.containsMatchIn(lower) -> hour += 12
                hour in 7..11 && LATE.containsMatchIn(lower) -> hour += 12
            }
        }
        return if (hour in 0..23 && minute in 0..59) hour * 60 + minute else null
    }

    /** "45 minutes", "an hour", "1.5 hours", "1 h 30 min", "half an hour", "an hour and a half". */
    private fun duration(text: String): Int? {
        val t = text.lowercase(Locale.ROOT)
        if (HALF_HOUR.containsMatchIn(t)) return 30
        if (HOUR_AND_HALF.containsMatchIn(t)) return 90
        val amounts = AMOUNT.findAll(t).toList()
        if (amounts.isEmpty()) return null
        val minutes = amounts.sumOf { m ->
            val amount = m.groupValues[1].toDoubleOrNull() ?: NUMBERS[m.groupValues[1]] ?: 0.0
            if (m.groupValues[2].startsWith("h")) amount * 60 else amount
        }.toInt()
        return minutes.takeIf { it in 1..DayRoutineRules.MAX_DURATION }
    }

    private companion object {
        val I = setOf(RegexOption.IGNORE_CASE)
        const val DAY_WORDS = "(?:mon|tues|wednes|thurs|fri|satur|sun)day"
        const val WHEN = """(?:week\s*days?|weekends?|every\s*day|today|tomorrow|$DAY_WORDS's|${DAY_WORDS}s?)"""

        val ROUTINE = Regex("""\broutine\b""", I)
        /** Smart Routines ("make a routine when I get home") are automations, not the day's steps. */
        val SMART = Regex("""\b(?:smart|automation|automated|automatic)\s+routines?\b|\broutines\b|\bwhen(?:ever)?\s+i\b|\bif\s+i\b|\btrigger""", I)

        /** "to my weekday routine", "in the daily routine", "from my routine for weekends", "my routine on mondays". */
        val ROUTINE_PHRASE = Regex(
            """(?:\b(?:to|in|into|on|from|of|out\s+of|for|within)\s+)?(?:\b(?:my|the|our|today's|todays|tomorrow's)\s+)?""" +
                """(?:\b(?:daily|day|morning|evening|night|weekday|weekdays|weekend|weekends|everyday|every\s*day|$DAY_WORDS(?:'s)?)\s+)*""" +
                """\broutine(?:'s)?\b""" +
                """(?:\s+(?:for|on)\s+(?:the\s+)?$WHEN(?:(?:\s*,\s*|\s+and\s+)$WHEN)*\b|\s+(?:today|tomorrow)\b)?""",
            I,
        )
        /** Days said apart from "routine": "on weekdays", "for the weekend", "every Monday", "every day". */
        val DAYS_PHRASE = Regex("""\b(?:on|for|every|each)\s+(?:the\s+)?(?:week\s*days?|weekends?|${DAY_WORDS}s?)\b|\bevery\s*day\b""", I)
        val POLITE = Regex(
            """^(?:please|pls|hey|can\s+you|could\s+you|would\s+you|will\s+you|kindly|i\s+want\s+to|i'd\s+like\s+to|i\s+would\s+like\s+to|let's|lets)\s+|\s+please$""",
            I,
        )
        val SPACES = Regex("""\s+""")
        val LIST = Regex("""\s*,\s*(?:and\s+)?|\s+and\s+""", I)
        val ARTICLE = Regex("""^(?:a|an|the|my|new)\s+""", I)
        val STEP_WORD = Regex("""\s+step$|^step\s+(?:called\s+|named\s+)?""", I)
        val TRAILING_LINK = Regex("""\s+(?:at|for|from|to|on|by|around)$""", I)
        val TIME_ONLY = Regex("""^[\d:\s]*(?:am|pm)?$""", I)

        val SHOW = Regex(
            """^(?:show|view|see|open|read|check|tell|list|display|give|what|what's|whats|how|how's)""" +
                """(?:\s+(?:me|us|out|in|on|is|are|does|do|look|looks|like|the|steps?|for|of|now|it|about|was|will|be|today|tomorrow|today's|whole|full|current|all|next|up|coming|left|remaining|i|have|got|planned|there))*$""",
            I,
        )
        val DONE = Regex(
            """^(?:mark|tick(?:\s+off)?|check\s+off|complete|finish|finished|done\s+with|i\s+(?:did|finished|completed|have\s+done|'ve\s+done|am\s+done\s+with))\s+(.+?)""" +
                """(?:\s+(?:as\s+)?(?:done|complete|completed|finished|off))?$""",
            I,
        )
        val RENAME = Regex("""^rename\s+(.+?)\s+(?:to|as)\s+(.+)$""", I)

        /** The Apply and Undo buttons under an organized routine ("Apply the organized routine"). */
        val APPLY = Regex("""^(?:apply|save|keep|use)(?:\s+(?:the|this|that|it|organi[sz]ed|new|tidied|changes?|now))*$""", I)
        val UNDO = Regex("""^(?:undo|revert|put\s+back)(?:\s+(?:the|organi[sz]ing|organi[sz]ation|organi[sz]ed|changes?|it|to|how|was|as|before))*$""", I)
        val APPLY_REPLY = Regex(
            """^(?:(?:yes|yeah|yep|ok|okay|sure|fine|great|perfect|looks\s+good|good)[,!\s]+)?(?:please\s+)?""" +
                """(?:apply|save|keep|do\s+it|go\s+ahead|use)(?:\s+(?:it|this|that|them|the|changes?|now|please))*$""" +
                """|^(?:yes|yeah|yep|ok|okay|sure|looks\s+good|perfect)(?:\s+please)?$""",
            I,
        )
        val ORGANIZE_STRONG = Regex(
            """\b(?:re-?organi[sz]e|organi[sz]e|tidy(?:\s+up)?|sort\s+out|clean\s+up|re-?arrange|arrange|optimi[sz]e|balance|straighten(?:\s+out)?|plan\s+out)\b""",
            I,
        )
        val ORGANIZE_WEAK = Regex(
            """^(?:update|fix|complete|fill(?:\s+(?:in|up|out))?|improve|redo|correct|adjust|make|check|review|plan|set\s+up|build|create|repair|sort)\b(.*)$""",
            I,
        )
        /** 1.36: "see it and …", "show me and then …" before an organize request. */
        val SHOW_AND = Regex(
            """^(?:show|see|view|check|look\s+at|read|open|display|go\s+through)(?:\s+(?:me|it|this|that|out|over))*\s*(?:,\s*)?(?:and|then|and\s+then|&|,)\s+(.+)$""",
            I,
        )
        /** 1.36: "is anything missing", "what's missing", "am I missing anything", "anything missing?". */
        val MISSING = Regex(
            """^(?:(?:is|are)\s+(?:there\s+)?(?:anything|something|any\s+steps?|any\s+gaps?|stuff)\s+missing|""" +
                """(?:what|which\s+steps?)(?:'s|\s+is|\s+are)?\s+missing|(?:am|are)\s+i\s+missing\s+(?:anything|something)|""" +
                """(?:anything|something)\s+missing|what\s+(?:am\s+i|else\s+(?:am\s+i|is))\s+missing|""" +
                """(?:does\s+it|do\s+i)\s+(?:miss|need)\s+(?:anything|something))\b.*$""",
            I,
        )

        /** 1.36: a follow-up to the last routine request that names days only. */
        val FOLLOWABLE = setOf(RoutineAction.SHOW, RoutineAction.ORGANIZE, RoutineAction.ADD_STEP, RoutineAction.CHANGE_STEP, RoutineAction.REMOVE_STEP)
        val FOLLOW_UP = Regex(
            """^(?:(?:and|but|ok|okay|now|also|so|then|great|thanks|thank\s+you)[,\s]+)*""" +
                """(?:(?:what|how)(?:'s|\s+is)?\s+about\s+(.+)""" +
                """|(?:(?:do|show|check|organi[sz]e|fix|update|plan|try|make)\s+)?(?:(?:the\s+)?same(?:\s+thing)?\s+)?(?:for|on|with)\s+(.+)""" +
                """|(?:the\s+)?same(?:\s+thing)?\s+(.+)""" +
                """|(.+?)\s+(?:too|as\s+well|also)""" +
                """|(.+))$""",
            I,
        )
        val DAY_ONLY_WORDS = setOf(
            "the", "my", "a", "routine", "schedule", "one", "ones", "and", "or", "&", "too", "also", "please", "plz", "as", "well",
            "day", "days", "week", "weekday", "weekdays", "weekend", "weekends", "every", "each", "all", "everyday", "tomorrow",
            "working", "work", "workday", "workdays", "to", "through", "-", "–", "for", "on", "then", "now", "next", "this",
        )
        val DAY_NAME = Regex("""(?:mon|tues|wednes|thurs|fri|satur|sun)days?|(?:mon|fri)(?:day)?""")

        /** "my day is …", "my day starts …": the day's times on their own. */
        val MY_DAY = Regex("""\bmy\s+day\s+(?:is|runs|goes)\b""", I)
        val STEP_CHANGE = Regex("""\d|\b(?:to|until|till|at|rename|remove|delete)\b""")
        val PUNCTUATION = Regex("""[,.;:!?&/]""")
        val PROBLEMS = Regex("""\b(?:missing|gaps?|overlap\w*|idle|empty|proper(?:ly)?|clash\w*|holes?|conflicts?|messy|mess|order|sense|complete|everything)\b""")
        val LISTING = Regex("""^(?:with|by\s+adding|adding|including|like|such\s+as|and\s+add)\b""")
        val FILLER = setOf(
            "it", "up", "out", "for", "me", "now", "please", "again", "the", "whole", "thing", "this", "all", "of", "and", "so", "that",
            "if", "anything", "something", "is", "are", "was", "were", "missing", "properly", "proper", "better", "everything", "things",
            "stuff", "regular", "steps", "step", "gaps", "gap", "overlaps", "overlap", "overlapping", "idle", "time", "times", "free",
            "empty", "slots", "slot", "in", "between", "with", "make", "sure", "nothing", "clashes", "clashing", "any", "there", "day",
            "my", "a", "bit", "little", "i", "please", "routine", "once", "more", "fully", "complete", "completely", "too", "also", "or",
            "what's", "whats", "which", "need", "needs", "needed", "should", "be", "could", "can", "you", "fill", "fix", "add", "update",
        )
        val REGULAR_WORDS = setOf(
            "lunch", "dinner", "breakfast", "supper", "work", "office", "study", "studies", "studying", "sleep", "bed", "bedtime", "wake",
            "wakeup", "waking", "meals", "meal", "etc",
        )
        val LISTING_WORDS = setOf("with", "by", "adding", "including", "like", "such", "as", "etc", "add", "or", "and")
        val REMOVE = Regex("""^(?:remove|delete|drop|take\s+out|take\s+off|get\s+rid\s+of|cancel|cut)\s+(.+)$""", I)
        val LENGTH = Regex("""^(?:make|set)\s+(.+?)\s+((?:half\s+an?\s+hour|$AMOUNT_TEXT).*?)(?:\s+long)?$""", I)
        val CHANGE = Regex(
            """^(?:move|change|shift|reschedule|update|push|set|make)\s+(?:the\s+)?(?:time\s+of\s+|start\s+of\s+|length\s+of\s+)?(.+?)\s+(?:to|for|until|till)\s+(.+)$""",
            I,
        )
        val ADD = Regex("""^(?:add|put|insert|include|schedule|plan)\s+(.+)$""", I)

        const val DAY_TIME = """(\d{1,2})(?::(\d{2}))?\s*(am|pm|a\.m\.|p\.m\.)?(?![a-z\d])"""
        val WAKE_AT = Regex(
            """\b(?:wake(?:\s*up)?|wakes(?:\s+up)?|waking(?:\s+up)?|get(?:ting)?\s+up|start(?:s|ing)?(?:\s+my\s+day)?|begins?|day\s+starts?|rise)""" +
                """\s+(?:is\s+)?(?:at|by|around|from|@)?\s*$DAY_TIME""",
            I,
        )
        val BED_AT = Regex(
            """\b(?:sleep|bed(?:time)?|go(?:ing)?\s+to\s+(?:bed|sleep)|end(?:s|ing)?(?:\s+my\s+day)?|finish(?:es)?|day\s+ends?|lights\s+out)""" +
                """\s+(?:is\s+)?(?:at|by|around|@)?\s*$DAY_TIME""",
            I,
        )

        const val HOUR = """(\d{1,2})"""
        /** am or pm, not the start of a word ("7 amazing"). */
        const val MER = """(am|pm|a\.m\.|p\.m\.)(?![a-z])"""
        const val MER_OPT = """(?:$MER)?"""
        val RANGE = Regex("""\b(?:from\s+|between\s+)?$HOUR(?::(\d{2}))?\s*$MER_OPT\s*(?:-|–|to|till|until|and)\s*$HOUR(?::(\d{2}))?\s*$MER_OPT(?=\s|$|,)""", I)
        val MERIDIEM = Regex("""\b$HOUR(?::(\d{2}))?\s*$MER""", I)
        val CLOCK = Regex("""\b([01]?\d|2[0-3]):([0-5]\d)\b""")
        val AT_HOUR = Regex("""\b(?:at|by|around|from)\s+$HOUR\b(?!\s*(?:min|hour|hr|h\b|:))""", I)
        val BARE_HOUR = Regex("""^$HOUR(?::(\d{2}))?$""")
        val NOON = Regex("""\bnoon\b""", I)
        val MIDNIGHT = Regex("""\bmidnight\b""", I)
        /** A length: digits ("90 min", "1.5h") or a word and a space ("an hour"), so "7 am" is never "a minute". */
        const val WORD_NUMBER = """(?:an?|one|two|three|four|five|six|ten|fifteen|twenty|thirty|forty|forty-five|ninety)"""
        const val LENGTH_UNIT = """(?:hours?|hrs?|h|minutes?|mins?|m)"""
        const val AMOUNT_TEXT = """(?:\d+(?:\.\d+)?\s*$LENGTH_UNIT|$WORD_NUMBER[\s-]+(?:hours?|hrs?|minutes?|mins?))\b"""
        val DURATION = Regex(
            """\b(?:for\s+)?(?:half\s+an?\s+hour|(?:an?|one)\s+hour\s+and\s+a\s+half|$AMOUNT_TEXT(?:\s+(?:and\s+)?\d+\s*(?:minutes?|mins?|m)\b)?)(?:\s+long)?""",
            I,
        )
        val AMOUNT = Regex("""(\d+(?:\.\d+)?|$WORD_NUMBER(?=[\s-]))[\s-]*(hours?|hrs?|h|minutes?|mins?|m)\b""")
        val HALF_HOUR = Regex("""\bhalf\s+an?\s+hour\b""")
        val HOUR_AND_HALF = Regex("""\b(?:an?|one)\s+hour\s+and\s+a\s+half\b""")
        val NUMBERS = mapOf(
            "a" to 1.0, "an" to 1.0, "one" to 1.0, "two" to 2.0, "three" to 3.0, "four" to 4.0, "five" to 5.0, "six" to 6.0,
            "ten" to 10.0, "fifteen" to 15.0, "twenty" to 20.0, "thirty" to 30.0, "forty" to 40.0, "forty-five" to 45.0, "ninety" to 90.0,
        )
        /** What is taken out of "a 30 minute walk at 6 pm" to leave the step's name. */
        val TIMING_WORDS = listOf(
            RANGE,
            DURATION,
            Regex("""\b(?:at|by|around|from)\s+(?:noon|midnight|\d{1,2}(?::\d{2})?\s*$MER_OPT)""", I),
            MERIDIEM,
            CLOCK,
            Regex("""\b(?:at\s+)?(?:noon|midnight)\b""", I),
        )
        /** Early in the day even without "am". */
        val EARLY = Regex("""\b(?:wake|get\s+up|gym|work\s*out|workout|run|jog|walk|yoga|exercise|meditat|pray|swim)""")
        /** Late in the day even without "pm". */
        val LATE = Regex("""\b(?:dinner|supper|bed|sleep|evening|night|tv|relax)""")
    }
}
