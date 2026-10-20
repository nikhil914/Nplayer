package com.audio.nplayer

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.provider.MediaStore
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat

/** Intents the app reacts to beyond a normal launch. */
object LaunchIntents {
    const val ACTION_RESUME = "com.audio.nplayer.action.RESUME"
    private const val SHORTCUT_RESUME = "resume"

    fun parse(intent: Intent?): LaunchAction? = when (intent?.action) {
        MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH -> LaunchAction.PlayFromSearch(intent.getStringExtra(SearchManager.QUERY).orEmpty())
        ACTION_RESUME -> LaunchAction.Resume
        else -> null
    }

    /** Long-press launcher shortcut: "Resume <book>" (falls back to a generic label). */
    fun updateResumeShortcut(context: Context, bookTitle: String?) {
        val label = bookTitle?.takeIf { it.isNotBlank() } ?: context.getString(R.string.shortcut_resume)
        val shortcut = ShortcutInfoCompat.Builder(context, SHORTCUT_RESUME)
            .setShortLabel(label.take(MAX_SHORT_LABEL))
            .setLongLabel(context.getString(R.string.shortcut_resume_book, label))
            .setIcon(IconCompat.createWithResource(context, R.drawable.ic_shortcut_resume))
            .setIntent(Intent(context, MainActivity::class.java).setAction(ACTION_RESUME))
            .build()
        ShortcutManagerCompat.pushDynamicShortcut(context, shortcut)
    }

    private const val MAX_SHORT_LABEL = 25
}
