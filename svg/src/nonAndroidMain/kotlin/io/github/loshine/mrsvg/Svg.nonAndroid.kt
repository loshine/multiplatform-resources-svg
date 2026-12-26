package io.github.loshine.mrsvg

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.painter.Painter
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

@Composable
public actual fun rememberSvgPainter(resource: DrawableResource): Painter =
    painterResource(resource)
