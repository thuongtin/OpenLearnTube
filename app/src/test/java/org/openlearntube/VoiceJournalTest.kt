package org.openlearntube

import org.junit.Assert.*
import org.junit.Test

class VoiceJournalTest {
    @Test fun isolatedAndDeletable() {
        val dir=kotlin.io.path.createTempDirectory().toFile()
        try {
            val line=Line(10,1000,"Hello")
            val a=VoiceJournal(dir,"a",line)
            val b=VoiceJournal(dir,"b",line)
            assertTrue(a.list().isEmpty())
            a.save(shortArrayOf(1,2))
            b.save(shortArrayOf(3))
            assertEquals(48L,a.list().single().length())
            assertFalse(a.remove(b.list().single()))
            assertTrue(a.remove(a.list().single()))
            assertTrue(a.list().isEmpty())
            assertTrue(b.list().isNotEmpty())
            assertTrue(a.remove(null))
            assertTrue(b.list().isEmpty())
        } finally { dir.deleteRecursively() }
    }
}
