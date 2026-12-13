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
            a.writer()(shortArrayOf(1,2))
            b.writer()(shortArrayOf(3))
            assertEquals(48L,a.list().single().length())
            val beforeFailedRemove=VoiceJournal.changes.value
            assertFalse(a.remove(b.list().single()))
            assertEquals(beforeFailedRemove,VoiceJournal.changes.value)
            val beforeRemove=VoiceJournal.changes.value
            assertTrue(a.remove(a.list().single()))
            assertEquals(beforeRemove+1,VoiceJournal.changes.value)
            assertTrue(a.list().isEmpty())
            assertTrue(b.list().isNotEmpty())
            val pending=a.writer()
            assertTrue(a.remove(null))
            assertTrue(runCatching { pending(shortArrayOf(4)) }.isFailure)
            assertTrue(a.list().isEmpty())
            assertTrue(b.list().isEmpty())
        } finally { dir.deleteRecursively() }
    }
}
