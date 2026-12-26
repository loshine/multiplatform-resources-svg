package io.github.loshine.mrsvg.internal.androidsvg.utils

import io.github.loshine.mrsvg.internal.androidsvg.SVGParseException
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SvgAttributeTest {
    @Test
    fun malformedLengthDoesNotOverrideAnEarlierDeclaration() {
        val style = Style()
        val attribute = SVGAttr.fromString("stroke-width")
        style.processStyleProperty(attribute, "2.5em", isFromAttribute = true)
        style.processStyleProperty(attribute, "bad")
        assertTrue(style.isSpecified(Style.SPECIFIED_STROKE_WIDTH))
        assertEquals(2.5f, style.strokeWidth.value)
        assertEquals(SVGBase.Unit.em, style.strokeWidth.unit)
    }

    @Test
    fun fontShorthandOnlyAppliesToCss() {
        val style = Style()
        val shorthand = "italic 14px sans-serif"
        style.processStyleProperty(SVGAttr.font, shorthand, isFromAttribute = true)
        assertFalse(style.isSpecified(Style.SPECIFIED_FONT_SIZE))
        style.processStyleProperty(SVGAttr.font, shorthand)
        assertTrue(style.isSpecified(Style.SPECIFIED_FONT_SIZE))
        assertEquals(14f, style.fontSize?.value)
        assertEquals(Style.FontStyle.italic, style.fontStyle)
        assertEquals(listOf("sans-serif"), style.fontFamily)
    }

    @Test
    fun pointsRequireCompletePairs() {
        assertContentEquals(floatArrayOf(1f, -2f, 3f, 4f), parsePoints("1,-2 3,4", "polygon"))
        assertFailsWith<SVGParseException> { parsePoints("1,-2 3", "polygon") }
    }
}
