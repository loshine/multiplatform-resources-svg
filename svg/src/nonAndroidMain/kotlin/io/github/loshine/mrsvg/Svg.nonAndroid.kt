package io.github.loshine.mrsvg

import androidx.compose.runtime.Composable
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.ResourceEnvironment
import org.jetbrains.compose.resources.rememberResourceEnvironment

// Resource.equals compares only the short ID. Different modules can both have a drawable:icon.
private class ResourceKey(val resource: DrawableResource) {
    override fun equals(other: Any?): Boolean = other is ResourceKey && resource === other.resource

    override fun hashCode(): Int = resource.hashCode()
}

@Composable
@NonRestartableComposable
public actual fun rememberSvgPainter(resource: DrawableResource): Painter {
    val environment = rememberResourceEnvironment()
    val density = LocalDensity.current.density
    return key(ResourceKey(resource), environment) {
        val bytes = rememberSvgBytes(resource, environment)
        remember(bytes, density) {
            if (bytes == null) EmptySvgPainter else SkiaSvgPainter(bytes, density)
        }
    }
}

@Composable
internal expect fun rememberSvgBytes(
    resource: DrawableResource,
    environment: ResourceEnvironment,
): ByteArray?
