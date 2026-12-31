package io.github.davidbouyssel.gratitude.ui

import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = PHONE)
class PrivateTypingTest {
    @get:Rule(order = 0)
    val test = TestServices()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun View.all(): Sequence<View> = sequence {
        yield(this@all)
        if (this@all is ViewGroup) for (i in 0 until childCount) yieldAll(getChildAt(i).all())
    }

    @Test
    fun `the keyboard is asked not to learn from the journal`() {
        compose.setContent { GratitudeRoot(test.services) }
        compose.waitFor(hasText("Thank you for…") and hasSetTextAction()).performClick()
        compose.waitForIdle()
        val received = compose.runOnUiThread {
            compose.activity.window.decorView.all().mapNotNull { view ->
                EditorInfo().takeIf { view.onCreateInputConnection(it) != null }
            }.toList()
        }
        assertTrue("No text input was started", received.isNotEmpty())
        assertTrue(received.all { it.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0 })
    }
}
