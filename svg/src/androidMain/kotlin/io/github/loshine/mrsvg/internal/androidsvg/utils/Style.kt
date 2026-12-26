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

import androidx.annotation.StringDef
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.CSSClipRect
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.Colour
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.CurrentColor
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.Length
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.SolidPaint
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.SvgPaint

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
    @field:FillRule var fillRule: String? = FillRule.NON_ZERO
    var fillOpacity: Float? = DEFAULT_OPACITY

    var stroke: SvgPaint? = null
    var strokeOpacity: Float? = DEFAULT_OPACITY
    var strokeWidth: Length = DEFAULT_STROKE_WIDTH
    @field:LineCap var strokeLineCap: String? = LineCap.BUTT
    @field:LineJoin var strokeLineJoin: String? = LineJoin.MITER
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
    @field:FontStyle var fontStyle: String? = FontStyle.NORMAL
    var fontWidth: Float? = FONT_WIDTH_NORMAL
    @field:TextDecoration var textDecoration: String? = TextDecoration.NONE
    @field:TextDirection var direction: String? = TextDirection.LTR

    @field:TextAnchor var textAnchor: String? = TextAnchor.START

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
    @field:FillRule var clipRule: String? = FillRule.NON_ZERO

    var mask: String? = null

    var filter: String? = null
    @field:ColorInterpolation var colorInterpolationFilters: String? = ColorInterpolation.LINEAR_RGB
    var floodColor: SolidPaint = Colour.BLACK
    var floodOpacity: Float? = DEFAULT_OPACITY
    var lightingColor: SolidPaint = WHITE

    var solidColor: SolidPaint? = null
    var solidOpacity: Float? = DEFAULT_OPACITY

    var viewportFill: SolidPaint? = null
    var viewportFillOpacity: Float? = DEFAULT_OPACITY

    @field:VectorEffect var vectorEffect: String? = VectorEffect.NONE

    @field:RenderQuality var imageRendering: String? = RenderQuality.AUTO

    @field:Isolation var isolation: String? = Isolation.AUTO
    @field:CSSBlendMode var mixBlendMode: String = CSSBlendMode.NORMAL

    @field:FontKerning var fontKerning: String? = FontKerning.AUTO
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

    @StringDef(FillRule.NON_ZERO, FillRule.EVEN_ODD)
    @Retention(AnnotationRetention.SOURCE)
    annotation class FillRule {
        companion object {
            const val NON_ZERO = "nonzero"
            const val EVEN_ODD = "evenodd"
        }
    }

    @StringDef(LineCap.BUTT, LineCap.ROUND, LineCap.SQUARE)
    @Retention(AnnotationRetention.SOURCE)
    annotation class LineCap {
        companion object {
            const val BUTT = "butt"
            const val ROUND = "round"
            const val SQUARE = "square"
        }
    }

    @StringDef(LineJoin.MITER, LineJoin.ROUND, LineJoin.BEVEL)
    @Retention(AnnotationRetention.SOURCE)
    annotation class LineJoin {
        companion object {
            const val MITER = "miter"
            const val ROUND = "round"
            const val BEVEL = "bevel"
        }
    }

    @StringDef(FontStyle.NORMAL, FontStyle.ITALIC, FontStyle.OBLIQUE)
    @Retention(AnnotationRetention.SOURCE)
    annotation class FontStyle {
        companion object {
            const val NORMAL = "normal"
            const val ITALIC = "italic"
            const val OBLIQUE = "oblique"

            @FontStyle
            fun fromString(value: String): String? =
                when (value) {
                    NORMAL,
                    ITALIC,
                    OBLIQUE -> value
                    else -> null
                }
        }
    }

    @StringDef(TextAnchor.START, TextAnchor.MIDDLE, TextAnchor.END)
    @Retention(AnnotationRetention.SOURCE)
    annotation class TextAnchor {
        companion object {
            const val START = "start"
            const val MIDDLE = "middle"
            const val END = "end"
        }
    }

    @StringDef(
        TextDecoration.NONE,
        TextDecoration.UNDERLINE,
        TextDecoration.OVERLINE,
        TextDecoration.LINE_THROUGH,
        TextDecoration.BLINK,
    )
    @Retention(AnnotationRetention.SOURCE)
    annotation class TextDecoration {
        companion object {
            const val NONE = "none"
            const val UNDERLINE = "underline"
            const val OVERLINE = "overline"
            const val LINE_THROUGH = "line-through"
            const val BLINK = "blink"
        }
    }

    @StringDef(TextDirection.LTR, TextDirection.RTL)
    @Retention(AnnotationRetention.SOURCE)
    annotation class TextDirection {
        companion object {
            const val LTR = "ltr"
            const val RTL = "rtl"
        }
    }

    @StringDef(VectorEffect.NONE, VectorEffect.NON_SCALING_STROKE)
    @Retention(AnnotationRetention.SOURCE)
    annotation class VectorEffect {
        companion object {
            const val NONE = "none"
            const val NON_SCALING_STROKE = "non-scaling-stroke"
        }
    }

    @StringDef(RenderQuality.AUTO, RenderQuality.OPTIMIZE_QUALITY, RenderQuality.OPTIMIZE_SPEED)
    @Retention(AnnotationRetention.SOURCE)
    annotation class RenderQuality {
        companion object {
            const val AUTO = "auto"
            const val OPTIMIZE_QUALITY = "optimizeQuality"
            const val OPTIMIZE_SPEED = "optimizeSpeed"

            @RenderQuality
            fun fromString(value: String): String? =
                when (value) {
                    AUTO,
                    OPTIMIZE_QUALITY,
                    OPTIMIZE_SPEED -> value
                    else -> null
                }
        }
    }

    @StringDef(Isolation.AUTO, Isolation.ISOLATE)
    @Retention(AnnotationRetention.SOURCE)
    annotation class Isolation {
        companion object {
            const val AUTO = "auto"
            const val ISOLATE = "isolate"

            @Isolation
            fun fromString(value: String): String? =
                when (value) {
                    AUTO,
                    ISOLATE -> value
                    else -> null
                }
        }
    }

    @StringDef(ColorInterpolation.S_RGB, ColorInterpolation.LINEAR_RGB)
    @Retention(AnnotationRetention.SOURCE)
    annotation class ColorInterpolation {
        companion object {
            const val S_RGB = "sRGB"
            const val LINEAR_RGB = "linearRGB"
        }
    }

    @StringDef(
        CSSBlendMode.NORMAL,
        CSSBlendMode.MULTIPLY,
        CSSBlendMode.SCREEN,
        CSSBlendMode.OVERLAY,
        CSSBlendMode.DARKEN,
        CSSBlendMode.LIGHTEN,
        CSSBlendMode.COLOR_DODGE,
        CSSBlendMode.COLOR_BURN,
        CSSBlendMode.HARD_LIGHT,
        CSSBlendMode.SOFT_LIGHT,
        CSSBlendMode.DIFFERENCE,
        CSSBlendMode.EXCLUSION,
        CSSBlendMode.HUE,
        CSSBlendMode.SATURATION,
        CSSBlendMode.COLOR,
        CSSBlendMode.LUMINOSITY,
        CSSBlendMode.UNSUPPORTED,
    )
    @Retention(AnnotationRetention.SOURCE)
    annotation class CSSBlendMode {
        companion object {
            const val NORMAL = "normal"
            const val MULTIPLY = "multiply"
            const val SCREEN = "screen"
            const val OVERLAY = "overlay"
            const val DARKEN = "darken"
            const val LIGHTEN = "lighten"
            const val COLOR_DODGE = "color-dodge"
            const val COLOR_BURN = "color-burn"
            const val HARD_LIGHT = "hard-light"
            const val SOFT_LIGHT = "soft-light"
            const val DIFFERENCE = "difference"
            const val EXCLUSION = "exclusion"
            const val HUE = "hue"
            const val SATURATION = "saturation"
            const val COLOR = "color"
            const val LUMINOSITY = "luminosity"
            const val UNSUPPORTED = "UNSUPPORTED"

            @CSSBlendMode
            fun fromString(value: String): String =
                when (value) {
                    NORMAL,
                    MULTIPLY,
                    SCREEN,
                    OVERLAY,
                    DARKEN,
                    LIGHTEN,
                    COLOR_DODGE,
                    COLOR_BURN,
                    HARD_LIGHT,
                    SOFT_LIGHT,
                    DIFFERENCE,
                    EXCLUSION,
                    HUE,
                    SATURATION,
                    COLOR,
                    LUMINOSITY -> value
                    else -> UNSUPPORTED
                }
        }
    }

    @StringDef(FontKerning.AUTO, FontKerning.NORMAL, FontKerning.NONE)
    @Retention(AnnotationRetention.SOURCE)
    annotation class FontKerning {
        companion object {
            const val AUTO = "auto"
            const val NORMAL = "normal"
            const val NONE = "none"

            @FontKerning
            fun fromString(value: String): String? =
                when (value) {
                    AUTO,
                    NORMAL,
                    NONE -> value
                    else -> null
                }
        }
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
        vectorEffect = VectorEffect.NONE
        isolation = Isolation.AUTO
        mixBlendMode = CSSBlendMode.NORMAL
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
        private val DEFAULT_FONT_SIZE = Length(12f, SVGBase.Unit.PT)
        private val WHITE = Colour(0xffffffff.toInt())

        /** Returns a style that specifies the initial value of nearly all properties. */
        fun defaultStyle() = Style().apply { specifiedFlags = SPECIFIED_RESET }
    }
}
