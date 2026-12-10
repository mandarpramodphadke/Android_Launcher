package com.ailauncher.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** WIDGET_STYLES (1.17) and WIDGET_KIT (1.20): a widget's look is stored with it, and old widgets read as before. */
class WidgetStyleTest {

    @Test
    fun oldWidgetsReadAsBeforeAndDefaultStylesWriteTheOldWay() {
        assertThat(LauncherWidgetConfig.decode("todo_list")).isEqualTo(LauncherWidgetConfig(LauncherWidgetKind.TODO_LIST))
        assertThat(LauncherWidgetConfig.decode("todo_list:Shopping")).isEqualTo(LauncherWidgetConfig(LauncherWidgetKind.TODO_LIST, "Shopping"))
        assertThat(LauncherWidgetConfig(LauncherWidgetKind.TODO_LIST, "Shopping").encode()).isEqualTo("todo_list:Shopping")
        assertThat(LauncherWidgetConfig(LauncherWidgetKind.DAY_ROUTINE).encode()).isEqualTo("day_routine")
    }

    @Test
    fun stylesRoundTripWithAnyListName() {
        val style = WidgetStyle(WidgetShape.SQUARE, WidgetBackground.COLOR, 0x1E3A5F, 70)
        val config = LauncherWidgetConfig(LauncherWidgetKind.TODO_LIST, "Work: Q4 ~ urgent, part 2", style)
        val text = config.encode()
        assertThat(text).isEqualTo("todo_list~s=SQUARE,b=COLOR,c=1E3A5F,o=70:Work: Q4 ~ urgent, part 2")
        assertThat(LauncherWidgetConfig.decode(text)).isEqualTo(config)
        listOf(WidgetBackground.GLASS, WidgetBackground.TRANSPARENT, WidgetBackground.THEME).forEach { b ->
            WidgetShape.entries.forEach { s ->
                val c = LauncherWidgetConfig(LauncherWidgetKind.DAY_ROUTINE, style = WidgetStyle(s, b))
                assertThat(LauncherWidgetConfig.decode(c.encode())).isEqualTo(c)
            }
        }
    }

    @Test
    fun brokenOrUnknownStylePartsFallBackToTheDefault() {
        val c = LauncherWidgetConfig.decode("today~s=HEXAGON,b=COLOR,c=ZZZ,o=500,x=1")!!
        assertThat(c.kind).isEqualTo(LauncherWidgetKind.TODAY)
        assertThat(c.style.shape).isEqualTo(WidgetShape.ROUNDED)
        assertThat(c.style.background).isEqualTo(WidgetBackground.COLOR)
        assertThat(c.style.color).isEqualTo(WidgetStyle.DEFAULT_COLOR)
        assertThat(c.style.opacity).isEqualTo(100)
        assertThat(LauncherWidgetConfig.decode("nope~s=SQUARE")).isNull()
    }

    @Test
    fun theWidgetKitOptionsRoundTripAndOnlyWhatDiffersIsWritten() {
        val style = WidgetStyle(
            shape = WidgetShape.SOFT,
            background = WidgetBackground.GLASS,
            density = WidgetDensity.EXPANDED,
            border = WidgetBorder.ACCENT,
            padding = WidgetPadding.ROOMY,
            textSize = WidgetTextSize.LARGE,
            accent = 0x14B8A6,
            showTitle = false,
            showIcons = false,
            showGraphs = false,
        )
        assertThat(style.encode()).isEqualTo("s=SOFT,b=GLASS,d=EXPANDED,e=ACCENT,p=ROOMY,t=LARGE,a=14B8A6,h=0,i=0,g=0")
        val config = LauncherWidgetConfig(LauncherWidgetKind.UP_NEXT, style = style)
        assertThat(LauncherWidgetConfig.decode(config.encode())).isEqualTo(config)
        // One option at a time, each on its own.
        WidgetDensity.entries.forEach { d -> assertThat(WidgetStyle.decode(WidgetStyle(density = d).encode())).isEqualTo(WidgetStyle(density = d)) }
        WidgetBorder.entries.forEach { e -> assertThat(WidgetStyle.decode(WidgetStyle(border = e).encode())).isEqualTo(WidgetStyle(border = e)) }
        WidgetPadding.entries.forEach { p -> assertThat(WidgetStyle.decode(WidgetStyle(padding = p).encode())).isEqualTo(WidgetStyle(padding = p)) }
        WidgetTextSize.entries.forEach { t -> assertThat(WidgetStyle.decode(WidgetStyle(textSize = t).encode())).isEqualTo(WidgetStyle(textSize = t)) }
        // The defaults write nothing, so a 1.20 widget left alone reads the same in 1.17.
        assertThat(WidgetStyle(density = WidgetDensity.AUTO, border = WidgetBorder.NONE, padding = WidgetPadding.NORMAL).isDefault).isTrue()
        assertThat(LauncherWidgetConfig(LauncherWidgetKind.CLOCK).encode()).isEqualTo("clock")
    }

