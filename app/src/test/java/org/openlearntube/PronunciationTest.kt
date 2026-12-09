package org.openlearntube

import io.kotest.property.Arb
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.list
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** One pronunciation shape, /…/, on every screen, and never the dictionary respelling. */
class PronunciationTest {
    @Test fun theBundledDictionaryCasesReadAsIpa() {
        // Transcriptions as the bundled dictionary lists them for these words.
        assertEquals("ˈsɪstəm",pickIpa(listOf("sĭsʹtəm","/ˈsɪstəm/")))
        assertEquals("kə.ˈmjuː.nə.ˌkeɪt",pickIpa(listOf("kə.ˈmjuː.nə.ˌkeɪt")))
        assertEquals("ˈdɪfəɹ(ə)nt",pickIpa(listOf("/ˈdɪfəɹ(ə)nt/","/ˈdɪfɹənt/","/ˈdɪfəɹənt/")))
        assertEquals("ˈkwɛs.tʃən",pickIpa(listOf("/ˈkwɛs.tʃən/")))
        assertEquals("/ˈsɪstəm/",ipaLine(pickIpa(listOf("sĭsʹtəm","/ˈsɪstəm/"))))
        assertEquals("/kə.ˈmjuː.nə.ˌkeɪt/",ipaLine("kə.ˈmjuː.nə.ˌkeɪt"))
    }

    @Test fun aRespellingAloneShowsNothing() {
        assertEquals("",pickIpa(listOf("ăkʹsĕs'")))
        assertEquals("",pickIpa(listOf("ā′shən","ă'bō")))
        assertEquals("",pickIpa(emptyList()))
        assertEquals("",pickIpa(listOf(" ","//")))
    }

    @Test fun phonemicComesBeforeBareAndBareBeforePhonetic() {
        assertEquals("ˈæɾəm",pickIpa(listOf("[ˈæɾm̩]","ˈæɾəm")))
        assertEquals("ˈædəm",pickIpa(listOf("[ˈæɾm̩]","ˈæɾəm","/ˈædəm/")))
        assertEquals("ˈæɾm̩",pickIpa(listOf("äʹdəm","[ˈæɾm̩]")))
        assertEquals("ˈɑː.ʔɑː",ipaCore("[ˈɑː.ʔɑː]"))
    }

    @Test fun ipaThatBorrowsARespellingMarkIsStillIpa() {
        // Wiktionary's US syllabic consonants and an ASCII stress apostrophe beside IPA vowels.
        assertEquals("ˌæk.sə.ˈdɛn.tᵊl",pickIpa(listOf("ˌæk.sə.ˈdɛn.tᵊl")))
        assertEquals("'gɪvən",pickIpa(listOf("'gɪvən")))
        assertEquals("",pickIpa(listOf("ĕks'ploit","ĭksploit'")))
    }

    private val phonemic=listOf("/ˈsɪstəm/","/ˈkwɛs.tʃən/","/stɹiːts/","/ˈdɪfɹənt/")
    private val bare=listOf("kə.ˈmjuː.nə.ˌkeɪt","ˈkɜː.ənt","ɔ.ˈɡəst","e̞a̯nd","ə.ˈkɔr.dᵊnts","'gɪvən")
    private val phonetic=listOf("[ˈæɾm̩]","[əˈmeɪ̯zɪŋ]","[ˈæɫ.fə]")
    private val respelling=listOf("sĭsʹtəm","ăkʹsĕs'","ā′shən","äʹä","ăd","bo͞ok")

    @Test fun theChoiceIsAlwaysListedIpaWithoutDelimiters() { runBlocking {
        checkAll(Arb.list(Arb.element(phonemic+bare+phonetic+respelling),0..6)) { texts ->
            val ipa=pickIpa(texts)
            val cores=(texts.filter { it !in respelling }).map(::ipaCore)
            if(cores.isEmpty()) assertEquals("",ipa)
            else {
                assertTrue("$ipa from $texts",ipa in cores)
                assertFalse(ipa.startsWith("/") || ipa.endsWith("/") || ipa.startsWith("[") || ipa.endsWith("]"))
                assertEquals("/$ipa/",ipaLine(ipa))
            }
            texts.firstOrNull { it in phonemic }?.let { assertEquals(ipaCore(it),ipa) }
        }
    } }

    @Test fun showingTwiceKeepsOneSlashPair() { runBlocking {
        checkAll(Arb.element(phonemic+bare+phonetic)) { text ->
            val line=ipaLine(pickIpa(listOf(text)))
            assertEquals(line,ipaLine(line))
            assertEquals(1,line.count { it=='/' }-1)
        }
    } }
}
