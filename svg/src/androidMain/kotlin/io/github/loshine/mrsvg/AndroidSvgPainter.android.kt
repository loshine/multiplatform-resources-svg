package io.github.loshine.mrsvg

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.DefaultAlpha
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.Density

/**
 * Dynamic SVG [Painter] aligned with Compose Multiplatform's Skiko `SvgPainter`.
 *
 * Rasterizes the [document] on demand at the actual [DrawScope.size] into a per-painter
 * [SvgDrawCache], capping maximum bitmap dimensions to prevent OOM or GPU texture overflows while
 * preserving logical SVG geometry, exact float clipping, and [applyAlpha]/[applyColorFilter].
 */
internal class AndroidSvgPainter(
    private val document: SvgDocument,
    private val density: Density,
    maxBitmapEdge: Int = DEFAULT_MAX_BITMAP_EDGE,
    maxBitmapPixels: Long = DEFAULT_MAX_BITMAP_PIXELS,
) : Painter() {

    override val intrinsicSize: Size
        get() {
            val defaultSize = document.defaultSizePx
            return if (defaultSize.isSpecified) {
                defaultSize * density.density
            } else {
                Size.Unspecified
            }
        }

    private var alpha: Float = DefaultAlpha
    private var colorFilter: ColorFilter? = null

    internal val drawCache = SvgDrawCache(document, maxBitmapEdge, maxBitmapPixels)

    override fun applyAlpha(alpha: Float): Boolean {
        this.alpha = alpha
        return true
    }

    override fun applyColorFilter(colorFilter: ColorFilter?): Boolean {
        this.colorFilter = colorFilter
        return true
    }

    override fun DrawScope.onDraw() {
        drawCache.draw(this, alpha, colorFilter)
    }
}
