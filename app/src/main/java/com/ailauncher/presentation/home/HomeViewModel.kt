package com.ailauncher.presentation.home

import android.appwidget.AppWidgetProviderInfo
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.text.format.DateFormat
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.snapshotFlow
import androidx.core.net.toUri
import androidx.lifecycle.viewModelScope
import com.ailauncher.BuildConfig
import com.ailauncher.data.actions.DeviceSettingsController
import com.ailauncher.data.automation.RoutineSuggestions
import com.ailauncher.data.media.NowPlaying
import com.ailauncher.data.media.NowPlayingRepository
import com.ailauncher.data.packages.AppLauncher
import com.ailauncher.data.system.BatteryMonitor
import com.ailauncher.data.system.LockMethod
import com.ailauncher.data.system.SystemGestureController
import com.ailauncher.data.widgets.LauncherWidgetHost
import com.ailauncher.data.widgets.WidgetProviderEntry
import com.ailauncher.domain.ai.InferenceSnapshot
import com.ailauncher.domain.ai.LlmEngine
import com.ailauncher.domain.ai.ToggleState
import com.ailauncher.domain.clipboard.ClipInsight
import com.ailauncher.domain.clipboard.ClipboardAnalyzer
import com.ailauncher.domain.dayroutine.DayRoutineRepository
import com.ailauncher.domain.dayroutine.DayRoutineRules
import com.ailauncher.domain.dayroutine.DayView
import com.ailauncher.domain.dayroutine.RoutineStep
import com.ailauncher.domain.home.DropAction
import com.ailauncher.domain.home.FolderNaming
import com.ailauncher.domain.home.GridSpec
import com.ailauncher.domain.home.HomeGridPlanner
import com.ailauncher.domain.home.WidgetApplyScope
import com.ailauncher.domain.home.WidgetStyling
import com.ailauncher.domain.model.AppInfo
import com.ailauncher.domain.model.AssistantProfile
import com.ailauncher.domain.model.BatteryGlance
import com.ailauncher.domain.model.ContactMatch
import com.ailauncher.domain.model.CustomFolder
import com.ailauncher.domain.model.DockEntry
import com.ailauncher.domain.model.EngineState
import com.ailauncher.domain.model.FileEntry
import com.ailauncher.domain.model.FolderAccent
import com.ailauncher.domain.model.HomeItem
import com.ailauncher.domain.model.HomeItemContent
import com.ailauncher.domain.model.HomePart
import com.ailauncher.domain.model.LauncherSettings
import com.ailauncher.domain.model.LauncherWidgetConfig
import com.ailauncher.domain.model.LauncherWidgetKind
import com.ailauncher.domain.model.PlannerBlock
import com.ailauncher.domain.model.SmartExtraction
import com.ailauncher.domain.model.SmartPill
import com.ailauncher.domain.model.TodoItem
import com.ailauncher.domain.model.TodoPriority
import com.ailauncher.domain.model.UpcomingEvent
import com.ailauncher.domain.model.WidgetStyle
import com.ailauncher.domain.repository.AppRepository
import com.ailauncher.domain.repository.ContactRepository
import com.ailauncher.domain.repository.DockRepository
import com.ailauncher.domain.repository.FileRepository
import com.ailauncher.domain.repository.FolderRepository
import com.ailauncher.domain.repository.HomeLayoutRepository
import com.ailauncher.domain.repository.ModelRepository
import com.ailauncher.domain.repository.NotificationDigestRepository
import com.ailauncher.domain.repository.PlannerRepository
import com.ailauncher.domain.repository.SettingsRepository
import com.ailauncher.domain.repository.ShortcutRepository
import com.ailauncher.domain.repository.SystemInfoRepository
import com.ailauncher.domain.repository.TodoRepository
import com.ailauncher.domain.repository.UpcomingEventsProvider
import com.ailauncher.domain.search.FuzzyMatcher
import com.ailauncher.domain.search.QuickAnswer
import com.ailauncher.domain.search.QuickAnswers
import com.ailauncher.domain.search.SettingsShortcut
import com.ailauncher.domain.search.SettingsShortcuts
import com.ailauncher.domain.speech.VoicePrompts
import com.ailauncher.domain.system.SystemGlance
import com.ailauncher.domain.system.SystemGlanceRules
import com.ailauncher.domain.ui.StatusLevel
import com.ailauncher.domain.util.bestEffort
import com.ailauncher.presentation.components.HomeGridMetrics
import com.ailauncher.presentation.components.LaunchRequest
import com.ailauncher.presentation.components.LauncherAppsViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZonedDateTime
import javax.inject.Inject

