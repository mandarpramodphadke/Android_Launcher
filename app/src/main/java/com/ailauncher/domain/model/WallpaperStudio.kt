package com.ailauncher.domain.model

import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * WALLPAPER_STUDIO (1.28): a picture the user picked, positioned and adjusted, then set as the
 * home-screen wallpaper, the lock-screen wallpaper or both through Android's WallpaperManager.
 *
 * The launcher only ever sets a *wallpaper*. It never draws on the system lock screen, never
 * imitates one and never touches PIN, pattern, password, fingerprint or emergency calls: the
 * lock-screen preview only shows where the phone's own clock and notifications will sit.
 */
@Serializable
enum class WallpaperTarget(val label: String, val home: Boolean, val lock: Boolean) {
    HOME("Home screen", home = true, lock = false),
    LOCK("Lock screen", home = false, lock = true),
    BOTH("Home and lock screens", home = true, lock = true),
}

/** Which screen the studio's preview imitates. */
enum class WallpaperPreview(val label: String) {
    HOME("Home screen"),
    LOCK("Lock screen"),
}

/** Where the lock-screen text sits, as the centre of its line in screen heights. */
@Serializable
enum class LockTextPosition(val label: String, val centre: Float) {
    UNDER_CLOCK("Under the clock", 0.35f),
    /** Notifications can cover it. */
    MIDDLE("Middle", 0.57f),
    ABOVE_SHORTCUTS("Above the shortcuts", 0.765f),
}

/** The lock-screen text's height, in screen widths. */
@Serializable
enum class LockTextSize(val label: String, val fraction: Float) {
    SMALL("Small", 0.038f),
    MEDIUM("Medium", 0.05f),
    LARGE("Large", 0.068f),
}

/**
 * The studio's choices for one picture. Values out of range are brought back by [cleaned].
 *
 * [zoom] is a percent of the smallest size that fills the screen; [centerX] and [centerY] are the
 * centre of what the screen shows, as fractions of the picture. [brightness] is -60..40 percent,
 * [saturation] 0..160 percent, [blur] 0..20 steps (a step is a pixel at 540 pixels wide, so the
 * preview and the full-size result look alike), [vignette] 0..80 percent. [tint] is 0xRRGGBB
 * washed over the picture at [tintStrength] percent. [text] is drawn on the lock-screen picture
 * only, never on the home screen's.
 */
@Serializable
data class WallpaperEdit(
    val zoom: Int = 100,
    val centerX: Float = 0.5f,
    val centerY: Float = 0.5f,
    val brightness: Int = 0,
    val saturation: Int = 100,
    val blur: Int = 0,
    val vignette: Int = 0,
    val tint: Int? = null,
    val tintStrength: Int = DEFAULT_TINT,
    val texture: Texture = Texture.NONE,
    val textureOpacity: Int = TextureSettings.DEFAULT_OPACITY,
    val text: String = "",
    val textFont: ClockFont = ClockFont.DEFAULT,
    val textSize: LockTextSize = LockTextSize.MEDIUM,
    val textPosition: LockTextPosition = LockTextPosition.UNDER_CLOCK,
) {
    /** Whether the picture is changed at all beyond where it sits. */
    val adjusted: Boolean
        get() = brightness != 0 || saturation != 100 || blur != 0 || vignette != 0 || tint != null || texture != Texture.NONE

    /** The lock-screen text, trimmed to one line; blank means none. */
    val lockText: String get() = text.lineSequence().joinToString(" ").trim().take(MAX_TEXT)

    fun cleaned(): WallpaperEdit = copy(
        zoom = zoom.coerceIn(MIN_ZOOM, MAX_ZOOM),
        centerX = centerX.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0.5f,
        centerY = centerY.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0.5f,
        brightness = brightness.coerceIn(MIN_BRIGHTNESS, MAX_BRIGHTNESS),
        saturation = saturation.coerceIn(0, MAX_SATURATION),
        blur = blur.coerceIn(0, MAX_BLUR),
        vignette = vignette.coerceIn(0, MAX_VIGNETTE),
        tint = tint?.and(RGB),
        tintStrength = tintStrength.coerceIn(MIN_TINT, MAX_TINT),
        textureOpacity = textureOpacity.coerceIn(TextureSettings.MIN_OPACITY, TextureSettings.MAX_OPACITY),
        // Kept as typed (spaces included) while editing; [lockText] is what is drawn.
        text = text.replace('\n', ' ').replace('\r', ' ').take(MAX_TEXT),
    )

    /** The same picture with every adjustment undone, keeping where it sits. */
    fun withoutAdjustments(): WallpaperEdit = WallpaperEdit(zoom = zoom, centerX = centerX, centerY = centerY, text = text, textFont = textFont, textSize = textSize, textPosition = textPosition)

    companion object {
        const val MIN_ZOOM = 100
        const val MAX_ZOOM = 400
        const val MIN_BRIGHTNESS = -60
        const val MAX_BRIGHTNESS = 40
        const val MAX_SATURATION = 160
        const val MAX_BLUR = 20
        const val MAX_VIGNETTE = 80
        const val MIN_TINT = 5
        const val MAX_TINT = 70
        const val DEFAULT_TINT = 25
        const val MAX_TEXT = 48
        private const val RGB = 0xFFFFFF
    }
}

