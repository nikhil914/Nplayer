package com.audio.nplayer.core.remote

import com.audio.nplayer.core.database.dao.RemoteServerDao
import com.audio.nplayer.core.model.LibraryRootType
import com.audio.nplayer.core.model.StreamAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Adds the right sign-in header to requests for a signed-in server's files. Called on player
 * and decoder threads, so it answers from memory; [reload] after any sign-in change.
 */
@Singleton
class RemoteStreamAuth @Inject constructor(
    private val servers: RemoteServerDao,
    private val tokens: TokenCipher,
) : StreamAuth {
    private class Entry(val baseUrl: String, val headers: Map<String, String>)

    @Volatile private var entries: List<Entry>? = null

    override fun headersFor(uri: String): Map<String, String> {
        if (!uri.startsWith("http")) return emptyMap()
        val list = entries ?: runBlocking(Dispatchers.IO) { load() } // first call only, never on main
        return list.firstOrNull { uri.startsWith(it.baseUrl + "/") }?.headers.orEmpty()
    }

    suspend fun reload() {
        withContext(Dispatchers.IO) { load() }
    }

    private suspend fun load(): List<Entry> = servers.getAll().mapNotNull { s ->
        val token = tokens.decrypt(s.token) ?: return@mapNotNull null
        val headers = when (s.type) {
            LibraryRootType.JELLYFIN.name -> mapOf("Authorization" to JellyfinClient.authorization(s.deviceId, token))
            else -> mapOf("Authorization" to "Bearer $token")
        }
        Entry(s.baseUrl, headers)
    }.also { entries = it }
}
