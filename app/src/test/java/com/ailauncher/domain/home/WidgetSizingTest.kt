package com.ailauncher.domain.home

import com.ailauncher.domain.model.GridPosition
import com.ailauncher.domain.model.HomeItem
import com.ailauncher.domain.model.HomeItemContent
import com.ailauncher.domain.model.LauncherWidgetConfig
import com.ailauncher.domain.model.LauncherWidgetKind
import com.ailauncher.domain.model.WidgetDensity
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** WIDGET_KIT (1.20): which density a widget draws at, its previews, and where a style goes. */
class WidgetSizingTest {

    @Test
    fun theSpaceDecidesTheMostAWidgetCanShow() {
        // One home row (about 90 dp inside), a narrow 1 × 1, two rows and three rows.
        assertThat(WidgetSizing.fit(350, 90)).isEqualTo(WidgetDensity.COMPACT)
        assertThat(WidgetSizing.fit(80, 90)).isEqualTo(WidgetDensity.MINIMAL)
        assertThat(WidgetSizing.fit(350, 40)).isEqualTo(WidgetDensity.MINIMAL)
        assertThat(WidgetSizing.fit(350, 190)).isEqualTo(WidgetDensity.STANDARD)
        assertThat(WidgetSizing.fit(350, 290)).isEqualTo(WidgetDensity.EXPANDED)
        // The edges belong to the larger density.
        assertThat(WidgetSizing.fit(WidgetSizing.MINIMAL_BELOW_WIDTH, WidgetSizing.MINIMAL_BELOW_HEIGHT)).isEqualTo(WidgetDensity.COMPACT)
        assertThat(WidgetSizing.fit(200, WidgetSizing.COMPACT_BELOW_HEIGHT)).isEqualTo(WidgetDensity.STANDARD)
        assertThat(WidgetSizing.fit(200, WidgetSizing.STANDARD_BELOW_HEIGHT)).isEqualTo(WidgetDensity.EXPANDED)
    }

    @Test
    fun autoFollowsTheSizeButExpandsOnlyWhenWide() {
        assertThat(WidgetSizing.resolve(WidgetDensity.AUTO, 350, 90)).isEqualTo(WidgetDensity.COMPACT)
        assertThat(WidgetSizing.resolve(WidgetDensity.AUTO, 350, 290)).isEqualTo(WidgetDensity.EXPANDED)
        // A tall, narrow widget (2 × 3) has height for more but not the width.
        assertThat(WidgetSizing.resolve(WidgetDensity.AUTO, 170, 290)).isEqualTo(WidgetDensity.STANDARD)
        assertThat(WidgetSizing.resolve(WidgetDensity.AUTO, 80, 290)).isEqualTo(WidgetDensity.MINIMAL)
    }

    @Test
    fun aChosenDensityStepsDownToWhatFitsButNeverUp() {
        // Expanded in one row draws as Compact; Minimal stays Minimal however big.
        assertThat(WidgetSizing.resolve(WidgetDensity.EXPANDED, 350, 90)).isEqualTo(WidgetDensity.COMPACT)
        assertThat(WidgetSizing.resolve(WidgetDensity.MINIMAL, 350, 290)).isEqualTo(WidgetDensity.MINIMAL)
        assertThat(WidgetSizing.resolve(WidgetDensity.COMPACT, 350, 290)).isEqualTo(WidgetDensity.COMPACT)
        // A chosen Expanded keeps Expanded in a tall narrow widget (Auto would not).
        assertThat(WidgetSizing.resolve(WidgetDensity.EXPANDED, 170, 290)).isEqualTo(WidgetDensity.EXPANDED)
        // Never Auto, whatever the size.
        listOf(10, 60, 100, 200, 400).forEach { w ->
            listOf(10, 60, 100, 200, 400).forEach { h ->
                WidgetDensity.entries.forEach { chosen ->
                    val shown = WidgetSizing.resolve(chosen, w, h)
                    assertThat(shown).isNotEqualTo(WidgetDensity.AUTO)
                    assertThat(shown.rank).isAtMost(WidgetSizing.fit(w, h).rank)
                }
            }
        }
    }

    @Test
    fun previewsShowTheSmallestTheUsualAndALargeSize() {
        // Clock: 2 × 1 at the least, 4 × 1 usually.
        assertThat(WidgetSizing.previewSpans(2, 1, 4, 1)).containsExactly(2 to 1, 4 to 1, 4 to 3).inOrder()
        // Up next: usual 4 × 2, so the large one is 4 × 3.
        assertThat(WidgetSizing.previewSpans(2, 1, 4, 2)).containsExactly(2 to 1, 4 to 2, 4 to 3).inOrder()
        // No repeats when the smallest is the usual size; never wider than the grid.
        assertThat(WidgetSizing.previewSpans(4, 1, 4, 1)).containsExactly(4 to 1, 4 to 3).inOrder()
        assertThat(WidgetSizing.previewSpans(6, 1, 6, 1, columns = 5)).containsExactly(5 to 1, 5 to 3).inOrder()
        // A tall usual size gets one more row.
        assertThat(WidgetSizing.previewSpans(2, 2, 4, 3)).containsExactly(2 to 2, 4 to 3, 4 to 4).inOrder()
    }

    private fun widget(id: Long, kind: LauncherWidgetKind) =
        HomeItem(id, GridPosition(page = 0, x = 0, y = id.toInt(), spanX = 4, spanY = 1), HomeItemContent.LauncherWidget(LauncherWidgetConfig(kind)))

    @Test
    fun aStyleGoesToTheWidgetItsGroupOrEveryLauncherWidget() {
        val todo = widget(1, LauncherWidgetKind.TODO_LIST)
        val today = widget(2, LauncherWidgetKind.TODAY)
        val system = widget(3, LauncherWidgetKind.SYSTEM_STATUS)
        val battery = widget(4, LauncherWidgetKind.BATTERY)
        val clock = widget(5, LauncherWidgetKind.CLOCK)
        val app = HomeItem(6, GridPosition(page = 0, x = 0, y = 6), HomeItemContent.App("com.example/.Main"))
        val android = HomeItem(7, GridPosition(page = 1, x = 0, y = 0), HomeItemContent.Widget(42, "com.example/.Widget"))
        val items = listOf(todo, today, system, battery, clock, app, android)

        assertThat(WidgetStyling.targets(items, battery, WidgetApplyScope.THIS)).containsExactly(battery)
        assertThat(WidgetStyling.targets(items, battery, WidgetApplyScope.GROUP)).containsExactly(system, battery)
        assertThat(WidgetStyling.targets(items, todo, WidgetApplyScope.GROUP)).containsExactly(todo, today)
        assertThat(WidgetStyling.targets(items, clock, WidgetApplyScope.GROUP)).containsExactly(clock)
        // Apps and Android's own widgets never take a launcher style.
        assertThat(WidgetStyling.targets(items, clock, WidgetApplyScope.ALL)).containsExactly(todo, today, system, battery, clock)
        assertThat(WidgetStyling.targets(items, app, WidgetApplyScope.ALL)).isEmpty()
        assertThat(WidgetStyling.targets(items, android, WidgetApplyScope.THIS)).isEmpty()
    }
}
