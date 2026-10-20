package com.audio.nplayer.core.model

/** Library pill tabs; order and visibility are user-configurable (Settings → Manage tabs). */
enum class LibraryTab {
    BOOKS, AUTHORS, NARRATORS, SERIES, GENRES, FOLDERS, COLLECTIONS, FILES;

    companion object {
        val Default: List<LibraryTab> = entries.toList()
    }
}
