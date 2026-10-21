package com.audio.nplayer.widget

import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.media3.session.SessionCommand
import com.audio.nplayer.core.datastore.SettingsRepository
import com.audio.nplayer.core.media.SleepTimerSession
import com.audio.nplayer.core.media.SleepTimerStatus
import com.audio.nplayer.core.model.SleepTimerState
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Quick Settings tile: tap to start the default sleep timer, tap again to cancel it.
 * Drawing the tile only reads [SleepTimerStatus]; the playback service is contacted on tap.
 */
@AndroidEntryPoint
class SleepTimerTileService : TileService() {

    @Inject lateinit var settings: SettingsRepository

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var watching: Job? = null

    override fun onStartListening() {
        super.onStartListening()
        watching?.cancel()
        watching = scope.launch { SleepTimerStatus.state.collect(::render) }
    }

    override fun onStopListening() {
        watching?.cancel()
        watching = null
        super.onStopListening()
    }

    override fun onClick() {
        super.onClick()
        val running = SleepTimerStatus.state.value != SleepTimerState.Off
        scope.launch {
            val minutes = settings.sleepSettings.first().defaultMinutes
            WidgetPlayback.withController(this@SleepTimerTileService) { c ->
                if (running) {
                    c.sendCustomCommand(SessionCommand(SleepTimerSession.CANCEL, Bundle.EMPTY), Bundle.EMPTY)
                } else {
                    c.sendCustomCommand(
                        SessionCommand(SleepTimerSession.SET_MINUTES, Bundle.EMPTY),
                        Bundle().apply { putInt(SleepTimerSession.ARG_MINUTES, minutes) },
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun render(state: SleepTimerState) {
        val tile = qsTile ?: return
        tile.state = if (state == SleepTimerState.Off) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
        tile.label = getString(R.string.tile_sleep_timer)
        tile.icon = Icon.createWithResource(this, com.audio.nplayer.core.designsystem.R.drawable.ic_bedtime)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) tile.subtitle = subtitle(state)
        tile.updateTile()
    }

    private fun subtitle(state: SleepTimerState): String = when (state) {
        SleepTimerState.Off -> getString(R.string.tile_sleep_off)
        SleepTimerState.EndOfChapter -> getString(R.string.tile_sleep_end_of_chapter)
        is SleepTimerState.Countdown -> {
            val minutes = ((state.remainingAt(android.os.SystemClock.elapsedRealtime()) + 59_999) / 60_000).toInt()
            resources.getQuantityString(R.plurals.tile_sleep_minutes_left, minutes, minutes)
        }
    }
}
