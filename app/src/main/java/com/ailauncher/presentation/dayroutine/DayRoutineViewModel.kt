package com.ailauncher.presentation.dayroutine

import android.content.Context
import android.text.format.DateFormat
import androidx.lifecycle.ViewModel
import com.ailauncher.BuildConfig
import androidx.lifecycle.viewModelScope
import com.ailauncher.domain.dayroutine.DayRecord
import com.ailauncher.domain.dayroutine.DayRoutineRepository
import com.ailauncher.domain.dayroutine.DayRoutineRules
import com.ailauncher.domain.dayroutine.DaySchedule
import com.ailauncher.domain.dayroutine.DayView
import com.ailauncher.domain.dayroutine.GridCell
import com.ailauncher.domain.dayroutine.RoutineHoliday
import com.ailauncher.domain.dayroutine.RoutineStats
import com.ailauncher.domain.dayroutine.RoutineStep
import com.ailauncher.domain.repository.SettingsRepository
import com.ailauncher.domain.util.bestEffort
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZonedDateTime
import javax.inject.Inject

/** [holidays]: only with ROUTINE_HOLIDAYS. */
enum class DayRoutineTab(val label: String, val holidays: Boolean = false) {
    TODAY("Today"), HISTORY("History"), SCHEDULES("Schedules"), HOLIDAYS("Holidays", holidays = true);

    companion object {
        /** The tabs this build shows. */
        fun shown(holidays: Boolean = BuildConfig.ROUTINE_HOLIDAYS): List<DayRoutineTab> = entries.filter { holidays || !it.holidays }
    }
}

/** A day picked in the grid: its record, what was ticked off and (ROUTINE_HOLIDAYS) its holiday. */
data class PickedDay(val date: LocalDate, val record: DayRecord?, val doneTitles: List<String>, val holiday: RoutineHoliday? = null)

