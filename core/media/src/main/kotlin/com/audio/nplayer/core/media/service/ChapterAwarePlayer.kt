package com.audio.nplayer.core.media.service

import androidx.annotation.OptIn
import androidx.media3.common.FlagSet
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import com.audio.nplayer.core.media.MediaExtras.bookDurationMs
import com.audio.nplayer.core.media.MediaExtras.bookId
import com.audio.nplayer.core.media.MediaExtras.fileStartMs
import com.audio.nplayer.core.media.logic.ChapterNavigation
import com.audio.nplayer.core.model.Chapter
import com.audio.nplayer.core.model.indexAtGlobal
import java.util.concurrent.CopyOnWriteArraySet

/**
 * What every controller (app, notification, lock screen, headset, Bluetooth, Auto, Wear) sees.
 * - Previous/Next act on chapters (embedded or file-based), not files.
 * - Skip back/forward move across file boundaries on the global timeline.
 * - Metadata title/track number reflect the current chapter, updated at chapter boundaries.
 * - [beforeResume] runs before playback resumes (auto-rewind).
 */
@OptIn(UnstableApi::class)
class ChapterAwarePlayer(player: Player) : ForwardingPlayer(player) {

    var chapters: List<Chapter> = emptyList()
        private set
    var chaptersBookId: Long? = null
        private set
    var skipBackMs: Long = PlayerFactory.SKIP_MS
    var skipForwardMs: Long = PlayerFactory.SKIP_MS
    var beforeResume: (() -> Unit)? = null

    private val listeners = CopyOnWriteArraySet<Player.Listener>()
    private var lastChapterIndex = -1

    fun setChapters(bookId: Long, chapters: List<Chapter>) {
        chaptersBookId = bookId
        this.chapters = chapters.sortedBy { it.globalStartMs }
        notifyChapterChange(force = true)
    }

    /** Chapters only apply while their book is the one loaded. */
    private fun activeChapters(): List<Chapter> =
        if (chaptersBookId != null && chaptersBookId == currentBookId()) chapters else emptyList()

    fun currentBookId(): Long? = currentMediaItem?.mediaMetadata?.extras.bookId()

    fun globalPosition(): Long = (currentMediaItem?.mediaMetadata?.extras.fileStartMs()) + currentPosition.coerceAtLeast(0)

    fun bookDuration(): Long = currentMediaItem?.mediaMetadata?.extras.bookDurationMs()

    fun currentChapterIndex(): Int = activeChapters().indexAtGlobal(globalPosition())

    /** Global end of the chapter playing now; without chapters, the end of the current file. */
    fun currentChapterEndMs(): Long? {
        val chapters = activeChapters()
        chapters.getOrNull(chapters.indexAtGlobal(globalPosition()))?.let { return it.globalEndMs }
        val fileDuration = duration
        if (fileDuration == androidx.media3.common.C.TIME_UNSET) return null
        return currentMediaItem?.mediaMetadata?.extras.fileStartMs() + fileDuration
    }

    fun seekToGlobal(globalMs: Long) {
        if (mediaItemCount == 0) return
        val total = bookDuration()
        val target = if (total > 0) globalMs.coerceIn(0, total) else globalMs.coerceAtLeast(0)
        var index = 0
        for (i in 0 until mediaItemCount) {
            if (getMediaItemAt(i).mediaMetadata.extras.fileStartMs() <= target) index = i else break
        }
        super.seekTo(index, target - getMediaItemAt(index).mediaMetadata.extras.fileStartMs())
        notifyChapterChange()
    }

    // ---- Chapter navigation ----
    override fun seekToNext() = nextChapterOr { super.seekToNext() }
    override fun seekToNextMediaItem() = nextChapterOr { super.seekToNextMediaItem() }
    override fun seekToPrevious() = previousChapterOr { super.seekToPrevious() }
    override fun seekToPreviousMediaItem() = previousChapterOr { super.seekToPreviousMediaItem() }

    private inline fun nextChapterOr(fallback: () -> Unit) {
        val chapters = activeChapters()
        if (chapters.isEmpty()) return fallback()
        ChapterNavigation.nextTarget(chapters, globalPosition())?.let(::seekToGlobal)
    }

