package com.audio.nplayer.widget

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.audio.nplayer.core.media.PlaybackSnapshot

/** The widget's persisted copy of [PlaybackSnapshot] (survives the app process being killed). */
internal object WidgetState {
    private val BOOK_ID = longPreferencesKey("book_id")
    private val TITLE = stringPreferencesKey("title")
    private val AUTHOR = stringPreferencesKey("author")
    private val CHAPTER = stringPreferencesKey("chapter")
    private val COVER = stringPreferencesKey("cover")
    private val PLAYING = booleanPreferencesKey("playing")
    private val PROGRESS = floatPreferencesKey("progress")
    private val BACK = intPreferencesKey("back_s")
    private val FORWARD = intPreferencesKey("forward_s")

    fun write(prefs: MutablePreferences, s: PlaybackSnapshot?) {
        if (s == null) {
            // Nothing loaded: keep the last book on screen but show it paused.
            prefs[PLAYING] = false
            return
        }
        prefs[BOOK_ID] = s.bookId
        prefs[TITLE] = s.bookTitle
        prefs.setOrRemove(AUTHOR, s.author)
        prefs.setOrRemove(CHAPTER, s.chapterTitle)
        prefs.setOrRemove(COVER, s.coverUri)
        prefs[PLAYING] = s.isPlaying
        prefs[PROGRESS] = s.progress
        prefs[BACK] = s.skipBackSeconds
        prefs[FORWARD] = s.skipForwardSeconds
    }

    fun read(prefs: Preferences): PlaybackSnapshot? {
        val id = prefs[BOOK_ID] ?: return null
        return PlaybackSnapshot(
            bookId = id,
            bookTitle = prefs[TITLE].orEmpty(),
            author = prefs[AUTHOR],
            chapterTitle = prefs[CHAPTER],
            coverUri = prefs[COVER],
            isPlaying = prefs[PLAYING] ?: false,
            progress = prefs[PROGRESS] ?: 0f,
            skipBackSeconds = prefs[BACK] ?: DEFAULT_SKIP_S,
            skipForwardSeconds = prefs[FORWARD] ?: DEFAULT_SKIP_S,
        )
    }

    private fun MutablePreferences.setOrRemove(key: Preferences.Key<String>, value: String?) {
        if (value == null) remove(key) else this[key] = value
    }

    const val DEFAULT_SKIP_S = 30
}