/** A box in picture pixels (floats, so panning stays smooth). */
data class CropBox(val left: Float, val top: Float, val width: Float, val height: Float) {
    val right: Float get() = left + width
    val bottom: Float get() = top + height
}

/** Where the picture sits on the screen, and how big a picture to keep. Plain arithmetic. */
object WallpaperFraming {

    /** The part of an [imageWidth]×[imageHeight] picture a [screenWidth]×[screenHeight] screen shows at [edit]'s zoom and centre. */
    fun visible(imageWidth: Int, imageHeight: Int, screenWidth: Int, screenHeight: Int, edit: WallpaperEdit): CropBox {
        val (w, h) = boxSize(imageWidth, imageHeight, screenWidth, screenHeight, edit.zoom)
        val left = (edit.centerX * imageWidth - w / 2).coerceIn(0f, imageWidth - w)
        val top = (edit.centerY * imageHeight - h / 2).coerceIn(0f, imageHeight - h)
        return CropBox(left, top, w, h)
    }

    /**
     * The edit after a drag of [dx]×[dy] screen widths and heights (the picture follows the
     * finger), and a pinch of [scale], kept inside the picture.
     */
    fun moved(edit: WallpaperEdit, imageWidth: Int, imageHeight: Int, screenWidth: Int, screenHeight: Int, dx: Float, dy: Float, scale: Float = 1f): WallpaperEdit {
        if (imageWidth <= 0 || imageHeight <= 0) return edit
        val zoom = (edit.zoom * scale).roundToInt().coerceIn(WallpaperEdit.MIN_ZOOM, WallpaperEdit.MAX_ZOOM)
        val (w, h) = boxSize(imageWidth, imageHeight, screenWidth, screenHeight, zoom)
        val cx = edit.centerX - dx * w / imageWidth
        val cy = edit.centerY - dy * h / imageHeight
        return edit.copy(zoom = zoom, centerX = clampCentre(cx, w / imageWidth), centerY = clampCentre(cy, h / imageHeight))
    }

    /** The centre kept where a box [span] of the picture wide fits around it. */
    private fun clampCentre(centre: Float, span: Float): Float {
        val half = (span / 2).coerceAtMost(0.5f)
        return centre.coerceIn(half, 1f - half)
    }

    private fun boxSize(imageWidth: Int, imageHeight: Int, screenWidth: Int, screenHeight: Int, zoom: Int): Pair<Float, Float> {
        val aspect = screenWidth.toFloat() / screenHeight.coerceAtLeast(1)
        val (fillW, fillH) = if (imageWidth.toFloat() / imageHeight.coerceAtLeast(1) > aspect) {
            imageHeight * aspect to imageHeight.toFloat()
        } else {
            imageWidth.toFloat() to imageWidth / aspect
        }
        val z = zoom.coerceIn(WallpaperEdit.MIN_ZOOM, WallpaperEdit.MAX_ZOOM) / 100f
        return (fillW / z).coerceAtMost(imageWidth.toFloat()) to (fillH / z).coerceAtMost(imageHeight.toFloat())
    }

