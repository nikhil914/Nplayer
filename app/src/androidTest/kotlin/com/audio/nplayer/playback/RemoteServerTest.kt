package com.audio.nplayer.playback

import android.content.ComponentName
import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.audio.nplayer.core.database.ChapterDatabase
import com.audio.nplayer.core.media.MediaIds
import com.audio.nplayer.core.media.service.PlaybackService
import com.audio.nplayer.core.model.LibraryRootType
import com.audio.nplayer.core.remote.AddServerResult
import com.audio.nplayer.core.remote.RemoteLibrary
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.Timeout
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/** Sign in to a (fake) Audiobookshelf server, sync, stream a book, and send progress back. */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class RemoteServerTest {
    @get:Rule(order = 0) val hilt = HiltAndroidRule(this)
    @get:Rule(order = 1) val timeout: Timeout = Timeout.seconds(120)

    @Inject lateinit var db: ChapterDatabase
    @Inject lateinit var remote: RemoteLibrary

    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var server: FakeAudiobookshelf
    private var controller: MediaController? = null

    @Before fun setUp(): Unit = runBlocking {
        hilt.inject()
        withContext(Dispatchers.IO) { TestDatabaseModule.reset(db) }
        val dir = File(context.filesDir, "remote-fixture").apply { mkdirs() }
        server = FakeAudiobookshelf(listOf(writeWav(File(dir, "a.wav"), 20), writeWav(File(dir, "b.wav"), 20, 660.0)), serverProgressSeconds = 12.5)
    }

    @After fun tearDown(): Unit = runBlocking {
        withContext(Dispatchers.Main) { controller?.run { stop(); clearMediaItems(); release() } }
        server.close()
    }

    @Test
    fun signInSyncStreamAndReportProgress(): Unit = runBlocking {
        assertEquals(AddServerResult.Added, remote.addServer(LibraryRootType.AUDIOBOOKSHELF, server.baseUrl, "nik", "pw"))
        remote.syncAll()

        val book = withContext(Dispatchers.IO) { db.bookDao().getAll().single() }
        assertEquals("Streamed Book", book.title)
        assertEquals("Saga", book.series)
        assertEquals(2f, book.seriesIndex)
        assertEquals(40_000L, book.totalDurationMs)
        val position = withContext(Dispatchers.IO) { db.playbackPositionDao().get(book.id) }
        assertEquals("server position is pulled", 12_500L, position?.globalPositionMs)

        val c = connect()
        withContext(Dispatchers.Main) {
            c.setMediaItem(MediaItem.Builder().setMediaId(MediaIds.book(book.id)).build())
            c.prepare()
            c.play()
        }
        waitUntil(15_000, "streaming") { withContext(Dispatchers.Main) { c.isPlaying } }
        assertTrue("resumed near the server position", withContext(Dispatchers.Main) { c.currentPosition } >= 10_000)
        assertTrue("files were requested with the sign-in header", server.fileRequests > 0 && server.unauthorized == 0)

        withContext(Dispatchers.Main) { c.pause() }
        waitUntil(15_000, "progress sent to the server") { server.progressBodies.isNotEmpty() }
        assertTrue(server.progressBodies.last(), server.progressBodies.last().contains("\"currentTime\":1"))
    }

    private suspend fun connect(): MediaController {
        val future = withContext(Dispatchers.Main) {
            MediaController.Builder(context, SessionToken(context, ComponentName(context, PlaybackService::class.java))).buildAsync()
        }
        return withContext(Dispatchers.IO) { future.get(15, TimeUnit.SECONDS) }.also { controller = it }
    }
}
