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

import android.graphics.Matrix
import io.github.loshine.mrsvg.internal.androidsvg.SVGParseException
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.Box
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.Colour
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.CurrentColor
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.Length
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.PaintReference
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.SolidPaint
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.SvgPaint
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.Unit as LengthUnit
import kotlin.math.tan

private const val OPAQUE = 0xff000000.toInt()

// Special attribute keywords
internal const val NONE = "none"
private const val CURRENTCOLOR = "currentColor"

/** Only initialised when first used */
private object ColourKeywords {
    private val rgbByKeyword =
        mapOf(
            "aliceblue" to 0xf0f8ff,
            "antiquewhite" to 0xfaebd7,
            "aqua" to 0x00ffff,
            "aquamarine" to 0x7fffd4,
            "azure" to 0xf0ffff,
            "beige" to 0xf5f5dc,
            "bisque" to 0xffe4c4,
            "black" to 0x000000,
            "blanchedalmond" to 0xffebcd,
            "blue" to 0x0000ff,
            "blueviolet" to 0x8a2be2,
            "brown" to 0xa52a2a,
            "burlywood" to 0xdeb887,
            "cadetblue" to 0x5f9ea0,
            "chartreuse" to 0x7fff00,
            "chocolate" to 0xd2691e,
            "coral" to 0xff7f50,
            "cornflowerblue" to 0x6495ed,
            "cornsilk" to 0xfff8dc,
            "crimson" to 0xdc143c,
            "cyan" to 0x00ffff,
            "darkblue" to 0x00008b,
            "darkcyan" to 0x008b8b,
            "darkgoldenrod" to 0xb8860b,
            "darkgray" to 0xa9a9a9,
            "darkgreen" to 0x006400,
            "darkgrey" to 0xa9a9a9,
            "darkkhaki" to 0xbdb76b,
            "darkmagenta" to 0x8b008b,
            "darkolivegreen" to 0x556b2f,
            "darkorange" to 0xff8c00,
            "darkorchid" to 0x9932cc,
            "darkred" to 0x8b0000,
            "darksalmon" to 0xe9967a,
            "darkseagreen" to 0x8fbc8f,
            "darkslateblue" to 0x483d8b,
            "darkslategray" to 0x2f4f4f,
            "darkslategrey" to 0x2f4f4f,
            "darkturquoise" to 0x00ced1,
            "darkviolet" to 0x9400d3,
            "deeppink" to 0xff1493,
            "deepskyblue" to 0x00bfff,
            "dimgray" to 0x696969,
            "dimgrey" to 0x696969,
            "dodgerblue" to 0x1e90ff,
            "firebrick" to 0xb22222,
            "floralwhite" to 0xfffaf0,
            "forestgreen" to 0x228b22,
            "fuchsia" to 0xff00ff,
            "gainsboro" to 0xdcdcdc,
            "ghostwhite" to 0xf8f8ff,
            "gold" to 0xffd700,
            "goldenrod" to 0xdaa520,
            "gray" to 0x808080,
            "green" to 0x008000,
            "greenyellow" to 0xadff2f,
            "grey" to 0x808080,
            "honeydew" to 0xf0fff0,
            "hotpink" to 0xff69b4,
            "indianred" to 0xcd5c5c,
            "indigo" to 0x4b0082,
            "ivory" to 0xfffff0,
            "khaki" to 0xf0e68c,
            "lavender" to 0xe6e6fa,
            "lavenderblush" to 0xfff0f5,
            "lawngreen" to 0x7cfc00,
            "lemonchiffon" to 0xfffacd,
            "lightblue" to 0xadd8e6,
            "lightcoral" to 0xf08080,
            "lightcyan" to 0xe0ffff,
            "lightgoldenrodyellow" to 0xfafad2,
            "lightgray" to 0xd3d3d3,
            "lightgreen" to 0x90ee90,
            "lightgrey" to 0xd3d3d3,
            "lightpink" to 0xffb6c1,
            "lightsalmon" to 0xffa07a,
            "lightseagreen" to 0x20b2aa,
            "lightskyblue" to 0x87cefa,
            "lightslategray" to 0x778899,
            "lightslategrey" to 0x778899,
            "lightsteelblue" to 0xb0c4de,
            "lightyellow" to 0xffffe0,
            "lime" to 0x00ff00,
            "limegreen" to 0x32cd32,
            "linen" to 0xfaf0e6,
            "magenta" to 0xff00ff,
            "maroon" to 0x800000,
            "mediumaquamarine" to 0x66cdaa,
            "mediumblue" to 0x0000cd,
            "mediumorchid" to 0xba55d3,
            "mediumpurple" to 0x9370db,
            "mediumseagreen" to 0x3cb371,
            "mediumslateblue" to 0x7b68ee,
            "mediumspringgreen" to 0x00fa9a,
            "mediumturquoise" to 0x48d1cc,
            "mediumvioletred" to 0xc71585,
            "midnightblue" to 0x191970,
            "mintcream" to 0xf5fffa,
            "mistyrose" to 0xffe4e1,
            "moccasin" to 0xffe4b5,
            "navajowhite" to 0xffdead,
            "navy" to 0x000080,
            "oldlace" to 0xfdf5e6,
            "olive" to 0x808000,
            "olivedrab" to 0x6b8e23,
            "orange" to 0xffa500,
            "orangered" to 0xff4500,
            "orchid" to 0xda70d6,
            "palegoldenrod" to 0xeee8aa,
            "palegreen" to 0x98fb98,
            "paleturquoise" to 0xafeeee,
            "palevioletred" to 0xdb7093,
            "papayawhip" to 0xffefd5,
            "peachpuff" to 0xffdab9,
            "peru" to 0xcd853f,
            "pink" to 0xffc0cb,
            "plum" to 0xdda0dd,
            "powderblue" to 0xb0e0e6,
            "purple" to 0x800080,
            "rebeccapurple" to 0x663399,
            "red" to 0xff0000,
            "rosybrown" to 0xbc8f8f,
            "royalblue" to 0x4169e1,
            "saddlebrown" to 0x8b4513,
            "salmon" to 0xfa8072,
            "sandybrown" to 0xf4a460,
            "seagreen" to 0x2e8b57,
            "seashell" to 0xfff5ee,
            "sienna" to 0xa0522d,
            "silver" to 0xc0c0c0,
            "skyblue" to 0x87ceeb,
            "slateblue" to 0x6a5acd,
            "slategray" to 0x708090,
            "slategrey" to 0x708090,
            "snow" to 0xfffafa,
            "springgreen" to 0x00ff7f,
            "steelblue" to 0x4682b4,
            "tan" to 0xd2b48c,
            "teal" to 0x008080,
            "thistle" to 0xd8bfd8,
            "tomato" to 0xff6347,
            "turquoise" to 0x40e0d0,
            "violet" to 0xee82ee,
            "wheat" to 0xf5deb3,
            "white" to 0xffffff,
            "whitesmoke" to 0xf5f5f5,
            "yellow" to 0xffff00,
            "yellowgreen" to 0x9acd32,
        )

