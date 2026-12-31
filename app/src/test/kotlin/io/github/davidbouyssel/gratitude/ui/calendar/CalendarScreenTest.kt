package io.github.davidbouyssel.gratitude.ui.calendar

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.davidbouyssel.gratitude.domain.BuiltInLabels
import io.github.davidbouyssel.gratitude.domain.Gratitude
import io.github.davidbouyssel.gratitude.domain.GratitudeDraft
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
import java.time.YearMonth

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class CalendarScreenTest {
    @get:Rule(order = 0)
    val test = TestServices()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val pastDay = TestToday.minusDays(10) // Tuesday 5 January 2027

    private fun openCalendar() {
        compose.setContent { GratitudeRoot(test.services) }
        compose.waitForText("Calendar")
        compose.onNode(hasText("Calendar") and hasClickAction()).performClick()
        compose.waitForText("January 2027")
    }

    private fun textsOn(date: java.time.LocalDate) =
        runBlocking { test.repository.observeDay(date).first().map { it.text } }

    @Test
    fun `a past day can be read then edited`() {
        runBlocking {
            test.repository.saveDay(pastDay, listOf(GratitudeDraft(recipientId = "recipient.parent", text = "ses conseils")))
        }
        openCalendar()
        compose.waitFor(hasContentDescription("Tuesday, January 5, 2027, 1 gratitude")).performClick()
        compose.waitForText("ses conseils")
        compose.waitFor(hasText("Edit")).performScrollTo().performClick()

        compose.waitForText("What were you grateful for?")
        compose.waitFor(hasText("ses conseils") and hasSetTextAction()).performTextReplacement("sa patience")
        compose.onNodeWithText("Save").performScrollTo().performClick()
        compose.waitForText("Saved")
        assertEquals(listOf("sa patience"), textsOn(pastDay))
    }

    @Test
    fun `leaving a modified day asks for confirmation`() {
        runBlocking {
            test.repository.saveDay(pastDay, listOf(GratitudeDraft(recipientId = "recipient.parent", text = "avant")))
        }
        openCalendar()
        compose.waitFor(hasContentDescription("Tuesday, January 5, 2027, 1 gratitude")).performClick()
        compose.waitForText("avant")
        compose.waitFor(hasText("Edit")).performScrollTo().performClick()
        compose.waitForText("What were you grateful for?")
        compose.waitFor(hasText("avant") and hasSetTextAction()).performTextReplacement("après")

        compose.onNodeWithContentDescription("Back").performScrollTo().performClick()
        compose.onNodeWithText("Leave without saving?").assertExists()
        compose.onNodeWithText("Leave").performClick()

        compose.waitForText("January 2027")
        assertEquals(listOf("avant"), textsOn(pastDay))
    }

    @Test
    fun `future days and months are out of reach`() {
        openCalendar()
        compose.onNodeWithContentDescription("Saturday, January 16, 2027, 0 gratitudes").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Next month").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Previous month").performClick()
        compose.waitForText("December 2026")
    }

    private val sample = CalendarUiState(
        month = YearMonth.from(TestToday),
        selected = pastDay,
        counts = mapOf(pastDay to 2, TestToday.minusDays(2) to 1, TestToday.minusDays(6) to 3, TestToday.minusDays(13) to 1),
        gratitudes = listOf(
            Gratitude("1", pastDay, 0, "recipient.friend", "Thank you for the long walk along the river.", "category.nature"),
            Gratitude("2", pastDay, 1, "recipient.god", "Thank you for this quiet morning."),
        ),
        labels = BuiltInLabels.all.associateBy { it.id },
    )

    @Test
    fun `calendar light`() = compose.checkScreenshot("calendar_light") { CalendarScreen(sample, TestToday) }

    @Test
    fun `calendar dark`() = compose.checkScreenshot("calendar_dark", dark = true) { CalendarScreen(sample, TestToday) }

    @Test
    @Config(qualifiers = "fr-rFR-$PHONE", fontScale = 1.5f)
    fun `calendar in french with large text`() = compose.checkScreenshot("calendar_fr_large_text") {
        CalendarScreen(sample.copy(selected = TestToday, gratitudes = emptyList()), TestToday)
    }
}
