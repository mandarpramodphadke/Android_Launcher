package com.ailauncher.domain.model

import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertThrows
import org.junit.Test

/** PERSONALIZATION_STUDIO (1.29): sections, undo history, saved looks and the looks file. */
class PersonalizationTest {

    private val custom = LauncherSettings(
        appTheme = AppTheme.NEON,
        studio = ThemeStudio(accent = 0x3B82F6, motion = MotionLevel.ENHANCED),
        homeGridColumns = 5,
        twoFingerSwipeAction = GestureAction.APP_DRAWER,
        motion = MotionSettings(launch = LaunchStyle.ZOOM),
        clockFace = ClockFace.FLIP,
        assistant = AssistantProfile(name = "Nova", tone = AssistantTone.PLAYFUL),
        searchHistory = true,
    )

    @Test
    fun everySettingIsInOneSectionOrDeliberatelyOutside() {
        val fields = LauncherSettings.serializer().descriptor.let { d -> (0 until d.elementsCount).map { d.getElementName(it) } }.toSet()
        val topLevel = PersonalSections.PATHS.values.flatten().filter { '.' !in it }
        assertThat(topLevel).containsNoDuplicates()
        assertThat(topLevel.toSet().intersect(PersonalSections.OUTSIDE)).isEmpty()
        assertThat(topLevel.toSet() + PersonalSections.OUTSIDE).isEqualTo(fields)
        // A nested path belongs to an object another section holds (the theme studio's motion level).
        PersonalSections.PATHS.forEach { (section, paths) ->
            paths.filter { '.' in it }.forEach { path ->
                val parent = path.substringBefore('.')
                assertThat(PersonalSections.sectionOf(parent)).isNotEqualTo(section)
                assertThat(parent).isIn(topLevel)
            }
        }
        // Privacy and data choices are never part of a look, a reset or an undo.
        assertThat(PersonalSections.OUTSIDE).containsAtLeast("assistantMemory", "notificationDigestEnabled", "searchHistory", "batteryHistory", "chatBackground", "technicalLogs")
    }

    @Test
    fun sectionsAreFoundSeparately() {
        val base = LauncherSettings()
        assertThat(PersonalSections.differences(base, base)).isEmpty()
        assertThat(PersonalSections.differences(base, base.copy(studio = ThemeStudio(motion = MotionLevel.REDUCED)))).containsExactly(PersonalSection.MOTION)
        assertThat(PersonalSections.differences(base, base.copy(studio = ThemeStudio(accent = 0xFF0000)))).containsExactly(PersonalSection.APPEARANCE)
        assertThat(PersonalSections.differences(base, base.copy(searchHistory = true))).isEmpty()
        assertThat(PersonalSections.customised(custom)).containsExactly(
            PersonalSection.APPEARANCE, PersonalSection.LAYOUT, PersonalSection.MOTION, PersonalSection.CLOCKS, PersonalSection.AI,
        )
        assertThat(PersonalSections.changedPaths(PersonalSection.APPEARANCE, base, custom)).containsExactly("appTheme", "studio")
    }

    @Test
    fun resetPutsBackOnlyItsSection() {
        val appearance = PersonalSections.reset(setOf(PersonalSection.APPEARANCE), custom)
        assertThat(appearance.appTheme).isEqualTo(AppTheme.MATERIAL_YOU)
        assertThat(appearance.studio.accent).isNull()
        // The motion level lives in the theme studio but belongs to Motion: it stays.
        assertThat(appearance.studio.motion).isEqualTo(MotionLevel.ENHANCED)
        assertThat(appearance.homeGridColumns).isEqualTo(5)
        assertThat(appearance.searchHistory).isTrue()

        val motion = PersonalSections.reset(setOf(PersonalSection.MOTION), custom)
        assertThat(motion.studio.motion).isEqualTo(MotionLevel.STANDARD)
        assertThat(motion.studio.accent).isEqualTo(0x3B82F6)
        assertThat(motion.motion).isEqualTo(MotionSettings())

        val everything = PersonalSections.reset(PersonalSections.ALL, custom)
        assertThat(PersonalSections.customised(everything)).isEmpty()
        assertThat(everything.searchHistory).isTrue()
    }

