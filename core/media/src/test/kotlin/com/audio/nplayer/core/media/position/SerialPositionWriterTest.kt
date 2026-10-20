package com.audio.nplayer.core.media.position

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.util.Collections
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random

class SerialPositionWriterTest {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @After fun tearDown() = scope.cancel()

    private fun snap(book: Long, pos: Long) = PositionSnapshot(book, 1, pos, pos, pos)

    @Test
    fun `writes never overlap and keep submission order under concurrent submitters`() = runBlocking {
        val inFlight = AtomicBoolean(false)
        val overlapped = AtomicBoolean(false)
        val written = Collections.synchronizedList(mutableListOf<Long>())
        val writer = SerialPositionWriter(scope) { s ->
            if (!inFlight.compareAndSet(false, true)) overlapped.set(true)
            delay(Random.nextLong(0, 2)) // a slow write must not be overtaken
            written += s.positionMs
            inFlight.set(false)
        }
        // 8 threads x 200 submissions each; per-thread order must be preserved, nothing lost.
        val perThread = 200
        withContext(Dispatchers.Default) {
            repeat(8) { t ->
                launch(Dispatchers.IO) { repeat(perThread) { i -> writer.submit(snap(t.toLong(), t * 10_000L + i)) } }
            }
        }
        writer.flush()

        assertFalse("two writes ran at the same time", overlapped.get())
        assertEquals(8 * perThread, written.size)
        repeat(8) { t ->
            val mine = written.filter { it / 10_000 == t.toLong() }
            assertEquals((0 until perThread).map { t * 10_000L + it }, mine)
        }
    }

    @Test
    fun `last write for a book is the last submitted`() = runBlocking {
        val db = mutableMapOf<Long, Long>()
        val writer = SerialPositionWriter(scope) { s -> delay(Random.nextLong(0, 3)); db[s.bookId] = s.positionMs }
        (1..300L).forEach { writer.submit(snap(7, it)) }
        writer.flush()
        assertEquals(300L, db[7])
    }

    @Test
    fun `flush waits for earlier submissions only`() = runBlocking {
        val count = AtomicInteger()
        val writer = SerialPositionWriter(scope) { delay(5); count.incrementAndGet() }
        repeat(10) { writer.submit(snap(1, it.toLong())) }
        writer.flush()
        assertEquals(10, count.get())
    }

    @Test
    fun `a failing write does not stop later writes`() = runBlocking {
        val written = mutableListOf<Long>()
        val writer = SerialPositionWriter(scope) { s -> if (s.positionMs == 2L) error("disk full"); written += s.positionMs }
        (1..3L).forEach { writer.submit(snap(1, it)) }
        writer.flush()
        assertEquals(listOf(1L, 3L), written)
    }
}
