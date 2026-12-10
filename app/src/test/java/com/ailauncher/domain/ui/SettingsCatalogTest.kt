package com.ailauncher.domain.ui

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SettingsCatalogTest {
    private val all = SettingsCatalog.entries.map { it.id }.toSet()

    private fun ids(query: String, available: Set<String> = all) = SettingsCatalog.search(query, available).map { it.id }

    @Test
    fun fourteenSectionsEachWithSettings() {
        assertThat(SettingsSection.entries).hasSize(14)
        assertThat(SettingsCatalog.sections(all)).containsExactlyElementsIn(SettingsSection.entries).inOrder()
        SettingsSection.entries.forEach { section ->
            assertThat(SettingsCatalog.inSection(section, all)).isNotEmpty()
        }
    }

    @Test
    fun idsAreUniqueAndEveryEntryHasATitle() {
        assertThat(all).hasSize(SettingsCatalog.entries.size)
        SettingsCatalog.entries.forEach { entry ->
            assertThat(entry.title).isNotEmpty()
            assertThat(SettingsCatalog.entry(entry.id)).isEqualTo(entry)
        }
    }

    @Test
    fun aSectionWithNothingThisBuildCanDrawIsLeftOut() {
        val available = all - setOf("day_routine", "smart_routines")
        assertThat(SettingsCatalog.sections(available)).containsNoneOf(SettingsSection.DAILY_ROUTINE, SettingsSection.AUTOMATION)
        assertThat(SettingsCatalog.inSection(SettingsSection.DRAWER, available - "drawer_style").map { it.id }).doesNotContain("drawer_style")
        // Search never offers what the page can't draw.
        assertThat(ids("routine", available)).isEmpty()
    }

    @Test
    fun theWordsPeopleUseFindTheRightSetting() {
        assertThat(ids("dark").first()).isEqualTo("theme_mode")
        assertThat(ids("Dark mode").first()).isEqualTo("theme_mode")
        assertThat(ids("battery history").first()).isEqualTo("battery_history")
        assertThat(ids("notifications")).contains("notification_digest")
        assertThat(ids("notif")).contains("notification_digest")
        assertThat(ids("icon pack").first()).isEqualTo("looks")
        assertThat(ids("gpu").first()).isEqualTo("processor")
        assertThat(ids("lock")).contains("gestures")
        assertThat(ids("backup")).containsAtLeast("user_profile", "backup_export", "backup_import")
        assertThat(ids("24-hour").first()).isEqualTo("clock_format")
        assertThat(ids("licenses").first()).isEqualTo("licences")
        assertThat(ids("colour")).contains("theme_studio")
        assertThat(ids("color")).contains("theme_studio")
        assertThat(ids("hidden apps").first()).isEqualTo("private_space")
        assertThat(ids("widget")).contains("widgets_help")
    }

    @Test
    fun everyWordMustMatchAndTitlesComeFirst() {
        assertThat(ids("battery pizza")).isEmpty()
        assertThat(ids("   ")).isEmpty()
        assertThat(ids("zzz")).isEmpty()
        // "Context window" by its title beats settings that only list "memory" among their words.
        assertThat(ids("context").first()).isEqualTo("context")
        val memory = ids("memory")
        assertThat(memory.indexOf("unload_now")).isLessThan(memory.indexOf("context"))
    }

    @Test
    fun wordsSplitOnPunctuation() {
        assertThat(SettingsCatalog.words("A–Z, 24-hour \"Unused apps\"")).containsExactly("a", "z", "24", "hour", "unused", "apps").inOrder()
    }
}
