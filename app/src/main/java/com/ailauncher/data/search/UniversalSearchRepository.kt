package com.ailauncher.data.search

import com.ailauncher.data.local.dao.SearchHistoryDao
import com.ailauncher.data.local.entity.SearchHistoryEntity
import com.ailauncher.domain.model.ChatRole
import com.ailauncher.domain.repository.AppRepository
import com.ailauncher.domain.repository.ChatRepository
import com.ailauncher.domain.repository.ContactRepository
import com.ailauncher.domain.repository.FileRepository
import com.ailauncher.domain.repository.MemoryRepository
import com.ailauncher.domain.repository.NotificationDigestRepository
import com.ailauncher.domain.repository.PlannerRepository
import com.ailauncher.domain.repository.ReminderRepository
import com.ailauncher.domain.repository.SettingsRepository
import com.ailauncher.domain.repository.TodoRepository
import com.ailauncher.domain.search.LauncherSettingsIndex
import com.ailauncher.domain.search.QuickAnswers
import com.ailauncher.domain.search.SearchHit
import com.ailauncher.domain.search.SearchKind
import com.ailauncher.domain.search.SearchScoring
import com.ailauncher.domain.search.SettingsShortcuts
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import javax.inject.Inject
import javax.inject.Singleton

/**
 * UNIVERSAL_SEARCH: reads every source the user allowed, live, when they search: apps, contacts
 * (with permission), to-dos, planner blocks, reminders, files (with file access), assistant chats,
 * memories, AI Launcher's and the phone's settings, and the notification digest (when it is on).
 * Each source has a time limit, so a slow one can't hold up the others. Nothing leaves the phone.
 */