/** The home pages' contents, the dock and everything drawn over the wallpaper. */
data class HomeUiState(
    val now: ZonedDateTime = ZonedDateTime.now(),
    val use24Hour: Boolean = false,
    val upcoming: UpcomingEvent? = null,
    val dock: List<DockEntry> = emptyList(),
    /** componentKey → app, for home items. */
    val apps: Map<String, AppInfo> = emptyMap(),
    val homeItems: List<HomeItem> = emptyList(),
    val pageCount: Int = 1,
    val folders: Map<Long, CustomFolder> = emptyMap(),
    val searchResults: List<AppInfo> = emptyList(),
    val pills: List<SmartPill> = emptyList(),
    val badges: Map<String, Int> = emptyMap(),
    val glance: Glance = Glance(),
    val settings: LauncherSettings = LauncherSettings(),
    /** To-dos and today's plan for the launcher's own widgets. */
    val widgetData: LauncherWidgetData = LauncherWidgetData(),
    /** For the line under the clock (full version: CLOCK_STYLES). */
    val battery: BatteryGlance? = null,
    /** SMART_ROUTINES: apps a routine suggested for now ("In the car · Maps"). */
    val contextApps: ContextApps? = null,
) {
    /** Apps of a folder, in the folder's order. */
    fun appsOf(folder: CustomFolder): List<AppInfo> {
        val byPackage = apps.values.groupBy { it.packageName }
        return folder.packageNames.flatMap { byPackage[it].orEmpty() }.filter { !it.isHidden }
    }

    fun badgeFor(app: AppInfo): Int = badges[app.packageName] ?: 0

    /** The assistant's name as the user set it (full version), for the command bar. */
    val assistantName: String
        get() = if (BuildConfig.CHAT_CUSTOMIZATION) settings.assistant.displayName else AssistantProfile.DEFAULT_NAME
}

/** Instant answers for what is typed in the command bar (full version: INSTANT_SEARCH). */
data class InstantResults(
    val answer: QuickAnswer? = null,
    val settings: List<SettingsShortcut> = emptyList(),
    val contacts: List<ContactMatch> = emptyList(),
    val todos: List<TodoItem> = emptyList(),
    val files: List<FileEntry> = emptyList(),
    /** UNIVERSAL_SEARCH: offer "Search everything for …" (the full search page). */
    val searchEverything: String? = null,
) {
    val isEmpty: Boolean get() = answer == null && settings.isEmpty() && contacts.isEmpty() && todos.isEmpty() && files.isEmpty() && searchEverything == null
}

/** SMART_ROUTINES: apps suggested on the home screen for a while, with why. */
data class ContextApps(val reason: String, val apps: List<AppInfo>)

/** TECH_UI: what the dashboard widgets and the status line show. */
data class DashboardGlance(val system: SystemGlance?, val ai: AiGlance?)

private data class DashboardNeeds(val system: Boolean = false, val ai: Boolean = false)

/** The home "glance" card: open to-dos and the next planner block. */
data class Glance(val openTodos: Int = 0, val urgentTodos: Int = 0, val nextBlock: PlannerBlock? = null)

sealed interface HomeEvent {
    data object LockSetupNeeded : HomeEvent
    data class Message(val text: String) : HomeEvent
    /** Ask the system to let us bind this widget (ACTION_APPWIDGET_BIND). */
    data class BindWidget(val appWidgetId: Int, val entry: WidgetProviderEntry) : HomeEvent
    /** The widget needs its configuration activity. */
    data class ConfigureWidget(val appWidgetId: Int) : HomeEvent

