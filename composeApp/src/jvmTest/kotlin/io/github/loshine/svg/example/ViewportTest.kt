package io.github.loshine.svg.example

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import io.github.loshine.mrsvg.SvgImage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinproject.composeapp.generated.resources.Res
import kotlinproject.composeapp.generated.resources.viewport_meet
import kotlinproject.composeapp.generated.resources.viewport_none
import kotlinproject.composeapp.generated.resources.viewport_slice
import org.jetbrains.compose.resources.DrawableResource
import org.junit.Rule

@OptIn(ExperimentalTestApi::class)
class ViewportTest {
    @get:Rule val rule = createComposeRule()

    @Test fun meetKeepsSideMargins() = checkFace(Res.drawable.viewport_meet, Color.White, blue)

    @Test fun sliceCropsTheTopOfTheFace() = checkFace(Res.drawable.viewport_slice, blue, yellow)

    @Test fun noneStretchesToBothEdges() = checkFace(Res.drawable.viewport_none, blue, blue)

    private fun checkFace(resource: DrawableResource, left: Color, top: Color) {
        rule.setContent {
            SvgImage(resource, null, Modifier.size(200.dp, 120.dp).background(Color.White))
        }
        val pixels = rule.onRoot().captureToImage().toPixelMap()
        assertEquals(yellow, pixels[pixels.width / 2, pixels.height / 2])
        assertEquals(left, pixels[3, pixels.height / 2])
        assertEquals(top, pixels[pixels.width / 2, 3])
    }

    private val blue = Color(0xFF323385)
    private val yellow = Color(0xFFFFCB47)
}
