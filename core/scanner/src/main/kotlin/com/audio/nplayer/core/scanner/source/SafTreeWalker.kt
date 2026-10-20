package com.audio.nplayer.core.scanner.source

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import com.audio.nplayer.core.scanner.logic.ScanNode
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.FileNotFoundException
import javax.inject.Inject

/**
 * Walks a SAF tree with [DocumentsContract.buildChildDocumentsUriUsingTree] + projected queries
 * (one query per folder; much faster than DocumentFile.listFiles). Call off the main thread.
 */
class SafTreeWalker @Inject constructor(@ApplicationContext private val context: Context) {

    fun walk(treeUriString: String): TreeResult {
        val treeUri = treeUriString.toUri()
        if (!hasReadPermission(treeUri)) return TreeResult.AccessLost
        return try {
            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val rootUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
            val children = listChildren(treeUri, rootDocId) ?: return TreeResult.Unavailable
            TreeResult.Ok(ScanNode(uri = rootUri.toString(), name = "", isDirectory = true, children = children))
        } catch (_: SecurityException) {
            TreeResult.AccessLost
        } catch (_: FileNotFoundException) {
            TreeResult.Unavailable
        } catch (_: IllegalArgumentException) {
            TreeResult.Unavailable
        } catch (_: IllegalStateException) {
            TreeResult.Unavailable
        }
    }

    fun hasReadPermission(treeUri: Uri): Boolean =
        context.contentResolver.persistedUriPermissions.any { it.uri == treeUri && it.isReadPermission }

    /** Display name of the tree's root folder, for the Library folders list. */
    fun displayName(treeUriString: String): String? = runCatching {
        val treeUri = treeUriString.toUri()
        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, DocumentsContract.getTreeDocumentId(treeUri))
        context.contentResolver.query(docUri, arrayOf(Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    private fun listChildren(treeUri: Uri, parentDocId: String): List<ScanNode>? {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val rows = mutableListOf<Row>()
        val cursor = context.contentResolver.query(childrenUri, PROJECTION, null, null, null) ?: return null
        cursor.use { c ->
            while (c.moveToNext()) {
                rows += Row(
                    docId = c.getString(0),
                    name = c.getString(1).orEmpty(),
                    mime = c.getString(2),
                    size = if (c.isNull(3)) 0 else c.getLong(3),
                    modified = if (c.isNull(4)) 0 else c.getLong(4),
                )
            }
        }
        return rows.filterNot { it.name.startsWith(".") }.map { row ->
            val uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, row.docId).toString()
            if (row.mime == Document.MIME_TYPE_DIR) {
                ScanNode(uri, row.name, isDirectory = true, children = listChildren(treeUri, row.docId).orEmpty())
            } else {
                ScanNode(uri, row.name, isDirectory = false, mimeType = row.mime, size = row.size, lastModified = row.modified)
            }
        }
    }

    private data class Row(val docId: String, val name: String, val mime: String?, val size: Long, val modified: Long)

    private companion object {
        val PROJECTION = arrayOf(
            Document.COLUMN_DOCUMENT_ID,
            Document.COLUMN_DISPLAY_NAME,
            Document.COLUMN_MIME_TYPE,
            Document.COLUMN_SIZE,
            Document.COLUMN_LAST_MODIFIED,
        )
    }
}
