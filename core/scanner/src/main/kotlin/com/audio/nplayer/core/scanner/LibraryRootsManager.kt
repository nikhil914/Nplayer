package com.audio.nplayer.core.scanner

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import com.audio.nplayer.core.database.dao.LibraryRootDao
import com.audio.nplayer.core.database.entity.LibraryRootEntity
import com.audio.nplayer.core.model.LibraryRoot
import com.audio.nplayer.core.model.LibraryRootType
import com.audio.nplayer.core.scanner.source.MediaStoreSource
import com.audio.nplayer.core.scanner.source.SafTreeWalker
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** Adds/removes library roots and keeps SAF persisted permissions in sync. URIs are strings for ViewModels. */
interface LibraryRootsManager {
    /** Persists read access to a tree picked with ACTION_OPEN_DOCUMENT_TREE and scans it. */
    suspend fun addFolder(treeUri: String): Boolean

    /** Enables the device-storage (MediaStore) source. Caller must hold the audio read permission. */
    suspend fun enableDeviceStorage()

    suspend fun remove(root: LibraryRoot)

    val deviceStoragePermission: String
}

@Singleton
internal class DefaultLibraryRootsManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val rootDao: LibraryRootDao,
    private val safWalker: SafTreeWalker,
    private val scanner: LibraryScanner,
) : LibraryRootsManager {

    override val deviceStoragePermission: String = MediaStoreSource.permission

    override suspend fun addFolder(treeUri: String): Boolean = withContext(Dispatchers.IO) {
        val uri = treeUri.toUri()
        // Read+write when the picker granted it (needed for "Delete from device"); read-only otherwise.
        val granted = runCatching {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }.isSuccess || runCatching {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }.isSuccess
        if (!granted) return@withContext false
        val existing = rootDao.getByUri(treeUri)
        if (existing != null) {
            // Same folder picked again: this is the "Reconnect folder" path.
            rootDao.setAccessLost(existing.id, false)
        } else {
            rootDao.insert(
                LibraryRootEntity(
                    uri = treeUri,
                    displayName = safWalker.displayName(treeUri) ?: uri.lastPathSegment.orEmpty(),
                    type = LibraryRootType.SAF_TREE.name,
                    addedAt = System.currentTimeMillis(),
                ),
            )
        }
        scanner.requestScan(full = false)
        true
    }

    override suspend fun enableDeviceStorage() = withContext(Dispatchers.IO) {
        if (rootDao.getByUri(LibraryRoot.MEDIASTORE_URI) == null) {
            rootDao.insert(
                LibraryRootEntity(
                    uri = LibraryRoot.MEDIASTORE_URI,
                    displayName = context.getString(R.string.scanner_device_storage),
                    type = LibraryRootType.MEDIASTORE.name,
                    addedAt = System.currentTimeMillis(),
                ),
            )
        } else {
            rootDao.getByUri(LibraryRoot.MEDIASTORE_URI)?.let { rootDao.setAccessLost(it.id, false) }
        }
        scanner.requestScan(full = false)
    }

    override suspend fun remove(root: LibraryRoot) = withContext(Dispatchers.IO) {
        if (root.type == LibraryRootType.SAF_TREE) {
            runCatching {
                val flags = context.contentResolver.persistedUriPermissions.firstOrNull { it.uri == root.uri.toUri() }
                    ?.let { (if (it.isReadPermission) Intent.FLAG_GRANT_READ_URI_PERMISSION else 0) or (if (it.isWritePermission) Intent.FLAG_GRANT_WRITE_URI_PERMISSION else 0) }
                    ?: Intent.FLAG_GRANT_READ_URI_PERMISSION
                context.contentResolver.releasePersistableUriPermission(root.uri.toUri(), flags)
            }
        }
        rootDao.delete(root.id) // cascades to its books, files, chapters and listening data
    }
}
