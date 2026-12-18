package com.ailauncher.presentation.command

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SpaceDashboard
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ailauncher.domain.model.AppInfo
import com.ailauncher.domain.model.CommandCenter
import com.ailauncher.presentation.components.AppGridTile
import com.ailauncher.presentation.components.LauncherTextField
import com.ailauncher.presentation.components.OriginPopup
import com.ailauncher.presentation.components.floatingCardColor
import com.ailauncher.presentation.theme.LauncherTheme
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/** What the Command Center shows, already worked out (see [CommandCenter]). */
data class CommandCenterInfo(
    val now: ZonedDateTime,
    val use24Hour: Boolean,
    val battery: String?,
    val charging: Boolean,
    val favourites: List<AppInfo>,
    val recents: List<AppInfo>,
    /** Everything that can be searched by name. */
    val apps: Collection<AppInfo>,
    val shortcuts: List<CommandCenter.Shortcut>,
)

/**
 * COMMAND_CENTER (1.26): one floating panel with the command bar, favourite and recent apps, the
 * time and battery, and shortcuts to Android's own panels and the launcher's editors. It is drawn
 * in the launcher's own window (no overlay permission), rises from the bottom, and closes with
 * Back (following the predictive gesture), a tap outside or a drag down.
 */
@Composable
fun CommandCenterPanel(
    info: CommandCenterInfo,
    onLaunch: (AppInfo, Rect) -> Unit,
    onAsk: (String) -> Unit,
    onShortcut: (CommandCenter.Shortcut) -> Unit,
    onDismissed: () -> Unit,
    query: TextFieldState = rememberTextFieldState(),
) {
    OriginPopup(
        origin = null,
        onDismissed = onDismissed,
        alignment = Alignment.BottomCenter,
        dragToDismiss = true,
        modifier = Modifier
            .systemBarsPadding()
            .padding(horizontal = 12.dp, vertical = 12.dp)
            .widthIn(max = 520.dp)
            .fillMaxWidth(),
    ) { dismiss ->
        CommandCenterContent(
            info = info,
            query = query,
            onLaunch = { app, bounds ->
                onLaunch(app, bounds)
                onDismissed()
            },
            onAsk = { text ->
                onAsk(text)
                onDismissed()
            },
            onShortcut = { shortcut ->
                onShortcut(shortcut)
                dismiss()
            },
        )
    }
}

