package com.ailauncher.presentation.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
    item(key = "home-layout") {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text("Home layout", style = MaterialTheme.typography.bodyLarge)
            CardSegments(HomeLayout.entries.map { it to it.label }, settings.homeLayout, { layout -> onUpdate { it.copy(homeLayout = layout, homeParts = null) } })
            Text(settings.homeLayout.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
        }
    }
    val parts = settings.visibleHomeParts()
    HomePart.entries.forEach { part ->
        item(key = "home-part-${part.name}") {
            SwitchSetting(part.label, part.description, part in parts) { on ->
                onUpdate { s -> s.copy(homeParts = if (on) s.visibleHomeParts() + part else s.visibleHomeParts() - part) }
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
