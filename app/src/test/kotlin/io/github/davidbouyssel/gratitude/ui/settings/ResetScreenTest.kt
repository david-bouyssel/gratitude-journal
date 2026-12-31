package io.github.davidbouyssel.gratitude.ui.settings

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.davidbouyssel.gratitude.ui.GratitudeRoot
import io.github.davidbouyssel.gratitude.ui.PHONE
import io.github.davidbouyssel.gratitude.ui.TestServices
import io.github.davidbouyssel.gratitude.ui.checkScreenshot
import io.github.davidbouyssel.gratitude.ui.waitFor
import io.github.davidbouyssel.gratitude.ui.waitForText
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The real erasing is checked on an emulator by scripts/device_checks.py. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class ResetScreenTest {
    @get:Rule(order = 0)
    val test = TestServices()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun openReset() {
        compose.setContent { GratitudeRoot(test.services) }
        compose.waitFor(hasText("Settings") and hasClickAction()).performClick()
        compose.waitFor(hasText("Start again with an empty app")).performScrollTo().performClick()
        compose.waitForText("I understand")
    }

    @Test
    fun `erasing takes two separate gestures`() {
        openReset()
        compose.onNodeWithText("Erase everything now").assertIsNotEnabled()
        compose.onNodeWithText("I understand that nothing can be recovered").performClick()
        assertEquals(0, test.eraseRequests)
        compose.onNodeWithText("Erase everything now").performClick()
        compose.waitForIdle()
        assertEquals(1, test.eraseRequests)
    }

    @Test
    fun `a refusal by Android is reported`() {
        test.eraseAccepted = false
        openReset()
        compose.onNodeWithText("I understand that nothing can be recovered").performClick()
        compose.onNodeWithText("Erase everything now").performClick()
        compose.waitForText("Android refused")
    }

    @Test
    fun `reset light`() = compose.checkScreenshot("reset_light") { ResetScreen({ true }, {}) }

    @Test
    fun `reset dark`() = compose.checkScreenshot("reset_dark", dark = true) { ResetScreen({ true }, {}) }
}
