package com.audio.nplayer.core.scanner.logic

/** Minimal per-file facts needed to order a book's files. */
interface OrderableFile {
    val relativePath: String
    val trackNumber: Int?
    val discNumber: Int?
}

object FileOrdering {

    private val FIRST_NUMBER = Regex("""\d+""")

    /**
     * Natural path order, unless file names are ambiguous (some have no number, or numbers
     * repeat across files) *and* every file carries a track number — then disc/track order wins.
     */
    fun <T : OrderableFile> order(files: List<T>): List<T> {
        val natural = files.sortedWith(compareBy(NaturalOrder.paths) { it.relativePath })
        if (files.size < 2 || !isAmbiguous(files) || files.any { it.trackNumber == null }) return natural
        return files.sortedWith(
            compareBy<T>({ it.discNumber ?: 0 }, { it.trackNumber })
                .thenComparing(compareBy(NaturalOrder.paths) { it.relativePath }),
        )
    }

    fun isAmbiguous(files: List<OrderableFile>): Boolean {
        val numbers = files.map { f -> FIRST_NUMBER.find(f.relativePath.substringAfterLast('/'))?.value?.trimStart('0') }
        if (numbers.any { it == null }) return true
        // Same number in the same folder (e.g. "01.mp3" in CD1/ and CD2/ is fine; two "01"s side by side are not).
        val keys = files.zip(numbers) { f, n -> f.relativePath.substringBeforeLast('/', "") + "#" + n }
        return keys.toSet().size < keys.size
    }
}
