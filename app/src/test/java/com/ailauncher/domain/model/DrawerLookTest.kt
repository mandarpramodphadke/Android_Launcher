package com.ailauncher.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class DrawerLookTest {

    @Test
    fun aDrawerFromBeforeDrawerStylesKeepsItsLook() {
        assertThat(DrawerLook.legacy(DrawerLayout.GRID, 4)).isEqualTo(DrawerLook())
        assertThat(DrawerLook.legacy(DrawerLayout.GRID, 5)).isEqualTo(DrawerLook(DrawerStyle.CLASSIC_GRID, columns = 5))
        assertThat(DrawerLook.legacy(DrawerLayout.GRID, 5).gridColumns).isEqualTo(5)
        assertThat(DrawerLook.legacy(DrawerLayout.LIST, 5)).isEqualTo(DrawerLook(DrawerStyle.LIST))
        // The default look is what a new install had before: a four-column grid.
        assertThat(DrawerLook.legacy(LauncherSettings().drawerLayout, LauncherSettings().gridColumns)).isEqualTo(LauncherSettings().drawerLook)
    }

    @Test
    fun columnsFollowTheStyleUnlessChosenAndStayInRange() {
        assertThat(DrawerLook(DrawerStyle.CLASSIC_GRID).gridColumns).isEqualTo(4)
        assertThat(DrawerLook(DrawerStyle.COMPACT_GRID).gridColumns).isEqualTo(5)
        assertThat(DrawerLook(DrawerStyle.SMART, columns = 3).gridColumns).isEqualTo(3)
        assertThat(DrawerLook(DrawerStyle.CLASSIC_GRID, columns = 9).gridColumns).isEqualTo(DrawerLook.MAX_COLUMNS)
        assertThat(DrawerLook(DrawerStyle.CLASSIC_GRID, columns = 1).gridColumns).isEqualTo(DrawerLook.MIN_COLUMNS)
        assertThat(DrawerLook(columns = 12).cleaned().columns).isEqualTo(DrawerLook.MAX_COLUMNS)
        assertThat(DrawerLook(columns = null).cleaned().columns).isNull()
    }

    @Test
    fun tabsAndTheLetterIndexOnlyWhereTheyMakeSense() {
        assertThat(DrawerLook(DrawerStyle.CLASSIC_GRID).showsTabs).isTrue()
        assertThat(DrawerLook(DrawerStyle.CLASSIC_GRID, tabs = false).showsTabs).isFalse()
        // Cards and Smart arrange everything themselves.
        assertThat(DrawerLook(DrawerStyle.CATEGORY_CARDS).showsTabs).isFalse()
        assertThat(DrawerLook(DrawerStyle.SMART).showsTabs).isFalse()
        assertThat(DrawerStyle.entries.filter { it.hasColumns })
            .containsExactly(DrawerStyle.CLASSIC_GRID, DrawerStyle.COMPACT_GRID, DrawerStyle.SMART)

        assertThat(DrawerLook().showsLetterIndex).isTrue()
        assertThat(DrawerLook(letterIndex = false).showsLetterIndex).isFalse()
        assertThat(DrawerLook(sort = DrawerSort.MOST_USED).showsLetterIndex).isFalse()
    }

    @Test
    fun choosingALookKeepsTheOlderSettingsInStep() {
        val list = LauncherSettings().withDrawerLook(DrawerLook(DrawerStyle.MINIMAL_TEXT))
        assertThat(list.drawerLayout).isEqualTo(DrawerLayout.LIST)
        assertThat(list.gridColumns).isEqualTo(4)

        val compact = list.withDrawerLook(DrawerLook(DrawerStyle.COMPACT_GRID))
        assertThat(compact.drawerLayout).isEqualTo(DrawerLayout.GRID)
        assertThat(compact.gridColumns).isEqualTo(5)

        // Three or six columns: the older four-or-five setting takes the nearest.
        val six = compact.withDrawerLook(DrawerLook(DrawerStyle.SMART, columns = 6))
        assertThat(six.gridColumns).isEqualTo(5)
        assertThat(six.drawerLook.gridColumns).isEqualTo(6)
        assertThat(six.withDrawerLook(DrawerLook(DrawerStyle.CLASSIC_GRID, columns = 3)).gridColumns).isEqualTo(4)

        // Out-of-range columns are cleaned on the way in.
        assertThat(LauncherSettings().withDrawerLook(DrawerLook(columns = 40)).drawerLook.columns).isEqualTo(DrawerLook.MAX_COLUMNS)

        DrawerStyle.entries.forEach { style ->
            val settings = LauncherSettings().withDrawerLook(DrawerLook(style))
            assertThat(settings.drawerLook.inStepWith(settings.drawerLayout, settings.gridColumns)).isTrue()
        }
    }

    @Test
    fun aLookIsOutOfStepWhenOnlyTheOlderSettingsChanged() {
        val smart = DrawerLook(DrawerStyle.SMART)
        assertThat(smart.inStepWith(DrawerLayout.GRID, 4)).isTrue()
        assertThat(smart.inStepWith(DrawerLayout.LIST, 4)).isFalse()
        assertThat(smart.inStepWith(DrawerLayout.GRID, 5)).isFalse()
        // A list style doesn't care about the column setting.
        assertThat(DrawerLook(DrawerStyle.LIST).inStepWith(DrawerLayout.LIST, 5)).isTrue()
        assertThat(DrawerLook(DrawerStyle.LIST).inStepWith(DrawerLayout.GRID, 4)).isFalse()
    }
}
