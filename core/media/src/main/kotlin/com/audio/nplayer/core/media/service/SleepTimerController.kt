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
import com.audio.nplayer.core.media.logic.DozeTracker
import com.audio.nplayer.core.media.logic.ShakeRule
import com.audio.nplayer.core.media.logic.SleepTimer
import com.audio.nplayer.core.model.SleepSettings
import com.audio.nplayer.core.model.SleepStop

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
    /** The timer paused a book; kept for "Find my place". */
    private val onStopped: (SleepStop) -> Unit,
    /** The listener was awake after all and playback resumed. */
    private val onStopUndone: (bookId: Long) -> Unit,
    /** A timer was started, ended or cancelled. */
    private val onActiveChanged: () -> Unit,
) : SensorEventListener {

    private val timer = SleepTimer(SystemClock::elapsedRealtime)
    private val shakeRule = ShakeRule()
    private val sensors = context.getSystemService(SensorManager::class.java)
    private val accelerometer: Sensor? = sensors?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private var listening = false
    private var graceUntil = 0L
    private val doze = DozeTracker()
    private var wasActive = false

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
            SleepTimerSession.ADD_MINUTES ->
                resumeIf(timer.addMinutes(args.getInt(SleepTimerSession.ARG_MINUTES).takeIf { it > 0 } ?: SleepTimerSession.STILL_LISTENING_MINUTES))
        }
        when (action) {
            SleepTimerSession.SET_MINUTES, SleepTimerSession.SET_END_OF_CHAPTER -> withPosition(doze::onTimerStarted)
            SleepTimerSession.CANCEL -> doze.clear()
        }
        if (action != SleepTimerSession.CANCEL) timer.onPlayingChanged(player.isPlaying)
        player.volume = 1f
        changed()
    }

    fun onIsPlayingChanged(isPlaying: Boolean) {
        timer.onPlayingChanged(isPlaying)
        if (timer.isActive) publish()
    }

    /** Play or pause was pressed. */
    fun onTouch() = withPosition(doze::onTouch)

    /** The position jumped: "end of chapter" follows to the chapter playback moved to. */
    fun onSeek() = timer.rearmChapter(player.currentChapterEndMs())

    /** The listener (not the app itself) moved from one place to another. */
    fun onUserSeek(bookId: Long, fromMs: Long, toMs: Long) = doze.onSeek(bookId, fromMs, toMs)

    fun onPlaybackEnded() {
        if (!timer.isActive) return
        timer.onPlaybackEnded()
        doze.clear() // the book ended by itself; there is no place to find
        fired()
    }

    /** Called from the service ticker while playing. */
    fun tick() {
        if (!timer.isActive) return
        val decision = timer.tick(player.globalPosition(), player.playbackParameters.speed, settings.fadeOut)
        if (decision.pause) {
            withPosition { bookId, position -> doze.onTimerFired(bookId, position, System.currentTimeMillis())?.let(onStopped) }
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
        resumeIf(timer.extend())
    }

    /** [resume]: the timer had just fired and the listener is still awake. */
    private fun resumeIf(resume: Boolean) {
        player.volume = 1f
        if (resume) {
            withPosition { bookId, position ->
                onStopUndone(bookId)
                doze.onTimerStarted(bookId, position)
            }
            player.play()
        } else {
            onTouch()
        }
    }

    private fun withPosition(block: (bookId: Long, positionMs: Long) -> Unit) {
        player.currentBookId()?.let { block(it, player.globalPosition()) }
    }

    private fun fired() {
        graceUntil = SystemClock.elapsedRealtime() + SleepTimer.GRACE_MS
        changed()
    }

    private fun changed() {
        publish()
        updateShakeListener()
        if (timer.isActive != wasActive) {
            wasActive = timer.isActive
            onActiveChanged()
        }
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
