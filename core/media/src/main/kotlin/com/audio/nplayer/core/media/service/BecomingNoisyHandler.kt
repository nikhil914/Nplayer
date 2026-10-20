package com.audio.nplayer.core.media.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import androidx.core.content.ContextCompat
import androidx.media3.common.Player

/**
 * Pauses when headphones are unplugged or a Bluetooth audio device disconnects
 * (the system sends ACTION_AUDIO_BECOMING_NOISY for both). Registered only while playing.
 */
class BecomingNoisyHandler(
    private val context: Context,
    private val player: Player,
) : BroadcastReceiver(), Player.Listener {

    private var registered = false

    init {
        player.addListener(this)
        onIsPlayingChanged(player.isPlaying)
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) player.pause()
    }

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        if (isPlaying && !registered) {
            ContextCompat.registerReceiver(
                context, this, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY), ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            registered = true
        } else if (!isPlaying && registered) {
            unregister()
        }
    }

    fun release() {
        player.removeListener(this)
        unregister()
    }

    private fun unregister() {
        if (registered) runCatching { context.unregisterReceiver(this) }
        registered = false
    }
}
