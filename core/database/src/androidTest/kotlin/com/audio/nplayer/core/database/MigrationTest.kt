package com.audio.nplayer.core.database

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Migration safety net. v1 is the baseline: it must be creatable from the exported schema.
 * Each future version adds `migrate(n-1 → n)` here, validated against the exported JSON.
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
    fun allMigrationsRunToLatest() {
        helper.createDatabase(TEST_DB, 1).close()
        helper.runMigrationsAndValidate(TEST_DB, LATEST_VERSION, true, *Migrations.ALL)
    }

    private companion object {
        const val TEST_DB = "migration-test.db"
        const val LATEST_VERSION = 1
    }
}
