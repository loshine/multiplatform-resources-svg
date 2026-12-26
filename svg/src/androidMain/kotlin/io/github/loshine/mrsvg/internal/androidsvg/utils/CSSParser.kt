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
import io.github.loshine.mrsvg.internal.androidsvg.SVGExternalFileResolver
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.SvgElementBase
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGParserImpl.SVGAttr

/**
 * A very simple CSS parser that is not entirely compliant with the CSS spec but hopefully parses
 * almost all the CSS we are likely to strike in an SVG file.
 *
 * @param source Where these rules came from (Parser or RenderOptions)
 */
internal class CSSParser(
    private val source: Source,
    private val externalFileResolver: SVGExternalFileResolver? = null,
) {
    private var inMediaRule = false

    /** The names are the ones used in CSS. All but all, print, screen and speech are deprecated. */
    enum class MediaType {
        all,
        aural,
        braille,
        embossed,
        handheld,
        print,
        projection,
        screen,
        speech,
        tty,
        tv,
    }

    enum class Combinator {
        DESCENDANT, // E F
        CHILD, // E > F
        FOLLOWS, // E + F
    }

    /** Supported pseudo classes. The names are the ones used in CSS, with '_' instead of '-'. */
    enum class PseudoClassIdents {
        target,
        root,
        nth_child,
        nth_last_child,
        nth_of_type,
        nth_last_of_type,
        first_child,
        last_child,
        first_of_type,
        last_of_type,
        only_child,
        only_of_type,
        empty,
        not,

        // Others from Selectors 3 (and earlier)
        // Supported but always fail to match.
        lang, // might support later
        link,
        visited,
        hover,
        active,
        focus,
        enabled,
        disabled,
        checked,
        indeterminate;

        companion object {
            private val byName = entries.associateBy { it.name.replace('_', '-') }

            fun fromString(name: String): PseudoClassIdents? = byName[name]
        }
    }

    /** @property value null if the attribute only has to exist */
    class Attrib(val name: String, val value: String?)

    /** @property tag null means "*" */
    class SimpleSelector(val combinator: Combinator, val tag: String?) {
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
        fun removeFromSource(source: Source) {
            rules.removeAll { it.source == source }
        }
    }

    enum class Source {
        Document,
        RenderOptions,
    }

    class Rule(val selector: Selector, val style: Style, val source: Source)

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
        private fun mediaMatches(mediaList: List<MediaType>): Boolean =
            mediaList.isEmpty() || MediaType.all in mediaList || MediaType.screen in mediaList

        /** Ignores invalid media types. */
        private fun parseMediaList(scan: CSSTextScanner): List<MediaType> = buildList {
            while (!scan.empty()) {
                val type = scan.nextWord() ?: break
                MediaType.entries.find { it.name == type }?.let(::add)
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
