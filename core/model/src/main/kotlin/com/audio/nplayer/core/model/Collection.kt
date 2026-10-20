package com.audio.nplayer.core.model

/** A user collection — the audiobook equivalent of a playlist. */
data class BookCollection(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val bookIds: List<Long>,
)
