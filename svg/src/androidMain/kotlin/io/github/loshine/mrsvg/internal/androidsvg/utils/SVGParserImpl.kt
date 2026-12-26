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
import android.util.Xml
import io.github.loshine.mrsvg.internal.androidsvg.PreserveAspectRatio
import io.github.loshine.mrsvg.internal.androidsvg.SVGExternalFileResolver
import io.github.loshine.mrsvg.internal.androidsvg.SVGParseException
import io.github.loshine.mrsvg.internal.androidsvg.utils.FilterElements.FilterAttributes
import io.github.loshine.mrsvg.internal.androidsvg.utils.FilterElements.FilterElement
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.GradientElement
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.GradientSpread
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.HasTransform
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.PolyLine
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.SvgConditionalContainer
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.SvgElement
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.SvgElementBase
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.SvgViewBoxContainer
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.TextChild
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.TextContainer
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.TextPositionedContainer
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.TextSequence
import java.io.BufferedInputStream
import java.io.IOException
import java.io.InputStream
import java.util.Locale
import java.util.zip.GZIPInputStream
import javax.xml.parsers.ParserConfigurationException
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.ext.DefaultHandler2
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException

/**
 * SVG parser code. Used by SVG class. Should not be called directly. An instance can only parse one
 * document.
 */
