package io.github.davidbouyssel.gratitude.ui.stats

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.davidbouyssel.gratitude.domain.BuiltInLabels
import io.github.davidbouyssel.gratitude.domain.Gratitude
import io.github.davidbouyssel.gratitude.domain.GratitudeDraft
import io.github.davidbouyssel.gratitude.domain.Statistics
import io.github.davidbouyssel.gratitude.domain.StatsPeriod
import io.github.davidbouyssel.gratitude.ui.GratitudeRoot
import io.github.davidbouyssel.gratitude.ui.TestServices
import io.github.davidbouyssel.gratitude.ui.TestToday
import io.github.davidbouyssel.gratitude.ui.checkScreenshot
import io.github.davidbouyssel.gratitude.ui.waitForText
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val TALL = "w400dp-h1700dp-xhdpi"

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TALL)
class StatsScreenTest {
    @get:Rule(order = 0)
    val test = TestServices()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun openStats() {
        compose.setContent { GratitudeRoot(test.services) }
        compose.waitForText("Statistics")
        compose.onNode(hasText("Statistics") and hasClickAction()).performClick()
    }

    @Test
    fun `an empty journal gets an explanation`() {
        openStats()
        compose.waitForText("Your statistics will appear here")
    }

    @Test
    fun `changing the period changes the numbers`() {
        runBlocking {
            test.repository.saveDay(TestToday, listOf(GratitudeDraft(recipientId = "recipient.friend", text = "a")))
            test.repository.saveDay(TestToday.minusDays(200), listOf(GratitudeDraft(recipientId = "recipient.god", text = "b")))
        }
        openStats()
        compose.waitForText("Who you thank")
        compose.onNodeWithText("God").assertDoesNotExist()
        compose.onNodeWithText("12 months").performScrollTo().performClick()
        compose.waitForText("God")
    }

    private fun sample(): StatsUiState {
        val recipients = listOf("friend", "spouse", "friend", "god", "child", "friend", "parent", "colleague", "nature", "self", "teacher")
        val categories = listOf("love", null, "nature", "love", "health", "work", "love")
        val texts = listOf("the garden after the rain", "our walk in the garden", "a warm breakfast", "breakfast together", "her letter")
        val all = (0 until 90).filter { it % 7 != 6 }.map {
            Gratitude(
                "$it", TestToday.minusDays(it.toLong()), 0,
                "recipient.${recipients[it % recipients.size]}", texts[it % texts.size],
                categories[it % categories.size]?.let { key -> "category.$key" },
            )
        }
        return StatsUiState(
            StatsPeriod.YEAR,
            Statistics.regularity(all, TestToday),
            Statistics.period(all, TestToday, StatsPeriod.YEAR),
            BuiltInLabels.all.associateBy { it.id },
            journalEmpty = false,
        )
    }

    @Test
    fun `stats light`() = compose.checkScreenshot("stats_light") { StatsScreen(sample()) }

    @Test
    fun `stats dark`() = compose.checkScreenshot("stats_dark", dark = true) { StatsScreen(sample()) }
}
