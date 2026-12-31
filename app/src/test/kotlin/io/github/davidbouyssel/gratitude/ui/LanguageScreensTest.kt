package io.github.davidbouyssel.gratitude.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.davidbouyssel.gratitude.R
import io.github.davidbouyssel.gratitude.domain.GratitudeDraft
import io.github.davidbouyssel.gratitude.settings.AppLanguage
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The main screens in each translated language: texts that overflow or stay in English show up in the images. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LanguageScreensTest(private val language: AppLanguage) {
    @get:Rule(order = 0)
    val phone = object : ExternalResource() {
        override fun before() = RuntimeEnvironment.setQualifiers("${qualifier(language)}-w400dp-h1250dp-xhdpi")
    }

    @get:Rule(order = 1)
    val test = TestServices()

    @get:Rule(order = 2)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun text(id: Int): String = ApplicationProvider.getApplicationContext<android.content.Context>().getString(id)

    private fun capture(name: String) {
        compose.waitForIdle()
        compose.onRoot().captureRoboImage(
            "src/test/screenshots/languages/${language.tag}_$name.png",
            roborazziOptions = screenshotOptions,
        )
    }

    /** Without a finger press: the fading halo of a touch would differ from one run to the next. */
    private fun openTab(tab: Tab) {
        compose.waitFor(hasText(text(tab.label)) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
    }

    @Test
    fun `main screens`() {
        val sample = text(R.string.reminder_text)
        runBlocking {
            for (day in 0L..2L) {
                test.repository.saveDay(
                    TestToday.minusDays(day),
                    listOf(GratitudeDraft(recipientId = "recipient.sibling", text = sample, categoryId = "category.small_joys")),
                )
            }
        }
        compose.setContent { GratitudeRoot(test.services) }
        compose.waitForText(sample)
        compose.waitForText(text(R.string.recipient_sibling))
        capture("day")
        openTab(Tab.CALENDAR)
        compose.waitForText(sample)
        compose.waitForText(text(R.string.recipient_sibling))
        capture("calendar")
        openTab(Tab.STATS)
        compose.waitForText(text(R.string.stats_who))
        compose.waitForText(text(R.string.recipient_sibling))
        capture("stats")
        openTab(Tab.SETTINGS)
        compose.waitForText(text(R.string.settings_reset))
        capture("settings")
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun languages() = AppLanguage.entries.filter { it != AppLanguage.ENGLISH }

        /** A phone always has a country too: it decides on which day the week starts. */
        private fun qualifier(language: AppLanguage) = when (language) {
            AppLanguage.PORTUGUESE -> "pt-rBR"
            AppLanguage.CHINESE -> "zh-rCN"
            AppLanguage.JAPANESE -> "ja-rJP"
            AppLanguage.KOREAN -> "ko-rKR"
            else -> "${language.tag}-r${language.tag.uppercase()}"
        }
    }
}
