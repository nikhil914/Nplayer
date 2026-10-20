package com.audio.nplayer.core.scanner

import android.content.Context
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import androidx.core.net.toUri
import com.audio.nplayer.core.database.dao.BookDao
import com.audio.nplayer.core.database.dao.LibraryRootDao
import com.audio.nplayer.core.model.LibraryRootType
import com.audio.nplayer.core.scanner.cover.CoverResolver
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** File-system actions on a book: cover from gallery/folder, delete from device. URIs are strings for ViewModels. */
interface BookFilesManager {
    /** Copies an image the user picked into the cover cache; returns the cover URI to store. */
    suspend fun importCover(bookId: Long, imageUri: String): String?

    /** Images inside the book's folder (cover candidates). Empty for single-file books. */
    suspend fun folderImages(bookId: Long): List<String>

    /** Whether files can be deleted (folder sources with write access). */
    suspend fun canDelete(bookId: Long): Boolean

    /** Deletes the books' files from the device; returns the ids actually deleted. */
    suspend fun deleteFromDevice(bookIds: List<Long>): List<Long>
}

@Singleton
internal class SafBookFilesManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val bookDao: BookDao,
    private val rootDao: LibraryRootDao,
    private val covers: CoverResolver,
) : BookFilesManager {

    override suspend fun importCover(bookId: Long, imageUri: String): String? = withContext(Dispatchers.IO) {
        val book = bookDao.getById(bookId) ?: return@withContext null
        covers.importImage(book.rootUri, imageUri)
    }

    override suspend fun folderImages(bookId: Long): List<String> = withContext(Dispatchers.IO) {
        val book = bookDao.getById(bookId) ?: return@withContext emptyList()
        runCatching {
            val folder = book.rootUri.toUri()
            val treeDocId = DocumentsContract.getTreeDocumentId(folder)
            val tree = DocumentsContract.buildTreeDocumentUri(folder.authority, treeDocId)
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getDocumentId(folder))
            val projection = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_MIME_TYPE)
            buildList {
                context.contentResolver.query(children, projection, null, null, null)?.use { c ->
                    while (c.moveToNext()) {
                        if (c.getString(1)?.startsWith("image/") == true) {
                            add(DocumentsContract.buildDocumentUriUsingTree(tree, c.getString(0)).toString())
                        }
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    override suspend fun canDelete(bookId: Long): Boolean = withContext(Dispatchers.IO) {
        val book = bookDao.getById(bookId) ?: return@withContext false
        val root = rootDao.getAll().firstOrNull { it.id == book.libraryRootId } ?: return@withContext false
        root.type == LibraryRootType.SAF_TREE.name &&
            context.contentResolver.persistedUriPermissions.any { it.uri == root.uri.toUri() && it.isWritePermission }
    }

    override suspend fun deleteFromDevice(bookIds: List<Long>): List<Long> = withContext(Dispatchers.IO) {
        bookIds.filter { id ->
            val book = bookDao.getById(id) ?: return@filter false
            canDelete(id) && runCatching { DocumentsContract.deleteDocument(context.contentResolver, book.rootUri.toUri()) }.getOrDefault(false)
        }
    }
}
