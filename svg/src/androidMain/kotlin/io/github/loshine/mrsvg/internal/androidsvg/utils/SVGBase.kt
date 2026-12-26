/*
   Copyright 2013-2020 Paul LeBeau, Cave Rock Software Ltd.

   Licensed under the Apache License, Version 2.0 (the "License");
   you may not use this file except in compliance with the License.
   You may obtain a copy of the License at

       http://www.apache.org/licenses/LICENSE-2.0

   Unless required by applicable law or agreed to in writing, software
   distributed under the License is distributed on an "AS IS" BASIS,
   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
   See the License for the specific language governing permissions and
   limitations under the License.
*/
package io.github.loshine.mrsvg.internal.androidsvg.utils

import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.RectF
import androidx.annotation.IntDef
import androidx.annotation.StringDef
import io.github.loshine.mrsvg.internal.androidsvg.PreserveAspectRatio
import io.github.loshine.mrsvg.internal.androidsvg.RenderOptions
import io.github.loshine.mrsvg.internal.androidsvg.SVGExternalFileResolver
import io.github.loshine.mrsvg.internal.androidsvg.SVGParseException
import io.github.loshine.mrsvg.internal.androidsvg.utils.CSSParser.Ruleset
import java.lang.ref.WeakReference
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * The parsed document behind [io.github.loshine.mrsvg.internal.androidsvg.SVG].
 *
 * @property externalFileResolver the resolver in effect when this SVG was parsed. It will continue
 *   to be used by this instance, for example when parsing additional CSS.
 */
internal class SVGBase(val externalFileResolver: SVGExternalFileResolver?) {
    /** Null if the document contains no element that we support. */
    var rootElement: Svg? = null

    // Metadata
    var title = ""
    var desc = ""

    /** DPI to use for rendering */
    var renderDPI = 96f

    val cssRules = Ruleset()

    /** Cache of [getElementById], including the ids that were not found. */
    private val idToElementMap = HashMap<String, SvgElementBase?>()

    /** The names are the ones used in SVG, except for [Unit.PERCENT]. */
    @IntDef(Unit.PX, Unit.EM, Unit.EX, Unit.IN, Unit.CM, Unit.MM, Unit.PT, Unit.PC, Unit.PERCENT)
    @Retention(AnnotationRetention.SOURCE)
    annotation class Unit {
        companion object {
            const val PX = 0
            const val EM = 1
            const val EX = 2
            const val IN = 3
            const val CM = 4
            const val MM = 5
            const val PT = 6
            const val PC = 7
            const val PERCENT = 8

            @Unit
            fun fromString(value: String): Int? =
                when (value) {
                    "px" -> PX
                    "em" -> EM
                    "ex" -> EX
                    "in" -> IN
                    "cm" -> CM
                    "mm" -> MM
                    "pt" -> PT
                    "pc" -> PC
                    else -> null
                }
        }
    }

    @StringDef(GradientSpread.PAD, GradientSpread.REFLECT, GradientSpread.REPEAT)
    @Retention(AnnotationRetention.SOURCE)
    annotation class GradientSpread {
        companion object {
            const val PAD = "pad"
            const val REFLECT = "reflect"
            const val REPEAT = "repeat"

            @GradientSpread
            fun fromString(value: String): String? =
                when (value) {
                    PAD,
                    REFLECT,
                    REPEAT -> value
                    else -> null
                }
        }
    }

    fun renderToCanvas(canvas: Canvas, renderOptions: RenderOptions) {
        if (renderOptions.viewPort == null) {
            renderOptions.viewPort(0f, 0f, canvas.width.toFloat(), canvas.height.toFloat())
        }
        SVGAndroidRenderer(canvas, this).renderDocument(renderOptions)
    }

    // ===============================================================================
    // Other document utility API functions

    private val requiredRoot: Svg
        get() = requireNotNull(rootElement) { "SVG document is empty" }

    val documentTitle: String
        get() = requiredRoot.let { title }

