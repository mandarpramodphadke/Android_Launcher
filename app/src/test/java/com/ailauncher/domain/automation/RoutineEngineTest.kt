package com.ailauncher.domain.automation

import com.ailauncher.domain.model.AppCategory
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Test
import java.time.DayOfWeek
import java.time.ZoneOffset
import java.time.ZonedDateTime

/** SMART_ROUTINES: triggers fire when they should and only then; the engine asks, notifies or runs. */
class RoutineEngineTest {

    // ------------------------------------------------------------------------------- rules

    @Test
    fun timeTriggersFindTheNextDay() {
        val mondayMorning = ZonedDateTime.of(2026, 11, 30, 8, 0, 0, 0, ZoneOffset.UTC) // a Monday
        val work = RoutineTrigger.AtTime(9, 0, RoutineRules.WEEKDAYS)
        assertThat(RoutineRules.nextTime(work, mondayMorning)).isEqualTo(mondayMorning.withHour(9))
        // After 9 on Friday, the next one is Monday.
        val fridayNoon = ZonedDateTime.of(2026, 12, 4, 12, 0, 0, 0, ZoneOffset.UTC)
        assertThat(RoutineRules.nextTime(work, fridayNoon)).isEqualTo(ZonedDateTime.of(2026, 12, 7, 9, 0, 0, 0, ZoneOffset.UTC))
        // Exactly at the time: the next one, not this one (no double run).
        assertThat(RoutineRules.nextTime(work, mondayMorning.withHour(9))?.dayOfWeek).isEqualTo(DayOfWeek.TUESDAY)
        // Every day, and only time triggers have a time.
        assertThat(RoutineRules.nextTime(RoutineTrigger.AtTime(22, 30), mondayMorning)).isEqualTo(mondayMorning.withHour(22).withMinute(30))
        assertThat(RoutineRules.nextTime(RoutineTrigger.Manual, mondayMorning)).isNull()
    }

    private fun routine(id: Long, trigger: RoutineTrigger, enabled: Boolean = true, askFirst: Boolean = false, vararg actions: RoutineAction) =
        Routine(id = id, name = "R$id", enabled = enabled, trigger = trigger, actions = actions.toList().ifEmpty { listOf(RoutineAction.Notify("hi")) }, askFirst = askFirst)

    @Test
    fun batteryFiresOnceWhenTheLevelIsCrossed() {
        val low = routine(1, RoutineTrigger.BatteryBelow(20))
        val at = { p: Int, charging: Boolean -> RoutineEvent.Battery(p, charging) }
        // The app starting with the battery already low isn't a crossing.
        assertThat(RoutineRules.matches(low, at(15, false), previous = null)).isFalse()
        assertThat(RoutineRules.matches(low, at(19, false), at(20, false))).isTrue()
        assertThat(RoutineRules.matches(low, at(18, false), at(19, false))).isFalse()
        assertThat(RoutineRules.matches(low, at(19, true), at(20, true))).isFalse()
        assertThat(RoutineRules.matches(low.copy(enabled = false), at(19, false), at(20, false))).isFalse()
    }