@Singleton
class UniversalSearchRepository @Inject constructor(
    private val apps: AppRepository,
    private val contacts: ContactRepository,
    private val todos: TodoRepository,
    private val planner: PlannerRepository,
    private val reminders: ReminderRepository,
    private val files: FileRepository,
    private val chats: ChatRepository,
    private val memories: MemoryRepository,
    private val notifications: NotificationDigestRepository,
    private val settings: SettingsRepository,
    private val history: SearchHistoryDao,
) {
    suspend fun search(query: String, now: Long = System.currentTimeMillis()): List<SearchHit> = coroutineScope {
        val q = query.trim()
        if (q.isEmpty()) return@coroutineScope emptyList()
        val options = settings.launcherSettings.first()
        val zone = ZoneId.systemDefault()
        val date = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
        val dateTime = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
        fun at(millis: Long) = Instant.ofEpochMilli(millis).atZone(zone)

        val sources = listOf(
            async {
                QuickAnswers.answer(q)?.let { listOf(SearchHit(SearchKind.ANSWER, it.copyText, it.answer, it.question, 1.0)) }.orEmpty()
            },
            async {
                apps.apps.first().filter { !it.isHidden }.distinctBy { it.packageName }.mapNotNull { app ->
                    SearchScoring.score(q, listOf(app.label, app.systemLabel) + app.aliases, nowMillis = now)
                        ?.let { SearchHit(SearchKind.APP, app.componentKey, app.label, app.category?.displayName, it) }
                }
            },
            async {
                if (q.length < 2 || !contacts.hasPermission()) emptyList()
                else contacts.search(q, 6).map { c ->
                    val score = SearchScoring.score(q, listOf(c.displayName, c.phoneNumber), nowMillis = now) ?: 0.6
                    SearchHit(SearchKind.CONTACT, c.phoneNumber, c.displayName, listOfNotNull(c.phoneLabel, c.phoneNumber).joinToString(" · "), score)
                }
            },
            async {
                todos.all().mapNotNull { t ->
                    SearchScoring.score(q, listOf(t.title, t.notes, t.listName), t.dueAtMillis ?: t.createdAt, now)?.let {
                        val due = t.dueAtMillis?.let { d -> "due " + at(d).format(dateTime) }
                        SearchHit(SearchKind.TODO, t.id.toString(), t.title, listOfNotNull(if (t.completed) "Done" else t.listName, due).joinToString(" · "), it * if (t.completed) 0.8 else 1.0)
                    }
                }
            },
            async {
                val today = LocalDate.now(zone)
                planner.blocksBetween(today.minusDays(30), today.plusDays(90)).mapNotNull { b ->
                    val start = b.date.atTime(b.startTime).atZone(zone).toInstant().toEpochMilli()
                    SearchScoring.score(q, listOf(b.title), start, now)?.let {
                        SearchHit(SearchKind.PLANNER, b.id.toString(), b.title, "${b.date.format(date)} · ${b.startTime}", it, start)
                    }
                }
            },
            async {
                reminders.remindersBetween(now - 30L * 86_400_000, now + 365L * 86_400_000).mapNotNull { r ->
                    SearchScoring.score(q, listOf(r.title), r.triggerAtMillis, now)?.let {
                        SearchHit(SearchKind.REMINDER, r.id.toString(), r.title, at(r.triggerAtMillis).format(dateTime), it, r.triggerAtMillis)
                    }
                }
            },
            async {
                if (q.length < 3) emptyList()
                else files.searchByName(q, 8).map { f ->
                    val score = SearchScoring.score(q, listOf(f.name), f.modifiedAtMillis, now) ?: 0.5
                    SearchHit(SearchKind.FILE, f.uri, f.name, f.relativePath?.trimEnd('/'), score, f.modifiedAtMillis)
                }
            },
            async {
                if (!options.searchChats || q.length < 3) emptyList()
                else chats.search(q, 12).mapNotNull { m ->
                    SearchScoring.score(q, listOf(m.content), m.createdAt, now)?.let {
                        val who = if (m.role == ChatRole.USER) "You" else "Assistant"
                        SearchHit(SearchKind.CHAT, m.id.toString(), SearchScoring.snippet(m.content, q), "$who · " + at(m.createdAt).format(dateTime), it, m.createdAt)
                    }
                }
            },
            async {
                if (!options.searchMemories) emptyList()
                else memories.all().mapNotNull { m ->
                    SearchScoring.score(q, listOf(m.text, m.category.label), m.updatedAt, now)?.let {
                        SearchHit(SearchKind.MEMORY, m.id.toString(), m.text, m.category.label, it)
                    }
                }
            },
            async { LauncherSettingsIndex.search(q, now) },
            async {
                SettingsShortcuts.search(q).map { s ->
                    SearchHit(SearchKind.PHONE_SETTING, s.action, s.title, "Phone settings", SearchScoring.score(q, listOf(s.title) + s.keywords, nowMillis = now) ?: 0.6)
                }
            },
            async {
                if (!options.searchNotifications || !options.notificationDigestEnabled || q.length < 3) emptyList()
                else notifications.recent(now - 7L * 86_400_000).mapNotNull { n ->
                    SearchScoring.score(q, listOf(n.title, n.text, n.appLabel), n.postedAtMillis, now)?.let {
                        SearchHit(SearchKind.NOTIFICATION, n.packageName, n.title ?: n.appLabel, listOfNotNull(n.appLabel, n.text?.let { t -> SearchScoring.snippet(t, q, 60) }).joinToString(" · "), it, n.postedAtMillis)
                    }
                }
            },
        )
        sources.flatMap { source -> withTimeoutOrNull(SOURCE_TIMEOUT_MILLIS) { runCatching { source.await() }.getOrNull() }.orEmpty() }
    }

    // ------------------------------------------------------------------------------ history

    /** Recent searches, newest first; empty while search history is off. */
    val recent: Flow<List<String>> = history.observe(MAX_HISTORY).map { rows -> rows.map { it.query } }

    /** Kept only when the user turned search history on; trims to the newest [MAX_HISTORY]. */
    suspend fun remember(query: String) {
        val q = query.trim().take(MAX_QUERY)
        if (q.length < 2 || !settings.launcherSettings.first().searchHistory) return
        val existing = history.get(q)
        history.upsert(SearchHistoryEntity(q, System.currentTimeMillis(), (existing?.uses ?: 0) + 1))
        history.trim(MAX_HISTORY)
    }

    suspend fun forget(query: String) = history.delete(query)

    suspend fun clearHistory() = history.clear()

    companion object {
        const val SOURCE_TIMEOUT_MILLIS = 2_500L
        const val MAX_HISTORY = 20
        const val MAX_QUERY = 100
    }
}
