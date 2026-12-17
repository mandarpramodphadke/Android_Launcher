package com.ailauncher.presentation.command

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ailauncher.data.actions.DeviceSettingsController
import com.ailauncher.data.system.BatteryMonitor
import com.ailauncher.domain.model.BatteryGlance
import com.ailauncher.domain.model.CommandCenter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * COMMAND_CENTER (1.26): the battery reading (only while the panel is open: the battery broadcast
 * is listened to while something collects it) and the shortcuts that open Android's own panels.
 */
@HiltViewModel
class CommandCenterViewModel @Inject constructor(
    private val device: DeviceSettingsController,
    batteryMonitor: BatteryMonitor,
) : ViewModel() {

    val battery: StateFlow<BatteryGlance?> = batteryMonitor.battery
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MILLIS), null)

    /**
     * Opens the Android panel or settings page behind [shortcut]; false when it is one the home
     * screen handles itself (wallpaper, clock style, theme) or the phone has no such page.
     */
    fun open(shortcut: CommandCenter.Shortcut): Boolean = when (shortcut) {
        CommandCenter.Shortcut.INTERNET -> device.openInternetPanel()
        CommandCenter.Shortcut.BLUETOOTH -> device.openBluetoothSettings()
        CommandCenter.Shortcut.DISPLAY -> device.openDisplaySettings()
        CommandCenter.Shortcut.BATTERY -> device.openBatterySaverSettings()
        CommandCenter.Shortcut.SOUND -> device.openVolumePanel()
        CommandCenter.Shortcut.WALLPAPER, CommandCenter.Shortcut.CLOCK, CommandCenter.Shortcut.THEME -> false
    }

    private companion object {
        const val STOP_AFTER_MILLIS = 1_000L
    }
}
