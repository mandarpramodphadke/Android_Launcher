package com.ailauncher.presentation.quick

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShortText
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.ailauncher.data.actions.DeviceSettingsController
import com.ailauncher.domain.ai.LlmEngine
import com.ailauncher.domain.ai.ToggleState
import com.ailauncher.domain.model.EngineState
import com.ailauncher.domain.model.ThemeMode
import com.ailauncher.domain.repository.SettingsRepository
import com.ailauncher.presentation.theme.LauncherTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/*
 * TECH_UI (1.15): quick controls, a panel of the switches people reach for most, from a gesture
 * or the home screen's menu. Android doesn't let apps switch Wi-Fi, Bluetooth or brightness
 * themselves, so those open Android's own panel or settings page; everything here works without
 * a new permission.
 */

data class QuickState(
    val torch: Boolean? = null,
    val dnd: Boolean? = null,
    val dndAccess: Boolean = false,
    val minimal: Boolean = false,
    val dark: Boolean = false,
    val darkSwitchable: Boolean = true,
    val modelLoaded: Boolean = false,
    val modelBusy: Boolean = false,
    val hasModel: Boolean = true,
)

@HiltViewModel
class QuickControlsViewModel @Inject constructor(
    private val device: DeviceSettingsController,
    private val settings: SettingsRepository,
    private val engine: LlmEngine,
) : ViewModel() {
    private val deviceState = MutableStateFlow(QuickState())

    val state: StateFlow<QuickState> = combine(deviceState, settings.launcherSettings, engine.state) { d, s, e ->
        d.copy(
            minimal = s.minimalMode,
            dark = s.themeMode == ThemeMode.DARK,
            darkSwitchable = s.appTheme.supportsLight,
            modelLoaded = e is EngineState.Ready || e is EngineState.Generating,
            modelBusy = e is EngineState.Loading || e is EngineState.Generating,
            hasModel = e !is EngineState.NoModel && e !is EngineState.Unsupported,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), QuickState())

    /** Reads what Android can change behind our back (the torch, Do Not Disturb). */
    fun refresh() {
        deviceState.value = deviceState.value.copy(torch = device.torchState(), dnd = device.doNotDisturbOn(), dndAccess = device.hasDndAccess)
    }

    fun toggleTorch() {
        device.setTorch(ToggleState.TOGGLE)?.let { on -> deviceState.value = deviceState.value.copy(torch = on) }
    }

    fun toggleDnd() {
        val on = device.setDoNotDisturb(ToggleState.TOGGLE)
        if (on == null) device.openDndAccessSettings() else deviceState.value = deviceState.value.copy(dnd = on)
    }

    fun internet() = device.openInternetPanel()
    fun bluetooth() = device.openBluetoothSettings()
    fun volume() = device.openVolumePanel()
    fun display() = device.openDisplaySettings()
    fun batterySaver() = device.openBatterySaverSettings()

    fun toggleMinimal() {
        viewModelScope.launch { settings.updateLauncherSettings { it.copy(minimalMode = !it.minimalMode) } }
    }

    fun toggleDark() {
        viewModelScope.launch {
            settings.updateLauncherSettings { s -> s.copy(themeMode = if (s.themeMode == ThemeMode.DARK) ThemeMode.LIGHT else ThemeMode.DARK) }
        }
    }

    fun toggleModel() {
        val s = state.value
        if (!s.hasModel || s.modelBusy) return
        viewModelScope.launch { if (s.modelLoaded) engine.unload() else engine.preload() }
    }
}

@Composable
fun QuickControlsSheet(
    onDismiss: () -> Unit,
    onOpenFeatureHub: () -> Unit,
    viewModel: QuickControlsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    LaunchedEffect(Unit) { viewModel.refresh() }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        QuickControlsContent(
            state,
            QuickActions(
                torch = viewModel::toggleTorch,
                dnd = viewModel::toggleDnd,
                internet = viewModel::internet,
                bluetooth = viewModel::bluetooth,
                volume = viewModel::volume,
                display = viewModel::display,
                batterySaver = viewModel::batterySaver,
                minimal = viewModel::toggleMinimal,
                dark = viewModel::toggleDark,
                model = viewModel::toggleModel,
                featureHub = {
                    onDismiss()
                    onOpenFeatureHub()
                },
            ),
        )
    }
}

