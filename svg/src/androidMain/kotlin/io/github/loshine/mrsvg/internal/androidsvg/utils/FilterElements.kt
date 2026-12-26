package io.github.loshine.mrsvg.internal.androidsvg.utils

import android.graphics.Rect
import io.github.loshine.mrsvg.internal.androidsvg.PreserveAspectRatio
import io.github.loshine.mrsvg.internal.androidsvg.SVGParseException
import io.github.loshine.mrsvg.internal.androidsvg.utils.FilterEffects.Combiner
import io.github.loshine.mrsvg.internal.androidsvg.utils.FilterEffects.TransferFunction
import io.github.loshine.mrsvg.internal.androidsvg.utils.LightingEffect.LightType
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.Box
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.NotDirectlyRendered
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.SvgElementBase
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.SvgObject
import io.github.loshine.mrsvg.internal.androidsvg.utils.Style.ColorInterpolation
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import org.xml.sax.Attributes

/**
 * The <filter> element and its descendants. Not part of upstream AndroidSVG.
 *
 * Each filter primitive knows how to parse its attributes and how to produce its result. The pixel
 * operations are in FilterEffects. SVGAndroidRenderer connects the primitives to each other.
 */
internal object FilterElements {
    /**
     * Returns a new element for a tag that can appear inside a <filter>, or null if it isn't
     * supported.
     */
    fun create(tag: String): FilterElement? =
        when (tag) {
            "feBlend" -> FeBlend()
            "feColorMatrix" -> FeColorMatrix()
            "feComponentTransfer" -> FeComponentTransfer()
            "feComposite" -> FeComposite()
            "feDiffuseLighting" -> FeLighting(tag, isSpecular = false)
            "feDisplacementMap" -> FeDisplacementMap()
            "feDistantLight" -> LightSource(tag, LightType.DISTANT)
            "feFlood" -> FeFlood()
            "feFuncR" -> FeFunc(tag, channel = 0)
            "feFuncG" -> FeFunc(tag, channel = 1)
            "feFuncB" -> FeFunc(tag, channel = 2)
            "feFuncA" -> FeFunc(tag, channel = 3)
            "feGaussianBlur" -> FeGaussianBlur()
            "feImage" -> FeImage()
            "feMerge" -> FeMerge()
            "feMergeNode" -> FeMergeNode()
            "feMorphology" -> FeMorphology()
            "feOffset" -> FeOffset()
            "fePointLight" -> LightSource(tag, LightType.POINT)
            "feSpecularLighting" -> FeLighting(tag, isSpecular = true)
            "feSpotLight" -> LightSource(tag, LightType.SPOT)
            "feTurbulence" -> FeTurbulence()
            else -> null
        }

    // ==============================================================================
    // Support classes

    /** Typed access to the attributes of an element */
    class FilterAttributes(private val attributes: Attributes) {
        /** Returns null if the attribute is missing */
        fun string(name: String): String? {
            for (i in 0..<attributes.length) {
                if (attributes.getLocalName(i) == name) {
                    return attributes.getValue(i).trim { it <= ' ' }
                }
            }
            return null
        }

        fun length(name: String): SVGBase.Length? = string(name)?.let(SVGParserImpl::parseLength)

        fun number(name: String, defaultValue: Float = 0f): Float =
            string(name)?.let(SVGParserImpl::parseFloat) ?: defaultValue

        /** Returns an empty array if the attribute is missing */
        fun numbers(name: String): FloatArray {
            val scan = TextScanner(string(name).orEmpty())
            val numbers = buildList {
                while (!scan.empty()) {
                    val number = scan.nextFloat()
                    if (number.isNaN()) {
                        throw SVGParseException("Invalid number list in attribute $name")
                    }
                    add(number)
                    scan.skipCommaWhitespace()
                }
            }
            return numbers.toFloatArray()
        }

        /** One or two numbers. The second defaults to the first. */
        fun numberPair(name: String): FloatArray {
            val numbers = numbers(name)
            return when (numbers.size) {
                0 -> floatArrayOf(0f, 0f)
                1 -> floatArrayOf(numbers[0], numbers[0])
                2 -> numbers
                else -> throw SVGParseException("Too many numbers in attribute $name")
            }
        }
    }

