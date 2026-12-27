package io.github.loshine.svg.example

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import kotlin.test.Test
import org.junit.Rule

@OptIn(ExperimentalTestApi::class)
class GalleryTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun filterAndReturnToAllSamples() {
        rule.setContent { App() }
        rule.onNodeWithText("Basic shapes").assertIsDisplayed()
        rule.onNodeWithText("Filters").performClick()
        rule.onNodeWithText("Filters").assertIsSelected()
        rule.onNodeWithText("Gaussian blur").assertIsDisplayed()
        rule.onNodeWithText("Basic shapes").assertDoesNotExist()
        rule.onNodeWithText("All").performClick()
        rule.onNodeWithText("Basic shapes").assertIsDisplayed()
    }

    @Test
    fun detailsExplainRendererDifferencesAndKeepTheSelectedCategory() {
        rule.setContent { App() }
        rule.onNodeWithText("Viewport").performClick()
        rule.onNodeWithText("Meet").performClick()
        rule
            .onNodeWithText("AndroidSVG honors preserveAspectRatio", substring = true)
            .assertIsDisplayed()
        rule.onNodeWithText("Close").performClick()
        rule.onNode(isDialog()).assertDoesNotExist()
        rule.onNodeWithText("Viewport").assertIsSelected()
    }
}
