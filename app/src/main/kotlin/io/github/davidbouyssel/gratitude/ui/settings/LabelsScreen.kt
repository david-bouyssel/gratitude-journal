package io.github.davidbouyssel.gratitude.ui.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.davidbouyssel.gratitude.R
import io.github.davidbouyssel.gratitude.data.JournalRepository
import io.github.davidbouyssel.gratitude.domain.Label
import io.github.davidbouyssel.gratitude.domain.LabelKind
import io.github.davidbouyssel.gratitude.domain.LabelRules
import io.github.davidbouyssel.gratitude.domain.LabelRules.NameError
import io.github.davidbouyssel.gratitude.ui.common.displayName
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LabelsUiState(val labels: List<Label> = emptyList(), val usedIds: Set<String> = emptySet())

class LabelsViewModel(private val repository: JournalRepository, private val kind: LabelKind) : ViewModel() {
    val state = combine(repository.observeLabels(), repository.observeUsedLabelIds()) { labels, used ->
        LabelsUiState(labels.filter { it.kind == kind }, used)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LabelsUiState())

    fun add(name: String) { viewModelScope.launch { repository.addLabel(kind, name) } }
    fun rename(label: Label, name: String) { viewModelScope.launch { repository.renameLabel(label.id, name) } }
    fun setHidden(label: Label, hidden: Boolean) { viewModelScope.launch { repository.setLabelHidden(label.id, hidden) } }
    fun delete(label: Label) { viewModelScope.launch { repository.deleteLabel(label.id) } }
}

@Composable
fun LabelsRoute(repository: JournalRepository, kind: LabelKind, onBack: () -> Unit) {
    val viewModel = viewModel(key = kind.name) { LabelsViewModel(repository, kind) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    LabelsScreen(kind, state, onBack, viewModel::add, viewModel::rename, viewModel::setHidden, viewModel::delete)
}

@Composable
fun LabelsScreen(
    kind: LabelKind,
    state: LabelsUiState,
    onBack: () -> Unit = {},
    onAdd: (String) -> Unit = {},
    onRename: (Label, String) -> Unit = { _, _ -> },
    onSetHidden: (Label, Boolean) -> Unit = { _, _ -> },
    onDelete: (Label) -> Unit = {},
) {
    var adding by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<Label?>(null) }
    val resources = LocalResources.current
    // A gratitude needs a recipient: the last one shown cannot be turned off.
    val onlyVisible = state.labels.filterNot { it.hidden }.singleOrNull()?.takeIf { kind == LabelKind.RECIPIENT }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            Modifier.widthIn(max = 640.dp).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        ) {
            item {
                IconButton(onBack) { Icon(Icons.AutoMirrored.Default.ArrowBack, stringResource(R.string.action_back)) }
                Text(
                    stringResource(if (kind == LabelKind.RECIPIENT) R.string.settings_recipients else R.string.settings_categories),
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    stringResource(R.string.labels_help),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
                FilledTonalButton({ adding = true }, Modifier.padding(bottom = 8.dp)) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text(stringResource(R.string.labels_add), Modifier.padding(start = 8.dp))
                }
            }
            items(state.labels, key = { it.id }) { label ->
                LabelRow(
                    label = label,
                    canHide = label != onlyVisible,
                    canDelete = !label.isBuiltIn && label.id !in state.usedIds,
                    onSetHidden = { onSetHidden(label, it) },
                    onRename = { renaming = label },
                    onDelete = { onDelete(label) },
                )
            }
        }
    }

    if (adding) {
        NameDialog(
            title = stringResource(R.string.labels_add),
            initial = "",
            existing = state.labels.map { it.displayName(resources) },
            onConfirm = { onAdd(it); adding = false },
            onDismiss = { adding = false },
        )
    }
    renaming?.let { label ->
        NameDialog(
            title = stringResource(R.string.labels_rename),
            initial = label.customName.orEmpty(),
            existing = state.labels.filter { it.id != label.id }.map { it.displayName(resources) },
            onConfirm = { onRename(label, it); renaming = null },
            onDismiss = { renaming = null },
        )
    }
}

@Composable
private fun LabelRow(
    label: Label,
    canHide: Boolean,
    canDelete: Boolean,
    onSetHidden: (Boolean) -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    val name = label.displayName()
    SettingsSwitch(name, checked = !label.hidden, onChange = { onSetHidden(!it) }, enabled = canHide) {
        if (!label.isBuiltIn) {
            IconButton(onRename) { Icon(Icons.Default.Edit, stringResource(R.string.labels_rename_description, name)) }
        }
        if (canDelete) {
            IconButton(onDelete) { Icon(Icons.Default.Delete, stringResource(R.string.labels_delete_description, name)) }
        }
    }
}

@Composable
private fun NameDialog(
    title: String,
    initial: String,
    existing: List<String>,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(initial) }
    val error = LabelRules.check(name, existing)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            // An empty field is not a mistake yet: the button simply stays off.
            val message = when (error) {
                NameError.DUPLICATE -> stringResource(R.string.labels_error_duplicate)
                NameError.TOO_LONG -> stringResource(R.string.labels_error_too_long)
                NameError.BLANK, null -> null
            }
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.labels_name)) },
                singleLine = true,
                isError = message != null,
                supportingText = message?.let { { Text(it) } },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
        },
        confirmButton = {
            TextButton({ onConfirm(name) }, enabled = error == null) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
