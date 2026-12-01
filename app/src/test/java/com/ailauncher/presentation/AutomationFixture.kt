package com.ailauncher.presentation

import com.ailauncher.domain.automation.AudioDeviceKind
import com.ailauncher.domain.automation.Routine
import com.ailauncher.domain.automation.RoutineAction
import com.ailauncher.domain.automation.RoutineRules
import com.ailauncher.domain.automation.RoutineRun
import com.ailauncher.domain.automation.RoutineTrigger
import com.ailauncher.domain.automation.RunOutcome
import com.ailauncher.domain.model.AppCategory
import com.ailauncher.domain.search.QueryKind
import com.ailauncher.domain.search.SearchFilter
import com.ailauncher.domain.search.SearchHit
import com.ailauncher.domain.search.SearchKind
import com.ailauncher.presentation.automation.RoutineNeeds
import com.ailauncher.presentation.search.SearchUi

/** Made-up routines and search results for the 1.13 screenshots. */
object AutomationFixture {
    private const val AT = 1_795_000_000_000L

    val routines = listOf(
        Routine(1, "Work time", true, RoutineTrigger.AtTime(9, 0, RoutineRules.WEEKDAYS), listOf(RoutineAction.OpenFolder("Work")), askFirst = false, lastRunAt = AT - 3_600_000),
        Routine(2, "In the car", true, RoutineTrigger.AudioDevice(AudioDeviceKind.CAR), listOf(RoutineAction.SuggestApps(AppCategory.TRAVEL))),
        Routine(3, "Bedtime", false, RoutineTrigger.AtTime(22, 30), listOf(RoutineAction.MinimalHome(true), RoutineAction.DoNotDisturb(true))),
    )

    val history = listOf(
        RoutineRun(1, 1, "Work time", AT - 3_600_000, "At 09:00 on weekdays", RunOutcome.DONE, "Folder opened"),
        RoutineRun(2, 2, "In the car", AT - 86_400_000, "When the phone connects to the car", RunOutcome.DONE, "Travel apps suggested on the home screen"),
        RoutineRun(3, 3, "Bedtime", AT - 2 * 86_400_000, "At 22:30 every day", RunOutcome.ASKED),
    )

    val editing = routines[2].copy(enabled = true)
    val needs = RoutineNeeds(notifications = false, doNotDisturb = true, calendar = false)

    val search = SearchUi(
        query = "dentist",
        kind = QueryKind.TEXT,
        filter = SearchFilter.ALL,
        hits = listOf(
            SearchHit(SearchKind.PLANNER, "4", "Dentist", "4 Dec 2026 · 16:00", 0.95),
            SearchHit(SearchKind.REMINDER, "7", "Call the dentist to move the appointment", "1 Dec 2026, 11:30", 0.82),
            SearchHit(SearchKind.CONTACT, "+44", "Dr Mehta (Dentist)", "Work · +44 20 7946 0000", 0.8),
            SearchHit(SearchKind.CHAT, "12", "…the dentist said to come back in six months…", "You · 28 Nov 2026, 18:02", 0.7),
            SearchHit(SearchKind.FILE, "content://1", "Dentist invoice November.pdf", "Download", 0.66),
            SearchHit(SearchKind.MEMORY, "3", "My dentist is Dr Mehta on Baker Street", "Personal", 0.64),
        ),
        filtersWithHits = setOf(SearchFilter.TASKS, SearchFilter.PEOPLE, SearchFilter.CHATS, SearchFilter.FILES, SearchFilter.MEMORIES),
    )
}
