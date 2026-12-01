package com.ailauncher.domain.repository

import com.ailauncher.domain.home.GridSpec
import com.ailauncher.domain.model.AppShortcut
import com.ailauncher.domain.model.AgendaEvent
import com.ailauncher.domain.model.CalendarFeed
import com.ailauncher.domain.model.ContactMatch
import com.ailauncher.domain.model.DeviceCalendar
import com.ailauncher.domain.model.CustomFolder
import com.ailauncher.domain.model.DockEntry
import com.ailauncher.domain.model.DuplicateScan
import com.ailauncher.domain.model.FileAccessLevel
import com.ailauncher.domain.model.FileEntry
import com.ailauncher.domain.model.FileQueryResult
import com.ailauncher.domain.model.ContentReport
import com.ailauncher.domain.model.FileTypeFilter
import com.ailauncher.domain.model.ReportOutcome
import com.ailauncher.domain.model.SearchFolder
import com.ailauncher.domain.model.FolderAccent
import com.ailauncher.domain.model.FolderRule
import com.ailauncher.domain.model.LauncherWidgetConfig
import com.ailauncher.domain.model.GridPosition
import com.ailauncher.domain.model.HomeItem
import com.ailauncher.domain.model.NotificationDigestItem
import com.ailauncher.domain.model.PlannerBlock
import com.ailauncher.domain.model.SensorReading
import com.ailauncher.domain.model.SmartPill
import com.ailauncher.domain.model.StorageBreakdown
import com.ailauncher.domain.model.SystemDetails
import com.ailauncher.domain.model.LiveSystemStatus
import com.ailauncher.domain.model.TodoItem
import com.ailauncher.domain.model.TodoPriority
import com.ailauncher.domain.suggestions.LaunchSignal
import com.ailauncher.domain.system.BatterySample
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** Apps, folders and widgets placed on the home screen pages (Room `home_items`). */
interface HomeLayoutRepository {
    val items: Flow<List<HomeItem>>

    /** Number of home pages (at least 1; empty pages are allowed). */
    val pageCount: Flow<Int>

    /** Places the item at the first free cell from [preferredPage] on; null when every page is full. */
    suspend fun addApp(componentKey: String, preferredPage: Int, spec: GridSpec): GridPosition?
    suspend fun addFolder(folderId: Long, preferredPage: Int, spec: GridSpec): GridPosition?
    suspend fun addWidget(appWidgetId: Int, provider: String, spanX: Int, spanY: Int, preferredPage: Int, spec: GridSpec): GridPosition?
    suspend fun addLauncherWidget(config: LauncherWidgetConfig, spanX: Int, spanY: Int, preferredPage: Int, spec: GridSpec): GridPosition?
    suspend fun setLauncherWidgetConfig(itemId: Long, config: LauncherWidgetConfig)

    /**
     * Removes [removeItemIds] and puts the folder at [at] in one step (an app dropped onto another
     * app). False, with nothing changed, when [at] would still be taken.
     */
    suspend fun replaceWithFolder(removeItemIds: List<Long>, folderId: Long, at: GridPosition, spec: GridSpec): Boolean

    suspend fun move(itemId: Long, target: GridPosition, spec: GridSpec): Boolean
    suspend fun resize(itemId: Long, spanX: Int, spanY: Int, spec: GridSpec): GridPosition?

    /** Removes the item and returns it (a widget's id must then be released by the caller). */
    suspend fun remove(itemId: Long): HomeItem?
    suspend fun removeApp(componentKey: String)
    suspend fun removeFolder(folderId: Long)

    suspend fun addPage(): Int

    /** Deletes the page and its items (returned), shifting later pages down. */
    suspend fun removePage(page: Int): List<HomeItem>
    suspend fun movePage(from: Int, to: Int)

    /** USER_PROFILE: sets the number of home pages (never fewer than the items on them need). */
    suspend fun setPages(count: Int)
}

/**
 * User folders with a name, a description and an ordered app list (Room `custom_folders`). For a
 * smart folder, [CustomFolder.packageNames] is worked out from its rule every time apps or app
 * usage change.
 */
interface FolderRepository {
    val folders: Flow<List<CustomFolder>>
    suspend fun get(id: Long): CustomFolder?
    suspend fun create(name: String, description: String?, accent: FolderAccent, packageNames: List<String>, rule: FolderRule? = null): Long
    suspend fun update(id: Long, name: String, description: String?, accent: FolderAccent)
    suspend fun setApps(id: Long, packageNames: List<String>)

