package com.audio.nplayer.core.scanner

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Localised strings the scanner writes into the database. */
class ScannerStrings @Inject constructor(@ApplicationContext private val context: Context) {
    fun untitledChapter(number: Int): String = context.getString(R.string.scanner_untitled_chapter, number)
}
