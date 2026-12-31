package io.github.davidbouyssel.gratitude.ui.backup

import android.content.ContentResolver
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.davidbouyssel.gratitude.R
import io.github.davidbouyssel.gratitude.backup.BackupReader
import io.github.davidbouyssel.gratitude.backup.ReadResult
import io.github.davidbouyssel.gratitude.data.JournalRepository
import io.github.davidbouyssel.gratitude.domain.MergeResult
import io.github.davidbouyssel.gratitude.ui.common.Page
import io.github.davidbouyssel.gratitude.ui.common.PasswordField
import io.github.davidbouyssel.gratitude.ui.common.StatusText
import io.github.davidbouyssel.gratitude.ui.common.longFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.InputStream
import java.time.LocalDate

sealed interface ImportUiState {
    data object Start : ImportUiState
    data object Working : ImportUiState
    data class Password(val wrong: Boolean) : ImportUiState
    data class Preview(val content: ReadResult.Content) : ImportUiState
    data class Merged(val result: MergeResult) : ImportUiState
    data object Replaced : ImportUiState
    data class Failed(@param:StringRes val message: Int) : ImportUiState
}

class ImportViewModel(private val repository: JournalRepository, private val today: () -> LocalDate) : ViewModel() {
    private val _state = MutableStateFlow<ImportUiState>(ImportUiState.Start)
    val state = _state.asStateFlow()
    private var file = ByteArray(0)

    /** @param open gives the content of the file chosen by the user. */
    fun load(open: () -> InputStream) = work {
        file = try {
            withContext(Dispatchers.IO) { open().use { it.readLimited() } }
        } catch (_: IOException) {
            return@work ImportUiState.Failed(R.string.import_error_read)
        } catch (_: SecurityException) {
            return@work ImportUiState.Failed(R.string.import_error_read)
        }
        read(password = null)
    }

    fun unlock(password: String) = work { read(password) }

    fun merge() = onPreview { content -> ImportUiState.Merged(repository.merge(content.snapshot)) }

    fun replace() = onPreview { content ->
        repository.replaceAll(content.snapshot)
        ImportUiState.Replaced
    }

    private fun onPreview(import: suspend (ReadResult.Content) -> ImportUiState) {
        val preview = _state.value as? ImportUiState.Preview ?: return
        file = ByteArray(0)
        work { import(preview.content) }
    }

    private suspend fun read(password: String?): ImportUiState = withContext(Dispatchers.Default) {
        when (val result = BackupReader.read(file, password, today())) {
            is ReadResult.Content -> ImportUiState.Preview(result)
            ReadResult.PasswordNeeded -> ImportUiState.Password(wrong = false)
            ReadResult.WrongPassword -> ImportUiState.Password(wrong = true)
            ReadResult.NotABackup -> ImportUiState.Failed(R.string.import_error_format)
            ReadResult.NewerVersion -> ImportUiState.Failed(R.string.import_error_newer)
        }
    }

    private fun work(step: suspend () -> ImportUiState) {
        if (_state.value == ImportUiState.Working) return
        _state.value = ImportUiState.Working
        viewModelScope.launch { _state.value = step() }
    }

    /** A huge file is refused before it fills the memory. */
    private fun InputStream.readLimited(): ByteArray {
        val bytes = readNBytesCompat(BackupReader.MAX_FILE_BYTES + 1)
        if (bytes.size > BackupReader.MAX_FILE_BYTES) throw IOException("File too large")
        return bytes
    }

