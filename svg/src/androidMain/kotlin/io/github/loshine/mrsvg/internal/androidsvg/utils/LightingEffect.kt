package io.github.loshine.mrsvg.internal.androidsvg.utils

import android.graphics.Rect
import androidx.annotation.IntDef
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Pixel operations for <feDiffuseLighting> and <feSpecularLighting>. Not part of upstream
 * AndroidSVG.
 *
 * The alpha channel of the input is the height of a surface, which is lit by a single light source.
 * All lengths and positions are in pixels.
 *
 * @param surfaceDepth Height of an opaque pixel
 */
internal class LightingEffect(
    private val isSpecular: Boolean,
    private val surfaceDepth: Float,
    private val constant: Float,
    private val exponent: Float,
    @LightType private val lightType: Int,
) {
    @IntDef(LightType.DISTANT, LightType.POINT, LightType.SPOT)
    @Retention(AnnotationRetention.SOURCE)
    annotation class LightType {
        companion object {
            const val DISTANT = 0
            const val POINT = 1
            const val SPOT = 2
        }
    }

    // Position of point lights and spotlights
    var lightX = 0f
    var lightY = 0f
    var lightZ = 0f

    var spotExponent = 0f
    var spotCosCutoff = 0f

    // Unit vector. Towards the light for distant lights, away from it for spotlights.
    private var directionX = 0f
    private var directionY = 0f
    private var directionZ = 0f

    fun setDirection(x: Float, y: Float, z: Float) {
        val length = sqrt(x * x + y * y + z * z)
        if (length > 0f) {
            directionX = x / length
            directionY = y / length
            directionZ = z / length
        }
    }

    /**
     * Pixels outside the given area are not taken into account, and are transparent in the result.
     */
    fun render(src: IntArray, width: Int, area: Rect, color: Int, linearRGB: Boolean): IntArray {
        val cs = FilterEffects.ColorSpace.of(linearRGB)
        val red = cs.decode((color shr 16) and 0xff) * constant
        val green = cs.decode((color shr 8) and 0xff) * constant
        val blue = cs.decode(color and 0xff) * constant

        val dst = IntArray(src.size)
        for (y in area.top..<area.bottom) {
            val row = y * width
            val above = max(y - 1, area.top) * width
            val below = min(y + 1, area.bottom - 1) * width
            for (x in area.left..<area.right) {
                val left = max(x - 1, area.left)
                val right = min(x + 1, area.right - 1)

                // The surface normal, from a Sobel filter
                val topLeft = alpha(src, above + left)
                val topRight = alpha(src, above + right)
                val bottomLeft = alpha(src, below + left)
                val bottomRight = alpha(src, below + right)
                val nx =
                    -surfaceDepth / 4 *
                        (topRight + 2 * alpha(src, row + right) + bottomRight -
                            topLeft -
                            2 * alpha(src, row + left) -
                            bottomLeft)
                val ny =
                    -surfaceDepth / 4 *
                        (bottomLeft + 2 * alpha(src, below + x) + bottomRight -
                            topLeft -
                            2 * alpha(src, above + x) -
                            topRight)
                val normalLength = sqrt(nx * nx + ny * ny + 1)

                // Unit vector from the surface to the light
                var lx = directionX
                var ly = directionY
                var lz = directionZ
                if (lightType != LightType.DISTANT) {
                    lx = lightX - (x + 0.5f)
                    ly = lightY - (y + 0.5f)
                    lz = lightZ - surfaceDepth * alpha(src, row + x)
                    val length = sqrt(lx * lx + ly * ly + lz * lz)
                    if (length > 0f) {
                        lx /= length
                        ly /= length
                        lz /= length
                    }
                }

                var intensity: Float
                if (isSpecular) {
                    // The eye is infinitely far away, so the halfway vector is L + (0,0,1)
                    val length = sqrt(lx * lx + ly * ly + (lz + 1) * (lz + 1))
                    val cos =
                        if (length > 0f) (nx * lx + ny * ly + lz + 1) / (normalLength * length)
                        else 0f
                    intensity = if (cos > 0f) cos.pow(exponent) else 0f
                } else {
                    intensity = max(0f, (nx * lx + ny * ly + lz) / normalLength)
                }
                if (lightType == LightType.SPOT) {
                    intensity *=
                        spotIntensity(-(lx * directionX + ly * directionY + lz * directionZ))
                }

                val r = min(1f, red * intensity)
                val g = min(1f, green * intensity)
                val b = min(1f, blue * intensity)
                val a = if (isSpecular) max(r, max(g, b)) else 1f
                dst[row + x] = FilterEffects.fromPremultiplied(a, r, g, b, cs)
            }
        }
        return dst
    }

    private fun spotIntensity(cos: Float): Float =
        if (cos <= 0f || cos < spotCosCutoff) 0f
        else cos.pow(spotExponent) * min(1f, (cos - spotCosCutoff) / CONE_EDGE)

    private fun alpha(src: IntArray, index: Int): Float = (src[index] ushr 24) / 255f

    private companion object {
        /**
         * Width of the transition at the edge of a spotlight's cone, as a difference between
         * cosines
         */
        const val CONE_EDGE = 0.016f
    }
}
