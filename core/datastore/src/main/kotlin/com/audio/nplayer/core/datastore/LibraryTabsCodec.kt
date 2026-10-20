package com.audio.nplayer.core.datastore

import com.audio.nplayer.core.model.LibraryTab

/** Stores visible tabs as "BOOKS,SERIES,…". Unknown names are dropped; Books is always first. */
internal object LibraryTabsCodec {
    fun encode(tabs: List<LibraryTab>): String = normalize(tabs).joinToString(",") { it.name }

    fun decode(value: String?): List<LibraryTab> {
        if (value.isNullOrBlank()) return LibraryTab.Default
        val tabs = value.split(',').mapNotNull { name -> LibraryTab.entries.firstOrNull { it.name == name.trim() } }
        return normalize(tabs)
    }

    private fun normalize(tabs: List<LibraryTab>): List<LibraryTab> =
        listOf(LibraryTab.BOOKS) + tabs.distinct().filter { it != LibraryTab.BOOKS }
}
