/*
   Copyright 2018 Paul LeBeau, Cave Rock Software Ltd.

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

import io.github.loshine.mrsvg.internal.androidsvg.utils.CSSParser.Ruleset
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.Box

/**
 * A fluent builder class that creates a render configuration object for [SVG.renderToCanvas].
 *
 * Example usage:
 * ```
 * val renderOptions =
 *     RenderOptions()
 *         .viewPort(100f, 100f, 400f, 300f) // The area of the Canvas to render the SVG into
 *         .css("rect { fill: red; }") // Add some CSS that makes all rectangles red
 * svg.renderToCanvas(canvas, renderOptions)
 * ```
 */
internal class RenderOptions {
    var css: String? = null
        private set

    var cssRuleset: Ruleset? = null
        private set

    var preserveAspectRatio: PreserveAspectRatio? = null
        private set

    var targetId: String? = null
        private set

    var viewBox: Box? = null
        private set

    var viewId: String? = null
        private set

    var viewPort: Box? = null
        private set

    /** True if this instance has had CSS set with `css()`. */
    val hasCss: Boolean
        get() = css.orEmpty().any { it > ' ' } || cssRuleset != null

    /**
     * Specifies some additional CSS rules that will be applied during render in addition to any
     * specified in the file itself. CSS will be parsed during SVG render.
     */
    fun css(css: String) = apply {
        this.css = css
        cssRuleset = null
    }

    /**
     * Specifies some already parsed CSS that will be applied during render in addition to any
     * specified in the file itself.
     */
    fun css(css: CSS) = apply {
        this.css = null
        cssRuleset = css.ruleset
    }

    /**
     * Specifies how the renderer should handle aspect ratio when rendering the SVG. If not
     * specified, the default will be [PreserveAspectRatio.LETTERBOX]. This is equivalent to the SVG
     * default of `xMidYMid meet`.
     */
    fun preserveAspectRatio(preserveAspectRatio: PreserveAspectRatio) = apply {
        this.preserveAspectRatio = preserveAspectRatio
    }

    /**
     * Specifies the `id` of a `<view>` element in the SVG. A `<view>` element is a way to specify a
     * predetermined view of the document, that differs from the default view. For example it can
     * allow you to focus in on a small detail of the document.
     *
     * Note: setting this option will override any [viewBox] or [preserveAspectRatio] settings.
     */
    fun view(viewId: String) = apply { this.viewId = viewId }

    /**
     * Specifies alternative values to use for the root element `viewBox`. Any existing `viewBox`
     * attribute value will be ignored.
     *
     * Note: will be overridden if a [view] is set.
     */
    fun viewBox(minX: Float, minY: Float, width: Float, height: Float) = apply {
        viewBox = Box(minX, minY, width, height)
    }

    /**
     * Describes the viewport into which the SVG should be rendered. If this is not specified, then
     * the whole of the canvas will be used as the viewport.
     */
    fun viewPort(minX: Float, minY: Float, width: Float, height: Float) = apply {
        viewPort = Box(minX, minY, width, height)
    }

    /**
     * Specifies the `id` of an element, in the SVG, to treat as the target element when using the
     * `:target` CSS pseudo class.
     */
    fun target(targetId: String) = apply { this.targetId = targetId }
}
