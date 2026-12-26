package io.github.loshine.mrsvg

import android.graphics.Canvas as NativeCanvas
import android.graphics.Picture
import androidx.annotation.IntDef
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize
import kotlin.math.ceil
import kotlin.math.sqrt

internal const val DEFAULT_MAX_BITMAP_EDGE: Int = 4096
internal const val DEFAULT_MAX_BITMAP_PIXELS: Long = 2048L * 2048L

/**
 * Computes the rasterization bitmap size for a target draw size while respecting both maximum edge
 * length and maximum total pixel budget.
 */
internal fun computeCappedBitmapSize(
    targetWidth: Int,
    targetHeight: Int,
    maxEdge: Int = DEFAULT_MAX_BITMAP_EDGE,
    maxPixels: Long = DEFAULT_MAX_BITMAP_PIXELS,
): IntSize {
    require(maxEdge >= 1) { "maxEdge must be >= 1, was $maxEdge" }
    require(maxPixels >= 1L) { "maxPixels must be >= 1, was $maxPixels" }

    val safeW = targetWidth.coerceAtLeast(1)
    val safeH = targetHeight.coerceAtLeast(1)

    var scale = 1.0
    val longestEdge = maxOf(safeW, safeH)
    if (longestEdge > maxEdge) {
        scale = minOf(scale, maxEdge.toDouble() / longestEdge.toDouble())
    }
    val totalPixels = safeW.toLong() * safeH.toLong()
    if (totalPixels > maxPixels) {
        scale = minOf(scale, sqrt(maxPixels.toDouble() / totalPixels.toDouble()))
    }

    if (scale >= 1.0) {
        return IntSize(safeW, safeH)
    }

    var cappedW = (safeW * scale).toInt().coerceIn(1, maxEdge)
    var cappedH = (safeH * scale).toInt().coerceIn(1, maxEdge)
    if (cappedW.toLong() * cappedH.toLong() > maxPixels) {
        if (cappedW >= cappedH) {
            cappedW = (maxPixels / cappedH.toLong()).toInt().coerceIn(1, maxEdge)
        } else {
            cappedH = (maxPixels / cappedW.toLong()).toInt().coerceIn(1, maxEdge)
        }
    }
    return IntSize(cappedW, cappedH)
}

