package com.audio.nplayer.feature.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.audio.nplayer.core.designsystem.component.ChoiceDialog
import com.audio.nplayer.core.designsystem.component.ConfirmDialog
import com.audio.nplayer.core.designsystem.component.DialogChoice
import com.audio.nplayer.core.designsystem.component.TextInputDialog
import com.audio.nplayer.core.model.CollectionSummary

/** Pick a collection, or create one (opens straight to "new" when there are none yet). */
@Composable
internal fun AddToCollectionDialog(
    collections: List<CollectionSummary>,
    onPick: (CollectionSummary) -> Unit,
    onCreate: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var creating by rememberSaveable { mutableStateOf(collections.isEmpty()) }
    if (creating) {
        NameDialog(title = stringResource(R.string.library_new_collection), initial = "", onConfirm = onCreate, onDismiss = onDismiss)
        return
    }
    val resources = LocalResources.current
    ChoiceDialog(
        title = stringResource(R.string.library_add_to_collection),
        choices = collections.map { DialogChoice(it.id, it.name, resources.getQuantityString(R.plurals.library_book_count, it.bookCount, it.bookCount)) },
        onPick = { id -> collections.firstOrNull { it.id == id }?.let(onPick) },
        onDismiss = onDismiss,
        extraActionText = stringResource(R.string.library_new_collection),
        onExtraAction = { creating = true },
    )
}

@Composable
internal fun NameDialog(title: String, initial: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    TextInputDialog(title = title, label = stringResource(R.string.library_collection_name), initial = initial, onConfirm = onConfirm, onDismiss = onDismiss)
}

/** Deleting files is permanent, so the dialog says so plainly. */
@Composable
internal fun DeleteBooksDialog(count: Int, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    ConfirmDialog(
        title = pluralStringResource(R.plurals.library_delete_title, count, count),
        body = stringResource(R.string.library_delete_body),
        confirmText = stringResource(R.string.library_action_delete),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        destructive = true,
    )
}
