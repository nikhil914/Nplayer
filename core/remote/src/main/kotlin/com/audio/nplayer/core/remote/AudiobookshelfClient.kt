package com.audio.nplayer.core.remote

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Audiobookshelf (audiobookshelf.org). Sign-in returns a long-lived API token on older servers
 * and an access + refresh token pair on 2.26+; both are handled.
 */
internal class AudiobookshelfClient(
    private val baseUrl: String,
    private var token: String,
    private var refreshToken: String?,
    /** Persists a refreshed token pair. */
    private val onTokens: suspend (token: String, refresh: String?) -> Unit = { _, _ -> },
) : ServerClient {

    override fun authHeaders(): Map<String, String> = mapOf("Authorization" to "Bearer $token")

    override suspend fun books(): List<RemoteBook> {
        val libraries = get<Libraries>("/api/libraries").libraries.filter { it.mediaType == "book" }
        val progress = get<Me>("/api/me").mediaProgress.filter { it.episodeId == null }.associateBy { it.libraryItemId }
        return libraries.flatMap { lib -> itemIds(lib.id) }.mapNotNull { id -> book(id, progress[id]) }
    }

    private suspend fun itemIds(libraryId: String): List<String> {
        val ids = mutableListOf<String>()
        var page = 0
        do {
            val res = get<ItemPage>("/api/libraries/$libraryId/items?limit=$PAGE&page=$page&minified=1")
            ids += res.results.map { it.id }
            page++
        } while (res.results.isNotEmpty() && ids.size < res.total)
        return ids
    }

    private suspend fun book(id: String, progress: Progress?): RemoteBook? {
        val item = get<Item>("/api/items/$id?expanded=1")
        val media = item.media ?: return null
        val files = media.audioFiles.filter { !it.exclude }.sortedBy { it.index }.map { f ->
            RemoteFile(
                id = f.ino,
                name = f.metadata?.filename ?: f.ino,
                streamUrl = "$baseUrl/api/items/$id/file/${f.ino}",
                durationMs = (f.duration * 1_000).toLong(),
                mimeType = f.mimeType,
            )
        }
        if (files.isEmpty()) return null
        val meta = media.metadata
        val (series, index) = SeriesNames.split(meta.seriesName)
        return RemoteBook(
            key = id,
            title = meta.title ?: files.first().name,
            author = meta.authorName?.takeIf { it.isNotBlank() },
            narrator = meta.narratorName?.takeIf { it.isNotBlank() },
            series = series,
            seriesIndex = index,
            description = meta.description,
            year = meta.publishedYear?.take(4)?.toIntOrNull(),
            genre = meta.genres.firstOrNull(),
            version = "${item.updatedAt}:${files.size}",
            files = files,
            chapters = media.chapters.map { RemoteChapter(it.title, (it.start * 1_000).toLong(), (it.end * 1_000).toLong()) },
            coverUrl = if (media.coverPath != null) "$baseUrl/api/items/$id/cover" else null,
            progress = progress?.let { RemoteProgress((it.currentTime * 1_000).toLong(), it.isFinished, it.lastUpdate) },
        )
    }

    override suspend fun reportProgress(update: ProgressUpdate) {
        val duration = update.durationMs / 1_000.0
        val body = buildJsonObject {
            put("currentTime", update.globalMs / 1_000.0)
            put("duration", duration)
            put("progress", if (duration > 0) (update.globalMs / 1_000.0 / duration).coerceIn(0.0, 1.0) else 0.0)
            put("isFinished", update.finished)
        }.toString()
        call("PATCH", "/api/me/progress/${update.bookKey}", body)
    }

    private suspend inline fun <reified T> get(path: String): T = Http.decode(call("GET", path, null))

    /** Retries once with a refreshed token when the access token has expired. */
    private suspend fun call(method: String, path: String, body: String?): String = try {
        Http.request(baseUrl + path, method, authHeaders(), body)
    } catch (e: HttpException) {
        if (e.code != 401 || refreshToken == null || !refresh()) throw e
        Http.request(baseUrl + path, method, authHeaders(), body)
    }

    private suspend fun refresh(): Boolean {
        val res = runCatching {
            Http.decode<LoginResponse>(Http.request("$baseUrl/auth/refresh", "POST", mapOf("x-refresh-token" to refreshToken!!), "{}"))
        }.getOrNull() ?: return false
        token = res.user.accessToken ?: res.user.token ?: return false
        refreshToken = res.user.refreshToken ?: refreshToken
        onTokens(token, refreshToken)
        return true
    }

    companion object {
        private const val PAGE = 100

        suspend fun login(baseUrl: String, userName: String, password: String): RemoteLogin {
            val body = buildJsonObject {
                put("username", userName)
                put("password", password)
            }.toString()
            val res = Http.decode<LoginResponse>(Http.request("$baseUrl/login", "POST", mapOf("x-return-tokens" to "true"), body))
            // Prefer the non-expiring API token where the server still issues one.
            val token = res.user.token ?: res.user.accessToken ?: error("No token in sign-in answer")
            val refresh = if (res.user.token != null) null else res.user.refreshToken
            val status = runCatching { Http.decode<Status>(Http.request("$baseUrl/status")) }.getOrNull()
            return RemoteLogin(
                serverName = status?.serverName ?: hostOf(baseUrl),
                userId = res.user.id,
                userName = res.user.username ?: userName,
                token = token,
                refreshToken = refresh,
            )
        }

        private fun hostOf(url: String) = runCatching { java.net.URI(url).host }.getOrNull() ?: url
    }

    @Serializable private class Libraries(val libraries: List<Library> = emptyList())
    @Serializable private class Library(val id: String, val mediaType: String = "book")
    @Serializable private class ItemPage(val results: List<ItemId> = emptyList(), val total: Int = 0)
    @Serializable private class ItemId(val id: String)
    @Serializable private class Item(val id: String, val updatedAt: Long = 0, val media: Media? = null)
    @Serializable private class Media(
        val metadata: Metadata = Metadata(),
        val audioFiles: List<AudioFile> = emptyList(),
        val chapters: List<Chapter> = emptyList(),
        val coverPath: String? = null,
    )
    @Serializable private class Metadata(
        val title: String? = null,
        val authorName: String? = null,
        val narratorName: String? = null,
        val seriesName: String? = null,
        val description: String? = null,
        val publishedYear: String? = null,
        val genres: List<String> = emptyList(),
    )
    @Serializable private class AudioFile(
        val index: Int = 0,
        val ino: String,
        val duration: Double = 0.0,
        val mimeType: String? = null,
        val exclude: Boolean = false,
        val metadata: FileMeta? = null,
    )
    @Serializable private class FileMeta(val filename: String? = null)
    @Serializable private class Chapter(val start: Double = 0.0, val end: Double = 0.0, val title: String = "")
    @Serializable private class Me(val mediaProgress: List<Progress> = emptyList())
    @Serializable private class Progress(
        val libraryItemId: String,
        val episodeId: String? = null,
        val currentTime: Double = 0.0,
        val isFinished: Boolean = false,
        val lastUpdate: Long = 0,
    )
    @Serializable private class LoginResponse(val user: User)
    @Serializable private class User(
        val id: String = "",
        val username: String? = null,
        val token: String? = null,
        val accessToken: String? = null,
        val refreshToken: String? = null,
    )
    @Serializable private class Status(val serverName: String? = null)
}
