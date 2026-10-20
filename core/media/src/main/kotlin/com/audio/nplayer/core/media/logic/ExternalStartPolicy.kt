package com.audio.nplayer.core.media.logic

/**
 * "Allow external devices to start playback". When off, Bluetooth devices, cars connecting
 * over Bluetooth and other apps can still pause, seek and skip, but cannot *start* playback
 * (e.g. a car stereo auto-playing on connect). The app itself, the system media controls
 * and Android Auto / Automotive (deliberate taps on a car screen) are always allowed.
 */
object ExternalStartPolicy {
    enum class Caller { APP, SYSTEM_UI, CAR_SCREEN, EXTERNAL }

    fun allowsPlay(caller: Caller, allowExternal: Boolean, alreadyPlaying: Boolean): Boolean =
        allowExternal || alreadyPlaying || caller != Caller.EXTERNAL

    /** Resumption = starting the last book from nothing (media button while the app is closed). */
    fun allowsResumption(caller: Caller, allowExternal: Boolean): Boolean =
        allowExternal || caller != Caller.EXTERNAL
}
