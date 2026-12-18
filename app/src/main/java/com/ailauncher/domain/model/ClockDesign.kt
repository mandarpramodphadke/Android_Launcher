package com.ailauncher.domain.model

import kotlinx.serialization.Serializable
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/*
 * CLOCK_STUDIO (1.27): the home screen clock's design beyond its face and font. The face, the font,
 * 12 or 24 hours and the battery by the date stay where 1.7 stored them.
 */

/** The four kinds of clock face in the Clock Studio. */
@Serializable
enum class ClockFamily(val label: String) {
    DIGITAL("Digital"),
    ANALOG("Analog"),
    FLIP("Flip"),
    CREATIVE("Creative"),
}

/** How heavy the digits are; null in [ClockDesign.weight] keeps each face's own. */
@Serializable
enum class ClockWeight(val label: String, val weight: Int) {
    THIN("Thin", 100),
    LIGHT("Light", 300),
    REGULAR("Regular", 400),
    MEDIUM("Medium", 500),
    BOLD("Bold", 700),
}

/** Where the clock sits across the screen. */
@Serializable
enum class ClockAlignment(val label: String) {
    START("Left"),
    CENTER("Centre"),
    END("Right"),
}

/** What is drawn behind the clock. */
@Serializable
enum class ClockPlate(val label: String) {
    /** Nothing: the clock sits on the wallpaper. */
    NONE("None"),
    /** A card in the theme's colours. */
    SOFT("Card"),
    /** A frosted veil with a fine edge. */
    GLASS("Glass"),
    /** A card in the accent colour. */
    ACCENT("Accent"),
}

/** The shadow under a clock on the wallpaper. */
@Serializable
enum class ClockShadow(val label: String) {
    /** Follows the wallpaper, as before 1.27. */
    AUTO("Automatic"),
    NONE("None"),
    /** Deeper, for busy wallpapers. */
    STRONG("Strong"),
}

/**
 * The Clock Studio's choices. [accent] is RGB (null: the wallpaper's text colour, or the theme's
 * accent where a face needs a colour); [secondZone] is a time-zone id shown under the date;
 * [size] is a percent of the face's own size; [plateOpacity] is a percent; [flipSound] plays
 * Android's click (only where touch sounds are on) when a flip card turns.
 */
@Serializable
data class ClockDesign(
    val showDate: Boolean = true,
    val showDay: Boolean = true,
    val seconds: Boolean = false,
    val secondZone: String? = null,
    val weight: ClockWeight? = null,
    val size: Int = DEFAULT_SIZE,
    val alignment: ClockAlignment = ClockAlignment.START,
    val accent: Int? = null,
    val plate: ClockPlate = ClockPlate.NONE,
    val plateOpacity: Int = DEFAULT_PLATE_OPACITY,
    val texture: Texture = Texture.NONE,
    val shadow: ClockShadow = ClockShadow.AUTO,
    val flipSound: Boolean = false,
) {
    val isDefault: Boolean get() = this == ClockDesign()

    /** [size] as a factor (1 = the face's own size). */
    val scale: Float get() = size / 100f

    /** In range: size in steps of [SIZE_STEP], a known zone, an RGB accent. */
    fun cleaned(): ClockDesign = copy(
        size = ((size.coerceIn(MIN_SIZE, MAX_SIZE) + SIZE_STEP / 2) / SIZE_STEP * SIZE_STEP).coerceIn(MIN_SIZE, MAX_SIZE),
        plateOpacity = plateOpacity.coerceIn(MIN_PLATE_OPACITY, 100),
        accent = accent?.takeIf { it in 0..0xFFFFFF },
        secondZone = secondZone?.takeIf(ClockZones::valid),
    )

    companion object {
        const val MIN_SIZE = 70
        const val MAX_SIZE = 140
        const val DEFAULT_SIZE = 100
        const val SIZE_STEP = 10
        const val MIN_PLATE_OPACITY = 20
        const val DEFAULT_PLATE_OPACITY = 70
    }
}

object ClockRules {

