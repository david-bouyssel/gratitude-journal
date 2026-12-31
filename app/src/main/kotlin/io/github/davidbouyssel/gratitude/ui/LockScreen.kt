package io.github.davidbouyssel.gratitude.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.github.davidbouyssel.gratitude.AppServices
import io.github.davidbouyssel.gratitude.R

@Composable
fun LockScreen(services: AppServices) {
    val activity = LocalActivity.current
    var asked by remember { mutableStateOf(false) }
    fun ask() {
        when {
            // The screen lock was removed from the phone, which takes the phone code: nothing left to ask for.
            !services.authenticator.isAvailable() -> services.lock.unlock()
            activity != null -> services.authenticator.authenticate(activity, services.lock::unlock)
        }
    }
    // Asks once by itself; if the user gives up, the button takes over.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (!asked) {
            asked = true
            ask()
        }
    }
    LockScreenContent(onUnlock = ::ask)
}

@Composable
fun LockScreenContent(onUnlock: () -> Unit) {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Default.Lock, contentDescription = null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
        Text(
            stringResource(R.string.lock_title),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Button(onUnlock) { Text(stringResource(R.string.lock_unlock)) }
    }
}
