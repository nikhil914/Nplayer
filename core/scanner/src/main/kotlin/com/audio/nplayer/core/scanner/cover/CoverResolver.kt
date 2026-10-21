package com.audio.nplayer.core.scanner.cover

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.audio.nplayer.core.scanner.logic.ScanNode
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.security.MessageDigest
import java.util.zip.CRC32
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Cover priority: embedded art → cover.jpg|png / folder.jpg|png → the only image in the folder
 * → null (UI draws a generated cover from the title).
 * Embedded art is downscaled to ≤ [MAX_EDGE] px and cached in filesDir/covers with a
 * content-hashed name, so Coil never shows a stale image after the art changes.
 */
@Singleton
class CoverResolver @Inject constructor(@ApplicationContext private val context: Context) {

    private val coversDir: File by lazy { File(context.filesDir, "covers").apply { mkdirs() } }

    fun isCachedCover(uri: String?): Boolean = uri != null && uri.startsWith(Uri.fromFile(coversDir).toString())

    fun resolve(bookKey: String, embedded: ByteArray?, folderImages: List<ScanNode>, previous: String?): String? {
        embedded?.let { bytes -> saveEmbedded(bookKey, bytes)?.let { return it } }
        // Embedded art found on an earlier scan (files unchanged since) still wins over folder images.
        if (isCachedCover(previous) && File(Uri.parse(previous).path.orEmpty()).exists()) return previous
        return pickFolderImage(folderImages)?.uri
    }

    /** Saves a user-chosen image (gallery or folder) as the book's cover. Off the main thread. */
    fun importImage(bookKey: String, imageUri: String): String? = runCatching {
        val bytes = context.contentResolver.openInputStream(Uri.parse(imageUri))?.use { it.readBytes() } ?: return null
        saveEmbedded("user:$bookKey", bytes)
    }.getOrNull()

    /** Saves a cover downloaded from a home server or Open Library. Off the main thread. */
    fun saveDownloaded(bookKey: String, bytes: ByteArray): String? = runCatching { saveEmbedded("dl:$bookKey", bytes) }.getOrNull()

    /** Deletes cached covers no book references any more. */
    fun deleteUnreferenced(referenced: Set<String>) {
        coversDir.listFiles()?.forEach { f ->
            if (Uri.fromFile(f).toString() !in referenced) f.delete()
        }
    }

    private fun pickFolderImage(images: List<ScanNode>): ScanNode? {
        val byName = images.associateBy { it.name.substringBeforeLast('.').lowercase() }
        return PREFERRED.firstNotNullOfOrNull { byName[it] } ?: images.singleOrNull()
    }

    private fun saveEmbedded(bookKey: String, bytes: ByteArray): String? {
        val bitmap = decodeDownscaled(bytes) ?: return null
        val prefix = sha1(bookKey)
        val crc = CRC32().apply { update(bytes) }.value
        val file = File(coversDir, "${prefix}_$crc.jpg")
        if (!file.exists()) {
            val tmp = File(coversDir, "${file.name}.tmp")
            tmp.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
            tmp.renameTo(file)
            coversDir.listFiles { f -> f.name.startsWith(prefix) && f != file }?.forEach { it.delete() }
        }
        bitmap.recycle()
        return Uri.fromFile(file).toString()
    }

    private fun decodeDownscaled(bytes: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_EDGE) sample *= 2
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    private fun sha1(s: String): String =
        MessageDigest.getInstance("SHA-1").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }.take(16)

    private companion object {
        const val MAX_EDGE = 1024
        const val JPEG_QUALITY = 88
        val PREFERRED = listOf("cover", "folder", "front", "albumart", "albumartsmall")
    }
}
