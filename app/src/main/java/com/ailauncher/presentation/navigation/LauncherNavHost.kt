package com.ailauncher.presentation.navigation

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.IntOffset
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.ailauncher.BuildConfig
import com.ailauncher.domain.action.LauncherDestination
import com.ailauncher.domain.search.LauncherSettingsIndex
import com.ailauncher.domain.ui.FeatureDestination
import com.ailauncher.domain.ui.SettingsSection
import com.ailauncher.presentation.HomePress
import com.ailauncher.presentation.automation.RoutinesScreen
import com.ailauncher.presentation.calendars.CalendarsScreen
import com.ailauncher.presentation.chat.AiChatScreen
import com.ailauncher.presentation.components.LocalNavAnimatedVisibilityScope
import com.ailauncher.presentation.components.LocalSharedTransitionScope
import com.ailauncher.presentation.dayroutine.DayRoutineScreen
import com.ailauncher.presentation.dayroutine.DayRoutineTab
import com.ailauncher.presentation.home.ChatRequest
import com.ailauncher.presentation.home.LauncherHomeScreen
import com.ailauncher.presentation.hub.FeatureHubScreen
import com.ailauncher.presentation.lab.AndroidLabScreen
import com.ailauncher.presentation.lab.AppInspectorScreen
import com.ailauncher.presentation.lab.AppListScreen
import com.ailauncher.presentation.lab.EnvironmentScreen
import com.ailauncher.presentation.lab.InferenceMonitorScreen
import com.ailauncher.presentation.lab.LabPage
import com.ailauncher.presentation.lab.LogCenterScreen
import com.ailauncher.presentation.lab.ModelLabScreen
import com.ailauncher.presentation.lab.SystemExplorerScreen
import com.ailauncher.presentation.legal.LicensesScreen
import com.ailauncher.presentation.legal.PrivacyPolicyScreen
import com.ailauncher.presentation.model.ModelDownloadScreen
import com.ailauncher.presentation.onboarding.OnboardingScreen
import com.ailauncher.presentation.privatespace.PrivateSpaceScreen
import com.ailauncher.presentation.personalization.PersonalLink
import com.ailauncher.presentation.personalization.PersonalizationStudioScreen
import com.ailauncher.presentation.planner.PlannerScreen
import com.ailauncher.presentation.planner.PlannerTab
import com.ailauncher.presentation.profile.PrivacyDataScreen
import com.ailauncher.presentation.profile.ProfileScreen
import com.ailauncher.presentation.search.SearchDestination
import com.ailauncher.presentation.search.SearchScreen
import com.ailauncher.presentation.settings.ClockStudioScreen
import com.ailauncher.presentation.settings.DrawerStyleScreen
import com.ailauncher.presentation.settings.SettingsScreen
import com.ailauncher.presentation.settings.StudioTab
import com.ailauncher.presentation.settings.ThemeStudioScreen
import com.ailauncher.presentation.system.SystemInfoScreen
import com.ailauncher.presentation.theme.LauncherTheme
import com.ailauncher.presentation.theme.ScreenBackdrop
import com.ailauncher.presentation.wallpaper.WallpaperStudioScreen
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.serialization.Serializable

@Serializable data object OnboardingRoute

@Serializable data class ModelSetupRoute(val firstRun: Boolean = false)

/** Home pages, dock, command bar and the app drawer (an overlay of the home screen). */
@Serializable data object HomeRoute

@Serializable data class ChatRoute(val prompt: String? = null)

/** Settings; [section] opens one section (a SettingsSection name), as the Command Center's clock shortcut does. */
@Serializable data class SettingsRoute(val section: String? = null)

@Serializable data object PrivacyPolicyRoute

@Serializable data object LicensesRoute

/** Device calendars, calendar links and imported .ics files. */
@Serializable data object CalendarsRoute

/** Battery, memory, storage, CPU, GPU and device details: the page after the AI chat. */
@Serializable data object SystemInfoRoute

/** DEVELOPER_MODE (1.11): Android Lab and its pages. */
@Serializable data object AndroidLabRoute

@Serializable data object LabSystemRoute

@Serializable data object LabAppsRoute

@Serializable data class LabAppRoute(val packageName: String)

@Serializable data object LabLogsRoute

@Serializable data object LabEnvironmentRoute

@Serializable data object RoutinesRoute

/** DAILY_ROUTINE (1.16): the daily routine: today, history, schedules. */
@Serializable data class DayRoutineRoute(val tab: String = "TODAY")