    /**
     * How much to shrink a picture when it is opened: never enlarged, kept big enough to fill the
     * screen, and otherwise at most [MAX_SCREENS] screens of pixels, so a 50-megapixel photo
     * doesn't fill the memory.
     */
    fun openScale(imageWidth: Int, imageHeight: Int, screenWidth: Int, screenHeight: Int): Float {
        if (imageWidth <= 0 || imageHeight <= 0) return 1f
        val cover = max(screenWidth.toFloat() / imageWidth, screenHeight.toFloat() / imageHeight)
        val budget = sqrt(screenWidth.toFloat() * screenHeight * MAX_SCREENS / (imageWidth.toFloat() * imageHeight))
        return min(1f, max(cover, budget))
    }

    /** The preview's size: [PREVIEW_WIDTH] wide with the screen's shape. */
    fun previewSize(screenWidth: Int, screenHeight: Int): Pair<Int, Int> =
        PREVIEW_WIDTH to (PREVIEW_WIDTH.toFloat() * screenHeight / screenWidth.coerceAtLeast(1)).roundToInt()

    /** Blur radius in pixels for a picture [width] pixels wide. */
    fun blurRadius(blur: Int, width: Int): Int = (blur * width / PREVIEW_WIDTH.toFloat()).roundToInt()

    const val PREVIEW_WIDTH = 540
    const val MAX_SCREENS = 2.5f
}

/**
 * The studio's adjustments on ARGB pixels, in place: blur, then brightness, saturation and tint,
 * then the vignette. Plain Kotlin so the tests check every step.
 */
object WallpaperFilters {

    fun apply(pixels: IntArray, width: Int, height: Int, edit: WallpaperEdit) {
        val radius = WallpaperFraming.blurRadius(edit.blur, width)
        if (radius > 0) blur(pixels, width, height, radius)
        if (edit.brightness != 0 || edit.saturation != 100 || edit.tint != null) colour(pixels, edit)
        if (edit.vignette > 0) vignette(pixels, width, height, edit.vignette / 100f)
    }

    private fun colour(pixels: IntArray, edit: WallpaperEdit) {
        val b = edit.brightness / 100f
        val s = edit.saturation / 100f
        val tint = edit.tint
        val t = if (tint == null) 0f else edit.tintStrength / 100f
        val tr = ((tint ?: 0) shr 16 and 0xFF).toFloat()
        val tg = ((tint ?: 0) shr 8 and 0xFF).toFloat()
        val tb = ((tint ?: 0) and 0xFF).toFloat()
        for (i in pixels.indices) {
            val p = pixels[i]
            var r = (p shr 16 and 0xFF).toFloat()
            var g = (p shr 8 and 0xFF).toFloat()
            var bl = (p and 0xFF).toFloat()
            // Saturation around the pixel's own grey.
            val grey = 0.299f * r + 0.587f * g + 0.114f * bl
            r = grey + (r - grey) * s
            g = grey + (g - grey) * s
            bl = grey + (bl - grey) * s
            // Brighter: towards white; darker: towards black.
            if (b > 0) {
                r += (255 - r) * b; g += (255 - g) * b; bl += (255 - bl) * b
            } else if (b < 0) {
                r *= 1 + b; g *= 1 + b; bl *= 1 + b
            }
            if (t > 0) {
                r += (tr - r) * t; g += (tg - g) * t; bl += (tb - bl) * t
            }
            pixels[i] = (p and ALPHA) or (clamp(r) shl 16) or (clamp(g) shl 8) or clamp(bl)
        }
    }

