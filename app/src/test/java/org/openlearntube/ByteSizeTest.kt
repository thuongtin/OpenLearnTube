package org.openlearntube

import io.kotest.property.Arb
import io.kotest.property.arbitrary.long
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ByteSizeTest {
    /** The size a label stands for, in bytes, read back from its digits and unit. */
    private fun bytesOf(label:String):Double {
        val (n,unit)=label.split(' ')
        return n.replace(',','.').toDouble()*(if(unit=="kB") 1e3 else 1e6)
    }

    @Test fun decimalUnitsWithTheVietnameseComma() {
        assertEquals("0 kB",byteSize(0))
        assertEquals("8 kB",byteSize(8192))
        assertEquals("9 kB",byteSize(8192,roundUp=true))
        assertEquals("1,0 MB",byteSize(999_600))
        assertEquals("4,7 MB",byteSize(4_718_592))
        assertEquals("4,8 MB",byteSize(4_718_592,roundUp=true))
        assertEquals("10 MB",byteSize(9_960_000))
        assertEquals("48 MB",byteSize(48_200_000))
        assertEquals("49 MB",byteSize(48_200_000,roundUp=true))
    }

    @Test fun everyLabelUsesOneUnitFamilyAndKeepsItsOrder() { runBlocking {
        checkAll(Arb.long(0L..5_000_000_000L),Arb.long(0L..5_000_000_000L)) { a,b ->
            val (lo,hi)=if(a<=b) a to b else b to a
            for(up in listOf(false,true)) {
                val label=byteSize(lo,up)
                assertTrue(label,Regex("""\d+ kB|\d,\d MB|\d{2,} MB""").matches(label))
                assertTrue("$lo $hi $up",bytesOf(label)<=bytesOf(byteSize(hi,up)))
            }
            // An estimate never promises less than the file needs, and plain rounding stays within half a step.
            assertTrue(bytesOf(byteSize(lo,true))>=lo)
            val plain=bytesOf(byteSize(lo))
            val step=if(lo<999_500) 1e3 else if(lo<9_950_000) 1e5 else 1e6
            assertTrue("$lo ${byteSize(lo)}",kotlin.math.abs(plain-lo)<=step/2)
        }
    } }
}
