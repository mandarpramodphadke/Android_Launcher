package com.ailauncher.domain.ai

import com.ailauncher.domain.model.AppTheme
import com.ailauncher.domain.model.ContrastLevel
import com.ailauncher.domain.model.DrawerLook
import com.ailauncher.domain.model.DrawerStyle
import com.ailauncher.domain.model.LauncherSettings
import com.ailauncher.domain.model.Texture
import com.ailauncher.domain.model.TextureSettings
import com.ailauncher.domain.model.ThemeMode
import com.ailauncher.domain.model.ThemePreset
import com.ailauncher.domain.model.ThemeStudio
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** AI_ACTIONS (1.24): look changes from chat are checked, and Undo puts each one back. */
class LookChangesTest {

    private val parser = LauncherActionParser()
    private val all = LookFeatures()

    private fun change(option: LookOption, value: String) = ToolCommand.ChangeLook(option, LookValues.normalize(option, value))

    private fun applied(settings: LauncherSettings, command: ToolCommand.ChangeLook, features: LookFeatures = all): Pair<LauncherSettings, LookOutcome.Change> {
        val outcome = LookChanges.plan(settings, command, features)
        assertThat(outcome).isInstanceOf(LookOutcome.Change::class.java)
        val change = outcome as LookOutcome.Change
        val after = change.apply(settings)
        assertThat(change.holds(after)).isTrue()
        return after to change
    }

    /** Applies [command], then its Undo request as the user would send it; [view] must come back. */
    private fun <T> roundTrip(before: LauncherSettings, command: ToolCommand.ChangeLook, view: (LauncherSettings) -> T): LauncherSettings {
        val (after, change) = applied(before, command)
        assertThat(view(after)).isNotEqualTo(view(before))
        val request = checkNotNull(change.undo) { "No undo for $command" }
        val undo = checkNotNull(parser.parse(request) as? ToolCommand.ChangeLook) { "\"$request\" isn't understood" }
        val (restored, _) = applied(after, undo)
        assertThat(view(restored)).isEqualTo(view(before))
        return after
    }

    @Test
    fun everyChangeHasAnUndoThatPutsItBack() {
        val start = LauncherSettings()
        roundTrip(start, change(LookOption.ACCENT, "blue")) { it.studio.accent }
        roundTrip(start.copy(studio = ThemeStudio(accent = 0x10B981)), change(LookOption.ACCENT, "coral")) { it.studio.accent }
        roundTrip(start, change(LookOption.THEME, "liquid glass")) { it.appTheme }
        roundTrip(start.copy(appTheme = AppTheme.CYBER_TECH), change(LookOption.THEME, "studio")) { it.appTheme }
        roundTrip(start, change(LookOption.THEME_MODE, "dark")) { it.themeMode }
        roundTrip(start.copy(themeMode = ThemeMode.LIGHT), change(LookOption.THEME_MODE, "dark")) { it.themeMode }
        roundTrip(start, change(LookOption.DRAWER_COLUMNS, "2")) { it.drawerLook.gridColumns }
        roundTrip(start.withDrawerLook(DrawerLook(DrawerStyle.LIST)), change(LookOption.DRAWER_COLUMNS, "3")) { it.drawerLook.style }
        roundTrip(start, change(LookOption.DRAWER_STYLE, "minimal text")) { it.drawerLook.style }
        roundTrip(start, change(LookOption.HOME_COLUMNS, "5")) { it.homeGridColumns }
        roundTrip(start, change(LookOption.ICON_SIZE, "bigger")) { it.iconSizePercent }
        roundTrip(start, change(LookOption.ICON_SIZE, "85")) { it.iconSizePercent }
        roundTrip(start, change(LookOption.APP_NAMES, "off")) { it.showHomeLabels }
    }

    @Test
    fun contrastAndTexturesHaveAnUndoToo() {
        // THEME_PRESETS_2 / TEXTURES (1.25).
        val start = LauncherSettings()
        roundTrip(start, change(LookOption.CONTRAST, "high")) { it.studio.contrast }
        roundTrip(start.copy(studio = ThemeStudio(contrast = ContrastLevel.HIGH)), change(LookOption.CONTRAST, "standard")) { it.studio.contrast }
        roundTrip(start, change(LookOption.TEXTURE, "grain")) { it.studio.texture.texture }
        val paper = start.copy(studio = ThemeStudio(texture = TextureSettings(Texture.PAPER, opacity = 30)))
        val carbon = roundTrip(paper, change(LookOption.TEXTURE, "carbon fibre")) { it.studio.texture.texture }
        // Only the pattern changes: how strong it is stays as the user set it.
        assertThat(carbon.studio.texture.opacity).isEqualTo(30)
        roundTrip(paper, change(LookOption.TEXTURE, "none")) { it.studio.texture.texture }
        Texture.entries.forEach { texture ->
            assertThat(LookValues.normalize(LookOption.TEXTURE, texture.label)).isEqualTo(texture.name)
        }
    }

