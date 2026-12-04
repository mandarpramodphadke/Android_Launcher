package com.ailauncher.domain.profile

import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Test

class ProfileRulesTest {

    private val now = 1_800_000_000_000

    private fun file(c: ProfileCategories) = ProfileFile(ProfileMetadata(profileName = "T", exportVersion = "1.14.0", exportedAt = "2026-12-01T10:00:00Z"), c)

    private fun routine(name: String, type: String = "manual") = RoutineRecord(
        name,
        enabled = true,
        trigger = buildJsonObject { put("type", type) },
        actions = buildJsonArray { add(buildJsonObject { put("type", "minimal_home"); put("on", true) }) },
    )

    @Test
    fun aCleanProfileHasNoIssues() {
        val f = file(
            ProfileCategories(
                launcher = LauncherSection(pages = 2, homeItems = listOf(HomeItemRecord("app", 1, 0, 0, app = "com.example.a/.Main"))),
                aiMemories = listOf(MemoryRecord("Likes tea", createdAt = now)),
                productivity = ProductivitySection(todos = listOf(TodoRecord("Milk", createdAt = now))),
            ),
        )
        assertThat(ProfileValidator.validate(f, now)).isEmpty()
    }

    @Test
    fun impossibleValuesBlockOnlyTheirCategory() {
        val f = file(
            ProfileCategories(
                launcher = LauncherSection(pages = 99),
                searchPreferences = SearchSection(history = List(500) { "q$it" }),
                aiMemories = listOf(MemoryRecord("Fine", createdAt = now)),
            ),
        )
        val issues = ProfileValidator.validate(f, now)
        val errors = issues.filter { it.severity == Severity.ERROR }.map { it.category }
        assertThat(errors).containsExactly(ProfileCategory.LAUNCHER, ProfileCategory.SEARCH_PREFERENCES)
    }

    @Test
    fun tooManyRecordsIsAnError() {
        val f = file(ProfileCategories(aiMemories = List(ProfileValidator.MAX_MEMORIES + 1) { MemoryRecord("m$it", createdAt = now) }))
        assertThat(ProfileValidator.validate(f, now).single { it.severity == Severity.ERROR }.category).isEqualTo(ProfileCategory.AI_MEMORIES)
    }

    @Test
    fun badRecordsAreWarnedAboutAndSkipped() {
        val f = file(
            ProfileCategories(
                launcher = LauncherSection(
                    pages = 1,
                    homeItems = listOf(
                        HomeItemRecord("app", 0, 0, 0, app = "com.example.a/.Main"),
                        HomeItemRecord("app", 3, 0, 0, app = "com.example.a/.Main"),
                        HomeItemRecord("app", 0, 0, 0, app = "not a component"),
                        HomeItemRecord("gadget", 0, 0, 0),
                    ),
                    folders = listOf(FolderRecord("", packages = listOf("com.example.a")), FolderRecord("Ok", packages = listOf("bad package!"))),
                ),
                aiMemories = listOf(MemoryRecord("", createdAt = now), MemoryRecord("My password is hunter2", createdAt = now), MemoryRecord("x".repeat(500), createdAt = now)),
                productivity = ProductivitySection(
                    todos = listOf(TodoRecord("", createdAt = now), TodoRecord("Ok", priority = "urgent", createdAt = now)),
                    planner = listOf(PlannerRecord("2026-13-40", "09:00", 30, "Bad date"), PlannerRecord("2026-12-01", "25:00", 30, "Bad time"), PlannerRecord("2026-12-01", "09:00", 1, "Too short")),
                    reminders = listOf(ReminderRecord("Past", now - 1)),
                ),
                automation = listOf(routine("Unknown trigger", type = "teleport")),
            ),
        )
        val issues = ProfileValidator.validate(f, now)
        assertThat(issues.none { it.severity == Severity.ERROR }).isTrue()
        val text = issues.joinToString("\n") { it.message }
        assertThat(text).contains("3 home screen item(s)")
        assertThat(text).contains("2 folder(s)")
        assertThat(text).contains("3 memories")
        assertThat(text).contains("2 to-do(s)")
        assertThat(text).contains("3 planner block(s)")
        assertThat(text).contains("1 reminder(s) are in the past")
        assertThat(text).contains("1 routine(s)")
        assertThat(text).contains("start switched off")
    }

    @Test
    fun dailyRoutineSchedulesAreCleanedUp() {
        val list = listOf(
            DayScheduleRecord("Weekdays", listOf("MONDAY", "tuesday", "FUNDAY"), steps = listOf(DayStepRecord("Gym", "EXERCISE", "07:00", 60), DayStepRecord("Bad", start = "25:99"), DayStepRecord("", start = "08:00"))),
            DayScheduleRecord("Clash", listOf("MONDAY"), steps = listOf(DayStepRecord("Run", start = "06:00"))),
            DayScheduleRecord("  ", listOf("SUNDAY")),
        )
        val schedules = ProfileValidator.daySchedules(list)
        assertThat(schedules.map { it.name }).containsExactly("Weekdays")
        assertThat(schedules.single().days.map { it.name }).containsExactly("MONDAY", "TUESDAY")
        assertThat(schedules.single().steps.map { it.title }).containsExactly("Gym")
        val issues = ProfileValidator.validate(file(ProfileCategories(productivity = ProductivitySection(dayRoutine = list))), now).joinToString { it.message }
        assertThat(issues).contains("2 daily routine schedule(s)")
        // The bad steps and the clashing schedule's step.
        assertThat(issues).contains("3 daily routine step(s)")
    }