    /** InputStream.readNBytes only exists from Android 13. */
    private fun InputStream.readNBytesCompat(limit: Int): ByteArray {
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(64 * 1024)
        while (output.size() < limit) {
            val count = read(buffer, 0, minOf(buffer.size, limit - output.size()))
            if (count < 0) break
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }
}

@Composable
fun ImportRoute(repository: JournalRepository, today: () -> LocalDate, onImported: () -> Unit, onBack: () -> Unit) {
    val viewModel = viewModel { ImportViewModel(repository, today) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val resolver = LocalContext.current.contentResolver
    val chooseFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.load { resolver.openForReading(uri) }
    }
    val finished = state is ImportUiState.Merged || state == ImportUiState.Replaced
    LaunchedEffect(finished) { if (finished) onImported() }
    ImportScreen(
        state,
        // File managers do not agree on the type of a .json file: let the user pick any, the content is checked.
        onChoose = { chooseFile.launch(arrayOf("*/*")) },
        onUnlock = viewModel::unlock,
        onMerge = viewModel::merge,
        onReplace = viewModel::replace,
        onBack = onBack,
    )
}

private fun ContentResolver.openForReading(uri: Uri): InputStream =
    openInputStream(uri) ?: throw IOException("No stream for the chosen file")

@Composable
fun ImportScreen(
    state: ImportUiState,
    onChoose: () -> Unit = {},
    onUnlock: (String) -> Unit = {},
    onMerge: () -> Unit = {},
    onReplace: () -> Unit = {},
    onBack: () -> Unit = {},
) {
    Page(stringResource(R.string.import_title), onBack) {
        when (state) {
            ImportUiState.Start -> ChooseFile(onChoose)
            ImportUiState.Working -> LinearProgressIndicator(Modifier.fillMaxWidth())
            is ImportUiState.Password -> PasswordStep(state.wrong, onUnlock)
            is ImportUiState.Preview -> PreviewStep(state.content, onMerge, onReplace)
            is ImportUiState.Merged -> {
                StatusText(stringResource(R.string.import_result_done), isError = false)
                Text(stringResource(R.string.import_result_added, state.result.newGratitudes.size))
                Text(stringResource(R.string.import_result_present, state.result.alreadyPresent))
                Text(stringResource(R.string.import_result_full, state.result.dayFull))
            }
            ImportUiState.Replaced -> StatusText(stringResource(R.string.import_result_done), isError = false)
            is ImportUiState.Failed -> {
                StatusText(stringResource(state.message), isError = true)
                ChooseFile(onChoose)
            }
        }
    }
}

@Composable
private fun ChooseFile(onChoose: () -> Unit) {
    Text(stringResource(R.string.import_intro), style = MaterialTheme.typography.bodyLarge)
    Button(onChoose) { Text(stringResource(R.string.import_choose)) }
}

@Composable
private fun PasswordStep(wrong: Boolean, onUnlock: (String) -> Unit) {
    var password by remember { mutableStateOf("") }
    Text(stringResource(R.string.import_password_needed), style = MaterialTheme.typography.bodyLarge)
    PasswordField(
        password,
        { password = it },
        stringResource(R.string.export_password),
        error = stringResource(R.string.import_password_wrong).takeIf { wrong && password.isEmpty() },
    )
    Button({ onUnlock(password) }, enabled = password.isNotEmpty()) { Text(stringResource(R.string.import_open)) }
}

@Composable
private fun PreviewStep(content: ReadResult.Content, onMerge: () -> Unit, onReplace: () -> Unit) {
    var confirmReplace by remember { mutableStateOf(false) }
    val gratitudes = content.snapshot.gratitudes
    Text(
        pluralStringResource(R.plurals.import_found, gratitudes.size, gratitudes.size),
        style = MaterialTheme.typography.titleLarge,
    )
    if (gratitudes.isNotEmpty()) {
        Text(
            stringResource(
                R.string.import_dates,
                gratitudes.minOf { it.date }.longFormat(),
                gratitudes.maxOf { it.date }.longFormat(),
            ),
        )
    }
    if (content.unusable > 0) {
        Text(
            pluralStringResource(R.plurals.import_unusable, content.unusable, content.unusable),
            color = MaterialTheme.colorScheme.error,
        )
    }
    Option(R.string.import_merge_help) { Button(onMerge) { Text(stringResource(R.string.import_merge)) } }
    Option(R.string.import_replace_help) {
        OutlinedButton({ confirmReplace = true }) { Text(stringResource(R.string.import_replace)) }
    }

    if (confirmReplace) {
        AlertDialog(
            onDismissRequest = { confirmReplace = false },
            title = { Text(stringResource(R.string.import_replace_confirm_title)) },
            text = { Text(stringResource(R.string.import_replace_confirm)) },
            confirmButton = {
                TextButton({ confirmReplace = false; onReplace() }) {
                    Text(stringResource(R.string.import_replace), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton({ confirmReplace = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

@Composable
private fun Option(@StringRes help: Int, button: @Composable () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(help))
            button()
        }
    }
}
