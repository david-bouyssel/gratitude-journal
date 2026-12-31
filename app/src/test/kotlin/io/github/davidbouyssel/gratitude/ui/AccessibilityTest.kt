package io.github.davidbouyssel.gratitude.ui

import androidx.activity.ComponentActivity
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziATFAccessibilityCheckOptions
import com.github.takahirom.roborazzi.RoborazziATFAccessibilityChecker
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.checkRoboAccessibility
import io.github.davidbouyssel.gratitude.backup.BackupReader
import io.github.davidbouyssel.gratitude.backup.ReadResult
import io.github.davidbouyssel.gratitude.domain.GratitudeDraft
import io.github.davidbouyssel.gratitude.settings.Settings
import io.github.davidbouyssel.gratitude.ui.backup.ExportScreen
import io.github.davidbouyssel.gratitude.ui.backup.ExportUiState
import io.github.davidbouyssel.gratitude.ui.backup.ImportScreen
import io.github.davidbouyssel.gratitude.ui.backup.ImportUiState
import io.github.davidbouyssel.gratitude.ui.settings.ResetScreen
import io.github.davidbouyssel.gratitude.ui.settings.SettingsScreen
import io.github.davidbouyssel.gratitude.ui.theme.GratitudeTheme
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

/**
 * Buttons are checked while enabled: a disabled one is pale on purpose, which the guidelines allow.
 * Google's accessibility checks (touch targets, contrast, spoken labels) on every screen, in light
 * and dark, then on a very small screen with the text twice as large.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@OptIn(ExperimentalRoborazziApi::class)
class AccessibilityTest(private val mode: Mode) {
    enum class Mode(val qualifiers: String, val dark: Boolean, val fontScale: Float) {
        LIGHT(PHONE, false, 1f),
        DARK(PHONE, true, 1f),
        SMALL_SCREEN_LARGE_TEXT("w320dp-h568dp-xhdpi", false, 2f),
    }

    @get:Rule(order = 0)
    val phone = object : ExternalResource() {
        override fun before() {
            RuntimeEnvironment.setQualifiers(mode.qualifiers)
            RuntimeEnvironment.setFontScale(mode.fontScale)
        }
    }

    @get:Rule(order = 1)
    val test = TestServices()

    @get:Rule(order = 2)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun check(name: String, wait: () -> Unit = {}, content: @Composable () -> Unit) {
        compose.setContent { GratitudeTheme(mode.dark) { Surface { content() } } }
        wait()
        compose.waitForIdle()
        if (mode == Mode.SMALL_SCREEN_LARGE_TEXT) {
            compose.onRoot().captureRoboImage("src/test/screenshots/large_text/$name.png", roborazziOptions = screenshotOptions)
        }
        // Not Compose's own enableAccessibilityChecks(): it silently does nothing under Robolectric.
        compose.onRoot().checkRoboAccessibility(
            RoborazziATFAccessibilityCheckOptions(failureLevel = RoborazziATFAccessibilityChecker.CheckLevel.Warning),
        )
    }

    @Test
    fun today() {
        runBlocking {
            test.repository.saveDay(TestToday, listOf(GratitudeDraft(recipientId = "recipient.friend", text = "Un long café ensemble")))
        }
        val enableSaving = {
            compose.waitForText("Friend")
            compose.waitFor(hasSetTextAction() and hasText("Un long café", substring = true)).performTextInput("Oui. ")
        }
        check("today", wait = enableSaving) {
            MainNavigation(test.services, test.repository)
        }
    }

    @Test
    fun settings() = check("settings") { SettingsScreen(Settings(reminderEnabled = true)) }

    @Test
    fun export() = check("export") { ExportScreen(ExportUiState(protect = true, password = "12345678", passwordAgain = "12345678")) }

    @Test
    fun import() = check("import") {
        val file = checkNotNull(javaClass.getResource("/backup-v1.json")).readBytes()
        ImportScreen(ImportUiState.Preview(BackupReader.read(file, null, TestToday) as ReadResult.Content))
    }

    @Test
    fun reset() = check("reset", wait = { compose.onNode(isToggleable()).performScrollTo().performClick() }) {
        ResetScreen({ true }, {})
    }

    @Test
    fun lock() = check("lock") { LockScreenContent {} }

    @Test
    fun unreadable() = check("unreadable") { UnreadableJournalScreen() }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun modes() = Mode.entries
    }
}
