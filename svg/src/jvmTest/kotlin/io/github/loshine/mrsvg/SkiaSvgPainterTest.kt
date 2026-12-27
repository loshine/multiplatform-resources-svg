package io.github.loshine.mrsvg

import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.registerSkikoComposeImplementation
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SkiaSvgPainterTest {
    @BeforeTest
    @OptIn(InternalComposeUiApi::class)
    fun setUpGraphics() {
        registerSkikoComposeImplementation()
    }

    private fun painter(attributes: String, density: Float = 1f): SkiaSvgPainter {
        val svg =
            """<svg xmlns="http://www.w3.org/2000/svg" $attributes>
            <rect width="20" height="20" fill="red"/>
        </svg>"""
        return SkiaSvgPainter(svg.encodeToByteArray(), density)
    }

    private fun SkiaSvgPainter.render(
        width: Int,
        height: Int,
        alpha: Float = 1f,
        filter: ColorFilter? = null,
    ): ImageBitmap {
        val output = ImageBitmap(width, height)
        CanvasDrawScope().draw(
            Density(1f),
            LayoutDirection.Ltr,
            Canvas(output),
            Size(width.toFloat(), height.toFloat()),
        ) {
            with(this@render) { draw(size, alpha, filter) }
        }
        return output
    }

    @Test
    fun viewBoxOnlyDefaultsToCenteredMeetAndResizesWithoutStalePixels() {
        val svg = painter("""viewBox="0 0 20 20" """, 2f)
        assertEquals(Size(40f, 40f), svg.intrinsicSize)
        assertEquals(Color.Red, svg.render(96, 96).toPixelMap()[3, 3])
        val wide = svg.render(80, 40).toPixelMap()
        assertEquals(Color.Transparent, wide[10, 20])
        assertEquals(Color.Red, wide[40, 20])
        assertEquals(Color.Transparent, wide[70, 20])
        val tall = svg.render(40, 80).toPixelMap()
        assertEquals(Color.Transparent, tall[20, 10])
        assertEquals(Color.Red, tall[20, 40])
        assertEquals(Color.Red, svg.render(96, 96).toPixelMap()[3, 3])
        assertEquals(Size(40f, 40f), svg.intrinsicSize)
    }

    @Test
    fun respectsAlignmentAndNonZeroViewBoxOrigin() {
        val svg = painter("""viewBox="10 0 20 20" preserveAspectRatio="xMaxYMin meet" """)
        val pixels = svg.render(80, 40).toPixelMap()
        assertEquals(Color.Transparent, pixels[10, 20])
        assertEquals(Color.Red, pixels[50, 20])
        assertEquals(Color.Transparent, pixels[70, 20])
    }

    @Test
    fun fixedDimensionsSupplyMissingViewBox() {
        val svg = painter("""width="20" height="20" """)
        val pixels = svg.render(80, 40).toPixelMap()
        assertEquals(Color.Transparent, pixels[10, 20])
        assertEquals(Color.Red, pixels[50, 20])
        assertEquals(Color.Transparent, pixels[70, 20])
    }

    @Test
    fun cachedImageUsesCurrentAlphaAndTint() {
        val svg = painter("""viewBox="0 0 20 20" """)
        assertEquals(Color.Red, svg.render(20, 20).toPixelMap()[10, 10])
        val tinted = svg.render(20, 20, 0.5f, ColorFilter.tint(Color.Blue)).toPixelMap()[10, 10]
        assertEquals(0.5f, tinted.alpha, 0.01f)
        assertEquals(1f, tinted.blue)
        assertEquals(Color.Red, svg.render(20, 20).toPixelMap()[10, 10])
    }

    @Test
    fun zeroDimensionsStayEmpty() {
        val svg = painter("""width="0" height="20" viewBox="0 0 20 20" """)
        assertEquals(Size.Zero, svg.intrinsicSize)
        assertEquals(Color.Transparent, svg.render(20, 20).toPixelMap()[10, 10])
    }

    @Test
    fun oversizedRastersRespectBothLimits() {
        val wide = IntSize(12000, 20).cappedRasterSize()
        assertEquals(4096, wide.width)
        val large = IntSize(8000, 6000).cappedRasterSize()
        assertTrue(large.width * large.height <= 2048 * 2048)
        assertEquals(4f / 3f, large.width.toFloat() / large.height, 0.001f)
    }
}