    @Test
    fun historyUndoesOneChangeAndKeepsLaterOnes() {
        val start = LauncherSettings()
        val themed = start.copy(appTheme = AppTheme.AMOLED, studio = ThemeStudio(accent = 0x22C55E))
        val first = PersonalHistory.change(1, 1_000, start, themed)!!
        assertThat(first.sections).containsExactly(PersonalSection.APPEARANCE)
        assertThat(first.label).isEqualTo("Appearance changed")
        // A later change to another section.
        val gridded = themed.copy(homeGridColumns = 5)
        val second = PersonalHistory.change(2, 2_000, themed, gridded)!!
        assertThat(second.sections).containsExactly(PersonalSection.LAYOUT)

        val undone = PersonalHistory.undo(first, gridded)
        assertThat(undone.appTheme).isEqualTo(AppTheme.MATERIAL_YOU)
        assertThat(undone.studio.accent).isNull()
        assertThat(undone.homeGridColumns).isEqualTo(5)

        // A later change in the same section, even in the same object, stays too.
        val grained = gridded.copy(studio = gridded.studio.copy(texture = TextureSettings(texture = Texture.GRAIN)))
        val third = PersonalHistory.change(5, 2_500, gridded, grained)!!
        assertThat(third.before.keys).containsExactly("studio")
        val keptTexture = PersonalHistory.undo(first, grained)
        assertThat(keptTexture.appTheme).isEqualTo(AppTheme.MATERIAL_YOU)
        assertThat(keptTexture.studio.accent).isNull()
        assertThat(keptTexture.studio.texture.texture).isEqualTo(Texture.GRAIN)
        assertThat(PersonalHistory.undo(third, keptTexture).studio.texture.texture).isEqualTo(Texture.NONE)

        assertThat(PersonalHistory.change(3, 3_000, gridded, gridded.copy(technicalLogs = false))).isNull()
        assertThat(PersonalHistory.change(4, 4_000, start, custom, "Applied Night")!!.label).isEqualTo("Applied Night")

        var history = emptyList<PersonalChange>()
        repeat(PersonalHistory.MAX + 5) { i -> history = PersonalHistory.add(history, first.copy(id = i.toLong())) }
        assertThat(history).hasSize(PersonalHistory.MAX)
        assertThat(history.first().id).isEqualTo((PersonalHistory.MAX + 4).toLong())
        assertThat(PersonalHistory.describe(setOf(PersonalSection.APPEARANCE, PersonalSection.MOTION))).isEqualTo("Appearance and Motion changed")
        assertThat(PersonalHistory.ago(0, 30_000)).isEqualTo("Just now")
        assertThat(PersonalHistory.ago(0, 5 * 60_000)).isEqualTo("5 min ago")
        assertThat(PersonalHistory.ago(0, 3 * 3_600_000)).isEqualTo("3 h ago")
        assertThat(PersonalHistory.ago(0, 30 * 3_600_000L)).isEqualTo("Yesterday")
        assertThat(PersonalHistory.ago(0, 4 * 86_400_000L)).isEqualTo("4 days ago")
        assertThat(PersonalHistory.ago(10_000, 0)).isEqualTo("Just now")
    }

