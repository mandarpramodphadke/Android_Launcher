package com.ailauncher.domain.dayroutine

import java.time.DayOfWeek
import kotlin.math.roundToInt

/** What [RoutineOrganizer.organize] made of a schedule. */
sealed interface OrganizeOutcome {
    /**
     * [schedule] as organized (steps that were there keep their ids). [notes] say what changed
     * ("Added “Lunch” at 1:00 PM"), and are empty when nothing needed to; [changed] are the steps
     * that are new or moved, as they are now.
     */
    data class Organized(val schedule: DaySchedule, val notes: List<String>, val changed: List<RoutineStep>) : OrganizeOutcome

    /** The routine doesn't say when the day starts or ends: ask. [wake] and [bed] are what it does say. */
    data class NeedsWindow(val schedule: DaySchedule, val wake: Int?, val bed: Int?) : OrganizeOutcome

    data class Problem(val message: String) : OrganizeOutcome
}

/**
 * ROUTINE_ASSISTANT (1.35): "organize my routine". The day runs from the wake-up step to the
 * bedtime step (or the times the user gives). In between:
 *
 * 1. Steps after bedtime or before waking up move into the day.
 * 2. Overlapping steps move apart: the later one starts when the earlier one ends (a step that
 *    overlaps the start of work moves earlier instead, if there is room).
 * 3. Regular steps that are missing are added where there is room near their usual time:
 *    breakfast, work (on a weekday schedule), lunch, study, dinner, and wake up and sleep.
 * 4. Idle time of an hour or more becomes free time.
 *
 * Steps are never deleted, and nothing here is saved: the assistant shows the result first.
 */
object RoutineOrganizer {
    const val MIN_DAY = 6 * 60
    const val MAX_DAY = 20 * 60

    /** Idle time this long, or longer, becomes free time. */
    const val IDLE_MINUTES = 60

    /** The shortest a step is made when it has to shrink to fit. */
    const val MIN_PIECE = 15

    /** What a step without a length takes up when looking for room ("Take vitamins at 8"). */
    private const val POINT_MINUTES = 30

    private const val DAY = DayRoutineRules.MINUTES_PER_DAY

    /** A step on the day's timeline: [t] counts from midnight before the wake-up and can pass 24:00. */
    private data class Item(val step: RoutineStep, val t: Int, val duration: Int = step.durationMinutes, val added: Boolean = false) {
        val end: Int get() = t + duration
        val room: Int get() = if (duration > 0) duration else POINT_MINUTES
    }

    /** A regular step and when it usually is (minutes on the timeline). */
    private data class Regular(val title: String, val kind: StepKind, val pref: Int, val duration: Int, val min: Int, val earliest: Int, val latest: Int)

