package io.github.davidbouyssel.gratitude.ui

import android.app.Activity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.davidbouyssel.gratitude.AppServices
import io.github.davidbouyssel.gratitude.data.JournalAccess
import io.github.davidbouyssel.gratitude.data.JournalDatabase
import io.github.davidbouyssel.gratitude.data.JournalRepository
import io.github.davidbouyssel.gratitude.reminder.AndroidReminderAlarms
import io.github.davidbouyssel.gratitude.reminder.AndroidReminderNotifier
import io.github.davidbouyssel.gratitude.security.AppLock
import io.github.davidbouyssel.gratitude.security.Authenticator
import io.github.davidbouyssel.gratitude.settings.SettingsStore
import io.github.davidbouyssel.gratitude.ui.theme.GratitudeTheme
import org.junit.rules.ExternalResource
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

/** Fixed date for every UI test: Friday 15 January 2027. */
val TestToday: LocalDate = LocalDate.of(2027, 1, 15)

const val PHONE = "w400dp-h850dp-xhdpi"

private val screenshotOptions = RoborazziOptions(
    // Tolerates invisible anti-aliasing noise between machines, not a moved or recolored element.
    compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.001f),
)

/** Renders [content] in the app theme and compares it with the committed reference image. */
fun ComposeContentTestRule.checkScreenshot(name: String, dark: Boolean = false, content: @Composable () -> Unit) {
    setContent {
        GratitudeTheme(dark) { Surface(Modifier.fillMaxSize()) { content() } }
    }
    waitForIdle()
    onRoot().captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = screenshotOptions)
}

/** Database and settings answer from other threads: wait for the result to reach the screen. */
fun ComposeContentTestRule.waitForText(text: String) = waitFor(hasText(text, substring = true))

/** Waits until exactly what the test is about to touch is on screen. */
fun ComposeContentTestRule.waitFor(matcher: SemanticsMatcher): SemanticsNodeInteraction {
    waitUntil("$matcher", 10_000) { onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
    return onAllNodes(matcher).onFirst()
}

/** Services on an in-memory, unencrypted database: SQLCipher only runs on a device. */
class TestServices(private val journal: JournalAccess? = null) : ExternalResource() {
    private lateinit var database: JournalDatabase
    lateinit var repository: JournalRepository
        private set
    lateinit var services: AppServices
        private set
    val authenticator = FakeAuthenticator()

    /** Milliseconds since the phone started, as seen by the app lock. */
    var elapsed = 0L
    var eraseRequests = 0
        private set
    var eraseAccepted = true

    override fun before() {
        val context: android.content.Context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, JournalDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = JournalRepository(database) { TestToday }
        val settingsFile = File(context.cacheDir, "${UUID.randomUUID()}.preferences_pb")
        services = AppServices(
            journal = journal ?: object : JournalAccess {
                override suspend fun open() = repository
            },
            settings = SettingsStore(PreferenceDataStoreFactory.create { settingsFile }),
            alarms = AndroidReminderAlarms(context),
            notifier = AndroidReminderNotifier(context),
            eraseEverything = { eraseRequests++; eraseAccepted },
            authenticator = authenticator,
            lock = AppLock { elapsed },
            now = { TestToday.atTime(12, 0).atZone(ZoneId.of("Europe/Paris")) },
        )
    }

    override fun after() = database.close()
}

class FakeAuthenticator : Authenticator {
    var available = true
    var accepts = true
    var requests = 0

    override fun isAvailable() = available
    override fun authenticate(activity: Activity, onSuccess: () -> Unit) {
        requests++
        if (accepts) onSuccess()
    }
}
