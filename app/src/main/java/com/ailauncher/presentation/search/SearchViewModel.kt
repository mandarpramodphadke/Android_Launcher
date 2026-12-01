package com.ailauncher.presentation.search

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.snapshotFlow
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ailauncher.data.packages.AppLauncher
import com.ailauncher.data.search.ContextSignalsReader
import com.ailauncher.data.search.UniversalSearchRepository
import com.ailauncher.domain.model.AppInfo
import com.ailauncher.domain.model.LauncherSettings
import com.ailauncher.domain.repository.AppRepository
import com.ailauncher.domain.repository.SettingsRepository
import com.ailauncher.domain.search.ContextualSuggestions
import com.ailauncher.domain.search.LauncherSettingsIndex
import com.ailauncher.domain.search.QueryClassifier
import com.ailauncher.domain.search.QueryKind
import com.ailauncher.domain.search.SearchFilter
import com.ailauncher.domain.search.SearchHit
import com.ailauncher.domain.search.SearchKind
import com.ailauncher.domain.search.SearchScoring
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SearchUi(
    val query: String = "",
    val kind: QueryKind = QueryKind.EMPTY,
    val filter: SearchFilter = SearchFilter.ALL,
    val searching: Boolean = false,
    /** Ranked; grouped by kind on screen. */
    val hits: List<SearchHit> = emptyList(),
    /** Filters that have at least one result, for the chips. */
    val filtersWithHits: Set<SearchFilter> = emptySet(),
)

/** Where a result asks to go inside AI Launcher; the screen turns it into navigation. */
sealed interface SearchDestination {
    data class LauncherPage(val page: String) : SearchDestination
    data class Chat(val prompt: String?) : SearchDestination
    data object Todos : SearchDestination
    data object Planner : SearchDestination
}

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val search: UniversalSearchRepository,
    private val settingsRepository: SettingsRepository,
    private val appRepository: AppRepository,
    private val appLauncher: AppLauncher,
    private val signals: ContextSignalsReader,
) : ViewModel() {

    val queryState = TextFieldState()
    private val filter = MutableStateFlow(SearchFilter.ALL)
    private val searching = MutableStateFlow(false)

    private val raw: Flow<Pair<String, List<SearchHit>>> = snapshotFlow { queryState.text.toString() }
        .distinctUntilChanged()
        .debounce(DEBOUNCE_MILLIS)
        .mapLatest { q ->
            searching.value = q.isNotBlank()
            val hits = if (q.isBlank()) emptyList() else runCatching { search.search(q) }.getOrDefault(emptyList())
            searching.value = false
            q to hits
        }

    val state: StateFlow<SearchUi> = combine(raw, filter, searching) { (q, hits), f, busy ->
        val kind = QueryClassifier.classify(q)
        SearchUi(
            query = q,
            kind = kind,
            filter = f,
            searching = busy,
            hits = SearchScoring.rank(hits, f, queryKind = kind),
            filtersWithHits = hits.map { it.kind.filter }.toSet(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchUi())

    val settings: StateFlow<LauncherSettings> = settingsRepository.launcherSettings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LauncherSettings())

    /** Recent searches while search history is on. */
    val recent: StateFlow<List<String>> = settingsRepository.launcherSettings.map { it.searchHistory }.distinctUntilChanged()
        .let { on -> combine(on, search.recent) { enabled, list -> if (enabled) list else emptyList() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** "In the car: Maps, Spotify" for the empty search page; read once when it opens. */
    val suggested: StateFlow<Pair<String, List<AppInfo>>?> = flowOf(Unit).mapLatest {
        val hint = ContextualSuggestions.hint(signals.read()) ?: return@mapLatest null
        val apps = ContextualSuggestions.apps(hint, appRepository.apps.first())
        apps.takeIf { it.isNotEmpty() }?.let { hint.reason to it }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _destinations = Channel<SearchDestination>(Channel.BUFFERED)
    val destinations: Flow<SearchDestination> = _destinations.receiveAsFlow()
    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages: Flow<String> = _messages.receiveAsFlow()

    fun start(initial: String?) {
        if (!initial.isNullOrBlank() && queryState.text.isEmpty()) queryState.setTextAndPlaceCursorAtEnd(initial)
    }

    fun setFilter(value: SearchFilter) {
        filter.value = value
    }

    fun useRecent(query: String) = queryState.setTextAndPlaceCursorAtEnd(query)

    fun forget(query: String) {
        viewModelScope.launch { search.forget(query) }
    }

    fun clearHistory() {
        viewModelScope.launch { search.clearHistory() }
    }

    fun updateSettings(transform: (LauncherSettings) -> LauncherSettings) {
        viewModelScope.launch {
            settingsRepository.updateLauncherSettings(transform)
            // Turning history off deletes it: off means nothing is kept.
            if (!settingsRepository.launcherSettings.first().searchHistory) search.clearHistory()
        }
    }

    fun askAssistant() {
        val q = queryState.text.toString().trim()
        if (q.isEmpty()) return
        remember(q)
        _destinations.trySend(SearchDestination.Chat(q))
    }

    fun open(hit: SearchHit) {
        remember(queryState.text.toString())
        viewModelScope.launch {
            val ok = when (hit.kind) {
                SearchKind.ANSWER -> {
                    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Answer", hit.ref))
                    true
                }
                SearchKind.APP -> appRepository.apps.first().firstOrNull { it.componentKey == hit.ref }?.let { appLauncher.launch(it, null, null) } == true
                SearchKind.CONTACT -> start(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", hit.ref, null)))
                SearchKind.FILE -> start(
                    Intent.createChooser(
                        Intent(Intent.ACTION_VIEW).setData(hit.ref.toUri()).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                        hit.title,
                    ),
                )
                SearchKind.PHONE_SETTING -> start(Intent(hit.ref)) || start(Intent(android.provider.Settings.ACTION_SETTINGS))
                SearchKind.NOTIFICATION -> context.packageManager.getLaunchIntentForPackage(hit.ref)?.let(::start) == true
                SearchKind.TODO -> _destinations.trySend(SearchDestination.Todos).isSuccess
                SearchKind.PLANNER, SearchKind.REMINDER -> _destinations.trySend(SearchDestination.Planner).isSuccess
                SearchKind.CHAT -> _destinations.trySend(SearchDestination.Chat(null)).isSuccess
                SearchKind.MEMORY -> _destinations.trySend(SearchDestination.LauncherPage(LauncherSettingsIndex.SETTINGS)).isSuccess
                SearchKind.LAUNCHER_SETTING -> _destinations.trySend(SearchDestination.LauncherPage(hit.ref)).isSuccess
            }
            if (!ok) _messages.send("Couldn't open ${hit.title}")
        }
    }

    fun launch(app: AppInfo) {
        viewModelScope.launch { appLauncher.launch(app, null, null) }
    }

    private fun remember(query: String) {
        viewModelScope.launch { search.remember(query) }
    }

    private fun start(intent: Intent): Boolean = runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess

    private companion object {
        const val DEBOUNCE_MILLIS = 180L
    }
}
