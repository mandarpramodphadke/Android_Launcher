package com.ailauncher.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.ailauncher.data.local.entity.ChatMessageEntity
import com.ailauncher.data.local.entity.CustomFolderEntity
import com.ailauncher.data.local.entity.HomeItemEntity
import com.ailauncher.data.local.entity.PlannerBlockEntity
import com.ailauncher.data.local.entity.ReminderEntity
import com.ailauncher.data.local.entity.TodoItemEntity

/**
 * USER_PROFILE: whole-table reads and replacements used only by profile export and import, inside
 * one Room transaction (ProfileRepositoryImpl). Everyday code keeps using the feature DAOs.
 */
@Dao
interface ProfileDao {
    @Query("SELECT * FROM home_items ORDER BY pageIndex, gridY, gridX")
    suspend fun homeItems(): List<HomeItemEntity>

    /** Android's own widgets stay: they are bound to this install and can't come from a file. */
    @Query("DELETE FROM home_items WHERE type != 'WIDGET'")
    suspend fun clearHomeItemsExceptWidgets()

    @Insert
    suspend fun insertHomeItems(items: List<HomeItemEntity>)

    @Query("SELECT * FROM custom_folders ORDER BY sortOrder, id")
    suspend fun folders(): List<CustomFolderEntity>

    @Query("DELETE FROM custom_folders")
    suspend fun clearFolders()

    @Insert
    suspend fun insertFolder(folder: CustomFolderEntity): Long

    @Query("UPDATE app_prefs SET customLabel = NULL, isHidden = 0, dockPosition = NULL")
    suspend fun resetAppPrefs()

    @Query("DELETE FROM app_categories")
    suspend fun clearCategories()

    @Query("DELETE FROM app_aliases")
    suspend fun clearAliases()

    @Query("SELECT * FROM todo_items ORDER BY createdAt, id")
    suspend fun todos(): List<TodoItemEntity>

    @Query("DELETE FROM todo_items")
    suspend fun clearTodos()

    @Insert
    suspend fun insertTodos(items: List<TodoItemEntity>)

    @Query("SELECT * FROM planner_blocks ORDER BY dateEpochDay, startMinutesFromMidnight")
    suspend fun plannerBlocks(): List<PlannerBlockEntity>

    @Query("DELETE FROM planner_blocks")
    suspend fun clearPlanner()

    @Insert
    suspend fun insertPlannerBlocks(items: List<PlannerBlockEntity>)

    /** Reminders still to come that AI Launcher itself rings (not ones written to a calendar). */
    @Query("SELECT * FROM reminders WHERE status = 'SCHEDULED' AND calendarEventId IS NULL AND triggerAtMillis > :now ORDER BY triggerAtMillis")
    suspend fun pendingReminders(now: Long): List<ReminderEntity>

    @Insert
    suspend fun insertReminders(items: List<ReminderEntity>)

    @Query("UPDATE reminders SET status = 'CANCELLED' WHERE id IN (:ids)")
    suspend fun cancelReminders(ids: List<Long>)

    @Query("SELECT * FROM chat_messages WHERE role IN ('USER', 'ASSISTANT') AND status = 'COMPLETE' ORDER BY createdAt, id")
    suspend fun chatMessages(): List<ChatMessageEntity>

    @Query("DELETE FROM chat_messages")
    suspend fun clearChats()

    @Insert
    suspend fun insertChats(items: List<ChatMessageEntity>)

    @Query("DELETE FROM routines")
    suspend fun clearRoutines()

    @Query("DELETE FROM search_history")
    suspend fun clearSearchHistory()

    // Privacy & data: how much of each kind is stored.
    @Query("SELECT COUNT(*) FROM chat_messages")
    suspend fun chatCount(): Int

    @Query("SELECT COUNT(*) FROM memories")
    suspend fun memoryCount(): Int

    @Query("SELECT COUNT(*) FROM notification_digest")
    suspend fun digestCount(): Int

    @Query("SELECT COUNT(*) FROM search_history")
    suspend fun searchCount(): Int

    @Query("SELECT COUNT(*) FROM app_logs")
    suspend fun logCount(): Int

    @Query("SELECT COUNT(*) FROM routine_runs")
    suspend fun routineRunCount(): Int

    @Query("SELECT COUNT(*) FROM day_records WHERE total > 0")
    suspend fun dayRecordCount(): Int
}
