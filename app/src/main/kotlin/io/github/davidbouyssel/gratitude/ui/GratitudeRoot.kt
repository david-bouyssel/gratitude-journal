package io.github.davidbouyssel.gratitude.ui

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.davidbouyssel.gratitude.AppServices
import io.github.davidbouyssel.gratitude.R
import io.github.davidbouyssel.gratitude.data.JournalRepository
import io.github.davidbouyssel.gratitude.security.JournalLockedException
import io.github.davidbouyssel.gratitude.ui.common.PrivateTyping
import io.github.davidbouyssel.gratitude.ui.settings.ResetScreen
import io.github.davidbouyssel.gratitude.ui.theme.GratitudeTheme
import io.github.davidbouyssel.gratitude.ui.theme.isDark

private sealed interface JournalState {
    data object Opening : JournalState
    data object Unreadable : JournalState
    data class Ready(val repository: JournalRepository) : JournalState
}

@Composable
fun GratitudeRoot(services: AppServices) {
    val settings by services.settings.settings.collectAsStateWithLifecycle(initialValue = null)
    val current = settings ?: return // Stay on the window background until the theme is known.
    val dark = current.theme.isDark()
    SystemBarIcons(dark)
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { services.lock.onBackground() }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { services.lock.onForeground() }
    HideFromRecentApps(current.lockEnabled)
    val screens = rememberSaveableStateHolder()

    GratitudeTheme(dark) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            val journal by produceState<JournalState>(JournalState.Opening, services) {
                value = try {
                    JournalState.Ready(services.journal.open())
                } catch (_: JournalLockedException) {
                    JournalState.Unreadable
                }
            }
            val state = journal
            when {
                current.lockEnabled && services.lock.locked -> LockScreen(services)
                state == JournalState.Unreadable -> UnreadableJournal(services.eraseEverything)
                // Kept aside while locked: the user finds the same screen and the same unsaved text again.
                state is JournalState.Ready -> screens.SaveableStateProvider("main") {
                    PrivateTyping { MainNavigation(services, state.repository) }
                }
            }
        }
    }
}

/** Keeps the clock and battery icons readable when the app theme differs from the system one. */
@Composable
private fun SystemBarIcons(dark: Boolean) {
    val window = LocalActivity.current?.window ?: return
    LaunchedEffect(dark) {
        WindowCompat.getInsetsController(window, window.decorView).run {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
}

/** With the lock on, the list of recent apps must not show the last page. Screenshots stay possible. */
@Composable
private fun HideFromRecentApps(hide: Boolean) {
    val activity = LocalActivity.current ?: return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        LaunchedEffect(hide) { activity.setRecentsScreenshotEnabled(!hide) }
    }
}

@Composable
private fun UnreadableJournal(eraseEverything: () -> Boolean) {
    var erasing by rememberSaveable { mutableStateOf(false) }
    if (erasing) {
        BackHandler { erasing = false }
        // The advice to export first makes no sense for a journal that cannot be opened.
        Box(Modifier.safeDrawingPadding()) { ResetScreen(eraseEverything, onBack = { erasing = false }, canExport = false) }
    } else {
        UnreadableJournalScreen(onErase = { erasing = true })
    }
}

@Composable
fun UnreadableJournalScreen(onErase: () -> Unit = {}) {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(R.string.locked_title),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.locked_message),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        OutlinedButton(onErase) { Text(stringResource(R.string.settings_reset)) }
    }
}
