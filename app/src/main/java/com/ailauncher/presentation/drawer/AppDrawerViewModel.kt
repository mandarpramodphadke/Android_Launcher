package com.ailauncher.presentation.drawer

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.viewModelScope
import android.graphics.Bitmap
import android.os.Bundle
import com.ailauncher.BuildConfig
import com.ailauncher.data.clones.CloneSpaceRepository
import com.ailauncher.data.clones.PauseResult
import com.ailauncher.data.packages.AppLauncher
import com.ailauncher.data.search.ContextSignalsReader
import com.ailauncher.data.usage.AudioRouteDetector
import com.ailauncher.domain.home.DrawerArrangement
import com.ailauncher.domain.model.AppCategory
import com.ailauncher.domain.model.AppInfo
import com.ailauncher.domain.model.CategorizationProgress
import com.ailauncher.domain.model.CategorySource
import com.ailauncher.domain.model.CustomFolder
import com.ailauncher.domain.model.DetailedCategory
import com.ailauncher.domain.model.DrawerLayout
import com.ailauncher.domain.model.DrawerLook
import com.ailauncher.domain.model.DrawerSort
import com.ailauncher.domain.model.DrawerStyle
import com.ailauncher.domain.model.DrawerTab
import com.ailauncher.domain.model.ModelFileState
import com.ailauncher.domain.model.ProfileApp
import com.ailauncher.domain.model.WorkAppRules
import com.ailauncher.domain.model.WorkApps
import com.ailauncher.domain.repository.AppRepository
import com.ailauncher.domain.repository.AppUsageRepository
import com.ailauncher.domain.repository.CategorizationScheduler
import com.ailauncher.domain.repository.DockRepository
import com.ailauncher.domain.repository.FolderRepository
import com.ailauncher.domain.repository.HomeLayoutRepository
import com.ailauncher.domain.repository.ModelRepository
import com.ailauncher.domain.repository.NotificationDigestRepository
import com.ailauncher.domain.repository.SettingsRepository
import com.ailauncher.domain.repository.ShortcutRepository
import com.ailauncher.domain.search.ContextualSuggestions
import com.ailauncher.domain.search.FuzzyMatcher
import com.ailauncher.domain.suggestions.AppSuggestionRanker
import com.ailauncher.domain.suggestions.SuggestionContext
import com.ailauncher.presentation.components.LauncherAppsViewModel
import com.ailauncher.presentation.components.shownDetailed
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.Collator
import java.time.ZonedDateTime
import java.util.Locale
import javax.inject.Inject

data class AlphaSection(val key: String, val apps: List<AppInfo>)

/**
 * [category] is null for apps that have not been categorized yet. DETAILED_CATEGORIES: [detailed] is
 * the section's detailed category, and [category] its broad group (for the theme's colours).
 */
data class CategorySection(val category: AppCategory?, val apps: List<AppInfo>, val detailed: DetailedCategory? = null) {
    val title: String get() = detailed?.displayName ?: category?.displayName ?: "Not sorted yet"

    /** Unique per section: several detailed sections share a broad group. */
    val key: String get() = detailed?.name ?: category?.name ?: "none"
}

