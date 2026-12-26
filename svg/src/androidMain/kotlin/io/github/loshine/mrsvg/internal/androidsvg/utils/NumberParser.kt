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
 * Parse a SVG 'number' or a CSS 'number' from a String.
 *
 * We use our own parser because the one in Android (from Harmony I think) is slow.
 *
 * An SVG 'number' is defined as
 *
 * ```
 * integer ([Ee] integer)?
 * | [+-]? [0-9]* "." [0-9]+ ([Ee] integer)?
 * ```
 *
 * Where 'integer' is
 *
 * ```
 * [+-]? [0-9]+
 * ```
 *
 * CSS numbers were different, but have now been updated to a compatible definition (see 2.1 Errata)
 *
 * ```
 * [+-]?([0-9]+|[0-9]*\.[0-9]+)(e[+-]?[0-9]+)?
 * ```
 */
internal class NumberParser {
    /** The position after the parsed number. */
    var endPos: Int = 0
        private set

    /**
     * Scan the string for an SVG number. Assumes [len] will not be greater than the length of the
     * input. Returns NaN if there is no number, or if it is out of range.
     */
    fun parseNumber(input: String, startPos: Int, len: Int): Float {
        endPos = startPos
        if (endPos >= len) return Float.NaN // String is empty - no number found

        var isNegative = false
        when (input[endPos]) {
            '-' -> {
                isNegative = true
                endPos++
            }
            '+' -> endPos++
        }

        var significand = 0L
        var numDigits = 0
        var numLeadingZeroes = 0
        var numTrailingZeroes = 0
        var decimalSeen = false
        var decimalPos = 0
        val sigStart = endPos

        while (endPos < len) {
            when (val ch = input[endPos]) {
                '0' ->
                    if (numDigits == 0) {
                        numLeadingZeroes++
                    } else {
                        // We potentially skip trailing zeroes. Keep count for now.
                        numTrailingZeroes++
                    }
                in '1'..'9' -> {
                    // Multiply any skipped zeroes into buffer
                    numDigits += numTrailingZeroes
                    while (numTrailingZeroes > 0) {
                        if (significand > MAX_SIGNIFICAND) return Float.NaN // Too large
                        significand *= 10
                        numTrailingZeroes--
                    }

                    if (significand > MAX_SIGNIFICAND) return Float.NaN // Too large
                    significand = significand * 10 + (ch - '0')
                    numDigits++

                    if (significand < 0) return Float.NaN // overflowed from +ve to -ve
                }
                '.' -> {
                    // Stop parsing at a second one. We may be looking at a new number.
                    if (decimalSeen) break
                    decimalPos = endPos - sigStart
                    decimalSeen = true
                }
                else -> break
            }
            endPos++
        }

        // No digits following decimal point (eg. "1.")
        if (decimalSeen && endPos == decimalPos + 1) return Float.NaN

        // Have we seen anything number-ish at all so far?
        if (numDigits == 0) {
            if (numLeadingZeroes == 0) return Float.NaN
            // Leading zeroes have been seen though, so we treat that as a '0'.
            numDigits = 1
        }

        var exponent =
            if (decimalSeen) decimalPos - numLeadingZeroes - numDigits else numTrailingZeroes

        // Now look for exponent
        if (endPos < len && (input[endPos] == 'E' || input[endPos] == 'e')) {
            endPos++
            if (endPos == len) return Float.NaN // Incomplete exponent

            var expIsNegative = false
            var hasExponent = true
            when (input[endPos]) {
                '-' -> {
                    expIsNegative = true
                    endPos++
                }
                '+' -> endPos++
                in '0'..'9' -> {}
                else -> {
                    // any other character is a failure, ie no exponent.
                    // Could be something legal like "em" though.
                    hasExponent = false
                    endPos-- // reset pos to position of 'E'/'e'
                }
            }

            if (hasExponent) {
                val expStart = endPos
                var expVal = 0
                while (endPos < len) {
                    val digit = input[endPos] - '0'
                    if (digit !in 0..9) break
                    if (expVal > MAX_EXPONENT) return Float.NaN // Too large
                    expVal = expVal * 10 + digit
                    endPos++
                }

                // Check that at least some exponent digits were read
                if (endPos == expStart) return Float.NaN

                if (expIsNegative) exponent -= expVal else exponent += expVal
            }
        }

        // Quick check to eliminate huge exponents.
        // Biggest float is (2 - 2^23) . 2^127 ~== 3.4e38
        // Biggest negative float is 2^-149 ~== 1.4e-45
        // Some numbers that will overflow will get through the scan
        // and be returned as 'valid', yet fail when value() is called.
        // However they will be very rare and not worth slowing down
        // the parse for.
        if (exponent + numDigits !in -44..39) return Float.NaN

        var f = significand.toFloat()
        if (significand != 0L) {
            if (exponent > 0) {
                f *= positivePowersOf10[exponent]
            } else if (exponent < 0) {
                // Some valid numbers can have an exponent greater than the max (ie. < -38)
                // for a float. For example, significand=123, exponent=-40
                // If that's the case, we need to apply the exponent in two steps.
                if (exponent < -38) {
                    // Long.MAX_VALUE is 19 digits, so taking 20 off the exponent should be enough.
                    f = (f * 1e-20).toFloat()
                    exponent += 20
                }
                f *= negativePowersOf10[-exponent]
            }
        }
        return if (isNegative) -f else f
    }

    private companion object {
        /** Anything larger would overflow when multiplied by 10. */
        const val MAX_SIGNIFICAND = Long.MAX_VALUE / 10
        const val MAX_EXPONENT = Int.MAX_VALUE / 10

        val positivePowersOf10 = FloatArray(39) { "1e$it".toFloat() }
        val negativePowersOf10 = FloatArray(39) { "1e-$it".toFloat() }
    }
}