/** TECH_UI (1.15): every feature, by area, and where to find it. */
@Serializable data object FeatureHubRoute

/** USER_PROFILE (1.14): export, import and recovery snapshots. */
@Serializable data object ProfileRoute

/** USER_PROFILE (1.14): what is stored, clearing it, deleting everything. */
@Serializable data object PrivacyDataRoute
@Serializable data object ThemeStudioRoute
@Serializable data object DrawerStyleRoute

/** CLOCK_STUDIO / BATTERY_STUDIO (1.27): the Clock and Battery Studio; [tab] is a [StudioTab] name. */
@Serializable data class ClockStudioRoute(val tab: String = StudioTab.CLOCK.name)

/** WALLPAPER_STUDIO (1.28): the Wallpaper Studio. */
@Serializable data object WallpaperStudioRoute

/** PRIVATE_FILES / APP_CLONES (1.32): Private Space (hidden apps, clones, private files). */
@Serializable data object PrivateSpaceRoute

/** PERSONALIZATION_STUDIO (1.29): the Personalization Studio. */
@Serializable data object PersonalizationStudioRoute

@Serializable data class SearchRoute(val query: String? = null)

@Serializable data object ModelLabRoute

@Serializable data object InferenceMonitorRoute

/** To-dos & Daily Planner. [tab] is a [PlannerTab] name. */
@Serializable data class PlannerRoute(val tab: String = PlannerTab.PLAN.name)