    fun organize(schedule: DaySchedule, wakeAt: Int? = null, bedAt: Int? = null, use24Hour: Boolean = false): OrganizeOutcome {
        fun time(minutes: Int) = DayRoutineRules.timeText(Math.floorMod(minutes, DAY), use24Hour)

        val wakeStep = schedule.steps.filter { it.kind == StepKind.WAKE }.minByOrNull { it.startMinutes }
        val wake = wakeAt ?: wakeStep?.startMinutes
        val bedStep = schedule.steps.filter { it.kind == StepKind.BED }
            .maxByOrNull { Math.floorMod(it.startMinutes - (wake ?: 0), DAY) }
        val bed = bedAt ?: bedStep?.startMinutes
        if (wake == null || bed == null) return OrganizeOutcome.NeedsWindow(schedule, wake, bed)
        val length = Math.floorMod(bed - wake, DAY)
        if (length !in MIN_DAY..MAX_DAY) {
            return OrganizeOutcome.Problem(
                "From ${time(wake)} to ${time(bed)} is ${DayRoutineRules.durationText(length).ifEmpty { "no time" }} awake. " +
                    "What time does your day start and end? For example, “organize my routine from 6:30 am to 10:30 pm”.",
            )
        }
        val end = wake + length
        fun pos(clock: Int) = wake + Math.floorMod(clock - wake, DAY)

        // What changed, with where in the day, so the card lists it in time order.
        val notes = mutableListOf<Pair<Int, String>>()
        val items = schedule.steps.filter { it !== wakeStep && it !== bedStep }.map { Item(it, pos(it.startMinutes)) }.toMutableList()

        // 1. Steps outside the day, and steps that run past bedtime.
        val outside = items.filter { it.t >= end }
        items.removeAll(outside)
        items.replaceAll { item ->
            if (item.duration > 0 && item.end > end && end - item.t >= MIN_PIECE) {
                notes += (item.t) to "Shortened “${item.step.title}” to end at bedtime (${time(end)})"
                item.copy(duration = end - item.t)
            } else {
                item
            }
        }

        // 2. Overlaps: in time order, a step that starts before the one before it ends moves.
        val homeless = mutableListOf<Item>()
        run {
            val blocks = items.filter { it.duration > 0 }.sortedWith(compareBy({ it.t }, { it.step.id }))
            items.removeAll(blocks)
            val placed = mutableListOf<Item>()
            for (block in blocks) {
                val prev = placed.maxByOrNull { it.end }
                if (prev == null || block.t >= prev.end) {
                    placed += block
                    continue
                }
                // A step that runs into work ends before work instead, when it fits after the one before it.
                if (block.step.kind == StepKind.WORK && prev.step.kind != StepKind.WORK) {
                    val start = block.t - prev.duration
                    val before = placed.filter { it !== prev }.maxOfOrNull { it.end } ?: wake
                    if (start >= before && start >= wake) {
                        placed[placed.indexOfFirst { it === prev }] = prev.copy(t = start)
                        notes += (start) to "Moved “${prev.step.title}” to ${time(start)}, so it ends when “${block.step.title}” starts"
                        placed += block
                        continue
                    }
                }
                val start = prev.end
                when {
                    start + block.duration <= end -> {
                        placed += block.copy(t = start)
                        notes += (start) to "Moved “${block.step.title}” to ${time(start)} (it overlapped “${prev.step.title}”)"
                    }
                    end - start >= MIN_PIECE -> {
                        placed += block.copy(t = start, duration = end - start)
                        notes += (start) to "Moved “${block.step.title}” to ${time(start)} and made it ${DayRoutineRules.durationText(end - start)} (it overlapped “${prev.step.title}”)"
                    }
                    else -> homeless += block
                }
            }
            items += placed
        }

        // Steps that were outside the day, or had no room left, go to the nearest free time.
        for (item in outside + homeless) {
            val clock = item.step.startMinutes
            val beforeWake = Math.floorMod(wake - clock, DAY) < Math.floorMod(clock - bed, DAY)
            val why = when {
                homeless.any { it === item } -> "it overlapped the steps before it"
                beforeWake -> "it was before you wake up"
                else -> "it was after bedtime"
            }
            if (item.duration == 0) {
                val at = if (beforeWake) wake + MIN_PIECE else end - POINT_MINUTES
                items += item.copy(t = at)
                notes += (at) to "Moved “${item.step.title}” to ${time(at)} ($why)"
                continue
            }
            val pref = if (beforeWake) wake else end - item.duration
            val slot = place(items, wake, end, pref, item.duration, minOf(item.duration, 30), wake, end)
            if (slot == null) {
                // Left where it was: nothing else has to give way for it.
                items += item
                notes += (item.t) to "“${item.step.title}” is outside your day (${time(wake)} to ${time(end)}) and there's no free time for it. Move it in Daily routine."
            } else {
                items += item.copy(t = slot.first, duration = slot.second)
                val resized = if (slot.second != item.duration) " for ${DayRoutineRules.durationText(slot.second)}" else ""
                notes += (slot.first) to "Moved “${item.step.title}” to ${time(slot.first)}$resized ($why)"
            }
        }

        // 3. Regular steps that are missing.
        val workDay = isWorkDays(schedule.days)
        fun clock(hours: Int, minutes: Int = 0): Int = pos(hours * 60 + minutes)
        fun has(predicate: (Item) -> Boolean) = items.any(predicate)
        fun titled(item: Item, words: Regex) = words.containsMatchIn(item.step.title.lowercase())
        fun add(regular: Regular): Item? {
            if (items.size + 2 >= DayRoutineRules.MAX_STEPS) return null
            val slot = place(items, wake, end, regular.pref, regular.duration, regular.min, regular.earliest, regular.latest)
            if (slot == null) {
                notes += (regular.pref) to "No room for “${regular.title}” near its usual time"
                return null
            }
            val item = Item(RoutineStep(title = regular.title, kind = regular.kind, startMinutes = 0, durationMinutes = slot.second), slot.first, slot.second, added = true)
            items += item
            notes += (slot.first) to "Added “${regular.title}” at ${time(slot.first)} for ${DayRoutineRules.durationText(slot.second)}"
            return item
        }
        fun inWindow(t: Int) = t in wake..end
        // A clock time if it falls in the day, else a point in the day ("lunch" for a night shift).
        fun at(clockTime: Int, fraction: Double) = if (inWindow(clockTime)) clockTime else wake + (length * fraction).roundToInt()

        var lunchItem = items.firstOrNull { titled(it, LUNCH) } ?: items.firstOrNull { it.step.kind == StepKind.MEAL && it.t in clock(11, 30)..clock(15, 30) }
        val hasWork = has { it.step.kind == StepKind.WORK }
        if (workDay && !hasWork) {
            val first = add(Regular("Work", StepKind.WORK, maxOf(at(clock(9), 0.15), wake + 60), 4 * 60, 2 * 60, wake + 30, end - 2 * 60))
            if (first != null && lunchItem == null) {
                val pref = first.end.coerceIn(at(clock(12), 0.35), at(clock(14, 30), 0.55))
                lunchItem = add(Regular("Lunch", StepKind.MEAL, pref, 45, 20, wake + 3 * 60, end - 4 * 60))
            }
            if (first != null) {
                val after = maxOf(first.end, lunchItem?.end ?: first.end)
                add(Regular("Work", StepKind.WORK, after, 4 * 60, 2 * 60, first.end, end - 60))
            }
        }
        if (lunchItem == null) {
            val pref = at(clock(13), 0.4)
            val placed = splitForLunch(items, pref, notes, ::time) ?: add(Regular("Lunch", StepKind.MEAL, pref, 45, 20, at(clock(11, 30), 0.3), at(clock(15, 30), 0.6)))
            lunchItem = placed
        }
        if (items.none { titled(it, BREAKFAST) || (it.step.kind == StepKind.MEAL && it.t in wake..wake + 4 * 60 && it !== lunchItem) }) {
            add(Regular("Breakfast", StepKind.MEAL, wake + 30, 30, 15, wake + MIN_PIECE, wake + 4 * 60))
        }
        if (items.none { titled(it, DINNER) || (it.step.kind == StepKind.MEAL && it.t >= end - 6 * 60 && it !== lunchItem) }) {
            val pref = minOf(at(clock(19, 30), 0.75), end - 150)
            add(Regular("Dinner", StepKind.MEAL, pref, 45, 20, maxOf(end - 6 * 60, wake + 6 * 60), end - 45))
        }
        if (!has { it.step.kind == StepKind.STUDY }) {
            val lastWork = items.filter { it.step.kind == StepKind.WORK }.maxOfOrNull { it.end }
            val pref = lastWork?.let { it + 60 } ?: maxOf(at(clock(10, 30), 0.2), wake + 2 * 60)
            add(Regular("Study", StepKind.STUDY, pref, 60, 30, wake + 30, end - 30))
        }

        // 4. Idle time becomes free time (next to free time already there, that step grows).
        // The first minutes after waking up are for getting up, not idle.
        for ((from, to) in gaps(items, wake + MIN_PIECE, end)) {
            if (to - from < IDLE_MINUTES) continue
            val before = items.firstOrNull { it.step.kind == StepKind.FREE && it.duration > 0 && it.end == from }
            val after = items.firstOrNull { it.step.kind == StepKind.FREE && it.duration > 0 && it.t == to }
            when {
                before != null && before.duration + (to - from) <= DayRoutineRules.MAX_DURATION -> {
                    items[items.indexOfFirst { it === before }] = before.copy(duration = before.duration + (to - from))
                    notes += (from) to "Made “${before.step.title}” last until ${time(to)} (it was followed by idle time)"
                }
                after != null && after.duration + (to - from) <= DayRoutineRules.MAX_DURATION -> {
                    items[items.indexOfFirst { it === after }] = after.copy(t = from, duration = after.duration + (to - from))
                    notes += (from) to "Moved “${after.step.title}” to start at ${time(from)} (there was idle time before it)"
                }
                items.size + 2 < DayRoutineRules.MAX_STEPS -> {
                    val length = minOf(to - from, DayRoutineRules.MAX_DURATION)
                    items += Item(RoutineStep(title = "Free time", kind = StepKind.FREE, startMinutes = 0, durationMinutes = length), from, length, added = true)
                    notes += (from) to "Marked ${time(from)} to ${time(from + length)} as free time"
                }
            }
        }

        // Wake up and sleep, at the day's start and end.
        val wakeNow = (wakeStep ?: RoutineStep(title = "Wake up", kind = StepKind.WAKE, startMinutes = wake)).copy(startMinutes = Math.floorMod(wake, DAY))
        when {
            wakeStep == null -> notes.add((wake - 1) to "Added “Wake up” at ${time(wake)}")
            wakeStep.startMinutes != wakeNow.startMinutes -> notes.add((wake - 1) to "Moved “${wakeStep.title}” to ${time(wake)}")
        }
        val bedNow = (bedStep ?: RoutineStep(title = "Sleep", kind = StepKind.BED, startMinutes = bed)).copy(startMinutes = Math.floorMod(bed, DAY))
        when {
            bedStep == null -> notes += (end + 1) to "Added “Sleep” at ${time(bed)}"
            bedStep.startMinutes != bedNow.startMinutes -> notes += (end + 1) to "Moved “${bedStep.title}” to ${time(bed)}"
        }

        val steps = items.map { it.step.copy(startMinutes = Math.floorMod(it.t, DAY), durationMinutes = it.duration) } + wakeNow + bedNow
        val originals = schedule.steps.associateBy { it.id }
        val changed = steps.filter { step ->
            val was = originals[step.id]
            step.id == 0L || was == null || was.startMinutes != step.startMinutes || was.durationMinutes != step.durationMinutes
        }
        val organized = schedule.copy(steps = DayRoutineRules.sorted(steps))
        return OrganizeOutcome.Organized(organized, notes.sortedBy { it.first }.map { it.second }, changed)
    }