    /** The face this build draws: the studio's own faces need the Clock Studio. */
    fun faceFor(face: ClockFace, studio: Boolean): ClockFace = if (face.studio && !studio) ClockFace.CLASSIC else face

    /** The faces to offer, by family, in the order of [ClockFamily]. */
    fun faces(studio: Boolean): List<ClockFace> =
        ClockFace.entries.filter { studio || !it.studio }.sortedBy { it.family.ordinal }

    /** The design this build follows: the studio's, or 1.26's plain clock without it. */
    fun designFor(design: ClockDesign, studio: Boolean): ClockDesign = if (studio) design.cleaned() else ClockDesign()

    /**
     * Whether the clock redraws every second: only when seconds are shown, and not while the
     * launcher keeps still (battery saver with "Lighter in battery saver", or Minimal motion),
     * when it shows the minutes only. Otherwise it redraws once a minute.
     */
    fun everySecond(design: ClockDesign, continuous: Boolean): Boolean = design.seconds && continuous

    /** The date line's pattern: with or without the weekday, short or long. */
    fun datePattern(design: ClockDesign, short: Boolean): String? = when {
        !design.showDate -> if (design.showDay) (if (short) "EEE" else "EEEE") else null
        design.showDay -> if (short) "EEE, d MMM" else "EEEE, d MMMM"
        else -> if (short) "d MMM" else "d MMMM"
    }
}

/** CLOCK_STUDIO: the second time zone. */
object ClockZones {

    /** Zones the studio offers, west to east, with the name shown on the clock. */
    val CITIES: List<Pair<String, String>> = listOf(
        "Pacific/Honolulu" to "Honolulu",
        "America/Los_Angeles" to "Los Angeles",
        "America/Denver" to "Denver",
        "America/Chicago" to "Chicago",
        "America/Mexico_City" to "Mexico City",
        "America/New_York" to "New York",
        "America/Toronto" to "Toronto",
        "America/Sao_Paulo" to "São Paulo",
        "UTC" to "UTC",
        "Europe/London" to "London",
        "Africa/Lagos" to "Lagos",
        "Europe/Paris" to "Paris",
        "Europe/Berlin" to "Berlin",
        "Africa/Cairo" to "Cairo",
        "Africa/Johannesburg" to "Johannesburg",
        "Europe/Moscow" to "Moscow",
        "Asia/Dubai" to "Dubai",
        "Asia/Karachi" to "Karachi",
        "Asia/Kolkata" to "India",
        "Asia/Dhaka" to "Dhaka",
        "Asia/Bangkok" to "Bangkok",
        "Asia/Singapore" to "Singapore",
        "Asia/Shanghai" to "China",
        "Asia/Hong_Kong" to "Hong Kong",
        "Asia/Tokyo" to "Tokyo",
        "Asia/Seoul" to "Seoul",
        "Australia/Sydney" to "Sydney",
        "Pacific/Auckland" to "Auckland",
    )

    fun valid(id: String): Boolean = runCatching { ZoneId.of(id) }.isSuccess

    /** The name shown for [id]: the studio's own, or the end of the id ("America/St_Johns" → "St Johns"). */
    fun city(id: String): String = CITIES.firstOrNull { it.first == id }?.second ?: id.substringAfterLast('/').replace('_', ' ')

    /** "London 14:41", with "tomorrow" or "yesterday" when the day there differs; null for an unknown zone. */
    fun line(now: ZonedDateTime, id: String, use24Hour: Boolean, locale: Locale): String? {
        val zone = runCatching { ZoneId.of(id) }.getOrNull() ?: return null
        val there = now.withZoneSameInstant(zone)
        val time = there.format(DateTimeFormatter.ofPattern(if (use24Hour) "HH:mm" else "h:mm a", locale))
        val days = ChronoUnit.DAYS.between(now.toLocalDate(), there.toLocalDate())
        val day = when {
            days > 0 -> " tomorrow"
            days < 0 -> " yesterday"
            else -> ""
        }
        return "${city(id)} $time$day"
    }
}
