package io.github.davidbouyssel.gratitude.ui.day

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.davidbouyssel.gratitude.R
import io.github.davidbouyssel.gratitude.data.JournalRepository
import io.github.davidbouyssel.gratitude.domain.GratitudeDraft
import io.github.davidbouyssel.gratitude.domain.JournalRules.DraftError
import io.github.davidbouyssel.gratitude.domain.Label
import io.github.davidbouyssel.gratitude.ui.common.LabelPicker
import io.github.davidbouyssel.gratitude.ui.common.longFormat
import java.time.LocalDate

/** @param onBack null on the "Today" tab, which has nowhere to go back to. */
@Composable
fun DayRoute(
    repository: JournalRepository,
    date: LocalDate,
    isToday: Boolean,
    onSaved: () -> Unit = {},
    onBack: (() -> Unit)? = null,
) {
    val viewModel = viewModel(key = "day-$date") { DayViewModel(repository, date) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    var askDiscard by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(state.justSaved) { if (state.justSaved) onSaved() }
    if (onBack != null) {
        BackHandler(enabled = state.dirty) { askDiscard = true }
        if (askDiscard) {
            DiscardDialog(onDismiss = { askDiscard = false }, onConfirm = { askDiscard = false; onBack() })
        }
    }
    if (state.loaded) {
        DayScreen(
            date = date,
            isToday = isToday,
            state = state,
            onChange = viewModel::update,
            onAdd = viewModel::add,
            onRemove = viewModel::remove,
            onSave = viewModel::save,
            onSavedShown = viewModel::savedMessageShown,
            onBack = onBack?.let { back -> { if (state.dirty) askDiscard = true else back() } },
        )
    }
}

@Composable
fun DayScreen(
    date: LocalDate,
    isToday: Boolean,
    state: DayUiState,
    onChange: (Int, GratitudeDraft) -> Unit = { _, _ -> },
    onAdd: () -> Unit = {},
    onRemove: (Int) -> Unit = {},
    onSave: () -> Unit = {},
    onSavedShown: () -> Unit = {},
    onBack: (() -> Unit)? = null,
) {
    val snackbar = remember { SnackbarHostState() }
    val savedText = stringResource(R.string.day_saved)
    LaunchedEffect(state.justSaved) {
        if (state.justSaved) {
            snackbar.showSnackbar(savedText)
            onSavedShown()
        }
    }

    Box(Modifier.fillMaxSize().imePadding(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (onBack != null) {
                IconButton(onBack) {
                    Icon(Icons.AutoMirrored.Default.ArrowBack, stringResource(R.string.action_back))
                }
            }
            Text(
                date.longFormat(),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                stringResource(if (isToday) R.string.day_title else R.string.day_title_past),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() },
            )
            state.drafts.forEachIndexed { index, draft ->
                GratitudeCard(
                    number = index + 1,
                    draft = draft,
                    error = state.errors[index],
                    recipients = state.recipients,
                    categories = state.categories,
                    onChange = { onChange(index, it) },
                    onRemove = { onRemove(index) },
                )
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (state.canAdd) {
                    TextButton(onAdd) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Text(stringResource(R.string.day_add), Modifier.padding(start = 8.dp))
                    }
                }
                Spacer(Modifier.weight(1f))
                Button(onSave, enabled = state.dirty) { Text(stringResource(R.string.action_save)) }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun GratitudeCard(
    number: Int,
    draft: GratitudeDraft,
    error: DraftError?,
    recipients: List<Label>,
    categories: List<Label>,
    onChange: (GratitudeDraft) -> Unit,
    onRemove: () -> Unit,
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "$number",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f),
                )
                if (!draft.isEmpty || number > 1) {
                    IconButton(onRemove) { Icon(Icons.Default.Close, stringResource(R.string.day_remove, number)) }
                }
            }
            LabelPicker(
                title = stringResource(R.string.day_recipient),
                labels = recipients,
                selectedId = draft.recipientId,
                onSelect = { onChange(draft.copy(recipientId = it)) },
                error = stringResource(R.string.day_error_recipient).takeIf { error == DraftError.MISSING_RECIPIENT },
            )
            val textError = when (error) {
                DraftError.MISSING_TEXT -> stringResource(R.string.day_error_text)
                DraftError.TEXT_TOO_LONG -> stringResource(R.string.day_error_too_long)
                else -> null
            }
            OutlinedTextField(
                value = draft.text,
                onValueChange = { onChange(draft.copy(text = it)) },
                label = { Text(stringResource(R.string.day_text)) },
                isError = textError != null,
                supportingText = textError?.let { { Text(it) } },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
            LabelPicker(
                title = stringResource(R.string.day_category),
                labels = categories,
                selectedId = draft.categoryId,
                onSelect = { onChange(draft.copy(categoryId = it)) },
                noneText = stringResource(R.string.day_category_none),
            )
        }
    }
}

@Composable
private fun DiscardDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.day_discard_title)) },
        text = { Text(stringResource(R.string.day_discard_message)) },
        confirmButton = { TextButton(onConfirm) { Text(stringResource(R.string.day_discard_confirm)) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
