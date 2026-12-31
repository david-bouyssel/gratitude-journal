package io.github.davidbouyssel.gratitude.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.LocalTime

class SettingsStoreTest {
    @get:Rule
    val folder = TemporaryFolder()
    private val scope = TestScope(UnconfinedTestDispatcher())
    private val dataStore by lazy {
        PreferenceDataStoreFactory.create(scope = scope.backgroundScope) { File(folder.root, "s.preferences_pb") }
    }
    private val store by lazy { SettingsStore(dataStore) }

    @Test
    fun `lock and reminder are off by default`() = scope.runTest {
        val settings = store.current()
        assertFalse(settings.lockEnabled)
        assertFalse(settings.reminderEnabled)
        assertEquals(ThemeChoice.SYSTEM, settings.theme)
    }

    @Test
    fun `every setting is kept`() = scope.runTest {
        val changed = Settings(ThemeChoice.DARK, true, LocalTime.of(6, 45), false, true)
        store.update { changed }
        assertEquals(changed, store.current())
    }

    @Test
    fun `reset restores the defaults`() = scope.runTest {
        store.update { it.copy(theme = ThemeChoice.LIGHT, lockEnabled = true) }
        store.reset()
        assertEquals(Settings(), store.current())
    }

    @Test
    fun `unknown stored values fall back to the defaults`() = scope.runTest {
        dataStore.edit {
            it[SettingsStore.THEME] = "PINK"
            it[SettingsStore.REMINDER_MINUTE] = 9999
        }
        assertEquals(Settings(), store.current())
    }
}
