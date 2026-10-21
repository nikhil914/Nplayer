package com.audio.nplayer.core.scanner

import androidx.room.withTransaction
import com.audio.nplayer.core.database.ChapterDatabase
import com.audio.nplayer.core.database.dao.BookDao
import com.audio.nplayer.core.database.dao.BookFileDao
import com.audio.nplayer.core.database.dao.ChapterDao
import com.audio.nplayer.core.database.dao.LibraryRootDao
import com.audio.nplayer.core.database.entity.BookEntity
import com.audio.nplayer.core.database.entity.BookFileEntity
import com.audio.nplayer.core.database.entity.ChapterEntity
import com.audio.nplayer.core.database.entity.EditedField
import com.audio.nplayer.core.database.entity.LibraryRootEntity
import com.audio.nplayer.core.model.BookStatus
import com.audio.nplayer.core.model.LibraryRootType
import com.audio.nplayer.core.scanner.cover.CoverResolver
import com.audio.nplayer.core.scanner.logic.BookCandidate
import com.audio.nplayer.core.scanner.logic.BookDetector
import com.audio.nplayer.core.scanner.logic.BookMetadataResolver
import com.audio.nplayer.core.scanner.logic.CandidateFile
import com.audio.nplayer.core.scanner.logic.ChapterBuilder
import com.audio.nplayer.core.scanner.logic.FileChapterInput
import com.audio.nplayer.core.scanner.logic.FileOrdering
import com.audio.nplayer.core.scanner.logic.FileTags
import com.audio.nplayer.core.scanner.logic.NameCleaner
import com.audio.nplayer.core.scanner.logic.OrderableFile
import com.audio.nplayer.core.scanner.logic.RawChapter
import com.audio.nplayer.core.scanner.metadata.AudioMetadata
import com.audio.nplayer.core.scanner.metadata.AudioMetadataReader
import com.audio.nplayer.core.scanner.source.MediaStoreSource
import com.audio.nplayer.core.scanner.source.SafTreeWalker
import com.audio.nplayer.core.scanner.source.TreeResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject

/**
 * Incremental library scan.
 * - Files are compared by URI + lastModified + size; only new/changed files are re-read.
 * - A book whose files are all unchanged is skipped entirely (fast no-change rescans).
 * - Books are written one transaction each, so the UI fills in as books are found.
 * - Books that disappear are marked missing (progress kept) and restored when they reappear.
 */
