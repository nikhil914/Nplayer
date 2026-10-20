package com.audio.nplayer.core.scanner.metadata

import android.content.Context
import android.media.MediaMetadataRetriever
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Metadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.source.TrackGroupArray
import androidx.media3.extractor.metadata.Chapter
import androidx.media3.inspector.MetadataRetriever
import com.audio.nplayer.core.scanner.logic.FileTags
import com.audio.nplayer.core.scanner.logic.RawChapter
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ExecutionException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Reads duration, tags, chapters and artwork.
 * Primary: Media3 inspector [MetadataRetriever] (M4B QuickTime chapter tracks, ID3 CHAP frames).
 * Fallback: platform [MediaMetadataRetriever] (duration, tags, art; no chapters).
 * Returns null for corrupt/unsupported files — the scanner skips them with a per-book warning.
 */
@OptIn(UnstableApi::class) // MetadataRetriever (inspector), Chapter and Format.metadata are @UnstableApi.
@Singleton
class AudioMetadataReader @Inject constructor(@ApplicationContext private val context: Context) {

    suspend fun read(uri: String): AudioMetadata? = withContext(Dispatchers.IO) {
        val media3 = try {
            withTimeoutOrNull(MEDIA3_TIMEOUT_MS) { readWithMedia3(uri) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        if (media3 != null && media3.durationMs > 0) return@withContext media3
        val platform = readWithPlatform(uri)
        when {
            platform == null -> media3
            media3 == null -> platform
            // Media3 parsed tags/chapters but couldn't determine duration (e.g. VBR MP3 without header).
            else -> AudioMetadata(platform.durationMs, media3.tags, media3.trackNumber, media3.discNumber, media3.chapters, media3.artwork ?: platform.artwork)
        }
    }

    private suspend fun readWithMedia3(uri: String): AudioMetadata {
        MetadataRetriever.Builder(context, MediaItem.fromUri(uri)).build().use { retriever ->
            val groups: TrackGroupArray = retriever.retrieveTrackGroups().await()
            val durationUs = retriever.retrieveDurationUs().await()
            val entries = buildList {
                for (g in 0 until groups.length) {
                    val group = groups[g]
                    for (t in 0 until group.length) group.getFormat(t).metadata?.let { addAll(it.entries()) }
                }
            }
            val mm = MediaMetadata.Builder().apply { entries.forEach { it.populateMediaMetadata(this) } }.build()
            val chapters = entries.filterIsInstance<Chapter>()
                .filterNot { it.isHidden }
                .map { RawChapter(it.startTimeMs, it.endTimeMs.takeIf { e -> e != C.TIME_UNSET && e > 0 }, it.title?.value) }
                .distinctBy { it.startMs }
            return AudioMetadata(
                durationMs = if (durationUs == C.TIME_UNSET) 0 else durationUs / 1000,
                tags = FileTags(
                    title = mm.title?.toString(),
                    album = mm.albumTitle?.toString(),
                    artist = mm.artist?.toString(),
                    albumArtist = mm.albumArtist?.toString(),
                    composer = (mm.composer ?: mm.writer)?.toString(),
                    genre = mm.genre?.toString(),
                    year = mm.recordingYear ?: mm.releaseYear,
                    description = mm.description?.toString(),
                ),
                trackNumber = mm.trackNumber,
                discNumber = mm.discNumber,
                chapters = chapters,
                artwork = mm.artworkData,
            )
        }
    }

    private fun readWithPlatform(uri: String): AudioMetadata? {
        val mmr = MediaMetadataRetriever()
        return try {
            mmr.setDataSource(context, uri.toUri())
            fun key(k: Int) = mmr.extractMetadata(k)
            AudioMetadata(
                durationMs = key(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0,
                tags = FileTags(
                    title = key(MediaMetadataRetriever.METADATA_KEY_TITLE),
                    album = key(MediaMetadataRetriever.METADATA_KEY_ALBUM),
                    artist = key(MediaMetadataRetriever.METADATA_KEY_ARTIST),
                    albumArtist = key(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST),
                    composer = key(MediaMetadataRetriever.METADATA_KEY_COMPOSER) ?: key(MediaMetadataRetriever.METADATA_KEY_WRITER),
                    genre = key(MediaMetadataRetriever.METADATA_KEY_GENRE),
                    year = key(MediaMetadataRetriever.METADATA_KEY_YEAR)?.take(4)?.toIntOrNull(),
                ),
                trackNumber = key(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)?.leadingInt(),
                discNumber = key(MediaMetadataRetriever.METADATA_KEY_DISC_NUMBER)?.leadingInt(),
                chapters = emptyList(),
                artwork = mmr.embeddedPicture,
            )
        } catch (_: Exception) {
            null
        } finally {
            runCatching { mmr.release() }
        }
    }

    private fun String.leadingInt(): Int? = substringBefore('/').trim().toIntOrNull()

    private fun Metadata.entries(): List<Metadata.Entry> = (0 until length()).map { get(it) }

    private companion object {
        const val MEDIA3_TIMEOUT_MS = 20_000L
    }
}

/** Minimal ListenableFuture → suspend bridge (avoids pulling in kotlinx-coroutines-guava). */
internal suspend fun <T> ListenableFuture<T>.await(): T {
    if (isDone) return unwrap()
    return suspendCancellableCoroutine { cont ->
        addListener({
            try {
                cont.resume(unwrap())
            } catch (e: Throwable) {
                cont.resumeWithException(e)
            }
        }, MoreExecutors.directExecutor())
        cont.invokeOnCancellation { cancel(true) }
    }
}

private fun <T> ListenableFuture<T>.unwrap(): T = try {
    get()
} catch (e: ExecutionException) {
    throw e.cause ?: e
}
