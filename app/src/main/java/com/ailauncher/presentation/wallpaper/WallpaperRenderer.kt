package com.ailauncher.presentation.wallpaper

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import androidx.core.graphics.createBitmap
import com.ailauncher.domain.model.ClockFont
import com.ailauncher.domain.model.ScreenArea
import com.ailauncher.domain.model.Texture
import com.ailauncher.domain.model.WallpaperEdit
import com.ailauncher.domain.model.WallpaperFilters
import com.ailauncher.domain.model.WallpaperFraming
import com.ailauncher.domain.model.WallpaperLegibility
import com.ailauncher.domain.model.WallpaperPalette
import com.ailauncher.domain.model.WallpaperPreview
import com.ailauncher.presentation.theme.TextureTiles
import kotlin.math.roundToInt

/** A rendered picture and its pixels (before any lock-screen text), for the palette and the readability check. */
class RenderedWallpaper(val bitmap: Bitmap, val pixels: IntArray)

/** What the studio shows for one edit: the small home and lock pictures, and what was read from them. */
class WallpaperPreviewSet(
    val home: Bitmap,
    val lock: Bitmap,
    val palette: List<Int>,
    val accent: Int?,
    val homeAdvice: List<String>,
    val lockAdvice: List<String>,
)

/**
 * WALLPAPER_STUDIO (1.28): draws the picture as the screen will show it. The preview and the
 * wallpaper that is set come from the same steps (crop, the domain's filters, the 1.25 texture
 * tile, then the lock-screen text), only at different sizes, so what the studio shows is what
 * Android gets.
 */
object WallpaperRenderer {

    private val masks = HashMap<Texture, FloatArray>()

    /** The studio's preview of [edit] for a [screenWidth]×[screenHeight] screen. Call off the main thread. */
    fun preview(source: Bitmap, edit: WallpaperEdit, screenWidth: Int, screenHeight: Int): WallpaperPreviewSet {
        val (width, height) = WallpaperFraming.previewSize(screenWidth, screenHeight)
        val base = render(source, edit, width, height)
        val palette = WallpaperPalette.extract(base.pixels)
        return WallpaperPreviewSet(
            home = base.bitmap,
            lock = withLockText(base, edit),
            palette = palette,
            accent = WallpaperPalette.accent(palette),
            homeAdvice = WallpaperLegibility.advice(base.pixels, width, height, WallpaperPreview.HOME),
            lockAdvice = WallpaperLegibility.advice(base.pixels, width, height, WallpaperPreview.LOCK),
        )
    }

    /** [source] cropped to [edit]'s framing at [width]×[height], adjusted and textured. Call off the main thread. */
    fun render(source: Bitmap, edit: WallpaperEdit, width: Int, height: Int): RenderedWallpaper {
        val out = createBitmap(width, height)
        val box = WallpaperFraming.visible(source.width, source.height, width, height, edit)
        val src = Rect(box.left.roundToInt(), box.top.roundToInt(), box.right.roundToInt().coerceAtMost(source.width), box.bottom.roundToInt().coerceAtMost(source.height))
        Canvas(out).drawBitmap(source, src, Rect(0, 0, width, height), Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG))
        val pixels = IntArray(width * height)
        out.getPixels(pixels, 0, width, 0, 0, width, height)
        if (edit.adjusted) {
            WallpaperFilters.apply(pixels, width, height, edit)
            if (edit.texture != Texture.NONE) {
                WallpaperFilters.texture(pixels, width, height, mask(edit.texture), TextureTiles.SIZE, edit.textureOpacity, width / WallpaperFraming.PREVIEW_WIDTH.toFloat())
            }
            out.setPixels(pixels, 0, width, 0, 0, width, height)
        }
        return RenderedWallpaper(out, pixels)
    }

    /** A copy of [base] with [edit]'s lock-screen text, or [base] itself when there is none. */
    fun withLockText(base: RenderedWallpaper, edit: WallpaperEdit): Bitmap {
        val text = edit.lockText
        if (text.isBlank()) return base.bitmap
        val bitmap = base.bitmap.copy(Bitmap.Config.ARGB_8888, true)
        val w = bitmap.width
        val h = bitmap.height
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            typeface = typeface(edit.textFont)
            textSize = w * edit.textSize.fraction
            textAlign = Paint.Align.CENTER
        }
        // Shrunk to fit the width with a margin, never cut.
        val widest = w * TEXT_WIDTH
        val measured = paint.measureText(text)
        if (measured > widest) paint.textSize *= widest / measured
        val centre = h * edit.textPosition.centre
        val band = ScreenArea("", (centre - paint.textSize) / h, (centre + paint.textSize) / h)
        val (mean, _) = WallpaperLegibility.measure(base.pixels, w, h, band)
        val light = WallpaperLegibility.lightText(mean)
        paint.color = if (light) Color.WHITE else DARK_TEXT
        paint.setShadowLayer(paint.textSize * SHADOW_RADIUS, 0f, paint.textSize * SHADOW_DY, if (light) LIGHT_TEXT_SHADOW else DARK_TEXT_SHADOW)
        val baseline = centre - (paint.descent() + paint.ascent()) / 2
        Canvas(bitmap).drawText(text, w / 2f, baseline, paint)
        return bitmap
    }

    private fun typeface(font: ClockFont): Typeface = when (font) {
        ClockFont.DEFAULT -> Typeface.create("sans-serif-medium", Typeface.NORMAL)
        ClockFont.CONDENSED -> Typeface.create("sans-serif-condensed", Typeface.NORMAL)
        ClockFont.SERIF -> Typeface.SERIF
        ClockFont.MONO -> Typeface.MONOSPACE
        ClockFont.BOLD -> Typeface.DEFAULT_BOLD
    }

    private fun mask(texture: Texture): FloatArray = synchronized(masks) { masks.getOrPut(texture) { TextureTiles.mask(texture) } }

    private const val TEXT_WIDTH = 0.86f
    private const val SHADOW_RADIUS = 0.18f
    private const val SHADOW_DY = 0.05f
    private const val DARK_TEXT = 0xFF15171C.toInt()
    private const val LIGHT_TEXT_SHADOW = 0x8C000000.toInt()
    private const val DARK_TEXT_SHADOW = 0x66FFFFFF
}
