package com.audio.nplayer.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import com.audio.nplayer.core.media.NowPlayingSink
import com.audio.nplayer.core.media.PlaybackSnapshot
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Inject
import javax.inject.Singleton

/** Mirrors playback into every placed widget. Does nothing (no work) when none is placed. */
@Singleton
internal class WidgetSink @Inject constructor(@ApplicationContext private val context: Context) : NowPlayingSink {
    private var last: PlaybackSnapshot? = null

    override suspend fun onPlayback(snapshot: PlaybackSnapshot?) {
        if (snapshot == last && snapshot != null) return
        last = snapshot
        val ids = GlanceAppWidgetManager(context).getGlanceIds(NowPlayingWidget::class.java)
        if (ids.isEmpty()) return
        val widget = NowPlayingWidget()
        ids.forEach { id ->
            updateAppWidgetState(context, PreferencesGlanceStateDefinition, id) { prefs ->
                prefs.toMutablePreferences().apply { WidgetState.write(this, snapshot) }
            }
            widget.update(context, id)
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
internal abstract class WidgetModule {
    @Binds
    @IntoSet
    abstract fun bindSink(sink: WidgetSink): NowPlayingSink
}
