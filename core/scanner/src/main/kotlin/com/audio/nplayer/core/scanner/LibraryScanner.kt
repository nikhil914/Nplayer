package com.audio.nplayer.core.scanner

import kotlinx.coroutines.flow.Flow

/** Scans SAF roots / MediaStore into the library. Implemented in M2 (WorkManager-backed). */
interface LibraryScanner {
    val state: Flow<ScanState>
    fun requestScan(full: Boolean = false)
}

sealed interface ScanState {
    data object Idle : ScanState
    data class Running(val booksFound: Int, val filesProcessed: Int) : ScanState
    data class Failed(val reason: String) : ScanState
}
