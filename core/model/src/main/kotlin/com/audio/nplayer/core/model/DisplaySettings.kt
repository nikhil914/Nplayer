package com.audio.nplayer.core.model

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Subset of settings the theme host needs. The full settings model arrives in M7. */
data class DisplaySettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val trueBlack: Boolean = false,
    val dynamicColor: Boolean = false,
)
