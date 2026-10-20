package com.audio.nplayer.feature.settings.tabs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.audio.nplayer.core.datastore.SettingsRepository
import com.audio.nplayer.core.model.LibraryTab
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** One row of Manage tabs: visible tabs first (in order), then the hidden ones. */
data class TabRow(val tab: LibraryTab, val visible: Boolean)

@HiltViewModel
class ManageTabsViewModel @Inject constructor(private val settings: SettingsRepository) : ViewModel() {

    val rows: StateFlow<List<TabRow>> = settings.libraryTabs
        .map(::toRows)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), toRows(LibraryTab.Default))

    fun setVisible(tab: LibraryTab, visible: Boolean) = save(TabsEditor.setVisible(visibleTabs(), tab, visible))

    fun move(tab: LibraryTab, by: Int) = save(TabsEditor.move(visibleTabs(), tab, by))

    fun reset() = save(LibraryTab.Default)

    private fun visibleTabs() = rows.value.filter { it.visible }.map { it.tab }

    private fun save(tabs: List<LibraryTab>) {
        viewModelScope.launch { settings.setLibraryTabs(tabs) }
    }

    private fun toRows(visible: List<LibraryTab>): List<TabRow> =
        visible.map { TabRow(it, true) } + LibraryTab.entries.filter { it !in visible }.map { TabRow(it, false) }
}

/** Pure list edits; Books is always first and visible. */
object TabsEditor {
    fun setVisible(visible: List<LibraryTab>, tab: LibraryTab, show: Boolean): List<LibraryTab> = when {
        tab == LibraryTab.BOOKS -> visible
        show && tab !in visible -> visible + tab
        !show -> visible - tab
        else -> visible
    }

    fun move(visible: List<LibraryTab>, tab: LibraryTab, by: Int): List<LibraryTab> {
        val from = visible.indexOf(tab)
        if (from <= 0) return visible // not visible, or Books
        val to = (from + by).coerceIn(1, visible.lastIndex)
        if (to == from) return visible
        return visible.toMutableList().apply { add(to, removeAt(from)) }
    }
}
