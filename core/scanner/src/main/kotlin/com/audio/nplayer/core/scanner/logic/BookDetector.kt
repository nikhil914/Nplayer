package com.audio.nplayer.core.scanner.logic

/**
 * Turns a scanned root into books.
 *
 * - An audio file directly in the root is a book on its own (M4B/M4A/MP3 with chapters).
 * - Each subfolder of the root that contains audio is a book; nested folders such as
 *   CD1/, CD2/ belong to it and are merged in natural path order.
 * - A subfolder with no audio of its own whose subfolders are *not* disc-like
 *   (e.g. "Author/Book A", "Author/Book B") is treated as a grouping folder: each of its
 *   subfolders is detected as a book by the same rules.
 */
object BookDetector {

    private val DISC_LIKE = Regex(
        """^\s*(cd|disc|disk|part|pt|vol(ume)?|side|teil|tape)?\s*[-_.#]?\s*\d+([\s\-_.:].*)?$""",
        RegexOption.IGNORE_CASE,
    )

    fun isDiscLike(folderName: String): Boolean = DISC_LIKE.matches(folderName)

    fun detect(root: ScanNode): List<BookCandidate> {
        val result = mutableListOf<BookCandidate>()
        for (child in root.children.visible().sortedWith(compareBy(NaturalOrder) { it.name })) {
            when {
                child.isAudio -> result += singleFileBook(child)
                child.isDirectory -> result += detectFolder(child)
            }
        }
        return result
    }

    private fun detectFolder(dir: ScanNode): List<BookCandidate> {
        if (!containsAudio(dir)) return emptyList()
        val children = dir.children.visible()
        val hasDirectAudio = children.any { it.isAudio }
        val audioSubDirs = children.filter { it.isDirectory && containsAudio(it) }
        val isOneBook = hasDirectAudio || audioSubDirs.all { isDiscLike(it.name) }
        return if (isOneBook) {
            listOf(folderBook(dir))
        } else {
            audioSubDirs.sortedWith(compareBy(NaturalOrder) { it.name }).flatMap(::detectFolder)
        }
    }

    private fun folderBook(dir: ScanNode): BookCandidate {
        val files = mutableListOf<CandidateFile>()
        collectAudio(dir, prefix = "", into = files)
        return BookCandidate(
            sourceUri = dir.uri,
            name = dir.name,
            isSingleFile = false,
            files = files.sortedWith(compareBy(NaturalOrder.paths) { it.relativePath }),
            images = dir.children.visible().filter { it.isImage },
        )
    }

    private fun singleFileBook(file: ScanNode) = BookCandidate(
        sourceUri = file.uri,
        name = file.name,
        isSingleFile = true,
        files = listOf(CandidateFile(file, file.name)),
        images = emptyList(),
    )

    private fun collectAudio(dir: ScanNode, prefix: String, into: MutableList<CandidateFile>) {
        for (child in dir.children.visible()) {
            when {
                child.isAudio -> into += CandidateFile(child, prefix + child.name)
                child.isDirectory -> collectAudio(child, "$prefix${child.name}/", into)
            }
        }
    }

    private fun containsAudio(node: ScanNode): Boolean =
        node.children.visible().any { it.isAudio || (it.isDirectory && containsAudio(it)) }

    private fun List<ScanNode>.visible() = filter { !it.name.startsWith(".") }
}
