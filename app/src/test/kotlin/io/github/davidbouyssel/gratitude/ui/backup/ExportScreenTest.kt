package io.github.davidbouyssel.gratitude.ui.backup

import androidx.activity.ComponentActivity
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.davidbouyssel.gratitude.domain.GratitudeDraft
import io.github.davidbouyssel.gratitude.ui.PHONE
import io.github.davidbouyssel.gratitude.ui.TestServices
import io.github.davidbouyssel.gratitude.ui.TestToday
import io.github.davidbouyssel.gratitude.ui.checkScreenshot
import io.github.davidbouyssel.gratitude.ui.waitForText
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class ExportScreenTest {
    @get:Rule(order = 0)
    val test = TestServices()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun show(open: () -> OutputStream): ExportViewModel {
        val viewModel = ExportViewModel(test.repository)
        compose.setContent {
            val state by viewModel.state.collectAsState()
            ExportScreen(state, viewModel::edit, onExport = { viewModel.export(open) })
        }
        return viewModel
    }

    @Test
    fun `exporting without a password writes readable json`() {
        runBlocking { test.repository.saveDay(TestToday, listOf(GratitudeDraft(recipientId = "recipient.friend", text = "la pluie"))) }
        val file = ByteArrayOutputStream()
        show { file }
        compose.onNodeWithText("Without a password", substring = true).assertExists()
        compose.onNodeWithText("Choose where to save").performClick()
        compose.waitForText("1 gratitude exported")
        assertTrue("la pluie" in file.toString("UTF-8"))
    }

    @Test
    fun `a password must be long enough and typed twice`() {
        val file = ByteArrayOutputStream()
        val viewModel = show { file }
        compose.onNodeWithText("Protect with a password").performClick()
        val button = compose.onNodeWithText("Choose where to save")
        button.assertIsNotEnabled()
        compose.onNodeWithText("Password").performTextInput("court")
        compose.onNodeWithText("At least 8 characters").assertExists()
        compose.onNodeWithText("Password").performTextInput(" mais long")
        compose.onNodeWithText("Same password again").performTextInput("autre")
        compose.onNodeWithText("The two passwords are different").assertExists()
        button.assertIsNotEnabled()
        viewModel.edit { it.copy(passwordAgain = it.password) }
        button.performScrollTo().assertIsEnabled().performClick()

        compose.waitForText("0 gratitudes exported")
        assertTrue("gratitude-journal-encrypted" in file.toString("UTF-8"))
        assertEquals("", viewModel.state.value.password)
    }

    @Test
    fun `a place that cannot be written is reported`() {
        show { throw IOException() }
        compose.onNodeWithText("Choose where to save").performClick()
        compose.waitForText("could not be written")
    }

    @Test
    fun `export light`() = compose.checkScreenshot("export_light") { ExportScreen(ExportUiState()) }

    @Test
    fun `export dark with password`() = compose.checkScreenshot("export_dark_password", dark = true) {
        ExportScreen(ExportUiState(protect = true, password = "12345678", passwordAgain = "1234"))
    }
}
