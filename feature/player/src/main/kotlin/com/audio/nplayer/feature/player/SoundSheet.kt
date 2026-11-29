package com.audio.nplayer.feature.player

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import com.audio.nplayer.core.designsystem.icon.ChapterIcon
import com.audio.nplayer.core.designsystem.icon.ChapterIconImage
import com.audio.nplayer.core.designsystem.icon.ChapterIcons
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.core.model.EqualizerPreset
import com.audio.nplayer.core.model.PlaybackSettings

/** Sound actions from Now Playing. */
internal class SoundActions(
    val onSkipSilence: (Boolean) -> Unit = {},
    val onMono: (Boolean) -> Unit = {},
    val onVoiceBoost: (Int) -> Unit = {},
    val onEqualizer: (EqualizerPreset) -> Unit = {},
    val onReset: () -> Unit = {},
)

/**
 * Sound sheet (Appendix 2 §7): toggle tiles for Skip silence and Mono, one tap to any Voice boost
 * level or equalizer preset. Settings are global for now, so the header says "all books".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SoundSheet(state: PlayerUiState, actions: SoundActions, onDismiss: () -> Unit) {
    val colors = ChapterTheme.colors
    ModalBottomSheet(onDismissRequest = onDismiss, shape = ChapterTheme.shapes.sheet, containerColor = colors.sheet) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.sound_title_all), style = ChapterTheme.typography.topBarTitle, color = colors.onSurface, modifier = Modifier.weight(1f))
                TextButton(onClick = actions.onReset, enabled = state.anySoundEffect) {
                    Text(stringResource(R.string.sound_reset), style = ChapterTheme.typography.label, color = if (state.anySoundEffect) colors.accentText else colors.onSurfaceMuted)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToggleTile(ChapterIcons.Forward, stringResource(R.string.player_skip_silence), state.skipSilence, { actions.onSkipSilence(!state.skipSilence) }, Modifier.weight(1f))
                ToggleTile(ChapterIcons.Headphones, stringResource(R.string.sound_mono), state.monoAudio, { actions.onMono(!state.monoAudio) }, Modifier.weight(1f))
            }
            Text(stringResource(R.string.player_voice_boost), style = ChapterTheme.typography.label, color = colors.onSurfaceMuted)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PlaybackSettings.VOICE_BOOST_STEPS.forEach { db ->
                    SoundChip(
                        label = if (db == 0) stringResource(R.string.sound_off) else stringResource(R.string.sound_db, db),
                        selected = state.voiceBoostDb == db,
                        onClick = { actions.onVoiceBoost(db) },
                    )
                }
            }
            Text(stringResource(R.string.sound_equalizer), style = ChapterTheme.typography.label, color = colors.onSurfaceMuted)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EqualizerPreset.entries.forEach { preset ->
                    SoundChip(label = stringResource(preset.labelRes), selected = state.equalizer == preset, onClick = { actions.onEqualizer(preset) })
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

private val EqualizerPreset.labelRes: Int
    get() = when (this) {
        EqualizerPreset.OFF -> R.string.sound_off
        EqualizerPreset.VOICE_CLARITY -> R.string.eq_voice
        EqualizerPreset.BASS_CUT -> R.string.eq_less_bass
        EqualizerPreset.CAR -> R.string.eq_car
        EqualizerPreset.LESS_HISS -> R.string.eq_less_hiss
    }

/** One UI-style toggle tile: 72 dp, 26 dp corners; on = accent container, off = card. */
@Composable
private fun ToggleTile(icon: ChapterIcon, label: String, checked: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = ChapterTheme.colors
    val content = if (checked) colors.onAccentContainer else colors.onSurface
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(26.dp),
        color = if (checked) colors.accentContainer else colors.card,
        contentColor = content,
        modifier = modifier.heightIn(min = 72.dp).semantics {
            role = Role.Switch
            toggleableState = ToggleableState(checked)
        },
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            ChapterIconImage(icon, contentDescription = null, tint = content, modifier = Modifier.size(24.dp))
            Column(Modifier.padding(start = 12.dp)) {
                Text(label, style = ChapterTheme.typography.label, color = content, maxLines = 2)
                Text(
                    stringResource(if (checked) R.string.sound_on else R.string.sound_off),
                    style = ChapterTheme.typography.caption,
                    color = if (checked) colors.onAccentContainer else colors.onSurfaceMuted,
                )
            }
        }
    }
}

@Composable
private fun SoundChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = ChapterTheme.colors
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = ChapterTheme.typography.label) },
        shape = ChapterTheme.shapes.pill,
        modifier = Modifier.heightIn(min = 40.dp),
        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = colors.accentContainer, selectedLabelColor = colors.onAccentContainer),
    )
}
