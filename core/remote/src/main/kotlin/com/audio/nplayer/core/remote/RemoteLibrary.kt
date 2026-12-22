package com.audio.nplayer.core.remote

import androidx.room.withTransaction
import com.audio.nplayer.core.database.ChapterDatabase
import com.audio.nplayer.core.database.dao.BookDao
import com.audio.nplayer.core.database.dao.BookFileDao
import com.audio.nplayer.core.database.dao.ChapterDao
import com.audio.nplayer.core.database.dao.LibraryRootDao
import com.audio.nplayer.core.database.dao.PlaybackPositionDao
import com.audio.nplayer.core.database.dao.RemoteServerDao
import com.audio.nplayer.core.database.entity.BookEntity
import com.audio.nplayer.core.database.entity.BookFileEntity
import com.audio.nplayer.core.database.entity.ChapterEntity
import com.audio.nplayer.core.database.entity.EditedField
import com.audio.nplayer.core.database.entity.LibraryRootEntity
import com.audio.nplayer.core.database.entity.PlaybackPositionEntity
import com.audio.nplayer.core.database.entity.RemoteServerEntity
import com.audio.nplayer.core.model.BookStatus
import com.audio.nplayer.core.model.LibraryRootType
import com.audio.nplayer.core.scanner.cover.CoverResolver
import kotlinx.coroutines.flow.Flow
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** A signed-in server as Settings shows it. */
data class ServerSummary(
    val id: Long,
    val type: LibraryRootType,
    val name: String,
    val baseUrl: String,
    val userName: String,
    val lastSyncAt: Long,
    val lastError: String?,
)

/** Result of a sign-in attempt, for a clear message in the Add server dialog. */
sealed interface AddServerResult {
    data object Added : AddServerResult
    data object WrongPassword : AddServerResult
    data object Unreachable : AddServerResult
    data class Failed(val message: String) : AddServerResult
}

/**
 * Home servers: sign-in, and syncing their books into the library as ordinary books (with
 * chapters, covers and the user's progress), so every screen, Android Auto and the widget work
 * the same for streamed books.
 */