    /** The day's start, end and length for [schedule], when it has a wake-up and a bedtime step. */
    fun window(schedule: DaySchedule): Pair<Int, Int>? {
        val wake = schedule.steps.filter { it.kind == StepKind.WAKE }.minOfOrNull { it.startMinutes } ?: return null
        val bed = schedule.steps.filter { it.kind == StepKind.BED }.maxByOrNull { Math.floorMod(it.startMinutes - wake, DAY) }?.startMinutes ?: return null
        return wake to bed
    }

    /** Whether [days] are all weekdays (work is a regular step there). */
    fun isWorkDays(days: Set<DayOfWeek>): Boolean = days.isNotEmpty() && days.all { it in DayRoutineRules.WEEKDAYS }

    /**
     * Lunch inside a long work or study block that leaves no room near lunchtime: the block is
     * split around it ("Work" 9–6 → 9–1, lunch, 1:45–6). Null when there's room, or no such block.
     */
    private fun splitForLunch(items: MutableList<Item>, pref: Int, notes: MutableList<Pair<Int, String>>, time: (Int) -> String): Item? {
        val block = items.firstOrNull { (it.step.kind == StepKind.WORK || it.step.kind == StepKind.STUDY) && it.duration >= 3 * 60 && pref in (it.t + 60)..(it.end - 105) }
            ?: return null
        // 20 minutes free within an hour and a half of lunchtime: no need to split.
        if (gaps(items, pref - 90, pref + 90).any { (from, to) -> minOf(to, pref + 90) - maxOf(from, pref - 90) >= 20 }) return null
        if (items.size + 3 >= DayRoutineRules.MAX_STEPS) return null
        val lunch = Item(RoutineStep(title = "Lunch", kind = StepKind.MEAL, startMinutes = 0, durationMinutes = 45), pref, 45, added = true)
        val firstPart = block.copy(duration = pref - block.t)
        val secondPart = Item(block.step.copy(id = 0), pref + 45, block.end - (pref + 45), added = true)
        items[items.indexOfFirst { it === block }] = firstPart
        items += lunch
        items += secondPart
        notes += (pref) to "Split “${block.step.title}” for “Lunch” at ${time(pref)} for 45 min"
        return lunch
    }

