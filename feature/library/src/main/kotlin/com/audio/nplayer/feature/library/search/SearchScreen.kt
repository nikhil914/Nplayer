package com.audio.nplayer.feature.library.search

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.audio.nplayer.core.designsystem.component.EmptyState
import com.audio.nplayer.core.designsystem.icon.ChapterIconImage
import com.audio.nplayer.core.designsystem.icon.ChapterIcons
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.feature.library.R
import com.audio.nplayer.core.designsystem.R as DesignR

/** M1 shell: query field + empty state. Results (books/authors/narrators/series/chapters) in M6. */
@Composable
internal fun SearchRoute(onBack: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    SearchScreen(query = query, onQueryChange = { query = it }, onBack = onBack)
}

@Composable
internal fun SearchScreen(query: String, onQueryChange: (String) -> Unit, onBack: () -> Unit) {
    val colors = ChapterTheme.colors
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)) {
            IconButton(onClick = onBack) {
                ChapterIconImage(ChapterIcons.ArrowBack, contentDescription = stringResource(DesignR.string.cd_back))
            }
            TextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.weight(1f).padding(end = 12.dp).focusRequester(focusRequester),
                placeholder = { Text(stringResource(R.string.search_hint), color = colors.onSurfaceMuted, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                singleLine = true,
                shape = ChapterTheme.shapes.pill,
                textStyle = ChapterTheme.typography.body,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                leadingIcon = { ChapterIconImage(ChapterIcons.Search, contentDescription = null, tint = colors.onSurfaceMuted) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            ChapterIconImage(ChapterIcons.Close, contentDescription = stringResource(R.string.search_clear))
                        }
                    }
                },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = colors.card,
                    unfocusedContainerColor = colors.card,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    cursorColor = colors.accent,
                ),
            )
        }
        EmptyState(
            icon = ChapterIcons.Search,
            title = stringResource(R.string.search_empty),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@PreviewLightDark
@Composable
private fun SearchPreview() {
    ChapterTheme { SearchScreen("", {}, {}) }
}
