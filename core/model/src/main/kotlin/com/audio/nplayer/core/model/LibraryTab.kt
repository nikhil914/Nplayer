package com.audio.nplayer.core.model

/**
 * Library tabs. Stored by [name], so names never change: COLLECTIONS is shown as "Shelves" and
 * PEOPLE holds authors and narrators behind one toggle (redesign N3, N4).
 */
enum class LibraryTab {
    BOOKS, AUTHORS, NARRATORS, SERIES, GENRES, FOLDERS, COLLECTIONS, FILES, PEOPLE;

    companion object {
        /** Books · Series · People · Shelves. Genres and Folders live in Search › Browse; Files is opt-in. */
        val Default: List<LibraryTab> = listOf(BOOKS, SERIES, PEOPLE, COLLECTIONS)

        /** Tab set every user had before the redesign (all eight, in this order). */
        val Legacy: List<LibraryTab> = listOf(BOOKS, AUTHORS, NARRATORS, SERIES, GENRES, FOLDERS, COLLECTIONS, FILES)
    }
}
