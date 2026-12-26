package io.github.loshine.mrsvg

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.painter.Painter
import org.jetbrains.compose.resources.DrawableResource

/**
 * Remembers a [Painter] for the SVG [resource]. Android caches the parsed document and rasterizes
 * it at the requested size. Other platforms use Compose Multiplatform's painterResource.
 */
@Composable public expect fun rememberSvgPainter(resource: DrawableResource): Painter
