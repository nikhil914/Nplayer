package com.audio.nplayer.feature.player

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.audio.nplayer.core.designsystem.component.PillButton
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.core.transcript.TranscriptLine
import com.audio.nplayer.core.transcript.TranscriptStatus
import com.audio.nplayer.core.transcript.TranscriptSupport
import java.util.Locale

/** What Now Playing shows in place of the cover when "Text" is on. */
data class TranscriptUi(
    val visible: Boolean = false,
    val status: TranscriptStatus? = null,
    val lines: List<TranscriptLine> = emptyList(),
)

/** The book's text, synced to playback: the current line is bright, tap a line to jump there. */
@Composable
internal fun TranscriptPanel(
    transcript: TranscriptUi,
    positionMs: Long,
    onSeek: (Long) -> Unit,
    onDownloadLanguage: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lines = transcript.lines
    val current = lines.indexOfLast { it.startMs <= positionMs }
    val listState = rememberLazyListState()
    LaunchedEffect(current) {
        if (current >= 0) listState.animateScrollToItem((current - 1).coerceAtLeast(0))
    }
    Box(modifier.fillMaxSize().testTag("transcript_panel")) {
        if (lines.isEmpty()) {
            StatusMessage(transcript.status, onDownloadLanguage, onRetry, Modifier.align(Alignment.Center))
        } else {
            LazyColumn(state = listState, contentPadding = PaddingValues(vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                itemsIndexed(lines, key = { _, line -> line.startMs }) { i, line ->
                    Text(
                        text = line.text,
                        color = if (i == current) Color.White else Color.White.copy(alpha = 0.5f),
                        fontSize = 22.sp,
                        lineHeight = 30.sp,
                        fontWeight = if (i == current) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.fillMaxWidth().clickable { onSeek(line.startMs) },
                    )
                }
                item {
                    transcript.status?.takeIf { it !is TranscriptStatus.Ahead && it !is TranscriptStatus.Working }?.let {
                        StatusMessage(it, onDownloadLanguage, onRetry, Modifier.padding(top = 16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusMessage(status: TranscriptStatus?, onDownloadLanguage: (String) -> Unit, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onRetry() }
    val askPermission = {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            onRetry()
        } else {
            permission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
    var message: String
    var action: Pair<String, () -> Unit>? = null
    when (status) {
        null, TranscriptStatus.Checking -> message = stringResource(R.string.text_checking)
        TranscriptStatus.Working, TranscriptStatus.Ahead -> message = stringResource(R.string.text_working)
        TranscriptStatus.Failed -> {
            message = stringResource(R.string.text_failed)
            action = stringResource(R.string.text_try_again) to onRetry
        }
        TranscriptStatus.NeedsPermission -> {
            message = stringResource(R.string.text_needs_permission)
            action = stringResource(R.string.text_allow) to askPermission
        }
        is TranscriptStatus.Unavailable -> when (val s = status.support) {
            TranscriptSupport.NeedsNewerAndroid -> message = stringResource(R.string.text_needs_android_13)
            TranscriptSupport.NoRecognizer -> message = stringResource(R.string.text_no_recognizer)
            is TranscriptSupport.LanguageUnsupported -> message = stringResource(R.string.text_language_unsupported, languageName(s.language))
            is TranscriptSupport.NeedsLanguagePack -> {
                message = stringResource(R.string.text_needs_language_pack, languageName(s.language))
                action = stringResource(R.string.text_download_pack) to { onDownloadLanguage(s.language) }
            }
            is TranscriptSupport.Ready -> message = stringResource(R.string.text_working)
        }
    }
    Column(modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(message, color = Color.White.copy(alpha = 0.8f), style = ChapterTheme.typography.body, textAlign = TextAlign.Center)
        action?.let { (label, onClick) ->
            Spacer(Modifier.height(12.dp))
            PillButton(label, onClick)
        }
    }
}

private fun languageName(tag: String): String = Locale.forLanguageTag(tag).let { it.getDisplayName(it) }
