package com.example.ecodriver

import com.example.ecodriver.data.GasStation
import com.example.ecodriver.data.sortStations
import org.junit.Assert.assertEquals
import org.junit.Test

class GasStationSortTest {
    private fun station(id: String, miles: Double, openNow: Boolean?) =
        GasStation(id, id, "", 0.0, 0.0, miles, openNow)

    @Test
    fun closedStationsGoLastAndEachGroupStaysClosestFirst() {
        val sorted = sortStations(listOf(
            station("closedNear", 0.2, false),
            station("openFar", 3.0, true),
            station("unknownMid", 1.0, null),
            station("openNear", 0.5, true),
            station("closedFar", 4.0, false),
        ))
        assertEquals(listOf("openNear", "unknownMid", "openFar", "closedNear", "closedFar"), sorted.map { it.id })
    }
}