    /** Apps were dropped onto each other: offer to name the new folder. */
    data class FolderCreated(val folderId: Long) : HomeEvent
}

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    appRepository: AppRepository,
    appLauncher: AppLauncher,
    private val dockRepository: DockRepository,
    private val homeLayout: HomeLayoutRepository,
    private val folderRepository: FolderRepository,
    shortcutRepository: ShortcutRepository,
    private val settingsRepository: SettingsRepository,
    private val notifications: NotificationDigestRepository,
    private val todos: TodoRepository,
    planner: PlannerRepository,
    upcomingEventsProvider: UpcomingEventsProvider,
    private val gestures: SystemGestureController,
    val widgetHost: LauncherWidgetHost,
    private val nowPlayingRepository: NowPlayingRepository,
    private val contacts: ContactRepository,
    private val files: FileRepository,
    battery: BatteryMonitor,
    private val voicePrompts: VoicePrompts,
    private val deviceSettings: DeviceSettingsController,
    private val routineSuggestions: RoutineSuggestions,
    private val systemInfo: SystemInfoRepository,
    private val engine: LlmEngine,
    private val models: ModelRepository,
    private val dayRoutines: DayRoutineRepository,
) : LauncherAppsViewModel(appRepository, appLauncher, dockRepository, homeLayout, folderRepository, shortcutRepository) {

    /** The command bar's microphone: the chat then knows this message was spoken (SPOKEN_REPLIES). */
    fun markSpoken(text: String) = voicePrompts.mark(text)

    /** Emits on every minute boundary so the clock flips exactly on time. */
    private val clock: Flow<ZonedDateTime> = flow {
        while (true) {
            val now = ZonedDateTime.now()
            emit(now)
            delay(60_000L - (now.second * 1000L + now.nano / 1_000_000L))
        }
    }

    /**
     * The command bar's text. Owned here and edited synchronously by the text field; search reads
     * it through snapshotFlow. (Feeding the field from a flow made the cursor lag behind typing.)
     */
    val queryState = TextFieldState()
    private val query: Flow<String> = snapshotFlow { queryState.text.toString() }.distinctUntilChanged()

    private data class Layout(val items: List<HomeItem>, val pages: Int, val folders: Map<Long, CustomFolder>, val dock: List<DockEntry>)
    private data class Ambient(
        val pills: List<SmartPill>,
        val badges: Map<String, Int>,
        val glance: Glance,
        val upcoming: UpcomingEvent?,
        val widgetData: LauncherWidgetData,
        val battery: BatteryGlance?,
    )

    private val layout: Flow<Layout> = combine(homeLayout.items, homeLayout.pageCount, folderRepository.folders, dockRepository.entries) { items, pages, folders, dock ->
        Layout(items, pages, folders.associateBy { it.id }, dock)
    }

    private val today: Flow<LocalDate> = clock.map { it.toLocalDate() }.distinctUntilChanged()

    private val glance: Flow<Pair<Glance, LauncherWidgetData>> = combine(todos.todos, today.flatMapLatest { planner.observeDay(it) }, clock) { list, blocks, now ->
        val open = list.filter { !it.completed }
        val minute = now.hour * 60 + now.minute
        Glance(
            openTodos = open.size,
            urgentTodos = open.count { it.priority == TodoPriority.HIGH },
            nextBlock = blocks.filter { !it.completed && it.endMinutes > minute }.minByOrNull { it.startMinutes },
        ) to LauncherWidgetData(list, blocks)
    }

    /** Battery for the clock line, only read while that line shows it. */
    private val batteryLine: Flow<BatteryGlance?> = settingsRepository.launcherSettings
        .map { BuildConfig.CLOCK_STYLES && it.clockShowsBattery }
        .distinctUntilChanged()
        .flatMapLatest { on -> if (on) battery.battery else flowOf(null) }

    private val ambient: Flow<Ambient> = combine(notifications.smartPills, notifications.badgeCounts, glance, upcomingEventsProvider.nextEvent, batteryLine) { pills, badges, g, up, bat ->
        Ambient(pills, badges, g.first, up, g.second, bat)
    }

    val uiState: StateFlow<HomeUiState> = combine(
        clock,
        settingsRepository.launcherSettings,
        appRepository.apps,
        layout,
        combine(ambient, query, routineSuggestions.current) { a, q, r -> Triple(a, q, r) },
    ) { now, settings, apps, layout, (ctx, q, routine) ->
        val visible = apps.filter { !it.isHidden }
        HomeUiState(
            now = now,
            use24Hour = settings.use24HourClock ?: DateFormat.is24HourFormat(context),
            upcoming = ctx.upcoming,
            dock = layout.dock,
            apps = apps.associateBy { it.componentKey },
            homeItems = layout.items,
            pageCount = layout.pages,
            folders = layout.folders,
            searchResults = if (q.isBlank()) emptyList() else FuzzyMatcher.rank(q, visible, ::searchNames).take(MAX_RESULTS).map { it.first },
            pills = if (settings.notificationDigestEnabled) ctx.pills else emptyList(),
            badges = if (settings.notificationDigestEnabled && settings.notificationBadges) ctx.badges else emptyMap(),
            glance = ctx.glance,
            settings = settings,
            widgetData = if (BuildConfig.WIDGET_KIT) {
                ctx.widgetData.copy(upcoming = ctx.upcoming, glance = ctx.glance, assistantName = settings.assistant.name.ifBlank { "AI" })
            } else {
                ctx.widgetData
            }.let { data ->
                // WIDGET_LIBRARY: the Apps widget picks from the launcher's apps (only when one is placed).
                val appsWidget = BuildConfig.WIDGET_LIBRARY &&
                    layout.items.any { (it.content as? HomeItemContent.LauncherWidget)?.config?.kind == LauncherWidgetKind.APPS }
                if (appsWidget) data.copy(apps = visible) else data
            },
            battery = ctx.battery,
            contextApps = routine?.takeIf { BuildConfig.SMART_ROUTINES && it.untilMillis > now.toInstant().toEpochMilli() }?.let { r ->
                visible.filter { it.category == r.category }.distinctBy { it.packageName }
                    .sortedByDescending { it.launchCount }.take(MAX_CONTEXT_APPS)
                    .takeIf { it.isNotEmpty() }?.let { ContextApps(r.reason, it) }
            },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    fun dismissContextApps() = routineSuggestions.dismiss()

    /**
     * TECH_UI: live readings for the dashboard widgets and the status line, taken every few
     * seconds and only while one of them is on the home screen and the home screen is visible
     * (the screen collects this with its lifecycle).
     */
    val dashboard: StateFlow<DashboardGlance?> = combine(homeLayout.items, settingsRepository.launcherSettings) { items, settings ->
        if (!BuildConfig.TECH_UI) {
            DashboardNeeds()
        } else {
            val kinds = items.mapNotNull { (it.content as? HomeItemContent.LauncherWidget)?.config?.kind }.toSet()
            val parts = if (settings.minimalMode) emptySet() else settings.visibleHomeParts(BuildConfig.DRAWER_STYLES)
            val line = HomePart.STATUS_LINE in parts
            DashboardNeeds(
                system = line || HomePart.SYSTEM_READOUT in parts || kinds.any { it.readsSystem && (!it.kit || BuildConfig.WIDGET_KIT) },
                ai = line || LauncherWidgetKind.AI_STATUS in kinds,
            )
        }
    }.distinctUntilChanged().flatMapLatest { needs ->
        if (!needs.system && !needs.ai) {
            flowOf(null)
        } else {
            val system: Flow<SystemGlance?> = if (needs.system) {
                systemInfo.live(DASHBOARD_INTERVAL_MILLIS).map<_, SystemGlance?> { SystemGlanceRules.from(it) }.onStart { emit(null) }.catch { emit(null) }
            } else {
                flowOf(null)
            }
            val ai: Flow<AiGlance?> = if (needs.ai) combine(engine.state, engine.monitor) { state, monitor -> aiGlance(state, monitor) } else flowOf(null)
            combine(system, ai) { sys, model -> DashboardGlance(sys, model) }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /**
     * DAILY_ROUTINE: today's routine for the home widget (or the Today part under the clock), read
     * only while one is shown (and the home screen is visible); moves with the minute clock.
     */
    val dayRoutine: StateFlow<DayView?> = combine(homeLayout.items, settingsRepository.launcherSettings) { items, settings ->
        val widget = items.any {
            val kind = (it.content as? HomeItemContent.LauncherWidget)?.config?.kind
            // WIDGET_KIT: Up next shows the routine's step too.
            kind == LauncherWidgetKind.DAY_ROUTINE || (BuildConfig.WIDGET_KIT && kind == LauncherWidgetKind.UP_NEXT)
        }
        // DRAWER_STYLES: the Today part under the clock shows the routine's step too.
        val agenda = BuildConfig.TECH_UI && !settings.minimalMode && HomePart.AGENDA in settings.visibleHomeParts(BuildConfig.DRAWER_STYLES)
        BuildConfig.DAILY_ROUTINE && (widget || agenda)
    }
        .distinctUntilChanged()
        .flatMapLatest { placed ->
            if (!placed) {
                flowOf(null)
            } else {
                val day = clock.map { it.toLocalDate() }.distinctUntilChanged()
                combine(clock, dayRoutines.schedules, dayRoutines.holidays, day.flatMapLatest { d -> dayRoutines.checks(d).map { d to it } }) { now, schedules, holidays, (date, done) ->
                    // ROUTINE_HOLIDAYS: blank on a holiday (the view names it).
                    DayRoutineRules.dayView(date, schedules, holidays, done, now.hour * 60 + now.minute)
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun toggleRoutineStep(step: RoutineStep) {
        val view = dayRoutine.value ?: return
        val done = view.steps.firstOrNull { it.step.id == step.id }?.doneAt != null
        viewModelScope.launch { dayRoutines.setDone(view.date, step, !done) }
    }

    private fun aiGlance(state: EngineState, monitor: InferenceSnapshot): AiGlance {
        val name = when (state) {
            is EngineState.Ready -> state.info.name
            is EngineState.Generating -> state.info.name
            else -> models.spec.displayName
        }
        val (status, level) = when (state) {
            EngineState.NoModel -> "Not downloaded" to StatusLevel.OFF
            EngineState.Unloaded -> "Not loaded" to StatusLevel.NEUTRAL
            is EngineState.Loading -> "Loading ${(state.progress * 100).toInt()}%" to StatusLevel.NEUTRAL
            is EngineState.Ready -> "Loaded" to StatusLevel.GOOD
            is EngineState.Generating -> "Answering" to StatusLevel.GOOD
            is EngineState.Error -> "Error" to StatusLevel.PROBLEM
            is EngineState.Unsupported -> "Not supported" to StatusLevel.OFF
        }
        val accelerator = when (state) {
            is EngineState.Ready -> state.info.accelerator
            is EngineState.Generating -> state.info.accelerator
            else -> null
        }
        return AiGlance(name, status, level, monitor.tokensPerSecond ?: monitor.last?.tokensPerSecond, accelerator?.substringBefore(" ·"))
    }

    /** What's playing (full version: MEDIA_CONTROLS), read only while the setting is on. */
    val nowPlaying: StateFlow<NowPlaying?> = settingsRepository.launcherSettings
        .map { BuildConfig.MEDIA_CONTROLS && it.mediaControls }
        .distinctUntilChanged()
        .flatMapLatest { on -> if (on) nowPlayingRepository.nowPlaying else flowOf(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun mediaPlayPause(item: NowPlaying) = nowPlayingRepository.playPause(item)
    fun mediaNext(item: NowPlaying) = nowPlayingRepository.next(item)
    fun mediaPrevious(item: NowPlaying) = nowPlayingRepository.previous(item)
    fun openMediaApp(item: NowPlaying) {
        if (!nowPlayingRepository.open(item)) message("Couldn't open ${item.appLabel}")
    }

    /**
     * Contacts, system settings pages, to-dos, files, sums and unit conversions for what is typed
     * in the command bar (full version: INSTANT_SEARCH). Read on the phone only; nothing is sent.
     */
    val instantResults: StateFlow<InstantResults> = combine(query, settingsRepository.launcherSettings.map { BuildConfig.INSTANT_SEARCH && it.instantSearch }.distinctUntilChanged()) { q, on -> q to on }
        .debounce(INSTANT_DEBOUNCE_MILLIS)
        .mapLatest { (q, on) -> if (!on || q.isBlank()) InstantResults() else instantFor(q.trim()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InstantResults())

    private suspend fun instantFor(q: String): InstantResults {
        val answer = QuickAnswers.answer(q)
        // A sum or a conversion is the whole answer: no need to look for contacts named "5 km".
        if (answer != null) return InstantResults(answer = answer)
        if (q.length < 2) return InstantResults()
        val todoMatches = runCatching { todos.all() }.getOrDefault(emptyList())
            .filter { !it.completed && it.title.contains(q, ignoreCase = true) }
            .take(MAX_INSTANT_TODOS)
        return InstantResults(
            settings = SettingsShortcuts.search(q),
            contacts = if (contacts.hasPermission() && q.length >= 2) runCatching { contacts.search(q, MAX_INSTANT_CONTACTS) }.getOrDefault(emptyList()) else emptyList(),
            todos = todoMatches,
            files = if (q.length >= 3) runCatching { files.searchByName(q, MAX_INSTANT_FILES) }.getOrDefault(emptyList()) else emptyList(),
            searchEverything = q.takeIf { BuildConfig.UNIVERSAL_SEARCH },
        )
    }

    /** Opens a system settings page found by instant search. */
    fun openSettingsPage(shortcut: SettingsShortcut) {
        clearQuery()
        val opened = runCatching { context.startActivity(Intent(shortcut.action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess ||
            runCatching { context.startActivity(Intent(android.provider.Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
        if (!opened) message("Couldn't open ${shortcut.title}")
    }

    /** Opens the dialler with the contact's number; nothing is called until the user taps call. */
    fun callContact(contact: ContactMatch) {
        clearQuery()
        val uri = android.net.Uri.fromParts("tel", contact.phoneNumber, null)
        if (runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isFailure) message("Couldn't open the dialler")
    }

    fun messageContact(contact: ContactMatch) {
        clearQuery()
        val uri = android.net.Uri.fromParts("smsto", contact.phoneNumber, null)
        if (runCatching { context.startActivity(Intent(Intent.ACTION_SENDTO, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isFailure) message("Couldn't open messages")
    }

    fun openFile(file: FileEntry) {
        clearQuery()
        val view = Intent(Intent.ACTION_VIEW)
            .setDataAndType(file.uri.toUri(), file.mimeType ?: "*/*")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        val opened = runCatching { context.startActivity(Intent.createChooser(view, file.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
        if (opened) viewModelScope.launch { bestEffort { files.recordAccess(file, "opened") } } else message("No app can open ${file.name}")
    }

    fun copyAnswer(answer: QuickAnswer) {
        val clipboard = context.getSystemService(android.content.ClipboardManager::class.java) ?: return
        clipboard.setPrimaryClip(android.content.ClipData.newPlainText(answer.question, answer.copyText))
        // Android 13+ shows its own "copied" confirmation.
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU) message("Copied ${answer.copyText}")
    }

    private val _events = Channel<HomeEvent>(Channel.BUFFERED)
    val events: Flow<HomeEvent> = _events.receiveAsFlow()

    /** Clipboard suggestion for the command bar, read only when the user focuses it. */
    private val _clip = MutableStateFlow<ClipInsight?>(null)
    val clip: StateFlow<ClipInsight?> = _clip.asStateFlow()

    init {
        viewModelScope.launch { messages.collect { _events.send(HomeEvent.Message(it)) } }
    }

    override val gridSpec: GridSpec get() = HomeGridMetrics.spec

    fun onGridMeasured(spec: GridSpec) {
        HomeGridMetrics.spec = spec
    }

    fun onPageChanged(page: Int) {
        HomeGridMetrics.currentPage = page
    }

    fun clearQuery() = queryState.clearText()

    override fun launch(request: LaunchRequest) {
        clearQuery()
        super.launch(request)
    }

    // --------------------------------------------------------------------------- gestures

    fun canLock(): Boolean = uiState.value.settings.doubleTapToLock && gestures.lockMethod != LockMethod.NONE

    fun onDoubleTapWithoutLock() {
        if (uiState.value.settings.doubleTapToLock) _events.trySend(HomeEvent.LockSetupNeeded)
    }

    /** Called after the pre-lock dim/scale-out animation. */
    fun lockNow(): Boolean {
        val locked = gestures.lockScreen()
        if (!locked) _events.trySend(HomeEvent.LockSetupNeeded)
        return locked
    }

    fun onSwipeDown() {
        if (uiState.value.settings.swipeDownForNotifications) gestures.expandNotifications()
    }

    // ---------------------------------------------------------------- CUSTOM_GESTURES actions

    fun expandNotifications() {
        gestures.expandNotifications()
    }

    fun expandQuickSettings() {
        if (!gestures.expandQuickSettings()) message("Quick Settings can't be opened from here on this phone")
    }

    fun toggleFlashlight() {
        if (deviceSettings.setTorch(ToggleState.TOGGLE) == null) message("This phone has no flashlight the launcher can use")
    }

    /** A gesture set to lock, with no way to lock yet: explain how to turn it on. */
    fun lockUnavailable() {
        _events.trySend(HomeEvent.LockSetupNeeded)
    }

    /** Opens the app a gesture is set to ([componentKey]), if it is still installed. */
    fun launchGestureApp(componentKey: String?) {
        viewModelScope.launch {
            val app = componentKey?.let { key -> appRepository.apps.first().firstOrNull { it.componentKey == key } }
            if (app == null) {
                message("Choose an app for this gesture in Settings")
            } else {
                launch(LaunchRequest(app, null, null))
            }
        }
    }

    fun openClockApp() {
        bestEffort {
            context.startActivity(Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    /** WIDGET_LIBRARY: the Date widget opens the calendar app at today. */
    fun openCalendarApp() {
        val today = CalendarContract.CONTENT_URI.buildUpon().appendPath("time").appendPath(System.currentTimeMillis().toString()).build()
        val opened = runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, today).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
        if (!opened) {
            bestEffort {
                context.startActivity(
                    Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }
    }

    fun accessibilitySettingsIntent(): Intent = gestures.accessibilitySettingsIntent()
    fun deviceAdminIntent(): Intent = gestures.deviceAdminIntent()

    fun disableDoubleTapLock() {
        viewModelScope.launch { settingsRepository.updateLauncherSettings { it.copy(doubleTapToLock = false) } }
    }

    /** READABLE_TEXT: the empty-page tip's close button (Settings ▸ Home screen brings it back). */
    fun hideEmptyPageTip() {
        viewModelScope.launch { settingsRepository.updateLauncherSettings { it.copy(emptyPageTip = false) } }
    }

    // ------------------------------------------------------------------------------ dock

    fun moveDockEntry(entry: DockEntry, offset: Int) {
        viewModelScope.launch { dockRepository.move(entry, offset) }
    }

    fun unpinFolderFromDock(folder: CustomFolder) {
        viewModelScope.launch { dockRepository.unpinFolder(folder.id) }
    }

    // ------------------------------------------------------------------------- home items

    fun removeItem(item: HomeItem) {
        viewModelScope.launch {
            homeLayout.remove(item.id)
            (item.content as? HomeItemContent.Widget)?.let { widgetHost.deleteId(it.appWidgetId) }
        }
    }

    fun resizeItem(item: HomeItem, spanX: Int, spanY: Int) {
        val kind = (item.content as? HomeItemContent.LauncherWidget)?.config?.kind
        val sx = kind?.let { spanX.coerceAtLeast(it.minSpanX) } ?: spanX
        val sy = kind?.let { spanY.coerceAtLeast(it.minSpanY) } ?: spanY
        viewModelScope.launch { homeLayout.resize(item.id, sx, sy, gridSpec) }
    }

    // --------------------------------------------------------------------- drag and drop

    /** A dragged app or folder was let go (see [HomeDropPlanner]). */
    fun drop(item: HomeItem, target: DropTarget?) {
        viewModelScope.launch {
            when (target) {
                null -> Unit
                DropTarget.Dock -> dropOnDock(item)
                is DropTarget.Cell -> when (val action = target.action) {
                    DropAction.None -> Unit
                    is DropAction.Move -> if (!homeLayout.move(item.id, action.target, gridSpec)) message("That spot is taken")
                    is DropAction.CreateFolder -> createFolderFromDrop(item, action.target)
                    is DropAction.AddToFolder -> addToFolderFromDrop(item, action.folderId)
                    is DropAction.SmartFolder -> {
                        val name = uiState.value.folders[action.folderId]?.name ?: "That folder"
                        message("$name fills itself, so apps can't be dropped into it")
                    }
                }
            }
        }
    }

    private suspend fun dropOnDock(item: HomeItem) {
        when (val content = item.content) {
            is HomeItemContent.App -> {
                val app = uiState.value.apps[content.componentKey] ?: return
                when {
                    app.isInDock -> homeLayout.remove(item.id)
                    dockRepository.pinApp(app.componentKey) -> homeLayout.remove(item.id)
                    else -> message("The dock is full (${DockRepository.MAX_SIZE} slots)")
                }
            }
            is HomeItemContent.Folder -> {
                val folder = uiState.value.folders[content.folderId] ?: return
                when {
                    folder.isInDock -> homeLayout.remove(item.id)
                    dockRepository.pinFolder(folder.id) -> homeLayout.remove(item.id)
                    else -> message("The dock is full (${DockRepository.MAX_SIZE} slots)")
                }
            }
            else -> Unit
        }
    }

    private suspend fun createFolderFromDrop(dragged: HomeItem, target: HomeItem) {
        val state = uiState.value
        val apps = listOf(target, dragged).mapNotNull { (it.content as? HomeItemContent.App)?.let { app -> state.apps[app.componentKey] } }
        if (apps.size != 2) return
        val accent = FolderAccent.entries[state.folders.size % FolderAccent.entries.size]
        val folderId = folderRepository.create(FolderNaming.suggest(apps), null, accent, apps.map { it.packageName })
        if (homeLayout.replaceWithFolder(listOf(dragged.id, target.id), folderId, target.position, gridSpec)) {
            _events.send(HomeEvent.FolderCreated(folderId))
        } else {
            folderRepository.delete(folderId)
            message("Couldn't make a folder there")
        }
    }

    private suspend fun addToFolderFromDrop(dragged: HomeItem, folderId: Long) {
        val state = uiState.value
        val app = (dragged.content as? HomeItemContent.App)?.let { state.apps[it.componentKey] } ?: return
        val folder = state.folders[folderId] ?: return
        if (app.packageName !in folder.packageNames) folderRepository.setApps(folder.id, folder.packageNames + app.packageName)
        homeLayout.remove(dragged.id)
        message("Moved ${app.label} into ${folder.name}")
    }

    // ------------------------------------------------------------------ launcher widgets

    fun addLauncherWidget(kind: LauncherWidgetKind) {
        val spec = gridSpec
        val spanX = kind.defaultSpanX.coerceAtMost(spec.columns)
        val spanY = kind.defaultSpanY.coerceAtMost((spec.rows - spec.reservedTopRowsOnFirstPage).coerceAtLeast(1))
        viewModelScope.launch {
            val position = homeLayout.addLauncherWidget(LauncherWidgetConfig(kind), spanX, spanY, HomeGridMetrics.currentPage, spec)
            message(if (position != null) "${kind.label} added to page ${position.page + 1}" else "No room for that widget. Free up space or add a page")
        }
    }

    fun setLauncherWidgetList(item: HomeItem, listName: String?) {
        val config = (item.content as? HomeItemContent.LauncherWidget)?.config ?: return
        viewModelScope.launch { homeLayout.setLauncherWidgetConfig(item.id, config.copy(listName = listName)) }
    }

    /** WIDGET_STYLES: [style] for this launcher widget, or for every launcher widget with [all]. */
    fun setWidgetStyle(item: HomeItem, style: WidgetStyle, all: Boolean) =
        setWidgetStyle(item, style, if (all) WidgetApplyScope.ALL else WidgetApplyScope.THIS)

    /** WIDGET_KIT: [style] for this launcher widget, the widgets of its group, or all of them. */
    fun setWidgetStyle(item: HomeItem, style: WidgetStyle, scope: WidgetApplyScope) {
        viewModelScope.launch {
            WidgetStyling.targets(uiState.value.homeItems, item, scope).forEach { target ->
                val config = (target.content as? HomeItemContent.LauncherWidget)?.config ?: return@forEach
                homeLayout.setLauncherWidgetConfig(target.id, config.copy(style = style))
            }
        }
    }

    fun toggleTodo(item: TodoItem) {
        viewModelScope.launch { todos.setCompleted(item.id, !item.completed) }
    }

    fun saveTodo(existing: TodoItem?, title: String, notes: String?, listName: String, priority: TodoPriority, dueAtMillis: Long?) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return
        val list = listName.trim().ifEmpty { TodoItem.DEFAULT_LIST }
        val cleanNotes = notes?.trim()?.takeIf { it.isNotEmpty() }
        viewModelScope.launch {
            if (existing == null) {
                todos.add(cleanTitle, cleanNotes, list, priority, dueAtMillis)
            } else {
                todos.update(existing.copy(title = cleanTitle, notes = cleanNotes, listName = list, priority = priority, dueAtMillis = dueAtMillis))
            }
        }
    }

    fun deleteTodo(item: TodoItem) {
        viewModelScope.launch {
            todos.delete(item.id)
            message("Deleted “${item.title}”")
        }
    }

    fun moveItemToPage(item: HomeItem, page: Int) {
        viewModelScope.launch {
            val others = uiState.value.homeItems
            val target = HomeGridPlanner.findFreeCell(others, page, item.position.spanX, item.position.spanY, gridSpec)
            if (target == null || !homeLayout.move(item.id, target, gridSpec)) message("Page ${page + 1} has no room for that")
        }
    }

    fun addPage() {
        viewModelScope.launch { homeLayout.addPage() }
    }

    fun removePage(page: Int) {
        viewModelScope.launch {
            homeLayout.removePage(page).forEach { removed ->
                (removed.content as? HomeItemContent.Widget)?.let { widgetHost.deleteId(it.appWidgetId) }
            }
        }
    }

    fun movePage(from: Int, to: Int) {
        viewModelScope.launch { homeLayout.movePage(from, to) }
    }

    fun addFolderToHome(folder: CustomFolder) {
        viewModelScope.launch {
            val position = homeLayout.addFolder(folder.id, HomeGridMetrics.currentPage, gridSpec)
            message(if (position != null) "Added ${folder.name} to the home screen" else "The home screen is full")
        }
    }

    // ---------------------------------------------------------------------------- widgets

    fun widgetProviders(): List<WidgetProviderEntry> = widgetHost.providers()

    private var pendingWidget: Pair<Int, WidgetProviderEntry>? = null

    /** Step 1: allocate an id and bind (silently if allowed, otherwise via the system dialog). */
    fun addWidget(entry: WidgetProviderEntry) {
        val id = widgetHost.allocateId()
        pendingWidget = id to entry
        if (widgetHost.bindIfAllowed(id, entry)) onWidgetBound(id) else _events.trySend(HomeEvent.BindWidget(id, entry))
    }

    /** Step 2 (after binding): configure if the widget asks for it, otherwise place it. */
    fun onWidgetBound(appWidgetId: Int) {
        if (widgetHost.needsConfiguration(appWidgetId)) _events.trySend(HomeEvent.ConfigureWidget(appWidgetId)) else placeWidget(appWidgetId)
    }

    fun onWidgetBindResult(appWidgetId: Int, granted: Boolean) {
        if (granted) onWidgetBound(appWidgetId) else cancelWidget(appWidgetId)
    }

    fun onWidgetConfigured(appWidgetId: Int, success: Boolean) {
        if (success) placeWidget(appWidgetId) else cancelWidget(appWidgetId)
    }

    private fun cancelWidget(appWidgetId: Int) {
        widgetHost.deleteId(appWidgetId)
        pendingWidget = null
    }

    /** Step 3: find room for the widget's minimum size and save it. */
    private fun placeWidget(appWidgetId: Int) {
        val entry = pendingWidget?.takeIf { it.first == appWidgetId }?.second
        val info: AppWidgetProviderInfo = widgetHost.info(appWidgetId) ?: entry?.info ?: return cancelWidget(appWidgetId)
        val spec = gridSpec
        val metrics = HomeGridMetrics
        val density = context.resources.displayMetrics.density
        val (spanX, spanY) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && info.targetCellWidth > 0 && info.targetCellHeight > 0) {
            info.targetCellWidth.coerceIn(1, spec.columns) to info.targetCellHeight.coerceIn(1, spec.rows - spec.reservedTopRowsOnFirstPage)
        } else {
            HomeGridPlanner.widgetSpan(info.minWidth / density, info.minHeight / density, metrics.cellWidthDp, metrics.cellHeightDp, spec)
        }
        viewModelScope.launch {
            val position = homeLayout.addWidget(appWidgetId, info.provider.flattenToString(), spanX, spanY, metrics.currentPage, spec)
            if (position == null) {
                cancelWidget(appWidgetId)
                message("No room for that widget. Free up space or add a page")
            } else {
                message("Widget added to page ${position.page + 1}")
            }
            pendingWidget = null
        }
    }

    // ------------------------------------------------------------------------- pills, clips

    fun onPillAction(pill: SmartPill) {
        when (val e = pill.extraction) {
            is SmartExtraction.Otp -> copyToClipboard("Code", e.code)
            is SmartExtraction.MeetingLink -> openUrl(e.url)
            is SmartExtraction.TrackingNumber -> e.trackingUrl?.let(::openUrl) ?: copyToClipboard("Tracking number", e.number)
        }
    }

    fun dismissPill(pill: SmartPill) {
        viewModelScope.launch { notifications.dismissPill(pill.notificationKey) }
    }

    /** Only on explicit focus of the command bar (Android shows a toast when the clipboard is read). */
    fun onCommandBarFocused(focused: Boolean) {
        if (!focused) {
            _clip.value = null
            return
        }
        val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
        val clip = runCatching { clipboard.primaryClip }.getOrNull() ?: return
        val sensitive = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            clip.description?.extras?.getBoolean("android.content.extra.IS_SENSITIVE") == true
        if (sensitive) return
        val text = clip.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
        _clip.value = ClipboardAnalyzer.analyze(text)
    }

    fun dismissClip() {
        _clip.value = null
    }

    fun copyToClipboard(label: String, text: String) {
        context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(label, text))
        message("$label copied")
    }

    fun openUrl(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { message("No app can open that link") }
    }

    fun dial(number: String) {
        bestEffort { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    fun email(address: String) {
        bestEffort { context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.fromParts("mailto", address, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    private companion object {
        const val INSTANT_DEBOUNCE_MILLIS = 120L
        const val MAX_INSTANT_CONTACTS = 3
        const val MAX_INSTANT_TODOS = 2
        const val MAX_INSTANT_FILES = 3
        const val MAX_RESULTS = 5
        const val DASHBOARD_INTERVAL_MILLIS = 5_000L
        const val MAX_CONTEXT_APPS = 3

        fun searchNames(app: AppInfo): List<String> =
            listOf(app.label, app.systemLabel, app.packageName.substringAfterLast('.')) + app.aliases
    }
}
