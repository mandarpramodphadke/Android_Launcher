package com.ailauncher.data.profile

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ailauncher.data.backup.BackupPayload
import com.ailauncher.data.home.HomeLayoutRepositoryImpl
import com.ailauncher.data.local.AppDatabase
import com.ailauncher.data.local.entity.AppPrefsEntity
import com.ailauncher.data.local.entity.CustomFolderEntity
import com.ailauncher.data.local.entity.HomeItemEntity
import com.ailauncher.data.local.entity.MemoryEntity
import com.ailauncher.data.local.entity.SearchHistoryEntity
import com.ailauncher.data.local.entity.TodoItemEntity
import com.ailauncher.domain.dayroutine.DayRoutineRules
import com.ailauncher.domain.model.AppTheme
import com.ailauncher.domain.model.LauncherSettings
import com.ailauncher.domain.model.ModelConfig
import com.ailauncher.domain.model.Reminder
import com.ailauncher.domain.profile.AliasRecord
import com.ailauncher.domain.profile.AppOrganizationSection
import com.ailauncher.domain.profile.CategoryOutcome
import com.ailauncher.domain.profile.FolderRecord
import com.ailauncher.domain.profile.HomeItemRecord
import com.ailauncher.domain.profile.ImportMode
import com.ailauncher.domain.profile.LauncherSection
import com.ailauncher.domain.profile.MemoryRecord
import com.ailauncher.domain.profile.ProductivitySection
import com.ailauncher.domain.profile.ProfileCategories
import com.ailauncher.domain.profile.ProfileCategory
import com.ailauncher.domain.profile.ProfileCodec
import com.ailauncher.domain.profile.ProfileFile
import com.ailauncher.domain.profile.ProfileMetadata
import com.ailauncher.domain.profile.RoutineRecord
import com.ailauncher.domain.profile.SearchSection
import com.ailauncher.domain.profile.TodoRecord
import com.ailauncher.domain.repository.ReminderRepository
import com.ailauncher.domain.repository.ReminderScheduleResult
import com.ailauncher.domain.repository.SettingsRepository
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Profile export and import through the real repository, Room and snapshot store: merge, replace,
 * restore, duplicates, missing apps, rollback, verification and old 1.x backups.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = Application::class)
class ProfileRepositoryTest {

    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    private val settings = FakeSettings()
    private val reminders = FakeReminders()
    private val cipher = XorCipher()
    private val snapshots = ProfileSnapshotStore(context, cipher)
    private val environment = FakeEnvironment()
    private val homeLayout = HomeLayoutRepositoryImpl(context, db.homeItemDao())
    private val repository = ProfileRepositoryImpl(db, settings, homeLayout, reminders, snapshots, environment)

    private val now = System.currentTimeMillis()

    @After
    fun tearDown() {
        db.close()
        context.noBackupFilesDir.resolve("profile-snapshots").deleteRecursively()
        context.getSharedPreferences("home_layout", 0).edit().clear().commit()
    }

    private fun profile(c: ProfileCategories) = ProfileFile(ProfileMetadata(profileName = "Test", exportVersion = "1.14.0", exportedAt = "2026-12-01T10:00:00Z", categories = c.present.map { it.key }), c)

