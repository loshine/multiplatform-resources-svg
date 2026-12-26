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
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.Length
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.SvgElementBase
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.Unit as LengthUnit
import io.github.loshine.mrsvg.internal.androidsvg.utils.Style.CSSBlendMode
import io.github.loshine.mrsvg.internal.androidsvg.utils.Style.ColorInterpolation
import io.github.loshine.mrsvg.internal.androidsvg.utils.Style.FillRule
import io.github.loshine.mrsvg.internal.androidsvg.utils.Style.FontKerning
import io.github.loshine.mrsvg.internal.androidsvg.utils.Style.FontStyle
import io.github.loshine.mrsvg.internal.androidsvg.utils.Style.Isolation
import io.github.loshine.mrsvg.internal.androidsvg.utils.Style.LineCap
import io.github.loshine.mrsvg.internal.androidsvg.utils.Style.LineJoin
import io.github.loshine.mrsvg.internal.androidsvg.utils.Style.RenderQuality
import io.github.loshine.mrsvg.internal.androidsvg.utils.Style.TextAnchor
import io.github.loshine.mrsvg.internal.androidsvg.utils.Style.TextDecoration
import io.github.loshine.mrsvg.internal.androidsvg.utils.Style.TextDirection
import io.github.loshine.mrsvg.internal.androidsvg.utils.Style.VectorEffect

/** Unlike the pattern that CSSTextScanner uses, it doesn't match across lines. */
private val PATTERN_BLOCK_COMMENTS = Regex("/\\*.*?\\*/")

private const val NORMAL = "normal"

/** The system fonts, which we don't support */
private const val SYSTEM_FONTS = "|caption|icon|menu|message-box|small-caption|status-bar|"

private val fontSizeKeywords =
    mapOf(
        "xx-small" to Length(0.694f, LengthUnit.pt),
        "x-small" to Length(0.833f, LengthUnit.pt),
        "small" to Length(10.0f, LengthUnit.pt),
        "medium" to Length(12.0f, LengthUnit.pt),
        "large" to Length(14.4f, LengthUnit.pt),
        "x-large" to Length(17.3f, LengthUnit.pt),
        "xx-large" to Length(20.7f, LengthUnit.pt),
        "smaller" to Length(83.33f, LengthUnit.percent),
        "larger" to Length(120f, LengthUnit.percent),
    )

private val fontWeightKeywords =
    mapOf(
        NORMAL to Style.FONT_WEIGHT_NORMAL,
        "bold" to Style.FONT_WEIGHT_BOLD,
        "bolder" to Style.FONT_WEIGHT_BOLDER,
        "lighter" to Style.FONT_WEIGHT_LIGHTER,
    )

private val fontWidthKeywords =
    mapOf(
        "ultra-condensed" to 50f,
        "extra-condensed" to 62.5f,
        "condensed" to 75f,
        "semi-condensed" to 87.5f,
        NORMAL to Style.FONT_WIDTH_NORMAL,
        "semi-expanded" to 112.5f,
        "expanded" to 125f,
        "extra-expanded" to 150f,
        "ultra-expanded" to 200f,
    )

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

internal fun parseStyleAttribute(
    obj: SvgElementBase,
    attribute: SVGAttr,
    value: String,
) {
    when {
        attribute == SVGAttr.style -> parseStyle(obj, value)
        attribute == SVGAttr.`class` -> obj.classNames = CSSParser.parseClassAttribute(value)
        // Solid paint servers read baseStyle directly, even when only an id was given.
        obj !is SVGBase.SolidColor && attribute.isGeometryOrMetadata() -> return
        else -> {
            val style = obj.baseStyle ?: Style().also { obj.baseStyle = it }
            style.processStyleProperty(attribute, value, isFromAttribute = true)
        }
    }
}

