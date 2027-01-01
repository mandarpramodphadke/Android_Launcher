package com.ailauncher.data.local

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ailauncher.data.automation.RoutineRepositoryImpl
import com.ailauncher.data.dayroutine.DayRoutineRepositoryImpl
import com.ailauncher.data.llm.BenchmarkRepositoryImpl
import com.ailauncher.data.local.entity.AppLogEntity
import com.ailauncher.data.local.entity.CalendarFeedEntity
import com.ailauncher.data.local.entity.CustomFolderEntity
import com.ailauncher.data.local.entity.DayHolidayEntity
import com.ailauncher.data.local.entity.FeedEventEntity
import com.ailauncher.data.local.entity.HomeItemEntity
import com.ailauncher.data.local.entity.NotificationDigestEntity
import com.ailauncher.data.local.entity.PlannerBlockEntity
import com.ailauncher.data.local.entity.SearchHistoryEntity
import com.ailauncher.data.local.entity.TodoItemEntity
import com.ailauncher.data.memory.MemoryRepositoryImpl
import com.ailauncher.data.system.BatteryHistoryRepositoryImpl
import com.ailauncher.domain.ai.BenchmarkResult
import com.ailauncher.domain.automation.RoutineEngine
import com.ailauncher.domain.automation.RoutineRules
import com.ailauncher.domain.automation.RoutineRun
import com.ailauncher.domain.automation.RunOutcome
import com.ailauncher.domain.dayroutine.DayRecord
import com.ailauncher.domain.dayroutine.DayRoutineRules
import com.ailauncher.domain.memory.MemoryExport
import com.ailauncher.domain.model.Memory
import com.ailauncher.domain.model.MemoryCategory
import com.ailauncher.domain.model.MemoryImportance
import com.ailauncher.domain.model.MemorySave
import com.ailauncher.domain.system.BatterySample
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate

