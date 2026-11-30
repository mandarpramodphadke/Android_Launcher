package com.ailauncher.presentation.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.ailauncher.BuildConfig
import com.ailauncher.domain.model.AppInfo
import com.ailauncher.domain.model.LauncherSettings
import com.ailauncher.presentation.components.AppIcon

/**
 * NOTIFICATION_CONTROLS (1.9, full version first): how long the digest keeps notifications,
 * pausing it, and apps it leaves out. Shown while the digest is on.
 */
internal fun LazyListScope.notificationControlSettings(
    settings: LauncherSettings,
    onRetention: (Int) -> Unit,
    onPause: (Boolean) -> Unit,
    onPickApps: () -> Unit,
) {
    if (!BuildConfig.NOTIFICATION_CONTROLS) return
    item {
        ChoiceSetting(
            "Keep notifications for",
            LauncherSettings.DIGEST_HOUR_CHOICES.map { it to retentionLabel(it) },
            settings.digestRetentionHours,
            onRetention,
        )
    }
    item {
        SwitchSetting(
            "Pause the digest",
            "Nothing new is recorded. What is already here is kept until it expires",
            settings.digestPaused,
            onPause,
        )
    }
    item {
        val count = settings.digestBlockedApps.size
        ActionSetting(
            "Apps left out",
            when (count) {
                0 -> "None. Pick apps whose notifications are never recorded"
                1 -> "1 app. Its notifications are never recorded"
                else -> "$count apps. Their notifications are never recorded"
            },
            onClick = onPickApps,
        )
    }
}

/** "6 hours", "24 hours", "3 days". */
internal fun retentionLabel(hours: Int): String = when {
    hours % 24 == 0 && hours > 24 -> "${hours / 24} days"
    else -> "$hours hours"
}

/** The digest switch's subtitle while it is on and allowed. */
internal fun digestOnSubtitle(settings: LauncherSettings): String {
    if (!BuildConfig.NOTIFICATION_CONTROLS) return "On-device only · deleted after 24 hours"
    val kept = "deleted after ${retentionLabel(settings.digestRetentionHours)}"
    return if (settings.digestPaused) "Paused · nothing new is recorded · $kept" else "On-device only · $kept"
}

/** Checkboxes for the apps the digest leaves out; leaving one out deletes what it stored. */
@Composable
internal fun DigestAppsDialog(apps: List<AppInfo>, blocked: Set<String>, onToggle: (String, Boolean) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Apps left out") },
        text = {
            LazyColumn(Modifier.heightIn(max = 460.dp)) {
                item {
                    Text(
                        "Notifications from these apps are never recorded. Leaving an app out also deletes what the digest kept from it.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
                items(apps, key = { it.packageName }) { app ->
                    val out = app.packageName in blocked
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Checkbox) { onToggle(app.packageName, !out) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        AppIcon(app, 32.dp)
                        Text(app.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        // The row handles the click, so screen readers announce one checkbox.
                        Checkbox(checked = out, onCheckedChange = null)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}
