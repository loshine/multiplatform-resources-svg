package io.github.loshine.mrsvg.internal.androidsvg.utils

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pixel operations for the supported filter primitives. Not part of upstream AndroidSVG.
 *
 * Images are arrays of non-premultiplied sRGB ARGB pixels, as used by Bitmap.getPixels(). They are
 * processed in software so that results don't depend on the API level or the type of canvas.
 */
internal object FilterEffects {
    private const val HUE_RED = 0.213f
    private const val HUE_GREEN = 0.715f
    private const val HUE_BLUE = 0.072f

    private const val LUMINANCE_TO_ALPHA_RED = 0.2127f
    private const val LUMINANCE_TO_ALPHA_GREEN = 0.7151f
    private const val LUMINANCE_TO_ALPHA_BLUE = 0.0722f

    /** Below this standard deviation, box blurs are too coarse to approximate a gaussian. */
    private const val MIN_BOX_BLUR_DEVIATION = 2f

    /** Precision of the intermediate values while blurring. */
    private const val MAX_16 = 0xffff

    /** Conversion tables between 8 bit colour components and the 0..1 range of a colour space. */
    class ColorSpace private constructor(isLinear: Boolean) {
        private val decodeTable =
            FloatArray(256) {
                val v = it / 255.0
                val decoded =
                    when {
                        !isLinear -> v
                        v <= 0.04045 -> v / 12.92
                        else -> ((v + 0.055) / 1.055).pow(2.4)
                    }
                decoded.toFloat()
            }

        private val encodeTable =
            IntArray(ENCODE_MAX + 1) {
                val v = it / ENCODE_MAX.toDouble()
                val encoded =
                    when {
                        !isLinear -> v
                        v <= 0.0031308 -> v * 12.92
                        else -> 1.055 * v.pow(1 / 2.4) - 0.055
                    }
                (encoded * 255 + 0.5).toInt()
            }

        fun decode(component: Int): Float = decodeTable[component]

        fun encode(v: Float): Int = encodeTable[(clamp01(v) * ENCODE_MAX + 0.5f).toInt()]

        companion object {
            private const val ENCODE_MAX = 4095

            val SRGB = ColorSpace(isLinear = false)
            private val LINEAR_RGB = ColorSpace(isLinear = true)

            fun of(isLinear: Boolean): ColorSpace = if (isLinear) LINEAR_RGB else SRGB
        }
    }

    private fun clamp01(v: Float): Float = max(0f, min(1f, v))

    fun toByte(v: Float): Int = (clamp01(v) * 255 + 0.5f).toInt()

    fun fromPremultiplied(a: Float, r: Float, g: Float, b: Float, cs: ColorSpace): Int {
        val a8 = toByte(a)
        if (a8 == 0) return 0
        return (a8 shl 24) or
            (cs.encode(r / a) shl 16) or
            (cs.encode(g / a) shl 8) or
            cs.encode(b / a)
    }

    // ==============================================================================
    // Inputs and subregions

    fun sourceAlpha(src: IntArray): IntArray = IntArray(src.size) { src[it] and 0xff000000.toInt() }

    /** Returns the image with everything outside the given rectangle made transparent. */
    fun crop(
        src: IntArray,
        width: Int,
        height: Int,
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
    ): IntArray {
        if (left <= 0 && top <= 0 && right >= width && bottom >= height) return src

        val dst = IntArray(src.size)
        val startX = max(left, 0)
        val endX = min(right, width)
        if (startX < endX) {
            for (y in max(top, 0)..<min(bottom, height)) {
                val row = y * width
                src.copyInto(dst, row + startX, row + startX, row + endX)
            }
        }
        return dst
    }

    // ==============================================================================
    // feColorMatrix

    fun identityMatrix(): FloatArray =
        floatArrayOf(
            1f,
            0f,
            0f,
            0f,
            0f,
            0f,
            1f,
            0f,
            0f,
            0f,
            0f,
            0f,
            1f,
            0f,
            0f,
            0f,
            0f,
            0f,
            1f,
            0f,
        )