internal class SVGParserImpl(
    private val enableInternalEntities: Boolean,
    private val externalFileResolver: SVGExternalFileResolver?,
) {
    private val svgDocument = SVGBase(externalFileResolver)
    private var currentElement: SvgElementBase? = null

    // For handling elements we don't support
    private var ignoreDepth = 0

    // For handling <title> and <desc>
    private var metadataTag: SVGElem? = null
    private var metadataElementContents: StringBuilder? = null

    // For handling <style>
    private var inStyleElement = false
    private var styleElementContents: StringBuilder? = null

    /**
     * Supported SVG tags. The names are the ones used in SVG.
     *
     * Elements that we don't support have their contents ignored: the animation elements, the
     * elements for SVG fonts and glyphs, `color-profile`, `cursor`, `feConvolveMatrix`, `feTile`,
     * `foreignObject`, `metadata`, `script`.
     */
    private enum class SVGElem {
        svg,
        a,
        circle,
        clipPath,
        defs,
        desc,
        ellipse,
        filter,
        g,
        image,
        line,
        linearGradient,
        marker,
        mask,
        path,
        pattern,
        polygon,
        polyline,
        radialGradient,
        rect,
        solidColor,
        stop,
        style,
        switch,
        symbol,
        text,
        textPath,
        title,
        tref,
        tspan,
        use,
        view,
        UNSUPPORTED;

        companion object {
            private val byTag = entries.associateBy { it.name }

            fun fromString(tag: String): SVGElem = byTag[tag] ?: UNSUPPORTED
        }
    }

    // =========================================================================
    // Main parser invocation methods
    // =========================================================================

    fun parseStream(stream: InputStream): SVGBase {
        // Transparently handle zipped files (.svgz)
        // We need a a buffered stream so we can use mark() and reset()
        var input = if (stream.markSupported()) stream else BufferedInputStream(stream)
        try {
            input.mark(3)
            val firstTwoBytes = input.read() + (input.read() shl 8)
            input.reset()
            if (firstTwoBytes == GZIPInputStream.GZIP_MAGIC) {
                // Looks like a zipped file.
                input = BufferedInputStream(GZIPInputStream(input))
            }
        } catch (_: IOException) {
            // Not a zipped SVG. Fall through and try parsing it normally.
        }

        try {
            if (enableInternalEntities && mayContainEntities(input)) {
                // So we'll use the SAX parser which supports them.
                parseUsingSAX(input)
            } else {
                // Use the (faster) XmlPullParser
                parseUsingXmlPullParser(input)
            }
        } finally {
            try {
                input.close()
            } catch (_: IOException) {
                Log.e(TAG, "Exception thrown closing input stream")
            }
        }
        return svgDocument
    }

    /** Checks the SVG file preamble for a doctype definition that has internal entities defined. */
    private fun mayContainEntities(input: InputStream): Boolean =
        try {
            input.mark(ENTITY_WATCH_BUFFER_SIZE)
            val buffer = ByteArray(ENTITY_WATCH_BUFFER_SIZE)
            // We are only looking for plain ASCII, so the encoding doesn't matter
            val preamble = String(buffer, 0, input.read(buffer))
            // Reset the stream so that the XML parsers can do their job.
            input.reset()
            "<!ENTITY " in preamble || "<!ATTLIST " in preamble
        } catch (e: IOException) {
            Log.e(
                TAG,
                "Error occurred while performing check for entities. File may not be parsed " +
                    "correctly if it contains entity definitions.",
                e,
            )
            false
        }

    // =========================================================================
    // XmlPullParser parsing
    // =========================================================================

    /**
     * Implements the SAX Attributes class so that our parser can share a common attributes object
     */
    private class XPPAttributesWrapper(private val parser: XmlPullParser) : Attributes {
        override fun getLength(): Int = parser.attributeCount

        override fun getURI(index: Int): String = parser.getAttributeNamespace(index)

        override fun getLocalName(index: Int): String = parser.getAttributeName(index)

        override fun getQName(index: Int): String {
            val prefix: String? = parser.getAttributePrefix(index)
            val name = parser.getAttributeName(index)
            return if (prefix != null) "$prefix:$name" else name
        }

        override fun getValue(index: Int): String = parser.getAttributeValue(index)

        // Not used, and not implemented

        override fun getType(index: Int): String? = null

        override fun getIndex(uri: String?, localName: String?): Int = -1

        override fun getIndex(qName: String?): Int = -1

        override fun getType(uri: String?, localName: String?): String? = null

        override fun getType(qName: String?): String? = null

        override fun getValue(uri: String?, localName: String?): String? = null

        override fun getValue(qName: String?): String? = null
    }

    private fun parseUsingXmlPullParser(input: InputStream) {
        try {
            val parser = Xml.newPullParser()
            val attributes = XPPAttributesWrapper(parser)
            try {
                parser.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false)
            } catch (_: XmlPullParserException) {
                // Android Studio Preview supplies the upstream kxml2 parser, which doesn't
                // recognise this feature. That is harmless, because false is the default the
                // XmlPull API specifies.
            }
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
            parser.setInput(input, null)

            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG ->
                        startElement(parser.namespace, parser.name, attributes)
                    XmlPullParser.END_TAG -> endElement(parser.namespace, parser.name)
                    XmlPullParser.TEXT,
                    XmlPullParser.CDSECT,
                    XmlPullParser.ENTITY_REF -> text(parser.text)
                    XmlPullParser.PROCESSING_INSTRUCTION -> {
                        val scan = TextScanner(parser.text)
                        val target = scan.nextToken().orEmpty()
                        processingInstruction(target, scan)
                    }
                }
                eventType = parser.nextToken()
            }
        } catch (e: XmlPullParserException) {
            throw SVGParseException("XML parser problem", e)
        } catch (e: IOException) {
            throw SVGParseException("Stream error", e)
        }
    }

    // =========================================================================
    // SAX parsing method and handler class
    // =========================================================================

    private fun parseUsingSAX(input: InputStream) {
        try {
            val factory = SAXParserFactory.newInstance()
            // Disable external entity resolving
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false)
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false)

            val reader = factory.newSAXParser().xmlReader
            val handler = SAXHandler()
            reader.contentHandler = handler
            reader.setProperty("http://xml.org/sax/properties/lexical-handler", handler)
            reader.parse(InputSource(input))
        } catch (e: ParserConfigurationException) {
            throw SVGParseException("XML parser problem", e)
        } catch (e: SAXException) {
            throw SVGParseException("SVG parse error", e)
        } catch (e: IOException) {
            throw SVGParseException("Stream error", e)
        }
    }

    private inner class SAXHandler : DefaultHandler2() {
        override fun startElement(
            uri: String,
            localName: String,
            qName: String,
            attributes: Attributes,
        ) = this@SVGParserImpl.startElement(uri, localName.ifEmpty { qName }, attributes)

        override fun characters(ch: CharArray, start: Int, length: Int) =
            text(String(ch, start, length))

        override fun endElement(uri: String, localName: String, qName: String) =
            this@SVGParserImpl.endElement(uri, localName.ifEmpty { qName })

        override fun processingInstruction(target: String, data: String) =
            this@SVGParserImpl.processingInstruction(target, TextScanner(data))
    }

    // =========================================================================
    // Parser event methods used by both XML parser implementations
    // =========================================================================

    private fun startElement(uri: String, tag: String, attributes: Attributes) {
        if (ignoreDepth > 0) {
            ignoreDepth++
            return
        }
        if (uri != SVG_NAMESPACE && uri != "") return

        when (val elem = SVGElem.fromString(tag)) {
            SVGElem.svg -> svg(attributes)
            SVGElem.g -> container(SVGBase.Group(), attributes)
            SVGElem.defs -> container(SVGBase.Defs(), attributes)
            SVGElem.a -> a(attributes)
            SVGElem.use -> use(attributes)
            SVGElem.path -> path(attributes)
            SVGElem.rect -> rect(attributes)
            SVGElem.circle -> circle(attributes)
            SVGElem.ellipse -> ellipse(attributes)
            SVGElem.line -> line(attributes)
            SVGElem.polyline -> polyLine(PolyLine(), attributes)
            SVGElem.polygon -> polyLine(SVGBase.Polygon(), attributes)
            SVGElem.text ->
                container(SVGBase.Text(), attributes) {
                    parseAttributesTextPosition(it, attributes)
                }
            SVGElem.tspan -> tspan(attributes)
            SVGElem.tref -> tref(attributes)
            SVGElem.switch -> container(SVGBase.Switch(), attributes)
            SVGElem.symbol -> container(SVGBase.Symbol(), attributes)
            SVGElem.marker -> marker(attributes)
            SVGElem.linearGradient -> linearGradient(attributes)
            SVGElem.radialGradient -> radialGradient(attributes)
            SVGElem.stop -> stop(attributes)
            SVGElem.title,
            SVGElem.desc -> metadataTag = elem
            SVGElem.clipPath -> clipPath(attributes)
            SVGElem.textPath -> textPath(attributes)
            SVGElem.pattern -> pattern(attributes)
            SVGElem.image -> image(attributes)
            SVGElem.view -> container(SVGBase.View(), attributes)
            SVGElem.mask -> mask(attributes)
            SVGElem.style -> style(attributes)
            SVGElem.solidColor -> container(SVGBase.SolidColor(), attributes)
            SVGElem.filter -> filterElement(FilterElements.Filter(), attributes)
            SVGElem.UNSUPPORTED -> {
                if (currentElement is FilterElement) {
                    val primitive = FilterElements.create(tag)
                    if (primitive != null) {
                        filterElement(primitive, attributes)
                        return
                    }
                    if (tag.startsWith("fe")) markFilterAsUnsupported("<$tag> is not supported")
                }
                ignoreDepth = 1
            }
        }
    }

    /** @param characters null for a reference to an entity that isn't defined */
    private fun text(characters: String?) {
        if (ignoreDepth > 0) return

        if (metadataTag != null) {
            metadataElementContents = appendText(metadataElementContents, characters)
        } else if (inStyleElement) {
            styleElementContents = appendText(styleElementContents, characters)
        } else {
            (currentElement as? TextContainer)?.appendText(characters)
        }
    }

    /** Fails if the first text is null, like upstream. Later on it becomes "null". */
    private fun appendText(contents: StringBuilder?, characters: String?): StringBuilder =
        (contents ?: StringBuilder(characters!!.length)).append(characters)

    private fun TextContainer.appendText(characters: String?) {
        // The parser can pass us several text nodes in a row. If this happens, we
        // want to collapse them all into one SVGBase.TextSequence node
        val previousSibling = children.lastOrNull()
        if (previousSibling is TextSequence) {
            previousSibling.text += characters
        } else {
            addChild(TextSequence(characters))
        }
    }

    private fun endElement(uri: String, tag: String) {
        if (ignoreDepth > 0) {
            ignoreDepth--
            return
        }
        if (uri != SVG_NAMESPACE && uri != "") return

        when (SVGElem.fromString(tag)) {
            SVGElem.title,
            SVGElem.desc -> {
                metadataElementContents?.let {
                    if (metadataTag == SVGElem.title) svgDocument.title = it.toString()
                    else svgDocument.desc = it.toString()
                    it.clear()
                }
                metadataTag = null
            }
            SVGElem.style ->
                styleElementContents?.let {
                    // Until there are any contents, upstream takes all further text for CSS
                    inStyleElement = false
                    parseCSSStyleSheet(it.toString())
                    it.clear()
                }
            SVGElem.svg,
            SVGElem.g,
            SVGElem.defs,
            SVGElem.a,
            SVGElem.use,
            SVGElem.image,
            SVGElem.text,
            SVGElem.tspan,
            SVGElem.switch,
            SVGElem.symbol,
            SVGElem.marker,
            SVGElem.linearGradient,
            SVGElem.radialGradient,
            SVGElem.stop,
            SVGElem.clipPath,
            SVGElem.textPath,
            SVGElem.pattern,
            SVGElem.view,
            SVGElem.mask,
            SVGElem.solidColor,
            SVGElem.filter -> {
                // This situation has been reported by a user. But I am unable to reproduce this
                // fault. If you can get this error please add your SVG file to
                // https://github.com/BigBadaboom/androidsvg/issues/177
                // For now we'll return a parse exception for consistency (instead of NPE).
                val element =
                    currentElement
                        ?: throw SVGParseException("Unbalanced end element </$tag> found")
                currentElement = element.parent
            }
            // These don't become the current element
            SVGElem.circle,
            SVGElem.ellipse,
            SVGElem.line,
            SVGElem.path,
            SVGElem.polygon,
            SVGElem.polyline,
            SVGElem.rect,
            SVGElem.tref -> {}
            SVGElem.UNSUPPORTED -> {
                val element = currentElement
                if (element is FilterElement && element.nodeName == tag) {
                    currentElement = element.parent
                }
            }
        }
    }

    /** @param data the pseudo-attributes of the processing instruction */
    private fun processingInstruction(target: String, data: TextScanner) {
        if (target != XML_STYLESHEET_PROCESSING_INSTRUCTION || externalFileResolver == null) return

        val attributes = parseProcessingInstructionAttributes(data)

        // If a "type" is specified, make sure it is the CSS type
        val type = attributes["type"]
        if (type != null && type != CSSParser.CSS_MIME_TYPE) return
        // Alternate stylesheets are not supported
        val alternate = attributes["alternate"]
        if (alternate != null && alternate != "no") return

        val href = attributes["href"] ?: return
        val css = externalFileResolver.resolveCSSStyleSheet(href) ?: return
        val media = attributes["media"]
        parseCSSStyleSheet(
            if (media == null || media.trim { it <= ' ' } == "all") css
            else "@media $media { $css}",
        )
    }

    private fun parseProcessingInstructionAttributes(scan: TextScanner): Map<String, String?> =
        buildMap {
            scan.skipWhitespace()
            while (true) {
                val name = scan.nextToken('=') ?: break
                scan.consume('=')
                put(name, scan.nextQuotedString())
                scan.skipWhitespace()
            }
        }

    // =========================================================================
    // Handlers for each SVG element
    // =========================================================================

    /**
     * Sets up a new element, and adds it to the current one.
     *
     * @param parseAttributes parses the attributes that are specific to this element
     */
    private inline fun <T : SvgElementBase> element(
        obj: T,
        attributes: Attributes,
        parseAttributes: (T) -> Unit = {},
    ): T {
        val parent =
            currentElement
                ?: throw SVGParseException("Invalid document. Root element must be <svg>")
        obj.parent = parent
        parseCommonAttributes(obj, attributes)
        parseAttributes(obj)
        parent.addChild(obj)
        return obj
    }

    /** Like [element], for an element that becomes the current one. */
    private inline fun <T : SvgElementBase> container(
        obj: T,
        attributes: Attributes,
        parseAttributes: (T) -> Unit = {},
    ): T = element(obj, attributes, parseAttributes).also { currentElement = it }

    private inline fun Attributes.forEachAttribute(
        action: (attribute: SVGAttr, value: String, index: Int) -> Unit,
    ) {
        for (i in 0..<length) {
            action(SVGAttr.fromString(getLocalName(i)), getTrimmedValue(i), i)
        }
    }

    private fun Attributes.getTrimmedValue(index: Int): String = getValue(index).javaTrim()

    /** Whether an attribute that is called 'href' is an SVG 2 or an XLink one */
    private fun Attributes.isHref(index: Int): Boolean =
        getURI(index).let { it == "" || it == XLINK_NAMESPACE }

    private fun svg(attributes: Attributes) {
        val obj = SVGBase.Svg()
        val parent = currentElement
        obj.parent = parent
        parseCommonAttributes(obj, attributes)
        attributes.forEachAttribute { attribute, value, _ ->
            when (attribute) {
                SVGAttr.x -> obj.x = parseLength(value)
                SVGAttr.y -> obj.y = parseLength(value)
                SVGAttr.width -> obj.width = parseNonNegativeLength(value, "svg", attribute)
                SVGAttr.height -> obj.height = parseNonNegativeLength(value, "svg", attribute)
                else -> {}
            }
        }
        if (parent == null) svgDocument.rootElement = obj else parent.addChild(obj)
        currentElement = obj
    }

    private fun a(attributes: Attributes) =
        container(SVGBase.A(), attributes) { obj ->
            attributes.forEachAttribute { attribute, value, i ->
                if (attribute == SVGAttr.href && attributes.isHref(i)) obj.href = value
            }
        }

    private fun use(attributes: Attributes) =
        container(SVGBase.Use(), attributes) { obj ->
            attributes.forEachAttribute { attribute, value, i ->
                when (attribute) {
                    SVGAttr.x -> obj.x = parseLength(value)
                    SVGAttr.y -> obj.y = parseLength(value)
                    SVGAttr.width -> obj.width = parseNonNegativeLength(value, "use", attribute)
                    SVGAttr.height -> obj.height = parseNonNegativeLength(value, "use", attribute)
                    SVGAttr.href if attributes.isHref(i) -> obj.href = value
                    else -> {}
                }
            }
        }

    private fun image(attributes: Attributes) =
        container(SVGBase.Image(), attributes) { obj ->
            attributes.forEachAttribute { attribute, value, i ->
                when (attribute) {
                    SVGAttr.x -> obj.x = parseLength(value)
                    SVGAttr.y -> obj.y = parseLength(value)
                    // The error messages of upstream say <use>
                    SVGAttr.width -> obj.width = parseNonNegativeLength(value, "use", attribute)
                    SVGAttr.height -> obj.height = parseNonNegativeLength(value, "use", attribute)
                    SVGAttr.href if attributes.isHref(i) -> obj.href = value
                    SVGAttr.preserveAspectRatio ->
                        obj.preserveAspectRatio = PreserveAspectRatio.of(value)
                    else -> {}
                }
            }
        }

    private fun path(attributes: Attributes) =
        element(SVGBase.Path(), attributes) { obj ->
            attributes.forEachAttribute { attribute, value, _ ->
                when (attribute) {
                    SVGAttr.d -> obj.d = parsePath(value)
                    SVGAttr.pathLength -> {
                        val pathLength = parseFloat(value)
                        if (pathLength < 0f) {
                            throw SVGParseException(
                                "Invalid <path> element. pathLength cannot be negative",
                            )
                        }
                        obj.pathLength = pathLength
                    }
                    else -> {}
                }
            }
        }

    private fun rect(attributes: Attributes) =
        element(SVGBase.Rect(), attributes) { obj ->
            attributes.forEachAttribute { attribute, value, _ ->
                when (attribute) {
                    SVGAttr.x -> obj.x = parseLength(value)
                    SVGAttr.y -> obj.y = parseLength(value)
                    SVGAttr.width -> obj.width = parseNonNegativeLength(value, "rect", attribute)
                    SVGAttr.height -> obj.height = parseNonNegativeLength(value, "rect", attribute)
                    SVGAttr.rx -> obj.rx = parseNonNegativeLength(value, "rect", attribute)
                    SVGAttr.ry -> obj.ry = parseNonNegativeLength(value, "rect", attribute)
                    else -> {}
                }
            }
        }

    private fun circle(attributes: Attributes) =
        element(SVGBase.Circle(), attributes) { obj ->
            attributes.forEachAttribute { attribute, value, _ ->
                when (attribute) {
                    SVGAttr.cx -> obj.cx = parseLength(value)
                    SVGAttr.cy -> obj.cy = parseLength(value)
                    SVGAttr.r -> obj.r = parseNonNegativeLength(value, "circle", attribute)
                    else -> {}
                }
            }
        }

    private fun ellipse(attributes: Attributes) =
        element(SVGBase.Ellipse(), attributes) { obj ->
            attributes.forEachAttribute { attribute, value, _ ->
                when (attribute) {
                    SVGAttr.cx -> obj.cx = parseLength(value)
                    SVGAttr.cy -> obj.cy = parseLength(value)
                    SVGAttr.rx -> obj.rx = parseNonNegativeLength(value, "ellipse", attribute)
                    SVGAttr.ry -> obj.ry = parseNonNegativeLength(value, "ellipse", attribute)
                    else -> {}
                }
            }
        }

    private fun line(attributes: Attributes) =
        element(SVGBase.Line(), attributes) { obj ->
            attributes.forEachAttribute { attribute, value, _ ->
                when (attribute) {
                    SVGAttr.x1 -> obj.x1 = parseLength(value)
                    SVGAttr.y1 -> obj.y1 = parseLength(value)
                    SVGAttr.x2 -> obj.x2 = parseLength(value)
                    SVGAttr.y2 -> obj.y2 = parseLength(value)
                    else -> {}
                }
            }
        }

    /** <polyline> and <polygon> elements */
    private fun polyLine(obj: PolyLine, attributes: Attributes) =
        element(obj, attributes) {
            attributes.forEachAttribute { attribute, value, _ ->
                if (attribute == SVGAttr.points) obj.points = parsePoints(value, obj.nodeName)
            }
        }

    private fun parseAttributesTextPosition(obj: TextPositionedContainer, attributes: Attributes) =
        attributes.forEachAttribute { attribute, value, _ ->
            when (attribute) {
                SVGAttr.x -> obj.x = parseLengthList(value)
                SVGAttr.y -> obj.y = parseLengthList(value)
                SVGAttr.dx -> obj.dx = parseLengthList(value)
                SVGAttr.dy -> obj.dy = parseLengthList(value)
                else -> {}
            }
        }

    private fun tspan(attributes: Attributes) {
        requireParentOf<TextContainer>(
            "Invalid document. <tspan> elements are only valid inside <text> or other <tspan> elements.",
        )
        val obj =
            container(SVGBase.TSpan(), attributes) { parseAttributesTextPosition(it, attributes) }
        obj.textRoot = findTextRoot(obj)
    }

    private fun tref(attributes: Attributes) {
        requireParentOf<TextContainer>(
            "Invalid document. <tref> elements are only valid inside <text> or <tspan> elements.",
        )
        val obj =
            element(SVGBase.TRef(), attributes) { obj ->
                attributes.forEachAttribute { attribute, value, i ->
                    if (attribute == SVGAttr.href && attributes.isHref(i)) obj.href = value
                }
            }
        obj.textRoot = findTextRoot(obj)
    }

    private fun textPath(attributes: Attributes) {
        val obj =
            container(SVGBase.TextPath(), attributes) { obj ->
                attributes.forEachAttribute { attribute, value, i ->
                    when (attribute) {
                        SVGAttr.href if attributes.isHref(i) -> obj.href = value
                        SVGAttr.startOffset -> obj.startOffset = parseLength(value)
                        else -> {}
                    }
                }
            }
        obj.textRoot = findTextRoot(obj)
    }

    /** Fails if the element isn't inside a <text>. */
    private fun findTextRoot(obj: SvgElementBase): SVGBase.Text {
        val parent = obj.parent
        return parent as? SVGBase.Text ?: (parent as TextChild).textRoot
    }

    /** Fails if there is a current element, but it has the wrong type. */
    private inline fun <reified T : SvgElementBase> requireParentOf(message: String) {
        val parent = currentElement
        if (parent != null && parent !is T) throw SVGParseException(message)
    }

    private fun marker(attributes: Attributes) =
        container(SVGBase.Marker(), attributes) { obj ->
            attributes.forEachAttribute { attribute, value, _ ->
                when (attribute) {
                    SVGAttr.refX -> obj.refX = parseLength(value)
                    SVGAttr.refY -> obj.refY = parseLength(value)
                    SVGAttr.markerWidth ->
                        obj.markerWidth = parseNonNegativeLength(value, "marker", attribute)
                    SVGAttr.markerHeight ->
                        obj.markerHeight = parseNonNegativeLength(value, "marker", attribute)
                    SVGAttr.markerUnits ->
                        obj.markerUnitsAreUser =
                            parseUnitsAreUser(value, attribute, otherUnits = "strokeWidth")
                    SVGAttr.orient ->
                        obj.orient = if (value == "auto") Float.NaN else parseFloat(value)
                    else -> {}
                }
            }
        }

    private fun linearGradient(attributes: Attributes) =
        container(SVGBase.SvgLinearGradient(), attributes) { obj ->
            parseAttributesGradient(obj, attributes)
            attributes.forEachAttribute { attribute, value, _ ->
                when (attribute) {
                    SVGAttr.x1 -> obj.x1 = parseLength(value)
                    SVGAttr.y1 -> obj.y1 = parseLength(value)
                    SVGAttr.x2 -> obj.x2 = parseLength(value)
                    SVGAttr.y2 -> obj.y2 = parseLength(value)
                    else -> {}
                }
            }
        }

    private fun radialGradient(attributes: Attributes) =
        container(SVGBase.SvgRadialGradient(), attributes) { obj ->
            parseAttributesGradient(obj, attributes)
            attributes.forEachAttribute { attribute, value, _ ->
                when (attribute) {
                    SVGAttr.cx -> obj.cx = parseLength(value)
                    SVGAttr.cy -> obj.cy = parseLength(value)
                    SVGAttr.r -> obj.r = parseNonNegativeLength(value, "radialGradient", attribute)
                    SVGAttr.fx -> obj.fx = parseLength(value)
                    SVGAttr.fy -> obj.fy = parseLength(value)
                    SVGAttr.fr ->
                        obj.fr = parseNonNegativeLength(value, "radialGradient", attribute)
                    else -> {}
                }
            }
        }

    private fun parseAttributesGradient(obj: GradientElement, attributes: Attributes) =
        attributes.forEachAttribute { attribute, value, i ->
            when (attribute) {
                SVGAttr.gradientUnits ->
                    obj.gradientUnitsAreUser = parseUnitsAreUser(value, attribute)
                SVGAttr.gradientTransform -> obj.gradientTransform = parseTransformList(value)
                SVGAttr.spreadMethod ->
                    obj.spreadMethod =
                        GradientSpread.entries.find { it.name == value }
                            ?: throw SVGParseException(
                                "Invalid spreadMethod attribute. \"$value\" is not a valid value.",
                            )
                SVGAttr.href if attributes.isHref(i) -> obj.href = value
                else -> {}
            }
        }

    private fun stop(attributes: Attributes) {
        requireParentOf<GradientElement>(
            "Invalid document. <stop> elements are only valid inside <linearGradient> or <radialGradient> elements.",
        )
        container(SVGBase.Stop(), attributes) { obj ->
            attributes.forEachAttribute { attribute, value, _ ->
                if (attribute == SVGAttr.offset) obj.offset = parseGradientOffset(value)
            }
        }
    }

    private fun parseGradientOffset(value: String): Float {
        if (value.isEmpty()) {
            throw SVGParseException("Invalid offset value in <stop> (empty string)")
        }
        val isPercent = value.endsWith('%')
        val number = parseFloat(value, if (isPercent) value.length - 1 else value.length)
        val offset = if (isPercent) number / 100f else number
        return when {
            offset < 0 -> 0f
            offset > 100 -> 100f
            else -> offset
        }
    }

    private fun clipPath(attributes: Attributes) =
        container(SVGBase.ClipPath(), attributes) { obj ->
            attributes.forEachAttribute { attribute, value, _ ->
                if (attribute == SVGAttr.clipPathUnits) {
                    obj.clipPathUnitsAreUser = parseUnitsAreUser(value, attribute)
                }
            }
        }

    private fun pattern(attributes: Attributes) =
        container(SVGBase.Pattern(), attributes) { obj ->
            attributes.forEachAttribute { attribute, value, i ->
                when (attribute) {
                    SVGAttr.patternUnits ->
                        obj.patternUnitsAreUser = parseUnitsAreUser(value, attribute)
                    SVGAttr.patternContentUnits ->
                        obj.patternContentUnitsAreUser = parseUnitsAreUser(value, attribute)
                    SVGAttr.patternTransform -> obj.patternTransform = parseTransformList(value)
                    SVGAttr.x -> obj.x = parseLength(value)
                    SVGAttr.y -> obj.y = parseLength(value)
                    SVGAttr.width -> obj.width = parseNonNegativeLength(value, "pattern", attribute)
                    SVGAttr.height ->
                        obj.height = parseNonNegativeLength(value, "pattern", attribute)
                    SVGAttr.href if attributes.isHref(i) -> obj.href = value
                    else -> {}
                }
            }
        }

    private fun mask(attributes: Attributes) =
        container(SVGBase.Mask(), attributes) { obj ->
            attributes.forEachAttribute { attribute, value, _ ->
                when (attribute) {
                    SVGAttr.maskUnits -> obj.maskUnitsAreUser = parseUnitsAreUser(value, attribute)
                    SVGAttr.maskContentUnits ->
                        obj.maskContentUnitsAreUser = parseUnitsAreUser(value, attribute)
                    SVGAttr.x -> obj.x = parseLength(value)
                    SVGAttr.y -> obj.y = parseLength(value)
                    SVGAttr.width -> obj.width = parseNonNegativeLength(value, "mask", attribute)
                    SVGAttr.height -> obj.height = parseNonNegativeLength(value, "mask", attribute)
                    else -> {}
                }
            }
        }

    /** <filter> element and its primitives */
    private fun filterElement(obj: FilterElement, attributes: Attributes) =
        element(obj, attributes) {
            currentElement = obj
            try {
                obj.parse(FilterAttributes(attributes))
            } catch (e: SVGParseException) {
                // A broken filter shouldn't prevent the rest of the document from being rendered
                markFilterAsUnsupported("invalid <${obj.nodeName}>: ${e.message}")
            }
        }

    /** Must only be called if the current element is a <filter>, or inside of one. */
    private fun markFilterAsUnsupported(reason: String) {
        Log.w(TAG, "Ignoring <filter>: $reason")
        generateSequence(currentElement) { it.parent }
            .firstNotNullOf { it as? FilterElements.Filter }
            .isUnsupported = true
    }

    // =========================================================================
    // Attribute parsing
    // =========================================================================

    /** Parses the attributes that the element has because of its type. */
    private fun parseCommonAttributes(obj: SvgElementBase, attributes: Attributes) {
        parseAttributesCore(obj, attributes)
        for (i in 0..<attributes.length) {
            val attribute = SVGAttr.fromString(attributes.getLocalName(i))
            val rawValue = attributes.getValue(i)
            val value = rawValue.javaTrim()
            if (obj !is SVGBase.View && value.isNotEmpty()) {
                parseStyleAttribute(obj, attribute, value)
            }
            if (attribute == SVGAttr.transform && obj is HasTransform) {
                // Keep the original, untrimmed value for error messages.
                obj.transform = parseTransformList(rawValue)
            }
            if (obj is SvgElement && obj !is SVGBase.Defs) {
                parseConditionalAttribute(obj, attribute, value)
            }
        }
        if (obj is SvgViewBoxContainer) parseAttributesViewBox(obj, attributes)
    }

    /** Only looks at the first of the attributes. */
    private fun parseAttributesCore(obj: SvgElementBase, attributes: Attributes) {
        for (i in 0..<attributes.length) {
            when (attributes.getQName(i)) {
                "id",
                "xml:id" -> obj.id = attributes.getTrimmedValue(i)
                "xml:space" ->
                    obj.spacePreserve =
                        when (val value = attributes.getTrimmedValue(i)) {
                            "default" -> false
                            "preserve" -> true
                            else ->
                                throw SVGParseException(
                                    "Invalid value for \"xml:space\" attribute: $value",
                                )
                        }
                else -> continue
            }
            break
        }
    }

    /** Parse the attributes that a <switch> element looks at. */
    private fun parseConditionalAttribute(obj: SvgElement, attribute: SVGAttr, value: String) {
        when (attribute) {
            SVGAttr.requiredFeatures -> obj.requiredFeatures = parseRequiredFeatures(value)
            SVGAttr.requiredExtensions -> obj.requiredExtensions = value
            SVGAttr.systemLanguage if obj !is SvgConditionalContainer ->
                obj.systemLanguage = parseSystemLanguage(value)
            SVGAttr.requiredFormats ->
                obj.requiredFormats = TextScanner(value).remainingTokens().toSet()
            SVGAttr.requiredFonts -> obj.requiredFonts = parseFontFamily(value).orEmpty().toSet()
            else -> {}
        }
    }

    private fun parseAttributesViewBox(obj: SvgViewBoxContainer, attributes: Attributes) =
        attributes.forEachAttribute { attribute, value, _ ->
            when (attribute) {
                SVGAttr.viewBox -> obj.viewBox = parseViewBox(value)
                SVGAttr.preserveAspectRatio ->
                    obj.preserveAspectRatio = PreserveAspectRatio.of(value)
                else -> {}
            }
        }

    // =========================================================================
    // Parsing <style> element. Very basic CSS parser.
    // =========================================================================

    private fun style(attributes: Attributes) {
        if (currentElement == null) {
            throw SVGParseException("Invalid document. Root element must be <svg>")
        }

        // Check style sheet is in CSS format
        var isTextCSS = true
        var media = "all"
        attributes.forEachAttribute { attribute, value, _ ->
            when (attribute) {
                SVGAttr.type -> isTextCSS = value == CSSParser.CSS_MIME_TYPE
                SVGAttr.media -> media = value
                else -> {}
            }
        }

        if (isTextCSS && CSSParser.mediaMatches(media)) {
            inStyleElement = true
        } else {
            ignoreDepth = 1
        }
    }

    private fun parseCSSStyleSheet(sheet: String) {
        val parser = CSSParser(CSSParser.Source.Document, externalFileResolver)
        svgDocument.cssRules.addAll(parser.parse(sheet))
    }

    companion object {
        private const val TAG = "SVGParser"

        private const val SVG_NAMESPACE = "http://www.w3.org/2000/svg"
        private const val XLINK_NAMESPACE = "http://www.w3.org/1999/xlink"
        private const val FEATURE_STRING_PREFIX = "http://www.w3.org/TR/SVG11/feature#"

        private const val XML_STYLESHEET_PROCESSING_INSTRUCTION = "xml-stylesheet"

        /** How much of the SVG file preamble we look at to find a doctype definition. */
        private const val ENTITY_WATCH_BUFFER_SIZE = 4096

        // =========================================================================
        // Conditional processing (ie for <switch> element)

        /**
         * Parse the attribute that declares the list of SVG features that must be supported if we
         * are to render this element
         */
        private fun parseRequiredFeatures(value: String): Set<String> =
            TextScanner(value).remainingTokens().mapTo(HashSet()) {
                if (it.startsWith(FEATURE_STRING_PREFIX)) {
                    it.substring(FEATURE_STRING_PREFIX.length)
                } else {
                    // Not a feature string we recognise or support. (In order to avoid accidentally
                    // matches with our truncated feature strings, we'll replace it with a string
                    // we know for sure won't match anything.
                    "UNSUPPORTED"
                }
            }

        /**
         * Parse the attribute that declares the list of languages, one of which must be supported
         * if we are to render this element
         */
        private fun parseSystemLanguage(value: String): Set<String> =
            TextScanner(value).remainingTokens().mapTo(HashSet()) {
                // Get canonical version of language code in case it has changed (see the JavaDoc
                // for Locale.getLanguage())
                // Locale.Builder would reject malformed codes
                @Suppress("DEPRECATION") Locale(it.substringBefore('-'), "", "").language
            }
    }
}