    fun get(keyword: String): Colour? =
        when (keyword) {
            // Not the singleton, which means that there is no paint at all
            "transparent" -> Colour(0)
            else -> rgbByKeyword[keyword]?.let { Colour(OPAQUE or it) }
        }
}

/**
 * Parse an SVG 'Length' value (usually a coordinate).
 *
 * Spec says: `length ::= number ("em" | "ex" | "px" | "in" | "cm" | "mm" | "pt" | "pc" | "%")?`
 */
internal fun parseLength(value: String): Length {
    if (value.isEmpty()) throw SVGParseException("Invalid length value (empty string)")

    val end: Int
    @LengthUnit val unit: Int
    val last = value.last()
    if (last == '%') {
        end = value.length - 1
        unit = LengthUnit.PERCENT
    } else if (value.length > 2 && last.isLetter() && value[value.lastIndex - 1].isLetter()) {
        end = value.length - 2
        val name = value.substring(end).lowercase()
        unit =
            LengthUnit.fromString(name)
                ?: throw SVGParseException("Invalid length unit specifier: $value")
    } else {
        end = value.length
        unit = LengthUnit.PX
    }
    return Length(parseFloat(value, end), unit)
}

internal fun parseNonNegativeLength(
    value: String,
    tag: String,
    @SVGAttr attribute: Int,
): Length {
    val length = parseLength(value)
    if (length.isNegative) {
        throw SVGParseException(
            "Invalid <$tag> element. ${SVGAttr.nameOf(attribute)} cannot be negative",
        )
    }
    return length
}