/** Skip attributes consumed by the element parser before allocating a presentation style. */
private fun SVGAttr.isGeometryOrMetadata(): Boolean =
    when (this) {
        SVGAttr.viewBox,
        SVGAttr.preserveAspectRatio,
        SVGAttr.gradientTransform,
        SVGAttr.gradientUnits,
        SVGAttr.spreadMethod,
        SVGAttr.offset,
        SVGAttr.fx,
        SVGAttr.fy,
        SVGAttr.fr,
        SVGAttr.d,
        SVGAttr.pathLength,
        SVGAttr.points,
        SVGAttr.x,
        SVGAttr.y,
        SVGAttr.width,
        SVGAttr.height,
        SVGAttr.x1,
        SVGAttr.y1,
        SVGAttr.x2,
        SVGAttr.y2,
        SVGAttr.cx,
        SVGAttr.cy,
        SVGAttr.r,
        SVGAttr.rx,
        SVGAttr.ry,
        SVGAttr.transform,
        SVGAttr.UNSUPPORTED -> true // Includes id, already handled by the XML parser.
        else -> false
    }

/** Parse the 'style' attribute. */
internal fun parseStyle(obj: SvgElementBase, value: String) {
    val scan = CSSTextScanner(value.replace(PATTERN_BLOCK_COMMENTS, ""))

    while (!scan.empty()) {
        scan.skipWhitespace()
        val propertyName = scan.nextIdentifier()
        scan.skipWhitespace()
        if (scan.consume(';')) continue // Handle stray/extra separators gracefully
        if (!scan.consume(':')) break // Unrecoverable parse error

        scan.skipWhitespace()
        // Empty value. Just ignore this property and keep parsing
        val propertyValue = scan.nextPropertyValue() ?: continue
        scan.skipWhitespace()
        if (scan.empty() || scan.consume(';')) {
            val style = obj.style ?: Style().also { obj.style = it }
            style.processStyleProperty(SVGAttr.fromString(propertyName), propertyValue)
            scan.skipWhitespace()
        }
    }
}

/** For properties that only count as specified if parsing their value has succeeded. */
private fun Style.specifyIfValid(flag: Long, parsedValue: Any?) {
    if (parsedValue != null) specify(flag)
}

private fun Style.specifyFontVariation(axis: String, value: Float) {
    val settings =
        fontVariationSettings ?: CSSFontVariationSettings().also { fontVariationSettings = it }
    settings.addSetting(axis, value)
    specify(Style.SPECIFIED_FONT_VARIATION_SETTINGS)
}

/**
 * Sets the property with the given name, if there is one.
 *
 * @param isFromAttribute whether the property is a presentation attribute instead of CSS
 */