    /**
     * Converts the values of primitive attributes to pixels
     *
     * @property scaleX Pixels per user unit
     * @property originX Position of the first pixel, relative to the user space origin
     * @property box Bounding box that values are relative to, or null if they are in user units
     */
    class FilterUnits(
        val scaleX: Float,
        val scaleY: Float,
        val originX: Float,
        val originY: Float,
        private val box: Box?,
    ) {
        fun lengthX(v: Float): Float = v * scaleX * (box?.width ?: 1f)

        fun lengthY(v: Float): Float = v * scaleY * (box?.height ?: 1f)

        fun pointX(v: Float): Float =
            lengthX(v) + (if (box != null) box.minX * scaleX else 0f) - originX

        fun pointY(v: Float): Float =
            lengthY(v) + (if (box != null) box.minY * scaleY else 0f) - originY

        /** For lengths that are perpendicular to the image */
        fun pointZ(v: Float): Float {
            val boxSize =
                if (box != null) sqrt((box.width * box.width + box.height * box.height) / 2) else 1f
            return depth(v) * boxSize
        }

        fun depth(v: Float): Float = v * (scaleX + scaleY) / 2
    }

    /**
     * What a primitive needs to know in order to produce its result
     *
     * @property subregion Of the primitive, in user space
     * @property subregionPixels As above, but limited to the size of the image
     */
    class FilterContext(
        val renderer: SVGAndroidRenderer,
        val width: Int,
        val height: Int,
        val units: FilterUnits,
        val subregion: Box,
        val subregionPixels: Rect,
        val style: Style,
    ) {
        val linearRGB = style.colorInterpolationFilters == ColorInterpolation.linearRGB
    }

    // ==============================================================================
    // Base classes

    /** Most filter elements have no child elements of interest */
    abstract class FilterElement(nodeName: String) : SvgElementBase(nodeName) {
        abstract fun parse(attributes: FilterAttributes)
    }

    /** An element that defines the area a filter, or one of its primitives, applies to */
    abstract class FilterArea(nodeName: String) : FilterElement(nodeName) {
        var x: SVGBase.Length? = null
        var y: SVGBase.Length? = null
        var width: SVGBase.Length? = null
        var height: SVGBase.Length? = null

        override fun parse(attributes: FilterAttributes) {
            x = attributes.length("x")
            y = attributes.length("y")
            width = attributes.length("width")
            height = attributes.length("height")
        }
    }

    abstract class FilterPrimitive(nodeName: String) : FilterArea(nodeName) {
        /** The 'in' attribute */
        protected var input: String? = null
            private set

        var result: String? = null
            private set

        override fun parse(attributes: FilterAttributes) {
            super.parse(attributes)
            input = attributes.string("in")
            result = attributes.string("result")
        }

        /** The names of the inputs. Null stands for the result of the previous primitive. */
        open val inputs: List<String?>
            get() = listOf(input)

        /** How far away, in pixels, an input pixel can be from the result pixels it affects */
        open fun reachX(units: FilterUnits): Float = 0f

        open fun reachY(units: FilterUnits): Float = 0f

        /**
         * Returns the resulting image, before it is cropped to the subregion. Must not modify the
         * inputs.
         */
        abstract fun render(context: FilterContext, inputs: List<IntArray>): IntArray
    }

    /** A primitive that combines two images */
    abstract class BinaryFilterPrimitive(nodeName: String) : FilterPrimitive(nodeName) {
        private var input2: String? = null

        override fun parse(attributes: FilterAttributes) {
            super.parse(attributes)
            input2 = attributes.string("in2")
        }

        override val inputs: List<String?>
            get() = listOf(input, input2)
    }

    /** A primitive that makes an image out of nothing */
    abstract class FilterGenerator(nodeName: String) : FilterPrimitive(nodeName) {
        override val inputs: List<String?>
            get() = emptyList()
    }

    // ==============================================================================
    // Elements