    fun saturateMatrix(s: Float): FloatArray =
        floatArrayOf(
            HUE_RED + (1 - HUE_RED) * s,
            HUE_GREEN * (1 - s),
            HUE_BLUE * (1 - s),
            0f,
            0f,
            HUE_RED * (1 - s),
            HUE_GREEN + (1 - HUE_GREEN) * s,
            HUE_BLUE * (1 - s),
            0f,
            0f,
            HUE_RED * (1 - s),
            HUE_GREEN * (1 - s),
            HUE_BLUE + (1 - HUE_BLUE) * s,
            0f,
            0f,
            0f,
            0f,
            0f,
            1f,
            0f,
        )

    fun hueRotateMatrix(degrees: Float): FloatArray {
        val c = cos(Math.toRadians(degrees.toDouble())).toFloat()
        val s = sin(Math.toRadians(degrees.toDouble())).toFloat()
        return floatArrayOf(
            HUE_RED + c * (1 - HUE_RED) - s * HUE_RED,
            HUE_GREEN - c * HUE_GREEN - s * HUE_GREEN,
            HUE_BLUE - c * HUE_BLUE + s * (1 - HUE_BLUE),
            0f,
            0f,
            HUE_RED - c * HUE_RED + s * 0.143f,
            HUE_GREEN + c * (1 - HUE_GREEN) + s * 0.140f,
            HUE_BLUE - c * HUE_BLUE - s * 0.283f,
            0f,
            0f,
            HUE_RED - c * HUE_RED - s * (1 - HUE_RED),
            HUE_GREEN - c * HUE_GREEN + s * HUE_GREEN,
            HUE_BLUE + c * (1 - HUE_BLUE) + s * HUE_BLUE,
            0f,
            0f,
            0f,
            0f,
            0f,
            1f,
            0f,
        )
    }

    fun luminanceToAlphaMatrix(): FloatArray =
        floatArrayOf(
            0f,
            0f,
            0f,
            0f,
            0f,
            0f,
            0f,
            0f,
            0f,
            0f,
            0f,
            0f,
            0f,
            0f,
            0f,
            LUMINANCE_TO_ALPHA_RED,
            LUMINANCE_TO_ALPHA_GREEN,
            LUMINANCE_TO_ALPHA_BLUE,
            0f,
            0f,
        )

    fun colorMatrix(src: IntArray, m: FloatArray, linearRGB: Boolean): IntArray {
        val cs = ColorSpace.of(linearRGB)
        val dst = IntArray(src.size)
        var lastIn = 0
        var lastOut = applyMatrix(lastIn, m, cs)
        for (i in src.indices) {
            if (src[i] != lastIn) { // Runs of equal pixels are common in vector graphics
                lastIn = src[i]
                lastOut = applyMatrix(lastIn, m, cs)
            }
            dst[i] = lastOut
        }
        return dst
    }

    private fun applyMatrix(argb: Int, m: FloatArray, cs: ColorSpace): Int {
        val a = (argb ushr 24) / 255f
        val r = cs.decode((argb shr 16) and 0xff)
        val g = cs.decode((argb shr 8) and 0xff)
        val b = cs.decode(argb and 0xff)
        val outA = toByte(m[15] * r + m[16] * g + m[17] * b + m[18] * a + m[19])
        if (outA == 0) return 0
        return (outA shl 24) or
            (cs.encode(m[0] * r + m[1] * g + m[2] * b + m[3] * a + m[4]) shl 16) or
            (cs.encode(m[5] * r + m[6] * g + m[7] * b + m[8] * a + m[9]) shl 8) or
            cs.encode(m[10] * r + m[11] * g + m[12] * b + m[13] * a + m[14])
    }

    // ==============================================================================
    // feComponentTransfer

    fun interface TransferFunction {
        fun apply(v: Float): Float
    }

    /**
     * The functions are for the channels R, G, B and A. Those that are null leave the channel
     * unchanged.
     */
    fun componentTransfer(
        src: IntArray,
        functions: Array<out TransferFunction?>,
        linearRGB: Boolean,
    ): IntArray {
        val cs = ColorSpace.of(linearRGB)
        val (red, green, blue) =
            functions.take(3).map { function ->
                IntArray(256) {
                    if (function != null) cs.encode(function.apply(cs.decode(it))) else it
                }
            }
        val alphaFunction = functions[3]
        val alpha =
            IntArray(256) {
                if (alphaFunction != null) toByte(alphaFunction.apply(it / 255f)) else it
            }

        val dst = IntArray(src.size)
        for (i in src.indices) {
            val p = src[i]
            val a = alpha[p ushr 24]
            if (a != 0) {
                dst[i] =
                    (a shl 24) or
                        (red[(p shr 16) and 0xff] shl 16) or
                        (green[(p shr 8) and 0xff] shl 8) or
                        blue[p and 0xff]
            }
        }
        return dst
    }

