package io.github.loshine.mrsvg.internal.androidsvg.utils

import io.github.loshine.mrsvg.internal.androidsvg.PreserveAspectRatio
import io.github.loshine.mrsvg.internal.androidsvg.SVGParseException
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SvgAttributeTest {
    @Test
    fun keywordLookupPreservesSpellingAndUnknownValueFallbacks() {
        assertEquals(SVGAttr.CLASS, SVGAttr.fromString("class"))
        assertEquals(SVGAttr.FILL_RULE, SVGAttr.fromString("fill-rule"))
        assertEquals(SVGAttr.UNSUPPORTED, SVGAttr.fromString("fill_rule"))
        assertEquals(SVGAttr.UNSUPPORTED, SVGAttr.fromString("viewbox"))
        assertEquals(SVGAttr.UNSUPPORTED, SVGAttr.fromString(null))
        assertEquals(Style.CSSBlendMode.COLOR_DODGE, Style.CSSBlendMode.fromString("color-dodge"))
        assertEquals(Style.CSSBlendMode.UNSUPPORTED, Style.CSSBlendMode.fromString("color_dodge"))
        assertEquals(
            CSSParser.PseudoClassIdents.ONLY_CHILD,
            CSSParser.PseudoClassIdents.fromString("only-child"),
        )
        assertNull(CSSParser.PseudoClassIdents.fromString("only_child"))
        assertEquals(SVGBase.Unit.IN, parseLength("1IN").unit)
        assertEquals(SVGBase.Unit.PERCENT, TextScanner("%").nextUnit())
        assertFailsWith<SVGParseException> { parseLength("12qq") }
    }

    @Test
    fun invalidAttributeValuesReportTheSvgName() {
        val negative =
            assertFailsWith<SVGParseException> {
                parseNonNegativeLength("-1", "rect", SVGAttr.WIDTH)
            }
        assertEquals("Invalid <rect> element. width cannot be negative", negative.message)
        val units =
            assertFailsWith<SVGParseException> { parseUnitsAreUser("bad", SVGAttr.GRADIENT_UNITS) }
        assertEquals("Invalid value for attribute gradientUnits", units.message)
    }

    @Test
    fun preserveAspectRatioKeepsAllNineAlignmentsAndScaleRules() {
        val axes = listOf("Min", "Mid", "Max")
        for ((x, horizontal) in axes.withIndex()) {
            for ((y, vertical) in axes.withIndex()) {
                val keyword = "x${horizontal}Y${vertical}"
                val ratio = PreserveAspectRatio.of("defer $keyword slice")
                assertEquals(x / 2f, ratio.x)
                assertEquals(y / 2f, ratio.y)
                assertEquals(PreserveAspectRatio.Scale.SLICE, ratio.scale)
                assertEquals("$keyword slice", ratio.toString())
            }
        }
        assertEquals(PreserveAspectRatio.STRETCH, PreserveAspectRatio.of("none"))
        assertEquals(PreserveAspectRatio.LETTERBOX, PreserveAspectRatio.of("xMidYMid meet"))
        assertNull(PreserveAspectRatio.of("unknown").alignment)
        assertFailsWith<IllegalArgumentException> { PreserveAspectRatio.of("xMinYMin unknown") }
    }

    @Test
    fun malformedLengthDoesNotOverrideAnEarlierDeclaration() {
        val style = Style()
        val attribute = SVGAttr.fromString("stroke-width")
        style.processStyleProperty(attribute, "2.5em", isFromAttribute = true)
        style.processStyleProperty(attribute, "bad")
        assertTrue(style.isSpecified(Style.SPECIFIED_STROKE_WIDTH))
        assertEquals(2.5f, style.strokeWidth.value)
        assertEquals(SVGBase.Unit.EM, style.strokeWidth.unit)
    }

    @Test
    fun fontShorthandOnlyAppliesToCss() {
        val style = Style()
        val shorthand = "italic 14px sans-serif"
        style.processStyleProperty(SVGAttr.FONT, shorthand, isFromAttribute = true)
        assertFalse(style.isSpecified(Style.SPECIFIED_FONT_SIZE))
        style.processStyleProperty(SVGAttr.FONT, shorthand)
        assertTrue(style.isSpecified(Style.SPECIFIED_FONT_SIZE))
        assertEquals(14f, style.fontSize?.value)
        assertEquals(Style.FontStyle.ITALIC, style.fontStyle)
        assertEquals(listOf("sans-serif"), style.fontFamily)
    }

    @Test
    fun pointsRequireCompletePairs() {
        assertContentEquals(floatArrayOf(1f, -2f, 3f, 4f), parsePoints("1,-2 3,4", "polygon"))
        assertFailsWith<SVGParseException> { parsePoints("1,-2 3", "polygon") }
    }
}