data class DayRoutineUi(
    val loaded: Boolean = false,
    val today: DayView = DayView(LocalDate.now(), null, emptyList()),
    val schedules: List<DaySchedule> = emptyList(),
    val grid: List<List<GridCell?>> = emptyList(),
    val stats: RoutineStats = RoutineStats(0, 0, null, 0, 0),
    val use24Hour: Boolean = true,
    val picked: PickedDay? = null,
    /** ROUTINE_HOLIDAYS: every holiday kept, sorted by its first day. */
    val holidays: List<RoutineHoliday> = emptyList(),
) {
    val upcomingHolidays: List<RoutineHoliday> get() = DayRoutineRules.upcoming(holidays, today.date)
    val pastHolidays: List<RoutineHoliday> get() = DayRoutineRules.past(holidays, today.date)

    /** The next holiday starting within a week (not today's), for a line on Today. */
    val soonHoliday: RoutineHoliday?
        get() = upcomingHolidays.firstOrNull { it.start.isAfter(today.date) && !it.start.isAfter(today.date.plusDays(SOON_DAYS)) }

    private companion object {
        const val SOON_DAYS = 7L
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DayRoutineViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: DayRoutineRepository,
    settings: SettingsRepository,
) : ViewModel() {

    /** Every minute, so "now", "next" and "missed" move with the clock (and the day rolls over). */
    private val clock: Flow<ZonedDateTime> = flow {
        while (true) {
            val now = ZonedDateTime.now()
            emit(now)
            delay(60_000L - (now.second * 1000L + now.nano / 1_000_000L))
        }
    }

    private val day: Flow<LocalDate> = clock.map { it.toLocalDate() }.distinctUntilChanged()
    private val checksToday: Flow<Pair<LocalDate, Map<Long, Long>>> = day.flatMapLatest { d -> repository.checks(d).map { d to it } }
    private val pickedDate = MutableStateFlow<LocalDate?>(null)

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages: Flow<String> = _messages.receiveAsFlow()

    val ui: StateFlow<DayRoutineUi> = combine(
        clock,
        repository.schedules,
        checksToday,
        repository.records,
        combine(settings.launcherSettings, pickedDate, pickedTitles(), repository.holidays) { s, p, t, h -> Extras(s.use24HourClock, p, t, h) },
    ) { now, schedules, (date, done), records, extras ->
        val nowMinutes = now.hour * 60 + now.minute
        val holidays = extras.holidays
        DayRoutineUi(
            loaded = true,
            today = DayRoutineRules.dayView(date, schedules, holidays, done, nowMinutes),
            schedules = schedules,
            grid = DayRoutineRules.grid(records, date, holidays = holidays),
            stats = DayRoutineRules.stats(records, date),
            use24Hour = extras.use24Hour ?: DateFormat.is24HourFormat(context),
            picked = extras.picked?.let { PickedDay(it, records[it], extras.titles, DayRoutineRules.holidayOn(it, holidays)) },
            holidays = holidays,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DayRoutineUi())

    private data class Extras(val use24Hour: Boolean?, val picked: LocalDate?, val titles: List<String>, val holidays: List<RoutineHoliday>)

    /** The titles ticked off on the picked day (kept with the check, so deleted steps still show). */
    private fun pickedTitles(): Flow<List<String>> = pickedDate.flatMapLatest { d ->
        if (d == null) flowOf(emptyList()) else repository.checkTitles(d)
    }

    init {
        // Fill in the days since the routine was last opened, so missed days show in the grid.
        viewModelScope.launch { bestEffort { repository.refresh(LocalDate.now()) } }
    }

    fun toggle(step: RoutineStep) {
        val view = ui.value.today
        val done = view.steps.firstOrNull { it.step.id == step.id }?.doneAt != null
        viewModelScope.launch { repository.setDone(view.date, step, !done) }
    }

    fun pick(date: LocalDate?) {
        pickedDate.value = if (pickedDate.value == date) null else date
    }

    /** Saves [schedule]; returns the reason it can't be saved, or null. */
    fun save(schedule: DaySchedule): String? {
        val problem = DayRoutineRules.problem(schedule, ui.value.schedules)
        if (problem != null) return problem
        viewModelScope.launch {
            repository.save(schedule)
            _messages.send("\"${schedule.name.trim()}\" saved")
        }
        return null
    }

    fun delete(schedule: DaySchedule) {
        viewModelScope.launch {
            repository.delete(schedule.id)
            _messages.send("\"${schedule.name}\" deleted")
        }
    }

    fun setRemind(schedule: DaySchedule, on: Boolean) {
        viewModelScope.launch { repository.save(schedule.copy(remind = on)) }
    }

    /** Adds the example schedules for the days that aren't in a schedule yet. */
    fun addExamples() {
        viewModelScope.launch {
            val taken = ui.value.schedules.flatMap { it.days }.toSet()
            val added = DayRoutineRules.templates()
                .map { it.copy(days = it.days - taken) }
                .filter { it.days.isNotEmpty() }
            added.forEach { repository.save(it) }
            _messages.send(if (added.isEmpty()) "Every day already has a schedule" else "Examples added: change them to fit your day")
        }
    }

    // ----------------------------------------------------------------- ROUTINE_HOLIDAYS

    /** Saves [holiday]; returns the reason it can't be saved, or null. */
    fun saveHoliday(holiday: RoutineHoliday): String? {
        val problem = DayRoutineRules.holidayProblem(holiday, ui.value.holidays, ui.value.today.date)
        if (problem != null) return problem
        viewModelScope.launch {
            repository.saveHoliday(holiday)
            val dates = DayRoutineRules.datesText(holiday, ui.value.today.date)
            _messages.send(if (holiday.days == 1L) "$dates is a holiday: your routine is blank that day" else "$dates are holidays: your routine is blank on those days")
        }
        return null
    }

    fun deleteHoliday(holiday: RoutineHoliday) {
        viewModelScope.launch {
            repository.deleteHoliday(holiday.id)
            _messages.send("\"${holiday.label}\" deleted")
        }
    }

    /** "Mark today as a holiday": a one-day holiday for today. */
    fun holidayToday() {
        val today = ui.value.today.date
        saveHoliday(RoutineHoliday(start = today))?.let { problem -> viewModelScope.launch { _messages.send(problem) } }
    }

    /** "It's not a holiday": today is taken out of its holiday (a longer one is shortened or split). */
    fun endHolidayToday() {
        val today = ui.value.today.date
        val cut = DayRoutineRules.cut(ui.value.holidays, today, today)
        if (cut.isEmpty) return
        viewModelScope.launch {
            cut.delete.forEach { repository.deleteHoliday(it.id) }
            cut.save.forEach { repository.saveHoliday(it) }
            _messages.send("Today isn't a holiday any more: your routine is back")
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
            repository.refresh(LocalDate.now())
            _messages.send("History cleared")
        }
    }
}
