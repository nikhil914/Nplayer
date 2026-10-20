package com.audio.nplayer.playback

import android.content.ComponentName
import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.audio.nplayer.core.database.ChapterDatabase
import com.audio.nplayer.core.media.MediaIds
import com.audio.nplayer.core.media.service.PlaybackService
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import javax.inject.Inject
import kotlin.math.abs

/** Drives PlaybackService through a real MediaController, exactly like the system UI or a headset would. */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class PlaybackServiceTest {

    @get:Rule val hilt = HiltAndroidRule(this)

    @Inject lateinit var db: ChapterDatabase

    private val context: Context = ApplicationProvider.getApplicationContext()
    private var controller: MediaController? = null
    private var bookId = 0L

    @Before fun setUp() = runBlocking {
        hilt.inject()
        bookId = insertTwoFileBook(context, db)
    }

    @After fun tearDown() = runBlocking { release() }

    private suspend fun connect(): MediaController = withContext(Dispatchers.Main) {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        MediaController.Builder(context, token).buildAsync().get().also { controller = it }
    }

    private suspend fun release() = withContext(Dispatchers.Main) {
        controller?.release()
        controller = null
    }

    private suspend fun <T> onMain(block: MediaController.() -> T): T = withContext(Dispatchers.Main) { controller!!.block() }

    private suspend fun startBook(c: MediaController) = withContext(Dispatchers.Main) {
        c.setMediaItem(MediaItem.Builder().setMediaId(MediaIds.book(bookId)).build())
        c.prepare()
        c.play()
    }

    @Test
    fun servicePlaysABookAcrossItsFiles() = runBlocking {
        val c = connect()
        startBook(c)
        waitUntil(message = "playing") { onMain { isPlaying } }
        assertEquals(2, onMain { mediaItemCount })
        assertEquals("Fixture Book", onMain { mediaMetadata.albumTitle?.toString() })
        // Gapless queue: seeking into file 2 keeps playing.
        onMain { seekTo(1, 1_000) }
        waitUntil(message = "second file") { onMain { currentMediaItemIndex == 1 && isPlaying } }
    }

    @Test
    fun mediaControllerCommandsFromATestClient() = runBlocking {
        val c = connect()
        startBook(c)
        waitUntil(message = "playing") { onMain { isPlaying } }

        onMain { pause() }
        waitUntil(message = "paused") { onMain { !isPlaying } }

        onMain { seekTo(0, 7_000) }
        waitUntil(message = "seek") { onMain { abs(currentPosition - 7_000) < 500 } }

        onMain { seekForward() } // +30 s crosses into file 2 (files are 20 s)
        waitUntil(message = "seek forward") { onMain { currentMediaItemIndex == 1 } }

        onMain { seekTo(1, 1_500); seekToPrevious() } // < 3 s into a chapter → previous chapter
        waitUntil(message = "previous chapter") { onMain { currentMediaItemIndex == 0 } }

        onMain { seekTo(1, 8_000); seekToPrevious() } // > 3 s in → restart the chapter
        waitUntil(message = "restart chapter") { onMain { currentMediaItemIndex == 1 && currentPosition < 1_000 } }

        onMain { play() }
        waitUntil(message = "playing again") { onMain { isPlaying } }
    }

    @Test
    fun positionIsSavedAndRestoredAfterTheServiceGoesAway() = runBlocking {
        val c = connect()
        startBook(c)
        waitUntil(message = "playing") { onMain { isPlaying } }
        onMain { seekTo(1, 6_000) }
        waitUntil(message = "seeked") { onMain { currentMediaItemIndex == 1 } }
        onMain { pause() }

        // Saved on pause → global = 20 s (file 1) + 6 s.
        waitUntil(message = "position saved") {
            db.playbackPositionDao().get(bookId)?.let { abs(it.globalPositionMs - 26_000) < 1_000 } == true
        }
        val book = db.bookDao().getById(bookId)
        assertNotNull(book?.lastPlayedAt)
        assertEquals("IN_PROGRESS", book?.status)

        // Tear everything down (no controllers left → the paused service stops), then come back.
        release()
        context.stopService(android.content.Intent(context, PlaybackService::class.java))
        Thread.sleep(500)

        val again = connect()
        startBook(again)
        waitUntil(message = "restored") { onMain { playbackState != Player.STATE_IDLE && currentMediaItemIndex == 1 } }
        val restored = onMain { currentPosition }
        assertTrue("restored at $restored, expected 6000 ± 1000", abs(restored - 6_000) <= 1_000)
    }

    @Test
    fun pausingFromTheControllerIsReflectedImmediately() = runBlocking {
        val c = connect()
        startBook(c)
        waitUntil(message = "playing") { onMain { isPlaying } }
        onMain { pause() }
        waitUntil(message = "paused") { onMain { !playWhenReady } }
        assertFalse(onMain { isPlaying })
    }
}
