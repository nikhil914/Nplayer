package com.audio.nplayer.feature.settings.licences

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.audio.nplayer.core.designsystem.component.bottomContentPadding
import com.audio.nplayer.core.designsystem.component.CardGroup
import com.audio.nplayer.core.designsystem.component.LargeTitleScaffold
import com.audio.nplayer.core.designsystem.component.ListRow
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.feature.settings.R

/** Third-party software and assets shipped in the app, with their licences. */
internal data class Notice(val name: String, val licence: String)

internal val Notices = listOf(
    Notice("AndroidX (Compose, Navigation, Lifecycle, Room, DataStore, WorkManager, Glance, Palette)", APACHE),
    Notice("AndroidX Media3 (ExoPlayer, Session, Inspector)", APACHE),
    Notice("Kotlin, kotlinx.coroutines, kotlinx.serialization", APACHE),
    Notice("Dagger / Hilt", APACHE),
    Notice("Coil", APACHE),
    Notice("Guava (via Media3)", APACHE),
    Notice("Material Symbols (icons)", APACHE),
    Notice("Inter typeface — © The Inter Project Authors", "SIL Open Font License 1.1"),
)

private const val APACHE = "Apache License 2.0"

@Composable
internal fun LicencesRoute(onBack: () -> Unit) {
    LargeTitleScaffold(title = stringResource(R.string.settings_licences), onNavigateUp = onBack) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = bottomContentPadding())) {
            item("notices") {
                CardGroup {
                    Notices.forEach { n -> row { ListRow(title = n.name, summary = n.licence) } }
                }
            }
            item("footer") {
                Text(
                    stringResource(R.string.licences_footer),
                    style = ChapterTheme.typography.listSubtitle,
                    color = ChapterTheme.colors.onSurfaceMuted,
                    modifier = Modifier.padding(horizontal = 32.dp, vertical = 16.dp),
                )
            }
        }
    }
}
