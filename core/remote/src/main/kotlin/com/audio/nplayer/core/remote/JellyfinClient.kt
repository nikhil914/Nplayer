package com.audio.nplayer.core.remote

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.Instant

/**
 * Jellyfin. Audiobooks are `AudioBook` items in "books" libraries; a book split into several
 * files appears as several items in one folder with the same album, which are grouped back into
 * one book here. Progress lives on the file item being played.
 */
internal class JellyfinClient(
    private val baseUrl: String,
    private val userId: String,
    private val token: String,
    private val deviceId: String,
) : ServerClient {

    override fun authHeaders(): Map<String, String> = mapOf("Authorization" to authorization(deviceId, token))

    override suspend fun books(): List<RemoteBook> {
        val views = get<ItemList>("/Users/$userId/Views").items.filter { it.collectionType == "books" }
        val items = views.flatMap { view -> audioBooks(view.id) }
        return JellyfinGrouping.group(items.map { it.toPart() }).map(::toBook)
    }

    private suspend fun audioBooks(parentId: String): List<Item> {
        val all = mutableListOf<Item>()
        var start = 0
        do {
            val page = get<ItemList>(
                "/Users/$userId/Items?ParentId=$parentId&Recursive=true&IncludeItemTypes=AudioBook" +
                    "&Fields=$FIELDS&SortBy=SortName&StartIndex=$start&Limit=$PAGE",
            )
            all += page.items
            start += page.items.size
        } while (page.items.isNotEmpty() && start < page.totalRecordCount)
        return all
    }

    private fun toBook(group: List<JellyfinGrouping.Part>): RemoteBook {
        val first = group.first()
        val files = group.map { p -> RemoteFile(p.id, p.name, "$baseUrl/Audio/${p.id}/stream?static=true", p.durationMs, null) }
        val starts = files.runningFold(0L) { acc, f -> acc + f.durationMs }
        val chapters = group.flatMapIndexed { i, p -> p.chapters.map { (title, start) -> title to starts[i] + start } }
            .let { list -> list.mapIndexed { i, (title, start) -> RemoteChapter(title, start, list.getOrNull(i + 1)?.second ?: starts.last()) } }
        val progress = JellyfinGrouping.progress(group, starts)
        return RemoteBook(
            key = first.groupKey,
            title = first.album ?: first.name,
            author = first.author,
            narrator = null,
            series = null,
            seriesIndex = null,
            description = first.overview,
            year = first.year,
            genre = first.genre,
            version = group.joinToString(",") { "${it.id}:${it.durationMs}" },
            files = files,
            chapters = chapters,
            coverUrl = "$baseUrl/Items/${with(JellyfinGrouping) { first.imageItemId }}/Images/Primary?maxHeight=$COVER_PX",
            progress = progress,
        )
    }

    override suspend fun reportProgress(update: ProgressUpdate) {
        val (index, offset) = update.fileAndOffset()
        val file = update.files.getOrNull(index) ?: return
        val body = buildJsonObject {
            put("PlaybackPositionTicks", offset * TICKS_PER_MS)
            put("Played", update.finished)
            put("LastPlayedDate", Instant.now().toString())
        }.toString()
        // 10.9+: /UserItems/{id}/UserData; older servers: /Users/{user}/Items/{id}/UserData.
        try {
            Http.request("$baseUrl/UserItems/${file.id}/UserData?userId=$userId", "POST", authHeaders(), body)
        } catch (e: HttpException) {
            if (e.code != 404) throw e
            Http.request("$baseUrl/Users/$userId/Items/${file.id}/UserData", "POST", authHeaders(), body)
        }
    }

    private suspend inline fun <reified T> get(path: String): T = Http.decode(Http.request(baseUrl + path, headers = authHeaders()))

    private fun Item.toPart() = JellyfinGrouping.Part(
        id = id,
        name = name,
        album = album?.takeIf { it.isNotBlank() },
        parentId = parentId,
        disc = parentIndexNumber ?: 0,
        track = indexNumber ?: 0,
        durationMs = (runTimeTicks ?: 0) / TICKS_PER_MS,
        author = albumArtist ?: artists.firstOrNull(),
        overview = overview,
        year = productionYear,
        genre = genres.firstOrNull(),
        chapters = chapters.map { it.name to it.startPositionTicks / TICKS_PER_MS },
        positionMs = (userData?.playbackPositionTicks ?: 0) / TICKS_PER_MS,
        played = userData?.played ?: false,
        lastPlayed = userData?.lastPlayedDate?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() } ?: 0,
        hasImage = imageTags.containsKey("Primary"),
    )

    companion object {
        private const val TICKS_PER_MS = 10_000L
        private const val PAGE = 200
        private const val COVER_PX = 800
        private const val FIELDS = "Chapters,Overview,Genres,ProductionYear,ParentId"

        fun authorization(deviceId: String, token: String? = null): String =
            "MediaBrowser Client=\"Chapter\", Device=\"Android\", DeviceId=\"$deviceId\", Version=\"1.0\"" +
                (token?.let { ", Token=\"$it\"" } ?: "")

        suspend fun login(baseUrl: String, userName: String, password: String, deviceId: String): RemoteLogin {
            val body = buildJsonObject {
                put("Username", userName)
                put("Pw", password)
            }.toString()
            val res = Http.decode<AuthResult>(Http.request("$baseUrl/Users/AuthenticateByName", "POST", mapOf("Authorization" to authorization(deviceId)), body))
            val info = runCatching { Http.decode<PublicInfo>(Http.request("$baseUrl/System/Info/Public")) }.getOrNull()
            return RemoteLogin(
                serverName = info?.serverName ?: baseUrl,
                userId = res.user.id,
                userName = res.user.name ?: userName,
                token = res.accessToken,
                refreshToken = null,
            )
        }
    }

    @Serializable private class AuthResult(@kotlinx.serialization.SerialName("AccessToken") val accessToken: String, @kotlinx.serialization.SerialName("User") val user: User)
    @Serializable private class User(@kotlinx.serialization.SerialName("Id") val id: String, @kotlinx.serialization.SerialName("Name") val name: String? = null)
    @Serializable private class PublicInfo(@kotlinx.serialization.SerialName("ServerName") val serverName: String? = null)
    @Serializable private class ItemList(
        @kotlinx.serialization.SerialName("Items") val items: List<Item> = emptyList(),
        @kotlinx.serialization.SerialName("TotalRecordCount") val totalRecordCount: Int = 0,
    )
    @Serializable private class Item(
        @kotlinx.serialization.SerialName("Id") val id: String,
        @kotlinx.serialization.SerialName("Name") val name: String = "",
        @kotlinx.serialization.SerialName("CollectionType") val collectionType: String? = null,
        @kotlinx.serialization.SerialName("Album") val album: String? = null,
        @kotlinx.serialization.SerialName("AlbumArtist") val albumArtist: String? = null,
        @kotlinx.serialization.SerialName("Artists") val artists: List<String> = emptyList(),
        @kotlinx.serialization.SerialName("ParentId") val parentId: String? = null,
        @kotlinx.serialization.SerialName("IndexNumber") val indexNumber: Int? = null,
        @kotlinx.serialization.SerialName("ParentIndexNumber") val parentIndexNumber: Int? = null,
        @kotlinx.serialization.SerialName("RunTimeTicks") val runTimeTicks: Long? = null,
        @kotlinx.serialization.SerialName("Overview") val overview: String? = null,
        @kotlinx.serialization.SerialName("ProductionYear") val productionYear: Int? = null,
        @kotlinx.serialization.SerialName("Genres") val genres: List<String> = emptyList(),
        @kotlinx.serialization.SerialName("Chapters") val chapters: List<Chapter> = emptyList(),
        @kotlinx.serialization.SerialName("UserData") val userData: UserData? = null,
        @kotlinx.serialization.SerialName("ImageTags") val imageTags: Map<String, String> = emptyMap(),
    )
    @Serializable private class Chapter(
        @kotlinx.serialization.SerialName("Name") val name: String = "",
        @kotlinx.serialization.SerialName("StartPositionTicks") val startPositionTicks: Long = 0,
    )
    @Serializable private class UserData(
        @kotlinx.serialization.SerialName("PlaybackPositionTicks") val playbackPositionTicks: Long = 0,
        @kotlinx.serialization.SerialName("Played") val played: Boolean = false,
        @kotlinx.serialization.SerialName("LastPlayedDate") val lastPlayedDate: String? = null,
    )
}

