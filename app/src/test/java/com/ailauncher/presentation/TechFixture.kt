package com.ailauncher.presentation

import com.ailauncher.domain.model.GridPosition
import com.ailauncher.domain.model.HomeItem
import com.ailauncher.domain.model.HomeItemContent
import com.ailauncher.domain.model.LauncherWidgetConfig
import com.ailauncher.domain.model.LauncherWidgetKind
import com.ailauncher.domain.system.SystemGlance
import com.ailauncher.domain.ui.StatusLevel
import com.ailauncher.presentation.home.AiGlance
import com.ailauncher.presentation.home.LauncherWidgetData
import com.ailauncher.presentation.quick.QuickState

/** Made-up readings for the 1.15 screenshots (dashboard widgets, status line, quick controls). */
object TechFixture {
    private const val GB = 1_000_000_000L

    val glance = SystemGlance(
        cpuPercent = 38,
        ramUsedPercent = 71,
        ramFreeBytes = 3_400_000_000L,
        lowMemory = false,
        batteryPercent = 64,
        charging = false,
        batteryTempC = 41.5f,
        batteryHealth = "Good",
        storageFreeBytes = 23 * GB,
        storageUsedPercent = 88,
        thermalLevel = 1,
        thermalLabel = "Light",
        powerSaver = false,
    )

    val ai = AiGlance("Qwen3 1.7B", "Loaded", StatusLevel.GOOD, 14.2f, "CPU")

    val widgetData = LauncherWidgetData(system = glance, ai = ai)

    /** Page 1: AI status and system status; page 2: device health and the compact system row. */
    val homeItems = listOf(
        HomeItem(1, GridPosition(page = 0, x = 0, y = 2, spanX = 4, spanY = 1), HomeItemContent.LauncherWidget(LauncherWidgetConfig(LauncherWidgetKind.AI_STATUS))),
        HomeItem(2, GridPosition(page = 0, x = 0, y = 3, spanX = 4, spanY = 2), HomeItemContent.LauncherWidget(LauncherWidgetConfig(LauncherWidgetKind.SYSTEM_STATUS))),
        HomeItem(3, GridPosition(page = 1, x = 0, y = 0, spanX = 4, spanY = 2), HomeItemContent.LauncherWidget(LauncherWidgetConfig(LauncherWidgetKind.DEVICE_HEALTH))),
        HomeItem(4, GridPosition(page = 1, x = 0, y = 2, spanX = 4, spanY = 1), HomeItemContent.LauncherWidget(LauncherWidgetConfig(LauncherWidgetKind.SYSTEM_STATUS))),
    )

    val quick = QuickState(torch = false, dnd = true, dndAccess = true, minimal = false, dark = true, darkSwitchable = false, modelLoaded = true)
}
