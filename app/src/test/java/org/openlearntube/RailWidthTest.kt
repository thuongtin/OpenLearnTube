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
import org.openlearntube.ui.Dimens

/** The navigation rail widens with large text so its labels fit, within a share of the window. */
class RailWidthTest {
    @Test fun theDefaultFontSizeKeepsTheDesignWidth() {
        val d=Density(2.8125f,1f)
        assertEquals(Dimens.rail,railWidth(d.scaledRail(),668.dp))
    }

    @Test fun largeTextWidensAPadRail() {
        // The Pad in portrait at 200% text.
        val wide=railWidth(Density(2.8125f,2f).scaledRail(),668.dp)
        assertTrue("$wide",wide>Dimens.rail*1.3f && wide<=668.dp*RAIL_MAX_SHARE)
    }

    @Test fun theRailStaysWithinItsBounds() { runBlocking {
        checkAll(Arb.double(1.0,4.0),Arb.double(0.85,2.0),Arb.int(600,2000)) { density,scale,window ->
            val d=Density(density.toFloat(),scale.toFloat())
            val width=railWidth(d.scaledRail(),window.dp)
            assertTrue("$width",width>=Dimens.rail)
            assertTrue("$width in $window",width<=maxOf(Dimens.rail,window.dp*RAIL_MAX_SHARE))
            // A larger font never narrows the rail.
            val larger=railWidth(Density(density.toFloat(),scale.toFloat()+.25f).scaledRail(),window.dp)
            assertTrue("$larger < $width",larger>=width)
        }
    } }
}