    @Test
    fun audioDevicesMatchByKindAndName() {
        val car = routine(1, RoutineTrigger.AudioDevice(AudioDeviceKind.CAR))
        val bluetooth = routine(2, RoutineTrigger.AudioDevice(AudioDeviceKind.BLUETOOTH))
        val any = routine(3, RoutineTrigger.AudioDevice(AudioDeviceKind.ANY))
        val buds = routine(4, RoutineTrigger.AudioDevice(AudioDeviceKind.BLUETOOTH, nameContains = "buds"))
        val carEvent = RoutineEvent.AudioConnected(AudioDeviceKind.CAR, "Hyundai Creta")
        val budsEvent = RoutineEvent.AudioConnected(AudioDeviceKind.BLUETOOTH, "Galaxy Buds2")
        assertThat(RoutineRules.matches(car, carEvent)).isTrue()
        assertThat(RoutineRules.matches(car, budsEvent)).isFalse()
        assertThat(RoutineRules.matches(bluetooth, carEvent)).isTrue()
        assertThat(RoutineRules.matches(any, RoutineEvent.AudioConnected(AudioDeviceKind.HEADPHONES, null))).isTrue()
        assertThat(RoutineRules.matches(buds, budsEvent)).isTrue()
        assertThat(RoutineRules.matches(buds, RoutineEvent.AudioConnected(AudioDeviceKind.BLUETOOTH, "JBL Flip"))).isFalse()
        // A car is recognised by car mode or its Bluetooth name.
        assertThat(RoutineRules.audioKind(bluetooth = true, wired = false, name = "My Car", carMode = false)).isEqualTo(AudioDeviceKind.CAR)
        assertThat(RoutineRules.audioKind(bluetooth = true, wired = false, name = "Hyundai Creta", carMode = false)).isEqualTo(AudioDeviceKind.CAR)
        assertThat(RoutineRules.audioKind(bluetooth = true, wired = false, name = "Galaxy Buds2", carMode = false)).isEqualTo(AudioDeviceKind.BLUETOOTH)
        assertThat(RoutineRules.audioKind(bluetooth = false, wired = true, name = null, carMode = false)).isEqualTo(AudioDeviceKind.HEADPHONES)
        assertThat(RoutineRules.audioKind(bluetooth = true, wired = false, name = "Speaker", carMode = true)).isEqualTo(AudioDeviceKind.CAR)
        assertThat(RoutineRules.audioKind(bluetooth = false, wired = false, name = "Phone speaker", carMode = false)).isNull()
    }

    @Test
    fun otherTriggersAndSchedules() {
        val app = routine(1, RoutineTrigger.AppOpened("com.spotify.music", "Spotify"))
        assertThat(RoutineRules.matches(app, RoutineEvent.AppOpened("com.spotify.music"))).isTrue()
        assertThat(RoutineRules.matches(app, RoutineEvent.AppOpened("com.whatsapp"))).isFalse()
        val charger = routine(2, RoutineTrigger.Charger(connected = false))
        assertThat(RoutineRules.matches(charger, RoutineEvent.ChargerChanged(false))).isTrue()
        assertThat(RoutineRules.matches(charger, RoutineEvent.ChargerChanged(true))).isFalse()
        val time = routine(3, RoutineTrigger.AtTime(9, 0))
        assertThat(RoutineRules.matches(time, RoutineEvent.Scheduled(3))).isTrue()
        assertThat(RoutineRules.matches(time, RoutineEvent.Scheduled(4))).isFalse()
        // A routine that is off still runs when the user runs it.
        val off = routine(5, RoutineTrigger.Manual, enabled = false)
        assertThat(RoutineRules.matches(off, RoutineEvent.Manual(5))).isTrue()
        assertThat(RoutineRules.matches(off, RoutineEvent.Scheduled(5))).isFalse()
    }

