package com.audio.nplayer.playback

import android.content.ComponentName
import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import android.os.Bundle
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.audio.nplayer.core.database.ChapterDatabase
import com.audio.nplayer.core.media.MediaIds
import com.audio.nplayer.core.media.service.PlaybackService
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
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
import org.junit.rules.Timeout
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import kotlin.math.abs

/** Drives PlaybackService through a real MediaController, exactly like the system UI or a headset would. */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class PlaybackServiceTest {

    @get:Rule(order = 0) val hilt = HiltAndroidRule(this)
    @get:Rule(order = 1) val timeout: Timeout = Timeout.seconds(90)

    @Inject lateinit var db: ChapterDatabase
    @Inject lateinit var settings: com.audio.nplayer.core.datastore.SettingsRepository

    private val context: Context = ApplicationProvider.getApplicationContext()
    private var controller: MediaController? = null
    private var bookId = 0L

    @Before fun setUp() = runBlocking {
        hilt.inject()
        withContext(Dispatchers.IO) { TestDatabaseModule.reset(db) }
        // A service left over from an earlier test may still hold the previous book; start clean.
        connect().let { c -> withContext(Dispatchers.Main) { c.stop(); c.clearMediaItems() } }
        release()
        bookId = insertTwoFileBook(context, db)
    }

    @After fun tearDown() = runBlocking { release() }

    // Build on the main thread, but wait for the connection off it: the controller connects
    // via the main looper, so blocking main on get() would deadlock.
    private suspend fun connect(): MediaController {
        val future = withContext(Dispatchers.Main) {
            MediaController.Builder(context, SessionToken(context, ComponentName(context, PlaybackService::class.java))).buildAsync()
        }
        return withContext(Dispatchers.IO) { future.get(15, TimeUnit.SECONDS) }.also { controller = it }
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
    fun notificationBookmarkButtonAddsABookmark() = runBlocking {
        val c = connect()
        startBook(c)
        waitUntil(message = "playing") { onMain { isPlaying } }
        onMain { seekTo(1, 4_000) }
        waitUntil(message = "seek") { onMain { currentMediaItemIndex == 1 } }
        onMain { sendCustomCommand(SessionCommand("com.audio.nplayer.ADD_BOOKMARK", Bundle.EMPTY), Bundle.EMPTY) }
        waitUntil(message = "bookmark stored") { withContext(Dispatchers.IO) { db.bookmarkDao().getAll().isNotEmpty() } }
        val bookmark = withContext(Dispatchers.IO) { db.bookmarkDao().getAll().single() }
        assertEquals(bookId, bookmark.bookId)
        assertTrue("global ${bookmark.globalPositionMs}", bookmark.globalPositionMs >= 24_000) // file 1 is 20 s
    }

    @Test
    fun autoSleepTimerStartsWithNightPlayback() = runBlocking {
        // A 24-hour window (from == until) makes "now" always night.
        settings.updateAutomation { it.copy(autoSleep = true, autoSleepFromMinute = 0, autoSleepUntilMinute = 0) }
        try {
            val c = connect()
            startBook(c)
            waitUntil(message = "playing") { onMain { isPlaying } }
            waitUntil(message = "timer running") {
                onMain { com.audio.nplayer.core.media.SleepTimerSession.fromBundle(sessionExtras) is com.audio.nplayer.core.model.SleepTimerState.Countdown }
            }
        } finally {
            onMain { sendCustomCommand(SessionCommand(com.audio.nplayer.core.media.SleepTimerSession.CANCEL, Bundle.EMPTY), Bundle.EMPTY) }
            settings.updateAutomation { it.copy(autoSleep = false) }
        }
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
    fun nextAndPreviousActOnChapters() = runBlocking {
        val c = connect()
        startBook(c)
        waitUntil(message = "playing") { onMain { isPlaying } }
        onMain { seekToNext() }
        waitUntil(message = "next chapter") { onMain { currentMediaItemIndex == 1 && currentPosition < 1_500 } }
        // Session metadata carries the current chapter.
        waitUntil(message = "chapter metadata") { onMain { mediaMetadata.title?.toString() == "Part 2" && mediaMetadata.trackNumber == 2 } }
        onMain { seekToPrevious() } // < 3 s in → previous chapter
        waitUntil(message = "previous chapter") { onMain { currentMediaItemIndex == 0 } }
    }

    @Test
    fun startsAtARequestedPositionInsteadOfTheSavedOne() = runBlocking {
        val c = connect()
        withContext(Dispatchers.Main) {
            val extras = android.os.Bundle().apply { putLong(com.audio.nplayer.core.media.MediaExtras.START_GLOBAL_MS, 25_000) }
            c.setMediaItem(
                MediaItem.Builder().setMediaId(MediaIds.book(bookId))
                    .setRequestMetadata(MediaItem.RequestMetadata.Builder().setExtras(extras).build()).build(),
            )
            c.prepare()
        }
        waitUntil(message = "loaded") { onMain { playbackState == Player.STATE_READY } }
        assertEquals(1, onMain { currentMediaItemIndex })
        assertTrue(abs(onMain { currentPosition } - 5_000) < 1_000)
    }

    @Test
    fun reachingTheEndMarksTheBookFinishedAndStops() = runBlocking {
        val c = connect()
        startBook(c)
        waitUntil(message = "playing") { onMain { isPlaying } }
        onMain { seekTo(1, 17_000) } // last 3 s of the last file
        waitUntil(timeoutMs = 20_000, message = "finished") { db.bookDao().getById(bookId)?.status == "FINISHED" }
        waitUntil(timeoutMs = 20_000, message = "ended") { onMain { playbackState == Player.STATE_ENDED } }
        assertEquals(2, onMain { mediaItemCount }) // still the same book: nothing else was auto-played
    }

    @Test
    fun speedIsAppliedWithNaturalPitch() = runBlocking {
        val c = connect()
        startBook(c)
        waitUntil(message = "playing") { onMain { isPlaying } }
        onMain { setPlaybackSpeed(1.5f) }
        waitUntil(message = "speed") { onMain { playbackParameters.speed == 1.5f } }
        assertEquals(1.0f, onMain { playbackParameters.pitch })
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

    @Test
    fun sleepTimerEndOfChapterPausesAtTheChapterBoundary() = runBlocking {
        val c = connect()
        startBook(c)
        waitUntil(message = "playing") { onMain { isPlaying } }
        onMain { seekTo(0, 16_000) } // 4 s before the end of file/chapter 1
        waitUntil(message = "seeked") { onMain { currentPosition in 16_000..18_000 } }
        onMain { sendCustomCommand(SessionCommand(SLEEP_END_OF_CHAPTER, Bundle.EMPTY), Bundle.EMPTY) }
        waitUntil(message = "timer published") { onMain { sessionExtras.getString("sleep_kind") == "end_of_chapter" } }

        waitUntil(timeoutMs = 15_000, message = "paused by the timer") { onMain { !playWhenReady } }
        // Parked on the boundary: resuming starts chapter 2 from its beginning.
        assertEquals(1, onMain { currentMediaItemIndex })
        assertTrue(onMain { currentPosition } < 1_000)
        waitUntil(message = "timer off") { onMain { sessionExtras.getString("sleep_kind") == null } }
        waitUntil(message = "place kept") { db.sleepStopDao().get(bookId) != null }
        assertTrue(db.sleepStopDao().get(bookId)!!.lastTouchMs in 16_000..19_000)

        // Awake after all: "+10 min" right after the stop resumes and forgets the place.
        onMain { sendCustomCommand(SessionCommand(SLEEP_ADD, Bundle.EMPTY), Bundle.EMPTY) }
        waitUntil(message = "resumed") { onMain { isPlaying && sessionExtras.getString("sleep_kind") == "countdown" } }
        assertEquals(600_000L, onMain { sessionExtras.getLong("sleep_total_ms") })
        waitUntil(message = "place forgotten") { db.sleepStopDao().get(bookId) == null }
    }

    @Test
    fun sleepTimerMinutesIsPublishedAndCanBeCancelled() = runBlocking {
        val c = connect()
        startBook(c)
        waitUntil(message = "playing") { onMain { isPlaying } }
        onMain { sendCustomCommand(SessionCommand(SLEEP_MINUTES, Bundle.EMPTY), Bundle().apply { putInt("minutes", 10) }) }
        waitUntil(message = "countdown") { onMain { sessionExtras.getString("sleep_kind") == "countdown" } }
        assertEquals(600_000L, onMain { sessionExtras.getLong("sleep_total_ms") })
        assertTrue(onMain { sessionExtras.getBoolean("sleep_running") })

        onMain { sendCustomCommand(SessionCommand(SLEEP_CANCEL, Bundle.EMPTY), Bundle.EMPTY) }
        waitUntil(message = "cancelled") { onMain { sessionExtras.getString("sleep_kind") == null } }
        assertTrue(onMain { isPlaying })
    }

    @Test
    fun missingFileStopsCleanlyMarksTheBookAndRecoversWhenItReturns() = runBlocking {
        val first = java.io.File(context.filesDir, "fixture-book/01.wav")
        assertTrue(first.delete())
        val c = connect()
        startBook(c)
        waitUntil(message = "player error") { onMain { playerError != null } }
        assertEquals(androidx.media3.common.PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND, onMain { playerError!!.errorCode })
        waitUntil(message = "marked missing") { db.bookDao().getById(bookId)?.isMissing == true }

        // The file comes back (SD card re-inserted, folder restored): Play retries and recovers.
        writeWav(first, 20, 440.0)
        onMain { prepare(); play() }
        waitUntil(timeoutMs = 15_000, message = "playing again") { onMain { isPlaying } }
        waitUntil(message = "no longer missing") { db.bookDao().getById(bookId)?.isMissing == false }
    }

    @Test
    fun skipSilenceRunsThroughSilenceAndListeningIsRecorded() = runBlocking {
        TestDatabaseModule.reset(db)
        bookId = insertTwoFileBook(context, db, firstFileHz = 0.0) // 20 s of silence, then 20 s of tone
        settings.setSkipSilence(true)
        try {
            val c = connect()
            startBook(c)
            waitUntil(message = "playing") { onMain { isPlaying } }
            // Without skipping, the silent first file alone takes 20 s.
            waitUntil(timeoutMs = 12_000, message = "silence skipped into file 2") { onMain { currentMediaItemIndex == 1 } }
            delay(6_000)
            onMain { pause() }
            waitUntil(message = "session recorded") { db.listeningSessionDao().getAll().isNotEmpty() }
            val session = db.listeningSessionDao().getAll().single()
            assertEquals(bookId, session.bookId)
            assertTrue("listened ${session.listenedMs}", session.listenedMs >= 5_000)
            assertTrue("saved ${session.silenceSkippedMs}", session.silenceSkippedMs >= 5_000)
            assertTrue("from ${session.startPositionMs}", session.startPositionMs!! < 3_000)
            assertTrue("to ${session.endPositionMs}", session.endPositionMs!! >= 20_000)
        } finally {
            settings.setSkipSilence(false)
        }
    }

    private companion object {
        const val SLEEP_MINUTES = "com.audio.nplayer.sleep.SET_MINUTES"
        const val SLEEP_ADD = "com.audio.nplayer.sleep.ADD_MINUTES"
        const val SLEEP_END_OF_CHAPTER = "com.audio.nplayer.sleep.SET_END_OF_CHAPTER"
        const val SLEEP_CANCEL = "com.audio.nplayer.sleep.CANCEL"
    }
}
