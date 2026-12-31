package io.github.davidbouyssel.gratitude.ui.common

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.github.davidbouyssel.gratitude.domain.Label

/**
 * Drop-down list of recipients or categories. Hidden labels are left out, except the selected one.
 * @param noneText when set, adds a first choice that clears the selection.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LabelPicker(
    title: String,
    labels: List<Label>,
    selectedId: String?,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier,
    noneText: String? = null,
    error: String? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded, onExpandedChange = { expanded = it }, modifier = modifier) {
        OutlinedTextField(
            value = labels.find { it.id == selectedId }?.displayName().orEmpty(),
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            label = { Text(title) },
            isError = error != null,
            supportingText = error?.let { { Text(it) } },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(expanded, onDismissRequest = { expanded = false }) {
            if (noneText != null) {
                DropdownMenuItem(
                    text = { Text(noneText) },
                    onClick = { onSelect(null); expanded = false },
                )
            }
            labels.filter { !it.hidden || it.id == selectedId }.forEach { label ->
                DropdownMenuItem(
                    text = { Text(label.displayName()) },
                    onClick = { onSelect(label.id); expanded = false },
                )
            }
        }
    }
}
