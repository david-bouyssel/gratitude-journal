package io.github.davidbouyssel.gratitude.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.davidbouyssel.gratitude.data.JournalAccess
import io.github.davidbouyssel.gratitude.data.JournalRepository
import io.github.davidbouyssel.gratitude.security.JournalLockedException
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UnreadableJournalTest {
    @get:Rule(order = 0)
    val test = TestServices(
        object : JournalAccess {
            override suspend fun open(): JournalRepository = throw JournalLockedException()
        },
    )

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `an unreadable journal is explained instead of crashing`() {
        compose.setContent { GratitudeRoot(test.services) }
        compose.waitForText("cannot be opened")
        compose.onNodeWithText("Nothing has been erased", substring = true).assertExists()

        compose.onNodeWithText("Erase everything").performClick()
        compose.waitForText("I understand")
        compose.onNodeWithText("To keep a copy", substring = true).assertDoesNotExist()
        assertEquals(0, test.eraseRequests)
    }
}
