/*
   Copyright 2013 Paul LeBeau, Cave Rock Software Ltd.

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

import androidx.annotation.IntDef

/** Supported SVG attributes. XML and CSS use the same keyword lookup. */
@IntDef(
    SVGAttr.CLASS,
    SVGAttr.CLIP,
    SVGAttr.CLIP_PATH,
    SVGAttr.CLIP_PATH_UNITS,
    SVGAttr.CLIP_RULE,
    SVGAttr.COLOR,
    SVGAttr.COLOR_INTERPOLATION_FILTERS,
    SVGAttr.CX,
    SVGAttr.CY,
    SVGAttr.DIRECTION,
    SVGAttr.DX,
    SVGAttr.DY,
    SVGAttr.FX,
    SVGAttr.FY,
    SVGAttr.FR,
    SVGAttr.D,
    SVGAttr.DISPLAY,
    SVGAttr.FILL,
    SVGAttr.FILL_RULE,
    SVGAttr.FILL_OPACITY,
    SVGAttr.FILTER,
    SVGAttr.FLOOD_COLOR,
    SVGAttr.FLOOD_OPACITY,
    SVGAttr.FONT,
    SVGAttr.FONT_FAMILY,
    SVGAttr.FONT_FEATURE_SETTINGS,
    SVGAttr.FONT_SIZE,
    SVGAttr.FONT_STRETCH,
    SVGAttr.FONT_WIDTH,
    SVGAttr.FONT_STYLE,
    SVGAttr.FONT_WEIGHT,
    SVGAttr.FONT_KERNING,
    SVGAttr.FONT_VARIANT,
    SVGAttr.FONT_VARIANT_LIGATURES,
    SVGAttr.FONT_VARIANT_POSITION,
    SVGAttr.FONT_VARIANT_CAPS,
    SVGAttr.FONT_VARIANT_NUMERIC,
    SVGAttr.FONT_VARIANT_EAST_ASIAN,
    SVGAttr.FONT_VARIATION_SETTINGS,
    SVGAttr.GRADIENT_TRANSFORM,
    SVGAttr.GRADIENT_UNITS,
    SVGAttr.HEIGHT,
    SVGAttr.HREF,
    SVGAttr.IMAGE_RENDERING,
    SVGAttr.ISOLATION,
    SVGAttr.LETTER_SPACING,
    SVGAttr.LIGHTING_COLOR,
    SVGAttr.MARKER,
    SVGAttr.MARKER_START,
    SVGAttr.MARKER_MID,
    SVGAttr.MARKER_END,
    SVGAttr.MARKER_HEIGHT,
    SVGAttr.MARKER_UNITS,
    SVGAttr.MARKER_WIDTH,
    SVGAttr.MASK,
    SVGAttr.MASK_CONTENT_UNITS,
    SVGAttr.MASK_UNITS,
    SVGAttr.MEDIA,
    SVGAttr.MIX_BLEND_MODE,
    SVGAttr.OFFSET,
    SVGAttr.OPACITY,
    SVGAttr.ORIENT,
    SVGAttr.OVERFLOW,
    SVGAttr.PATH_LENGTH,
    SVGAttr.PATTERN_CONTENT_UNITS,
    SVGAttr.PATTERN_TRANSFORM,
    SVGAttr.PATTERN_UNITS,
    SVGAttr.POINTS,
    SVGAttr.PRESERVE_ASPECT_RATIO,
    SVGAttr.R,
    SVGAttr.REF_X,
    SVGAttr.REF_Y,
    SVGAttr.REQUIRED_FEATURES,
    SVGAttr.REQUIRED_EXTENSIONS,
    SVGAttr.REQUIRED_FORMATS,
    SVGAttr.REQUIRED_FONTS,
    SVGAttr.RX,
    SVGAttr.RY,
    SVGAttr.SOLID_COLOR,
    SVGAttr.SOLID_OPACITY,
    SVGAttr.SPREAD_METHOD,
    SVGAttr.START_OFFSET,
    SVGAttr.STOP_COLOR,
    SVGAttr.STOP_OPACITY,
    SVGAttr.STROKE,
    SVGAttr.STROKE_DASHARRAY,
    SVGAttr.STROKE_DASHOFFSET,
    SVGAttr.STROKE_LINECAP,
    SVGAttr.STROKE_LINEJOIN,
    SVGAttr.STROKE_MITERLIMIT,
    SVGAttr.STROKE_OPACITY,
    SVGAttr.STROKE_WIDTH,
    SVGAttr.STYLE,
    SVGAttr.SYSTEM_LANGUAGE,
    SVGAttr.TEXT_ANCHOR,
    SVGAttr.TEXT_DECORATION,
    SVGAttr.TRANSFORM,
    SVGAttr.TYPE,
    SVGAttr.VECTOR_EFFECT,
    SVGAttr.VIEW_BOX,
    SVGAttr.WIDTH,
    SVGAttr.WORD_SPACING,
    SVGAttr.X,
    SVGAttr.Y,
    SVGAttr.X1,
    SVGAttr.Y1,
    SVGAttr.X2,
    SVGAttr.Y2,
    SVGAttr.VIEWPORT_FILL,
    SVGAttr.VIEWPORT_FILL_OPACITY,
    SVGAttr.VISIBILITY,
    SVGAttr.UNSUPPORTED,
)
@Retention(AnnotationRetention.SOURCE)
internal annotation class SVGAttr {
    companion object {
        const val CLASS = 0
        const val CLIP = 1
        const val CLIP_PATH = 2
        const val CLIP_PATH_UNITS = 3
        const val CLIP_RULE = 4
        const val COLOR = 5
        const val COLOR_INTERPOLATION_FILTERS = 6
        const val CX = 7
        const val CY = 8
        const val DIRECTION = 9
        const val DX = 10
        const val DY = 11
        const val FX = 12
        const val FY = 13
        const val FR = 14
        const val D = 15
        const val DISPLAY = 16
        const val FILL = 17
        const val FILL_RULE = 18
        const val FILL_OPACITY = 19
        const val FILTER = 20
        const val FLOOD_COLOR = 21
        const val FLOOD_OPACITY = 22
        const val FONT = 23
        const val FONT_FAMILY = 24
        const val FONT_FEATURE_SETTINGS = 25
        const val FONT_SIZE = 26
        const val FONT_STRETCH = 27
        const val FONT_WIDTH = 28
        const val FONT_STYLE = 29
        const val FONT_WEIGHT = 30
        const val FONT_KERNING = 31
        const val FONT_VARIANT = 32
        const val FONT_VARIANT_LIGATURES = 33
        const val FONT_VARIANT_POSITION = 34
        const val FONT_VARIANT_CAPS = 35
        const val FONT_VARIANT_NUMERIC = 36
        const val FONT_VARIANT_EAST_ASIAN = 37
        const val FONT_VARIATION_SETTINGS = 38
        const val GRADIENT_TRANSFORM = 39
        const val GRADIENT_UNITS = 40
        const val HEIGHT = 41
        const val HREF = 42
        const val IMAGE_RENDERING = 43
        const val ISOLATION = 44
        const val LETTER_SPACING = 45
        const val LIGHTING_COLOR = 46
        const val MARKER = 47
        const val MARKER_START = 48
        const val MARKER_MID = 49
        const val MARKER_END = 50
        const val MARKER_HEIGHT = 51
        const val MARKER_UNITS = 52
        const val MARKER_WIDTH = 53
        const val MASK = 54
        const val MASK_CONTENT_UNITS = 55
        const val MASK_UNITS = 56
        const val MEDIA = 57
        const val MIX_BLEND_MODE = 58
        const val OFFSET = 59
        const val OPACITY = 60
        const val ORIENT = 61
        const val OVERFLOW = 62
        const val PATH_LENGTH = 63
        const val PATTERN_CONTENT_UNITS = 64
        const val PATTERN_TRANSFORM = 65
        const val PATTERN_UNITS = 66
        const val POINTS = 67
        const val PRESERVE_ASPECT_RATIO = 68
        const val R = 69
        const val REF_X = 70
        const val REF_Y = 71
        const val REQUIRED_FEATURES = 72
        const val REQUIRED_EXTENSIONS = 73
        const val REQUIRED_FORMATS = 74
        const val REQUIRED_FONTS = 75
        const val RX = 76
        const val RY = 77
        const val SOLID_COLOR = 78
        const val SOLID_OPACITY = 79
        const val SPREAD_METHOD = 80
        const val START_OFFSET = 81
        const val STOP_COLOR = 82
        const val STOP_OPACITY = 83
        const val STROKE = 84
        const val STROKE_DASHARRAY = 85
        const val STROKE_DASHOFFSET = 86
        const val STROKE_LINECAP = 87
        const val STROKE_LINEJOIN = 88
        const val STROKE_MITERLIMIT = 89
        const val STROKE_OPACITY = 90
        const val STROKE_WIDTH = 91
        const val STYLE = 92
        const val SYSTEM_LANGUAGE = 93
        const val TEXT_ANCHOR = 94
        const val TEXT_DECORATION = 95
        const val TRANSFORM = 96
        const val TYPE = 97
        const val VECTOR_EFFECT = 98
        const val VIEW_BOX = 99
        const val WIDTH = 100
        const val WORD_SPACING = 101
        const val X = 102
        const val Y = 103
        const val X1 = 104
        const val Y1 = 105
        const val X2 = 106
        const val Y2 = 107
        const val VIEWPORT_FILL = 108
        const val VIEWPORT_FILL_OPACITY = 109
        const val VISIBILITY = 110
        const val UNSUPPORTED = 111

        private val byName =
            hashMapOf(
                "class" to CLASS,
                "clip" to CLIP,
                "clip-path" to CLIP_PATH,
                "clipPathUnits" to CLIP_PATH_UNITS,
                "clip-rule" to CLIP_RULE,
                "color" to COLOR,
                "color-interpolation-filters" to COLOR_INTERPOLATION_FILTERS,
                "cx" to CX,
                "cy" to CY,
                "direction" to DIRECTION,
                "dx" to DX,
                "dy" to DY,
                "fx" to FX,
                "fy" to FY,
                "fr" to FR,
                "d" to D,
                "display" to DISPLAY,
                "fill" to FILL,
                "fill-rule" to FILL_RULE,
                "fill-opacity" to FILL_OPACITY,
                "filter" to FILTER,
                "flood-color" to FLOOD_COLOR,
                "flood-opacity" to FLOOD_OPACITY,
                "font" to FONT,
                "font-family" to FONT_FAMILY,
                "font-feature-settings" to FONT_FEATURE_SETTINGS,
                "font-size" to FONT_SIZE,
                "font-stretch" to FONT_STRETCH,
                "font-width" to FONT_WIDTH,
                "font-style" to FONT_STYLE,
                "font-weight" to FONT_WEIGHT,
                "font-kerning" to FONT_KERNING,
                "font-variant" to FONT_VARIANT,
                "font-variant-ligatures" to FONT_VARIANT_LIGATURES,
                "font-variant-position" to FONT_VARIANT_POSITION,
                "font-variant-caps" to FONT_VARIANT_CAPS,
                "font-variant-numeric" to FONT_VARIANT_NUMERIC,
                "font-variant-east-asian" to FONT_VARIANT_EAST_ASIAN,
                "font-variation-settings" to FONT_VARIATION_SETTINGS,
                "gradientTransform" to GRADIENT_TRANSFORM,
                "gradientUnits" to GRADIENT_UNITS,
                "height" to HEIGHT,
                "href" to HREF,
                "image-rendering" to IMAGE_RENDERING,
                "isolation" to ISOLATION,
                "letter-spacing" to LETTER_SPACING,
                "lighting-color" to LIGHTING_COLOR,
                "marker" to MARKER,
                "marker-start" to MARKER_START,
                "marker-mid" to MARKER_MID,
                "marker-end" to MARKER_END,
                "markerHeight" to MARKER_HEIGHT,
                "markerUnits" to MARKER_UNITS,
                "markerWidth" to MARKER_WIDTH,
                "mask" to MASK,
                "maskContentUnits" to MASK_CONTENT_UNITS,
                "maskUnits" to MASK_UNITS,
                "media" to MEDIA,
                "mix-blend-mode" to MIX_BLEND_MODE,
                "offset" to OFFSET,
                "opacity" to OPACITY,
                "orient" to ORIENT,
                "overflow" to OVERFLOW,
                "pathLength" to PATH_LENGTH,
                "patternContentUnits" to PATTERN_CONTENT_UNITS,
                "patternTransform" to PATTERN_TRANSFORM,
                "patternUnits" to PATTERN_UNITS,
                "points" to POINTS,
                "preserveAspectRatio" to PRESERVE_ASPECT_RATIO,
                "r" to R,
                "refX" to REF_X,
                "refY" to REF_Y,
                "requiredFeatures" to REQUIRED_FEATURES,
                "requiredExtensions" to REQUIRED_EXTENSIONS,
                "requiredFormats" to REQUIRED_FORMATS,
                "requiredFonts" to REQUIRED_FONTS,
                "rx" to RX,
                "ry" to RY,
                "solid-color" to SOLID_COLOR,
                "solid-opacity" to SOLID_OPACITY,
                "spreadMethod" to SPREAD_METHOD,
                "startOffset" to START_OFFSET,
                "stop-color" to STOP_COLOR,
                "stop-opacity" to STOP_OPACITY,
                "stroke" to STROKE,
                "stroke-dasharray" to STROKE_DASHARRAY,
                "stroke-dashoffset" to STROKE_DASHOFFSET,
                "stroke-linecap" to STROKE_LINECAP,
                "stroke-linejoin" to STROKE_LINEJOIN,
                "stroke-miterlimit" to STROKE_MITERLIMIT,
                "stroke-opacity" to STROKE_OPACITY,
                "stroke-width" to STROKE_WIDTH,
                "style" to STYLE,
                "systemLanguage" to SYSTEM_LANGUAGE,
                "text-anchor" to TEXT_ANCHOR,
                "text-decoration" to TEXT_DECORATION,
                "transform" to TRANSFORM,
                "type" to TYPE,
                "vector-effect" to VECTOR_EFFECT,
                "viewBox" to VIEW_BOX,
                "width" to WIDTH,
                "word-spacing" to WORD_SPACING,
                "x" to X,
                "y" to Y,
                "x1" to X1,
                "y1" to Y1,
                "x2" to X2,
                "y2" to Y2,
                "viewport-fill" to VIEWPORT_FILL,
                "viewport-fill-opacity" to VIEWPORT_FILL_OPACITY,
                "visibility" to VISIBILITY,
            )

        @SVGAttr fun fromString(name: String?): Int = byName[name] ?: UNSUPPORTED

        // Only used in parse errors. Avoid a second lookup table on the normal path.
        fun nameOf(@SVGAttr attribute: Int): String =
            byName.entries.firstOrNull { it.value == attribute }?.key ?: "UNSUPPORTED"
    }
}
