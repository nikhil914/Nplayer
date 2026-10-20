package com.audio.nplayer.playback

import android.content.ComponentName
import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.session.MediaBrowser
import androidx.media3.session.SessionToken
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.audio.nplayer.core.database.ChapterDatabase
import com.audio.nplayer.core.media.service.PlaybackService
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
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/** Browses PlaybackService the way Android Auto and the system media UI do. */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class BrowseTreeTest {

    @get:Rule(order = 0) val hilt = HiltAndroidRule(this)
    @get:Rule(order = 1) val timeout: Timeout = Timeout.seconds(90)

    @Inject lateinit var db: ChapterDatabase

    private val context: Context = ApplicationProvider.getApplicationContext()
    private var browser: MediaBrowser? = null
    private var bookId = 0L

    @Before fun setUp(): Unit = runBlocking {
        hilt.inject()
        withContext(Dispatchers.IO) { TestDatabaseModule.reset(db) }
        bookId = insertTwoFileBook(context, db)
        val future = withContext(Dispatchers.Main) {
            MediaBrowser.Builder(context, SessionToken(context, ComponentName(context, PlaybackService::class.java))).buildAsync()
        }
        browser = withContext(Dispatchers.IO) { future.get(15, TimeUnit.SECONDS) }
        withContext(Dispatchers.Main) { browser!!.stop(); browser!!.clearMediaItems() }
    }

    @After fun tearDown(): Unit = runBlocking { withContext(Dispatchers.Main) { browser?.release() } }

    private suspend fun <T> onMain(block: suspend MediaBrowser.() -> T): T = withContext(Dispatchers.Main) { browser!!.block() }

    private suspend fun children(id: String): List<MediaItem> = onMain {
        val future = getChildren(id, 0, 100, null)
        withContext(Dispatchers.IO) { future.get(10, TimeUnit.SECONDS) }.value.orEmpty()
    }

    @Test
    fun rootHasFourTabsAndBooksAreReachable() = runBlocking {
        val root = onMain { val f = getLibraryRoot(null); withContext(Dispatchers.IO) { f.get(10, TimeUnit.SECONDS) }.value!! }
        val tabs = children(root.mediaId)
        assertEquals(listOf("node:continue", "node:books", "node:authors", "node:collections"), tabs.map { it.mediaId })
        assertTrue(tabs.all { it.mediaMetadata.isBrowsable == true })

        val books = children("node:books")
        assertEquals(listOf("book:$bookId"), books.map { it.mediaId })
        assertEquals(true, books.single().mediaMetadata.isPlayable)

        val authors = children("node:authors")
        assertEquals(listOf("Test Author"), authors.map { it.mediaMetadata.title.toString() })
        assertEquals(listOf("book:$bookId"), children(authors.single().mediaId).map { it.mediaId })

        assertEquals(emptyList<MediaItem>(), children("node:continue")) // never played yet
    }

    @Test
    fun searchFindsTheBookAndVoiceQueryPlaysIt() = runBlocking {
        // Calls on the main thread; waiting happens off it.
        val searched = onMain { search("fixture", null) }
        withContext(Dispatchers.IO) { searched.get(10, TimeUnit.SECONDS) }
        val resultFuture = onMain { getSearchResult("fixture", 0, 10, null) }
        val results = withContext(Dispatchers.IO) { resultFuture.get(10, TimeUnit.SECONDS) }.value.orEmpty()
        assertEquals(listOf("book:$bookId"), results.map { it.mediaId })

        // What Google Assistant sends for "play fixture book on Chapter".
        onMain {
            setMediaItem(MediaItem.Builder().setRequestMetadata(MediaItem.RequestMetadata.Builder().setSearchQuery("fixture book").build()).build())
            prepare()
            play()
        }
        waitUntil(message = "voice search playback") { onMain { isPlaying && mediaMetadata.albumTitle?.toString() == "Fixture Book" } }
    }
}