/** Parse a list of Length/Coords */
internal fun parseLengthList(value: String): List<Length> {
    if (value.isEmpty()) throw SVGParseException("Invalid length list (empty string)")

    val scan = TextScanner(value)
    return buildList {
        while (!scan.empty()) {
            add(
                scan.nextLength()
                    ?: throw SVGParseException(
                        "Invalid length list value: ${scan.ahead()}",
                    ),
            )
            scan.skipCommaWhitespace()
        }
    }
}

/** Parse a generic float value. */
internal fun parseFloat(value: String): Float {
    if (value.isEmpty()) throw SVGParseException("Invalid float value (empty string)")
    return parseFloat(value, value.length)
}

/** Parses the first [end] characters. Anything that follows a valid number is ignored. */
internal fun parseFloat(value: String, end: Int): Float {
    val number = NumberParser().parseNumber(value, 0, end)
    if (number.isNaN()) throw SVGParseException("Invalid float value: $value")
    return number
}

/** Parse an opacity value (a float clamped to the range 0..1). */
internal fun parseOpacity(value: String): Float? =
    try {
        parseFloat(value).coerceIn(0f, 1f)
    } catch (_: SVGParseException) {
        null
    }

/** Parse one of the attributes that select a coordinate system. */
internal fun parseUnitsAreUser(
    value: String,
    @SVGAttr attribute: Int,
    otherUnits: String = "objectBoundingBox",
): Boolean =
    when (value) {
        "userSpaceOnUse" -> true
        otherUnits -> false
        else -> throw SVGParseException("Invalid value for attribute ${SVGAttr.nameOf(attribute)}")
    }

/** Parse a viewBox attribute. */
internal fun parseViewBox(value: String): Box {
    val numbers = TextScanner(value).nextFloats(4)
    if (numbers.any { it.isNaN() }) {
        throw SVGParseException("Invalid viewBox definition - should have four numbers")
    }
    val (minX, minY, width, height) = numbers
    if (width < 0) throw SVGParseException("Invalid viewBox. width cannot be negative")
    if (height < 0) throw SVGParseException("Invalid viewBox. height cannot be negative")
    return Box(minX, minY, width, height)
}

/** Parse a paint specifier such as in the fill and stroke attributes. */
internal fun parsePaintSpecifier(value: String): SvgPaint {
    if (!value.startsWith("url(")) return parseColourSpecifier(value)

    val closeBracket = value.indexOf(')')
    if (closeBracket == -1) return PaintReference(value.substring(4).javaTrim(), null)

    val fallback = value.substring(closeBracket + 1).javaTrim()
    return PaintReference(
        href = value.substring(4, closeBracket).javaTrim(),
        fallback = if (fallback.isEmpty()) null else parseColourSpecifier(fallback),
    )
}

internal fun String.javaTrim(): String = trim { it <= ' ' }

private fun parseColourSpecifier(value: String): SolidPaint =
    if (value == NONE) Colour.TRANSPARENT else parseSolidPaint(value)

/** Parse a colour definition or 'currentColor'. */
internal fun parseSolidPaint(value: String): SolidPaint =
    if (value == CURRENTCOLOR) CurrentColor else parseColour(value)

