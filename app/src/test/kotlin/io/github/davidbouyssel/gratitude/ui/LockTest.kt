package io.github.davidbouyssel.gratitude.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.davidbouyssel.gratitude.security.AppLock
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class LockTest {
    @get:Rule(order = 0)
    val test = TestServices()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val question = "What are you grateful for today?"
    private fun lockEnabled() = runBlocking { test.services.settings.current().lockEnabled }
    private fun turnOn() = runBlocking { test.services.settings.update { it.copy(lockEnabled = true) } }
    private fun open() = compose.setContent { GratitudeRoot(test.services) }

    private fun leaveFor(millis: Long) {
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        test.elapsed += millis
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
    }

    private fun lockSwitch(): SemanticsNodeInteraction {
        compose.waitFor(hasText("Settings") and hasClickAction()).performClick()
        return compose.waitFor(hasText("Lock the app") and isToggleable()).performScrollTo()
    }

    @Test
    fun `without the lock, nothing is asked`() {
        open()
        compose.waitForText(question)
        assertEquals(0, test.authenticator.requests)
    }

    @Test
    fun `the journal stays hidden until the user is recognized`() {
        turnOn()
        test.authenticator.accepts = false
        open()
        compose.waitForText("Your journal is locked")
        compose.waitForIdle()
        assertEquals(1, test.authenticator.requests)
        compose.onNodeWithText(question).assertDoesNotExist()

        test.authenticator.accepts = true
        compose.onNodeWithText("Unlock").performClick()
        compose.waitForText(question)
    }

    @Test
    fun `turning the lock on or off takes proof`() {
        test.authenticator.accepts = false
        open()
        val switch = lockSwitch()
        switch.performClick()
        compose.waitForIdle()
        assertFalse(lockEnabled())

        test.authenticator.accepts = true
        switch.performClick()
        compose.waitUntil(5_000) { lockEnabled() }
        compose.onNodeWithText("Your journal is locked").assertDoesNotExist()

        test.authenticator.accepts = false
        switch.performClick()
        compose.waitForIdle()
        assertTrue(lockEnabled())
    }

    @Test
    fun `unsaved text survives being locked after a while in the background`() {
        turnOn()
        open()
        compose.waitForText(question)
        compose.onNode(hasText("Thank you for…") and hasSetTextAction()).performTextInput("un brouillon")

        test.authenticator.accepts = false
        leaveFor(AppLock.GRACE_MILLIS - 1)
        compose.waitForText("un brouillon")
        leaveFor(AppLock.GRACE_MILLIS)
        compose.waitForText("Your journal is locked")
        compose.onNodeWithText("un brouillon").assertDoesNotExist()

        test.authenticator.accepts = true
        compose.onNodeWithText("Unlock").performClick()
        compose.waitForText("un brouillon")
    }

    @Test
    fun `a phone without any screen lock cannot turn it on, nor lock the user out`() {
        test.authenticator.available = false
        turnOn()
        open()
        compose.waitForText(question)
        lockSwitch()
        compose.onNodeWithText("Set up a screen lock on this phone first").assertExists()
        assertEquals(0, test.authenticator.requests)
    }

    @Test
    fun `lock light`() = compose.checkScreenshot("lock_light") { LockScreenContent {} }

    @Test
    fun `lock dark`() = compose.checkScreenshot("lock_dark", dark = true) { LockScreenContent {} }
}