internal fun Style.processStyleProperty(
    attribute: SVGAttr,
    value: String,
    isFromAttribute: Boolean = false,
) {
    // The spec doesn't say how to handle empty style attributes. Our strategy is just to
    // ignore them.
    if (value.isEmpty() || value == "inherit") return

    when (attribute) {
        SVGAttr.fill -> {
            fill = parsePaintSpecifier(value)
            specify(Style.SPECIFIED_FILL)
        }
        SVGAttr.fill_rule -> {
            fillRule = parseFillRule(value)
            specifyIfValid(Style.SPECIFIED_FILL_RULE, fillRule)
        }
        SVGAttr.fill_opacity -> {
            fillOpacity = parseOpacity(value)
            specifyIfValid(Style.SPECIFIED_FILL_OPACITY, fillOpacity)
        }
        SVGAttr.stroke -> {
            stroke = parsePaintSpecifier(value)
            specify(Style.SPECIFIED_STROKE)
        }
        SVGAttr.stroke_opacity -> {
            strokeOpacity = parseOpacity(value)
            specifyIfValid(Style.SPECIFIED_STROKE_OPACITY, strokeOpacity)
        }
        SVGAttr.stroke_width ->
            ignoringErrors {
                strokeWidth = parseLength(value)
                specify(Style.SPECIFIED_STROKE_WIDTH)
            }
        SVGAttr.stroke_linecap -> {
            strokeLineCap = parseStrokeLineCap(value)
            specifyIfValid(Style.SPECIFIED_STROKE_LINECAP, strokeLineCap)
        }
        SVGAttr.stroke_linejoin -> {
            strokeLineJoin = parseStrokeLineJoin(value)
            specifyIfValid(Style.SPECIFIED_STROKE_LINEJOIN, strokeLineJoin)
        }
        SVGAttr.stroke_miterlimit ->
            ignoringErrors {
                strokeMiterLimit = parseFloat(value)
                specify(Style.SPECIFIED_STROKE_MITERLIMIT)
            }
        SVGAttr.stroke_dasharray if value == NONE -> {
            strokeDashArray = null
            specify(Style.SPECIFIED_STROKE_DASHARRAY)
        }
        SVGAttr.stroke_dasharray -> {
            strokeDashArray = parseStrokeDashArray(value)
            specifyIfValid(Style.SPECIFIED_STROKE_DASHARRAY, strokeDashArray)
        }
        SVGAttr.stroke_dashoffset ->
            ignoringErrors {
                strokeDashOffset = parseLength(value)
                specify(Style.SPECIFIED_STROKE_DASHOFFSET)
            }
        SVGAttr.opacity -> {
            opacity = parseOpacity(value)
            specify(Style.SPECIFIED_OPACITY)
        }
        SVGAttr.color -> {
            color = parseColour(value)
            specify(Style.SPECIFIED_COLOR)
        }
        SVGAttr.font if !isFromAttribute -> parseFont(this, value)
        SVGAttr.font_family -> {
            fontFamily = parseFontFamily(value)
            specifyIfValid(Style.SPECIFIED_FONT_FAMILY, fontFamily)
        }
        SVGAttr.font_size -> {
            fontSize = parseFontSize(value)
            specifyIfValid(Style.SPECIFIED_FONT_SIZE, fontSize)
        }
        SVGAttr.font_weight -> {
            val weight = parseFontWeight(value)
            fontWeight = weight
            if (weight != null) {
                specify(Style.SPECIFIED_FONT_WEIGHT)
                // Also mirror that setting in the font-variation-settings
                specifyFontVariation(CSSFontVariationSettings.VARIATION_WEIGHT, weight)
            }
        }
        SVGAttr.font_style -> {
            fontStyle = parseFontStyle(value) // FIXME support oblique-with-angle
            specifyIfValid(Style.SPECIFIED_FONT_STYLE, fontStyle)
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
                specify(Style.SPECIFIED_FONT_WIDTH)
                // Also mirror that setting in the font-variation-settings
                specifyFontVariation(CSSFontVariationSettings.VARIATION_WIDTH, width)
            }
        }
        SVGAttr.text_decoration -> {
            textDecoration = parseTextDecoration(value)
            specifyIfValid(Style.SPECIFIED_TEXT_DECORATION, textDecoration)
        }
        SVGAttr.direction -> {
            direction = parseTextDirection(value)
            specifyIfValid(Style.SPECIFIED_DIRECTION, direction)
        }
        SVGAttr.text_anchor -> {
            textAnchor = parseTextAnchor(value)
            specifyIfValid(Style.SPECIFIED_TEXT_ANCHOR, textAnchor)
        }
        SVGAttr.overflow -> {
            overflow = parseOverflow(value)
            specifyIfValid(Style.SPECIFIED_OVERFLOW, overflow)
        }
        SVGAttr.marker -> {
            markerStart = parseFunctionalIRI(value)
            markerMid = markerStart
            markerEnd = markerStart
            specify(
                Style.SPECIFIED_MARKER_START or
                    Style.SPECIFIED_MARKER_MID or
                    Style.SPECIFIED_MARKER_END,
            )
        }
        SVGAttr.marker_start -> {
            markerStart = parseFunctionalIRI(value)
            specify(Style.SPECIFIED_MARKER_START)
        }
        SVGAttr.marker_mid -> {
            markerMid = parseFunctionalIRI(value)
            specify(Style.SPECIFIED_MARKER_MID)
        }
        SVGAttr.marker_end -> {
            markerEnd = parseFunctionalIRI(value)
            specify(Style.SPECIFIED_MARKER_END)
        }
        SVGAttr.display if value in VALID_DISPLAY_VALUES -> {
            display = value != NONE
            specify(Style.SPECIFIED_DISPLAY)
        }
        SVGAttr.visibility if value in VALID_VISIBILITY_VALUES -> {
            visibility = value == "visible"
            specify(Style.SPECIFIED_VISIBILITY)
        }
        SVGAttr.stop_color -> {
            stopColor = parseSolidPaint(value)
            specify(Style.SPECIFIED_STOP_COLOR)
        }
        SVGAttr.stop_opacity -> {
            stopOpacity = parseOpacity(value)
            specify(Style.SPECIFIED_STOP_OPACITY)
        }
        SVGAttr.clip -> {
            clip = parseClip(value)
            specifyIfValid(Style.SPECIFIED_CLIP, clip)
        }
        SVGAttr.clip_path -> {
            clipPath = parseFunctionalIRI(value)
            specify(Style.SPECIFIED_CLIP_PATH)
        }
        SVGAttr.clip_rule -> {
            clipRule = parseFillRule(value)
            specify(Style.SPECIFIED_CLIP_RULE)
        }
        SVGAttr.mask -> {
            mask = parseFunctionalIRI(value)
            specify(Style.SPECIFIED_MASK)
        }
        SVGAttr.filter -> {
            filter = parseFunctionalIRI(value)
            specify(Style.SPECIFIED_FILTER)
        }
        SVGAttr.color_interpolation_filters -> {
            colorInterpolationFilters = parseColorInterpolation(value)
            specifyIfValid(Style.SPECIFIED_COLOR_INTERPOLATION_FILTERS, colorInterpolationFilters)
        }
        SVGAttr.flood_color -> {
            floodColor = parseSolidPaint(value)
            specify(Style.SPECIFIED_FLOOD_COLOR)
        }
        SVGAttr.flood_opacity -> {
            floodOpacity = parseOpacity(value)
            specifyIfValid(Style.SPECIFIED_FLOOD_OPACITY, floodOpacity)
        }
        SVGAttr.lighting_color -> {
            lightingColor = parseSolidPaint(value)
            specify(Style.SPECIFIED_LIGHTING_COLOR)
        }
        // SVG 1.2 Tiny
        SVGAttr.solid_color if isFromAttribute -> {
            solidColor = parseSolidPaint(value)
            specify(Style.SPECIFIED_SOLID_COLOR)
        }
        // SVG 1.2 Tiny
        SVGAttr.solid_opacity if isFromAttribute -> {
            solidOpacity = parseOpacity(value)
            specify(Style.SPECIFIED_SOLID_OPACITY)
        }
        // SVG 1.2 Tiny
        SVGAttr.viewport_fill -> {
            viewportFill = parseSolidPaint(value)
            specify(Style.SPECIFIED_VIEWPORT_FILL)
        }
        // SVG 1.2 Tiny
        SVGAttr.viewport_fill_opacity -> {
            viewportFillOpacity = parseOpacity(value)
            specify(Style.SPECIFIED_VIEWPORT_FILL_OPACITY)
        }
        SVGAttr.vector_effect -> {
            vectorEffect = parseVectorEffect(value)
            specifyIfValid(Style.SPECIFIED_VECTOR_EFFECT, vectorEffect)
        }
        SVGAttr.image_rendering -> {
            imageRendering = parseRenderQuality(value)
            specifyIfValid(Style.SPECIFIED_IMAGE_RENDERING, imageRendering)
        }
        SVGAttr.isolation if !isFromAttribute -> {
            isolation = parseIsolation(value)
            specifyIfValid(Style.SPECIFIED_ISOLATION, isolation)
        }
        SVGAttr.mix_blend_mode if !isFromAttribute -> {
            mixBlendMode = CSSBlendMode.fromString(value)
            specify(Style.SPECIFIED_MIX_BLEND_MODE)
        }
        SVGAttr.font_kerning if !isFromAttribute -> {
            fontKerning = CSSFontFeatureSettings.parseFontKerning(value)
            specifyIfValid(Style.SPECIFIED_FONT_KERNING, fontKerning)
        }
        SVGAttr.font_variant if !isFromAttribute ->
            CSSFontFeatureSettings.parseFontVariant(this, value)
        SVGAttr.font_variant_ligatures if !isFromAttribute -> {
            fontVariantLigatures = CSSFontFeatureSettings.parseVariantLigatures(value)
            specifyIfValid(Style.SPECIFIED_FONT_VARIANT_LIGATURES, fontVariantLigatures)
        }
        SVGAttr.font_variant_position if !isFromAttribute -> {
            fontVariantPosition = CSSFontFeatureSettings.parseVariantPosition(value)
            specifyIfValid(Style.SPECIFIED_FONT_VARIANT_POSITION, fontVariantPosition)
        }
        SVGAttr.font_variant_caps if !isFromAttribute -> {
            fontVariantCaps = CSSFontFeatureSettings.parseVariantCaps(value)
            specifyIfValid(Style.SPECIFIED_FONT_VARIANT_CAPS, fontVariantCaps)
        }
        SVGAttr.font_variant_numeric if !isFromAttribute -> {
            fontVariantNumeric = CSSFontFeatureSettings.parseVariantNumeric(value)
            specifyIfValid(Style.SPECIFIED_FONT_VARIANT_NUMERIC, fontVariantNumeric)
        }
        SVGAttr.font_variant_east_asian if !isFromAttribute -> {
            fontVariantEastAsian = CSSFontFeatureSettings.parseEastAsian(value)
            specifyIfValid(Style.SPECIFIED_FONT_VARIANT_EAST_ASIAN, fontVariantEastAsian)
        }
        SVGAttr.font_feature_settings if !isFromAttribute -> {
            fontFeatureSettings = CSSFontFeatureSettings.parseFontFeatureSettings(value)
            specifyIfValid(Style.SPECIFIED_FONT_FEATURE_SETTINGS, fontFeatureSettings)
        }
        SVGAttr.font_variation_settings if !isFromAttribute -> {
            val parsed = CSSFontVariationSettings.parseFontVariationSettings(value)
            val settings = fontVariationSettings ?: CSSFontVariationSettings()
            if (parsed != null) settings.applySettings(parsed)
            fontVariationSettings = settings
            specify(Style.SPECIFIED_FONT_VARIATION_SETTINGS)
        }
        SVGAttr.letter_spacing -> {
            letterSpacing = parseLetterOrWordSpacing(value)
            specifyIfValid(Style.SPECIFIED_LETTER_SPACING, letterSpacing)
        }
        SVGAttr.word_spacing -> {
            wordSpacing = parseLetterOrWordSpacing(value)
            specifyIfValid(Style.SPECIFIED_WORD_SPACING, wordSpacing)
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

/**
 * Parse a font attribute
 *
 * ```
 * [ [ <'font-style'> || <'font-variant'> || <'font-weight'> ]? <'font-size'> [ / <'line-height'> ]? <'font-family'> ] | caption | icon | menu | message-box | small-caption | status-bar | inherit
 * ```
 */
private fun parseFont(style: Style, value: String) {
    // Start by checking for the fixed size standard system font names
    if ("|$value|" in SYSTEM_FONTS) return

    var fontWeight: Float? = null
    var fontStyle: FontStyle? = null
    var fontWidth: Float? = null
    var isSmallCaps = false

    // First part: style/variant/weight (opt - one or more)
    val scan = TextScanner(value)
    var item: String
    while (true) {
        item = scan.nextToken('/') ?: return
        scan.skipWhitespace()
        if (fontWeight != null && fontStyle != null) break
        when {
            // indeterminate right now which of these this refers to
            item == NORMAL -> {}
            fontWeight == null && item in fontWeightKeywords ->
                fontWeight = fontWeightKeywords[item]
            fontStyle == null && parseFontStyle(item) != null -> fontStyle = parseFontStyle(item)
            // Must be a font-variant keyword?
            !isSmallCaps && item == CSSFontFeatureSettings.FONT_VARIANT_SMALL_CAPS ->
                isSmallCaps = true
            fontWidth == null && item in fontWidthKeywords -> fontWidth = fontWidthKeywords[item]
            // Not any of these. Break and try next section
            else -> break
        }
    }

    // Second part: font size (reqd) and line-height (opt)
    val fontSize = parseFontSize(item)

    // Check for line-height (which we don't support)
    if (scan.consume('/')) {
        scan.skipWhitespace()
        try {
            scan.nextToken()?.let(::parseLength)
        } catch (_: SVGParseException) {
            return
        }
        scan.skipWhitespace()
    }

    // Third part: font family. Upstream fails if it is missing.
    style.fontFamily = parseFontFamily(scan.restOfText()!!)
    style.fontSize = fontSize
    style.fontWeight = fontWeight ?: Style.FONT_WEIGHT_NORMAL
    style.fontStyle = fontStyle ?: FontStyle.normal
    style.fontWidth = fontWidth ?: Style.FONT_WIDTH_NORMAL
    style.fontKerning = FontKerning.auto
    style.setFontVariants(
        ligatures = CSSFontFeatureSettings.LIGATURES_NORMAL,
        position = CSSFontFeatureSettings.POSITION_ALL_OFF,
        caps =
            if (isSmallCaps) CSSFontFeatureSettings.SMALL_CAPS
            else CSSFontFeatureSettings.CAPS_ALL_OFF,
        numeric = CSSFontFeatureSettings.NUMERIC_ALL_OFF,
        eastAsian = CSSFontFeatureSettings.EAST_ASIAN_ALL_OFF,
    )
    style.fontFeatureSettings = CSSFontFeatureSettings.FONT_FEATURE_SETTINGS_NORMAL
    style.fontVariationSettings = null
    style.specify(
        Style.SPECIFIED_FONT_FAMILY or
            Style.SPECIFIED_FONT_SIZE or
            Style.SPECIFIED_FONT_WEIGHT or
            Style.SPECIFIED_FONT_STYLE or
            Style.SPECIFIED_FONT_WIDTH or
            Style.SPECIFIED_FONT_KERNING or
            Style.SPECIFIED_FONT_FEATURE_SETTINGS or
            Style.SPECIFIED_FONT_VARIATION_SETTINGS,
    )
}

/** Parse a font family list */
internal fun parseFontFamily(value: String): List<String>? {
    val scan = TextScanner(value)
    val fonts = buildList {
        while (!scan.empty()) {
            val font =
                scan.nextQuotedString() ?: scan.nextToken(',', allowWhitespace = true) ?: break
            add(font)
            scan.skipCommaWhitespace()
        }
    }
    return fonts.ifEmpty { null }
}

/** Parse a font size keyword or numerical value */
private fun parseFontSize(value: String): Length? =
    try {
        fontSizeKeywords[value] ?: parseLength(value)
    } catch (_: SVGParseException) {
        null
    }

/** Parse a font weight keyword or numerical value */
private fun parseFontWeight(value: String): Float? {
    fontWeightKeywords[value]?.let {
        return it
    }
    // Check for a number
    val scan = TextScanner(value)
    val weight = scan.nextFloat()
    scan.skipWhitespace()
    return weight.takeIf {
        scan.empty() && it >= Style.FONT_WEIGHT_MIN && it <= Style.FONT_WEIGHT_MAX
    }
}

/** Parse a font width/stretch keyword or numerical value */
private fun parseFontWidth(value: String): Float? {
    fontWidthKeywords[value]?.let {
        return it
    }
    // Check for a percentage value
    val scan = TextScanner(value)
    val width = scan.nextFloat()
    if (!scan.consume('%')) return null
    scan.skipWhitespace()
    // NaN is accepted, if there is only a percent sign
    return if (!scan.empty() || width < Style.FONT_WIDTH_MIN) null else width
}

/** Parse a font style keyword */
private fun parseFontStyle(value: String): FontStyle? = FontStyle.entries.find { it.name == value }

/** Parse a text decoration keyword */
private fun parseTextDecoration(value: String): TextDecoration? =
    when (value) {
        NONE -> TextDecoration.None
        "underline" -> TextDecoration.Underline
        "overline" -> TextDecoration.Overline
        "line-through" -> TextDecoration.LineThrough
        "blink" -> TextDecoration.Blink
        else -> null
    }

/** Parse a text direction keyword */
private fun parseTextDirection(value: String): TextDirection? =
    when (value) {
        "ltr" -> TextDirection.LTR
        "rtl" -> TextDirection.RTL
        else -> null
    }

/** Parse fill rule */
private fun parseFillRule(value: String): FillRule? =
    when (value) {
        "nonzero" -> FillRule.NonZero
        "evenodd" -> FillRule.EvenOdd
        else -> null
    }

/** Parse stroke-linecap */
private fun parseStrokeLineCap(value: String): LineCap? =
    when (value) {
        "butt" -> LineCap.Butt
        "round" -> LineCap.Round
        "square" -> LineCap.Square
        else -> null
    }

/** Parse stroke-linejoin */
private fun parseStrokeLineJoin(value: String): LineJoin? =
    when (value) {
        "miter" -> LineJoin.Miter
        "round" -> LineJoin.Round
        "bevel" -> LineJoin.Bevel
        else -> null
    }

/** Parse stroke-dasharray */
private fun parseStrokeDashArray(value: String): List<Length>? {
    val scan = TextScanner(value)
    var sum = 0f
    val dashes = buildList {
        do {
            val dash = scan.nextLength()
            if (dash == null || dash.isNegative) return null
            add(dash)
            sum += dash.value
            val isLast = scan.empty()
            scan.skipCommaWhitespace()
        } while (!isLast)
    }

    // Spec (section 11.4) says if the sum of dash lengths is zero, it should
    // be treated as "none" ie a solid stroke.
    return if (sum == 0f) null else dashes
}

/** Parse a text anchor keyword */
private fun parseTextAnchor(value: String): TextAnchor? =
    when (value) {
        "start" -> TextAnchor.Start
        "middle" -> TextAnchor.Middle
        "end" -> TextAnchor.End
        else -> null
    }

/** Parse an overflow keyword. Returns true if the overflow is visible. */
private fun parseOverflow(value: String): Boolean? =
    when (value) {
        "visible",
        "auto" -> true
        "hidden",
        "scroll" -> false
        else -> null
    }

/** Parse CSS clip shape (always a rect()) */
private fun parseClip(value: String): CSSClipRect? {
    if (!value.startsWith("rect(")) return null

    val scan = TextScanner(value.substring(5))
    val top = parseLengthOrAuto(scan)
    scan.skipCommaWhitespace()
    val right = parseLengthOrAuto(scan)
    scan.skipCommaWhitespace()
    val bottom = parseLengthOrAuto(scan)
    scan.skipCommaWhitespace()
    val left = parseLengthOrAuto(scan)

    scan.skipWhitespace()
    // Be forgiving. Allow missing ')'.
    if (!scan.consume(')') && !scan.empty()) return null

    return CSSClipRect(top, right, bottom, left)
}

private fun parseLengthOrAuto(scan: TextScanner): Length? =
    if (scan.consume("auto")) Length.ZERO else scan.nextLength()

/** Parse a vector effect keyword */
private fun parseVectorEffect(value: String): VectorEffect? =
    when (value) {
        NONE -> VectorEffect.None
        "non-scaling-stroke" -> VectorEffect.NonScalingStroke
        else -> null
    }

/** Parse a rendering quality property */
private fun parseRenderQuality(value: String): RenderQuality? =
    RenderQuality.entries.find { it.name == value }

/** Parse a color-interpolation-filters property */
private fun parseColorInterpolation(value: String): ColorInterpolation? =
    when (value) {
        "sRGB" -> ColorInterpolation.sRGB
        "auto",
        "linearRGB" -> ColorInterpolation.linearRGB
        else -> null
    }

/** Parse an isolation property */
private fun parseIsolation(value: String): Isolation? = Isolation.entries.find { it.name == value }

private fun parseLetterOrWordSpacing(value: String): Length? =
    if (value == NORMAL) {
        Length.ZERO
    } else {
        try {
            // Percent units were removed in SVG2 and are treated as an error.
            parseLength(value).takeIf { it.unit != LengthUnit.percent }
        } catch (_: SVGParseException) {
            null
        }
    }