@Composable
fun LauncherNavHost(
    startDestination: Any,
    homePresses: Flow<HomePress>,
    shares: Flow<Unit> = emptyFlow(),
    onShareHandled: () -> Unit = {},
    destinations: Flow<LauncherDestination> = emptyFlow(),
    navController: NavHostController = rememberNavController(),
) {
    // The page after the AI chat (full version until it reaches Google Play).
    val openSystemInfo: (() -> Unit)? = if (BuildConfig.SYSTEM_INFO) {
        { navController.navigate(SystemInfoRoute) { launchSingleTop = true } }
    } else {
        null
    }
    // Android Lab (DEVELOPER_MODE, full version until it reaches Google Play).
    val openAndroidLab: (() -> Unit)? = if (BuildConfig.DEVELOPER_MODE) {
        { navController.navigate(AndroidLabRoute) { launchSingleTop = true } }
    } else {
        null
    }
    // DAILY_ROUTINE: the daily routine (full version until it reaches Google Play).
    val openDayRoutine: (() -> Unit)? = if (BuildConfig.DAILY_ROUTINE) {
        { navController.navigate(DayRoutineRoute()) { launchSingleTop = true } }
    } else {
        null
    }
    // DRAWER_STYLES: the drawer style page (from Settings and from the drawer's style menu).
    val openDrawerStyle: (() -> Unit)? = if (BuildConfig.DRAWER_STYLES) {
        { navController.navigate(DrawerStyleRoute) { launchSingleTop = true } }
    } else {
        null
    }
    // PERSONALIZATION_STUDIO (1.29): the hub for every look and behaviour setting.
    val openPrivateSpace: (() -> Unit)? = if (BuildConfig.PRIVATE_FILES || BuildConfig.APP_CLONES) {
        { navController.navigate(PrivateSpaceRoute) { launchSingleTop = true } }
    } else {
        null
    }
    val openPersonalization: (() -> Unit)? = if (BuildConfig.PERSONALIZATION_STUDIO) {
        { navController.navigate(PersonalizationStudioRoute) { launchSingleTop = true } }
    } else {
        null
    }
    // TECH_UI: the Feature Hub (full version until it reaches Google Play).
    val openFeatureHub: (() -> Unit)? = if (BuildConfig.TECH_UI) {
        { navController.navigate(FeatureHubRoute) { launchSingleTop = true } }
    } else {
        null
    }
    val inspectApp: ((String) -> Unit)? = if (BuildConfig.DEVELOPER_MODE) {
        { packageName -> navController.navigate(LabAppRoute(packageName)) { launchSingleTop = true } }
    } else {
        null
    }

    // A folder the assistant opened ("open my Work folder"): shown by the home screen.
    var folderRequest by rememberSaveable { mutableStateOf<Long?>(null) }
    // Panels build: the assistant is a panel of the home screen, opened through this request.
    var chatRequest by remember { mutableStateOf<ChatRequest?>(null) }

    fun openAssistant(prompt: String?) {
        if (BuildConfig.CHAT_PANELS) {
            chatRequest = ChatRequest(prompt)
            navController.popBackStack<HomeRoute>(inclusive = false)
        } else {
            navController.navigate(ChatRoute(prompt)) { launchSingleTop = true }
        }
    }

    // Pressing Home while chat, settings or the planner is open returns to the home screen.
    LaunchedEffect(navController) {
        homePresses.collect { navController.popBackStack<HomeRoute>(inclusive = false) }
    }
    LaunchedEffect(navController) {
        destinations.collect { destination ->
            when (destination) {
                is LauncherDestination.Folder -> {
                    folderRequest = destination.folderId
                    navController.popBackStack<HomeRoute>(inclusive = false)
                }
                LauncherDestination.Planner -> navController.navigate(PlannerRoute(PlannerTab.PLAN.name)) { launchSingleTop = true }
                LauncherDestination.Todos -> navController.navigate(PlannerRoute(PlannerTab.TODOS.name)) { launchSingleTop = true }
                LauncherDestination.Home -> navController.popBackStack<HomeRoute>(inclusive = false)
            }
        }
    }
    // Text or a PDF shared to the launcher opens in the assistant.
    LaunchedEffect(navController) {
        shares.collect {
            onShareHandled()
            if (BuildConfig.CHAT_PANELS) {
                openAssistant(null)
            } else if (navController.currentBackStackEntry?.destination?.route?.contains("ChatRoute") != true) {
                navController.navigate(ChatRoute()) { launchSingleTop = true }
            }
        }
    }

    // MOTION_SYSTEM: transitions follow the motion level (null: the transitions of 1.21).
    val motion = LauncherTheme.motion
    val slideFromEnd: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        motion?.screenEnter(slide = true) ?: legacySlideFromEnd()
    }
    val slideToEnd: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        motion?.screenExit(slide = true) ?: legacySlideToEnd()
    }

    // Shared bounds: the home AI command bar morphs into the chat input bar and back.
    SharedTransitionLayout {
        CompositionLocalProvider(LocalSharedTransitionScope provides this) {
            NavHost(
                navController = navController,
                startDestination = startDestination,
                enterTransition = { motion?.screenEnter(slide = false) ?: fadeIn(tween(220)) },
                exitTransition = { motion?.screenExit(slide = false) ?: fadeOut(tween(160)) },
                popEnterTransition = { motion?.screenEnter(slide = false) ?: fadeIn(tween(220)) },
                popExitTransition = { motion?.screenExit(slide = false) ?: fadeOut(tween(160)) },
            ) {
                screen<OnboardingRoute> {
                    OnboardingScreen(
                        onFinished = {
                            navController.navigate(ModelSetupRoute(firstRun = true)) {
                                popUpTo<OnboardingRoute> { inclusive = true }
                            }
                        },
                    )
                }

                screen<ModelSetupRoute> { entry ->
                    val route = entry.toRoute<ModelSetupRoute>()
                    ModelDownloadScreen(
                        firstRun = route.firstRun,
                        onDone = {
                            if (route.firstRun) {
                                navController.navigate(HomeRoute) {
                                    popUpTo(navController.graph.id) { inclusive = true }
                                }
                            } else {
                                navController.popBackStack()
                            }
                        },
                    )
                }

                composable<HomeRoute>(
                    // Home recedes slightly while another screen springs in over it.
                    exitTransition = { motion?.homeExit() ?: (fadeOut(tween(180)) + scaleOut(spring(stiffness = Spring.StiffnessMediumLow), targetScale = 0.96f)) },
                    popEnterTransition = {
                        motion?.homeEnter() ?: (fadeIn(tween(220)) + scaleIn(spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow), initialScale = 0.96f))
                    },
                ) {
                    CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                        LauncherHomeScreen(
                            homePresses = homePresses,
                            folderRequest = folderRequest,
                            onFolderRequestHandled = { folderRequest = null },
                            onOpenChat = { prompt -> navController.navigate(ChatRoute(prompt)) { launchSingleTop = true } },
                            onOpenSettings = { navController.navigate(SettingsRoute()) { launchSingleTop = true } },
                            onOpenPlanner = { navController.navigate(PlannerRoute()) { launchSingleTop = true } },
                            onOpenTodos = { navController.navigate(PlannerRoute(PlannerTab.TODOS.name)) { launchSingleTop = true } },
                            onOpenSystemInfo = openSystemInfo,
                            onOpenAndroidLab = openAndroidLab,
                            onInspectApp = inspectApp,
                            chatRequest = chatRequest,
                            onChatRequestHandled = { chatRequest = null },
                            onOpenModelSetup = { navController.navigate(ModelSetupRoute()) },
                            onOpenPlannerTab = { tab -> navController.navigate(PlannerRoute(tab.name)) { launchSingleTop = true } },
                            onOpenSearch = if (BuildConfig.UNIVERSAL_SEARCH) {
                                { query -> navController.navigate(SearchRoute(query)) { launchSingleTop = true } }
                            } else {
                                null
                            },
                            onOpenFeatureHub = openFeatureHub,
                            onOpenDayRoutine = openDayRoutine,
                            onOpenDrawerStyle = openDrawerStyle,
                            onOpenThemeStudio = if (BuildConfig.THEME_STUDIO) {
                                { navController.navigate(ThemeStudioRoute) { launchSingleTop = true } }
                            } else {
                                null
                            },
                            onOpenClockStyle = {
                                val route: Any = if (BuildConfig.CLOCK_STUDIO) ClockStudioRoute() else SettingsRoute(SettingsSection.APPEARANCE.name)
                                navController.navigate(route) { launchSingleTop = true }
                            },
                            onOpenClockStudio = if (BuildConfig.CLOCK_STUDIO) {
                                { navController.navigate(ClockStudioRoute()) { launchSingleTop = true } }
                            } else {
                                null
                            },
                            onOpenWallpaperStudio = if (BuildConfig.WALLPAPER_STUDIO) {
                                { navController.navigate(WallpaperStudioRoute) { launchSingleTop = true } }
                            } else {
                                null
                            },
                            onOpenPersonalizationStudio = openPersonalization,
                            onOpenPrivateSpaceScreen = openPrivateSpace,
                            onOpenModelLab = if (BuildConfig.AI_CORE) {
                                { navController.navigate(ModelLabRoute) { launchSingleTop = true } }
                            } else {
                                null
                            },
                        )
                    }
                }

                composable<ChatRoute>(
                    enterTransition = { motion?.screenEnter(slide = false) ?: fadeIn(tween(200)) },
                    exitTransition = { motion?.screenExit(slide = false) ?: fadeOut(tween(160)) },
                    popEnterTransition = { motion?.screenEnter(slide = false) ?: fadeIn(tween(200)) },
                    popExitTransition = { motion?.screenExit(slide = false) ?: fadeOut(tween(200)) },
                ) {
                    CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                        AiChatScreen(
                            onBack = { navController.popBackStack() },
                            onOpenModelSetup = { navController.navigate(ModelSetupRoute()) },
                            onOpenPlanner = { tab -> navController.navigate(PlannerRoute(tab.name)) { launchSingleTop = true } },
                            onOpenDayRoutine = openDayRoutine,
                            onOpenSystemInfo = openSystemInfo,
                        )
                    }
                }

                screen<SettingsRoute>(
                    enterTransition = slideFromEnd,
                    popExitTransition = slideToEnd,
                ) { entry ->
                    val section = entry.toRoute<SettingsRoute>().section
                    SettingsScreen(
                        initialSection = SettingsSection.entries.firstOrNull { it.name == section },
                        onBack = { navController.popBackStack() },
                        onOpenModelSetup = { navController.navigate(ModelSetupRoute()) },
                        onOpenPrivacyPolicy = { navController.navigate(PrivacyPolicyRoute) { launchSingleTop = true } },
                        onOpenLicenses = { navController.navigate(LicensesRoute) { launchSingleTop = true } },
                        onOpenCalendars = if (BuildConfig.MORE_CALENDARS) {
                            { navController.navigate(CalendarsRoute) { launchSingleTop = true } }
                        } else {
                            null
                        },
                        onOpenAndroidLab = openAndroidLab,
                        onOpenRoutines = if (BuildConfig.SMART_ROUTINES) {
                            { navController.navigate(RoutinesRoute) { launchSingleTop = true } }
                        } else {
                            null
                        },
                        onOpenModelLab = if (BuildConfig.AI_CORE) {
                            { navController.navigate(ModelLabRoute) { launchSingleTop = true } }
                        } else {
                            null
                        },
                        onOpenPrivacyData = if (BuildConfig.USER_PROFILE) {
                            { navController.navigate(PrivacyDataRoute) { launchSingleTop = true } }
                        } else {
                            null
                        },
                        onOpenProfile = if (BuildConfig.USER_PROFILE) {
                            { navController.navigate(ProfileRoute) { launchSingleTop = true } }
                        } else {
                            null
                        },
                        onOpenFeatureHub = openFeatureHub,
                        onOpenThemeStudio = if (BuildConfig.THEME_STUDIO) {
                            { navController.navigate(ThemeStudioRoute) { launchSingleTop = true } }
                        } else {
                            null
                        },
                        onOpenDrawerStyle = openDrawerStyle,
                        onOpenSystemInfo = openSystemInfo,
                        onOpenDayRoutine = openDayRoutine,
                        onOpenClockStudio = if (BuildConfig.CLOCK_STUDIO || BuildConfig.BATTERY_STUDIO) {
                            { tab -> navController.navigate(ClockStudioRoute(tab.name)) { launchSingleTop = true } }
                        } else {
                            null
                        },
                        onOpenWallpaperStudio = if (BuildConfig.WALLPAPER_STUDIO) {
                            { navController.navigate(WallpaperStudioRoute) { launchSingleTop = true } }
                        } else {
                            null
                        },
                        onOpenPersonalizationStudio = openPersonalization,
                        onOpenPrivateSpace = openPrivateSpace,
                    )
                }

                if (BuildConfig.PRIVATE_FILES || BuildConfig.APP_CLONES) {
                    screen<PrivateSpaceRoute>(enterTransition = slideFromEnd, popExitTransition = slideToEnd) {
                        PrivateSpaceScreen(onBack = { navController.popBackStack() })
                    }
                }

                if (BuildConfig.DRAWER_STYLES) {
                    screen<DrawerStyleRoute>(enterTransition = slideFromEnd, popExitTransition = slideToEnd) {
                        DrawerStyleScreen(onBack = { navController.popBackStack() })
                    }
                }

                if (BuildConfig.CLOCK_STUDIO || BuildConfig.BATTERY_STUDIO) {
                    // A plain screen, see-through: the preview sits on the real wallpaper.
                    composable<ClockStudioRoute>(enterTransition = slideFromEnd, popExitTransition = slideToEnd) { entry ->
                        ClockStudioScreen(
                            initialTab = StudioTab.fromName(entry.toRoute<ClockStudioRoute>().tab),
                            onBack = { navController.popBackStack() },
                        )
                    }
                }

                if (BuildConfig.WALLPAPER_STUDIO) {
                    screen<WallpaperStudioRoute>(enterTransition = slideFromEnd, popExitTransition = slideToEnd) {
                        WallpaperStudioScreen(onBack = { navController.popBackStack() })
                    }
                }

                if (BuildConfig.PERSONALIZATION_STUDIO) {
                    screen<PersonalizationStudioRoute>(enterTransition = slideFromEnd, popExitTransition = slideToEnd) {
                        PersonalizationStudioScreen(
                            onBack = { navController.popBackStack() },
                            onOpen = { link ->
                                val route: Any = when (link) {
                                    PersonalLink.THEME_STUDIO -> ThemeStudioRoute
                                    PersonalLink.WALLPAPER_STUDIO -> WallpaperStudioRoute
                                    PersonalLink.APPEARANCE_SETTINGS, PersonalLink.MOTION_SETTINGS -> SettingsRoute(SettingsSection.APPEARANCE.name)
                                    PersonalLink.HOME_SETTINGS -> SettingsRoute(SettingsSection.HOME.name)
                                    PersonalLink.DRAWER_STYLE -> DrawerStyleRoute.takeIf { BuildConfig.DRAWER_STYLES } ?: SettingsRoute(SettingsSection.DRAWER.name)
                                    PersonalLink.GESTURES -> SettingsRoute(SettingsSection.GESTURES.name)
                                    PersonalLink.CLOCK_STUDIO -> ClockStudioRoute()
                                    PersonalLink.BATTERY_STUDIO -> ClockStudioRoute(StudioTab.BATTERY.name)
                                    PersonalLink.ASSISTANT -> SettingsRoute(SettingsSection.ASSISTANT.name)
                                    PersonalLink.MODEL_LAB -> ModelLabRoute
                                    PersonalLink.BACKUP -> ProfileRoute
                                }
                                navController.navigate(route) { launchSingleTop = true }
                            },
                        )
                    }
                }

                if (BuildConfig.THEME_STUDIO) {
                    screen<ThemeStudioRoute>(enterTransition = slideFromEnd, popExitTransition = slideToEnd) {
                        ThemeStudioScreen(onBack = { navController.popBackStack() })
                    }
                }

                screen<CalendarsRoute>(enterTransition = slideFromEnd, popExitTransition = slideToEnd) {
                    CalendarsScreen(onBack = { navController.popBackStack() })
                }

                screen<SystemInfoRoute>(enterTransition = slideFromEnd, popExitTransition = slideToEnd) {
                    SystemInfoScreen(onBack = { navController.popBackStack() })
                }

                if (BuildConfig.DEVELOPER_MODE) {
                    screen<AndroidLabRoute>(enterTransition = slideFromEnd, popExitTransition = slideToEnd) {
                        AndroidLabScreen(
                            onBack = { navController.popBackStack() },
                            onOpen = { page ->
                                val route: Any = when (page) {
                                    LabPage.SYSTEM -> LabSystemRoute
                                    LabPage.APPS -> LabAppsRoute
                                    LabPage.LOGS -> LabLogsRoute
                                    LabPage.ENVIRONMENT -> LabEnvironmentRoute
                                    LabPage.MODEL -> ModelLabRoute
                                    LabPage.INFERENCE -> InferenceMonitorRoute
                                }
                                navController.navigate(route) { launchSingleTop = true }
                            },
                        )
                    }
                    screen<LabSystemRoute>(enterTransition = slideFromEnd, popExitTransition = slideToEnd) {
                        SystemExplorerScreen(onBack = { navController.popBackStack() })
                    }
                    screen<LabAppsRoute>(enterTransition = slideFromEnd, popExitTransition = slideToEnd) {
                        AppListScreen(onBack = { navController.popBackStack() }, onOpenApp = { navController.navigate(LabAppRoute(it)) })
                    }
                    screen<LabAppRoute>(enterTransition = slideFromEnd, popExitTransition = slideToEnd) { entry ->
                        AppInspectorScreen(packageName = entry.toRoute<LabAppRoute>().packageName, onBack = { navController.popBackStack() })
                    }
                    screen<LabLogsRoute>(enterTransition = slideFromEnd, popExitTransition = slideToEnd) {
                        LogCenterScreen(onBack = { navController.popBackStack() })
                    }
                    screen<LabEnvironmentRoute>(enterTransition = slideFromEnd, popExitTransition = slideToEnd) {
                        EnvironmentScreen(onBack = { navController.popBackStack() })
                    }
                }

                if (BuildConfig.UNIVERSAL_SEARCH) {
                    screen<SearchRoute>(enterTransition = slideFromEnd, popExitTransition = slideToEnd) { entry ->
                        SearchScreen(
                            initialQuery = entry.toRoute<SearchRoute>().query,
                            onBack = { navController.popBackStack() },
                            onDestination = { destination ->
                                val route: Any = when (destination) {
                                    is SearchDestination.Chat -> ChatRoute(destination.prompt)
                                    SearchDestination.Planner -> PlannerRoute()
                                    SearchDestination.Todos -> PlannerRoute(PlannerTab.TODOS.name)
                                    is SearchDestination.LauncherPage -> when (destination.page) {
                                        LauncherSettingsIndex.ROUTINES -> RoutinesRoute.takeIf { BuildConfig.SMART_ROUTINES } ?: SettingsRoute()
                                        LauncherSettingsIndex.MODEL_LAB -> ModelLabRoute.takeIf { BuildConfig.AI_CORE } ?: SettingsRoute()
                                        LauncherSettingsIndex.MODEL -> ModelSetupRoute()
                                        LauncherSettingsIndex.SYSTEM_INFO -> SystemInfoRoute.takeIf { BuildConfig.SYSTEM_INFO } ?: SettingsRoute()
                                        LauncherSettingsIndex.ANDROID_LAB -> AndroidLabRoute.takeIf { BuildConfig.DEVELOPER_MODE } ?: SettingsRoute()
                                        LauncherSettingsIndex.PLANNER -> PlannerRoute()
                                        LauncherSettingsIndex.PROFILE -> ProfileRoute.takeIf { BuildConfig.USER_PROFILE } ?: SettingsRoute()
                                        LauncherSettingsIndex.PRIVACY_DATA -> PrivacyDataRoute.takeIf { BuildConfig.USER_PROFILE } ?: SettingsRoute()
                                        LauncherSettingsIndex.FEATURE_HUB -> FeatureHubRoute.takeIf { BuildConfig.TECH_UI } ?: SettingsRoute()
                                        LauncherSettingsIndex.DAY_ROUTINE -> DayRoutineRoute().takeIf { BuildConfig.DAILY_ROUTINE } ?: PlannerRoute()
                                        LauncherSettingsIndex.THEME_STUDIO -> ThemeStudioRoute.takeIf { BuildConfig.THEME_STUDIO } ?: SettingsRoute()
                                        LauncherSettingsIndex.DRAWER_STYLE -> DrawerStyleRoute.takeIf { BuildConfig.DRAWER_STYLES } ?: SettingsRoute()
                                        LauncherSettingsIndex.CLOCK_STUDIO -> ClockStudioRoute().takeIf { BuildConfig.CLOCK_STUDIO } ?: SettingsRoute()
                                        LauncherSettingsIndex.BATTERY_STUDIO -> ClockStudioRoute(StudioTab.BATTERY.name).takeIf { BuildConfig.BATTERY_STUDIO } ?: SettingsRoute()
                                        LauncherSettingsIndex.WALLPAPER_STUDIO -> WallpaperStudioRoute.takeIf { BuildConfig.WALLPAPER_STUDIO } ?: SettingsRoute()
                                        LauncherSettingsIndex.PERSONALIZATION_STUDIO -> PersonalizationStudioRoute.takeIf { BuildConfig.PERSONALIZATION_STUDIO } ?: SettingsRoute()
                                        else -> SettingsRoute()
                                    }
                                }
                                navController.navigate(route) { launchSingleTop = true }
                            },
                        )
                    }
                }

                if (BuildConfig.TECH_UI) {
                    screen<FeatureHubRoute>(enterTransition = slideFromEnd, popExitTransition = slideToEnd) {
                        FeatureHubScreen(
                            onBack = { navController.popBackStack() },
                            onOpen = { destination ->
                                val route: Any? = when (destination) {
                                    FeatureDestination.SETTINGS, FeatureDestination.HOME_LAYOUT -> SettingsRoute()
                                    FeatureDestination.CHAT -> ChatRoute()
                                    FeatureDestination.PLANNER -> PlannerRoute()
                                    FeatureDestination.CALENDARS -> CalendarsRoute.takeIf { BuildConfig.MORE_CALENDARS }
                                    FeatureDestination.SEARCH -> SearchRoute().takeIf { BuildConfig.UNIVERSAL_SEARCH }
                                    FeatureDestination.ROUTINES -> RoutinesRoute.takeIf { BuildConfig.SMART_ROUTINES }
                                    FeatureDestination.MODEL_LAB -> ModelLabRoute.takeIf { BuildConfig.AI_CORE }
                                    FeatureDestination.SYSTEM_INFO -> SystemInfoRoute.takeIf { BuildConfig.SYSTEM_INFO }
                                    FeatureDestination.ANDROID_LAB -> AndroidLabRoute.takeIf { BuildConfig.DEVELOPER_MODE }
                                    FeatureDestination.PROFILE -> ProfileRoute.takeIf { BuildConfig.USER_PROFILE }
                                    FeatureDestination.PRIVACY_DATA -> PrivacyDataRoute.takeIf { BuildConfig.USER_PROFILE }
                                    FeatureDestination.QUICK_CONTROLS -> null
                                    FeatureDestination.DAY_ROUTINE -> DayRoutineRoute().takeIf { BuildConfig.DAILY_ROUTINE }
                                    FeatureDestination.THEME_STUDIO -> ThemeStudioRoute.takeIf { BuildConfig.THEME_STUDIO }
                                    FeatureDestination.DRAWER_STYLE -> DrawerStyleRoute.takeIf { BuildConfig.DRAWER_STYLES }
                                    FeatureDestination.CLOCK_STUDIO -> ClockStudioRoute().takeIf { BuildConfig.CLOCK_STUDIO }
                                    FeatureDestination.BATTERY_STUDIO -> ClockStudioRoute(StudioTab.BATTERY.name).takeIf { BuildConfig.BATTERY_STUDIO }
                                    FeatureDestination.WALLPAPER_STUDIO -> WallpaperStudioRoute.takeIf { BuildConfig.WALLPAPER_STUDIO }
                                    FeatureDestination.PERSONALIZATION_STUDIO -> PersonalizationStudioRoute.takeIf { BuildConfig.PERSONALIZATION_STUDIO }
                                }
                                route?.let { navController.navigate(it) { launchSingleTop = true } }
                            },
                        )
                    }
                }

                if (BuildConfig.USER_PROFILE) {
                    screen<ProfileRoute>(enterTransition = slideFromEnd, popExitTransition = slideToEnd) {
                        ProfileScreen(onBack = { navController.popBackStack() })
                    }
                    screen<PrivacyDataRoute>(enterTransition = slideFromEnd, popExitTransition = slideToEnd) {
                        PrivacyDataScreen(
                            onBack = { navController.popBackStack() },
                            onOpenProfile = { navController.navigate(ProfileRoute) { launchSingleTop = true } },
                            onOpenLogs = if (BuildConfig.DEVELOPER_MODE) {
                                { navController.navigate(LabLogsRoute) { launchSingleTop = true } }
                            } else {
                                null
                            },
                        )
                    }
                }

                if (BuildConfig.SMART_ROUTINES) {
                    screen<RoutinesRoute>(enterTransition = slideFromEnd, popExitTransition = slideToEnd) {
                        RoutinesScreen(onBack = { navController.popBackStack() })
                    }
                }

                if (BuildConfig.AI_CORE) {
                    screen<ModelLabRoute>(enterTransition = slideFromEnd, popExitTransition = slideToEnd) {
                        ModelLabScreen(
                            onBack = { navController.popBackStack() },
                            onOpenMonitor = { navController.navigate(InferenceMonitorRoute) { launchSingleTop = true } },
                        )
                    }
                    screen<InferenceMonitorRoute>(enterTransition = slideFromEnd, popExitTransition = slideToEnd) {
                        InferenceMonitorScreen(onBack = { navController.popBackStack() })
                    }
                }

                screen<PrivacyPolicyRoute>(enterTransition = slideFromEnd, popExitTransition = slideToEnd) {
                    PrivacyPolicyScreen(onBack = { navController.popBackStack() })
                }

                screen<LicensesRoute>(enterTransition = slideFromEnd, popExitTransition = slideToEnd) {
                    LicensesScreen(onBack = { navController.popBackStack() })
                }

                screen<PlannerRoute>(
                    enterTransition = slideFromEnd,
                    popExitTransition = slideToEnd,
                ) { entry ->
                    val route = entry.toRoute<PlannerRoute>()
                    PlannerScreen(
                        initialTab = PlannerTab.entries.firstOrNull { it.name == route.tab } ?: PlannerTab.PLAN,
                        onBack = { navController.popBackStack() },
                        onAskAssistant = { prompt -> openAssistant(prompt) },
                        onOpenDayRoutine = openDayRoutine,
                    )
                }

                if (BuildConfig.DAILY_ROUTINE) {
                    screen<DayRoutineRoute>(enterTransition = slideFromEnd, popExitTransition = slideToEnd) { entry ->
                        DayRoutineScreen(
                            initialTab = DayRoutineTab.entries.firstOrNull { it.name == entry.toRoute<DayRoutineRoute>().tab } ?: DayRoutineTab.TODAY,
                            onBack = { navController.popBackStack() },
                        )
                    }
                }
            }
        }
    }
}

