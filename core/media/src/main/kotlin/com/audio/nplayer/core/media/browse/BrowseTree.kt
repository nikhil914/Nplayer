package com.audio.nplayer.core.media.browse

import com.audio.nplayer.core.model.Book
import com.audio.nplayer.core.model.BookStatus
import com.audio.nplayer.core.model.LibraryQuery

/**
 * The library as Android Auto, the system media UI and other browsers see it:
 *
 *     root
 *     ├── Continue listening   (in-progress books, most recent first)
 *     ├── Books                (all books, by title)
 *     ├── Authors → author → books
 *     └── Collections → collection → books
 *
 * Android Auto shows at most four root tabs, so the root has exactly four.
 */
sealed interface BrowseNode {
    val id: String

    data object Root : BrowseNode { override val id = "root" }
    data object ContinueListening : BrowseNode { override val id = "node:continue" }
    data object Books : BrowseNode { override val id = "node:books" }
    data object Authors : BrowseNode { override val id = "node:authors" }
    data object Collections : BrowseNode { override val id = "node:collections" }
    data class Author(val name: String) : BrowseNode { override val id = "$AUTHOR_PREFIX$name" }
    data class Collection(val collectionId: Long) : BrowseNode { override val id = "$COLLECTION_PREFIX$collectionId" }

    companion object {
        private const val AUTHOR_PREFIX = "author:"
        private const val COLLECTION_PREFIX = "collection:"

        val tabs: List<BrowseNode> = listOf(ContinueListening, Books, Authors, Collections)

        fun parse(id: String): BrowseNode? = when {
            id == Root.id -> Root
            id.startsWith(AUTHOR_PREFIX) -> Author(id.removePrefix(AUTHOR_PREFIX))
            id.startsWith(COLLECTION_PREFIX) -> id.removePrefix(COLLECTION_PREFIX).toLongOrNull()?.let(::Collection)
            else -> tabs.firstOrNull { it.id == id }
        }
    }
}

/** Pure selection rules behind the browse tree and voice search. */
object BrowseRules {
    const val CONTINUE_LIMIT = 10

    fun continueListening(books: List<Book>): List<Book> = books
        .filter { it.status == BookStatus.IN_PROGRESS && it.lastPlayedAt != null }
        .sortedByDescending { it.lastPlayedAt }
        .take(CONTINUE_LIMIT)

    fun byTitle(books: List<Book>): List<Book> = books.sortedBy { LibraryQuery.normalize(it.title) }

    /** Distinct authors (case-insensitive) with their book counts, alphabetical. */
    fun authors(books: List<Book>): List<Pair<String, Int>> = books
        .mapNotNull { b -> b.author?.takeIf { it.isNotBlank() } }
        .groupBy { it.lowercase() }
        .map { (_, names) -> names.first() to names.size }
        .sortedBy { LibraryQuery.normalize(it.first) }

    fun byAuthor(books: List<Book>, author: String): List<Book> =
        byTitle(books.filter { it.author.equals(author, ignoreCase = true) })

    /**
     * Voice / Auto search. Title matches rank first, then author, narrator and series;
     * within a rank the most recently played book wins ("play The Hobbit" resumes it).
     */
    fun search(books: List<Book>, query: String): List<Book> {
        if (query.isBlank()) return emptyList()
        fun rank(b: Book): Int? = when {
            LibraryQuery.matches(b.title, query) -> 0
            LibraryQuery.matches(b.author, query) -> 1
            LibraryQuery.matches(b.narrator, query) -> 2
            LibraryQuery.matches(b.series, query) -> 3
            else -> null
        }
        return books.mapNotNull { b -> rank(b)?.let { it to b } }
            .sortedWith(compareBy<Pair<Int, Book>> { it.first }.thenByDescending { it.second.lastPlayedAt ?: 0 })
            .map { it.second }
    }

    fun <T> page(items: List<T>, page: Int, pageSize: Int): List<T> {
        if (pageSize <= 0 || page < 0) return items
        val from = (page.toLong() * pageSize).coerceAtMost(items.size.toLong()).toInt()
        return items.subList(from, (from.toLong() + pageSize).coerceAtMost(items.size.toLong()).toInt())
    }
}
