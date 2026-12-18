package com.ailauncher.presentation.hub

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ailauncher.BuildConfig
import com.ailauncher.domain.ui.Feature
import com.ailauncher.domain.ui.FeatureCatalog
import com.ailauncher.domain.ui.FeatureDestination
import com.ailauncher.domain.ui.StatusLevel
import com.ailauncher.presentation.components.CardEmphasis
import com.ailauncher.presentation.components.EmptyState
import com.ailauncher.presentation.components.LauncherCard
import com.ailauncher.presentation.components.LauncherTextField
import com.ailauncher.presentation.components.NoPadding
import com.ailauncher.presentation.components.SystemStatusIndicator
import com.ailauncher.presentation.components.ThemedSystemBarIcons
import com.ailauncher.presentation.quick.QuickControlsSheet
import com.ailauncher.presentation.theme.LauncherTheme

/*
 * TECH_UI (1.15): the Feature Hub. Everything AI Launcher can do, by area, whether this version
 * has it, and a way to open it. A plain list on purpose: no account, nothing downloaded.
 */

/** Whether [flag] is on in this build (null: no such flag, which FeatureCatalogTest forbids). */
internal fun flagOn(flag: String): Boolean? = when (flag) {
    "TODO_WIDGETS" -> BuildConfig.TODO_WIDGETS
    "HOME_DRAG_AND_DROP" -> BuildConfig.HOME_DRAG_AND_DROP
    "SMART_FOLDERS" -> BuildConfig.SMART_FOLDERS
    "SYSTEM_INFO" -> BuildConfig.SYSTEM_INFO
    "CHAT_CUSTOMIZATION" -> BuildConfig.CHAT_CUSTOMIZATION
    "MORE_CALENDARS" -> BuildConfig.MORE_CALENDARS
    "ICON_CUSTOMIZATION" -> BuildConfig.ICON_CUSTOMIZATION
    "CLOCK_STYLES" -> BuildConfig.CLOCK_STYLES
    "BLUR_EFFECTS" -> BuildConfig.BLUR_EFFECTS
    "MEDIA_CONTROLS" -> BuildConfig.MEDIA_CONTROLS
    "INSTANT_SEARCH" -> BuildConfig.INSTANT_SEARCH
    "ASSISTANT_MEMORY" -> BuildConfig.ASSISTANT_MEMORY
    "SPOKEN_REPLIES" -> BuildConfig.SPOKEN_REPLIES
    "CUSTOM_GESTURES" -> BuildConfig.CUSTOM_GESTURES
    "DOCK_AND_GRID" -> BuildConfig.DOCK_AND_GRID
    "NOTIFICATION_CONTROLS" -> BuildConfig.NOTIFICATION_CONTROLS
    "SYSTEM_DASHBOARD" -> BuildConfig.SYSTEM_DASHBOARD
    "DEVELOPER_MODE" -> BuildConfig.DEVELOPER_MODE
    "AI_CORE" -> BuildConfig.AI_CORE
    "SMART_ROUTINES" -> BuildConfig.SMART_ROUTINES
    "UNIVERSAL_SEARCH" -> BuildConfig.UNIVERSAL_SEARCH
    "USER_PROFILE" -> BuildConfig.USER_PROFILE
    "TECH_UI" -> BuildConfig.TECH_UI
    "DAILY_ROUTINE" -> BuildConfig.DAILY_ROUTINE
    "THEME_STUDIO" -> BuildConfig.THEME_STUDIO
    "DRAWER_STYLES" -> BuildConfig.DRAWER_STYLES
    "WIDGET_KIT" -> BuildConfig.WIDGET_KIT
    "COMMAND_CENTER" -> BuildConfig.COMMAND_CENTER
    "MOTION_ENGINE" -> BuildConfig.MOTION_ENGINE
    "DAILY_ASSISTANT" -> BuildConfig.DAILY_ASSISTANT
    "CLOCK_STUDIO" -> BuildConfig.CLOCK_STUDIO
    "BATTERY_STUDIO" -> BuildConfig.BATTERY_STUDIO
    "WIDGET_LIBRARY" -> BuildConfig.WIDGET_LIBRARY
    "WALLPAPER_STUDIO" -> BuildConfig.WALLPAPER_STUDIO
    "PERSONALIZATION_STUDIO" -> BuildConfig.PERSONALIZATION_STUDIO
    else -> null
}

internal fun Feature.available(): Boolean = flag?.let { flagOn(it) } ?: true

@Composable
fun FeatureHubScreen(onBack: () -> Unit, onOpen: (FeatureDestination) -> Unit) {
    val query = rememberTextFieldState()
    var quickControls by remember { mutableStateOf(false) }
    ThemedSystemBarIcons()
    Scaffold(
        topBar = { TopAppBar(navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } }, title = { Text("Feature Hub") }) },
    ) { padding ->
        FeatureHubContent(query, padding, { destination -> if (destination == FeatureDestination.QUICK_CONTROLS) quickControls = true else onOpen(destination) })
    }
    if (quickControls) QuickControlsSheet(onDismiss = { quickControls = false }, onOpenFeatureHub = {})
}

@Composable
internal fun FeatureHubContent(query: TextFieldState, padding: PaddingValues, onOpen: (FeatureDestination) -> Unit, features: List<Feature> = FeatureCatalog.features) {
    val shown by remember(features) { derivedStateOf { FeatureCatalog.search(query.text.toString(), features) } }
    val available = features.count { it.available() }
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 4.dp, bottom = padding.calculateBottomPadding() + 32.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "search") {
            LauncherTextField(
                state = query,
                placeholder = "Search features",
                leadingContent = { Icon(Icons.Rounded.Search, null, Modifier.padding(start = 12.dp, end = 8.dp)) },
            )
        }
        item(key = "count") {
            Text(
                "$available of ${features.size} features are in this version. Everything runs on the phone.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        if (shown.isEmpty()) {
            item(key = "empty") { EmptyState(Icons.Rounded.SearchOff, "Nothing found", "Try another word, like \"widget\", \"privacy\" or \"battery\".") }
        }
        shown.groupBy { it.area }.forEach { (area, list) ->
            item(key = "area-${area.name}") {
                Text(area.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 8.dp, top = 12.dp))
            }
            items(list, key = { it.key }) { feature -> FeatureRow(feature, onOpen) }
        }
    }
}

@Composable
private fun FeatureRow(feature: Feature, onOpen: (FeatureDestination) -> Unit) {
    val available = feature.available()
    LauncherCard(contentPadding = NoPadding, emphasis = CardEmphasis.RAISED, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 6.dp)) {
            Text(feature.title, style = MaterialTheme.typography.titleSmall)
            Text(feature.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp, end = 8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                SystemStatusIndicator(
                    if (available) StatusLevel.GOOD else StatusLevel.OFF,
                    when {
                        !available -> "Not in this version yet"
                        feature.needs != null -> "In this version · needs ${feature.needs.lowercase()}"
                        else -> "In this version"
                    },
                    Modifier.weight(1f),
                )
                if (available) TextButton(onClick = { onOpen(feature.destination) }) { Text("Open") }
            }
        }
    }
}
