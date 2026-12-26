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

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrixColorFilter
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.util.Base64
import android.util.Log
import androidx.annotation.RequiresApi
import io.github.loshine.mrsvg.internal.androidsvg.PreserveAspectRatio
import io.github.loshine.mrsvg.internal.androidsvg.RenderOptions
import io.github.loshine.mrsvg.internal.androidsvg.utils.FilterElements.Filter
import io.github.loshine.mrsvg.internal.androidsvg.utils.FilterElements.FilterArea
import io.github.loshine.mrsvg.internal.androidsvg.utils.FilterElements.FilterContext
import io.github.loshine.mrsvg.internal.androidsvg.utils.FilterElements.FilterPrimitive
import io.github.loshine.mrsvg.internal.androidsvg.utils.FilterElements.FilterUnits
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.Box
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.Circle
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.ClipPath
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.Colour
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.Ellipse
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.GradientElement
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.GradientSpread
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.GraphicsElement
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.Group
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.HasTransform
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.Image
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.Length
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.Line
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.Marker
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.Mask
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.NotDirectlyRendered
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.PaintReference
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.PathDefinition
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.PathInterface
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.Pattern
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.PolyLine
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.Polygon
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.SolidColor
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.SolidPaint
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.Stop
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.Svg
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.SvgElement
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.SvgElementBase
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.SvgLinearGradient
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.SvgObject
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.SvgPaint
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.SvgRadialGradient
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.Switch
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.Symbol
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.TRef
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.TSpan
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.Text
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.TextContainer
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.TextPath
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.TextSequence
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.Use
import io.github.loshine.mrsvg.internal.androidsvg.utils.SVGBase.View
import io.github.loshine.mrsvg.internal.androidsvg.utils.Style.CSSBlendMode
import io.github.loshine.mrsvg.internal.androidsvg.utils.Style.FillRule
import io.github.loshine.mrsvg.internal.androidsvg.utils.Style.FontStyle
import io.github.loshine.mrsvg.internal.androidsvg.utils.Style.Isolation
import io.github.loshine.mrsvg.internal.androidsvg.utils.Style.LineCap
import io.github.loshine.mrsvg.internal.androidsvg.utils.Style.LineJoin
import io.github.loshine.mrsvg.internal.androidsvg.utils.Style.RenderQuality
import io.github.loshine.mrsvg.internal.androidsvg.utils.Style.TextAnchor
import io.github.loshine.mrsvg.internal.androidsvg.utils.Style.TextDecoration
import io.github.loshine.mrsvg.internal.androidsvg.utils.Style.TextDirection
import io.github.loshine.mrsvg.internal.androidsvg.utils.Style.VectorEffect
import java.lang.ref.WeakReference
import java.util.Locale
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The rendering part of AndroidSVG. An instance can only render its document once.
 *
 * @param canvas the canvas to draw to. Temporarily replaced while rendering the content of an
 *   element that has a filter.
 */
internal class SVGAndroidRenderer(private var canvas: Canvas, private val document: SVGBase) {
    /**
     * dots per inch. Needed for accurate conversion of length values that have real world units,
     * such as "cm".
     */
    val dpi = document.renderDPI

    private val externalFileResolver = document.externalFileResolver

    // Renderer state
    private var state = RendererState()

    /** Keeps track of render state as we render */
    private val stateStack = ArrayDeque<RendererState>()

    // Keep track of element stack while rendering.
    // The 'render parent' for some elements (eg <use> references) is different from its DOM parent.
    private val parentStack = ArrayDeque<SvgElement>()

    private val activeClipPaths = mutableSetOf<ClipPath>()

    /** Keeps track of current transform as we descend into element tree */
    private val matrixStack = ArrayDeque<Matrix>()

    // Scratch values for a single bounds calculation. Only the resulting Box is retained.
    private val childToParent = Matrix()
    private val childMatrix = Matrix()
    private val mappedBounds = RectF()

    /** The element that is treated as the target of the :target pseudo class */
    private var targetElement: SvgElementBase? = null

    private class RendererState
    private constructor(
        val style: Style,
        val fillPaint: Paint,
        val strokePaint: Paint,
        private var features: CSSFontFeatureSettings,
        private var variations: CSSFontVariationSettings,
    ) {
        var hasFill = false
        var hasStroke = false

        var viewPort: Box? = null
        var viewBox: Box? = null
        var spacePreserve = false

        // Parent state stays on the stack while a child is active. Only detach the mutable
        // settings when text or a font property actually needs them.
        private var inheritedFeatures = false
        private var inheritedVariations = false

        val fontFeatureSet: CSSFontFeatureSettings
            get() {
                if (inheritedFeatures) {
                    features = CSSFontFeatureSettings(features)
                    inheritedFeatures = false
                }
                return features
            }

        val fontVariationSet: CSSFontVariationSettings
            get() {
                if (inheritedVariations) {
                    variations = CSSFontVariationSettings(variations)
                    inheritedVariations = false
                }
                return variations
            }

        /** Set if this state was pushed for an element with a filter. Not inherited by copies. */
        var filterLayer: FilterLayer? = null

        constructor() :
            this(
                Style.defaultStyle(),
                newPaint(Paint.Style.FILL),
                newPaint(Paint.Style.STROKE),
                CSSFontFeatureSettings(),
                CSSFontVariationSettings(),
            )

        fun copy(): RendererState {
            val original = this
            return RendererState(
                    style.clone(),
                    Paint(fillPaint),
                    Paint(strokePaint),
                    features,
                    variations,
                )
                .apply {
                    inheritedFeatures = true
                    inheritedVariations = true
                    hasFill = original.hasFill
                    hasStroke = original.hasStroke
                    // Nested viewports replace these boxes without modifying their parent.
                    viewPort = original.viewPort
                    viewBox = original.viewBox
                    spacePreserve = original.spacePreserve
                }
        }

        private companion object {
            fun newPaint(paintStyle: Paint.Style) =
                Paint().apply {
                    flags =
                        Paint.ANTI_ALIAS_FLAG or Paint.LINEAR_TEXT_FLAG or Paint.SUBPIXEL_TEXT_FLAG
                    hinting = Paint.HINTING_OFF
                    style = paintStyle
                    typeface = Typeface.DEFAULT
                }
        }
    }

    val currentFontSize: Float
        get() = state.fillPaint.textSize

    /** The CSS3 spec says to use 0.5em if there is no way to determine true x-height */
    val currentFontXHeight: Float
        get() = state.fillPaint.textSize / 2f

    /**
     * The current view port in user units. If a viewBox is in effect, then this will return the
     * viewBox since a viewBox transform will have already been applied.
     */
    val effectiveViewPortInUserUnits: Box?
        get() = state.viewBox ?: state.viewPort

    /** Render the whole document. */
    fun renderDocument(renderOptions: RenderOptions) {
        val rootObj = document.rootElement
        if (rootObj == null) {
            Log.w(TAG, "Nothing to render. Document is empty.")
            return
        }

        val viewBox: Box?
        val preserveAspectRatio: PreserveAspectRatio?

        val viewId = renderOptions.viewId
        if (viewId != null) {
            val view = document.getElementById(viewId) as? View
            if (view == null) {
                Log.w(TAG, "View element with id \"$viewId\" not found.")
                return
            }
            viewBox = view.viewBox
            if (viewBox == null) {
                Log.w(TAG, "View element with id \"$viewId\" is missing a viewBox attribute.")
                return
            }
            preserveAspectRatio = view.preserveAspectRatio
        } else {
            viewBox = renderOptions.viewBox ?: rootObj.viewBox
            preserveAspectRatio = renderOptions.preserveAspectRatio ?: rootObj.preserveAspectRatio
        }

        if (renderOptions.hasCss) {
            val rules =
                renderOptions.css?.let {
                    CSSParser(CSSParser.Source.RenderOptions, externalFileResolver).parse(it)
                } ?: renderOptions.cssRuleset
            rules?.let(document.cssRules::addAll)
        }

        targetElement = renderOptions.targetId?.let(document::getElementById)

        // Initialise the style state properties like Paints etc using a fresh instance of Style
        updateStyle(state, Style.defaultStyle())
        checkXMLSpaceAttribute(rootObj)

        val viewPort = checkNotNull(renderOptions.viewPort).copy()
        // If root element specifies a width, then we need to adjust our default viewPort that was
        // based on the canvas size
        rootObj.width?.let { viewPort.width = it.floatValue(this, viewPort.width) }
        rootObj.height?.let { viewPort.height = it.floatValue(this, viewPort.height) }

        // Each document gets a fresh renderer. Only the canvas needs a transparent root layer
        // to isolate blend modes from the background.
        canvasSaveLayer(null)
        renderSvg(rootObj, viewPort, viewBox, preserveAspectRatio)
        canvas.restore()

        if (renderOptions.hasCss) {
            document.cssRules.removeFromSource(CSSParser.Source.RenderOptions)
        }
    }

    // ==============================================================================
    // Render dispatcher

    private fun render(obj: SvgObject) {
        if (obj is NotDirectlyRendered) return

        // Save state
        statePush()

        checkXMLSpaceAttribute(obj)

        when (obj) {
            is Svg ->
                renderSvg(
                    obj,
                    // <svg> elements establish a new viewport.
                    makeViewPort(obj.x, obj.y, obj.width, obj.height),
                    obj.viewBox,
                    obj.preserveAspectRatio,
                )
            is Use -> renderUse(obj)
            is Switch -> renderGroup(obj) { renderSwitchChild(obj) }
            is Group -> renderGroup(obj) { renderChildren(obj) } // Includes <a> elements
            is Image -> renderImage(obj)
            is SVGBase.Path -> renderPath(obj)
            is SVGBase.Rect ->
                if (!obj.width.isMissingOrZero && !obj.height.isMissingOrZero) renderShape(obj)
            is Circle -> if (!obj.r.isMissingOrZero) renderShape(obj)
            is Ellipse -> if (!obj.rx.isMissingOrZero && !obj.ry.isMissingOrZero) renderShape(obj)
            is Line -> renderLine(obj)
            is PolyLine -> renderPolyLine(obj) // Includes <polygon> elements
            is Text -> renderText(obj)
            else -> {}
        }

        // Restore state
        statePop()
    }

    private val Length?.isMissingOrZero: Boolean
        get() = this == null || isZero

    // ==============================================================================

    private fun renderChildren(obj: SvgElement) {
        parentPush(obj)
        obj.children.forEach(::render)
        parentPop()
    }

    // ==============================================================================

    private fun statePush() {
        canvas.save()
        styleStatePush()
    }

    private fun statePop() {
        // Restore matrix and clip
        canvas.restore()
        styleStatePop()
    }

    /** Save style state */
    private fun styleStatePush() {
        stateStack.addLast(state)
        state = state.copy()
    }

    /** Restore style state */
    private fun styleStatePop() {
        state = stateStack.removeLast()
    }

    /**
     * Without bounds, Android uses Canvas.getClipBounds(), which can cut off content. See
     * [visibleArea].
     */
    private fun canvasSaveLayer(paint: Paint?) {
        canvas.saveLayer(visibleArea, paint)
    }

    // ==============================================================================

    /** Deprecated because it isn't reliable for hardware accelerated canvases. */
    @Suppress("DEPRECATION")
    private val canvasMatrix: Matrix
        get() = canvas.matrix

    private fun parentPush(obj: SvgElement) {
        parentStack.addLast(obj)
        matrixStack.addLast(canvasMatrix)
    }

    private fun parentPop() {
        parentStack.removeLast()
        matrixStack.removeLast()
    }

    // ==============================================================================

    private fun updateStyleForElement(obj: SvgElementBase, state: RendererState = this.state) {
        state.style.resetNonInheritingProperties(isRootSVG = obj.parent == null)

        // Apply the styles defined by style attributes on the element
        obj.baseStyle?.let { updateStyle(state, it) }

        // Apply the styles from any CSS files or <style> elements
        for (rule in document.cssRules.rules) {
            if (CSSParser.ruleMatch(targetElement, rule.selector, obj)) {
                updateStyle(state, rule.style)
            }
        }

        // Apply the styles defined by the 'style' attribute. They have the highest precedence.
        obj.style?.let { updateStyle(state, it) }
    }

    /** Check and update xml:space handling. */
    private fun checkXMLSpaceAttribute(obj: SvgObject) {
        if (obj is SvgElementBase) obj.spacePreserve?.let { state.spacePreserve = it }
    }

    /** Fill a path with either the given paint, or if a pattern is set, with the pattern. */
    private fun doFilledPath(obj: SvgElement, path: Path) {
        // First check for pattern fill. It requires special handling.
        val pattern = resolvePattern(state.style.fill)
        if (pattern != null) {
            fillWithPattern(obj, path, pattern)
        } else {
            // Otherwise do a normal fill
            canvas.drawPath(path, state.fillPaint)
        }
    }

    private fun resolvePattern(paint: SvgPaint): Pattern? =
        (paint as? PaintReference)?.let { document.resolveIRI(it.href) as? Pattern }

    private fun doStroke(path: Path) {
        // TODO handle degenerate subpaths properly
        if (state.style.vectorEffect != VectorEffect.NonScalingStroke) {
            canvas.drawPath(path, state.strokePaint)
            return
        }

        // For non-scaling-stroke, the stroke width is not transformed along with the path.
        // It will be rendered at the same width no matter how the document contents are
        // transformed.

        // First step: get the current canvas matrix
        val currentMatrix = canvasMatrix
        // Transform the path using this transform
        val transformedPath = Path()
        path.transform(currentMatrix, transformedPath)
        // Reset the current canvas transform completely
        canvas.setMatrix(Matrix())

        // If there is a shader (such as a gradient), we need to update its transform also
        val shader: Shader? = state.strokePaint.shader
        val currentShaderMatrix = Matrix()
        if (shader != null) {
            shader.getLocalMatrix(currentShaderMatrix)
            val newShaderMatrix = Matrix(currentShaderMatrix)
            newShaderMatrix.postConcat(currentMatrix)
            shader.setLocalMatrix(newShaderMatrix)
        }

        // Render the transformed path. The stroke width used will be in unscaled device units.
        canvas.drawPath(transformedPath, state.strokePaint)

        // Return the current canvas transform to what it was before all this happened
        canvas.setMatrix(currentMatrix)
        // And reset the shader matrix also
        shader?.setLocalMatrix(currentShaderMatrix)
    }

    // ==============================================================================
    // Renderers for each element type

    /**
     * When called from renderDocument, we pass in our own viewBox. If rendering the whole document,
     * it will be rootObj.viewBox. When rendering a view it will be the viewBox from the <view>
     * element.
     *
     * When referenced by a <use> element, it's width and height take precedence over the ones in
     * the <svg> object.
     */
    private fun renderSvg(
        obj: Svg,
        viewPort: Box,
        viewBox: Box?,
        preserveAspectRatio: PreserveAspectRatio?,
    ) {
        if (viewPort.width == 0f || viewPort.height == 0f) return

        updateStyleForElement(obj)

        if (!display()) return

        state.viewPort = viewPort
        clipOverflow(viewPort)
        checkForClipPath(obj, viewPort)

        if (viewBox != null) {
            val positioning = preserveAspectRatio ?: obj.preserveAspectRatio ?: DEFAULT_ASPECT_RATIO
            canvas.concat(calculateViewBoxTransform(viewPort, viewBox, positioning))
            // Note: definitely obj.viewBox here. Not viewBox parameter.
            state.viewBox = obj.viewBox
        } else {
            canvas.translate(viewPort.minX, viewPort.minY)
            state.viewBox = null
        }

        withLayer(obj) {
            // Action the viewport-fill property (if set)
            viewportFill()

            renderChildren(obj)
        }
        updateParentBoundingBox(obj)
    }