/**
 * Upgrading from shipped databases: a real v1 (or v2) file is built from the exported 1.json (2.json),
 * filled with data, then opened through the production Room builder. Room runs the migrations and
 * then validates every table against the current schema, so wrong migration SQL fails this test.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = Application::class)
class DatabaseMigrationTest {

    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val dbFile: File = context.getDatabasePath("migration-test.db")

    @After
    fun tearDown() {
        context.deleteDatabase(dbFile.name)
    }

    /** Creates every table and index of the exported schema [version] in a fresh file. */
    private fun createTables(db: SQLiteDatabase, version: Int) {
        val schema = Json.parseToJsonElement(File(SCHEMA_DIR, "$version.json").readText()).jsonObject["database"]!!.jsonObject
        schema["entities"]!!.jsonArray.forEach { entity ->
            val e = entity.jsonObject
            val table = e["tableName"]!!.jsonPrimitive.content
            db.execSQL(e["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", table))
            e["indices"]?.jsonArray?.forEach { index ->
                db.execSQL(index.jsonObject["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", table))
            }
        }
        schema["setupQueries"]!!.jsonArray.forEach { db.execSQL(it.jsonPrimitive.content) }
    }

    /** What a 1.2/1.3 install contains: a folder on page 2, an app and a widget on page 1. */
    private fun createVersion2Database() {
        dbFile.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(dbFile, null).use { db ->
            createTables(db, 2)
            db.execSQL(
                "INSERT INTO custom_folders (id, name, description, accentColorKey, sortOrder, packageNames, dockPosition, createdAt, updatedAt) " +
                    "VALUES (7, 'Work', 'Apps for my job', 'teal', 0, '[\"com.slack\"]', 1, 1, 1)",
            )
            db.execSQL(
                "INSERT INTO home_items (type, pageIndex, gridX, gridY, spanX, spanY, componentKey, folderId, appWidgetId, widgetProvider, createdAt) " +
                    "VALUES ('FOLDER', 1, 0, 0, 1, 1, NULL, 7, NULL, NULL, 1), " +
                    "('APP', 0, 1, 2, 1, 1, 'com.spotify/.Main', NULL, NULL, NULL, 1), " +
                    "('WIDGET', 0, 0, 3, 4, 2, NULL, NULL, 42, 'com.weather/.Widget', 1)",
            )
            db.version = 2
        }
    }

    @Test
    fun migratesVersion2ToVersion3KeepingFoldersAndHomePages() = runTest {
        createVersion2Database()
        val db = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
            .addMigrations(*AppDatabase.MIGRATIONS)
            .allowMainThreadQueries()
            .build()
        try {
            val work = db.folderDao().get(7)!!
            assertThat(work.name).isEqualTo("Work")
            assertThat(work.packageNames).containsExactly("com.slack")
            assertThat(work.dockPosition).isEqualTo(1)
            assertThat(work.smartRule).isNull()
            val items = db.homeItemDao().all()
            assertThat(items.map { it.type }).containsExactly("FOLDER", "APP", "WIDGET")
            assertThat(items.single { it.type == "WIDGET" }.appWidgetId).isEqualTo(42)
            assertThat(items.all { it.launcherWidget == null }).isTrue()

            // The new columns are usable: a smart folder and a launcher widget.
            val smartId = db.folderDao().insert(
                CustomFolderEntity(name = "New apps", description = null, accentColorKey = "sky", sortOrder = 1, packageNames = emptyList(), createdAt = 2, updatedAt = 2, smartRule = "installed:14"),
            )
            assertThat(db.folderDao().get(smartId)?.smartRule).isEqualTo("installed:14")
            db.homeItemDao().insert(
                HomeItemEntity(type = HomeItemEntity.TYPE_LAUNCHER_WIDGET, pageIndex = 1, gridX = 0, gridY = 2, spanX = 4, spanY = 2, launcherWidget = "todo_list:Work", createdAt = 2),
            )
            assertThat(db.homeItemDao().onPage(1).mapNotNull { it.launcherWidget }).containsExactly("todo_list:Work")

            // Apps dropped onto each other: both leave the page and the folder takes the cell.
            val app = db.homeItemDao().all().single { it.type == "APP" }
            db.homeItemDao().replaceWithItem(listOf(app.id), HomeItemEntity(type = HomeItemEntity.TYPE_FOLDER, pageIndex = 0, gridX = 1, gridY = 2, folderId = smartId, createdAt = 3))
            assertThat(db.homeItemDao().onPage(0).map { it.type }).containsExactly("FOLDER", "WIDGET")
        } finally {
            db.close()
        }
    }

    @Test
    fun migratesVersion3ToVersion4AddingCalendarFeeds() = runTest {
        dbFile.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(dbFile, null).use { db ->
            createTables(db, 3)
            db.execSQL(
                "INSERT INTO custom_folders (id, name, description, accentColorKey, sortOrder, packageNames, dockPosition, createdAt, updatedAt, smartRule) " +
                    "VALUES (1, 'New apps', NULL, 'sky', 0, '[]', NULL, 1, 1, 'installed:14')",
            )
            db.execSQL(
                "INSERT INTO home_items (type, pageIndex, gridX, gridY, spanX, spanY, componentKey, folderId, appWidgetId, widgetProvider, createdAt, launcherWidget) " +
                    "VALUES ('LAUNCHER_WIDGET', 0, 0, 3, 4, 2, NULL, NULL, NULL, NULL, 1, 'todo_list')",
            )
            db.version = 3
        }
        val db = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
            .addMigrations(*AppDatabase.MIGRATIONS)
            .allowMainThreadQueries()
            .build()
        try {
            assertThat(db.folderDao().get(1)?.smartRule).isEqualTo("installed:14")
            assertThat(db.homeItemDao().all().single().launcherWidget).isEqualTo("todo_list")

            val feeds = db.calendarFeedDao()
            val id = feeds.insert(CalendarFeedEntity(name = "School", url = "https://example.com/school.ics", colorArgb = 0, lastSyncedAt = null, lastError = null, eventCount = 0, createdAt = 1))
            val feed = feeds.get(id)!!
            feeds.replaceEvents(feed.copy(eventCount = 2), listOf(
                FeedEventEntity(feedId = id, title = "Maths", location = null, startMillis = 1_000, endMillis = 2_000, allDay = false),
                FeedEventEntity(feedId = id, title = "Sports day", location = "Field", startMillis = 5_000, endMillis = 9_000, allDay = true),
            ))
            assertThat(feeds.eventsBetween(1_500, 6_000).map { it.title }).containsExactly("Maths", "Sports day").inOrder()
            assertThat(feeds.eventsBetween(2_000, 4_000)).isEmpty()
            assertThat(feeds.get(id)?.eventCount).isEqualTo(2)
            feeds.delete(id)
            assertThat(feeds.eventsBetween(0, Long.MAX_VALUE)).isEmpty()
            assertThat(feeds.all()).isEmpty()
        } finally {
            db.close()
        }
    }

    @Test
    fun migratesVersion4ToVersion5AddingMemories() = runTest {
        dbFile.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(dbFile, null).use { db ->
            createTables(db, 4)
            db.execSQL(
                "INSERT INTO calendar_feeds (id, name, url, colorArgb, lastSyncedAt, lastError, eventCount, createdAt) " +
                    "VALUES (3, 'School', 'https://example.com/school.ics', 0, NULL, NULL, 0, 1)",
            )
            db.version = 4
        }
        val db = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
            .addMigrations(*AppDatabase.MIGRATIONS)
            .allowMainThreadQueries()
            .build()
        try {
            assertThat(db.calendarFeedDao().get(3)?.name).isEqualTo("School")
            val memories = MemoryRepositoryImpl(db.memoryDao())
            assertThat(memories.remember("  my car is parked on level 3. ")?.text).isEqualTo("My car is parked on level 3")
            memories.remember("Wife's birthday is 4 March")
            // The same memory is kept once, whatever the case.
            memories.remember("MY CAR IS PARKED ON LEVEL 3")
            assertThat(memories.all().map { it.text }).containsExactly("Wife's birthday is 4 March", "My car is parked on level 3")
            assertThat(memories.forget("my car").map { it.text }).containsExactly("My car is parked on level 3")
            assertThat(memories.forget("the dentist")).isEmpty()
            assertThat(memories.forget("everything").map { it.text }).containsExactly("Wife's birthday is 4 March")
            assertThat(memories.all()).isEmpty()
            // Only the newest MAX_COUNT are kept.
            repeat(Memory.MAX_COUNT + 3) { memories.remember("Fact number $it") }
            assertThat(memories.all()).hasSize(Memory.MAX_COUNT)
            assertThat(memories.all().first().text).isEqualTo("Fact number ${Memory.MAX_COUNT + 2}")
        } finally {
            db.close()
        }
    }

    @Test
    fun migratesVersion5ToVersion6AddingBatteryHistory() = runTest {
        dbFile.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(dbFile, null).use { db ->
            createTables(db, 5)
            db.execSQL("INSERT INTO memories (id, text, createdAt) VALUES (1, 'My car is on level 3', 1)")
            db.version = 5
        }
        val db = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
            .addMigrations(*AppDatabase.MIGRATIONS)
            .allowMainThreadQueries()
            .build()
        try {
            // Nothing that was there is lost.
            assertThat(MemoryRepositoryImpl(db.memoryDao()).all().map { it.text }).containsExactly("My car is on level 3")
            val history = BatteryHistoryRepositoryImpl(db.batteryHistoryDao())
            val now = System.currentTimeMillis()
            fun sample(minutesAgo: Long, level: Int, charging: Boolean) =
                BatterySample(now - minutesAgo * 60_000, level, charging, if (charging) "USB" else null, 31.5f, 4100, 900, 0)
            // Older than 7 days: dropped as soon as a new sample is recorded.
            history.record(sample(8 * 24 * 60, 90, charging = false))
            history.record(sample(60, 40, charging = true))
            history.record(sample(0, 70, charging = true))
            val kept = history.samples.first()
            assertThat(kept.map { it.levelPercent }).containsExactly(40, 70).inOrder()
            assertThat(kept.last().plugged).isEqualTo("USB")
            assertThat(history.latest()?.levelPercent).isEqualTo(70)
            history.clear()
            assertThat(history.samples.first()).isEmpty()
        } finally {
            db.close()
        }
    }

    @Test
    fun migratesVersion6ToVersion7AddingTheLogCenter() = runTest {
        dbFile.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(dbFile, null).use { db ->
            createTables(db, 6)
            db.execSQL("INSERT INTO battery_samples (takenAt, level, charging, plugged, temperatureC, voltageMv, currentMa, thermalLevel) VALUES (5, 80, 0, NULL, 30.5, 4000, NULL, 0)")
            db.version = 6
        }
        val db = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
            .addMigrations(*AppDatabase.MIGRATIONS)
            .allowMainThreadQueries()
            .build()
        try {
            // The battery history is kept.
            assertThat(db.batteryHistoryDao().latest()?.level).isEqualTo(80)
            val logs = db.appLogDao()
            logs.insertAll((1..120).map { AppLogEntity(at = it * 1_000L, level = "INFO", category = "AI", message = "entry $it") })
            // The store keeps the newest entries and drops old ones.
            logs.keepNewest(100)
            assertThat(logs.count()).isEqualTo(100)
            assertThat(logs.observeNewest(1).first().single().message).isEqualTo("entry 120")
            logs.purgeOlderThan(110_000)
            assertThat(logs.count()).isEqualTo(11)
            logs.clear()
            assertThat(logs.count()).isEqualTo(0)
        } finally {
            db.close()
        }
    }

    @Test
    fun migratesVersion7ToVersion8AddingMemoryDetailsAndBenchmarks() = runTest {
        dbFile.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(dbFile, null).use { db ->
            createTables(db, 7)
            db.execSQL("INSERT INTO memories (id, text, createdAt) VALUES (1, 'My wife''s birthday is 4 March', 1000)")
            db.execSQL("INSERT INTO app_logs (at, level, category, message) VALUES (5, 'INFO', 'AI', 'kept')")
            db.version = 7
        }
        val db = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
            .addMigrations(*AppDatabase.MIGRATIONS)
            .allowMainThreadQueries()
            .build()
        try {
            val memories = MemoryRepositoryImpl(db.memoryDao())
            // Memories from 1.8-1.11 become normal notes that never expire, dated when they were saved.
            val old = memories.all().single()
            assertThat(old.text).isEqualTo("My wife's birthday is 4 March")
            assertThat(old.category).isEqualTo(MemoryCategory.NOTE)
            assertThat(old.importance).isEqualTo(MemoryImportance.NORMAL)
            assertThat(old.expiresAt).isNull()
            assertThat(old.updatedAt).isEqualTo(1000)
            assertThat(db.appLogDao().count()).isEqualTo(1)

            // Temporary facts expire; a contradicting fact replaces the old one; secrets are refused.
            val parked = memories.save("I parked on level 3 today") as MemorySave.Saved
            assertThat(parked.memory.category).isEqualTo(MemoryCategory.TEMPORARY)
            assertThat(parked.memory.expiresAt).isNotNull()
            val moved = memories.save("I parked on level 5 today") as MemorySave.Saved
            assertThat(moved.replaced?.text).isEqualTo("I parked on level 3 today")
            assertThat(memories.save("my bank PIN is 4512")).isEqualTo(MemorySave.RefusedSecret)
            assertThat(memories.save("My wife's birthday is 4 March")).isInstanceOf(MemorySave.Duplicate::class.java)
            memories.update(old.copy(importance = MemoryImportance.HIGH, category = MemoryCategory.PERSONAL))
            assertThat(memories.all().first { it.id == old.id }.importance).isEqualTo(MemoryImportance.HIGH)
            // Expired memories are hidden at once and deleted on the next purge.
            db.openHelper.writableDatabase.execSQL("UPDATE memories SET expiresAt = 1 WHERE text LIKE '%level 5%'")
            assertThat(memories.all().map { it.text }).containsExactly("My wife's birthday is 4 March")
            memories.purgeExpired()
            assertThat(db.memoryDao().all()).hasSize(1)

            // Export and import round trip; what is already there is skipped.
            val json = MemoryExport.encode(memories.all() + Memory(0, "I'm vegetarian", 2000, MemoryCategory.PERSONAL), "2026-11-30T10:00:00Z")
            assertThat(memories.import(MemoryExport.decode(json)!!)).isEqualTo(1)
            assertThat(memories.all().first { it.text == "I'm vegetarian" }.category).isEqualTo(MemoryCategory.PERSONAL)
            assertThat(MemoryExport.decode("{\"format\": \"something-else\"}")).isNull()

            val benchmarks = BenchmarkRepositoryImpl(db.benchmarkDao())
            benchmarks.save(
                BenchmarkResult(
                    atMillis = 10, modelId = "qwen3-1.7b-q4_k_m", modelName = "Qwen3 1.7B", backend = "CPU", contextSize = 4096, threads = 4,
                    loadMillis = 900, promptTokens = 120, promptMillis = 1_000, firstTokenMillis = 1_100, generatedTokens = 64,
                    generationMillis = 8_000, peakRamBytes = 1_500_000_000, thermalStart = 0, thermalEnd = 1,
                ),
            )
            val saved = benchmarks.results.first().single()
            assertThat(saved.generationTokensPerSecond).isEqualTo(8f)
            assertThat(saved.onGpu).isFalse()
            benchmarks.clear()
            assertThat(benchmarks.results.first()).isEmpty()
        } finally {
            db.close()
        }
    }

    @Test
    fun migratesVersion8ToVersion9AddingRoutinesAndSearchHistory() = runTest {
        dbFile.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(dbFile, null).use { db ->
            createTables(db, 8)
            db.execSQL("INSERT INTO memories (id, text, createdAt, category, importance, expiresAt, updatedAt) VALUES (1, 'I am vegetarian', 5, 'PERSONAL', 1, NULL, 5)")
            db.execSQL("INSERT INTO benchmarks (at, modelId, modelName, backend, contextSize, threads, loadMillis, promptTokens, promptMillis, generatedTokens, generationMillis) VALUES (1, 'm', 'M', 'CPU', 4096, 4, 900, 100, 1000, 64, 8000)")
            db.version = 8
        }
        val db = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
            .addMigrations(*AppDatabase.MIGRATIONS)
            .allowMainThreadQueries()
            .build()
        try {
            // What was there stays.
            assertThat(MemoryRepositoryImpl(db.memoryDao()).all().single().text).isEqualTo("I am vegetarian")
            assertThat(BenchmarkRepositoryImpl(db.benchmarkDao()).results.first()).hasSize(1)

            val routines = RoutineRepositoryImpl(db.routineDao())
            val template = RoutineRules.templates().first()
            val id = routines.save(template)
            val saved = routines.get(id)!!
            assertThat(saved.trigger).isEqualTo(template.trigger)
            assertThat(saved.actions).isEqualTo(template.actions)
            assertThat(saved.createdAt).isGreaterThan(0L)
            routines.setEnabled(id, false)
            assertThat(routines.all().single().enabled).isFalse()
            routines.save(saved.copy(name = "Office"))
            assertThat(routines.all().single().name).isEqualTo("Office")
            // A row this version can't read (written by a newer one) is skipped, not lost or crashing.
            db.openHelper.writableDatabase.execSQL(
                "INSERT INTO routines (name, enabled, triggerJson, actionsJson, askFirst, createdAt, updatedAt) VALUES ('Future', 1, '{\"type\":\"wifi\"}', '[]', 1, 1, 1)",
            )
            assertThat(routines.all().map { it.name }).containsExactly("Office")
            // History keeps the newest runs only.
            repeat(RoutineEngine.MAX_HISTORY + 5) { i ->
                routines.record(RoutineRun(routineId = id, routineName = "Office", atMillis = i.toLong(), trigger = "Run by you", outcome = RunOutcome.DONE))
            }
            val history = routines.history.first()
            assertThat(history).hasSize(RoutineEngine.MAX_HISTORY)
            assertThat(history.first().atMillis).isEqualTo((RoutineEngine.MAX_HISTORY + 4).toLong())
            routines.delete(id)
            routines.clearHistory()
            assertThat(routines.history.first()).isEmpty()

            val search = db.searchHistoryDao()
            search.upsert(SearchHistoryEntity("battery", 1, 1))
            search.upsert(SearchHistoryEntity("battery", 2, 2))
            assertThat(search.get("battery")?.uses).isEqualTo(2)
            search.clear()
            assertThat(search.observe(10).first()).isEmpty()
        } finally {
            db.close()
        }
    }

    @Test
    fun migratesVersion9ToVersion10AddingTheDailyRoutine() = runTest {
        dbFile.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(dbFile, null).use { db ->
            createTables(db, 9)
            db.execSQL("INSERT INTO routines (name, enabled, triggerJson, actionsJson, askFirst, createdAt, updatedAt) VALUES ('Bedtime', 1, '{\"type\":\"manual\"}', '[{\"type\":\"minimal_home\",\"on\":true}]', 1, 1, 1)")
            db.execSQL("INSERT INTO search_history (`query`, at, uses) VALUES ('gym', 1, 1)")
            db.version = 9
        }
        val db = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
            .addMigrations(*AppDatabase.MIGRATIONS)
            .allowMainThreadQueries()
            .build()
        try {
            // What was there stays.
            assertThat(RoutineRepositoryImpl(db.routineDao()).all().map { it.name }).containsExactly("Bedtime")
            assertThat(db.searchHistoryDao().get("gym")).isNotNull()

            val routine = DayRoutineRepositoryImpl(db)
            val weekdays = DayRoutineRules.templates().first()
            val id = routine.save(weekdays)
            val saved = routine.schedules().single()
            assertThat(saved.id).isEqualTo(id)
            assertThat(saved.days).isEqualTo(DayRoutineRules.WEEKDAYS)
            assertThat(saved.steps.map { it.title }).isEqualTo(weekdays.steps.map { it.title })
            val monday = LocalDate.of(2026, 11, 30)
            routine.setDone(monday, saved.steps.first(), done = true, at = 10)
            assertThat(routine.checks(monday).first().keys).containsExactly(saved.steps.first().id)
            assertThat(routine.records.first()[monday]).isEqualTo(DayRecord(monday, "Weekdays", weekdays.steps.size, 1))
        } finally {
            db.close()
        }
    }

    @Test
    fun migratesVersion10ToVersion11AddingHolidays() = runTest {
        dbFile.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(dbFile, null).use { db ->
            createTables(db, 10)
            db.execSQL("INSERT INTO day_schedules (name, days, remind, createdAt, updatedAt) VALUES ('Weekdays', 'MONDAY,TUESDAY', 1, 1, 1)")
            db.version = 10
        }
        val db = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
            .addMigrations(*AppDatabase.MIGRATIONS)
            .allowMainThreadQueries()
            .build()
        try {
            // The routine stays; the holidays table is there and works.
            assertThat(db.dayRoutineDao().schedules().map { it.name }).containsExactly("Weekdays")
            val id = db.dayRoutineDao().insertHoliday(DayHolidayEntity(name = "Diwali", startDay = 20_760, endDay = 20_762, createdAt = 1))
            assertThat(db.dayRoutineDao().holidays().single()).isEqualTo(DayHolidayEntity(id, "Diwali", 20_760, 20_762, 1))
        } finally {
            db.close()
        }
    }

    private fun createVersion1Database() {
        val schema = Json.parseToJsonElement(File(SCHEMA_DIR, "1.json").readText()).jsonObject["database"]!!.jsonObject
        dbFile.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(dbFile, null).use { db ->
            schema["entities"]!!.jsonArray.forEach { entity ->
                val e = entity.jsonObject
                val table = e["tableName"]!!.jsonPrimitive.content
                db.execSQL(e["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", table))
                e["indices"]?.jsonArray?.forEach { index ->
                    db.execSQL(index.jsonObject["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", table))
                }
            }
            schema["setupQueries"]!!.jsonArray.forEach { db.execSQL(it.jsonPrimitive.content) }
            // What a 1.0/1.1 install contains.
            db.execSQL(
                "INSERT INTO apps (componentKey, packageName, activityName, label, isSystemApp, installedAt, updatedAt) " +
                    "VALUES ('com.spotify/.Main', 'com.spotify', '.Main', 'Spotify', 0, 1, 2)",
            )
            db.execSQL(
                "INSERT INTO app_prefs (componentKey, packageName, customLabel, isHidden, dockPosition, launchCount, lastLaunchedAt) " +
                    "VALUES ('com.spotify/.Main', 'com.spotify', 'Music', 0, 0, 7, 99)",
            )
            db.execSQL(
                "INSERT INTO chat_messages (conversationId, role, content, thinking, toolCallsJson, status, mode, tokensPerSecond, createdAt) " +
                    "VALUES ('default', 'USER', 'hello', NULL, NULL, 'COMPLETE', 'FAST_ACTION', NULL, 5)",
            )
            db.version = 1
        }
    }

    @Test
    fun migratesVersion1ToVersion2KeepingEveryRow() = runTest {
        createVersion1Database()
        val db = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
            .addMigrations(*AppDatabase.MIGRATIONS)
            .allowMainThreadQueries()
            .build()
        try {
            // v1 data survived.
            val rows = db.appDao().observeApps().first()
            assertThat(rows).hasSize(1)
            assertThat(rows[0].customLabel).isEqualTo("Music")
            assertThat(rows[0].dockPosition).isEqualTo(0)
            assertThat(rows[0].launchCount).isEqualTo(7)
            assertThat(db.chatDao().recent("default", 10).map { it.content }).containsExactly("hello")

            // Every v2 table is usable.
            val folderId = db.folderDao().insert(
                CustomFolderEntity(name = "Work", description = "Apps for my job", accentColorKey = "teal", sortOrder = 0, packageNames = listOf("com.slack", "com.google.android.gm"), createdAt = 1, updatedAt = 1),
            )
            assertThat(db.folderDao().get(folderId)?.packageNames).containsExactly("com.slack", "com.google.android.gm").inOrder()
            db.homeItemDao().insert(HomeItemEntity(type = HomeItemEntity.TYPE_FOLDER, pageIndex = 1, gridX = 0, gridY = 2, folderId = folderId, createdAt = 1))
            assertThat(db.homeItemDao().onPage(1)).hasSize(1)
            val todoId = db.todoDao().insert(TodoItemEntity(title = "Milk", notes = null, listName = "Shopping", priority = 2, dueTimestampMillis = null, isCompleted = false, createdAt = 1, completedAt = null))
            db.plannerDao().insert(PlannerBlockEntity(dateEpochDay = 20_000, startMinutesFromMidnight = 540, durationMinutes = 60, title = "Gym", linkedTodoId = todoId, isCompleted = false, createdAt = 1))
            assertThat(db.plannerDao().onDay(20_000).map { it.title }).containsExactly("Gym")
            db.notificationDao().upsertByKey(NotificationDigestEntity(notificationKey = "k", packageName = "p", appLabel = "App", title = "t", text = "x", category = null, postedAt = 1, isActive = true, extractionsJson = null))
            db.notificationDao().upsertByKey(NotificationDigestEntity(notificationKey = "k", packageName = "p", appLabel = "App", title = "t2", text = "y", category = null, postedAt = 2, isActive = true, extractionsJson = null))
            assertThat(db.notificationDao().since(0).map { it.title }).containsExactly("t2")
        } finally {
            db.close()
        }
    }

    @Test
    fun uninstallingAnAppRemovesItFromHomePages() = runTest {
        createVersion1Database()
        val db = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
            .addMigrations(*AppDatabase.MIGRATIONS)
            .allowMainThreadQueries()
            .build()
        try {
            db.homeItemDao().insert(HomeItemEntity(type = HomeItemEntity.TYPE_APP, pageIndex = 0, gridX = 1, gridY = 3, componentKey = "com.spotify/.Main", createdAt = 1))
            db.appDao().applySync(emptyList(), listOf("com.spotify/.Main"))
            assertThat(db.homeItemDao().all()).isEmpty()
        } finally {
            db.close()
        }
    }

    private companion object {
        /** Gradle runs unit tests from the module directory. */
        val SCHEMA_DIR = File("schemas/com.ailauncher.data.local.AppDatabase")
    }
}