    val documentDescription: String
        get() = requiredRoot.let { desc }

    val documentViewBox: RectF?
        get() = requiredRoot.viewBox?.toRectF()

    var documentPreserveAspectRatio: PreserveAspectRatio?
        get() = requiredRoot.preserveAspectRatio
        set(value) {
            requiredRoot.preserveAspectRatio = value
        }

    fun normalizeToViewport(dimensions: Box) {
        val root = requiredRoot
        if (root.viewBox == null) root.viewBox = dimensions
        root.width = Length.PERCENT_100
        root.height = Length.PERCENT_100
    }

    /** The size in pixels, or null if it is missing, zero, or relative to something unknown. */
    val documentDimensions: Box?
        get() {
            val root = requiredRoot
            val width = root.width?.takeIf { it.isAbsolute } ?: return null
            val widthPx = width.floatValue(renderDPI)

            val height = root.height
            val viewBox = root.viewBox
            val heightPx =
                when {
                    height != null ->
                        if (height.isAbsolute) height.floatValue(renderDPI) else return null
                    // height is not specified. SVG spec says this is okay. If there is a viewBox,
                    // we use that to calculate the height. Otherwise we set height equal to width.
                    viewBox != null -> widthPx * viewBox.height / viewBox.width
                    else -> widthPx
                }
            return Box(0f, 0f, widthPx, heightPx)
        }

    private val Length.isAbsolute: Boolean
        get() = !isZero && unit != Unit.PERCENT && unit != Unit.EM && unit != Unit.EX

    // ===============================================================================
    // Looking up elements

    fun resolveIRI(iri: String?): SvgElementBase? {
        val reference = cssQuotedString(iri ?: return null)
        return if (reference.length > 1 && reference.startsWith("#")) {
            getElementById(reference.substring(1))
        } else {
            null
        }
    }

    private fun cssQuotedString(str: String): String {
        val unquoted =
            when {
                // Remove quotes and replace escaped double-quote
                str.startsWith("\"") && str.endsWith("\"") ->
                    str.substring(1, str.length - 1).replace("\\\"", "\"")
                // Remove quotes and replace escaped single-quote
                str.startsWith("'") && str.endsWith("'") ->
                    str.substring(1, str.length - 1).replace("\\'", "'")
                else -> str
            }
        // Remove escaped newline. Replace escape seq representing newline
        return unquoted.replace("\\\n", "").replace("\\A", "\n")
    }

    fun getElementById(id: String): SvgElementBase? {
        if (id.isEmpty()) return null
        if (id !in idToElementMap) {
            idToElementMap[id] = rootElement?.let { findElementById(it, id) }
        }
        return idToElementMap[id]
    }

    private fun findElementById(elem: SvgElementBase, id: String): SvgElementBase? {
        if (elem.id == id) return elem
        return elem.children.firstNotNullOfOrNull { child ->
            if (child is SvgElementBase) findElementById(child, id) else null
        }
    }

    // ===============================================================================
    // Object sub-types used in the SVG object tree

    data class Box(var minX: Float, var minY: Float, var width: Float, var height: Float) {
        val maxX: Float
            get() = minX + width

        val maxY: Float
            get() = minY + height

        fun toRectF() = RectF(minX, minY, maxX, maxY)

        /** Enlarges this box so that it contains [other]. */
        fun union(other: Box) = union(other.minX, other.minY, other.maxX, other.maxY)

        fun union(other: RectF) = union(other.left, other.top, other.right, other.bottom)

        private fun union(left: Float, top: Float, right: Float, bottom: Float) {
            val maxX = max(maxX, right)
            val maxY = max(maxY, bottom)
            minX = min(minX, left)
            minY = min(minY, top)
            width = maxX - minX
            height = maxY - minY
        }
    }

    /** What fill or stroke is */
    sealed interface SvgPaint

    /** A paint that doesn't depend on any other element */
    sealed interface SolidPaint : SvgPaint

