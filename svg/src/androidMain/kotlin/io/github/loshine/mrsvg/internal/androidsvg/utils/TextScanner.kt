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

internal open class TextScanner(input: String) {
    // Removes the same characters as String.trim() in Java, which upstream uses throughout
    val input: String = input.trim { it <= ' ' }
    val inputLength: Int = this.input.length
    var position: Int = 0

    private val numberParser = NumberParser()

    /** Returns true if we have reached the end of the input. */
    fun empty(): Boolean = position == inputLength

    fun isWhitespace(c: Char): Boolean = c == ' ' || c == '\n' || c == '\r' || c == '\t'

    protected inline fun skipWhile(predicate: (Char) -> Boolean) {
        while (position < inputLength && predicate(input[position])) position++
    }

    fun skipWhitespace() = skipWhile(::isWhitespace)

    /**
     * Skip the sequence: `<space>*(<comma><space>)?`
     *
     * Returns true if we found a comma in there.
     */
    fun skipCommaWhitespace(): Boolean {
        skipWhitespace()
        if (!consume(',')) return false
        skipWhitespace()
        return true
    }

    /** Returns NaN, and leaves the scan position as it was, if there is no number. */
    fun nextFloat(): Float {
        val value = numberParser.parseNumber(input, position, inputLength)
        if (!value.isNaN()) position = numberParser.endPos
        return value
    }

    /** Scans for a comma-whitespace sequence with a float following it. */
    fun possibleNextFloat(): Float {
        skipCommaWhitespace()
        return nextFloat()
    }

    /**
     * Scans for comma-whitespace sequence with a float following it. But only if [lastRead]
     * (representing the last coord scanned) was not NaN (ie parsed correctly).
     */
    fun checkedNextFloat(lastRead: Float): Float =
        if (lastRead.isNaN()) Float.NaN else possibleNextFloat()

    /** Like the other [checkedNextFloat], but the previous value was a flag. */
    fun checkedNextFloat(lastRead: Boolean?): Float =
        if (lastRead == null) Float.NaN else possibleNextFloat()

    /** Scans for floats that are separated by comma-whitespace. Missing ones are NaN. */
    fun nextFloats(count: Int): FloatArray =
        FloatArray(count) { if (it == 0) nextFloat() else possibleNextFloat() }

    fun nextInteger(withSign: Boolean): Int? {
        val parsed = IntegerParser.parseInt(input, position, inputLength, withSign) ?: return null
        position = parsed.endPos
        return parsed.value
    }

    /** Returns the char at the current position and advances the pointer. */
    fun nextChar(): Char? = if (empty()) null else input[position++]

    fun nextLength(): SVGBase.Length? {
        val scalar = nextFloat()
        if (scalar.isNaN()) return null
        return SVGBase.Length(scalar, nextUnit() ?: SVGBase.Unit.px)
    }

    /**
     * Scans for a comma-whitespace sequence with a flag following it. A flag is a '0' or '1' digit
     * character (see path definition parser).
     */
    fun possibleNextFlag(): Boolean? {
        skipCommaWhitespace()
        return when {
            consume('0') -> false
            consume('1') -> true
            else -> null
        }
    }

    /** Like [possibleNextFlag], but only if [lastRead] was parsed correctly. */
    fun checkedNextFlag(lastRead: Boolean?): Boolean? =
        if (lastRead == null) null else possibleNextFlag()

    fun consume(ch: Char): Boolean {
        val found = position < inputLength && input[position] == ch
        if (found) position++
        return found
    }

    fun consume(str: String): Boolean {
        val found = input.startsWith(str, position)
        if (found) position += str.length
        return found
    }

    /**
     * Scans the input starting immediately at 'position' for the next token. A token is a sequence
     * of characters terminating at either the supplied terminating character, or (unless
     * [allowWhitespace] is set) a whitespace character.
     */
    fun nextToken(terminator: Char = ' ', allowWhitespace: Boolean = false): String? {
        val start = position
        skipWhile { it != terminator && (allowWhitespace || !isWhitespace(it)) }
        return textSince(start)
    }

    /** Splits the rest of the input at whitespace. */
    fun remainingTokens(): MutableList<String> = generateSequence {
        nextToken().also { skipWhitespace() }
    }
        .toMutableList()

    /**
     * Scans the input starting immediately at 'position' looking for a continuous sequence of ASCII
     * letters. Terminates at any non-letter.
     */
    fun nextWord(): String? {
        val start = position
        skipWhile(::isAsciiLetter)
        return textSince(start)
    }

    /** The text between [start] and the current position, or null if there is none. */
    private fun textSince(start: Int): String? =
        if (position == start) null else input.substring(start, position)

    /**
     * Scans the input starting immediately at 'position' for the a sequence of letter characters
     * terminated by an open bracket. The function name is returned.
     */
    fun nextFunction(): String? {
        if (empty()) return null
        val start = position
        skipWhile(::isAsciiLetter)
        val end = position
        skipWhitespace()
        if (consume('(')) return input.substring(start, end)
        position = start
        return null
    }

    /** Get the next few chars. Mainly used for error messages. */
    fun ahead(): String {
        val start = position
        skipWhile { !isWhitespace(it) }
        return input.substring(start, position).also { position = start }
    }

    fun nextUnit(): SVGBase.Unit? {
        if (consume('%')) return SVGBase.Unit.percent
        if (position > inputLength - 2) return null
        val name = input.substring(position, position + 2).lowercase()
        return SVGBase.Unit.entries.find { it.name == name }?.also { position += 2 }
    }

    /** Consumes the next character if it is a letter. */
    fun nextLetter(): Char? =
        if (!empty() && isAsciiLetter(input[position])) input[position++] else null

    /** Extract a quoted string from the input. */
    fun nextQuotedString(): String? {
        if (empty()) return null
        val start = position
        val endQuote = input[start]
        if (endQuote != '\'' && endQuote != '"') return null
        val end = input.indexOf(endQuote, start + 1)
        if (end == -1) return null
        position = end + 1
        return input.substring(start + 1, end)
    }

    /** Return the remaining input as a string. */
    fun restOfText(): String? {
        if (empty()) return null
        return input.substring(position).also { position = inputLength }
    }
}

internal fun isAsciiLetter(c: Char): Boolean = c in 'a'..'z' || c in 'A'..'Z'

/** The value of a hexadecimal digit, or -1. Unlike `Character.digit()`, it only accepts ASCII. */
internal fun hexDigit(c: Char): Int =
    when (c) {
        in '0'..'9' -> c - '0'
        in 'A'..'F' -> c - 'A' + 10
        in 'a'..'f' -> c - 'a' + 10
        else -> -1
    }
