package com.audio.nplayer.core.scanner.logic

/** A file or folder as seen by a scan source (SAF tree or MediaStore), Android-free for testing. */
data class ScanNode(
    /** Document/content URI (files) or a stable folder key (folders). */
    val uri: String,
    val name: String,
    val isDirectory: Boolean,
    val mimeType: String? = null,
    val size: Long = 0,
    val lastModified: Long = 0,
    val children: List<ScanNode> = emptyList(),
) {
    val extension: String get() = name.substringAfterLast('.', "").lowercase()

    val isAudio: Boolean
        get() = !isDirectory && !name.startsWith(".") && extension !in NON_AUDIO_EXTENSIONS &&
            (mimeType?.startsWith("audio/") == true || extension in AUDIO_EXTENSIONS)

    val isImage: Boolean
        get() = !isDirectory && (mimeType?.startsWith("image/") == true || extension in IMAGE_EXTENSIONS)

    companion object {
        val AUDIO_EXTENSIONS = setOf("mp3", "m4a", "m4b", "aac", "ogg", "oga", "opus", "flac", "wav", "mka", "mp4", "3gp", "amr")
        /** Playlists/cue sheets often carry an audio MIME type but aren't playable audio. */
        val NON_AUDIO_EXTENSIONS = setOf("m3u", "m3u8", "pls", "cue", "xspf")
        val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp")
    }
}

data class CandidateFile(
    val node: ScanNode,
    /** Path relative to the book folder, '/'-separated ("CD1/01.mp3"); the name for single-file books. */
    val relativePath: String,
)

/** A book found on disk, before metadata extraction. */
data class BookCandidate(
    /** Stable identity: the book folder's URI, or the single file's URI. */
    val sourceUri: String,
    /** Folder name, or file name for single-file books. */
    val name: String,
    val isSingleFile: Boolean,
    /** Audio files in natural path order. */
    val files: List<CandidateFile>,
    /** Images directly inside the book folder (cover candidates). */
    val images: List<ScanNode>,
)
