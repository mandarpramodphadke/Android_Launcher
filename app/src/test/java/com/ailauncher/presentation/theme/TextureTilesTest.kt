package com.ailauncher.presentation.theme

import com.ailauncher.domain.model.Texture
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

/** TEXTURES (1.25): every texture tile is in range, visible but faint, repeatable and seamless. */
class TextureTilesTest {

    private val size = 64
    private val textures = Texture.entries - Texture.NONE

    @Test
    fun noneIsClear() {
        assertThat(TextureTiles.mask(Texture.NONE, size = size).all { it == 0f }).isTrue()
    }

    @Test
    fun everyTextureIsInRangeAndShowsWithoutCoveringEverything() {
        textures.forEach { texture ->
            val mask = TextureTiles.mask(texture, size = TextureTiles.SIZE)
            assertWithMessage("$texture range").that(mask.all { it in 0f..1f }).isTrue()
            val coverage = TextureTiles.coverage(mask)
            assertWithMessage("$texture coverage").that(coverage).isGreaterThan(0.02f)
            assertWithMessage("$texture coverage").that(coverage).isLessThan(0.8f)
            // A pattern, not a flat veil.
            assertWithMessage("$texture contrast").that(mask.max() - mask.min()).isGreaterThan(0.3f)
        }
    }

    @Test
    fun theSameTileEveryTime() {
        textures.forEach { texture ->
            assertWithMessage("$texture").that(TextureTiles.mask(texture, 1, size).contentEquals(TextureTiles.mask(texture, 1, size))).isTrue()
        }
    }

    @Test
    fun tilesJoinWithoutASeam() {
        textures.forEach { texture ->
            listOf(0, 2).forEach { softness ->
                val n = TextureTiles.SIZE
                val mask = TextureTiles.mask(texture, softness, n)
                // The step from the last column to the first (where tiles meet) is no bigger than
                // the biggest step inside the tile; the same for rows.
                val inside = (0 until n - 1).maxOf { TextureTiles.columnDifference(mask, n, it, it + 1) }
                val seam = TextureTiles.columnDifference(mask, n, n - 1, 0)
                assertWithMessage("$texture softness $softness columns").that(seam).isAtMost(inside + 1e-4f)
                val transposed = FloatArray(mask.size) { i -> mask[(i % n) * n + i / n] }
                val insideRows = (0 until n - 1).maxOf { TextureTiles.columnDifference(transposed, n, it, it + 1) }
                val seamRows = TextureTiles.columnDifference(transposed, n, n - 1, 0)
                assertWithMessage("$texture softness $softness rows").that(seamRows).isAtMost(insideRows + 1e-4f)
            }
        }
    }

    @Test
    fun softerIsSmoother() {
        textures.forEach { texture ->
            fun roughness(softness: Int): Float {
                val mask = TextureTiles.mask(texture, softness, size)
                return (0 until size - 1).map { TextureTiles.columnDifference(mask, size, it, it + 1) }.average().toFloat()
            }
            assertWithMessage("$texture").that(roughness(3)).isLessThan(roughness(0) + 1e-4f)
        }
    }

    @Test
    fun hashIsSpreadOut() {
        val values = (0 until 1000).map { TextureTiles.hash(it, it * 7, 1) }
        assertThat(values.all { it in 0f..1f }).isTrue()
        assertThat(values.average()).isWithin(0.06).of(0.5)
    }
}
