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

import android.graphics.Matrix
import android.util.Log
import android.util.Xml
import io.github.loshine.mrsvg.internal.androidsvg.PreserveAspectRatio
import io.github.loshine.mrsvg.internal.androidsvg.SVGExternalFileResolver
import io.github.loshine.mrsvg.internal.androidsvg.SVGParseException
import io.github.loshine.mrsvg.internal.androidsvg.utils.FilterElements.FilterAttributes
import io.github.loshine.mrsvg.internal.androidsvg.utils.FilterElements.FilterElement
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.Box
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.CSSClipRect
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.Colour
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.CurrentColor
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.GradientElement
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.GradientSpread
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.HasTransform
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.Length
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.PaintReference
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.PathDefinition
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.PolyLine
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.SolidPaint
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.SvgConditionalContainer
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.SvgElement
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.SvgElementBase
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.SvgPaint
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.SvgViewBoxContainer
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.TextChild
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.TextContainer
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.TextPositionedContainer
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.TextSequence
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.Unit as LengthUnit
import io.github.loshine.mrsvg.internal.androidsvg.utils.Style.ColorInterpolation
import io.github.loshine.mrsvg.internal.androidsvg.utils.Style.FillRule
import io.github.loshine.mrsvg.internal.androidsvg.utils.Style.FontKerning
import io.github.loshine.mrsvg.internal.androidsvg.utils.Style.FontStyle
import io.github.loshine.mrsvg.internal.androidsvg.utils.Style.Isolation
import io.github.loshine.mrsvg.internal.androidsvg.utils.Style.LineCap
import io.github.loshine.mrsvg.internal.androidsvg.utils.Style.LineJoin
import io.github.loshine.mrsvg.internal.androidsvg.utils.Style.RenderQuality
import io.github.loshine.mrsvg.internal.androidsvg.utils.Style.TextAnchor
import io.github.loshine.mrsvg.internal.androidsvg.utils.Style.TextDecoration
import io.github.loshine.mrsvg.internal.androidsvg.utils.Style.TextDirection
import io.github.loshine.mrsvg.internal.androidsvg.utils.Style.VectorEffect
import java.io.BufferedInputStream
import java.io.IOException
import java.io.InputStream
import java.util.Locale
import java.util.zip.GZIPInputStream
import javax.xml.parsers.ParserConfigurationException
import javax.xml.parsers.SAXParserFactory
import kotlin.math.tan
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
    private var ignoring = false
    private var ignoreDepth = 0

    // For handling <title> and <desc>
    private var inMetadataElement = false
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

    /** Supported SVG attributes. The names are the ones used in SVG, with '_' instead of '-'. */
    enum class SVGAttr {
        `class`,
        clip,
        clip_path,
        clipPathUnits,
        clip_rule,
        color,
        color_interpolation_filters,
        cx,
        cy,
        direction,
        dx,
        dy,
        fx,
        fy,
        fr,
        d,
        display,
        fill,
        fill_rule,
        fill_opacity,
        filter,
        flood_color,
        flood_opacity,
        font,
        font_family,
        font_feature_settings,
        font_size,
        font_stretch,
        font_width,
        font_style,
        font_weight,
        font_kerning,
        font_variant,
        font_variant_ligatures,
        font_variant_position,
        font_variant_caps,
        font_variant_numeric,
        font_variant_east_asian,
        font_variation_settings,
        gradientTransform,
        gradientUnits,
        height,
        href,
        image_rendering,
        isolation,
        letter_spacing,
        lighting_color,
        marker,
        marker_start,
        marker_mid,
        marker_end,
        markerHeight,
        markerUnits,
        markerWidth,
        mask,
        maskContentUnits,
        maskUnits,
        media,
        mix_blend_mode,
        offset,
        opacity,
        orient,
        overflow,
        pathLength,
        patternContentUnits,
        patternTransform,
        patternUnits,
        points,
        preserveAspectRatio,
        r,
        refX,
        refY,
        requiredFeatures,
        requiredExtensions,
        requiredFormats,
        requiredFonts,
        rx,
        ry,
        solid_color,
        solid_opacity,
        spreadMethod,
        startOffset,
        stop_color,
        stop_opacity,
        stroke,
        stroke_dasharray,
        stroke_dashoffset,
        stroke_linecap,
        stroke_linejoin,
        stroke_miterlimit,
        stroke_opacity,
        stroke_width,
        style,
        systemLanguage,
        text_anchor,
        text_decoration,
        transform,
        type,
        vector_effect,
        viewBox,
        width,
        word_spacing,
        x,
        y,
        x1,
        y1,
        x2,
        y2,
        viewport_fill,
        viewport_fill_opacity,
        visibility,
        UNSUPPORTED;

        companion object {
            private val byName = entries.associateBy { it.name.replace('_', '-') }

            fun fromString(name: String?): SVGAttr = byName[name] ?: UNSUPPORTED
        }
    }

    /** Only initialised when first used */
    private object ColourKeywords {
        private val rgbByKeyword =
            mapOf(
                "aliceblue" to 0xf0f8ff,
                "antiquewhite" to 0xfaebd7,
                "aqua" to 0x00ffff,
                "aquamarine" to 0x7fffd4,
                "azure" to 0xf0ffff,
                "beige" to 0xf5f5dc,
                "bisque" to 0xffe4c4,
                "black" to 0x000000,
                "blanchedalmond" to 0xffebcd,
                "blue" to 0x0000ff,
                "blueviolet" to 0x8a2be2,
                "brown" to 0xa52a2a,
                "burlywood" to 0xdeb887,
                "cadetblue" to 0x5f9ea0,
                "chartreuse" to 0x7fff00,
                "chocolate" to 0xd2691e,
                "coral" to 0xff7f50,
                "cornflowerblue" to 0x6495ed,
                "cornsilk" to 0xfff8dc,
                "crimson" to 0xdc143c,
                "cyan" to 0x00ffff,
                "darkblue" to 0x00008b,
                "darkcyan" to 0x008b8b,
                "darkgoldenrod" to 0xb8860b,
                "darkgray" to 0xa9a9a9,
                "darkgreen" to 0x006400,
                "darkgrey" to 0xa9a9a9,
                "darkkhaki" to 0xbdb76b,
                "darkmagenta" to 0x8b008b,
                "darkolivegreen" to 0x556b2f,
                "darkorange" to 0xff8c00,
                "darkorchid" to 0x9932cc,
                "darkred" to 0x8b0000,
                "darksalmon" to 0xe9967a,
                "darkseagreen" to 0x8fbc8f,
                "darkslateblue" to 0x483d8b,
                "darkslategray" to 0x2f4f4f,
                "darkslategrey" to 0x2f4f4f,
                "darkturquoise" to 0x00ced1,
                "darkviolet" to 0x9400d3,
                "deeppink" to 0xff1493,
                "deepskyblue" to 0x00bfff,
                "dimgray" to 0x696969,
                "dimgrey" to 0x696969,
                "dodgerblue" to 0x1e90ff,
                "firebrick" to 0xb22222,
                "floralwhite" to 0xfffaf0,
                "forestgreen" to 0x228b22,
                "fuchsia" to 0xff00ff,
                "gainsboro" to 0xdcdcdc,
                "ghostwhite" to 0xf8f8ff,
                "gold" to 0xffd700,
                "goldenrod" to 0xdaa520,
                "gray" to 0x808080,
                "green" to 0x008000,
                "greenyellow" to 0xadff2f,
                "grey" to 0x808080,
                "honeydew" to 0xf0fff0,
                "hotpink" to 0xff69b4,
                "indianred" to 0xcd5c5c,
                "indigo" to 0x4b0082,
                "ivory" to 0xfffff0,
                "khaki" to 0xf0e68c,
                "lavender" to 0xe6e6fa,
                "lavenderblush" to 0xfff0f5,
                "lawngreen" to 0x7cfc00,
                "lemonchiffon" to 0xfffacd,
                "lightblue" to 0xadd8e6,
                "lightcoral" to 0xf08080,
                "lightcyan" to 0xe0ffff,
                "lightgoldenrodyellow" to 0xfafad2,
                "lightgray" to 0xd3d3d3,
                "lightgreen" to 0x90ee90,
                "lightgrey" to 0xd3d3d3,
                "lightpink" to 0xffb6c1,
                "lightsalmon" to 0xffa07a,
                "lightseagreen" to 0x20b2aa,
                "lightskyblue" to 0x87cefa,
                "lightslategray" to 0x778899,
                "lightslategrey" to 0x778899,
                "lightsteelblue" to 0xb0c4de,
                "lightyellow" to 0xffffe0,
                "lime" to 0x00ff00,
                "limegreen" to 0x32cd32,
                "linen" to 0xfaf0e6,
                "magenta" to 0xff00ff,
                "maroon" to 0x800000,
                "mediumaquamarine" to 0x66cdaa,
                "mediumblue" to 0x0000cd,
                "mediumorchid" to 0xba55d3,
                "mediumpurple" to 0x9370db,
                "mediumseagreen" to 0x3cb371,
                "mediumslateblue" to 0x7b68ee,
                "mediumspringgreen" to 0x00fa9a,
                "mediumturquoise" to 0x48d1cc,
                "mediumvioletred" to 0xc71585,
                "midnightblue" to 0x191970,
                "mintcream" to 0xf5fffa,
                "mistyrose" to 0xffe4e1,
                "moccasin" to 0xffe4b5,
                "navajowhite" to 0xffdead,
                "navy" to 0x000080,
                "oldlace" to 0xfdf5e6,
                "olive" to 0x808000,
                "olivedrab" to 0x6b8e23,
                "orange" to 0xffa500,
                "orangered" to 0xff4500,
                "orchid" to 0xda70d6,
                "palegoldenrod" to 0xeee8aa,
                "palegreen" to 0x98fb98,
                "paleturquoise" to 0xafeeee,
                "palevioletred" to 0xdb7093,
                "papayawhip" to 0xffefd5,
                "peachpuff" to 0xffdab9,
                "peru" to 0xcd853f,
                "pink" to 0xffc0cb,
                "plum" to 0xdda0dd,
                "powderblue" to 0xb0e0e6,
                "purple" to 0x800080,
                "rebeccapurple" to 0x663399,
                "red" to 0xff0000,
                "rosybrown" to 0xbc8f8f,
                "royalblue" to 0x4169e1,
                "saddlebrown" to 0x8b4513,
                "salmon" to 0xfa8072,
                "sandybrown" to 0xf4a460,
                "seagreen" to 0x2e8b57,
                "seashell" to 0xfff5ee,
                "sienna" to 0xa0522d,
                "silver" to 0xc0c0c0,
                "skyblue" to 0x87ceeb,
                "slateblue" to 0x6a5acd,
                "slategray" to 0x708090,
                "slategrey" to 0x708090,
                "snow" to 0xfffafa,
                "springgreen" to 0x00ff7f,
                "steelblue" to 0x4682b4,
                "tan" to 0xd2b48c,
                "teal" to 0x008080,
                "thistle" to 0xd8bfd8,
                "tomato" to 0xff6347,
                "turquoise" to 0x40e0d0,
                "violet" to 0xee82ee,
                "wheat" to 0xf5deb3,
                "white" to 0xffffff,
                "whitesmoke" to 0xf5f5f5,
                "yellow" to 0xffff00,
                "yellowgreen" to 0x9acd32,
            )

        fun get(keyword: String): Colour? =
            when (keyword) {
                // Not the singleton, which means that there is no paint at all
                "transparent" -> Colour(0)
                else -> rgbByKeyword[keyword]?.let { Colour(OPAQUE or it) }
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
        if (ignoring) {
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
            SVGElem.desc -> {
                inMetadataElement = true
                metadataTag = elem
            }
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
                ignoring = true
                ignoreDepth = 1
            }
        }
    }

    /** @param characters null for a reference to an entity that isn't defined */
    private fun text(characters: String?) {
        if (ignoring) return

        if (inMetadataElement) {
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
        if (ignoring) {
            if (--ignoreDepth == 0) ignoring = false
            return
        }
        if (uri != SVG_NAMESPACE && uri != "") return

        when (SVGElem.fromString(tag)) {
            SVGElem.title,
            SVGElem.desc -> {
                inMetadataElement = false
                metadataElementContents?.let {
                    if (metadataTag == SVGElem.title) svgDocument.title = it.toString()
                    else svgDocument.desc = it.toString()
                    it.clear()
                }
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

    private fun Attributes.getTrimmedValue(index: Int): String = getValue(index).trim { it <= ' ' }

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

    private fun parsePoints(value: String, tag: String): FloatArray {
        val scan = TextScanner(value)
        var points = FloatArray(8)
        var size = 0
        while (!scan.empty()) {
            val x = scan.nextFloat()
            if (x.isNaN()) {
                throw SVGParseException(
                    "Invalid <$tag> points attribute. Non-coordinate content found in list.",
                )
            }
            val y = scan.possibleNextFloat()
            if (y.isNaN()) {
                throw SVGParseException(
                    "Invalid <$tag> points attribute. There should be an even number of " +
                        "coordinates.",
                )
            }
            scan.skipCommaWhitespace()
            if (size == points.size) points = points.copyOf(size * 2)
            points[size++] = x
            points[size++] = y
        }
        return if (size == points.size) points else points.copyOf(size)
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
        if (obj !is SVGBase.View) parseAttributesStyle(obj, attributes)
        if (obj is HasTransform) parseAttributesTransform(obj, attributes)
        if (obj is SvgElement && obj !is SVGBase.Defs) parseAttributesConditional(obj, attributes)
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

    /** Parse the style attributes for an element. */
    private fun parseAttributesStyle(obj: SvgElementBase, attributes: Attributes) =
        attributes.forEachAttribute { attribute, value, i ->
            when {
                value.isEmpty() -> {} // Empty attribute. Ignore it.
                attribute == SVGAttr.style -> parseStyle(obj, value)
                attribute == SVGAttr.`class` ->
                    obj.classNames = CSSParser.parseClassAttribute(value)
                obj is SVGBase.GraphicsElement && attribute.isNonStyleGraphicsAttribute() -> {}
                else -> {
                    val style = obj.baseStyle ?: Style().also { obj.baseStyle = it }
                    style.processStyleProperty(
                        attributes.getLocalName(i),
                        value,
                        isFromAttribute = true,
                    )
                }
            }
        }

    /** Avoid allocating a Style for shapes that only specify geometry and inherit their paint. */
    private fun SVGAttr.isNonStyleGraphicsAttribute(): Boolean =
        when (this) {
            SVGAttr.d,
            SVGAttr.pathLength,
            SVGAttr.points,
            SVGAttr.x,
            SVGAttr.y,
            SVGAttr.width,
            SVGAttr.height,
            SVGAttr.x1,
            SVGAttr.y1,
            SVGAttr.x2,
            SVGAttr.y2,
            SVGAttr.cx,
            SVGAttr.cy,
            SVGAttr.r,
            SVGAttr.rx,
            SVGAttr.ry,
            SVGAttr.transform,
            SVGAttr.UNSUPPORTED -> true // Includes id, handled by parseAttributesCore.
            else -> false
        }

    /** Parse the attributes that a <switch> element looks at. */
    private fun parseAttributesConditional(obj: SvgElement, attributes: Attributes) =
        attributes.forEachAttribute { attribute, value, _ ->
            when (attribute) {
                SVGAttr.requiredFeatures -> obj.requiredFeatures = parseRequiredFeatures(value)
                SVGAttr.requiredExtensions -> obj.requiredExtensions = value
                SVGAttr.systemLanguage if obj !is SvgConditionalContainer ->
                    obj.systemLanguage = parseSystemLanguage(value)
                SVGAttr.requiredFormats ->
                    obj.requiredFormats = TextScanner(value).remainingTokens().toSet()
                SVGAttr.requiredFonts ->
                    obj.requiredFonts = parseFontFamily(value).orEmpty().toSet()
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

    private fun parseAttributesTransform(obj: HasTransform, attributes: Attributes) =
        attributes.forEachAttribute { attribute, _, i ->
            // The error messages contain the original value
            if (attribute == SVGAttr.transform) {
                obj.transform = parseTransformList(attributes.getValue(i))
            }
        }

    private fun parseTransformList(value: String): Matrix {
        val matrix = Matrix()
        val scan = TextScanner(value)

        fun invalidTransformList() = SVGParseException("Invalid transform list: $value")

        while (!scan.empty()) {
            val function =
                scan.nextFunction()
                    ?: throw SVGParseException(
                        "Bad transform function encountered in transform list: $value",
                    )
            scan.skipWhitespace()
            val isValid =
                when (function) {
                    "matrix" -> {
                        val (a, b, c, d, e) = scan.nextFloats(5)
                        val f = scan.possibleNextFloat()
                        matrix.preConcat(
                            Matrix().apply {
                                setValues(floatArrayOf(a, c, e, b, d, f, 0f, 0f, 1f))
                            },
                        )
                        !f.isNaN()
                    }
                    "translate" -> {
                        val tx = scan.nextFloat()
                        val ty = scan.possibleNextFloat()
                        matrix.preTranslate(tx, if (ty.isNaN()) 0f else ty)
                        !tx.isNaN()
                    }
                    "scale" -> {
                        val sx = scan.nextFloat()
                        val sy = scan.possibleNextFloat()
                        matrix.preScale(sx, if (sy.isNaN()) sx else sy)
                        !sx.isNaN()
                    }
                    "rotate" -> {
                        val (angle, cx, cy) = scan.nextFloats(3)
                        if (cx.isNaN()) matrix.preRotate(angle) else matrix.preRotate(angle, cx, cy)
                        !angle.isNaN() && (cx.isNaN() || !cy.isNaN())
                    }
                    "skewX" -> {
                        val angle = scan.nextFloat()
                        matrix.preSkew(tan(Math.toRadians(angle.toDouble())).toFloat(), 0f)
                        !angle.isNaN()
                    }
                    "skewY" -> {
                        val angle = scan.nextFloat()
                        matrix.preSkew(0f, tan(Math.toRadians(angle.toDouble())).toFloat())
                        !angle.isNaN()
                    }
                    else -> throw SVGParseException("Invalid transform list fn: $function)")
                }
            scan.skipWhitespace()
            if (!isValid || !scan.consume(')')) throw invalidTransformList()

            scan.skipCommaWhitespace()
        }
        return matrix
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
            ignoring = true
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

        /** Unlike the pattern that CSSTextScanner uses, it doesn't match across lines. */
        private val PATTERN_BLOCK_COMMENTS = Regex("/\\*.*?\\*/")

        private const val OPAQUE = 0xff000000.toInt()

        // Special attribute keywords
        const val NONE = "none"
        private const val CURRENTCOLOR = "currentColor"
        private const val NORMAL = "normal"

        /** The system fonts, which we don't support */
        private const val SYSTEM_FONTS = "|caption|icon|menu|message-box|small-caption|status-bar|"

        private val fontSizeKeywords =
            mapOf(
                "xx-small" to Length(0.694f, LengthUnit.pt),
                "x-small" to Length(0.833f, LengthUnit.pt),
                "small" to Length(10.0f, LengthUnit.pt),
                "medium" to Length(12.0f, LengthUnit.pt),
                "large" to Length(14.4f, LengthUnit.pt),
                "x-large" to Length(17.3f, LengthUnit.pt),
                "xx-large" to Length(20.7f, LengthUnit.pt),
                "smaller" to Length(83.33f, LengthUnit.percent),
                "larger" to Length(120f, LengthUnit.percent),
            )

        private val fontWeightKeywords =
            mapOf(
                NORMAL to Style.FONT_WEIGHT_NORMAL,
                "bold" to Style.FONT_WEIGHT_BOLD,
                "bolder" to Style.FONT_WEIGHT_BOLDER,
                "lighter" to Style.FONT_WEIGHT_LIGHTER,
            )

        private val fontWidthKeywords =
            mapOf(
                "ultra-condensed" to 50f,
                "extra-condensed" to 62.5f,
                "condensed" to 75f,
                "semi-condensed" to 87.5f,
                NORMAL to Style.FONT_WIDTH_NORMAL,
                "semi-expanded" to 112.5f,
                "expanded" to 125f,
                "extra-expanded" to 150f,
                "ultra-expanded" to 200f,
            )

        /** Parse the 'style' attribute. */
        private fun parseStyle(obj: SvgElementBase, value: String) {
            val scan = CSSTextScanner(value.replace(PATTERN_BLOCK_COMMENTS, ""))

            while (!scan.empty()) {
                scan.skipWhitespace()
                val propertyName = scan.nextIdentifier()
                scan.skipWhitespace()
                if (scan.consume(';')) continue // Handle stray/extra separators gracefully
                if (!scan.consume(':')) break // Unrecoverable parse error

                scan.skipWhitespace()
                // Empty value. Just ignore this property and keep parsing
                val propertyValue = scan.nextPropertyValue() ?: continue
                scan.skipWhitespace()
                if (scan.empty() || scan.consume(';')) {
                    val style = obj.style ?: Style().also { obj.style = it }
                    style.processStyleProperty(
                        propertyName,
                        propertyValue,
                        isFromAttribute = false,
                    )
                    scan.skipWhitespace()
                }
            }
        }

        // =========================================================================
        // Parsing various SVG value types
        // =========================================================================

        /**
         * Parse an SVG 'Length' value (usually a coordinate).
         *
         * Spec says: `length ::= number ("em" | "ex" | "px" | "in" | "cm" | "mm" | "pt" | "pc" |
         * "%")?`
         */
        fun parseLength(value: String): Length {
            if (value.isEmpty()) throw SVGParseException("Invalid length value (empty string)")

            val end: Int
            val unit: LengthUnit
            val last = value.last()
            if (last == '%') {
                end = value.length - 1
                unit = LengthUnit.percent
            } else if (
                value.length > 2 && last.isLetter() && value[value.lastIndex - 1].isLetter()
            ) {
                end = value.length - 2
                val name = value.substring(end).lowercase()
                unit =
                    LengthUnit.entries.find { it.name == name }
                        ?: throw SVGParseException("Invalid length unit specifier: $value")
            } else {
                end = value.length
                unit = LengthUnit.px
            }
            return Length(parseFloat(value, end), unit)
        }

        private fun parseNonNegativeLength(value: String, tag: String, attribute: SVGAttr): Length {
            val length = parseLength(value)
            if (length.isNegative) {
                throw SVGParseException("Invalid <$tag> element. $attribute cannot be negative")
            }
            return length
        }

        /** Parse a list of Length/Coords */
        private fun parseLengthList(value: String): List<Length> {
            if (value.isEmpty()) throw SVGParseException("Invalid length list (empty string)")

            val scan = TextScanner(value)
            return buildList {
                while (!scan.empty()) {
                    add(
                        scan.nextLength()
                            ?: throw SVGParseException(
                                "Invalid length list value: ${scan.ahead()}",
                            ),
                    )
                    scan.skipCommaWhitespace()
                }
            }
        }

        /** Parse a generic float value. */
        fun parseFloat(value: String): Float {
            if (value.isEmpty()) throw SVGParseException("Invalid float value (empty string)")
            return parseFloat(value, value.length)
        }

        /** Parses the first [end] characters. Anything that follows a valid number is ignored. */
        private fun parseFloat(value: String, end: Int): Float {
            val number = NumberParser().parseNumber(value, 0, end)
            if (number.isNaN()) throw SVGParseException("Invalid float value: $value")
            return number
        }

        /** Parse an opacity value (a float clamped to the range 0..1). */
        fun parseOpacity(value: String): Float? =
            try {
                parseFloat(value).coerceIn(0f, 1f)
            } catch (_: SVGParseException) {
                null
            }

        /** Parse one of the attributes that select a coordinate system. */
        private fun parseUnitsAreUser(
            value: String,
            attribute: SVGAttr,
            otherUnits: String = "objectBoundingBox",
        ): Boolean =
            when (value) {
                "userSpaceOnUse" -> true
                otherUnits -> false
                else -> throw SVGParseException("Invalid value for attribute $attribute")
            }

        /** Parse a viewBox attribute. */
        private fun parseViewBox(value: String): Box {
            val numbers = TextScanner(value).nextFloats(4)
            if (numbers.any { it.isNaN() }) {
                throw SVGParseException("Invalid viewBox definition - should have four numbers")
            }
            val (minX, minY, width, height) = numbers
            if (width < 0) throw SVGParseException("Invalid viewBox. width cannot be negative")
            if (height < 0) throw SVGParseException("Invalid viewBox. height cannot be negative")
            return Box(minX, minY, width, height)
        }

        /** Parse a paint specifier such as in the fill and stroke attributes. */
        fun parsePaintSpecifier(value: String): SvgPaint {
            if (!value.startsWith("url(")) return parseColourSpecifier(value)

            val closeBracket = value.indexOf(')')
            if (closeBracket == -1) return PaintReference(value.substring(4).javaTrim(), null)

            val fallback = value.substring(closeBracket + 1).javaTrim()
            return PaintReference(
                href = value.substring(4, closeBracket).javaTrim(),
                fallback = if (fallback.isEmpty()) null else parseColourSpecifier(fallback),
            )
        }

        private fun String.javaTrim(): String = trim { it <= ' ' }

        private fun parseColourSpecifier(value: String): SolidPaint =
            if (value == NONE) Colour.TRANSPARENT else parseSolidPaint(value)

        /** Parse a colour definition or 'currentColor'. */
        fun parseSolidPaint(value: String): SolidPaint =
            if (value == CURRENTCOLOR) CurrentColor else parseColour(value)

        /** Parse a colour definition. Black if it is invalid. */
        fun parseColour(value: String): Colour {
            if (value[0] == '#') return parseHexColour(value)

            val lowerCase = value.lowercase()
            // In CSS Color 4, these are synonyms, and the alpha parameter is optional in both
            // cases.
            return when {
                lowerCase.startsWith("rgb(") -> parseRgbColour(value.substring(4))
                lowerCase.startsWith("rgba(") -> parseRgbColour(value.substring(5))
                lowerCase.startsWith("hsl(") -> parseHslColour(value.substring(4))
                lowerCase.startsWith("hsla(") -> parseHslColour(value.substring(5))
                // Must be a colour keyword
                else -> ColourKeywords.get(lowerCase)
            } ?: Colour.BLACK
        }

        private fun parseHexColour(value: String): Colour {
            val hex = IntegerParser.parseHex(value, 1, value.length) ?: return Colour.BLACK
            val digits = hex.value
            return when (hex.endPos) {
                4 -> {
                    val r = digits and 0xf00
                    val g = digits and 0x0f0
                    val b = digits and 0x00f
                    Colour(
                        OPAQUE or
                            (r shl 12) or
                            (r shl 8) or
                            (g shl 8) or
                            (g shl 4) or
                            (b shl 4) or
                            b,
                    )
                }
                5 -> {
                    val r = digits and 0xf000
                    val g = digits and 0x0f00
                    val b = digits and 0x00f0
                    val a = digits and 0x000f
                    Colour(
                        (a shl 28) or
                            (a shl 24) or
                            (r shl 8) or
                            (r shl 4) or
                            (g shl 4) or
                            g or
                            b or
                            (b shr 4),
                    )
                }
                7 -> Colour(OPAQUE or digits)
                9 -> Colour((digits shl 24) or (digits ushr 8))
                // Hex value had bad length for a colour
                else -> Colour.BLACK
            }
        }

        /** Parse the parameters of an rgb() or rgba() colour. */
        private fun parseRgbColour(parameters: String): Colour? =
            parseColourParameters(
                parameters,
                nextComponent = {
                    val value = nextFloat()
                    if (!value.isNaN() && consume('%')) (value * 256) / 100 else value
                },
                toRgb = { r, g, b -> (clamp255(r) shl 16) or (clamp255(g) shl 8) or clamp255(b) },
            )

        /** Parse the parameters of an hsl() or hsla() colour. */
        private fun parseHslColour(parameters: String): Colour? =
            parseColourParameters(
                parameters,
                nextComponent = { index ->
                    val value = nextFloat()
                    when {
                        value.isNaN() -> Float.NaN
                        index == 0 -> value.also { consume("deg") } // Optional units
                        consume('%') -> value
                        else -> Float.NaN
                    }
                },
                toRgb = ::hslToRgb,
            )

        /** Parses 3 components and an optional alpha. Returns null if there is an error. */
        private inline fun parseColourParameters(
            parameters: String,
            nextComponent: TextScanner.(index: Int) -> Float,
            toRgb: (Float, Float, Float) -> Int,
        ): Colour? {
            val scan = TextScanner(parameters)
            val first = scan.nextComponent(0)
            if (first.isNaN()) return null

            // If there is a comma, then it is the "legacy" format: rgb(r, g, b, a?).
            // Otherwise we assume it is the new format: rgb[a?](r g b / a?).
            val isLegacyCSSColor3 = scan.skipCommaWhitespace()

            val second = scan.nextComponent(1)
            if (second.isNaN()) return null
            if (isLegacyCSSColor3) {
                if (!scan.skipCommaWhitespace()) return null
            } else {
                scan.skipWhitespace()
            }

            val third = scan.nextComponent(2)
            if (third.isNaN()) return null

            // Now look for optional alpha
            var alpha = Float.NaN
            if (isLegacyCSSColor3) {
                if (scan.skipCommaWhitespace()) alpha = scan.nextFloat()
            } else {
                scan.skipWhitespace()
                if (scan.consume('/')) {
                    scan.skipWhitespace()
                    alpha = scan.nextFloat()
                }
            }
            scan.skipWhitespace()
            if (!scan.consume(')')) return null

            val alphaBits = if (alpha.isNaN()) OPAQUE else clamp255(alpha * 256) shl 24
            return Colour(alphaBits or toRgb(first, second, third))
        }

        /** Clamp a float to the range 0..255 */
        private fun clamp255(value: Float): Int = Math.round(value.coerceIn(0f, 255f))

        /** Hue (degrees), saturation [0, 100], lightness [0, 100] */
        private fun hslToRgb(hueDegrees: Float, saturation: Float, lightness: Float): Int {
            // positive modulo (ie. -10 => 350)
            val positiveHue =
                if (hueDegrees >= 0f) hueDegrees % 360f else (hueDegrees % 360f) + 360f
            val hue = positiveHue / 60f // [0, 360] -> [0, 6]
            val sat = (saturation / 100f).coerceIn(0f, 1f)
            val light = (lightness / 100f).coerceIn(0f, 1f)
            val t2 = if (light <= 0.5f) light * (sat + 1f) else light + sat - (light * sat)
            val t1 = light * 2f - t2
            val r = hueToRgb(t1, t2, hue + 2f)
            val g = hueToRgb(t1, t2, hue)
            val b = hueToRgb(t1, t2, hue - 2f)
            return (clamp255(r * 256f) shl 16) or (clamp255(g * 256f) shl 8) or clamp255(b * 256f)
        }

        private fun hueToRgb(t1: Float, t2: Float, unboundedHue: Float): Float {
            var hue = unboundedHue
            if (hue < 0f) hue += 6f
            if (hue >= 6f) hue -= 6f
            return when {
                hue < 1f -> (t2 - t1) * hue + t1
                hue < 3f -> t2
                hue < 4f -> (t2 - t1) * (4f - hue) + t1
                else -> t1
            }
        }

        /**
         * Parse a font attribute
         *
         * ```
         * [ [ <'font-style'> || <'font-variant'> || <'font-weight'> ]? <'font-size'> [ / <'line-height'> ]? <'font-family'> ] | caption | icon | menu | message-box | small-caption | status-bar | inherit
         * ```
         */
        fun parseFont(style: Style, value: String) {
            // Start by checking for the fixed size standard system font names
            if ("|$value|" in SYSTEM_FONTS) return

            var fontWeight: Float? = null
            var fontStyle: FontStyle? = null
            var fontWidth: Float? = null
            var isSmallCaps = false

            // First part: style/variant/weight (opt - one or more)
            val scan = TextScanner(value)
            var item: String
            while (true) {
                item = scan.nextToken('/') ?: return
                scan.skipWhitespace()
                if (fontWeight != null && fontStyle != null) break
                when {
                    // indeterminate right now which of these this refers to
                    item == NORMAL -> {}
                    fontWeight == null && item in fontWeightKeywords ->
                        fontWeight = fontWeightKeywords[item]
                    fontStyle == null && parseFontStyle(item) != null ->
                        fontStyle = parseFontStyle(item)
                    // Must be a font-variant keyword?
                    !isSmallCaps && item == CSSFontFeatureSettings.FONT_VARIANT_SMALL_CAPS ->
                        isSmallCaps = true
                    fontWidth == null && item in fontWidthKeywords ->
                        fontWidth = fontWidthKeywords[item]
                    // Not any of these. Break and try next section
                    else -> break
                }
            }

            // Second part: font size (reqd) and line-height (opt)
            val fontSize = parseFontSize(item)

            // Check for line-height (which we don't support)
            if (scan.consume('/')) {
                scan.skipWhitespace()
                try {
                    scan.nextToken()?.let(::parseLength)
                } catch (_: SVGParseException) {
                    return
                }
                scan.skipWhitespace()
            }

            // Third part: font family. Upstream fails if it is missing.
            style.fontFamily = parseFontFamily(scan.restOfText()!!)
            style.fontSize = fontSize
            style.fontWeight = fontWeight ?: Style.FONT_WEIGHT_NORMAL
            style.fontStyle = fontStyle ?: FontStyle.normal
            style.fontWidth = fontWidth ?: Style.FONT_WIDTH_NORMAL
            style.fontKerning = FontKerning.auto
            style.setFontVariants(
                ligatures = CSSFontFeatureSettings.LIGATURES_NORMAL,
                position = CSSFontFeatureSettings.POSITION_ALL_OFF,
                caps =
                    if (isSmallCaps) CSSFontFeatureSettings.SMALL_CAPS
                    else CSSFontFeatureSettings.CAPS_ALL_OFF,
                numeric = CSSFontFeatureSettings.NUMERIC_ALL_OFF,
                eastAsian = CSSFontFeatureSettings.EAST_ASIAN_ALL_OFF,
            )
            style.fontFeatureSettings = CSSFontFeatureSettings.FONT_FEATURE_SETTINGS_NORMAL
            style.fontVariationSettings = null
            style.specify(
                Style.SPECIFIED_FONT_FAMILY or
                    Style.SPECIFIED_FONT_SIZE or
                    Style.SPECIFIED_FONT_WEIGHT or
                    Style.SPECIFIED_FONT_STYLE or
                    Style.SPECIFIED_FONT_WIDTH or
                    Style.SPECIFIED_FONT_KERNING or
                    Style.SPECIFIED_FONT_FEATURE_SETTINGS or
                    Style.SPECIFIED_FONT_VARIATION_SETTINGS,
            )
        }

        /** Parse a font family list */
        fun parseFontFamily(value: String): List<String>? {
            val scan = TextScanner(value)
            val fonts = buildList {
                while (!scan.empty()) {
                    val font =
                        scan.nextQuotedString()
                            ?: scan.nextToken(',', allowWhitespace = true)
                            ?: break
                    add(font)
                    scan.skipCommaWhitespace()
                }
            }
            return fonts.ifEmpty { null }
        }

        /** Parse a font size keyword or numerical value */
        fun parseFontSize(value: String): Length? =
            try {
                fontSizeKeywords[value] ?: parseLength(value)
            } catch (_: SVGParseException) {
                null
            }

        /** Parse a font weight keyword or numerical value */
        fun parseFontWeight(value: String): Float? {
            fontWeightKeywords[value]?.let {
                return it
            }
            // Check for a number
            val scan = TextScanner(value)
            val weight = scan.nextFloat()
            scan.skipWhitespace()
            return weight.takeIf {
                scan.empty() && it >= Style.FONT_WEIGHT_MIN && it <= Style.FONT_WEIGHT_MAX
            }
        }

        /** Parse a font width/stretch keyword or numerical value */
        fun parseFontWidth(value: String): Float? {
            fontWidthKeywords[value]?.let {
                return it
            }
            // Check for a percentage value
            val scan = TextScanner(value)
            val width = scan.nextFloat()
            if (!scan.consume('%')) return null
            scan.skipWhitespace()
            // NaN is accepted, if there is only a percent sign
            return if (!scan.empty() || width < Style.FONT_WIDTH_MIN) null else width
        }

        /** Parse a font style keyword */
        fun parseFontStyle(value: String): FontStyle? = FontStyle.entries.find { it.name == value }

        /** Parse a text decoration keyword */
        fun parseTextDecoration(value: String): TextDecoration? =
            when (value) {
                NONE -> TextDecoration.None
                "underline" -> TextDecoration.Underline
                "overline" -> TextDecoration.Overline
                "line-through" -> TextDecoration.LineThrough
                "blink" -> TextDecoration.Blink
                else -> null
            }

        /** Parse a text direction keyword */
        fun parseTextDirection(value: String): TextDirection? =
            when (value) {
                "ltr" -> TextDirection.LTR
                "rtl" -> TextDirection.RTL
                else -> null
            }

        /** Parse fill rule */
        fun parseFillRule(value: String): FillRule? =
            when (value) {
                "nonzero" -> FillRule.NonZero
                "evenodd" -> FillRule.EvenOdd
                else -> null
            }

        /** Parse stroke-linecap */
        fun parseStrokeLineCap(value: String): LineCap? =
            when (value) {
                "butt" -> LineCap.Butt
                "round" -> LineCap.Round
                "square" -> LineCap.Square
                else -> null
            }

        /** Parse stroke-linejoin */
        fun parseStrokeLineJoin(value: String): LineJoin? =
            when (value) {
                "miter" -> LineJoin.Miter
                "round" -> LineJoin.Round
                "bevel" -> LineJoin.Bevel
                else -> null
            }

        /** Parse stroke-dasharray */
        fun parseStrokeDashArray(value: String): List<Length>? {
            val scan = TextScanner(value)
            var sum = 0f
            val dashes = buildList {
                do {
                    val dash = scan.nextLength()
                    if (dash == null || dash.isNegative) return null
                    add(dash)
                    sum += dash.value
                    val isLast = scan.empty()
                    scan.skipCommaWhitespace()
                } while (!isLast)
            }

            // Spec (section 11.4) says if the sum of dash lengths is zero, it should
            // be treated as "none" ie a solid stroke.
            return if (sum == 0f) null else dashes
        }

        /** Parse a text anchor keyword */
        fun parseTextAnchor(value: String): TextAnchor? =
            when (value) {
                "start" -> TextAnchor.Start
                "middle" -> TextAnchor.Middle
                "end" -> TextAnchor.End
                else -> null
            }

        /** Parse an overflow keyword. Returns true if the overflow is visible. */
        fun parseOverflow(value: String): Boolean? =
            when (value) {
                "visible",
                "auto" -> true
                "hidden",
                "scroll" -> false
                else -> null
            }

        /** Parse CSS clip shape (always a rect()) */
        fun parseClip(value: String): CSSClipRect? {
            if (!value.startsWith("rect(")) return null

            val scan = TextScanner(value.substring(5))
            val top = parseLengthOrAuto(scan)
            scan.skipCommaWhitespace()
            val right = parseLengthOrAuto(scan)
            scan.skipCommaWhitespace()
            val bottom = parseLengthOrAuto(scan)
            scan.skipCommaWhitespace()
            val left = parseLengthOrAuto(scan)

            scan.skipWhitespace()
            // Be forgiving. Allow missing ')'.
            if (!scan.consume(')') && !scan.empty()) return null

            return CSSClipRect(top, right, bottom, left)
        }

        private fun parseLengthOrAuto(scan: TextScanner): Length? =
            if (scan.consume("auto")) Length.ZERO else scan.nextLength()

        /** Parse a vector effect keyword */
        fun parseVectorEffect(value: String): VectorEffect? =
            when (value) {
                NONE -> VectorEffect.None
                "non-scaling-stroke" -> VectorEffect.NonScalingStroke
                else -> null
            }

        /** Parse a rendering quality property */
        fun parseRenderQuality(value: String): RenderQuality? =
            RenderQuality.entries.find { it.name == value }

        /** Parse a color-interpolation-filters property */
        fun parseColorInterpolation(value: String): ColorInterpolation? =
            when (value) {
                "sRGB" -> ColorInterpolation.sRGB
                "auto",
                "linearRGB" -> ColorInterpolation.linearRGB
                else -> null
            }

        /** Parse an isolation property */
        fun parseIsolation(value: String): Isolation? = Isolation.entries.find { it.name == value }

        fun parseLetterOrWordSpacing(value: String): Length? =
            if (value == NORMAL) {
                Length.ZERO
            } else {
                try {
                    // Percent units were removed in SVG2 and are treated as an error.
                    parseLength(value).takeIf { it.unit != LengthUnit.percent }
                } catch (_: SVGParseException) {
                    null
                }
            }

        // =========================================================================

        /**
         * Parse the string that defines a path. If there are any errors, the valid portion of the
         * path up until the first error is returned.
         */
        private fun parsePath(value: String): PathDefinition {
            val path = PathDefinition()
            val scan = TextScanner(value)
            var command = scan.nextLetter() ?: return path
            // Invalid path - doesn't start with a move
            if (command != 'M' && command != 'm') return path

            // The last point visited in the subpath
            var currentX = 0f
            var currentY = 0f
            // The initial point of current subpath
            var lastMoveX = 0f
            var lastMoveY = 0f
            // Last control point of the just completed bezier curve.
            var lastControlX = 0f
            var lastControlY = 0f

            fun badCoords(command: Char): PathDefinition {
                Log.e(TAG, "Bad path coords for $command path segment")
                return path
            }

            while (true) {
                scan.skipWhitespace()
                when (command) {
                    'M',
                    'm' -> {
                        var x = scan.nextFloat()
                        var y = scan.checkedNextFloat(x)
                        if (y.isNaN()) return badCoords(command)
                        // Relative moveto at the start of a path is treated as an absolute moveto.
                        if (command == 'm' && !path.isEmpty) {
                            x += currentX
                            y += currentY
                        }
                        path.moveTo(x, y)
                        currentX = x
                        currentY = y
                        lastMoveX = x
                        lastMoveY = y
                        lastControlX = x
                        lastControlY = y
                        // Any subsequent coord pairs should be treated as a lineto.
                        command = if (command == 'm') 'l' else 'L'
                    }
                    'L',
                    'l' -> {
                        var x = scan.nextFloat()
                        var y = scan.checkedNextFloat(x)
                        if (y.isNaN()) return badCoords(command)
                        if (command == 'l') {
                            x += currentX
                            y += currentY
                        }
                        path.lineTo(x, y)
                        currentX = x
                        currentY = y
                        lastControlX = x
                        lastControlY = y
                    }
                    'C',
                    'c' -> {
                        var x1 = scan.nextFloat()
                        var y1 = scan.checkedNextFloat(x1)
                        var x2 = scan.checkedNextFloat(y1)
                        var y2 = scan.checkedNextFloat(x2)
                        var x = scan.checkedNextFloat(y2)
                        var y = scan.checkedNextFloat(x)
                        if (y.isNaN()) return badCoords(command)
                        if (command == 'c') {
                            x += currentX
                            y += currentY
                            x1 += currentX
                            y1 += currentY
                            x2 += currentX
                            y2 += currentY
                        }
                        path.cubicTo(x1, y1, x2, y2, x, y)
                        lastControlX = x2
                        lastControlY = y2
                        currentX = x
                        currentY = y
                    }
                    'S',
                    's' -> {
                        val x1 = 2 * currentX - lastControlX
                        val y1 = 2 * currentY - lastControlY
                        var x2 = scan.nextFloat()
                        var y2 = scan.checkedNextFloat(x2)
                        var x = scan.checkedNextFloat(y2)
                        var y = scan.checkedNextFloat(x)
                        if (y.isNaN()) return badCoords(command)
                        if (command == 's') {
                            x += currentX
                            y += currentY
                            x2 += currentX
                            y2 += currentY
                        }
                        path.cubicTo(x1, y1, x2, y2, x, y)
                        lastControlX = x2
                        lastControlY = y2
                        currentX = x
                        currentY = y
                    }
                    'Z',
                    'z' -> {
                        path.close()
                        currentX = lastMoveX
                        currentY = lastMoveY
                        lastControlX = lastMoveX
                        lastControlY = lastMoveY
                    }
                    'H',
                    'h' -> {
                        var x = scan.nextFloat()
                        if (x.isNaN()) return badCoords(command)
                        if (command == 'h') x += currentX
                        path.lineTo(x, currentY)
                        currentX = x
                        lastControlX = x
                        lastControlY = currentY
                    }
                    'V',
                    'v' -> {
                        var y = scan.nextFloat()
                        if (y.isNaN()) return badCoords(command)
                        if (command == 'v') y += currentY
                        path.lineTo(currentX, y)
                        currentY = y
                        lastControlX = currentX
                        lastControlY = y
                    }
                    'Q',
                    'q' -> {
                        var x1 = scan.nextFloat()
                        var y1 = scan.checkedNextFloat(x1)
                        var x = scan.checkedNextFloat(y1)
                        var y = scan.checkedNextFloat(x)
                        if (y.isNaN()) return badCoords(command)
                        if (command == 'q') {
                            x += currentX
                            y += currentY
                            x1 += currentX
                            y1 += currentY
                        }
                        path.quadTo(x1, y1, x, y)
                        lastControlX = x1
                        lastControlY = y1
                        currentX = x
                        currentY = y
                    }
                    'T',
                    't' -> {
                        val x1 = 2 * currentX - lastControlX
                        val y1 = 2 * currentY - lastControlY
                        var x = scan.nextFloat()
                        var y = scan.checkedNextFloat(x)
                        if (y.isNaN()) return badCoords(command)
                        if (command == 't') {
                            x += currentX
                            y += currentY
                        }
                        path.quadTo(x1, y1, x, y)
                        lastControlX = x1
                        lastControlY = y1
                        currentX = x
                        currentY = y
                    }
                    'A',
                    'a' -> {
                        val rx = scan.nextFloat()
                        val ry = scan.checkedNextFloat(rx)
                        val xAxisRotation = scan.checkedNextFloat(ry)
                        val largeArcFlag = scan.possibleNextFlag()
                        val sweepFlag = scan.checkedNextFlag(largeArcFlag)
                        var x = scan.checkedNextFloat(sweepFlag)
                        var y = scan.checkedNextFloat(x)
                        if (
                            largeArcFlag == null ||
                                sweepFlag == null ||
                                y.isNaN() ||
                                rx < 0 ||
                                ry < 0
                        ) {
                            return badCoords(command)
                        }
                        if (command == 'a') {
                            x += currentX
                            y += currentY
                        }
                        path.arcTo(rx, ry, xAxisRotation, largeArcFlag, sweepFlag, x, y)
                        currentX = x
                        currentY = y
                        lastControlX = x
                        lastControlY = y
                    }
                    else -> return path
                }

                scan.skipCommaWhitespace()
                if (scan.empty()) return path

                val next = scan.nextLetter()
                if (next != null) {
                    command = next
                } else if (command == 'Z' || command == 'z') {
                    // Closepath takes no coordinates, so it cannot repeat implicitly.
                    return path
                }
            }
        }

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

        /**
         * Unlike CSS, the SVG spec seems to indicate that quotes are not allowed in "url()"
         * references
         */
        fun parseFunctionalIRI(value: String): String? =
            if (value.startsWith("url(")) {
                value.substring(4).removeSuffix(")").javaTrim()
            } else {
                null
            }
    }
}
