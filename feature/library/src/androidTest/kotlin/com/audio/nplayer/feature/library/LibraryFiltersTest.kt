package com.audio.nplayer.feature.library

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.core.model.LibraryFilter
import com.audio.nplayer.core.model.LibraryPrefs
import com.audio.nplayer.core.scanner.ScanState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LibraryFiltersTest {

    @get:Rule val rule = createComposeRule()

    private var state by mutableStateOf(LibraryUiState(allBooks = PreviewBooks, scan = ScanState.Idle, hasRoots = true))
    private val toggled = mutableListOf<Long>()

    private fun show() = rule.setContent {
        ChapterTheme {
            LibraryScreen(
                state = state,
                navigation = LibraryNavigation(),
                actions = LibraryActionsUi(
                    onFilter = { state = state.copy(prefs = state.prefs.copy(filter = it)) },
                    onToggleSelect = { toggled += it },
                ),
            )
        }
    }

    // "Harbour Lights" is the only not-started book with an author, so it never shows in Continue listening.
    private fun harbourLights() = rule.onNodeWithContentDescription("Harbour Lights", substring = true)

    /** On a phone the rows sit below the large title, so scroll the list to the row first. */
    private fun scrollToHarbourLights() =
        rule.onNodeWithTag(BOOK_COLLECTION_TAG).performScrollToNode(hasContentDescription("Harbour Lights", substring = true))

    @Test
    fun filterChipsNarrowTheList() {
        show()
        scrollToHarbourLights()
        harbourLights().assertIsDisplayed()

        rule.onNodeWithTag(BOOK_COLLECTION_TAG).performScrollToIndex(0)
        // The chip carries a count ("In progress · 2") once any book is in progress.
        rule.onNodeWithText("In progress", substring = true).performClick()
        rule.waitForIdle()
        assertEquals(LibraryFilter.IN_PROGRESS, state.prefs.filter)
        harbourLights().assertDoesNotExist()

        // Chips scroll sideways on narrow screens; bring the chip into view first.
        rule.onNodeWithTag(FILTER_ROW_TAG).performScrollToNode(hasText("Not started"))
        rule.onNodeWithText("Not started").performClick()
        scrollToHarbourLights()
        harbourLights().assertIsDisplayed()
    }

    @Test
    fun filterWithNoMatchesShowsAnEmptyState() {
        state = state.copy(prefs = LibraryPrefs(filter = LibraryFilter.FINISHED))
        show()
        rule.onNodeWithText("No books match this filter").assertIsDisplayed()
        rule.onNodeWithText("All").performClick()
        scrollToHarbourLights()
        harbourLights().assertIsDisplayed()
    }

    @Test
    fun longPressStartsSelection() {
        show()
        scrollToHarbourLights()
        harbourLights().performSemanticsAction(SemanticsActions.OnLongClick)
        assertEquals(listOf(2L), toggled)
    }
}
