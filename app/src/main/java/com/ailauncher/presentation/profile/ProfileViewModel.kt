package com.ailauncher.presentation.profile

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ailauncher.data.backup.BackupCrypto
import com.ailauncher.data.profile.ProfileEnvironment
import com.ailauncher.data.profile.ProfileRepositoryImpl
import com.ailauncher.data.profile.ProfileSnapshotStore
import com.ailauncher.data.profile.SnapshotInfo
import com.ailauncher.domain.profile.CategoryPreview
import com.ailauncher.domain.profile.ImportMode
import com.ailauncher.domain.profile.ImportReport
import com.ailauncher.domain.profile.ProfileCategory
import com.ailauncher.domain.profile.ProfileCodec
import com.ailauncher.domain.profile.ProfileCrypto
import com.ailauncher.domain.profile.ProfileException
import com.ailauncher.domain.profile.ProfileFile
import com.ailauncher.domain.profile.ProfileFormat
import com.ailauncher.domain.profile.ProfilePreview
import com.ailauncher.domain.profile.ProfileValidator
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.InputStream
import javax.inject.Inject

data class ExportUi(
    val name: String = "My AI Launcher",
    val format: ProfileFormat = ProfileFormat.JSON,
    val categories: Set<ProfileCategory> = ProfileCategory.entries.filter { it.selectedByDefault }.toSet(),
    val includeSearchHistory: Boolean = false,
    val encrypt: Boolean = true,
    val busy: Boolean = false,
)

enum class ImportStage { IDLE, NEEDS_PASSPHRASE, PREVIEW, APPLYING, REPORT }

data class ImportUi(
    val stage: ImportStage = ImportStage.IDLE,
    val sourceLabel: String? = null,
    val profileName: String? = null,
    val exportedAt: String? = null,
    val previews: List<CategoryPreview> = emptyList(),
    val selected: Set<ProfileCategory> = emptySet(),
    val mode: ImportMode = ImportMode.MERGE,
    val report: ImportReport? = null,
    val error: String? = null,
)

