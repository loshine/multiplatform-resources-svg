/*
   Copyright 2014 Paul LeBeau, Cave Rock Software Ltd.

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

/**
 * Parse a SVG/CSS 'integer' or hex number from a String.
 *
 * We use our own parser to gain a bit of speed. This routine is around twice as fast as the system
 * one.
 *
 * @property endPos the position after the last digit
 */
internal class IntegerParser private constructor(val value: Int, val endPos: Int) {
    companion object {
        /**
         * Scan the string for an SVG integer. Assumes [len] will not be greater than the length of
         * the input. Returns null if there is no integer, or if it is out of range.
         */
        fun parseInt(input: String, startPos: Int, len: Int, includeSign: Boolean): IntegerParser? {
            var pos = startPos
            if (pos >= len) return null // String is empty - no number found

            var isNegative = false
            if (includeSign) {
                when (input[pos]) {
                    '-' -> {
                        isNegative = true
                        pos++
                    }
                    '+' -> pos++
                }
            }

            val digitsStart = pos
            var value = 0L
            while (pos < len) {
                val digit = input[pos] - '0'
                if (digit !in 0..9) break
                value = value * 10 + if (isNegative) -digit else digit
                if (value < Int.MIN_VALUE || value > Int.MAX_VALUE) return null
                pos++
            }

            // Have we seen anything number-ish at all so far?
            return if (pos == digitsStart) null else IntegerParser(value.toInt(), pos)
        }

        /**
         * Scan the string for an SVG hex integer of up to 32 bits. Assumes [len] will not be
         * greater than the length of the input.
         */
        fun parseHex(input: String, startPos: Int, len: Int): IntegerParser? {
            var pos = startPos
            var value = 0L
            while (pos < len) {
                val digit = hexDigit(input[pos])
                if (digit == -1) break
                value = value * 16 + digit
                if (value > 0xffffffffL) return null
                pos++
            }

            // Have we seen anything number-ish at all so far?
            return if (pos == startPos) null else IntegerParser(value.toInt(), pos)
        }
    }
}
