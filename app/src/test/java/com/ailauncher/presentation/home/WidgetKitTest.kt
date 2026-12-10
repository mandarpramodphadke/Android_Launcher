package com.ailauncher.presentation.home

import androidx.compose.material3.Typography
import androidx.compose.ui.graphics.Color
import com.ailauncher.domain.model.WidgetDensity
import com.ailauncher.presentation.TechFixture
import com.ailauncher.presentation.theme.StudioColors
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** WIDGET_KIT (1.20): the one-line summaries, readable accents and text sizes. */
class WidgetKitTest {
    private val glance = TechFixture.glance

    @Test
    fun theBatteryWidgetSaysOnlyWhatThePhoneReports() {
        assertThat(WidgetSummaries.battery(null)).isEqualTo("Reading the battery…")
        assertThat(WidgetSummaries.battery(glance)).isEqualTo("64% · On battery")
        assertThat(WidgetSummaries.battery(glance.copy(charging = true))).isEqualTo("64% · Charging")
        assertThat(WidgetSummaries.battery(glance.copy(powerSaver = true))).isEqualTo("64% · Battery saver on")
        assertThat(WidgetSummaries.battery(glance.copy(batteryPercent = null))).isEqualTo("Battery level not reported")
        assertThat(WidgetSummaries.batteryDetails(glance)).isEqualTo("41.5 °C · health Good")
        // Missing readings are left out, never made up.
        assertThat(WidgetSummaries.batteryDetails(glance.copy(batteryHealth = "Unknown"))).isEqualTo("41.5 °C")
        assertThat(WidgetSummaries.batteryDetails(glance.copy(batteryTempC = null, batteryHealth = null))).isEqualTo("Temperature not reported")
    }

    @Test
    fun minimalLinesSumUpEachWidget() {
        assertThat(WidgetSummaries.todos(null, 0, 0)).isEqualTo("To-dos · all done")
        assertThat(WidgetSummaries.todos("Work", 5, 2)).isEqualTo("Work · 5 open · 2 due today")
        assertThat(WidgetSummaries.todos("Work", 3, 0)).isEqualTo("Work · 3 open")
        assertThat(WidgetSummaries.system(glance)).isEqualTo("CPU 38% · RAM 71% · BAT 64% · DISK 88%")
        assertThat(WidgetSummaries.system(glance.copy(cpuPercent = null, storageUsedPercent = null, charging = true))).isEqualTo("RAM 71% · BAT 64%+")
        assertThat(WidgetSummaries.system(null)).isEqualTo("Reading the phone…")
        assertThat(WidgetSummaries.ai(TechFixture.ai)).isEqualTo("Qwen3 1.7B · Loaded")
        assertThat(WidgetSummaries.ai(null)).isEqualTo("No model yet")
        assertThat(WidgetSummaries.health(null)).isEqualTo("Reading the phone…")
        assertThat(WidgetSummaries.routine(null)).isEqualTo("Your daily routine")
    }

    @Test
    fun everyAccentStaysReadableOnLightAndDarkWidgets() {
        val grounds = listOf(Color.White, Color(0xFF15161A), Color(0xFF1F2933), Color(0xFFE7E0D3), Color(0xFF6B8CA8))
        StudioColors.ACCENTS.forEach { rgb ->
            grounds.forEach { ground ->
                assertThat(StudioColors.contrast(widgetAccent(rgb, ground), ground)).isAtLeast(3.0)
            }
        }
    }

    @Test
    fun textSizesScaleEveryStyle() {
        val base = Typography()
        assertThat(base.scaled(1f)).isSameInstanceAs(base)
        val large = base.scaled(1.15f)
        assertThat(large.bodyLarge.fontSize.value).isWithin(0.01f).of(base.bodyLarge.fontSize.value * 1.15f)
        assertThat(large.labelSmall.fontSize.value).isWithin(0.01f).of(base.labelSmall.fontSize.value * 1.15f)
        assertThat(large.displayLarge.lineHeight.value).isWithin(0.01f).of(base.displayLarge.lineHeight.value * 1.15f)
    }

    @Test
    fun theSpecHidesTheTitleBelowStandard() {
        assertThat(WidgetSpec(WidgetDensity.STANDARD).header).isTrue()
        assertThat(WidgetSpec(WidgetDensity.EXPANDED).header).isTrue()
        assertThat(WidgetSpec(WidgetDensity.COMPACT).header).isFalse()
        assertThat(WidgetSpec(WidgetDensity.MINIMAL).header).isFalse()
        assertThat(WidgetSpec(WidgetDensity.EXPANDED, showTitle = false).header).isFalse()
    }
}
