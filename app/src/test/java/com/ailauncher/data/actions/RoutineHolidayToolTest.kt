package com.ailauncher.data.actions

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ailauncher.BuildConfig
import com.ailauncher.data.dayroutine.DayRoutineRepositoryImpl
import com.ailauncher.data.local.AppDatabase
import com.ailauncher.domain.ai.RoutineAction
import com.ailauncher.domain.ai.ToolCommand
import com.ailauncher.domain.dayroutine.DayRoutineRules
import com.ailauncher.domain.dayroutine.DaySchedule
import com.ailauncher.domain.dayroutine.RoutineHoliday
import com.ailauncher.domain.dayroutine.RoutineStep
import com.ailauncher.domain.model.LauncherSettings
import com.ailauncher.domain.model.ModelConfig
import com.ailauncher.domain.repository.SettingsRepository
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.DayOfWeek
import java.time.LocalDate

/** ROUTINE_HOLIDAYS (1.38): manage_routine's holiday actions through the real repository. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = Application::class)
class RoutineHolidayToolTest {

    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    private val routines = DayRoutineRepositoryImpl(db)
    private val executor = RoutineToolExecutor(context, routines, FakeSettings())
    private val today = LocalDate.now()
    private val tomorrow = today.plusDays(1)

    @Before
    fun setUp() {
        assumeTrue(BuildConfig.ROUTINE_HOLIDAYS && BuildConfig.ROUTINE_ASSISTANT && BuildConfig.DAILY_ROUTINE)
    }

    @After
    fun tearDown() = db.close()

    private fun holiday(action: RoutineAction, start: LocalDate? = null, end: LocalDate? = start, name: String? = null) =
        ToolCommand.ManageRoutine(action, title = name, holidayStart = start, holidayEnd = end)

    private suspend fun everyDay() = routines.save(
        DaySchedule(name = "Every day", days = DayOfWeek.entries.toSet(), steps = listOf(RoutineStep(title = "Gym", startMinutes = 7 * 60, durationMinutes = 60))),
    )

    @Test
    fun addingAHolidayBlanksTheRoutine() = runTest {
        everyDay()
        val added = executor.run(holiday(RoutineAction.ADD_HOLIDAY, tomorrow, name = "Diwali"))
        val dates = DayRoutineRules.datesText(RoutineHoliday(start = tomorrow), today)
        assertThat(added.success).isTrue()
        assertThat(added.message).isEqualTo("$dates is now a holiday (Diwali): your routine is blank that day, with no Every day steps and no reminders.")
        assertThat(added.data!!["status"]!!.jsonPrimitive.content).isEqualTo("holiday_added")
        assertThat(added.display!!["undo"]!!.jsonPrimitive.content).isEqualTo("Remove the holiday on $dates")
        val card = (added.display["holidays"] as JsonArray).single().jsonObject
        assertThat(card["name"]!!.jsonPrimitive.content).isEqualTo("Diwali")
        assertThat(card["when"]!!.jsonPrimitive.content).isEqualTo("tomorrow")
        assertThat(routines.holidays().single().name).isEqualTo("Diwali")

        // Again: already a holiday, nothing added.
        val again = executor.run(holiday(RoutineAction.ADD_HOLIDAY, tomorrow))
        assertThat(again.success).isTrue()
        assertThat(again.data!!["status"]!!.jsonPrimitive.content).isEqualTo("already_holiday")
        assertThat(routines.holidays()).hasSize(1)

        // Asking about that day's routine: blank.
        val show = executor.run(ToolCommand.ManageRoutine(RoutineAction.SHOW, days = setOf(tomorrow.dayOfWeek)))
        assertThat(show.message).startsWith("$dates is a holiday (Diwali), so your routine is blank that day")
        // Without a day.
        assertThat(executor.run(holiday(RoutineAction.ADD_HOLIDAY)).message).isEqualTo("Which day is the holiday?")
    }

    @Test
    fun todayOffMeansNothingToTickOff() = runTest {
        everyDay()
        executor.run(holiday(RoutineAction.ADD_HOLIDAY, today))
        val show = executor.run(ToolCommand.ManageRoutine(RoutineAction.SHOW))
        assertThat(show.message).isEqualTo("Today is a holiday (Holiday), so your routine is blank today: no Every day steps and no reminders.")
        val done = executor.run(ToolCommand.ManageRoutine(RoutineAction.MARK_DONE, title = "Gym"))
        assertThat(done.success).isFalse()
        assertThat(done.message).contains("Today is a holiday")
    }

    @Test
    fun removingDaysShortensSplitsOrDeletes() = runTest {
        everyDay()
        executor.run(holiday(RoutineAction.ADD_HOLIDAY, tomorrow, tomorrow.plusDays(4), name = "Trip"))
        // The middle day: split in two.
        val middle = executor.run(holiday(RoutineAction.REMOVE_HOLIDAY, tomorrow.plusDays(2)))
        assertThat(middle.success).isTrue()
        assertThat(middle.message).endsWith("is no longer a holiday: your Every day routine is back.")
        assertThat(middle.display!!["undo"]!!.jsonPrimitive.content).startsWith("Mark ")
        assertThat(routines.holidays().map { it.start to it.end })
            .containsExactly(tomorrow to tomorrow.plusDays(1), tomorrow.plusDays(3) to tomorrow.plusDays(4)).inOrder()
        assertThat(routines.holidays().map { it.name }).containsExactly("Trip", "Trip")
        // A day that isn't a holiday.
        assertThat(executor.run(holiday(RoutineAction.REMOVE_HOLIDAY, tomorrow.plusDays(2))).success).isFalse()
        // By name: the first one called that; then the only one left.
        assertThat(executor.run(holiday(RoutineAction.REMOVE_HOLIDAY, name = "trip")).success).isTrue()
        assertThat(routines.holidays()).hasSize(1)
        assertThat(executor.run(holiday(RoutineAction.REMOVE_HOLIDAY)).success).isTrue()
        assertThat(routines.holidays()).isEmpty()
        assertThat(executor.run(holiday(RoutineAction.REMOVE_HOLIDAY)).message).isEqualTo("You have no holidays in your Daily routine.")
    }

    @Test
    fun showingHolidays() = runTest {
        assertThat(executor.run(holiday(RoutineAction.SHOW_HOLIDAYS)).message).startsWith("You have no upcoming holidays.")
        routines.saveHoliday(RoutineHoliday(name = "Past", start = today.minusDays(10)))
        routines.saveHoliday(RoutineHoliday(name = "Later", start = today.plusDays(20)))
        routines.saveHoliday(RoutineHoliday(name = "Soon", start = tomorrow))
        val shown = executor.run(holiday(RoutineAction.SHOW_HOLIDAYS))
        assertThat(shown.message).startsWith("You have 2 upcoming holidays. Next: Soon, ")
        assertThat(shown.message).endsWith("(tomorrow).")
        val list = shown.data!!["holidays"] as JsonArray
        assertThat(list.map { it.jsonPrimitive.content.substringAfter(": ").substringBefore(" (") }).containsExactly("Soon", "Later").inOrder()
    }

    private class FakeSettings : SettingsRepository {
        val launcher = MutableStateFlow(LauncherSettings())
        val model = MutableStateFlow(ModelConfig())
        override val launcherSettings: Flow<LauncherSettings> = launcher
        override val modelConfig: Flow<ModelConfig> = model
        override suspend fun updateLauncherSettings(transform: (LauncherSettings) -> LauncherSettings) = launcher.update(transform)
        override suspend fun updateModelConfig(transform: (ModelConfig) -> ModelConfig) = model.update(transform)
    }
}
