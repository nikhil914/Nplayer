package com.audio.nplayer.feature.settings.backup

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class BackupFilesTest {
    private val day = LocalDate.of(2026, 10, 21)

    @Test
    fun `names are dated and never overwrite`() {
        assertEquals("chapter-backup-2026-10-21.json", BackupFiles.nameFor(day, emptySet()))
        assertEquals("chapter-backup-2026-10-21-2.json", BackupFiles.nameFor(day, setOf("chapter-backup-2026-10-21.json")))
        assertEquals(
            "chapter-backup-2026-10-21-3.json",
            BackupFiles.nameFor(day, setOf("chapter-backup-2026-10-21.json", "chapter-backup-2026-10-21-2.json")),
        )
    }

    @Test
    fun `keeps the newest copies and ignores other files`() {
        val names = listOf(
            "chapter-backup-2026-10-15.json", "chapter-backup-2026-10-21.json", "chapter-backup-2026-10-21-2.json",
            "chapter-backup-2026-09-01.json", "notes.txt", "chapter-backup-2026-10-20.json",
        )
        assertEquals(listOf("chapter-backup-2026-10-15.json", "chapter-backup-2026-09-01.json"), BackupFiles.toDelete(names, 3))
    }
}
