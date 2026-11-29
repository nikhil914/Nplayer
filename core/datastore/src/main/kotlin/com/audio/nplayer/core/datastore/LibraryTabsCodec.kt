package com.audio.nplayer.core.datastore

import com.audio.nplayer.core.model.LibraryTab

/**
 * Stores visible tabs as "BOOKS,SERIES,…". Unknown names are dropped; Books is always first.
 *
 * Migration (redesign N3): nothing stored, or exactly the old eight-tab default, means the user
 * never customised their tabs, so they get the new four. Any other stored set is kept as it is.
 */
internal object LibraryTabsCodec {
    fun encode(tabs: List<LibraryTab>): String = normalize(tabs).joinToString(",") { it.name }

    fun decode(value: String?): List<LibraryTab> {
        if (value.isNullOrBlank()) return LibraryTab.Default
        val tabs = normalize(value.split(',').mapNotNull { name -> LibraryTab.entries.firstOrNull { it.name == name.trim() } })
        return if (tabs == LibraryTab.Legacy) LibraryTab.Default else tabs
    }

    private fun normalize(tabs: List<LibraryTab>): List<LibraryTab> =
        listOf(LibraryTab.BOOKS) + tabs.distinct().filter { it != LibraryTab.BOOKS }
}