    /** Free stretches between [from] and [to], in time order. */
    private fun gaps(items: List<Item>, from: Int, to: Int): List<Pair<Int, Int>> {
        val taken = items.map { it.t to it.t + it.room }.sortedBy { it.first }
        val gaps = mutableListOf<Pair<Int, Int>>()
        var cursor = from
        for ((start, stop) in taken) {
            if (start > cursor) gaps += cursor to minOf(start, to)
            cursor = maxOf(cursor, stop)
            if (cursor >= to) break
        }
        if (cursor < to) gaps += cursor to to
        return gaps.filter { it.second > it.first }
    }

    /**
     * Where a step of [duration] minutes fits best: the free start nearest [pref] between
     * [earliest] and [latest] (later is better than earlier), shortened to no less than [min] when
     * no stretch is long enough. Start and length, or null.
     */
    private fun place(items: List<Item>, wake: Int, end: Int, pref: Int, duration: Int, min: Int, earliest: Int, latest: Int): Pair<Int, Int>? {
        var best: Triple<Int, Int, Double>? = null
        for ((from, to) in gaps(items, wake, end)) {
            val lo = maxOf(from, earliest)
            val room = to - lo
            if (room < min || lo > latest) continue
            val length = minOf(duration, room)
            val hi = minOf(to - length, latest)
            if (hi < lo) continue
            val start = pref.coerceIn(lo, hi)
            val distance = start - pref
            // Earlier than usual costs more than later; a shortened step costs more than either.
            val cost = (if (distance < 0) -distance * 1.5 else distance.toDouble()) + (duration - length) * 3.0
            if (best == null || cost < best.third) best = Triple(start, length, cost)
        }
        return best?.let { it.first to it.second }
    }

    private val BREAKFAST = Regex("""\b(breakfast|brunch)\b""")
    private val LUNCH = Regex("""\blunch""")
    private val DINNER = Regex("""\b(dinner|supper)\b""")
}
