package com.audio.nplayer.core.scanner.source

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.MediaStore
import android.provider.MediaStore.Audio.Media
import androidx.core.content.ContextCompat
import com.audio.nplayer.core.model.LibraryRoot
import com.audio.nplayer.core.scanner.logic.ScanNode
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/**
 * "Scan device storage": audio under each volume's Audiobooks/ folder, plus files the system
 * flags IS_AUDIOBOOK elsewhere (grouped by their folder). Builds a virtual tree so the same
 * [com.audio.nplayer.core.scanner.logic.BookDetector] rules apply.
 */
class MediaStoreSource @Inject constructor(@ApplicationContext private val context: Context) {

    fun hasPermission(): Boolean = ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    fun walk(): TreeResult {
        if (!hasPermission()) return TreeResult.AccessLost
        val files = runCatching { queryFiles() }.getOrElse { return TreeResult.Unavailable }
        return TreeResult.Ok(buildTree(files))
    }

    private fun queryFiles(): List<MsFile> {
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            Media.EXTERNAL_CONTENT_URI
        }
        val modern = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        val projection = buildList {
            add(Media._ID); add(Media.DISPLAY_NAME); add(Media.MIME_TYPE); add(Media.SIZE); add(Media.DATE_MODIFIED)
            if (modern) { add(Media.RELATIVE_PATH); add(Media.VOLUME_NAME); add(Media.IS_AUDIOBOOK) } else add(Media.DATA)
        }.toTypedArray()
        val selection = if (modern) {
            "(${Media.RELATIVE_PATH} LIKE ? OR ${Media.IS_AUDIOBOOK} = 1)"
        } else {
            "${Media.DATA} LIKE ?"
        }
        val args = arrayOf(if (modern) "$AUDIOBOOKS_DIR/%" else "%/$AUDIOBOOKS_DIR/%")
        val out = mutableListOf<MsFile>()
        context.contentResolver.query(collection, projection, selection, args, null)?.use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(0)
                val (volume, relPath) = if (modern) {
                    (c.getString(6) ?: "external") to (c.getString(5) ?: "")
                } else {
                    "external" to legacyRelativePath(c.getString(5))
                }
                out += MsFile(
                    uri = ContentUris.withAppendedId(collection, id).toString(),
                    name = c.getString(1).orEmpty(),
                    mime = c.getString(2),
                    size = c.getLong(3),
                    modified = c.getLong(4) * 1000,
                    volume = volume,
                    relativePath = relPath.trimEnd('/'),
                )
            }
        }
        return out
    }

    /** Virtual tree: Audiobooks/ subtree as-is; flagged files elsewhere grouped by their parent folder. */
    private fun buildTree(files: List<MsFile>): ScanNode {
        val root = MutableDir(LibraryRoot.MEDIASTORE_URI, "")
        for (f in files) {
            val segments = f.relativePath.split('/').filter { it.isNotEmpty() }
            val path = if (segments.firstOrNull().equals(AUDIOBOOKS_DIR, ignoreCase = true)) {
                segments.drop(1)
            } else {
                listOfNotNull(segments.lastOrNull())
            }
            var dir = root
            var key = "${LibraryRoot.MEDIASTORE_URI}/${f.volume}"
            for (seg in path) {
                key += "/$seg"
                dir = dir.dirs.getOrPut(seg) { MutableDir(key, seg) }
            }
            dir.files += ScanNode(f.uri, f.name, false, f.mime, f.size, f.modified)
        }
        return root.toNode()
    }

    private fun legacyRelativePath(data: String?): String {
        val path = data ?: return ""
        val idx = path.indexOf("/$AUDIOBOOKS_DIR/", ignoreCase = true)
        return if (idx >= 0) path.substring(idx + 1).substringBeforeLast('/') else path.substringBeforeLast('/').substringAfterLast('/')
    }

    private class MutableDir(val key: String, val name: String) {
        val dirs = linkedMapOf<String, MutableDir>()
        val files = mutableListOf<ScanNode>()
        fun toNode(): ScanNode = ScanNode(key, name, true, children = dirs.values.map { it.toNode() } + files)
    }

    private data class MsFile(
        val uri: String, val name: String, val mime: String?, val size: Long, val modified: Long,
        val volume: String, val relativePath: String,
    )

    companion object {
        private const val AUDIOBOOKS_DIR = "Audiobooks"

        /** Runtime permission needed for the device-storage source. */
        val permission: String =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) Manifest.permission.READ_MEDIA_AUDIO
            else Manifest.permission.READ_EXTERNAL_STORAGE
    }
}
