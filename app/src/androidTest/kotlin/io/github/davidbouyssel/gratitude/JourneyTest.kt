package io.github.davidbouyssel.gratitude

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import org.junit.Rule
import org.junit.Test

/** The real app on its real encrypted database, driven like a user would. Expects English texts. */
class JourneyTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private fun waitForText(text: String) = compose.waitUntil(15_000) {
        compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun openTab(name: String) {
        waitForText(name)
        compose.onNode(hasText(name) and hasClickAction()).performClick()
    }

    private val dialogField = hasSetTextAction() and hasAnyAncestor(isDialog())

    @Test
    fun addARecipientRenameItThankItAndFindItAgain() {
        openTab("Settings")
        waitForText("Recipients")
        compose.onNodeWithText("Recipients").performClick()
        waitForText("Add an entry")
        compose.onNodeWithText("Add an entry").performClick()
        compose.onNode(dialogField).performTextInput(" friend")
        compose.onNodeWithText("This name is already in the list").assertExists()
        compose.onNodeWithText("Save").assertIsNotEnabled()
        compose.onNode(dialogField).performTextReplacement("Marie")
        compose.onNodeWithText("Save").performClick()

        compose.waitUntil(15_000) {
            runCatching { compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Marie")) }.isSuccess
        }
        compose.onNodeWithContentDescription("Rename Marie").performClick()
        compose.onNode(dialogField).performTextReplacement("Marie-Claire")
        compose.onNodeWithText("Save").performClick()
        waitForText("Marie-Claire")
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Add an entry"))
        compose.onNodeWithContentDescription("Back").performClick()

        openTab("Today")
        waitForText("What are you grateful for today?")
        compose.onNodeWithText("To whom?").performClick()
        compose.onNodeWithText("Marie-Claire").performScrollTo().performClick()
        compose.onNode(hasText("Thank you for…") and hasSetTextAction()).performTextInput("her laughter")
        compose.onNodeWithText("Save").performScrollTo().performClick()
        waitForText("Saved")

        openTab("Calendar")
        waitForText("her laughter")
        compose.onNodeWithText("Marie-Claire").assertExists()
    }
}