    class Filter : FilterArea("filter"), NotDirectlyRendered {
        val primitives: List<FilterPrimitive>
            field = mutableListOf()

        var filterUnitsAreUser = false
            private set

        var primitiveUnitsAreUser = false
            private set

        /** Uses features we can't render. References to it are ignored. */
        var isUnsupported = false

        override fun parse(attributes: FilterAttributes) {
            filterUnitsAreUser = attributes.string("filterUnits") == "userSpaceOnUse"
            primitiveUnitsAreUser = attributes.string("primitiveUnits") != "objectBoundingBox"
            // Inheriting from another filter was removed in SVG 2
            if (attributes.string("href") != null) {
                throw SVGParseException("href is not supported")
            }
            super.parse(attributes)
        }

        override val children: List<SvgObject>
            get() = primitives

        override fun addChild(elem: SvgObject) {
            if (elem is FilterPrimitive) primitives.add(elem)
        }

        /**
         * Returns the inputs of each primitive, either as the index of the primitive that produces
         * it or as one of the constants below.
         */
        fun resolveInputs(): List<IntArray> {
            val results = mutableMapOf<String, Int>()
            return primitives.mapIndexed { index, primitive ->
                val names = primitive.inputs
                val inputs =
                    IntArray(names.size) { resolveInput(names[it], previous = index - 1, results) }
                primitive.result?.let { results[it] = index }
                inputs
            }
        }

        private fun resolveInput(name: String?, previous: Int, results: Map<String, Int>): Int =
            when (name) {
                null -> previous
                "BackgroundImage",
                "BackgroundAlpha",
                "SourceGraphic" -> SOURCE_GRAPHIC
                "SourceAlpha" -> SOURCE_ALPHA
                "FillPaint" -> FILL_PAINT
                "StrokePaint" -> STROKE_PAINT
                else -> results[name] ?: previous
            }

        companion object {
            // Inputs that aren't the result of a primitive
            const val SOURCE_GRAPHIC = -1 // Also the predecessor of the first primitive
            const val SOURCE_ALPHA = -2
            const val FILL_PAINT = -3
            const val STROKE_PAINT = -4
        }
    }

    class FeBlend : BinaryFilterPrimitive("feBlend") {
        private var mode = FilterEffects.OVER

        override fun parse(attributes: FilterAttributes) {
            super.parse(attributes)
            mode =
                when (attributes.string("mode")) {
                    "multiply" -> FilterEffects.MULTIPLY
                    "screen" -> FilterEffects.SCREEN
                    "darken" -> FilterEffects.DARKEN
                    "lighten" -> FilterEffects.LIGHTEN
                    else -> FilterEffects.OVER
                }
        }

        override fun render(context: FilterContext, inputs: List<IntArray>): IntArray =
            FilterEffects.combine(inputs[0], inputs[1], mode, context.linearRGB)
    }

    class FeColorMatrix : FilterPrimitive("feColorMatrix") {
        private var matrix = FilterEffects.identityMatrix()

        override fun parse(attributes: FilterAttributes) {
            super.parse(attributes)
            val values = attributes.numbers("values")
            // Missing values, or the wrong number of them, leave the image unchanged
            when (attributes.string("type")) {
                "saturate" -> if (values.size == 1) matrix = FilterEffects.saturateMatrix(values[0])
                "hueRotate" ->
                    if (values.size == 1) matrix = FilterEffects.hueRotateMatrix(values[0])
                "luminanceToAlpha" -> matrix = FilterEffects.luminanceToAlphaMatrix()
                else -> if (values.size == matrix.size) matrix = values
            }
        }

        override fun render(context: FilterContext, inputs: List<IntArray>): IntArray =
            FilterEffects.colorMatrix(inputs[0], matrix, context.linearRGB)
    }

    class FeComponentTransfer : FilterPrimitive("feComponentTransfer") {
        private val functions = arrayOfNulls<FeFunc>(4) // In the order R, G, B, A

        override fun addChild(elem: SvgObject) {
            if (elem is FeFunc) functions[elem.channel] = elem
        }

