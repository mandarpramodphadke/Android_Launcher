package com.ailauncher.domain.model

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.serialization.json.Json
import org.junit.Test

class WallpaperStudioTest {

    private fun rgb(r: Int, g: Int, b: Int) = (0xFF shl 24) or (r shl 16) or (g shl 8) or b

    private fun solid(size: Int, colour: Int) = IntArray(size) { colour }

    @Test
    fun theEditStaysInRangeAndTheTextIsOneShortLine() {
        val wild = WallpaperEdit(
            zoom = 900, centerX = Float.NaN, centerY = 3f, brightness = -200, saturation = 999, blur = 50,
            vignette = -4, tint = -1, tintStrength = 100, textureOpacity = 99, text = "  Line one\nline two " + "x".repeat(80),
        ).cleaned()
        assertThat(wild.zoom).isEqualTo(WallpaperEdit.MAX_ZOOM)
        assertThat(wild.centerX).isEqualTo(0.5f)
        assertThat(wild.centerY).isEqualTo(1f)
        assertThat(wild.brightness).isEqualTo(WallpaperEdit.MIN_BRIGHTNESS)
        assertThat(wild.saturation).isEqualTo(WallpaperEdit.MAX_SATURATION)
        assertThat(wild.blur).isEqualTo(WallpaperEdit.MAX_BLUR)
        assertThat(wild.vignette).isEqualTo(0)
        assertThat(wild.tint).isEqualTo(0xFFFFFF)
        assertThat(wild.tintStrength).isEqualTo(WallpaperEdit.MAX_TINT)
        assertThat(wild.textureOpacity).isEqualTo(TextureSettings.MAX_OPACITY)
        assertThat(wild.text).doesNotContain("\n")
        assertThat(wild.text.length).isAtMost(WallpaperEdit.MAX_TEXT)
        assertThat(wild.lockText).startsWith("Line one line two")
        // Spaces typed at the end stay while editing; only the drawn text is trimmed.
        assertThat(WallpaperEdit(text = "Hello ").cleaned().text).isEqualTo("Hello ")
        assertThat(WallpaperEdit(text = "Hello ").lockText).isEqualTo("Hello")
        assertThat(WallpaperEdit().cleaned()).isEqualTo(WallpaperEdit())
        assertThat(WallpaperEdit().adjusted).isFalse()
        assertThat(WallpaperEdit(blur = 3).adjusted).isTrue()
        // Undoing the adjustments keeps where the picture sits and the lock-screen text.
        val placed = WallpaperEdit(zoom = 150, centerX = 0.3f, brightness = -20, texture = Texture.GRAIN, text = "Hi")
        assertThat(placed.withoutAdjustments()).isEqualTo(WallpaperEdit(zoom = 150, centerX = 0.3f, text = "Hi"))
        // Stored as JSON, read back the same.
        val json = Json { ignoreUnknownKeys = true }
        assertThat(json.decodeFromString(WallpaperEdit.serializer(), json.encodeToString(WallpaperEdit.serializer(), placed))).isEqualTo(placed)
    }

    @Test
    fun thePictureFillsTheScreenAndPanningStaysInside() {
        // A landscape photo on a tall screen: full height, a slice of the width.
        val box = WallpaperFraming.visible(4000, 3000, 1080, 2400, WallpaperEdit())
        assertThat(box.height).isEqualTo(3000f)
        assertThat(box.width).isWithin(0.5f).of(1350f)
        assertThat(box.left).isWithin(0.5f).of(1325f)
        // Twice the zoom shows half as much.
        val zoomed = WallpaperFraming.visible(4000, 3000, 1080, 2400, WallpaperEdit(zoom = 200))
        assertThat(zoomed.height).isEqualTo(1500f)
        // A centre at the edge is held so the screen never shows past the picture.
        val edge = WallpaperFraming.visible(4000, 3000, 1080, 2400, WallpaperEdit(centerX = 0f))
        assertThat(edge.left).isEqualTo(0f)
        // Dragging right moves the picture right: the box goes left, and stops at the edge.
        val moved = WallpaperFraming.moved(WallpaperEdit(), 4000, 3000, 1080, 2400, dx = 0.5f, dy = 0f)
        assertThat(moved.centerX).isLessThan(0.5f)
        val far = WallpaperFraming.moved(WallpaperEdit(), 4000, 3000, 1080, 2400, dx = 10f, dy = 10f)
        val farBox = WallpaperFraming.visible(4000, 3000, 1080, 2400, far)
        assertThat(farBox.left).isEqualTo(0f)
        assertThat(farBox.top).isEqualTo(0f)
        // A pinch zooms within the limits.
        assertThat(WallpaperFraming.moved(WallpaperEdit(), 4000, 3000, 1080, 2400, 0f, 0f, scale = 10f).zoom).isEqualTo(WallpaperEdit.MAX_ZOOM)
        assertThat(WallpaperFraming.moved(WallpaperEdit(zoom = 150), 4000, 3000, 1080, 2400, 0f, 0f, scale = 0.1f).zoom).isEqualTo(WallpaperEdit.MIN_ZOOM)
    }

