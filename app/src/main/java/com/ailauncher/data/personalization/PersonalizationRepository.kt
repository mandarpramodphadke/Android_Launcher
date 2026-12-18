package com.ailauncher.data.personalization

import android.content.Context
import android.net.Uri
import com.ailauncher.BuildConfig
import com.ailauncher.domain.lab.AppLog
import com.ailauncher.domain.lab.LogCategory
import com.ailauncher.domain.model.LauncherSettings
import com.ailauncher.domain.model.LooksCodec
import com.ailauncher.domain.model.LooksException
import com.ailauncher.domain.model.PersonalChange
import com.ailauncher.domain.model.PersonalHistory
import com.ailauncher.domain.model.PersonalLook
import com.ailauncher.domain.model.PersonalLooks
import com.ailauncher.domain.model.PersonalSection
import com.ailauncher.domain.model.PersonalSections
import com.ailauncher.domain.repository.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton

/** What a looks action did, for the studio's message. */
sealed interface LooksOutcome {
    data class Done(val message: String) : LooksOutcome
    data class Failed(val message: String) : LooksOutcome
}

/**
 * PERSONALIZATION_STUDIO (1.29): the hub's change history and saved looks, on this phone only.
 *
 * - The history records each burst of changes to the personalization settings (from any screen)
 *   as one entry, with the changed sections' values before it, so the hub can undo it. It lives in
 *   no-backup storage and holds at most [PersonalHistory.MAX] entries.
 * - Saved looks live in the app's files (left out of cloud backup by the backup rules; a
 *   phone-to-phone transfer copies them) and can be exported as JSON or Markdown.
 */
