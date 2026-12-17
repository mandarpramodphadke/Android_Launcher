package com.ailauncher.presentation.theme

import com.ailauncher.domain.model.Texture
import com.ailauncher.domain.model.TextureSettings
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * TEXTURES (1.25): each texture as a small square tile of coverage values (0 = clear, 1 = full),
 * made once and repeated across the screen, so drawing a texture costs one shader fill.
 *
 * Every pattern is periodic on the tile (lattice noise wraps, sines have whole frequencies, grids
 * divide the tile evenly), so the tiles join without seams. Plain Kotlin, no Android: the tests
 * check every texture for seams, range and coverage, and [TextureBrush] turns a tile into a bitmap.
 */
object TextureTiles {

    /** Tile size in pixels; drawn at about half a pixel per dp times the user's scale. */
    const val SIZE = 256

    /** Blur radius in pixels per softness step. */
    private const val SOFTNESS_STEP = 2

    /** The tile of [texture]: [size]² values row by row, blurred by [softness] steps. */
    fun mask(texture: Texture, softness: Int = 0, size: Int = SIZE): FloatArray {
        val out = FloatArray(size * size)
        if (texture == Texture.NONE) return out
        for (y in 0 until size) {
            for (x in 0 until size) out[y * size + x] = sample(texture, x, y, size).coerceIn(0f, 1f)
        }
        val radius = (softness.coerceIn(0, TextureSettings.MAX_SOFTNESS) + if (texture == Texture.FROSTED) 1 else 0) * SOFTNESS_STEP
        return if (radius > 0) blur(out, size, radius) else out
    }

    private fun sample(texture: Texture, x: Int, y: Int, size: Int): Float {
        val u = x.toFloat() / size
        val v = y.toFloat() / size
        return when (texture) {
            Texture.NONE -> 0f
            // Single-pixel specks, mostly faint.
            Texture.GRAIN -> hash(x, y, 1).let { it * it }
            // Soft clouds.
            Texture.NOISE -> fbm(u, v, period = 4, octaves = 4, seed = 2)
            // Fine, even mottling (blurred a step more than asked).
            Texture.FROSTED -> 0.55f * fbm(u, v, period = 16, octaves = 3, seed = 3) + 0.45f * hash(x, y, 4)
            Texture.MESH -> mesh(u, v)
            Texture.GRID -> line(x, size / 8) // 8 × 8 cells
                .let { maxOf(it, line(y, size / 8)) }
            Texture.DOTS -> dots(x, y, cell = size / 8, radius = 2.6f)
            // Long fibres over a fine grain.
            Texture.PAPER -> 0.6f * stretched(u, v, across = 3, along = 48, seed = 5) + 0.4f * hash(x, y, 6) * hash(x, y, 7)
            // Horizontal streaks.
            Texture.BRUSHED_METAL -> 0.75f * stretched(u, v, across = 2, along = 128, seed = 8) + 0.25f * hash(x, y, 9)
            Texture.FABRIC -> weave(x, y, cell = size / 32)
            Texture.CARBON -> twill(x, y, cell = size / 16)
            Texture.WAVES -> waves(u, v)
        }
    }

    // ----------------------------------------------------------------------- patterns //

    /** Coverage of a one-pixel line every [step] pixels, by distance to the nearest line. */
    private fun line(p: Int, step: Int): Float {
        val d = min(p % step, step - p % step).toFloat()
        return (1.2f - d).coerceIn(0f, 1f)
    }

    private fun dots(x: Int, y: Int, cell: Int, radius: Float): Float {
        val dx = (x % cell) - cell / 2f + 0.5f
        val dy = (y % cell) - cell / 2f + 0.5f
        return (radius - sqrt(dx * dx + dy * dy) + 0.5f).coerceIn(0f, 1f)
    }

    /** A few soft blobs, measured around the tile so they wrap. */
    private fun mesh(u: Float, v: Float): Float {
        var total = 0f
        for ((cx, cy, r) in BLOBS) {
            val dx = wrapDistance(u - cx)
            val dy = wrapDistance(v - cy)
            total += exp(-(dx * dx + dy * dy) / (2 * r * r))
        }
        return total.coerceAtMost(1f)
    }

    private val BLOBS = listOf(
        Triple(0.2f, 0.25f, 0.16f), Triple(0.72f, 0.18f, 0.12f), Triple(0.55f, 0.68f, 0.18f), Triple(0.08f, 0.82f, 0.1f),
    )

    private fun wrapDistance(d: Float): Float = d - floor(d + 0.5f)