    @Test
    fun looksApplyTheSectionsChosen() {
        val look = PersonalLooks.capture(7, "  Night\nmode ", custom, 99, setOf(PersonalSection.APPEARANCE, PersonalSection.CLOCKS))
        assertThat(look.name).isEqualTo("Night mode")
        assertThat(look.sections).containsExactly(PersonalSection.APPEARANCE, PersonalSection.CLOCKS)
        assertThat(PersonalLooks.capture(8, "   ", custom, 99).name).isEqualTo(PersonalLooks.DEFAULT_NAME)

        val all = PersonalLooks.apply(look, LauncherSettings())
        assertThat(all.appTheme).isEqualTo(AppTheme.NEON)
        assertThat(all.clockFace).isEqualTo(ClockFace.FLIP)
        assertThat(all.homeGridColumns).isEqualTo(4)
        assertThat(all.studio.motion).isEqualTo(MotionLevel.STANDARD)

        val clocksOnly = PersonalLooks.apply(look, LauncherSettings(), setOf(PersonalSection.CLOCKS, PersonalSection.AI))
        assertThat(clocksOnly.clockFace).isEqualTo(ClockFace.FLIP)
        assertThat(clocksOnly.appTheme).isEqualTo(AppTheme.MATERIAL_YOU)
        assertThat(clocksOnly.assistant).isEqualTo(AssistantProfile())

        assertThat(PersonalLooks.uniqueName("Night", listOf("night", "Night (2)"))).isEqualTo("Night (3)")
        assertThat(PersonalLooks.uniqueName("x".repeat(60), listOf("x".repeat(40))).length).isAtMost(PersonalLooks.MAX_NAME)
    }

    @Test
    fun badValuesKeepTheCurrentOnesAndUnknownPathsAreDropped() {
        val values = JsonObject(
            mapOf(
                "appTheme" to JsonPrimitive("NOT_A_THEME"),
                "homeGridColumns" to JsonPrimitive(5),
                "searchHistory" to JsonPrimitive(true),
                "somethingNew" to JsonPrimitive(1),
            ),
        )
        assertThat(PersonalLooks.knownValues(values).keys).containsExactly("appTheme", "homeGridColumns")
        val applied = PersonalSections.apply(LauncherSettings(appTheme = AppTheme.CLASSIC), values)
        assertThat(applied.appTheme).isEqualTo(AppTheme.CLASSIC)
        assertThat(applied.homeGridColumns).isEqualTo(5)
        // Outside every section: never set by a look.
        assertThat(applied.searchHistory).isFalse()
    }

    @Test
    fun looksFileRoundTripsAsJsonAndMarkdown() {
        val looks = listOf(
            PersonalLooks.capture(1, "Night", custom, 10),
            PersonalLooks.capture(2, "Clock only", custom, 20, setOf(PersonalSection.CLOCKS)),
        )
        val json = LooksCodec.toJson(looks, "2026-12-18T09:00", "1.29.0")
        assertThat(LooksCodec.read(json)).isEqualTo(looks)

        val markdown = LooksCodec.toMarkdown(looks, "2026-12-18T09:00", "1.29.0")
        assertThat(markdown).startsWith("# AI Launcher looks")
        assertThat(markdown).contains("## Night")
        assertThat(markdown).contains("### Clocks and battery")
        // Nested values are flattened and colours read as hex.
        assertThat(markdown).contains("| studio.accent | #3B82F6 |")
        assertThat(LooksCodec.read(markdown)).isEqualTo(looks)

        assertThat(assertThrows(LooksException::class.java) { LooksCodec.read("hello") }.message).contains("isn't an AI Launcher looks file")
        assertThat(assertThrows(LooksException::class.java) { LooksCodec.read("{\"format\":\"other\",\"version\":1}") }.message).contains("isn't")
        assertThat(assertThrows(LooksException::class.java) { LooksCodec.read("{\"format\":\"ai-launcher-looks\",\"version\":9}") }.message).contains("newer")
        assertThat(assertThrows(LooksException::class.java) { LooksCodec.read("{\"format\":") }.message).contains("damaged")
        // A look that holds nothing known is left out.
        val empty = "{\"format\":\"ai-launcher-looks\",\"version\":1,\"looks\":[{\"id\":1,\"name\":\"x\",\"savedAtMillis\":0,\"values\":{\"nope\":1}}]}"
        assertThat(LooksCodec.read(empty)).isEmpty()
    }
}
