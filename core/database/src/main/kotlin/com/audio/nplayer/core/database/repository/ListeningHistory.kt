package com.audio.nplayer.core.database.repository

import com.audio.nplayer.core.database.dao.BookDao
import com.audio.nplayer.core.database.dao.ListeningSessionDao
import com.audio.nplayer.core.database.dao.SeekHistoryDao
import com.audio.nplayer.core.database.dao.SleepStopDao
import com.audio.nplayer.core.database.entity.ListeningSessionEntity
import com.audio.nplayer.core.database.entity.SleepStopEntity
import com.audio.nplayer.core.model.FinishSummary
import com.audio.nplayer.core.model.HistoryPoint
import com.audio.nplayer.core.model.ListeningSession
import com.audio.nplayer.core.model.PositionHistory
import com.audio.nplayer.core.model.SeekHistoryEntry
import com.audio.nplayer.core.model.SleepStop
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.ZoneId
import javax.inject.Inject

/** What was listened to, when and where in the book (written by the playback service). */
interface ListeningHistory {
    val sessions: Flow<List<ListeningSession>>

    /** Where the sleep timer last stopped each book, newest first. */
    val sleepStops: Flow<List<SleepStop>>

    /** The offer to go back was used or dismissed. */
    suspend fun clearSleepStop(bookId: Long)

    /** Recent places in a book, for "Position history". */
    fun positions(bookId: Long): Flow<List<HistoryPoint>>

    /** The latest finish of a book; null when it was never finished (or before finishes were kept). */
    fun finish(bookId: Long): Flow<FinishSummary?>
}

internal class RoomListeningHistory @Inject constructor(
    private val dao: ListeningSessionDao,
    private val sleepStopDao: SleepStopDao,
    private val seekHistoryDao: SeekHistoryDao,
    private val bookDao: BookDao,
) : ListeningHistory {
    override val sessions: Flow<List<ListeningSession>> = dao.observeAll().map { rows -> rows.map { it.toModel() } }

    override val sleepStops: Flow<List<SleepStop>> =
        sleepStopDao.observeAll().map { rows -> rows.map { it.toModel() } }.distinctUntilChanged()

    override suspend fun clearSleepStop(bookId: Long) = sleepStopDao.delete(bookId)

    override fun positions(bookId: Long): Flow<List<HistoryPoint>> = combine(
        dao.observeForBook(bookId),
        seekHistoryDao.observeForBook(bookId),
        sleepStops,
    ) { sessions, jumps, stops ->
        PositionHistory.build(
            sessions = sessions.map { it.toModel() },
            jumps = jumps.map { SeekHistoryEntry(it.id, it.bookId, it.fromGlobalMs, it.toGlobalMs, it.createdAt) },
            sleepStop = stops.firstOrNull { it.bookId == bookId },
        )
    }.distinctUntilChanged()

    override fun finish(bookId: Long): Flow<FinishSummary?> =
        combine(bookDao.observeFinishes(bookId), dao.observeForBook(bookId)) { finishes, sessions ->
            FinishSummary.of(finishes.map { it.finishedAt }, sessions.map { it.toModel() }, ZoneId.systemDefault())
        }.distinctUntilChanged()
}

private fun ListeningSessionEntity.toModel() =
    ListeningSession(id, bookId, startedAt, endedAt, listenedMs, silenceSkippedMs, startPositionMs, endPositionMs)

private fun SleepStopEntity.toModel() = SleepStop(bookId, timerStartMs, lastTouchMs, stoppedMs, stoppedAt)
