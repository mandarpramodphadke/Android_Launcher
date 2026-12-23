package com.ailauncher.presentation.settings

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeveloperMode
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ailauncher.BuildConfig
import com.ailauncher.data.system.LockMethod
import com.ailauncher.domain.model.DrawerTab
import com.ailauncher.domain.model.EngineState
import com.ailauncher.domain.model.FileAccessLevel
import com.ailauncher.domain.model.GestureAction
import com.ailauncher.domain.model.HomeGesture
import com.ailauncher.domain.model.HomeTextColor
import com.ailauncher.domain.model.IconStyle
import com.ailauncher.domain.model.LauncherSettings
import com.ailauncher.domain.model.ModelConfig
import com.ailauncher.domain.model.ModelFileState
import com.ailauncher.domain.model.SearchFolder
import com.ailauncher.domain.model.ThemeMode
import com.ailauncher.domain.model.actionFor
import com.ailauncher.domain.model.withGesture
import com.ailauncher.domain.system.ThermalAdvice
import com.ailauncher.domain.ui.SettingsCatalog
import com.ailauncher.domain.ui.SettingsSection
import com.ailauncher.domain.util.bestEffort
import com.ailauncher.presentation.components.AccessibilityDisclosure
import com.ailauncher.presentation.components.AppIcon
import com.ailauncher.presentation.components.AppListItem
import com.ailauncher.presentation.components.Hairline
import com.ailauncher.presentation.components.LauncherCard
import com.ailauncher.presentation.components.LauncherTextField
import com.ailauncher.presentation.components.NoPadding
import com.ailauncher.presentation.components.NotificationDigestDisclosure
import com.ailauncher.presentation.components.OnResume
import com.ailauncher.presentation.components.PassphraseDialog
import com.ailauncher.presentation.components.SectionHeading
import com.ailauncher.presentation.components.SpecialAccess
import com.ailauncher.presentation.components.ThemedSystemBarIcons
import com.ailauncher.presentation.components.findActivity
import com.ailauncher.presentation.components.formatBytes
import com.ailauncher.presentation.drawer.PrivateSpaceAuth
import com.ailauncher.presentation.drawer.authenticatePrivateSpace
import com.ailauncher.presentation.quick.QuickControlsSheet
import com.ailauncher.presentation.spaces.PhoneSpaceSheet
import java.time.LocalDate

