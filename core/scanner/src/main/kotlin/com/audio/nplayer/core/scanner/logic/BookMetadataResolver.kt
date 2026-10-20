package com.audio.nplayer.core.scanner.logic

/** Tags of one file, as cached in the database. */
data class FileTags(
    val title: String? = null,
    val album: String? = null,
    val artist: String? = null,
    val albumArtist: String? = null,
    val composer: String? = null,
    val genre: String? = null,
    val year: Int? = null,
    val description: String? = null,
)

data class ResolvedBookMetadata(
    val title: String,
    val author: String?,
    val narrator: String?,
    val genre: String?,
    val year: Int?,
    val description: String?,
)

/**
 * Metadata priority (user edits are applied by the caller):
 * embedded tags (album = title, album artist / artist = author, composer = narrator)
 * → folder name "Author - Title". Book-level values are the most common across files.
 */
object BookMetadataResolver {

    fun resolve(candidateName: String, isSingleFile: Boolean, tags: List<FileTags>): ResolvedBookMetadata {
        val (folderAuthor, folderTitle) = NameCleaner.parseFolderName(candidateName)
        val album = mode(tags.map { it.album })
        val singleTitle = if (isSingleFile) mode(tags.map { it.title }) else null
        return ResolvedBookMetadata(
            title = album ?: singleTitle ?: folderTitle,
            author = mode(tags.map { it.albumArtist }) ?: mode(tags.map { it.artist }) ?: folderAuthor,
            narrator = mode(tags.map { it.composer }),
            genre = mode(tags.map { it.genre }),
            year = tags.mapNotNull { it.year }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key,
            description = tags.firstNotNullOfOrNull { NameCleaner.meaningful(it.description) },
        )
    }

    /** Most frequent meaningful value; ties go to the earliest file. */
    private fun mode(values: List<String?>): String? {
        val clean = values.mapNotNull(NameCleaner::meaningful)
        if (clean.isEmpty()) return null
        val counts = clean.groupingBy { it }.eachCount()
        val max = counts.values.max()
        return clean.first { counts[it] == max }
    }
}
