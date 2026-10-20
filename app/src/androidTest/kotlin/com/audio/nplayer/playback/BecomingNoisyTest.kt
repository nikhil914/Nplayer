package com.audio.nplayer.playback

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.audio.nplayer.core.media.service.BecomingNoisyHandler
import com.audio.nplayer.core.media.service.PlayerFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * ACTION_AUDIO_BECOMING_NOISY is a protected broadcast apps cannot send, so the test delivers
 * it straight to the handler the service uses, wired to the same player configuration.
 */
@RunWith(AndroidJUnit4::class)
class BecomingNoisyTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun pausesWhenAudioBecomesNoisy() = runBlocking {
        val wav = writeWav(File(context.cacheDir, "noisy.wav"), seconds = 10)
        lateinit var player: ExoPlayer
        lateinit var handler: BecomingNoisyHandler
        withContext(Dispatchers.Main) {
            player = PlayerFactory.create(context)
            handler = BecomingNoisyHandler(context, player)
            player.setMediaItem(MediaItem.fromUri(wav.toURI().toString()))
            player.prepare()
            player.play()
        }
        waitUntil(message = "playing") { withContext(Dispatchers.Main) { player.isPlaying } }

        withContext(Dispatchers.Main) {
            handler.onReceive(context, Intent(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
        }
        waitUntil(message = "paused") { withContext(Dispatchers.Main) { !player.playWhenReady } }

        withContext(Dispatchers.Main) {
            // Other broadcasts are ignored.
            player.play()
            handler.onReceive(context, Intent(Intent.ACTION_SCREEN_OFF))
            assertTrue(player.playWhenReady)
            handler.release()
            player.release()
        }
        assertFalse(wav.length() == 0L)
    }
}