/** A file this app exported (the user chose where; the app can delete it again). */
@Serializable
data class RecentExport(val uri: String, val name: String, val atMillis: Long, val format: String)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: ProfileRepositoryImpl,
    private val snapshotStore: ProfileSnapshotStore,
    private val environment: ProfileEnvironment,
) : ViewModel() {

    private val _export = MutableStateFlow(ExportUi())
    val export: StateFlow<ExportUi> = _export.asStateFlow()
    private val _import = MutableStateFlow(ImportUi())
    val import: StateFlow<ImportUi> = _import.asStateFlow()
    private val _snapshots = MutableStateFlow<List<SnapshotInfo>>(emptyList())
    val snapshots: StateFlow<List<SnapshotInfo>> = _snapshots.asStateFlow()
    private val _recent = MutableStateFlow(readRecent())
    val recent: StateFlow<List<RecentExport>> = _recent.asStateFlow()
    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages: Flow<String> = _messages.receiveAsFlow()

    /** The file waiting for a passphrase, and the parsed one waiting for confirmation. */
    private var pendingText: String? = null
    private var pendingFile: ProfileFile? = null

    init {
        refreshSnapshots()
    }

    // ------------------------------------------------------------------------------ export

    fun updateExport(transform: (ExportUi) -> ExportUi) = _export.update(transform)

    fun suggestedFileName(): String {
        val e = _export.value
        val date = java.time.LocalDate.now()
        return "ai-launcher-profile-$date.${if (e.encrypt && e.format.importable) "aiprofile" else e.format.extension}"
    }

    fun exportTo(uri: Uri, passphrase: CharArray?) {
        val e = _export.value
        if (e.categories.isEmpty()) {
            _messages.trySend("Pick at least one category")
            return
        }
        _export.update { it.copy(busy = true) }
        viewModelScope.launch {
            try {
                val file = repository.current(e.categories, e.includeSearchHistory && ProfileCategory.SEARCH_PREFERENCES in e.categories, e.name)
                val text = when (e.format) {
                    ProfileFormat.JSON -> ProfileCodec.toJson(file)
                    ProfileFormat.XML -> ProfileCodec.toXml(file)
                    ProfileFormat.MARKDOWN -> ProfileCodec.toMarkdown(file)
                }
                val out = if (e.encrypt && e.format.importable && passphrase != null && passphrase.isNotEmpty()) {
                    withContext(Dispatchers.Default) {
                        ProfileCrypto.encrypt(
                            text,
                            e.format,
                            ProfileCrypto.Header(file.metadata.profileName, file.metadata.exportedAt, file.metadata.schemaVersion, file.metadata.categories),
                            passphrase,
                        )
                    }
                } else {
                    text
                }
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(out.toByteArray(Charsets.UTF_8)) } ?: throw IllegalStateException("Couldn't write the file")
                }
                remember(RecentExport(uri.toString(), file.metadata.profileName, System.currentTimeMillis(), e.format.name))
                _messages.send("Profile exported (${file.categories.present.size} categories)")
            } catch (ex: Exception) {
                _messages.send(ex.message ?: "Export failed")
            } finally {
                passphrase?.fill('\u0000')
                _export.update { it.copy(busy = false) }
            }
        }
    }

    // ------------------------------------------------------------------------------ import

    fun load(uri: Uri) {
        viewModelScope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { input -> readBounded(input, ProfileCodec.MAX_BYTES)?.toString(Charsets.UTF_8) }
                }.getOrNull()
            }
            if (text == null) {
                fail("This file can't be read, or it's too large to be a profile.")
                return@launch
            }
            when (ProfileCodec.detect(text)) {
                ProfileCodec.Detected.ENCRYPTED_PROFILE -> {
                    pendingText = text
                    val header = runCatching { ProfileCrypto.readEnvelope(text).header }.getOrNull()
                    _import.value = ImportUi(ImportStage.NEEDS_PASSPHRASE, "Encrypted profile", header?.profileName, header?.exportedAt)
                }
                ProfileCodec.Detected.LEGACY_BACKUP -> {
                    pendingText = text
                    _import.value = ImportUi(ImportStage.NEEDS_PASSPHRASE, "Backup from an earlier version")
                }
                ProfileCodec.Detected.JSON_PROFILE -> parsed("JSON profile") { ProfileCodec.fromJson(text) }
                ProfileCodec.Detected.XML_PROFILE -> parsed("XML profile") { ProfileCodec.fromXml(text) }
                ProfileCodec.Detected.MARKDOWN -> fail("Markdown exports are for reading and can't be imported. Use the JSON or XML export.")
                ProfileCodec.Detected.UNKNOWN -> fail("This isn't an AI Launcher profile or backup.")
            }
        }
    }

    fun unlock(passphrase: CharArray) {
        val text = pendingText ?: return
        viewModelScope.launch {
            try {
                val file = withContext(Dispatchers.Default) {
                    when (ProfileCodec.detect(text)) {
                        ProfileCodec.Detected.LEGACY_BACKUP -> repository.fromLegacyBackup(text, passphrase)
                        else -> {
                            val (format, plain) = ProfileCrypto.decrypt(ProfileCrypto.readEnvelope(text), passphrase)
                            if (format == ProfileFormat.XML) ProfileCodec.fromXml(plain) else ProfileCodec.fromJson(plain)
                        }
                    }
                }
                pendingText = null
                show(file, _import.value.sourceLabel ?: "Profile")
            } catch (e: ProfileCrypto.WrongPassphraseException) {
                _import.update { it.copy(error = e.message) }
            } catch (e: BackupCrypto.WrongPassphraseException) {
                _import.update { it.copy(error = "Wrong passphrase, or the backup was changed or damaged.") }
            } catch (e: ProfileException) {
                fail(e.message ?: "This profile can't be read.")
            } catch (e: IllegalArgumentException) {
                fail(e.message ?: "This file can't be read.")
            } finally {
                passphrase.fill('\u0000')
            }
        }
    }

    private suspend fun parsed(label: String, parse: () -> ProfileFile) {
        val file = try {
            withContext(Dispatchers.Default) { parse() }
        } catch (e: ProfileException) {
            fail(e.message ?: "This profile can't be read.")
            return
        }
        show(file, label)
    }

    private suspend fun show(file: ProfileFile, label: String) {
        pendingFile = file
        val issues = ProfileValidator.validate(file)
        val previews = try {
            val current = repository.current(includeSearchHistory = true)
            ProfilePreview.build(file, current.categories, environment.installedPackages(), environment.iconPacks(), environment.models(), issues)
        } catch (e: Exception) {
            fail("Couldn't compare the profile with this phone (${e.javaClass.simpleName}).")
            return
        }
        _import.value = ImportUi(
            stage = ImportStage.PREVIEW,
            sourceLabel = label,
            profileName = file.metadata.profileName,
            exportedAt = file.metadata.exportedAt,
            previews = previews,
            selected = previews.filter { it.importable }.map { it.category }.toSet(),
            error = if (previews.isEmpty()) "This profile is empty." else null,
        )
    }

    fun toggle(category: ProfileCategory) = _import.update { ui ->
        ui.copy(selected = if (category in ui.selected) ui.selected - category else ui.selected + category)
    }

    fun setMode(mode: ImportMode) = _import.update { it.copy(mode = mode) }

    fun runImport() {
        val file = pendingFile ?: return
        val ui = _import.value
        _import.update { it.copy(stage = ImportStage.APPLYING) }
        viewModelScope.launch {
            val report = runCatching { repository.import(file, ui.selected, ui.mode) }.getOrElse {
                ImportReport(emptyList(), rolledBack = true)
            }
            _import.update { it.copy(stage = ImportStage.REPORT, report = report) }
            refreshSnapshots()
        }
    }

    fun closeImport() {
        pendingFile = null
        pendingText = null
        _import.value = ImportUi()
    }

    private fun fail(message: String) {
        pendingFile = null
        _import.value = ImportUi(error = message)
    }

    // ------------------------------------------------------------------------ snapshots

    fun refreshSnapshots() {
        viewModelScope.launch { _snapshots.value = snapshotStore.list() }
    }

    fun restore(snapshot: SnapshotInfo) {
        viewModelScope.launch {
            val file = snapshotStore.load(snapshot.name)
            if (file == null) {
                _messages.send("This snapshot can't be read any more")
                return@launch
            }
            val report = repository.import(file, file.categories.present, ImportMode.RESTORE)
            _messages.send(if (report.ok) "Restored the snapshot from ${snapshot.reason.lowercase()}" else "The snapshot couldn't be restored fully")
            refreshSnapshots()
        }
    }

    fun deleteSnapshot(snapshot: SnapshotInfo) {
        viewModelScope.launch {
            snapshotStore.delete(snapshot.name)
            refreshSnapshots()
        }
    }

    fun resetConfiguration() {
        viewModelScope.launch {
            repository.resetConfiguration()
            refreshSnapshots()
            _messages.send("Settings reset; a snapshot was saved first")
        }
    }

    // --------------------------------------------------------------------- recent exports

    fun deleteExport(item: RecentExport) {
        viewModelScope.launch {
            val deleted = withContext(Dispatchers.IO) { runCatching { DocumentsContract.deleteDocument(context.contentResolver, item.uri.toUri()) }.getOrDefault(false) }
            saveRecent(_recent.value - item)
            _messages.send(if (deleted) "File deleted" else "The file was already gone or can't be deleted from here; removed from the list")
        }
    }

    private fun remember(item: RecentExport) = saveRecent((listOf(item) + _recent.value).distinctBy { it.uri }.take(10))

    private fun saveRecent(list: List<RecentExport>) {
        _recent.value = list
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putString(KEY_RECENT, Json.encodeToString(ListSerializer(RecentExport.serializer()), list)) }
    }

    private fun readRecent(): List<RecentExport> = runCatching {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_RECENT, null)
            ?.let { Json.decodeFromString(ListSerializer(RecentExport.serializer()), it) }
    }.getOrNull().orEmpty()

    private companion object {
        const val PREFS = "profile_exports"
        const val KEY_RECENT = "recent"

        /** The whole stream, or null when it is longer than [max] bytes (never reads more than max + 1). */
        fun readBounded(input: InputStream, max: Int): ByteArray? {
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) return out.toByteArray()
                out.write(buffer, 0, n)
                if (out.size() > max) return null
            }
        }
    }
}
