package com.audio.nplayer.core.remote

/** One signed-in home server. Implementations are cheap to create per sync. */
internal interface ServerClient {
    /** Every audiobook the user can see, with files, chapters and the user's progress. */
    suspend fun books(): List<RemoteBook>
    suspend fun reportProgress(update: ProgressUpdate)
    /** Headers for streaming files and loading covers. */
    fun authHeaders(): Map<String, String>
}
