package org.openlearntube

import android.os.PowerManager
import io.kotest.property.Arb
import io.kotest.property.arbitrary.bind
import io.kotest.property.arbitrary.choice
import io.kotest.property.arbitrary.constant
import io.kotest.property.arbitrary.float
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThermalGateTest {
    private val none=PowerManager.THERMAL_STATUS_NONE
    private val light=PowerManager.THERMAL_STATUS_LIGHT
    private val moderate=PowerManager.THERMAL_STATUS_MODERATE
    private val severe=PowerManager.THERMAL_STATUS_SEVERE

    @Test fun theStatusConstantsMatchAndroid() {
        assertEquals(light,ThermalGate.LIGHT)
        assertEquals(moderate,ThermalGate.MODERATE)
    }

    @Test fun theEmulatorsConstantReadingDoesNotPause() {
        // AVD API 36 reports skin 30.1 C against throttling steps from 30 C: status NONE, headroom 0.9033.
        assertNull(ThermalGate.pause(Heat(none,0.90333337f)))
        assertNull(ThermalGate.next(null,Heat(none,0.90333337f)))
    }

    @Test fun aJobPausesOnlyAtModerateStatusOrFullHeadroom() {
        assertNull(ThermalGate.pause(null))
        assertNull(ThermalGate.pause(Heat(none,Float.NaN)))
        assertNull(ThermalGate.pause(Heat(light,0.99f)))
        assertNull(ThermalGate.pause(Heat(light,Math.nextDown(1f))))
        assertEquals(Cooling.NEAR_LIMIT,ThermalGate.pause(Heat(none,1f)))
        assertEquals(Cooling.NEAR_LIMIT,ThermalGate.pause(Heat(light,1.2f)))
        assertEquals(Cooling.HOT,ThermalGate.pause(Heat(moderate,Float.NaN)))
        assertEquals(Cooling.HOT,ThermalGate.pause(Heat(moderate,0.5f)))
        assertEquals(Cooling.HOT,ThermalGate.pause(Heat(severe,1.1f)))
    }

    @Test fun aPausedJobGoesOnOnlyWhenLightOrCoolerAndUnderTheResumeHeadroom() {
        assertEquals(Cooling.HOT,ThermalGate.hold(Heat(moderate,0.2f)))
        assertEquals(Cooling.NEAR_LIMIT,ThermalGate.hold(Heat(light,1f)))
        assertEquals(Cooling.SETTLING,ThermalGate.hold(Heat(light,0.95f)))
        assertEquals(Cooling.SETTLING,ThermalGate.hold(Heat(none,0.99f)))
        assertNull(ThermalGate.hold(Heat(light,Math.nextDown(0.95f))))
        assertNull(ThermalGate.hold(Heat(none,0.90333337f)))
        assertNull(ThermalGate.hold(Heat(light,Float.NaN)))
        assertNull(ThermalGate.hold(null))
    }

    @Test fun aReadingHoveringAroundThePausePointDoesNotFlap() {
        // Paused at 1.0, the job stays paused while the forecast wobbles between 0.95 and 1.0.
        var state=ThermalGate.next(null,Heat(none,1f))
        assertEquals(Cooling.NEAR_LIMIT,state)
        for(h in listOf(0.97f,1f,0.96f,0.99f,0.95f)) {
            state=ThermalGate.next(state,Heat(none,h))
            assertNotNull("resumed at $h",state)
        }
        assertNull(ThermalGate.next(state,Heat(none,0.94f)))
    }

    @Test fun everyReadingStepsTheJobConsistently() = runBlocking<Unit> {
        val status=Arb.int(none..PowerManager.THERMAL_STATUS_SHUTDOWN)
        val headroom=Arb.choice(Arb.float(0f,1.3f),Arb.constant(Float.NaN),Arb.constant(0.95f),Arb.constant(1f))
        var paused=0
        var resumed=0
        checkAll(Arb.list(Arb.bind(status,headroom) { s,h -> Heat(s,h) },1..20)) { readings ->
            var state:Cooling?=null
            for(h in readings) {
                val was=state
                state=ThermalGate.next(was,h)
                val hot=h.status>=moderate || h.headroom>=1f
                val cool=h.status<=light && !(h.headroom>=0.95f)
                // Hot readings always stop the job, whatever it was doing.
                if(hot) assertNotNull(state)
                // A listening job never pauses below the pause point.
                if(was==null && !hot) assertNull(state)
                // A paused job goes on exactly when the reading is cool enough.
                if(was!=null) assertEquals(cool,state==null)
                if(was==null && state!=null) paused++
                if(was!=null && state==null) resumed++
            }
        }
        assertTrue("paused $paused times",paused>0)
        assertTrue("resumed $resumed times",resumed>0)
    }

    @Test fun everyPauseSaysWhy() {
        for(c in Cooling.entries) assertTrue(c.name,ThermalGate.text(c).length>20)
        assertTrue(ThermalGate.text(Cooling.HOT).startsWith("Máy đang nóng"))
        assertEquals(Cooling.entries.size,Cooling.entries.map(ThermalGate::text).toSet().size)
    }
}
