package io.github.loshine.mrsvg.internal.androidsvg

import io.github.loshine.mrsvg.internal.androidsvg.utils.CSSParser

/**
 * This is a container for pre-parsed CSS that can be used to avoid parsing a raw CSS string on each
 * render. It can be passed to [RenderOptions] like this:
 * ```
 * val css = CSS("...some complex and long css here that takes time to parse...")
 * val renderOptions = RenderOptions().css(css)
 * // And now you can reuse the already parsed css
 * svg1.renderToCanvas(canvas, renderOptions)
 * svg2.renderToCanvas(canvas, renderOptions)
 * ```
 */
internal class CSS(css: String) {
    val ruleset: CSSParser.Ruleset = CSSParser(source = CSSParser.Source.RENDER_OPTIONS).parse(css)
}
