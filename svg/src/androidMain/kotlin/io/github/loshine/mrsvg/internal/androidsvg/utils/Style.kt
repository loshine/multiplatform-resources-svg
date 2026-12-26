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

import io.github.loshine.mrsvg.internal.androidsvg.SVGParseException
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.CSSClipRect
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.Colour
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.CurrentColor
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.Length
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.SolidPaint
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.SvgPaint
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGParserImpl.Companion.NONE
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGParserImpl.Companion.parseClip
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGParserImpl.Companion.parseColorInterpolation
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGParserImpl.Companion.parseColour
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGParserImpl.Companion.parseFillRule
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGParserImpl.Companion.parseFloat
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGParserImpl.Companion.parseFont
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGParserImpl.Companion.parseFontFamily
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGParserImpl.Companion.parseFontSize
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGParserImpl.Companion.parseFontStyle
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGParserImpl.Companion.parseFontWeight
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGParserImpl.Companion.parseFontWidth
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGParserImpl.Companion.parseFunctionalIRI
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGParserImpl.Companion.parseIsolation
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGParserImpl.Companion.parseLength
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGParserImpl.Companion.parseLetterOrWordSpacing
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGParserImpl.Companion.parseOpacity
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGParserImpl.Companion.parseOverflow
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGParserImpl.Companion.parsePaintSpecifier
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGParserImpl.Companion.parseRenderQuality
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGParserImpl.Companion.parseSolidPaint
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGParserImpl.Companion.parseStrokeDashArray
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGParserImpl.Companion.parseStrokeLineCap
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGParserImpl.Companion.parseStrokeLineJoin
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGParserImpl.Companion.parseTextAnchor
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGParserImpl.Companion.parseTextDecoration
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGParserImpl.Companion.parseTextDirection
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGParserImpl.Companion.parseVectorEffect
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGParserImpl.SVGAttr

/**
 * The properties of an element or of a CSS rule.
 *
 * Properties start with their initial value, so [specifiedFlags] is what tells whether they have
 * been set. The type of a property is nullable if there is a value "none", or if a value that can't
 * be parsed replaces an earlier one.
 */
internal class Style : Cloneable {
    /** Which properties have been explicitly specified by this element */
    var specifiedFlags: Long = 0

    var fill: SvgPaint = Colour.BLACK
    var fillRule: FillRule? = FillRule.NonZero
    var fillOpacity: Float? = DEFAULT_OPACITY

    var stroke: SvgPaint? = null
    var strokeOpacity: Float? = DEFAULT_OPACITY
    var strokeWidth: Length = DEFAULT_STROKE_WIDTH
    var strokeLineCap: LineCap? = LineCap.Butt
    var strokeLineJoin: LineJoin? = LineJoin.Miter
    var strokeMiterLimit: Float = 4f
    var strokeDashArray: List<Length>? = null
    var strokeDashOffset: Length = Length.ZERO

    /** master opacity of both stroke and fill */
    var opacity: Float? = DEFAULT_OPACITY

    /** currentColor defaults to black */
    var color: Colour = Colour.BLACK

    var fontFamily: List<String>? = null
    var fontSize: Length? = DEFAULT_FONT_SIZE
    var fontWeight: Float? = FONT_WEIGHT_NORMAL
    var fontStyle: FontStyle? = FontStyle.normal
    var fontWidth: Float? = FONT_WIDTH_NORMAL
    var textDecoration: TextDecoration? = TextDecoration.None
    var direction: TextDirection? = TextDirection.LTR

    var textAnchor: TextAnchor? = TextAnchor.Start

    /**
     * true if overflow visible. Overflow is visible for root, but not for other elements (see
     * section 14.3.3).
     */
    var overflow: Boolean? = true
    var clip: CSSClipRect? = null

    var markerStart: String? = null
    var markerMid: String? = null
    var markerEnd: String? = null

    /** true if we should display */
    var display: Boolean = true
    var visibility: Boolean = true

    var stopColor: SolidPaint = Colour.BLACK
    var stopOpacity: Float? = DEFAULT_OPACITY

    var clipPath: String? = null
    var clipRule: FillRule? = FillRule.NonZero

    var mask: String? = null

