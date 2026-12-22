package com.audio.nplayer.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.audio.nplayer.core.designsystem.R
import com.audio.nplayer.core.designsystem.theme.ChapterTheme

/** One entry of a [ChoiceDialog]. */
data class DialogChoice(val id: Long, val title: String, val subtitle: String? = null)

/** One UI style list dialog; [extraActionText] adds a confirm-side action (e.g. "New collection"). */
@Composable
fun ChoiceDialog(
    title: String,
    choices: List<DialogChoice>,
    onPick: (Long) -> Unit,
    onDismiss: () -> Unit,
    extraActionText: String? = null,
    onExtraAction: () -> Unit = {},
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = ChapterTheme.shapes.dialog,
        containerColor = ChapterTheme.colors.sheet,
        title = { Text(title, style = ChapterTheme.typography.topBarTitle) },
        text = {
            LazyColumn(Modifier.heightIn(max = 320.dp)) {
                items(choices, key = { it.id }) { c ->
                    Column(Modifier.fillMaxWidth().clickable { onPick(c.id) }.padding(vertical = 12.dp)) {
                        Text(c.title, style = ChapterTheme.typography.listTitle, color = ChapterTheme.colors.onSurface)
                        c.subtitle?.let { Text(it, style = ChapterTheme.typography.listSubtitle, color = ChapterTheme.colors.onSurfaceMuted) }
                    }
                }
            }
        },
        confirmButton = {
            if (extraActionText != null) TextButton(onClick = onExtraAction) { Text(extraActionText, color = ChapterTheme.colors.accentText) }
        },
        dismissButton = { CancelButton(onDismiss) },
    )
}

/** Single-line text entry (names, titles). Confirm is disabled while blank. */
@Composable
fun TextInputDialog(
    title: String,
    label: String,
    initial: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    confirmText: String = stringResource(R.string.dialog_save),
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
) {
    var value by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = ChapterTheme.shapes.dialog,
        containerColor = ChapterTheme.colors.sheet,
        title = { Text(title, style = ChapterTheme.typography.topBarTitle) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                singleLine = true,
                keyboardOptions = keyboardOptions,
                label = { Text(label) },
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = ChapterTheme.colors.accent, focusedLabelColor = ChapterTheme.colors.accentText, cursorColor = ChapterTheme.colors.accent),
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(value.trim()) }, enabled = value.isNotBlank()) { Text(confirmText, color = ChapterTheme.colors.accentText) }
        },
        dismissButton = { CancelButton(onDismiss) },
    )
}

/** Free text over several lines; saving it empty removes the text. */
@Composable
fun NoteDialog(title: String, label: String, initial: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var value by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = ChapterTheme.shapes.dialog,
        containerColor = ChapterTheme.colors.sheet,
        title = { Text(title, style = ChapterTheme.typography.topBarTitle) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                minLines = 3,
                maxLines = 8,
                label = { Text(label) },
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = ChapterTheme.colors.accent, focusedLabelColor = ChapterTheme.colors.accentText, cursorColor = ChapterTheme.colors.accent),
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(value.trim()) }) { Text(stringResource(R.string.dialog_save), color = ChapterTheme.colors.accentText) }
        },
        dismissButton = { CancelButton(onDismiss) },
    )
}

/** Yes/no confirmation; [destructive] tints the confirm action with the error colour. */
@Composable
fun ConfirmDialog(
    title: String,
    body: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = ChapterTheme.shapes.dialog,
        containerColor = ChapterTheme.colors.sheet,
        title = { Text(title, style = ChapterTheme.typography.topBarTitle) },
        text = { Text(body, style = ChapterTheme.typography.body) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirmText, color = if (destructive) ChapterTheme.colors.error else ChapterTheme.colors.accentText)
            }
        },
        dismissButton = { CancelButton(onDismiss) },
    )
}

@Composable
private fun CancelButton(onClick: () -> Unit) {
    TextButton(onClick = onClick) { Text(stringResource(R.string.dialog_cancel), color = ChapterTheme.colors.onSurfaceMuted) }
}
