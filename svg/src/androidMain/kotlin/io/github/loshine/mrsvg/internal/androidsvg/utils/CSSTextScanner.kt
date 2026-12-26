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

import io.github.loshine.mrsvg.internal.androidsvg.utils.CSSParser.Combinator
import io.github.loshine.mrsvg.internal.androidsvg.utils.CSSParser.PseudoClass
import io.github.loshine.mrsvg.internal.androidsvg.utils.CSSParser.PseudoClassIdents
import io.github.loshine.mrsvg.internal.androidsvg.utils.CSSParser.Selector
import io.github.loshine.mrsvg.internal.androidsvg.utils.CSSParser.SimpleSelector

internal class CSSTextScanner(input: String) :
    TextScanner(input.replace(PATTERN_BLOCK_COMMENTS, "")) {
    /**
     * Scans for a CSS 'ident' identifier.
     *
     * ```
     * ident-token:
     *   start-char rest-char*
     *   - start-char rest-char*
     *   -- rest-char*
     *
     * Where:
     *   start-char: a-z A-Z _ or escape or non-ASCII
     *   rest-char: a-z A-Z 0-9 _ - or escape non-ASCII
     *   escape:  (not yet implemented)
     *     \ char
     *     \ hexdigit{1-6}
     *     \ hexdigit{1-6} whitespace
     *   non-ASCII: >= U+0080
     *   whitespace: (space or \t or newline)+
     *   newline: \n or \r\n or \r or \f
     * ```
     */
    fun nextIdentifier(): String? {
        val start = position
        consume('-')
        if (empty() || !isIdentifierStart(input[position])) {
            position = start
            return null
        }
        skipWhile { isIdentifierStart(it) || it in '0'..'9' }
        return input.substring(start, position)
    }

    /** Includes '-', because this is what follows an initial '-' too. */
    private fun isIdentifierStart(ch: Char): Boolean =
        isAsciiLetter(ch) || ch == '-' || ch == '_' || ch.code >= 0x80

    /**
     * Parse a selector group (eg. E, F, G). In many/most cases there will be only one entry.
     * Returns null at the end of the input.
     */
    fun nextSelectorGroup(): List<Selector>? {
        if (empty()) return null

        return buildList {
            var selector = Selector()
            while (!empty() && nextSimpleSelector(selector)) {
                // If there is no comma, go back and check for next part of the selector
                if (skipCommaWhitespace()) {
                    add(selector)
                    selector = Selector()
                }
            }
            if (!selector.isEmpty) add(selector)
        }
    }

    /**
     * Scans for a CSS 'simple selector', and adds it to [selector]. Returns true if it found one.
     * Returns false if there was an error or the input is empty.
     */
    private fun nextSimpleSelector(selector: Selector): Boolean {
        val start = position
        val combinator =
            when {
                selector.isEmpty -> Combinator.DESCENDANT
                consume('>') -> Combinator.CHILD
                consume('+') -> Combinator.FOLLOWS
                else -> Combinator.DESCENDANT
            }
        if (combinator != Combinator.DESCENDANT) skipWhitespace()

        val isUniversal = consume('*')
        val tag = if (isUniversal) null else nextIdentifier()
        if (tag != null) selector.addedElement()

        val part = SimpleSelector(combinator, tag)
        val partStart = position
        while (true) {
            when {
                // ".foo" is equivalent to *[class="foo"]
                consume('.') -> {
                    val value =
                        nextIdentifier()
                            ?: throw CSSParseException("Invalid \".class\" simpleSelectors")
                    part.addAttrib(CSSParser.CLASS, value)
                    selector.addedAttributeOrPseudo()
                }
                // "#foo" is equivalent to *[id="foo"]
                consume('#') -> {
                    val value =
                        nextIdentifier()
                            ?: throw CSSParseException("Invalid \"#id\" simpleSelectors")
                    part.addAttrib(CSSParser.ID, value)
                    selector.addedIdAttribute()
                }
                // Now check for attribute selection and pseudo selectors
                consume('[') -> {
                    parseAttribSelector(part)
                    selector.addedAttributeOrPseudo()
                }
                consume(':') -> part.addPseudo(parsePseudoClass(selector, part.tag))
                else -> break
            }
        }

        if (isUniversal || tag != null || position > partStart) {
            selector.add(part)
            return true
        }
        // Otherwise 'fail'
        position = start
        return false
    }

    /** Parse the rest of "[foo=bar]". The matching doesn't distinguish between the operators. */
    private fun parseAttribSelector(part: SimpleSelector) {
        fun invalidSelector() = CSSParseException("Invalid attribute simpleSelectors")

        skipWhitespace()
        val name = nextIdentifier() ?: throw invalidSelector()
        skipWhitespace()
        var value: String? = null
        if (consume('=') || consume("~=") || consume("|=")) {
            skipWhitespace()
            value = nextQuotedString() ?: nextIdentifier() ?: throw invalidSelector()
            skipWhitespace()
        }
        if (!consume(']')) throw invalidSelector()
        part.addAttrib(name, value)
    }

    private class AnPlusB(val a: Int, val b: Int)

    private fun nextAnPlusB(): AnPlusB? {
        val start = position
        if (consume('(')) {
            skipWhitespace()
            val result =
                when {
                    consume("odd") -> AnPlusB(2, 1)
                    consume("even") -> AnPlusB(2, 0)
                    else -> nextAnPlusBExpression()
                }
            skipWhitespace()
            if (result != null && consume(')')) return result
        }
        position = start
        return null
    }

    /** Parse an expression of the form +An+B. Every part of it is optional. */
    private fun nextAnPlusBExpression(): AnPlusB? {
        val sign = nextSign() ?: 1
        val number = nextInteger(withSign = false)
        // If an 'n' is next then that last part was the 'a' part. Now check for the 'b' part.
        if (!consume('n') && !consume('N')) return AnPlusB(0, sign * (number ?: 0))
        val a = sign * (number ?: 1)
        skipWhitespace()
        val bSign = nextSign() ?: return AnPlusB(a, 0)
        // If there was a sign, then the b integer should follow next
        skipWhitespace()
        val b = nextInteger(withSign = false) ?: return null
        return AnPlusB(a, bSign * b)
    }

    private fun nextSign(): Int? =
        when {
            consume('+') -> 1
            consume('-') -> -1
            else -> null
        }

    /** Skips a list of identifiers from a pseudo class parameter set. Eg. for :lang(en) */
    private fun skipIdentListParam() {
        val start = position
        if (!consume('(')) return
        skipWhitespace()
        do {
            if (nextIdentifier() == null) {
                position = start
                return
            }
            skipWhitespace()
        } while (skipCommaWhitespace())
        if (!consume(')')) position = start
    }

    /** Parse a selector group inside a pair of brackets. For the :not pseudo class. */
    private fun nextPseudoNotParam(): List<Selector>? {
        val start = position
        if (!consume('(')) return null
        skipWhitespace()
        // Parse the parameter contents
        val result = nextSelectorGroup()
        if (result == null || !consume(')')) {
            position = start
            return null
        }
        // Nesting a :not() pseudo class within a :not() is not allowed.
        // Upstream only looks as far as the first part that has no pseudo classes.
        val isNested = result.any { selector ->
            selector.simpleSelectors
                .takeWhile { it.pseudos.isNotEmpty() }
                .any { part -> part.pseudos.any { it is PseudoClass.Not } }
        }
        return if (isNested) null else result
    }

    /** Parse a pseudo class (such as ":first-child") */
    private fun parsePseudoClass(selector: Selector, tag: String?): PseudoClass {
        val name = nextIdentifier() ?: throw CSSParseException("Invalid pseudo class")

        fun missingParameter() =
            CSSParseException("Invalid or missing parameter section for pseudo class: $name")

        fun nthChild(isFromStart: Boolean, isOfType: Boolean): PseudoClass {
            val expression = nextAnPlusB() ?: throw missingParameter()
            return PseudoClass.AnPlusB(expression.a, expression.b, isFromStart, isOfType, tag)
        }

        val pseudo =
            when (PseudoClassIdents.fromString(name)) {
                PseudoClassIdents.first_child ->
                    PseudoClass.AnPlusB(0, 1, isFromStart = true, isOfType = false, null)
                PseudoClassIdents.last_child ->
                    PseudoClass.AnPlusB(0, 1, isFromStart = false, isOfType = false, null)
                PseudoClassIdents.only_child -> PseudoClass.OnlyChild(isOfType = false, null)
                PseudoClassIdents.first_of_type ->
                    PseudoClass.AnPlusB(0, 1, isFromStart = true, isOfType = true, tag)
                PseudoClassIdents.last_of_type ->
                    PseudoClass.AnPlusB(0, 1, isFromStart = false, isOfType = true, tag)
                PseudoClassIdents.only_of_type -> PseudoClass.OnlyChild(isOfType = true, tag)
                PseudoClassIdents.root -> PseudoClass.Root
                PseudoClassIdents.empty -> PseudoClass.Empty
                PseudoClassIdents.nth_child -> nthChild(isFromStart = true, isOfType = false)
                PseudoClassIdents.nth_last_child -> nthChild(isFromStart = false, isOfType = false)
                PseudoClassIdents.nth_of_type -> nthChild(isFromStart = true, isOfType = true)
                PseudoClassIdents.nth_last_of_type -> nthChild(isFromStart = false, isOfType = true)
                PseudoClassIdents.not -> {
                    val not = PseudoClass.Not(nextPseudoNotParam() ?: throw missingParameter())
                    selector.specificity = not.specificity
                    return not
                }
                PseudoClassIdents.target -> PseudoClass.Target
                PseudoClassIdents.lang -> {
                    skipIdentListParam()
                    PseudoClass.NotSupported
                }
                PseudoClassIdents.link,
                PseudoClassIdents.visited,
                PseudoClassIdents.hover,
                PseudoClassIdents.active,
                PseudoClassIdents.focus,
                PseudoClassIdents.enabled,
                PseudoClassIdents.disabled,
                PseudoClassIdents.checked,
                PseudoClassIdents.indeterminate -> PseudoClass.NotSupported
                null -> throw CSSParseException("Unsupported pseudo class: $name")
            }
        selector.addedAttributeOrPseudo()
        return pseudo
    }

    /** Scans for a CSS property value. Doesn't include any spaces at the end. */
    fun nextPropertyValue(): String? {
        val start = position
        skipWhile { it != ';' && it != '}' && it != '!' && it != '\n' && it != '\r' }
        return if (position == start) null
        else input.substring(start, position).trimEnd { isWhitespace(it) }
    }

    /** Scans for a string token */
    fun nextCSSString(): String? {
        if (empty()) return null
        val endQuote = input[position]
        if (endQuote != '\'' && endQuote != '"') return null
        position++
        return buildString {
            var ch = nextStringChar()
            while (ch != endQuote) {
                if (ch == '\\') {
                    // Escaped char sequence
                    ch = nextStringChar()
                    if (isNewline(ch)) {
                        ch = nextStringChar()
                        continue // Newline: consume it
                    }
                    var codepoint = hexDigit(ch)
                    if (codepoint != -1) {
                        // Upstream repeats the last digit, if there are six of them
                        for (i in 1..5) {
                            ch = nextStringChar()
                            val digit = hexDigit(ch)
                            if (digit == -1) break
                            codepoint = codepoint * 16 + digit
                        }
                        append(codepoint.toChar())
                        continue
                    }
                    // Other chars just unescape to themselves
                }
                append(ch)
                ch = nextStringChar()
            }
        }
    }

    /** Upstream fails with a NullPointerException if a string isn't terminated. */
    private fun nextStringChar(): Char = nextChar()!!

    private fun isNewline(ch: Char): Boolean = ch == '\n' || ch == '\r' || ch == '\u000C'

    /** Scans for a url("..."). Called a <url> in the CSS spec. */
    fun nextURL(): String? {
        val start = position
        if (!consume("url(")) return null
        skipWhitespace()

        // legacy quote-less url(...). Called a <url-token> in the CSS3 spec.
        val url = nextCSSString() ?: nextLegacyURL()
        if (url != null) {
            skipWhitespace()
            if (empty() || consume(')')) return url
        }
        position = start
        return null
    }

    /** Scans for a legacy URL string. See [nextURL]. */
    private fun nextLegacyURL(): String? {
        val url = buildString {
            while (!empty()) {
                var ch = input[position]
                if (ch in "'\"()" || isWhitespace(ch) || ch.isISOControl()) break
                position++
                if (ch == '\\') {
                    // Escaped char sequence
                    ch = nextChar() ?: break
                    if (isNewline(ch)) continue // Newline: consume it
                    var codepoint = hexDigit(ch)
                    if (codepoint != -1) {
                        for (i in 1..5) {
                            val digit = if (empty()) -1 else hexDigit(input[position])
                            if (digit == -1) break
                            position++
                            codepoint = codepoint * 16 + digit
                        }
                        append(codepoint.toChar())
                        continue
                    }
                    // Other chars just unescape to themselves
                }
                append(ch)
            }
        }
        return url.ifEmpty { null }
    }

    private companion object {
        val PATTERN_BLOCK_COMMENTS = Regex("(?s)/\\*.*?\\*/")
    }
}