    private fun vignette(pixels: IntArray, width: Int, height: Int, strength: Float) {
        val cx = (width - 1) / 2f
        val cy = (height - 1) / 2f
        val maxD = sqrt(cx * cx + cy * cy).coerceAtLeast(1f)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val d = sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy)) / maxD
                // Untouched in the middle, darkest in the corners.
                val edge = ((d - VIGNETTE_START) / (1 - VIGNETTE_START)).coerceIn(0f, 1f)
                val f = 1 - strength * edge * edge
                if (f >= 1f) continue
                val i = y * width + x
                val p = pixels[i]
                pixels[i] = (p and ALPHA) or (clamp((p shr 16 and 0xFF) * f) shl 16) or (clamp((p shr 8 and 0xFF) * f) shl 8) or clamp((p and 0xFF) * f)
            }
        }
    }

    /** Three box blurs each way, close to a Gaussian, edges held. */
    fun blur(pixels: IntArray, width: Int, height: Int, radius: Int) {
        if (radius <= 0 || width <= 0 || height <= 0) return
        val r = IntArray(pixels.size) { pixels[it] shr 16 and 0xFF }
        val g = IntArray(pixels.size) { pixels[it] shr 8 and 0xFF }
        val b = IntArray(pixels.size) { pixels[it] and 0xFF }
        val tmp = IntArray(max(width, height))
        for (channel in arrayOf(r, g, b)) {
            repeat(BLUR_PASSES) {
                for (y in 0 until height) boxLine(channel, y * width, 1, width, radius, tmp)
                for (x in 0 until width) boxLine(channel, x, width, height, radius, tmp)
            }
        }
        for (i in pixels.indices) pixels[i] = (pixels[i] and ALPHA) or (r[i] shl 16) or (g[i] shl 8) or b[i]
    }

    /** A running-sum box blur along one row or column ([count] values, [step] apart). */
    private fun boxLine(values: IntArray, start: Int, step: Int, count: Int, radius: Int, tmp: IntArray) {
        val window = 2 * radius + 1
        var sum = 0
        for (k in -radius..radius) sum += values[start + k.coerceIn(0, count - 1) * step]
        for (k in 0 until count) {
            tmp[k] = (sum + window / 2) / window
            val out = (k - radius).coerceIn(0, count - 1)
            val into = (k + radius + 1).coerceIn(0, count - 1)
            sum += values[start + into * step] - values[start + out * step]
        }
        for (k in 0 until count) values[start + k * step] = tmp[k]
    }

    /**
     * A texture tile ([mask], [tileSize]² coverage values) over the pixels at [opacity] percent:
     * light specks on dark parts, dark on light, as the 1.25 textures are drawn. [scale] stretches
     * the tile so the pattern looks the same at preview and full size.
     */
    fun texture(pixels: IntArray, width: Int, height: Int, mask: FloatArray, tileSize: Int, opacity: Int, scale: Float) {
        if (tileSize <= 0 || mask.size < tileSize * tileSize || opacity <= 0) return
        val a = opacity / 100f
        val step = 1f / scale.coerceAtLeast(0.01f)
        for (y in 0 until height) {
            val ty = ((y * step).toInt() % tileSize) * tileSize
            for (x in 0 until width) {
                val m = mask[ty + (x * step).toInt() % tileSize] * a
                if (m <= 0f) continue
                val i = y * width + x
                val p = pixels[i]
                val r = p shr 16 and 0xFF
                val g = p shr 8 and 0xFF
                val b = p and 0xFF
                val target = if (luminance(r, g, b) < 0.5f) 255f else 0f
                pixels[i] = (p and ALPHA) or (clamp(r + (target - r) * m) shl 16) or (clamp(g + (target - g) * m) shl 8) or clamp(b + (target - b) * m)
            }
        }
    }

    /** Relative brightness 0..1 of an sRGB colour (a quick, gamma-free approximation). */
    fun luminance(r: Int, g: Int, b: Int): Float = (0.299f * r + 0.587f * g + 0.114f * b) / 255f

    private fun clamp(v: Float): Int = v.roundToInt().coerceIn(0, 255)

    private const val ALPHA = 0xFF shl 24
    private const val BLUR_PASSES = 3
    private const val VIGNETTE_START = 0.35f
}

/** The main colours of a picture, and the one that suits an accent best. */
object WallpaperPalette {

    /** Up to [count] colours (0xRRGGBB), the most common first, each clearly different from the others. */
    fun extract(pixels: IntArray, count: Int = DEFAULT_COUNT): List<Int> {
        if (pixels.isEmpty()) return emptyList()
        val buckets = HashMap<Int, LongArray>()
        val stride = max(1, pixels.size / MAX_SAMPLES)
        var i = 0
        while (i < pixels.size) {
            val p = pixels[i]
            val r = p shr 16 and 0xFF
            val g = p shr 8 and 0xFF
            val b = p and 0xFF
            val key = (r shr 4 shl 8) or (g shr 4 shl 4) or (b shr 4)
            val sums = buckets.getOrPut(key) { LongArray(4) }
            sums[0] += r.toLong(); sums[1] += g.toLong(); sums[2] += b.toLong(); sums[3]++
            i += stride
        }
        val chosen = mutableListOf<Int>()
        for ((_, s) in buckets.entries.sortedByDescending { it.value[3] }) {
            val colour = ((s[0] / s[3]).toInt() shl 16) or ((s[1] / s[3]).toInt() shl 8) or (s[2] / s[3]).toInt()
            if (chosen.none { distance(it, colour) < MIN_DISTANCE }) chosen += colour
            if (chosen.size == count) break
        }
        return chosen
    }

