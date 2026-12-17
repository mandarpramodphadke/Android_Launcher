package com.ailauncher.presentation.theme

import android.graphics.Bitmap
import android.graphics.Matrix
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import com.ailauncher.domain.model.Texture
import kotlin.math.roundToInt

/** TEXTURES (1.25): texture tiles as bitmaps, made on first use and kept (a few, 256 KB each). */
object TextureBrush {
    private val cache = LruCache<Pair<Texture, Int>, ImageBitmap>(6)

    fun tile(texture: Texture, softness: Int): ImageBitmap {
        val key = texture to softness
        cache.get(key)?.let { return it }
        val size = TextureTiles.SIZE
        val mask = TextureTiles.mask(texture, softness, size)
        // White, with the pattern in the alpha channel: the layer's colour filter paints it.
        val pixels = IntArray(mask.size) { ((mask[it] * 255f).roundToInt().coerceIn(0, 255) shl 24) or 0xFFFFFF }
        val bitmap = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888).asImageBitmap()
        cache.put(key, bitmap)
        return bitmap
    }

    /** A repeating brush of [tile], [scale] times its size (tiles are drawn at half a pixel per dp). */
    fun brush(tile: ImageBitmap, scale: Float, density: Float): Brush {
        val shader = ImageShader(tile, TileMode.Repeated, TileMode.Repeated)
        val factor = (density / 2f * scale).coerceAtLeast(0.25f)
        shader.setLocalMatrix(Matrix().apply { setScale(factor, factor) })
        return ShaderBrush(shader)
    }
}

/** Draws [plan] (wash, then texture) over whatever is behind; nothing at all for an empty plan. */
@Composable
fun ThemeBackdrop(plan: BackdropPlan, modifier: Modifier = Modifier) {
    if (plan.isEmpty) return
    val density = LocalDensity.current.density
    val layer = plan.texture
    val textureBrush = remember(layer?.texture, layer?.softness, layer?.scale, density) {
        layer?.let { TextureBrush.brush(TextureBrush.tile(it.texture, it.softness), it.scale, density) }
    }
    val textureFilter = remember(layer?.color) { layer?.let { ColorFilter.tint(it.color, BlendMode.SrcIn) } }
    Canvas(modifier) {
        plan.wash?.let { wash ->
            drawRect(
                Brush.linearGradient(
                    0f to wash.start.copy(alpha = wash.alpha),
                    0.55f to wash.start.copy(alpha = 0f),
                    1f to wash.end.copy(alpha = wash.alpha * 0.85f),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height),
                ),
            )
        }
        if (layer != null && textureBrush != null) drawRect(textureBrush, alpha = layer.alpha, colorFilter = textureFilter)
    }
}

/**
 * The launcher's screens with the theme's gradient and texture behind them (where the user wants
 * them on screens too). The screen's own background becomes see-through for [content], so its
 * Scaffold shows the backdrop; with nothing to draw, [content] is shown as it always was.
 */
@Composable
fun ScreenBackdrop(content: @Composable () -> Unit) {
    val studio = LocalLauncherStyle.current.studio
    val scheme = MaterialTheme.colorScheme
    val plan = remember(scheme, studio) { if (studio.backdropOnScreens) Backdrops.screen(scheme, studio) else BackdropPlan.NONE }
    if (plan.isEmpty) {
        content()
        return
    }
    Box(Modifier.fillMaxSize().background(scheme.background)) {
        ThemeBackdrop(plan, Modifier.fillMaxSize())
        MaterialTheme(colorScheme = scheme.copy(background = Color.Transparent), typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) {
            content()
        }
    }
}