    private suspend fun seedPhone() {
        settings.launcher.value = LauncherSettings(onboardingCompleted = true, appTheme = AppTheme.NEON, gridColumns = 4)
        val folderId = db.folderDao().insert(CustomFolderEntity(name = "Games", description = null, accentColorKey = "BLUE", sortOrder = 0, packageNames = listOf("com.example.game"), createdAt = 1, updatedAt = 1))
        db.homeItemDao().insert(HomeItemEntity(type = HomeItemEntity.TYPE_APP, pageIndex = 0, gridX = 0, gridY = 0, componentKey = "com.example.mail/.Main", createdAt = 1))
        db.homeItemDao().insert(HomeItemEntity(type = HomeItemEntity.TYPE_FOLDER, pageIndex = 0, gridX = 1, gridY = 0, folderId = folderId, createdAt = 1))
        db.homeItemDao().insert(HomeItemEntity(type = HomeItemEntity.TYPE_WIDGET, pageIndex = 0, gridX = 0, gridY = 3, spanX = 4, spanY = 2, appWidgetId = 7, widgetProvider = "x/y", createdAt = 1))
        db.appDao().upsertPrefs(AppPrefsEntity("com.example.mail/.Main", "com.example.mail", customLabel = "Post", isHidden = false))
        db.memoryDao().insert(MemoryEntity(text = "Likes tea", createdAt = 10))
        db.todoDao().insert(TodoItemEntity(title = "Buy milk", notes = null, listName = "Home", priority = 1, dueTimestampMillis = null, isCompleted = false, createdAt = 5, completedAt = null))
        db.searchHistoryDao().upsert(SearchHistoryEntity("weather", 5, 1))
    }

    @Test
    fun exportThenReplaceImportRestoresThePhone() = runTest {
        seedPhone()
        val exported = repository.current(includeSearchHistory = true)
        val text = ProfileCodec.toJson(exported)

        // Change everything, then import the export over it.
        settings.launcher.value = settings.launcher.value.copy(appTheme = AppTheme.CLASSIC, gridColumns = 5)
        db.memoryDao().clear()
        db.memoryDao().insert(MemoryEntity(text = "Something else", createdAt = 20))
        db.todoDao().insert(TodoItemEntity(title = "Extra", notes = null, listName = "Inbox", priority = 0, dueTimestampMillis = null, isCompleted = false, createdAt = 6, completedAt = null))

        val report = repository.import(ProfileCodec.fromJson(text), ProfileCategory.entries.toSet(), ImportMode.REPLACE)
        assertThat(report.ok).isTrue()
        assertThat(report.snapshotName).isNotNull()
        assertThat(report.results.map { it.outcome }).doesNotContain(CategoryOutcome.FAILED)

        assertThat(settings.launcher.value.appTheme).isEqualTo(AppTheme.NEON)
        assertThat(settings.launcher.value.gridColumns).isEqualTo(4)
        assertThat(db.memoryDao().all().map { it.text }).containsExactly("Likes tea")
        assertThat(db.profileDao().todos().map { it.title }).containsExactly("Buy milk")
        // Android's own widget is left where it was.
        assertThat(db.profileDao().homeItems().map { it.type }).contains(HomeItemEntity.TYPE_WIDGET)
        // The same profile again is the same profile.
        val again = repository.current(includeSearchHistory = true)
        assertThat(again.categories.copy(launcher = again.categories.launcher?.copy(folders = emptyList())))
            .isEqualTo(exported.categories.copy(launcher = exported.categories.launcher?.copy(folders = emptyList())))
        assertThat(again.categories.launcher!!.folders.map { it.name }).containsExactly("Games")
    }

    @Test
    fun mergeAddsOnlyWhatIsNewAndKeepsWhatIsHere() = runTest {
        seedPhone()
        val file = profile(
            ProfileCategories(
                aiMemories = listOf(MemoryRecord("likes TEA", createdAt = 30), MemoryRecord("Has a dog", createdAt = 31), MemoryRecord("has a dog", createdAt = 32)),
                productivity = ProductivitySection(todos = listOf(TodoRecord("Buy milk", list = "Home", createdAt = 5), TodoRecord("Call bank", createdAt = 7))),
                launcher = LauncherSection(folders = listOf(FolderRecord("games", packages = listOf("com.example.other")), FolderRecord("Work", packages = listOf("com.example.mail")))),
            ),
        )
        val report = repository.import(file, file.categories.present, ImportMode.MERGE)
        assertThat(report.ok).isTrue()
        assertThat(db.memoryDao().all().map { it.text }).containsExactly("Likes tea", "Has a dog")
        assertThat(db.profileDao().todos().map { it.title }).containsExactly("Buy milk", "Call bank")
        val folders = db.profileDao().folders()
        assertThat(folders.map { it.name }).containsExactly("Games", "Work")
        // Same-named folder: one folder with both sets of apps.
        assertThat(folders.first { it.name == "Games" }.packageNames).containsExactly("com.example.game", "com.example.other")
        // Onboarding is never undone by an import.
        assertThat(settings.launcher.value.onboardingCompleted).isTrue()
    }