    var filter: String? = null
    var colorInterpolationFilters: ColorInterpolation? = ColorInterpolation.linearRGB
    var floodColor: SolidPaint = Colour.BLACK
    var floodOpacity: Float? = DEFAULT_OPACITY
    var lightingColor: SolidPaint = WHITE

    var solidColor: SolidPaint? = null
    var solidOpacity: Float? = DEFAULT_OPACITY

    var viewportFill: SolidPaint? = null
    var viewportFillOpacity: Float? = DEFAULT_OPACITY

    var vectorEffect: VectorEffect? = VectorEffect.None

    var imageRendering: RenderQuality? = RenderQuality.auto

    var isolation: Isolation? = Isolation.auto
    var mixBlendMode: CSSBlendMode = CSSBlendMode.normal

    var fontKerning: FontKerning? = FontKerning.auto
    var fontVariantLigatures: CSSFontFeatureSettings? = CSSFontFeatureSettings.LIGATURES_NORMAL
    var fontVariantPosition: CSSFontFeatureSettings? = CSSFontFeatureSettings.POSITION_ALL_OFF
    var fontVariantCaps: CSSFontFeatureSettings? = CSSFontFeatureSettings.CAPS_ALL_OFF
    var fontVariantNumeric: CSSFontFeatureSettings? = CSSFontFeatureSettings.NUMERIC_ALL_OFF
    var fontVariantEastAsian: CSSFontFeatureSettings? = CSSFontFeatureSettings.EAST_ASIAN_ALL_OFF
    var fontFeatureSettings: CSSFontFeatureSettings? =
        CSSFontFeatureSettings.FONT_FEATURE_SETTINGS_NORMAL
    var fontVariationSettings: CSSFontVariationSettings? = null

    var letterSpacing: Length? = Length.ZERO
    var wordSpacing: Length? = Length.ZERO

    enum class FillRule {
        NonZero,
        EvenOdd,
    }

    enum class LineCap {
        Butt,
        Round,
        Square,
    }

    enum class LineJoin {
        Miter,
        Round,
        Bevel,
    }

    enum class FontStyle {
        normal,
        italic,
        oblique,
    }

    enum class TextAnchor {
        Start,
        Middle,
        End,
    }

    enum class TextDecoration {
        None,
        Underline,
        Overline,
        LineThrough,
        Blink,
    }

    enum class TextDirection {
        LTR,
        RTL,
    }

    enum class VectorEffect {
        None,
        NonScalingStroke,
    }

    enum class RenderQuality {
        auto,
        optimizeQuality,
        optimizeSpeed,
    }

    enum class Isolation {
        auto,
        isolate,
    }

    enum class ColorInterpolation {
        sRGB,
        linearRGB,
    }

    enum class CSSBlendMode {
        normal,
        multiply,
        screen,
        overlay,
        darken,
        lighten,
        color_dodge,
        color_burn,
        hard_light,
        soft_light,
        difference,
        exclusion,
        hue,
        saturation,
        color,
        luminosity,
        UNSUPPORTED;

        companion object {
            private val byKeyword =
                (entries - UNSUPPORTED).associateBy { it.name.replace('_', '-') }

            fun fromString(value: String): CSSBlendMode = byKeyword[value] ?: UNSUPPORTED
        }
    }

    enum class FontKerning {
        auto,
        normal,
        none,
    }

    fun isSpecified(flag: Long): Boolean = (specifiedFlags and flag) != 0L

    /**
     * Called on the style of the renderer state to reset the properties that don't inherit from the
     * parent style.
     */
    fun resetNonInheritingProperties(isRootSVG: Boolean) {
        display = true
        overflow = isRootSVG
        clip = null
        clipPath = null
        opacity = DEFAULT_OPACITY
        stopColor = Colour.BLACK
        stopOpacity = DEFAULT_OPACITY
        mask = null
        filter = null
        floodColor = Colour.BLACK
        floodOpacity = DEFAULT_OPACITY
        lightingColor = WHITE
        solidColor = null
        solidOpacity = DEFAULT_OPACITY
        viewportFill = null
        viewportFillOpacity = DEFAULT_OPACITY
        vectorEffect = VectorEffect.None
        isolation = Isolation.auto
        mixBlendMode = CSSBlendMode.normal
    }

    public override fun clone(): Style = super.clone() as Style

    /** Returns the colour that a paint stands for */
    fun resolveColor(paint: SolidPaint): Int =
        when (paint) {
            is Colour -> paint.colour
            CurrentColor -> color.colour
        }

