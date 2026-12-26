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

import android.graphics.Bitmap
import android.graphics.Typeface

/**
 * Resolver class used by the renderer when resolving font, image, and external CSS references.
 *
 * When AndroidSVG encounters a reference to an external object, such as an image, it will call the
 * associated method on this class in an attempt to load it.
 *
 * The default behaviour of each method is to tell AndroidSVG that the reference could not be found.
 * Extend this class, override the methods to customise how AndroidSVG treats font, image, and
 * external CSS references, and assign it to [SVG.externalFileResolver].
 */
internal open class SVGExternalFileResolver {
    /**
     * Called by renderer to resolve font references in `<text>` elements.
     *
     * An implementation of this method should return a `Typeface` instance, or null if you want the
     * renderer to ignore this font request.
     *
     * Note that AndroidSVG does not attempt to cache Typeface references. If you want them cached,
     * for speed or memory reasons, you should do so yourself.
     *
     * If you are using Android O or later, and return a variable Truetype or Opentype font, then
     * AndroidSVG will automatically set the weight, stretch and oblique slant for you. Note that it
     * is quite rare for variable fonts to include the italic variant. Commonly, there will be two
     * files, one with the regular glyphs and one with the italic ones. In those cases, use the
     * [fontStyle] parameter to choose between those two font files, and leave AndroidSVG to do the
     * rest.
     *
     * @param fontFamily Font family name, as specified in a font-family style attribute.
     * @param fontWeight Font weight as specified in a font-weight style attribute (typically 100 -
     *   900).
     * @param fontStyle Font style as specified in a font-style style attribute ("normal", "italic",
     *   "oblique").
     * @param fontStretch Font stretch as specified in a font-stretch style attribute. It is treated
     *   as a percentage value, where 100 maps to "normal". The typical range is between 50
     *   ("ultra-condensed") and 200 ("ultra-expanded").
     */
    open fun resolveFont(
        fontFamily: String,
        fontWeight: Float,
        fontStyle: String,
        fontStretch: Float,
    ): Typeface? = null

    /**
     * Called by renderer to resolve image file references in `<image>` elements.
     *
     * An implementation of this method should return a `Bitmap` instance, or null if you want the
     * renderer to ignore this image.
     *
     * Note that AndroidSVG does not attempt to cache Bitmap references. If you want them cached,
     * for speed or memory reasons, you should do so yourself.
     *
     * @param filename the filename as provided in the xlink:href attribute of an `<image>` element.
     */
    open fun resolveImage(filename: String): Bitmap? = null

    /**
     * Called by the parser to resolve CSS stylesheet file references in `<?xml-stylesheet?>`
     * processing instructions.
     *
     * An implementation of this method should return a `String` whose contents correspond to the
     * URL passed in, or null if the stylesheet could not be found.
     *
     * Note that AndroidSVG does not attempt to cache stylesheet references. If you want them
     * cached, for speed or memory reasons, you should do so yourself.
     *
     * @param url the URL of the CSS file as it appears in the SVG file.
     */
    open fun resolveCSSStyleSheet(url: String): String? = null

    /**
     * Called by renderer to determine whether a particular format is supported. In particular, this
     * method is used in `<switch>` elements when processing `requiredFormats` conditionals.
     *
     * @param mimeType A MIME type (such as "image/jpeg").
     * @return true if your [resolveImage] implementation supports this file format.
     */
    open fun isFormatSupported(mimeType: String): Boolean = false
}
