package com.ailauncher.data.profile

import androidx.room.withTransaction
import com.ailauncher.BuildConfig
import com.ailauncher.data.backup.BackupCrypto
import com.ailauncher.data.backup.BackupPayload
import com.ailauncher.data.dayroutine.DayRoutineRepositoryImpl
import com.ailauncher.data.local.AppDatabase
import com.ailauncher.data.local.entity.AppAliasEntity
import com.ailauncher.data.local.entity.AppCategoryEntity
import com.ailauncher.data.local.entity.AppPrefsEntity
import com.ailauncher.data.local.entity.ChatMessageEntity
import com.ailauncher.data.local.entity.CustomFolderEntity
import com.ailauncher.data.local.entity.DayHolidayEntity
import com.ailauncher.data.local.entity.DayRecordEntity
import com.ailauncher.data.local.entity.DayScheduleEntity
import com.ailauncher.data.local.entity.DayStepEntity
import com.ailauncher.data.local.entity.HomeItemEntity
import com.ailauncher.data.local.entity.MemoryEntity
import com.ailauncher.data.local.entity.PlannerBlockEntity
import com.ailauncher.data.local.entity.ReminderEntity
import com.ailauncher.data.local.entity.RoutineEntity
import com.ailauncher.data.local.entity.SearchHistoryEntity
import com.ailauncher.data.local.entity.TodoItemEntity
import com.ailauncher.domain.automation.RoutineRules
import com.ailauncher.domain.dayroutine.DayRoutineRules
import com.ailauncher.domain.dayroutine.RoutineHoliday
import com.ailauncher.domain.model.CategorySource
import com.ailauncher.domain.model.ChatRole
import com.ailauncher.domain.model.LauncherSettings
import com.ailauncher.domain.model.Memory
import com.ailauncher.domain.model.MessageStatus
import com.ailauncher.domain.model.ModelConfig
import com.ailauncher.domain.model.ReminderStatus
import com.ailauncher.domain.profile.AiConfigurationSection
import com.ailauncher.domain.profile.AliasRecord
import com.ailauncher.domain.profile.AppOrganizationSection
import com.ailauncher.domain.profile.AppPrefRecord
import com.ailauncher.domain.profile.CategoryOutcome
import com.ailauncher.domain.profile.CategoryRecord
import com.ailauncher.domain.profile.CategoryResult
import com.ailauncher.domain.profile.ChatRecord
import com.ailauncher.domain.profile.DayHolidayRecord
import com.ailauncher.domain.profile.DayRecordRecord
import com.ailauncher.domain.profile.DayScheduleRecord
import com.ailauncher.domain.profile.DayStepRecord
import com.ailauncher.domain.profile.FolderRecord
import com.ailauncher.domain.profile.HomeItemRecord
import com.ailauncher.domain.profile.ImportMode
import com.ailauncher.domain.profile.ImportReport
import com.ailauncher.domain.profile.LauncherSection
import com.ailauncher.domain.profile.MemoryRecord
import com.ailauncher.domain.profile.PlannerRecord
import com.ailauncher.domain.profile.ProductivitySection
import com.ailauncher.domain.profile.ProfileCategories
import com.ailauncher.domain.profile.ProfileCategory
import com.ailauncher.domain.profile.ProfileException
import com.ailauncher.domain.profile.ProfileFile
import com.ailauncher.domain.profile.ProfileKeys
import com.ailauncher.domain.profile.ProfileMetadata
import com.ailauncher.domain.profile.ProfileSettingsMap
import com.ailauncher.domain.profile.ProfileValidator
import com.ailauncher.domain.profile.ProfileVerifier
import com.ailauncher.domain.profile.ReminderRecord
import com.ailauncher.domain.profile.RoutineRecord
import com.ailauncher.domain.profile.SearchSection
import com.ailauncher.domain.profile.Severity
import com.ailauncher.domain.profile.TodoRecord
import com.ailauncher.domain.repository.HomeLayoutRepository
import com.ailauncher.domain.repository.ReminderRepository
import com.ailauncher.domain.repository.SettingsRepository
import com.ailauncher.domain.util.bestEffort
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

/**
 * USER_PROFILE: turns this phone's AI Launcher data into a profile and back. Imports are checked
 * as a whole first (ProfileValidator), a recovery snapshot is saved, the database part runs in one
 * Room transaction and settings in one DataStore edit, and the result is read back and compared
 * with the file (ProfileVerifier). If anything fails, the snapshot is restored.
 */