    /** Sets the font-variant-* properties. Those that are null remain unchanged. */
    fun setFontVariants(
        ligatures: CSSFontFeatureSettings?,
        position: CSSFontFeatureSettings?,
        caps: CSSFontFeatureSettings?,
        numeric: CSSFontFeatureSettings?,
        eastAsian: CSSFontFeatureSettings?,
    ) {
        if (ligatures != null) {
            fontVariantLigatures = ligatures
            specify(SPECIFIED_FONT_VARIANT_LIGATURES)
        }
        if (position != null) {
            fontVariantPosition = position
            specify(SPECIFIED_FONT_VARIANT_POSITION)
        }
        if (caps != null) {
            fontVariantCaps = caps
            specify(SPECIFIED_FONT_VARIANT_CAPS)
        }
        if (numeric != null) {
            fontVariantNumeric = numeric
            specify(SPECIFIED_FONT_VARIANT_NUMERIC)
        }
        if (eastAsian != null) {
            fontVariantEastAsian = eastAsian
            specify(SPECIFIED_FONT_VARIANT_EAST_ASIAN)
        }
    }

    fun specify(flags: Long) {
        specifiedFlags = specifiedFlags or flags
    }

    /** For properties that only count as specified if parsing their value has succeeded. */
    private fun specifyIfValid(flag: Long, parsedValue: Any?) {
        if (parsedValue != null) specify(flag)
    }

    private fun specifyFontVariation(axis: String, value: Float) {
        val settings =
            fontVariationSettings ?: CSSFontVariationSettings().also { fontVariationSettings = it }
        settings.addSetting(axis, value)
        specify(SPECIFIED_FONT_VARIATION_SETTINGS)
    }