/** Pure grouping/progress rules for Jellyfin items, unit tested. */
internal object JellyfinGrouping {
    data class Part(
        val id: String,
        val name: String,
        val album: String?,
        val parentId: String?,
        val disc: Int,
        val track: Int,
        val durationMs: Long,
        val author: String?,
        val overview: String?,
        val year: Int?,
        val genre: String?,
        /** (title, start inside this file). */
        val chapters: List<Pair<String, Long>>,
        val positionMs: Long,
        val played: Boolean,
        val lastPlayed: Long,
        val hasImage: Boolean,
    ) {
        /** Files of one book share a folder and an album name; anything else is its own book. */
        val groupKey: String get() = if (album != null && parentId != null) "$parentId|$album" else id
    }

    fun group(parts: List<Part>): List<List<Part>> =
        parts.groupBy { it.groupKey }.values.map { g -> g.sortedWith(compareBy<Part> { it.disc }.thenBy { it.track }.thenBy { it.name }) }

    /** The file played most recently decides where the listener is. */
    fun progress(group: List<Part>, fileStarts: List<Long>): RemoteProgress? {
        val latest = group.withIndex().filter { it.value.lastPlayed > 0 }.maxByOrNull { it.value.lastPlayed } ?: return null
        val part = latest.value
        val finished = part.played && latest.index == group.lastIndex
        val global = if (part.played) fileStarts[latest.index + 1] else fileStarts[latest.index] + part.positionMs
        return RemoteProgress(global, finished, part.lastPlayed)
    }

    val Part.imageItemId: String get() = if (hasImage || parentId == null) id else parentId
}
