package com.audio.nplayer.playback

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.audio.nplayer.core.database.ChapterDatabase
import com.audio.nplayer.core.transcript.TranscriptStatus
import com.audio.nplayer.core.transcript.Transcripts
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import javax.inject.Inject

/**
 * The emulator may or may not ship an on-device recogniser; either way following a book must
 * report what it's doing (never hang or crash), and an unsupported phone must say why.
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class TranscriptsTest {
    @get:Rule val hilt = HiltAndroidRule(this)

    @Inject lateinit var db: ChapterDatabase
    @Inject lateinit var transcripts: Transcripts

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before fun setUp() {
        hilt.inject()
        TestDatabaseModule.reset(db)
    }

    @Test
    fun followReportsAStatus(): Unit = runBlocking {
        val bookId = withContext(Dispatchers.IO) { insertTwoFileBook(context, db) }
        val statuses = withTimeout(30_000) { transcripts.follow(bookId) { 0L }.take(2).toList() }
        assertEquals(TranscriptStatus.Checking, statuses[0])
        assertTrue("second status ${statuses[1]}", statuses[1] is TranscriptStatus.Unavailable || statuses[1] == TranscriptStatus.Working)
    }
}