    @Test
    fun onlyTheChosenCategoriesAreImported() = runTest {
        seedPhone()
        val file = profile(
            ProfileCategories(
                appearance = buildJsonObject { put("appTheme", "AMOLED") },
                aiMemories = listOf(MemoryRecord("New memory", createdAt = 40)),
            ),
        )
        repository.import(file, setOf(ProfileCategory.APPEARANCE), ImportMode.MERGE)
        assertThat(settings.launcher.value.appTheme).isEqualTo(AppTheme.AMOLED)
        assertThat(db.memoryDao().all().map { it.text }).containsExactly("Likes tea")
    }

    @Test
    fun missingAppsAndIconPacksAndModelsAreSkippedNotFatal() = runTest {
        environment.installed = setOf("com.example.mail")
        environment.models = setOf("qwen3-1.7b-q4_k_m")
        val file = profile(
            ProfileCategories(
                launcher = LauncherSection(
                    settings = buildJsonObject { put("iconPackPackage", "com.not.installed.pack") },
                    pages = 2,
                    homeItems = listOf(
                        HomeItemRecord("app", 0, 0, 0, app = "com.example.mail/.Main"),
                        HomeItemRecord("app", 1, 0, 0, app = "com.not.installed/.Main"),
                        HomeItemRecord("app", 0, 0, 0, app = "com.example.mail/.Other"),
                    ),
                ),
                aiConfiguration = com.ailauncher.domain.profile.AiConfigurationSection(model = buildJsonObject { put("activeModelId", "some-model-not-here") }),
            ),
        )
        val report = repository.import(file, file.categories.present, ImportMode.REPLACE)
        assertThat(report.ok).isTrue()
        val launcher = report.results.first { it.category == ProfileCategory.LAUNCHER }
        assertThat(launcher.outcome).isEqualTo(CategoryOutcome.PARTLY)
        assertThat(launcher.detail).contains("iconPackPackage")
        assertThat(settings.launcher.value.iconPackPackage).isNull()
        assertThat(settings.model.value.activeModelId).isEqualTo(ModelConfig().activeModelId)
        // One app on the home screen: the missing app and the overlapping one are skipped.
        assertThat(db.profileDao().homeItems().mapNotNull { it.componentKey }).containsExactly("com.example.mail/.Main")
        assertThat(homeLayout.pageCount.first()).isEqualTo(2)
    }

    @Test
    fun importedRoutinesAreSwitchedOff() = runTest {
        val file = profile(
            ProfileCategories(
                automation = listOf(
                    RoutineRecord("Bedtime", enabled = true, trigger = buildJsonObject { put("type", "manual") }, actions = buildJsonArray { add(buildJsonObject { put("type", "minimal_home"); put("on", true) }) }),
                    RoutineRecord("Broken", enabled = true, trigger = buildJsonObject { put("type", "teleport") }, actions = buildJsonArray { }),
                ),
            ),
        )
        repository.import(file, file.categories.present, ImportMode.MERGE)
        val routines = db.routineDao().all()
        assertThat(routines.map { it.name }).containsExactly("Bedtime")
        assertThat(routines.single().enabled).isFalse()
    }

    @Test
    fun aFailureRollsEverythingBack() = runTest {
        seedPhone()
        val before = repository.current(includeSearchHistory = true)
        environment.failInstalled = true
        val file = profile(
            ProfileCategories(
                appearance = buildJsonObject { put("appTheme", "AMOLED") },
                aiMemories = listOf(MemoryRecord("Should not stay", createdAt = 50)),
            ),
        )
        val report = repository.import(file, file.categories.present, ImportMode.REPLACE)
        assertThat(report.rolledBack).isTrue()
        assertThat(report.ok).isFalse()
        assertThat(report.results.map { it.outcome }.toSet()).containsExactly(CategoryOutcome.FAILED)
        environment.failInstalled = false
        val after = repository.current(includeSearchHistory = true)
        assertThat(after.categories).isEqualTo(before.categories)
        assertThat(settings.launcher.value.appTheme).isEqualTo(AppTheme.NEON)
    }

