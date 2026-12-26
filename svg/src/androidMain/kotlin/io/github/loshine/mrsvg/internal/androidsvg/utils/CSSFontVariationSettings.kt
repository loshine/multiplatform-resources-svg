package io.github.loshine.mrsvg.internal.androidsvg.utils

import java.text.DecimalFormat

/** Keeps a list of font variation settings and their values. */
internal class CSSFontVariationSettings
private constructor(private val settings: HashMap<String, Float>) {
    constructor() : this(HashMap())

    constructor(other: CSSFontVariationSettings) : this(HashMap(other.settings))

    fun addSetting(axis: String, value: Float) {
        settings[axis] = value
    }

    fun applySettings(other: CSSFontVariationSettings) = settings.putAll(other.settings)

    override fun toString(): String {
        if (settings.isEmpty()) return ""
        val format = DecimalFormat("#.##")
        return settings.entries.joinToString(",") { (axis, value) ->
            "'$axis' ${format.format(value)}"
        }
    }

    companion object {
        const val VARIATION_WEIGHT = "wght"
        const val VARIATION_ITALIC = "ital"
        const val VARIATION_SLANT = "slnt"
        const val VARIATION_WIDTH = "wdth"

        const val VARIATION_ITALIC_VALUE_ON = 1f
        const val VARIATION_OBLIQUE_VALUE_ON = -14f // -14 degrees

        /**
         * Parse the value of the CSS property "font-variation-settings". Returns null for "normal".
         *
         * Format is: `normal | [ <string> <number>]#`
         */
        fun parseFontVariationSettings(value: String): CSSFontVariationSettings? {
            val scan = TextScanner(value)
            if (scan.consume("normal")) return null

            val result = CSSFontVariationSettings()
            while (!scan.empty()) {
                val axis = scan.nextQuotedString()
                if (axis?.length != 4) break
                scan.skipWhitespace()
                val number = scan.nextFloat()
                if (number.isNaN()) break
                result.addSetting(axis, number)
                scan.skipCommaWhitespace()
            }
            return result
        }
    }
}