    /** Makes the folder smart ([rule]) or, with null, an ordinary folder of [packageNames]. */
    suspend fun setRule(id: Long, rule: FolderRule?, packageNames: List<String> = emptyList())
    suspend fun delete(id: Long)

    /** Re-reads app usage for smart folders that depend on it (e.g. when one is opened). */
    fun refreshSmartFolders()

    /** Folder whose name matches [query] ("Work", "my work folder"), if any. */
    suspend fun findByName(query: String): CustomFolder?
}

/** The 5-slot dock, shared by pinned apps and pinned folders. */
interface DockRepository {
    val entries: Flow<List<DockEntry>>
    suspend fun pinApp(componentKey: String): Boolean
    suspend fun unpinApp(componentKey: String)
    suspend fun pinFolder(folderId: Long): Boolean
    suspend fun unpinFolder(folderId: Long)
    suspend fun move(entry: DockEntry, offset: Int)

    companion object {
        const val MAX_SIZE = 5
    }
}

interface TodoRepository {
    val todos: Flow<List<TodoItem>>
    suspend fun all(): List<TodoItem>
    suspend fun get(id: Long): TodoItem?
    suspend fun add(title: String, notes: String?, listName: String, priority: TodoPriority, dueAtMillis: Long?): TodoItem
    suspend fun update(item: TodoItem)
    suspend fun setCompleted(id: Long, completed: Boolean)
    suspend fun delete(id: Long)
}

interface PlannerRepository {
    fun observeDay(date: LocalDate): Flow<List<PlannerBlock>>
    suspend fun blocksOn(date: LocalDate): List<PlannerBlock>
    suspend fun blocksBetween(from: LocalDate, to: LocalDate): List<PlannerBlock>
    suspend fun get(id: Long): PlannerBlock?
    suspend fun schedule(date: LocalDate, startMinutes: Int, durationMinutes: Int, title: String, linkedTodoId: Long?): PlannerBlock
    suspend fun update(block: PlannerBlock)
    suspend fun remove(id: Long)
}

/** App usage from UsageStatsManager (when the user grants usage access) merged with the launcher's log. */
interface AppUsageRepository {
    fun hasUsageAccess(): Boolean

    /** packageName → last time it was in the foreground, since [sinceMillis]. */
    suspend fun lastUsedTimes(sinceMillis: Long): Map<String, Long>

    /** Individual foreground starts since [sinceMillis] (for suggestions). */
    suspend fun launchHistory(sinceMillis: Long): List<LaunchSignal>

    /** App + data + cache bytes, when storage stats are readable. */
    suspend fun appSizeBytes(packageName: String): Long?

    /** AI_CORE: packageName → time on screen since [sinceMillis]; empty without usage access. */
    suspend fun foregroundTimes(sinceMillis: Long): Map<String, Long> = emptyMap()
}

/**
 * Shared-storage files plus the launcher's own "opened through me" log. The full build reads
 * MediaStore (media permissions, optional all-files access); the Google Play build only searches
 * folders the user picked ([usesPickedFolders]).
 */
interface FileRepository {
    fun accessLevel(): FileAccessLevel

    /** True in the Google Play build: no storage permission, only [searchFolders] are searched. */
    val usesPickedFolders: Boolean
    val searchFolders: Flow<List<SearchFolder>>
    /** Keeps read access to a folder the user picked (a tree URI). */
    suspend fun addSearchFolder(uri: String): Boolean
    suspend fun removeSearchFolder(uri: String)

    suspend fun largest(limit: Int, type: FileTypeFilter): FileQueryResult
    suspend fun modifiedBetween(startMillis: Long, endMillis: Long, type: FileTypeFilter, limit: Int): FileQueryResult
    suspend fun downloadedBetween(startMillis: Long, endMillis: Long, type: FileTypeFilter, limit: Int): FileQueryResult
    suspend fun notModifiedSince(cutoffMillis: Long, type: FileTypeFilter, limit: Int): FileQueryResult
    suspend fun openedBetween(startMillis: Long, endMillis: Long, type: FileTypeFilter, limit: Int): List<FileEntry>
    suspend fun recordAccess(file: FileEntry, accessType: String)

