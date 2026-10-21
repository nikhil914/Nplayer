package com.audio.nplayer.core.remote

import android.content.Context
import android.net.Uri
import com.audio.nplayer.core.database.dao.BookDao
import com.audio.nplayer.core.database.entity.EditedField
import com.audio.nplayer.core.scanner.cover.CoverResolver
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton

/** One Open Library match; [thumbnail] is a downloaded file:// image, or null. */
data class LookupCandidate(
    val workKey: String,
    val title: String,
    val author: String?,
    val year: Int?,
    val genre: String?,
    val coverId: Long?,
    val thumbnail: String?,
)

/**
 * "Find cover & details" via Open Library (openlibrary.org, free, no account). Only the title
 * and author are sent. Images are downloaded by the app (the image loader stays offline).
 */
@Singleton
class MetadataLookup @Inject constructor(
    @ApplicationContext private val context: Context,
    private val books: BookDao,
    private val covers: CoverResolver,
) {
    suspend fun search(title: String, author: String?): List<LookupCandidate> {
        val query = buildString {
            append("title=").append(title.encoded())
            author?.takeIf { it.isNotBlank() }?.let { append("&author=").append(it.encoded()) }
            append("&limit=$LIMIT&fields=key,title,author_name,first_publish_year,cover_i,subject")
        }
        val res = Http.decode<SearchResult>(Http.request("$BASE/search.json?$query"))
        return res.docs.map { d ->
            LookupCandidate(
                workKey = d.key,
                title = d.title,
                author = d.authorName.firstOrNull(),
                year = d.firstPublishYear,
                genre = d.subject.firstOrNull()?.takeIf { it.length <= MAX_GENRE },
                coverId = d.coverI,
                thumbnail = d.coverI?.let { thumbnail(it) },
            )
        }
    }

    /** Applies the candidate's cover and details to the book (marked as edited, so rescans keep them). */
    suspend fun apply(bookId: Long, candidate: LookupCandidate) {
        val book = books.getById(bookId) ?: return
        val cover = candidate.coverId?.let { Http.bytes("$COVERS/${it}-L.jpg") }?.let { covers.saveDownloaded("ol:${book.rootUri}", it) }
        val description = runCatching { Http.decode<Work>(Http.request("$BASE${candidate.workKey}.json")).descriptionText() }.getOrNull()
        var mask = 0
        if (cover != null) mask = mask or EditedField.COVER
        if (description != null) mask = mask or EditedField.DESCRIPTION
        if (candidate.year != null) mask = mask or EditedField.YEAR
        if (candidate.genre != null) mask = mask or EditedField.GENRE
        books.applyLookup(bookId, cover, description, candidate.year, candidate.genre, mask)
    }

    private suspend fun thumbnail(coverId: Long): String? = withContext(Dispatchers.IO) {
        val bytes = Http.bytes("$COVERS/$coverId-M.jpg") ?: return@withContext null
        val dir = File(context.cacheDir, "lookup").apply { mkdirs() }
        val file = File(dir, "$coverId.jpg")
        file.writeBytes(bytes)
        Uri.fromFile(file).toString()
    }

    private fun String.encoded() = URLEncoder.encode(this, "UTF-8")

    @Serializable private class SearchResult(val docs: List<Doc> = emptyList())
    @Serializable private class Doc(
        val key: String,
        val title: String = "",
        @kotlinx.serialization.SerialName("author_name") val authorName: List<String> = emptyList(),
        @kotlinx.serialization.SerialName("first_publish_year") val firstPublishYear: Int? = null,
        @kotlinx.serialization.SerialName("cover_i") val coverI: Long? = null,
        val subject: List<String> = emptyList(),
    )

    /** Open Library descriptions are either a string or {"type": …, "value": "…"}. */
    @Serializable private class Work(val description: JsonElement? = null) {
        fun descriptionText(): String? = when (val d = description) {
            is JsonPrimitive -> d.content
            is JsonObject -> d["value"]?.jsonPrimitive?.content
            else -> null
        }?.trim()?.takeIf { it.isNotEmpty() }
    }

    private companion object {
        const val BASE = "https://openlibrary.org"
        const val COVERS = "https://covers.openlibrary.org/b/id"
        const val LIMIT = 8
        const val MAX_GENRE = 30
    }
}