    @Test
    fun aKeptValueReadsTheSameAgain() {
        // Plans read the value they were given again, so a kept value must come back unchanged.
        val kept = buildList {
            AppTheme.entries.forEach { add(LookOption.THEME to it.name) }
            (ThemePreset.ALL + ThemePreset.SECOND).forEach { add(LookOption.THEME to LookValues.PRESET_PREFIX + it.id) }
            Texture.entries.forEach { add(LookOption.TEXTURE to it.name) }
            ContrastLevel.entries.forEach { add(LookOption.CONTRAST to it.name) }
            DrawerStyle.entries.forEach { add(LookOption.DRAWER_STYLE to it.name) }
            listOf("dark", "light", "system").forEach { add(LookOption.THEME_MODE to it) }
            add(LookOption.ACCENT to "#2F6BFF")
            add(LookOption.ACCENT to LookValues.THEME_ACCENT)
        }
        kept.forEach { (option, value) -> assertThat(LookValues.normalize(option, value)).isEqualTo(value) }
    }

    @Test
    fun theNewPresetsKeepTheUsersComfortSettings() {
        val comfortable = LauncherSettings(studio = ThemeStudio(contrast = ContrastLevel.HIGH))
        val (aurora, change) = applied(comfortable, change(LookOption.THEME, "aurora"))
        assertThat(aurora.appTheme).isEqualTo(AppTheme.AI_CORE)
        assertThat(aurora.studio.accent).isEqualTo(0x0F9D8F)
        assertThat(aurora.studio.texture.texture).isEqualTo(Texture.MESH)
        assertThat(aurora.studio.contrast).isEqualTo(ContrastLevel.HIGH)
        assertThat(change.undo).isNull()
        assertThat(change.done).startsWith("Switched to the Aurora look: ")
        ThemePreset.SECOND.forEach { preset ->
            assertThat(LookValues.normalize(LookOption.THEME, preset.name)).isEqualTo(LookValues.PRESET_PREFIX + preset.id)
        }
    }

    @Test
    fun aBuildWithoutTheNewLooksSaysSo() {
        val older = LookFeatures(presets2 = false, textures = false)
        assertThat(LookChanges.plan(LauncherSettings(), change(LookOption.THEME, "aurora"), older))
            .isEqualTo(LookOutcome.Rejected("This version doesn't have the Aurora theme."))
        assertThat(LookChanges.plan(LauncherSettings(), change(LookOption.CONTRAST, "high"), older))
            .isEqualTo(LookOutcome.Rejected("This version doesn't have a contrast setting."))
        assertThat(LookChanges.plan(LauncherSettings(), change(LookOption.TEXTURE, "grain"), older))
            .isEqualTo(LookOutcome.Rejected("This version doesn't have textures."))
        // The older presets are still there.
        assertThat(LookChanges.plan(LauncherSettings(), change(LookOption.THEME, "midnight"), older)).isInstanceOf(LookOutcome.Change::class.java)
        assertThat(LookChanges.plan(LauncherSettings(), change(LookOption.CONTRAST, "standard"), all)).isEqualTo(LookOutcome.Unchanged("Contrast is already standard."))
        assertThat(LookChanges.plan(LauncherSettings(), change(LookOption.TEXTURE, "none"), all)).isEqualTo(LookOutcome.Unchanged("There's no texture on."))
    }

    @Test
    fun twoColumnsTurnsAListDrawerIntoAGrid() {
        val list = LauncherSettings().withDrawerLook(DrawerLook(DrawerStyle.LIST))
        val (after, change) = applied(list, change(LookOption.DRAWER_COLUMNS, "2"))
        assertThat(after.drawerLook.style).isEqualTo(DrawerStyle.CLASSIC_GRID)
        assertThat(after.drawerLook.gridColumns).isEqualTo(2)
        // The older four-or-five setting stays in step, so the look isn't reset to it.
        assertThat(after.drawerLook.inStepWith(after.drawerLayout, after.gridColumns)).isTrue()
        assertThat(change.done).isEqualTo("The app drawer is now a classic grid with 2 columns.")
    }

