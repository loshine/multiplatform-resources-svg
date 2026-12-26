package io.github.loshine.mrsvg

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.ui.geometry.Size
import io.github.loshine.mrsvg.internal.androidsvg.RenderOptions
import io.github.loshine.mrsvg.internal.androidsvg.SVGParseException
import io.github.loshine.mrsvg.internal.androidsvg.utils.CSSFontVariationSettings
import io.github.loshine.mrsvg.internal.androidsvg.utils.NumberParser
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.Box
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.Group
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.PolyLine
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.Unit as LengthUnit
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGParserImpl
import io.github.loshine.mrsvg.internal.androidsvg.utils.parseLength
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SvgRegressionTest {
    @Test
    fun geometryAndGradientMetadataDoNotCreatePresentationStyles() {
        val xml =
            """
            <svg xmlns="http://www.w3.org/2000/svg" width="24" height="24" viewBox="0 0 24 24">
                <linearGradient id="g" gradientUnits="userSpaceOnUse" x2="24">
                    <stop offset="0" stop-color="red"/>
                </linearGradient>
                <solidColor id="paint"/>
                <rect width="24" height="24" fill="url(#g)"/>
            </svg>
        """
        val doc = SVGParserImpl(false, null).parseStream(xml.byteInputStream())
        assertNull(assertNotNull(doc.rootElement).baseStyle)
        val gradient = assertNotNull(doc.getElementById("g"))
        assertNull(gradient.baseStyle)
        assertNotNull(assertNotNull(doc.getElementById("paint")).baseStyle)
        val bitmap = Bitmap.createBitmap(24, 24, Bitmap.Config.ARGB_8888)
        AndroidSvgDecoder.decode(xml.toByteArray()).renderToCanvas(Canvas(bitmap), 24f, 24f)
        assertEquals(Color.RED, bitmap.getPixel(12, 12))
    }

    @Test
    fun stylesApplyAfterMetadataAndIgnoredSubtrees() {
        val bitmap =
            render(
                """
            <title>Title</title><desc>Description</desc>
            <unknown><g><rect width="100" height="100" fill="black"/></g></unknown>
            <style type="text/plain">rect { fill: black; }</style>
            <style>.accent { fill: blue; }</style>
            <rect width="25" height="100" fill="red"/>
            <rect x="25" width="25" height="100" class="accent" fill="red"/>
            <rect x="50" width="25" height="100" class="accent" style="fill: lime;"/>
            """,
            )
        assertEquals(Color.RED, bitmap.getPixel(10, 50))
        assertEquals(Color.BLUE, bitmap.getPixel(35, 50))
        assertEquals(Color.GREEN, bitmap.getPixel(60, 50))
        assertEquals(Color.TRANSPARENT, bitmap.getPixel(85, 50))
    }

    @Test
    fun resizedUseInNestedViewportMatchesFreshGradientAndClip() {
        val xml =
            """
            <svg xmlns="http://www.w3.org/2000/svg" width="100%" height="100%">
                <defs>
                    <linearGradient id="g">
                        <stop offset="0" stop-color="red"/>
                        <stop offset="1" stop-color="blue"/>
                    </linearGradient>
                    <clipPath id="clip" clipPathUnits="objectBoundingBox">
                        <rect width="0.75" height="0.8"/>
                    </clipPath>
                    <rect id="bar" width="100%" height="100%" fill="url(#g)" clip-path="url(#clip)"/>
                </defs>
                <svg x="10%" y="10%" width="80%" height="80%">
                    <use href="#bar"/>
                </svg>
            </svg>
            """
        assertResizesMatchFreshDocument(xml.toByteArray())
    }

    @Test
    fun repeatedPathUsesKeepFillRulesAndClipTransformsIsolated() {
        val body =
            """
            <defs>
                <path id="ring" d="M0 0H24V24H0Z M6 6H18V18H6Z"/>
                <clipPath id="clip"><use href="#ring" transform="translate(30 0)"/></clipPath>
            </defs>
            <use href="#ring" fill-rule="evenodd" fill="red"/>
            <rect width="100" height="100" clip-path="url(#clip)" fill="blue"/>
            <use href="#ring" x="60" fill-rule="nonzero" fill="green"/>
            """
        val bitmap = render(body)
        assertEquals(Color.RED, bitmap.getPixel(3, 3))
        assertEquals(Color.TRANSPARENT, bitmap.getPixel(12, 12))
        assertEquals(Color.BLUE, bitmap.getPixel(33, 3))
        assertEquals(Color.rgb(0, 128, 0), bitmap.getPixel(72, 12))
        val svg = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100">$body</svg>"""
        assertResizesMatchFreshDocument(svg.toByteArray())
    }

    @Test
    fun resizedSvgzKeepsSynthesizedViewBox() {
        val xml =
            """
            <svg xmlns="http://www.w3.org/2000/svg" width="24" height="16">
                <circle cx="12" cy="8" r="7" fill="red"/>
            </svg>
            """
        val compressed = ByteArrayOutputStream()
        GZIPOutputStream(compressed).use { it.write(xml.toByteArray()) }
        assertResizesMatchFreshDocument(compressed.toByteArray())
    }

    private fun assertResizesMatchFreshDocument(bytes: ByteArray) {
        val shared = AndroidSvgDecoder.decode(bytes)
        for ((width, height) in listOf(32 to 48, 96 to 48, 96 to 24, 96 to 24, 32 to 48)) {
            fun pixels(document: SvgDocument): IntArray {
                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                document.renderToCanvas(Canvas(bitmap), width.toFloat(), height.toFloat())
                return IntArray(width * height).also {
                    bitmap.getPixels(it, 0, width, 0, 0, width, height)
                }
            }
            val expected = pixels(AndroidSvgDecoder.decode(bytes))
            assertEquals(true, expected.any { it != Color.TRANSPARENT })
            assertContentEquals(expected, pixels(shared), "${width}x$height")
        }
    }

    @Test
    fun plainTextAndWhitespaceFollowXmlSpaceAcrossSpans() {
        val xml =
            """
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100">
                <text y="10">Hello世界</text>
                <text y="30">  A   B  </text>
                <text y="50"> C <tspan>D</tspan> E </text>
                <text xml:space="preserve" y="70">  F&#9;G&#10;H  </text>
                <text y="90">I&#9;J&#10;K</text>
            </svg>
            """
        val drawn = mutableListOf<String>()
        val canvas =
            object : Canvas(Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)) {
                override fun drawText(text: String, x: Float, y: Float, paint: Paint) {
                    drawn.add(text)
                }
            }
        AndroidSvgDecoder.decode(xml.toByteArray()).renderToCanvas(canvas, 100f, 100f)
        assertEquals(listOf("Hello世界", "A B", "C ", "D", " E", "  F G H  ", "IJ K"), drawn)
    }

    @Test
    fun transformedBoundsStayLocalToEachParent() {
        val xml =
            """
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100">
                <g transform="translate(10 20)">
                    <rect width="6" height="4" transform="matrix(1 1 -1 1 10 4)"/>
                    <rect width="3" height="4" transform="matrix(-2 0 0 1 30 2)"/>
                </g>
                <rect x="2" y="4" width="3" height="2"/>
            </svg>
            """
        val doc = SVGParserImpl(false, null).parseStream(xml.byteInputStream())
        val canvas = Canvas(Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888))
        doc.renderToCanvas(canvas, RenderOptions())

        val root = doc.rootElement!!
        val group = root.children.first() as Group
        assertEquals(Box(6f, 2f, 24f, 12f), group.boundingBox)
        assertEquals(Box(2f, 4f, 38f, 30f), root.boundingBox)
    }

    @Test
    fun onlyExplicitZeroRootLengthsSuppressAValidViewBox() {
        fun decode(dimensions: String): SvgDocument {
            val xml =
                """
                <svg xmlns="http://www.w3.org/2000/svg" $dimensions viewBox="0 0 24 16">
                    <svg width="0" height="0"/>
                    <rect width="24" height="16"/>
                </svg>
                """
            return AndroidSvgDecoder.decode(xml.toByteArray())
        }

        for (dimensions in listOf("", "width='100%' height='50%'", "height='1em'")) {
            val document = decode(dimensions)
            assertEquals(true, document.isRenderable, dimensions)
            assertEquals(Size(24f, 16f), document.defaultSizePx, dimensions)
        }
        for (dimensions in listOf("width='0%'", "height='0em'", "width='0e2px'")) {
            val document = decode(dimensions)
            assertEquals(false, document.isRenderable, dimensions)
            assertEquals(Size.Zero, document.defaultSizePx, dimensions)
        }
    }

    @Test
    fun fontVariationSettingsReflectAxesAddedAfterAnEmptyRead() {
        val settings = CSSFontVariationSettings()
        assertEquals("", settings.toString())
        settings.addSetting("wght", 600f)
        assertEquals("'wght' 600", settings.toString())
    }

    @Test
    fun switchKeepsConditionsTransformsAndStyleInAnyAttributeOrder() {
        val bitmap =
            render(
                """
                <g transform="translate(10 0)" fill="red">
                    <switch>
                        <rect width="100" requiredExtensions="unsupported" height="100"/>
                        <rect style="fill:blue" width="20" height="20" transform="translate(20 0)"/>
                    </switch>
                </g>
                """,
            )
        assertEquals(Color.TRANSPARENT, bitmap.getPixel(15, 10))
        assertEquals(Color.BLUE, bitmap.getPixel(35, 10))
        assertEquals(Color.TRANSPARENT, bitmap.getPixel(55, 10))
    }

    @Test
    fun pointListsKeepCoordinatePairsAcrossBufferGrowth() {
        fun parse(points: String): FloatArray {
            val xml =
                """<svg xmlns="http://www.w3.org/2000/svg"><polyline points="$points"/></svg>"""
            val doc = SVGParserImpl(false, null).parseStream(xml.byteInputStream())
            return (doc.rootElement!!.children.single() as PolyLine).points
        }

        assertContentEquals(floatArrayOf(), parse(""))
        assertContentEquals(floatArrayOf(-1f, 2f, 3.5f, 4f), parse("-1,2 3.5,4"))
        for (count in listOf(4, 5, 16, 17, 1025)) {
            val expected = FloatArray(count * 2) { it.toFloat() }
            assertContentEquals(expected, parse(expected.joinToString(" ")))
        }
        assertFailsWith<SVGParseException> { parse("1,2 3") }
        assertFailsWith<SVGParseException> { parse("1,2 invalid") }
    }

    @Test
    fun nestedViewportsKeepPercentageLengthsLocal() {
        val bitmap =
            render(
                """
                <svg x="10" width="40" height="40" viewBox="0 0 20 20">
                    <rect width="50%" height="100%" fill="red"/>
                </svg>
                <svg x="50" width="40" height="40">
                    <rect width="50%" height="100%" fill="blue"/>
                </svg>
                <rect y="50%" width="50%" height="50%" fill="lime"/>
                """,
            )
        assertEquals(Color.RED, bitmap.getPixel(25, 20))
        assertEquals(Color.TRANSPARENT, bitmap.getPixel(35, 20))
        assertEquals(Color.BLUE, bitmap.getPixel(65, 20))
        assertEquals(Color.TRANSPARENT, bitmap.getPixel(75, 20))
        assertEquals(Color.GREEN, bitmap.getPixel(45, 75))
        assertEquals(Color.TRANSPARENT, bitmap.getPixel(55, 75))
    }

    @Test
    fun nestedFontFeaturesDoNotLeakToSiblings() {
        val svg =
            """
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100">
                <g style="font-kerning:normal">
                    <text y="20">A<tspan style="font-kerning:none">B</tspan><tspan>C</tspan></text>
                    <text y="40">D</text>
                </g>
            </svg>
            """
        val kerning = mutableMapOf<String, Boolean>()
        val canvas =
            object : Canvas(Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)) {
                override fun drawText(text: String, x: Float, y: Float, paint: Paint) {
                    kerning[text] = "'kern' 1" in paint.fontFeatureSettings.orEmpty()
                }
            }
        AndroidSvgDecoder.decode(svg.toByteArray()).renderToCanvas(canvas, 100f, 100f)
        assertEquals(mapOf("A" to true, "B" to false, "C" to true, "D" to true), kerning)
    }

    @Test
    fun rootPaintAndCanvasStateSurviveRepeatedDraws() {
        val svg =
            """
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 40 20" fill="blue">
                <g fill="red"><rect width="20" height="20"/></g>
                <rect x="20" width="20" height="20"/>
            </svg>
            """
        val document = AndroidSvgDecoder.decode(svg.toByteArray())
        val bitmap = Bitmap.createBitmap(40, 20, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val initialDepth = canvas.saveCount
        repeat(2) {
            bitmap.eraseColor(Color.TRANSPARENT)
            document.renderToCanvas(canvas, 40f, 20f)
            assertEquals(initialDepth, canvas.saveCount)
            assertEquals(Color.RED, bitmap.getPixel(10, 10))
            assertEquals(Color.BLUE, bitmap.getPixel(30, 10))
        }
    }

    @Test
    fun shapesKeepInheritedAndExplicitPaintWhenGeometryComesFirst() {
        val bitmap =
            render(
                """
                <style>.accent { fill: lime; }</style>
                <g fill="blue">
                    <path id="p" d="M0 0h20v20H0z"/>
                    <rect x="20" width="20" height="20" fill="red"/>
                    <circle cx="50" cy="10" r="10" class="accent"/>
                    <polygon points="60,0 80,0 80,20 60,20" style="fill: yellow"/>
                </g>
                """,
            )
        assertEquals(Color.BLUE, bitmap.getPixel(10, 10))
        assertEquals(Color.RED, bitmap.getPixel(30, 10))
        assertEquals(Color.GREEN, bitmap.getPixel(50, 10))
        assertEquals(Color.YELLOW, bitmap.getPixel(70, 10))
    }

    @Test
    fun lengthSuffixesPreserveUnitsAndScientificNotation() {
        assertEquals(LengthUnit.PX, parseLength("1").unit)
        assertEquals(125f, parseLength("1.25e2").value)
        assertEquals(LengthUnit.PERCENT, parseLength("5%").unit)
        assertEquals(LengthUnit.CM, parseLength("2CM").unit)
        assertFailsWith<SVGParseException> { parseLength("12zz") }
    }

    @Test
    fun circularClipsIgnoreOnlyTheRecursiveReference() {
        for (definition in
            listOf(
                """
                <clipPath id="a" clip-path="url(#a)">
                    <rect width="40" height="100"/>
                </clipPath>
                """,
                """
                <clipPath id="a" clip-path="url(#b)">
                    <rect width="80" height="100"/>
                </clipPath>
                <clipPath id="b" clip-path="url(#a)">
                    <rect width="40" height="100"/>
                </clipPath>
                """,
                """
                <clipPath id="a">
                    <rect width="40" height="100" clip-path="url(#a)"/>
                </clipPath>
                """,
            )) {
            val bitmap =
                render(
                    """
                    $definition
                    <rect width="100" height="50" clip-path="url(#a)"/>
                    <rect y="50" width="100" height="50" clip-path="url(#a)"/>
                    """,
                )
            for (y in listOf(25, 75)) {
                assertEquals(Color.BLACK, bitmap.getPixel(20, y), definition)
                assertEquals(Color.TRANSPARENT, bitmap.getPixel(60, y), definition)
            }
        }
    }

    @Test
    fun closePathKeepsTheValidPrefixAndRequiresAnExplicitNextCommand() {
        for (suffix in listOf("z10 10", "z-5", "z#", "Z10", "z,")) {
            val bitmap = render("""<path d="M10 10h30v30$suffix"/>""")
            assertEquals(Color.BLACK, bitmap.getPixel(30, 20), suffix)
        }

        val valid = render("""<path d="M10 10 40 10 40 40z m50 0 30 0 0 30z"/>""")
        assertEquals(Color.BLACK, valid.getPixel(30, 20))
        assertEquals(Color.BLACK, valid.getPixel(80, 20))
    }

    @Test
    fun circularUsesAreSkippedWithoutHidingSiblingsOrValidInstances() {
        val bitmap =
            render(
                """
                <use id="self" href="#self"/>
                <use id="a" href="#b"/><use id="b" href="#a"/>
                <g id="group">
                    <use href="#group" x="25"/>
                    <rect width="20" height="20"/>
                </g>
                <use href="#group" x="50"/>
                """,
            )
        assertEquals(Color.BLACK, bitmap.getPixel(10, 10))
        assertEquals(Color.TRANSPARENT, bitmap.getPixel(35, 10))
        assertEquals(Color.BLACK, bitmap.getPixel(60, 10))
        assertEquals(Color.TRANSPARENT, bitmap.getPixel(85, 10))
    }

    @Test
    fun indirectGradientCycleKeepsInheritedStopsAndSiblings() {
        for (type in listOf("linearGradient", "radialGradient")) {
            val bitmap =
                render(
                    """
                <defs>
                    <$type id="a" href="#b"/>
                    <$type id="b" href="#c"/>
                    <$type id="c" href="#b"><stop offset="0" stop-color="red"/></$type>
                </defs>
                <rect width="50" height="100" fill="url(#a)"/>
                <rect x="50" width="50" height="100" fill="blue"/>
                """,
                )
            assertEquals(Color.RED, bitmap.getPixel(25, 50), type)
            assertEquals(Color.BLUE, bitmap.getPixel(75, 50), type)
        }
    }

    @Test
    fun indirectPatternCycleKeepsInheritedTileAndSiblings() {
        val bitmap =
            render(
                """
            <defs>
                <pattern id="a" href="#b" patternUnits="userSpaceOnUse"/>
                <pattern id="b" href="#c" width="20" height="20"/>
                <pattern id="c" href="#b"><rect width="10" height="20" fill="red"/></pattern>
            </defs>
            <rect width="50" height="100" fill="url(#a)"/>
            <rect x="50" width="50" height="100" fill="blue"/>
            """,
            )
        assertEquals(Color.RED, bitmap.getPixel(25, 50))
        assertEquals(Color.TRANSPARENT, bitmap.getPixel(35, 50))
        assertEquals(Color.BLUE, bitmap.getPixel(75, 50))
    }

    @Test
    fun inheritedPatternUnitsApplyOnFirstDrawAndAfterResize() {
        val body =
            """
            <defs>
                <pattern id="tile" href="#middle" width="20"/>
                <pattern id="middle" href="#base" height="20"/>
                <pattern id="base" patternUnits="userSpaceOnUse" width="40" height="40">
                    <rect width="10" height="20" fill="red"/>
                </pattern>
            </defs>
            <rect width="100" height="100" fill="url(#tile)"/>
            """
        val bitmap = render(body)
        assertEquals(Color.RED, bitmap.getPixel(25, 25))
        assertEquals(Color.TRANSPARENT, bitmap.getPixel(35, 25))
        val svg = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100">$body</svg>"""
        assertResizesMatchFreshDocument(svg.toByteArray())
    }

    @Test
    fun inheritedPatternStopsWhenTileWidthCannotAdvanceX() {
        checkPatternProgress(x = 8388608, y = 0, width = 0.25f, height = 16f)
    }

    @Test
    fun inheritedPatternStopsWhenYCanNoLongerAdvance() {
        // The first few rows advance until the Float spacing doubles at 2^23.
        val bitmap = checkPatternProgress(x = 0, y = 8388606, width = 16f, height = 0.5f)
        assertEquals(255, Color.red(bitmap.getPixel(4, 4)))
    }

    private fun checkPatternProgress(x: Int, y: Int, width: Float, height: Float): Bitmap {
        val svg =
            """
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="$x $y 16 16">
                <defs>
                    <pattern id="base" patternUnits="userSpaceOnUse" width="$width" height="$height">
                        <rect width="$width" height="$height" fill="red"/>
                    </pattern>
                    <pattern id="tile" href="#base"/>
                </defs>
                <rect x="$x" y="$y" width="8" height="8" fill="url(#tile)" fill-opacity="0.5"/>
                <rect x="${x + 8}" y="${y + 8}" width="8" height="8" fill="blue"/>
            </svg>
            """
        val bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        val canvas =
            object : Canvas(bitmap) {
                private var translations = 0

                override fun translate(dx: Float, dy: Float) {
                    // Bound the test even if a regression repeats the same tile forever.
                    check(++translations <= 64) { "Pattern stuck at ($dx, $dy)" }
                    super.translate(dx, dy)
                }
            }
        AndroidSvgDecoder.decode(svg.toByteArray()).renderToCanvas(canvas, 64f, 64f)
        assertEquals(Color.BLUE, bitmap.getPixel(48, 48))
        return bitmap
    }

    @Test
    fun radialGradientDefaultsEachMissingFocusCoordinateToItsCenter() {
        fun gradient(focus: String) =
            render(
                """
                <defs>
                    <radialGradient id="g" cx="25%" cy="35%" r="50%" $focus>
                        <stop offset="0" stop-color="red"/>
                        <stop offset="1" stop-color="blue"/>
                    </radialGradient>
                </defs>
                <rect width="100" height="100" fill="url(#g)"/>
                """,
            )

        val explicit = gradient("""fx="25%" fy="35%" """)
        for (focus in listOf("", "fx='25%'", "fy='35%'")) {
            assertEquals(true, explicit.sameAs(gradient(focus)), focus)
        }
    }

    @Test
    fun gradientStopsResolveCurrentColorFromTheirOwnStyles() {
        val bitmap =
            render(
                """
                <linearGradient id="g" color="blue">
                    <stop offset="0.4" stop-color="currentColor"/>
                    <stop offset="0.6" color="lime" stop-color="currentColor"/>
                </linearGradient>
                <rect width="100" height="100" color="red" fill="url(#g)"/>
                """,
            )
        assertEquals(Color.BLUE, bitmap.getPixel(10, 50))
        assertEquals(Color.GREEN, bitmap.getPixel(90, 50))
    }

    @Test
    fun tinyNumbersWithLongSignificandsKeepTheirValue() {
        for (number in
            listOf(
                "97400620001784675E-58",
                "97400620001784675E-59",
                "123456789012345e-59",
                "1234567890123456789e-63",
            )) {
            assertEquals(
                number.toFloat(),
                NumberParser().parseNumber(number, 0, number.length),
                number,
            )
        }
    }

    @Test
    fun invalidClipChildrenDoNotLeakStyles() {
        for (invalid in
            listOf(
                """<line x2="9" y2="9"/>""",
                """<image width="5" height="5"/>""",
                "<g/>",
                """<use href="#group" fill="red"/>""",
            )) {
            val bitmap =
                render(
                    """
                    <defs><g id="group"/></defs>
                    <clipPath id="c">
                        $invalid
                        <rect width="40" height="40"/>
                    </clipPath>
                    <g fill="blue">
                        <rect width="50" height="50" clip-path="url(#c)"/>
                        <rect x="50" y="50" width="50" height="50"/>
                    </g>
                    <rect x="50" width="50" height="50"/>
                    """,
                )
            assertEquals(Color.BLUE, bitmap.getPixel(20, 20), invalid)
            assertEquals(Color.TRANSPARENT, bitmap.getPixel(45, 45), invalid)
            assertEquals(Color.BLUE, bitmap.getPixel(75, 75), invalid)
            assertEquals(Color.BLACK, bitmap.getPixel(75, 25), invalid)
        }
    }

    @Test
    fun clipPathSkipsNestedUseButKeepsDirectUse() {
        val bitmap =
            render(
                """
                <defs>
                    <rect id="left" width="30" height="50"/>
                    <rect id="right" x="50" width="30" height="50"/>
                    <use id="nested" href="#right"/>
                </defs>
                <clipPath id="c">
                    <use id="self" href="#self"/>
                    <use href="#nested"/>
                    <use href="#left"/>
                </clipPath>
                <rect width="100" height="100" clip-path="url(#c)"/>
                """,
            )
        assertEquals(Color.BLACK, bitmap.getPixel(10, 10))
        assertEquals(Color.TRANSPARENT, bitmap.getPixel(60, 10))
    }

    private fun render(body: String): Bitmap {
        val svg = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100">$body</svg>"""
        val bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
        AndroidSvgDecoder.decode(svg.toByteArray()).renderToCanvas(Canvas(bitmap), 100f, 100f)
        return bitmap
    }
}
