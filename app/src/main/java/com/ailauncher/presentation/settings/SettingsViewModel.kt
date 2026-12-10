package com.ailauncher.presentation.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ailauncher.BuildConfig
import com.ailauncher.data.backup.BackupCrypto
import com.ailauncher.data.llm.DeviceResources
import com.ailauncher.data.llm.GpuOffloadGuard
import com.ailauncher.data.packages.IconPackInfo
import com.ailauncher.data.packages.IconPackRepository
import com.ailauncher.data.system.DefaultLauncherHelper
import com.ailauncher.data.system.LockMethod
import com.ailauncher.data.system.SystemGestureController
import com.ailauncher.domain.ai.LlmEngine
import com.ailauncher.domain.lab.LogRepository
import com.ailauncher.domain.memory.MemoryExport
import com.ailauncher.domain.memory.MemoryRules
import com.ailauncher.domain.model.AppInfo
import com.ailauncher.domain.model.EngineState
import com.ailauncher.domain.model.FileAccessLevel
import com.ailauncher.domain.model.LauncherSettings
import com.ailauncher.domain.model.Memory
import com.ailauncher.domain.model.ModelConfig
import com.ailauncher.domain.model.ModelFileState
import com.ailauncher.domain.model.ModelSpec
import com.ailauncher.domain.model.SearchFolder
import com.ailauncher.domain.repository.AppRepository
import com.ailauncher.domain.repository.AppUsageRepository
import com.ailauncher.domain.repository.BackupRepository
import com.ailauncher.domain.repository.BackupSummary
import com.ailauncher.domain.repository.BatteryHistoryRepository
import com.ailauncher.domain.repository.CategorizationScheduler
import com.ailauncher.domain.repository.ContactRepository
import com.ailauncher.domain.repository.FileRepository
import com.ailauncher.domain.repository.MemoryRepository
import com.ailauncher.domain.repository.ModelRepository
import com.ailauncher.domain.repository.NotificationDigestRepository
import com.ailauncher.domain.repository.SettingsRepository
import com.ailauncher.domain.usecase.ChatAgent
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import javax.inject.Inject

data class SystemStatus(
    val isDefaultLauncher: Boolean = false,
    val lockMethod: LockMethod = LockMethod.NONE,
    val usageAccess: Boolean = false,
    val fileAccess: FileAccessLevel = FileAccessLevel.NONE,
    val contactsAccess: Boolean = false,
    val notificationListener: Boolean = false,
    /** libggml-vulkan.so is part of this build (arm64). */
    val gpuBackendAvailable: Boolean = false,
    /** Why GPU offload last fell back to the CPU, if it did. */
    val gpuNotice: String? = null,
)

