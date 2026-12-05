package org.openlearntube

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.util.UUID

class StudyMigrationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    @get:Rule val helper = MigrationTestHelper(instrumentation, StudyDb::class.java)

    @Test fun versionOneRowsSurviveAddingBookmarks() {
        val name = "migration-${UUID.randomUUID()}.db"
        val tables = listOf("Lesson", "CaptionTrack", "Cue", "Card", "ReviewState", "ReviewEvent", "OfflinePack")
        // Exactly one fixture row per old table; compare every column including IDs and timestamps.
        fun snapshot(db: SupportSQLiteDatabase) = tables.associateWith { table ->
            db.query("SELECT * FROM `$table`").use { cursor ->
                assertTrue(table, cursor.moveToFirst())
                val row = cursor.columnNames.associateWith { cursor.getString(cursor.getColumnIndexOrThrow(it)) }
                assertFalse(table, cursor.moveToNext())
                row
            }
        }
        try {
            val before = helper.createDatabase(name, 1).use { db ->
                db.execSQL("INSERT INTO Lesson VALUES ('lesson','Fixture',3300,12345)")
                db.execSQL("INSERT INTO CaptionTrack VALUES ('lesson','en',0,'ttml')")
                db.execSQL("INSERT INTO Cue VALUES ('lesson','en',0,3000,6000,'A ticket')")
                db.execSQL("INSERT INTO Card VALUES (31,'lesson','Fixture',3000,6000,'A ticket',2,8,'fare',100)")
                db.execSQL("INSERT INTO ReviewState VALUES (31,101,1,1,2.6,1)")
                db.execSQL("INSERT INTO ReviewEvent VALUES (53,31,0,5,100,67890)")
                db.execSQL("INSERT INTO OfflinePack VALUES ('lesson','video','fixture-pack','Fixture')")
                snapshot(db)
            }
            helper.runMigrationsAndValidate(name, 2, true, StudyDb.migration1to2).use { db ->
                assertEquals(before, snapshot(db))
                db.query("PRAGMA foreign_key_check").use { assertFalse(it.moveToFirst()) }
                db.query("SELECT id FROM Bookmark").use { assertFalse(it.moveToFirst()) }
                db.execSQL("INSERT INTO Bookmark (id,title) VALUES ('lesson','Fixture')")
                db.query("SELECT title FROM Bookmark WHERE id='lesson'").use {
                    assertTrue(it.moveToFirst())
                    assertEquals("Fixture", it.getString(0))
                }
            }
        } finally {
            instrumentation.targetContext.deleteDatabase(name)
        }
    }
}