    /** Threads over and under each other in a plain weave. */
    private fun weave(x: Int, y: Int, cell: Int): Float {
        val cx = x / cell
        val cy = y / cell
        val fx = (x % cell + 0.5f) / cell
        val fy = (y % cell + 0.5f) / cell
        val thread = if ((cx + cy) % 2 == 0) sin(PI.toFloat() * fy) else sin(PI.toFloat() * fx)
        return 0.75f * thread + 0.25f * hash(x, y, 10)
    }

    /** Carbon fibre: blocks shaded along alternating diagonals. */
    private fun twill(x: Int, y: Int, cell: Int): Float {
        val fx = (x % cell + 0.5f) / cell
        val fy = (y % cell + 0.5f) / cell
        val shade = if ((x / cell + y / cell) % 2 == 0) (fx + fy) / 2f else (fx + 1f - fy) / 2f
        return 0.15f + 0.85f * shade * shade
    }

    /** Thin contour lines of a gently bent wave field (whole frequencies, so it wraps). */
    private fun waves(u: Float, v: Float): Float {
        val twoPi = 2 * PI.toFloat()
        val phase = 3f * v + 0.18f * sin(twoPi * u) + 0.07f * sin(twoPi * (2f * u + v))
        val f = phase * 4f - floor(phase * 4f)
        val d = min(f, 1f - f)
        return (1f - d / 0.09f).coerceIn(0f, 1f)
    }

    // -------------------------------------------------------------------------- noise //

    /** 0..1 from a pixel or lattice point; the same input always gives the same value. */
    fun hash(x: Int, y: Int, seed: Int): Float {
        var h = x * 374761393 + y * 668265263 + seed * 1274126177
        h = (h xor (h ushr 13)) * 1274126177
        h = h xor (h ushr 16)
        return (h and 0xFFFFFF) / 16777215f
    }

    /** Smooth value noise with [period] lattice cells across the tile (wraps at the edge). */
    private fun valueNoise(u: Float, v: Float, periodX: Int, periodY: Int, seed: Int): Float {
        val x = u * periodX
        val y = v * periodY
        val x0 = floor(x).toInt()
        val y0 = floor(y).toInt()
        val tx = smooth(x - x0)
        val ty = smooth(y - y0)
        fun at(ix: Int, iy: Int) = hash(Math.floorMod(ix, periodX), Math.floorMod(iy, periodY), seed)
        val top = lerp(at(x0, y0), at(x0 + 1, y0), tx)
        val bottom = lerp(at(x0, y0 + 1), at(x0 + 1, y0 + 1), tx)
        return lerp(top, bottom, ty)
    }

    private fun fbm(u: Float, v: Float, period: Int, octaves: Int, seed: Int): Float {
        var sum = 0f
        var weight = 0.5f
        var total = 0f
        var p = period
        repeat(octaves) { octave ->
            sum += weight * valueNoise(u, v, p, p, seed + octave)
            total += weight
            weight *= 0.5f
            p *= 2
        }
        return sum / total
    }

    /** Noise stretched along x: [across] cells horizontally and [along] cells vertically. */
    private fun stretched(u: Float, v: Float, across: Int, along: Int, seed: Int): Float =
        0.7f * valueNoise(u, v, across, along, seed) + 0.3f * valueNoise(u, v, across * 4, along * 2, seed + 1)

    private fun smooth(t: Float) = t * t * (3f - 2f * t)

    private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

    /** Two box-blur passes each way, wrapping around the tile. */
    private fun blur(input: FloatArray, size: Int, radius: Int): FloatArray {
        var a = input
        repeat(2) {
            a = boxPass(a, size, radius, horizontal = true)
            a = boxPass(a, size, radius, horizontal = false)
        }
        return a
    }

    private fun boxPass(input: FloatArray, size: Int, radius: Int, horizontal: Boolean): FloatArray {
        val out = FloatArray(input.size)
        val width = 2 * radius + 1
        for (line in 0 until size) {
            fun at(i: Int): Float {
                val p = Math.floorMod(i, size)
                return if (horizontal) input[line * size + p] else input[p * size + line]
            }
            var sum = 0f
            for (i in -radius..radius) sum += at(i)
            for (i in 0 until size) {
                val index = if (horizontal) line * size + i else i * size + line
                out[index] = sum / width
                sum += at(i + radius + 1) - at(i - radius)
            }
        }
        return out
    }

    /** The share of the tile [mask] covers (its mean), for tests and the editor's previews. */
    fun coverage(mask: FloatArray): Float = mask.sum() / mask.size

    /** How different two neighbouring columns are on average; used to check the tile's seam. */
    fun columnDifference(mask: FloatArray, size: Int, a: Int, b: Int): Float {
        var total = 0f
        for (y in 0 until size) total += abs(mask[y * size + a] - mask[y * size + b])
        return total / size
    }
}
