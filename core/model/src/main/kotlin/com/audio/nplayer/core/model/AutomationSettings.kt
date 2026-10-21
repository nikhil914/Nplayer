package com.audio.nplayer.core.model

enum class BackupSchedule { OFF, DAILY, WEEKLY }

/** "Less tapping" preferences (M11): things the app does by itself. */
data class AutomationSettings(
    /** Start the default sleep timer when playback starts inside the night window. */
    val autoSleep: Boolean = false,
    /** Window start/end as minutes after midnight; the window may wrap past midnight. */
    val autoSleepFromMinute: Int = 22 * 60,
    val autoSleepUntilMinute: Int = 5 * 60,
    /** Skip the first / last N seconds of every file (publisher jingles); 0 = off. */
    val skipIntroSeconds: Int = 0,
    val skipOutroSeconds: Int = 0,
    /** "Bookmark" button in the media notification and lock screen. */
    val notificationBookmark: Boolean = true,
    /** Look for new books in the background (daily, and when MediaStore changes). */
    val watchFolders: Boolean = true,
    val backupSchedule: BackupSchedule = BackupSchedule.OFF,
    /** SAF tree the scheduled backup writes into. */
    val backupFolderUri: String? = null,
    /** When the last scheduled backup succeeded (epoch ms), 0 = never. */
    val lastBackupAt: Long = 0,
) {
    companion object {
        val INTRO_OUTRO_STEPS = listOf(0, 5, 10, 15, 20, 30, 45, 60)
        /** Kept copies of the scheduled backup. */
        const val BACKUPS_KEPT = 5
    }
}
