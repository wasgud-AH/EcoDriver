package com.example.ecodriver

import com.example.ecodriver.ui.screens.litSegments
import com.example.ecodriver.ui.screens.segmentIndex
import org.junit.Assert.assertEquals
import org.junit.Test

// 20 segments on a 0-60 MPG scale: 3 MPG each
class MpgGaugeTest {
    @Test
    fun litSegmentsRoundAndClamp() {
        assertEquals(0, litSegments(null))
        assertEquals(0, litSegments(1.0))
        assertEquals(1, litSegments(2.0))
        assertEquals(10, litSegments(30.0))
        assertEquals(20, litSegments(60.0))
        assertEquals(20, litSegments(250.0)) // coasting reads huge MPG
    }

    @Test
    fun tripMarkerSitsInItsSegment() {
        assertEquals(0, segmentIndex(0.0))
        assertEquals(9, segmentIndex(29.6))
        assertEquals(10, segmentIndex(30.0))
        assertEquals(19, segmentIndex(60.0))
        assertEquals(19, segmentIndex(99.0))
    }
}