    @Test
    fun validationAndSerialisation() {
        val ok = RoutineRules.templates()
        ok.forEach { assertThat(RoutineRules.problem(it)).isNull() }
        assertThat(ok.all { it.askFirst }).isTrue()
        assertThat(RoutineRules.problem(ok[0].copy(name = " "))).isEqualTo("Give the routine a name.")
        assertThat(RoutineRules.problem(ok[0].copy(actions = emptyList()))).isEqualTo("Add at least one action.")
        assertThat(RoutineRules.problem(ok[0].copy(trigger = RoutineTrigger.AtTime(25, 0)))).isEqualTo("Pick a valid time.")
        assertThat(RoutineRules.problem(ok[0].copy(trigger = RoutineTrigger.BatteryBelow(99)))).contains("between 5% and 90%")
        assertThat(RoutineRules.problem(ok[0].copy(actions = List(6) { RoutineAction.ShowAgenda }))).contains("5 actions at most")
        // Every trigger and action survives the round trip through the stored JSON.
        val triggers = listOf(
            RoutineTrigger.AtTime(9, 30, RoutineRules.WEEKDAYS), RoutineTrigger.BatteryBelow(15), RoutineTrigger.Charger(true),
            RoutineTrigger.AudioDevice(AudioDeviceKind.CAR, "Creta"), RoutineTrigger.BeforeEvent(10), RoutineTrigger.AppOpened("a.b", "B"), RoutineTrigger.Manual,
        )
        triggers.forEach { assertThat(RoutineRules.decodeTrigger(RoutineRules.encodeTrigger(it))).isEqualTo(it) }
        val actions = listOf(
            RoutineAction.OpenFolder("Work"), RoutineAction.OpenApp("a.b", "B"), RoutineAction.SuggestApps(AppCategory.TRAVEL), RoutineAction.MinimalHome(true),
            RoutineAction.DoNotDisturb(false), RoutineAction.Notify("Take medicine"), RoutineAction.ShowAgenda, RoutineAction.BatterySaverSettings,
        )
        assertThat(RoutineRules.decodeActions(RoutineRules.encodeActions(actions))).isEqualTo(actions)
        assertThat(RoutineRules.encodeTrigger(RoutineTrigger.BatteryBelow(15))).isEqualTo("""{"type":"battery_below","percent":15}""")
        // Unknown kinds (a newer version's) aren't misread.
        assertThat(RoutineRules.decodeTrigger("""{"type":"wifi_connected","ssid":"x"}""")).isNull()
        assertThat(RoutineRules.preview(ok[0])).isEqualTo("At 09:00 on weekdays → open the Work folder. Asks first.")
    }

    // ------------------------------------------------------------------------------ engine

    private class FakeRepo(vararg initial: Routine) : RoutineRepository {
        val items = MutableStateFlow(initial.toList())
        val runs = mutableListOf<RoutineRun>()
        override val routines: Flow<List<Routine>> = items
        override suspend fun all() = items.value
        override suspend fun get(id: Long) = items.value.firstOrNull { it.id == id }
        override suspend fun save(routine: Routine): Long = routine.id.also { items.value = items.value.filter { r -> r.id != it } + routine }
        override suspend fun delete(id: Long) { items.value = items.value.filter { it.id != id } }
        override suspend fun setEnabled(id: Long, enabled: Boolean) { items.value = items.value.map { if (it.id == id) it.copy(enabled = enabled) else it } }
        override suspend fun markRun(id: Long, atMillis: Long) { items.value = items.value.map { if (it.id == id) it.copy(lastRunAt = atMillis) else it } }
        override val history: Flow<List<RoutineRun>> = MutableStateFlow(emptyList())
        override suspend fun record(run: RoutineRun) { runs += run }
        override suspend fun clearHistory() = runs.clear()
    }

    private class FakeDevice(var onScreen0: Boolean = false, val notificationsOn: Boolean = true) : RoutineDevice {
        val performed = mutableListOf<RoutineAction>()
        val asked = mutableListOf<Long>()
        val delivered = mutableListOf<Long>()
        override val onScreen: Boolean get() = onScreen0
        override suspend fun perform(action: RoutineAction): ActionOutcome {
            performed += action
            return if (action is RoutineAction.DoNotDisturb) ActionOutcome(false, "Do Not Disturb access isn't granted") else ActionOutcome(true, "ok")
        }
        override fun ask(routine: Routine, why: String) = notificationsOn.also { if (it) asked += routine.id }
        override fun deliver(routine: Routine, why: String) = notificationsOn.also { if (it) delivered += routine.id }
    }

    private class FakeScheduler : RoutineScheduler {
        var calls = 0
        override suspend fun reschedule(routines: List<Routine>) { calls++ }
    }

