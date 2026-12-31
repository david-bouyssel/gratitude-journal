package io.github.davidbouyssel.gratitude.ui.backup

import android.content.ContentResolver
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.davidbouyssel.gratitude.R
import io.github.davidbouyssel.gratitude.backup.BackupWriter
import io.github.davidbouyssel.gratitude.data.JournalRepository
import io.github.davidbouyssel.gratitude.security.PasswordCrypto
import io.github.davidbouyssel.gratitude.ui.common.Page
import io.github.davidbouyssel.gratitude.ui.common.PasswordField
import io.github.davidbouyssel.gratitude.ui.common.StatusText
import io.github.davidbouyssel.gratitude.ui.settings.SettingsSwitch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.OutputStream
import java.time.LocalDate

data class ExportUiState(
    val protect: Boolean = false,
    val password: String = "",
    val passwordAgain: String = "",
    val status: Status = Status.Idle,
) {
    sealed interface Status {
        data object Idle : Status
        data object Working : Status
        data class Done(val gratitudes: Int) : Status
        data object Failed : Status
    }

    val passwordTooShort get() = password.length < PasswordCrypto.MIN_PASSWORD_LENGTH
    val canExport get() = status != Status.Working && (!protect || (!passwordTooShort && password == passwordAgain))
}

class ExportViewModel(private val repository: JournalRepository) : ViewModel() {
    private val _state = MutableStateFlow(ExportUiState())
    val state = _state.asStateFlow()

    fun edit(change: (ExportUiState) -> ExportUiState) = _state.update {
        if (it.status == ExportUiState.Status.Working) it else change(it).copy(status = ExportUiState.Status.Idle)
    }

    /** @param open gives the stream of the file chosen by the user. */
    fun export(open: () -> OutputStream) {
        val current = _state.value
        if (!current.canExport) return
        _state.update { it.copy(status = ExportUiState.Status.Working) }
        viewModelScope.launch {
            val status = try {
                val snapshot = repository.snapshot()
                withContext(Dispatchers.IO) {
                    val bytes = BackupWriter.write(snapshot, current.password.takeIf { current.protect })
                    open().use { it.write(bytes) }
                }
                ExportUiState.Status.Done(snapshot.gratitudes.size)
            } catch (_: IOException) {
                ExportUiState.Status.Failed
            } catch (_: SecurityException) { // The chosen place refuses to be written.
                ExportUiState.Status.Failed
            }
            // The password is not kept once the file is written.
            _state.update {
                if (status is ExportUiState.Status.Done) ExportUiState(status = status) else it.copy(status = status)
            }
        }
    }
}

@Composable
fun ExportRoute(repository: JournalRepository, today: () -> LocalDate, onBack: () -> Unit) {
    val viewModel = viewModel { ExportViewModel(repository) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val resolver = LocalContext.current.contentResolver
    val chooseFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) viewModel.export { resolver.openForWriting(uri) }
    }
    ExportScreen(state, viewModel::edit, onExport = { chooseFile.launch("gratitude-${today()}.json") }, onBack = onBack)
}

private fun ContentResolver.openForWriting(uri: Uri): OutputStream =
    openOutputStream(uri, "wt") ?: throw IOException("No stream for the chosen file")

@Composable
fun ExportScreen(
    state: ExportUiState,
    onEdit: ((ExportUiState) -> ExportUiState) -> Unit = {},
    onExport: () -> Unit = {},
    onBack: () -> Unit = {},
) {
    Page(stringResource(R.string.export_title), onBack) {
        Text(stringResource(R.string.export_intro), style = MaterialTheme.typography.bodyLarge)
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
            SettingsSwitch(
                title = stringResource(R.string.export_protect),
                checked = state.protect,
                onChange = { protect -> onEdit { it.copy(protect = protect) } },
            )
        }
        Text(
            stringResource(if (state.protect) R.string.export_password_warning else R.string.export_unprotected_warning),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (state.protect) {
            PasswordField(
                state.password,
                { typed -> onEdit { it.copy(password = typed) } },
                stringResource(R.string.export_password),
                error = stringResource(R.string.export_password_short, PasswordCrypto.MIN_PASSWORD_LENGTH)
                    .takeIf { state.password.isNotEmpty() && state.passwordTooShort },
            )
            PasswordField(
                state.passwordAgain,
                { typed -> onEdit { it.copy(passwordAgain = typed) } },
                stringResource(R.string.export_password_again),
                error = stringResource(R.string.export_password_mismatch)
                    .takeIf { state.passwordAgain.isNotEmpty() && state.passwordAgain != state.password },
            )
        }
        Button(onExport, enabled = state.canExport) { Text(stringResource(R.string.export_button)) }
        when (val status = state.status) {
            ExportUiState.Status.Idle -> Unit
            ExportUiState.Status.Working -> LinearProgressIndicator(Modifier.fillMaxWidth())
            is ExportUiState.Status.Done ->
                StatusText(pluralStringResource(R.plurals.export_done, status.gratitudes, status.gratitudes), isError = false)
            ExportUiState.Status.Failed -> StatusText(stringResource(R.string.export_failed), isError = true)
        }
    }
}
