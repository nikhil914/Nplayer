package com.audio.nplayer.core.media.service

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import com.audio.nplayer.core.media.SleepTimerSession
import com.audio.nplayer.core.media.SleepTimerStatus
import com.audio.nplayer.core.media.logic.ShakeRule
import com.audio.nplayer.core.media.logic.SleepTimer
import com.audio.nplayer.core.model.SleepSettings

/**
 * Runs the [SleepTimer] inside the playback service: applies fade and pause to the player,
 * publishes the state to controllers via session extras, and listens for shakes only while a
 * timer is running (or just fired) and the setting is on — no sensor use otherwise.
 */
@OptIn(UnstableApi::class)
internal class SleepTimerController(
    context: Context,
    private val player: ChapterAwarePlayer,
    private val session: () -> MediaSession?,
) : SensorEventListener {

    private val timer = SleepTimer(SystemClock::elapsedRealtime)
    private val shakeRule = ShakeRule()
    private val sensors = context.getSystemService(SensorManager::class.java)
    private val accelerometer: Sensor? = sensors?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private var listening = false
    private var graceUntil = 0L

    var settings = SleepSettings()
        set(value) {
            field = value
            updateShakeListener()
        }

    val isActive: Boolean get() = timer.isActive

    /** "End of chapter" must see the real chapter end, so intro/outro skipping waits for it. */
    val waitsForChapterEnd: Boolean get() = timer.state(running = false) == com.audio.nplayer.core.model.SleepTimerState.EndOfChapter

    /** Auto sleep timer (night window): same as the user picking [minutes]. */
    fun startMinutes(minutes: Int) = onCommand(SleepTimerSession.SET_MINUTES, Bundle().apply { putInt(SleepTimerSession.ARG_MINUTES, minutes) })

    fun onCommand(action: String, args: Bundle) {
        when (action) {
            SleepTimerSession.SET_MINUTES -> args.getInt(SleepTimerSession.ARG_MINUTES).takeIf { it > 0 }?.let(timer::startMinutes)
            SleepTimerSession.SET_END_OF_CHAPTER -> timer.startEndOfChapter(player.currentChapterEndMs())
            SleepTimerSession.CANCEL -> timer.cancel()
            SleepTimerSession.EXTEND -> extend()
        }
        if (action != SleepTimerSession.CANCEL) timer.onPlayingChanged(player.isPlaying)
        player.volume = 1f
        changed()
    }

    fun onIsPlayingChanged(isPlaying: Boolean) {
        timer.onPlayingChanged(isPlaying)
        if (timer.isActive) publish()
    }

    /** The user seeked: "end of chapter" follows to the chapter they moved to. */
    fun onSeek() = timer.rearmChapter(player.currentChapterEndMs())

    fun onPlaybackEnded() {
        if (!timer.isActive) return
        timer.onPlaybackEnded()
        fired()
    }

    /** Called from the service ticker while playing. */
    fun tick() {
        if (!timer.isActive) return
        val decision = timer.tick(player.globalPosition(), player.playbackParameters.speed, settings.fadeOut)
        if (decision.pause) {
            player.pause()
            decision.seekToGlobalMs?.let(player::seekToGlobal)
            player.volume = 1f
            fired()
        } else if (player.volume != decision.volume) {
            player.volume = decision.volume
        }
    }

    fun release() {
        SleepTimerStatus.update(com.audio.nplayer.core.model.SleepTimerState.Off)
        stopListening()
        player.volume = 1f
    }

    private fun extend() {
        val resume = timer.extend()
        player.volume = 1f
        if (resume) player.play()
    }

    private fun fired() {
        graceUntil = SystemClock.elapsedRealtime() + SleepTimer.GRACE_MS
        changed()
    }

    private fun changed() {
        publish()
        updateShakeListener()
    }

    private fun publish() {
        val state = timer.state(running = player.isPlaying)
        SleepTimerStatus.update(state)
        session()?.setSessionExtras(SleepTimerSession.toBundle(state))
    }

    private fun updateShakeListener() {
        val wanted = settings.shakeToExtend && (timer.isActive || SystemClock.elapsedRealtime() < graceUntil)
        if (wanted && !listening) {
            accelerometer?.let { listening = sensors.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) }
        } else if (!wanted && listening) {
            stopListening()
        }
    }

    private fun stopListening() {
        if (listening) sensors?.unregisterListener(this)
        listening = false
    }

    override fun onSensorChanged(event: SensorEvent) {
        val now = SystemClock.elapsedRealtime()
        if (!timer.isActive && now >= graceUntil) {
            stopListening()
            return
        }
        if (shakeRule.onSample(event.values[0], event.values[1], event.values[2], now)) {
            extend()
            changed()
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