/** Rasterizes a single document and reuses its backing bitmap between draws. */
internal class SvgDrawCache(
    private val document: SvgDocument,
    private val maxEdge: Int,
    private val maxPixels: Long,
) {
    @IntDef(Content.BLANK, Content.EXACT, Content.CAPPED)
    @Retention(AnnotationRetention.SOURCE)
    private annotation class Content {
        companion object {
            const val BLANK = 0
            const val EXACT = 1
            const val CAPPED = 2
        }
    }

    @field:Content private var content: Int = Content.BLANK
    private var previousDrawSize = Size.Unspecified
    internal var cachedImage: ImageBitmap? = null
        private set

    private var cachedCanvas: Canvas? = null
    internal var cachedSize: IntSize = IntSize.Zero
        private set

    private val cacheScope = CanvasDrawScope()

    fun draw(target: DrawScope, alpha: Float, colorFilter: ColorFilter?) {
        if (!document.isRenderable) return
        val logicalSize = target.size
        if (
            !logicalSize.width.isFinite() ||
                !logicalSize.height.isFinite() ||
                logicalSize.width <= 0f ||
                logicalSize.height <= 0f
        ) {
            return
        }

        if (previousDrawSize != logicalSize) {
            rasterize(target, logicalSize)
            // A failed render stays blank until the viewport changes.
            previousDrawSize = logicalSize
        }
        if (content != Content.BLANK) drawInto(target, logicalSize, alpha, colorFilter)
    }

    private fun rasterize(target: DrawScope, logicalSize: Size) {
        val dstSize = IntSize(ceil(logicalSize.width).toInt(), ceil(logicalSize.height).toInt())
        val size = computeCappedBitmapSize(dstSize.width, dstSize.height, maxEdge, maxPixels)
        var targetImage = cachedImage
        var targetCanvas = cachedCanvas

        val needsReallocate =
            targetImage == null ||
                targetCanvas == null ||
                size.width > targetImage.width ||
                size.height > targetImage.height ||
                shouldShrink(targetImage, size)

        if (needsReallocate) {
            val capacity = allocationSize(targetImage, size)
            targetImage =
                ImageBitmap(capacity.width, capacity.height, config = ImageBitmapConfig.Argb8888)
            targetCanvas = Canvas(targetImage)
            cachedImage = targetImage
            cachedCanvas = targetCanvas
        }

        cachedSize = size
        cacheScope.draw(target, target.layoutDirection, targetCanvas, size.toSize()) {
            drawRect(color = Color.Black, blendMode = BlendMode.Clear)
            drawIntoCanvas { content = render(it.nativeCanvas, logicalSize, dstSize, size) }
            extendEdges(targetImage, size)
        }
        targetImage.prepareToDraw()
    }

    @Content
    private fun render(
        canvas: NativeCanvas,
        logicalSize: Size,
        dstSize: IntSize,
        bitmapSize: IntSize,
    ): Int {
        val saveCount = canvas.save()
        return try {
            if (bitmapSize == dstSize) {
                renderDocument(canvas, logicalSize)
                Content.EXACT
            } else {
                renderCapped(canvas, logicalSize, dstSize, bitmapSize)
                Content.CAPPED
            }
        } catch (e: RuntimeException) {
            logSvgError("Failed to render SVG document", e)
            Content.BLANK
        } finally {
            canvas.restoreToCount(saveCount)
        }
    }

    private fun renderDocument(canvas: NativeCanvas, logicalSize: Size) {
        canvas.clipRect(0f, 0f, logicalSize.width, logicalSize.height)
        document.renderToCanvas(canvas, logicalSize.width, logicalSize.height)
    }

    private fun renderCapped(
        canvas: NativeCanvas,
        logicalSize: Size,
        dstSize: IntSize,
        bitmapSize: IntSize,
    ) {
        // Record at 1:1 so non-scaling strokes keep their logical width during downsampling.
        val picture = Picture()
        val recording = picture.beginRecording(dstSize.width, dstSize.height)
        val saveCount = recording.save()
        try {
            renderDocument(recording, logicalSize)
        } finally {
            recording.restoreToCount(saveCount)
            picture.endRecording()
        }
        canvas.scale(bitmapSize.width / logicalSize.width, bitmapSize.height / logicalSize.height)
        canvas.clipRect(0f, 0f, logicalSize.width, logicalSize.height)
        picture.draw(canvas)
    }

    private fun drawInto(
        target: DrawScope,
        logicalSize: Size,
        alpha: Float,
        colorFilter: ColorFilter?,
    ) {
        val image = cachedImage ?: return
        target.clipRect(
            left = 0f,
            top = 0f,
            right = logicalSize.width,
            bottom = logicalSize.height,
        ) {
            if (content == Content.CAPPED) {
                scale(
                    scaleX = logicalSize.width / cachedSize.width.toFloat(),
                    scaleY = logicalSize.height / cachedSize.height.toFloat(),
                    pivot = Offset.Zero,
                ) {
                    drawImage(
                        image = image,
                        srcSize = cachedSize,
                        dstSize = cachedSize,
                        alpha = alpha,
                        colorFilter = colorFilter,
                    )
                }
            } else {
                val source = IntSize(image.width, image.height)
                drawImage(
                    image = image,
                    srcSize = source,
                    dstSize = source,
                    alpha = alpha,
                    colorFilter = colorFilter,
                )
            }
        }
    }

    // Linear filtering can read one pixel beyond the active area when a parent scales
    // the painter. Replicate the boundary, including the corner, as an exact bitmap would.
    private fun DrawScope.extendEdges(image: ImageBitmap, active: IntSize) {
        val (width, height) = active
        if (width < image.width) {
            drawImage(
                image,
                srcOffset = IntOffset(width - 1, 0),
                srcSize = IntSize(1, height),
                dstOffset = IntOffset(width, 0),
                blendMode = BlendMode.Src,
            )
        }
        if (height < image.height) {
            drawImage(
                image,
                srcOffset = IntOffset(0, height - 1),
                srcSize = IntSize(minOf(width + 1, image.width), 1),
                dstOffset = IntOffset(0, height),
                blendMode = BlendMode.Src,
            )
        }
    }

    // Keep the first allocation and shrink exact. Only growing edges need spare capacity.
    private fun allocationSize(existing: ImageBitmap?, size: IntSize): IntSize {
        if (existing == null) return size
        val width = if (size.width > existing.width) roundUp(size.width) else size.width
        val height = if (size.height > existing.height) roundUp(size.height) else size.height
        if (width > maxEdge || height > maxEdge || width.toLong() * height > maxPixels) return size
        return IntSize(width, height)
    }

    private fun roundUp(value: Int): Int = (value + GROWTH_STEP - 1) / GROWTH_STEP * GROWTH_STEP

    private fun shouldShrink(existing: ImageBitmap, requested: IntSize): Boolean {
        val existingPixels = existing.width.toLong() * existing.height.toLong()
        val requestedPixels = requested.width.toLong() * requested.height.toLong()
        return existingPixels > SHRINK_THRESHOLD_PIXELS && existingPixels > requestedPixels * 4L
    }

    private companion object {
        const val GROWTH_STEP = 8
        const val SHRINK_THRESHOLD_PIXELS: Long = 256L * 256L
    }
}
