package com.audio.nplayer.core.model

data class Bookmark(
    val id: Long,
    val bookId: Long,
    val fileId: Long,
    val positionMs: Long,
    val globalPositionMs: Long,
    val title: String?,
    val note: String?,
    val createdAt: Long,
)
