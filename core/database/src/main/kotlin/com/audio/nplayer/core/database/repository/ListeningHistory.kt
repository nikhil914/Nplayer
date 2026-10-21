package com.audio.nplayer.core.database.repository

import com.audio.nplayer.core.database.dao.ListeningSessionDao
import com.audio.nplayer.core.model.ListeningSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/** Recorded listening sessions (written by the playback service), for stats. */
interface ListeningHistory {
    val sessions: Flow<List<ListeningSession>>
}

internal class RoomListeningHistory @Inject constructor(dao: ListeningSessionDao) : ListeningHistory {
    override val sessions: Flow<List<ListeningSession>> = dao.observeAll().map { rows ->
        rows.map { ListeningSession(it.id, it.bookId, it.startedAt, it.endedAt, it.listenedMs, it.silenceSkippedMs) }
    }
}
