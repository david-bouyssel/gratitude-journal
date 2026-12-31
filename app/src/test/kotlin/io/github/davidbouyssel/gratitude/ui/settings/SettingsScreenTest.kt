package io.github.davidbouyssel.gratitude.ui.settings

import android.app.AlarmManager
import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isOff
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.core.content.getSystemService
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.davidbouyssel.gratitude.domain.BuiltInLabels
import io.github.davidbouyssel.gratitude.domain.Label
import io.github.davidbouyssel.gratitude.domain.LabelKind
import io.github.davidbouyssel.gratitude.settings.AppLanguage
import io.github.davidbouyssel.gratitude.settings.Settings
import io.github.davidbouyssel.gratitude.settings.ThemeChoice
import io.github.davidbouyssel.gratitude.ui.GratitudeRoot
import io.github.davidbouyssel.gratitude.ui.PHONE
import io.github.davidbouyssel.gratitude.ui.TestServices
import io.github.davidbouyssel.gratitude.ui.checkScreenshot
import io.github.davidbouyssel.gratitude.ui.waitFor
import io.github.davidbouyssel.gratitude.ui.waitForText
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class SettingsScreenTest {
    @get:Rule(order = 0)
    val test = TestServices()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun openSettings() {
        compose.setContent { GratitudeRoot(test.services) }
        compose.waitForText("Settings")
        compose.onNode(hasText("Settings") and hasClickAction()).performClick()
        compose.waitForText("Appearance")
    }

    private fun labels() = runBlocking { test.repository.observeLabels().first() }

    @Test
    fun `the theme choice is applied and kept`() {
        openSettings()
        compose.onNodeWithText("Theme").performClick()
        compose.onNodeWithText("Dark").performClick()
        compose.waitUntil(5_000) { runBlocking { test.services.settings.current().theme } == ThemeChoice.DARK }
        compose.onNodeWithText("Dark").assertExists()
    }

    @Test
    fun `the app can follow the phone or have its own language`() {
        val chosen = mutableListOf<AppLanguage?>()
        compose.setContent {
            SettingsScreen(Settings(), language = AppLanguage.JAPANESE, onLanguageChange = { chosen += it })
        }
        compose.onNode(hasText("Language") and hasText("日本語")).performScrollTo().performClick()
        compose.onNodeWithText("한국어").performScrollTo().performClick()
        compose.onNode(hasText("Language") and hasText("日本語")).performClick()
        compose.onNode(hasText("Same as the phone") and hasAnyAncestor(isDialog())).performClick()
        assertEquals(listOf(AppLanguage.KOREAN, null), chosen)
    }

    @Test
    fun `an unused custom entry can be deleted`() {
        val marie = runBlocking { test.repository.addLabel(LabelKind.RECIPIENT, "Marie") }
        openSettings()
        compose.onNodeWithText("Recipients").performClick()
        compose.waitForText("Spouse") // The list itself has arrived, not only the page title.
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Marie"))
        compose.onNodeWithContentDescription("Delete Marie").performClick()
        compose.waitUntil(5_000) { labels().none { it.id == marie.id } }
    }

    @Test
    fun `turning the reminder on plans an alarm`() {
        openSettings()
        compose.onNodeWithText("Time").assertDoesNotExist()
        compose.onNodeWithText("Daily reminder").performClick()
        compose.waitForText("Around 8:00")
        val alarms = shadowOf(ApplicationProvider.getApplicationContext<Application>().getSystemService<AlarmManager>())
        compose.waitUntil(5_000) { alarms.scheduledAlarms.size == 1 }
    }

    @Test
    fun `turning off a category hides it`() {
        openSettings()
        compose.onNodeWithText("Categories").performClick()
        compose.waitFor(hasText("Work") and isToggleable()).performClick()
        compose.waitUntil(5_000) { labels().single { it.id == "category.work" }.hidden }
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Work") and isOff()).fetchSemanticsNodes().size == 1 }
    }

    @Test
    fun `the last visible recipient cannot be turned off`() {
        val state = LabelsUiState(BuiltInLabels.recipients.take(3).mapIndexed { i, label -> label.copy(hidden = i != 0) })
        compose.setContent { LabelsScreen(LabelKind.RECIPIENT, state) }
        compose.onNode(hasText("Spouse") and isToggleable()).assertIsNotEnabled()
    }

    @Test
    fun `used custom entries offer no deletion`() {
        val used = Label("a", LabelKind.RECIPIENT, "Marie")
        compose.setContent { LabelsScreen(LabelKind.RECIPIENT, LabelsUiState(listOf(used), setOf("a"))) }
        compose.onNodeWithContentDescription("Rename Marie").assertExists()
        assertEquals(0, compose.onAllNodes(hasContentDescription("Delete Marie")).fetchSemanticsNodes().size)
    }

    private val lists = LabelsUiState(
        labels = BuiltInLabels.recipients.take(6).mapIndexed { i, label -> label.copy(hidden = i == 4) } +
            Label("a", LabelKind.RECIPIENT, "Marie") + Label("b", LabelKind.RECIPIENT, "Dr. Martin"),
        usedIds = setOf("a"),
    )

    @Test
    fun `settings light`() = compose.checkScreenshot("settings_light") { SettingsScreen(Settings(reminderEnabled = true)) }

    @Test
    fun `settings dark`() = compose.checkScreenshot("settings_dark", dark = true) { SettingsScreen(Settings(reminderEnabled = true)) }

    @Test
    fun `labels light`() = compose.checkScreenshot("labels_light") { LabelsScreen(LabelKind.RECIPIENT, lists) }

    @Test
    fun `labels dark`() = compose.checkScreenshot("labels_dark", dark = true) { LabelsScreen(LabelKind.RECIPIENT, lists) }
}