@Singleton
class ProfileRepositoryImpl @Inject constructor(
    private val db: AppDatabase,
    private val settings: SettingsRepository,
    private val homeLayout: HomeLayoutRepository,
    private val reminders: ReminderRepository,
    private val snapshots: ProfileSnapshotStore,
    private val environment: ProfileEnvironment,
) {
    private val dao get() = db.profileDao()

    // =============================================================================== export

    suspend fun current(
        categories: Set<ProfileCategory> = ProfileCategory.entries.toSet(),
        includeSearchHistory: Boolean = false,
        name: String = "My AI Launcher",
        now: Long = System.currentTimeMillis(),
    ): ProfileFile {
        val s = settings.launcherSettings.first()
        val model = settings.modelConfig.first()
        fun has(c: ProfileCategory) = c in categories
        val c = ProfileCategories(
            launcher = if (has(ProfileCategory.LAUNCHER)) launcherSection(s) else null,
            appearance = if (has(ProfileCategory.APPEARANCE)) ProfileSettingsMap.slice(s, ProfileCategory.APPEARANCE) else null,
            gestures = if (has(ProfileCategory.GESTURES)) ProfileSettingsMap.slice(s, ProfileCategory.GESTURES) else null,
            aiConfiguration = if (has(ProfileCategory.AI_CONFIGURATION)) AiConfigurationSection(ProfileSettingsMap.slice(s, ProfileCategory.AI_CONFIGURATION), ProfileSettingsMap.toJson(model)) else null,
            aiMemories = if (has(ProfileCategory.AI_MEMORIES)) db.memoryDao().all().map { MemoryRecord(it.text, it.category, importanceName(it.importance), it.createdAt, it.updatedAt, it.expiresAt) } else null,
            assistantHistory = if (has(ProfileCategory.ASSISTANT_HISTORY)) dao.chatMessages().map { ChatRecord(it.conversationId, it.role.lowercase(), it.content, it.createdAt) } else null,
            productivity = if (has(ProfileCategory.PRODUCTIVITY)) productivitySection(s, now) else null,
            automation = if (has(ProfileCategory.AUTOMATION)) db.routineDao().all().map { r ->
                RoutineRecord(r.name, r.enabled, r.askFirst, Json.parseToJsonElement(r.triggerJson), Json.parseToJsonElement(r.actionsJson))
            } else null,
            appOrganization = if (has(ProfileCategory.APP_ORGANIZATION)) AppOrganizationSection(
                categories = db.appDao().allCategories().map { CategoryRecord(it.packageName, it.category, it.source) },
                aliases = db.appDao().allAliases().map { AliasRecord(it.displayAlias, it.componentKey) },
            ) else null,
            searchPreferences = if (has(ProfileCategory.SEARCH_PREFERENCES)) SearchSection(
                ProfileSettingsMap.slice(s, ProfileCategory.SEARCH_PREFERENCES),
                if (includeSearchHistory) db.searchHistoryDao().all().map { it.query } else null,
            ) else null,
            privacyPreferences = if (has(ProfileCategory.PRIVACY_PREFERENCES)) ProfileSettingsMap.slice(s, ProfileCategory.PRIVACY_PREFERENCES) else null,
        )
        return ProfileFile(
            ProfileMetadata(
                profileName = name.trim().ifEmpty { "My AI Launcher" }.take(100),
                exportVersion = BuildConfig.VERSION_NAME,
                exportedAt = Instant.ofEpochMilli(now).toString(),
                categories = c.present.map { it.key },
            ),
            c,
        )
    }

    private suspend fun launcherSection(s: LauncherSettings): LauncherSection {
        val folders = dao.folders()
        val folderNames = folders.associate { it.id to it.name }
        return LauncherSection(
            settings = ProfileSettingsMap.slice(s, ProfileCategory.LAUNCHER),
            pages = homeLayout.pageCount.first(),
            homeItems = dao.homeItems().mapNotNull { item ->
                when (item.type) {
                    HomeItemEntity.TYPE_APP -> item.componentKey?.let { HomeItemRecord("app", item.pageIndex, item.gridX, item.gridY, item.spanX, item.spanY, app = it) }
                    HomeItemEntity.TYPE_FOLDER -> item.folderId?.let(folderNames::get)?.let { HomeItemRecord("folder", item.pageIndex, item.gridX, item.gridY, item.spanX, item.spanY, folder = it) }
                    HomeItemEntity.TYPE_LAUNCHER_WIDGET -> item.launcherWidget?.let { HomeItemRecord("launcher_widget", item.pageIndex, item.gridX, item.gridY, item.spanX, item.spanY, widget = it) }
                    // Android's own widgets are bound to this install.
                    else -> null
                }
            },
            folders = folders.map { FolderRecord(it.name, it.description, it.accentColorKey, it.sortOrder, it.packageNames, it.dockPosition, it.smartRule) },
            apps = db.appDao().allPrefs()
                .filter { it.customLabel != null || it.isHidden || it.dockPosition != null }
                .map { AppPrefRecord(it.componentKey, it.packageName, it.customLabel, it.isHidden, it.dockPosition) },
        )
    }

    private suspend fun productivitySection(s: LauncherSettings, now: Long) = ProductivitySection(
        settings = ProfileSettingsMap.slice(s, ProfileCategory.PRODUCTIVITY),
        todos = dao.todos().map { TodoRecord(it.title, it.notes, it.listName, PRIORITIES[it.priority.coerceIn(0, 2)], it.dueTimestampMillis, it.isCompleted, it.createdAt, it.completedAt) },
        planner = dao.plannerBlocks().map { b ->
            PlannerRecord(LocalDate.ofEpochDay(b.dateEpochDay).toString(), LocalTime.of(b.startMinutesFromMidnight / 60 % 24, b.startMinutesFromMidnight % 60).toString(), b.durationMinutes, b.title, b.isCompleted)
        },
        reminders = dao.pendingReminders(now).map { ReminderRecord(it.title, it.triggerAtMillis) },
        dayRoutine = dayRoutineRecords().takeIf { it.isNotEmpty() },
        dayRoutineHistory = db.dayRoutineDao().records().filter { it.total > 0 }
            .map { DayRecordRecord(LocalDate.ofEpochDay(it.epochDay).toString(), it.scheduleName, it.total, it.done) }
            .takeIf { it.isNotEmpty() },
        dayRoutineHolidays = if (!BuildConfig.ROUTINE_HOLIDAYS) null else db.dayRoutineDao().holidays()
            .map { DayHolidayRecord(it.name, LocalDate.ofEpochDay(it.startDay).toString(), LocalDate.ofEpochDay(it.endDay).toString()) }
            .takeIf { it.isNotEmpty() },
    )

    private suspend fun dayRoutineRecords(): List<DayScheduleRecord> {
        val steps = db.dayRoutineDao().steps().groupBy { it.scheduleId }
        return db.dayRoutineDao().schedules().map { s ->
            DayScheduleRecord(
                name = s.name,
                days = DayRoutineRepositoryImpl.decodeDays(s.days).sorted().map { it.name },
                remind = s.remind,
                steps = steps[s.id].orEmpty().sortedBy { it.startMinutes }.map {
                    DayStepRecord(it.title, it.kind, LocalTime.of(it.startMinutes / 60 % 24, it.startMinutes % 60).toString(), it.durationMinutes)
                },
            )
        }
    }

    // ============================================================================== import

    /**
     * Imports [categories] of [file] in [mode]. Returns what happened per category; on failure
     * the snapshot taken first has been restored ([ImportReport.rolledBack]).
     */
    suspend fun import(file: ProfileFile, categories: Set<ProfileCategory>, mode: ImportMode, takeSnapshot: Boolean = true): ImportReport {
        val issues = ProfileValidator.validate(file)
        val blocked = issues.filter { it.severity == Severity.ERROR }.mapNotNull { it.category }.toSet()
        val wanted = (if (mode == ImportMode.RESTORE) file.categories.present else categories.intersect(file.categories.present))
        val chosen = wanted - blocked
        val skipped = (wanted intersect blocked).map { CategoryResult(it, CategoryOutcome.SKIPPED, issues.first { i -> i.category == it && i.severity == Severity.ERROR }.message) }
        if (chosen.isEmpty()) return ImportReport(skipped)
        val replace = mode != ImportMode.MERGE
        val snapshotName = if (takeSnapshot) snapshots.save("Before import", current(includeSearchHistory = true)) else null

        val skippedSettings = HashMap<ProfileCategory, Set<String>>()
        val counts = HashMap<ProfileCategory, Int>()
        val c = file.categories.only(chosen)
        try {
            // Settings are worked out first (pure), so a bad value can't fail half-way.
            var newSettings = settings.launcherSettings.first()
            var newModel = settings.modelConfig.first()
            fun applySettings(category: ProfileCategory, values: JsonObject?) {
                values ?: return
                val (next, dropped) = ProfileSettingsMap.apply(newSettings, category, values)
                newSettings = next
                skippedSettings[category] = skippedSettings[category].orEmpty() + dropped
            }
            applySettings(ProfileCategory.LAUNCHER, c.launcher?.settings)
            applySettings(ProfileCategory.APPEARANCE, c.appearance)
            applySettings(ProfileCategory.GESTURES, c.gestures)
            applySettings(ProfileCategory.AI_CONFIGURATION, c.aiConfiguration?.settings)
            applySettings(ProfileCategory.PRODUCTIVITY, c.productivity?.settings)
            applySettings(ProfileCategory.SEARCH_PREFERENCES, c.searchPreferences?.settings)
            applySettings(ProfileCategory.PRIVACY_PREFERENCES, c.privacyPreferences)
            // An icon pack that isn't installed here falls back to the default icons.
            val pack = newSettings.iconPackPackage
            if (pack != null && pack !in environment.iconPacks()) {
                newSettings = newSettings.copy(iconPackPackage = null)
                skippedSettings[ProfileCategory.LAUNCHER] = skippedSettings[ProfileCategory.LAUNCHER].orEmpty() + "iconPackPackage"
            }
            c.aiConfiguration?.model?.let { values ->
                val (next, dropped) = ProfileSettingsMap.applyModel(newModel, values)
                // A model that isn't on this phone isn't switched to (it would need a download first).
                newModel = if (next.activeModelId != newModel.activeModelId && next.activeModelId !in environment.models()) {
                    skippedSettings[ProfileCategory.AI_CONFIGURATION] = skippedSettings[ProfileCategory.AI_CONFIGURATION].orEmpty() + "activeModelId"
                    next.copy(activeModelId = newModel.activeModelId)
                } else {
                    next
                }
                skippedSettings[ProfileCategory.AI_CONFIGURATION] = skippedSettings[ProfileCategory.AI_CONFIGURATION].orEmpty() + dropped
            }

            val installed = environment.installedPackages()
            val cancelledReminders = db.withTransaction {
                c.launcher?.let { counts[ProfileCategory.LAUNCHER] = applyLauncher(it, replace, installed) }
                c.appOrganization?.let { counts[ProfileCategory.APP_ORGANIZATION] = applyOrganization(it, replace) }
                c.aiMemories?.let { counts[ProfileCategory.AI_MEMORIES] = applyMemories(it, replace) }
                c.assistantHistory?.let { counts[ProfileCategory.ASSISTANT_HISTORY] = applyChats(it, replace) }
                c.automation?.let { counts[ProfileCategory.AUTOMATION] = applyRoutines(it, replace) }
                c.searchPreferences?.history?.let { applySearchHistory(it, replace) }
                c.productivity?.let { p ->
                    val (n, cancelled) = applyProductivity(p, replace)
                    counts[ProfileCategory.PRODUCTIVITY] = n
                    cancelled
                } ?: emptyList()
            }
            val keep = settings.launcherSettings.first()
            // Onboarding stays as it is here: an import must never lock anyone out of their home screen.
            settings.updateLauncherSettings { newSettings.copy(onboardingCompleted = keep.onboardingCompleted, modelSetupSeen = keep.modelSetupSeen) }
            if (c.aiConfiguration != null) settings.updateModelConfig { newModel }
            c.launcher?.let { homeLayout.setPages(it.pages.coerceIn(1, ProfileValidator.MAX_PAGES)) }
            cancelledReminders.forEach { reminders.cancel(it) }
            if (c.productivity != null) reminders.rescheduleAll()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            // The transaction has rolled back the database; put settings and the rest back too.
            snapshotName?.let { name -> bestEffort { snapshots.load(name)?.let { import(it, it.categories.present, ImportMode.RESTORE, takeSnapshot = false) } } }
            return ImportReport(skipped + chosen.map { CategoryResult(it, CategoryOutcome.FAILED, e.message ?: e.javaClass.simpleName) }, rolledBack = true, snapshotName = snapshotName)
        }

        // Read the phone back and compare with the file.
        val after = current(chosen, includeSearchHistory = true)
        val results = chosen.sortedBy { it.ordinal }.map { cat ->
            ProfileVerifier.verify(cat, c, after.categories, skippedSettings[cat].orEmpty(), counts[cat] ?: 0)
        }
        return ImportReport(skipped + results, snapshotName = snapshotName)
    }

    private suspend fun applyLauncher(l: LauncherSection, replace: Boolean, installed: Set<String>): Int {
        val now = System.currentTimeMillis()
        val folderIds = HashMap<String, Long>()
        val existing = dao.folders()
        if (replace) dao.clearFolders() else existing.forEach { folderIds[ProfileKeys.folder(FolderRecord(it.name))] = it.id }
        var count = 0
        l.folders.filter { it.name.isNotBlank() && it.name.length <= 60 && it.packages.all(ProfileValidator::validPackage) }.forEach { f ->
            val key = ProfileKeys.folder(f)
            val here = folderIds[key]
            if (here != null) {
                // Merge: one folder of that name, with both sets of apps.
                existing.firstOrNull { it.id == here }?.let { e ->
                    db.folderDao().update(e.copy(packageNames = (e.packageNames + f.packages).distinct(), description = e.description ?: f.description, updatedAt = now))
                }
            } else {
                folderIds[key] = dao.insertFolder(
                    CustomFolderEntity(name = f.name.trim(), description = f.description?.take(ProfileValidator.MAX_TEXT), accentColorKey = f.accent, sortOrder = f.order,
                        packageNames = f.packages.distinct(), dockPosition = f.dockPosition, createdAt = now, updatedAt = now, smartRule = f.smartRule),
                )
            }
            count++
        }
        if (replace) dao.resetAppPrefs()
        val prefs = db.appDao().allPrefs().associateBy { it.componentKey }
        db.appDao().upsertPrefs(
            l.apps.filter { ProfileValidator.validComponent(it.app) && ProfileValidator.validPackage(it.packageName) }.map { r ->
                (prefs[r.app] ?: AppPrefsEntity(r.app, r.packageName)).copy(customLabel = r.customLabel?.take(100), isHidden = r.hidden, dockPosition = r.dockPosition)
            },
        )
        count += l.apps.size
        if (replace) dao.clearHomeItemsExceptWidgets()
        val occupied = dao.homeItems().flatMap { cells(it.pageIndex, it.gridX, it.gridY, it.spanX, it.spanY) }.toMutableSet()
        val onHome = dao.homeItems().mapNotNull { it.componentKey }.toMutableSet()
        val items = l.homeItems.filter { ProfileValidator.homeItemOk(it, l.pages) }.mapNotNull { r ->
            val area = cells(r.page, r.x, r.y, r.spanX, r.spanY)
            if (area.any { it in occupied }) return@mapNotNull null
            val entity = when (r.type) {
                "app" -> r.app?.takeIf { it.substringBefore('/') in installed && it !in onHome }?.let {
                    HomeItemEntity(type = HomeItemEntity.TYPE_APP, pageIndex = r.page, gridX = r.x, gridY = r.y, componentKey = it, createdAt = now)
                }
                "folder" -> folderIds[ProfileKeys.folder(FolderRecord(r.folder.orEmpty()))]?.let {
                    HomeItemEntity(type = HomeItemEntity.TYPE_FOLDER, pageIndex = r.page, gridX = r.x, gridY = r.y, folderId = it, createdAt = now)
                }
                "launcher_widget" -> HomeItemEntity(type = HomeItemEntity.TYPE_LAUNCHER_WIDGET, pageIndex = r.page, gridX = r.x, gridY = r.y, spanX = r.spanX, spanY = r.spanY, launcherWidget = r.widget, createdAt = now)
                else -> null
            } ?: return@mapNotNull null
            occupied += area
            entity.componentKey?.let(onHome::add)
            entity
        }
        dao.insertHomeItems(items)
        return count + items.size
    }

    private fun cells(page: Int, x: Int, y: Int, w: Int, h: Int) = (x until x + w).flatMap { cx -> (y until y + h).map { cy -> Triple(page, cx, cy) } }

    private suspend fun applyOrganization(o: AppOrganizationSection, replace: Boolean): Int {
        val now = System.currentTimeMillis()
        if (replace) {
            dao.clearCategories()
            dao.clearAliases()
        }
        val userHere = if (replace) emptySet() else db.appDao().allCategories().filter { it.source == CategorySource.USER.name }.map { it.packageName }.toSet()
        val categories = o.categories.filter { ProfileValidator.validPackage(it.packageName) && it.packageName !in userHere }.mapNotNull { r ->
            // DETAILED_CATEGORIES: a detailed name (1.35) or one of the 13 broad ones, stored as it came.
            val category = com.ailauncher.domain.model.CategoryNames.stored(r.category) ?: return@mapNotNull null
            val source = CategorySource.entries.firstOrNull { it.name == r.source } ?: CategorySource.AI
            AppCategoryEntity(r.packageName, category, source.name, now)
        }
        db.appDao().upsertCategories(categories)
        val aliasesHere = if (replace) emptyList() else db.appDao().allAliases().map { AliasRecord(it.displayAlias, it.componentKey) }
        val aliases = ProfileKeys.newOnes(aliasesHere, o.aliases.filter { it.alias.isNotBlank() && it.alias.length <= 60 && ProfileValidator.validComponent(it.app) }, ProfileKeys::alias)
        db.appDao().upsertAliases(aliases.map { AppAliasEntity(com.ailauncher.domain.search.FuzzyMatcher.normalize(it.alias), it.app, it.alias.trim()) })
        return categories.size + aliases.size
    }

    private suspend fun applyMemories(list: List<MemoryRecord>, replace: Boolean): Int {
        if (replace) db.memoryDao().clear()
        val here = if (replace) emptyList() else db.memoryDao().all().map { MemoryRecord(it.text, createdAt = it.createdAt) }
        val now = System.currentTimeMillis()
        val fresh = ProfileKeys.newOnes(here, list.filter(ProfileValidator::memoryOk).filter { it.expiresAt == null || it.expiresAt > now }) { ProfileKeys.memory(it.text) }
        fresh.sortedBy { it.updatedAt }.forEach { m ->
            db.memoryDao().insert(
                MemoryEntity(text = m.text.trim(), createdAt = m.createdAt, category = ProfileValidator.memoryCategory(m.category).name,
                    importance = ProfileValidator.memoryImportance(m.importance).ordinal, expiresAt = m.expiresAt, updatedAt = m.updatedAt),
            )
        }
        db.memoryDao().trim(Memory.MAX_COUNT)
        return fresh.size
    }

    private suspend fun applyChats(list: List<ChatRecord>, replace: Boolean): Int {
        if (replace) dao.clearChats()
        val here = if (replace) emptyList() else dao.chatMessages().map { ChatRecord(it.conversationId, it.role.lowercase(), it.content, it.createdAt) }
        val fresh = ProfileKeys.newOnes(here, list.filter { it.role in setOf("user", "assistant") && it.text.length <= ProfileValidator.MAX_CHAT_TEXT && it.at > 0 }, ProfileKeys::chat)
        dao.insertChats(
            fresh.sortedBy { it.at }.map {
                ChatMessageEntity(conversationId = it.conversation.take(60), role = if (it.role == "user") ChatRole.USER.name else ChatRole.ASSISTANT.name, content = it.text,
                    thinking = null, toolCallsJson = null, status = MessageStatus.COMPLETE.name, mode = null, tokensPerSecond = null, createdAt = it.at)
            },
        )
        return fresh.size
    }

    private suspend fun applyRoutines(list: List<RoutineRecord>, replace: Boolean): Int {
        if (replace) dao.clearRoutines()
        val here = if (replace) emptyList() else db.routineDao().all().map { RoutineRecord(it.name, trigger = JsonObject(emptyMap()), actions = JsonObject(emptyMap())) }
        val fresh = ProfileKeys.newOnes(here, list, ProfileKeys::routine).mapNotNull(ProfileValidator::routineOf)
        val now = System.currentTimeMillis()
        val room = com.ailauncher.domain.automation.Routine.MAX_ROUTINES - db.routineDao().all().size
        // Never run imported automation: every imported routine starts switched off.
        fresh.take(room.coerceAtLeast(0)).forEach { r ->
            db.routineDao().insert(RoutineEntity(0, r.name, false, RoutineRules.encodeTrigger(r.trigger), RoutineRules.encodeActions(r.actions), r.askFirst, now, now, null))
        }
        return fresh.size
    }

    private suspend fun applySearchHistory(list: List<String>, replace: Boolean) {
        if (replace) dao.clearSearchHistory()
        val now = System.currentTimeMillis()
        list.map { it.trim() }.filter { it.isNotEmpty() && it.length <= 100 }.distinctBy { it.lowercase() }.take(ProfileValidator.KEPT_HISTORY).forEachIndexed { i, q ->
            db.searchHistoryDao().upsert(SearchHistoryEntity(q, now - i, 1))
        }
        db.searchHistoryDao().trim(ProfileValidator.KEPT_HISTORY)
    }

    /** Returns the count and the ids of reminders whose alarms must be cancelled (after the transaction). */
    private suspend fun applyProductivity(p: ProductivitySection, replace: Boolean): Pair<Int, List<Long>> {
        val now = System.currentTimeMillis()
        val todosHere = if (replace) emptyList() else dao.todos().map { TodoRecord(it.title, it.notes, it.listName, PRIORITIES[it.priority.coerceIn(0, 2)], it.dueTimestampMillis, it.isCompleted, it.createdAt, it.completedAt) }
        if (replace) dao.clearTodos()
        val todos = ProfileKeys.newOnes(todosHere, p.todos.filter(ProfileValidator::todoOk), ProfileKeys::todo)
        dao.insertTodos(
            todos.map {
                TodoItemEntity(title = it.title.trim(), notes = it.notes, listName = it.list.trim(), priority = PRIORITIES.indexOf(it.priority.lowercase()).coerceAtLeast(0),
                    dueTimestampMillis = it.due, isCompleted = it.completed, createdAt = it.createdAt, completedAt = it.completedAt)
            },
        )
        val blocksHere = if (replace) emptyList() else dao.plannerBlocks().map { b ->
            PlannerRecord(LocalDate.ofEpochDay(b.dateEpochDay).toString(), LocalTime.of(b.startMinutesFromMidnight / 60 % 24, b.startMinutesFromMidnight % 60).toString(), b.durationMinutes, b.title, b.isCompleted)
        }
        if (replace) dao.clearPlanner()
        val blocks = ProfileKeys.newOnes(blocksHere, p.planner.filter(ProfileValidator::plannerOk), ProfileKeys::planner)
        dao.insertPlannerBlocks(
            blocks.map {
                val start = LocalTime.parse(it.start)
                PlannerBlockEntity(dateEpochDay = LocalDate.parse(it.date).toEpochDay(), startMinutesFromMidnight = start.hour * 60 + start.minute,
                    durationMinutes = it.durationMinutes, title = it.title.trim(), linkedTodoId = null, isCompleted = it.completed, createdAt = now)
            },
        )
        val pending = dao.pendingReminders(now)
        val cancel = if (replace) pending.map { it.id }.also { if (it.isNotEmpty()) dao.cancelReminders(it) } else emptyList()
        val remindersHere = if (replace) emptyList() else pending.map { ReminderRecord(it.title, it.triggerAtMillis) }
        val fresh = ProfileKeys.newOnes(remindersHere, p.reminders.filter { it.at > now && it.title.isNotBlank() && it.title.length <= 500 }, ProfileKeys::reminder)
        dao.insertReminders(fresh.map { ReminderEntity(title = it.title.trim(), triggerAtMillis = it.at, calendarEventId = null, status = ReminderStatus.SCHEDULED.name, createdAt = now) })
        val routines = applyDayRoutine(p, replace, now)
        return (todos.size + blocks.size + fresh.size + routines) to cancel
    }

    /**
     * DAILY_ROUTINE: replace swaps the schedules and history for the file's; merge adds schedules
     * for days that have none here (a day already in a schedule here keeps it) and days of history
     * the phone doesn't have.
     */
    private suspend fun applyDayRoutine(p: ProductivitySection, replace: Boolean, now: Long): Int {
        val routineDao = db.dayRoutineDao()
        var count = 0
        p.dayRoutine?.let { list ->
            if (replace) {
                routineDao.schedules().forEach { s ->
                    routineDao.deleteStepsOf(s.id)
                    routineDao.deleteSchedule(s.id)
                }
            }
            val taken = routineDao.schedules().flatMap { DayRoutineRepositoryImpl.decodeDays(it.days) }.toMutableSet()
            ProfileValidator.daySchedules(list).forEach { schedule ->
                val days = schedule.days - taken
                if (days.isEmpty() || routineDao.schedules().size >= DayRoutineRules.MAX_SCHEDULES) return@forEach
                val id = routineDao.insertSchedule(
                    DayScheduleEntity(name = schedule.name, days = DayRoutineRepositoryImpl.encodeDays(days), remind = schedule.remind, createdAt = now, updatedAt = now),
                )
                schedule.steps.forEach { step ->
                    routineDao.insertStep(DayStepEntity(scheduleId = id, title = step.title, kind = step.kind.name, startMinutes = step.startMinutes, durationMinutes = step.durationMinutes))
                }
                taken += days
                count++
            }
        }
        p.dayRoutineHistory?.let { history ->
            if (replace) routineDao.clearHistory()
            val here = routineDao.records().map { it.epochDay }.toSet()
            val records = history.mapNotNull { r ->
                val day = runCatching { LocalDate.parse(r.date) }.getOrNull()?.toEpochDay() ?: return@mapNotNull null
                if (day in here || r.total !in 1..DayRoutineRules.MAX_STEPS || r.done !in 0..r.total) null else DayRecordEntity(day, r.schedule.take(DayRoutineRules.MAX_NAME), r.total, r.done)
            }
            routineDao.upsertRecords(records)
            count += records.size
        }
        // ROUTINE_HOLIDAYS: replace swaps the holidays for the file's; merge adds the ones not already covered here.
        p.dayRoutineHolidays?.takeIf { BuildConfig.ROUTINE_HOLIDAYS }?.let { list ->
            if (replace) routineDao.clearHolidays()
            val kept = routineDao.holidays().map { RoutineHoliday(it.id, it.name, LocalDate.ofEpochDay(it.startDay), LocalDate.ofEpochDay(it.endDay)) }.toMutableList()
            ProfileValidator.dayHolidays(list).forEach { h ->
                val covered = kept.any { !h.start.isBefore(it.start) && !h.end.isAfter(it.end) }
                if (covered || kept.size >= DayRoutineRules.MAX_HOLIDAYS) return@forEach
                routineDao.insertHoliday(DayHolidayEntity(name = h.name, startDay = h.start.toEpochDay(), endDay = h.end.toEpochDay(), createdAt = now))
                kept += h
                count++
            }
        }
        return count
    }

    // ================================================================= legacy backups (1.x)

    /** An encrypted backup from Settings ▸ Backup (1.2-1.13), as a profile, so old backups still import. */
    fun fromLegacyBackup(text: String, passphrase: CharArray): ProfileFile {
        val json = Json { ignoreUnknownKeys = true }
        val envelope = runCatching { json.decodeFromString(BackupCrypto.Envelope.serializer(), text) }.getOrElse { throw ProfileException("This backup is damaged.") }
        val plain = BackupCrypto.decrypt(envelope, passphrase).decodeToString()
        val payload = runCatching { json.decodeFromString(BackupPayload.serializer(), plain) }.getOrElse { throw ProfileException("This backup is damaged.") }
        return legacyToProfile(payload)
    }

    fun legacyToProfile(payload: BackupPayload): ProfileFile {
        val s = payload.settings
        val details = payload.memoryDetails?.let { com.ailauncher.domain.memory.MemoryExport.decode(it) }
        val memories = details?.map { MemoryRecord(it.text, it.category.name, it.importance.name, it.createdAt, it.updatedAt, it.expiresAt) }
            ?: payload.memories.mapIndexed { i, text -> MemoryRecord(text, createdAt = payload.createdAt - i) }
        val c = ProfileCategories(
            launcher = LauncherSection(
                settings = ProfileSettingsMap.slice(s, ProfileCategory.LAUNCHER),
                apps = payload.apps.map { AppPrefRecord(it.componentKey, it.packageName, it.customLabel, it.hidden, it.dockPosition) },
            ),
            appearance = ProfileSettingsMap.slice(s, ProfileCategory.APPEARANCE),
            gestures = ProfileSettingsMap.slice(s, ProfileCategory.GESTURES),
            aiConfiguration = AiConfigurationSection(ProfileSettingsMap.slice(s, ProfileCategory.AI_CONFIGURATION), ProfileSettingsMap.toJson(payload.modelConfig)),
            aiMemories = memories,
            productivity = ProductivitySection(settings = ProfileSettingsMap.slice(s, ProfileCategory.PRODUCTIVITY)),
            appOrganization = AppOrganizationSection(
                payload.categories.map { CategoryRecord(it.packageName, it.category, it.source) },
                payload.aliases.map { AliasRecord(it.alias, it.componentKey) },
            ),
            searchPreferences = SearchSection(ProfileSettingsMap.slice(s, ProfileCategory.SEARCH_PREFERENCES)),
            privacyPreferences = ProfileSettingsMap.slice(s, ProfileCategory.PRIVACY_PREFERENCES),
        )
        return ProfileFile(
            ProfileMetadata(
                profileName = "Backup from ${payload.device}".take(100),
                exportVersion = payload.appVersion,
                exportedAt = Instant.ofEpochMilli(payload.createdAt).toString(),
                categories = c.present.map { it.key },
            ),
            c,
        )
    }

    // ================================================================================ reset

    /** Settings back to their defaults (the data stays); a snapshot is taken first. */
    suspend fun resetConfiguration(): String {
        val name = snapshots.save("Before reset", current(includeSearchHistory = true))
        val keep = settings.launcherSettings.first()
        val model = settings.modelConfig.first()
        settings.updateLauncherSettings { LauncherSettings(onboardingCompleted = keep.onboardingCompleted, modelSetupSeen = keep.modelSetupSeen) }
        // The model already downloaded stays in use.
        settings.updateModelConfig { ModelConfig(activeModelId = model.activeModelId) }
        return name
    }

    private fun importanceName(ordinal: Int) = com.ailauncher.domain.model.MemoryImportance.entries.getOrElse(ordinal) { com.ailauncher.domain.model.MemoryImportance.NORMAL }.name

    private companion object {
        val PRIORITIES = listOf("low", "medium", "high")
    }
}

/** What is installed here, so an import can skip what this phone can't use. */
interface ProfileEnvironment {
    suspend fun installedPackages(): Set<String>
    suspend fun iconPacks(): Set<String>
    suspend fun models(): Set<String>
}
