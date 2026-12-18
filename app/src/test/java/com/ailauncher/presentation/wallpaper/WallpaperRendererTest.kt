package com.ailauncher.presentation.wallpaper

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.ailauncher.domain.model.LockTextPosition
import com.ailauncher.domain.model.WallpaperEdit
import com.ailauncher.domain.model.WallpaperFraming
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** WALLPAPER_STUDIO (1.28): the renderer the preview and the wallpaper that is set both use. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = Application::class)
class WallpaperRendererTest {

    /** A 3:4 picture: red on the left half, blue on the right. */
    private val photo: Bitmap = Bitmap.createBitmap(1200, 1600, Bitmap.Config.ARGB_8888).apply {
        val canvas = Canvas(this)
        canvas.drawColor(Color.RED)
        canvas.drawRect(width / 2f, 0f, width.toFloat(), height.toFloat(), Paint().apply { color = Color.BLUE })
    }

    private fun redShare(pixels: IntArray) = pixels.count { Color.red(it) > 200 && Color.blue(it) < 60 } / pixels.size.toFloat()

    @Test
    fun `renders at the asked size and its pixels are the bitmap's`() {
        val (w, h) = WallpaperFraming.previewSize(1080, 2400)
        val rendered = WallpaperRenderer.render(photo, WallpaperEdit(), w, h)
        assertEquals(w, rendered.bitmap.width)
        assertEquals(h, rendered.bitmap.height)
        assertEquals(w * h, rendered.pixels.size)
        listOf(3 to 7, w / 2 to h / 2, w - 2 to h - 3).forEach { (x, y) -> assertEquals(rendered.bitmap.getPixel(x, y), rendered.pixels[y * w + x]) }
    }

    @Test
    fun `framing decides which part of the picture shows`() {
        val centred = WallpaperRenderer.render(photo, WallpaperEdit(), 540, 1200)
        assertEquals(0.5f, redShare(centred.pixels), 0.03f)
        val left = WallpaperRenderer.render(photo, WallpaperEdit(centerX = 0f), 540, 1200)
        assertTrue("moved left shows more of the red half", redShare(left.pixels) > 0.75f)
        val right = WallpaperRenderer.render(photo, WallpaperEdit(centerX = 1f), 540, 1200)
        assertTrue("moved right shows more of the blue half", redShare(right.pixels) < 0.25f)
    }

    @Test
    fun `adjustments change the pixels and the bitmap together`() {
        val plain = WallpaperRenderer.render(photo, WallpaperEdit(), 540, 1200)
        val darker = WallpaperRenderer.render(photo, WallpaperEdit(brightness = -50), 540, 1200)
        assertTrue(Color.red(darker.pixels[600 * 540 + 10]) < Color.red(plain.pixels[600 * 540 + 10]))
        assertEquals(darker.bitmap.getPixel(10, 600), darker.pixels[600 * 540 + 10])
    }

    @Test
    fun `lock text is drawn on a copy, inside its band`() {
        val base = WallpaperRenderer.render(photo, WallpaperEdit(), 540, 1200)
        val before = base.pixels.copyOf()
        assertSame("no text: the home picture is used as is", base.bitmap, WallpaperRenderer.withLockText(base, WallpaperEdit()))
        assertSame(base.bitmap, WallpaperRenderer.withLockText(base, WallpaperEdit(text = "   ")))

        val edit = WallpaperEdit(text = "Make today count", textPosition = LockTextPosition.MIDDLE)
        val lock = WallpaperRenderer.withLockText(base, edit)
        assertNotSame(base.bitmap, lock)
        val after = IntArray(540 * 1200).also { lock.getPixels(it, 0, 540, 0, 0, 540, 1200) }
        val changedRows = (0 until 1200).filter { y -> (0 until 540).any { x -> after[y * 540 + x] != before[y * 540 + x] } }
        assertFalse("the text was drawn", changedRows.isEmpty())
        val centre = 1200 * LockTextPosition.MIDDLE.centre
        val reach = 540 * edit.textSize.fraction * 2
        assertTrue("only rows near the text changed: ${changedRows.first()}..${changedRows.last()}", changedRows.all { it in (centre - reach).toInt()..(centre + reach).toInt() })
        // The home picture underneath is untouched.
        val home = IntArray(540 * 1200).also { base.bitmap.getPixels(it, 0, 540, 0, 0, 540, 1200) }
        assertTrue(home.contentEquals(before))
    }

    @Test
    fun `the preview set reads the palette and advice from the picture`() {
        val set = WallpaperRenderer.preview(photo, WallpaperEdit(), 1080, 2400)
        val (w, h) = WallpaperFraming.previewSize(1080, 2400)
        assertEquals(w, set.home.width)
        assertEquals(h, set.lock.height)
        assertSame(set.home, set.lock)
        assertTrue(set.palette.isNotEmpty())
        assertTrue("red and blue are both found", set.palette.any { Color.red(it) > 200 && Color.blue(it) < 60 } && set.palette.any { Color.blue(it) > 200 && Color.red(it) < 60 })
    }
}