    class Colour(val colour: Int) : SolidPaint {
        companion object {
            /** A common default value. */
            val BLACK = Colour(0xff000000.toInt())
            val TRANSPARENT = Colour(0)
        }
    }

    /** Special version of Colour that indicates use of 'currentColor' keyword */
    data object CurrentColor : SolidPaint

    class PaintReference(val href: String, val fallback: SvgPaint?) : SvgPaint

    class Length(val value: Float, @Unit val unit: Int = Unit.PX) {
        val isZero: Boolean
            get() = value == 0f

        val isNegative: Boolean
            get() = value < 0f

        /** Convert length to user units for a horizontally-related context. */
        fun floatValueX(renderer: SVGAndroidRenderer): Float =
            when (unit) {
                Unit.EM -> value * renderer.currentFontSize
                Unit.EX -> value * renderer.currentFontXHeight
                Unit.PERCENT -> percentOf(renderer) { it.width }
                else -> floatValue(renderer.dpi)
            }

        /** Convert length to user units for a vertically-related context. */
        fun floatValueY(renderer: SVGAndroidRenderer): Float =
            if (unit == Unit.PERCENT) percentOf(renderer) { it.height } else floatValueX(renderer)

        /**
         * Convert length to user units for a context that is not orientation specific. For example,
         * stroke width.
         */
        fun floatValue(renderer: SVGAndroidRenderer): Float =
            if (unit == Unit.PERCENT) {
                percentOf(renderer) {
                    val w = it.width
                    val h = it.height
                    // see spec section 7.10
                    if (w == h) w else (sqrt((w * w + h * h).toDouble()) / SQRT2).toFloat()
                }
            } else {
                floatValueX(renderer)
            }

        /**
         * Convert length to user units for a context that is not orientation specific. For
         * percentage values, use the given 'max' parameter to represent the 100% value.
         */
        fun floatValue(renderer: SVGAndroidRenderer, max: Float): Float =
            if (unit == Unit.PERCENT) value * max / 100f else floatValueX(renderer)

        /**
         * For situations (like calculating the initial viewport) when we can only rely on physical
         * real world units.
         */
        fun floatValue(dpi: Float): Float =
            when (unit) {
                Unit.IN -> value * dpi
                Unit.CM -> value * dpi / 2.54f
                Unit.MM -> value * dpi / 25.4f
                Unit.PT -> value * dpi / 72f
                Unit.PC -> value * dpi / 6f
                else -> value
            }

        private inline fun percentOf(renderer: SVGAndroidRenderer, size: (Box) -> Float): Float {
            // Undefined without a viewport - so just return value
            val viewPort = renderer.effectiveViewPortInUserUnits ?: return value
            return value * size(viewPort) / 100f
        }

        companion object {
            private const val SQRT2 = 1.414213562373095

            val ZERO = Length(0f)
            val PERCENT_100 = Length(100f, Unit.PERCENT)
        }
    }

    /** The lengths are zero for 'auto', and null if they are invalid. */
    class CSSClipRect(
        val top: Length?,
        val right: Length?,
        val bottom: Length?,
        val left: Length?,
    )

    // ===============================================================================
    // The objects in the SVG object tree
    // ===============================================================================

    /** Any object that can be part of the tree */
    sealed class SvgObject {
        var parent: SvgElementBase? = null
    }

    /** Any object in the tree that corresponds to an SVG element */
    sealed class SvgElementBase(val nodeName: String) : SvgObject() {
        var id: String? = null
        var spacePreserve: Boolean? = null

        /** style defined by explicit style attributes in the element (eg. fill="black") */
        var baseStyle: Style? = null

        /** style expressed in a 'style' attribute (eg. style="fill:black") */
        var style: Style? = null

        /** contents of the 'class' attribute */
        var classNames: List<String> = emptyList()

        open val children: List<SvgObject>
            get() = emptyList()

