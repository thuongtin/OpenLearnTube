package org.openlearntube

import androidx.compose.ui.unit.dp
import io.kotest.property.Arb
import io.kotest.property.arbitrary.float
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** U13 and U14: a button moves beside its field only when both still fit at the current text size. */
class BesideFieldTest {
    private val width=Arb.float(200f,1400f)
    private val scale=Arb.float(0.8f,2.2f)

    @Test fun largeTextAlwaysKeepsTheButtonOnItsOwnRow() { runBlocking {
        checkAll(width,Arb.float(LARGE_TEXT_SCALE,3f)) { w,s -> assertFalse(fitsBeside(w.dp,s)) }
    } }

    @Test fun aWiderRowNeverPushesTheButtonBelow() { runBlocking {
        checkAll(width,width,scale) { a,b,s ->
            val (narrow,wide)=if(a<=b) a to b else b to a
            if(fitsBeside(narrow.dp,s)) assertTrue(fitsBeside(wide.dp,s))
        }
    } }

    @Test fun biggerTextNeedsAWiderRow() { runBlocking {
        checkAll(width,scale,scale) { w,a,b ->
            val (small,big)=if(a<=b) a to b else b to a
            if(fitsBeside(w.dp,big)) assertTrue(fitsBeside(w.dp,small))
        }
    } }

    @Test fun phoneAndTabletWidthsAtDefaultText() {
        // A 360dp phone keeps the column; a tablet in portrait (about 668dp) puts the button beside the field.
        assertFalse(fitsBeside(328.dp,1f))
        assertTrue(fitsBeside(620.dp,1f))
        // The quiz answer needs less room, so a phone in portrait fits it at default text.
        assertTrue(fitsBeside(328.dp,1f,320.dp))
        assertFalse(fitsBeside(328.dp,1.3f,320.dp))
    }
}
