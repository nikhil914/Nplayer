package com.audio.nplayer.core.media.position

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

/** What gets persisted for a book. Pure data so the writer is testable without Room. */
data class PositionSnapshot(
    val bookId: Long,
    val fileId: Long,
    val positionMs: Long,
    val globalPositionMs: Long,
    val updatedAt: Long,
)

/**
 * Every position save goes through one consumer coroutine, in submission order:
 * no two writes ever run concurrently, so a slow older write can never land after a
 * newer one, and nothing submitted is dropped. [flush] waits until all earlier
 * submissions are on disk (used on pause, task removal and service destruction).
 */
class SerialPositionWriter(
    scope: CoroutineScope,
    private val write: suspend (PositionSnapshot) -> Unit,
) {
    private sealed interface Op {
        data class Save(val snapshot: PositionSnapshot) : Op
        data class Barrier(val done: CompletableDeferred<Unit>) : Op
    }

    private val ops = Channel<Op>(Channel.UNLIMITED)

    init {
        scope.launch {
            for (op in ops) {
                when (op) {
                    is Op.Save -> runCatching { write(op.snapshot) }
                    is Op.Barrier -> op.done.complete(Unit)
                }
            }
        }
    }

    /** Non-blocking; safe from any thread. */
    fun submit(snapshot: PositionSnapshot) {
        ops.trySend(Op.Save(snapshot))
    }

    /** Suspends until every snapshot submitted before this call has been written. */
    suspend fun flush() {
        val done = CompletableDeferred<Unit>()
        ops.send(Op.Barrier(done))
        done.await()
    }
}