internal data class QuickActions(
    val torch: () -> Unit = {},
    val dnd: () -> Unit = {},
    val internet: () -> Unit = {},
    val bluetooth: () -> Unit = {},
    val volume: () -> Unit = {},
    val display: () -> Unit = {},
    val batterySaver: () -> Unit = {},
    val minimal: () -> Unit = {},
    val dark: () -> Unit = {},
    val model: () -> Unit = {},
    val featureHub: () -> Unit = {},
)

@Composable
internal fun QuickControlsContent(state: QuickState, actions: QuickActions) {
    Column(Modifier.navigationBarsPadding().padding(horizontal = 16.dp)) {
        Text("Quick controls", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(12.dp))
        val tiles = buildList {
            if (state.torch != null) add(QuickTile(Icons.Rounded.FlashlightOn, "Flashlight", onOff(state.torch), state.torch, actions.torch))
            add(QuickTile(Icons.Rounded.DoNotDisturbOn, "Do Not Disturb", if (state.dndAccess) onOff(state.dnd == true) else "Allow access", state.dnd == true, actions.dnd))
            add(QuickTile(Icons.Rounded.Wifi, "Internet", "Wi-Fi and data", null, actions.internet))
            add(QuickTile(Icons.Rounded.Bluetooth, "Bluetooth", "Settings", null, actions.bluetooth))
            add(QuickTile(Icons.AutoMirrored.Rounded.VolumeUp, "Volume", "Sound levels", null, actions.volume))
            add(QuickTile(Icons.Rounded.BrightnessMedium, "Display", "Brightness, rotation", null, actions.display))
            add(QuickTile(Icons.Rounded.BatterySaver, "Battery saver", "Settings", null, actions.batterySaver))
            add(QuickTile(Icons.AutoMirrored.Rounded.ShortText, "Minimal home", onOff(state.minimal), state.minimal, actions.minimal))
            if (state.darkSwitchable) add(QuickTile(Icons.Rounded.DarkMode, "Dark theme", onOff(state.dark), state.dark, actions.dark))
            if (state.hasModel) {
                add(
                    QuickTile(
                        Icons.Rounded.Memory,
                        "AI model",
                        when {
                            state.modelBusy -> "Busy"
                            state.modelLoaded -> "Loaded · tap to free RAM"
                            else -> "Not loaded · tap to load"
                        },
                        state.modelLoaded,
                        actions.model,
                    ),
                )
            }
        }
        tiles.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(bottom = 10.dp)) {
                row.forEach { QuickTileView(it, Modifier.weight(1f).fillMaxHeight()) }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        TextButton(onClick = actions.featureHub, modifier = Modifier.align(Alignment.End)) {
            Icon(Icons.Rounded.Apps, null, Modifier.size(18.dp))
            Spacer(Modifier.size(6.dp))
            Text("All features")
        }
        Spacer(Modifier.height(8.dp))
    }
}

private fun onOff(on: Boolean) = if (on) "On" else "Off"

private data class QuickTile(val icon: ImageVector, val title: String, val subtitle: String, val on: Boolean?, val onClick: () -> Unit)

@Composable
private fun QuickTileView(tile: QuickTile, modifier: Modifier) {
    val on = tile.on == true
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = tile.onClick,
        shape = RoundedCornerShape(LauncherTheme.tokens.radii.l),
        color = if (on) scheme.primaryContainer else scheme.surfaceContainerHigh,
        contentColor = if (on) scheme.onPrimaryContainer else scheme.onSurface,
        modifier = modifier.semantics {
            role = if (tile.on != null) Role.Switch else Role.Button
            tile.on?.let { stateDescription = if (it) "On" else "Off" }
        },
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(tile.icon, null, Modifier.size(22.dp))
            Spacer(Modifier.size(12.dp))
            Column {
                Text(tile.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    tile.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (on) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