/** Parse a colour definition. Black if it is invalid. */
internal fun parseColour(value: String): Colour {
    if (value[0] == '#') return parseHexColour(value)

    val lowerCase = value.lowercase()
    // In CSS Color 4, these are synonyms, and the alpha parameter is optional in both
    // cases.
    return when {
        lowerCase.startsWith("rgb(") -> parseRgbColour(value.substring(4))
        lowerCase.startsWith("rgba(") -> parseRgbColour(value.substring(5))
        lowerCase.startsWith("hsl(") -> parseHslColour(value.substring(4))
        lowerCase.startsWith("hsla(") -> parseHslColour(value.substring(5))
        // Must be a colour keyword
        else -> ColourKeywords.get(lowerCase)
    } ?: Colour.BLACK
}

private fun parseHexColour(value: String): Colour {
    val hex = IntegerParser.parseHex(value, 1, value.length) ?: return Colour.BLACK
    val digits = hex.value
    return when (hex.endPos) {
        4 -> {
            val r = digits and 0xf00
            val g = digits and 0x0f0
            val b = digits and 0x00f
            Colour(
                OPAQUE or (r shl 12) or (r shl 8) or (g shl 8) or (g shl 4) or (b shl 4) or b,
            )
        }
        5 -> {
            val r = digits and 0xf000
            val g = digits and 0x0f00
            val b = digits and 0x00f0
            val a = digits and 0x000f
            Colour(
                (a shl 28) or
                    (a shl 24) or
                    (r shl 8) or
                    (r shl 4) or
                    (g shl 4) or
                    g or
                    b or
                    (b shr 4),
            )
        }
        7 -> Colour(OPAQUE or digits)
        9 -> Colour((digits shl 24) or (digits ushr 8))
        // Hex value had bad length for a colour
        else -> Colour.BLACK
    }
}

/** Parse the parameters of an rgb() or rgba() colour. */
private fun parseRgbColour(parameters: String): Colour? =
    parseColourParameters(
        parameters,
        nextComponent = {
            val value = nextFloat()
            if (!value.isNaN() && consume('%')) (value * 256) / 100 else value
        },
        toRgb = { r, g, b -> (clamp255(r) shl 16) or (clamp255(g) shl 8) or clamp255(b) },
    )

/** Parse the parameters of an hsl() or hsla() colour. */
private fun parseHslColour(parameters: String): Colour? =
    parseColourParameters(
        parameters,
        nextComponent = { index ->
            val value = nextFloat()
            when {
                value.isNaN() -> Float.NaN
                index == 0 -> value.also { consume("deg") } // Optional units
                consume('%') -> value
                else -> Float.NaN
            }
        },
        toRgb = ::hslToRgb,
    )

/** Parses 3 components and an optional alpha. Returns null if there is an error. */
private inline fun parseColourParameters(
    parameters: String,
    nextComponent: TextScanner.(index: Int) -> Float,
    toRgb: (Float, Float, Float) -> Int,
): Colour? {
    val scan = TextScanner(parameters)
    val first = scan.nextComponent(0)
    if (first.isNaN()) return null

    // If there is a comma, then it is the "legacy" format: rgb(r, g, b, a?).
    // Otherwise we assume it is the new format: rgb[a?](r g b / a?).
    val isLegacyCSSColor3 = scan.skipCommaWhitespace()

    val second = scan.nextComponent(1)
    if (second.isNaN()) return null
    if (isLegacyCSSColor3) {
        if (!scan.skipCommaWhitespace()) return null
    } else {
        scan.skipWhitespace()
    }

    val third = scan.nextComponent(2)
    if (third.isNaN()) return null

    // Now look for optional alpha
    var alpha = Float.NaN
    if (isLegacyCSSColor3) {
        if (scan.skipCommaWhitespace()) alpha = scan.nextFloat()
    } else {
        scan.skipWhitespace()
        if (scan.consume('/')) {
            scan.skipWhitespace()
            alpha = scan.nextFloat()
        }
    }
    scan.skipWhitespace()
    if (!scan.consume(')')) return null

    val alphaBits = if (alpha.isNaN()) OPAQUE else clamp255(alpha * 256) shl 24
    return Colour(alphaBits or toRgb(first, second, third))
}

