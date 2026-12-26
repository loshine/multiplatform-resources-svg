package io.github.loshine.mrsvg

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Picture
import android.util.Base64
import java.io.ByteArrayOutputStream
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
    fun figmaDropShadow() {
        val bitmap =
            render(
                """
                <filter id="f" x="10" y="10" width="80" height="80" filterUnits="userSpaceOnUse"
                    color-interpolation-filters="sRGB">
                    <feFlood flood-opacity="0" result="BackgroundImageFix"/>
                    <feColorMatrix in="SourceAlpha" result="hardAlpha"
                        values="0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 127 0"/>
                    <feOffset dx="10" dy="10"/>
                    <feGaussianBlur stdDeviation="1"/>
                    <feComposite in2="hardAlpha" operator="out"/>
                    <feColorMatrix values="0 0 0 0 0 0 0 0 0 0 0 0 0 0 1 0 0 0 0.5 0"/>
                    <feBlend in2="BackgroundImageFix" result="shadow"/>
                    <feBlend in="SourceGraphic" in2="shadow" result="shape"/>
                </filter>
                <rect x="30" y="30" width="30" height="30" fill="#F00" filter="url(#f)"/>
                """,
            )
        assertEquals(Color.RED, bitmap.getPixel(45, 45))
        assertColorNear(0x800000FF.toInt(), bitmap.getPixel(65, 65), 1)
        assertEquals(0, bitmap.getPixel(20, 20))
    }

    @Test
    fun floodUsesCurrentColorOpacityAndSubregion() {
        for (space in listOf("sRGB", "linearRGB")) {
            val bitmap =
                filterSquare(
                    """<feFlood flood-color="currentColor" flood-opacity=".5" x="20" width="30"/>""",
                    """color="#336699" color-interpolation-filters="$space"""",
                )
            // The colour itself doesn't depend on the colour space.
            assertColorNear(0x80336699.toInt(), bitmap.getPixel(20, 50), 1)
            assertEquals(0, bitmap.getPixel(19, 50))
            assertEquals(0, bitmap.getPixel(50, 50))
        }
    }

    @Test
    fun offsetMovesContentIntoTheVisibleArea() {
        val bitmap =
            render(
                """
                <filter id="f" x="-9" y="-9" width="19" height="19"><feOffset dx="60" dy="-60"/></filter>
                <rect x="-40" y="120" width="20" height="20" fill="#F00" filter="url(#f)"/>
                """,
            )
        assertEquals(Color.RED, bitmap.getPixel(30, 70))
        assertEquals(0, bitmap.getPixel(18, 70))
        assertEquals(0, bitmap.getPixel(30, 58))
    }

    @Test
    fun blendModes() {
        // Backdrop #4080C0 at full opacity, source #C08040 at full opacity.
        for ((mode, expected) in
            listOf(
                "normal" to 0xFFC08040,
                "multiply" to 0xFF304030,
                "screen" to 0xFFD0C0D0,
                "darken" to 0xFF408040,
                "lighten" to 0xFFC080C0,
            )) {
            val bitmap =
                filterSquare(
                    """
                    <feFlood flood-color="#4080C0" result="backdrop"/>
                    <feFlood flood-color="#C08040"/>
                    <feBlend in2="backdrop" mode="$mode"/>
                    """,
                )
            assertColorNear(expected.toInt(), bitmap.getPixel(50, 50), 1)
        }
    }

    @Test
    fun compositeOperators() {
        // The source covers x < 60 and the backdrop covers x >= 40.
        val source = 0xFFFF0000.toInt()
        val backdrop = 0xFF0000FF.toInt()
        for ((operator, expected) in
            listOf(
                """operator="over"""" to listOf(source, source, backdrop),
                """operator="in"""" to listOf(0, source, 0),
                """operator="out"""" to listOf(source, 0, 0),
                """operator="atop"""" to listOf(0, source, backdrop),
                """operator="xor"""" to listOf(source, 0, backdrop),
                """operator="arithmetic" k1="1"""" to listOf(0, 0xFF000000.toInt(), 0),
                """operator="arithmetic" k2="-1" k3="1"""" to listOf(0, 0, backdrop),
            )) {
            val bitmap =
                filterSquare(
                    """
                    <feFlood flood-color="#00F" x="40" width="60" result="backdrop"/>
                    <feFlood flood-color="#F00" x="0" width="60"/>
                    <feComposite in2="backdrop" $operator/>
                    """,
                )
            assertEquals(
                expected,
                listOf(20, 50, 80).map { bitmap.getPixel(it, 50) },
                operator,
            )
        }
    }

    @Test
    fun mergeStacksInputsInOrder() {
        val bitmap =
            filterSquare(
                """
                <feFlood flood-color="#0F0" width="60" result="a"/>
                <feFlood flood-color="#00F" x="40" width="60" result="b"/>
                <feMerge><feMergeNode in="a"/><feMergeNode in="b"/></feMerge>
                """,
            )
        assertEquals(Color.GREEN, bitmap.getPixel(20, 50))
        assertEquals(Color.BLUE, bitmap.getPixel(50, 50))
        assertEquals(Color.BLUE, bitmap.getPixel(80, 50))
    }

    @Test
    fun componentTransferFunctions() {
        fun red(function: String) =
            Color.red(
                filterSquare(
                        """
                        <feFlood flood-color="#800"/>
                        <feComponentTransfer><feFuncR $function/></feComponentTransfer>
                        """,
                    )
                    .getPixel(50, 50),
            )

        // The input is 0x88 / 255 = 0.533.
        assertNear(136, red(""), 0)
        assertNear(119, red("""type="table" tableValues="1 0""""), 1)
        assertNear(255 * 0.933f, red("""type="table" tableValues="0 1 0""""), 1)
        assertNear(128, red("""type="discrete" tableValues="0 .5 1""""), 1)
        assertNear(136 / 2 + 51, red("""type="linear" slope=".5" intercept=".2""""), 1)
        assertNear(255 * 0.669f, red("""type="gamma" amplitude="2" exponent="2" offset=".1""""), 1)
    }

    @Test
    fun morphologyGrowsAndShrinks() {
        fun edges(attributes: String): List<Int> {
            val bitmap =
                render(
                    """
                    <filter id="f" x="-1" y="-1" width="3" height="3"><feMorphology $attributes/></filter>
                    <rect x="30" y="30" width="40" height="40" fill="#F00" filter="url(#f)"/>
                    """,
                )
            val column = (0 until 100).filter { bitmap.getPixel(50, it) == Color.RED }
            val row = (0 until 100).filter { bitmap.getPixel(it, 50) == Color.RED }
            return listOf(row.first(), row.last(), column.first(), column.last())
        }
        assertEquals(listOf(25, 74, 25, 74), edges("""operator="dilate" radius="5""""))
        assertEquals(listOf(35, 64, 35, 64), edges("""radius="5""""))
        assertEquals(listOf(22, 77, 30, 69), edges("""operator="dilate" radius="8 0""""))
        assertEquals(listOf(30, 69, 30, 69), edges("""radius="-5""""))
    }

    @Test
    fun displacementFollowsMapChannels() {
        val bitmap =
            render(
                """
                <filter id="f" x="-1" y="-1" width="3" height="3" color-interpolation-filters="sRGB">
                    <feFlood flood-color="#F00" result="map"/>
                    <feDisplacementMap in="SourceGraphic" in2="map" scale="20"
                        xChannelSelector="R" yChannelSelector="G"/>
                </filter>
                <rect x="30" y="30" width="40" height="40" fill="#00F" filter="url(#f)"/>
                """,
            )
        // Red is 1, which moves the content 10 to the left. Green is 0, which moves it 10 down.
        assertEquals(Color.BLUE, bitmap.getPixel(21, 78))
        assertEquals(0, bitmap.getPixel(62, 50))
        assertEquals(0, bitmap.getPixel(40, 38))
    }

    @Test
    fun turbulenceIsDeterministic() {
        fun noise(attributes: String) =
            filterSquare(
                """<feTurbulence baseFrequency=".05" numOctaves="2" $attributes/>""",
                SRGB_FILTER,
            )
        // Values that Skia gives for the same filter.
        val bitmap = noise("""type="fractalNoise" seed="2"""")
        assertColorNear(TURBULENCE_30_40, bitmap.getPixel(30, 40), 3)
        assertColorNear(TURBULENCE_71_16, bitmap.getPixel(71, 16), 3)
        assertTrue(bitmap.sameAs(noise("""type="fractalNoise" seed="2"""")))
        assertTrue(!bitmap.sameAs(noise("""type="fractalNoise" seed="3"""")))
        assertTrue(!bitmap.sameAs(noise("""seed="2"""")))
    }

    @Test
    fun lightingOfFlatSurface() {
        fun lit(primitive: String, light: String) =
            filterSquare(
                """<$primitive lighting-color="#F80">$light</$primitive>""",
                SRGB_FILTER,
            )

        // sin(30) of the light's colour.
        val diffuse = lit("feDiffuseLighting", """<feDistantLight elevation="30"/>""")
        assertColorNear(0xFF804400.toInt(), diffuse.getPixel(50, 50), 1)

        // The light is overhead, so it is reflected straight into the eye.
        val specular = lit("feSpecularLighting", """<feDistantLight elevation="90"/>""")
        assertColorNear(0xFFFF8800.toInt(), specular.getPixel(50, 50), 1)

        val point = lit("feDiffuseLighting", """<fePointLight x="50" y="50" z="21"/>""")
        assertColorNear(0xFFFF8800.toInt(), point.getPixel(50, 50), 2)
        assertTrue(Color.red(point.getPixel(90, 50)) in 100..130)

        val spot =
            lit(
                "feDiffuseLighting",
                """<feSpotLight x="50" y="50" z="51" pointsAtX="50" pointsAtY="50"
                    limitingConeAngle="20"/>""",
            )
        assertTrue(Color.red(spot.getPixel(50, 50)) > 250)
        assertEquals(Color.BLACK, spot.getPixel(80, 50))

        assertEquals(0, lit("feDiffuseLighting", "").getPixel(50, 50))
    }

    @Test
    fun paintInputs() {
        val bitmap =
            render(
                """
                <linearGradient id="g">
                    <stop stop-color="#F00"/><stop offset="1" stop-color="#00F"/>
                </linearGradient>
                <filter id="f" x="-.5" y="-.5" width="2" height="2">
                    <feOffset in="FillPaint" x="0" width="50" result="fill"/>
                    <feOffset in="StrokePaint" x="50" width="50" result="stroke"/>
                    <feMerge><feMergeNode in="fill"/><feMergeNode in="stroke"/></feMerge>
                </filter>
                <circle cx="50" cy="50" r="25" fill="url(#g)" stroke="#0F0" filter="url(#f)"/>
                """,
            )
        assertEquals(Color.RED, bitmap.getPixel(24, 25))
        assertEquals(Color.GREEN, bitmap.getPixel(60, 25))
    }

    @Test
    fun fillPaintInputCanBePattern() {
        val bitmap =
            render(
                """
                <pattern id="p" width="20" height="20" patternUnits="userSpaceOnUse">
                    <rect width="10" height="20" fill="#0F0"/>
                </pattern>
                <filter id="f" x="-.5" y="-.5" width="2" height="2"><feOffset in="FillPaint"/></filter>
                <circle cx="50" cy="50" r="25" fill="url(#p)" filter="url(#f)"/>
                """,
            )
        assertEquals(Color.GREEN, bitmap.getPixel(5, 5))
        assertEquals(0, bitmap.getPixel(15, 5))
    }

    @Test
    fun imageIsScaledToSubregion() {
        // A single opaque green pixel.
        val image = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        image.eraseColor(Color.GREEN)
        val png = ByteArrayOutputStream()
        image.compress(Bitmap.CompressFormat.PNG, 100, png)
        val data = Base64.encodeToString(png.toByteArray(), Base64.NO_WRAP)
        val bitmap =
            filterSquare(
                """<feImage href="data:image/png;base64,$data" x="20" y="20" width="60" height="20"/>""",
            )
        assertEquals(Color.GREEN, bitmap.getPixel(50, 30))
        assertEquals(0, bitmap.getPixel(30, 30))
        assertEquals(0, bitmap.getPixel(50, 45))
    }

    @Test
    fun subregionDefaultsToThatOfTheInputs() {
        val bitmap =
            filterSquare(
                """<feOffset x="30" width="20"/><feGaussianBlur stdDeviation="4"/>""",
            )
        assertTrue(Color.alpha(bitmap.getPixel(31, 50)) > 100)
        assertEquals(0, bitmap.getPixel(29, 50))
        assertEquals(0, bitmap.getPixel(51, 50))
    }

    @Test
    fun filterRegionCoversAllGroupChildrenInAnyOrder() {
        val bitmap =
            render(
                """
                <filter id="f" x="0" y="0" width="1" height="1"><feOffset/></filter>
                <g filter="url(#f)">
                    <rect x="60" y="60" width="20" height="20" fill="#F00"/>
                    <rect x="20" y="20" width="20" height="20" fill="#F00"/>
                </g>
                """,
            )
        assertEquals(Color.RED, bitmap.getPixel(79, 79))
        assertEquals(Color.RED, bitmap.getPixel(20, 20))
    }

    @Test
    fun layersCoverTinyUserSpaces() {
        for (attribute in listOf("filter=\"url(#f)\"", "opacity=\".5\"")) {
            val bitmap =
                render(
                    """
                    <filter id="f"><feOffset/></filter>
                    <svg viewBox="0 0 .4 .4" width="100" height="100">
                        <rect width=".4" height=".4" fill="#F00" $attribute/>
                    </svg>
                    """,
                )
            assertTrue(Color.alpha(bitmap.getPixel(0, 0)) >= 127, attribute)
            assertTrue(Color.alpha(bitmap.getPixel(99, 99)) >= 127, attribute)
        }
    }

    @Test
    fun unusableFiltersLeaveElementVisible() {
        val references =
            listOf(
                """<filter id="f"><feOffset dx="50"/><feTile/></filter>""",
                """<filter id="f"><feImage href="#other"/></filter>""",
                """<filter id="f"><feTurbulence baseFrequency="-1"/></filter>""",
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

    /** Applies a filter that covers the whole image to a red square of the same size. */
    private fun filterSquare(primitives: String, attributes: String = SRGB_FILTER) =
        render(
            """
            <filter id="f" x="0" y="0" width="1" height="1" $attributes>$primitives</filter>
            <rect width="100" height="100" fill="#F00" filter="url(#f)"/>
            """,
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

    private fun assertNear(expected: Float, actual: Int, tolerance: Int) =
        assertNear(expected.toInt(), actual, tolerance)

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
        const val SRGB_FILTER = """color-interpolation-filters="sRGB""""
        const val TURBULENCE_30_40 = 0x4B4758C2
        const val TURBULENCE_71_16 = 0x939A3E6A.toInt()

        const val SHARED_BLUR =
            """
            <filter id="f" x="-50%" y="-50%" width="200%" height="200%">
                <feGaussianBlur stdDeviation="5"/>
            </filter>
            <circle cx="50" cy="50" r="20" fill="#08F" filter="url(#f)"/>
            """
    }
}
