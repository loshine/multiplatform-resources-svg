package io.github.loshine.mrsvg

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.painter.Painter
import org.jetbrains.compose.resources.DrawableResource

/**
 * Remembers a [Painter] for the SVG [resource]. AndroidSVG on Android and Skia on other targets map
 * the viewBox into the draw bounds using the SVG's preserveAspectRatio.
 */
@Composable public expect fun rememberSvgPainter(resource: DrawableResource): Painter
