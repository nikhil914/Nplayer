package com.audio.nplayer.core.media.logic

/** Whether playback starting now should start the sleep timer by itself. */
object AutoSleepRule {
    /** [from] and [until] are minutes after midnight; the window may wrap (22:00–05:00). */
    fun inWindow(nowMinute: Int, from: Int, until: Int): Boolean = when {
        from == until -> true // a 24-hour window
        from < until -> nowMinute in from until until
        else -> nowMinute >= from || nowMinute < until
    }

    fun shouldStart(enabled: Boolean, timerActive: Boolean, nowMinute: Int, from: Int, until: Int): Boolean =
        enabled && !timerActive && inWindow(nowMinute, from, until)
}