    private inline fun previousChapterOr(fallback: () -> Unit) {
        val chapters = activeChapters()
        if (chapters.isEmpty()) return fallback()
        seekToGlobal(ChapterNavigation.previousTarget(chapters, globalPosition()))
    }

    // ---- ±skip across files ----
    override fun seekBack() = seekToGlobal(globalPosition() - skipBackMs)
    override fun seekForward() = seekToGlobal(globalPosition() + skipForwardMs)
    override fun getSeekBackIncrement(): Long = skipBackMs
    override fun getSeekForwardIncrement(): Long = skipForwardMs

    override fun isCommandAvailable(command: Int): Boolean =
        if (command in CHAPTER_COMMANDS && activeChapters().size > 1) true else super.isCommandAvailable(command)

    override fun getAvailableCommands(): Player.Commands {
        val base = super.getAvailableCommands()
        return if (activeChapters().size > 1) base.buildUpon().addAll(*CHAPTER_COMMANDS).build() else base
    }

    // ---- Repeat chapter (for language learners) ----
    // Exposed as the standard repeat-one mode so any controller can toggle it; repeat-all is
    // not offered (an audiobook stops at its end).
    var repeatChapter: Boolean = false
        private set

    override fun setRepeatMode(repeatMode: Int) {
        val enabled = repeatMode == Player.REPEAT_MODE_ONE
        if (enabled == repeatChapter) return
        repeatChapter = enabled
        val events = Player.Events(FlagSet.Builder().add(Player.EVENT_REPEAT_MODE_CHANGED).build())
        listeners.forEach {
            it.onRepeatModeChanged(getRepeatMode())
            it.onEvents(this, events)
        }
    }

    override fun getRepeatMode(): Int = if (repeatChapter) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF

    /** Called frequently while playing: loops back to the chapter start just before its end. Returns true if it did. */
    fun enforceRepeatChapter(): Boolean {
        if (!repeatChapter) return false
        val chapters = activeChapters()
        val index = chapters.indexAtGlobal(globalPosition())
        val chapter = chapters.getOrNull(index) ?: return false
        if (globalPosition() < chapter.globalEndMs - REPEAT_LEAD_MS) return false
        seekToGlobal(chapter.globalStartMs)
        return true
    }

    // ---- Auto-rewind hook ----
    override fun play() {
        if (!playWhenReady) beforeResume?.invoke()
        super.play()
    }

    override fun setPlayWhenReady(playWhenReady: Boolean) {
        if (playWhenReady && !this.playWhenReady) beforeResume?.invoke()
        super.setPlayWhenReady(playWhenReady)
    }

    // ---- Chapter metadata ----
    override fun getMediaMetadata(): MediaMetadata {
        val base = super.getMediaMetadata()
        val chapters = activeChapters()
        val index = chapters.indexAtGlobal(globalPosition())
        if (index < 0) return base
        return base.buildUpon()
            .setTitle(chapters[index].title)
            .setTrackNumber(index + 1)
            .setTotalTrackCount(chapters.size)
            .build()
    }

    override fun addListener(listener: Player.Listener) {
        listeners += listener
        super.addListener(listener)
    }

    override fun removeListener(listener: Player.Listener) {
        listeners -= listener
        super.removeListener(listener)
    }

    /** Call periodically and after transitions: tells controllers when the chapter changed. */
    fun notifyChapterChange(force: Boolean = false) {
        val index = currentChapterIndex()
        if (!force && index == lastChapterIndex) return
        lastChapterIndex = index
        val metadata = mediaMetadata
        val events = Player.Events(FlagSet.Builder().add(Player.EVENT_MEDIA_METADATA_CHANGED).build())
        listeners.forEach {
            it.onMediaMetadataChanged(metadata)
            it.onEvents(this, events)
        }
    }

    private companion object {
        const val REPEAT_LEAD_MS = 250L
        val CHAPTER_COMMANDS = intArrayOf(
            Player.COMMAND_SEEK_TO_NEXT,
            Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
            Player.COMMAND_SEEK_TO_PREVIOUS,
            Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
        )
    }
}
