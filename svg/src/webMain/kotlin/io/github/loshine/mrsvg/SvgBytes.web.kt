package io.github.loshine.mrsvg

import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import kotlinx.coroutines.CancellationException
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.ResourceEnvironment
import org.jetbrains.compose.resources.getDrawableResourceBytes

@Composable
internal actual fun rememberSvgBytes(
    resource: DrawableResource,
    environment: ResourceEnvironment,
): ByteArray? =
    produceState<ByteArray?>(null) {
            try {
                value = getDrawableResourceBytes(environment, resource)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Keep the placeholder on failed fetches, as Compose Resources does on the web.
            }
        }
        .value
