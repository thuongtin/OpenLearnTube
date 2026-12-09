package org.openlearntube

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.kotest.property.Arb
import io.kotest.property.arbitrary.double
import io.kotest.property.arbitrary.int
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** An icon beside text follows the font size, as its label does. */
class TextIconTest {
    @Test fun theDefaultFontSizeKeepsTheDesignSize() {
        assertEquals(18.dp,Density(2.625f,1f).textIconSize(18.dp))
        // Android 14 scales large text less than small text, and the icon follows that curve.
        val large=Density(2.625f,2f).textIconSize(18.dp)
        assertTrue("$large",large>27.dp && large<=36.dp)
    }

    @Test fun theIconFollowsTheFontScaleAndKeepsItsOrder() { runBlocking {
        checkAll(Arb.double(1.0,4.0),Arb.double(0.85,2.0),Arb.int(12,32)) { density,scale,base ->
            val d=Density(density.toFloat(),scale.toFloat())
            val size=d.textIconSize(base.dp)
            // A font size at or above the default never draws it below the design size.
            if(scale>=1.0) assertTrue("$size at $scale",size>=base.dp)
            // At one font size a larger design size stays larger, so icons keep their order.
            assertTrue(d.textIconSize((base+2).dp)>size)
        }
    } }
}
