package com.ailauncher.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.ailauncher.data.local.dao.AppDao
import com.ailauncher.data.local.dao.AppLogDao
import com.ailauncher.data.local.dao.BatteryHistoryDao
import com.ailauncher.data.local.dao.BenchmarkDao
import com.ailauncher.data.local.dao.CalendarFeedDao
import com.ailauncher.data.local.dao.ChatDao
import com.ailauncher.data.local.dao.DayRoutineDao
import com.ailauncher.data.local.dao.FileAccessDao
import com.ailauncher.data.local.dao.FolderDao
import com.ailauncher.data.local.dao.HomeItemDao
import com.ailauncher.data.local.dao.MemoryDao
import com.ailauncher.data.local.dao.NotificationDao
import com.ailauncher.data.local.dao.PlannerDao
import com.ailauncher.data.local.dao.ProfileDao
import com.ailauncher.data.local.dao.ReminderDao
import com.ailauncher.data.local.dao.RoutineDao
import com.ailauncher.data.local.dao.SearchHistoryDao
import com.ailauncher.data.local.dao.TodoDao
import com.ailauncher.data.local.entity.AppAliasEntity
import com.ailauncher.data.local.entity.AppCategoryEntity
import com.ailauncher.data.local.entity.AppEntity
import com.ailauncher.data.local.entity.AppLogEntity
import com.ailauncher.data.local.entity.AppPrefsEntity
import com.ailauncher.data.local.entity.BatterySampleEntity
import com.ailauncher.data.local.entity.BenchmarkEntity
import com.ailauncher.data.local.entity.CalendarFeedEntity
import com.ailauncher.data.local.entity.ChatMessageEntity
import com.ailauncher.data.local.entity.CustomFolderEntity
import com.ailauncher.data.local.entity.DayCheckEntity
import com.ailauncher.data.local.entity.DayHolidayEntity
import com.ailauncher.data.local.entity.DayRecordEntity
import com.ailauncher.data.local.entity.DayScheduleEntity
import com.ailauncher.data.local.entity.DayStepEntity
import com.ailauncher.data.local.entity.FeedEventEntity
import com.ailauncher.data.local.entity.HomeItemEntity
import com.ailauncher.data.local.entity.MemoryEntity
import com.ailauncher.data.local.entity.NotificationDigestEntity
import com.ailauncher.data.local.entity.PlannerBlockEntity
import com.ailauncher.data.local.entity.RecentFileAccessEntity
import com.ailauncher.data.local.entity.ReminderEntity
import com.ailauncher.data.local.entity.RoutineEntity
import com.ailauncher.data.local.entity.RoutineRunEntity
import com.ailauncher.data.local.entity.SearchHistoryEntity
import com.ailauncher.data.local.entity.TodoItemEntity

@Database(
    entities = [
        AppEntity::class,
        AppPrefsEntity::class,
        AppCategoryEntity::class,
        AppAliasEntity::class,
        ChatMessageEntity::class,
        ReminderEntity::class,
        // v2
        HomeItemEntity::class,
        CustomFolderEntity::class,
        TodoItemEntity::class,
        PlannerBlockEntity::class,
        RecentFileAccessEntity::class,
        NotificationDigestEntity::class,
        // v4
        CalendarFeedEntity::class,
        FeedEventEntity::class,
        // v5
        MemoryEntity::class,
        // v6
        BatterySampleEntity::class,
        // v7
        AppLogEntity::class,
        // v8
        BenchmarkEntity::class,
        // v9
        RoutineEntity::class,
        RoutineRunEntity::class,
        SearchHistoryEntity::class,
        // v10
        DayScheduleEntity::class,
        DayStepEntity::class,
        DayCheckEntity::class,
        DayRecordEntity::class,
        // v11
        DayHolidayEntity::class,
    ],
    version = 11,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun appDao(): AppDao
    abstract fun chatDao(): ChatDao
    abstract fun reminderDao(): ReminderDao
    abstract fun homeItemDao(): HomeItemDao
    abstract fun folderDao(): FolderDao
    abstract fun todoDao(): TodoDao
    abstract fun plannerDao(): PlannerDao
    abstract fun fileAccessDao(): FileAccessDao
    abstract fun notificationDao(): NotificationDao
    abstract fun calendarFeedDao(): CalendarFeedDao
    abstract fun memoryDao(): MemoryDao
    abstract fun batteryHistoryDao(): BatteryHistoryDao
    abstract fun appLogDao(): AppLogDao
    abstract fun benchmarkDao(): BenchmarkDao
    abstract fun routineDao(): RoutineDao
    abstract fun searchHistoryDao(): SearchHistoryDao
    abstract fun profileDao(): ProfileDao
    abstract fun dayRoutineDao(): DayRoutineDao

    companion object {
        /** Also referenced by res/xml backup rules. */
        const val NAME = "ai_launcher.db"

        val MIGRATIONS: Array<Migration> = arrayOf(Migration1To2, Migration2To3, Migration3To4, Migration4To5, Migration5To6, Migration6To7, Migration7To8, Migration8To9, Migration9To10, Migration10To11)
    }
}