/** Clamp a float to the range 0..255 */
private fun clamp255(value: Float): Int = Math.round(value.coerceIn(0f, 255f))

/** Hue (degrees), saturation [0, 100], lightness [0, 100] */
private fun hslToRgb(hueDegrees: Float, saturation: Float, lightness: Float): Int {
    // positive modulo (ie. -10 => 350)
    val positiveHue = if (hueDegrees >= 0f) hueDegrees % 360f else (hueDegrees % 360f) + 360f
    val hue = positiveHue / 60f // [0, 360] -> [0, 6]
    val sat = (saturation / 100f).coerceIn(0f, 1f)
    val light = (lightness / 100f).coerceIn(0f, 1f)
    val t2 = if (light <= 0.5f) light * (sat + 1f) else light + sat - (light * sat)
    val t1 = light * 2f - t2
    val r = hueToRgb(t1, t2, hue + 2f)
    val g = hueToRgb(t1, t2, hue)
    val b = hueToRgb(t1, t2, hue - 2f)
    return (clamp255(r * 256f) shl 16) or (clamp255(g * 256f) shl 8) or clamp255(b * 256f)
}

private fun hueToRgb(t1: Float, t2: Float, unboundedHue: Float): Float {
    var hue = unboundedHue
    if (hue < 0f) hue += 6f
    if (hue >= 6f) hue -= 6f
    return when {
        hue < 1f -> (t2 - t1) * hue + t1
        hue < 3f -> t2
        hue < 4f -> (t2 - t1) * (4f - hue) + t1
        else -> t1
    }
}

/** Unlike CSS, the SVG spec seems to indicate that quotes are not allowed in "url()" references */
internal fun parseFunctionalIRI(value: String): String? =
    if (value.startsWith("url(")) {
        value.substring(4).removeSuffix(")").javaTrim()
    } else {
        null
    }

internal fun parseTransformList(value: String): Matrix {
    val matrix = Matrix()
    val scan = TextScanner(value)

    fun invalidTransformList() = SVGParseException("Invalid transform list: $value")

    while (!scan.empty()) {
        val function =
            scan.nextFunction()
                ?: throw SVGParseException(
                    "Bad transform function encountered in transform list: $value",
                )
        scan.skipWhitespace()
        val isValid =
            when (function) {
                "matrix" -> {
                    val (a, b, c, d, e) = scan.nextFloats(5)
                    val f = scan.possibleNextFloat()
                    matrix.preConcat(
                        Matrix().apply { setValues(floatArrayOf(a, c, e, b, d, f, 0f, 0f, 1f)) },
                    )
                    !f.isNaN()
                }
                "translate" -> {
                    val tx = scan.nextFloat()
                    val ty = scan.possibleNextFloat()
                    matrix.preTranslate(tx, if (ty.isNaN()) 0f else ty)
                    !tx.isNaN()
                }
                "scale" -> {
                    val sx = scan.nextFloat()
                    val sy = scan.possibleNextFloat()
                    matrix.preScale(sx, if (sy.isNaN()) sx else sy)
                    !sx.isNaN()
                }
                "rotate" -> {
                    val (angle, cx, cy) = scan.nextFloats(3)
                    if (cx.isNaN()) matrix.preRotate(angle) else matrix.preRotate(angle, cx, cy)
                    !angle.isNaN() && (cx.isNaN() || !cy.isNaN())
                }
                "skewX" -> {
                    val angle = scan.nextFloat()
                    matrix.preSkew(tan(Math.toRadians(angle.toDouble())).toFloat(), 0f)
                    !angle.isNaN()
                }
                "skewY" -> {
                    val angle = scan.nextFloat()
                    matrix.preSkew(0f, tan(Math.toRadians(angle.toDouble())).toFloat())
                    !angle.isNaN()
                }
                else -> throw SVGParseException("Invalid transform list fn: $function)")
            }
        scan.skipWhitespace()
        if (!isValid || !scan.consume(')')) throw invalidTransformList()

        scan.skipCommaWhitespace()
    }
    return matrix
}
