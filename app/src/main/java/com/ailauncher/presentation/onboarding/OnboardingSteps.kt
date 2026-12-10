package com.ailauncher.presentation.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.ailauncher.BuildConfig
import com.ailauncher.domain.model.AppTheme
import com.ailauncher.domain.model.HomeLayout
import com.ailauncher.domain.model.LauncherSettings
import com.ailauncher.domain.model.ThemeMode
import com.ailauncher.presentation.settings.HomeLayoutChoice
import com.ailauncher.presentation.settings.ThemePicker
import com.ailauncher.presentation.system.CardSegments
import com.ailauncher.presentation.system.CardSwitch
import com.ailauncher.presentation.system.DashCard

/*
 * TECH_UI (1.15): onboarding in four short steps — welcome, look, privacy, ready — so the
 * launcher looks right and the privacy choices are made before the first home screen. Every
 * choice can be changed later in Settings.
 */

internal const val ONBOARDING_STEPS = 4

internal data class OnboardingActions(
    val onTheme: (AppTheme) -> Unit = {},
    val onMode: (ThemeMode) -> Unit = {},
    val onLayout: (HomeLayout) -> Unit = {},
    val onMemory: (Boolean) -> Unit = {},
    val onLogs: (Boolean) -> Unit = {},
    val onBack: () -> Unit = {},
    val onNext: () -> Unit = {},
    val onFinish: () -> Unit = {},
)

/** Steps 2-4 (the welcome page is [OnboardingScreen]'s own). */
@Composable
internal fun OnboardingStep(step: Int, settings: LauncherSettings, actions: OnboardingActions) {
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        LinearProgressIndicator(progress = { (step + 1f) / ONBOARDING_STEPS }, drawStopIndicator = {}, modifier = Modifier.fillMaxWidth())
        Text("Step ${step + 1} of $ONBOARDING_STEPS", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (step) {
                1 -> LookStep(settings, actions)
                2 -> PrivacyStep(settings, actions)
                else -> ReadyStep()
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = actions.onBack) { Text("Back") }
            Spacer(Modifier.weight(1f))
            if (step < ONBOARDING_STEPS - 1) {
                Button(onClick = actions.onNext) { Text("Next") }
            } else {
                Button(onClick = actions.onFinish, modifier = Modifier.height(48.dp)) { Text("Get started") }
            }
        }
    }
}

@Composable
private fun LookStep(settings: LauncherSettings, actions: OnboardingActions) {
    Text("Pick a look", style = MaterialTheme.typography.headlineSmall)
    Text("Themes change every screen. You can change this any time in Settings.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    ThemePicker(settings.appTheme, settings.themeMode, actions.onTheme)
    if (settings.appTheme.supportsLight) {
        DashCard("Light or dark") {
            CardSegments(
                listOf(ThemeMode.SYSTEM to "Like the phone", ThemeMode.LIGHT to "Light", ThemeMode.DARK to "Dark"),
                settings.themeMode,
                actions.onMode,
            )
        }
    }
    DashCard("Home screen") {
        HomeLayoutChoice(settings.homeLayoutIn(BuildConfig.DRAWER_STYLES), actions.onLayout)
        Text(settings.homeLayoutIn(BuildConfig.DRAWER_STYLES).description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun PrivacyStep(settings: LauncherSettings, actions: OnboardingActions) {
    Text("Your privacy", style = MaterialTheme.typography.headlineSmall)
    Fact(Icons.Rounded.ManageAccounts, "No account", "Nothing to sign in to, nothing to sync.")
    Fact(Icons.Rounded.CloudOff, "The assistant runs on this phone", "What you type and what it answers never leave the phone.")
    Fact(Icons.Rounded.Lock, "Your data stays here", "It isn't in Android's cloud backup. You can export it yourself, encrypted.")
    Fact(Icons.Rounded.NotificationsOff, "Notifications are left alone", "The notification digest stays off until you turn it on.")
    DashCard(null) {
        CardSwitch("Assistant memory", "Saves what you ask it to remember, on this phone.", settings.assistantMemory, actions.onMemory)
        CardSwitch("Technical log", "Timings and error types for troubleshooting, never what you type.", settings.technicalLogs, actions.onLogs)
    }
}

@Composable
private fun ReadyStep() {
    Text("Ready", style = MaterialTheme.typography.headlineSmall)
    Fact(Icons.Rounded.Download, "Next: the AI model", "A one-time download of about 1 GB (Wi-Fi recommended). The launcher works while it downloads.")
    Fact(Icons.Rounded.SwapHoriz, "Coming from another phone?", "Import your profile later in Settings ▸ Privacy & data ▸ User profile.")
    Text(
        "Tip: long-press the home screen for widgets, quick controls and every feature.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun Fact(icon: ImageVector, title: String, body: String) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(icon, null, Modifier.size(22.dp).padding(top = 2.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.size(14.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
