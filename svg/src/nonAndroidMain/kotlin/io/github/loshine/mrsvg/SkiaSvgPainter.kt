package io.github.loshine.mrsvg

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.IntSize
import kotlin.math.ceil
import kotlin.math.sqrt
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Data
import org.jetbrains.skia.Rect
import org.jetbrains.skia.impl.use
import org.jetbrains.skia.svg.SVGDOM
import org.jetbrains.skia.svg.SVGLength
import org.jetbrains.skia.svg.SVGLengthContext
import org.jetbrains.skia.svg.SVGLengthType
import org.jetbrains.skia.svg.SVGLengthUnit
import org.jetbrains.skia.svg.SVGSVG

internal object EmptySvgPainter : Painter() {
    override val intrinsicSize: Size = Size(1f, 1f)

    override fun applyAlpha(alpha: Float): Boolean = true

    override fun applyColorFilter(colorFilter: ColorFilter?): Boolean = true

    override fun DrawScope.onDraw() = Unit
}

/** Each painter owns its mutable root, so drawing the same resource at two sizes is independent. */
internal class SkiaSvgPainter(bytes: ByteArray, density: Float) : Painter() {
    private val dom = Data.makeFromBytes(bytes).use { SVGDOM(it) }
    private val root = dom.root
    override val intrinsicSize: Size =
        root?.documentSize()?.let { if (it.isSpecified) it * density else Size.Unspecified }
            ?: Size.Zero

    private var alpha = 1f
    private var filter: ColorFilter? = null
    private var lastSize = Size.Unspecified
    private var bitmap: ImageBitmap? = null
    private var pixels = IntSize.Zero
    private var destination = IntSize.Zero

    override fun applyAlpha(alpha: Float): Boolean {
        this.alpha = alpha
        return true
    }

    override fun applyColorFilter(colorFilter: ColorFilter?): Boolean {
        filter = colorFilter
        return true
    }

    override fun DrawScope.onDraw() {
        if (
            root == null ||
                intrinsicSize == Size.Zero ||
                size.isEmpty() ||
                !size.width.isFinite() ||
                !size.height.isFinite()
        )
            return

        if (lastSize != size) {
            // Change only the viewport. Skia applies the document's own alignment and meet/slice.
            root.width = SVGLength(size.width, SVGLengthUnit.PX)
            root.height = SVGLength(size.height, SVGLengthUnit.PX)
            rasterize(size)
            lastSize = size
        }
        val image = bitmap ?: return
        clipRect {
            drawImage(
                image,
                srcSize = pixels,
                dstSize = destination,
                alpha = alpha,
                colorFilter = filter,
            )
        }
    }

    private fun rasterize(size: Size) {
        // Only the bitmap allocation rounds up. Using its size as the viewport can shift edges.
        destination = IntSize(ceil(size.width).toInt(), ceil(size.height).toInt())
        pixels = destination.cappedRasterSize()
        val image =
            bitmap?.takeIf { it.width >= pixels.width && it.height >= pixels.height }
                ?: ImageBitmap(pixels.width, pixels.height).also { bitmap = it }
        Canvas(image.asSkiaBitmap()).use { canvas ->
            canvas.clear(0)
            if (pixels != destination) {
                canvas.scale(
                    pixels.width.toFloat() / destination.width,
                    pixels.height.toFloat() / destination.height,
                )
            }
            canvas.clipRect(Rect.makeWH(size.width, size.height))
            dom.render(canvas)
        }
        image.prepareToDraw()
    }
}

private fun SVGSVG.documentSize(): Size {
    val box = viewBox
    if (width.value <= 0f || height.value <= 0f || (box != null && box.isEmpty)) return Size.Zero
    val lengths = SVGLengthContext(0f, 0f, 96f)
    val w = width.absolutePixels(lengths, SVGLengthType.HORIZONTAL)
    val h = height.absolutePixels(lengths, SVGLengthType.VERTICAL)
    if (w != null && h != null) {
        // A document without a viewBox still needs its original coordinate space after resizing.
        if (box == null) viewBox = Rect.makeWH(w, h)
        return Size(w, h)
    }
    return if (box != null) Size(box.width, box.height) else Size.Unspecified
}

private fun SVGLength.absolutePixels(context: SVGLengthContext, type: SVGLengthType): Float? =
    when (unit) {
        SVGLengthUnit.PERCENTAGE,
        SVGLengthUnit.EMS,
        SVGLengthUnit.EXS,
        SVGLengthUnit.UNKNOWN -> null
        else -> context.resolve(this, type).takeIf { it.isFinite() && it > 0f }
    }

// Bound the backing bitmap to the same 4096 px / 16 MiB budget as Android.
internal fun IntSize.cappedRasterSize(): IntSize {
    val scale = minOf(4096.0 / maxOf(width, height), sqrt(4_194_304.0 / width / height))
    if (scale >= 1.0) return this
    return IntSize(
        (width * scale).toInt().coerceAtLeast(1),
        (height * scale).toInt().coerceAtLeast(1),
    )
}
