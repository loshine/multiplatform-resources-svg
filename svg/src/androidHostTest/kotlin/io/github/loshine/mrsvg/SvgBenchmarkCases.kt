package io.github.loshine.mrsvg

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGParserImpl
import io.github.loshine.mrsvg.internal.androidsvg.utils.Style
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream

internal class SvgBenchmarkCases(
    private val runner: BenchmarkRunner,
    private val batchScale: Int = 1,
) {
    @Volatile private var sink: Any? = null

    fun run(
        context: Context,
        example: ByteArray,
        afterDraws: ((String, ByteArray) -> Unit)? = null,
    ) {
        measure("control", 50_000) { this }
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

        val fixed =
            """<svg xmlns="http://www.w3.org/2000/svg" width="1in" viewBox="0 0 2 1"><rect width="2" height="1" fill="red"/></svg>"""
                .toByteArray()
        measure("decode-fixed", 100) { AndroidSvgDecoder.decode(fixed) }
        render(
            "draw-filter",
            svg(
                """
            <defs><filter id="f">
                <feOffset in="SourceGraphic" dx="10" dy="10" result="offset"/>
                <feOffset in="offset" dx="10" result="right"/>
                <feOffset in="offset" dy="10" result="bottom"/>
                <feMerge><feMergeNode in="right"/><feMergeNode in="bottom"/><feMergeNode in="offset"/></feMerge>
            </filter></defs>
            <rect x="20" y="20" width="80" height="80" fill="red" filter="url(#f)"/>
        """,
            ),
            15,
        )
        PainterBenchmark(context, runner).run()
        afterDraws?.invoke("simple", paths)
        afterDraws?.invoke("curves", curvedPaths)
    }

    private fun svg(body: String) =
        """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 160 160">$body</svg>"""
            .toByteArray()

    private fun render(name: String, bytes: ByteArray, count: Int = 50) {
        val document = AndroidSvgDecoder.decode(bytes)
        val canvas = verifiedCanvas(name, document)
        measure(name, count) { document.renderToCanvas(canvas, 64f, 64f) }
    }

    private fun resize(name: String, bytes: ByteArray, count: Int) {
        val document = AndroidSvgDecoder.decode(bytes)
        val canvas = verifiedCanvas(name, document, resize = true)
        var small = false
        measure(name, count) {
            small = !small
            if (small) document.renderToCanvas(canvas, 32f, 48f)
            else document.renderToCanvas(canvas, 64f, 64f)
        }
    }

    private fun verifiedCanvas(
        name: String,
        document: SvgDocument,
        resize: Boolean = false,
    ): Canvas {
        val bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val pixels = IntArray(64 * 64)
        fun verify(label: String, width: Int, height: Int) {
            document.renderToCanvas(canvas, width.toFloat(), height.toFloat())
            bitmap.getPixels(pixels, 0, 64, 0, 0, 64, 64)
            val visible = pixels.count { it ushr 24 > 0 }
            check(visible > 0) { "Empty output for $label" }
            runner.emit("PIXELS $label $visible ${pixels.contentHashCode()}")
            bitmap.eraseColor(0)
        }
        verify(name, 64, 64)
        if (resize) {
            verify("$name-32", 32, 48)
            verify("$name-64", 64, 64)
        }
        return canvas
    }

    private fun measure(name: String, batch: Int, operation: () -> Any) {
        val count = batch * batchScale
        runner.measure(name, count) {
            start()
            repeat(count) { sink = operation() }
            stop()
        }
    }
}
