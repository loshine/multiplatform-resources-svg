package io.github.loshine.mrsvg

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Picture
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SvgFilterTest {

    @Test
    fun blurFollowsGaussianFalloffAndKeepsColor() {
        for (stdDeviation in listOf(1f, 4f, 7f)) {
            val bitmap =
                render(
                    """
                    <filter id="f" x="-50%" y="-50%" width="200%" height="200%">
                        <feGaussianBlur stdDeviation="$stdDeviation"/>
                    </filter>
                    <rect x="50" y="-200" width="300" height="600" fill="#C04020" filter="url(#f)"/>
                    """,
                )
            // A blurred straight edge is the normal cumulative distribution around x = 50.
            for (x in 35 until 65) {
                val expected = 255 * normalCdf((x + 0.5f - 50f) / stdDeviation)
                assertNear(expected.toInt(), Color.alpha(bitmap.getPixel(x, 50)), 8, "x=$x")
            }
            assertColorNear(0xFFC04020.toInt(), bitmap.getPixel(90, 50), 3)
        }
    }

    @Test
    fun blurSupportsSeparateAxesAndZeroIsPassThrough() {
        val horizontal =
            render(
                """
                <filter id="f" x="-50%" y="-50%" width="200%" height="200%">
                    <feGaussianBlur stdDeviation="5 0"/>
                </filter>
                <rect x="30" y="30" width="40" height="40" fill="#F00" filter="url(#f)"/>
                """,
            )
        assertTrue(Color.alpha(horizontal.getPixel(26, 50)) > 20)
        assertEquals(0, Color.alpha(horizontal.getPixel(50, 28)))

        val none =
            render(
                """
                <filter id="f"><feGaussianBlur stdDeviation="0"/></filter>
                <rect x="30" y="30" width="40" height="40" fill="#F00" filter="url(#f)"/>
                """,
            )
        assertEquals(Color.RED, none.getPixel(31, 31))
        assertEquals(0, none.getPixel(28, 50))
    }

    @Test
    fun blurIsClippedToFilterRegion() {
        // The default region extends 10% beyond the bounding box: 26..74.
        val bitmap =
            render(
                """
                <filter id="f"><feGaussianBlur stdDeviation="8"/></filter>
                <rect x="30" y="30" width="40" height="40" fill="#F00" filter="url(#f)"/>
                """,
            )
        assertTrue(Color.alpha(bitmap.getPixel(27, 50)) > 20)
        assertEquals(0, Color.alpha(bitmap.getPixel(24, 50)))
    }

    @Test
    fun blurIncludesContentOutsideTheVisibleArea() {
        val bitmap =
            render(
                """
                <filter id="f" x="-1" y="-1" width="3" height="3">
                    <feGaussianBlur stdDeviation="6"/>
                </filter>
                <rect x="-40" y="0" width="38" height="100" fill="#F00" filter="url(#f)"/>
                """,
            )
        assertTrue(Color.alpha(bitmap.getPixel(0, 50)) > 60)
    }

    @Test
    fun colorMatrixTypes() {
        fun filtered(fill: String, attributes: String) =
            render(
                    """
                    <filter id="f" color-interpolation-filters="sRGB">
                        <feColorMatrix $attributes/>
                    </filter>
                    <rect width="100" height="100" fill="$fill" filter="url(#f)"/>
                    """,
                )
                .getPixel(50, 50)

        assertEquals(
            0xFF0000FF.toInt(),
            filtered(
                "#F00",
                """type="matrix" values="0 0 0 0 0  0 0 0 0 0  1 0 0 0 0  0 0 0 1 0"""",
            ),
        )
        // The fifth column is an offset in the 0..1 range.
        assertColorNear(
            0x80FF8000.toInt(),
            filtered("#000", """values="0 0 0 0 1  0 0 0 0 .5  0 0 0 0 0  0 0 0 .5 0""""),
            1,
        )
        val gray = filtered("#F00", """type="saturate" values="0"""")
        assertColorNear(0xFF363636.toInt(), gray, 1)
        // 0.213 - 0.213 cos(120) + 0.143 sin(120) = 0.443, from the matrix in the specification.
        assertColorNear(
            0xFF007100.toInt(),
            filtered("#F00", """type="hueRotate" values="120""""),
            1,
        )
        assertColorNear(0x36000000, filtered("#F00", """type="luminanceToAlpha""""), 1)
        // An invalid value list acts as the identity.
        assertEquals(Color.RED, filtered("#F00", """type="matrix" values="1 2 3""""))
    }

    @Test
    fun colorMatrixDefaultsToLinearRgb() {
        val halve = """values=".5 0 0 0 0  0 .5 0 0 0  0 0 .5 0 0  0 0 0 1 0""""
        val rect = """<rect width="100" height="100" fill="#FFF" filter="url(#f)"/>"""
        val linear = render("""<filter id="f"><feColorMatrix $halve/></filter>$rect""")
        val inherited =
            render(
                """
                <style>#f { color-interpolation-filters: sRGB }</style>
                <filter id="f"><feColorMatrix $halve/></filter>$rect
                """,
            )
        assertColorNear(0xFFBCBCBC.toInt(), linear.getPixel(50, 50), 1)
        assertColorNear(0xFF808080.toInt(), inherited.getPixel(50, 50), 1)
    }

    @Test
    fun primitivesChainThroughNamedResults() {
        val bitmap =
            render(
                """
                <filter id="f" x="-50%" y="-50%" width="200%" height="200%">
                    <feColorMatrix in="SourceAlpha" result="green"
                        values="0 0 0 0 0  0 0 0 0 1  0 0 0 0 0  0 0 0 1 0"/>
                    <feColorMatrix in="SourceGraphic" type="saturate" values="0" result="unused"/>
                    <feGaussianBlur in="green" stdDeviation="4"/>
                </filter>
                <rect x="30" y="30" width="40" height="40" fill="#F00" filter="url(#f)"/>
                """,
            )
        assertColorNear(Color.GREEN, bitmap.getPixel(50, 50), 2)
        assertTrue(Color.alpha(bitmap.getPixel(28, 50)) in 40..120)
    }

    @Test
    fun primitiveSubregionLimitsItsResult() {
        val identity = """values="1 0 0 0 0  0 1 0 0 0  0 0 1 0 0  0 0 0 1 0""""
        val rect = """<rect width="100" height="100" fill="#F00" filter="url(#f)"/>"""
        val userSpace =
            render("""<filter id="f"><feColorMatrix x="20" width="30" $identity/></filter>$rect""")
        val boundingBox =
            render(
                """
                <filter id="f" primitiveUnits="objectBoundingBox">
                    <feColorMatrix x="20%" width=".3" $identity/>
                </filter>$rect
                """,
            )
        for (bitmap in listOf(userSpace, boundingBox)) {
            assertEquals(0, bitmap.getPixel(19, 50))
            assertEquals(Color.RED, bitmap.getPixel(20, 0))
            assertEquals(Color.RED, bitmap.getPixel(49, 99))
            assertEquals(0, bitmap.getPixel(50, 50))
        }
    }

    @Test
    fun filterAppliesToGroupsBeforeClippingAndOpacity() {
        val bitmap =
            render(
                """
                <defs>
                    <clipPath id="c"><rect x="0" y="0" width="50" height="100"/></clipPath>
                    <filter id="f" x="-50%" y="-50%" width="200%" height="200%">
                        <feGaussianBlur stdDeviation="5"/>
                    </filter>
                </defs>
                <g filter="url(#f)" clip-path="url(#c)" opacity=".5">
                    <rect x="20" y="20" width="30" height="60" fill="#00F"/>
                    <rect x="50" y="20" width="30" height="60" fill="#00F"/>
                </g>
                """,
            )
        // Blurring happens before clipping, so the clip edge stays sharp and undimmed.
        assertNear(128, Color.alpha(bitmap.getPixel(48, 50)), 3)
        assertEquals(0, Color.alpha(bitmap.getPixel(51, 50)))
        assertTrue(Color.alpha(bitmap.getPixel(17, 50)) in 10..60)
    }

    @Test
    fun blurScalesWithViewportAndRotation() {
        val body =
            """
            <filter id="f" x="-1" y="-1" width="3" height="3">
                <feGaussianBlur stdDeviation="4 0"/>
            </filter>
            <rect x="30" y="30" width="40" height="40" fill="#F00" filter="url(#f)"
                transform="rotate(90 50 50)"/>
            """
        for (size in listOf(50, 100, 300)) {
            val bitmap = render(body, size)
            val scale = size / 100f
            fun alpha(x: Float, y: Float) =
                Color.alpha(bitmap.getPixel((x * scale).toInt(), (y * scale).toInt()))
            // The horizontal blur becomes vertical after rotating by 90 degrees.
            assertTrue(alpha(50f, 27f) in 30..90, "size=$size alpha=${alpha(50f, 27f)}")
            assertTrue(alpha(26f, 50f) < 5, "size=$size")
        }
    }

    @Test
    fun rendersThroughRecordingCanvas() {
        val document = decode(SHARED_BLUR)
        val picture = Picture()
        document.renderToCanvas(picture.beginRecording(100, 100), 100f, 100f)
        picture.endRecording()
        val replayed = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
        Canvas(replayed).drawPicture(picture)
        assertTrue(replayed.sameAs(render(SHARED_BLUR)))
    }

    @Test
    fun unusableFiltersLeaveElementVisible() {
        val references =
            listOf(
                """<filter id="f"><feOffset dx="50"/><feGaussianBlur stdDeviation="9"/></filter>""",
                """<filter id="f"><feGaussianBlur in="BackgroundImage"/></filter>""",
                """<filter id="f"><feGaussianBlur stdDeviation="oops"/></filter>""",
                """<rect id="f" width="0" height="0"/>""",
                "",
            )
        for (definition in references) {
            val bitmap =
                render(
                    """$definition<rect x="30" y="30" width="40" height="40" fill="#F00" filter="url(#f)"/>""",
                )
            assertEquals(Color.RED, bitmap.getPixel(31, 50), definition)
            assertEquals(0, bitmap.getPixel(28, 50), definition)
        }
    }

    @Test
    fun emptyFilterHidesElement() {
        val bitmap = render("""<filter id="f"/><rect width="100" height="100" filter="url(#f)"/>""")
        assertEquals(0, bitmap.getPixel(50, 50))
    }

    private fun decode(body: String) =
        AndroidSvgDecoder.decode(
            """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100">$body</svg>"""
                .toByteArray(),
        )

    private fun render(body: String, size: Int = 100): Bitmap {
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        decode(body).renderToCanvas(Canvas(bitmap), size.toFloat(), size.toFloat())
        return bitmap
    }

    private fun normalCdf(x: Float): Double {
        var sum = 0.0
        var t = -6.0
        while (t < x) {
            sum += exp(-t * t / 2) * 0.01
            t += 0.01
        }
        return sum / sqrt(2 * Math.PI)
    }

    private fun assertNear(expected: Int, actual: Int, tolerance: Int, message: String = "") =
        assertTrue(abs(expected - actual) <= tolerance, "$message expected=$expected was=$actual")

    private fun assertColorNear(expected: Int, actual: Int, tolerance: Int) {
        for (shift in listOf(24, 16, 8, 0)) {
            assertNear(
                expected ushr shift and 0xFF,
                actual ushr shift and 0xFF,
                tolerance,
                "expected=${Integer.toHexString(expected)} was=${Integer.toHexString(actual)}",
            )
        }
    }

    private companion object {
        const val SHARED_BLUR =
            """
            <filter id="f" x="-50%" y="-50%" width="200%" height="200%">
                <feGaussianBlur stdDeviation="5"/>
            </filter>
            <circle cx="50" cy="50" r="20" fill="#08F" filter="url(#f)"/>
            """
    }
}
