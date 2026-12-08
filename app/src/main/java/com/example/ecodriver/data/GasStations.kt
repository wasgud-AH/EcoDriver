package com.example.ecodriver.data

import android.location.Location
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class GasStation(
    val id: String,
    val name: String,
    val address: String,
    val lat: Double,
    val lng: Double,
    val miles: Double,
    val openNow: Boolean? = null // null when Google has no hours for the station
)

// Closest first, with stations Google reports as closed moved below the open or unknown ones
internal fun sortStations(stations: List<GasStation>) =
    stations.sortedWith(compareBy({ it.openNow == false }, { it.miles }))

// Finds the closest gas stations with the Google Places API (New), for OBD2-22.
// shortcut: no prices in-app. Google's API returned no fuel prices for US stations (Nov 2026)
// and GasBuddy blocks automated requests; revisit with user-entered prices in the Room DB.
object GasStationFinder {
    private const val ENDPOINT = "https://places.googleapis.com/v1/places:searchNearby"
    private const val FIELDS = "places.id,places.displayName,places.formattedAddress,places.location,places.currentOpeningHours.openNow"
    private const val RADIUS_METERS = 8000.0 // about 5 miles
    private const val METERS_PER_MILE = 1609.34

    // Blocking network call: run it off the main thread. Returns stations closest first.
    fun fetch(apiKey: String, lat: Double, lng: Double): List<GasStation> {
        val body = JSONObject()
            .put("includedTypes", JSONArray().put("gas_station"))
            .put("maxResultCount", 20)
            .put("rankPreference", "DISTANCE")
            .put("locationRestriction", JSONObject().put("circle", JSONObject()
                .put("center", JSONObject().put("latitude", lat).put("longitude", lng))
                .put("radius", RADIUS_METERS)))

        val conn = URL(ENDPOINT).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("X-Goog-Api-Key", apiKey)
            conn.setRequestProperty("X-Goog-FieldMask", FIELDS)
            conn.outputStream.use { it.write(body.toString().toByteArray()) }

            if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                val error = conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                Log.e("GasStationFinder", "Places API ${conn.responseCode}: $error")
                throw IOException("Places API returned ${conn.responseCode}")
            }
            val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            return sortStations(parse(json, lat, lng))
        } finally {
            conn.disconnect()
        }
    }

    private fun parse(json: JSONObject, lat: Double, lng: Double): List<GasStation> {
        val places = json.optJSONArray("places") ?: return emptyList()
        return (0 until places.length()).map { i ->
            val place = places.getJSONObject(i)
            val location = place.getJSONObject("location")
            val stationLat = location.getDouble("latitude")
            val stationLng = location.getDouble("longitude")
            val meters = FloatArray(1)
            Location.distanceBetween(lat, lng, stationLat, stationLng, meters)
            GasStation(
                id = place.optString("id"),
                name = place.optJSONObject("displayName")?.optString("text").orEmpty().ifBlank { "Gas station" },
                address = place.optString("formattedAddress"),
                lat = stationLat,
                lng = stationLng,
                miles = meters[0] / METERS_PER_MILE,
                openNow = place.optJSONObject("currentOpeningHours")
                    ?.takeIf { it.has("openNow") }?.getBoolean("openNow")
            )
        }
    }
}
