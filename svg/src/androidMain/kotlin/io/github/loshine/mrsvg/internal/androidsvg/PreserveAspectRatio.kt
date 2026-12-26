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
 * @property scale null is treated like [Scale.meet]
 */
internal data class PreserveAspectRatio(val alignment: Alignment?, val scale: Scale?) {
    /**
     * Determines how the document is to be positioned relative to the viewport (normally the
     * canvas).
     *
     * For the value `none`, the document is stretched to fit the viewport dimensions. For all other
     * values, the aspect ratio of the document is kept the same but the document is scaled to fit
     * the viewport. The names are the keywords of the SVG attribute.
     *
     * @property x the part of the unused space that is to the left of the document
     * @property y the part of the unused space that is above the document
     */
    enum class Alignment(val x: Float = 0f, val y: Float = 0f) {
        /** The document is stretched to fit the viewport, [Scale] is ignored. */
        none,
        xMinYMin,
        xMidYMin(x = 0.5f),
        xMaxYMin(x = 1f),
        xMinYMid(y = 0.5f),
        xMidYMid(x = 0.5f, y = 0.5f),
        xMaxYMid(x = 1f, y = 0.5f),
        xMinYMax(y = 1f),
        xMidYMax(x = 0.5f, y = 1f),
        xMaxYMax(x = 1f, y = 1f),
    }

    /**
     * Determine whether the scaled document fills the viewport entirely or is scaled to fill the
     * viewport without overflowing.
     */
    enum class Scale {
        /**
         * The document is scaled so that it is as large as possible without overflowing the
         * viewport. There may be blank areas on one or more sides of the document.
         */
        meet,

        /**
         * The document is scaled so that entirely fills the viewport. That means that some of the
         * document may fall outside the viewport and will not be rendered.
         */
        slice,
    }

    override fun toString(): String = "$alignment $scale"

    companion object {
        /**
         * Stretch horizontally and vertically to fill the viewport.
         *
         * Equivalent to `preserveAspectRatio="none"` in an SVG.
         */
        val STRETCH = PreserveAspectRatio(Alignment.none, null)

        /**
         * Keep the document's aspect ratio, but scale it so that it fits neatly inside the
         * viewport.
         *
         * The document will be centred in the viewport and may have blank strips at either the top
         * and bottom of the viewport or at the sides.
         *
         * Equivalent to `preserveAspectRatio="xMidYMid meet"` in an SVG.
         */
        val LETTERBOX = PreserveAspectRatio(Alignment.xMidYMid, Scale.meet)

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
            val alignment = Alignment.entries.find { it.name == word }

            scan.skipWhitespace()
            val scale =
                if (scan.empty()) {
                    null
                } else {
                    val meetOrSlice = scan.nextToken()
                    requireNotNull(Scale.entries.find { it.name == meetOrSlice }) {
                        "Invalid preserveAspectRatio definition: $value"
                    }
                }
            return PreserveAspectRatio(alignment, scale)
        }
    }
}
