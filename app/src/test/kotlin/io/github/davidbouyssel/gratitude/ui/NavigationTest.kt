package io.github.davidbouyssel.gratitude.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.davidbouyssel.gratitude.AppServices
import io.github.davidbouyssel.gratitude.data.JournalAccess
import io.github.davidbouyssel.gratitude.data.JournalRepository
import io.github.davidbouyssel.gratitude.security.JournalLockedException
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class NavigationTest {
    @get:Rule(order = 0)
    val test = TestServices()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `every tab can be reached`() {
        compose.setContent { GratitudeRoot(test.services) }
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Calendar")).fetchSemanticsNodes().isNotEmpty() }

        for (label in listOf("Calendar", "Statistics", "Settings", "Today")) {
            val tab = compose.onNode(hasText(label) and hasClickAction())
            tab.performClick()
            tab.assertIsSelected()
        }
    }

    @Test
    fun `an unreadable journal is explained instead of crashing`() {
        val locked = object : JournalAccess {
            override suspend fun open(): JournalRepository = throw JournalLockedException()
        }
        compose.setContent { GratitudeRoot(AppServices(locked, test.services.settings)) }
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("cannot be opened", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Nothing has been erased", substring = true).assertExists()
    }
}
