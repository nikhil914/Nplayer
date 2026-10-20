package com.audio.nplayer.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.datastore.preferences.core.Preferences
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.currentState
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.audio.nplayer.core.media.PlaybackSnapshot
import com.audio.nplayer.core.designsystem.R as DesignR

class NowPlayingWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NowPlayingWidget()
}

/**
 * Home-screen widget: cover, title, chapter, progress and play/pause with skip back/forward.
 * Small (≈2×1/2×2): cover with a play button. Wide (≥ 250 dp): the full row.
 * Uses the system widget colours (dynamic on Android 12+).
 */
class NowPlayingWidget : GlanceAppWidget() {

    override val sizeMode = SizeMode.Responsive(setOf(SMALL, WIDE))
    override val stateDefinition = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        // The cover is decoded once per update; text/progress come from the live widget state.
        val stored = WidgetState.read(getAppWidgetState(context, PreferencesGlanceStateDefinition, id))
        val cover = stored?.coverUri?.let { loadCover(context, it) }
        provideContent {
            val state = WidgetState.read(currentState<Preferences>())
            GlanceTheme { WidgetContent(state, cover.takeIf { state?.coverUri == stored?.coverUri }) }
        }
    }

    companion object {
        val SMALL = DpSize(110.dp, 50.dp)
        val WIDE = DpSize(250.dp, 50.dp)
        private const val COVER_PX = 256

        /** Downsampled cover; null if it can't be read (falls back to initials). */
        fun loadCover(context: Context, uri: String): Bitmap? = runCatching {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri.toUri())?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= COVER_PX && bounds.outHeight / (sample * 2) >= COVER_PX) sample *= 2
            resolver.openInputStream(uri.toUri())?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
        }.getOrNull()
    }
}

@Composable
private fun WidgetContent(state: PlaybackSnapshot?, cover: Bitmap?) {
    val context = LocalContext.current
    val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
        ?: Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(context.packageName)
    val open: Action = actionStartActivity(launch)
    val wide = LocalSize.current.width >= NowPlayingWidget.WIDE.width
    Row(
        GlanceModifier.fillMaxSize().background(GlanceTheme.colors.widgetBackground).cornerRadius(24.dp).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cover(state, cover, GlanceModifier.size(if (wide) 56.dp else 48.dp).clickable(open))
        if (wide) {
            Spacer(GlanceModifier.width(10.dp))
            Column(GlanceModifier.defaultWeight().clickable(open)) {
                Text(
                    state?.bookTitle ?: context.getString(R.string.widget_nothing_playing),
                    maxLines = 1,
                    style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium),
                )
                Text(
                    state?.chapterTitle ?: state?.author ?: context.getString(R.string.widget_tap_to_resume),
                    maxLines = 1,
                    style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp),
                )
                if (state != null) {
                    Spacer(GlanceModifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = state.progress,
                        modifier = GlanceModifier.fillMaxWidth().height(3.dp),
                        color = GlanceTheme.colors.primary,
                        backgroundColor = GlanceTheme.colors.surfaceVariant,
                    )
                }
            }
            Spacer(GlanceModifier.width(4.dp))
            val back = state?.skipBackSeconds ?: WidgetState.DEFAULT_SKIP_S
            ControlButton(back.skipBackIcon(), context.getString(R.string.widget_back, back), actionRunCallback<SkipBackAction>())
        } else {
            Spacer(GlanceModifier.defaultWeight())
        }
        PlayButton(state?.isPlaying == true)
        if (wide) {
            val forward = state?.skipForwardSeconds ?: WidgetState.DEFAULT_SKIP_S
            ControlButton(forward.skipForwardIcon(), context.getString(R.string.widget_forward, forward), actionRunCallback<SkipForwardAction>())
        }
    }
}

@Composable
private fun Cover(state: PlaybackSnapshot?, cover: Bitmap?, modifier: GlanceModifier) {
    if (cover != null) {
        Image(ImageProvider(cover), contentDescription = null, contentScale = ContentScale.Crop, modifier = modifier.cornerRadius(12.dp))
        return
    }
    Box(modifier.background(GlanceTheme.colors.primaryContainer).cornerRadius(12.dp), contentAlignment = Alignment.Center) {
        Text(
            state?.bookTitle?.initials() ?: "",
            style = TextStyle(color = GlanceTheme.colors.onPrimaryContainer, fontSize = 18.sp, fontWeight = FontWeight.Bold),
        )
    }
}

@Composable
private fun PlayButton(isPlaying: Boolean) {
    val context = LocalContext.current
    val label = context.getString(if (isPlaying) R.string.widget_pause else R.string.widget_play)
    Box(
        GlanceModifier.size(48.dp).background(GlanceTheme.colors.primary).cornerRadius(24.dp)
            .clickable(actionRunCallback<PlayPauseAction>()).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            ImageProvider(if (isPlaying) DesignR.drawable.ic_pause_filled else DesignR.drawable.ic_play_arrow_filled),
            contentDescription = null,
            colorFilter = ColorFilter.tint(GlanceTheme.colors.onPrimary),
            modifier = GlanceModifier.size(26.dp),
        )
    }
}

@Composable
private fun ControlButton(icon: Int, label: String, action: Action) {
    Box(
        GlanceModifier.size(40.dp).cornerRadius(20.dp).clickable(action).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Image(ImageProvider(icon), contentDescription = null, colorFilter = ColorFilter.tint(GlanceTheme.colors.onSurface), modifier = GlanceModifier.size(24.dp))
    }
}

private fun Int.skipBackIcon(): Int = when (this) {
    10 -> DesignR.drawable.ic_replay_10
    30 -> DesignR.drawable.ic_replay_30
    else -> DesignR.drawable.ic_replay
}

private fun Int.skipForwardIcon(): Int = when (this) {
    10 -> DesignR.drawable.ic_forward_10
    30 -> DesignR.drawable.ic_forward_30
    else -> DesignR.drawable.ic_forward_media
}

internal fun String.initials(): String =
    split(' ', '-', '_').filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }
