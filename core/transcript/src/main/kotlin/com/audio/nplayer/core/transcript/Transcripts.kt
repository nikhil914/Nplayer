package com.audio.nplayer.core.transcript

import android.content.Context
import android.os.Build
import android.speech.SpeechRecognizer
import com.audio.nplayer.core.database.dao.BookFileDao
import com.audio.nplayer.core.database.dao.TranscriptDao
import com.audio.nplayer.core.database.entity.BookFileEntity
import com.audio.nplayer.core.database.entity.TranscriptSegmentEntity
import com.audio.nplayer.core.scanner.audio.PcmDecoder
import com.audio.nplayer.core.scanner.audio.PcmMath
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** One line of text in Now Playing. */
data class TranscriptLine(val startMs: Long, val endMs: Long, val text: String)

sealed interface TranscriptStatus {
    data object Checking : TranscriptStatus
    data class Unavailable(val support: TranscriptSupport) : TranscriptStatus
    /** The recogniser refused because the microphone permission is missing. */
    data object NeedsPermission : TranscriptStatus
    data object Working : TranscriptStatus
    /** Text is ready well past the current position. */
    data object Ahead : TranscriptStatus
    data object Failed : TranscriptStatus
}

/**
 * Offline transcript of a book, made on demand a few minutes ahead of the listener and kept in
 * the database (so it's there next time). Decoding uses the platform codecs; recognition uses
 * Android's on-device recogniser (Android 13+).
 */
@Singleton
class Transcripts @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: TranscriptDao,
    private val fileDao: BookFileDao,
    private val decoder: PcmDecoder,
) {
    fun lines(bookId: Long): Flow<List<TranscriptLine>> = dao.observeForBook(bookId)
        .map { rows -> rows.filter { it.text.isNotBlank() }.map { TranscriptLine(it.startMs, it.endMs, it.text) } }
        .distinctUntilChanged()

    suspend fun support(): TranscriptSupport = RecognizerSupport.check(context, TranscriptLanguage.current())

    suspend fun downloadLanguage(language: String) = RecognizerSupport.downloadLanguage(context, language)

    suspend fun clear(bookId: Long) = dao.deleteForBook(bookId)

    /**
     * Keeps the transcript [LOOKAHEAD_MS] ahead of [positionMs] (the listener's place on the
     * global timeline) until the collector stops collecting.
     */
    fun follow(bookId: Long, positionMs: () -> Long): Flow<TranscriptStatus> = channelFlow {
        send(TranscriptStatus.Checking)
        val support = support()
        if (support !is TranscriptSupport.Ready || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            send(TranscriptStatus.Unavailable(support))
            return@channelFlow
        }
        val files = fileDao.getForBook(bookId)
        if (files.isEmpty()) return@channelFlow
        val recognizer = OnDeviceRecognizer(context, support.language)
        try {
            Run(this, bookId, files, positionMs, recognizer).loop()
        } finally {
            recognizer.release()
        }
    }

    /** One follow session: decode → chunk → recognise → store, staying ahead of the listener. */
    @androidx.annotation.RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private inner class Run(
        private val out: ProducerScope<TranscriptStatus>,
        private val bookId: Long,
        private val files: List<BookFileEntity>,
        private val position: () -> Long,
        private val recognizer: OnDeviceRecognizer,
    ) {
        private val fileStarts = files.runningFold(0L) { acc, f -> acc + f.durationMs }
        private val totalMs = fileStarts.last()
        private var failuresInARow = 0
        private var stopped: TranscriptStatus? = null

        suspend fun loop() {
            while (stopped == null) {
                val pos = position()
                val gap = TranscriptCoverage.nextGap(dao.getFrom(bookId, pos).map { it.startMs to it.endMs }, pos)
                if (gap >= totalMs || gap - pos > LOOKAHEAD_MS) {
                    out.send(TranscriptStatus.Ahead)
                    delay(POLL_MS)
                    continue
                }
                out.send(TranscriptStatus.Working)
                transcribeFrom(gap)
            }
            stopped?.let { out.send(it) }
        }

        /** Transcribes from [startMs] across files until far enough ahead or the listener jumps. */
        private suspend fun transcribeFrom(startMs: Long) {
            var fileIndex = fileStarts.indexOfLast { it <= startMs }.coerceIn(0, files.lastIndex)
            var from = startMs
            while (fileIndex < files.size) {
                val keepGoing = transcribeFile(fileIndex, from - fileStarts[fileIndex])
                if (!keepGoing) return
                fileIndex++
                from = fileStarts.getOrElse(fileIndex) { totalMs }
            }
        }

        /** Returns true when the file was finished and the next one should follow. */
        private suspend fun transcribeFile(index: Int, fromInFileMs: Long): Boolean {
            val fileStart = fileStarts[index]
            var chunker: SpeechChunker? = null
            var lastEnd = fileStart + fromInFileMs
            var finished = true
            decoder.decode(files[index].uri, fromInFileMs) { samples, count, rate, timeMs ->
                // Seeking lands on the previous sync frame: drop what's before the wanted point.
                val skip = if (timeMs < fromInFileMs) ((fromInFileMs - timeMs) * rate / 1_000).toInt().coerceAtMost(count) else 0
                if (skip >= count) return@decode true
                val pcm = PcmMath.resample(samples.copyOfRange(skip, count), count - skip, rate, TranscriptAudio.SAMPLE_RATE)
                val c = chunker ?: SpeechChunker(TranscriptAudio.SAMPLE_RATE).also { chunker = it }
                val chunkTime = fileStart + maxOf(timeMs, fromInFileMs)
                for (chunk in c.push(pcm, pcm.size, chunkTime)) {
                    if (!store(chunk)) { finished = false; return@decode false }
                    lastEnd = chunk.endMs
                }
                val keep = shouldContinue(lastEnd)
                if (!keep) finished = false
                keep
            }
            if (finished) chunker?.flush()?.let { if (!store(it)) return false }
            return finished && shouldContinue(lastEnd)
        }

        private fun shouldContinue(lastEndMs: Long): Boolean {
            val pos = position()
            val jumped = pos > lastEndMs + JUMP_MS || pos < lastEndMs - LOOKAHEAD_MS - JUMP_MS
            return stopped == null && !jumped && lastEndMs - pos < LOOKAHEAD_MS
        }

        /** Recognises and saves one chunk; false stops the run. */
        private suspend fun store(chunk: SpeechChunk): Boolean {
            val result = recognizer.recognize(chunk, out)
            val text = when (result) {
                is Recognition.Text -> {
                    failuresInARow = 0
                    result.text.trim()
                }
                is Recognition.Failed -> {
                    if (result.error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                        stopped = TranscriptStatus.NeedsPermission
                        return false
                    }
                    if (++failuresInARow >= MAX_FAILURES) {
                        stopped = TranscriptStatus.Failed
                        return false
                    }
                    "" // skip this piece rather than retrying it forever
                }
            }
            dao.insert(TranscriptSegmentEntity(bookId = bookId, startMs = chunk.startMs, endMs = chunk.endMs, text = text))
            return true
        }
    }

    private companion object {
        /** How far ahead of the listener the text is kept. */
        const val LOOKAHEAD_MS = 3 * 60_000L
        const val POLL_MS = 5_000L
        /** A position change this big (beyond what's being transcribed) is a seek. */
        const val JUMP_MS = 30_000L
        const val MAX_FAILURES = 3
    }
}