    /** Derive the viewport from the x, y, width and height attributes of an object */
    private fun makeViewPort(x: Length?, y: Length?, width: Length?, height: Length?): Box {
        // Set as soon as the root element is being rendered
        val current = checkNotNull(effectiveViewPortInUserUnits)
        return Box(
            x?.floatValueX(this) ?: 0f,
            y?.floatValueY(this) ?: 0f,
            width?.floatValueX(this) ?: current.width, // default 100%
            height?.floatValueY(this) ?: current.height,
        )
    }

    // ==============================================================================

    /** Render <g>, <a> and <switch> elements */
    private inline fun renderGroup(obj: Group, renderContent: () -> Unit) {
        updateStyleForElement(obj)

        if (!display()) return

        applyTransform(obj)

        checkForClipPath(obj)

        withLayer(obj, renderContent)
        updateParentBoundingBox(obj)
    }

    private fun applyTransform(obj: HasTransform) {
        obj.transform?.let { canvas.concat(it) }
    }

    // ==============================================================================

    /**
     * Called by an object to update it's parent's bounding box.
     *
     * This operation is made more tricky because the child's bbox is in the child's coordinate
     * space, but the parent needs it in the parent's coordinate space.
     */
    private fun updateParentBoundingBox(obj: SvgElement) {
        // skip this if obj is root element
        if (obj.parent == null) return
        // empty bbox, possibly as a result of a badly defined element (eg bad use reference etc)
        val childBox = obj.boundingBox ?: return

        // Get the inverse of the child transform
        if (!matrixStack.last().invert(childToParent)) return
        // Now concatenate the parent's matrix to create a child-to-parent transform
        @Suppress("DEPRECATION") canvas.getMatrix(childMatrix)
        childToParent.preConcat(childMatrix)

        // Update the parent bounding box with the transformed bbox
        val bounds = mapBounds(childBox, childToParent)
        val parent = parentStack.last()
        val parentBox = parent.boundingBox
        if (parentBox == null) parent.boundingBox = bounds.toBox() else parentBox.union(bounds)
    }

    /** Returns temporary bounds that are overwritten by the next call. */
    private fun mapBounds(box: Box, matrix: Matrix): RectF {
        mappedBounds.set(box.minX, box.minY, box.maxX, box.maxY)
        matrix.mapRect(mappedBounds)
        return mappedBounds
    }

    // ==============================================================================

    /**
     * Renders the content of an element. If it can't be drawn directly, because the element is
     * transparent for example, it is composited using an extra layer.
     */
    private inline fun withLayer(obj: SvgElement, renderContent: () -> Unit) {
        val compositing = pushLayer()
        renderContent()
        if (compositing) popLayer(obj)
    }

    /**
     * @param opacityAdjustment is used by fillWithPattern() in order to apply the fillOpacity for
     *   the pattern
     */
    private fun pushLayer(opacityAdjustment: Float = 1f): Boolean {
        val filter = resolveFilter()
        if (filter == null && !requiresCompositing() && opacityAdjustment == 1f) return false

        // Custom version of statePush() that also saves the layer
        val savePaint = Paint()
        savePaint.alpha = clamp255(state.style.opacity.orFail() * opacityAdjustment)
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                state.style.mixBlendMode != CSSBlendMode.normal
        ) {
            savePaint.blendMode = state.style.mixBlendMode.toBlendMode()
        }
        canvasSaveLayer(savePaint)

        styleStatePush()

        if (filter != null) state.filterLayer = pushFilterLayer(filter)

