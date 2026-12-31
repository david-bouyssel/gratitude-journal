package io.github.davidbouyssel.gratitude.ui.backup

import androidx.activity.ComponentActivity
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.davidbouyssel.gratitude.backup.BackupReader
import io.github.davidbouyssel.gratitude.backup.ReadResult
import io.github.davidbouyssel.gratitude.domain.GratitudeDraft
import io.github.davidbouyssel.gratitude.domain.LabelKind
import io.github.davidbouyssel.gratitude.ui.PHONE
import io.github.davidbouyssel.gratitude.ui.TestServices
import io.github.davidbouyssel.gratitude.ui.TestToday
import io.github.davidbouyssel.gratitude.ui.checkScreenshot
import io.github.davidbouyssel.gratitude.ui.waitForText
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.InputStream

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class ImportScreenTest {
    @get:Rule(order = 0)
    val test = TestServices()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun resource(name: String) = checkNotNull(javaClass.getResource("/$name")).readBytes()

    private fun choose(file: ByteArray) {
        val viewModel = ImportViewModel(test.repository) { TestToday }
        compose.setContent {
            val state by viewModel.state.collectAsState()
            ImportScreen(
                state, { viewModel.load { file.inputStream() } }, viewModel::unlock, viewModel::merge, viewModel::replace,
            )
        }
        compose.onNodeWithText("Choose a file").performClick()
    }

    private fun write(text: String) = runBlocking {
        test.repository.saveDay(TestToday, listOf(GratitudeDraft(recipientId = "recipient.friend", text = text)))
    }

    private fun snapshot() = runBlocking { test.repository.snapshot() }

    @Test
    fun `merging keeps the journal and adds the file`() {
        write("à moi")
        choose(resource("backup-v1.json"))
        compose.waitForText("This file contains 3 gratitudes")
        compose.onNodeWithText("From Thursday, December 24, 2026 to Thursday, December 31, 2026").assertExists()
        assertEquals(1, snapshot().gratitudes.size) // Nothing changes before the choice.

        compose.onNodeWithText("Merge").performClick()
        compose.waitForText("Added: 3")
        assertTrue(snapshot().gratitudes.any { it.text == "à moi" })
        assertEquals(4, snapshot().gratitudes.size)
        assertFalse(snapshot().labels.single { it.id == "recipient.friend" }.hidden)
    }

    @Test
    fun `replacing asks first, then leaves only the file`() {
        write("effacé")
        val old = runBlocking { test.repository.addLabel(LabelKind.CATEGORY, "Ancienne") }
        choose(resource("backup-v1-protected.json"))
        compose.waitForText("This file is protected")
        compose.onNodeWithText("Password").performTextInput("mauvais")
        compose.onNodeWithText("Open").performClick()
        compose.waitForText("Wrong password")
        compose.onNodeWithText("Password").performTextInput("un été à Nîmes")
        compose.onNodeWithText("Open").performClick()

        compose.waitForText("This file contains 3 gratitudes")
        compose.onNodeWithText("Replace").performClick()
        compose.onNodeWithText("Cancel").performClick()
        assertEquals(listOf("effacé"), snapshot().gratitudes.map { it.text })
        compose.onNodeWithText("Replace").performClick()
        compose.onNode(hasText("Replace") and hasAnyAncestor(isDialog())).performClick()

        compose.waitForText("Import finished")
        val expected = BackupReader.read(resource("backup-v1.json"), null, TestToday) as ReadResult.Content
        assertEquals(expected.snapshot.gratitudes, snapshot().gratitudes)
        assertTrue(snapshot().labels.none { it.id == old.id })
        assertTrue(snapshot().labels.single { it.id == "recipient.friend" }.hidden)
        assertTrue(snapshot().labels.any { it.customName == "Marie" })
    }

    @Test
    fun `a file that is not a journal is refused`() {
        choose("bonjour".toByteArray())
        compose.waitForText("not exported by this app")
        compose.onNodeWithText("Choose a file").assertExists()
    }

    @Test
    fun `an endless file is refused without filling the memory`() {
        val viewModel = ImportViewModel(test.repository) { TestToday }
        compose.setContent {
            val state by viewModel.state.collectAsState()
            ImportScreen(state)
        }
        viewModel.load { object : InputStream() { override fun read() = 'x'.code } }
        compose.waitForText("could not be read")
    }

    private val preview = ImportUiState.Preview(
        (BackupReader.read(resource("backup-v1.json"), null, TestToday) as ReadResult.Content).copy(unusable = 2),
    )

    @Test
    fun `import light`() = compose.checkScreenshot("import_light") { ImportScreen(preview) }

    @Test
    fun `import dark`() = compose.checkScreenshot("import_dark", dark = true) { ImportScreen(preview) }
}