        /** Does nothing for elements whose possible child elements we are not interested in. */
        open fun addChild(elem: SvgObject) {}

        override fun toString(): String = nodeName
    }

    /** Any element that is drawn, or that can appear inside a <switch> element. */
    sealed class SvgElement(nodeName: String) : SvgElementBase(nodeName) {
        var boundingBox: Box? = null

        // Conditional attributes
        var requiredFeatures: Set<String>? = null
        var requiredExtensions: String? = null

        /** Always null for containers, whose attribute upstream ignores. */
        var systemLanguage: Set<String>? = null
        var requiredFormats: Set<String>? = null
        var requiredFonts: Set<String>? = null
    }

    sealed class SvgConditionalContainer(nodeName: String) : SvgElement(nodeName) {
        final override val children: List<SvgObject>
            field = mutableListOf<SvgObject>()

        override fun addChild(elem: SvgObject) {
            children.add(elem)
        }

        /** For elements that take the children of another one, if they don't have any. */
        fun inheritChildren(from: SvgConditionalContainer) {
            if (children.isEmpty()) children.addAll(from.children)
        }
    }

    interface HasTransform {
        var transform: Matrix?
    }

    sealed class SvgPreserveAspectRatioContainer(nodeName: String) :
        SvgConditionalContainer(nodeName) {
        var preserveAspectRatio: PreserveAspectRatio? = null
    }

    sealed class SvgViewBoxContainer(nodeName: String) : SvgPreserveAspectRatioContainer(nodeName) {
        var viewBox: Box? = null
    }

    class Svg : SvgViewBoxContainer("svg") {
        var x: Length? = null
        var y: Length? = null
        var width: Length? = null
        var height: Length? = null
    }

    /** An SVG element that can contain other elements. */
    open class Group(nodeName: String = "group") : SvgConditionalContainer(nodeName), HasTransform {
        override var transform: Matrix? = null
    }

    interface NotDirectlyRendered

    /**
     * A <defs> object contains objects that are not rendered directly, but are instead referenced
     * from other parts of the file.
     */
    class Defs : Group("defs"), NotDirectlyRendered

    /**
     * One of the element types that can cause graphics to be drawn onto the target canvas.
     * Specifically: 'circle', 'ellipse', 'line', 'path', 'polygon', 'polyline' and 'rect'.
     */
    sealed class GraphicsElement(nodeName: String) : SvgElement(nodeName), HasTransform {
        override var transform: Matrix? = null
    }

    /**
     * A linking element (we don't currently do anything with this. It is basically just treated
     * like a Group.
     */
    class A : Group("a") {
        var href: String? = null
    }

    class Use : Group("use") {
        var href: String? = null
        var x: Length? = null
        var y: Length? = null
        var width: Length? = null
        var height: Length? = null
    }

    class Path : GraphicsElement("path") {
        var d: PathDefinition? = null
        var drawPath: WeakReference<android.graphics.Path>? = null
        var pathLength: Float? = null
    }

    class Rect : GraphicsElement("rect") {
        var x: Length? = null
        var y: Length? = null
        var width: Length? = null
        var height: Length? = null
        var rx: Length? = null
        var ry: Length? = null
    }

    class Circle : GraphicsElement("circle") {
        var cx: Length? = null
        var cy: Length? = null
        var r: Length? = null
    }

    class Ellipse : GraphicsElement("ellipse") {
        var cx: Length? = null
        var cy: Length? = null
        var rx: Length? = null
        var ry: Length? = null
    }

    class Line : GraphicsElement("line") {
        var x1: Length? = null
        var y1: Length? = null
        var x2: Length? = null
        var y2: Length? = null
    }

    open class PolyLine(nodeName: String = "polyline") : GraphicsElement(nodeName) {
        /** x and y coordinates by turns */
        var points = floatArrayOf()
    }

    class Polygon : PolyLine("polygon")

    /** An element inside of a <text>. */
    interface TextChild {
        var textRoot: Text
    }

