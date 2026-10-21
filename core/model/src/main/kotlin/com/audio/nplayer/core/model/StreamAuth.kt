package com.audio.nplayer.core.model

/**
 * Request headers for streaming a book file (sign-in token of the home server it lives on).
 * Tokens are never stored in file URIs, so a new sign-in doesn't invalidate the library.
 */
fun interface StreamAuth {
    /** Empty for local files and unknown hosts. */
    fun headersFor(uri: String): Map<String, String>
}
