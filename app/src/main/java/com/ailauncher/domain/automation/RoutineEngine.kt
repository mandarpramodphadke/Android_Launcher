package com.ailauncher.domain.automation

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

interface RoutineRepository {
    /** Newest first. */
    val routines: Flow<List<Routine>>
    suspend fun all(): List<Routine>
    suspend fun get(id: Long): Routine?

    /** Inserts ([Routine.id] 0) or updates; returns the id. */
    suspend fun save(routine: Routine): Long
    suspend fun delete(id: Long)
    suspend fun setEnabled(id: Long, enabled: Boolean)
    suspend fun markRun(id: Long, atMillis: Long)

    /** Newest first, bounded ([RoutineEngine.MAX_HISTORY]). */
    val history: Flow<List<RoutineRun>>
    suspend fun record(run: RoutineRun)
    suspend fun clearHistory()
}

/** What an action did: [ok] and a short technical [detail] (no personal content). */
data class ActionOutcome(val ok: Boolean, val detail: String)

/** The phone side of the engine (implemented in data/automation with Android APIs). */
interface RoutineDevice {
    /** AI Launcher is on screen, so it may open folders, apps and pages. */
    val onScreen: Boolean
    suspend fun perform(action: RoutineAction): ActionOutcome

    /** A notification that asks before running ("Run" and "Skip"); false when notifications are off. */
    fun ask(routine: Routine, why: String): Boolean

    /** A notification whose tap runs the routine (Android blocks opening things from the background). */
    fun deliver(routine: Routine, why: String): Boolean
}

/** Arms alarms for time and calendar triggers. */
interface RoutineScheduler {
    suspend fun reschedule(routines: List<Routine>)
}

/**
 * Matches what happens on the phone against the user's routines and runs them. Routines started
 * by the user (run now, or confirmed) run at once; others ask first when set to, and are sent as a
 * notification when they would need to open something while AI Launcher isn't on screen.
 */
class RoutineEngine(
    private val repository: RoutineRepository,
    private val device: RoutineDevice,
    private val scheduler: RoutineScheduler,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val mutex = Mutex()
    private var lastBattery: RoutineEvent.Battery? = null
    private val lastFired = HashMap<Long, Long>()

    suspend fun onEvent(event: RoutineEvent): List<RoutineRun> = mutex.withLock {
        val previous = if (event is RoutineEvent.Battery) lastBattery else null
        if (event is RoutineEvent.Battery) lastBattery = event
        val now = clock()
        val runs = repository.all()
            .filter { RoutineRules.matches(it, event, previous) }
            // A Bluetooth device appears as several outputs, and the charger can flicker: once a minute is enough.
            .filter { routine -> userStarted(event) || lastFired[routine.id]?.let { now - it < COOLDOWN_MILLIS } != true }
            .map { routine ->
                lastFired[routine.id] = now
                handle(routine, event, now)
            }
        if (event is RoutineEvent.Scheduled) scheduler.reschedule(repository.all())
        runs
    }

    private suspend fun handle(routine: Routine, event: RoutineEvent, now: Long): RoutineRun {
        val why = when (event) {
            is RoutineEvent.Manual -> "Run by you"
            is RoutineEvent.Confirmed -> "Confirmed by you"
            else -> RoutineRules.describe(routine.trigger)
        }
        fun run(outcome: RunOutcome, detail: String? = null) = RoutineRun(
            routineId = routine.id,
            routineName = routine.name,
            atMillis = now,
            trigger = why,
            outcome = outcome,
            detail = detail,
        )
        if (!userStarted(event) && routine.askFirst) {
            val asked = device.ask(routine, why)
            return (if (asked) run(RunOutcome.ASKED) else run(RunOutcome.FAILED, NOTIFICATIONS_OFF)).also { repository.record(it) }
        }
        if (!userStarted(event) && !device.onScreen && routine.actions.any(RoutineRules::needsForeground)) {
            val sent = device.deliver(routine, why)
            return (if (sent) run(RunOutcome.SENT_AS_NOTIFICATION, "AI Launcher wasn't on screen") else run(RunOutcome.FAILED, NOTIFICATIONS_OFF))
                .also { repository.record(it) }
        }
        val outcomes = routine.actions.map { action ->
            runCatching { device.perform(action) }.getOrElse { ActionOutcome(false, "${RoutineRules.describe(action)}: ${it.javaClass.simpleName}") }
        }
        val done = outcomes.count { it.ok }
        val outcome = when (done) {
            outcomes.size -> RunOutcome.DONE
            0 -> RunOutcome.FAILED
            else -> RunOutcome.PARTLY
        }
        repository.markRun(routine.id, now)
        return run(outcome, outcomes.joinToString("; ") { it.detail }).also { repository.record(it) }
    }

    /** The user skipped a routine that asked first. */
    suspend fun skip(routineId: Long) {
        val routine = repository.get(routineId) ?: return
        repository.record(RoutineRun(routineId = routineId, routineName = routine.name, atMillis = clock(), trigger = "Skipped by you", outcome = RunOutcome.SKIPPED))
    }

    private fun userStarted(event: RoutineEvent) = event is RoutineEvent.Manual || event is RoutineEvent.Confirmed

    companion object {
        const val COOLDOWN_MILLIS = 60_000L
        const val MAX_HISTORY = 200
        const val NOTIFICATIONS_OFF = "Notifications are off, so it couldn't ask"
    }
}