    // ==============================================================================
    // feBlend, feComposite and feMerge

    /**
     * Combines the premultiplied components of a source pixel and the pixel it is placed on. The
     * alpha component is calculated in the same way, by passing the alphas as the components.
     */
    fun interface Combiner {
        fun combine(src: Float, dst: Float, srcAlpha: Float, dstAlpha: Float): Float
    }

    val OVER = Combiner { s, d, sa, _ -> s + d * (1 - sa) }
    val IN = Combiner { s, _, _, da -> s * da }
    val OUT = Combiner { s, _, _, da -> s * (1 - da) }
    val ATOP = Combiner { s, d, sa, da -> s * da + d * (1 - sa) }
    val XOR = Combiner { s, d, sa, da -> s * (1 - da) + d * (1 - sa) }
    val MULTIPLY = Combiner { s, d, sa, da -> s * (1 - da) + d * (1 - sa) + s * d }
    val SCREEN = Combiner { s, d, _, _ -> s + d - s * d }
    val DARKEN = Combiner { s, d, sa, da -> s + d - max(s * da, d * sa) }
    val LIGHTEN = Combiner { s, d, sa, da -> s + d - min(s * da, d * sa) }

    fun arithmetic(k1: Float, k2: Float, k3: Float, k4: Float): Combiner = Combiner { s, d, _, _ ->
        clamp01(k1 * s * d + k2 * s + k3 * d + k4)
    }

    fun combine(src: IntArray, dst: IntArray, combiner: Combiner, linearRGB: Boolean): IntArray {
        val cs = ColorSpace.of(linearRGB)
        val out = IntArray(src.size)
        var lastSrc = 0
        var lastDst = 0
        var lastOut = combinePixel(lastSrc, lastDst, combiner, cs)
        for (i in src.indices) {
            if (src[i] != lastSrc || dst[i] != lastDst) {
                lastSrc = src[i]
                lastDst = dst[i]
                lastOut = combinePixel(lastSrc, lastDst, combiner, cs)
            }
            out[i] = lastOut
        }
        return out
    }

    private fun combinePixel(src: Int, dst: Int, combiner: Combiner, cs: ColorSpace): Int {
        val sa = (src ushr 24) / 255f
        val da = (dst ushr 24) / 255f

        fun component(shift: Int): Float =
            combiner.combine(
                cs.decode((src shr shift) and 0xff) * sa,
                cs.decode((dst shr shift) and 0xff) * da,
                sa,
                da,
            )

        return fromPremultiplied(
            combiner.combine(sa, da, sa, da),
            component(16),
            component(8),
            component(0),
            cs,
        )
    }

    // ==============================================================================
    // feOffset and feDisplacementMap

    fun offset(src: IntArray, width: Int, height: Int, dx: Int, dy: Int): IntArray {
        if (dx == 0 && dy == 0) return src

        val dst = IntArray(src.size)
        if (abs(dx.toLong()) >= width || abs(dy.toLong()) >= height) return dst

        val count = width - abs(dx)
        for (y in max(dy, 0)..<min(height, height + dy)) {
            val start = (y - dy) * width + max(-dx, 0)
            src.copyInto(dst, y * width + max(dx, 0), start, start + count)
        }
        return dst
    }

    /**
     * Moves pixels by up to half the scale, depending on the colours of a map. The channels are
     * given as their position within an ARGB value.
     */
    fun displace(
        src: IntArray,
        map: IntArray,
        width: Int,
        height: Int,
        scaleX: Float,
        scaleY: Float,
        channelX: Int,
        channelY: Int,
        linearRGB: Boolean,
    ): IntArray {
        // Alpha is always linear
        val csX = ColorSpace.of(linearRGB && channelX != 24)
        val csY = ColorSpace.of(linearRGB && channelY != 24)
        val dst = IntArray(src.size)
        var i = 0
        for (y in 0..<height) {
            for (x in 0..<width) {
                val p = map[i]
                val fromX = x + 0.5f + scaleX * (csX.decode((p ushr channelX) and 0xff) - 0.5f)
                val fromY = y + 0.5f + scaleY * (csY.decode((p ushr channelY) and 0xff) - 0.5f)
                if (fromX >= 0f && fromX < width && fromY >= 0f && fromY < height) {
                    dst[i] = src[fromY.toInt() * width + fromX.toInt()]
                }
                i++
            }
        }
        return dst
    }