    @Test
    fun askFirstAsksAndConfirmingRuns() = runBlocking {
        val bedtime = routine(1, RoutineTrigger.AtTime(22, 30), askFirst = true, actions = arrayOf(RoutineAction.MinimalHome(true), RoutineAction.DoNotDisturb(true)))
        val repo = FakeRepo(bedtime)
        val device = FakeDevice()
        val scheduler = FakeScheduler()
        val engine = RoutineEngine(repo, device, scheduler, clock = { 1_000_000 })
        val asked = engine.onEvent(RoutineEvent.Scheduled(1)).single()
        assertThat(asked.outcome).isEqualTo(RunOutcome.ASKED)
        assertThat(device.asked).containsExactly(1L)
        assertThat(device.performed).isEmpty()
        assertThat(scheduler.calls).isEqualTo(1) // the next 22:30 is armed
        // "Run" in the notification: the actions run; DND without access is reported, not hidden.
        val ran = engine.onEvent(RoutineEvent.Confirmed(1)).single()
        assertThat(device.performed).containsExactly(RoutineAction.MinimalHome(true), RoutineAction.DoNotDisturb(true)).inOrder()
        assertThat(ran.outcome).isEqualTo(RunOutcome.PARTLY)
        assertThat(ran.detail).isEqualTo("ok; Do Not Disturb access isn't granted")
        assertThat(repo.items.value.single().lastRunAt).isEqualTo(1_000_000)
        engine.skip(1)
        assertThat(repo.runs.last().outcome).isEqualTo(RunOutcome.SKIPPED)
    }

    @Test
    fun openingThingsWaitsForATapUnlessOnScreen() = runBlocking {
        val work = routine(1, RoutineTrigger.AtTime(9, 0), askFirst = false, actions = arrayOf(RoutineAction.OpenFolder("Work")))
        val suggest = routine(2, RoutineTrigger.AudioDevice(AudioDeviceKind.CAR), askFirst = false, actions = arrayOf(RoutineAction.SuggestApps(AppCategory.TRAVEL)))
        val device = FakeDevice(onScreen0 = false)
        var now = 0L
        val engine = RoutineEngine(FakeRepo(work, suggest), device, FakeScheduler(), clock = { now })
        assertThat(engine.onEvent(RoutineEvent.Scheduled(1)).single().outcome).isEqualTo(RunOutcome.SENT_AS_NOTIFICATION)
        assertThat(device.delivered).containsExactly(1L)
        assertThat(device.performed).isEmpty()
        // Suggestions wait on the home screen, so they run in the background.
        assertThat(engine.onEvent(RoutineEvent.AudioConnected(AudioDeviceKind.CAR, "Creta")).single().outcome).isEqualTo(RunOutcome.DONE)
        // A Bluetooth device reports several outputs at once: one run a minute at most.
        now += 10_000
        assertThat(engine.onEvent(RoutineEvent.AudioConnected(AudioDeviceKind.CAR, "Creta"))).isEmpty()
        now += RoutineEngine.COOLDOWN_MILLIS
        assertThat(engine.onEvent(RoutineEvent.AudioConnected(AudioDeviceKind.CAR, "Creta"))).hasSize(1)
        // On screen, it opens straight away.
        device.onScreen0 = true
        now += RoutineEngine.COOLDOWN_MILLIS
        assertThat(engine.onEvent(RoutineEvent.Scheduled(1)).single().outcome).isEqualTo(RunOutcome.DONE)
        assertThat(device.performed.last()).isEqualTo(RoutineAction.OpenFolder("Work"))
    }

    @Test
    fun withoutNotificationsItSaysWhyAndManualRunsAlways() = runBlocking {
        val r = routine(1, RoutineTrigger.Charger(true), askFirst = true)
        val repo = FakeRepo(r)
        val engine = RoutineEngine(repo, FakeDevice(notificationsOn = false), FakeScheduler())
        val run = engine.onEvent(RoutineEvent.ChargerChanged(true)).single()
        assertThat(run.outcome).isEqualTo(RunOutcome.FAILED)
        assertThat(run.detail).isEqualTo(RoutineEngine.NOTIFICATIONS_OFF)
        // The user's own "Run now" never asks and ignores the cooldown.
        assertThat(engine.onEvent(RoutineEvent.Manual(1)).single().outcome).isEqualTo(RunOutcome.DONE)
        assertThat(engine.onEvent(RoutineEvent.Manual(1)).single().outcome).isEqualTo(RunOutcome.DONE)
        assertThat(repo.runs).hasSize(3)
    }
}
