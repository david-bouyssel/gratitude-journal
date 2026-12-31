package io.github.davidbouyssel.gratitude.ui.settings

import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import io.github.davidbouyssel.gratitude.R
import io.github.davidbouyssel.gratitude.ui.common.Page
import io.github.davidbouyssel.gratitude.ui.common.StatusText

/** Two separate gestures are needed, so that nothing disappears by accident. */
@Composable
fun ResetScreen(eraseEverything: () -> Boolean, onBack: () -> Unit, canExport: Boolean = true) {
    var understood by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    Page(stringResource(R.string.reset_title), onBack) {
        Text(stringResource(R.string.reset_message), style = MaterialTheme.typography.bodyLarge)
        if (canExport) Text(stringResource(R.string.reset_advice), style = MaterialTheme.typography.bodyLarge)
        Text(stringResource(R.string.reset_closing), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
            SettingsSwitch(stringResource(R.string.reset_understood), understood, { understood = it })
        }
        Button(
            onClick = { failed = !eraseEverything() },
            enabled = understood,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
            ),
        ) { Text(stringResource(R.string.reset_button)) }
        if (failed) StatusText(stringResource(R.string.reset_failed), isError = true)
    }
}
