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

import io.github.loshine.mrsvg.internal.androidsvg.utils.Style.FontKerning

/** Keeps a list of font feature settings and their values. */
internal class CSSFontFeatureSettings
private constructor(private val settings: HashMap<String, Int>) {
    constructor() : this(HashMap())

    constructor(other: CSSFontFeatureSettings) : this(HashMap(other.settings))

    fun applySettings(other: CSSFontFeatureSettings) = settings.putAll(other.settings)

    fun applyKerning(kerning: FontKerning?) {
        settings["kern"] = if (kerning == FontKerning.none) VALUE_OFF else VALUE_ON
    }

    override fun toString(): String =
        settings.entries.joinToString(",") { (feature, value) -> "'$feature' $value" }

    private operator fun plus(enabledFeatures: List<String>): CSSFontFeatureSettings =
        CSSFontFeatureSettings(this).apply {
            enabledFeatures.associateWithTo(settings) { VALUE_ON }
        }

    /**
     * One of the font-variant-* properties.
     *
     * @property initial the settings if none of the keywords is used
     * @property groups the keywords and the features that they enable. At most one keyword of each
     *   group can be used.
     */
    private class Variant(
        val initial: CSSFontFeatureSettings,
        private vararg val groups: FeaturesByKeyword,
    ) {
        /** Returns null if the value is not exactly one keyword. */
        fun parseKeyword(value: String): CSSFontFeatureSettings? =
            groups.firstNotNullOfOrNull { it[value] }?.let { initial + it }

        /**
         * Returns null if the value contains no keyword, conflicting ones, or anything but keywords
         * of this property.
         */
        fun parseKeywords(value: String): CSSFontFeatureSettings? {
            val tokens = TextScanner(value).remainingTokens()
            return takeFrom(tokens)?.takeIf { it !== INVALID && tokens.isEmpty() }
        }

        /**
         * Removes the keywords of this property from the tokens. Returns null if there are none, or
         * [INVALID] if there is more than one of a group.
         */
        fun takeFrom(tokens: MutableList<String>): CSSFontFeatureSettings? {
            val found = groups.mapNotNull { group ->
                val keywords = tokens.filter { it in group }
                if (keywords.size > 1) return INVALID
                keywords.firstOrNull()?.also { tokens.remove(it) }?.let(group::getValue)
            }
            return if (found.isEmpty()) null else initial + found.flatten()
        }

        private typealias FeaturesByKeyword = Map<String, List<String>>
    }

    companion object {
        private const val VALUE_ON = 1
        private const val VALUE_OFF = 0

        private const val NORMAL = "normal"
        private const val NONE = "none"

        /** Result of parsing contradictory keywords. */
        private val INVALID = CSSFontFeatureSettings()

        private fun settingsOf(vararg settings: Pair<String, Int>) =
            CSSFontFeatureSettings(hashMapOf(*settings))

        private fun allOff(vararg features: String) =
            CSSFontFeatureSettings(features.associateWithTo(HashMap()) { VALUE_OFF })

        /** See: https://www.w3.org/TR/css-fonts-3/#default-features */
        // TODO FIXME  also enable "vert" for vertical runs in complex scripts
        val FONT_FEATURE_SETTINGS_NORMAL =
            CSSFontFeatureSettings() +
                listOf("rlig", "liga", "clig", "calt", "locl", "ccmp", "mark", "mkmk")

        val LIGATURES_NORMAL =
            settingsOf(
                "liga" to VALUE_ON,
                "clig" to VALUE_ON,
                "dlig" to VALUE_OFF,
                "hlig" to VALUE_OFF,
                "calt" to VALUE_ON,
            )

        private val LIGATURES =
            Variant(
                allOff("liga", "clig", "dlig", "hlig", "calt"),
                mapOf(
                    "common-ligatures" to listOf("clig", "liga"),
                    "no-common-ligatures" to emptyList(),
                ),
                mapOf(
                    "discretionary-ligatures" to listOf("dlig"),
                    "no-discretionary-ligatures" to emptyList(),
                ),
                mapOf(
                    "historical-ligatures" to listOf("hlig"),
                    "no-historical-ligatures" to emptyList(),
                ),
                mapOf("contextual" to listOf("calt"), "no-contextual" to emptyList()),
            )

        private val POSITION =
            Variant(
                allOff("subs", "sups"),
                mapOf("sub" to listOf("subs"), "super" to listOf("sups")),
            )

        const val FONT_VARIANT_SMALL_CAPS = "small-caps"

        private val CAPS =
            Variant(
                allOff("smcp", "c2sc", "pcap", "c2pc", "unic", "titl"),
                mapOf(
                    FONT_VARIANT_SMALL_CAPS to listOf("smcp"),
                    "all-small-caps" to listOf("smcp", "c2sc"),
                    "petite-caps" to listOf("pcap"),
                    "all-petite-caps" to listOf("pcap", "c2pc"),
                    "unicase" to listOf("unic"),
                    "titling-caps" to listOf("titl"),
                ),
            )

        private val NUMERIC =
            Variant(
                allOff("lnum", "onum", "pnum", "tnum", "frac", "afrc", "ordn", "zero"),
                mapOf("lining-nums" to listOf("lnum"), "oldstyle-nums" to listOf("onum")),
                mapOf("proportional-nums" to listOf("pnum"), "tabular-nums" to listOf("tnum")),
                mapOf(
                    "diagonal-fractions" to listOf("frac"),
                    "stacked-fractions" to listOf("afrc"),
                ),
                mapOf("ordinal" to listOf("ordn")),
                mapOf("slashed-zero" to listOf("zero")),
            )

        private val EAST_ASIAN =
            Variant(
                allOff("jp78", "jp83", "jp90", "jp04", "smpl", "trad", "fwid", "pwid", "ruby"),
                mapOf(
                    "jis78" to listOf("jp78"),
                    "jis83" to listOf("jp83"),
                    "jis90" to listOf("jp90"),
                    "jis04" to listOf("jp04"),
                    "simplified" to listOf("smpl"),
                    "traditional" to listOf("trad"),
                ),
                mapOf("full-width" to listOf("fwid"), "proportional-width" to listOf("pwid")),
                mapOf("ruby" to listOf("ruby")),
            )

        val POSITION_ALL_OFF = POSITION.initial
        val CAPS_ALL_OFF = CAPS.initial
        val SMALL_CAPS = CAPS.initial + listOf("smcp")
        val NUMERIC_ALL_OFF = NUMERIC.initial
        val EAST_ASIAN_ALL_OFF = EAST_ASIAN.initial

        /**
         * Parse the value of the CSS property "font-feature-settings".
         *
         * Format is:
         * ```
         * <feature-tag-value>[comma-wsp <feature-tag-value>]*
         * <feature-tag-value> = <string> [ <integer> | on | off ]?
         * ```
         */
        fun parseFontFeatureSettings(value: String): CSSFontFeatureSettings? {
            val result = CSSFontFeatureSettings()
            val scan = TextScanner(value)
            while (!scan.empty()) {
                val feature = scan.nextQuotedString()
                if (feature?.length != 4) return null
                scan.skipWhitespace()
                result.settings[feature] =
                    scan.nextInteger(withSign = false)
                        ?: if (scan.consume("off")) {
                            VALUE_OFF
                        } else {
                            scan.consume("on") // "on" is the default
                            VALUE_ON
                        }
                scan.skipCommaWhitespace()
            }
            return result
        }

        fun parseFontKerning(value: String): FontKerning? =
            FontKerning.entries.find { it.name == value }

        /** Parse a font-variant-ligatures property */
        fun parseVariantLigatures(value: String): CSSFontFeatureSettings? =
            when (value) {
                NORMAL -> LIGATURES_NORMAL
                NONE -> LIGATURES.initial
                else -> LIGATURES.parseKeywords(value)
            }

        /** Parse a font-variant-position property */
        fun parseVariantPosition(value: String): CSSFontFeatureSettings? =
            if (value == NORMAL) POSITION_ALL_OFF else POSITION.parseKeyword(value)

        /** Parse a font-variant-caps property */
        fun parseVariantCaps(value: String): CSSFontFeatureSettings? =
            if (value == NORMAL) CAPS_ALL_OFF else CAPS.parseKeyword(value)

        /** Parse a font-variant-numeric property */
        fun parseVariantNumeric(value: String): CSSFontFeatureSettings? =
            if (value == NORMAL) NUMERIC_ALL_OFF else NUMERIC.parseKeywords(value)

        /** Parse a font-variant-east-asian property */
        fun parseEastAsian(value: String): CSSFontFeatureSettings? =
            if (value == NORMAL) EAST_ASIAN_ALL_OFF else EAST_ASIAN.parseKeywords(value)

        /**
         * Parse the font-variant shorthand property. Unknown keywords are ignored, as they may be
         * CSS Fonts 4 keywords, for example.
         */
        fun parseFontVariant(style: Style, value: String) {
            if (value == NORMAL || value == NONE) {
                style.setFontVariants(
                    ligatures = parseVariantLigatures(value),
                    position = POSITION_ALL_OFF,
                    caps = CAPS_ALL_OFF,
                    numeric = NUMERIC_ALL_OFF,
                    eastAsian = EAST_ASIAN_ALL_OFF,
                )
                return
            }

            val tokens = TextScanner(value).remainingTokens()
            val variants =
                listOf(LIGATURES, POSITION, CAPS, NUMERIC, EAST_ASIAN).map { it.takeFrom(tokens) }
            if (variants.any { it === INVALID }) return
            val (ligatures, position, caps, numeric, eastAsian) = variants
            style.setFontVariants(ligatures, position, caps, numeric, eastAsian)
        }
    }
}