/** The Command Center's card, without the opening motion (also used by the screenshot tests). */
@Composable
fun CommandCenterContent(
    info: CommandCenterInfo,
    query: TextFieldState,
    onLaunch: (AppInfo, Rect) -> Unit,
    onAsk: (String) -> Unit,
    onShortcut: (CommandCenter.Shortcut) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LauncherTheme.tokens
    val scheme = MaterialTheme.colorScheme
    val typed = query.text.toString()
    val matches = remember(typed, info.apps) { CommandCenter.matches(typed, info.apps) }
    Surface(
        shape = RoundedCornerShape(tokens.radii.xl + 4.dp),
        color = floatingCardColor(),
        tonalElevation = 3.dp,
        shadowElevation = 10.dp,
        modifier = modifier,
    ) {
        Column(
            Modifier
                .heightIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 10.dp, bottom = 16.dp),
        ) {
            // The handle says the card can be dragged down.
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(scheme.onSurfaceVariant.copy(alpha = 0.4f)),
            )
            Spacer(Modifier.height(10.dp))
            StatusLine(info)
            Spacer(Modifier.height(12.dp))
            val submit = {
                val text = query.text.toString().trim()
                if (text.isNotEmpty()) onAsk(text)
            }
            LauncherTextField(
                state = query,
                placeholder = "Ask Aura or find an app",
                leadingContent = { Icon(Icons.Rounded.AutoAwesome, null, tint = scheme.primary) },
                trailingContent = {
                    if (typed.isNotBlank()) {
                        IconButton(onClick = submit) { Icon(Icons.AutoMirrored.Rounded.Send, "Ask Aura") }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                onKeyboardAction = { submit() },
                modifier = Modifier.fillMaxWidth(),
            )
            if (typed.isNotBlank()) {
                Section(if (matches.isEmpty()) "No app by that name · Send asks Aura" else "Apps")
                AppRow(matches, onLaunch)
            } else {
                if (info.favourites.isNotEmpty()) {
                    Section("Favourites")
                    AppRow(info.favourites, onLaunch)
                }
                if (info.recents.isNotEmpty()) {
                    Section("Recent")
                    AppRow(info.recents, onLaunch)
                }
            }
            Section("Shortcuts")
            info.shortcuts.chunked(SHORTCUT_COLUMNS).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { shortcut -> ShortcutTile(shortcut, { onShortcut(shortcut) }, Modifier.weight(1f)) }
                    repeat(SHORTCUT_COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

private const val SHORTCUT_COLUMNS = 4

@Composable
private fun StatusLine(info: CommandCenterInfo) {
    val scheme = MaterialTheme.colorScheme
    val locale = LocalConfiguration.current.locales[0]
    val time = info.now.format(DateTimeFormatter.ofPattern(if (info.use24Hour) "HH:mm" else "h:mm", locale))
    val date = info.now.format(DateTimeFormatter.ofPattern("EEE d MMM", locale))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(time, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Medium)
        Spacer(Modifier.width(10.dp))
        Text(date, style = MaterialTheme.typography.titleSmall, color = scheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        info.battery?.let { battery ->
            Icon(
                if (info.charging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(battery, style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Section(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, top = 14.dp, bottom = 4.dp).semantics { heading() },
    )
}

@Composable
private fun AppRow(apps: List<AppInfo>, onLaunch: (AppInfo, Rect) -> Unit) {
    if (apps.isEmpty()) return
    Row(Modifier.fillMaxWidth()) {
        apps.take(CommandCenter.MAX_FAVOURITES).forEach { app ->
            AppGridTile(
                app = app,
                onClick = { bounds -> onLaunch(app, bounds) },
                onLongClick = {},
                iconSize = 48.dp,
                modifier = Modifier.weight(1f),
            )
        }
        repeat(CommandCenter.MAX_FAVOURITES - apps.size.coerceAtMost(CommandCenter.MAX_FAVOURITES)) { Spacer(Modifier.weight(1f)) }
    }
}

@Composable
private fun ShortcutTile(shortcut: CommandCenter.Shortcut, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier
            .clip(RoundedCornerShape(LauncherTheme.tokens.radii.l))
            .background(scheme.surfaceContainerHighest)
            .clickable(role = Role.Button, onClickLabel = "Open ${shortcut.label}", onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(shortcut.icon, null, tint = scheme.primary)
        Spacer(Modifier.height(4.dp))
        Text(
            shortcut.label,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

internal val CommandCenter.Shortcut.icon: ImageVector
    get() = when (this) {
        CommandCenter.Shortcut.INTERNET -> Icons.Rounded.Wifi
        CommandCenter.Shortcut.BLUETOOTH -> Icons.Rounded.Bluetooth
        CommandCenter.Shortcut.DISPLAY -> Icons.Rounded.BrightnessMedium
        CommandCenter.Shortcut.BATTERY -> Icons.Rounded.BatteryStd
        CommandCenter.Shortcut.SOUND -> Icons.AutoMirrored.Rounded.VolumeUp
        CommandCenter.Shortcut.WALLPAPER -> Icons.Rounded.Wallpaper
        CommandCenter.Shortcut.CLOCK -> Icons.Rounded.Schedule
        CommandCenter.Shortcut.THEME -> Icons.Rounded.Palette
    }

/** The Command Center's menu entry and gesture label. */
val CommandCenterIcon: ImageVector get() = Icons.Rounded.SpaceDashboard
