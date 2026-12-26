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

import android.graphics.Canvas
import android.graphics.RectF
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGParserImpl
import java.io.InputStream

/**
 * AndroidSVG is a library for reading, parsing and rendering SVG documents on Android devices.
 *
 * All interaction with AndroidSVG is via this class. Use [getFromInputStream] to read and parse an
 * SVG file, then [renderToCanvas] to render the document:
 * ```
 * val svg = SVG.getFromInputStream(stream)
 * svg.renderToCanvas(canvas, RenderOptions())
 * ```
 */
internal class SVG private constructor(private val base: SVGBase) {
    /**
     * The DPI (dots-per-inch) value to use when rendering. The DPI setting is used in the
     * conversion of "physical" units - such an "pt" or "cm" - to pixel values. The default DPI
     * is 96.
     *
     * You should not normally need to alter the DPI from the default of 96 as recommended by the
     * SVG and CSS specifications.
     */
    var renderDPI: Float by base::renderDPI

    /**
     * Renders this SVG document to a Canvas object.
     *
     * If [renderOptions] has no viewport, it is set to the size of the canvas.
     */
    fun renderToCanvas(canvas: Canvas, renderOptions: RenderOptions = RenderOptions()) =
        base.renderToCanvas(canvas, renderOptions)

    /** Discard geometry computed for the previous viewport, including referenced definitions. */
    fun clearBoundingBoxes() {
        val root = base.rootElement ?: return
        root.boundingBox = null
        val pending = ArrayDeque<SVGBase.SvgConditionalContainer>()
        pending.addLast(root)
        while (pending.isNotEmpty()) {
            val parent = pending.removeLast()
            for (child in parent.children) {
                // Inherited pattern children are already visited through their original parent.
                if (child !is SVGBase.SvgElement || child.parent !== parent) continue
                child.boundingBox = null
                if (child is SVGBase.SvgConditionalContainer) pending.addLast(child)
            }
        }
    }

    /**
     * The contents of the `<title>` element in the SVG document, or an empty string.
     *
     * @throws IllegalArgumentException if there is no current SVG document loaded, like all of the
     *   properties and functions below.
     */
    val documentTitle: String by base::documentTitle

    /** The contents of the `<desc>` element in the SVG document, or an empty string. */
    val documentDescription: String by base::documentDescription

    /**
     * The width of the document as specified in the SVG file.
     *
     * If the width in the document is specified in pixels, that value will be returned. If the
     * value is listed with a physical unit such as "cm", then the current [renderDPI] value will be
     * used to convert that value to pixels. If the width is missing, or in a form which can't be
     * converted to pixels, such as "100%" for example, -1 will be returned.
     */
    val documentWidth: Float by base::documentWidth

    /** The height of the document as specified in the SVG file. See [documentWidth]. */
    val documentHeight: Float by base::documentHeight

    /**
     * Unlike the resolved pixel dimensions, this distinguishes zero from missing or relative
     * lengths.
     */
    val hasExplicitZeroDimension: Boolean
        get() {
            val root = base.rootElement ?: return false
            return root.width?.isZero == true || root.height?.isZero == true
        }

    /** The viewBox attribute of the current SVG document, or null if not set. */
    val documentViewBox: RectF? by base::documentViewBox

    /** The "preserveAspectRatio" attribute of the root `<svg>` element, or null if not set. */
    var documentPreserveAspectRatio: PreserveAspectRatio? by base::documentPreserveAspectRatio

    /**
     * Change the width of the document by altering the "width" attribute of the root `<svg>`
     * element.
     *
     * @param value A valid SVG 'length' attribute, such as "100px" or "10cm".
     * @throws SVGParseException if `value` cannot be parsed successfully.
     */
    fun setDocumentWidth(value: String) = base.setDocumentWidth(value)

    /** Change the height of the document. See [setDocumentWidth]. */
    fun setDocumentHeight(value: String) = base.setDocumentHeight(value)

    /**
     * Change the document view box by altering the "viewBox" attribute of the root `<svg>` element.
     *
     * The viewBox generally describes the bounding box dimensions of the document contents. A valid
     * viewBox is necessary if you want the document scaled to fit the canvas or viewport the
     * document is to be rendered into.
     *
     * By setting a viewBox that describes only a portion of the document, you can reproduce the
     * effect of image sprites.
     */
    fun setDocumentViewBox(minX: Float, minY: Float, width: Float, height: Float) =
        base.setDocumentViewBox(minX, minY, width, height)

    companion object {
        /**
         * Whether the parser allows the expansion of internal entities, for SVGs that get parsed
         * from now on. An example of a document containing an internal entities is:
         * ```
         * <!DOCTYPE svg PUBLIC "-//W3C//DTD SVG 1.0//EN" "http://www.w3.org/TR/2001/REC-SVG-20010904/DTD/svg10.dtd" [
         *   <!ENTITY hello "Hello World!">
         * ]>
         * <svg>
         *    <text>&hello;</text>
         * </svg>
         * ```
         *
         * Entities are useful in some circumstances, but SVG files that use them are quite rare.
         * Note also that enabling entity expansion makes you vulnerable to the
         * [Billion Laughs Attack](https://en.wikipedia.org/wiki/Billion_laughs_attack)
         */
        var isInternalEntitiesEnabled: Boolean = true

        /**
         * The resolver to use for external references such as images, fonts, and CSS stylesheets,
         * in SVGs that get parsed from now on.
         */
        var externalFileResolver: SVGExternalFileResolver? = null

        /**
         * Read and parse an SVG from the given [stream].
         *
         * @throws SVGParseException if there is an error parsing the document.
         */
        fun getFromInputStream(stream: InputStream): SVG =
            SVG(SVGParserImpl(isInternalEntitiesEnabled, externalFileResolver).parseStream(stream))
    }
}
