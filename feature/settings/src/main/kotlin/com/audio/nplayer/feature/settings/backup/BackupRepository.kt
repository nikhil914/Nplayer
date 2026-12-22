package com.audio.nplayer.feature.settings.backup

import android.content.Context
import androidx.core.net.toUri
import com.audio.nplayer.core.database.dao.BookDao
import com.audio.nplayer.core.database.dao.BookFileDao
import com.audio.nplayer.core.database.dao.BookmarkDao
import com.audio.nplayer.core.database.dao.CollectionDao
import com.audio.nplayer.core.database.dao.PlaybackPositionDao
import com.audio.nplayer.core.database.entity.BookEntity
import com.audio.nplayer.core.database.entity.BookFinishEntity
import com.audio.nplayer.core.database.entity.BookmarkEntity
import com.audio.nplayer.core.database.entity.CollectionEntity
import com.audio.nplayer.core.database.entity.PlaybackPositionEntity
import com.audio.nplayer.core.datastore.SettingsRepository
import com.audio.nplayer.core.model.AutoRewindMode
import com.audio.nplayer.core.model.LibraryTab
import com.audio.nplayer.core.model.SleepSettings
import com.audio.nplayer.core.model.ThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Export/import of user data to a file the user picked. */
interface BackupRepository {
    suspend fun export(destinationUri: String)
    suspend fun import(sourceUri: String): ImportResult
}

