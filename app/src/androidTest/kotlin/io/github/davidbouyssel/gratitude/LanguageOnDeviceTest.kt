package io.github.davidbouyssel.gratitude

import android.app.Notification
import android.app.NotificationManager
import android.os.Build
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.core.content.getSystemService
import androidx.test.platform.app.InstrumentationRegistry
import io.github.davidbouyssel.gratitude.reminder.AndroidReminderNotifier
import io.github.davidbouyssel.gratitude.settings.AppLanguage
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Changing the language goes through Android 13's own service, or through AppCompat before it. */
class LanguageOnDeviceTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext.applicationContext
    private val notifications = app.getSystemService<NotificationManager>()!!

    @Before
    fun setUp() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            instrumentation.uiAutomation.grantRuntimePermission(app.packageName, android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    @After
    fun tearDown() {
        instrumentation.runOnMainSync { AppLanguage.choose(null) }
        notifications.cancelAll()
        waitForText("Settings")
    }

    private fun waitForText(text: String) = compose.waitUntil("$text on screen", 15_000) {
        // No screen at all for a moment, while it is drawn again in another language.
        runCatching { compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }.getOrDefault(false)
    }

    private fun click(text: String) {
        waitForText(text)
        compose.onNode(hasText(text) and hasClickAction()).performClick()
    }

    private fun reminderTitle(): String? {
        AndroidReminderNotifier(app).show()
        return notifications.activeNotifications.firstOrNull()?.notification?.extras?.getString(Notification.EXTRA_TITLE)
    }

    @Test
    fun choosingALanguageChangesTheScreenAndTheReminder() {
        click("Settings")
        waitForText("Language")
        compose.onNode(hasText("Language") and hasClickAction()).performScrollTo().performClick()
        waitForText("Français")
        compose.onNode(hasText("Français") and hasClickAction()).performScrollTo().performClick()

        waitForText("Réglages")
        waitForText("Rappel quotidien")
        compose.waitUntil("French reminder", 15_000) { reminderTitle() == "Un moment de gratitude" }
    }
}
