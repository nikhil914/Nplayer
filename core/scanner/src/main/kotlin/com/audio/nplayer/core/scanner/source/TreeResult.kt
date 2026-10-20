package com.audio.nplayer.core.scanner.source

import com.audio.nplayer.core.scanner.logic.ScanNode

sealed interface TreeResult {
    data class Ok(val root: ScanNode) : TreeResult
    /** Persisted permission revoked → "Reconnect folder". */
    data object AccessLost : TreeResult
    /** Volume removed / folder deleted → books marked missing, progress kept. */
    data object Unavailable : TreeResult
}