data class SettingsUiState(
    val settings: LauncherSettings = LauncherSettings(),
    val modelConfig: ModelConfig = ModelConfig(),
    val engine: EngineState = EngineState.Unloaded,
    val modelFile: ModelFileState = ModelFileState.Missing,
    val system: SystemStatus = SystemStatus(),
    val hiddenApps: List<AppInfo> = emptyList(),
    val performanceCores: Int = 4,
    val busy: Boolean = false,
    /** The model the assistant uses. */
    val activeModel: ModelSpec? = null,
    /** Google Play build: folders the file tools may search. */
    val searchFolders: List<SearchFolder> = emptyList(),
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val appRepository: AppRepository,
    private val backupRepository: BackupRepository,
    private val categorizationScheduler: CategorizationScheduler,
    private val chatAgent: ChatAgent,
    private val llm: LlmEngine,
    private val defaultLauncher: DefaultLauncherHelper,
    private val gestures: SystemGestureController,
    modelRepository: ModelRepository,
    deviceResources: DeviceResources,
    private val usage: AppUsageRepository,
    private val files: FileRepository,
    private val contacts: ContactRepository,
    private val notifications: NotificationDigestRepository,
    private val gpuGuard: GpuOffloadGuard,
    private val iconPackRepository: IconPackRepository,
    private val memoryRepository: MemoryRepository,
    private val batteryHistory: BatteryHistoryRepository,
    private val logs: LogRepository,
) : ViewModel() {

    /** What the assistant remembers (full version: ASSISTANT_MEMORY), newest first. */
    val memories: StateFlow<List<Memory>> =
        (if (BuildConfig.ASSISTANT_MEMORY) memoryRepository.memories else flowOf(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Apps a gesture can open (CUSTOM_GESTURES), by name. */
    val gestureApps: StateFlow<List<AppInfo>> =
        (if (BuildConfig.CUSTOM_GESTURES) appRepository.apps.map { apps -> apps.filterNot { it.isHidden }.sortedBy { it.label.lowercase() } } else flowOf(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** NOTIFICATION_CONTROLS: one row per app, hidden apps included (their notifications count too). */
    val digestApps: StateFlow<List<AppInfo>> =
        (if (BuildConfig.NOTIFICATION_CONTROLS) appRepository.apps.map { apps -> apps.distinctBy { it.packageName }.sortedBy { it.label.lowercase() } } else flowOf(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun deleteMemory(memory: Memory) {
        viewModelScope.launch { memoryRepository.delete(memory.id) }
    }

    fun clearMemories() {
        viewModelScope.launch { memoryRepository.clear() }
    }

    /** AI_CORE: the user edited a memory. Secrets are refused here as when the assistant saves one. */
    fun updateMemory(memory: Memory) {
        viewModelScope.launch {
            if (MemoryRules.isSecret(memory.text)) {
                _messages.send("Passwords, PINs and card numbers aren't saved")
            } else {
                memoryRepository.update(memory)
            }
        }
    }

    /** AI_CORE: every memory as a JSON file the user chose (not encrypted; the file says so by its name). */
    fun exportMemories(uri: Uri) = runBusy {
        val memories = memoryRepository.all()
        val json = MemoryExport.encode(memories, Instant.now().toString())
        withContext(Dispatchers.IO) {
            context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(json.toByteArray()) }
                ?: throw IllegalStateException("Cannot write the file")
        }
        if (memories.size == 1) "Exported 1 memory" else "Exported ${memories.size} memories"
    }

    /** AI_CORE: adds the memories in a file exported before; duplicates, secrets and expired ones are skipped. */
    fun importMemories(uri: Uri) = runBusy {
        val text = withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
                ?: throw IllegalStateException("Cannot read the file")
        }
        val memories = MemoryExport.decode(text) ?: throw IllegalArgumentException("That isn't an AI Launcher memories file")
        when (val added = memoryRepository.import(memories)) {
            0 -> "Nothing new to add"
            1 -> "Added 1 memory"
            else -> "Added $added memories"
        }
    }

    /** Installed icon packs (full version: ICON_CUSTOMIZATION). */
    private val _iconPacks = MutableStateFlow<List<IconPackInfo>>(emptyList())
    val iconPacks: StateFlow<List<IconPackInfo>> = _iconPacks.asStateFlow()

    /** Looks for icon packs again (one may have been installed while Settings was in the background). */
    fun refreshIconPacks() {
        if (!BuildConfig.ICON_CUSTOMIZATION) return
        viewModelScope.launch { _iconPacks.value = runCatching { iconPackRepository.installedPacks() }.getOrDefault(emptyList()) }
    }

    private val system = MutableStateFlow(SystemStatus())
    private val busy = MutableStateFlow(false)
    private val cores = deviceResources.performanceCoreCount

    private val hiddenApps: Flow<List<AppInfo>> = appRepository.apps.map { apps -> apps.filter { it.isHidden } }

    val uiState: StateFlow<SettingsUiState> = combine(
        combine(settingsRepository.launcherSettings, settingsRepository.modelConfig, ::Pair),
        combine(llm.state, modelRepository.fileState, modelRepository.options, ::Triple),
        system,
        combine(hiddenApps, files.searchFolders, ::Pair),
        busy,
    ) { (settings, config), (engine, file, options), sys, (hidden, folders), isBusy ->
        SettingsUiState(
            settings = settings,
            modelConfig = config,
            engine = engine,
            modelFile = file,
            system = sys,
            hiddenApps = hidden,
            performanceCores = cores,
            busy = isBusy,
            activeModel = options.firstOrNull { it.active }?.spec,
            searchFolders = folders,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages: Flow<String> = _messages.receiveAsFlow()

    /** Re-read system state that can change while we are in another Settings app. */
    fun refreshSystemStatus() {
        system.value = SystemStatus(
            isDefaultLauncher = defaultLauncher.isDefaultLauncher,
            lockMethod = gestures.lockMethod,
            usageAccess = usage.hasUsageAccess(),
            fileAccess = files.accessLevel(),
            contactsAccess = contacts.hasPermission(),
            notificationListener = notifications.hasListenerAccess(),
            gpuBackendAvailable = File(context.applicationInfo.nativeLibraryDir, "libggml-vulkan.so").exists(),
            gpuNotice = gpuGuard.lastFallbackReason,
        )
    }

    /** Turning the digest off also deletes everything it stored. */
    fun setNotificationDigest(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateLauncherSettings { it.copy(notificationDigestEnabled = enabled) }
            if (!enabled) {
                notifications.clear()
                _messages.send("Notification digest off. Its data was deleted")
            }
        }
    }

    fun addSearchFolder(uri: String) {
        viewModelScope.launch {
            if (!files.addSearchFolder(uri)) _messages.send("That folder can't be searched")
            refreshSystemStatus()
        }
    }

    fun removeSearchFolder(folder: SearchFolder) {
        viewModelScope.launch {
            files.removeSearchFolder(folder.uri)
            refreshSystemStatus()
        }
    }

    fun showMessage(text: String) {
        _messages.trySend(text)
    }

    /** SETTINGS_SECTIONS ▸ Device dashboard: how often System info reads live values. */
    fun setDashboardRefresh(millis: Int) {
        viewModelScope.launch { settingsRepository.updateLauncherSettings { it.copy(dashboardRefreshMillis = millis) } }
    }

    /** As on the Battery lab page: turning the history off deletes what it recorded. */
    fun setBatteryHistory(on: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateLauncherSettings { it.copy(batteryHistory = on) }
            if (!on) {
                batteryHistory.clear()
                _messages.send("Battery history off. What it recorded was deleted")
            }
        }
    }

    fun setOverheatWarnings(on: Boolean) {
        viewModelScope.launch { settingsRepository.updateLauncherSettings { it.copy(overheatWarnings = on) } }
    }

    /** As in the Log Center: turning the technical log off deletes it. */
    fun setTechnicalLogs(on: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateLauncherSettings { it.copy(technicalLogs = on) }
            if (!on) {
                logs.clear()
                _messages.send("Technical logs off. They were deleted")
            }
        }
    }

    fun setDigestRetention(hours: Int) {
        viewModelScope.launch {
            settingsRepository.updateLauncherSettings { it.copy(digestRetentionHours = hours) }
            notifications.purgeExpired()
        }
    }

    fun setDigestPaused(paused: Boolean) {
        viewModelScope.launch { settingsRepository.updateLauncherSettings { it.copy(digestPaused = paused) } }
    }

    fun setDigestAppLeftOut(packageName: String, leftOut: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateLauncherSettings {
                it.copy(digestBlockedApps = if (leftOut) it.digestBlockedApps + packageName else it.digestBlockedApps - packageName)
            }
            if (leftOut) notifications.forgetApp(packageName)
        }
    }

    fun clearNotificationDigest() {
        viewModelScope.launch {
            notifications.clear()
            _messages.send("Notification digest cleared")
        }
    }

    fun setGpuOffload(enabled: Boolean) {
        if (enabled) gpuGuard.lastFallbackReason = null
        viewModelScope.launch { settingsRepository.updateModelConfig { it.copy(gpuOffload = enabled) } }
        refreshSystemStatus()
    }

    fun defaultLauncherIntent(): Intent = defaultLauncher.requestIntent()
    fun homeSettingsIntent(): Intent = defaultLauncher.homeSettingsIntent()
    fun accessibilitySettingsIntent(): Intent = gestures.accessibilitySettingsIntent()
    fun deviceAdminIntent(): Intent = gestures.deviceAdminIntent()

    fun updateSettings(transform: (LauncherSettings) -> LauncherSettings) {
        viewModelScope.launch { settingsRepository.updateLauncherSettings(transform) }
    }

    fun updateModelConfig(transform: (ModelConfig) -> ModelConfig) {
        viewModelScope.launch { settingsRepository.updateModelConfig(transform) }
    }

    fun unhide(app: AppInfo) {
        viewModelScope.launch { appRepository.setHidden(app.componentKey, false) }
    }

    fun resortAllApps() {
        categorizationScheduler.schedule(force = true)
        viewModelScope.launch { _messages.send("Re-sorting all apps with on-device AI…") }
    }

    fun resetCategories() {
        viewModelScope.launch {
            appRepository.resetAutomaticCategories()
            categorizationScheduler.schedule(force = false)
            _messages.send("Automatic categories cleared; your manual choices were kept.")
        }
    }

    fun clearChatHistory() {
        chatAgent.clearConversation()
        viewModelScope.launch { _messages.send("Chat history cleared") }
    }

    fun unloadModel() {
        viewModelScope.launch {
            llm.unload()
            _messages.send("Model freed from memory")
        }
    }

    // --- Backup ----------------------------------------------------------------------------

    fun exportBackup(uri: Uri, passphrase: CharArray) = runBusy {
        val bytes = backupRepository.export(passphrase)
        withContext(Dispatchers.IO) {
            context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(bytes) }
                ?: throw IllegalStateException("Cannot write the backup file")
        }
        "Encrypted backup saved"
    }

    fun importBackup(uri: Uri, passphrase: CharArray) = runBusy {
        val bytes = withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IllegalStateException("Cannot read the backup file")
        }
        describeRestore(backupRepository.import(bytes, passphrase))
    }

    private fun describeRestore(summary: BackupSummary): String =
        "Restored ${summary.categories} categories, ${summary.pinnedApps} dock apps and ${summary.hiddenApps} hidden apps"

    private fun runBusy(block: suspend () -> String) {
        viewModelScope.launch {
            busy.value = true
            try {
                _messages.send(block())
            } catch (e: CancellationException) {
                throw e
            } catch (e: BackupCrypto.WrongPassphraseException) {
                _messages.send("Wrong passphrase")
            } catch (e: Exception) {
                _messages.send(e.message ?: "Backup failed")
            } finally {
                busy.value = false
            }
        }
    }
}
