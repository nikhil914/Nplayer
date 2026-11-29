package com.audio.nplayer.feature.settings.servers

import com.audio.nplayer.core.designsystem.component.ChapterLoadingBar
import android.text.format.DateUtils
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.audio.nplayer.core.designsystem.component.CardGroup
import com.audio.nplayer.core.designsystem.component.ConfirmDialog
import com.audio.nplayer.core.designsystem.component.ListRow
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.core.model.LibraryRootType
import com.audio.nplayer.core.remote.AddServerResult
import com.audio.nplayer.core.remote.ServerSummary
import com.audio.nplayer.feature.settings.R
import com.audio.nplayer.feature.settings.RadioDialog

/** Settings → Home servers: signed-in Jellyfin / Audiobookshelf servers, add, sync, sign out. */
@Composable
internal fun ServersGroup(
    /** Opens the add-server dialog on first composition ("Connect a home server"). */
    startAdding: Boolean = false,
    viewModel: ServersViewModel = hiltViewModel(),
) {
    val servers by viewModel.servers.collectAsStateWithLifecycle()
    val syncing by viewModel.syncing.collectAsStateWithLifecycle()
    var adding by rememberSaveable { mutableStateOf(startAdding) }
    var removingId by rememberSaveable { mutableStateOf<Long?>(null) }
    CardGroup(header = stringResource(R.string.settings_section_servers)) {
        servers.forEach { s ->
            row { ListRow(s.name, summary = serverSummary(s), onClick = { removingId = s.id }) }
        }
        if (servers.isNotEmpty()) {
            row {
                ListRow(
                    stringResource(R.string.servers_sync_now),
                    summary = stringResource(if (syncing) R.string.servers_syncing else R.string.servers_sync_summary),
                    enabled = !syncing,
                    onClick = viewModel::syncNow,
                )
            }
        }
        row { ListRow(stringResource(R.string.servers_add), summary = stringResource(R.string.servers_add_summary), onClick = { adding = true }) }
    }
    if (adding) AddServerDialog(viewModel, onClose = { adding = false; viewModel.resetSignIn() })
    servers.firstOrNull { it.id == removingId }?.let { s ->
        ConfirmDialog(
            title = stringResource(R.string.servers_remove_title, s.name),
            body = stringResource(R.string.servers_remove_body),
            confirmText = stringResource(R.string.servers_remove),
            onConfirm = { viewModel.remove(s); removingId = null },
            onDismiss = { removingId = null },
            destructive = true,
        )
    }
}

@Composable
private fun serverSummary(s: ServerSummary): String {
    val kind = stringResource(if (s.type == LibraryRootType.JELLYFIN) R.string.servers_jellyfin else R.string.servers_audiobookshelf)
    val synced = when {
        s.lastError != null -> stringResource(R.string.servers_last_error, s.lastError.orEmpty())
        s.lastSyncAt == 0L -> stringResource(R.string.servers_never_synced)
        else -> stringResource(R.string.servers_synced, DateUtils.getRelativeTimeSpanString(s.lastSyncAt).toString())
    }
    return "$kind · ${s.userName} · $synced"
}

@Composable
private fun AddServerDialog(viewModel: ServersViewModel, onClose: () -> Unit) {
    val state by viewModel.signIn.collectAsStateWithLifecycle()
    var type by rememberSaveable { mutableStateOf<LibraryRootType?>(null) }
    var url by rememberSaveable { mutableStateOf("") }
    var user by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(state) { if (state == SignInState.Done) onClose() }
    val chosen = type
    if (chosen == null) {
        RadioDialog(
            title = stringResource(R.string.servers_add),
            options = listOf(LibraryRootType.AUDIOBOOKSHELF, LibraryRootType.JELLYFIN),
            selected = null,
            label = { if (it == LibraryRootType.JELLYFIN) "Jellyfin" else "Audiobookshelf" },
            onSelect = { type = it },
            onDismiss = onClose,
        )
        return
    }
    val working = state == SignInState.Working
    AlertDialog(
        onDismissRequest = onClose,
        shape = ChapterTheme.shapes.dialog,
        containerColor = ChapterTheme.colors.sheet,
        title = { Text(stringResource(if (chosen == LibraryRootType.JELLYFIN) R.string.servers_jellyfin else R.string.servers_audiobookshelf), style = ChapterTheme.typography.topBarTitle) },
        text = {
            Column {
                Field(url, { url = it }, stringResource(R.string.servers_url), KeyboardOptions(keyboardType = KeyboardType.Uri))
                Field(user, { user = it }, stringResource(R.string.servers_user))
                Field(password, { password = it }, stringResource(R.string.servers_password), KeyboardOptions(keyboardType = KeyboardType.Password), secret = true)
                Spacer(Modifier.height(8.dp))
                when (val s = state) {
                    SignInState.Working -> ChapterLoadingBar()
                    is SignInState.Error -> Text(errorText(s.result), color = ChapterTheme.colors.error, style = ChapterTheme.typography.listSubtitle)
                    else -> Text(stringResource(R.string.servers_url_hint), color = ChapterTheme.colors.onSurfaceMuted, style = ChapterTheme.typography.listSubtitle)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { viewModel.addServer(chosen, url, user.trim(), password) }, enabled = !working && url.isNotBlank() && user.isNotBlank()) {
                Text(stringResource(R.string.servers_sign_in), color = ChapterTheme.colors.accentText)
            }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.servers_cancel), color = ChapterTheme.colors.onSurfaceMuted) } },
    )
}

@Composable
private fun Field(value: String, onChange: (String) -> Unit, label: String, keyboard: KeyboardOptions = KeyboardOptions.Default, secret: Boolean = false) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        label = { Text(label) },
        keyboardOptions = keyboard,
        visualTransformation = if (secret) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = ChapterTheme.colors.accent, focusedLabelColor = ChapterTheme.colors.accentText, cursorColor = ChapterTheme.colors.accent),
    )
}

@Composable
private fun errorText(result: AddServerResult): String = when (result) {
    AddServerResult.WrongPassword -> stringResource(R.string.servers_error_password)
    AddServerResult.Unreachable -> stringResource(R.string.servers_error_unreachable)
    is AddServerResult.Failed -> stringResource(R.string.servers_error_other, result.message)
    AddServerResult.Added -> ""
}