data class DrawerUiState(
    val loading: Boolean = true,
    val query: String = "",
    val tab: DrawerTab = DrawerTab.ALPHABETICAL,
    val layout: DrawerLayout = DrawerLayout.GRID,
    val columns: Int = 4,
    val alphabetical: List<AlphaSection> = emptyList(),
    val categories: List<CategorySection> = emptyList(),
    val searchResults: List<AppInfo> = emptyList(),
    val totalApps: Int = 0,
    val notSortedByAi: Int = 0,
    val progress: CategorizationProgress = CategorizationProgress(running = false, categorized = 0, total = 0),
    val modelReady: Boolean = false,
    val folders: List<CustomFolder> = emptyList(),
    /** packageName → launchable entries, for folder contents. */
    val appsByPackage: Map<String, List<AppInfo>> = emptyMap(),
    val suggestions: List<AppInfo> = emptyList(),
    /** UNIVERSAL_SEARCH: why the first suggestions were picked ("In the car"); null for habits alone. */
    val suggestionReason: String? = null,
    val hiddenApps: List<AppInfo> = emptyList(),
    val badges: Map<String, Int> = emptyMap(),
    /** DRAWER_STYLES: the drawer's look (without the flag, the grid or list of [layout] and [columns]). */
    val look: DrawerLook = DrawerLook(),
    /** DRAWER_STYLES: every app in the look's order, for orders other than A to Z. */
    val sorted: List<AppInfo> = emptyList(),
    /** DRAWER_STYLES (Smart): apps opened in the last few days. */
    val recent: List<AppInfo> = emptyList(),
    /** DRAWER_STYLES (Smart): apps installed in the last week. */
    val newApps: List<AppInfo> = emptyList(),
    /** DRAWER_STYLES (Smart): every app in name order. */
    val allByName: List<AppInfo> = emptyList(),
    /** WORK_APPS: the work profile's apps; null when the phone has no work profile. */
    val work: WorkApps? = null,
    /** WORK_APPS: the Work side of the drawer is showing (only while there is a work profile). */
    val showingWork: Boolean = false,
    /** WORK_APPS: work apps that match the search. */
    val workResults: List<ProfileApp> = emptyList(),
) {
    fun appsOf(folder: CustomFolder): List<AppInfo> = folder.packageNames.flatMap { appsByPackage[it].orEmpty() }
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AppDrawerViewModel @Inject constructor(
    appRepository: AppRepository,
    appLauncher: AppLauncher,
    dockRepository: DockRepository,
    homeLayout: HomeLayoutRepository,
    folderRepository: FolderRepository,
    shortcutRepository: ShortcutRepository,
    private val settingsRepository: SettingsRepository,
    private val categorizationScheduler: CategorizationScheduler,
    private val usage: AppUsageRepository,
    private val audioRoutes: AudioRouteDetector,
    private val contextSignals: ContextSignalsReader,
    notifications: NotificationDigestRepository,
    modelRepository: ModelRepository,
    private val profiles: CloneSpaceRepository,
) : LauncherAppsViewModel(appRepository, appLauncher, dockRepository, homeLayout, folderRepository, shortcutRepository) {

    /** Search text, edited synchronously by the field (see LauncherTextField). */
    val queryState = TextFieldState()
    private val query: Flow<String> = snapshotFlow { queryState.text.toString() }.distinctUntilChanged()

    private val allApps: Flow<List<AppInfo>> = appRepository.apps
    private val visibleApps: Flow<List<AppInfo>> = allApps.map { apps -> apps.filter { !it.isHidden } }

    /** Bumped when the drawer opens, so suggestions follow the time of day and connected audio. */
    private val suggestionRefresh = MutableStateFlow(0)

    private val suggestions: Flow<Pair<String?, List<AppInfo>>> = combine(visibleApps, suggestionRefresh, settingsRepository.launcherSettings) { apps, _, settings ->
        // DRAWER_STYLES (1.22): the user picks how many (3 to 6); five before.
        val count = if (BuildConfig.DRAWER_STYLES) settings.drawerLook.suggestionCount else SUGGESTIONS
        SuggestionRequest(apps, settings.showSuggestedApps, ZonedDateTime.now(), count)
    }.mapLatest { (apps, enabled, now, count) ->
        if (!enabled || apps.isEmpty()) return@mapLatest null to emptyList()
        val history = usage.launchHistory(now.minusDays(HISTORY_DAYS).toInstant().toEpochMilli())
        val habits = AppSuggestionRanker.rank(apps, history, SuggestionContext(now, audioRoutes.current()), count)
        // UNIVERSAL_SEARCH: what is happening now (car, headphones, a meeting, low battery, a routine) goes first.
        val hint = if (BuildConfig.UNIVERSAL_SEARCH) ContextualSuggestions.hint(contextSignals.read(now)) else null
        if (hint == null) return@mapLatest null to habits
        val fromContext = ContextualSuggestions.apps(hint, apps, CONTEXT_FIRST)
        if (fromContext.isEmpty()) null to habits else hint.reason to (fromContext + habits).distinctBy { it.packageName }.take(count)
    }.flowOn(Dispatchers.IO)

    private data class SuggestionRequest(val apps: List<AppInfo>, val enabled: Boolean, val now: ZonedDateTime, val count: Int)

    private data class Extras(
        val folders: List<CustomFolder>,
        val suggestions: Pair<String?, List<AppInfo>>,
        val badges: Map<String, Int>,
        val progress: CategorizationProgress,
        val modelReady: Boolean,
    )

    /** WORK_APPS: the work profile, and whether the Work side is chosen. */
    private val showWork = MutableStateFlow(false)
    private val work: Flow<Pair<WorkApps?, Boolean>> =
        if (BuildConfig.WORK_APPS) {
            combine(profiles.info.map { WorkAppRules.of(it, BuildConfig.APPLICATION_ID) }.distinctUntilChanged(), showWork) { section, chosen -> section to (chosen && section != null) }
        } else {
            flowOf(null to false)
        }

    init {
        // Reads the profiles once and follows changes (a work profile added, removed, paused or resumed).
        if (BuildConfig.WORK_APPS) profiles.refresh()
    }

    private val extras: Flow<Extras> = combine(
        folderRepository.folders,
        suggestions,
        notifications.badgeCounts,
        categorizationScheduler.progress,
        modelRepository.fileState.map { it is ModelFileState.Ready },
    ) { folders, suggested, badges, progress, ready -> Extras(folders, suggested, badges, progress, ready) }

    val uiState: StateFlow<DrawerUiState> = combine(
        allApps,
        settingsRepository.launcherSettings,
        query,
        extras,
        work,
    ) { apps, settings, q, extras, (workApps, showingWork) ->
        val visible = apps.filter { !it.isHidden }
        val collator = Collator.getInstance(Locale.getDefault()).apply { strength = Collator.PRIMARY }
        val sorted = visible.sortedWith { a, b -> collator.compare(a.label, b.label) }
        val look = if (BuildConfig.DRAWER_STYLES) settings.drawerLook else DrawerLook.legacy(settings.drawerLayout, settings.gridColumns)
        val suggested = if (q.isBlank()) extras.suggestions.second else emptyList()
        val now = System.currentTimeMillis()
        val smart = look.style == DrawerStyle.SMART
        val recent = if (smart) DrawerArrangement.recentlyUsed(visible, now, suggested.mapTo(HashSet()) { it.packageName }) else emptyList()
        DrawerUiState(
            loading = false,
            query = q,
            tab = settings.drawerTab,
            layout = look.layout,
            columns = if (BuildConfig.DRAWER_STYLES) look.gridColumns else settings.gridColumns,
            look = look,
            sorted = if (look.sort == DrawerSort.NAME || !look.style.hasTabs) emptyList() else DrawerArrangement.sorted(sorted, look.sort),
            recent = recent,
            newApps = if (smart) DrawerArrangement.newlyInstalled(visible, now, (suggested + recent).mapTo(HashSet()) { it.packageName }) else emptyList(),
            allByName = if (smart) sorted else emptyList(),
            alphabetical = sorted.groupBy { sectionKey(it.label) }
                .map { (key, list) -> AlphaSection(key, list) }
                .sortedWith { a, b -> if (a.key == "#") 1 else if (b.key == "#") -1 else collator.compare(a.key, b.key) },
            categories = buildCategories(sorted),
            searchResults = if (q.isBlank()) emptyList() else FuzzyMatcher.rank(q, visible) { app ->
                listOf(app.label, app.systemLabel, app.packageName.substringAfterLast('.')) + app.aliases
            }.map { it.first },
            totalApps = visible.size,
            notSortedByAi = visible.distinctBy { it.packageName }
                .count { it.categorySource == null || it.categorySource == CategorySource.HEURISTIC || needsDetailedSort(it) },
            progress = extras.progress,
            modelReady = extras.modelReady,
            folders = extras.folders,
            appsByPackage = visible.groupBy { it.packageName },
            suggestions = suggested,
            suggestionReason = extras.suggestions.first,
            hiddenApps = apps.filter { it.isHidden }.sortedWith { a, b -> collator.compare(a.label, b.label) },
            badges = if (settings.notificationDigestEnabled && settings.notificationBadges) extras.badges else emptyMap(),
            work = workApps,
            showingWork = showingWork,
            workResults = WorkAppRules.search(q, workApps),
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DrawerUiState())

    fun onDrawerOpened() {
        suggestionRefresh.value++
        // WORK_APPS: a fresh read, in case Android's profile broadcasts were missed.
        if (BuildConfig.WORK_APPS) profiles.refresh()
    }

    fun clearQuery() = queryState.clearText()

    fun setTab(tab: DrawerTab) {
        viewModelScope.launch { settingsRepository.updateLauncherSettings { it.copy(drawerTab = tab) } }
    }

    fun toggleLayout() {
        viewModelScope.launch {
            settingsRepository.updateLauncherSettings {
                it.copy(drawerLayout = if (it.drawerLayout == DrawerLayout.GRID) DrawerLayout.LIST else DrawerLayout.GRID)
            }
        }
    }

    /** DRAWER_STYLES: switches the drawer's style (from its menu), keeping the other options. */
    fun setStyle(style: DrawerStyle) {
        viewModelScope.launch { settingsRepository.updateLauncherSettings { it.withDrawerLook(it.drawerLook.copy(style = style)) } }
    }

    fun organizeWithAi(force: Boolean = false) {
        categorizationScheduler.schedule(force)
    }

    // ------------------------------------------------------------------------------ WORK_APPS

    /** Shows the Work side of the drawer ([work]) or the personal apps. */
    fun showWork(work: Boolean) {
        showWork.value = work
    }

    fun launchWork(app: ProfileApp, sourceBounds: android.graphics.Rect?, options: Bundle?) {
        // A paused work profile: Android itself asks whether to turn work apps on.
        if (!profiles.launch(app, sourceBounds, options)) message("${app.label} could not be opened")
    }

    fun workAppInfo(app: ProfileApp) = profiles.openAppInfo(app)

    /** The work apps on/off switch (Android's "Pause work apps"). */
    fun setWorkPaused(paused: Boolean) {
        val serial = uiState.value.work?.serial ?: return
        when (profiles.setPaused(serial, paused)) {
            PauseResult.DONE -> message(if (paused) "Work apps are off: they won't run or send notifications." else "Work apps are on.")
            PauseResult.NEEDS_UNLOCK -> Unit // Android asks for the work profile's lock first.
            PauseResult.NOT_HOME_APP -> message("Make AI Launcher your home app to turn work apps on or off.")
            PauseResult.FAILED -> message("Android didn't allow that right now. Try the Work apps tile in Quick Settings.")
        }
    }

    suspend fun workIcon(app: ProfileApp, sizePx: Int): Bitmap? = profiles.icon(app, sizePx)

    fun unhide(app: AppInfo) {
        viewModelScope.launch { appRepository.setHidden(app.componentKey, false) }
    }

    private fun buildCategories(sortedApps: List<AppInfo>): List<CategorySection> {
        if (BuildConfig.DETAILED_CATEGORIES) {
            // The owner's order; only categories that have apps.
            val byDetailed = sortedApps.groupBy { it.shownDetailed }
            val known = DetailedCategory.entries.mapNotNull { detailed ->
                byDetailed[detailed]?.let { apps -> CategorySection(detailed.group, apps.sortedWith(compareByDescending<AppInfo> { it.launchCount }), detailed) }
            }
            return known + byDetailed[null]?.let { listOf(CategorySection(null, it)) }.orEmpty()
        }
        val grouped = sortedApps.groupBy { it.category }
        val known = AppCategory.entries.mapNotNull { category ->
            grouped[category]?.let { apps ->
                CategorySection(category, apps.sortedWith(compareByDescending<AppInfo> { it.launchCount }))
            }
        }
        val other = grouped[null]?.let { listOf(CategorySection(null, it)) }.orEmpty()
        return known + other
    }

    /** DETAILED_CATEGORIES: sorted before 1.35, into one of the 13 broad categories, and not by the user. */
    private fun needsDetailedSort(app: AppInfo) =
        BuildConfig.DETAILED_CATEGORIES && app.detailed == null && app.category != null && app.categorySource != CategorySource.USER

    private fun sectionKey(label: String): String {
        val first = FuzzyMatcher.normalize(label).firstOrNull() ?: return "#"
        return if (first.isLetter()) first.uppercaseChar().toString() else "#"
    }

    private companion object {
        const val HISTORY_DAYS = 28L
        const val SUGGESTIONS = 5
        const val CONTEXT_FIRST = 3
    }
}
