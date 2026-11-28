package com.audio.nplayer.feature.book.edit

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.audio.nplayer.core.designsystem.component.BookCover
import com.audio.nplayer.core.designsystem.component.LargeTitleScaffold
import com.audio.nplayer.core.designsystem.component.SectionHeader
import com.audio.nplayer.core.designsystem.icon.ChapterIcons
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.feature.book.R

@Composable
internal fun EditBookRoute(onBack: () -> Unit, viewModel: EditBookViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.saved) { if (state.saved) onBack() }
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { uri -> uri?.let { viewModel.pickCover(it.toString()) } }
    EditBookScreen(
        state = state,
        onBack = onBack,
        onChange = viewModel::update,
        onPickFromGallery = { picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) },
        onPickFolderImage = viewModel::pickCover,
        onSave = viewModel::save,
    )
}

@Composable
internal fun EditBookScreen(
    state: EditBookUiState,
    onBack: () -> Unit,
    onChange: ((EditFields) -> EditFields) -> Unit,
    onPickFromGallery: () -> Unit,
    onPickFolderImage: (String) -> Unit,
    onSave: () -> Unit,
) {
    val bottom = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom).asPaddingValues().calculateBottomPadding()
    LargeTitleScaffold(
        title = stringResource(R.string.edit_title),
        onNavigateUp = onBack,
        navigationIcon = ChapterIcons.Close,
        navigationLabel = stringResource(R.string.edit_cancel),
        actions = {
            TextButton(onClick = onSave, enabled = state.loaded && state.fields.isValid && !state.saving) {
                Text(stringResource(R.string.edit_save), color = ChapterTheme.colors.accentText)
            }
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
                .padding(top = padding.calculateTopPadding(), bottom = bottom + 24.dp),
        ) {
            if (!state.loaded) return@Column
            CoverEditor(state, onPickFromGallery, onPickFolderImage)
            FieldsEditor(state.fields, onChange)
        }
    }
}

@Composable
private fun CoverEditor(state: EditBookUiState, onPickFromGallery: () -> Unit, onPickFolderImage: (String) -> Unit) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        BookCover(state.coverUri, state.coverTitle, Modifier.size(180.dp))
        TextButton(onClick = onPickFromGallery) { Text(stringResource(R.string.edit_cover_gallery), color = ChapterTheme.colors.accentText) }
    }
    if (state.folderImages.isEmpty()) return
    SectionHeader(stringResource(R.string.edit_cover_folder), Modifier.padding(start = 16.dp))
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(state.folderImages, key = { it }) { uri ->
            val selected = uri == state.coverUri
            val label = stringResource(R.string.edit_cover_use_image)
            BookCover(
                uri,
                state.coverTitle,
                Modifier.size(88.dp)
                    .clip(ChapterTheme.shapes.artworkSmall)
                    .then(if (selected) Modifier.border(3.dp, ChapterTheme.colors.accent, ChapterTheme.shapes.artworkSmall) else Modifier)
                    .clickable(onClickLabel = label) { onPickFolderImage(uri) },
                shape = ChapterTheme.shapes.artworkSmall,
            )
        }
    }
}

@Composable
private fun FieldsEditor(fields: EditFields, onChange: ((EditFields) -> EditFields) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        EditField(R.string.edit_field_title, fields.title) { v -> onChange { it.copy(title = v) } }
        EditField(R.string.edit_field_author, fields.author) { v -> onChange { it.copy(author = v) } }
        EditField(R.string.edit_field_narrator, fields.narrator) { v -> onChange { it.copy(narrator = v) } }
        EditField(R.string.edit_field_series, fields.series) { v -> onChange { it.copy(series = v) } }
        EditField(
            R.string.edit_field_series_index,
            fields.seriesIndex,
            keyboardType = KeyboardType.Decimal,
            isError = fields.seriesIndex.isNotBlank() && fields.seriesIndex.toFloatOrNull() == null,
        ) { v -> onChange { it.copy(seriesIndex = v) } }
    }
}

@Composable
private fun EditField(
    label: Int,
    value: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    isError: Boolean = false,
    onValueChange: (String) -> Unit,
) {
    val colors = ChapterTheme.colors
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(stringResource(label)) },
        singleLine = true,
        isError = isError,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, keyboardType = keyboardType),
        shape = ChapterTheme.shapes.artworkSmall,
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.accent, focusedLabelColor = colors.accentText, cursorColor = colors.accent),
        modifier = Modifier.fillMaxWidth(),
    )
}

@PreviewLightDark
@Composable
private fun EditBookPreview() {
    ChapterTheme {
        EditBookScreen(
            EditBookUiState(loaded = true, fields = EditFields("The Long Voyage", "A. Writer", "N. Reader", "Voyages", "2"), coverTitle = "The Long Voyage"),
            onBack = {}, onChange = {}, onPickFromGallery = {}, onPickFolderImage = {}, onSave = {},
        )
    }
}