@Singleton
class PersonalizationRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
    private val appLog: AppLog,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = true
    }
    private val looksSerializer = ListSerializer(PersonalLook.serializer())
    private val historySerializer = ListSerializer(PersonalChange.serializer())

    private val mutex = Mutex()
    private val _looks = MutableStateFlow<List<PersonalLook>>(emptyList())
    val looks: StateFlow<List<PersonalLook>> = _looks.asStateFlow()
    private val _history = MutableStateFlow<List<PersonalChange>>(emptyList())
    val history: StateFlow<List<PersonalChange>> = _history.asStateFlow()

    /** The settings as last recorded: the next change is measured from here. Guarded by [mutex]. */
    private var stable: LauncherSettings? = null
    private var loaded = false

    private val looksFile get() = File(File(context.filesDir, DIR).apply { mkdirs() }, LOOKS)
    private val historyFile get() = File(File(context.noBackupFilesDir, DIR).apply { mkdirs() }, HISTORY)

    /** Starts recording changes. The collector only wakes when the settings change. */
    fun start(scope: CoroutineScope) {
        scope.launch {
            load()
            settings.launcherSettings.distinctUntilChanged().collectLatest { value ->
                if (baseline(value)) return@collectLatest
                // A newer value cancels this wait, so a burst (a slider being dragged) is one change.
                delay(SETTLE_MILLIS)
                record()
            }
        }
    }

    suspend fun load() = mutex.withLock { loadLocked() }

    private suspend fun loadLocked() {
        if (loaded) return
        withContext(Dispatchers.IO) {
            _looks.value = runCatching { json.decodeFromString(looksSerializer, looksFile.readText()) }.getOrNull().orEmpty()
            _history.value = runCatching { json.decodeFromString(historySerializer, historyFile.readText()) }.getOrNull().orEmpty().take(PersonalHistory.MAX)
        }
        loaded = true
    }

    /** Takes [value] as the starting point when nothing is recorded yet; true when it did. */
    private suspend fun baseline(value: LauncherSettings): Boolean = mutex.withLock {
        if (stable != null) return@withLock false
        stable = value
        true
    }

    /** Records the change from the last recorded settings to what is stored now. */
    private suspend fun record() = mutex.withLock {
        loadLocked()
        val now = settings.launcherSettings.first()
        val before = stable
        stable = now
        if (before != null) PersonalHistory.change(nextId(), System.currentTimeMillis(), before, now)?.let { push(it) }
    }

    /**
     * Changes the settings with [transform] and records it as one change named [label]. Changes
     * still settling from other screens are recorded first, under their own name.
     */
    private suspend fun change(label: String, transform: (LauncherSettings) -> LauncherSettings): PersonalChange? = mutex.withLock {
        loadLocked()
        var before: LauncherSettings? = null
        var after: LauncherSettings? = null
        settings.updateLauncherSettings { current ->
            before = current
            transform(current).also { after = it }
        }
        val from = before ?: return@withLock null
        val to = after ?: return@withLock null
        stable?.let { last -> PersonalHistory.change(nextId(), System.currentTimeMillis(), last, from)?.let { push(it) } }
        stable = to
        PersonalHistory.change(nextId(), System.currentTimeMillis(), from, to, label)?.also { push(it) }
    }

    private suspend fun push(change: PersonalChange) {
        _history.value = PersonalHistory.add(_history.value, change)
        saveHistory()
    }

    private fun nextId(): Long = maxOf(System.currentTimeMillis(), (_history.value.maxOfOrNull { it.id } ?: 0L) + 1)

    /** Puts [change]'s sections back as they were before it; the undo is itself in the history. */
    suspend fun undo(change: PersonalChange): Boolean {
        val done = change("Undid: ${change.label.removeSuffix(" changed").lowercaseFirst()}") { PersonalHistory.undo(change, it) }
        mutex.withLock {
            _history.value = _history.value.filterNot { it.id == change.id }
            saveHistory()
        }
        return done != null
    }

    suspend fun reset(sections: Set<PersonalSection>): PersonalChange? =
        change("Reset " + sections.joinToString(" and ") { it.label.lowercaseFirst() }) { PersonalSections.reset(sections, it) }

    suspend fun applyLook(look: PersonalLook, sections: Set<PersonalSection>): PersonalChange? =
        change("Applied the look “${look.name}”") { PersonalLooks.apply(look, it, sections) }

    suspend fun clearHistory() = mutex.withLock {
        _history.value = emptyList()
        saveHistory()
    }

    // ------------------------------------------------------------------------------ looks

    suspend fun saveLook(name: String, sections: Set<PersonalSection>): LooksOutcome = mutex.withLock {
        loadLocked()
        if (_looks.value.size >= PersonalLooks.MAX_LOOKS) return@withLock LooksOutcome.Failed("You can keep up to ${PersonalLooks.MAX_LOOKS} looks. Delete one first.")
        val current = settings.launcherSettings.first()
        val look = PersonalLooks.capture(nextLookId(), PersonalLooks.uniqueName(name, _looks.value.map { it.name }), current, System.currentTimeMillis(), sections)
        _looks.value = listOf(look) + _looks.value
        saveLooks()
        LooksOutcome.Done("Saved “${look.name}”")
    }

    /** Replaces [id]'s values with the current settings of the sections it holds. */
    suspend fun updateLook(id: Long): LooksOutcome = mutex.withLock {
        val look = _looks.value.firstOrNull { it.id == id } ?: return@withLock LooksOutcome.Failed("That look is gone")
        val current = settings.launcherSettings.first()
        val updated = PersonalLooks.capture(look.id, look.name, current, System.currentTimeMillis(), look.sections)
        _looks.value = _looks.value.map { if (it.id == id) updated else it }
        saveLooks()
        LooksOutcome.Done("“${look.name}” now holds your current settings")
    }

    suspend fun renameLook(id: Long, name: String) = mutex.withLock {
        val others = _looks.value.filter { it.id != id }.map { it.name }
        _looks.value = _looks.value.map { if (it.id == id) it.copy(name = PersonalLooks.uniqueName(name, others)) else it }
        saveLooks()
    }

    suspend fun deleteLook(id: Long): PersonalLook? = mutex.withLock {
        val gone = _looks.value.firstOrNull { it.id == id } ?: return@withLock null
        _looks.value = _looks.value.filterNot { it.id == id }
        saveLooks()
        gone
    }

    /** Puts back a look that was just deleted (the message's Undo). */
    suspend fun restoreLook(look: PersonalLook) = mutex.withLock {
        if (_looks.value.any { it.id == look.id } || _looks.value.size >= PersonalLooks.MAX_LOOKS) return@withLock
        _looks.value = (_looks.value + look).sortedByDescending { it.savedAtMillis }
        saveLooks()
    }

    private fun nextLookId(): Long = (_looks.value.maxOfOrNull { it.id } ?: 0L) + 1

    suspend fun exportLooks(uri: Uri, markdown: Boolean): LooksOutcome = withContext(Dispatchers.IO) {
        val looks = _looks.value
        if (looks.isEmpty()) return@withContext LooksOutcome.Failed("There are no looks to export")
        val stamp = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES).toString()
        val text = if (markdown) LooksCodec.toMarkdown(looks, stamp, BuildConfig.VERSION_NAME) else LooksCodec.toJson(looks, stamp, BuildConfig.VERSION_NAME)
        runCatching {
            context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray()) } ?: error("No output stream")
        }.fold(
            onSuccess = {
                appLog.info(LogCategory.DIAGNOSTIC, "Personalization: exported ${looks.size} looks as ${if (markdown) "Markdown" else "JSON"}")
                LooksOutcome.Done("Exported ${looks.size} ${if (looks.size == 1) "look" else "looks"}")
            },
            onFailure = {
                appLog.error(LogCategory.ERROR, "Personalization: looks export failed", it)
                LooksOutcome.Failed("The looks couldn't be saved there")
            },
        )
    }

    suspend fun importLooks(uri: Uri): LooksOutcome {
        val text = withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    // At most MAX_IMPORT_BYTES: a looks file is small, anything bigger isn't one.
                    val out = ByteArrayOutputStream()
                    val buffer = ByteArray(8 * 1024)
                    while (out.size() <= MAX_IMPORT_BYTES) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                    }
                    if (out.size() > MAX_IMPORT_BYTES) null else out.toString(Charsets.UTF_8.name())
                }
            }.getOrNull()
        } ?: return LooksOutcome.Failed("That file couldn't be read")
        val incoming = try {
            LooksCodec.read(text)
        } catch (e: LooksException) {
            return LooksOutcome.Failed(e.message ?: "That file couldn't be read")
        }
        if (incoming.isEmpty()) return LooksOutcome.Failed("That file has no looks")
        return mutex.withLock {
            loadLocked()
            var added = 0
            var list = _looks.value
            for (look in incoming) {
                // The same values already saved (an earlier import) are skipped.
                if (list.any { it.values == look.values }) continue
                if (list.size >= PersonalLooks.MAX_LOOKS) break
                list = list + look.copy(id = (list.maxOfOrNull { it.id } ?: 0L) + 1, name = PersonalLooks.uniqueName(look.name, list.map { it.name }))
                added++
            }
            _looks.value = list
            saveLooks()
            appLog.info(LogCategory.DIAGNOSTIC, "Personalization: imported $added of ${incoming.size} looks")
            val left = incoming.size - added
            LooksOutcome.Done(
                when {
                    added == 0 -> "You already have these looks"
                    left == 0 -> "Imported $added ${if (added == 1) "look" else "looks"}"
                    else -> "Imported $added; $left left out (already saved, or the limit of ${PersonalLooks.MAX_LOOKS} reached)"
                },
            )
        }
    }

    private suspend fun saveLooks() = withContext(Dispatchers.IO) { write(looksFile, json.encodeToString(looksSerializer, _looks.value)) }

    private suspend fun saveHistory() = withContext(Dispatchers.IO) { write(historyFile, json.encodeToString(historySerializer, _history.value)) }

    private fun write(file: File, text: String) {
        val tmp = File(file.parentFile, file.name + ".tmp")
        runCatching {
            tmp.writeText(text)
            if (!tmp.renameTo(file)) {
                file.delete()
                check(tmp.renameTo(file)) { "rename failed" }
            }
        }.onFailure {
            tmp.delete()
            appLog.error(LogCategory.ERROR, "Personalization: not saved", it)
        }
    }

    private fun String.lowercaseFirst(): String = replaceFirstChar { it.lowercase() }

    private companion object {
        const val DIR = "personalization"
        const val LOOKS = "looks.json"
        const val HISTORY = "history.json"
        const val SETTLE_MILLIS = 1_500L
        const val MAX_IMPORT_BYTES = 512 * 1024
    }
}