    @Test
    fun bigPicturesShrinkWhenOpenedButStillFillTheScreen() {
        // 50 megapixels shrink, but still fill the screen's height.
        val scale = WallpaperFraming.openScale(8160, 6120, 1080, 2400)
        assertThat(scale).isLessThan(1f)
        assertThat(6120 * scale).isWithin(0.5f).of(2400f)
        // A big square photo shrinks to a few screens' worth of pixels.
        val square = WallpaperFraming.openScale(8000, 8000, 1080, 2400)
        assertThat(8000f * 8000 * square * square).isAtMost(1080f * 2400 * WallpaperFraming.MAX_SCREENS * 1.01f)
        assertThat(8000 * square).isAtLeast(2400f)
        // Small pictures are never enlarged.
        assertThat(WallpaperFraming.openScale(800, 600, 1080, 2400)).isEqualTo(1f)
        // The preview has the screen's shape.
        assertThat(WallpaperFraming.previewSize(1080, 2400)).isEqualTo(540 to 1200)
        // Blur looks the same at preview and full size.
        assertThat(WallpaperFraming.blurRadius(4, 540)).isEqualTo(4)
        assertThat(WallpaperFraming.blurRadius(4, 1080)).isEqualTo(8)
    }

    @Test
    fun filtersDarkenBrightenDesaturateTintAndBlur() {
        val grey = rgb(100, 100, 100)
        val darker = solid(4, grey).also { WallpaperFilters.apply(it, 2, 2, WallpaperEdit(brightness = -50)) }
        assertThat(darker[0] and 0xFF).isEqualTo(50)
        assertThat(darker[0] ushr 24).isEqualTo(0xFF)
        val brighter = solid(4, grey).also { WallpaperFilters.apply(it, 2, 2, WallpaperEdit(brightness = 40)) }
        assertThat(brighter[0] and 0xFF).isEqualTo(162)
        val red = solid(4, rgb(200, 40, 40)).also { WallpaperFilters.apply(it, 2, 2, WallpaperEdit(saturation = 0)) }
        val r = red[0] shr 16 and 0xFF
        assertThat(red[0] shr 8 and 0xFF).isEqualTo(r)
        assertThat(red[0] and 0xFF).isEqualTo(r)
        val tinted = solid(4, rgb(0, 0, 0)).also { WallpaperFilters.apply(it, 2, 2, WallpaperEdit(tint = 0x0000FF, tintStrength = 50)) }
        assertThat(tinted[0] and 0xFF).isEqualTo(128)
        // Nothing changes without adjustments.
        val plain = intArrayOf(rgb(1, 2, 3), rgb(200, 100, 50))
        WallpaperFilters.apply(plain, 2, 1, WallpaperEdit())
        assertThat(plain).isEqualTo(intArrayOf(rgb(1, 2, 3), rgb(200, 100, 50)))
        // A blur spreads a single white pixel and keeps the overall light.
        val w = 21
        val dot = solid(w * w, rgb(0, 0, 0)).also { it[10 * w + 10] = rgb(255, 255, 255) }
        WallpaperFilters.blur(dot, w, w, 2)
        assertThat(dot[10 * w + 10] and 0xFF).isLessThan(255)
        assertThat(dot[10 * w + 11] and 0xFF).isGreaterThan(0)
        assertThat(dot[0] and 0xFF).isEqualTo(0)
    }

    @Test
    fun theVignetteDarkensCornersNotTheMiddle() {
        val w = 41
        val px = solid(w * w, rgb(200, 200, 200))
        WallpaperFilters.apply(px, w, w, WallpaperEdit(vignette = 80))
        assertThat(px[20 * w + 20] and 0xFF).isEqualTo(200)
        assertThat(px[0] and 0xFF).isLessThan(100)
    }

    @Test
    fun texturesLightenDarkPartsAndDarkenLightOnes() {
        val mask = FloatArray(4) { 1f }
        val dark = solid(4, rgb(0, 0, 0)).also { WallpaperFilters.texture(it, 2, 2, mask, 2, 20, 1f) }
        assertThat(dark[0] and 0xFF).isEqualTo(51)
        val light = solid(4, rgb(255, 255, 255)).also { WallpaperFilters.texture(it, 2, 2, mask, 2, 20, 1f) }
        assertThat(light[0] and 0xFF).isEqualTo(204)
        // An empty mask changes nothing.
        val untouched = solid(4, rgb(9, 9, 9)).also { WallpaperFilters.texture(it, 2, 2, FloatArray(4), 2, 40, 1f) }
        assertThat(untouched[0]).isEqualTo(rgb(9, 9, 9))
    }

