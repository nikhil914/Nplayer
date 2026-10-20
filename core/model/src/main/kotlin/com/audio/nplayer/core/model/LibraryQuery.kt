package com.audio.nplayer.core.model

enum class LibraryFilter { ALL, IN_PROGRESS, NOT_STARTED, FINISHED, FAVORITES }

enum class LibrarySort { RECENTLY_PLAYED, RECENTLY_ADDED, TITLE, AUTHOR, DURATION, PROGRESS }

enum class LibraryViewMode { LIST, GRID }

/** Grouping tabs (Authors, Narrators, Series, Genres). */
enum class GroupKind { AUTHOR, NARRATOR, SERIES, GENRE }

/** One row of a grouping tab: e.g. an author and their books. */
data class BookGroup(
    val kind: GroupKind,
    val name: String,
    val bookCount: Int,
    /** Cover of the most relevant book, for the row thumbnail. */
    val coverUri: String?,
    val coverTitle: String,
)

/** A file in the Files tab, with its book for context. */
data class FileListItem(
    val fileId: Long,
    val bookId: Long,
    val bookTitle: String,
    val displayName: String,
    val durationMs: Long,
    /** Global start of the file in its book (tap → play the book from here). */
    val globalStartMs: Long,
    val coverUri: String?,
)

/** A chapter matched by search. */
data class ChapterHit(val bookId: Long, val bookTitle: String, val chapterTitle: String, val globalStartMs: Long)

/** Pure, testable library operations (filter, sort, group, search). */
object LibraryQuery {

    fun filter(items: List<BookListItem>, filter: LibraryFilter): List<BookListItem> = when (filter) {
        LibraryFilter.ALL -> items
        LibraryFilter.IN_PROGRESS -> items.filter { it.book.status == BookStatus.IN_PROGRESS }
        LibraryFilter.NOT_STARTED -> items.filter { it.book.status == BookStatus.NOT_STARTED }
        LibraryFilter.FINISHED -> items.filter { it.book.status == BookStatus.FINISHED }
        LibraryFilter.FAVORITES -> items.filter { it.book.isFavorite }
    }

    fun sort(items: List<BookListItem>, sort: LibrarySort): List<BookListItem> {
        val byTitle = compareBy<BookListItem, String>(String.CASE_INSENSITIVE_ORDER) { it.book.title }
        val comparator: Comparator<BookListItem> = when (sort) {
            LibrarySort.RECENTLY_PLAYED -> compareByDescending<BookListItem> { it.book.lastPlayedAt ?: Long.MIN_VALUE }.then(byTitle)
            LibrarySort.RECENTLY_ADDED -> compareByDescending<BookListItem> { it.book.addedAt }.then(byTitle)
            LibrarySort.TITLE -> byTitle
            LibrarySort.AUTHOR -> compareBy<BookListItem, String>(String.CASE_INSENSITIVE_ORDER) { it.book.author ?: "￿" }
                .thenBy { it.book.series ?: "" }.thenBy { it.book.seriesIndex ?: Float.MAX_VALUE }.then(byTitle)
            LibrarySort.DURATION -> compareByDescending<BookListItem> { it.book.totalDurationMs }.then(byTitle)
            LibrarySort.PROGRESS -> compareByDescending<BookListItem> { it.progress }.then(byTitle)
        }
        // Missing books always sink to the bottom.
        return items.sortedWith(compareBy<BookListItem> { it.book.isMissing }.then(comparator))
    }

    /** Last [limit] books in progress, most recently played first. */
    fun continueListening(items: List<BookListItem>, limit: Int = 3): List<BookListItem> =
        items.filter { it.book.status == BookStatus.IN_PROGRESS && !it.book.isMissing && it.book.lastPlayedAt != null }
            .sortedByDescending { it.book.lastPlayedAt }
            .take(limit)

    fun keyOf(book: Book, kind: GroupKind): String? = when (kind) {
        GroupKind.AUTHOR -> book.author
        GroupKind.NARRATOR -> book.narrator
        GroupKind.SERIES -> book.series
        GroupKind.GENRE -> book.genre
    }?.trim()?.takeIf { it.isNotEmpty() }

    fun groups(items: List<BookListItem>, kind: GroupKind): List<BookGroup> =
        items.mapNotNull { item -> keyOf(item.book, kind)?.let { it to item } }
            .groupBy({ it.first.lowercase() }, { it })
            .map { (_, pairs) ->
                val books = pairs.map { it.second }
                val cover = books.firstOrNull { it.book.coverUri != null } ?: books.first()
                BookGroup(kind, pairs.first().first, books.size, cover.book.coverUri, cover.book.title)
            }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })

    /** Books of one group; series are ordered by their index. */
    fun booksIn(items: List<BookListItem>, kind: GroupKind, name: String): List<BookListItem> {
        val matching = items.filter { keyOf(it.book, kind)?.equals(name, ignoreCase = true) == true }
        return if (kind == GroupKind.SERIES) {
            matching.sortedWith(compareBy<BookListItem> { it.book.seriesIndex ?: Float.MAX_VALUE }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.book.title })
        } else {
            sort(matching, LibrarySort.TITLE)
        }
    }

    /** Case- and accent-insensitive "contains" on every word of the query. */
    fun matches(text: String?, query: String): Boolean {
        if (text.isNullOrBlank()) return false
        val haystack = normalize(text)
        return normalize(query).split(' ').filter { it.isNotEmpty() }.all { haystack.contains(it) }
    }

    fun normalize(s: String): String =
        java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .lowercase()
            .trim()
}

/** A user collection as listed in the Collections tab. */
data class CollectionSummary(val id: Long, val name: String, val bookCount: Int, val coverUri: String?)

/** Editable book details (Edit details screen). */
data class BookDetailsEdit(
    val title: String,
    val author: String?,
    val narrator: String?,
    val series: String?,
    val seriesIndex: Float?,
    val coverUri: String?,
    val coverChanged: Boolean,
)

/** Remembered Library choices. */
data class LibraryPrefs(
    val filter: LibraryFilter = LibraryFilter.ALL,
    val sort: LibrarySort = LibrarySort.RECENTLY_PLAYED,
    val viewMode: LibraryViewMode = LibraryViewMode.LIST,
)
