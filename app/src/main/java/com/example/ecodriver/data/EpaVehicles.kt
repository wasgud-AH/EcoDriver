package com.example.ecodriver.data

import android.content.Context
import java.util.Locale

/** One EPA fuel economy row (fueleconomy.gov), built by tools/make_epa_asset.py. */
data class EpaVehicle(
    val year: Int,
    val make: String,
    val model: String,
    val displ: String,
    val cylinders: String,
    val trany: String,
    val drive: String,
    val atvType: String,
    val combMpg: Int,
) {
    /** e.g. "2.0L 4cyl · Automatic (S6) · Front-Wheel Drive · Hybrid · 33 MPG" */
    val label: String get() = listOf(
        if (displ.isNotBlank()) "${displ}L" else "",
        if (cylinders.isNotBlank()) "${cylinders}cyl" else "",
    ).filter { it.isNotBlank() }.joinToString(" ")
        .let { engine -> listOf(engine, trany, drive, atvType, "$combMpg MPG") }
        .filter { it.isNotBlank() }.joinToString(" · ")
}

class EpaVehicles(val rows: List<EpaVehicle>) {
    fun makes(year: Int): List<String> =
        rows.filter { it.year == year }.map { it.make }.distinct().sortedBy { it.lowercase(Locale.US) }

    fun models(year: Int, make: String): List<String> =
        rows.filter { it.year == year && it.make.equals(make, true) }
            .map { it.model }.distinct().sortedBy { it.lowercase(Locale.US) }

    fun variants(year: Int, make: String, model: String): List<EpaVehicle> =
        rows.filter { it.year == year && it.make.equals(make, true) && it.model.equals(model, true) }

    companion object {
        @Volatile private var cached: EpaVehicles? = null

        /** Reads the bundled asset once (about 2 MB); call off the main thread. */
        fun get(context: Context): EpaVehicles = cached ?: synchronized(this) {
            cached ?: context.assets.open("epa_vehicles.tsv").bufferedReader().useLines { parse(it) }
                .also { cached = it }
        }

        /** Header line first, then tab-separated rows in the column order of make_epa_asset.py. Bad rows are skipped. */
        fun parse(lines: Sequence<String>): EpaVehicles = EpaVehicles(
            lines.drop(1).mapNotNull { line ->
                val c = line.split('\t')
                if (c.size < 9) return@mapNotNull null
                val year = c[0].toIntOrNull() ?: return@mapNotNull null
                val mpg = c[8].toIntOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null
                EpaVehicle(year, c[1], c[2], c[3], c[4], c[5], c[6], c[7], mpg)
            }.toList()
        )
    }
}
