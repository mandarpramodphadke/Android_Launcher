package com.ailauncher.domain.action

import com.ailauncher.domain.ai.ToolCommand
import java.time.Instant
import java.time.ZoneId

/**
 * AI_CORE (1.12): pure rules of the tool pipeline. How long a tool may run, whether a reading
 * shows that an action really happened, and which calls in one reply repeat an earlier one.
 */
object ToolChecks {
    /** Reading tools may scan storage or the calendar; actions only hand an intent to Android. */
    const val READ_TIMEOUT_MILLIS = 30_000L
    const val ACTION_TIMEOUT_MILLIS = 15_000L

    fun timeoutMillis(command: ToolCommand): Long = if (command.isReadOnly) READ_TIMEOUT_MILLIS else ACTION_TIMEOUT_MILLIS

    /** Reading again can't do harm; an action is never repeated by itself (it might run twice). */
    fun mayRetry(command: ToolCommand, error: Throwable): Boolean =
        command.isReadOnly && ToolError.of(error) == ToolError.FAILED

    /**
     * Whether Android's next alarm ([nextTriggerMillis], from AlarmManager.getNextAlarmClock) is
     * the one just asked for: the same hour and minute, within the coming week.
     */
    fun alarmMatches(nextTriggerMillis: Long?, hour: Int, minute: Int, nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Boolean {
        nextTriggerMillis ?: return false
        if (nextTriggerMillis < nowMillis || nextTriggerMillis - nowMillis > 8L * 24 * 3_600_000) return false
        val at = Instant.ofEpochMilli(nextTriggerMillis).atZone(zone)
        return at.hour == hour && at.minute == minute
    }

    /** Indexes of calls that repeat an earlier call of the same reply (the 1.7B model sometimes doubles one). */
    fun <T> repeats(calls: List<T>): Set<Int> {
        val seen = HashSet<T>()
        return calls.indices.filterTo(HashSet()) { !seen.add(calls[it]) }
    }
}
