package io.github.davidbouyssel.gratitude.ui.day

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.davidbouyssel.gratitude.domain.BuiltInLabels
import io.github.davidbouyssel.gratitude.domain.GratitudeDraft
import io.github.davidbouyssel.gratitude.domain.JournalRules.DraftError
import io.github.davidbouyssel.gratitude.ui.GratitudeRoot
import io.github.davidbouyssel.gratitude.ui.PHONE
import io.github.davidbouyssel.gratitude.ui.TestServices
import io.github.davidbouyssel.gratitude.ui.TestToday
import io.github.davidbouyssel.gratitude.ui.checkScreenshot
import io.github.davidbouyssel.gratitude.ui.waitFor
import io.github.davidbouyssel.gratitude.ui.waitForText
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class DayScreenTest {
    @get:Rule(order = 0)
    val test = TestServices()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun storedToday() = runBlocking { test.repository.observeDay(TestToday).first() }

    private fun openApp() {
        compose.setContent { GratitudeRoot(test.services) }
        compose.waitForText("What are you grateful for today?")
    }

    @Test
    fun `writing and saving a gratitude`() {
        openApp()
        compose.onNodeWithText("Save").assertIsNotEnabled()

        compose.onNodeWithText("To whom?").performClick()
        compose.waitFor(hasText("Friend")).performClick()
        compose.onNode(hasText("Thank you for…") and hasSetTextAction()).performTextInput("le café partagé")
        compose.onNodeWithText("Save").performScrollTo().performClick()
        compose.waitForText("Saved")

        val saved = storedToday().single()
        assertEquals("le café partagé", saved.text)
        assertEquals("recipient.friend", saved.recipientId)
        assertEquals(null, saved.categoryId)
        compose.onNodeWithText("Save").assertIsNotEnabled()
    }

    @Test
    fun `an incomplete gratitude is explained and not saved`() {
        openApp()
        compose.onNode(hasText("Thank you for…") and hasSetTextAction()).performTextInput("merci")
        compose.onNodeWithText("Save").performScrollTo().assertIsEnabled().performClick()
        compose.waitForText("Choose someone")
        assertEquals(emptyList<Any>(), storedToday())
    }

    @Test
    fun `no more than three gratitudes can be added`() {
        openApp()
        repeat(2) { compose.onNodeWithText("Add a gratitude").performScrollTo().performClick() }
        compose.onNodeWithText("Add a gratitude").assertDoesNotExist()
        compose.onNodeWithContentDescription("Remove gratitude 3").performScrollTo().performClick()
        compose.onNodeWithText("Add a gratitude").assertExists()
    }

    @Test
    fun `removing a saved gratitude empties the day`() {
        runBlocking {
            test.repository.saveDay(TestToday, listOf(GratitudeDraft(recipientId = "recipient.god", text = "la vie")))
        }
        openApp()
        compose.waitForText("la vie")
        compose.onNodeWithContentDescription("Remove gratitude 1").performClick()
        compose.onNodeWithText("Save").performScrollTo().performClick()
        compose.waitForText("Saved")
        assertEquals(emptyList<Any>(), storedToday())
    }

    private val sample = DayUiState(
        loaded = true,
        drafts = listOf(
            GratitudeDraft("1", "recipient.spouse", "Thank you for the long walk along the river.", "category.love"),
            GratitudeDraft(null, null, "Thank you for listening"),
        ),
        errors = mapOf(1 to DraftError.MISSING_RECIPIENT),
        dirty = true,
        recipients = BuiltInLabels.recipients,
        categories = BuiltInLabels.categories,
    )

    @Test
    fun `day light`() = compose.checkScreenshot("day_light") { DayScreen(TestToday, true, sample) }

    @Test
    fun `day dark`() = compose.checkScreenshot("day_dark", dark = true) { DayScreen(TestToday, true, sample) }

    @Test
    fun `empty day`() = compose.checkScreenshot("day_empty") {
        DayScreen(TestToday, true, DayUiState(loaded = true, recipients = BuiltInLabels.recipients))
    }

    @Test
    @Config(qualifiers = PHONE, fontScale = 2f)
    fun `day with very large text`() = compose.checkScreenshot("day_large_text") {
        DayScreen(TestToday, true, sample)
    }
}
