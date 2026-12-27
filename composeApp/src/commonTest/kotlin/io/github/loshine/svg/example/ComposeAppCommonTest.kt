package io.github.loshine.svg.example

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinproject.composeapp.generated.resources.Res
import kotlinproject.composeapp.generated.resources.allDrawableResources

class ComposeAppCommonTest {
    @Test
    fun galleryIncludesEveryDrawableOnce() {
        val drawables = Res.allDrawableResources.values
        assertEquals(drawables.toSet(), samples.map { it.resource }.toSet())
        assertEquals(drawables.size, samples.size)
    }

    @Test
    fun platformNameIsNotBlank() {
        assertTrue(platformName().isNotBlank())
    }
}