    @Test
    fun brokenWidgetKitPartsFallBackAndOlderVersionsIgnoreThem() {
        val broken = WidgetStyle.decode("d=HUGE,e=,p=12,t=TINY,a=GGGGGG,h=,i=1,g=yes")
        assertThat(broken.density).isEqualTo(WidgetDensity.AUTO)
        assertThat(broken.border).isEqualTo(WidgetBorder.NONE)
        assertThat(broken.padding).isEqualTo(WidgetPadding.NORMAL)
        assertThat(broken.textSize).isEqualTo(WidgetTextSize.NORMAL)
        assertThat(broken.accent).isNull()
        assertThat(broken.showTitle).isTrue()
        assertThat(broken.showIcons).isTrue()
        assertThat(broken.showGraphs).isTrue()
        // An accent out of range is ignored rather than wrapped.
        assertThat(WidgetStyle.decode("a=1000000").accent).isNull()
        // Keys from 1.17 and 1.20 read together; keys from a later version are skipped.
        val mixed = WidgetStyle.decode("s=SQUARE,b=COLOR,c=1E3A5F,o=70,d=COMPACT,z=9")
        assertThat(mixed).isEqualTo(WidgetStyle(WidgetShape.SQUARE, WidgetBackground.COLOR, 0x1E3A5F, 70, density = WidgetDensity.COMPACT))
    }

    @Test
    fun theNewWidgetsAreGroupedAndMarked() {
        val kit = LauncherWidgetKind.entries.filter { it.kit }
        assertThat(kit).containsExactly(LauncherWidgetKind.CLOCK, LauncherWidgetKind.BATTERY, LauncherWidgetKind.ASK_AI, LauncherWidgetKind.UP_NEXT)
        assertThat(LauncherWidgetKind.entries.map { it.key }).containsNoDuplicates()
        assertThat(LauncherWidgetKind.BATTERY.group).isEqualTo(WidgetGroup.SYSTEM)
        assertThat(LauncherWidgetKind.ASK_AI.group).isEqualTo(LauncherWidgetKind.AI_STATUS.group)
        assertThat(LauncherWidgetKind.CLOCK.group).isEqualTo(WidgetGroup.DAILY)
        assertThat(LauncherWidgetKind.UP_NEXT.group).isEqualTo(WidgetGroup.PRODUCTIVITY)
        // Only the widgets that show live readings turn the readings on.
        assertThat(LauncherWidgetKind.entries.filter { it.readsSystem })
            .containsExactly(LauncherWidgetKind.SYSTEM_STATUS, LauncherWidgetKind.DEVICE_HEALTH, LauncherWidgetKind.BATTERY)
        // Sizes stay inside a four-column grid.
        LauncherWidgetKind.entries.forEach { kind ->
            assertThat(kind.minSpanX).isAtMost(kind.defaultSpanX)
            assertThat(kind.minSpanY).isAtMost(kind.defaultSpanY)
            assertThat(kind.defaultSpanX).isAtMost(4)
        }
        kit.forEach { kind -> assertThat(LauncherWidgetConfig.decode(kind.key)).isEqualTo(LauncherWidgetConfig(kind)) }
    }
}
