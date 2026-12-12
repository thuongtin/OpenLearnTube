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

    @Test fun versionFourPreservesCardAndReview() {
        val name="notes-${UUID.randomUUID()}.db"
        try {
            helper.createDatabase(name,4).use { db ->
                db.execSQL("INSERT INTO Card VALUES (31,'lesson','Fixture',3000,6000,'A ticket',2,8,'fare',100)")
                db.execSQL("INSERT INTO ReviewState VALUES (31,101,1,1,2.6,1)")
            }
            helper.runMigrationsAndValidate(name,5,true,StudyDb.migration4to5).use { db ->
                db.query("SELECT gloss,note,due FROM Card JOIN ReviewState ON card=id WHERE id=31").use {
                    assertTrue(it.moveToFirst())
                    assertEquals("fare",it.getString(0))
                    assertEquals("",it.getString(1))
                    assertEquals(101,it.getInt(2))
                }
                db.execSQL("UPDATE Card SET note='Vé' WHERE id=31")
                db.query("SELECT note FROM Card").use {
                    assertTrue(it.moveToFirst())
                    assertEquals("Vé",it.getString(0))
                }
            }
        } finally { instrumentation.targetContext.deleteDatabase(name) }
    }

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

    @Test fun versionTwoRowsSurviveAddingChannels() {
        val name = "migration-${UUID.randomUUID()}.db"
        val tables = listOf("Bookmark", "Lesson", "CaptionTrack", "Cue", "Card", "ReviewState", "ReviewEvent", "OfflinePack")
        fun snapshot(db: SupportSQLiteDatabase) = tables.associateWith { table ->
            db.query("SELECT * FROM `$table`").use { cursor ->
                assertTrue(table, cursor.moveToFirst())
                val row = cursor.columnNames.associateWith { cursor.getString(cursor.getColumnIndexOrThrow(it)) }
                assertFalse(table, cursor.moveToNext())
                row
            }
        }
        try {
            val before = helper.createDatabase(name, 2).use { db ->
                db.execSQL("INSERT INTO Bookmark VALUES ('lesson','Fixture')")
                db.execSQL("INSERT INTO Lesson VALUES ('lesson','Fixture',3300,12345)")
                db.execSQL("INSERT INTO CaptionTrack VALUES ('lesson','en',1,'ttml')")
                db.execSQL("INSERT INTO Cue VALUES ('lesson','en',0,3000,6000,'A ticket')")
                db.execSQL("INSERT INTO Card VALUES (31,'lesson','Fixture',3000,6000,'A ticket',2,8,'fare',100)")
                db.execSQL("INSERT INTO ReviewState VALUES (31,101,1,1,2.6,1)")
                db.execSQL("INSERT INTO ReviewEvent VALUES (53,31,0,5,100,67890)")
                db.execSQL("INSERT INTO OfflinePack VALUES ('lesson','video','fixture-pack','Fixture')")
                snapshot(db)
            }
            helper.runMigrationsAndValidate(name, 3, true, StudyDb.migration2to3).use { db ->
                assertEquals(before, snapshot(db))
                db.query("PRAGMA foreign_key_check").use { assertFalse(it.moveToFirst()) }
                for (table in listOf("Channel", "FeedVideo")) db.query("SELECT 1 FROM `$table`").use { assertFalse(table, it.moveToFirst()) }
                db.execSQL("INSERT INTO Channel VALUES ('UCHaHD477h-FeBbVh9Sh7syA','BBC Learning English',NULL,1,NULL,0)")
                db.execSQL("INSERT INTO FeedVideo VALUES ('nymoLQzsrsA','UCHaHD477h-FeBbVh9Sh7syA','Weather words',244,2,1,0,3)")
                db.execSQL("PRAGMA foreign_keys=ON")
                db.execSQL("DELETE FROM Channel")
                // Unfollowing removes cached uploads, never learning data.
                db.query("SELECT 1 FROM FeedVideo").use { assertFalse(it.moveToFirst()) }
                assertEquals(before, snapshot(db))
            }
        } finally {
            instrumentation.targetContext.deleteDatabase(name)
        }
    }

    @Test fun versionThreeRowsSurviveAddingWordTiming() {
        val name = "migration-${UUID.randomUUID()}.db"
        val tables = listOf("Bookmark", "Lesson", "CaptionTrack", "Cue", "Card", "ReviewState", "ReviewEvent", "OfflinePack", "Channel", "FeedVideo")
        fun snapshot(db: SupportSQLiteDatabase) = tables.associateWith { table ->
            db.query("SELECT * FROM `$table`").use { cursor ->
                assertTrue(table, cursor.moveToFirst())
                val row = cursor.columnNames.associateWith { cursor.getString(cursor.getColumnIndexOrThrow(it)) }
                assertFalse(table, cursor.moveToNext())
                row
            }
        }
        try {
            val before = helper.createDatabase(name, 3).use { db ->
                db.execSQL("INSERT INTO Bookmark VALUES ('lesson','Fixture')")
                db.execSQL("INSERT INTO Lesson VALUES ('lesson','Fixture',3300,12345)")
                db.execSQL("INSERT INTO CaptionTrack VALUES ('lesson','en',1,'ttml')")
                db.execSQL("INSERT INTO Cue VALUES ('lesson','en',0,3000,6000,'A ticket')")
                db.execSQL("INSERT INTO Card VALUES (31,'lesson','Fixture',3000,6000,'A ticket',2,8,'fare',100)")
                db.execSQL("INSERT INTO ReviewState VALUES (31,101,1,1,2.6,1)")
                db.execSQL("INSERT INTO ReviewEvent VALUES (53,31,0,5,100,67890)")
                db.execSQL("INSERT INTO OfflinePack VALUES ('lesson','video','fixture-pack','Fixture')")
                db.execSQL("INSERT INTO Channel VALUES ('UCHaHD477h-FeBbVh9Sh7syA','BBC Learning English',NULL,1,NULL,0)")
                db.execSQL("INSERT INTO FeedVideo VALUES ('nymoLQzsrsA','UCHaHD477h-FeBbVh9Sh7syA','Weather words',244,2,1,0,3)")
                snapshot(db)
            }
            helper.runMigrationsAndValidate(name, 4, true, StudyDb.migration3to4).use { db ->
                assertEquals(before, snapshot(db))
                db.query("PRAGMA foreign_key_check").use { assertFalse(it.moveToFirst()) }
                db.query("SELECT 1 FROM WordTiming").use { assertFalse(it.moveToFirst()) }
                db.execSQL("INSERT INTO WordTiming VALUES ('lesson','en','source','m.gguf@e6ea048e799a',1,'ab','[]')")
                db.query("SELECT model FROM WordTiming WHERE source='lesson' AND language='en' AND origin='source'").use {
                    assertTrue(it.moveToFirst())
                    assertEquals("m.gguf@e6ea048e799a", it.getString(0))
                }
            }
        } finally {
            instrumentation.targetContext.deleteDatabase(name)
        }
    }

    @Test fun versionOneMigratesThroughToTheCurrentSchema() {
        val name = "migration-${UUID.randomUUID()}.db"
        try {
            helper.createDatabase(name, 1).use { db -> db.execSQL("INSERT INTO Lesson VALUES ('lesson','Fixture',3300,12345)") }
            helper.runMigrationsAndValidate(name, 4, true, StudyDb.migration1to2, StudyDb.migration2to3, StudyDb.migration3to4).use { db ->
                db.query("SELECT position FROM Lesson WHERE id='lesson'").use {
                    assertTrue(it.moveToFirst())
                    assertEquals(3300L, it.getLong(0))
                }
            }
        } finally {
            instrumentation.targetContext.deleteDatabase(name)
        }
    }
}