    sealed class TextContainer(nodeName: String) : SvgConditionalContainer(nodeName) {
        override fun addChild(elem: SvgObject) {
            if (elem !is TextChild && elem !is TextSequence) {
                throw SVGParseException("Text content elements cannot contain $elem elements.")
            }
            super.addChild(elem)
        }
    }

    sealed class TextPositionedContainer(nodeName: String) : TextContainer(nodeName) {
        var x: List<Length>? = null
        var y: List<Length>? = null
        var dx: List<Length>? = null
        var dy: List<Length>? = null
    }

    class Text : TextPositionedContainer("text"), HasTransform {
        override var transform: Matrix? = null
    }

    class TSpan : TextPositionedContainer("tspan"), TextChild {
        override lateinit var textRoot: Text
    }

    /** @property text null for a reference to an entity that isn't defined */
    class TextSequence(var text: String?) : SvgObject()

    class TRef : TextContainer("tref"), TextChild {
        override lateinit var textRoot: Text
        var href: String? = null
    }

    class TextPath : TextContainer("textPath"), TextChild {
        override lateinit var textRoot: Text
        var href: String? = null
        var startOffset: Length? = null
    }

    class Switch : Group("switch")

    class Symbol : SvgViewBoxContainer("symbol"), NotDirectlyRendered

    class Marker : SvgViewBoxContainer("marker"), NotDirectlyRendered {
        var markerUnitsAreUser = false
        var refX: Length? = null
        var refY: Length? = null
        var markerWidth: Length? = null
        var markerHeight: Length? = null

        /** NaN is 'auto'. */
        var orient: Float? = null
    }

    sealed class GradientElement(nodeName: String) : SvgElementBase(nodeName) {
        final override val children: List<SvgObject>
            field = mutableListOf<SvgObject>()

        var gradientUnitsAreUser: Boolean? = null
        var gradientTransform: Matrix? = null
        @field:GradientSpread var spreadMethod: String? = null
        var href: String? = null

        override fun addChild(elem: SvgObject) {
            if (elem !is Stop) {
                throw SVGParseException("Gradient elements cannot contain $elem elements.")
            }
            children.add(elem)
        }

        /** For gradients that take the stops of another one, if they don't have any. */
        fun inheritChildren(from: GradientElement) {
            if (children.isEmpty()) children.addAll(from.children)
        }
    }

    class Stop : SvgElementBase("stop") {
        var offset: Float? = null
    }

    class SvgLinearGradient : GradientElement("linearGradient") {
        var x1: Length? = null
        var y1: Length? = null
        var x2: Length? = null
        var y2: Length? = null
    }

    class SvgRadialGradient : GradientElement("radialGradient") {
        var cx: Length? = null
        var cy: Length? = null
        var r: Length? = null
        var fx: Length? = null
        var fy: Length? = null
        var fr: Length? = null
    }

    class ClipPath : Group("clipPath"), NotDirectlyRendered {
        var clipPathUnitsAreUser: Boolean? = null
    }

    class Pattern : SvgViewBoxContainer("pattern"), NotDirectlyRendered {
        var patternUnitsAreUser: Boolean? = null
        var patternContentUnitsAreUser: Boolean? = null
        var patternTransform: Matrix? = null
        var x: Length? = null
        var y: Length? = null
        var width: Length? = null
        var height: Length? = null
        var href: String? = null
    }

    class Image : SvgPreserveAspectRatioContainer("image"), HasTransform {
        override var transform: Matrix? = null
        var href: String? = null
        var x: Length? = null
        var y: Length? = null
        var width: Length? = null
        var height: Length? = null
    }

    class View : SvgViewBoxContainer("view"), NotDirectlyRendered

    class Mask : SvgConditionalContainer("mask"), NotDirectlyRendered {
        var maskUnitsAreUser: Boolean? = null
        var maskContentUnitsAreUser: Boolean? = null
        var x: Length? = null
        var y: Length? = null
        var width: Length? = null
        var height: Length? = null
    }

