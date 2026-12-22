package com.audio.nplayer.core.database

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Migration safety net. v1 is the baseline: it must be creatable from the exported schema.
 * Each version adds `migrate(n-1 → n)` here, validated against the exported JSON.
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        ChapterDatabase::class.java,
    )

    @Test
    fun createV1FromExportedSchema() {
        helper.createDatabase(TEST_DB, 1).use { db ->
            db.query("SELECT COUNT(*) FROM book").use { c ->
                c.moveToFirst()
                assertEquals(0, c.getInt(0))
            }
        }
    }

    @Test
    fun migrate4To5KeepsSessionsAndBooks() {
        helper.createDatabase(TEST_DB, 4).use { db ->
            db.execSQL("INSERT INTO library_root (id, uri, display_name, type, added_at) VALUES (1, 'u', 'n', 'SAF_TREE', 0)")
            db.execSQL(
                "INSERT INTO book (id, library_root_id, title, root_uri, total_duration_ms, added_at, status) " +
                    "VALUES (1, 1, 'Dune', 'r', 1000, 0, 'FINISHED')",
            )
            db.execSQL("INSERT INTO listening_session (book_id, started_at, ended_at, listened_ms) VALUES (1, 10, 70, 60000)")
        }
        helper.runMigrationsAndValidate(TEST_DB, 5, true, Migrations.MIGRATION_4_5).use { db ->
            db.query("SELECT listened_ms, start_position_ms, end_position_ms FROM listening_session").use { c ->
                c.moveToFirst()
                assertEquals(60_000L, c.getLong(0))
                assertTrue(c.isNull(1) && c.isNull(2))
            }
            // An already finished book has no known date, so none is made up.
            db.query("SELECT COUNT(*) FROM book_finish").use { c ->
                c.moveToFirst()
                assertEquals(0, c.getInt(0))
            }
            db.query("SELECT rating, review_note FROM book").use { c ->
                c.moveToFirst()
                assertTrue(c.isNull(0) && c.isNull(1))
            }
        }
    }

    @Test
    fun migrate3To4AddsRemoteServers() {
        helper.createDatabase(TEST_DB, 3).use { db ->
            db.execSQL("INSERT INTO library_root (id, uri, display_name, type, added_at) VALUES (1, 'u', 'n', 'SAF_TREE', 0)")
        }
        helper.runMigrationsAndValidate(TEST_DB, 4, true, Migrations.MIGRATION_3_4).use { db ->
            db.query("SELECT COUNT(*) FROM library_root").use { c ->
                c.moveToFirst()
                assertEquals(1, c.getInt(0))
            }
        }
    }

    @Test
    fun migrate2To3AddsTranscripts() {
        helper.createDatabase(TEST_DB, 2).use { db ->
            db.execSQL("INSERT INTO library_root (id, uri, display_name, type, added_at) VALUES (1, 'u', 'n', 'SAF_TREE', 0)")
        }
        helper.runMigrationsAndValidate(TEST_DB, 3, true, Migrations.MIGRATION_2_3).use { db ->
            db.query("SELECT COUNT(*) FROM transcript_segment").use { c ->
                c.moveToFirst()
                assertEquals(0, c.getInt(0))
            }
        }
    }

    @Test
    fun migrate1To2KeepsListeningSessions() {
        helper.createDatabase(TEST_DB, 1).use { db ->
            db.execSQL("INSERT INTO library_root (id, uri, display_name, type, added_at) VALUES (1, 'u', 'n', 'SAF_TREE', 0)")
            db.execSQL(
                "INSERT INTO book (id, library_root_id, title, root_uri, total_duration_ms, added_at, status) " +
                    "VALUES (1, 1, 'Dune', 'r', 1000, 0, 'IN_PROGRESS')",
            )
            db.execSQL("INSERT INTO listening_session (book_id, started_at, ended_at, listened_ms) VALUES (1, 10, 70, 60000)")
        }
        helper.runMigrationsAndValidate(TEST_DB, 2, true, Migrations.MIGRATION_1_2).use { db ->
            db.query("SELECT listened_ms, silence_skipped_ms FROM listening_session").use { c ->
                c.moveToFirst()
                assertEquals(60_000L, c.getLong(0))
                assertEquals(0L, c.getLong(1))
            }
        }
    }

    @Test
    fun allMigrationsRunToLatest() {
        helper.createDatabase(TEST_DB, 1).close()
        helper.runMigrationsAndValidate(TEST_DB, LATEST_VERSION, true, *Migrations.ALL)
    }

    private companion object {
        const val TEST_DB = "migration-test.db"
        const val LATEST_VERSION = 5
    }
}