        override fun render(context: FilterContext, inputs: List<IntArray>): IntArray =
            FilterEffects.componentTransfer(inputs[0], functions, context.linearRGB)
    }

    class FeFunc(tag: String, val channel: Int) : FilterElement(tag), TransferFunction {
        private var type: String? = null
        private var tableValues = floatArrayOf()
        private var slope = 0f
        private var intercept = 0f
        private var amplitude = 0f
        private var exponent = 0f
        private var offset = 0f

        override fun parse(attributes: FilterAttributes) {
            type = attributes.string("type")
            tableValues = attributes.numbers("tableValues")
            slope = attributes.number("slope", 1f)
            intercept = attributes.number("intercept")
            amplitude = attributes.number("amplitude", 1f)
            exponent = attributes.number("exponent", 1f)
            offset = attributes.number("offset")
        }

        override fun apply(v: Float): Float {
            val n = tableValues.size
            return when (type) {
                "table" if n > 0 -> {
                    val k = min((v * (n - 1)).toInt(), n - 1)
                    val next = tableValues[min(k + 1, n - 1)]
                    tableValues[k] + (v * (n - 1) - k) * (next - tableValues[k])
                }
                "discrete" if n > 0 -> tableValues[min((v * n).toInt(), n - 1)]
                "linear" -> slope * v + intercept
                "gamma" -> amplitude * v.pow(exponent) + offset
                else -> v
            }
        }
    }

    class FeComposite : BinaryFilterPrimitive("feComposite") {
        private var operator: Combiner = FilterEffects.OVER

        override fun parse(attributes: FilterAttributes) {
            super.parse(attributes)
            operator =
                when (attributes.string("operator")) {
                    "in" -> FilterEffects.IN
                    "out" -> FilterEffects.OUT
                    "atop" -> FilterEffects.ATOP
                    "xor" -> FilterEffects.XOR
                    "arithmetic" ->
                        FilterEffects.arithmetic(
                            attributes.number("k1"),
                            attributes.number("k2"),
                            attributes.number("k3"),
                            attributes.number("k4"),
                        )
                    else -> FilterEffects.OVER
                }
        }

        override fun render(context: FilterContext, inputs: List<IntArray>): IntArray =
            FilterEffects.combine(inputs[0], inputs[1], operator, context.linearRGB)
    }

    class FeDisplacementMap : BinaryFilterPrimitive("feDisplacementMap") {
        private var scale = 0f

        // Position of the channel within an ARGB value
        private var channelX = 0
        private var channelY = 0

        override fun parse(attributes: FilterAttributes) {
            super.parse(attributes)
            scale = attributes.number("scale")
            channelX = parseChannel(attributes.string("xChannelSelector"))
            channelY = parseChannel(attributes.string("yChannelSelector"))
        }

        private fun parseChannel(value: String?): Int =
            when (value) {
                "R" -> 16
                "G" -> 8
                "B" -> 0
                else -> 24
            }

        override fun reachX(units: FilterUnits): Float = abs(units.lengthX(scale)) / 2

        override fun reachY(units: FilterUnits): Float = abs(units.lengthY(scale)) / 2

        override fun render(context: FilterContext, inputs: List<IntArray>): IntArray =
            FilterEffects.displace(
                inputs[0],
                inputs[1],
                context.width,
                context.height,
                context.units.lengthX(scale),
                context.units.lengthY(scale),
                channelX,
                channelY,
                context.linearRGB,
            )
    }

    class FeFlood : FilterGenerator("feFlood") {
        override fun render(context: FilterContext, inputs: List<IntArray>): IntArray {
            val style = context.style
            val color =
                SVGAndroidRenderer.colourWithOpacity(
                    style.resolveColor(style.floodColor),
                    style.floodOpacity,
                )
            return IntArray(context.width * context.height).apply { fill(color) }
        }
    }

    class FeGaussianBlur : FilterPrimitive("feGaussianBlur") {
        private var deviationX = 0f
        private var deviationY = 0f

        override fun parse(attributes: FilterAttributes) {
            super.parse(attributes)
            val (x, y) = attributes.numberPair("stdDeviation")
            // A negative value disables the effect
            if (x >= 0f && y >= 0f) {
                deviationX = x
                deviationY = y
            }
        }