    @Test
    fun thePaletteFindsTheMainColoursAndALivelyAccent() {
        val px = IntArray(1000) { i -> if (i < 600) rgb(20, 24, 30) else if (i < 900) rgb(30, 120, 220) else rgb(240, 240, 240) }
        val palette = WallpaperPalette.extract(px)
        assertThat(palette).hasSize(3)
        assertThat(palette[0]).isEqualTo(0x14181E)
        assertThat(palette[1]).isEqualTo(0x1E78DC)
        // The blue is the accent, not the near-black or the white.
        assertThat(WallpaperPalette.accent(palette)).isEqualTo(0x1E78DC)
        // A grey picture has no accent.
        assertThat(WallpaperPalette.accent(listOf(0x808080, 0x202020))).isNull()
        assertThat(WallpaperPalette.extract(IntArray(0))).isEmpty()
    }

    @Test
    fun readabilityAdviceFollowsBusyAndBrightAreas() {
        val w = 40
        val h = 100
        // Calm and dark: no advice.
        assertThat(WallpaperLegibility.advice(solid(w * h, rgb(30, 30, 30)), w, h, WallpaperPreview.LOCK)).isEmpty()
        // Very bright everywhere: advice for the clock and the notifications.
        val bright = WallpaperLegibility.advice(solid(w * h, rgb(250, 250, 250)), w, h, WallpaperPreview.LOCK)
        assertThat(bright).hasSize(2)
        assertThat(bright[0]).contains("bright")
        // Stripes are busy.
        val stripes = IntArray(w * h) { i -> if ((i % w) % 2 == 0) rgb(0, 0, 0) else rgb(255, 255, 255) }
        assertThat(WallpaperLegibility.advice(stripes, w, h, WallpaperPreview.HOME).first()).contains("busy")
        assertThat(WallpaperLegibility.lightText(0.2f)).isTrue()
        assertThat(WallpaperLegibility.lightText(0.9f)).isFalse()
        // The guides of each preview are labelled bands inside the screen.
        for (preview in WallpaperPreview.entries) {
            WallpaperAreas.forPreview(preview).forEach { assertThat(it.top).isLessThan(it.bottom); assertThat(it.bottom).isAtMost(1f) }
        }
        // The two "clear" text positions, at the largest size on a 9:20 phone, stay out of the
        // phone's own clock, notifications and shortcuts; the default is one of them.
        val halfHeight = LockTextSize.LARGE.fraction * 9f / 20f
        for (clear in listOf(LockTextPosition.UNDER_CLOCK, LockTextPosition.ABOVE_SHORTCUTS)) {
            WallpaperAreas.forPreview(WallpaperPreview.LOCK).forEach { area ->
                val outside = clear.centre + halfHeight <= area.top || clear.centre - halfHeight >= area.bottom
                assertWithMessage("${clear.name} vs ${area.label}").that(outside).isTrue()
            }
        }
        assertThat(WallpaperEdit().textPosition).isEqualTo(LockTextPosition.UNDER_CLOCK)
    }

    @Test
    fun supportChecksSayWhatCanAndCantBeDone() {
        assertThat(WallpaperSupport().canApply).isTrue()
        val blocked = WallpaperSupport(allowed = false)
        assertThat(blocked.canApply).isFalse()
        assertThat(blocked.notes(WallpaperTarget.BOTH)).containsExactly(blocked.blockedReason)
        val live = WallpaperSupport(liveHome = true, canKeepCopy = true)
        assertThat(live.notes(WallpaperTarget.HOME).single()).contains("live wallpaper")
        assertThat(live.notes(WallpaperTarget.LOCK).joinToString()).doesNotContain("live wallpaper")
        assertThat(WallpaperSupport(canKeepCopy = false).notes(WallpaperTarget.HOME).joinToString()).contains("Restore")
        assertThat(WallpaperSupport(canKeepCopy = true).notes(WallpaperTarget.LOCK).single()).contains("lock-screen")
        // A backup restores only what it can put back.
        assertThat(WallpaperBackup(WallpaperTarget.BOTH, 0, homeKept = true, lockWasShared = true).restorable).isTrue()
        assertThat(WallpaperBackup(WallpaperTarget.BOTH, 0, homeKept = true).restorable).isFalse()
        assertThat(WallpaperBackup(WallpaperTarget.HOME, 0, homeWasDefault = true).restorable).isTrue()
        assertThat(WallpaperBackup(WallpaperTarget.LOCK, 0).restorable).isFalse()
    }
}