/** Writes/reads [Backup] files through the Storage Access Framework (no storage permission). */
internal class SafBackupRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val bookDao: BookDao,
    private val fileDao: BookFileDao,
    private val positionDao: PlaybackPositionDao,
    private val bookmarkDao: BookmarkDao,
    private val collectionDao: CollectionDao,
    private val settings: SettingsRepository,
) : BackupRepository {
    override suspend fun export(destinationUri: String) = withContext(Dispatchers.IO) {
        val text = BackupCodec.encode(snapshot())
        context.contentResolver.openOutputStream(destinationUri.toUri(), "wt")?.use { it.write(text.toByteArray()) }
            ?: error("Cannot write to $destinationUri")
    }

    override suspend fun import(sourceUri: String): ImportResult = withContext(Dispatchers.IO) {
        val text = context.contentResolver.openInputStream(sourceUri.toUri())?.use { it.readBytes().decodeToString() }
            ?: error("Cannot read $sourceUri")
        restore(BackupCodec.decode(text))
    }

    internal suspend fun snapshot(): Backup {
        val positions = positionDao.getAll().associateBy { it.bookId }
        val bookmarks = bookmarkDao.getAll().groupBy { it.bookId }
        val finishes = bookDao.getAllFinishes().groupBy({ it.bookId }, { it.finishedAt })
        val books = bookDao.getAll()
        val uriById = books.associate { it.id to it.rootUri }
        return Backup(
            exportedAt = System.currentTimeMillis(),
            books = books.map { b -> b.toBackup(positions[b.id]?.globalPositionMs ?: 0, bookmarks[b.id].orEmpty(), finishes[b.id].orEmpty()) },
            collections = collectionDao.getAll().map { c ->
                CollectionBackup(c.name, collectionDao.getBookIds(c.id).mapNotNull(uriById::get))
            },
            settings = settingsBackup(),
        )
    }

    internal suspend fun restore(backup: Backup): ImportResult {
        val library = bookDao.getAll()
        val rules = library.map { BackupRules.LibraryBook(it.id, it.rootUri, it.title, it.author) }
        var matched = 0
        var bookmarksAdded = 0
        val idByBackupUri = mutableMapOf<String, Long>()
        backup.books.forEach { b ->
            val target = BackupRules.match(b, rules) ?: return@forEach
            matched++
            idByBackupUri[b.rootUri] = target.id
            restoreBook(target.id, b)
            bookmarksAdded += restoreBookmarks(target.id, b.bookmarks)
        }
        val collectionsAdded = restoreCollections(backup.collections, idByBackupUri)
        backup.settings?.let { restoreSettings(it) }
        return ImportResult(matched, backup.books.size - matched, bookmarksAdded, collectionsAdded)
    }

    private suspend fun restoreBook(bookId: Long, b: BookBackup) {
        bookDao.restoreUserState(bookId, b.status, b.favorite, b.hidden, b.speed, b.lastPlayedAt)
        // Backups made before ratings existed don't clear the ones set since.
        b.rating?.let { bookDao.setRating(bookId, it.coerceIn(1, 5)) }
        b.reviewNote?.let { bookDao.setReviewNote(bookId, it) }
        if (b.finishedAt.isNotEmpty()) {
            val known = bookDao.getAllFinishes().filter { it.bookId == bookId }.map { it.finishedAt }.toSet()
            b.finishedAt.filter { it !in known }.forEach { bookDao.insertFinish(BookFinishEntity(bookId = bookId, finishedAt = it)) }
        }
        val files = fileDao.getForBook(bookId).sortedBy { it.index }.map { BackupRules.FileSpan(it.id, it.durationMs) }
        val (fileId, inFile) = BackupRules.locate(b.positionMs, files) ?: return
        positionDao.upsert(PlaybackPositionEntity(bookId, fileId, inFile, b.positionMs, System.currentTimeMillis()))
    }

    /** Adds bookmarks that aren't already there (same position). */
    private suspend fun restoreBookmarks(bookId: Long, bookmarks: List<BookmarkBackup>): Int {
        if (bookmarks.isEmpty()) return 0
        val existing = bookmarkDao.getAll().filter { it.bookId == bookId }.map { it.globalPositionMs }.toSet()
        val files = fileDao.getForBook(bookId).sortedBy { it.index }.map { BackupRules.FileSpan(it.id, it.durationMs) }
        var added = 0
        bookmarks.filter { it.positionMs !in existing }.forEach { bm ->
            val (fileId, inFile) = BackupRules.locate(bm.positionMs, files) ?: return@forEach
            bookmarkDao.insert(BookmarkEntity(bookId = bookId, fileId = fileId, positionMs = inFile, globalPositionMs = bm.positionMs, title = bm.title, note = bm.note, createdAt = bm.createdAt))
            added++
        }
        return added
    }

    /** Collections merge by name; books already in them are kept once. */
    private suspend fun restoreCollections(collections: List<CollectionBackup>, ids: Map<String, Long>): Int {
        val existing = collectionDao.getAll().associateBy { it.name.lowercase() }
        var created = 0
        collections.forEach { c ->
            val bookIds = c.books.mapNotNull(ids::get)
            val id = existing[c.name.lowercase()]?.id ?: collectionDao.insert(CollectionEntity(name = c.name, createdAt = System.currentTimeMillis())).also { created++ }
            collectionDao.addBooks(id, bookIds, System.currentTimeMillis())
        }
        return created
    }

    private suspend fun settingsBackup(): SettingsBackup {
        val display = settings.displaySettings.first()
        val playback = settings.playbackSettings.first()
        val sleep = settings.sleepSettings.first()
        return SettingsBackup(
            themeMode = display.themeMode.name, trueBlack = display.trueBlack, dynamicColor = display.dynamicColor,
            defaultSpeed = playback.defaultSpeed, skipBackMs = playback.skipBackMs, skipForwardMs = playback.skipForwardMs,
            autoRewindMode = playback.autoRewindMode.name, fixedRewindMs = playback.fixedRewindMs, allowExternalStart = playback.allowExternalStart,
            sleepDefaultMinutes = sleep.defaultMinutes, sleepFadeOut = sleep.fadeOut, sleepShakeToExtend = sleep.shakeToExtend,
            libraryTabs = settings.libraryTabs.first().map { it.name },
            weeklyGoalMinutes = settings.weeklyGoalMinutes.first(),
        )
    }

    private suspend fun restoreSettings(s: SettingsBackup) {
        s.themeMode?.let { name -> ThemeMode.entries.firstOrNull { it.name == name } }?.let { settings.setThemeMode(it) }
        s.trueBlack?.let { settings.setTrueBlack(it) }
        s.dynamicColor?.let { settings.setDynamicColor(it) }
        s.defaultSpeed?.let { settings.setDefaultSpeed(it) }
        val playback = settings.playbackSettings.first()
        settings.setSkipIntervals(s.skipBackMs ?: playback.skipBackMs, s.skipForwardMs ?: playback.skipForwardMs)
        val mode = s.autoRewindMode?.let { name -> AutoRewindMode.entries.firstOrNull { it.name == name } } ?: playback.autoRewindMode
        settings.setAutoRewind(mode, s.fixedRewindMs ?: playback.fixedRewindMs)
        s.allowExternalStart?.let { settings.setAllowExternalStart(it) }
        val sleep = settings.sleepSettings.first()
        settings.setSleepSettings(
            SleepSettings(s.sleepDefaultMinutes ?: sleep.defaultMinutes, s.sleepFadeOut ?: sleep.fadeOut, s.sleepShakeToExtend ?: sleep.shakeToExtend),
        )
        s.libraryTabs?.mapNotNull { name -> LibraryTab.entries.firstOrNull { it.name == name } }?.let { settings.setLibraryTabs(it) }
        s.weeklyGoalMinutes?.let { settings.setWeeklyGoalMinutes(it) }
    }

    private fun BookEntity.toBackup(positionMs: Long, bookmarks: List<BookmarkEntity>, finishedAt: List<Long>) = BookBackup(
        rootUri = rootUri, title = title, author = author, status = status, positionMs = positionMs,
        lastPlayedAt = lastPlayedAt, speed = playbackSpeed, favorite = isFavorite, hidden = isHidden,
        bookmarks = bookmarks.map { BookmarkBackup(it.globalPositionMs, it.title, it.note, it.createdAt) },
        finishedAt = finishedAt, rating = rating, reviewNote = reviewNote,
    )
}

@dagger.Module
@dagger.hilt.InstallIn(dagger.hilt.components.SingletonComponent::class)
internal abstract class BackupModule {
    @dagger.Binds
    abstract fun bind(impl: SafBackupRepository): BackupRepository
}
