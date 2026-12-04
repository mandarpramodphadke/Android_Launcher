package com.ailauncher.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** WIDGET_STYLES (1.17): a widget's look is stored with it, and old widgets read as before. */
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
}
