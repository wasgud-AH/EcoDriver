package com.example.ecodriver

import com.example.ecodriver.data.Pid
import com.example.ecodriver.data.TripState
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// A car with MAP but no MAF or fuel-rate PID, like the HR-V
class TripStateEngineTest {
    private val mapOnly = mapOf(Pid.SPEED to 50.0, Pid.RPM to 2000.0, Pid.MAP to 50.0, Pid.IAT to 25.0)

    @After fun clear() { TripState.engineL = null }

    @Test
    fun noEngineSizeMeansNoMapEstimate() {
        TripState.engineL = null
        TripState.reset(0)
        TripState.update(1000, mapOnly)
        assertNull(TripState.galPerHour)
    }

    @Test
    fun mapEstimateScalesWithEngineSize() {
        TripState.engineL = 1.8
        TripState.reset(0)
        TripState.update(1000, mapOnly)
        val small = TripState.galPerHour!!

        TripState.engineL = 3.6
        TripState.reset(0)
        TripState.update(1000, mapOnly)
        assertEquals(small * 2, TripState.galPerHour!!, 1e-9)
    }
}