/**
 * v1 → v2: home screen pages, custom folders, to-dos, the daily planner, the file-access log and
 * the notification digest. Purely additive (new tables only), so no existing row is touched. The
 * SQL mirrors `schemas/com.ailauncher.data.local.AppDatabase/2.json` and is verified by
 * DatabaseMigrationTest.
 */
object Migration1To2 : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `home_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `type` TEXT NOT NULL, " +
                "`pageIndex` INTEGER NOT NULL, `gridX` INTEGER NOT NULL, `gridY` INTEGER NOT NULL, `spanX` INTEGER NOT NULL, " +
                "`spanY` INTEGER NOT NULL, `componentKey` TEXT, `folderId` INTEGER, `appWidgetId` INTEGER, `widgetProvider` TEXT, " +
                "`createdAt` INTEGER NOT NULL)",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_home_items_pageIndex` ON `home_items` (`pageIndex`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_home_items_componentKey` ON `home_items` (`componentKey`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_home_items_folderId` ON `home_items` (`folderId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_home_items_appWidgetId` ON `home_items` (`appWidgetId`)")

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `custom_folders` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                "`description` TEXT, `accentColorKey` TEXT NOT NULL, `sortOrder` INTEGER NOT NULL, `packageNames` TEXT NOT NULL, " +
                "`dockPosition` INTEGER, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_custom_folders_sortOrder` ON `custom_folders` (`sortOrder`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_custom_folders_dockPosition` ON `custom_folders` (`dockPosition`)")

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `todo_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, " +
                "`notes` TEXT, `listName` TEXT NOT NULL, `priority` INTEGER NOT NULL, `dueTimestampMillis` INTEGER, " +
                "`isCompleted` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `completedAt` INTEGER)",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_todo_items_listName` ON `todo_items` (`listName`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_todo_items_isCompleted` ON `todo_items` (`isCompleted`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_todo_items_dueTimestampMillis` ON `todo_items` (`dueTimestampMillis`)")

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `planner_blocks` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`dateEpochDay` INTEGER NOT NULL, `startMinutesFromMidnight` INTEGER NOT NULL, `durationMinutes` INTEGER NOT NULL, " +
                "`title` TEXT NOT NULL, `linkedTodoId` INTEGER, `isCompleted` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_planner_blocks_dateEpochDay_startMinutesFromMidnight` " +
                "ON `planner_blocks` (`dateEpochDay`, `startMinutesFromMidnight`)",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_planner_blocks_linkedTodoId` ON `planner_blocks` (`linkedTodoId`)")

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `recent_file_access` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `uri` TEXT NOT NULL, " +
                "`displayName` TEXT NOT NULL, `mimeType` TEXT, `sizeBytes` INTEGER, `accessType` TEXT NOT NULL, " +
                "`accessedAt` INTEGER NOT NULL)",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_recent_file_access_accessedAt` ON `recent_file_access` (`accessedAt`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_recent_file_access_uri` ON `recent_file_access` (`uri`)")

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `notification_digest` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`notificationKey` TEXT NOT NULL, `packageName` TEXT NOT NULL, `appLabel` TEXT NOT NULL, `title` TEXT, `text` TEXT, " +
                "`category` TEXT, `postedAt` INTEGER NOT NULL, `isActive` INTEGER NOT NULL, `extractionsJson` TEXT, " +
                "`pillDismissed` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_notification_digest_notificationKey` ON `notification_digest` (`notificationKey`)",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_notification_digest_postedAt` ON `notification_digest` (`postedAt`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_notification_digest_packageName` ON `notification_digest` (`packageName`)")
    }
}

/**
 * v2 → v3 (launcher 1.4): launcher-drawn widgets on home pages (`home_items.launcherWidget`) and
 * smart folders (`custom_folders.smartRule`). Two nullable columns, so every row stays as it was.
 */
object Migration2To3 : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `home_items` ADD COLUMN `launcherWidget` TEXT")
        db.execSQL("ALTER TABLE `custom_folders` ADD COLUMN `smartRule` TEXT")
    }
}

/**
 * v3 → v4 (launcher 1.6): calendars subscribed by link or imported from .ics files, and their
 * events. New tables only.
 */