    // ==============================================================================
    // Filters that process rows and columns independently

    /** Converts to premultiplied pixels with 16 bits per component */
    private fun premultiply(src: IntArray, cs: ColorSpace): LongArray =
        LongArray(src.size) {
            val p = src[it]
            val a = (p ushr 24) * 257
            if (a == 0) {
                0L
            } else {
                pack(
                    a,
                    (cs.decode((p shr 16) and 0xff) * a + 0.5f).toInt(),
                    (cs.decode((p shr 8) and 0xff) * a + 0.5f).toInt(),
                    (cs.decode(p and 0xff) * a + 0.5f).toInt(),
                )
            }
        }

    private fun unpremultiply(image: LongArray, cs: ColorSpace): IntArray =
        IntArray(image.size) {
            val p = image[it]
            val a = (p ushr 48).toInt()
            val a8 = (a + 128) / 257
            if (a8 == 0) {
                0
            } else {
                val scale = 1f / a
                (a8 shl 24) or
                    (cs.encode((p ushr 32).toComponent() * scale) shl 16) or
                    (cs.encode((p ushr 16).toComponent() * scale) shl 8) or
                    cs.encode(p.toComponent() * scale)
            }
        }

    private fun pack(a: Int, r: Int, g: Int, b: Int): Long =
        (a.toLong() shl 48) or (r.toLong() shl 32) or (g.toLong() shl 16) or b.toLong()

    /** The lowest 16 bits */
    private fun Long.toComponent(): Int = toInt() and MAX_16

    /** Applies the filters to all rows and all columns. Either can be null. */
    private fun filterLines(
        src: IntArray,
        width: Int,
        height: Int,
        rows: LineFilter?,
        columns: LineFilter?,
        linearRGB: Boolean,
    ): IntArray {
        if (rows == null && columns == null) return src

        val cs = ColorSpace.of(linearRGB)
        val image = premultiply(src, cs)
        if (rows != null) {
            for (y in 0..<height) rows.apply(image, start = y * width, step = 1)
        }
        if (columns != null) {
            for (x in 0..<width) columns.apply(image, start = x, step = width)
        }
        return unpremultiply(image, cs)
    }

    private abstract class LineFilter(protected val length: Int) {
        /** Four components per pixel */
        protected var line = IntArray(length * 4)
            private set

        /** Same size, for the result */
        protected var scratch = IntArray(length * 4)
            private set

        /** Replaces the content of the line. A fully transparent line is always left as it is. */
        protected abstract fun process()

        fun apply(image: LongArray, start: Int, step: Int) {
            var any = 0L
            var p = start
            for (i in 0..<length) {
                val v = image[p]
                any = any or v
                line[i * 4] = (v ushr 48).toInt()
                line[i * 4 + 1] = (v ushr 32).toComponent()
                line[i * 4 + 2] = (v ushr 16).toComponent()
                line[i * 4 + 3] = v.toComponent()
                p += step
            }
            if (any == 0L) return

            process()

            p = start
            for (i in 0..<length) {
                image[p] = pack(line[i * 4], line[i * 4 + 1], line[i * 4 + 2], line[i * 4 + 3])
                p += step
            }
        }

        protected fun swap() {
            val t = line
            line = scratch
            scratch = t
        }
    }

    // ==============================================================================
    // feMorphology

    /**
     * Replaces each component with the maximum or minimum of those within a rectangle around it.
     */
    fun morphology(
        src: IntArray,
        width: Int,
        height: Int,
        isDilate: Boolean,
        radiusX: Int,
        radiusY: Int,
        linearRGB: Boolean,
    ): IntArray {
        fun lineFilter(length: Int, radius: Int) =
            if (radius > 0) LineMorphology(length, min(radius, length), isDilate) else null

        return filterLines(
            src,
            width,
            height,
            rows = lineFilter(width, radiusX),
            columns = lineFilter(height, radiusY),
            linearRGB,
        )
    }