@Singleton
class RemoteLibrary @Inject constructor(
    private val db: ChapterDatabase,
    private val servers: RemoteServerDao,
    private val roots: LibraryRootDao,
    private val books: BookDao,
    private val files: BookFileDao,
    private val chapters: ChapterDao,
    private val positions: PlaybackPositionDao,
    private val covers: CoverResolver,
    private val auth: RemoteStreamAuth,
    private val tokens: TokenCipher,
) {
    val serverList: Flow<List<ServerSummary>> = kotlinx.coroutines.flow.flow {
        servers.observeAll().collect { list ->
            emit(list.map { ServerSummary(it.id, LibraryRootType.valueOf(it.type), it.serverName, it.baseUrl, it.userName, it.lastSyncAt, it.lastError) })
        }
    }

    suspend fun addServer(type: LibraryRootType, url: String, userName: String, password: String): AddServerResult {
        val base = Http.normalizeBaseUrl(url)
        val deviceId = UUID.randomUUID().toString()
        val login = try {
            when (type) {
                LibraryRootType.JELLYFIN -> JellyfinClient.login(base, userName, password, deviceId)
                LibraryRootType.AUDIOBOOKSHELF -> AudiobookshelfClient.login(base, userName, password)
                else -> error("Not a server type: $type")
            }
        } catch (e: HttpException) {
            return if (e.code == 401 || e.code == 403) AddServerResult.WrongPassword else AddServerResult.Failed(e.message.orEmpty())
        } catch (e: java.io.IOException) {
            return AddServerResult.Unreachable
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            return AddServerResult.Failed(e.message ?: e.javaClass.simpleName)
        }
        val (token, refreshToken) = try {
            tokens.encrypt(login.token) to login.refreshToken?.let(tokens::encrypt)
        } catch (e: java.security.GeneralSecurityException) {
            return AddServerResult.Failed(e.message ?: e.javaClass.simpleName)
        }
        db.withTransaction {
            val rootId = roots.insert(LibraryRootEntity(uri = "${type.scheme}://$base", displayName = login.serverName, type = type.name, addedAt = System.currentTimeMillis()))
            servers.insert(
                RemoteServerEntity(
                    rootId = rootId, type = type.name, baseUrl = base, serverName = login.serverName, userId = login.userId,
                    userName = login.userName, token = token, refreshToken = refreshToken, deviceId = deviceId,
                ),
            )
        }
        auth.reload()
        return AddServerResult.Added
    }

    /** Signs out: the server's books disappear from the library (positions stay on the server). */
    suspend fun removeServer(id: Long) {
        val server = servers.get(id) ?: return
        roots.delete(server.rootId) // cascades to the server row, its books, files and chapters
        auth.reload()
    }

    suspend fun syncAll() {
        encryptPlainTokens()
        servers.getAll().forEach { sync(it) }
    }

    /** Servers added before tokens were encrypted: encrypt their tokens in place. */
    private suspend fun encryptPlainTokens() {
        servers.getAll().filterNot { tokens.isEncrypted(it.token) }.forEach { s ->
            runCatching { servers.updateTokens(s.id, tokens.encrypt(s.token), s.refreshToken?.let(tokens::encrypt)) }
        }
    }

    suspend fun sync(serverId: Long) = servers.get(serverId)?.let { sync(it) }

    private suspend fun sync(server: RemoteServerEntity) {
        try {
            val remote = client(server).books()
            val existing = books.getForRoot(server.rootId).associateBy { it.rootUri }
            val seen = mutableSetOf<String>()
            remote.forEach { book ->
                val uri = rootUriOf(server, book.key)
                seen += uri
                runCatching { upsert(server, book, existing[uri]) }
            }
            val gone = existing.filterKeys { it !in seen }.values.map { it.id }
            if (gone.isNotEmpty()) books.setMissing(gone, true)
            servers.setSyncResult(server.id, System.currentTimeMillis(), null)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            // Offline or server down: keep the books as they are, show the error in Settings.
            servers.setSyncResult(server.id, server.lastSyncAt, e.message ?: e.javaClass.simpleName)
        }
    }

    internal suspend fun client(server: RemoteServerEntity): ServerClient {
        // Null after a restore to a new phone: the key that encrypted it stayed on the old one.
        val token = tokens.decrypt(server.token) ?: throw HttpException(401, "Sign in to this server again")
        val refreshToken = server.refreshToken?.let(tokens::decrypt)
        return when (server.type) {
            LibraryRootType.JELLYFIN.name -> JellyfinClient(server.baseUrl, server.userId, token, server.deviceId)
            else -> AudiobookshelfClient(server.baseUrl, token, refreshToken) { newToken, newRefresh ->
                servers.updateTokens(server.id, tokens.encrypt(newToken), newRefresh?.let(tokens::encrypt))
                auth.reload()
            }
        }
    }

    private suspend fun upsert(server: RemoteServerEntity, remote: RemoteBook, existing: BookEntity?) {
        val unchanged = existing != null && !existing.isMissing && existing.remoteVersion == remote.version
        val bookId = if (unchanged) existing!!.id else writeBook(server, remote, existing)
        remote.progress?.let { pullProgress(bookId, it) }
    }

    private suspend fun writeBook(server: RemoteServerEntity, remote: RemoteBook, existing: BookEntity?): Long {
        val edited = existing?.userEditedFields ?: 0
        fun <T> keep(field: Int, old: T?, new: T?): T? = if (existing != null && edited and field != 0) old else new
        val cover = if (existing != null && edited and EditedField.COVER != 0) {
            existing.coverUri
        } else {
            remote.coverUrl?.let { Http.bytes(it, client(server).authHeaders()) }?.let { covers.saveDownloaded("${server.id}/${remote.key}", it) } ?: existing?.coverUri
        }
        val entity = BookEntity(
            id = existing?.id ?: 0,
            libraryRootId = server.rootId,
            title = keep(EditedField.TITLE, existing?.title, remote.title) ?: remote.title,
            author = keep(EditedField.AUTHOR, existing?.author, remote.author),
            narrator = keep(EditedField.NARRATOR, existing?.narrator, remote.narrator),
            series = keep(EditedField.SERIES, existing?.series, remote.series),
            seriesIndex = keep(EditedField.SERIES, existing?.seriesIndex, remote.seriesIndex),
            genre = keep(EditedField.GENRE, existing?.genre, remote.genre),
            year = keep(EditedField.YEAR, existing?.year, remote.year),
            description = keep(EditedField.DESCRIPTION, existing?.description, remote.description),
            rootUri = rootUriOf(server, remote.key),
            coverUri = cover,
            totalDurationMs = remote.durationMs,
            addedAt = existing?.addedAt ?: System.currentTimeMillis(),
            lastPlayedAt = existing?.lastPlayedAt,
            status = existing?.status ?: BookStatus.NOT_STARTED.name,
            playbackSpeed = existing?.playbackSpeed,
            isFavorite = existing?.isFavorite ?: false,
            isMissing = false,
            isHidden = existing?.isHidden ?: false,
            userEditedFields = edited,
            rating = existing?.rating,
            reviewNote = existing?.reviewNote,
        )
        return db.withTransaction {
            val bookId = if (existing == null) books.insert(entity) else entity.id.also { books.update(entity) }
            val fileIds = writeFiles(bookId, remote)
            chapters.deleteForBook(bookId)
            chapters.insertAll(chapterRows(bookId, remote, fileIds))
            books.setVersion(bookId, remote.version)
            bookId
        }
    }

    /** Files keep their row ids across syncs (bookmarks and positions point at them). */
    private suspend fun writeFiles(bookId: Long, remote: RemoteBook): List<Long> {
        val old = files.getForBook(bookId).associateBy { it.relativePath }
        val rows = remote.files.mapIndexed { i, f ->
            BookFileEntity(
                id = old[f.id]?.id ?: 0, bookId = bookId, uri = f.streamUrl, displayName = f.name, relativePath = f.id,
                index = i, durationMs = f.durationMs, size = 0, lastModified = 0, mimeType = f.mimeType,
            )
        }
        val removed = old.values.filter { o -> remote.files.none { it.id == o.relativePath } }.map { it.id }
        if (removed.isNotEmpty()) files.deleteByIds(removed)
        val (updates, inserts) = rows.partition { it.id != 0L }
        if (updates.isNotEmpty()) files.updateAll(updates)
        val newIds = if (inserts.isNotEmpty()) files.insertAll(inserts).iterator() else emptyList<Long>().iterator()
        return rows.map { if (it.id != 0L) it.id else newIds.next() }
    }

    private fun chapterRows(bookId: Long, remote: RemoteBook, fileIds: List<Long>): List<ChapterEntity> {
        val starts = remote.files.runningFold(0L) { acc, f -> acc + f.durationMs }
        fun fileAt(ms: Long) = starts.indexOfLast { it <= ms }.coerceIn(0, remote.files.lastIndex)
        val marks = remote.chapters.takeIf { it.isNotEmpty() }
            ?: remote.files.mapIndexed { i, f -> RemoteChapter(f.name.substringBeforeLast('.'), starts[i], starts[i + 1]) }
        return marks.map { c ->
            val i = fileAt(c.startMs)
            ChapterEntity(
                bookId = bookId, fileId = fileIds[i], title = c.title.ifBlank { "${marks.indexOf(c) + 1}" },
                startMsInFile = c.startMs - starts[i], durationMs = (c.endMs - c.startMs).coerceAtLeast(0), globalStartMs = c.startMs,
            )
        }
    }

    /** The server's position wins when it's newer than the one on this phone. */
    private suspend fun pullProgress(bookId: Long, progress: RemoteProgress) {
        val local = positions.get(bookId)
        if (local != null && local.updatedAt >= progress.updatedAt) return
        val rows = files.getForBook(bookId)
        if (rows.isEmpty()) return
        val (index, offset) = ProgressUpdate("", rows.map { RemoteFile(it.relativePath, it.displayName, it.uri, it.durationMs, null) }, progress.globalMs, false, true).fileAndOffset()
        positions.upsert(PlaybackPositionEntity(bookId, rows[index].id, offset, progress.globalMs, progress.updatedAt))
        val status = when {
            progress.finished -> BookStatus.FINISHED
            progress.globalMs > 0 -> BookStatus.IN_PROGRESS
            else -> null
        }
        // The server's own date, so a first sync doesn't count old books as finished today.
        if (status == BookStatus.FINISHED) books.markFinished(listOf(bookId), progress.updatedAt)
        else status?.let { books.setStatus(bookId, it.name) }
        if (progress.globalMs > 0) books.setLastPlayedIfOlder(bookId, progress.updatedAt)
    }

    companion object {
        fun rootUriOf(server: RemoteServerEntity, key: String) = "${LibraryRootType.valueOf(server.type).scheme}://${server.id}/$key"

        val LibraryRootType.scheme: String get() = if (this == LibraryRootType.JELLYFIN) "jellyfin" else "abs"
    }
}