class LibraryScanEngine @Inject constructor(
    private val db: ChapterDatabase,
    private val rootDao: LibraryRootDao,
    private val bookDao: BookDao,
    private val fileDao: BookFileDao,
    private val chapterDao: ChapterDao,
    private val safWalker: SafTreeWalker,
    private val mediaStore: MediaStoreSource,
    private val metadataReader: AudioMetadataReader,
    private val covers: CoverResolver,
    private val strings: ScannerStrings,
) {
    private val readPermits = Semaphore(PARALLEL_READS)
    private val bookPermits = Semaphore(PARALLEL_BOOKS)

    suspend fun scan(full: Boolean, onProgress: suspend (ScanProgress) -> Unit) = withContext(Dispatchers.IO) {
        val books = AtomicInteger()
        val files = AtomicInteger()
        val report: suspend () -> Unit = { onProgress(ScanProgress(books.get(), files.get())) }
        for (root in rootDao.getAll()) {
            if (LibraryRootType.entries.firstOrNull { it.name == root.type }?.isRemote == true) continue // synced by core:remote
            scanRoot(root, full, books, files, report)
        }
        val referenced = bookDao.getAllCoverUris().toSet()
        covers.deleteUnreferenced(referenced)
        report()
    }

    private suspend fun scanRoot(
        root: LibraryRootEntity,
        full: Boolean,
        books: AtomicInteger,
        files: AtomicInteger,
        report: suspend () -> Unit,
    ) {
        val tree = when (root.type) {
            LibraryRootType.MEDIASTORE.name -> mediaStore.walk()
            else -> safWalker.walk(root.uri)
        }
        val existing = bookDao.getForRoot(root.id).associateBy { it.rootUri }
        when (tree) {
            TreeResult.AccessLost -> {
                rootDao.setAccessLost(root.id, true)
                bookDao.setMissingForRoot(root.id, true)
                return
            }
            TreeResult.Unavailable -> {
                bookDao.setMissingForRoot(root.id, true)
                return
            }
            is TreeResult.Ok -> if (root.accessLost) rootDao.setAccessLost(root.id, false)
        }

        val candidates = BookDetector.detect(tree.root)
        coroutineScope {
            candidates.map { candidate ->
                async {
                    bookPermits.withPermit {
                        processBookSafely(root, candidate, existing[candidate.sourceUri], full)
                        books.incrementAndGet()
                        files.addAndGet(candidate.files.size)
                        report()
                    }
                }
            }.awaitAll()
        }
        val gone = existing.keys - candidates.map { it.sourceUri }.toSet()
        val goneIds = gone.mapNotNull { existing[it]?.id }
        if (goneIds.isNotEmpty()) bookDao.setMissing(goneIds, true)
    }

    /** One bad book (or overlapping roots) must never abort the whole scan. */
    private suspend fun processBookSafely(root: LibraryRootEntity, candidate: BookCandidate, existing: BookEntity?, full: Boolean) {
        try {
            // Overlapping roots: the same folder already belongs to another root's book.
            if (existing == null && bookDao.getByRootUri(candidate.sourceUri) != null) return
            processBook(root, candidate, existing, full)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.w(TAG, "Skipping book ${candidate.name}", e)
        }
    }

    private suspend fun processBook(root: LibraryRootEntity, candidate: BookCandidate, existing: BookEntity?, full: Boolean) {
        val oldFiles = existing?.let { fileDao.getForBook(it.id) }.orEmpty()
        val oldByUri = oldFiles.associateBy { it.uri }
        val changed = candidate.files.filter { f ->
            val old = oldByUri[f.node.uri]
            full || old == null || old.lastModified != f.node.lastModified || old.size != f.node.size
        }
        val removed = oldFiles.filter { old -> candidate.files.none { it.node.uri == old.uri } }

        if (existing != null && changed.isEmpty() && removed.isEmpty()) {
            if (existing.isMissing) bookDao.setMissing(listOf(existing.id), false)
            return
        }

        val extracted: Map<String, AudioMetadata?> = coroutineScope {
            changed.map { f -> async { f.node.uri to readPermits.withPermit { metadataReader.read(f.node.uri) } } }
                .awaitAll().toMap()
        }
        val oldChapters = existing?.let { chapterDao.getForBook(it.id) }.orEmpty().groupBy { it.fileId }

        val records = candidate.files.mapNotNull { f ->
            val old = oldByUri[f.node.uri]
            if (f.node.uri in extracted) {
                extracted[f.node.uri]?.let { FileRecord.fromExtracted(f, it, old) }
            } else {
                old?.let { FileRecord.fromCached(f, it, oldChapters[it.id].orEmpty()) }
            }
        }
        val skipped = candidate.files.size - records.size
        if (records.isEmpty()) {
            existing?.let { bookDao.setMissing(listOf(it.id), true) }
            return
        }
        val ordered = FileOrdering.order(records)
        val meta = BookMetadataResolver.resolve(candidate.name, candidate.isSingleFile, ordered.map { it.tags })
        val artwork = ordered.firstNotNullOfOrNull { extracted[it.uri]?.artwork }
        val coverUri = if (existing != null && existing.userEditedFields and EditedField.COVER != 0) {
            existing.coverUri
        } else {
            covers.resolve(candidate.sourceUri, artwork, candidate.images, existing?.coverUri)
        }
        val totalDuration = ordered.sumOf { it.durationMs }
        val book = mergeBook(root, candidate, existing, meta, coverUri, totalDuration, skipped)

        db.withTransaction {
            val bookId = if (existing == null) bookDao.insert(book) else book.id.also { bookDao.update(book) }
            if (removed.isNotEmpty()) fileDao.deleteByIds(removed.map { it.id })
            val fileIds = writeFiles(bookId, ordered)
            chapterDao.deleteForBook(bookId)
            chapterDao.insertAll(buildChapters(bookId, ordered, fileIds))
        }
    }

    private suspend fun writeFiles(bookId: Long, ordered: List<FileRecord>): List<Long> {
        val entities = ordered.mapIndexed { index, r -> r.toEntity(bookId, index) }
        val (updates, inserts) = entities.partition { it.id != 0L }
        if (updates.isNotEmpty()) fileDao.updateAll(updates)
        val newIds = if (inserts.isNotEmpty()) fileDao.insertAll(inserts) else emptyList()
        val insertedIter = newIds.iterator()
        return entities.map { if (it.id != 0L) it.id else insertedIter.next() }
    }

    private fun buildChapters(bookId: Long, ordered: List<FileRecord>, fileIds: List<Long>): List<ChapterEntity> {
        // ID3 titles that repeat on every file (often the book title) make poor chapter names.
        val titlesDistinct = ordered.mapNotNull { NameCleaner.meaningful(it.tags.title) }.let { it.toSet().size == it.size && it.size == ordered.size }
        val inputs = ordered.mapIndexed { i, r ->
            FileChapterInput(
                fileId = fileIds[i],
                durationMs = r.durationMs,
                embedded = r.chapters,
                fileTitle = (if (titlesDistinct) NameCleaner.meaningful(r.tags.title) else null)
                    ?: NameCleaner.cleanFileName(r.displayName),
            )
        }
        return ChapterBuilder.build(inputs, strings::untitledChapter).map {
            ChapterEntity(bookId = bookId, fileId = it.fileId, title = it.title, startMsInFile = it.startMsInFile, durationMs = it.durationMs, globalStartMs = it.globalStartMs)
        }
    }

    private fun mergeBook(
        root: LibraryRootEntity,
        candidate: BookCandidate,
        existing: BookEntity?,
        meta: com.audio.nplayer.core.scanner.logic.ResolvedBookMetadata,
        coverUri: String?,
        totalDuration: Long,
        skipped: Int,
    ): BookEntity {
        val edited = existing?.userEditedFields ?: 0
        fun <T> pick(flag: Int, old: T, new: T): T = if (existing != null && edited and flag != 0) old else new
        val base = existing ?: BookEntity(
            libraryRootId = root.id, title = meta.title, author = null, narrator = null, series = null, seriesIndex = null,
            genre = null, year = null, description = null, rootUri = candidate.sourceUri, coverUri = null,
            totalDurationMs = 0, addedAt = System.currentTimeMillis(), lastPlayedAt = null,
            status = BookStatus.NOT_STARTED.name, playbackSpeed = null,
        )
        return base.copy(
            title = pick(EditedField.TITLE, base.title, meta.title),
            author = pick(EditedField.AUTHOR, base.author, meta.author),
            narrator = pick(EditedField.NARRATOR, base.narrator, meta.narrator),
            genre = pick(EditedField.GENRE, base.genre, meta.genre),
            year = pick(EditedField.YEAR, base.year, meta.year),
            description = pick(EditedField.DESCRIPTION, base.description, meta.description),
            coverUri = coverUri,
            totalDurationMs = totalDuration,
            isMissing = false,
            skippedFiles = skipped,
        )
    }

    /** A file ready to be written, from fresh extraction or from the cached row. */
    private class FileRecord(
        val uri: String,
        val existingId: Long,
        val displayName: String,
        override val relativePath: String,
        val size: Long,
        val lastModified: Long,
        val mimeType: String?,
        val durationMs: Long,
        val tags: FileTags,
        override val trackNumber: Int?,
        override val discNumber: Int?,
        val chapters: List<RawChapter>,
    ) : OrderableFile {

        fun toEntity(bookId: Long, index: Int) = BookFileEntity(
            id = existingId, bookId = bookId, uri = uri, displayName = displayName, relativePath = relativePath,
            index = index, durationMs = durationMs, size = size, lastModified = lastModified, mimeType = mimeType,
            tagTitle = tags.title, tagAlbum = tags.album, tagArtist = tags.artist, tagAlbumArtist = tags.albumArtist,
            tagComposer = tags.composer, tagGenre = tags.genre, tagYear = tags.year, tagDescription = tags.description,
            trackNumber = trackNumber, discNumber = discNumber, hasEmbeddedChapters = chapters.isNotEmpty(),
        )

        companion object {
            fun fromExtracted(f: CandidateFile, m: AudioMetadata, old: BookFileEntity?) = FileRecord(
                uri = f.node.uri, existingId = old?.id ?: 0, displayName = f.node.name, relativePath = f.relativePath,
                size = f.node.size, lastModified = f.node.lastModified, mimeType = f.node.mimeType,
                durationMs = m.durationMs, tags = m.tags, trackNumber = m.trackNumber, discNumber = m.discNumber,
                chapters = m.chapters,
            )

            fun fromCached(f: CandidateFile, e: BookFileEntity, chapters: List<ChapterEntity>) = FileRecord(
                uri = e.uri, existingId = e.id, displayName = f.node.name, relativePath = f.relativePath,
                size = e.size, lastModified = e.lastModified, mimeType = e.mimeType, durationMs = e.durationMs,
                tags = FileTags(e.tagTitle, e.tagAlbum, e.tagArtist, e.tagAlbumArtist, e.tagComposer, e.tagGenre, e.tagYear, e.tagDescription),
                trackNumber = e.trackNumber, discNumber = e.discNumber,
                chapters = if (e.hasEmbeddedChapters) chapters.sortedBy { it.startMsInFile }.map { RawChapter(it.startMsInFile, it.startMsInFile + it.durationMs, it.title) } else emptyList(),
            )
        }
    }

    private companion object {
        const val TAG = "LibraryScan"
        const val PARALLEL_READS = 4
        const val PARALLEL_BOOKS = 3
    }
}