    private class LineMorphology(
        length: Int,
        private val radius: Int,
        private val isDilate: Boolean,
    ) : LineFilter(length) {
        /** Positions that can still become the extreme, in order of preference */
        private val candidates = IntArray(length)

        override fun process() {
            val line = line
            val scratch = scratch
            for (c in 0..<4) {
                var first = 0
                var end = 0
                for (i in -radius..<length) {
                    val entering = i + radius
                    if (entering < length) {
                        val v = line[entering * 4 + c]
                        while (end > first && isReplacedBy(line[candidates[end - 1] * 4 + c], v)) {
                            end--
                        }
                        candidates[end++] = entering
                    }
                    if (i < 0) continue
                    while (candidates[first] < i - radius) first++
                    // Pixels beyond the edges are transparent
                    val touchesEdge = i - radius < 0 || i + radius >= length
                    scratch[i * 4 + c] =
                        if (!isDilate && touchesEdge) 0 else line[candidates[first] * 4 + c]
                }
            }
            swap()
        }

        private fun isReplacedBy(current: Int, entering: Int): Boolean =
            if (isDilate) current <= entering else current >= entering
    }

    // ==============================================================================
    // feGaussianBlur

    /**
     * Blurs an image. Pixels beyond its edges count as transparent. The deviations are in pixels.
     */
    fun gaussianBlur(
        src: IntArray,
        width: Int,
        height: Int,
        deviationX: Float,
        deviationY: Float,
        linearRGB: Boolean,
    ): IntArray {
        fun lineFilter(length: Int, deviation: Float) =
            when {
                // Also if it is NaN
                !(deviation > 0f) -> null
                deviation < MIN_BOX_BLUR_DEVIATION -> LineConvolution(length, deviation)
                else -> LineBoxBlur(length, deviation)
            }

        return filterLines(
            src,
            width,
            height,
            rows = lineFilter(width, deviationX),
            columns = lineFilter(height, deviationY),
            linearRGB,
        )
    }

    private class LineConvolution(length: Int, deviation: Float) : LineFilter(length) {
        /** Half of a symmetric kernel */
        private val kernel =
            FloatArray(ceil(deviation * 3).toInt() + 1) {
                exp(-(it * it) / (2 * deviation * deviation))
            }

        init {
            var sum = 0f
            for (i in kernel.indices) sum += if (i == 0) kernel[i] else 2 * kernel[i]
            for (i in kernel.indices) kernel[i] /= sum
        }

        override fun process() {
            val line = line
            val scratch = scratch
            val kernel = kernel
            for (i in line.indices) {
                var sum = line[i] * kernel[0]
                for (k in 1..<kernel.size) {
                    val before = i - k * 4
                    val after = i + k * 4
                    if (before >= 0) sum += line[before] * kernel[k]
                    if (after < line.size) sum += line[after] * kernel[k]
                }
                scratch[i] = min(MAX_16, (sum + 0.5f).toInt())
            }
            swap()
        }
    }

    private class LineBoxBlur(length: Int, deviation: Float) : LineFilter(length) {
        /**
         * Three successive box blurs of this size approximate the gaussian, as suggested by the
         * specification. Boxes wider than twice the line already cover all of it from any position.
         */
        private val boxSize =
            (min(deviation, length * 2f + 2f) * 3 * sqrt(2 * PI) / 4 + 0.5).toInt()

        override fun process() {
            // An even sized box can't be centred on a pixel, so the first two are offset in
            // opposite directions
            val half = boxSize / 2
            val odd = boxSize and 1
            box(half, half - 1 + odd)
            box(half - 1 + odd, half)
            box(half, half)
        }

        /**
         * Replaces each pixel with the average of itself and the given number of pixels to either
         * side
         */
        private fun box(before: Int, after: Int) {
            val line = line
            val scratch = scratch
            val size = before + after + 1
            for (c in 0..<4) {
                var sum = 0L
                for (i in 0..<min(after, length)) sum += line[i * 4 + c]
                for (i in 0..<length) {
                    val entering = i + after
                    val leaving = i - before - 1
                    if (entering < length) sum += line[entering * 4 + c]
                    if (leaving >= 0) sum -= line[leaving * 4 + c]
                    scratch[i * 4 + c] = ((sum + size / 2) / size).toInt()
                }
            }
            swap()
        }
    }
}
