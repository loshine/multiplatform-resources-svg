package io.github.loshine.mrsvg.internal.androidsvg.utils

import android.graphics.Rect
import io.github.loshine.mrsvg.internal.androidsvg.utils.FilterElements.FilterUnits
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Pixel operations for <feTurbulence>. Not part of upstream AndroidSVG.
 *
 * Generates Perlin noise. The random number generator and the lattice are defined by the
 * specification, so that every implementation gives the same result.
 */
internal class TurbulenceEffect(
    seed: Int,
    private val frequencyX: Float,
    private val frequencyY: Float,
    private val octaves: Int,
    private val isFractalNoise: Boolean,
) {
    private var random =
        if (seed <= 0) -(seed % (RANDOM_M - 1)) + 1L else min(seed, RANDOM_M - 1).toLong()

    // By channel, in the order R, G, B, A
    private val gradientX = Array(4) { FloatArray(LATTICE_SIZE) }
    private val gradientY = Array(4) { FloatArray(LATTICE_SIZE) }

    private val lattice = IntArray(LATTICE_SIZE) { it }

    init {
        // The order of the calls to nextRandom() matters
        for (channel in 0..<4) {
            for (i in 0..<LATTICE_SIZE) {
                val x = nextRandomComponent()
                val y = nextRandomComponent()
                val length = sqrt(x * x + y * y)
                gradientX[channel][i] = if (length > 0f) x / length else 0f
                gradientY[channel][i] = if (length > 0f) y / length else 0f
            }
        }
        for (i in LATTICE_SIZE - 1 downTo 1) {
            val j = nextRandom() % LATTICE_SIZE
            val t = lattice[i]
            lattice[i] = lattice[j]
            lattice[j] = t
        }
    }

    private fun nextRandom(): Int {
        random = random * RANDOM_A % RANDOM_M
        return random.toInt()
    }

    private fun nextRandomComponent(): Float =
        (nextRandom() % (2 * LATTICE_SIZE) - LATTICE_SIZE) / LATTICE_SIZE.toFloat()

    fun render(
        width: Int,
        height: Int,
        area: Rect,
        units: FilterUnits,
        linearRGB: Boolean,
    ): IntArray {
        val cs = FilterEffects.ColorSpace.of(linearRGB)
        val dst = IntArray(width * height)
        val noise = FloatArray(4)
        for (y in area.top..<area.bottom) {
            val userY = (y + 0.5f + units.originY) / units.scaleY
            for (x in area.left..<area.right) {
                val userX = (x + 0.5f + units.originX) / units.scaleX
                evaluate(userX, userY, noise)
                val a = FilterEffects.toByte(noise[3])
                if (a != 0) {
                    dst[y * width + x] =
                        (a shl 24) or
                            (cs.encode(noise[0]) shl 16) or
                            (cs.encode(noise[1]) shl 8) or
                            cs.encode(noise[2])
                }
            }
        }
        return dst
    }

    private fun evaluate(x: Float, y: Float, result: FloatArray) {
        var vx = (x + 0.5f) * frequencyX
        var vy = (y + 0.5f) * frequencyY
        var amplitude = 1f
        result.fill(0f)

        repeat(octaves) {
            val floorX = floor(vx)
            val floorY = floor(vy)
            val fx = vx - floorX
            val fy = vy - floorY
            // Converting through long makes the coordinates of high octaves wrap around instead of
            // saturating
            val ix = floorX.toLong().toInt()
            val iy = floorY.toLong().toInt()
            val left = lattice[ix and LATTICE_MASK]
            val right = lattice[(ix + 1) and LATTICE_MASK]
            val topLeft = lattice[(left + iy) and LATTICE_MASK]
            val topRight = lattice[(right + iy) and LATTICE_MASK]
            val bottomLeft = lattice[(left + iy + 1) and LATTICE_MASK]
            val bottomRight = lattice[(right + iy + 1) and LATTICE_MASK]
            val sx = fx * fx * (3 - 2 * fx)
            val sy = fy * fy * (3 - 2 * fy)

            for (channel in 0..<4) {
                val gx = gradientX[channel]
                val gy = gradientY[channel]
                val top =
                    lerp(
                        fx * gx[topLeft] + fy * gy[topLeft],
                        (fx - 1) * gx[topRight] + fy * gy[topRight],
                        sx,
                    )
                val bottom =
                    lerp(
                        fx * gx[bottomLeft] + (fy - 1) * gy[bottomLeft],
                        (fx - 1) * gx[bottomRight] + (fy - 1) * gy[bottomRight],
                        sx,
                    )
                val noise = lerp(top, bottom, sy)
                result[channel] += (if (isFractalNoise) noise else abs(noise)) * amplitude
            }

            vx *= 2
            vy *= 2
            amplitude /= 2
        }

        if (isFractalNoise) {
            for (channel in 0..<4) result[channel] = (result[channel] + 1) / 2
        }
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + t * (b - a)

    private companion object {
        const val LATTICE_SIZE = 256
        const val LATTICE_MASK = LATTICE_SIZE - 1

        // Parameters of the random number generator
        const val RANDOM_M = Int.MAX_VALUE
        const val RANDOM_A = 16807
    }
}
