package com.audio.nplayer.feature.settings.servers

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.audio.nplayer.core.designsystem.component.LargeTitleScaffold
import com.audio.nplayer.core.designsystem.component.bottomContentPadding
import com.audio.nplayer.feature.settings.R

/** Pushed "Home servers" screen; [add] opens the sign-in dialog straight away (Add books → Connect a home server). */
@Composable
internal fun HomeServersRoute(add: Boolean, onBack: () -> Unit) {
    LargeTitleScaffold(title = stringResource(R.string.settings_section_servers), onNavigateUp = onBack) { padding ->
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = padding.calculateTopPadding() + 8.dp, bottom = bottomContentPadding()),
        ) {
            item("servers") { ServersGroup(startAdding = add) }
        }
    }
}