        // After this method completes, the caller will draw the masked object to it's own layer.
        // That will later be composited together with our mask layer (in popLayer())
        val mask = state.style.mask
        // Check the we are referencing a mask element
        if (mask != null && document.resolveIRI(mask) !is Mask) {
            // This is an invalid mask reference - disable this object's mask
            Log.e(TAG, "Mask reference '$mask' not found")
            state.style.mask = null
        }
        return true
    }

    /**
     * @param obj The object we are compositing. Compositing happens if the obj is not fully opaque,
     *   or if it has a mask.
     * @param originalObjBBox Normally equal to obj.boundingBox. However, if obj is a mask, then
     *   this is the bounding box of the original object to which the mask was applied.
     */
    private fun popLayer(obj: SvgElement, originalObjBBox: Box? = obj.boundingBox) {
        // Filters are applied before masking and opacity
        state.filterLayer?.let { popFilterLayer(it, obj, originalObjBBox) }

        // If this is masked content, apply the mask now
        val mask = document.resolveIRI(state.style.mask)
        if (mask is Mask) {
            // The masked content has been drawn, now we have to composite it with our mask layer.
            // The mask has to be built from two parts:
            // Step 1: Apply a luminanceToAlpha conversion to the mask content.
            // Step 2: Multiply the mask's alpha to the alpha channel generated in step 1.

            // Final mask gets composited using Porter Duff mode DST_IN
            val dstInPaint = Paint()
            dstInPaint.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
            canvasSaveLayer(dstInPaint)

            // Step 1
            // ColorFilter that does the SVG luminanceToAlpha conversion
            val luminanceToAlphaPaint = Paint()
            luminanceToAlphaPaint.colorFilter =
                ColorMatrixColorFilter(FilterEffects.luminanceToAlphaMatrix())
            canvasSaveLayer(luminanceToAlphaPaint) // TODO use real mask bounds
            // Render the mask content into the step 1 layer
            renderMask(mask, obj, originalObjBBox)
            // The restore applies the luminanceToAlpha conversion
            canvas.restore()

            // Step 2
            canvasSaveLayer(dstInPaint)
            // Render the mask content (again) into the step 2 part
            renderMask(mask, obj, originalObjBBox)
            // The retore composites the luminanceToAlpha layer with the masks alpha
            canvas.restore()

            // Apply the final mask to the original object waiting in the open layer created in
            // pushLayer()
            canvas.restore()
        }

        statePop()
    }

    private fun requiresCompositing(): Boolean {
        val style = state.style
        return style.opacity.orFail() < 1.0f ||
            style.mask != null ||
            style.isolation == Isolation.isolate ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                style.mixBlendMode != CSSBlendMode.normal)
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun CSSBlendMode.toBlendMode(): BlendMode? =
        when (this) {
            CSSBlendMode.multiply -> BlendMode.MULTIPLY
            CSSBlendMode.screen -> BlendMode.SCREEN
            CSSBlendMode.overlay -> BlendMode.OVERLAY
            CSSBlendMode.darken -> BlendMode.DARKEN
            CSSBlendMode.lighten -> BlendMode.LIGHTEN
            CSSBlendMode.color_dodge -> BlendMode.COLOR_DODGE
            CSSBlendMode.color_burn -> BlendMode.COLOR_BURN
            CSSBlendMode.hard_light -> BlendMode.HARD_LIGHT
            CSSBlendMode.soft_light -> BlendMode.SOFT_LIGHT
            CSSBlendMode.difference -> BlendMode.DIFFERENCE
            CSSBlendMode.exclusion -> BlendMode.EXCLUSION
            CSSBlendMode.hue -> BlendMode.HUE
            CSSBlendMode.saturation -> BlendMode.SATURATION
            CSSBlendMode.color -> BlendMode.COLOR
            CSSBlendMode.luminosity -> BlendMode.LUMINOSITY
            CSSBlendMode.normal,
            CSSBlendMode.UNSUPPORTED -> null
        }

    // ==============================================================================
    // Filters

    /**
     * An offscreen bitmap that receives the content of an element, so that a filter can be applied
     * to it. A point (x,y) in the user space of the element is at (x * scaleX - originX, y * scaleY
     * - originY).
     */
    private class FilterLayer(
        val filter: Filter,
        val inputs: List<IntArray>,
        val parentCanvas: Canvas,
        val bitmap: Bitmap,
        val scaleX: Float,
        val scaleY: Float,
        val originX: Float,
        val originY: Float,
    )

    /**
     * Returns the filter for the current element, or null if there is none or if we can't render it
     */
    private fun resolveFilter(): Filter? {
        val iri = state.style.filter ?: return null
        val filter = document.resolveIRI(iri)
        if (filter !is Filter) {
            Log.e(TAG, "Filter reference '$iri' not found")
            return null
        }
        if (filter.isUnsupported) {
            Log.w(TAG, "Ignoring filter '$iri' because it uses unsupported features")
            return null
        }
        return filter
    }

    /**
     * Redirects rendering to an offscreen bitmap, until popFilterLayer() is called. Returns null,
     * leaving the canvas as it is, if nothing would be visible.
     */
    private fun pushFilterLayer(filter: Filter): FilterLayer? {
        val clip = visibleArea ?: return null

        // The layer has the scale of the canvas, but not its rotation or skew, because filters
        // operate along the axes of the user space.
        val m = FloatArray(9)
        canvasMatrix.getValues(m)
        var scaleX = hypot(m[Matrix.MSCALE_X].toDouble(), m[Matrix.MSKEW_Y].toDouble()).toFloat()
        var scaleY = hypot(m[Matrix.MSKEW_X].toDouble(), m[Matrix.MSCALE_Y].toDouble()).toFloat()

        // Content that is not visible itself can still be moved or blurred into the visible area.
        // The bounding box of a group isn't known yet, so assume it is no larger than the visible
        // area.
        val clipBox = Box(clip.left, clip.top, clip.width(), clip.height())
        val units = FilterUnits(1f, 1f, 0f, 0f, clipBox.takeUnless { filter.primitiveUnitsAreUser })
        val inputs = filter.resolveInputs()
        val reachX = FloatArray(inputs.size)
        val reachY = FloatArray(inputs.size)
        for ((i, primitive) in filter.primitives.withIndex()) {
            for (input in inputs[i]) {
                if (input >= 0) {
                    reachX[i] = max(reachX[i], reachX[input])
                    reachY[i] = max(reachY[i], reachY[input])
                }
            }
            reachX[i] += primitive.reachX(units)
            reachY[i] += primitive.reachY(units)
        }
        // The last primitive produces the result of the filter
        val marginX = reachX.lastOrNull() ?: 0f
        val marginY = reachY.lastOrNull() ?: 0f

        val width = clip.width() + 2 * marginX
        val height = clip.height() + 2 * marginY
        val pixels = width * scaleX * height * scaleY
        if (!(pixels > 0f) || pixels.isInfinite()) return null
        if (pixels > MAX_FILTER_PIXELS) {
            val reduction = sqrt(MAX_FILTER_PIXELS / pixels)
            scaleX *= reduction
            scaleY *= reduction
        }

        // Align the layer with the pixels of the canvas, so that unscaled content stays sharp
        val translationX = m[Matrix.MTRANS_X]
        val translationY = m[Matrix.MTRANS_Y]
        val originX = floor((clip.left - marginX) * scaleX + translationX) - translationX
        val originY = floor((clip.top - marginY) * scaleY + translationY) - translationY
        val bitmap =
            Bitmap.createBitmap(
                ceil(width * scaleX).toInt() + 1,
                ceil(height * scaleY).toInt() + 1,
                Bitmap.Config.ARGB_8888,
            )
        val layer = FilterLayer(filter, inputs, canvas, bitmap, scaleX, scaleY, originX, originY)

        canvas = makeFilterCanvas(bitmap, scaleX, scaleY, originX, originY)
        return layer
    }

    /**
     * The part of the user space that is not clipped away, or null if there is none.
     *
     * Canvas.getClipBounds() rounds to whole user units, which can be very large. So get it in
     * pixels instead.
     */
    private val visibleArea: RectF?
        get() {
            val inverse = Matrix()
            if (!canvasMatrix.invert(inverse)) return null

            val pixels = Rect()
            canvas.save()
            canvas.concat(inverse)
            val isVisible = canvas.getClipBounds(pixels)
            canvas.restore()
            if (!isVisible) return null

            return RectF(pixels).also { inverse.mapRect(it) }
        }

    private fun popFilterLayer(layer: FilterLayer, obj: SvgElement, objBBox: Box?) {
        // Without a bounding box there is nothing to apply the filter to
        if (objBBox != null) applyFilter(layer, obj, objBBox)

        canvas = layer.parentCanvas
        val layerToUser = Matrix()
        layerToUser.setTranslate(layer.originX, layer.originY)
        layerToUser.postScale(1f / layer.scaleX, 1f / layer.scaleY)
        canvas.drawBitmap(layer.bitmap, layerToUser, Paint(Paint.FILTER_BITMAP_FLAG))
    }

    private fun applyFilter(layer: FilterLayer, obj: SvgElement, objBBox: Box) {
        val filter = layer.filter
        val bitmap = layer.bitmap
        val region = makeFilterBox(filter, filter.filterUnitsAreUser, objBBox)
        val area = toPixels(region, layer.scaleX, layer.scaleY, layer.originX, layer.originY)
        val inputs = layer.inputs
        // A filter without primitives makes the element invisible.
        if (inputs.isEmpty() || !area.intersect(0, 0, bitmap.width, bitmap.height)) {
            bitmap.eraseColor(Color.TRANSPARENT)
            return
        }

        val width = area.width()
        val height = area.height()
        val source = IntArray(width * height)
        bitmap.getPixels(source, 0, width, area.left, area.top, width, height)
        bitmap.eraseColor(Color.TRANSPARENT)

        val count = inputs.size

        // For each primitive, find the last one that uses its result. It is zero if the result
        // isn't needed at all.
        val lastUse = IntArray(count)
        lastUse[count - 1] = count
        for (i in inputs.indices.reversed()) {
            if (lastUse[i] == 0) continue
            for (input in inputs[i]) {
                if (input >= 0) lastUse[input] = max(lastUse[input], i)
            }
        }

        val units =
            FilterUnits(
                layer.scaleX,
                layer.scaleY,
                layer.originX + area.left,
                layer.originY + area.top,
                objBBox.takeUnless { filter.primitiveUnitsAreUser },
            )
        val subregions = mutableListOf<Box>()
        val results = arrayOfNulls<IntArray>(count)
        for ((i, primitive) in filter.primitives.withIndex()) {
            val subregion =
                makePrimitiveSubregion(
                    primitive,
                    inputs[i].map { if (it >= 0) subregions[it] else region },
                    region,
                    filter.primitiveUnitsAreUser,
                    objBBox,
                )
            subregions += subregion
            if (lastUse[i] == 0) continue

            val pixels =
                toPixels(subregion, units.scaleX, units.scaleY, units.originX, units.originY)
            if (!pixels.intersect(0, 0, width, height)) pixels.setEmpty()
            // Primitives take their properties from their own ancestors, not from the filtered
            // element
            val style = findInheritFromAncestorState(primitive).style
            val context = FilterContext(this, width, height, units, subregion, pixels, style)

            val images =
                inputs[i].map { input ->
                    when (input) {
                        Filter.SOURCE_GRAPHIC -> source
                        Filter.SOURCE_ALPHA -> FilterEffects.sourceAlpha(source)
                        Filter.FILL_PAINT -> renderFilterPaint(isFill = true, context, obj)
                        Filter.STROKE_PAINT -> renderFilterPaint(isFill = false, context, obj)
                        else -> checkNotNull(results[input])
                    }
                }

            results[i] =
                FilterEffects.crop(
                    primitive.render(context, images),
                    width,
                    height,
                    pixels.left,
                    pixels.top,
                    pixels.right,
                    pixels.bottom,
                )

            // Release images that are no longer needed
            for (input in inputs[i]) {
                if (input >= 0 && lastUse[input] == i) results[input] = null
            }
        }
        val result = checkNotNull(results[count - 1])
        bitmap.setPixels(result, 0, width, area.left, area.top, width, height)
    }

    /** Fills an image with the fill or stroke of the element that is being filtered */
    private fun renderFilterPaint(
        isFill: Boolean,
        context: FilterContext,
        obj: SvgElement,
    ): IntArray {
        val bitmap = Bitmap.createBitmap(context.width, context.height, Bitmap.Config.ARGB_8888)
        val layerCanvas = canvas
        canvas = makeFilterCanvas(bitmap, context.units)

        // Groups don't normally have their paints prepared
        checkForGradientsAndPatterns(obj)
        if (if (isFill) state.hasFill else state.hasStroke) {
            if (isFill && resolvePattern(state.style.fill) != null) {
                val everything = Path()
                visibleArea?.let { everything.addRect(it, Path.Direction.CW) }
                doFilledPath(obj, everything)
            } else {
                val paint = Paint(if (isFill) state.fillPaint else state.strokePaint)
                paint.style = Paint.Style.FILL
                paint.pathEffect = null
                canvas.drawPaint(paint)
            }
        }

        canvas = layerCanvas
        return getBitmapPixels(bitmap)
    }

    /** Renders the result of an <feImage> */
    fun renderFilterImage(
        context: FilterContext,
        href: String,
        positioning: PreserveAspectRatio,
    ): IntArray {
        val bitmap = Bitmap.createBitmap(context.width, context.height, Bitmap.Config.ARGB_8888)
        val image = locateImage(href)
        if (image != null) {
            val imageCanvas = makeFilterCanvas(bitmap, context.units)
            imageCanvas.concat(
                calculateViewBoxTransform(context.subregion, naturalSize(image), positioning),
            )
            imageCanvas.drawBitmap(image, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
        }
        return getBitmapPixels(bitmap)
    }

    private fun makeFilterBox(area: FilterArea, unitsAreUser: Boolean, objBBox: Box): Box {
        val x = area.x ?: FILTER_DEFAULT_OFFSET
        val y = area.y ?: FILTER_DEFAULT_OFFSET
        val width = area.width ?: FILTER_DEFAULT_SIZE
        val height = area.height ?: FILTER_DEFAULT_SIZE
        return if (unitsAreUser) {
            Box(
                x.floatValueX(this),
                y.floatValueY(this),
                width.floatValueX(this),
                height.floatValueY(this),
            )
        } else {
            Box(
                objBBox.minX + x.floatValue(this, 1f) * objBBox.width,
                objBBox.minY + y.floatValue(this, 1f) * objBBox.height,
                width.floatValue(this, 1f) * objBBox.width,
                height.floatValue(this, 1f) * objBBox.height,
            )
        }
    }

    /**
     * Any missing values default to those of the area covered by the inputs of the primitive
     *
     * @param region the default for primitives that have no inputs
     */
    private fun makePrimitiveSubregion(
        primitive: FilterPrimitive,
        inputAreas: List<Box>,
        region: Box,
        unitsAreUser: Boolean,
        objBBox: Box,
    ): Box {
        val inputArea = (inputAreas.firstOrNull() ?: region).copy()
        inputAreas.drop(1).forEach(inputArea::union)

        val box = makeFilterBox(primitive, unitsAreUser, objBBox)
        if (primitive.x == null) box.minX = inputArea.minX
        if (primitive.y == null) box.minY = inputArea.minY
        if (primitive.width == null) box.width = inputArea.width
        if (primitive.height == null) box.height = inputArea.height
        return box
    }

    // ==============================================================================

    /**
     * Find the first child of the switch that passes the feature tests and render only that child.
     */
    private fun renderSwitchChild(obj: Switch) {
        // Ignore any objects that don't belong in a <switch>
        obj.children.firstOrNull { it is SvgElement && passesFeatureTests(it) }?.let(::render)
    }

    private fun passesFeatureTests(obj: SvgElement): Boolean {
        // We don't support extensions
        if (obj.requiredExtensions != null) return false

        // Check language
        obj.systemLanguage?.let { languages ->
            if (Locale.getDefault().language !in languages) return false
        }

        // Check features
        obj.requiredFeatures?.let { features ->
            if (features.isEmpty() || !SUPPORTED_FEATURES.containsAll(features)) return false
        }

        // Check formats (MIME types)
        obj.requiredFormats?.let { formats ->
            if (formats.isEmpty() || externalFileResolver == null) return false
            if (!formats.all(externalFileResolver::isFormatSupported)) return false
        }

        // Check fonts
        obj.requiredFonts?.let { fonts ->
            if (fonts.isEmpty() || externalFileResolver == null) return false
            if (fonts.any { resolveExternalFont(it) == null }) return false
        }

        return true
    }

    // ==============================================================================

    private fun renderUse(obj: Use) {
        if (obj.width?.isZero == true || obj.height?.isZero == true) return

        updateStyleForElement(obj)

        if (!display()) return

        // Locate the referenced object
        val ref = document.resolveIRI(obj.href)
        if (ref == null) {
            Log.e(TAG, "Use reference '${obj.href}' not found")
            return
        }
        if (ref === obj || parentStack.any { it === ref || it === obj }) {
            Log.e(TAG, "Circular use reference '${obj.href}'")
            return
        }

        applyTransform(obj)

        // Handle the x,y attributes
        canvas.translate(obj.x?.floatValueX(this) ?: 0f, obj.y?.floatValueY(this) ?: 0f)

        checkForClipPath(obj)

        withLayer(obj) {
            parentPush(obj)
            when (ref) {
                is Svg -> {
                    val viewPort = makeViewPort(null, null, obj.width, obj.height)
                    statePush()
                    renderSvg(ref, viewPort, ref.viewBox, ref.preserveAspectRatio)
                    statePop()
                }
                is Symbol -> {
                    val viewPort =
                        makeViewPort(
                            null,
                            null,
                            obj.width ?: Length.PERCENT_100,
                            obj.height ?: Length.PERCENT_100,
                        )
                    statePush()
                    renderSymbol(ref, viewPort)
                    statePop()
                }
                else -> render(ref)
            }
            parentPop()
        }
        updateParentBoundingBox(obj)
    }

    // ==============================================================================
    // Shapes

    /** Returns false if the element doesn't have to be drawn */
    private fun prepareToDraw(obj: GraphicsElement): Boolean {
        updateStyleForElement(obj)
        return display() && visible()
    }

    private inline fun drawShape(obj: GraphicsElement, draw: () -> Unit) {
        updateParentBoundingBox(obj)

        checkForGradientsAndPatterns(obj)
        checkForClipPath(obj)

        withLayer(obj, draw)
    }

    private fun fillAndStroke(obj: GraphicsElement, path: Path) {
        if (state.hasFill) doFilledPath(obj, path)
        if (state.hasStroke) doStroke(path)
    }

    /** Render <rect>, <circle> and <ellipse> elements */
    private fun renderShape(obj: GraphicsElement) {
        if (!prepareToDraw(obj)) return

        applyTransform(obj)

        val path = makePathAndBoundingBox(obj)
        drawShape(obj) { fillAndStroke(obj, path) }
    }

    private fun renderPath(obj: SVGBase.Path) {
        if (obj.d == null) return
        if (!prepareToDraw(obj) || (!state.hasStroke && !state.hasFill)) return

        applyTransform(obj)

        // Clip and text paths apply transforms in place, so only cache ordinary draws.
        val path =
            obj.drawPath?.get()
                ?: PathConverter(obj.d).path.also { obj.drawPath = WeakReference(it) }
        if (obj.boundingBox == null) obj.boundingBox = calculatePathBounds(path)
        path.fillType = fillType(state.style.fillRule)
        drawShape(obj) {
            fillAndStroke(obj, path)
            renderMarkers(obj)
        }
    }

    private fun renderLine(obj: Line) {
        if (!prepareToDraw(obj) || !state.hasStroke) return

        applyTransform(obj)

        val path = makePathAndBoundingBox(obj)
        drawShape(obj) {
            doStroke(path)
            renderMarkers(obj)
        }
    }

    private fun renderPolyLine(obj: PolyLine) {
        if (!prepareToDraw(obj) || (!state.hasStroke && !state.hasFill)) return
        if (obj.points.isEmpty()) return

        applyTransform(obj)

        val path = makePathAndBoundingBox(obj)
        // Upstream ignores the fill rule of polygons
        if (obj !is Polygon) path.fillType = fillType(state.style.fillRule)
        drawShape(obj) {
            fillAndStroke(obj, path)
            renderMarkers(obj)
        }
    }

    private fun fillType(rule: FillRule?): Path.FillType =
        if (rule == FillRule.EvenOdd) Path.FillType.EVEN_ODD else Path.FillType.WINDING

    private fun calculatePathBounds(path: Path): Box = exactBounds(path).toBox()

    private fun exactBounds(path: Path) = RectF().also { path.computeBounds(it, true) }

    private fun RectF.toBox() = Box(left, top, width(), height())

    // ==============================================================================
    // Text

    private fun renderText(obj: Text) {
        updateStyleForElement(obj)

        if (!display()) return

        selectTypefaceAndFontStyling()

        applyTransform(obj)

        val (x, y) = makeTextPositionAndBoundingBox(obj, anchorPosition)
        updateParentBoundingBox(obj)

        checkForGradientsAndPatterns(obj)
        checkForClipPath(obj)

        withLayer(obj) { enumerateTextSpans(obj, PlainTextDrawer(x, y)) }
    }

    private data class TextPosition(val x: Float, val y: Float)

    /** Returns the position of the first character. */
    private fun makeTextPositionAndBoundingBox(obj: Text, anchor: TextAnchor?): TextPosition {
        // Get the first coordinate pair from the lists in the x and y properties.
        val x = alignText(obj, obj.x.firstX() ?: 0f, anchor)
        val y = obj.y.firstY() ?: 0f

        if (obj.boundingBox == null) {
            val calculator = TextBoundsCalculator(x, y)
            enumerateTextSpans(obj, calculator)
            obj.boundingBox = calculator.bbox.toBox()
        }

        return TextPosition(x + (obj.dx.firstX() ?: 0f), y + (obj.dy.firstY() ?: 0f))
    }

    private fun List<Length>?.firstX(): Float? =
        this?.firstOrNull()?.floatValueX(this@SVGAndroidRenderer)

    private fun List<Length>?.firstY(): Float? =
        this?.firstOrNull()?.floatValueY(this@SVGAndroidRenderer)

    /** Returns the start position of a text. */
    private fun alignText(obj: TextContainer, x: Float, anchor: TextAnchor?): Float =
        when (anchor) {
            TextAnchor.Start -> x
            TextAnchor.Middle -> x - calculateTextWidth(obj) / 2
            TextAnchor.End,
            null -> x - calculateTextWidth(obj) // 'End' (right justify)
        }

    private fun selectTypefaceAndFontStyling() {
        val style = state.style
        val fontWeight = style.fontWeight.orFail()
        val font = findFont(style, fontWeight)

        state.fillPaint.typeface = font
        state.strokePaint.typeface = font

        // Just in case this is a variable font, let's also set the fontVariationSettings
        // In order to get the desired font weight and style
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val settings = state.fontVariationSet
            // Just in case this is a variable font, mirror the font-weight setting
            // as a backup, so we can get the weight we want.
            if (fontWeight >= Style.FONT_WEIGHT_BOLD && !font.isBold) {
                settings.addSetting(CSSFontVariationSettings.VARIATION_WEIGHT, fontWeight)
            }
            if (!font.isItalic) {
                when (style.fontStyle) {
                    // If italic has been specified, enable the 'ital' axis in case this is a
                    // variable font and has one.
                    FontStyle.italic ->
                        settings.addSetting(
                            CSSFontVariationSettings.VARIATION_ITALIC,
                            CSSFontVariationSettings.VARIATION_ITALIC_VALUE_ON,
                        )
                    // If oblique has been specified, enable the 'slnt' axis in case this is a
                    // variable font and has one.
                    FontStyle.oblique ->
                        settings.addSetting(
                            CSSFontVariationSettings.VARIATION_SLANT,
                            CSSFontVariationSettings.VARIATION_OBLIQUE_VALUE_ON,
                        )
                    FontStyle.normal,
                    null -> {}
                }
            }
            // Apply the CSS font-variation-setting values if there are any
            style.fontVariationSettings?.let(settings::applySettings)

            val fontVariationSettings = settings.toString()
            state.fillPaint.fontVariationSettings = fontVariationSettings
            state.strokePaint.fontVariationSettings = fontVariationSettings
        }

        val fontFeatureSettings = state.fontFeatureSet.toString()
        state.fillPaint.fontFeatureSettings = fontFeatureSettings
        state.strokePaint.fontFeatureSettings = fontFeatureSettings
    }

    /** Returns the first available font of the font family, or the default font. */
    private fun findFont(style: Style, fontWeight: Float): Typeface {
        val isItalic = style.fontStyle == FontStyle.italic
        val typefaceStyle =
            when {
                fontWeight >= Style.FONT_WEIGHT_BOLD ->
                    if (isItalic) Typeface.BOLD_ITALIC else Typeface.BOLD
                isItalic -> Typeface.ITALIC
                else -> Typeface.NORMAL
            }

        for (fontName in style.fontFamily.orEmpty()) {
            val font =
                when (fontName) {
                    // Check if this font entry is a generic font specifier
                    "serif" -> Typeface.create(Typeface.SERIF, typefaceStyle)
                    "sans-serif",
                    "cursive",
                    "fantasy" -> Typeface.create(Typeface.SANS_SERIF, typefaceStyle)
                    "monospace" -> Typeface.create(Typeface.MONOSPACE, typefaceStyle)
                    // Otherwise, try loading the specified font
                    else -> resolveExternalFont(fontName)
                } ?: continue

            Log.d(
                "Typeface",
                "$fontName: wt=$fontWeight st=${style.fontStyle}: style=${font.style} " +
                    "bold=${font.isBold} italic=${font.isItalic}",
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                Log.d("Typeface", "weight=${font.weight} sysfont='${font.systemFontFamilyName}'")
            }
            return font
        }

        // Fall back to default font
        return Typeface.create(Typeface.SERIF, typefaceStyle)
    }

    private fun resolveExternalFont(fontName: String): Typeface? {
        val style = state.style
        return externalFileResolver?.resolveFont(
            fontName,
            style.fontWeight.orFail(),
            style.fontStyle.toString(),
            style.fontWidth.orFail(),
        )
    }

    private val anchorPosition: TextAnchor?
        get() {
            val anchor = state.style.textAnchor
            return when {
                state.style.direction == TextDirection.LTR || anchor == TextAnchor.Middle -> anchor
                // Handle RTL case where Start and End are reversed
                anchor == TextAnchor.Start -> TextAnchor.End
                else -> TextAnchor.Start
            }
        }

    /** @property x the current text position */
    private open inner class PlainTextDrawer(var x: Float, var y: Float) : TextProcessor {
        override fun processText(text: String) {
            if (visible()) {
                // Android/Skia divides letterspacing and puts half before and after each letter.
                // We need to readjust initial text X position to counter that.
                val letterSpacing = state.style.letterSpacing.orFail()
                val startX = x - letterSpacing.floatValue(this@SVGAndroidRenderer) / 2
                if (state.hasFill) drawText(text, startX, state.fillPaint)
                if (state.hasStroke) drawText(text, startX, state.strokePaint)
            }

            // Update the current text position
            x += measureText(text)
        }

        protected open fun drawText(text: String, x: Float, paint: Paint) {
            canvas.drawText(text, x, y, paint)
        }
    }

    // ==============================================================================
    // Text sequence enumeration

    private fun interface TextProcessor {
        /** Returns true if the content of the element should be processed. */
        fun doTextContainer(obj: TextContainer): Boolean = true

        fun processText(text: String)
    }

    /**
     * Given a text container, recursively visit its children invoking the TextDrawer handler for
     * each segment of text found.
     */
    private fun enumerateTextSpans(obj: TextContainer, textProcessor: TextProcessor) {
        if (!display()) return

        obj.children.forEachIndexed { index, child ->
            when (child) {
                is TextSequence ->
                    textProcessor.processText(textXMLSpaceTransform(child, index, obj))
                is TextContainer ->
                    // Ask the processor implementation if it wants to process this object
                    if (textProcessor.doTextContainer(child)) processTextChild(child, textProcessor)
                else -> {} // Not accepted by TextContainer
            }
        }
    }

    private fun processTextChild(obj: TextContainer, textProcessor: TextProcessor) {
        // Save state
        statePush()

        updateStyleForElement(obj)
        if (display()) {
            when (obj) {
                is TextPath -> renderTextPath(obj)
                is TSpan -> processTSpan(obj, textProcessor)
                is TRef -> processTRef(obj, textProcessor)
                is Text -> {} // Not accepted by TextContainer
            }
        }

        // Restore state
        statePop()
    }

    private fun processTSpan(obj: TSpan, textProcessor: TextProcessor) {
        selectTypefaceAndFontStyling()

        // Get the first coordinate pair from the lists in the x and y properties.
        // If x was specified on tspan, then we need to recalculate the alignment
        val x = obj.x.firstX()?.let { alignText(obj, it, anchorPosition) }
        if (textProcessor is PlainTextDrawer) {
            textProcessor.x = (x ?: textProcessor.x) + (obj.dx.firstX() ?: 0f)
            textProcessor.y = (obj.y.firstY() ?: textProcessor.y) + (obj.dy.firstY() ?: 0f)
        }

        checkForGradientsAndPatterns(obj.textRoot)

        withLayer(obj) { enumerateTextSpans(obj, textProcessor) }
    }

    private fun processTRef(obj: TRef, textProcessor: TextProcessor) {
        checkForGradientsAndPatterns(obj.textRoot)

        // Locate the referenced object
        val ref = document.resolveIRI(obj.href)
        if (ref is TextContainer) {
            val text = buildString { appendRawText(ref) }
            if (text.isNotEmpty()) textProcessor.processText(text)
        } else {
            Log.e(TAG, "Tref reference '${obj.href}' not found")
        }
    }

    // ==============================================================================

    private fun renderTextPath(obj: TextPath) {
        if (!visible()) return

        selectTypefaceAndFontStyling()

        val path = resolveTextPath(obj)
        if (path == null) {
            Log.e(TAG, "TextPath reference '${obj.href}' not found")
            return
        }

        val offset = obj.startOffset?.floatValue(this, PathMeasure(path, false).length) ?: 0f
        val startOffset = alignText(obj, offset, anchorPosition)

        checkForGradientsAndPatterns(obj.textRoot)

        withLayer(obj) { enumerateTextSpans(obj, PathTextDrawer(path, startOffset, 0f)) }
    }

    /** Upstream fails if the reference exists, but isn't a <path>. */
    private fun resolveTextPath(obj: TextPath): Path? {
        val pathObj = document.resolveIRI(obj.href) as SVGBase.Path? ?: return null
        val path = PathConverter(pathObj.d).path
        pathObj.transform?.let { path.transform(it) }
        return path
    }

    private inner class PathTextDrawer(private val path: Path, x: Float, y: Float) :
        PlainTextDrawer(x, y) {
        override fun drawText(text: String, x: Float, paint: Paint) {
            canvas.drawTextOnPath(text, path, x, y, paint)
        }
    }

    // ==============================================================================

    /**
     * Calculate the approximate width of this line of text. To simplify, we will ignore font
     * changes and just assume that all the text uses the current font.
     */
    private fun calculateTextWidth(parentTextObj: TextContainer): Float {
        var width = 0f
        enumerateTextSpans(parentTextObj) { width += measureText(it) }
        return width
    }

    /**
     * Calculate an accurate text width. In the case of very small font sizes, Paint.measureText()
     * returns a result that is too large, because it rounds up (Maih.ceil()) the total width before
     * returning.
     */
    private fun measureText(text: String): Float {
        val widths = FloatArray(text.length)
        state.fillPaint.getTextWidths(text, widths)
        return widths.sum()
    }

    // ==============================================================================

    /** Use the TextDrawer process to determine the bounds of a <text> element */
    private inner class TextBoundsCalculator(private var x: Float, private val y: Float) :
        TextProcessor {
        val bbox = RectF()

        override fun doTextContainer(obj: TextContainer): Boolean {
            if (obj !is TextPath) return true

            // Since we cheat a bit with our textPath rendering, we need
            // to cheat a bit with our bbox calculation.
            val path = resolveTextPath(obj)
            if (path != null) bbox.union(exactBounds(path))
            else Log.e(TAG, "TextPath path reference '${obj.href}' not found")
            return false
        }

        override fun processText(text: String) {
            if (visible()) {
                // Get text bounding box (for offset 0)
                val rect = Rect()
                state.fillPaint.getTextBounds(text, 0, text.length, rect)
                val textBounds = RectF(rect)
                // Adjust bounds to offset at text position
                textBounds.offset(x, y)
                // Merge with accumulated bounding box
                bbox.union(textBounds)
            }

            // Update the current text position
            x += measureText(text)
        }
    }

    /** Extract the raw text from a TextContainer. Used by <tref> handler code. */
    private fun StringBuilder.appendRawText(parent: TextContainer) {
        parent.children.forEachIndexed { index, child ->
            when (child) {
                is TextContainer -> appendRawText(child)
                is TextSequence -> append(textXMLSpaceTransform(child, index, parent))
                else -> {} // Not accepted by TextContainer
            }
        }
    }

    // ==============================================================================

    /** Process the text string according to the xml:space rules */
    private fun textXMLSpaceTransform(
        obj: TextSequence,
        index: Int,
        parent: TextContainer,
    ): String {
        val text = obj.text.orFail()

        // Keep Unicode whitespace (including NEXT LINE) on the existing regex path.
        if (text.none { it.isWhitespace() || it == '\u0085' }) return text

        // xml:space = "preserve"
        if (state.spacePreserve) return text.replace(PATTERN_TABS_OR_LINE_BREAKS, " ")

        // xml:space = "default"
        var result = text.replace("\t", "").replace('\n', ' ')
        if (index == 0) result = result.replace(PATTERN_START_SPACES, "")
        if (index == parent.children.lastIndex) result = result.replace(PATTERN_END_SPACES, "")
        return result.replace(PATTERN_DOUBLE_SPACES, " ")
    }

    // ==============================================================================

    private fun renderSymbol(obj: Symbol, viewPort: Box) {
        if (viewPort.width == 0f || viewPort.height == 0f) return

        updateStyleForElement(obj)

        state.viewPort = viewPort
        clipOverflow(viewPort)

        val viewBox = obj.viewBox
        if (viewBox != null) {
            val positioning = obj.preserveAspectRatio ?: DEFAULT_ASPECT_RATIO
            canvas.concat(calculateViewBoxTransform(viewPort, viewBox, positioning))
        } else {
            canvas.translate(viewPort.minX, viewPort.minY)
        }
        state.viewBox = viewBox

        withLayer(obj) { renderChildren(obj) }
        updateParentBoundingBox(obj)
    }

    // ==============================================================================
    // Images

    private fun renderImage(obj: Image) {
        val width = obj.width ?: return
        val height = obj.height ?: return
        if (width.isZero || height.isZero) return

        // Locate the referenced image
        val image = locateImage(obj.href ?: return) ?: return

        updateStyleForElement(obj)

        if (!display() || !visible()) return

        applyTransform(obj)

        val viewPort =
            Box(
                obj.x?.floatValueX(this) ?: 0f,
                obj.y?.floatValueY(this) ?: 0f,
                width.floatValueX(this),
                // Upstream converts the height for the wrong axis. It only matters for percentages.
                height.floatValueX(this),
            )
        state.viewPort = viewPort
        clipOverflow(viewPort)

        obj.boundingBox = viewPort
        updateParentBoundingBox(obj)

        checkForClipPath(obj)

        withLayer(obj) {
            viewportFill()

            canvas.save()

            // Local transform from image's natural dimensions to the specified SVG dimensions
            val positioning = obj.preserveAspectRatio ?: DEFAULT_ASPECT_RATIO
            canvas.concat(calculateViewBoxTransform(viewPort, naturalSize(image), positioning))

            val isSmooth = state.style.imageRendering != RenderQuality.optimizeSpeed
            canvas.drawBitmap(image, 0f, 0f, Paint(if (isSmooth) Paint.FILTER_BITMAP_FLAG else 0))

            canvas.restore()
        }
    }

    private fun naturalSize(image: Bitmap) =
        Box(0f, 0f, image.width.toFloat(), image.height.toFloat())

    private fun locateImage(href: String): Bitmap? {
        checkForImageDataURL(href)?.let {
            return it
        }
        if (externalFileResolver == null) return null

        val image = externalFileResolver.resolveImage(href)
        if (image == null) Log.e(TAG, "Could not locate image '$href'")
        return image
    }

    /**
     * Check for and decode an image encoded in a data URL. We don't handle all permutations of data
     * URLs. Only base64 ones.
     */
    private fun checkForImageDataURL(url: String): Bitmap? {
        if (!url.startsWith("data:") || url.length < 14) return null

        val comma = url.indexOf(',')
        // "< 12" test also covers not found (-1) case
        if (comma < 12 || !url.startsWith(";base64", comma - 7)) return null

        return try {
            // throws IllegalArgumentException for bad data
            val imageData = Base64.decode(url.substring(comma + 1), Base64.DEFAULT)
            BitmapFactory.decodeByteArray(imageData, 0, imageData.size)
        } catch (e: Exception) {
            Log.e(TAG, "Could not decode bad Data URL", e)
            null
        }
    }

    // ==============================================================================

    private fun display(): Boolean = state.style.display

    private fun visible(): Boolean = state.style.visibility

    /**
     * Calculate the transform required to fit the supplied viewBox into the current viewPort. See
     * spec section 7.8 for an explanation of how this works.
     *
     * The alignment determines where the graphic is placed in the viewPort when aspect ration is
     * kept. xMin means left justified, xMid is centred, xMax is right justified etc. The scale
     * determines whether we see the whole image or not. For 'slice' it fills the whole viewport,
     * otherwise the image will be "letter-boxed".
     *
     * Note values in the two Box parameters whould be in user units. If you pass values that are in
     * "objectBoundingBox" space, you will get incorrect results.
     */
    private fun calculateViewBoxTransform(
        viewPort: Box,
        viewBox: Box,
        positioning: PreserveAspectRatio,
    ): Matrix {
        val m = Matrix()
        val alignment = positioning.alignment ?: return m

        val xScale = viewPort.width / viewBox.width
        val yScale = viewPort.height / viewBox.height
        m.preTranslate(viewPort.minX, viewPort.minY)

        // 'none' means scale both dimensions to fit the viewport
        if (positioning == PreserveAspectRatio.STRETCH) {
            m.preScale(xScale, yScale)
            m.preTranslate(-viewBox.minX, -viewBox.minY)
            return m
        }

        // Otherwise, the aspect ratio of the image is kept.
        // What scale are we going to use?
        val scale = positioning.chooseScale(xScale, yScale)
        // What size will the image end up being?
        val imageW = viewPort.width / scale
        val imageH = viewPort.height / scale

        m.preScale(scale, scale)
        m.preTranslate(
            -viewBox.minX - spaceBefore(viewBox.width - imageW, alignment.x),
            -viewBox.minY - spaceBefore(viewBox.height - imageH, alignment.y),
        )
        return m
    }

    private fun PreserveAspectRatio.chooseScale(xScale: Float, yScale: Float): Float =
        if (scale == PreserveAspectRatio.Scale.slice) max(xScale, yScale) else min(xScale, yScale)

    /** Returns the part of the unused space that precedes the content. */
    private fun spaceBefore(unusedSpace: Float, alignment: Float): Float =
        if (alignment == 0f) 0f else unusedSpace * alignment

    // ==============================================================================
    // Styles

    /**
     * Updates the global style state with the style defined by the current object. Will also update
     * the current paints etc where appropriate.
     */
    private fun updateStyle(state: RendererState, style: Style) {
        val current = state.style
        val fillPaint = state.fillPaint
        val strokePaint = state.strokePaint

        // Now update each style property we know about
        if (style.isSpecified(Style.SPECIFIED_COLOR)) current.color = style.color

        if (style.isSpecified(Style.SPECIFIED_OPACITY)) current.opacity = style.opacity

        if (style.isSpecified(Style.SPECIFIED_FILL)) {
            current.fill = style.fill
            state.hasFill = style.fill !== Colour.TRANSPARENT
        }

        if (style.isSpecified(Style.SPECIFIED_FILL_OPACITY)) {
            current.fillOpacity = style.fillOpacity
        }

        // If either fill or its opacity has changed, update the fillPaint
        if (
            style.isSpecified(
                Style.SPECIFIED_FILL or
                    Style.SPECIFIED_FILL_OPACITY or
                    Style.SPECIFIED_COLOR or
                    Style.SPECIFIED_OPACITY,
            )
        ) {
            setPaintColour(state, isFill = true, current.fill)
        }

        if (style.isSpecified(Style.SPECIFIED_FILL_RULE)) current.fillRule = style.fillRule

        if (style.isSpecified(Style.SPECIFIED_STROKE)) {
            current.stroke = style.stroke
            state.hasStroke = style.stroke != null && style.stroke !== Colour.TRANSPARENT
        }

        if (style.isSpecified(Style.SPECIFIED_STROKE_OPACITY)) {
            current.strokeOpacity = style.strokeOpacity
        }

        if (
            style.isSpecified(
                Style.SPECIFIED_STROKE or
                    Style.SPECIFIED_STROKE_OPACITY or
                    Style.SPECIFIED_COLOR or
                    Style.SPECIFIED_OPACITY,
            )
        ) {
            setPaintColour(state, isFill = false, current.stroke)
        }

        if (style.isSpecified(Style.SPECIFIED_VECTOR_EFFECT)) {
            current.vectorEffect = style.vectorEffect
        }

        if (style.isSpecified(Style.SPECIFIED_STROKE_WIDTH)) {
            current.strokeWidth = style.strokeWidth
            // Handle zero stroke widths specially. Spec says they should result in no stroke,
            // however in Android, a 1px line is rendered for Paint.setStrokeWidth(0).
            if (style.strokeWidth.isZero) state.hasStroke = false
            else strokePaint.strokeWidth = style.strokeWidth.floatValue(this)
        }

        if (style.isSpecified(Style.SPECIFIED_STROKE_LINECAP)) {
            current.strokeLineCap = style.strokeLineCap
            when (style.strokeLineCap) {
                LineCap.Butt -> strokePaint.strokeCap = Paint.Cap.BUTT
                LineCap.Round -> strokePaint.strokeCap = Paint.Cap.ROUND
                LineCap.Square -> strokePaint.strokeCap = Paint.Cap.SQUARE
                null -> {}
            }
        }

        if (style.isSpecified(Style.SPECIFIED_STROKE_LINEJOIN)) {
            current.strokeLineJoin = style.strokeLineJoin
            when (style.strokeLineJoin) {
                LineJoin.Miter -> strokePaint.strokeJoin = Paint.Join.MITER
                LineJoin.Round -> strokePaint.strokeJoin = Paint.Join.ROUND
                LineJoin.Bevel -> strokePaint.strokeJoin = Paint.Join.BEVEL
                null -> {}
            }
        }

        if (style.isSpecified(Style.SPECIFIED_STROKE_MITERLIMIT)) {
            // FIXME: must be >= 0
            current.strokeMiterLimit = style.strokeMiterLimit
            strokePaint.strokeMiter = style.strokeMiterLimit
        }

        if (style.isSpecified(Style.SPECIFIED_STROKE_DASHARRAY)) {
            current.strokeDashArray = style.strokeDashArray
        }

        if (style.isSpecified(Style.SPECIFIED_STROKE_DASHOFFSET)) {
            current.strokeDashOffset = style.strokeDashOffset
        }

        if (
            style.isSpecified(
                Style.SPECIFIED_STROKE_DASHARRAY or Style.SPECIFIED_STROKE_DASHOFFSET,
            )
        ) {
            // Either the dash array or dash offset has changed.
            strokePaint.pathEffect =
                current.strokeDashArray?.let { makeDashPathEffect(it, current.strokeDashOffset) }
        }

        if (style.isSpecified(Style.SPECIFIED_FONT_SIZE)) {
            current.fontSize = style.fontSize
            val size = style.fontSize.orFail().floatValue(this, currentFontSize)
            fillPaint.textSize = size
            strokePaint.textSize = size
        }

        if (style.isSpecified(Style.SPECIFIED_FONT_FAMILY)) current.fontFamily = style.fontFamily

        if (style.isSpecified(Style.SPECIFIED_FONT_WEIGHT)) {
            // Font weights are 0..1000
            // Relative weight rules from CSS-Fonts-4:
            // https://www.w3.org/TR/css-fonts-4/#relative-weights
            current.fontWeight =
                when (style.fontWeight) {
                    Style.FONT_WEIGHT_LIGHTER -> lighterFontWeight(current.fontWeight.orFail())
                    Style.FONT_WEIGHT_BOLDER -> bolderFontWeight(current.fontWeight.orFail())
                    else -> style.fontWeight
                }
        }

        if (style.isSpecified(Style.SPECIFIED_FONT_STYLE)) current.fontStyle = style.fontStyle

        // Typical font stretch values are 50...200 (percent)
        if (style.isSpecified(Style.SPECIFIED_FONT_WIDTH)) current.fontWidth = style.fontWidth

        if (style.isSpecified(Style.SPECIFIED_TEXT_DECORATION)) {
            current.textDecoration = style.textDecoration
            for (paint in arrayOf(fillPaint, strokePaint)) {
                paint.isStrikeThruText = style.textDecoration == TextDecoration.LineThrough
                paint.isUnderlineText = style.textDecoration == TextDecoration.Underline
            }
        }

        if (style.isSpecified(Style.SPECIFIED_DIRECTION)) current.direction = style.direction

        if (style.isSpecified(Style.SPECIFIED_TEXT_ANCHOR)) current.textAnchor = style.textAnchor

        if (style.isSpecified(Style.SPECIFIED_OVERFLOW)) current.overflow = style.overflow

        if (style.isSpecified(Style.SPECIFIED_MARKER_START)) {
            current.markerStart = style.markerStart
        }

        if (style.isSpecified(Style.SPECIFIED_MARKER_MID)) current.markerMid = style.markerMid

        if (style.isSpecified(Style.SPECIFIED_MARKER_END)) current.markerEnd = style.markerEnd

        if (style.isSpecified(Style.SPECIFIED_DISPLAY)) current.display = style.display

        if (style.isSpecified(Style.SPECIFIED_VISIBILITY)) current.visibility = style.visibility

        if (style.isSpecified(Style.SPECIFIED_CLIP)) current.clip = style.clip

        if (style.isSpecified(Style.SPECIFIED_CLIP_PATH)) current.clipPath = style.clipPath

        if (style.isSpecified(Style.SPECIFIED_CLIP_RULE)) current.clipRule = style.clipRule

        if (style.isSpecified(Style.SPECIFIED_MASK)) current.mask = style.mask

        if (style.isSpecified(Style.SPECIFIED_FILTER)) current.filter = style.filter

        if (style.isSpecified(Style.SPECIFIED_COLOR_INTERPOLATION_FILTERS)) {
            current.colorInterpolationFilters = style.colorInterpolationFilters
        }

        if (style.isSpecified(Style.SPECIFIED_FLOOD_COLOR)) current.floodColor = style.floodColor

        if (style.isSpecified(Style.SPECIFIED_FLOOD_OPACITY)) {
            current.floodOpacity = style.floodOpacity
        }

        if (style.isSpecified(Style.SPECIFIED_LIGHTING_COLOR)) {
            current.lightingColor = style.lightingColor
        }

        if (style.isSpecified(Style.SPECIFIED_STOP_COLOR)) current.stopColor = style.stopColor

        if (style.isSpecified(Style.SPECIFIED_STOP_OPACITY)) {
            current.stopOpacity = style.stopOpacity
        }

        if (style.isSpecified(Style.SPECIFIED_VIEWPORT_FILL)) {
            current.viewportFill = style.viewportFill
        }

        if (style.isSpecified(Style.SPECIFIED_VIEWPORT_FILL_OPACITY)) {
            current.viewportFillOpacity = style.viewportFillOpacity
        }

        if (style.isSpecified(Style.SPECIFIED_IMAGE_RENDERING)) {
            current.imageRendering = style.imageRendering
        }

        if (style.isSpecified(Style.SPECIFIED_ISOLATION)) current.isolation = style.isolation

        if (style.isSpecified(Style.SPECIFIED_MIX_BLEND_MODE)) {
            current.mixBlendMode = style.mixBlendMode
        }

        if (style.isSpecified(Style.SPECIFIED_FONT_KERNING)) {
            current.fontKerning = style.fontKerning
            state.fontFeatureSet.applyKerning(style.fontKerning)
        }

        if (style.isSpecified(Style.SPECIFIED_FONT_FEATURE_SETTINGS)) {
            current.fontFeatureSettings = style.fontFeatureSettings
            style.fontFeatureSettings?.let(state.fontFeatureSet::applySettings)
        }

        if (style.isSpecified(Style.SPECIFIED_FONT_VARIANT_LIGATURES)) {
            current.fontVariantLigatures = style.fontVariantLigatures
            style.fontVariantLigatures?.let(state.fontFeatureSet::applySettings)
        }

        if (style.isSpecified(Style.SPECIFIED_FONT_VARIANT_POSITION)) {
            current.fontVariantPosition = style.fontVariantPosition
            style.fontVariantPosition?.let(state.fontFeatureSet::applySettings)
        }

        if (style.isSpecified(Style.SPECIFIED_FONT_VARIANT_CAPS)) {
            current.fontVariantCaps = style.fontVariantCaps
            style.fontVariantCaps?.let(state.fontFeatureSet::applySettings)
        }

        if (style.isSpecified(Style.SPECIFIED_FONT_VARIANT_NUMERIC)) {
            current.fontVariantNumeric = style.fontVariantNumeric
            style.fontVariantNumeric?.let(state.fontFeatureSet::applySettings)
        }

        if (style.isSpecified(Style.SPECIFIED_FONT_VARIANT_EAST_ASIAN)) {
            current.fontVariantEastAsian = style.fontVariantEastAsian
            style.fontVariantEastAsian?.let(state.fontFeatureSet::applySettings)
        }

        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                style.isSpecified(Style.SPECIFIED_FONT_VARIATION_SETTINGS)
        ) {
            current.fontVariationSettings = style.fontVariationSettings
            style.fontVariationSettings?.let(state.fontVariationSet::applySettings)
        }

        if (style.isSpecified(Style.SPECIFIED_LETTER_SPACING)) {
            current.letterSpacing = style.letterSpacing
            // Note: Paint.setLetterSpacing() takes a value in ems.
            val spacing = style.letterSpacing.orFail().floatValue(this) / currentFontSize
            fillPaint.letterSpacing = spacing
            strokePaint.letterSpacing = spacing
        }

        if (style.isSpecified(Style.SPECIFIED_WORD_SPACING)) {
            current.wordSpacing = style.wordSpacing
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val spacing = style.wordSpacing.orFail().floatValue(this)
                fillPaint.wordSpacing = spacing
                strokePaint.wordSpacing = spacing
            }
        }
    }

    private fun lighterFontWeight(weight: Float): Float =
        when {
            weight < 100f -> weight // FIXME clamp instead of ignoring < 100
            weight < 550f -> 100f
            weight < 750f -> 400f
            else -> 700f
        }

    private fun bolderFontWeight(weight: Float): Float =
        when {
            weight < 350f -> 400f
            weight < 550f -> 700f
            weight < 900f -> 900f
            else -> weight
        }

    private fun makeDashPathEffect(dashes: List<Length>, dashOffset: Length): DashPathEffect? {
        // SVG dash arrays can be odd length, whereas Android dash arrays must have an even length.
        // So we solve the problem by doubling the array length.
        val length = if (dashes.size % 2 == 0) dashes.size else dashes.size * 2
        val intervals = FloatArray(length) { dashes[it % dashes.size].floatValue(this) }
        val intervalSum = intervals.sum()
        if (intervalSum == 0f) return null

        var offset = dashOffset.floatValue(this)
        if (offset < 0) {
            // SVG offsets can be negative. Not sure if Android ones can be.
            // Just in case we will convert it.
            offset = intervalSum + (offset % intervalSum)
        }
        return DashPathEffect(intervals, offset)
    }

    /** Does nothing for paints that aren't a solid colour. */
    private fun setPaintColour(state: RendererState, isFill: Boolean, paint: SvgPaint?) {
        if (paint !is SolidPaint) return

        val style = state.style
        val opacity = if (isFill) style.fillOpacity else style.strokeOpacity
        val target = if (isFill) state.fillPaint else state.strokePaint
        target.color = colourWithOpacity(style.resolveColor(paint), opacity)
    }

    /** Clips to an area, unless the overflow is visible. */
    private fun clipOverflow(area: Box) {
        if (state.style.overflow.orFail()) return

        var left = area.minX
        var top = area.minY
        var right = area.maxX
        var bottom = area.maxY

        state.style.clip?.let { clip ->
            left += clip.left.orFail().floatValueX(this)
            top += clip.top.orFail().floatValueY(this)
            right -= clip.right.orFail().floatValueX(this)
            bottom -= clip.bottom.orFail().floatValueY(this)
        }

        canvas.clipRect(left, top, right, bottom)
    }

    /** Viewport fill colour. A new feature in SVG 1.2. */
    private fun viewportFill() {
        val style = state.style
        val colour = style.resolveColor(style.viewportFill ?: return)
        val opacity = style.viewportFillOpacity
        canvas.drawColor(if (opacity != null) colourWithOpacity(colour, opacity) else colour)
    }

    // ==============================================================================

    /** Convert an internal PathDefinition to an android.graphics.Path object */
    private class PathConverter(pathDef: PathDefinition?) : PathInterface {
        val path = Path()
        private var lastX = 0f
        private var lastY = 0f

        init {
            pathDef?.enumeratePath(this)
        }

        override fun moveTo(x: Float, y: Float) {
            path.moveTo(x, y)
            lastX = x
            lastY = y
        }

        override fun lineTo(x: Float, y: Float) {
            path.lineTo(x, y)
            lastX = x
            lastY = y
        }

        override fun cubicTo(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) {
            path.cubicTo(x1, y1, x2, y2, x3, y3)
            lastX = x3
            lastY = y3
        }

        override fun quadTo(x1: Float, y1: Float, x2: Float, y2: Float) {
            path.quadTo(x1, y1, x2, y2)
            lastX = x2
            lastY = y2
        }

        override fun arcTo(
            rx: Float,
            ry: Float,
            xAxisRotation: Float,
            largeArcFlag: Boolean,
            sweepFlag: Boolean,
            x: Float,
            y: Float,
        ) {
            arcToBeziers(
                lastX,
                lastY,
                rx,
                ry,
                xAxisRotation,
                largeArcFlag,
                sweepFlag,
                x,
                y,
                this,
            )
            lastX = x
            lastY = y
        }

        override fun close() = path.close()
    }

    // ==============================================================================
    // Marker handling
    // ==============================================================================

    private class MarkerVector(val x: Float, val y: Float, dx: Float, dy: Float) {
        var dx: Float
        var dy: Float
        var isAmbiguous = false

        init {
            // normalise direction vector
            val length = length(dx, dy)
            this.dx = if (length != 0.0) (dx / length).toFloat() else 0f
            this.dy = if (length != 0.0) (dy / length).toFloat() else 0f
        }

        /** Adds the direction from this position to the given one. */
        fun add(x: Float, y: Float) {
            // In order to get accurate angles, we have to normalise
            // all vectors before we add them. As long as they are
            // all the same length, the angles will work out correctly.
            val dx = x - this.x
            val dy = y - this.y
            val length = length(dx, dy)
            if (length != 0.0) {
                addDirection((dx / length).toFloat(), (dy / length).toFloat())
            } else {
                addDirection(dx, dy)
            }
        }

        fun add(other: MarkerVector) = addDirection(other.dx, other.dy)

        private fun addDirection(dx: Float, dy: Float) {
            // Check for degenerate result where the two unit vectors cancelled each other out
            if (dx == -this.dx && dy == -this.dy) {
                isAmbiguous = true
                // Choose one of the perpendiculars now. We will get a chance to switch it later.
                this.dx = -dy
                this.dy = dx
            } else {
                this.dx += dx
                this.dy += dy
            }
        }

        private fun length(dx: Float, dy: Float): Double = sqrt((dx * dx + dy * dy).toDouble())
    }

    /**
     * Calculates the positions and orientations of any markers that should be placed on the given
     * path.
     */
    private class MarkerPositionCalculator(pathDef: PathDefinition) : PathInterface {
        val markers: List<MarkerVector>
            field = mutableListOf()

        private var startX = 0f
        private var startY = 0f

        /** Paths always start with a move */
        private lateinit var lastPos: MarkerVector
        private var startArc = false
        private var normalCubic = true
        private var subpathStartIndex = -1
        private var closepathReAdjustPending = false

        init {
            // Generate and add markers for the first N-1 points
            pathDef.enumeratePath(this)
            // Add the marker for the pending last point
            finishSubpath()
        }

        private fun finishSubpath() {
            if (closepathReAdjustPending) {
                // Now correct the start and end marker points of the subpath.
                // They should both be oriented as if this was a midpoint (ie sum the vectors).
                lastPos.add(markers[subpathStartIndex])
                // Overwrite start marker. Other (end) marker will be written now.
                markers[subpathStartIndex] = lastPos
                closepathReAdjustPending = false
            }
            if (::lastPos.isInitialized) markers.add(lastPos)
        }

        override fun moveTo(x: Float, y: Float) {
            finishSubpath()
            startX = x
            startY = y
            lastPos = MarkerVector(x, y, 0f, 0f)
            subpathStartIndex = markers.size
        }

        override fun lineTo(x: Float, y: Float) {
            lastPos.add(x, y)
            markers.add(lastPos)
            lastPos = MarkerVector(x, y, x - lastPos.x, y - lastPos.y)
            closepathReAdjustPending = false
        }

        override fun cubicTo(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) {
            if (normalCubic || startArc) {
                lastPos.add(x1, y1)
                markers.add(lastPos)
                startArc = false
            }
            lastPos = MarkerVector(x3, y3, x3 - x2, y3 - y2)
            closepathReAdjustPending = false
        }

        override fun quadTo(x1: Float, y1: Float, x2: Float, y2: Float) {
            lastPos.add(x1, y1)
            markers.add(lastPos)
            lastPos = MarkerVector(x2, y2, x2 - x1, y2 - y1)
            closepathReAdjustPending = false
        }

        override fun arcTo(
            rx: Float,
            ry: Float,
            xAxisRotation: Float,
            largeArcFlag: Boolean,
            sweepFlag: Boolean,
            x: Float,
            y: Float,
        ) {
            // We'll piggy-back on the arc->bezier conversion to get our start and end vectors
            startArc = true
            normalCubic = false
            arcToBeziers(
                lastPos.x,
                lastPos.y,
                rx,
                ry,
                xAxisRotation,
                largeArcFlag,
                sweepFlag,
                x,
                y,
                this,
            )
            normalCubic = true
            closepathReAdjustPending = false
        }

        override fun close() {
            markers.add(lastPos)
            lineTo(startX, startY)
            // We may need to readjust the first and last markers on this subpath so that
            // the orientation is a sum of the inward and outward vectors.
            // But this only happens if the path ends or the next subpath starts with a Move.
            // See description of "orient" attribute in section 11.6.2.
            closepathReAdjustPending = true
        }
    }

    private fun calculateMarkerPositions(obj: GraphicsElement): List<MarkerVector> =
        when (obj) {
            is SVGBase.Path -> obj.d?.let { MarkerPositionCalculator(it).markers }.orEmpty()
            is Line -> calculateMarkerPositions(obj)
            is PolyLine -> calculateMarkerPositions(obj)
            is Circle,
            is Ellipse,
            is SVGBase.Rect -> emptyList() // These have no markers
        }

    private fun calculateMarkerPositions(obj: Line): List<MarkerVector> {
        val x1 = obj.x1?.floatValueX(this) ?: 0f
        val y1 = obj.y1?.floatValueY(this) ?: 0f
        val x2 = obj.x2?.floatValueX(this) ?: 0f
        val y2 = obj.y2?.floatValueY(this) ?: 0f
        return listOf(
            MarkerVector(x1, y1, x2 - x1, y2 - y1),
            MarkerVector(x2, y2, x2 - x1, y2 - y1),
        )
    }

    private fun calculateMarkerPositions(obj: PolyLine): List<MarkerVector> {
        val points = obj.points
        if (points.isEmpty()) return emptyList()

        return buildList {
            var lastPos = MarkerVector(points[0], points[1], 0f, 0f)
            var x = 0f
            var y = 0f

            for (i in 2..<points.size step 2) {
                x = points[i]
                y = points[i + 1]
                lastPos.add(x, y)
                add(lastPos)
                lastPos = MarkerVector(x, y, x - lastPos.x, y - lastPos.y)
            }

            // Deal with last point
            if (obj !is Polygon) {
                add(lastPos)
            } else if (x != points[0] && y != points[1]) {
                x = points[0]
                y = points[1]
                lastPos.add(x, y)
                add(lastPos)
                // Last marker point needs special handling because its orientation depends
                // on the orientation of the very first segment of the path
                val newPos = MarkerVector(x, y, x - lastPos.x, y - lastPos.y)
                newPos.add(first())
                add(newPos)
                set(0, newPos) // Start marker is the same
            }
        }
    }

    private fun renderMarkers(obj: GraphicsElement) {
        val style = state.style
        val markerStart = resolveMarker(style.markerStart)
        val markerMid = resolveMarker(style.markerMid)
        val markerEnd = resolveMarker(style.markerEnd)
        if (markerStart == null && markerMid == null && markerEnd == null) return

        val positions = calculateMarkerPositions(obj)
        if (positions.isEmpty()) return

        // We don't want the markers to inherit themselves as markers, otherwise we get infinite
        // recursion.
        style.markerStart = null
        style.markerMid = null
        style.markerEnd = null

        if (markerStart != null) renderMarker(markerStart, positions.first())

        if (markerMid != null) {
            for (i in 1..<positions.lastIndex) {
                val position = positions[i]
                if (position.isAmbiguous) {
                    realignMarkerMid(positions[i - 1], position, positions[i + 1])
                }
                renderMarker(markerMid, position)
            }
        }

        if (markerEnd != null) renderMarker(markerEnd, positions.last())
    }

    /** Upstream fails if the reference exists, but isn't a <marker>. */
    private fun resolveMarker(iri: String?): Marker? {
        if (iri == null) return null
        val ref = document.resolveIRI(iri)
        if (ref == null) Log.e(TAG, "Marker reference '$iri' not found")
        return ref as Marker?
    }

    /**
     * This was one of the ambiguous markers. Try to see if we can find a better direction for it,
     * now that we have more info available on the neighbouring marker positions.
     */
    private fun realignMarkerMid(
        lastPos: MarkerVector,
        thisPos: MarkerVector,
        nextPos: MarkerVector,
    ) {
        // Check the temporary marker vector against the incoming vector
        var dot = dotProduct(thisPos.dx, thisPos.dy, thisPos.x - lastPos.x, thisPos.y - lastPos.y)
        if (dot == 0f) {
            // Those two were perpendicular, so instead try the outgoing vector
            dot = dotProduct(thisPos.dx, thisPos.dy, nextPos.x - thisPos.x, nextPos.y - thisPos.y)
        }
        if (dot > 0) return
        // If that was perpendicular also, then give up.
        // Else use the one that points in the same direction as 0deg (1,0) or has non-negative y.
        if (dot == 0f && (thisPos.dx > 0f || thisPos.dy >= 0)) return

        // Reverse this vector and point the marker in the opposite direction.
        thisPos.dx = -thisPos.dx
        thisPos.dy = -thisPos.dy
    }

    /** Calculate the dot product of two vectors. */
    private fun dotProduct(x1: Float, y1: Float, x2: Float, y2: Float): Float = x1 * x2 + y1 * y2

    /** Render the given marker type at the given position */
    private fun renderMarker(marker: Marker, pos: MarkerVector) {
        statePush()

        // Calculate vector angle
        val orient = marker.orient
        val angle =
            when {
                orient == null -> 0f
                // Indicates "auto"
                orient.isNaN() ->
                    if (pos.dx == 0f && pos.dy == 0f) 0f
                    else Math.toDegrees(atan2(pos.dy.toDouble(), pos.dx.toDouble())).toFloat()
                else -> orient
            }

        // Calculate units scale
        val unitsScale =
            if (marker.markerUnitsAreUser) 1f else state.style.strokeWidth.floatValue(dpi)

        // "Properties inherit into the <marker> element from its ancestors; properties do not
        // inherit from the element referencing the <marker> element." (sect 11.6.2)
        state = findInheritFromAncestorState(marker)

        val m = Matrix()
        m.preTranslate(pos.x, pos.y)
        m.preRotate(angle)
        m.preScale(unitsScale, unitsScale)

        // Scale and/or translate the marker to fit in the marker viewPort
        val refX = marker.refX?.floatValueX(this) ?: 0f
        val refY = marker.refY?.floatValueY(this) ?: 0f
        val markerWidth = marker.markerWidth?.floatValueX(this) ?: 3f
        val markerHeight = marker.markerHeight?.floatValueY(this) ?: 3f

        val viewBox = marker.viewBox
        if (viewBox != null) {
            // We now do a simplified version of calculateViewBoxTransform(). For now we will
            // ignore the alignment setting because refX and refY have to be aligned with the
            // marker position, and alignment would complicate the calculations.
            var xScale = markerWidth / viewBox.width
            var yScale = markerHeight / viewBox.height

            // If we are keeping aspect ratio, then set both scales to the appropriate value
            // depending on 'slice'
            val positioning = marker.preserveAspectRatio ?: DEFAULT_ASPECT_RATIO
            if (positioning != PreserveAspectRatio.STRETCH) {
                xScale = positioning.chooseScale(xScale, yScale)
                yScale = xScale
            }

            m.preTranslate(-refX * xScale, -refY * yScale)
            canvas.concat(m)

            // Now we need to take account of alignment setting, because it affects the
            // size and position of the clip rectangle.
            val imageW = viewBox.width * xScale
            val imageH = viewBox.height * yScale
            val alignment = positioning.alignment ?: PreserveAspectRatio.Alignment.none
            clipOverflow(
                Box(
                    0f - spaceBefore(markerWidth - imageW, alignment.x),
                    0f - spaceBefore(markerHeight - imageH, alignment.y),
                    markerWidth,
                    markerHeight,
                ),
            )

            m.reset()
            m.preScale(xScale, yScale)
            canvas.concat(m)
        } else {
            // No viewBox provided
            m.preTranslate(-refX, -refY)
            canvas.concat(m)

            clipOverflow(Box(0f, 0f, markerWidth, markerHeight))
        }

        withLayer(marker) { marker.children.forEach(::render) }

        statePop()
    }

    /**
     * Determine an elements style based on it's ancestors in the tree rather than it's render time
     * ancestors.
     *
     * @param overflow the default of the ancestors
     */
    private fun findInheritFromAncestorState(
        obj: SvgElementBase,
        overflow: Boolean? = null,
    ): RendererState {
        val newState = RendererState()
        updateStyle(newState, Style.defaultStyle())
        if (overflow != null) newState.style.overflow = overflow

        // Traverse up the document tree, and apply the ancestor styles in reverse order
        for (ancestor in generateSequence(obj) { it.parent }.toList().asReversed()) {
            updateStyleForElement(ancestor, newState)
        }

        // Caller may also need a valid viewBox in order to calculate percentages
        newState.viewBox = state.viewBox
        newState.viewPort = state.viewPort
        return newState
    }

    /**
     * Temporarily applies the properties that an element inherits from its own ancestors, instead
     * of those of the element that references it.
     */
    private inline fun <T> withStyleOfAncestors(obj: SvgElementBase, block: () -> T): T {
        stateStack.addLast(state)
        state = findInheritFromAncestorState(obj)
        val result = block()
        styleStatePop()
        return result
    }

    // ==============================================================================
    // Gradients
    // ==============================================================================

    /**
     * Check for gradient fills or strokes on this object. These are always relative to the object
     */
    private fun checkForGradientsAndPatterns(obj: SvgElement) {
        (state.style.fill as? PaintReference)?.let {
            decodePaintReference(isFill = true, obj.boundingBox, it)
        }
        (state.style.stroke as? PaintReference)?.let {
            decodePaintReference(isFill = false, obj.boundingBox, it)
        }
    }

    /** Takes a PaintReference object and generates an appropriate Android Shader object from it. */
    private fun decodePaintReference(isFill: Boolean, boundingBox: Box?, paint: PaintReference) {
        when (val ref = document.resolveIRI(paint.href)) {
            null -> {
                val property = if (isFill) "Fill" else "Stroke"
                Log.e(TAG, "$property reference '${paint.href}' not found")
                if (paint.fallback != null) setPaintColour(state, isFill, paint.fallback)
                else disablePaint(isFill)
            }
            is SvgLinearGradient -> makeLinearGradient(isFill, boundingBox, ref)
            is SvgRadialGradient -> makeRadialGradient(isFill, boundingBox, ref)
            is SolidColor -> setSolidColor(isFill, ref)
            else -> {} // Patterns are handled by doFilledPath()
        }
    }

    private fun disablePaint(isFill: Boolean) {
        if (isFill) state.hasFill = false else state.hasStroke = false
    }

    private fun makeLinearGradient(
        isFill: Boolean,
        boundingBox: Box?,
        gradient: SvgLinearGradient,
    ) {
        gradient.href?.let { fillInChainedGradientFields(gradient, it) }

        val x1: Float
        val y1: Float
        val x2: Float
        val y2: Float
        if (gradient.gradientUnitsAreUser == true) {
            x1 = gradient.x1?.floatValueX(this) ?: 0f
            y1 = gradient.y1?.floatValueY(this) ?: 0f
            x2 = (gradient.x2 ?: Length.PERCENT_100).floatValueX(this)
            y2 = gradient.y2?.floatValueY(this) ?: 0f
        } else {
            x1 = gradient.x1?.floatValue(this, 1f) ?: 0f
            y1 = gradient.y1?.floatValue(this, 1f) ?: 0f
            x2 = gradient.x2?.floatValue(this, 1f) ?: 1f // default is 1.0/100%
            y2 = gradient.y2?.floatValue(this, 1f) ?: 0f
        }

        applyGradient(isFill, boundingBox, gradient, isDegenerate = x1 == x2 && y1 == y2) {
            colours,
            positions,
            tileMode ->
            LinearGradient(x1, y1, x2, y2, colours, positions, tileMode)
        }
    }

    private fun makeRadialGradient(
        isFill: Boolean,
        boundingBox: Box?,
        gradient: SvgRadialGradient,
    ) {
        gradient.href?.let { fillInChainedGradientFields(gradient, it) }

        val cx: Float
        val cy: Float
        val r: Float
        val fx: Float
        val fy: Float
        val fr: Float
        if (gradient.gradientUnitsAreUser == true) {
            cx = (gradient.cx ?: FIFTY_PERCENT).floatValueX(this)
            cy = (gradient.cy ?: FIFTY_PERCENT).floatValueY(this)
            r = (gradient.r ?: FIFTY_PERCENT).floatValue(this)
            fx = gradient.fx?.floatValueX(this) ?: cx
            fy = gradient.fy?.floatValueY(this) ?: cy
            fr = gradient.fr?.floatValue(this) ?: 0f
        } else {
            cx = gradient.cx?.floatValue(this, 1f) ?: 0.5f
            cy = gradient.cy?.floatValue(this, 1f) ?: 0.5f
            r = gradient.r?.floatValue(this, 1f) ?: 0.5f
            fx = gradient.fx?.floatValue(this, 1f) ?: cx
            fy = gradient.fy?.floatValue(this, 1f) ?: cy
            fr = gradient.fr?.floatValue(this, 1f) ?: 0f
        }

        applyGradient(isFill, boundingBox, gradient, isDegenerate = r == 0f) {
            colours,
            positions,
            tileMode ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val colourLongs = LongArray(colours.size) { Color.pack(colours[it]) }
                RadialGradient(fx, fy, fr, cx, cy, r, colourLongs, positions, tileMode)
            } else {
                // fx and fy are ignored because older versions of Android don't support a 'focus'
                // point that is different from cx,cy.
                RadialGradient(cx, cy, r, colours, positions, tileMode)
            }
        }
    }

    /**
     * Sets up the fill or stroke paint for a gradient.
     *
     * @param isDegenerate if the gradient has no extent. The last stop colour is used instead.
     */
    private inline fun applyGradient(
        isFill: Boolean,
        boundingBox: Box?,
        gradient: GradientElement,
        isDegenerate: Boolean,
        createShader:
            (colours: IntArray, positions: FloatArray, tileMode: Shader.TileMode) -> Shader,
    ) {
        // Calculate the gradient transform matrix
        val m = Matrix()
        if (gradient.gradientUnitsAreUser != true) m.preMapUnitSquareTo(boundingBox.orFail())
        gradient.gradientTransform?.let { m.preConcat(it) }

        // Create the colour and position arrays for the shader
        val numStops = gradient.children.size
        if (numStops == 0) {
            // If there are no stops defined, we are to treat it as paint = 'none' (see spec 13.2.4)
            disablePaint(isFill)
            return
        }
        val colours = IntArray(numStops)
        val positions = FloatArray(numStops)
        withStyleOfAncestors(gradient) { readStops(gradient, colours, positions) }

        val paint = if (isFill) state.fillPaint else state.strokePaint
        if (isDegenerate || numStops == 1) {
            paint.color = colours.last()
            return
        }

        // Convert spreadMethod->TileMode
        val tileMode =
            when (gradient.spreadMethod) {
                GradientSpread.reflect -> Shader.TileMode.MIRROR
                GradientSpread.repeat -> Shader.TileMode.REPEAT
                GradientSpread.pad,
                null -> Shader.TileMode.CLAMP
            }

        val shader = createShader(colours, positions, tileMode)
        shader.setLocalMatrix(m)
        paint.shader = shader
        // Upstream uses the fill opacity for strokes also
        paint.alpha = clamp255(state.style.fillOpacity.orFail())
    }

    private fun readStops(gradient: GradientElement, colours: IntArray, positions: FloatArray) {
        var lastOffset = -1f
        gradient.children.forEachIndexed { i, child ->
            val stop = child as Stop
            val offset = stop.offset ?: 0f
            // Each offset must be equal or greater than the last one.
            // If it isn't we need to replace it with the previous value.
            if (i == 0 || offset >= lastOffset) lastOffset = offset
            positions[i] = lastOffset

            styleStatePush()
            updateStyleForElement(stop)
            val style = state.style
            colours[i] = colourWithOpacity(style.resolveColor(style.stopColor), style.stopOpacity)
            styleStatePop()
        }
    }

    /** Converts from the space where the box is a unit square, i.e. "objectBoundingBox" units. */
    private fun Matrix.preMapUnitSquareTo(box: Box) {
        preTranslate(box.minX, box.minY)
        preScale(box.width, box.height)
    }

    /**
     * Any unspecified fields in this gradient can be 'borrowed' from another gradient specified by
     * the href attribute.
     */
    private fun fillInChainedGradientFields(gradient: GradientElement, href: String) {
        // Locate the referenced object
        val ref = document.resolveIRI(href)
        if (ref == null) {
            // Non-existent
            Log.w(TAG, "Gradient reference '$href' not found")
            return
        }
        if (ref !is GradientElement) {
            Log.e(TAG, "Gradient href attributes must point to other gradient elements")
            return
        }
        if (ref === gradient) {
            Log.e(TAG, "Circular reference in gradient href attribute '$href'")
            return
        }

        gradient.gradientUnitsAreUser = gradient.gradientUnitsAreUser ?: ref.gradientUnitsAreUser
        gradient.gradientTransform = gradient.gradientTransform ?: ref.gradientTransform
        gradient.spreadMethod = gradient.spreadMethod ?: ref.spreadMethod
        gradient.inheritChildren(ref)

        // The positions can only be borrowed from a gradient of the same type
        when (gradient) {
            is SvgLinearGradient if ref is SvgLinearGradient -> {
                gradient.x1 = gradient.x1 ?: ref.x1
                gradient.y1 = gradient.y1 ?: ref.y1
                gradient.x2 = gradient.x2 ?: ref.x2
                gradient.y2 = gradient.y2 ?: ref.y2
            }
            is SvgRadialGradient if ref is SvgRadialGradient -> {
                gradient.cx = gradient.cx ?: ref.cx
                gradient.cy = gradient.cy ?: ref.cy
                gradient.r = gradient.r ?: ref.r
                gradient.fx = gradient.fx ?: ref.fx
                gradient.fy = gradient.fy ?: ref.fy
                gradient.fr = gradient.fr ?: ref.fr
            }
            else -> {}
        }

        ref.href?.let { fillInChainedGradientFields(gradient, it) }
    }

    private fun setSolidColor(isFill: Boolean, ref: SolidColor) {
        val source = ref.baseStyle.orFail()
        val style = state.style

        if (source.isSpecified(Style.SPECIFIED_SOLID_COLOR)) {
            val colour = source.solidColor
            if (isFill) {
                style.fill = colour ?: Colour.TRANSPARENT
                state.hasFill = colour != null
            } else {
                style.stroke = colour
                state.hasStroke = colour != null
            }
        }

        if (source.isSpecified(Style.SPECIFIED_SOLID_OPACITY)) {
            if (isFill) style.fillOpacity = source.solidOpacity
            else style.strokeOpacity = source.solidOpacity
        }

        // If either the colour or its opacity has changed, update the paint
        if (source.isSpecified(Style.SPECIFIED_SOLID_COLOR or Style.SPECIFIED_SOLID_OPACITY)) {
            setPaintColour(state, isFill, if (isFill) style.fill else style.stroke)
        }
    }

    // ==============================================================================
    // Clip paths
    // ==============================================================================

    private fun checkForClipPath(obj: SvgElement, boundingBox: Box? = obj.boundingBox) {
        if (state.style.clipPath == null) return
        calculateClipPath(boundingBox)?.let { canvas.clipPath(it) }
    }

    /** Returns the clip path of the current style, or null if it isn't valid. */
    private fun calculateClipPath(boundingBox: Box?): Path? {
        // Locate the referenced object
        val iri = state.style.clipPath
        val clipPath = document.resolveIRI(iri)
        if (clipPath == null) {
            Log.e(TAG, "ClipPath reference '$iri' not found")
            return null
        }
        // https://drafts.fxtf.org/css-masking-1/#the-clip-path
        // If the URI reference is not valid (e.g it points to an object that doesn't
        // exist or the object is not a clipPath element), no clipping is applied.
        if (clipPath !is ClipPath) return null

        if (!activeClipPaths.add(clipPath)) {
            Log.e(TAG, "Circular clipPath reference '$iri'")
            return null
        }

        return try {
            // "Properties inherit into the <clipPath> element from its ancestors; properties do not
            // inherit from the element referencing the <clipPath> element." (sect 14.3.5)
            withStyleOfAncestors(clipPath) {
                val m = Matrix()
                if (clipPath.clipPathUnitsAreUser == false)
                    m.preMapUnitSquareTo(boundingBox.orFail())
                clipPath.transform?.let { m.preConcat(it) }

                val combinedPath = Path()
                for (child in clipPath.children) {
                    if (child !is SvgElement) continue
                    objectToPath(child)?.let { combinedPath.op(it, Path.Op.UNION) }
                }

                // Does the clippath also have a clippath?
                if (state.style.clipPath != null) {
                    val clipBox =
                        clipPath.boundingBox
                            ?: calculatePathBounds(combinedPath).also { clipPath.boundingBox = it }
                    calculateClipPath(clipBox)?.let { combinedPath.op(it, Path.Op.INTERSECT) }
                }

                combinedPath.transform(m)
                combinedPath
            }
        } finally {
            activeClipPaths.remove(clipPath)
        }
    }

    /**
     * Convert the clipPath child element to a path. Transformed if need be, and clipped also if it
     * has its own clippath.
     */
    private fun objectToPath(obj: SvgElement, allowUse: Boolean = true): Path? {
        styleStatePush()
        try {
            updateStyleForElement(obj)

            if (!display() || !visible()) return null

            val path: Path
            when (obj) {
                is Use -> {
                    if (!allowUse) {
                        Log.e(
                            TAG,
                            "<use> elements inside a <clipPath> cannot reference another <use>",
                        )
                        return null
                    }

                    // Locate the referenced object
                    val ref = document.resolveIRI(obj.href)
                    if (ref == null) Log.e(TAG, "Use reference '${obj.href}' not found")
                    if (ref !is SvgElement) return null

                    path = objectToPath(ref, allowUse = false) ?: return null
                    if (obj.boundingBox == null) obj.boundingBox = calculatePathBounds(path)
                    obj.transform?.let { path.transform(it) }
                }
                is Line -> return null // A line has no area
                is GraphicsElement -> {
                    path = makePathAndBoundingBox(obj)
                    obj.transform?.let { path.transform(it) }
                    path.fillType = fillType(state.style.clipRule)
                }
                is Text -> {
                    path = makePathAndBoundingBox(obj)
                    obj.transform?.let { path.transform(it) }
                    path.fillType = fillType(state.style.clipRule)
                }
                else -> {
                    Log.e(TAG, "Invalid ${obj.nodeName} element found in clipPath definition")
                    return null
                }
            }

            // Does the clippath child element also have a clippath?
            if (state.style.clipPath != null) {
                calculateClipPath(obj.boundingBox)?.let { path.op(it, Path.Op.INTERSECT) }
            }

            return path
        } finally {
            styleStatePop()
        }
    }

    private inner class PlainTextToPath(private var x: Float, private val y: Float) :
        TextProcessor {
        val textAsPath = Path()

        override fun doTextContainer(obj: TextContainer): Boolean {
            if (obj !is TextPath) return true

            Log.w(TAG, "Using <textPath> elements in a clip path is not supported.")
            return false
        }

        override fun processText(text: String) {
            if (visible()) {
                val spanPath = Path()
                state.fillPaint.getTextPath(text, 0, text.length, x, y, spanPath)
                textAsPath.addPath(spanPath)
            }

            // Update the current text position
            x += measureText(text)
        }
    }

    // ==============================================================================
    // Convert the different shapes to paths
    // ==============================================================================

    private fun makePathAndBoundingBox(obj: GraphicsElement): Path =
        when (obj) {
            is SVGBase.Path ->
                PathConverter(obj.d).path.also {
                    if (obj.boundingBox == null) obj.boundingBox = calculatePathBounds(it)
                }
            is SVGBase.Rect -> makePathAndBoundingBox(obj)
            is Circle -> {
                val r = obj.r.orFail().floatValue(this)
                makeEllipse(obj, obj.cx, obj.cy, r, r)
            }
            is Ellipse -> {
                val rx = obj.rx.orFail().floatValueX(this)
                val ry = obj.ry.orFail().floatValueY(this)
                makeEllipse(obj, obj.cx, obj.cy, rx, ry)
            }
            is Line -> makePathAndBoundingBox(obj)
            is PolyLine -> makePathAndBoundingBox(obj)
        }

    private fun makePathAndBoundingBox(obj: Line): Path {
        val x1 = obj.x1?.floatValueX(this) ?: 0f
        val y1 = obj.y1?.floatValueY(this) ?: 0f
        val x2 = obj.x2?.floatValueX(this) ?: 0f
        val y2 = obj.y2?.floatValueY(this) ?: 0f

        if (obj.boundingBox == null) {
            obj.boundingBox = Box(min(x1, x2), min(y1, y2), abs(x2 - x1), abs(y2 - y1))
        }

        return Path().apply {
            moveTo(x1, y1)
            lineTo(x2, y2)
        }
    }

    private fun makePathAndBoundingBox(obj: SVGBase.Rect): Path {
        val x = obj.x?.floatValueX(this) ?: 0f
        val y = obj.y?.floatValueY(this) ?: 0f
        val w = obj.width.orFail().floatValueX(this)
        val h = obj.height.orFail().floatValueY(this)

        // If only one of the radii is specified, it is used for both
        val specifiedRx = obj.rx?.floatValueX(this)
        val specifiedRy = obj.ry?.floatValueY(this)
        val rx = min(specifiedRx ?: specifiedRy ?: 0f, w / 2f)
        val ry = min(specifiedRy ?: specifiedRx ?: 0f, h / 2f)

        if (obj.boundingBox == null) obj.boundingBox = Box(x, y, w, h)

        val right = x + w
        val bottom = y + h

        return Path().apply {
            if (rx == 0f || ry == 0f) {
                // Simple rect
                moveTo(x, y)
                lineTo(right, y)
                lineTo(right, bottom)
                lineTo(x, bottom)
                lineTo(x, y)
            } else {
                // Rounded rect
                // Bezier control point lengths for a 90 degree arc
                val cpx = rx * BEZIER_ARC_FACTOR
                val cpy = ry * BEZIER_ARC_FACTOR

                moveTo(x, y + ry)
                cubicTo(x, y + ry - cpy, x + rx - cpx, y, x + rx, y)
                lineTo(right - rx, y)
                cubicTo(right - rx + cpx, y, right, y + ry - cpy, right, y + ry)
                lineTo(right, bottom - ry)
                cubicTo(right, bottom - ry + cpy, right - rx + cpx, bottom, right - rx, bottom)
                lineTo(x + rx, bottom)
                cubicTo(x + rx - cpx, bottom, x, bottom - ry + cpy, x, bottom - ry)
                lineTo(x, y + ry)
            }
            close()
        }
    }

    private fun makeEllipse(
        obj: GraphicsElement,
        centreX: Length?,
        centreY: Length?,
        rx: Float,
        ry: Float,
    ): Path {
        val cx = centreX?.floatValueX(this) ?: 0f
        val cy = centreY?.floatValueY(this) ?: 0f

        val left = cx - rx
        val top = cy - ry
        val right = cx + rx
        val bottom = cy + ry

        if (obj.boundingBox == null) obj.boundingBox = Box(left, top, rx * 2, ry * 2)

        val cpx = rx * BEZIER_ARC_FACTOR
        val cpy = ry * BEZIER_ARC_FACTOR

        return Path().apply {
            moveTo(cx, top)
            cubicTo(cx + cpx, top, right, cy - cpy, right, cy)
            cubicTo(right, cy + cpy, cx + cpx, bottom, cx, bottom)
            cubicTo(cx - cpx, bottom, left, cy + cpy, left, cy)
            cubicTo(left, cy - cpy, cx - cpx, top, cx, top)
            close()
        }
    }

    private fun makePathAndBoundingBox(obj: PolyLine): Path {
        val points = obj.points // The parser only accepts an even number of coordinates
        val path = Path()
        for (i in points.indices step 2) {
            if (i == 0) path.moveTo(points[i], points[i + 1])
            else path.lineTo(points[i], points[i + 1])
        }
        if (obj is Polygon && points.isNotEmpty()) path.close()

        if (obj.boundingBox == null) obj.boundingBox = calculatePathBounds(path)
        return path
    }

    private fun makePathAndBoundingBox(obj: Text): Path {
        val (x, y) = makeTextPositionAndBoundingBox(obj, state.style.textAnchor)
        val converter = PlainTextToPath(x, y)
        enumerateTextSpans(obj, converter)
        return converter.textAsPath
    }

    // ==============================================================================
    // Pattern fills
    // ==============================================================================

    /**
     * Fill a path with a pattern by setting the path as a clip path and drawing the pattern element
     * as a repeating tile inside it.
     */
    private fun fillWithPattern(obj: SvgElement, path: Path, pattern: Pattern) {
        // Upstream doesn't borrow the units of the referenced pattern the first time
        val patternUnitsAreUser = pattern.patternUnitsAreUser == true
        val objFillOpacity = state.style.fillOpacity

        pattern.href?.let { fillInChainedPatternFields(pattern, it) }

        val x: Float
        val y: Float
        val w: Float
        val h: Float
        if (patternUnitsAreUser) {
            x = pattern.x?.floatValueX(this) ?: 0f
            y = pattern.y?.floatValueY(this) ?: 0f
            w = pattern.width?.floatValueX(this) ?: 0f
            h = pattern.height?.floatValueY(this) ?: 0f
        } else {
            // Convert objectBoundingBox space to user space
            val box = obj.boundingBox.orFail()
            x = box.minX + (pattern.x?.floatValue(this, 1f) ?: 0f) * box.width
            y = box.minY + (pattern.y?.floatValue(this, 1f) ?: 0f) * box.height
            w = (pattern.width?.floatValue(this, 1f) ?: 0f) * box.width
            h = (pattern.height?.floatValue(this, 1f) ?: 0f) * box.height
        }
        if (w == 0f || h == 0f) return

        // "If attribute 'preserveAspectRatio' is not specified, then the effect is as if a value of
        // xMidYMid meet were specified."
        val positioning = pattern.preserveAspectRatio ?: DEFAULT_ASPECT_RATIO

        // Push the state
        statePush()
        // Set path as the clip region
        canvas.clipPath(path)

        // Set the style for the pattern (inherits from its own ancestors, not from callee's state)
        // By default patterns do not overflow
        // SVG2 TODO: Patterns now inherit from the element referencing the pattern
        state = findInheritFromAncestorState(pattern, overflow = false)

        // The bounds of the area we need to cover with pattern to ensure that our shape is filled
        var patternArea = calculatePathBounds(path)
        // Apply the patternTransform
        pattern.patternTransform?.let { transform ->
            canvas.concat(transform)

            // A pattern transform will affect the area we need to cover with the pattern.
            // So we need to alter the area bounding rectangle.
            val inverse = Matrix()
            if (transform.invert(inverse)) patternArea = mapBounds(patternArea, inverse).toBox()
        }

        // Calculate the pattern origin
        val originX = x + floor((patternArea.minX - x) / w) * w
        val originY = y + floor((patternArea.minY - y) / h) * h
        val right = patternArea.maxX
        val bottom = patternArea.maxY

        val compositing = pushLayer(objFillOpacity.orFail())

        // For each Y step, then each X step
        var stepY = originY
        while (stepY < bottom) {
            var stepX = originX
            while (stepX < right) {
                renderPatternTile(obj, pattern, Box(stepX, stepY, w, h), positioning)
                stepX += w
            }
            stepY += h
        }

        if (compositing) popLayer(pattern)

        // Pop the state
        statePop()
    }

    private fun renderPatternTile(
        obj: SvgElement,
        pattern: Pattern,
        tile: Box,
        positioning: PreserveAspectRatio,
    ) {
        // Push the state
        statePush()

        // Set pattern clip rectangle if appropriate
        clipOverflow(tile)

        // Calculate and set the viewport for each instance of the pattern
        val viewBox = pattern.viewBox
        if (viewBox != null) {
            canvas.concat(calculateViewBoxTransform(tile, viewBox, positioning))
        } else {
            // Simple translate of pattern to step position
            canvas.translate(tile.minX, tile.minY)
            if (pattern.patternContentUnitsAreUser == false) {
                val box = obj.boundingBox.orFail()
                canvas.scale(box.width, box.height)
            }
        }

        // Render the pattern
        pattern.children.forEach(::render)

        // Pop the state
        statePop()
    }

    /**
     * Any unspecified fields in this pattern can be 'borrowed' from another pattern specified by
     * the href attribute.
     */
    private fun fillInChainedPatternFields(pattern: Pattern, href: String) {
        // Locate the referenced object
        val ref = document.resolveIRI(href)
        if (ref == null) {
            // Non-existent
            Log.w(TAG, "Pattern reference '$href' not found")
            return
        }
        if (ref !is Pattern) {
            Log.e(TAG, "Pattern href attributes must point to other pattern elements")
            return
        }
        if (ref === pattern) {
            Log.e(TAG, "Circular reference in pattern href attribute '$href'")
            return
        }

        pattern.patternUnitsAreUser = pattern.patternUnitsAreUser ?: ref.patternUnitsAreUser
        pattern.patternContentUnitsAreUser =
            pattern.patternContentUnitsAreUser ?: ref.patternContentUnitsAreUser
        pattern.patternTransform = pattern.patternTransform ?: ref.patternTransform
        pattern.x = pattern.x ?: ref.x
        pattern.y = pattern.y ?: ref.y
        pattern.width = pattern.width ?: ref.width
        pattern.height = pattern.height ?: ref.height
        // attributes from superclasses
        pattern.inheritChildren(ref)
        pattern.viewBox = pattern.viewBox ?: ref.viewBox
        pattern.preserveAspectRatio = pattern.preserveAspectRatio ?: ref.preserveAspectRatio

        ref.href?.let { fillInChainedPatternFields(pattern, it) }
    }

    // ==============================================================================
    // Masks
    // ==============================================================================

    /** Render the contents of a mask element. */
    private fun renderMask(mask: Mask, obj: SvgElement, originalObjBBox: Box?) {
        // The mask isn't clipped to its area, but an empty area disables it
        val w: Float
        val h: Float
        if (mask.maskUnitsAreUser == true) {
            w = mask.width?.floatValueX(this) ?: originalObjBBox.orFail().width
            h = mask.height?.floatValueY(this) ?: originalObjBBox.orFail().height
        } else {
            // Convert objectBoundingBox space to user space
            val box = originalObjBBox.orFail()
            w = (mask.width?.floatValue(this, 1f) ?: 1.2f) * box.width
            h = (mask.height?.floatValue(this, 1f) ?: 1.2f) * box.height
        }
        if (w == 0f || h == 0f) return

        // Push the state
        statePush()

        // Set the style for the mask (inherits from its own ancestors, not from callee's state)
        state = findInheritFromAncestorState(mask)
        // The 'opacity', 'filter' and 'display' properties do not apply to the 'mask' element"
        // (sect
        // 14.4)
        state.style.opacity = 1f
        state.style.filter = null

        val compositing = pushLayer()

        // Save the current transform matrix, as we need to undo the following transform straight
        // away
        canvas.save()

        if (mask.maskContentUnitsAreUser == false) {
            val box = originalObjBBox.orFail()
            canvas.translate(box.minX, box.minY)
            canvas.scale(box.width, box.height)
        }

        // Render the mask
        mask.children.forEach(::render)

        // Restore the matrix so that, if this mask has a mask, it is not affected by the
        // objectBoundingBox transform
        canvas.restore()

        if (compositing) popLayer(obj, originalObjBBox)

        // Pop the state
        statePop()
    }

    companion object {
        private const val TAG = "SVGAndroidRenderer"

        private val PATTERN_TABS_OR_LINE_BREAKS = Regex("""[\n\t]""")
        private val PATTERN_START_SPACES = Regex("""^\s+""")
        private val PATTERN_END_SPACES = Regex("""\s+$""")
        private val PATTERN_DOUBLE_SPACES = Regex("""\s{2,}""")

        private const val BEZIER_ARC_FACTOR = 0.5522847498f

        private val DEFAULT_ASPECT_RATIO = PreserveAspectRatio.LETTERBOX

        private val FIFTY_PERCENT = Length(50f, SVGBase.Unit.percent)

        /**
         * Limits the memory used by each filter. Larger areas are filtered at a reduced resolution.
         */
        private const val MAX_FILTER_PIXELS = 2048f * 1024f

        private val FILTER_DEFAULT_OFFSET = Length(-10f, SVGBase.Unit.percent)
        private val FILTER_DEFAULT_SIZE = Length(120f, SVGBase.Unit.percent)

        /**
         * SVG features this SVG implementation supports. Those that represent groups of other
         * features, and those of SVG 1.0, are too general to ever be supported.
         */
        private val SUPPORTED_FEATURES =
            setOf(
                "Structure", // although desc title and metadata are ignored
                "BasicStructure", // although desc title and metadata are ignored
                "ConditionalProcessing",
                "Image", // bitmaps only - not SVG files
                "Style",
                "ViewportAttribute",
                "Shape",
                "BasicText",
                "PaintAttribute", // except color-interpolation and color-rendering
                "BasicPaintAttribute", // except color-rendering
                "OpacityAttribute",
                "BasicGraphicsAttribute",
                "Marker",
                "Gradient",
                "Pattern",
                "Clip",
                "BasicClip",
                "Mask",
                "View",
            )

        /**
         * For properties that are null if their value is invalid. Just like upstream, using them
         * fails with a NullPointerException, which means that the document can't be rendered.
         */
        private fun <T : Any> T?.orFail(): T = this!!

        /** Returns a canvas that uses the same user space as the element that is being filtered */
        private fun makeFilterCanvas(
            bitmap: Bitmap,
            scaleX: Float,
            scaleY: Float,
            originX: Float,
            originY: Float,
        ): Canvas =
            Canvas(bitmap).apply {
                translate(-originX, -originY)
                scale(scaleX, scaleY)
            }

        private fun makeFilterCanvas(bitmap: Bitmap, units: FilterUnits): Canvas =
            makeFilterCanvas(bitmap, units.scaleX, units.scaleY, units.originX, units.originY)

        private fun getBitmapPixels(bitmap: Bitmap): IntArray {
            val width = bitmap.width
            val height = bitmap.height
            return IntArray(width * height).also {
                bitmap.getPixels(it, 0, width, 0, 0, width, height)
            }
        }

        /** Returns the pixels that are at least partly covered by a box in user space */
        private fun toPixels(
            box: Box,
            scaleX: Float,
            scaleY: Float,
            originX: Float,
            originY: Float,
        ): Rect {
            val tolerance = 0.01f // Absorbs rounding errors in the position of the edges
            return Rect(
                floor(box.minX * scaleX - originX + tolerance).toInt(),
                floor(box.minY * scaleY - originY + tolerance).toInt(),
                ceil(box.maxX * scaleX - originX - tolerance).toInt(),
                ceil(box.maxY * scaleY - originY - tolerance).toInt(),
            )
        }

        /** Convert a float in range 0..1 to an int in range 0..255. */
        private fun clamp255(value: Float): Int = (value * 256f).toInt().coerceIn(0, 255)

        /** Multiplies the alpha of a colour with an opacity in range 0..1. */
        fun colourWithOpacity(colour: Int, opacity: Float?): Int {
            val alpha = Math.round((colour ushr 24) * opacity.orFail()).coerceIn(0, 255)
            return (alpha shl 24) or (colour and 0xffffff)
        }

        // =========================================================================
        // Handling of Arcs

        /**
         * SVG arc representation uses "endpoint parameterisation" where we specify the start and
         * endpoint of the arc. This is to be consistent with the other path commands. However we
         * need to convert this to "centre point parameterisation" in order to calculate the arc.
         * Handily, the SVG spec provides all the required maths in section "F.6 Elliptical arc
         * implementation notes".
         *
         * Some of this code has been borrowed from the Batik library (Apache-2 license).
         *
         * Previously, to work around issue #62, we converted this function to use floats. However
         * in issue #155, we discovered that there are some arcs that fail due of a lack of
         * precision. So we have switched back to doubles.
         */
        private fun arcToBeziers(
            lastX: Float,
            lastY: Float,
            radiusX: Float,
            radiusY: Float,
            angle: Float,
            largeArcFlag: Boolean,
            sweepFlag: Boolean,
            x: Float,
            y: Float,
            pather: PathInterface,
        ) {
            // If the endpoints (x, y) and (x0, y0) are identical, then this
            // is equivalent to omitting the elliptical arc segment entirely.
            // (behaviour specified by the spec)
            if (lastX == x && lastY == y) return

            // Handle degenerate case (behaviour specified by the spec)
            if (radiusX == 0f || radiusY == 0f) {
                pather.lineTo(x, y)
                return
            }

            // Sign of the radii is ignored (behaviour specified by the spec)
            var rx = abs(radiusX)
            var ry = abs(radiusY)

            // Convert angle from degrees to radians
            val angleRad = Math.toRadians(angle % 360.0)
            val cosAngle = cos(angleRad)
            val sinAngle = sin(angleRad)

            // We simplify the calculations by transforming the arc so that the origin is at the
            // midpoint calculated above followed by a rotation to line up the coordinate axes
            // with the axes of the ellipse.

            // Compute the midpoint of the line between the current and the end point
            val dx2 = (lastX - x) / 2.0
            val dy2 = (lastY - y) / 2.0

            // Step 1 : Compute (x1', y1')
            // x1,y1 is the midpoint vector rotated to take the arc's angle out of consideration
            val x1 = cosAngle * dx2 + sinAngle * dy2
            val y1 = -sinAngle * dx2 + cosAngle * dy2

            var rxSquared = (rx * rx).toDouble()
            var rySquared = (ry * ry).toDouble()
            val x1Squared = x1 * x1
            val y1Squared = y1 * y1

            // Check that radii are large enough.
            // If they are not, the spec says to scale them up so they are.
            // This is to compensate for potential rounding errors/differences between SVG
            // implementations.
            val radiiCheck = x1Squared / rxSquared + y1Squared / rySquared
            if (radiiCheck > 0.99999) {
                val radiiScale = sqrt(radiiCheck) * 1.00001
                rx = (radiiScale * rx).toFloat()
                ry = (radiiScale * ry).toFloat()
                rxSquared = (rx * rx).toDouble()
                rySquared = (ry * ry).toDouble()
            }

            // Step 2 : Compute (cx1, cy1) - the transformed centre point
            val centreSign = if (largeArcFlag == sweepFlag) -1.0 else 1.0
            val denominator = (rxSquared * y1Squared) + (rySquared * x1Squared)
            val sq =
                ((rxSquared * rySquared) - (rxSquared * y1Squared) - (rySquared * x1Squared)) /
                    denominator
            val coef = centreSign * sqrt(if (sq < 0) 0.0 else sq)
            val cx1 = coef * ((rx * y1) / ry)
            val cy1 = coef * -((ry * x1) / rx)

            // Step 3 : Compute (cx, cy) from (cx1, cy1)
            val sx2 = (lastX + x) / 2.0
            val sy2 = (lastY + y) / 2.0
            val cx = sx2 + (cosAngle * cx1 - sinAngle * cy1)
            val cy = sy2 + (sinAngle * cx1 + cosAngle * cy1)

            // Step 4 : Compute the angleStart (angle1) and the angleExtent (dangle)
            val ux = (x1 - cx1) / rx
            val uy = (y1 - cy1) / ry
            val vx = (-x1 - cx1) / rx
            val vy = (-y1 - cy1) / ry

            // Angle betwen two vectors is +/- acos( u.v / len(u) * len(v))
            // Where '.' is the dot product. And +/- is calculated from the sign of the cross
            // product (u x v)
            val fullCircle = Math.PI * 2.0

            // Compute the start angle
            // The angle between (ux,uy) and the 0deg angle (1,0)
            // len(u) * len(1,0) == len(u)
            // u.v == (ux,uy).(1,0) == (1 * ux) + (0 * uy) == ux
            // u x v == (1 * uy - ux * 0) == uy
            // No need for checkedArcCos() here. (length >= ux) should always be true.
            val startSign = if (uy < 0) -1.0 else 1.0
            var angleStart = startSign * acos(ux / sqrt((ux * ux) + (uy * uy)))

            // Compute the angle extent
            val lengths = sqrt((ux * ux + uy * uy) * (vx * vx + vy * vy))
            val extentSign = if (ux * vy - uy * vx < 0) -1.0 else 1.0
            var angleExtent = extentSign * checkedArcCos((ux * vx + uy * vy) / lengths)

            // Catch angleExtents of 0, which will cause problems later in unitArcToBeziers
            if (angleExtent == 0.0) {
                pather.lineTo(x, y)
                return
            }

            if (!sweepFlag && angleExtent > 0) {
                angleExtent -= fullCircle
            } else if (sweepFlag && angleExtent < 0) {
                angleExtent += fullCircle
            }
            angleExtent %= fullCircle
            angleStart %= fullCircle

            // Many elliptical arc implementations including the Java2D and Android ones, only
            // support arcs that are axis aligned.  Therefore we need to substitute the arc
            // with bezier curves.  The following method call will generate the beziers for
            // a unit circle that covers the arc angles we want.
            val points = unitArcToBeziers(angleStart, angleExtent)

            // Calculate a transformation matrix that will move and scale these bezier points to the
            // correct location.
            val m = Matrix()
            m.postScale(rx, ry)
            m.postRotate(angle)
            m.postTranslate(cx.toFloat(), cy.toFloat())
            m.mapPoints(points)

            // The last point in the bezier set should match exactly the last coord pair in the arc
            // (ie: x,y). But considering all the mathematical manipulation we have been doing, it
            // is
            // bound to be off by a tiny fraction. Experiments show that it can be up to around
            // 0.00002.  So why don't we just set it to exactly what it ought to be.
            points[points.size - 2] = x
            points[points.size - 1] = y

            // Final step is to add the bezier curves to the path
            for (i in points.indices step 6) {
                pather.cubicTo(
                    points[i],
                    points[i + 1],
                    points[i + 2],
                    points[i + 3],
                    points[i + 4],
                    points[i + 5],
                )
            }
        }

        /**
         * Check input to acos() in case rounding or other errors result in a val < -1 or > +1. For
         * example, see the possible KitKat JIT error described in issue #62.
         */
        private fun checkedArcCos(value: Double): Double =
            when {
                value < -1.0 -> Math.PI
                value > 1.0 -> 0.0
                else -> acos(value)
            }

        /**
         * Generate the control points and endpoints for a set of bezier curves that match a
         * circular arc starting from angle 'angleStart' and sweep the angle 'angleExtent'. The
         * circle the arc follows will be centred on (0,0) and have a radius of 1.0.
         *
         * Each bezier can cover no more than 90 degrees, so the arc will be divided evenly into a
         * maximum of four curves.
         *
         * The resulting control points will later be scaled and rotated to match the final arc
         * required.
         *
         * The returned array has the format `[x0,y0, x1,y1,...]` and excludes the start point of
         * the arc.
         */
        private fun unitArcToBeziers(angleStart: Double, angleExtent: Double): FloatArray {
            // (angleExtent / 90deg)
            val numSegments = ceil(abs(angleExtent) * 2.0 / Math.PI).toInt()
            val angleIncrement = angleExtent / numSegments

            // The length of each control point vector is given by the following formula.
            val controlLength =
                4.0 / 3.0 * sin(angleIncrement / 2.0) / (1.0 + cos(angleIncrement / 2.0))

            val coords = FloatArray(numSegments * 6)
            var pos = 0

            for (i in 0..<numSegments) {
                var angle = angleStart + i * angleIncrement
                // Calculate the control vector at this angle
                var dx = cos(angle)
                var dy = sin(angle)
                // First control point
                coords[pos++] = (dx - controlLength * dy).toFloat()
                coords[pos++] = (dy + controlLength * dx).toFloat()
                // Second control point
                angle += angleIncrement
                dx = cos(angle)
                dy = sin(angle)
                coords[pos++] = (dx + controlLength * dy).toFloat()
                coords[pos++] = (dy - controlLength * dx).toFloat()
                // Endpoint of bezier
                coords[pos++] = dx.toFloat()
                coords[pos++] = dy.toFloat()
            }
            return coords
        }
    }
}
