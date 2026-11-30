package com.ailauncher.presentation.lab

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ailauncher.BuildConfig
import com.ailauncher.domain.lab.AppDetails
import com.ailauncher.domain.lab.AppInspectorRepository
import com.ailauncher.domain.lab.AppReport
import com.ailauncher.domain.lab.EnvironmentRepository
import com.ailauncher.domain.lab.EnvironmentSections
import com.ailauncher.domain.lab.ExplorerSections
import com.ailauncher.domain.lab.InstalledApp
import com.ailauncher.domain.lab.LabSection
import com.ailauncher.domain.lab.LogCategory
import com.ailauncher.domain.lab.LogEntry
import com.ailauncher.domain.lab.LogExport
import com.ailauncher.domain.lab.LogFilter
import com.ailauncher.domain.lab.LogLevel
import com.ailauncher.domain.lab.LogRepository
import com.ailauncher.domain.repository.AppRepository
import com.ailauncher.domain.repository.DocumentWriter
import com.ailauncher.domain.repository.SettingsRepository
import com.ailauncher.domain.repository.SystemInfoRepository
import com.ailauncher.domain.system.ReportFormat
import com.ailauncher.domain.system.SystemFormat
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

/** "2026-11-30 08:15" in the phone's time zone. */
internal fun labDate(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.getDefault()))

/** "08:15:02" today, otherwise "Nov 29 08:15:02". */
internal fun logTime(millis: Long): String {
    val at = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
    val pattern = if (at.toLocalDate() == LocalDate.now()) "HH:mm:ss" else "MMM d HH:mm:ss"
    return at.format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))
}

// --------------------------------------------------------------------------- App Inspector

data class AppListUi(val loading: Boolean = true, val apps: List<InstalledApp> = emptyList(), val total: Int = 0, val showSystem: Boolean = false, val query: String = "")

@HiltViewModel
class AppListViewModel @Inject constructor(private val inspector: AppInspectorRepository) : ViewModel() {
    private val all = MutableStateFlow<List<InstalledApp>?>(null)
    private val showSystem = MutableStateFlow(false)
    private val query = MutableStateFlow("")

    val state: StateFlow<AppListUi> = combine(all, showSystem, query) { list, system, q ->
        val visible = list.orEmpty().filter { app ->
            (system || app.launchable || !app.systemApp) &&
                (q.isBlank() || app.label.contains(q.trim(), ignoreCase = true) || app.packageName.contains(q.trim(), ignoreCase = true))
        }
        AppListUi(loading = list == null, apps = visible, total = list.orEmpty().size, showSystem = system, query = q)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppListUi())

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch { all.value = inspector.apps() }
    }

    fun setQuery(text: String) {
        query.value = text
    }

    fun setShowSystem(on: Boolean) {
        showSystem.value = on
    }
}

data class AppInspectorUi(val loading: Boolean = true, val details: AppDetails? = null, val sections: List<LabSection> = emptyList())

@HiltViewModel
class AppInspectorViewModel @Inject constructor(
    private val inspector: AppInspectorRepository,
    private val apps: AppRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(AppInspectorUi())
    val state: StateFlow<AppInspectorUi> = _state.asStateFlow()

    /** Also called when the screen comes back (the app may have been uninstalled or changed). */
    fun load(packageName: String) {
        viewModelScope.launch {
            val details = inspector.details(packageName)
            _state.value = AppInspectorUi(
                loading = false,
                details = details,
                sections = details?.let { AppReport.sections(it, ::labDate, SystemFormat::bytes) }.orEmpty(),
            )
        }
    }

    fun shareText(): String? = _state.value.details?.let { AppReport.text(it, ::labDate, SystemFormat::bytes) }

    fun openSettings(packageName: String) = apps.openAppInfo(packageName)

    /** Android's own uninstall dialog asks the user. */
    fun uninstall(packageName: String) = apps.requestUninstall(packageName)
}

// ----------------------------------------------------------------------------- Log Center

data class LogCenterUi(
    val total: Int = 0,
    val shown: List<LogEntry> = emptyList(),
    val filter: LogFilter = LogFilter(),
    val recording: Boolean = true,
)

@HiltViewModel
class LogCenterViewModel @Inject constructor(
    private val logs: LogRepository,
    private val settings: SettingsRepository,
    private val documents: DocumentWriter,
) : ViewModel() {
    private val filter = MutableStateFlow(LogFilter())

    val state: StateFlow<LogCenterUi> = combine(logs.entries, filter, settings.launcherSettings.map { it.technicalLogs }) { all, f, on ->
        LogCenterUi(total = all.size, shown = f.apply(all), filter = f, recording = on)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LogCenterUi())

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages: Flow<String> = _messages.receiveAsFlow()

    fun setQuery(text: String) = filter.update { it.copy(query = text) }

    fun toggleCategory(category: LogCategory) = filter.update {
        it.copy(categories = if (category in it.categories) it.categories - category else it.categories + category)
    }

    fun clearCategories() = filter.update { it.copy(categories = emptySet()) }

    fun setMinLevel(level: LogLevel) = filter.update { it.copy(minLevel = level) }

    fun clear() {
        viewModelScope.launch {
            logs.clear()
            _messages.send("Logs cleared")
        }
    }

    /** Turning recording off also deletes what was recorded. */
    fun setRecording(on: Boolean) {
        viewModelScope.launch {
            settings.updateLauncherSettings { it.copy(technicalLogs = on) }
            if (!on) {
                logs.clear()
                _messages.send("Technical logs off. They were deleted")
            }
        }
    }

    fun exportFileName(format: ReportFormat): String = LogExport.fileName(format, LocalDate.now().toString())

    /** Exports what the filter shows, to the file the user just created. */
    fun export(uri: String, format: ReportFormat) {
        val text = LogExport.render(
            format = format,
            entries = state.value.shown,
            generatedAt = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")),
            appVersion = BuildConfig.VERSION_NAME,
            time = ::labDate,
        )
        viewModelScope.launch { _messages.send(if (documents.writeText(uri, text)) "Logs saved" else "Couldn't save the logs") }
    }
}

// ------------------------------------------------------------ System Explorer, Environment

data class SectionsUi(val loading: Boolean = true, val sections: List<LabSection> = emptyList())

@HiltViewModel
class SystemExplorerViewModel @Inject constructor(private val system: SystemInfoRepository) : ViewModel() {
    private val _state = MutableStateFlow(SectionsUi())
    val state: StateFlow<SectionsUi> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            _state.value = SectionsUi(false, ExplorerSections.build(system.details(), SystemClock.elapsedRealtime(), ::labDate))
        }
    }
}

@HiltViewModel
class EnvironmentViewModel @Inject constructor(private val environment: EnvironmentRepository) : ViewModel() {
    private val _state = MutableStateFlow(SectionsUi())
    val state: StateFlow<SectionsUi> = _state.asStateFlow()

    /** On every return to the page: the user may have just changed a permission in Settings. */
    fun refresh() {
        viewModelScope.launch { _state.value = SectionsUi(false, EnvironmentSections.build(environment.read())) }
    }
}

/** Plain text of sections, for Copy all. */
internal fun sectionsText(title: String, sections: List<LabSection>): String = title + "\n\n" + sections.joinToString("\n\n") { s ->
    s.title + "\n" + s.rows.joinToString("\n") { (k, v) -> if (v.isEmpty()) k else "$k: $v" }
}