    @Test
    fun blockedCategoriesAreSkippedAndTheRestImported() = runTest {
        val file = profile(
            ProfileCategories(
                launcher = LauncherSection(pages = 99),
                appearance = buildJsonObject { put("appTheme", "AMOLED") },
            ),
        )
        val report = repository.import(file, file.categories.present, ImportMode.MERGE)
        assertThat(report.results.first { it.category == ProfileCategory.LAUNCHER }.outcome).isEqualTo(CategoryOutcome.SKIPPED)
        assertThat(report.results.first { it.category == ProfileCategory.APPEARANCE }.outcome).isEqualTo(CategoryOutcome.IMPORTED)
        assertThat(settings.launcher.value.appTheme).isEqualTo(AppTheme.AMOLED)
    }

    @Test
    fun snapshotsAreEncryptedKeptToThreeAndRestorable() = runTest {
        seedPhone()
        repeat(4) { i -> snapshots.save("Before import", repository.current(), now = 1_000L + i) }
        val list = snapshots.list()
        assertThat(list).hasSize(3)
        assertThat(list.first().atMillis).isEqualTo(1_003L)
        assertThat(list.first().reason).isEqualTo("Before import")
        val raw = context.noBackupFilesDir.resolve("profile-snapshots/${list.first().name}.bin").readBytes().toString(Charsets.UTF_8)
        assertThat(raw).doesNotContain("Likes tea")
        assertThat(snapshots.load(list.first().name)!!.categories.aiMemories!!.map { it.text }).containsExactly("Likes tea")
        // Names from outside can't reach other files.
        assertThat(snapshots.load("../../databases/x")).isNull()
    }

    @Test
    fun resetKeepsDataAndOnboardingButNotSettings() = runTest {
        seedPhone()
        settings.model.value = ModelConfig(activeModelId = "qwen3-4b", gpuOffload = true)
        repository.resetConfiguration()
        assertThat(settings.launcher.value).isEqualTo(LauncherSettings(onboardingCompleted = true))
        assertThat(settings.model.value).isEqualTo(ModelConfig(activeModelId = "qwen3-4b"))
        assertThat(db.memoryDao().all()).hasSize(1)
        assertThat(snapshots.list()).hasSize(1)
    }

    @Test
    fun searchHistoryAndAliasesRoundTrip() = runTest {
        val file = profile(
            ProfileCategories(
                searchPreferences = SearchSection(buildJsonObject { put("searchHistory", true) }, history = listOf("Weather", "weather ", "mail")),
                appOrganization = AppOrganizationSection(aliases = listOf(AliasRecord("Post", "com.example.mail/.Main"))),
            ),
        )
        val report = repository.import(file, file.categories.present, ImportMode.MERGE)
        assertThat(report.ok).isTrue()
        val now = repository.current(includeSearchHistory = true)
        assertThat(now.categories.searchPreferences!!.history).containsExactly("Weather", "mail").inOrder()
        assertThat(now.categories.appOrganization!!.aliases).containsExactly(AliasRecord("Post", "com.example.mail/.Main"))
        assertThat(settings.launcher.value.searchHistory).isTrue()
    }

