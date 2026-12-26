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
package io.github.loshine.mrsvg.internal.androidsvg.utils

import android.util.Log
import androidx.annotation.IntDef
import androidx.annotation.StringDef
import io.github.loshine.mrsvg.internal.androidsvg.SVGExternalFileResolver
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.SvgElementBase

/**
 * A very simple CSS parser that is not entirely compliant with the CSS spec but hopefully parses
 * almost all the CSS we are likely to strike in an SVG file.
 *
 * @param source Where these rules came from (Parser or RenderOptions)
 */
internal class CSSParser(
    @Source private val source: Int,
    private val externalFileResolver: SVGExternalFileResolver? = null,
) {
    private var inMediaRule = false

    /** The names are the ones used in CSS. All but all, print, screen and speech are deprecated. */
    @StringDef(
        MediaType.ALL,
        MediaType.AURAL,
        MediaType.BRAILLE,
        MediaType.EMBOSSED,
        MediaType.HANDHELD,
        MediaType.PRINT,
        MediaType.PROJECTION,
        MediaType.SCREEN,
        MediaType.SPEECH,
        MediaType.TTY,
        MediaType.TV,
    )
    @Retention(AnnotationRetention.SOURCE)
    annotation class MediaType {
        companion object {
            const val ALL = "all"
            const val AURAL = "aural"
            const val BRAILLE = "braille"
            const val EMBOSSED = "embossed"
            const val HANDHELD = "handheld"
            const val PRINT = "print"
            const val PROJECTION = "projection"
            const val SCREEN = "screen"
            const val SPEECH = "speech"
            const val TTY = "tty"
            const val TV = "tv"

            @MediaType
            fun fromString(value: String): String? =
                when (value) {
                    ALL,
                    AURAL,
                    BRAILLE,
                    EMBOSSED,
                    HANDHELD,
                    PRINT,
                    PROJECTION,
                    SCREEN,
                    SPEECH,
                    TTY,
                    TV -> value
                    else -> null
                }
        }
    }

    @IntDef(Combinator.DESCENDANT, Combinator.CHILD, Combinator.FOLLOWS)
    @Retention(AnnotationRetention.SOURCE)
    annotation class Combinator {
        companion object {
            const val DESCENDANT = 0
            const val CHILD = 1
            const val FOLLOWS = 2
        }
    }

    /** Supported pseudo classes. The values use CSS spelling. */
    @StringDef(
        PseudoClassIdents.TARGET,
        PseudoClassIdents.ROOT,
        PseudoClassIdents.NTH_CHILD,
        PseudoClassIdents.NTH_LAST_CHILD,
        PseudoClassIdents.NTH_OF_TYPE,
        PseudoClassIdents.NTH_LAST_OF_TYPE,
        PseudoClassIdents.FIRST_CHILD,
        PseudoClassIdents.LAST_CHILD,
        PseudoClassIdents.FIRST_OF_TYPE,
        PseudoClassIdents.LAST_OF_TYPE,
        PseudoClassIdents.ONLY_CHILD,
        PseudoClassIdents.ONLY_OF_TYPE,
        PseudoClassIdents.EMPTY,
        PseudoClassIdents.NOT,
        PseudoClassIdents.LANG,
        PseudoClassIdents.LINK,
        PseudoClassIdents.VISITED,
        PseudoClassIdents.HOVER,
        PseudoClassIdents.ACTIVE,
        PseudoClassIdents.FOCUS,
        PseudoClassIdents.ENABLED,
        PseudoClassIdents.DISABLED,
        PseudoClassIdents.CHECKED,
        PseudoClassIdents.INDETERMINATE,
    )
    @Retention(AnnotationRetention.SOURCE)
    annotation class PseudoClassIdents {
        companion object {
            const val TARGET = "target"
            const val ROOT = "root"
            const val NTH_CHILD = "nth-child"
            const val NTH_LAST_CHILD = "nth-last-child"
            const val NTH_OF_TYPE = "nth-of-type"
            const val NTH_LAST_OF_TYPE = "nth-last-of-type"
            const val FIRST_CHILD = "first-child"
            const val LAST_CHILD = "last-child"
            const val FIRST_OF_TYPE = "first-of-type"
            const val LAST_OF_TYPE = "last-of-type"
            const val ONLY_CHILD = "only-child"
            const val ONLY_OF_TYPE = "only-of-type"
            const val EMPTY = "empty"
            const val NOT = "not"
            const val LANG = "lang"
            const val LINK = "link"
            const val VISITED = "visited"
            const val HOVER = "hover"
            const val ACTIVE = "active"
            const val FOCUS = "focus"
            const val ENABLED = "enabled"
            const val DISABLED = "disabled"
            const val CHECKED = "checked"
            const val INDETERMINATE = "indeterminate"

            @PseudoClassIdents
            fun fromString(value: String): String? =
                when (value) {
                    TARGET,
                    ROOT,
                    NTH_CHILD,
                    NTH_LAST_CHILD,
                    NTH_OF_TYPE,
                    NTH_LAST_OF_TYPE,
                    FIRST_CHILD,
                    LAST_CHILD,
                    FIRST_OF_TYPE,
                    LAST_OF_TYPE,
                    ONLY_CHILD,
                    ONLY_OF_TYPE,
                    EMPTY,
                    NOT,
                    LANG,
                    LINK,
                    VISITED,
                    HOVER,
                    ACTIVE,
                    FOCUS,
                    ENABLED,
                    DISABLED,
                    CHECKED,
                    INDETERMINATE -> value
                    else -> null
                }
        }
    }

    /** @property value null if the attribute only has to exist */
    class Attrib(val name: String, val value: String?)

    /** @property tag null means "*" */
    class SimpleSelector(@Combinator val combinator: Int, val tag: String?) {
        val attribs: List<Attrib>
            field = mutableListOf()

        val pseudos: List<PseudoClass>
            field = mutableListOf()

        fun addAttrib(name: String, value: String?) {
            attribs.add(Attrib(name, value))
        }

        fun addPseudo(pseudo: PseudoClass) {
            pseudos.add(pseudo)
        }
    }

    /** Rules in the order of their specificity */
    class Ruleset {
        val rules: List<Rule>
            field = mutableListOf()

        val isEmpty: Boolean
            get() = rules.isEmpty()

        /** Adds a rule after the ones that have the same specificity. */
        fun add(rule: Rule) {
            val index = rules.indexOfFirst { it.selector.specificity > rule.selector.specificity }
            if (index == -1) rules.add(rule) else rules.add(index, rule)
        }

        fun addAll(other: Ruleset) = other.rules.forEach(::add)

        /** Remove all rules that were added from a given Source. */
        fun removeFromSource(@Source source: Int) {
            rules.removeAll { it.source == source }
        }
    }

    @IntDef(Source.DOCUMENT, Source.RENDER_OPTIONS)
    @Retention(AnnotationRetention.SOURCE)
    annotation class Source {
        companion object {
            const val DOCUMENT = 0
            const val RENDER_OPTIONS = 1
        }
    }

    class Rule(val selector: Selector, val style: Style, @Source val source: Int)

    class Selector {
        val simpleSelectors: List<SimpleSelector>
            field = mutableListOf()

        var specificity = 0

        val isEmpty: Boolean
            get() = simpleSelectors.isEmpty()

        fun add(part: SimpleSelector) {
            simpleSelectors.add(part)
        }

        // Methods for accumulating a specificity value as SimpleSelector entries are added.

        /** Number of ID selectors in the simpleSelectors */
        fun addedIdAttribute() {
            specificity += 1000000
        }

        /** Number of class selectors, attributes selectors, and pseudo-classes */
        fun addedAttributeOrPseudo() {
            specificity += 1000
        }

        /** Number of type (element) selectors and pseudo-elements */
        fun addedElement() {
            specificity += 1
        }
    }

    fun parse(sheet: String): Ruleset {
        val scan = CSSTextScanner(sheet)
        scan.skipWhitespace()
        return parseRuleset(scan)
    }

    private fun parseAtRule(ruleset: Ruleset, scan: CSSTextScanner) {
        val atKeyword = scan.nextIdentifier()
        scan.skipWhitespace()
        when (atKeyword) {
            null -> throw CSSParseException("Invalid '@' rule")
            "media" if !inMediaRule -> parseMediaRule(ruleset, scan)
            "import" if !inMediaRule -> parseImportRule(ruleset, scan)
            else -> {
                // Unknown/unsupported at-rule
                Log.w(TAG, "Ignoring @$atKeyword rule")
                skipAtRule(scan)
            }
        }
        scan.skipWhitespace()
    }

    private fun parseMediaRule(ruleset: Ruleset, scan: CSSTextScanner) {
        val mediaList = parseMediaList(scan)
        if (!scan.consume('{')) throw CSSParseException("Invalid @media rule: missing rule set")
        scan.skipWhitespace()
        if (mediaMatches(mediaList)) {
            inMediaRule = true
            ruleset.addAll(parseRuleset(scan))
            inMediaRule = false
        } else {
            parseRuleset(scan) // parse and ignore accompanying ruleset
        }
        if (!scan.empty() && !scan.consume('}')) {
            throw CSSParseException("Invalid @media rule: expected '}' at end of rule set")
        }
    }

    private fun parseImportRule(ruleset: Ruleset, scan: CSSTextScanner) {
        val file =
            scan.nextURL()
                ?: scan.nextCSSString()
                ?: throw CSSParseException("Invalid @import rule: expected string or url()")
        scan.skipWhitespace()
        val mediaList = parseMediaList(scan)
        if (!scan.empty() && !scan.consume(';')) {
            throw CSSParseException("Invalid @media rule: expected '}' at end of rule set")
        }
        if (externalFileResolver != null && mediaMatches(mediaList)) {
            externalFileResolver.resolveCSSStyleSheet(file)?.let { ruleset.addAll(parse(it)) }
        }
    }

    /**
     * Skip an unsupported at-rule: "ignore everything up to and including the next semicolon or
     * block".
     */
    private fun skipAtRule(scan: CSSTextScanner) {
        var depth = 0
        while (true) {
            when (scan.nextChar()) {
                null -> return
                ';' if depth == 0 -> return
                '{' -> depth++
                '}' if depth > 0 -> if (--depth == 0) return
                else -> {}
            }
        }
    }

    private fun parseRuleset(scan: CSSTextScanner): Ruleset {
        val ruleset = Ruleset()
        try {
            while (!scan.empty()) {
                when {
                    scan.consume("<!--") || scan.consume("-->") -> {}
                    scan.consume('@') -> parseAtRule(ruleset, scan)
                    // Nothing recognisable found. Could be end of rule set. Return.
                    !parseRule(ruleset, scan) -> break
                }
            }
        } catch (e: CSSParseException) {
            Log.e(TAG, "CSS parser terminated early due to error: ${e.message}")
        }
        return ruleset
    }

    private fun parseRule(ruleset: Ruleset, scan: CSSTextScanner): Boolean {
        val selectors = scan.nextSelectorGroup()
        if (selectors.isNullOrEmpty()) return false

        if (!scan.consume('{')) throw CSSParseException("Malformed rule block: expected '{'")
        scan.skipWhitespace()
        val style = parseDeclarations(scan)
        scan.skipWhitespace()
        for (selector in selectors) {
            ruleset.add(Rule(selector, style, source))
        }
        return true
    }

    /** Parse a list of CSS declarations */
    private fun parseDeclarations(scan: CSSTextScanner): Style {
        val style = Style()
        do {
            val propertyName = scan.nextIdentifier()
            scan.skipWhitespace()
            if (!scan.consume(':')) throw CSSParseException("Expected ':'")
            scan.skipWhitespace()
            val propertyValue =
                scan.nextPropertyValue() ?: throw CSSParseException("Expected property value")
            // Check for !important flag.
            scan.skipWhitespace()
            if (scan.consume('!')) {
                scan.skipWhitespace()
                if (!scan.consume("important")) {
                    throw CSSParseException("Malformed rule set: found unexpected '!'")
                }
                // We don't do anything with these. We just ignore them. TODO
                scan.skipWhitespace()
            }
            scan.consume(';')
            // TODO: support CSS only values such as "inherit"
            style.processStyleProperty(SVGAttr.fromString(propertyName), propertyValue)
            scan.skipWhitespace()
        } while (!scan.empty() && !scan.consume('}'))
        return style
    }

    // ==============================================================================
    // Matching a selector against an object/element

    sealed interface PseudoClass {
        /** @param target From RenderOptions.target() and used for the :target selector */
        fun matches(target: SvgElementBase?, obj: SvgElementBase): Boolean

        /** @param nodeName The node name for when isOfType is true */
        class AnPlusB(
            private val a: Int,
            private val b: Int,
            private val isFromStart: Boolean,
            private val isOfType: Boolean,
            private val nodeName: String?,
        ) : PseudoClass {
            override fun matches(target: SvgElementBase?, obj: SvgElementBase): Boolean {
                // If this is a "*-of-type" pseudoclass, and the node name hasn't been specified,
                // then match true if the element being tested is first of its type
                val nodeNameToCheck = nodeName ?: obj.nodeName.takeIf { isOfType }

                // Initialise with correct values for root element
                var childPos = 0
                var childCount = 1

                // If this is not the root element, then determine
                // this objects sibling position and total sibling count
                obj.parent?.let { parent ->
                    childCount = 0
                    for (node in parent.children) {
                        // This should be safe. We shouldn't be styling any SvgObject that isn't an
                        // element.
                        val child = node as SvgElementBase
                        if (child === obj) childPos = childCount
                        // this is a child of the right type
                        if (nodeNameToCheck == null || child.nodeName == nodeNameToCheck) {
                            childCount++
                        }
                    }
                }

                // nth-child positions start at 1, not 0
                childPos = if (isFromStart) childPos + 1 else childCount - childPos

                // Check if an + b == childPos. The test is true for any n >= 0.
                // So rearranging fo n we get: n = (childPos - b) / a
                val difference = childPos - b
                // a is zero for pseudo classes like: nth-child(b)
                if (a == 0) return difference == 0
                // Otherwise we match if ((childPos - b) / a) is an integer (modulus is 0) and is >=
                // 0
                return difference % a == 0 && (difference == 0 || (difference > 0) == (a > 0))
            }
        }

        /** @param nodeName The node name for when isOfType is true */
        class OnlyChild(private val isOfType: Boolean, private val nodeName: String?) :
            PseudoClass {
            override fun matches(target: SvgElementBase?, obj: SvgElementBase): Boolean {
                val nodeNameToCheck = nodeName ?: obj.nodeName.takeIf { isOfType }
                val siblings = obj.parent?.children ?: return true
                return siblings.count {
                    val child = it as SvgElementBase
                    nodeNameToCheck == null || child.nodeName == nodeNameToCheck
                } == 1
            }
        }

        data object Root : PseudoClass {
            override fun matches(target: SvgElementBase?, obj: SvgElementBase): Boolean =
                obj.parent == null
        }

        // FIXME all SVG graphics elements can have children, although for now we drop and ignore
        // them. This will be fixed when implement the DOM.
        data object Empty : PseudoClass {
            override fun matches(target: SvgElementBase?, obj: SvgElementBase): Boolean =
                obj.children.isEmpty()
        }

        class Not(private val selectorGroup: List<Selector>) : PseudoClass {
            /** The highest specificity of the selectors in the parameter list */
            val specificity: Int
                get() = selectorGroup.maxOfOrNull { it.specificity } ?: Int.MIN_VALUE

            override fun matches(target: SvgElementBase?, obj: SvgElementBase): Boolean =
                selectorGroup.none {
                    ruleMatch(target, it, obj)
                }
        }

        data object Target : PseudoClass {
            override fun matches(target: SvgElementBase?, obj: SvgElementBase): Boolean =
                obj === target
        }

        /** For the ones that we know, but that never match */
        data object NotSupported : PseudoClass {
            override fun matches(target: SvgElementBase?, obj: SvgElementBase): Boolean = false
        }
    }

    companion object {
        private const val TAG = "CSSParser"

        const val CSS_MIME_TYPE = "text/css"

        const val ID = "id"
        const val CLASS = "class"

        fun mediaMatches(mediaList: String): Boolean {
            val scan = CSSTextScanner(mediaList)
            scan.skipWhitespace()
            return mediaMatches(parseMediaList(scan))
        }

        /** Matches everything if there is no specific media specified. */
        private fun mediaMatches(mediaList: List<String>): Boolean =
            mediaList.isEmpty() || MediaType.ALL in mediaList || MediaType.SCREEN in mediaList

        /** Ignores invalid media types. */
        private fun parseMediaList(scan: CSSTextScanner): List<String> = buildList {
            while (!scan.empty()) {
                val type = scan.nextWord() ?: break
                MediaType.fromString(type)?.let(::add)
                // If there is a comma, keep looping, otherwise break
                if (!scan.skipCommaWhitespace()) break
            }
        }

        /**
         * Used by SVGParser to parse the "class" attribute. Follows ordered set parser algorithm:
         * https://dom.spec.whatwg.org/#concept-ordered-set-parser
         */
        fun parseClassAttribute(value: String): List<String> =
            CSSTextScanner(value).remainingTokens()

        /** Used by renderer to check if a CSS rule matches the current element. */
        fun ruleMatch(target: SvgElementBase?, selector: Selector, obj: SvgElementBase): Boolean {
            // Check the most common case first as a shortcut.
            selector.simpleSelectors.singleOrNull()?.let {
                return selectorMatch(target, it, obj)
            }

            // Build the list of ancestor objects, starting with the root
            val ancestors = generateSequence(obj.parent) { it.parent }.toMutableList()
            ancestors.reverse()

            // We start at the last part of the simpleSelectors and loop back through the parts
            return ruleMatch(
                target,
                selector,
                selector.simpleSelectors.lastIndex,
                ancestors,
                ancestors.lastIndex,
                obj,
            )
        }

        /** @param ancestorsPos the position of the parent of [obj] in [ancestors] */
        private fun ruleMatch(
            target: SvgElementBase?,
            selector: Selector,
            selPartPos: Int,
            ancestors: List<SvgElementBase>,
            ancestorsPos: Int,
            obj: SvgElementBase,
        ): Boolean {
            val part = selector.simpleSelectors[selPartPos]
            if (!selectorMatch(target, part, obj)) return false

            // Selector part matched, check its combinator
            return when (part.combinator) {
                // Search up the ancestors list for a node that matches the next simpleSelectors
                Combinator.DESCENDANT ->
                    selPartPos == 0 ||
                        (ancestorsPos downTo 0).any {
                            ruleMatchOnAncestor(target, selector, selPartPos - 1, ancestors, it)
                        }
                Combinator.CHILD ->
                    ruleMatchOnAncestor(target, selector, selPartPos - 1, ancestors, ancestorsPos)
                Combinator.FOLLOWS -> {
                    val sibling = previousSibling(obj, ancestors.getOrNull(ancestorsPos))
                    sibling != null &&
                        ruleMatch(
                            target,
                            selector,
                            selPartPos - 1,
                            ancestors,
                            ancestorsPos,
                            sibling,
                        )
                }
                else -> false
            }
        }

        private fun ruleMatchOnAncestor(
            target: SvgElementBase?,
            selector: Selector,
            selPartPos: Int,
            ancestors: List<SvgElementBase>,
            ancestorsPos: Int,
        ): Boolean {
            // Upstream fails here if there is no such ancestor
            val ancestor = ancestors[ancestorsPos]
            // Upstream never finds the previous sibling of an ancestor
            return selector.simpleSelectors[selPartPos].combinator != Combinator.FOLLOWS &&
                ruleMatch(target, selector, selPartPos, ancestors, ancestorsPos - 1, ancestor)
        }

        private fun previousSibling(
            obj: SvgElementBase,
            parent: SvgElementBase?,
        ): SvgElementBase? {
            // If the parent doesn't match, obj must be an indirect reference (eg. from a <use>)
            if (parent == null || parent !== obj.parent) return null
            val childPos = parent.children.indexOfFirst { it === obj }
            return if (childPos > 0) parent.children[childPos - 1] as SvgElementBase else null
        }

        private fun selectorMatch(
            target: SvgElementBase?,
            part: SimpleSelector,
            obj: SvgElementBase,
        ): Boolean =
            // Check tag name. tag==null means tag is "*" which matches everything.
            (part.tag == null || part.tag == obj.nodeName.lowercase()) &&
                part.attribs.all { attr ->
                    when (attr.name) {
                        // Upstream fails if there is no value
                        ID -> attr.value!! == obj.id
                        CLASS -> attr.value in obj.classNames
                        // Other attribute simpleSelectors not yet supported
                        else -> false
                    }
                } &&
                part.pseudos.all { it.matches(target, obj) }
    }
}