    @Test
    fun whatCantBeDoneSaysWhy() {
        val amoled = LauncherSettings(appTheme = AppTheme.AMOLED)
        assertThat((LookChanges.plan(amoled, change(LookOption.THEME_MODE, "light"), all) as LookOutcome.Rejected).reason)
            .isEqualTo("The AMOLED theme is always dark. Pick another theme for light mode.")
        assertThat(LookChanges.plan(LauncherSettings(), ToolCommand.ChangeLook(LookOption.DRAWER_COLUMNS, "9"), all)).isInstanceOf(LookOutcome.Rejected::class.java)
        assertThat(LookChanges.plan(LauncherSettings(), change(LookOption.ACCENT, "blue"), LookFeatures(themeStudio = false)))
            .isEqualTo(LookOutcome.Rejected("This version can't change the accent colour."))
        assertThat(LookChanges.plan(LauncherSettings(), change(LookOption.THEME, "terminal"), LookFeatures(techUi = false)))
            .isEqualTo(LookOutcome.Rejected("This version doesn't have the System Terminal theme."))
        // Without DRAWER_STYLES the drawer has its older four or five columns.
        assertThat(LookChanges.plan(LauncherSettings(), change(LookOption.DRAWER_COLUMNS, "2"), LookFeatures(drawerStyles = false))).isInstanceOf(LookOutcome.Rejected::class.java)
        val (older, _) = applied(LauncherSettings(), change(LookOption.DRAWER_COLUMNS, "5"), LookFeatures(drawerStyles = false))
        assertThat(older.gridColumns).isEqualTo(5)
    }

    @Test
    fun alreadySoIsSaidNotRedone() {
        assertThat(LookChanges.plan(LauncherSettings(), change(LookOption.HOME_COLUMNS, "4"), all)).isEqualTo(LookOutcome.Unchanged("The home screen already has 4 columns."))
        val biggest = LauncherSettings(iconSizePercent = LauncherSettings.MAX_ICON_SIZE)
        assertThat(LookChanges.plan(biggest, change(LookOption.ICON_SIZE, "bigger"), all)).isEqualTo(LookOutcome.Unchanged("Icons are already as big as they go (120%)."))
    }

    @Test
    fun presetsChangeMoreThanOneRequestCanPutBack() {
        // A preset sets its own background, cards or accent too: Settings ▸ Theme puts those back.
        val (midnight, dark) = applied(LauncherSettings(), change(LookOption.THEME, "midnight"))
        assertThat(midnight.appTheme).isEqualTo(AppTheme.AMOLED_PRO)
        assertThat(midnight.studio.cards).isNotNull()
        assertThat(dark.undo).isNull()
        assertThat(dark.done).endsWith("Settings ▸ Theme can change it back.")
        val (paper, _) = applied(LauncherSettings(studio = ThemeStudio(accent = 0x2F6BFF)), change(LookOption.THEME, "paper"))
        assertThat(paper.themeMode).isEqualTo(ThemeMode.LIGHT)
        assertThat(paper.studio.accent).isEqualTo(0x8A4B2A)
    }

    @Test
    fun namesForCards() {
        assertThat(LookValues.describe(LookOption.ACCENT, "#FF6D2E")).isEqualTo("Accent colour: Sunset Orange")
        assertThat(LookValues.describe(LookOption.THEME, "preset:paper")).isEqualTo("Theme: Paper")
        assertThat(LookValues.describe(LookOption.DRAWER_COLUMNS, "2")).isEqualTo("App drawer: 2 columns")
        assertThat(LookValues.describe(LookOption.THEME, "preset:midnight_neon")).isEqualTo("Theme: Midnight Neon")
        assertThat(LookValues.describe(LookOption.CONTRAST, "HIGH")).isEqualTo("High contrast")
        assertThat(LookValues.describe(LookOption.TEXTURE, "BRUSHED_METAL")).isEqualTo("Texture: Brushed metal")
        assertThat(LookValues.describe(LookOption.TEXTURE, "NONE")).isEqualTo("No texture")
        assertThat(LookValues.themeName(AppTheme.AMOLED_PRO)).isEqualTo("AMOLED Pro")
        assertThat(LookValues.themeName(AppTheme.AI_CORE)).isEqualTo("AI Core")
        assertThat(LookValues.themeName(AppTheme.CYBER_TECH)).isEqualTo("Cyber Minimal")
        // Every theme has a name a request can use, and it leads back to the theme.
        AppTheme.entries.forEach { theme ->
            assertThat(LookValues.normalize(LookOption.THEME, LookValues.themeName(theme))).isEqualTo(theme.name)
        }
    }

}