object Migration3To4 : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `calendar_feeds` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                "`url` TEXT, `colorArgb` INTEGER NOT NULL, `lastSyncedAt` INTEGER, `lastError` TEXT, `eventCount` INTEGER NOT NULL, " +
                "`createdAt` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `feed_events` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `feedId` INTEGER NOT NULL, " +
                "`title` TEXT NOT NULL, `location` TEXT, `startMillis` INTEGER NOT NULL, `endMillis` INTEGER NOT NULL, `allDay` INTEGER NOT NULL)",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_feed_events_feedId` ON `feed_events` (`feedId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_feed_events_startMillis` ON `feed_events` (`startMillis`)")
    }
}

/** v4 → v5: the assistant's memories (ASSISTANT_MEMORY). One new table; nothing else changes. */
object Migration4To5 : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `memories` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `text` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)")
    }
}

/** v5 → v6: the opt-in battery history (SYSTEM_DASHBOARD). One new table; nothing else changes. */
object Migration5To6 : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `battery_samples` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `takenAt` INTEGER NOT NULL, " +
                "`level` INTEGER, `charging` INTEGER NOT NULL, `plugged` TEXT, `temperatureC` REAL, `voltageMv` INTEGER, " +
                "`currentMa` INTEGER, `thermalLevel` INTEGER)",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_battery_samples_takenAt` ON `battery_samples` (`takenAt`)")
    }
}

/** v6 → v7: the Log Center's technical log (DEVELOPER_MODE). One new table; nothing else changes. */
object Migration6To7 : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `app_logs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `at` INTEGER NOT NULL, " +
                "`level` TEXT NOT NULL, `category` TEXT NOT NULL, `message` TEXT NOT NULL)",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_app_logs_at` ON `app_logs` (`at`)")
    }
}

/**
 * v7 → v8 (AI_CORE): contextual memory (category, importance, expiry, last change) and Model Lab
 * benchmarks. Existing memories become normal-importance notes that never expire.
 */
object Migration7To8 : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `memories` ADD COLUMN `category` TEXT NOT NULL DEFAULT 'NOTE'")
        db.execSQL("ALTER TABLE `memories` ADD COLUMN `importance` INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE `memories` ADD COLUMN `expiresAt` INTEGER")
        db.execSQL("ALTER TABLE `memories` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("UPDATE `memories` SET `updatedAt` = `createdAt`")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `benchmarks` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `at` INTEGER NOT NULL, " +
                "`modelId` TEXT NOT NULL, `modelName` TEXT NOT NULL, `backend` TEXT NOT NULL, `contextSize` INTEGER NOT NULL, " +
                "`threads` INTEGER NOT NULL, `loadMillis` INTEGER NOT NULL, `promptTokens` INTEGER NOT NULL, `promptMillis` INTEGER NOT NULL, " +
                "`firstTokenMillis` INTEGER, `generatedTokens` INTEGER NOT NULL, `generationMillis` INTEGER NOT NULL, `peakRamBytes` INTEGER, " +
                "`thermalStart` INTEGER, `thermalEnd` INTEGER, `error` TEXT)",
        )
    }
}

/**
 * v8 → v9 (SMART_ROUTINES, UNIVERSAL_SEARCH): routines, their run history and the optional search
 * history. New tables only; nothing existing is touched.
 */
object Migration8To9 : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `routines` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                "`enabled` INTEGER NOT NULL, `triggerJson` TEXT NOT NULL, `actionsJson` TEXT NOT NULL, `askFirst` INTEGER NOT NULL, " +
                "`createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `lastRunAt` INTEGER)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `routine_runs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `routineId` INTEGER NOT NULL, " +
                "`routineName` TEXT NOT NULL, `at` INTEGER NOT NULL, `trigger` TEXT NOT NULL, `outcome` TEXT NOT NULL, `detail` TEXT)",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_routine_runs_routineId` ON `routine_runs` (`routineId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_routine_runs_at` ON `routine_runs` (`at`)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `search_history` (`query` TEXT NOT NULL, `at` INTEGER NOT NULL, `uses` INTEGER NOT NULL, PRIMARY KEY(`query`))")
    }
}

/**
 * v9 → v10 (DAILY_ROUTINE): day schedules, their steps, what was ticked off and the per-day
 * summary for the contribution grid. New tables only; nothing existing is touched.
 */
object Migration9To10 : Migration(9, 10) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `day_schedules` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                "`days` TEXT NOT NULL, `remind` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `day_steps` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `scheduleId` INTEGER NOT NULL, " +
                "`title` TEXT NOT NULL, `kind` TEXT NOT NULL, `startMinutes` INTEGER NOT NULL, `durationMinutes` INTEGER NOT NULL)",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_day_steps_scheduleId` ON `day_steps` (`scheduleId`)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `day_checks` (`epochDay` INTEGER NOT NULL, `stepId` INTEGER NOT NULL, `title` TEXT NOT NULL, " +
                "`doneAt` INTEGER NOT NULL, PRIMARY KEY(`epochDay`, `stepId`))",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `day_records` (`epochDay` INTEGER NOT NULL, `scheduleName` TEXT NOT NULL, `total` INTEGER NOT NULL, " +
                "`done` INTEGER NOT NULL, PRIMARY KEY(`epochDay`))",
        )
    }
}

/**
 * v10 → v11 (ROUTINE_HOLIDAYS): the Daily routine's holidays. A new table only; nothing existing
 * is touched.
 */
object Migration10To11 : Migration(10, 11) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `day_holidays` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                "`startDay` INTEGER NOT NULL, `endDay` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)",
        )
    }
}
