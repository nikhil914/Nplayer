package com.audio.nplayer.core.scanner.metadata

import com.audio.nplayer.core.scanner.logic.FileTags
import com.audio.nplayer.core.scanner.logic.RawChapter

/** Everything the scanner reads from one audio file. */
class AudioMetadata(
    val durationMs: Long,
    val tags: FileTags,
    val trackNumber: Int?,
    val discNumber: Int?,
    val chapters: List<RawChapter>,
    /** Embedded cover art bytes (APIC / covr / FLAC PICTURE), if any. */
    val artwork: ByteArray?,
)
