package com.audio.nplayer.core.model

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Subset of settings the theme host needs. The full settings model arrives in M7. */
data class DisplaySettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val trueBlack: Boolean = false,
    val dynamicColor: Boolean = false,
    /** Now Playing background: flat black instead of the cover-colour gradient. */
    val blackStage: Boolean = false,
    /** "Open app on: Library" instead of Home (redesign N2). */
    val openOnLibrary: Boolean = false,
)
