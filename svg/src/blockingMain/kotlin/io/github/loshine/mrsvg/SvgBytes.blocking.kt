package io.github.loshine.mrsvg

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.ResourceEnvironment
import org.jetbrains.compose.resources.getDrawableResourceBytes

// JVM and iOS resolve packaged resources synchronously, including on the first composition.
@Composable
internal actual fun rememberSvgBytes(
    resource: DrawableResource,
    environment: ResourceEnvironment,
): ByteArray? = remember { runBlocking { getDrawableResourceBytes(environment, resource) } }