    @Test
    fun theDailyRoutineTravelsWithTheProfile() = runTest {
        val routine = com.ailauncher.data.dayroutine.DayRoutineRepositoryImpl(db)
        DayRoutineRules.templates().forEach { routine.save(it) }
        val weekdays = routine.schedules().first { it.name == "Weekdays" }
        val monday = java.time.LocalDate.of(2026, 11, 30)
        routine.setDone(monday, weekdays.steps.first(), done = true, at = 1)
        val exported = repository.current(setOf(ProfileCategory.PRODUCTIVITY))
        val section = exported.categories.productivity!!
        assertThat(section.dayRoutine!!.map { it.name }).containsExactly("Weekdays", "Weekends")
        assertThat(section.dayRoutine.first().steps.first().start).isEqualTo("06:30")
        assertThat(section.dayRoutineHistory!!.first { it.date == "2026-11-30" }.done).isEqualTo(1)

        // Replace on a phone with another schedule: the file's schedules and history win.
        routine.schedules().forEach { routine.delete(it.id) }
        routine.clearHistory()
        routine.save(com.ailauncher.domain.dayroutine.DaySchedule(name = "Old", days = java.time.DayOfWeek.entries.toSet(), steps = listOf(com.ailauncher.domain.dayroutine.RoutineStep(title = "X", startMinutes = 60))))
        val text = ProfileCodec.toJson(exported)
        val report = repository.import(ProfileCodec.fromJson(text), setOf(ProfileCategory.PRODUCTIVITY), ImportMode.REPLACE)
        assertThat(report.ok).isTrue()
        val after = routine.schedules()
        assertThat(after.map { it.name }).containsExactly("Weekdays", "Weekends")
        assertThat(after.first { it.name == "Weekdays" }.steps.map { it.title }).isEqualTo(weekdays.steps.map { it.title })
        assertThat(routine.records.first()[monday]?.done).isEqualTo(1)

        // Merge keeps a day that already has a schedule here.
        routine.schedules().forEach { routine.delete(it.id) }
        routine.save(com.ailauncher.domain.dayroutine.DaySchedule(name = "Saturday", days = setOf(java.time.DayOfWeek.SATURDAY), steps = listOf(com.ailauncher.domain.dayroutine.RoutineStep(title = "Hike", startMinutes = 420))))
        repository.import(ProfileCodec.fromJson(text), setOf(ProfileCategory.PRODUCTIVITY), ImportMode.MERGE)
        val merged = routine.schedules().associateBy { it.name }
        assertThat(merged.keys).containsExactly("Saturday", "Weekdays", "Weekends")
        assertThat(merged.getValue("Weekends").days).containsExactly(java.time.DayOfWeek.SUNDAY)
    }

    @Test
    fun routineHolidaysTravelWithTheProfile() = runTest {
        org.junit.Assume.assumeTrue(com.ailauncher.BuildConfig.ROUTINE_HOLIDAYS)
        val routine = com.ailauncher.data.dayroutine.DayRoutineRepositoryImpl(db)
        val day = java.time.LocalDate.of(2027, 1, 26)
        routine.saveHoliday(com.ailauncher.domain.dayroutine.RoutineHoliday(name = "Republic Day", start = day))
        routine.saveHoliday(com.ailauncher.domain.dayroutine.RoutineHoliday(start = day.plusDays(30), end = day.plusDays(34)))
        val exported = repository.current(setOf(ProfileCategory.PRODUCTIVITY))
        val holidays = exported.categories.productivity!!.dayRoutineHolidays!!
        assertThat(holidays.map { Triple(it.name, it.from, it.to) }).containsExactly(
            Triple("Republic Day", "2027-01-26", "2027-01-26"),
            Triple("", "2027-02-25", "2027-03-01"),
        ).inOrder()
        val text = ProfileCodec.toJson(exported)

        // Merge: a holiday already here isn't added twice; replace: the file's holidays win.
        routine.saveHoliday(com.ailauncher.domain.dayroutine.RoutineHoliday(name = "Here", start = day.plusDays(60)))
        routine.deleteHoliday(routine.holidays().first { it.name.isEmpty() }.id)
        repository.import(ProfileCodec.fromJson(text), setOf(ProfileCategory.PRODUCTIVITY), ImportMode.MERGE)
        assertThat(routine.holidays().map { it.label }).containsExactly("Republic Day", "Holiday", "Here").inOrder()
        assertThat(repository.import(ProfileCodec.fromJson(text), setOf(ProfileCategory.PRODUCTIVITY), ImportMode.REPLACE).ok).isTrue()
        assertThat(routine.holidays().map { it.label }).containsExactly("Republic Day", "Holiday").inOrder()

        // A file with bad dates: checked, and the bad ones skipped.
        val bad = exported.copy(
            categories = exported.categories.copy(
                productivity = exported.categories.productivity.copy(
                    dayRoutineHolidays = listOf(
                        com.ailauncher.domain.profile.DayHolidayRecord("Nope", "26 Jan", "2027-01-26"),
                        com.ailauncher.domain.profile.DayHolidayRecord("Backwards", "2027-02-02", "2027-02-01"),
                        com.ailauncher.domain.profile.DayHolidayRecord("Fine", "2027-05-01", "2027-05-01"),
                    ),
                ),
            ),
        )
        assertThat(com.ailauncher.domain.profile.ProfileValidator.dayHolidays(bad.categories.productivity!!.dayRoutineHolidays!!).map { it.name }).containsExactly("Fine")
        repository.import(bad, setOf(ProfileCategory.PRODUCTIVITY), ImportMode.REPLACE)
        assertThat(routine.holidays().map { it.name }).containsExactly("Fine")
    }