    /** Files whose name contains [query], newest first (the command bar's instant search). */
    suspend fun searchByName(query: String, limit: Int): List<FileEntry> = emptyList()
}

/** Opt-in, on-device notification digest (auto-purged after 24 h, or as the user chose). */
interface NotificationDigestRepository {
    val digest: Flow<List<NotificationDigestItem>>

    /** packageName → active notifications, for icon badges. */
    val badgeCounts: Flow<Map<String, Int>>
    val smartPills: Flow<List<SmartPill>>
    fun hasListenerAccess(): Boolean
    suspend fun recent(sinceMillis: Long): List<NotificationDigestItem>
    suspend fun dismissPill(notificationKey: String)
    suspend fun clear()

    /** Deletes everything stored from [packageName] (when the user leaves that app out). */
    suspend fun forgetApp(packageName: String)

    /** Deletes what is older than the chosen retention. */
    suspend fun purgeExpired()
}

interface ContactRepository {
    fun hasPermission(): Boolean
    suspend fun search(name: String, limit: Int = 5): List<ContactMatch>
}

interface ShortcutRepository {
    /** Static, dynamic and pinned shortcuts (only available while this is the default launcher). */
    suspend fun shortcuts(packageName: String): List<AppShortcut>
}

/** Reports of assistant replies, sent only when the user asks (see [ContentReport]). */
interface ContentReportRepository {
    /** Replies the user reported on this phone; they stay hidden behind a "Show" button. */
    val reportedMessageIds: Flow<Set<Long>>
    suspend fun submit(report: ContentReport): ReportOutcome
}

/**
 * Battery, memory, storage, CPU, GPU, display and device details for the System info page, read
 * on the phone through public APIs that need no permission. Nothing is stored or sent.
 */
interface SystemInfoRepository {
    /** Values that don't change while the page is open (device, CPU and GPU model, display, …). */
    suspend fun details(): SystemDetails

    /** Battery, memory, storage, CPU speeds and so on, every [intervalMillis] while collected. */
    fun live(intervalMillis: Long = 1_000L): Flow<LiveSystemStatus>
}

/** SYSTEM_DASHBOARD: the opt-in battery and temperature history, kept on the phone for 7 days. */
interface BatteryHistoryRepository {
    /** The last 7 days, oldest first. Empty while the history is off. */
    val samples: Flow<List<BatterySample>>
    suspend fun clear()
}

/** SYSTEM_DASHBOARD: live readings of one sensor, only while collected (the Sensor lab page). */
interface SensorLab {
    fun readings(sensorId: Int): Flow<SensorReading>
}

/**
 * SYSTEM_DASHBOARD: where storage goes, read on the phone through MediaStore (what the full
 * version's media or all-files access allows). Nothing is deleted here: deleting goes through
 * Android's own confirmation, started by the page.
 */
interface StorageAnalyzer {
    suspend fun breakdown(): StorageBreakdown

    /** Files with the same size are hashed (SHA-256) to find exact copies; started by the user. */
    fun findDuplicates(): Flow<DuplicateScan>
}

/** Writes text to a document the user picked (Storage Access Framework). */
interface DocumentWriter {
    suspend fun writeText(uri: String, text: String): Boolean
}

/**
 * Where calendar events come from besides Google: every calendar in Android's calendar storage
 * (Outlook, Exchange, Samsung, local, CalDAV… once their app syncs them there), and calendars the
 * user subscribes to by link or imports from an .ics file, which are kept on the phone.
 */
interface CalendarSourcesRepository {
    fun canReadDeviceCalendars(): Boolean
    suspend fun deviceCalendars(): List<DeviceCalendar>

    val feeds: Flow<List<CalendarFeed>>

    /** Downloads the calendar at [url] (https or webcal) and keeps it updated. */
    suspend fun subscribe(name: String, url: String): Result<CalendarFeed>

    /** Imports a one-off .ics file ([uri] from the system file picker). */
    suspend fun importFile(name: String?, uri: String): Result<CalendarFeed>
    suspend fun refresh(feedId: Long): Result<CalendarFeed>
    suspend fun refreshAll()
    suspend fun remove(feedId: Long)

    /** Events of subscribed and imported calendars overlapping [startMillis, endMillis). */
    suspend fun feedEventsBetween(startMillis: Long, endMillis: Long): List<AgendaEvent>
}
