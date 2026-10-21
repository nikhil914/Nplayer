package com.audio.nplayer.core.model

/** A place books are scanned from. */
data class LibraryRoot(
    val id: Long,
    /** SAF tree URI, or [MEDIASTORE_URI] for the device-storage source. */
    val uri: String,
    val displayName: String,
    val type: LibraryRootType,
    val addedAt: Long,
    /** Persisted permission was revoked or the volume is gone — show "Reconnect folder". */
    val accessLost: Boolean,
) {
    companion object {
        const val MEDIASTORE_URI = "chapter://mediastore"
    }
}

enum class LibraryRootType {
    SAF_TREE,
    MEDIASTORE,
    /** Books streamed from a Jellyfin server (M13). */
    JELLYFIN,
    /** Books streamed from an Audiobookshelf server (M13). */
    AUDIOBOOKSHELF,
    ;

    val isRemote: Boolean get() = this == JELLYFIN || this == AUDIOBOOKSHELF
}