    /** The colour is in [baseStyle]. */
    class SolidColor : SvgElementBase("solidColor")

    // ===============================================================================
    // Path definition

    interface PathInterface {
        fun moveTo(x: Float, y: Float)

        fun lineTo(x: Float, y: Float)

        fun cubicTo(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float)

        fun quadTo(x1: Float, y1: Float, x2: Float, y2: Float)

        fun arcTo(
            rx: Float,
            ry: Float,
            xAxisRotation: Float,
            largeArcFlag: Boolean,
            sweepFlag: Boolean,
            x: Float,
            y: Float,
        )

        fun close()
    }

    class PathDefinition : PathInterface {
        private var commands = ByteArray(8)
        private var commandsLength = 0
        private var coords = FloatArray(16)
        private var coordsLength = 0

        val isEmpty: Boolean
            get() = commandsLength == 0

        private fun addCommand(command: Int, numCoords: Int) {
            if (commandsLength == commands.size) commands = commands.copyOf(commands.size * 2)
            commands[commandsLength++] = command.toByte()
            if (coordsLength + numCoords > coords.size) coords = coords.copyOf(coords.size * 2)
        }

        private fun addPoint(x: Float, y: Float) {
            coords[coordsLength++] = x
            coords[coordsLength++] = y
        }

        override fun moveTo(x: Float, y: Float) {
            addCommand(MOVETO, 2)
            addPoint(x, y)
        }

        override fun lineTo(x: Float, y: Float) {
            addCommand(LINETO, 2)
            addPoint(x, y)
        }

        override fun cubicTo(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) {
            addCommand(CUBICTO, 6)
            addPoint(x1, y1)
            addPoint(x2, y2)
            addPoint(x3, y3)
        }

        override fun quadTo(x1: Float, y1: Float, x2: Float, y2: Float) {
            addCommand(QUADTO, 4)
            addPoint(x1, y1)
            addPoint(x2, y2)
        }

        override fun arcTo(
            rx: Float,
            ry: Float,
            xAxisRotation: Float,
            largeArcFlag: Boolean,
            sweepFlag: Boolean,
            x: Float,
            y: Float,
        ) {
            val flags = (if (largeArcFlag) LARGE_ARC else 0) or (if (sweepFlag) SWEEP else 0)
            addCommand(ARCTO or flags, 5)
            addPoint(rx, ry)
            coords[coordsLength++] = xAxisRotation
            addPoint(x, y)
        }

        override fun close() = addCommand(CLOSE, 0)

        fun enumeratePath(handler: PathInterface) {
            val coords = coords
            var pos = 0
            for (i in 0..<commandsLength) {
                when (val command = commands[i].toInt()) {
                    MOVETO -> handler.moveTo(coords[pos++], coords[pos++])
                    LINETO -> handler.lineTo(coords[pos++], coords[pos++])
                    CUBICTO ->
                        handler.cubicTo(
                            coords[pos++],
                            coords[pos++],
                            coords[pos++],
                            coords[pos++],
                            coords[pos++],
                            coords[pos++],
                        )
                    QUADTO ->
                        handler.quadTo(coords[pos++], coords[pos++], coords[pos++], coords[pos++])
                    CLOSE -> handler.close()
                    else ->
                        handler.arcTo(
                            rx = coords[pos++],
                            ry = coords[pos++],
                            xAxisRotation = coords[pos++],
                            largeArcFlag = (command and LARGE_ARC) != 0,
                            sweepFlag = (command and SWEEP) != 0,
                            x = coords[pos++],
                            y = coords[pos++],
                        )
                }
            }
        }

        private companion object {
            const val MOVETO = 0
            const val LINETO = 1
            const val CUBICTO = 2
            const val QUADTO = 3
            const val ARCTO = 4 // 4-7, with the flags
            const val CLOSE = 8

            const val LARGE_ARC = 2
            const val SWEEP = 1
        }
    }
}
