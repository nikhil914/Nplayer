package com.audio.nplayer.core.scanner

import kotlinx.coroutines.flow.Flow

/** Scans library roots (SAF trees / MediaStore) into the database. WorkManager-backed. */
interface LibraryScanner {
    val state: Flow<ScanState>

    /**
     * @param full re-read every file instead of only new/changed ones.
     * @param userStarted the user asked for this scan. Only then may a long scan show a progress
     *   notification as a foreground service; automatic scans run as plain background work.
     */
    fun requestScan(full: Boolean = false, userStarted: Boolean = true)
}

sealed interface ScanState {
    data object Idle : ScanState
    data class Running(val booksFound: Int, val filesProcessed: Int) : ScanState
    data class Failed(val reason: String) : ScanState
}

data class ScanProgress(val booksFound: Int, val filesProcessed: Int)