    @Test
    fun importedRoutinesAreAlwaysSwitchedOff() {
        val r = ProfileValidator.routineOf(routine("Bedtime"))
        assertThat(r).isNotNull()
        assertThat(r!!.enabled).isFalse()
        assertThat(r.name).isEqualTo("Bedtime")
        assertThat(ProfileValidator.routineOf(routine("Bad", type = "teleport"))).isNull()
        assertThat(ProfileValidator.routineOf(RoutineRecord("No actions", trigger = buildJsonObject { put("type", "manual") }, actions = buildJsonArray { }))).isNull()
    }

    @Test
    fun duplicatesAreFoundIgnoringCaseAndSpacing() {
        val existing = listOf(MemoryRecord("Likes  TEA", createdAt = 1))
        val imported = listOf(MemoryRecord("likes tea", createdAt = 2), MemoryRecord("Has a dog", createdAt = 3), MemoryRecord("has a DOG", createdAt = 4))
        val new = ProfileKeys.newOnes(existing, imported) { ProfileKeys.memory(it.text) }
        assertThat(new.map { it.text }).containsExactly("Has a dog")
    }

    @Test
    fun previewCountsWhatIsAlreadyHereAndMissingApps() {
        val f = file(
            ProfileCategories(
                launcher = LauncherSection(
                    settings = buildJsonObject { put("iconPackPackage", "com.missing.pack") },
                    homeItems = listOf(HomeItemRecord("app", 0, 0, 0, app = "com.here.app/.Main"), HomeItemRecord("app", 0, 1, 0, app = "com.gone.app/.Main")),
                ),
                appearance = buildJsonObject { put("appTheme", "AMOLED") },
                aiConfiguration = AiConfigurationSection(model = buildJsonObject { put("activeModelId", "not-downloaded") }),
                aiMemories = listOf(MemoryRecord("Likes tea", createdAt = 1), MemoryRecord("New one", createdAt = 1)),
                privacyPreferences = buildJsonObject { put("notificationDigestEnabled", true) },
            ),
        )
        val current = ProfileCategories(
            appearance = buildJsonObject { put("appTheme", "NEON") },
            aiMemories = listOf(MemoryRecord("likes tea", createdAt = 5)),
        )
        val preview = ProfilePreview.build(f, current, installed = setOf("com.here.app"), iconPacks = emptySet(), models = setOf("qwen"), issues = ProfileValidator.validate(f, now))
        val byCat = preview.associateBy { it.category }
        assertThat(byCat.getValue(ProfileCategory.LAUNCHER).missingApps).isEqualTo(1)
        assertThat(byCat.getValue(ProfileCategory.LAUNCHER).notes.joinToString()).contains("icon pack")
        assertThat(byCat.getValue(ProfileCategory.APPEARANCE).changes).containsExactly("appTheme: NEON → AMOLED")
        assertThat(byCat.getValue(ProfileCategory.AI_CONFIGURATION).notes.joinToString()).contains("isn't on this phone")
        assertThat(byCat.getValue(ProfileCategory.AI_MEMORIES).summary).isEqualTo("2 memories (1 already here)")
        assertThat(byCat.getValue(ProfileCategory.PRIVACY_PREFERENCES).notes.joinToString()).contains("aren't granted")
        assertThat(preview.all { it.importable }).isTrue()
    }

    @Test
    fun unchangedSettingsAreNotListedAsChanges() {
        val same = buildJsonObject {
            put("a", 1)
            put("b", JsonPrimitive("x"))
        }
        assertThat(ProfilePreview.changes(same, same)).isEmpty()
        assertThat(ProfilePreview.changes(null, same)).containsExactly("a: — → 1", "b: — → x")
    }

    @Test
    fun verifierSaysWhatDidNotLand() {
        val wanted = ProfileCategories(appearance = buildJsonObject { put("appTheme", "AMOLED"); put("minimalMode", true) })
        val after = ProfileCategories(appearance = buildJsonObject { put("appTheme", "AMOLED"); put("minimalMode", false) })
        val result = ProfileVerifier.verify(ProfileCategory.APPEARANCE, wanted, after, emptySet(), 0)
        assertThat(result.outcome).isEqualTo(CategoryOutcome.FAILED)
        assertThat(result.detail).contains("minimalMode")
        assertThat(ProfileVerifier.verify(ProfileCategory.APPEARANCE, wanted, after, setOf("minimalMode"), 0).outcome).isEqualTo(CategoryOutcome.PARTLY)
        val ok = ProfileVerifier.verify(ProfileCategory.APPEARANCE, wanted, wanted, emptySet(), 0)
        assertThat(ok.outcome).isEqualTo(CategoryOutcome.IMPORTED)
    }
}
