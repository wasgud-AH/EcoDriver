package com.example.ecodriver

import com.example.ecodriver.data.EpaVehicles
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class EpaVehiclesTest {
    private val epa = EpaVehicles.parse(
        sequenceOf(
            "year\tmake\tmodel\tdispl\tcylinders\ttrany\tdrive\tatvType\tcomb08",
            "2014\tHonda\tCivic\t1.8\t4\tManual 5-spd\tFront-Wheel Drive\t\t31",
            "2014\tHonda\tCivic\t1.8\t4\tAutomatic (AV-S7)\tFront-Wheel Drive\t\t32",
            "2014\tHonda\tAccord\t2.0\t4\tAutomatic (AV)\tFront-Wheel Drive\tHybrid\t47",
            "2014\tacura\tILX\t2.0\t4\tAutomatic 5-spd\tFront-Wheel Drive\t\t28",
            "2015\tHonda\tFit\t1.5\t4\tManual 6-spd\tFront-Wheel Drive\t\t33",
            "bad\trow",
            "2014\tHonda\tZero\t1.0\t3\tManual\tFWD\t\t0",
        )
    )

    @Test fun skipsBadRows() = assertEquals(5, epa.rows.size)

    @Test fun makesForYearSortedIgnoringCase() = assertEquals(listOf("acura", "Honda"), epa.makes(2014))

    @Test fun modelsMatchMakeIgnoringCase() = assertEquals(listOf("Accord", "Civic"), epa.models(2014, "honda"))

    @Test fun variantsFilterAllThree() =
        assertEquals(listOf(31, 32), epa.variants(2014, "HONDA", "civic").map { it.combMpg })

    @Test fun labelReadsWell() = assertEquals(
        "2.0L 4cyl · Automatic (AV) · Front-Wheel Drive · Hybrid · 47 MPG",
        epa.variants(2014, "Honda", "Accord").single().label,
    )

    @Test fun bundledAssetParses() {
        val asset = File("src/main/assets/epa_vehicles.tsv")
        val all = asset.bufferedReader().useLines { EpaVehicles.parse(it) }
        assertEquals(asset.readLines().size - 1, all.rows.size)
    }
}