    /** The colour of [palette] that makes the best accent: lively and neither too dark nor too pale; null if all are grey. */
    fun accent(palette: List<Int>): Int? = palette
        .map { it to score(it) }
        .filter { it.second > MIN_ACCENT_SCORE }
        .maxByOrNull { it.second }
        ?.first

    private fun score(rgb: Int): Float {
        val r = (rgb shr 16 and 0xFF) / 255f
        val g = (rgb shr 8 and 0xFF) / 255f
        val b = (rgb and 0xFF) / 255f
        val hi = maxOf(r, g, b)
        val lo = minOf(r, g, b)
        val lightness = (hi + lo) / 2
        val saturation = if (hi == lo) 0f else (hi - lo) / (1 - abs(2 * lightness - 1)).coerceAtLeast(0.001f)
        return saturation * (1 - abs(lightness - IDEAL_LIGHTNESS) * 2)
    }

    private fun distance(a: Int, b: Int): Int {
        val dr = (a shr 16 and 0xFF) - (b shr 16 and 0xFF)
        val dg = (a shr 8 and 0xFF) - (b shr 8 and 0xFF)
        val db = (a and 0xFF) - (b and 0xFF)
        return sqrt((dr * dr + dg * dg + db * db).toFloat()).roundToInt()
    }

    const val DEFAULT_COUNT = 5
    private const val MAX_SAMPLES = 20_000
    private const val MIN_DISTANCE = 48
    private const val IDEAL_LIGHTNESS = 0.55f
    private const val MIN_ACCENT_SCORE = 0.15f
}

/** A band of the screen, top and bottom as fractions of its height. */
data class ScreenArea(val label: String, val top: Float, val bottom: Float)

/**
 * Where things usually sit on each screen, for the preview's guides and the readability check.
 * Approximate on purpose: every phone draws its own lock screen, so the guides are labelled
 * "preview only".
 */
object WallpaperAreas {
    val LOCK_CLOCK = ScreenArea("Your phone's clock", 0.07f, 0.30f)
    val LOCK_NOTIFICATIONS = ScreenArea("Notifications", 0.40f, 0.73f)
    val LOCK_SHORTCUTS = ScreenArea("Shortcuts and fingerprint", 0.80f, 0.97f)
    val HOME_CLOCK = ScreenArea("Clock", 0.06f, 0.22f)
    val HOME_APPS = ScreenArea("Apps", 0.26f, 0.78f)
    val HOME_DOCK = ScreenArea("Dock", 0.82f, 0.92f)

    fun forPreview(preview: WallpaperPreview): List<ScreenArea> = when (preview) {
        WallpaperPreview.LOCK -> listOf(LOCK_CLOCK, LOCK_NOTIFICATIONS, LOCK_SHORTCUTS)
        WallpaperPreview.HOME -> listOf(HOME_CLOCK, HOME_APPS, HOME_DOCK)
    }
}

/** How readable text will be over a part of the picture. */
enum class AreaLook { CALM, BUSY, VERY_BRIGHT }

/** Readability over the busiest parts of each screen, from the edited picture's pixels. */
object WallpaperLegibility {

    /** The mean brightness (0..1) and its spread over [area]. */
    fun measure(pixels: IntArray, width: Int, height: Int, area: ScreenArea): Pair<Float, Float> {
        val top = (area.top * height).toInt().coerceIn(0, height)
        val bottom = (area.bottom * height).toInt().coerceIn(top, height)
        val stride = max(1, (width * (bottom - top)) / SAMPLES)
        var n = 0
        var sum = 0.0
        var sq = 0.0
        var i = top * width
        val end = bottom * width
        while (i < end) {
            val p = pixels[i]
            val l = WallpaperFilters.luminance(p shr 16 and 0xFF, p shr 8 and 0xFF, p and 0xFF).toDouble()
            sum += l; sq += l * l; n++
            i += stride
        }
        if (n == 0) return 0f to 0f
        val mean = sum / n
        return mean.toFloat() to sqrt((sq / n - mean * mean).coerceAtLeast(0.0)).toFloat()
    }

