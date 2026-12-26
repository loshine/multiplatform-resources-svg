package io.github.loshine.mrsvg

import android.graphics.Canvas
import androidx.compose.ui.geometry.Size
import io.github.loshine.mrsvg.internal.androidsvg.RenderOptions
import io.github.loshine.mrsvg.internal.androidsvg.SVG
import java.io.ByteArrayInputStream

/** Decoded SVG document abstraction that isolates the underlying Android SVG rendering engine. */
internal interface SvgDocument {
    /**
     * Unscaled document size in CSS pixels, [Size.Zero] for explicit zero-dimension SVGs, or
     * [Size.Unspecified] if neither positive document dimensions nor a positive `viewBox` are
     * present.
     */
    val defaultSizePx: Size

    /**
     * Whether this document can produce any visible output. Explicit zero-dimension SVGs and SVGs
     * with a zero/negative `viewBox` return `false` so painters can skip bitmap allocation and
     * compositing completely.
     */
    val isRenderable: Boolean
        get() = true

    /**
     * Renders the document into [canvas] filling the logical viewport `(0, 0, width, height)`.
     *
     * Implementations must be safe to call concurrently across threads and must not leak mutable
     * layout/bounding-box state across different viewport sizes.
     */
    fun renderToCanvas(canvas: Canvas, width: Float, height: Float)
}

/** Decodes raw SVG bytes into an [SvgDocument] backed by AndroidSVG. */
internal object AndroidSvgDecoder {
    fun decode(bytes: ByteArray): SvgDocument {
        val svg = ByteArrayInputStream(bytes).use { SVG.getFromInputStream(it) }
        return AndroidSvgDocument.create(svg)
    }
}

private class AndroidSvgDocument
private constructor(
    private val svg: SVG,
    override val defaultSizePx: Size,
    override val isRenderable: Boolean,
) : SvgDocument {

    private val renderLock = Any()
    private val options = RenderOptions()

    override fun renderToCanvas(canvas: Canvas, width: Float, height: Float) {
        if (!isRenderable || !width.isPositiveFinite() || !height.isPositiveFinite()) {
            return
        }

        synchronized(renderLock) {
            val previous = options.viewPort
            if (previous == null || previous.width != width || previous.height != height) {
                if (previous != null) svg.clearBoundingBoxes()
                options.viewPort(0f, 0f, width, height)
            }
            svg.renderToCanvas(canvas, options)
        }
    }

    companion object {
        fun create(svg: SVG): AndroidSvgDocument {
            val rawWidth = svg.documentWidth
            val rawHeight = svg.documentHeight
            val viewBox = svg.documentViewBox

            val hasDocDimensions = rawWidth.isPositiveFinite() && rawHeight.isPositiveFinite()
            val hasExplicitZeroDimension = svg.hasExplicitZeroDimension
            val hasZeroOrNegativeViewBox =
                viewBox != null &&
                    (!viewBox.width().isPositiveFinite() || !viewBox.height().isPositiveFinite())
            val hasValidViewBox = viewBox != null && !hasZeroOrNegativeViewBox

            val isRenderable = !hasExplicitZeroDimension && !hasZeroOrNegativeViewBox

            val defaultSizePx =
                when {
                    hasExplicitZeroDimension -> Size.Zero
                    hasDocDimensions -> Size(rawWidth, rawHeight)
                    hasValidViewBox -> Size(viewBox.width(), viewBox.height())
                    else -> Size.Unspecified
                }

            if (isRenderable && hasDocDimensions) {
                // Preserve the original user coordinates when scaling a fixed-size SVG.
                if (viewBox == null) svg.setDocumentViewBox(0f, 0f, rawWidth, rawHeight)
                svg.setDocumentWidth("100%")
                svg.setDocumentHeight("100%")
            }

            return AndroidSvgDocument(svg, defaultSizePx, isRenderable)
        }

        private fun Float.isPositiveFinite(): Boolean = isFinite() && this > 0f
    }
}
