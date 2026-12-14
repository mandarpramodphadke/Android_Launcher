package com.ailauncher.presentation.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ailauncher.BuildConfig
import com.ailauncher.domain.model.HomeLayout
import com.ailauncher.domain.model.HomePart
import com.ailauncher.domain.model.LauncherSettings
import com.ailauncher.domain.model.MotionLevel
import com.ailauncher.presentation.system.CardSegments

/*
 * TECH_UI (1.15): Settings ▸ Home layout. A layout picks which parts of the home screen are shown;
 * each part can then be switched on or off on its own (choosing a layout again resets them).
 */
internal fun LazyListScope.homeLayoutSettings(settings: LauncherSettings, onUpdate: ((LauncherSettings) -> LauncherSettings) -> Unit, onOpenQuickControls: (() -> Unit)?) {
    val layout = settings.homeLayoutIn(BuildConfig.DRAWER_STYLES)
    val parts = settings.visibleHomeParts(BuildConfig.DRAWER_STYLES)
    item(key = "home-layout") {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text("Home layout", style = MaterialTheme.typography.bodyLarge)
            // DRAWER_STYLES: a live sketch of the home screen with the chosen layout and parts.
            if (BuildConfig.DRAWER_STYLES) HomeLayoutPreview(layout, parts, Modifier.padding(vertical = 8.dp))
            HomeLayoutChoice(layout) { chosen -> onUpdate { it.copy(homeLayout = chosen, homeParts = null) } }
            Text(layout.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
        }
    }
    availableHomeParts().forEach { part ->
        item(key = "home-part-${part.name}") {
            SwitchSetting(part.label, part.description, part in parts) { on ->
                onUpdate { s -> s.copy(homeParts = if (on) s.visibleHomeParts(BuildConfig.DRAWER_STYLES) + part else s.visibleHomeParts(BuildConfig.DRAWER_STYLES) - part) }
            }
        }
    }
    // READABLE_TEXT (1.23): the empty-page tip's close button turns this off; here it comes back.
    if (BuildConfig.READABLE_TEXT) {
        item(key = "empty-page-tip") {
            SwitchSetting("Empty page tip", "How to add apps and widgets, shown on home pages that have none. Its × hides it", settings.emptyPageTip) { on ->
                onUpdate { it.copy(emptyPageTip = on) }
            }
        }
    }
    item(key = "reduce-motion") {
        SwitchSetting("Reduce motion", "Fewer animations on the home screen (also when Android's animations are off)", settings.reduceMotion || (BuildConfig.THEME_STUDIO && settings.studio.motion != MotionLevel.STANDARD)) { on ->
            onUpdate { it.copy(reduceMotion = on, studio = if (BuildConfig.THEME_STUDIO) it.studio.copy(motion = if (on) MotionLevel.REDUCED else MotionLevel.STANDARD) else it.studio) }
        }
    }
    onOpenQuickControls?.let { open ->
        item(key = "quick-controls") { ActionSetting("Quick controls", "Flashlight, Do Not Disturb, internet, volume and more in one panel. Also from a gesture or by long-pressing the home screen", open) }
    }
}

/** The home layouts this version has (DRAWER_STYLES adds Productivity and Technical). */
internal fun availableHomeLayouts(): List<HomeLayout> = HomeLayout.entries.filter { BuildConfig.DRAWER_STYLES || !it.extended }

internal fun availableHomeParts(): List<HomePart> = HomePart.entries.filter { BuildConfig.DRAWER_STYLES || !it.extended }

/** Segments for three layouts; chips once there are more than fit in one segmented row. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HomeLayoutChoice(selected: HomeLayout, onSelect: (HomeLayout) -> Unit) {
    val layouts = availableHomeLayouts()
    if (layouts.size <= 3) {
        CardSegments(layouts.map { it to it.label }, selected, onSelect)
        return
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
        layouts.forEach { layout -> FilterChip(selected = layout == selected, onClick = { onSelect(layout) }, label = { Text(layout.label) }) }
    }
}
