package com.audio.nplayer.core.model

/**
 * A book is the unit of the library: a folder of audio files, or a single M4B/M4A/MP3.
 * URIs are kept as strings so this module stays free of android.net.Uri.
 */
data class Book(
    val id: Long,
    val title: String,
    val author: String?,
    val narrator: String?,
    val series: String?,
    val seriesIndex: Float?,
    val genre: String?,
    val year: Int?,
    val description: String?,
    /** Tree/document URI of the book folder, or of the single file. */
    val rootUri: String,
    val coverUri: String?,
    val totalDurationMs: Long,
    val addedAt: Long,
    val lastPlayedAt: Long?,
    val status: BookStatus,
    /** null = use the global default speed. */
    val playbackSpeed: Float?,
    val isFavorite: Boolean,
    val isMissing: Boolean,
    /** The library folder (or device storage) this book was found in. */
    val libraryRootId: Long = 0,
    /** The listener's own rating (1–5) and note. */
    val rating: Int? = null,
    val reviewNote: String? = null,
)

enum class BookStatus { NOT_STARTED, IN_PROGRESS, FINISHED }