        override fun reachX(units: FilterUnits): Float = 3 * units.lengthX(deviationX)

        override fun reachY(units: FilterUnits): Float = 3 * units.lengthY(deviationY)

        override fun render(context: FilterContext, inputs: List<IntArray>): IntArray =
            FilterEffects.gaussianBlur(
                inputs[0],
                context.width,
                context.height,
                context.units.lengthX(deviationX),
                context.units.lengthY(deviationY),
                context.linearRGB,
            )
    }

    class FeImage : FilterGenerator("feImage") {
        private var href = ""
        private var preserveAspectRatio = PreserveAspectRatio.LETTERBOX

        override fun parse(attributes: FilterAttributes) {
            super.parse(attributes)
            href = attributes.string("href").orEmpty()
            if (href.startsWith('#')) {
                throw SVGParseException("references to elements are not supported")
            }
            attributes.string("preserveAspectRatio")?.let {
                preserveAspectRatio = PreserveAspectRatio.of(it)
            }
        }

        override fun render(context: FilterContext, inputs: List<IntArray>): IntArray =
            context.renderer.renderFilterImage(context, href, preserveAspectRatio)
    }

    /** Both <feDiffuseLighting> and <feSpecularLighting> */
    class FeLighting(tag: String, private val isSpecular: Boolean) : FilterPrimitive(tag) {
        private var surfaceScale = 0f
        private var constant = 0f
        private var exponent = 0f
        private var light: LightSource? = null

        override fun parse(attributes: FilterAttributes) {
            super.parse(attributes)
            surfaceScale = attributes.number("surfaceScale", 1f)
            constant =
                attributes.number(if (isSpecular) "specularConstant" else "diffuseConstant", 1f)
            exponent = attributes.number("specularExponent", 1f)
            if (constant < 0f) throw SVGParseException("Lighting constants cannot be negative")
        }

        override fun addChild(elem: SvgObject) {
            if (elem is LightSource && light == null) light = elem
        }

        override fun render(context: FilterContext, inputs: List<IntArray>): IntArray {
            // "If no light source is specified, the result is transparent black"
            val light = light ?: return IntArray(inputs[0].size)

            val effect =
                LightingEffect(
                    isSpecular,
                    surfaceDepth = context.units.depth(surfaceScale),
                    constant,
                    exponent,
                    light.type,
                )
            light.configure(effect, context.units)
            return effect.render(
                inputs[0],
                context.width,
                context.subregionPixels,
                context.style.resolveColor(context.style.lightingColor),
                context.linearRGB,
            )
        }
    }

    class LightSource(tag: String, val type: LightType) : FilterElement(tag) {
        // Distant lights
        private var azimuth = 0f
        private var elevation = 0f

        // Point lights and spotlights
        private var x = 0f
        private var y = 0f
        private var z = 0f

        // Spotlights
        private var pointsAtX = 0f
        private var pointsAtY = 0f
        private var pointsAtZ = 0f
        private var exponent = 0f
        private var coneAngle = 0f

        override fun parse(attributes: FilterAttributes) {
            azimuth = attributes.number("azimuth")
            elevation = attributes.number("elevation")
            x = attributes.number("x")
            y = attributes.number("y")
            z = attributes.number("z")
            pointsAtX = attributes.number("pointsAtX")
            pointsAtY = attributes.number("pointsAtY")
            pointsAtZ = attributes.number("pointsAtZ")
            exponent = attributes.number("specularExponent", 1f)
            coneAngle = min(180f, abs(attributes.number("limitingConeAngle", 180f)))
        }