    /**
     * Sets the property with the given name, if there is one.
     *
     * @param isFromAttribute whether the property is a presentation attribute instead of CSS
     */
    fun processStyleProperty(name: String?, value: String, isFromAttribute: Boolean) {
        // The spec doesn't say how to handle empty style attributes. Our strategy is just to
        // ignore them.
        if (value.isEmpty() || value == "inherit") return

        when (SVGAttr.fromString(name)) {
            SVGAttr.fill -> {
                fill = parsePaintSpecifier(value)
                specify(SPECIFIED_FILL)
            }
            SVGAttr.fill_rule -> {
                fillRule = parseFillRule(value)
                specifyIfValid(SPECIFIED_FILL_RULE, fillRule)
            }
            SVGAttr.fill_opacity -> {
                fillOpacity = parseOpacity(value)
                specifyIfValid(SPECIFIED_FILL_OPACITY, fillOpacity)
            }
            SVGAttr.stroke -> {
                stroke = parsePaintSpecifier(value)
                specify(SPECIFIED_STROKE)
            }
            SVGAttr.stroke_opacity -> {
                strokeOpacity = parseOpacity(value)
                specifyIfValid(SPECIFIED_STROKE_OPACITY, strokeOpacity)
            }
            SVGAttr.stroke_width ->
                ignoringErrors {
                    strokeWidth = parseLength(value)
                    specify(SPECIFIED_STROKE_WIDTH)
                }
            SVGAttr.stroke_linecap -> {
                strokeLineCap = parseStrokeLineCap(value)
                specifyIfValid(SPECIFIED_STROKE_LINECAP, strokeLineCap)
            }
            SVGAttr.stroke_linejoin -> {
                strokeLineJoin = parseStrokeLineJoin(value)
                specifyIfValid(SPECIFIED_STROKE_LINEJOIN, strokeLineJoin)
            }
            SVGAttr.stroke_miterlimit ->
                ignoringErrors {
                    strokeMiterLimit = parseFloat(value)
                    specify(SPECIFIED_STROKE_MITERLIMIT)
                }
            SVGAttr.stroke_dasharray if value == NONE -> {
                strokeDashArray = null
                specify(SPECIFIED_STROKE_DASHARRAY)
            }
            SVGAttr.stroke_dasharray -> {
                strokeDashArray = parseStrokeDashArray(value)
                specifyIfValid(SPECIFIED_STROKE_DASHARRAY, strokeDashArray)
            }
            SVGAttr.stroke_dashoffset ->
                ignoringErrors {
                    strokeDashOffset = parseLength(value)
                    specify(SPECIFIED_STROKE_DASHOFFSET)
                }
            SVGAttr.opacity -> {
                opacity = parseOpacity(value)
                specify(SPECIFIED_OPACITY)
            }
            SVGAttr.color -> {
                color = parseColour(value)
                specify(SPECIFIED_COLOR)
            }
            SVGAttr.font if !isFromAttribute -> parseFont(this, value)
            SVGAttr.font_family -> {
                fontFamily = parseFontFamily(value)
                specifyIfValid(SPECIFIED_FONT_FAMILY, fontFamily)
            }
            SVGAttr.font_size -> {
                fontSize = parseFontSize(value)
                specifyIfValid(SPECIFIED_FONT_SIZE, fontSize)
            }
            SVGAttr.font_weight -> {
                val weight = parseFontWeight(value)
                fontWeight = weight
                if (weight != null) {
                    specify(SPECIFIED_FONT_WEIGHT)
                    // Also mirror that setting in the font-variation-settings
                    specifyFontVariation(CSSFontVariationSettings.VARIATION_WEIGHT, weight)
                }
            }
            SVGAttr.font_style -> {
                fontStyle = parseFontStyle(value) // FIXME support oblique-with-angle
                specifyIfValid(SPECIFIED_FONT_STYLE, fontStyle)
                // Also mirror that setting in the font-variation-settings.
                // This can cause double slant with italic fonts.
                // FIXME *************************
                if (fontStyle == FontStyle.italic || fontStyle == FontStyle.oblique) {
                    // The CSS spec states: If no italic or oblique face is available, oblique faces
                    // may be synthesized by rendering non-obliqued faces with an artificial
                    // obliquing operation.
                    // Based on that sentiment, we choose to attempt to enable both italics and
                    // slant. Note that Android does not provide a way to query the available axes
                    // of a font, so we just have to turn both on and hope we don't get weird
                    // results if the font supports both axes. I haven't seen one that does.
                    specifyFontVariation(
                        CSSFontVariationSettings.VARIATION_ITALIC,
                        CSSFontVariationSettings.VARIATION_ITALIC_VALUE_ON,
                    )
                    specifyFontVariation(
                        CSSFontVariationSettings.VARIATION_SLANT,
                        CSSFontVariationSettings.VARIATION_OBLIQUE_VALUE_ON,
                    )
                }
            }
            SVGAttr.font_stretch,
            SVGAttr.font_width -> {
                val width = parseFontWidth(value)
                fontWidth = width
                if (width != null) {
                    specify(SPECIFIED_FONT_WIDTH)
                    // Also mirror that setting in the font-variation-settings
                    specifyFontVariation(CSSFontVariationSettings.VARIATION_WIDTH, width)
                }
            }
            SVGAttr.text_decoration -> {
                textDecoration = parseTextDecoration(value)
                specifyIfValid(SPECIFIED_TEXT_DECORATION, textDecoration)
            }
            SVGAttr.direction -> {
                direction = parseTextDirection(value)
                specifyIfValid(SPECIFIED_DIRECTION, direction)
            }
            SVGAttr.text_anchor -> {
                textAnchor = parseTextAnchor(value)
                specifyIfValid(SPECIFIED_TEXT_ANCHOR, textAnchor)
            }
            SVGAttr.overflow -> {
                overflow = parseOverflow(value)
                specifyIfValid(SPECIFIED_OVERFLOW, overflow)
            }
            SVGAttr.marker -> {
                markerStart = parseFunctionalIRI(value)
                markerMid = markerStart
                markerEnd = markerStart
                specify(SPECIFIED_MARKER_START or SPECIFIED_MARKER_MID or SPECIFIED_MARKER_END)
            }
            SVGAttr.marker_start -> {
                markerStart = parseFunctionalIRI(value)
                specify(SPECIFIED_MARKER_START)
            }
            SVGAttr.marker_mid -> {
                markerMid = parseFunctionalIRI(value)
                specify(SPECIFIED_MARKER_MID)
            }
            SVGAttr.marker_end -> {
                markerEnd = parseFunctionalIRI(value)
                specify(SPECIFIED_MARKER_END)
            }
            SVGAttr.display if value in VALID_DISPLAY_VALUES -> {
                display = value != NONE
                specify(SPECIFIED_DISPLAY)
            }
            SVGAttr.visibility if value in VALID_VISIBILITY_VALUES -> {
                visibility = value == "visible"
                specify(SPECIFIED_VISIBILITY)
            }
            SVGAttr.stop_color -> {
                stopColor = parseSolidPaint(value)
                specify(SPECIFIED_STOP_COLOR)
            }
            SVGAttr.stop_opacity -> {
                stopOpacity = parseOpacity(value)
                specify(SPECIFIED_STOP_OPACITY)
            }
            SVGAttr.clip -> {
                clip = parseClip(value)
                specifyIfValid(SPECIFIED_CLIP, clip)
            }
            SVGAttr.clip_path -> {
                clipPath = parseFunctionalIRI(value)
                specify(SPECIFIED_CLIP_PATH)
            }
            SVGAttr.clip_rule -> {
                clipRule = parseFillRule(value)
                specify(SPECIFIED_CLIP_RULE)
            }
            SVGAttr.mask -> {
                mask = parseFunctionalIRI(value)
                specify(SPECIFIED_MASK)
            }
            SVGAttr.filter -> {
                filter = parseFunctionalIRI(value)
                specify(SPECIFIED_FILTER)
            }
            SVGAttr.color_interpolation_filters -> {
                colorInterpolationFilters = parseColorInterpolation(value)
                specifyIfValid(SPECIFIED_COLOR_INTERPOLATION_FILTERS, colorInterpolationFilters)
            }
            SVGAttr.flood_color -> {
                floodColor = parseSolidPaint(value)
                specify(SPECIFIED_FLOOD_COLOR)
            }
            SVGAttr.flood_opacity -> {
                floodOpacity = parseOpacity(value)
                specifyIfValid(SPECIFIED_FLOOD_OPACITY, floodOpacity)
            }
            SVGAttr.lighting_color -> {
                lightingColor = parseSolidPaint(value)
                specify(SPECIFIED_LIGHTING_COLOR)
            }
            // SVG 1.2 Tiny
            SVGAttr.solid_color if isFromAttribute -> {
                solidColor = parseSolidPaint(value)
                specify(SPECIFIED_SOLID_COLOR)
            }
            // SVG 1.2 Tiny
            SVGAttr.solid_opacity if isFromAttribute -> {
                solidOpacity = parseOpacity(value)
                specify(SPECIFIED_SOLID_OPACITY)
            }
            // SVG 1.2 Tiny
            SVGAttr.viewport_fill -> {
                viewportFill = parseSolidPaint(value)
                specify(SPECIFIED_VIEWPORT_FILL)
            }
            // SVG 1.2 Tiny
            SVGAttr.viewport_fill_opacity -> {
                viewportFillOpacity = parseOpacity(value)
                specify(SPECIFIED_VIEWPORT_FILL_OPACITY)
            }
            SVGAttr.vector_effect -> {
                vectorEffect = parseVectorEffect(value)
                specifyIfValid(SPECIFIED_VECTOR_EFFECT, vectorEffect)
            }
            SVGAttr.image_rendering -> {
                imageRendering = parseRenderQuality(value)
                specifyIfValid(SPECIFIED_IMAGE_RENDERING, imageRendering)
            }
            SVGAttr.isolation if !isFromAttribute -> {
                isolation = parseIsolation(value)
                specifyIfValid(SPECIFIED_ISOLATION, isolation)
            }
            SVGAttr.mix_blend_mode if !isFromAttribute -> {
                mixBlendMode = CSSBlendMode.fromString(value)
                specify(SPECIFIED_MIX_BLEND_MODE)
            }
            SVGAttr.font_kerning if !isFromAttribute -> {
                fontKerning = CSSFontFeatureSettings.parseFontKerning(value)
                specifyIfValid(SPECIFIED_FONT_KERNING, fontKerning)
            }
            SVGAttr.font_variant if !isFromAttribute ->
                CSSFontFeatureSettings.parseFontVariant(this, value)
            SVGAttr.font_variant_ligatures if !isFromAttribute -> {
                fontVariantLigatures = CSSFontFeatureSettings.parseVariantLigatures(value)
                specifyIfValid(SPECIFIED_FONT_VARIANT_LIGATURES, fontVariantLigatures)
            }
            SVGAttr.font_variant_position if !isFromAttribute -> {
                fontVariantPosition = CSSFontFeatureSettings.parseVariantPosition(value)
                specifyIfValid(SPECIFIED_FONT_VARIANT_POSITION, fontVariantPosition)
            }
            SVGAttr.font_variant_caps if !isFromAttribute -> {
                fontVariantCaps = CSSFontFeatureSettings.parseVariantCaps(value)
                specifyIfValid(SPECIFIED_FONT_VARIANT_CAPS, fontVariantCaps)
            }
            SVGAttr.font_variant_numeric if !isFromAttribute -> {
                fontVariantNumeric = CSSFontFeatureSettings.parseVariantNumeric(value)
                specifyIfValid(SPECIFIED_FONT_VARIANT_NUMERIC, fontVariantNumeric)
            }
            SVGAttr.font_variant_east_asian if !isFromAttribute -> {
                fontVariantEastAsian = CSSFontFeatureSettings.parseEastAsian(value)
                specifyIfValid(SPECIFIED_FONT_VARIANT_EAST_ASIAN, fontVariantEastAsian)
            }
            SVGAttr.font_feature_settings if !isFromAttribute -> {
                fontFeatureSettings = CSSFontFeatureSettings.parseFontFeatureSettings(value)
                specifyIfValid(SPECIFIED_FONT_FEATURE_SETTINGS, fontFeatureSettings)
            }
            SVGAttr.font_variation_settings if !isFromAttribute -> {
                val parsed = CSSFontVariationSettings.parseFontVariationSettings(value)
                val settings = fontVariationSettings ?: CSSFontVariationSettings()
                if (parsed != null) settings.applySettings(parsed)
                fontVariationSettings = settings
                specify(SPECIFIED_FONT_VARIATION_SETTINGS)
            }
            SVGAttr.letter_spacing -> {
                letterSpacing = parseLetterOrWordSpacing(value)
                specifyIfValid(SPECIFIED_LETTER_SPACING, letterSpacing)
            }
            SVGAttr.word_spacing -> {
                wordSpacing = parseLetterOrWordSpacing(value)
                specifyIfValid(SPECIFIED_WORD_SPACING, wordSpacing)
            }
            else -> {}
        }
    }