private enum class BackupFlow { EXPORT, IMPORT }

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenModelSetup: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit = {},
    onOpenLicenses: () -> Unit = {},
    /** Calendars the assistant reads (full version until it reaches Google Play). */
    onOpenCalendars: (() -> Unit)? = null,
    /** DEVELOPER_MODE: Android Lab (null when this build doesn't have it). */
    onOpenAndroidLab: (() -> Unit)? = null,
    /** AI_CORE: Model Lab (null when this build doesn't have it). */
    onOpenModelLab: (() -> Unit)? = null,
    /** SMART_ROUTINES: Smart Routines (null when this build doesn't have it). */
    onOpenRoutines: (() -> Unit)? = null,
    /** USER_PROFILE: Privacy & data and the user profile (null when this build doesn't have them). */
    onOpenPrivacyData: (() -> Unit)? = null,
    onOpenProfile: (() -> Unit)? = null,
    /** TECH_UI: the Feature Hub (null when this build doesn't have it). */
    onOpenFeatureHub: (() -> Unit)? = null,
    /** THEME_STUDIO: the theme editor (null when this build doesn't have it). */
    onOpenThemeStudio: (() -> Unit)? = null,
    /** DRAWER_STYLES: the drawer style page. */
    onOpenDrawerStyle: (() -> Unit)? = null,
    /** CLOCK_STUDIO / BATTERY_STUDIO: the Clock and Battery Studio, on one of its pages. */
    onOpenClockStudio: ((StudioTab) -> Unit)? = null,
    /** WALLPAPER_STUDIO (1.28): the Wallpaper Studio (null when this build doesn't have it). */
    onOpenWallpaperStudio: (() -> Unit)? = null,
    /** PERSONALIZATION_STUDIO (1.29): the Personalization Studio (null when this build doesn't have it). */
    onOpenPersonalizationStudio: (() -> Unit)? = null,
    /** SETTINGS_SECTIONS: System info and the daily routine (null when this build doesn't have them). */
    onOpenSystemInfo: (() -> Unit)? = null,
    onOpenDayRoutine: (() -> Unit)? = null,
    /** SETTINGS_SECTIONS: the section to open first (null: the list of sections). */
    initialSection: SettingsSection? = null,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    var showHidden by remember { mutableStateOf(false) }
    var showPhoneSpace by remember { mutableStateOf(false) }
    var hiddenUnprotected by remember { mutableStateOf(false) }
    var showDigestDisclosure by remember { mutableStateOf(false) }
    var showSearchFolders by remember { mutableStateOf(false) }
    var showAccessibilityDisclosure by remember { mutableStateOf(false) }
    var passphraseFor by remember { mutableStateOf<BackupFlow?>(null) }
    var showQuickControls by remember { mutableStateOf(false) }
    var pendingUri by remember { mutableStateOf<android.net.Uri?>(null) }

    ThemedSystemBarIcons()
    val iconPacks by viewModel.iconPacks.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    var showMemories by remember { mutableStateOf(false) }
    val gestureApps by viewModel.gestureApps.collectAsStateWithLifecycle()
    val digestApps by viewModel.digestApps.collectAsStateWithLifecycle()
    var showDigestApps by remember { mutableStateOf(false) }
    var pickingAppFor by remember { mutableStateOf<HomeGesture?>(null) }
    OnResume {
        viewModel.refreshSystemStatus()
        viewModel.refreshIconPacks()
    }
    LaunchedEffect(viewModel) { viewModel.messages.collect { snackbar.showSnackbar(it) } }

    val roleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { viewModel.refreshSystemStatus() }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { viewModel.refreshSystemStatus() }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let { viewModel.addSearchFolder(it.toString()) }
    }
    val openPrivateSpace = {
        authenticatePrivateSpace(context.findActivity() ?: context) { result ->
            when (result) {
                PrivateSpaceAuth.Granted -> { hiddenUnprotected = false; showHidden = true }
                PrivateSpaceAuth.NoScreenLock -> { hiddenUnprotected = true; showHidden = true }
                is PrivateSpaceAuth.Failed -> viewModel.showMessage(result.message)
            }
        }
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            pendingUri = uri
            passphraseFor = BackupFlow.EXPORT
        }
    }
    val memoryExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let(viewModel::exportMemories)
    }
    val memoryImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::importMemories)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            pendingUri = uri
            passphraseFor = BackupFlow.IMPORT
        }
    }

    // Every setting this page can draw, by SettingsCatalog id. The single page of 1.21 and before
    // (SETTINGS_SECTIONS off) draws them in its own order; the sectioned page by section and in search.
    val blocks = SettingBlocks()
    blocks.add("default_launcher") {
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (state.system.isDefaultLauncher) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.primaryContainer,
                ),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Home, null)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(if (state.system.isDefaultLauncher) "AI Launcher is your home app" else "Make AI Launcher your home app", style = MaterialTheme.typography.titleSmall)
                        Text("Used when you press the Home button.", style = MaterialTheme.typography.bodySmall)
                    }
                    if (!state.system.isDefaultLauncher) {
                        Button(onClick = { bestEffort { roleLauncher.launch(viewModel.defaultLauncherIntent()) } }) { Text("Set default") }
                    } else {
                        TextButton(onClick = { bestEffort { roleLauncher.launch(viewModel.homeSettingsIntent()) } }) { Text("Change") }
                    }
                }
            }
        }
    }
    onOpenFeatureHub?.let { open ->
        blocks.add("feature_hub") { item { ActionSetting("Feature Hub", "Everything AI Launcher can do, and where to find it", onClick = open) } }
    }

    // Appearance
    blocks.add("theme") {
        item {
            ThemePicker(selected = state.settings.appTheme, mode = state.settings.themeMode) { theme ->
                viewModel.updateSettings { it.copy(appTheme = theme) }
            }
        }
    }
    onOpenPersonalizationStudio?.let { open ->
        if (BuildConfig.PERSONALIZATION_STUDIO) {
            blocks.add("personalization_studio") {
                item(key = "personalization-studio") {
                    ActionSetting(
                        "Personalization Studio",
                        "Everything about how the launcher looks and behaves in one place: reset a part, undo a recent change, save and switch looks",
                    ) { open() }
                }
            }
        }
    }
    onOpenThemeStudio?.let { open ->
        blocks.add("theme_studio") {
            item(key = "theme-studio") {
                ActionSetting("Theme editor", "Presets, your own accents, background, cards, corners, type, icons, motion and density, with a live preview", open)
            }
        }
        if (BuildConfig.THEME_PRESETS_2 || BuildConfig.TEXTURES) {
            blocks.add("theme_backdrop") {
                item(key = "theme-backdrop") {
                    ActionSetting(
                        "Gradient, texture and contrast",
                        listOfNotNull(
                            "Seven new presets such as Aurora and Midnight Neon".takeIf { BuildConfig.THEME_PRESETS_2 },
                            "a gradient of your accents".takeIf { BuildConfig.THEME_PRESETS_2 },
                            "eleven textures".takeIf { BuildConfig.TEXTURES },
                            "high contrast".takeIf { BuildConfig.THEME_PRESETS_2 },
                        ).joinToString(", ") + ", in the theme editor",
                        open,
                    )
                }
            }
        }
    }
    blocks.add("theme_mode") {
        item {
            val darkOnly = !state.settings.appTheme.supportsLight
            SegmentedSetting(
                title = "Light or dark",
                subtitle = when {
                    darkOnly -> "${themeLabel(state.settings.appTheme)} is always dark"
                    state.settings.appTheme.darkByDefault -> "${themeLabel(state.settings.appTheme)} stays dark with System; choose Light for its light version"
                    else -> null
                },
                options = listOf(ThemeMode.SYSTEM to "System", ThemeMode.LIGHT to "Light", ThemeMode.DARK to "Dark"),
                selected = state.settings.themeMode,
                enabled = !darkOnly,
                onSelect = { mode -> viewModel.updateSettings { it.copy(themeMode = mode) } },
            )
        }
    }
    blocks.add("minimal_mode") {
        item {
            SwitchSetting("Minimal mode", "Text-only home screen and app drawer, no icons", state.settings.minimalMode) { on ->
                viewModel.updateSettings { it.copy(minimalMode = on) }
            }
        }
    }
    if (!state.settings.minimalMode) {
        blocks.add("icon_style") {
            item {
                SegmentedSetting(
                    title = "App icons",
                    subtitle = if (state.settings.iconStyle == IconStyle.THEMED && Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                        "Themed icons need Android 13, so icons are shown in greyscale"
                    } else {
                        "Themed icons take your theme's colours (apps without one are shown in greyscale)"
                    },
                    options = listOf(IconStyle.ORIGINAL to "Original", IconStyle.THEMED to "Themed", IconStyle.GRAYSCALE to "Greyscale"),
                    selected = state.settings.iconStyle,
                    onSelect = { style -> viewModel.updateSettings { it.copy(iconStyle = style) } },
                )
            }
        }
    }
    blocks.add("home_text") {
        item {
            SegmentedSetting(
                title = "Home screen text",
                subtitle = "Auto picks light or dark text to suit your wallpaper",
                options = listOf(HomeTextColor.AUTO to "Auto", HomeTextColor.LIGHT to "Light", HomeTextColor.DARK to "Dark"),
                selected = state.settings.homeTextColor,
                onSelect = { color -> viewModel.updateSettings { it.copy(homeTextColor = color) } },
            )
        }
    }
    blocks.add("text_shade") {
        item {
            SwitchSetting("Text shade", "Soft gradient behind home screen text, for busy wallpapers", state.settings.homeTextShade) { on ->
                viewModel.updateSettings { it.copy(homeTextShade = on) }
            }
        }
    }
    blocks.add("clock_format") {
        item {
            SegmentedSetting(
                title = "Clock",
                options = listOf<Pair<Boolean?, String>>(null to "System", false to "12-hour", true to "24-hour"),
                selected = state.settings.use24HourClock,
                onSelect = { value -> viewModel.updateSettings { it.copy(use24HourClock = value) } },
            )
        }
    }
    if (!state.settings.minimalMode) {
        blocks.add("home_columns") {
            item {
                SegmentedSetting(
                    title = "Home screen columns",
                    options = (4..5).map { it to it.toString() },
                    selected = state.settings.homeGridColumns,
                    onSelect = { columns -> viewModel.updateSettings { it.copy(homeGridColumns = columns) } },
                )
            }
        }
        if (!BuildConfig.DRAWER_STYLES) {
            blocks.add("drawer_columns") {
                item {
                    SegmentedSetting(
                        title = "App drawer columns",
                        options = (4..5).map { it to it.toString() },
                        selected = state.settings.gridColumns,
                        onSelect = { columns -> viewModel.updateSettings { it.copy(gridColumns = columns) } },
                    )
                }
            }
        }
    }
    if (BuildConfig.ICON_CUSTOMIZATION || BuildConfig.CLOCK_STYLES || BuildConfig.BLUR_EFFECTS) {
        blocks.add("looks") {
            looksSettings(
                settings = state.settings,
                iconPacks = iconPacks,
                onUpdate = viewModel::updateSettings,
                onFindIconPacks = {
                    val search = Intent(Intent.ACTION_VIEW, "market://search?q=icon%20pack&c=apps".toUri())
                    if (runCatching { context.startActivity(search) }.isFailure) {
                        bestEffort { context.startActivity(Intent(Intent.ACTION_VIEW, "https://play.google.com/store/search?q=icon%20pack&c=apps".toUri())) }
                    }
                },
            )
        }
    }
    onOpenClockStudio?.let { open ->
        if (BuildConfig.CLOCK_STUDIO) {
            blocks.add("clock_studio") {
                item(key = "clock-studio") {
                    ActionSetting(
                        "Clock Studio",
                        "Digital, analog, flip and creative faces; size, weight, position, colour, background, seconds and a second time zone, with a live preview",
                    ) { open(StudioTab.CLOCK) }
                }
            }
        }
        if (BuildConfig.BATTERY_STUDIO) {
            blocks.add("battery_studio") {
                item(key = "battery-studio") {
                    ActionSetting(
                        "Battery Studio",
                        "The Battery widget as a ring, bar, percentage, upright battery, compact icon or dashboard, with your colours and low levels",
                    ) { open(StudioTab.BATTERY) }
                }
            }
        }
    }
    onOpenWallpaperStudio?.let { open ->
        if (BuildConfig.WALLPAPER_STUDIO) {
            blocks.add("wallpaper_studio") {
                item(key = "wallpaper-studio") {
                    ActionSetting(
                        "Wallpaper Studio",
                        "Pick a photo, place and adjust it, add lock-screen text and set it on the home screen, the lock screen or both",
                    ) { open() }
                }
            }
        }
    }
    if (BuildConfig.MOTION_ENGINE) {
        blocks.add("motion") { motionSettings(state.settings, onUpdate = viewModel::updateSettings) }
    }
    if (BuildConfig.DOCK_AND_GRID && !state.settings.minimalMode) {
        blocks.add("dock_grid") { dockAndGridSettings(state.settings, onUpdate = viewModel::updateSettings) }
    }

    // Home screen and gestures
    if (BuildConfig.TECH_UI) {
        blocks.add("home_layout") { homeLayoutSettings(state.settings, viewModel::updateSettings, onOpenQuickControls = { showQuickControls = true }) }
    }
    val lockChosen = if (BuildConfig.CUSTOM_GESTURES) {
        HomeGesture.entries.any { state.settings.actionFor(it) == GestureAction.LOCK }
    } else {
        state.settings.doubleTapToLock
    }
    blocks.add("gestures") {
        if (BuildConfig.CUSTOM_GESTURES) {
            gestureSettings(
                settings = state.settings,
                apps = gestureApps,
                systemInfoAvailable = BuildConfig.SYSTEM_INFO,
                onUpdate = viewModel::updateSettings,
                onPickApp = { pickingAppFor = it },
            )
        } else {
            item {
                val lockStatus = when (state.system.lockMethod) {
                    LockMethod.ACCESSIBILITY -> "Using the accessibility service (keeps fingerprint unlock)"
                    LockMethod.DEVICE_ADMIN -> "Using device admin"
                    LockMethod.NONE -> "Tap to set up: needs the accessibility service or device admin"
                }
                SwitchSetting("Double-tap to lock", lockStatus, state.settings.doubleTapToLock) { on ->
                    viewModel.updateSettings { it.copy(doubleTapToLock = on) }
                }
            }
        }
        if (state.system.lockMethod == LockMethod.NONE && lockChosen) {
            item {
                Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { showAccessibilityDisclosure = true }) { Text("Accessibility") }
                    OutlinedButton(onClick = { bestEffort { roleLauncher.launch(viewModel.deviceAdminIntent()) } }) { Text("Device admin") }
                }
            }
        }
        if (!BuildConfig.CUSTOM_GESTURES) {
            item {
                SwitchSetting("Swipe down for notifications", null, state.settings.swipeDownForNotifications) { on ->
                    viewModel.updateSettings { it.copy(swipeDownForNotifications = on) }
                }
            }
        }
    }
    blocks.add("command_bar") {
        item {
            SwitchSetting("AI command bar", "Ask the assistant or search apps from the home screen", state.settings.showAiCommandBar) { on ->
                viewModel.updateSettings { it.copy(showAiCommandBar = on) }
            }
        }
    }
    if (BuildConfig.MEDIA_CONTROLS || BuildConfig.INSTANT_SEARCH) {
        blocks.add("home_extras") {
            homeExtrasSettings(
                settings = state.settings,
                notificationAccess = state.system.notificationListener,
                contactsAccess = state.system.contactsAccess,
                onUpdate = viewModel::updateSettings,
                onAllowNotificationAccess = {
                    SpecialAccess.open(context, SpecialAccess.notificationListenerIntent(context), Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                },
                onAllowContacts = { permissionLauncher.launch(arrayOf(android.Manifest.permission.READ_CONTACTS)) },
            )
        }
    }

    // App drawer
    onOpenDrawerStyle?.let { open ->
        blocks.add("drawer_style") {
            item(key = "drawer-style") {
                ActionSetting("Drawer style", "${state.settings.drawerLook.style.label}: grid, compact grid, list, category cards, Smart or minimal text; columns, names, order and tabs", open)
            }
        }
    }
    if (!BuildConfig.DRAWER_STYLES || state.settings.drawerLook.showsTabs) {
        blocks.add("drawer_tab") {
            item {
                SegmentedSetting(
                    title = "Open on",
                    options = listOf(DrawerTab.ALPHABETICAL to "A–Z", DrawerTab.CATEGORIES to "Smart", DrawerTab.FOLDERS to "Folders"),
                    selected = state.settings.drawerTab,
                    onSelect = { tab -> viewModel.updateSettings { it.copy(drawerTab = tab) } },
                )
            }
        }
    }
    blocks.add("suggested_apps") {
        item {
            SwitchSetting("Suggested apps", "Five predictions from your habits, the time of day and connected audio", state.settings.showSuggestedApps) { on ->
                viewModel.updateSettings { it.copy(showSuggestedApps = on) }
            }
        }
    }
    blocks.add("private_space") {
        item { ActionSetting("Private Space", "${state.hiddenApps.size} hidden app${if (state.hiddenApps.size == 1) "" else "s"} · unlock with fingerprint, face or PIN", onClick = openPrivateSpace) }
        if (BuildConfig.PHONE_SPACES) {
            // PHONE_SPACES (1.31): the phone maker's own private space (vivo's Private space, for example).
            item {
                ActionSetting(
                    "Phone's private space",
                    state.settings.phoneSpace?.let { "Opens \"${it.label}\" from your gesture and the AI Launcher folder" }
                        ?: "Open your phone's own private space, such as vivo's, from AI Launcher",
                    onClick = { showPhoneSpace = true },
                )
            }
        }
    }
    blocks.add("resort") { item { ActionSetting("Re-sort all apps with AI", "Keeps the categories you chose yourself", onClick = viewModel::resortAllApps) } }
    blocks.add("reset_categories") { item { ActionSetting("Reset automatic categories", null, onClick = viewModel::resetCategories) } }

    // On-device AI
    blocks.add("model") {
        item {
            val status = when (val file = state.modelFile) {
                is ModelFileState.Ready -> "Downloaded · ${context.formatBytes(file.sizeBytes)} · " + when (state.engine) {
                    is EngineState.Ready, is EngineState.Generating -> "loaded in memory"
                    else -> "loads on demand"
                }
                is ModelFileState.Downloading -> "Downloading ${(file.fraction * 100).toInt()}%"
                is ModelFileState.Paused -> "Download paused"
                else -> "Not downloaded"
            }
            ActionSetting(state.activeModel?.displayName ?: "AI model", "$status · tap to switch models", onClick = onOpenModelSetup)
        }
    }
    onOpenModelLab?.let { open ->
        blocks.add("model_lab") {
            item {
                ActionSetting(
                    "Model Lab",
                    "Reply profile (${state.modelConfig.profile.label}), compatibility, file check, CPU vs GPU benchmarks and the Inference Monitor",
                    onClick = open,
                )
            }
        }
    }
    blocks.add("processor") {
        item {
            val gpu = state.system.gpuBackendAvailable
            SegmentedSetting(
                title = "Processor",
                subtitle = when {
                    !gpu -> "GPU offload isn't available in this build (arm64 phones only)"
                    state.system.gpuNotice != null -> state.system.gpuNotice
                    state.modelConfig.gpuOffload -> (state.engine as? EngineState.Ready)?.info?.accelerator?.let { "Now running on: $it" }
                        ?: "Uses the phone's GPU through Vulkan; falls back to the CPU automatically"
                    else -> "The CPU works on every phone. GPU offload can be faster on recent Adreno / Mali / Xclipse GPUs"
                },
                options = listOf(false to "CPU Only (Safe Default)", true to "GPU Offload (Vulkan)"),
                selected = state.modelConfig.gpuOffload && gpu,
                enabled = gpu,
                onSelect = viewModel::setGpuOffload,
            )
        }
    }
    blocks.add("context") {
        item {
            ChoiceSetting(
                title = "Context window",
                options = ModelConfig.CONTEXT_OPTIONS.map {
                    it to when (it) {
                        ModelConfig.AUTO_CONTEXT -> "Auto (4096 on phones with 6 GB+ RAM)"
                        4096 -> "4096 tokens (all AI tools, more RAM)"
                        else -> "$it tokens (core AI tools)"
                    }
                },
                selected = state.modelConfig.contextSize,
                onSelect = { size -> viewModel.updateModelConfig { it.copy(contextSize = size) } },
            )
        }
    }
    blocks.add("threads") {
        item {
            ChoiceSetting(
                title = "CPU threads",
                options = listOf(0 to "Auto (${state.performanceCores.coerceIn(2, 4)} performance cores)") + listOf(2, 4, 6, 8).map { it to "$it threads" },
                selected = state.modelConfig.threads,
                onSelect = { threads -> viewModel.updateModelConfig { it.copy(threads = threads) } },
            )
        }
    }
    blocks.add("idle_unload") {
        item {
            ChoiceSetting(
                title = "Free RAM when idle",
                options = ModelConfig.AUTO_UNLOAD_OPTIONS.map { it to if (it == 0) "Never" else "After $it min" },
                selected = state.modelConfig.autoUnloadMinutes,
                onSelect = { minutes -> viewModel.updateModelConfig { it.copy(autoUnloadMinutes = minutes) } },
            )
        }
    }
    if (state.engine is EngineState.Ready) {
        blocks.add("unload_now") { item { ActionSetting("Free model memory now", null, onClick = viewModel::unloadModel) } }
    }
    blocks.add("reasoning") {
        item {
            SwitchSetting("Reasoning mode by default", "Qwen3 thinks step by step before answering (slower)", state.modelConfig.reasoningByDefault) { on ->
                viewModel.updateModelConfig { it.copy(reasoningByDefault = on) }
            }
        }
    }

    // AI assistant
    blocks.add("auto_confirm_launch") {
        item {
            SwitchSetting("Open apps without confirming", "The assistant launches apps immediately", state.settings.autoConfirmAppLaunch) { on ->
                viewModel.updateSettings { it.copy(autoConfirmAppLaunch = on) }
            }
        }
    }
    if (BuildConfig.ASSISTANT_MEMORY || BuildConfig.SPOKEN_REPLIES) {
        blocks.add("assistant_extras") { assistantExtrasSettings(state.settings, memories, onUpdate = viewModel::updateSettings, onShowMemories = { showMemories = true }) }
    }
    blocks.add("reminders_calendar") {
        item {
            SwitchSetting("Save reminders to calendar", "Otherwise reminders are local notifications", state.settings.saveRemindersToCalendar) { on ->
                viewModel.updateSettings { it.copy(saveRemindersToCalendar = on) }
            }
        }
    }
    onOpenCalendars?.let { open ->
        blocks.add("calendars") {
            item { ActionSetting("Calendars", "Outlook, Samsung and other calendars on your phone, calendar links and .ics files", onClick = open) }
        }
    }
    blocks.add("clear_chat") { item { ActionSetting("Clear chat history", null, onClick = viewModel::clearChatHistory) } }
    blocks.add("notification_digest") {
        item {
            SwitchSetting(
                "Notification digest",
                when {
                    !state.settings.notificationDigestEnabled -> "Off. Badges, smart pills and \"what did I miss?\" need it"
                    !state.system.notificationListener -> "Waiting for notification access · tap to allow"
                    else -> digestOnSubtitle(state.settings)
                },
                state.settings.notificationDigestEnabled,
            ) { on -> if (on) showDigestDisclosure = true else viewModel.setNotificationDigest(false) }
        }
        if (state.settings.notificationDigestEnabled) {
            if (!state.system.notificationListener) {
                item {
                    ActionSetting("Allow notification access", "Required by Android for the digest") {
                        SpecialAccess.open(context, SpecialAccess.notificationListenerIntent(context), Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    }
                }
            }
            item {
                SwitchSetting("Unread badges", "Counts on app icons", state.settings.notificationBadges) { on ->
                    viewModel.updateSettings { it.copy(notificationBadges = on) }
                }
            }
            notificationControlSettings(
                settings = state.settings,
                onRetention = viewModel::setDigestRetention,
                onPause = viewModel::setDigestPaused,
                onPickApps = { showDigestApps = true },
            )
            item { ActionSetting("Clear digest now", null, onClick = viewModel::clearNotificationDigest) }
        }
    }
    onOpenRoutines?.let { open ->
        blocks.add("smart_routines") {
            item {
                ActionSetting(
                    "Smart Routines",
                    "When something happens (a time, low battery, headphones, the car, a meeting), do what you choose. Runs on the phone and asks first.",
                    onClick = open,
                )
            }
        }
    }
    blocks.add("unused_threshold") {
        item {
            ChoiceSetting(
                title = "\"Unused apps\" means not opened for",
                options = listOf(14, 30, 60, 90, 180).map { it to "$it days" },
                selected = state.settings.unusedAppThresholdDays,
                onSelect = { days -> viewModel.updateSettings { it.copy(unusedAppThresholdDays = days) } },
            )
        }
    }
    blocks.add("old_files_threshold") {
        item {
            ChoiceSetting(
                title = "\"Old files\" means untouched for",
                options = listOf(30, 90, 180, 365).map { it to if (it == 365) "1 year" else "$it days" },
                selected = state.settings.staleFileThresholdDays,
                onSelect = { days -> viewModel.updateSettings { it.copy(staleFileThresholdDays = days) } },
            )
        }
    }

    // Permissions
    blocks.add("usage_access") {
        item {
            PermissionSetting("Usage access", "Last-used times for unused apps and suggestions", state.system.usageAccess) {
                SpecialAccess.open(context, SpecialAccess.usageAccessIntent(context), Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS))
            }
        }
    }
    if (!BuildConfig.BROAD_FILE_ACCESS) {
        // Google Play build: no storage permission; only folders the user picks are searched.
        blocks.add("search_folders") {
            item {
                ActionSetting(
                    "Folders to search",
                    state.searchFolders.joinToString { it.name }.ifBlank { "None yet. Choose folders such as DCIM, Movies or Documents" },
                ) { showSearchFolders = true }
            }
        }
    } else {
        blocks.add("media_access") {
            item {
                PermissionSetting("Photos, videos & audio", "Find your largest and oldest media files", state.system.fileAccess != FileAccessLevel.NONE) {
                    permissionLauncher.launch(SpecialAccess.mediaPermissions())
                }
            }
        }
    }
    if (BuildConfig.BROAD_FILE_ACCESS && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        blocks.add("all_files") {
            item {
                PermissionSetting("All files access (optional)", "Include documents and archives (PDF, ZIP) in file searches", state.system.fileAccess == FileAccessLevel.ALL_FILES) {
                    SpecialAccess.open(context, SpecialAccess.allFilesAccessIntent(context))
                }
            }
        }
    }
    blocks.add("contacts_access") {
        item {
            PermissionSetting("Contacts", "Call or message people by name (\"text Sam I'm late\")", state.system.contactsAccess) {
                permissionLauncher.launch(arrayOf(android.Manifest.permission.READ_CONTACTS))
            }
        }
    }
    onOpenAndroidLab?.let { open ->
        blocks.add("android_lab") { item { ActionSetting("Android Lab", "System Explorer, App Inspector, Log Center and Android Environment", onClick = open) } }
    }

    // Privacy, profile and backup
    if (onOpenPrivacyData != null && onOpenProfile != null) {
        // USER_PROFILE: profiles replace the 1.x backup (old backup files still import there).
        blocks.add("user_profile") {
            item {
                ActionSetting(
                    "User profile",
                    "Export or import your settings and data (JSON, XML or Markdown, encrypted if you like), recovery snapshots",
                    onClick = onOpenProfile,
                )
            }
        }
        blocks.add("privacy_data") {
            item { ActionSetting("Privacy & data", "What AI Launcher keeps on this phone, clearing it, deleting everything", onClick = onOpenPrivacyData) }
        }
    } else {
        blocks.add("backup_export") {
            item {
                ActionSetting("Export encrypted backup", "Settings, dock, hidden apps, AI categories and memories, to a file you choose") {
                    exportLauncher.launch("ai-launcher-backup-${LocalDate.now()}.json")
                }
            }
        }
        blocks.add("backup_import") { item { ActionSetting("Import backup", null) { importLauncher.launch(arrayOf("application/json", "*/*")) } } }
    }

    // About
    blocks.add("version") {
        item {
            AppListItem(
                headlineContent = { Text("AI Launcher ${BuildConfig.VERSION_NAME}") },
                supportingContent = { Text("On-device inference by llama.cpp · Qwen3 (Apache-2.0). Inference never uses the network.") },
            )
        }
    }
    blocks.add("privacy_policy") { item { ActionSetting("Privacy policy", "What stays on your phone and what doesn't", onClick = onOpenPrivacyPolicy) } }
    blocks.add("licences") { item { ActionSetting("Open-source licences", null, onClick = onOpenLicenses) } }

    // SETTINGS_SECTIONS: settings the sectioned page adds (the same switches as on their own pages).
    if (BuildConfig.SETTINGS_SECTIONS) {
        blocks.add("widgets_help") { item { WidgetsHelp() } }
        onOpenDayRoutine?.let { open ->
            blocks.add("day_routine") {
                item { ActionSetting("Daily routine", "Weekday and weekend steps, ticking them off, the contribution grid and step reminders", open) }
            }
        }
        onOpenSystemInfo?.let { open ->
            blocks.add("system_info") {
                item { ActionSetting("System info", "Processor, graphics, memory, battery, temperature, storage, sensors and the AI model", open) }
            }
        }
        if (BuildConfig.SYSTEM_DASHBOARD) {
            blocks.add("dashboard_refresh") {
                item {
                    ChoiceSetting(
                        title = "Live readings refresh every",
                        options = LauncherSettings.DASHBOARD_REFRESH_CHOICES.map { it to refreshLabel(it) },
                        selected = state.settings.dashboardRefreshMillis,
                        onSelect = viewModel::setDashboardRefresh,
                    )
                }
            }
            blocks.add("battery_history") {
                item {
                    SwitchSetting(
                        "Battery and temperature history",
                        "Level, charging and temperature when they change, on this phone only. Kept 7 days; turning this off deletes it.",
                        state.settings.batteryHistory,
                        viewModel::setBatteryHistory,
                    )
                }
            }
            blocks.add("overheat_warnings") { item { OverheatSwitch(state.settings.overheatWarnings, viewModel::setOverheatWarnings) } }
        }
        if (BuildConfig.DEVELOPER_MODE) {
            blocks.add("technical_log") {
                item {
                    SwitchSetting(
                        "Technical log",
                        "Timings and error types for troubleshooting, never what you type. Kept on this phone; turning it off deletes it.",
                        state.settings.technicalLogs,
                        viewModel::setTechnicalLogs,
                    )
                }
            }
        }
    }

    // SETTINGS_SECTIONS: the open section (null: the list of sections) and the search words.
    var sectionName by rememberSaveable { mutableStateOf(initialSection?.takeIf { BuildConfig.SETTINGS_SECTIONS }?.name) }
    val section = sectionName?.let { name -> SettingsSection.entries.firstOrNull { it.name == name } }
    val query = rememberTextFieldState()
    val searching = BuildConfig.SETTINGS_SECTIONS && section == null && query.text.isNotBlank()
    BackHandler(enabled = BuildConfig.SETTINGS_SECTIONS && (section != null || searching)) {
        if (section != null) sectionName = null else query.clearText()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(section?.title ?: "Settings") },
                navigationIcon = {
                    IconButton(onClick = { if (section != null) sectionName = null else onBack() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        if (!BuildConfig.SETTINGS_SECTIONS) {
            LazyColumn(contentPadding = PaddingValues(bottom = 32.dp), modifier = Modifier.fillMaxSize().padding(padding)) {
                if (state.busy) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                item { OfflineCard() }
                legacySettings(blocks)
            }
        } else {
            // A fresh list (and scroll position) for the section list and for each section.
            key(section) {
                LazyColumn(contentPadding = PaddingValues(bottom = 32.dp), modifier = Modifier.fillMaxSize().padding(padding)) {
                    if (state.busy) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                    if (section != null) {
                        sectionSettings(section, blocks)
                    } else {
                        item(key = "settings-search") { SettingsSearchField(query) }
                        if (searching) {
                            searchResults(query.text.toString(), blocks)
                        } else {
                            blocks.draw(this, "default_launcher")
                            sectionList(
                                sections = SettingsCatalog.sections(blocks.ids),
                                summary = { sectionSummary(it, state.settings, state.activeModel?.displayName) },
                                onOpen = { sectionName = it.name },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAccessibilityDisclosure) {
        AccessibilityDisclosure(
            onAgree = {
                showAccessibilityDisclosure = false
                bestEffort { context.startActivity(viewModel.accessibilitySettingsIntent()) }
            },
            onDismiss = { showAccessibilityDisclosure = false },
        )
    }

    if (showDigestApps) {
        DigestAppsDialog(
            apps = digestApps,
            blocked = state.settings.digestBlockedApps,
            onToggle = viewModel::setDigestAppLeftOut,
            onDismiss = { showDigestApps = false },
        )
    }

    pickingAppFor?.let { gesture ->
        GestureAppPicker(
            gesture = gesture,
            apps = gestureApps,
            onPick = { app ->
                viewModel.updateSettings { it.withGesture(gesture, GestureAction.OPEN_APP, app.componentKey) }
                pickingAppFor = null
            },
            onDismiss = { pickingAppFor = null },
        )
    }
    if (showMemories) {
        MemoriesSheet(
            memories,
            onDelete = viewModel::deleteMemory,
            onClear = viewModel::clearMemories,
            onDismiss = { showMemories = false },
            onEdit = if (BuildConfig.AI_CORE) viewModel::updateMemory else null,
            onExport = if (BuildConfig.AI_CORE) {
                { runCatching { memoryExportLauncher.launch("ai-launcher-memories.json") }.onFailure { viewModel.showMessage("No file picker is available") } }
            } else {
                null
            },
            onImport = if (BuildConfig.AI_CORE) {
                { runCatching { memoryImportLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }.onFailure { viewModel.showMessage("No file picker is available") } }
            } else {
                null
            },
        )
    }
    if (showSearchFolders) {
        SearchFoldersDialog(
            folders = state.searchFolders,
            onAdd = { runCatching { folderPicker.launch(null) }.onFailure { viewModel.showMessage("No folder picker is available") } },
            onRemove = viewModel::removeSearchFolder,
            onDismiss = { showSearchFolders = false },
        )
    }

    if (showDigestDisclosure) {
        NotificationDigestDisclosure(
            onAccept = {
                showDigestDisclosure = false
                viewModel.setNotificationDigest(true)
                if (!state.system.notificationListener) {
                    SpecialAccess.open(context, SpecialAccess.notificationListenerIntent(context), Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                }
            },
            onDismiss = { showDigestDisclosure = false },
        )
    }

    if (BuildConfig.PHONE_SPACES && showPhoneSpace) {
        PhoneSpaceSheet(onDismiss = { showPhoneSpace = false })
    }
    if (showHidden) {
        AlertDialog(
            onDismissRequest = { showHidden = false },
            title = { Text("Private Space") },
            text = {
                if (state.hiddenApps.isEmpty()) {
                    Text("No hidden apps. Long-press an app and choose Move to Private Space." + if (hiddenUnprotected) "\n\nSet a screen lock to protect Private Space." else "")
                } else {
                    LazyColumn {
                        items(state.hiddenApps, key = { it.componentKey }) { app ->
                            AppListItem(
                                headlineContent = { Text(app.label) },
                                leadingContent = { AppIcon(app, 36.dp) },
                                trailingContent = { TextButton(onClick = { viewModel.unhide(app) }) { Text("Unhide") } },
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showHidden = false }) { Text("Done") } },
        )
    }

    if (showQuickControls) {
        QuickControlsSheet(onDismiss = { showQuickControls = false }, onOpenFeatureHub = { onOpenFeatureHub?.invoke() })
    }
    passphraseFor?.let { flow ->
        PassphraseDialog(
            title = when (flow) {
                BackupFlow.EXPORT -> "Encrypt backup"
                BackupFlow.IMPORT -> "Decrypt backup"
            },
            confirm = flow == BackupFlow.EXPORT,
            onDismiss = {
                passphraseFor = null
                pendingUri = null
            },
            onSubmit = { passphrase ->
                val uri = pendingUri
                when (flow) {
                    BackupFlow.EXPORT -> uri?.let { viewModel.exportBackup(it, passphrase) }
                    BackupFlow.IMPORT -> uri?.let { viewModel.importBackup(it, passphrase) }
                }
                passphraseFor = null
                pendingUri = null
            },
        )
    }
}

/** There is no account: the launcher, its assistant and its data live on this phone only. */
@Composable
private fun OfflineCard() {
    LauncherCard(contentPadding = NoPadding, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.WifiOff, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text("No account needed", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "Your settings, chats and notes stay on this phone. Back them up below, to a file you choose.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
internal fun SectionTitle(text: String) {
    Column {
        Hairline(Modifier.padding(top = 12.dp))
        SectionHeading(text, Modifier.padding(horizontal = 16.dp))
    }
}

@Composable
internal fun SwitchSetting(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    AppListItem(
        headlineContent = { Text(title) },
        supportingContent = subtitle?.let { { Text(it) } },
        trailingContent = { Switch(checked = checked, onCheckedChange = onChange) },
        onClick = { onChange(!checked) },
    )
}

@Composable
private fun PermissionSetting(title: String, subtitle: String, granted: Boolean, onRequest: () -> Unit) {
    AppListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        trailingContent = {
            if (granted) {
                Icon(Icons.Rounded.CheckCircle, "Allowed", tint = MaterialTheme.colorScheme.primary)
            } else {
                TextButton(onClick = onRequest) { Text("Allow") }
            }
        },
        onClick = if (granted) null else onRequest,
    )
}

@Composable
internal fun ActionSetting(title: String, subtitle: String?, onClick: () -> Unit) {
    AppListItem(
        headlineContent = { Text(title) },
        supportingContent = subtitle?.let { { Text(it) } },
        onClick = onClick,
    )
}

@Composable
internal fun <T> SegmentedSetting(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    subtitle: String? = null,
    enabled: Boolean = true,
) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.38f),
        )
        if (subtitle != null) {
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(8.dp))
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, (value, label) ->
                SegmentedButton(
                    selected = value == selected,
                    onClick = { onSelect(value) },
                    shape = SegmentedButtonDefaults.itemShape(index, options.size),
                    enabled = enabled,
                ) { Text(label, maxLines = 1) }
            }
        }
    }
}

@Composable
internal fun <T> ChoiceSetting(title: String, options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        AppListItem(
            headlineContent = { Text(title) },
            supportingContent = { Text(options.firstOrNull { it.first == selected }?.second ?: "") },
            onClick = { expanded = true },
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (value, label) ->
                DropdownMenuItem(text = { Text(label) }, onClick = {
                    expanded = false
                    onSelect(value)
                })
            }
        }
    }
}

/** Google Play build: the folders the AI file tools may search (system folder picker grants). */
@Composable
private fun SearchFoldersDialog(
    folders: List<SearchFolder>,
    onAdd: () -> Unit,
    onRemove: (SearchFolder) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Folders to search") },
        text = {
            Column {
                Text(
                    "The assistant's file tools (largest files, old files, recent changes) only look inside these folders, " +
                        "on this phone. Android doesn't let apps choose the Download folder.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                if (folders.isEmpty()) {
                    Text("No folders yet.", style = MaterialTheme.typography.bodyMedium)
                }
                folders.forEach { folder ->
                    AppListItem(
                        headlineContent = { Text(folder.name, maxLines = 1) },
                        trailingContent = {
                            IconButton(onClick = { onRemove(folder) }) { Icon(Icons.Rounded.Close, "Stop searching ${folder.name}") }
                        },
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onAdd) { Text("Add folder") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

/** SETTINGS_SECTIONS: the settings this page can draw, by [SettingsCatalog] id. */
internal class SettingBlocks {
    private val blocks = LinkedHashMap<String, LazyListScope.() -> Unit>()

    val ids: Set<String> get() = blocks.keys

    fun add(id: String, block: LazyListScope.() -> Unit) {
        blocks[id] = block
    }

    fun has(id: String): Boolean = id in blocks

    fun draw(scope: LazyListScope, id: String) {
        blocks[id]?.invoke(scope)
    }
}

/** The single settings page of 1.21 and before, in its own order (SETTINGS_SECTIONS off). */
private fun LazyListScope.legacySettings(blocks: SettingBlocks) {
    fun show(vararg ids: String) = ids.forEach { blocks.draw(this, it) }
    show("default_launcher", "feature_hub")
    item { SectionTitle("Appearance") }
    show("personalization_studio", "theme", "theme_studio", "theme_backdrop", "theme_mode", "minimal_mode", "icon_style", "home_text", "text_shade", "clock_format", "home_columns", "drawer_columns", "looks", "clock_studio", "battery_studio", "wallpaper_studio", "dock_grid")
    item { SectionTitle("Home screen & gestures") }
    show("home_layout", "gestures", "command_bar", "home_extras")
    item { SectionTitle("App drawer") }
    show("drawer_style", "drawer_tab", "suggested_apps", "private_space", "resort", "reset_categories")
    item { SectionTitle("On-device AI") }
    show(
        "model", "model_lab", "processor", "context", "threads", "idle_unload", "unload_now", "reasoning",
        "auto_confirm_launch", "assistant_extras", "reminders_calendar", "calendars", "clear_chat",
    )
    item { SectionTitle("Notifications") }
    show("notification_digest")
    if (blocks.has("smart_routines")) {
        item { SectionTitle("Automation") }
        show("smart_routines")
    }
    item { SectionTitle("AI tools & permissions") }
    show("unused_threshold", "old_files_threshold", "usage_access", "search_folders", "media_access", "all_files", "contacts_access")
    if (blocks.has("android_lab")) {
        item { SectionTitle("Developer Mode") }
        show("android_lab")
    }
    if (blocks.has("user_profile")) {
        item { SectionTitle("Privacy & data") }
        show("user_profile", "privacy_data")
    } else {
        item { SectionTitle("Backup & restore") }
        show("backup_export", "backup_import")
    }
    item { SectionTitle("About") }
    show("version", "privacy_policy", "licences")
}

/** One section's page: what it covers, then its settings under their headings. */
internal fun LazyListScope.sectionSettings(section: SettingsSection, blocks: SettingBlocks) {
    item(key = "section-intro") { SectionIntro(section) }
    var heading: String? = null
    SettingsCatalog.inSection(section, blocks.ids).forEach { entry ->
        val group = entry.group
        if (group != null && group != heading) {
            heading = group
            item { SectionTitle(group) }
        }
        blocks.draw(this, entry.id)
    }
}

/** The settings matching [query], under the name of their section; each works right here. */
internal fun LazyListScope.searchResults(query: String, blocks: SettingBlocks) {
    val matches = SettingsCatalog.search(query, blocks.ids)
    if (matches.isEmpty()) {
        item(key = "no-matches") {
            Text(
                "No settings match “${query.trim()}”. Try another word, such as dark, battery, icons or notifications.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }
        return
    }
    matches.groupBy { it.section }.forEach { (section, entries) ->
        item(key = "results-${section.name}") { SectionTitle(section.title) }
        entries.forEach { blocks.draw(this, it.id) }
    }
}

internal fun LazyListScope.sectionList(sections: List<SettingsSection>, summary: (SettingsSection) -> String, onOpen: (SettingsSection) -> Unit) {
    items(sections, key = { "section-${it.name}" }) { section ->
        AppListItem(
            headlineContent = { Text(section.title) },
            supportingContent = { Text(summary(section), maxLines = 2, overflow = TextOverflow.Ellipsis) },
            leadingContent = { SectionIcon(section) },
            trailingContent = { Icon(Icons.Rounded.ChevronRight, null) },
            onClick = { onOpen(section) },
        )
    }
}

/** What a section holds, with the current choice where one sums it up. */
internal fun sectionSummary(section: SettingsSection, settings: LauncherSettings, modelName: String?): String = when (section) {
    SettingsSection.APPEARANCE -> "${themeLabel(settings.appTheme)}, ${settings.themeMode.name.lowercase()} · icons, clock style, blur"
    SettingsSection.HOME -> if (BuildConfig.TECH_UI) "${settings.homeLayout.label} layout · clock, text, dock and grid, command bar" else section.summary
    SettingsSection.DRAWER -> if (BuildConfig.DRAWER_STYLES) "${settings.drawerLook.style.label} · opening tab, suggestions, Private Space, categories" else section.summary
    SettingsSection.ON_DEVICE_AI -> modelName?.let { "$it · processor, context window, memory use" } ?: section.summary
    else -> section.summary
}

@Composable
private fun SectionIcon(section: SettingsSection) {
    val icon = when (section) {
        SettingsSection.HOME -> Icons.Rounded.Home
        SettingsSection.DRAWER -> Icons.Rounded.Apps
        SettingsSection.WIDGETS -> Icons.Rounded.Widgets
        SettingsSection.APPEARANCE -> Icons.Rounded.Palette
        SettingsSection.GESTURES -> Icons.Rounded.TouchApp
        SettingsSection.ASSISTANT -> Icons.Rounded.AutoAwesome
        SettingsSection.ON_DEVICE_AI -> Icons.Rounded.Memory
        SettingsSection.DAILY_ROUTINE -> Icons.Rounded.EventRepeat
        SettingsSection.AUTOMATION -> Icons.Rounded.Bolt
        SettingsSection.DASHBOARD -> Icons.Rounded.MonitorHeart
        SettingsSection.DEVELOPER -> Icons.Rounded.DeveloperMode
        SettingsSection.PRIVACY -> Icons.Rounded.Shield
        SettingsSection.PROFILE -> Icons.Rounded.Person
        SettingsSection.ABOUT -> Icons.Rounded.Info
    }
    Box(
        Modifier.size(SECTION_ICON_SIZE).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
    }
}

@Composable
private fun SectionIntro(section: SettingsSection) {
    Column {
        Text(
            section.summary,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        if (section == SettingsSection.PROFILE) OfflineCard()
    }
}

@Composable
internal fun SettingsSearchField(state: TextFieldState) {
    val keyboard = LocalSoftwareKeyboardController.current
    LauncherTextField(
        state = state,
        placeholder = "Search settings",
        leadingContent = { Icon(Icons.Rounded.Search, null) },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        onKeyboardAction = { keyboard?.hide() },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

/** Widgets are added and edited on the home screen; this says how, for what this build has. */
@Composable
internal fun WidgetsHelp() {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        HelpRow(
            Icons.Rounded.AddCircle,
            "Add",
            "Long-press an empty spot on the home screen and choose Widgets." +
                if (BuildConfig.WIDGET_KIT) " The launcher's own widgets are listed by group (Productivity, AI, System, Daily) above Android's." else "",
        )
        HelpRow(Icons.Rounded.OpenInFull, "Resize, move or remove", "Long-press a widget, then drag its corner handle to resize it by whole cells, move it to another home page, or tap the bin to remove it.")
        if (BuildConfig.WIDGET_KIT) {
            HelpRow(
                Icons.Rounded.Palette,
                "Style",
                "In the same place, the palette button opens the widget editor: density, corners, background (theme, glass, a colour or none), " +
                    "opacity, border, padding, text size, accent and what it shows, with previews at three sizes. Apply it to one widget, its group or all.",
            )
        } else if (BuildConfig.WIDGET_STYLES) {
            HelpRow(Icons.Rounded.Palette, "Style", "In the same place, the palette button sets the widget's corners and background (theme, glass, a colour or none).")
        }
    }
}

@Composable
private fun HelpRow(icon: ImageVector, title: String, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 2.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** As on the Temperature page: Android 13+ asks before an app may post notifications. */
@Composable
internal fun OverheatSwitch(on: Boolean, onChange: (Boolean) -> Unit) {
    val context = LocalContext.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (granted) onChange(true) }
    SwitchSetting(
        "Overheating warnings",
        "A notification when the battery passes ${ThermalAdvice.HOT_BATTERY_C.toInt()} °C or Android reports severe heat, at most every 30 minutes",
        on,
    ) { checked ->
        val needsPermission = checked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needsPermission) permission.launch(android.Manifest.permission.POST_NOTIFICATIONS) else onChange(checked)
    }
}

internal fun refreshLabel(millis: Int): String = if (millis % 1_000 == 0) "${millis / 1_000} s" else "${millis / 1_000.0} s"

private val SECTION_ICON_SIZE = 40.dp
