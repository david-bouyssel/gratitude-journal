package io.github.davidbouyssel.gratitude

import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class LaunchTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun appStartsAndStaysResumed() {
        compose.waitForIdle()
        assertEquals(Lifecycle.State.RESUMED, compose.activityRule.scenario.state)
    }
}
