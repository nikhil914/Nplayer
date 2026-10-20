package com.audio.nplayer.feature.library

import androidx.lifecycle.SavedStateHandle
import com.audio.nplayer.core.model.LibraryTab
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryViewModelTest {

    @Test
    fun `defaults to the Books tab`() {
        val vm = LibraryViewModel(SavedStateHandle())
        assertEquals(LibraryTab.BOOKS, vm.uiState.value.selectedTab)
    }

    @Test
    fun `selected tab survives process death via SavedStateHandle`() {
        val handle = SavedStateHandle()
        LibraryViewModel(handle).selectTab(LibraryTab.SERIES)
        val restored = LibraryViewModel(handle)
        assertEquals(LibraryTab.SERIES, restored.uiState.value.selectedTab)
    }
}
