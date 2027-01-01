package com.ailauncher.data.dayroutine

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ailauncher.BuildConfig
import com.ailauncher.data.local.AppDatabase
import com.ailauncher.data.local.entity.DayScheduleEntity
import com.ailauncher.domain.dayroutine.DayRecord
import com.ailauncher.domain.dayroutine.DayRoutineRules
import com.ailauncher.domain.dayroutine.DaySchedule
import com.ailauncher.domain.dayroutine.RoutineHoliday
import com.ailauncher.domain.dayroutine.RoutineStep
import com.ailauncher.domain.dayroutine.StepKind
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId

/** The daily routine through the real repository and Room (DAILY_ROUTINE, 1.16). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = Application::class)
class DayRoutineRepositoryTest {

    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    private val repository = DayRoutineRepositoryImpl(db)
    private val today = LocalDate.now()

    @After
    fun tearDown() = db.close()

    private fun everyDay(vararg steps: RoutineStep) = DaySchedule(name = "Every day", days = java.time.DayOfWeek.entries.toSet(), steps = steps.toList())

    @Test
    fun editingAScheduleKeepsWhatWasTickedOff() = runTest {
        repository.save(everyDay(RoutineStep(title = "Wake up", kind = StepKind.WAKE, startMinutes = 390), RoutineStep(title = "Gym", kind = StepKind.EXERCISE, startMinutes = 420, durationMinutes = 60)))
        val saved = repository.schedules().single()
        val gym = saved.steps.first { it.title == "Gym" }
        repository.setDone(today, gym, done = true, at = 1)
        assertThat(repository.records.first()[today]).isEqualTo(DayRecord(today, "Every day", 2, 1))

        // Rename the gym, move wake-up, add a step: the gym stays ticked; today counts 3 steps now.
        repository.save(
            saved.copy(
                steps = saved.steps.map { if (it.id == gym.id) it.copy(title = "Gym (legs)") else it.copy(startMinutes = 400) } +
                    RoutineStep(title = "Bed", kind = StepKind.BED, startMinutes = 1350),
            ),
        )
        val edited = repository.schedules().single()
        assertThat(edited.steps.map { it.title }).containsExactly("Wake up", "Gym (legs)", "Bed").inOrder()
        assertThat(edited.steps.first { it.title == "Gym (legs)" }.id).isEqualTo(gym.id)
        assertThat(repository.checks(today).first().keys).containsExactly(gym.id)
        assertThat(repository.records.first()[today]).isEqualTo(DayRecord(today, "Every day", 3, 1))

        // Deleting the ticked step: it no longer counts.
        repository.save(edited.copy(steps = edited.steps.filter { it.id != gym.id }))
        assertThat(repository.records.first()[today]).isEqualTo(DayRecord(today, "Every day", 2, 0))
        // Its title stays in the day's ticks, so the history still reads.
        assertThat(repository.checkTitles(today).first()).containsExactly("Gym")
    }

    @Test
    fun untickingAndHistory() = runTest {
        repository.save(everyDay(RoutineStep(title = "Read", startMinutes = 1260)))
        val read = repository.schedules().single().steps.single()
        repository.setDone(today, read, done = true, at = 5)
        assertThat(repository.records.first()[today]?.complete).isTrue()
        repository.setDone(today, read, done = false)
        assertThat(repository.records.first()[today]?.done).isEqualTo(0)
        repository.clearHistory()
        assertThat(repository.records.first()).isEmpty()
        assertThat(repository.schedules()).hasSize(1)
    }

    @Test
    fun refreshFillsInMissedDaysButNotBeforeTheFirstSchedule() = runTest {
        // A schedule made five days ago, never opened since.
        val created = today.minusDays(5).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val id = db.dayRoutineDao().insertSchedule(DayScheduleEntity(name = "Every day", days = "1,2,3,4,5,6,7", remind = false, createdAt = created, updatedAt = created))
        db.dayRoutineDao().insertStep(com.ailauncher.data.local.entity.DayStepEntity(scheduleId = id, title = "Walk", kind = "EXERCISE", startMinutes = 480, durationMinutes = 30))
        repository.refresh(today)
        val records = repository.records.first()
        assertThat(records.keys).containsExactlyElementsIn((0L..5L).map { today.minusDays(it) })
        assertThat(records.values.all { it.total == 1 && it.done == 0 }).isTrue()
        val stats = DayRoutineRules.stats(records, today)
        assertThat(stats.currentStreak).isEqualTo(0)
        assertThat(stats.completion).isEqualTo(0f)
        // Running it again changes nothing.
        repository.refresh(today)
        assertThat(repository.records.first()).isEqualTo(records)
    }

    @Test
    fun deletingAScheduleKeepsThePast() = runTest {
        repository.save(everyDay(RoutineStep(title = "Run", startMinutes = 420)))
        val schedule = repository.schedules().single()
        val yesterday = today.minusDays(1)
        repository.setDone(yesterday, schedule.steps.single(), done = true, at = 1)
        repository.delete(schedule.id)
        assertThat(repository.schedules()).isEmpty()
        assertThat(repository.records.first()[yesterday]).isEqualTo(DayRecord(yesterday, "Every day", 1, 1))
        assertThat(repository.records.first()[today]?.total).isEqualTo(0)
    }

    @Test
    fun aHolidayBlanksTheDayAndKeepsTheStreak() = runTest {
        assumeTrue(BuildConfig.ROUTINE_HOLIDAYS)
        repository.save(everyDay(RoutineStep(title = "Wake up", kind = StepKind.WAKE, startMinutes = 390)))
        val step = repository.schedules().single().steps.single()
        repository.setDone(today, step, done = true, at = 1)
        assertThat(repository.records.first()[today]).isEqualTo(DayRecord(today, "Every day", 1, 1))

        // Today becomes a holiday: nothing to do, so the day doesn't count (and doesn't break a streak).
        val id = repository.saveHoliday(RoutineHoliday(name = " Diwali ", start = today, end = today.plusDays(2)))
        val saved = repository.holidays().single()
        assertThat(saved.id).isEqualTo(id)
        assertThat(saved.name).isEqualTo("Diwali")
        assertThat(repository.holidays.first()).containsExactly(saved)
        assertThat(repository.records.first()[today]).isEqualTo(DayRecord(today, "", 0, 0))
        // What was ticked is kept: deleting the holiday brings the day back as it was.
        repository.deleteHoliday(id)
        assertThat(repository.holidays()).isEmpty()
        assertThat(repository.records.first()[today]).isEqualTo(DayRecord(today, "Every day", 1, 1))

        // Editing one moves it (today is no longer in it).
        val later = repository.saveHoliday(RoutineHoliday(start = today))
        repository.saveHoliday(repository.holidays().single().copy(start = today.plusDays(5), end = today.plusDays(6)))
        assertThat(repository.holidays().single().id).isEqualTo(later)
        assertThat(repository.holidays().single().start).isEqualTo(today.plusDays(5))
        assertThat(repository.records.first()[today]).isEqualTo(DayRecord(today, "Every day", 1, 1))
    }

    @Test
    fun holidaysAreOffWithTheFeatureOff() = runTest {
        assumeTrue(!BuildConfig.ROUTINE_HOLIDAYS)
        assertThat(repository.saveHoliday(RoutineHoliday(start = today))).isEqualTo(0L)
        assertThat(db.dayRoutineDao().holidays()).isEmpty()
        assertThat(repository.holidays.first()).isEmpty()
    }
}