    private inline fun ignoringErrors(block: () -> Unit) {
        try {
            block()
        } catch (_: SVGParseException) {
            // Keep the previous value
        }
    }

    companion object {
        const val FONT_WEIGHT_MIN = 1f
        const val FONT_WEIGHT_NORMAL = 400f
        const val FONT_WEIGHT_BOLD = 700f
        const val FONT_WEIGHT_MAX = 1000f
        const val FONT_WEIGHT_LIGHTER = Float.MIN_VALUE
        const val FONT_WEIGHT_BOLDER = Float.MAX_VALUE

        const val FONT_WIDTH_MIN = 0f
        const val FONT_WIDTH_NORMAL = 100f

        const val SPECIFIED_FILL = 1L shl 0
        const val SPECIFIED_FILL_RULE = 1L shl 1
        const val SPECIFIED_FILL_OPACITY = 1L shl 2
        const val SPECIFIED_STROKE = 1L shl 3
        const val SPECIFIED_STROKE_OPACITY = 1L shl 4
        const val SPECIFIED_STROKE_WIDTH = 1L shl 5
        const val SPECIFIED_STROKE_LINECAP = 1L shl 6
        const val SPECIFIED_STROKE_LINEJOIN = 1L shl 7
        const val SPECIFIED_STROKE_MITERLIMIT = 1L shl 8
        const val SPECIFIED_STROKE_DASHARRAY = 1L shl 9
        const val SPECIFIED_STROKE_DASHOFFSET = 1L shl 10
        const val SPECIFIED_OPACITY = 1L shl 11
        const val SPECIFIED_COLOR = 1L shl 12
        const val SPECIFIED_FONT_FAMILY = 1L shl 13
        const val SPECIFIED_FONT_SIZE = 1L shl 14
        const val SPECIFIED_FONT_WEIGHT = 1L shl 15
        const val SPECIFIED_FONT_STYLE = 1L shl 16
        const val SPECIFIED_TEXT_DECORATION = 1L shl 17
        const val SPECIFIED_TEXT_ANCHOR = 1L shl 18
        const val SPECIFIED_OVERFLOW = 1L shl 19
        const val SPECIFIED_CLIP = 1L shl 20
        const val SPECIFIED_MARKER_START = 1L shl 21
        const val SPECIFIED_MARKER_MID = 1L shl 22
        const val SPECIFIED_MARKER_END = 1L shl 23
        const val SPECIFIED_DISPLAY = 1L shl 24
        const val SPECIFIED_VISIBILITY = 1L shl 25
        const val SPECIFIED_STOP_COLOR = 1L shl 26
        const val SPECIFIED_STOP_OPACITY = 1L shl 27
        const val SPECIFIED_CLIP_PATH = 1L shl 28
        const val SPECIFIED_CLIP_RULE = 1L shl 29
        const val SPECIFIED_MASK = 1L shl 30
        const val SPECIFIED_SOLID_COLOR = 1L shl 31
        const val SPECIFIED_SOLID_OPACITY = 1L shl 32
        const val SPECIFIED_VIEWPORT_FILL = 1L shl 33
        const val SPECIFIED_VIEWPORT_FILL_OPACITY = 1L shl 34
        const val SPECIFIED_VECTOR_EFFECT = 1L shl 35
        const val SPECIFIED_DIRECTION = 1L shl 36
        const val SPECIFIED_IMAGE_RENDERING = 1L shl 37
        const val SPECIFIED_ISOLATION = 1L shl 38
        const val SPECIFIED_MIX_BLEND_MODE = 1L shl 39
        const val SPECIFIED_FONT_VARIANT_LIGATURES = 1L shl 40
        const val SPECIFIED_FONT_VARIANT_POSITION = 1L shl 41
        const val SPECIFIED_FONT_VARIANT_CAPS = 1L shl 42
        const val SPECIFIED_FONT_VARIANT_NUMERIC = 1L shl 43
        const val SPECIFIED_FONT_VARIANT_EAST_ASIAN = 1L shl 44
        const val SPECIFIED_FONT_FEATURE_SETTINGS = 1L shl 45
        const val SPECIFIED_FONT_KERNING = 1L shl 46
        const val SPECIFIED_FONT_VARIATION_SETTINGS = 1L shl 47
        const val SPECIFIED_FONT_WIDTH = 1L shl 48
        const val SPECIFIED_LETTER_SPACING = 1L shl 49
        const val SPECIFIED_WORD_SPACING = 1L shl 50
        const val SPECIFIED_FILTER = 1L shl 51
        const val SPECIFIED_COLOR_INTERPOLATION_FILTERS = 1L shl 52
        const val SPECIFIED_FLOOD_COLOR = 1L shl 53
        const val SPECIFIED_FLOOD_OPACITY = 1L shl 54
        const val SPECIFIED_LIGHTING_COLOR = 1L shl 55

        /** Flags for the settings that are applied to reset the root style */
        private const val SPECIFIED_RESET =
            (SPECIFIED_FONT_VARIANT_LIGATURES or
                    SPECIFIED_FONT_VARIANT_POSITION or
                    SPECIFIED_FONT_VARIANT_CAPS or
                    SPECIFIED_FONT_VARIANT_NUMERIC or
                    SPECIFIED_FONT_VARIANT_EAST_ASIAN or
                    SPECIFIED_FONT_VARIATION_SETTINGS)
                .inv()

        // Keep this boxed so nullable opacity fields can share it on creation and reset.
        private val DEFAULT_OPACITY: Float? = 1f
        private val DEFAULT_STROKE_WIDTH = Length(1f)
        private val DEFAULT_FONT_SIZE = Length(12f, SVGBase.Unit.pt)
        private val WHITE = Colour(0xffffffff.toInt())

        private val VALID_DISPLAY_VALUES =
            setOf(
                "inline",
                "block",
                "list-item",
                "run-in",
                "compact",
                "marker",
                "table",
                "inline-table",
                "table-row-group",
                "table-header-group",
                "table-footer-group",
                "table-row",
                "table-column-group",
                "table-column",
                "table-cell",
                "table-caption",
                NONE,
            )
        private val VALID_VISIBILITY_VALUES = setOf("visible", "hidden", "collapse")

        /** Returns a style that specifies the initial value of nearly all properties. */
        fun defaultStyle() = Style().apply { specifiedFlags = SPECIFIED_RESET }
    }
}