        fun configure(effect: LightingEffect, units: FilterUnits) {
            if (type == LightType.DISTANT) {
                val a = Math.toRadians(azimuth.toDouble())
                val e = Math.toRadians(elevation.toDouble())
                effect.setDirection(
                    (cos(a) * cos(e)).toFloat() * units.scaleX,
                    (sin(a) * cos(e)).toFloat() * units.scaleY,
                    units.depth(sin(e).toFloat()),
                )
                return
            }
            effect.lightX = units.pointX(x)
            effect.lightY = units.pointY(y)
            effect.lightZ = units.pointZ(z)
            effect.setDirection(
                units.pointX(pointsAtX) - effect.lightX,
                units.pointY(pointsAtY) - effect.lightY,
                units.pointZ(pointsAtZ) - effect.lightZ,
            )
            effect.spotExponent = exponent
            effect.spotCosCutoff = cos(Math.toRadians(coneAngle.toDouble())).toFloat()
        }
    }

    class FeMerge : FilterPrimitive("feMerge") {
        override val inputs: List<String?>
            field = mutableListOf<String?>()

        override fun addChild(elem: SvgObject) {
            if (elem is FeMergeNode) inputs.add(elem.input)
        }

        override fun render(context: FilterContext, inputs: List<IntArray>): IntArray =
            inputs.reduceOrNull { image, input ->
                FilterEffects.combine(input, image, FilterEffects.OVER, context.linearRGB)
            } ?: IntArray(context.width * context.height)
    }

    class FeMergeNode : FilterElement("feMergeNode") {
        /** The 'in' attribute */
        var input: String? = null
            private set

        override fun parse(attributes: FilterAttributes) {
            input = attributes.string("in")
        }
    }

    class FeMorphology : FilterPrimitive("feMorphology") {
        private var isDilate = false
        private var radiusX = 0f
        private var radiusY = 0f

        override fun parse(attributes: FilterAttributes) {
            super.parse(attributes)
            isDilate = attributes.string("operator") == "dilate"
            val (x, y) = attributes.numberPair("radius")
            // A negative value disables the effect
            if (x >= 0f && y >= 0f) {
                radiusX = x
                radiusY = y
            }
        }

        override fun reachX(units: FilterUnits): Float = units.lengthX(radiusX)

        override fun reachY(units: FilterUnits): Float = units.lengthY(radiusY)

        override fun render(context: FilterContext, inputs: List<IntArray>): IntArray =
            FilterEffects.morphology(
                inputs[0],
                context.width,
                context.height,
                isDilate,
                Math.round(context.units.lengthX(radiusX)),
                Math.round(context.units.lengthY(radiusY)),
                context.linearRGB,
            )
    }

    class FeOffset : FilterPrimitive("feOffset") {
        private var dx = 0f
        private var dy = 0f

        override fun parse(attributes: FilterAttributes) {
            super.parse(attributes)
            dx = attributes.number("dx")
            dy = attributes.number("dy")
        }

        override fun reachX(units: FilterUnits): Float = abs(units.lengthX(dx))

        override fun reachY(units: FilterUnits): Float = abs(units.lengthY(dy))

        override fun render(context: FilterContext, inputs: List<IntArray>): IntArray =
            FilterEffects.offset(
                inputs[0],
                context.width,
                context.height,
                Math.round(context.units.lengthX(dx)),
                Math.round(context.units.lengthY(dy)),
            )
    }

    class FeTurbulence : FilterGenerator("feTurbulence") {
        private var frequencyX = 0f
        private var frequencyY = 0f
        private var octaves = 0
        private var seed = 0f
        private var isFractalNoise = false

        override fun parse(attributes: FilterAttributes) {
            super.parse(attributes)
            val (x, y) = attributes.numberPair("baseFrequency")
            frequencyX = x
            frequencyY = y
            octaves = attributes.number("numOctaves", 1f).toInt().coerceIn(0, MAX_OCTAVES)
            seed = attributes.number("seed")
            isFractalNoise = attributes.string("type") == "fractalNoise"
            if (x < 0f || y < 0f) throw SVGParseException("baseFrequency cannot be negative")
        }

        override fun render(context: FilterContext, inputs: List<IntArray>): IntArray =
            TurbulenceEffect(seed.toInt(), frequencyX, frequencyY, octaves, isFractalNoise)
                .render(
                    context.width,
                    context.height,
                    context.subregionPixels,
                    context.units,
                    context.linearRGB,
                )

        private companion object {
            const val MAX_OCTAVES = 255
        }
    }
}