    @Test
    fun oldBackupsBecomeProfiles() = runTest {
        val payload = BackupPayload(
            appVersion = "1.8.0",
            device = "Pixel",
            createdAt = 1_700_000_000_000,
            settings = LauncherSettings(appTheme = AppTheme.MONOCHROME),
            modelConfig = ModelConfig(),
            apps = emptyList(),
            categories = emptyList(),
            aliases = emptyList(),
            memories = listOf("Likes jazz"),
        )
        val file = repository.legacyToProfile(payload)
        assertThat(file.metadata.exportVersion).isEqualTo("1.8.0")
        val report = repository.import(file, file.categories.present, ImportMode.MERGE)
        assertThat(report.ok).isTrue()
        assertThat(settings.launcher.value.appTheme).isEqualTo(AppTheme.MONOCHROME)
        assertThat(db.memoryDao().all().map { it.text }).containsExactly("Likes jazz")
    }

    // ------------------------------------------------------------------------------ fakes

    private class FakeSettings : SettingsRepository {
        val launcher = MutableStateFlow(LauncherSettings())
        val model = MutableStateFlow(ModelConfig())
        override val launcherSettings: Flow<LauncherSettings> = launcher
        override val modelConfig: Flow<ModelConfig> = model
        override suspend fun updateLauncherSettings(transform: (LauncherSettings) -> LauncherSettings) = launcher.update(transform)
        override suspend fun updateModelConfig(transform: (ModelConfig) -> ModelConfig) = model.update(transform)
    }

    private class FakeReminders : ReminderRepository {
        val cancelled = mutableListOf<Long>()
        var rescheduled = 0
        override fun observeUpcoming(): Flow<List<Reminder>> = flowOf(emptyList())
        override suspend fun schedule(title: String, triggerAtMillis: Long): ReminderScheduleResult = error("not used")
        override suspend fun remindersBetween(startMillis: Long, endMillis: Long): List<Reminder> = emptyList()
        override suspend fun markFired(id: Long) = Unit
        override suspend fun cancel(id: Long) {
            cancelled += id
        }
        override suspend fun rescheduleAll() {
            rescheduled++
        }
    }

    private class FakeEnvironment : ProfileEnvironment {
        var installed = setOf("com.example.mail", "com.example.game")
        var models = setOf(ModelConfig().activeModelId)
        var failInstalled = false
        override suspend fun installedPackages(): Set<String> = if (failInstalled) error("package manager died") else installed
        override suspend fun iconPacks(): Set<String> = emptySet()
        override suspend fun models(): Set<String> = models
    }

    /** Robolectric has no Keystore; this is enough to prove the files aren't plain text. */
    private class XorCipher : SnapshotCipher {
        override fun encrypt(plain: ByteArray) = ByteArray(plain.size) { (plain[it].toInt() xor 0x5A).toByte() }
        override fun decrypt(data: ByteArray) = encrypt(data)
    }
}