/**
 * THEME_PRESETS_2 / TEXTURES (1.25): a launcher screen, with the theme's gradient and texture
 * behind it ([ScreenBackdrop]); without either it is a plain [composable].
 */
private inline fun <reified T : Any> NavGraphBuilder.screen(
    noinline enterTransition: (AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition?)? = null,
    noinline exitTransition: (AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition?)? = null,
    noinline popEnterTransition: (AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition?)? = enterTransition,
    noinline popExitTransition: (AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition?)? = exitTransition,
    noinline content: @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit,
) {
    composable<T>(
        enterTransition = enterTransition,
        exitTransition = exitTransition,
        popEnterTransition = popEnterTransition,
        popExitTransition = popExitTransition,
    ) { entry ->
        val scope = this
        ScreenBackdrop { scope.content(entry) }
    }
}

private val slideSpring = spring(
    dampingRatio = Spring.DampingRatioLowBouncy,
    stiffness = Spring.StiffnessMediumLow,
    visibilityThreshold = IntOffset.VisibilityThreshold,
)

/** 1.21 and before (MOTION_SYSTEM off): a slight bounce as a screen slides in. */
private fun legacySlideFromEnd(): EnterTransition = slideInHorizontally(slideSpring) { it } + fadeIn(tween(200))

private fun legacySlideToEnd(): ExitTransition =
    slideOutHorizontally(spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntOffset.VisibilityThreshold)) { it } + fadeOut(tween(200))
