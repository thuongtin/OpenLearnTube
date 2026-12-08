package org.openlearntube

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** A saved card shows the pronunciation of its own meaning, never a guess from the spelling. */
class CardIpaTest {
    // The bundled en-vi entries for "august": two adjective/verb senses and the month.
    private val august=listOf(
        Entry("Uy nghi, oai nghiêm, oai vệ, oai phong.","ɔ.ˈɡəst","",""),
        Entry("Đáng kính trọng.","ɔ.ˈɡəst","",""),
        Entry("Làm cho chín.","ɔ.ˈɡəst","",""),
        Entry("Tháng tám.","ˈɔː.ɡəst","",""),
    )

    @Test fun bothSavedSensesOfAugustKeepTheirOwnPronunciation() {
        assertEquals("ˈɔː.ɡəst",cardIpaFor(august,"Tháng tám."))
        assertEquals("ɔ.ˈɡəst",cardIpaFor(august,"Uy nghi, oai nghiêm, oai vệ, oai phong."))
        // Case, spacing and a dropped final period do not change which sense was saved.
        assertEquals("ˈɔː.ɡəst",cardIpaFor(august,"  tháng   tám "))
    }

    @Test fun anExactGlossIsNotMergedWithOneThatDiffersOnlyByCase() {
        // The bundled entries for "streets": the common noun has IPA, the surname plural has none.
        val streets=listOf(
            Entry("Tên họ.","","",""),
            Entry("Số nhiều của Street","","",""),
            Entry("Số nhiều của street","/stɹiːts/","",""),
            Entry("Dạng trần thuật hiện tại đơn ở ngôi thứ ba số ít của street","/stɹiːts/","",""),
        )
        // Either order: the no-IPA sense first, or last.
        for(entries in listOf(streets,streets.reversed())) {
            assertEquals("stɹiːts",cardIpaFor(entries,"Số nhiều của street"))
            assertNull(cardIpaFor(entries,"Số nhiều của Street"))
        }
    }

    @Test fun customOrAmbiguousGlossesShowNoPronunciation() {
        assertNull(cardIpaFor(august,"tháng 8 âm lịch"))
        assertNull(cardIpaFor(emptyList(),"vé"))
        // The same gloss under two pronunciations is ambiguous.
        assertNull(cardIpaFor(listOf(Entry("Gió.","wɪnd","",""),Entry("Gió.","waɪnd","","")),"Gió."))
        // A sense without IPA next to one with IPA is not a pronunciation either.
        assertNull(cardIpaFor(listOf(Entry("Vé.","","",""),Entry("Vé.","ˈtɪk.ɪt","","")),"Vé."))
    }

    @Test fun aCustomGlossStillGetsTheOnlyPronunciationOfTheWord() {
        val ticket=listOf(Entry("Vé.","/ˈtɪk.ɪt/","",""),Entry("Phát vé, phát phiếu.","ˈtɪk.ɪt","",""))
        assertEquals("ˈtɪk.ɪt",cardIpaFor(ticket,"vé tàu"))
        assertEquals("ˈtɪk.ɪt",cardIpaFor(ticket,"Vé."))
    }
}
