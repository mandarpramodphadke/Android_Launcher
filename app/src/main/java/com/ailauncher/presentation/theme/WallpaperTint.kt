package com.ailauncher.presentation.theme

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalContext
import com.ailauncher.BuildConfig
import com.ailauncher.domain.model.HomeTextColor
import com.ailauncher.domain.util.bestEffort

/**
 * Colours for content drawn straight on the wallpaper (home screen clock, chips, favourites).
 *
 * The system only reports whether the wallpaper *as a whole* suits dark text, but the area behind
 * the clock or dock can still be dark (or light). So the text always carries a contrasting shadow,
 * chips get a backing of the opposite polarity, and optional gradients ([scrim]) shade the regions
 * that hold text. Together these keep text legible no matter which part of the image it sits on.
 *
 * READABLE_TEXT (1.23): the shadows are crisp and tight. The wide blurred halos (a white glow
 * around dark text) smeared into a "neon" fog on busy or dark wallpapers.
 */
@Immutable
data class WallpaperTint(
    val darkText: Boolean,
    val content: Color,
    val secondary: Color,
    /** Under the text: a crisp drop shadow under light text, a thin light edge under dark text. */
    val shadow: Shadow,
    /** Backing for chips on the wallpaper: light behind dark text, dark behind light text. */
    val chip: Color,
    /** Base colour of the readability gradients at the top and bottom of the home screen. */
    val scrim: Color,
) {
    companion object {
        /** Light text, for dark wallpapers. */
        val Light: WallpaperTint get() = if (BuildConfig.READABLE_TEXT) CrispLight else HaloLight

        /** Dark text, for light wallpapers. */
        val Dark: WallpaperTint get() = if (BuildConfig.READABLE_TEXT) CrispDark else HaloDark

        private val CrispLight = WallpaperTint(
            darkText = false,
            content = Color.White,
            secondary = Color(0xF2FFFFFF),
            shadow = Shadow(color = Color(0xB3000000), offset = Offset(0f, 1f), blurRadius = 3f),
            chip = Color(0x73000000),
            scrim = Color.Black,
        )
        private val CrispDark = WallpaperTint(
            darkText = true,
            content = Color(0xFF111111),
            secondary = Color(0xFF2E2E2E),
            shadow = Shadow(color = Color(0x99FFFFFF), offset = Offset(0f, 1f), blurRadius = 2f),
            chip = Color(0x9EFFFFFF),
            scrim = Color.White,
        )

        /** Before READABLE_TEXT: wide, soft halos. */
        private val HaloLight = CrispLight.copy(shadow = Shadow(color = Color(0x99000000), offset = Offset(0f, 2f), blurRadius = 14f))
        private val HaloDark = CrispDark.copy(shadow = Shadow(color = Color(0xD9FFFFFF), offset = Offset.Zero, blurRadius = 16f))

        /** The largest blur a crisp shadow has, in pixels: anything wider reads as a glow. */
        const val MAX_CRISP_BLUR = 4f
    }
}

object WallpaperPolarity {
    private const val LIGHT_PRIMARY = 0.6f
    private const val LIGHT_OTHERS = 0.45f

    /**
     * Whether text on the wallpaper should be dark.
     *
     * @param supportsDarkTextHint `HINT_SUPPORTS_DARK_TEXT` (Android 12+), null where the platform has
     *   no public hint. The system sets it only when the image is bright with almost no dark areas.
     * @param colorLuminances relative luminance of the wallpaper's primary, secondary and tertiary
     *   colours, most dominant first. Used without a hint: dark text only when every extracted colour
     *   is light, so a bright wallpaper with a dark band keeps light, shadowed text.
     */
    fun darkText(override: HomeTextColor, supportsDarkTextHint: Boolean?, colorLuminances: List<Float>, strict: Boolean = false): Boolean = when (override) {
        HomeTextColor.LIGHT -> false
        HomeTextColor.DARK -> true
        HomeTextColor.AUTO -> if (strict) strictDarkText(supportsDarkTextHint, colorLuminances) else supportsDarkTextHint ?: allLight(colorLuminances)
    }

    /**
     * READABLE_TEXT (1.23): dark text needs the hint (where there is one) *and* light colours. Some
     * phones set the hint for mostly dark images with large light letters, which put dark text on
     * a dark background; light text with a shadow is the safer choice when the two disagree.
     */
    private fun strictDarkText(hint: Boolean?, luminances: List<Float>): Boolean = when {
        hint == false -> false
        luminances.isEmpty() -> hint == true
        else -> allLight(luminances)
    }

    private fun allLight(luminances: List<Float>): Boolean =
        luminances.isNotEmpty() && luminances.first() > LIGHT_PRIMARY && luminances.all { it > LIGHT_OTHERS }
}

/** Tracks the wallpaper (live, including wallpaper changes) and picks text colours for it. */
@Composable
fun rememberWallpaperTint(override: HomeTextColor, strict: Boolean = BuildConfig.READABLE_TEXT): WallpaperTint {
    val context = LocalContext.current
    var hint by remember { mutableStateOf<Boolean?>(false) }
    var luminances by remember { mutableStateOf(emptyList<Float>()) }
    DisposableEffect(context) {
        val manager = WallpaperManager.getInstance(context)
        fun update(colors: WallpaperColors?) {
            hint = when {
                colors == null -> false // unknown (e.g. some live wallpapers): light text + shadow
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
                    (colors.colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT) != 0
                else -> null
            }
            luminances = listOfNotNull(colors?.primaryColor, colors?.secondaryColor, colors?.tertiaryColor).map { it.luminance() }
        }
        update(runCatching { manager.getWallpaperColors(WallpaperManager.FLAG_SYSTEM) }.getOrNull())
        val listener = WallpaperManager.OnColorsChangedListener { colors, which ->
            if (which and WallpaperManager.FLAG_SYSTEM != 0) update(colors)
        }
        bestEffort { manager.addOnColorsChangedListener(listener, Handler(Looper.getMainLooper())) }
        onDispose { bestEffort { manager.removeOnColorsChangedListener(listener) } }
    }
    return if (WallpaperPolarity.darkText(override, hint, luminances, strict)) WallpaperTint.Dark else WallpaperTint.Light
}
