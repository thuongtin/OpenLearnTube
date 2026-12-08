package org.openlearntube

import org.junit.Assert.assertEquals
import org.junit.Test

/** Pad TalkBack session (e2b8f35): changing the phrase only said "Cleared text". */
class A11yTextTest {
    @Test fun phraseChangeSpeaksThePhraseAndItsFirstResult() {
        assertEquals("long trunks. vòi dài",phraseAnnouncement("long trunks","vòi dài"))
    }

    @Test fun phraseWithoutAnEntrySaysSo() {
        assertEquals("long trunks. $NO_ENTRY",phraseAnnouncement("long trunks",null))
        assertEquals("long trunks. $NO_ENTRY",phraseAnnouncement("long trunks","  "))
    }
}
