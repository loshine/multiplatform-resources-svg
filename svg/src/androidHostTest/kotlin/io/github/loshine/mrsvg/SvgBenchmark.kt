package io.github.loshine.mrsvg

import android.graphics.Bitmap
import android.graphics.Canvas
import com.sun.management.ThreadMXBean
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGParserImpl
import io.github.loshine.mrsvg.internal.androidsvg.utils.Style
import java.io.ByteArrayOutputStream
import java.io.File
import java.lang.management.ManagementFactory
import java.util.Locale
import java.util.zip.GZIPOutputStream
import kotlin.test.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Run with `./gradlew :svg:testAndroidHostTest --rerun -PsvgBenchmark`. Compare medians on the same
 * host and JDK. B/op covers only the calling JVM thread. Painter cases also report bitmap
 * allocation sizes separately, outside the timed batches. Timings are diagnostic and have no pass
 * threshold.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SvgBenchmark {
    @Volatile private var sink: Any? = null

    @Test
    fun allocationsAndTime() {
        val style = Style()
        measure("style", 50_000) { Style() }
        measure("reset", 50_000) {
            style.resetNonInheritingProperties(false)
            style
        }
        val lengths = arrayOf("123.456", "140", "16.75", "256.5")
        var index = 0
        measure("length", 50_000) { SVGParserImpl.parseLength(lengths[index++ % lengths.size]) }

        val path = """<path d="M10 10h30v30z"/>"""
        val rect = """<rect x="12.25" y="13.75" width="120" height="100"/>"""
        val rects = svg(rect.repeat(64))
        val paths = svg(path.repeat(64))
        val example =
            File("../composeApp/src/commonMain/composeResources/drawable/compose-multiplatform.svg")
                .readBytes()
        measure("decode-64-rects", 40) { AndroidSvgDecoder.decode(rects) }
        measure("decode-64-paths", 40) { AndroidSvgDecoder.decode(paths) }
        measure("decode-example", 100) { AndroidSvgDecoder.decode(example) }
        render("draw-path", svg(path))
        render("draw-example", example)
        render("draw-64-paths", paths, 5)
        render(
            "draw-text",
            svg(
                """<text x="5" y="50" font-size="30">AV<tspan style="font-kerning:none">AV</tspan>AV</text>""",
            ),
            10,
        )

        val triangle = svg("""<polygon points="0,0 100,0 0,100"/>""")
        val points = (0 until 1024).joinToString(" ") { "${it % 160},${it * 17 % 160}" }
        val polyline = svg("""<polyline points="$points"/>""")
        measure("decode-triangle", 100) { AndroidSvgDecoder.decode(triangle) }
        measure("decode-1024-points", 20) { AndroidSvgDecoder.decode(polyline) }
        render("draw-polyline", polyline, 2)

        val icon = svg(path)
        val compressed = ByteArrayOutputStream()
        GZIPOutputStream(compressed).use { it.write(icon) }
        val svgz = compressed.toByteArray()
        measure("decode-viewbox", 100) { AndroidSvgDecoder.decode(icon) }
        measure("decode-svgz", 50) { AndroidSvgDecoder.decode(svgz) }

        val transformed =
            (0 until 64).joinToString("") {
                val x = it % 8 * 20 + 10
                val y = it / 8 * 20 + 10
                """<path transform="translate($x $y) rotate($it)" d="M-5 -5h10v10z"/>"""
            }
        render("draw-transformed", svg("""<g transform="scale(0.95)">$transformed</g>"""), 5)
        render("draw-plain", svg("""<text y="40" font-size="24">Hello</text>"""), 20)
        render("draw-spaces", svg("""<text y="40" font-size="24">  A   B  </text>"""), 20)

        val gradient =
            """
            <svg xmlns="http://www.w3.org/2000/svg" width="100%" height="100%">
                <defs>
                    <linearGradient id="g">
                        <stop offset="0" stop-color="red"/>
                        <stop offset="1" stop-color="blue"/>
                    </linearGradient>
                </defs>
                <rect width="100%" height="100%" fill="url(#g)"/>
            </svg>
            """
                .toByteArray()
        render("draw-gradient", gradient, 20)
        resize("resize-gradient", gradient, 20)
        resize("resize-path", icon, 40)
        resize("resize-svgz", svgz, 40)
        resize("resize-example", example, 10)
        resize("resize-64-paths", paths, 6)

        // Exercise path conversion separately from simple triangles and from the first draw.
        val curves =
            (0 until 64).joinToString("") {
                val x = it % 8 * 20
                val y = it / 8 * 20
                """<path transform="translate($x $y)" d="M2 10C2 4 4 2 10 2S18 4 18 10A8 8 0 0 1 2 10ZM6 10Q10 15 14 10T6 10Z"/>"""
            }
        val curvedPaths = svg(curves)
        val firstCanvas = Canvas(Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888))
        measure("decode-draw-curves", 3) {
            AndroidSvgDecoder.decode(curvedPaths).renderToCanvas(firstCanvas, 64f, 64f)
        }
        render("draw-curves", curvedPaths, 5)
        resize("resize-curves", curvedPaths, 5)

        val allocations = ManagementFactory.getThreadMXBean() as ThreadMXBean
        PainterBenchmark(RuntimeEnvironment.getApplication()) {
                allocations.currentThreadAllocatedBytes
            }
            .run()
    }

    private fun svg(body: String) =
        """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 160 160">$body</svg>"""
            .toByteArray()

    private fun render(name: String, bytes: ByteArray, count: Int = 50) {
        val document = AndroidSvgDecoder.decode(bytes)
        val canvas = Canvas(Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888))
        measure(name, count) { document.renderToCanvas(canvas, 64f, 64f) }
    }

    /** Alternate logical viewports on one document. Each operation is one render. */
    private fun resize(name: String, bytes: ByteArray, count: Int) {
        val document = AndroidSvgDecoder.decode(bytes)
        val canvas = Canvas(Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888))
        var small = false
        measure(name, count) {
            small = !small
            if (small) document.renderToCanvas(canvas, 32f, 48f)
            else document.renderToCanvas(canvas, 64f, 64f)
        }
    }

    private fun measure(name: String, count: Int, operation: () -> Any) {
        val bean = ManagementFactory.getThreadMXBean() as ThreadMXBean
        check(bean.isThreadAllocatedMemoryEnabled)
        val bytes = LongArray(7)
        val nanos = LongArray(7)
        for (round in -4 until bytes.size) {
            val before = bean.currentThreadAllocatedBytes
            val start = System.nanoTime()
            repeat(count) { sink = operation() }
            val elapsed = System.nanoTime() - start
            val allocated = bean.currentThreadAllocatedBytes - before
            if (round >= 0) {
                bytes[round] = allocated
                nanos[round] = elapsed
            }
        }
        bytes.sort()
        nanos.sort()
        println(
            String.format(
                Locale.ROOT,
                "MRSVG %s %.1f B/op %.1f ns/op",
                name,
                bytes[bytes.size / 2].toDouble() / count,
                nanos[nanos.size / 2].toDouble() / count,
            ),
        )
    }
}
