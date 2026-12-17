package com.ailauncher.presentation.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import com.ailauncher.domain.model.ContrastLevel
import com.ailauncher.domain.model.Texture
import com.ailauncher.domain.model.TextureTint
import com.ailauncher.domain.model.ThemeStudio

/** THEME_PRESETS_2 / TEXTURES (1.25): what is drawn behind the content, from back to front. */
@Immutable
data class BackdropPlan(val wash: Wash? = null, val texture: TextureLayer? = null) {
    val isEmpty: Boolean get() = wash == null && texture == null

    companion object {
        val NONE = BackdropPlan()
    }
}

/** A diagonal wash: [start] at the top corner, clear in the middle, [end] at the bottom corner. */
@Immutable
data class Wash(val start: Color, val end: Color, val alpha: Float)

/** A texture tile repeated across the area, in [color] at [alpha]; [scale] multiplies its size. */
@Immutable
data class TextureLayer(val texture: Texture, val color: Color, val alpha: Float, val scale: Float, val softness: Int)

/**
 * The rules for gradients and textures. Behind screens, nothing may take text below the contrast
 * level ([ContrastLevel.ratio]): each layer is drawn only as strongly as every text colour on the
 * screen background allows, checked against the layer's strongest point. Over the wallpaper the
 * launcher can't know the colours behind, so the home screen gets a fixed, gentler share and keeps
 * its own text shadows (READABLE_TEXT).
 */
object Backdrops {

    /** The most a full-strength gradient mixes into a screen's background. */
    const val SCREEN_WASH = 0.30f

    /** The most a full-strength gradient covers the wallpaper. */
    const val HOME_WASH = 0.40f

    /** The share of a texture's opacity used over the wallpaper ([ContrastLevel.HIGH]: [HOME_TEXTURE_HIGH]). */
    const val HOME_TEXTURE = 0.6f
    const val HOME_TEXTURE_HIGH = 0.35f

    /** How far the home gradient's colours lean to the shade the text needs (dark under light text). */
    private const val HOME_SHADE = 0.35f

    private const val STEP = 0.005f

    /** Behind the launcher's own screens (settings, planner, dashboard, …). */
    fun screen(scheme: ColorScheme, studio: ThemeStudio): BackdropPlan {
        if (!studio.hasBackdrop) return BackdropPlan.NONE
        val ratio = studio.contrast.ratio
        // Glass screens are see-through: check over dark, light and mid-grey wallpapers.
        val behind = if (scheme.background.alpha < 1f) WALLPAPERS.map { scheme.background.compositeOver(it) } else listOf(scheme.background)
        val texts = listOf(scheme.onBackground, scheme.onSurface, scheme.onSurfaceVariant)

        var surfaces = behind
        val wash = if (studio.gradient > 0) {
            val requested = studio.gradient / 100f * SCREEN_WASH
            val start = scheme.primary
            val end = scheme.secondary
            val alpha = minOf(maxOverlay(behind, start, texts, ratio, requested), maxOverlay(behind, end, texts, ratio, requested))
            if (alpha > 0f) {
                surfaces = behind + behind.flatMap { bg -> listOf(lerp(bg, start, alpha), lerp(bg, end, alpha)) }
                Wash(start, end, alpha)
            } else {
                null
            }
        } else {
            null
        }
        val texture = studio.texture.takeIf { it.texture != Texture.NONE }?.let { t ->
            val color = when (t.tint) {
                TextureTint.NEUTRAL -> scheme.onBackground.copy(alpha = 1f)
                TextureTint.ACCENT -> scheme.primary
                TextureTint.SECONDARY -> scheme.secondary
            }
            val alpha = maxOverlay(surfaces, color, texts, ratio, t.opacity / 100f)
            if (alpha > 0f) TextureLayer(t.texture, color, alpha, t.scale / 100f, t.softness) else null
        }
        return BackdropPlan(wash, texture)
    }

    /** Over the wallpaper on the home screen; [lightText] when the home text is light (a dark wallpaper). */
    fun home(scheme: ColorScheme, studio: ThemeStudio, lightText: Boolean): BackdropPlan {
        if (!studio.hasBackdrop) return BackdropPlan.NONE
        val high = studio.contrast == ContrastLevel.HIGH
        val shade = if (lightText) Color.Black else Color.White
        val wash = if (studio.gradient > 0) {
            val strength = studio.gradient / 100f * HOME_WASH * if (high) 0.6f else 1f
            Wash(lerp(scheme.primary, shade, HOME_SHADE), lerp(scheme.secondary, shade, HOME_SHADE), strength)
        } else {
            null
        }
        val texture = studio.texture.takeIf { it.texture != Texture.NONE }?.let { t ->
            val color = when (t.tint) {
                TextureTint.NEUTRAL -> if (lightText) Color.White else Color.Black
                TextureTint.ACCENT -> scheme.primary
                TextureTint.SECONDARY -> scheme.secondary
            }
            TextureLayer(t.texture, color, t.opacity / 100f * if (high) HOME_TEXTURE_HIGH else HOME_TEXTURE, t.scale / 100f, t.softness)
        }
        return BackdropPlan(wash, texture)
    }

    /**
     * The strongest [overlay] (0..[requested]) over each of [backgrounds] that keeps every one of
     * [texts] at [ratio], or at the contrast it already had if that was lower (an overlay never makes
     * text worse than it was and never takes it below the level).
     */
    fun maxOverlay(backgrounds: List<Color>, overlay: Color, texts: List<Color>, ratio: Double, requested: Float): Float {
        val targets = backgrounds.map { bg -> texts.map { text -> minOf(ratio, StudioColors.contrast(text.compositeOver(bg), bg)) } }
        var alpha = requested.coerceIn(0f, 1f)
        while (alpha > 0f) {
            val ok = backgrounds.withIndex().all { (i, bg) ->
                val mixed = lerp(bg, overlay, alpha)
                texts.withIndex().all { (j, text) -> StudioColors.contrast(text.compositeOver(mixed), mixed) >= targets[i][j] - 1e-6 }
            }
            if (ok) return alpha
            alpha -= STEP
        }
        return 0f
    }

    private val WALLPAPERS = listOf(Color.Black, Color.White, Color(0xFF808080))
}
