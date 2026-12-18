package com.ailauncher.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

/** CLOCK_STUDIO (1.27): faces, the design's ranges, ticking and the second time zone. */
class ClockDesignTest {

    @Test
    fun theOldFacesKeepTheirNamesAndABuildWithoutTheStudioDrawsClassic() {
        // Stored by name since 1.7: these must never be renamed.
        assertThat(ClockFace.entries.take(5).map { it.name }).containsExactly("CLASSIC", "STACKED", "ANALOG", "WORDS", "SLIM").inOrder()
        assertThat(ClockFace.entries.take(5).none { it.studio }).isTrue()
        ClockFace.entries.filter { it.studio }.forEach { face ->
            assertThat(ClockRules.faceFor(face, studio = false)).isEqualTo(ClockFace.CLASSIC)
            assertThat(ClockRules.faceFor(face, studio = true)).isEqualTo(face)
        }
        assertThat(ClockRules.faceFor(ClockFace.ANALOG, studio = false)).isEqualTo(ClockFace.ANALOG)
        assertThat(ClockRules.faces(studio = false)).hasSize(5)
    }

    @Test
    fun everyFamilyHasFacesAndTheStudioOffersAllOfThem() {
        val faces = ClockRules.faces(studio = true)
        assertThat(faces).hasSize(ClockFace.entries.size)
        // Grouped by family, in the family order.
        assertThat(faces.map { it.family }).isInOrder(compareBy<ClockFamily> { it.ordinal })
        assertThat(faces.count { it.family == ClockFamily.DIGITAL }).isEqualTo(5)
        assertThat(faces.count { it.family == ClockFamily.ANALOG }).isEqualTo(5)
        assertThat(faces.count { it.family == ClockFamily.FLIP }).isEqualTo(1)
        assertThat(faces.count { it.family == ClockFamily.CREATIVE }).isEqualTo(4)
        assertThat(faces.map { it.label }.toSet()).hasSize(faces.size)
    }

    @Test
    fun theDesignStaysInRange() {
        val wild = ClockDesign(size = 333, plateOpacity = 1, accent = -5, secondZone = "Mars/Olympus")
        val clean = wild.cleaned()
        assertThat(clean.size).isEqualTo(ClockDesign.MAX_SIZE)
        assertThat(clean.plateOpacity).isEqualTo(ClockDesign.MIN_PLATE_OPACITY)
        assertThat(clean.accent).isNull()
        assertThat(clean.secondZone).isNull()
        // Sizes land on the slider's steps.
        assertThat(ClockDesign(size = 84).cleaned().size).isEqualTo(80)
        assertThat(ClockDesign(size = 86).cleaned().size).isEqualTo(90)
        assertThat(ClockDesign(size = 10).cleaned().size).isEqualTo(ClockDesign.MIN_SIZE)
        assertThat(ClockDesign().cleaned()).isEqualTo(ClockDesign())
        assertThat(ClockDesign(secondZone = "Europe/London").cleaned().secondZone).isEqualTo("Europe/London")
        // Without the studio the clock is drawn as 1.26 drew it.
        assertThat(ClockRules.designFor(ClockDesign(seconds = true, size = 130), studio = false)).isEqualTo(ClockDesign())
    }

    @Test
    fun secondsTickOnlyWhenShownAndWhileEffectsMayRun() {
        assertThat(ClockRules.everySecond(ClockDesign(), continuous = true)).isFalse()
        assertThat(ClockRules.everySecond(ClockDesign(seconds = true), continuous = true)).isTrue()
        // Battery saver (or Minimal motion): minutes only.
        assertThat(ClockRules.everySecond(ClockDesign(seconds = true), continuous = false)).isFalse()
    }

    @Test
    fun theDateLineFollowsTheDateAndDaySwitches() {
        assertThat(ClockRules.datePattern(ClockDesign(), short = false)).isEqualTo("EEEE, d MMMM")
        assertThat(ClockRules.datePattern(ClockDesign(), short = true)).isEqualTo("EEE, d MMM")
        assertThat(ClockRules.datePattern(ClockDesign(showDay = false), short = false)).isEqualTo("d MMMM")
        assertThat(ClockRules.datePattern(ClockDesign(showDate = false), short = false)).isEqualTo("EEEE")
        assertThat(ClockRules.datePattern(ClockDesign(showDate = false, showDay = false), short = false)).isNull()
    }

    @Test
    fun theSecondZoneSaysTheCityTimeAndDay() {
        val mumbai = ZonedDateTime.of(2026, 11, 24, 21, 41, 0, 0, ZoneId.of("Asia/Kolkata"))
        assertThat(ClockZones.line(mumbai, "Europe/London", use24Hour = true, Locale.UK)).isEqualTo("London 16:11")
        assertThat(ClockZones.line(mumbai, "Asia/Tokyo", use24Hour = true, Locale.UK)).isEqualTo("Tokyo 01:11 tomorrow")
        assertThat(ClockZones.line(mumbai.withHour(4), "America/New_York", use24Hour = false, Locale.US)).isEqualTo("New York 6:11 PM yesterday")
        assertThat(ClockZones.line(mumbai, "Not/AZone", use24Hour = true, Locale.UK)).isNull()
        // Every offered zone is known to java.time, and names read naturally.
        ClockZones.CITIES.forEach { (id, _) -> assertThat(ClockZones.valid(id)).isTrue() }
        assertThat(ClockZones.city("America/St_Johns")).isEqualTo("St Johns")
        assertThat(ClockZones.city("Asia/Kolkata")).isEqualTo("India")
    }
}
