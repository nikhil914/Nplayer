package com.audio.nplayer.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.audio.nplayer.core.designsystem.R
import com.audio.nplayer.core.designsystem.icon.ChapterIcons
import com.audio.nplayer.core.designsystem.theme.ChapterTheme

/**
 * "Add books" (redesign Appendix 1 §5.9): the three ways to get books in, from Library "+",
 * Home ⋮ and empty states. Each row closes the sheet before running its action.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddBooksSheet(
    onDismiss: () -> Unit,
    onAddFolder: () -> Unit,
    onScanDevice: () -> Unit,
    onConnectServer: () -> Unit,
) {
    val colors = ChapterTheme.colors
    ModalBottomSheet(onDismissRequest = onDismiss, shape = ChapterTheme.shapes.sheet, containerColor = colors.sheet) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 16.dp)) {
            Text(
                stringResource(R.string.add_books_title),
                style = ChapterTheme.typography.titleSmall,
                color = colors.onSurface,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
            ListRow(
                title = stringResource(R.string.add_books_folder),
                summary = stringResource(R.string.add_books_folder_summary),
                leadingIcon = ChapterIcons.FolderOpen,
                onClick = { onDismiss(); onAddFolder() },
            )
            ListRow(
                title = stringResource(R.string.add_books_scan),
                summary = stringResource(R.string.add_books_scan_summary),
                leadingIcon = ChapterIcons.Storage,
                onClick = { onDismiss(); onScanDevice() },
            )
            ListRow(
                title = stringResource(R.string.add_books_server),
                summary = stringResource(R.string.add_books_server_summary),
                leadingIcon = ChapterIcons.Dns,
                onClick = { onDismiss(); onConnectServer() },
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}