    fun look(mean: Float, spread: Float): AreaLook = when {
        spread > BUSY_SPREAD -> AreaLook.BUSY
        mean > VERY_BRIGHT -> AreaLook.VERY_BRIGHT
        else -> AreaLook.CALM
    }

    /** Advice for the areas text sits on (the clock and notifications on the lock screen, the apps at home). */
    fun advice(pixels: IntArray, width: Int, height: Int, preview: WallpaperPreview): List<String> {
        val areas = when (preview) {
            WallpaperPreview.LOCK -> listOf(WallpaperAreas.LOCK_CLOCK, WallpaperAreas.LOCK_NOTIFICATIONS)
            WallpaperPreview.HOME -> listOf(WallpaperAreas.HOME_CLOCK, WallpaperAreas.HOME_APPS)
        }
        return areas.mapNotNull { area ->
            val (mean, spread) = measure(pixels, width, height, area)
            when (look(mean, spread)) {
                AreaLook.BUSY -> "${area.label}: the picture is busy there. A little blur or a darker picture keeps text easy to read."
                AreaLook.VERY_BRIGHT -> "${area.label}: the picture is very bright there. Light text may be hard to read; try lowering the brightness."
                AreaLook.CALM -> null
            }
        }
    }

    /** Light (true) or dark (false) text over a part of the picture with brightness [mean]. */
    fun lightText(mean: Float): Boolean = mean < LIGHT_TEXT_BELOW

    private const val SAMPLES = 12_000
    private const val BUSY_SPREAD = 0.24f
    private const val VERY_BRIGHT = 0.82f
    private const val LIGHT_TEXT_BELOW = 0.6f
}

/** What the phone allows, read once when the studio opens. */
data class WallpaperSupport(
    /** Android has a wallpaper service (some TVs and very small builds don't). */
    val supported: Boolean = true,
    /** Not turned off by an administrator or work-profile policy. */
    val allowed: Boolean = true,
    /** The home screen shows a live (animated) wallpaper, which an app can't put back. */
    val liveHome: Boolean = false,
    /** AI Launcher may read the current wallpaper, so it can keep a copy to restore. */
    val canKeepCopy: Boolean = false,
) {
    val canApply: Boolean get() = supported && allowed

    /** Why the studio can't set a wallpaper here, or null when it can. */
    val blockedReason: String?
        get() = when {
            !supported -> "This phone has no wallpaper service, so apps can't set a wallpaper."
            !allowed -> "Changing the wallpaper is turned off on this phone (by an administrator or a work profile)."
            else -> null
        }

    /** Honest notes shown before applying. */
    fun notes(target: WallpaperTarget): List<String> = buildList {
        blockedReason?.let { add(it); return@buildList }
        if (target.home && liveHome) {
            add("Your home screen has a live wallpaper. Apps can't put a live wallpaper back: to get it again, choose it in Android's wallpaper picker.")
        }
        if (!canKeepCopy) {
            add("Android lets AI Launcher read your current wallpaper only with storage or all-files access, so Restore won't be offered for it this time.")
        }
        if (target.lock) {
            add("Some phones replace the lock-screen picture with their own features, such as rotating lock-screen pictures. If it doesn't change, turn those off in the phone's settings.")
        }
    }
}

/**
 * The wallpapers kept before the studio last applied one, so Restore can put them back.
 * [homeKept] and [lockKept]: a copy of that picture was saved. [homeWasDefault]: the home screen
 * had the phone's built-in wallpaper (put back by clearing). [lockWasShared]: the lock screen
 * showed the home wallpaper (put back by removing the lock-screen picture).
 */
@Serializable
data class WallpaperBackup(
    val target: WallpaperTarget,
    val takenAtMillis: Long,
    val homeKept: Boolean = false,
    val homeWasDefault: Boolean = false,
    val lockKept: Boolean = false,
    val lockWasShared: Boolean = false,
) {
    /** Whether every screen the studio changed can be put back. */
    val restorable: Boolean
        get() = (!target.home || homeKept || homeWasDefault) && (!target.lock || lockKept || lockWasShared)
}
