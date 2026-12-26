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
package io.github.loshine.mrsvg.internal.androidsvg

import androidx.annotation.StringDef
import io.github.loshine.mrsvg.internal.androidsvg.utils.TextScanner

/**
 * The PreserveAspectRatio class tells the renderer how to scale and position the SVG document in
 * the current viewport. It is roughly equivalent to the `preserveAspectRatio` attribute of an
 * `<svg>` element.
 *
 * In order for scaling to happen, the SVG document must have a viewBox attribute set. For example:
 * ```
 * <svg version="1.1" viewBox="0 0 200 100">
 * ```
 *
 * @property alignment null if the document should be drawn at its natural position and scale
 * @property scale null is treated like [Scale.MEET]
 */
internal data class PreserveAspectRatio(
    @Alignment val alignment: String?,
    @Scale val scale: String?,
) {
    /**
     * Determines how the document is to be positioned relative to the viewport (normally the
     * canvas).
     *
     * For the value `none`, the document is stretched to fit the viewport dimensions. For all other
     * values, the aspect ratio of the document is kept the same but the document is scaled to fit
     * the viewport. The names are the keywords of the SVG attribute.
     */
    @StringDef(
        Alignment.NONE,
        Alignment.X_MIN_Y_MIN,
        Alignment.X_MID_Y_MIN,
        Alignment.X_MAX_Y_MIN,
        Alignment.X_MIN_Y_MID,
        Alignment.X_MID_Y_MID,
        Alignment.X_MAX_Y_MID,
        Alignment.X_MIN_Y_MAX,
        Alignment.X_MID_Y_MAX,
        Alignment.X_MAX_Y_MAX,
    )
    @Retention(AnnotationRetention.SOURCE)
    annotation class Alignment {
        companion object {
            const val NONE = "none"
            const val X_MIN_Y_MIN = "xMinYMin"
            const val X_MID_Y_MIN = "xMidYMin"
            const val X_MAX_Y_MIN = "xMaxYMin"
            const val X_MIN_Y_MID = "xMinYMid"
            const val X_MID_Y_MID = "xMidYMid"
            const val X_MAX_Y_MID = "xMaxYMid"
            const val X_MIN_Y_MAX = "xMinYMax"
            const val X_MID_Y_MAX = "xMidYMax"
            const val X_MAX_Y_MAX = "xMaxYMax"

            @Alignment
            fun fromString(value: String?): String? =
                when (value) {
                    NONE,
                    X_MIN_Y_MIN,
                    X_MID_Y_MIN,
                    X_MAX_Y_MIN,
                    X_MIN_Y_MID,
                    X_MID_Y_MID,
                    X_MAX_Y_MID,
                    X_MIN_Y_MAX,
                    X_MID_Y_MAX,
                    X_MAX_Y_MAX -> value
                    else -> null
                }
        }
    }

    /**
     * Determine whether the scaled document fills the viewport entirely or is scaled to fill the
     * viewport without overflowing.
     */
    @StringDef(Scale.MEET, Scale.SLICE)
    @Retention(AnnotationRetention.SOURCE)
    annotation class Scale {
        companion object {
            const val MEET = "meet"
            const val SLICE = "slice"

            @Scale
            fun fromString(value: String?): String? =
                when (value) {
                    MEET,
                    SLICE -> value
                    else -> null
                }
        }
    }

    /** Fraction of unused viewport space before the image on each axis. */
    val x: Float
        get() =
            when (alignment) {
                Alignment.X_MID_Y_MIN,
                Alignment.X_MID_Y_MID,
                Alignment.X_MID_Y_MAX -> 0.5f
                Alignment.X_MAX_Y_MIN,
                Alignment.X_MAX_Y_MID,
                Alignment.X_MAX_Y_MAX -> 1f
                else -> 0f
            }

    val y: Float
        get() =
            when (alignment) {
                Alignment.X_MIN_Y_MID,
                Alignment.X_MID_Y_MID,
                Alignment.X_MAX_Y_MID -> 0.5f
                Alignment.X_MIN_Y_MAX,
                Alignment.X_MID_Y_MAX,
                Alignment.X_MAX_Y_MAX -> 1f
                else -> 0f
            }

    override fun toString(): String = "$alignment $scale"

    companion object {
        /**
         * Stretch horizontally and vertically to fill the viewport.
         *
         * Equivalent to `preserveAspectRatio="none"` in an SVG.
         */
        val STRETCH = PreserveAspectRatio(Alignment.NONE, null)

        /**
         * Keep the document's aspect ratio, but scale it so that it fits neatly inside the
         * viewport.
         *
         * The document will be centred in the viewport and may have blank strips at either the top
         * and bottom of the viewport or at the sides.
         *
         * Equivalent to `preserveAspectRatio="xMidYMid meet"` in an SVG.
         */
        val LETTERBOX = PreserveAspectRatio(Alignment.X_MID_Y_MID, Scale.MEET)

        /**
         * Parse the given SVG `preserveAspectRatio` attribute value.
         *
         * @throws IllegalArgumentException if the value is invalid
         */
        fun of(value: String): PreserveAspectRatio {
            val scan = TextScanner(value)

            var word = scan.nextToken()
            if (word == "defer") { // Ignore defer keyword
                scan.skipWhitespace()
                word = scan.nextToken()
            }
            val alignment = Alignment.fromString(word)

            scan.skipWhitespace()
            val scale =
                if (scan.empty()) {
                    null
                } else {
                    val meetOrSlice = scan.nextToken()
                    requireNotNull(Scale.fromString(meetOrSlice)) {
                        "Invalid preserveAspectRatio definition: $value"
                    }
                }
            return PreserveAspectRatio(alignment, scale)
        }
    }
}
