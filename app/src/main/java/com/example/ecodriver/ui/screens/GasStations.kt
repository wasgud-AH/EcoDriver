package com.example.ecodriver.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.CancellationSignal
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.example.ecodriver.BuildConfig
import com.example.ecodriver.data.GasStation
import com.example.ecodriver.data.GasStationFinder
import com.example.ecodriver.ui.theme.ButtonGreen
import com.example.ecodriver.ui.theme.EvenDarkerGrey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

private const val GOOGLE_MAPS_PACKAGE = "com.google.android.apps.maps"

@Composable
fun GasStationsScreen() {
    val context = LocalContext.current
    var hasPermission by remember { mutableStateOf(hasLocationPermission(context)) }
    var stations by remember { mutableStateOf<List<GasStation>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasPermission = results.values.any { it }
        if (!hasPermission) error = "Location permission is needed to find nearby stations."
    }

    LaunchedEffect(hasPermission) {
        if (BuildConfig.MAPS_API_KEY.isBlank()) {
            error = "No Maps API key set. Add MAPS_API_KEY to local.properties."
            return@LaunchedEffect
        }
        if (!hasPermission) {
            permissionLauncher.launch(arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ))
            return@LaunchedEffect
        }
        loading = true
        error = null
        val location = currentLocation(context)
        if (location == null) {
            error = "Couldn't get your location. Is location turned on?"
        } else {
            try {
                stations = withContext(Dispatchers.IO) {
                    GasStationFinder.fetch(BuildConfig.MAPS_API_KEY, location.latitude, location.longitude)
                }
                if (stations.isEmpty()) error = "No gas stations found within 5 miles."
            } catch (e: Exception) {
                error = "Couldn't load gas stations: ${e.message}"
            }
        }
        loading = false
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Closest gas stations", color = Color.White, style = MaterialTheme.typography.titleLarge)

        when {
            loading -> CircularProgressIndicator(
                Modifier.padding(32.dp).align(Alignment.CenterHorizontally)
            )
            error != null -> {
                Text(error!!, color = Color.White, modifier = Modifier.padding(vertical = 16.dp))
                // Backup when the in-app list can't load: Google Maps' own gas search.
                Button(
                    onClick = { openNearbyGasStations(context) },
                    colors = ButtonDefaults.buttonColors(containerColor = ButtonGreen, contentColor = Color.White)
                ) { Text("Open in Google Maps") }
            }
            else -> LazyColumn(
                Modifier.weight(1f).padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(stations) { station ->
                    GasStationRow(station) { openStation(context, station) }
                }
                item {
                    TextButton(onClick = { openNearbyGasStations(context) }) {
                        Text("Open in Google Maps", color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun GasStationRow(station: GasStation, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(EvenDarkerGrey)
            .clickable { onClick() }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(station.name, color = Color.White, style = MaterialTheme.typography.titleMedium)
            Text(station.address, color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
        }
        Text("%.1f mi".format(station.miles), color = Color.White, style = MaterialTheme.typography.titleMedium)
    }
}

private fun hasLocationPermission(context: Context) =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

@SuppressLint("MissingPermission") // only called after the permission check above
private suspend fun currentLocation(context: Context): Location? {
    val manager = context.getSystemService(LocationManager::class.java) ?: return null
    val provider = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        .firstOrNull { manager.isProviderEnabled(it) } ?: return null
    return withTimeoutOrNull(15_000) {
        suspendCancellableCoroutine { cont ->
            val cancel = CancellationSignal()
            cont.invokeOnCancellation { cancel.cancel() }
            LocationManagerCompat.getCurrentLocation(
                manager, provider, cancel, ContextCompat.getMainExecutor(context)
            ) { cont.resume(it) }
        }
    } ?: manager.getLastKnownLocation(provider)
}

// Opens Google Maps' own nearby gas search (shows prices, but can't sort by them).
fun openNearbyGasStations(context: Context) = openMaps(
    context,
    appUri = "geo:0,0?q=gas+station",
    webUrl = "https://www.google.com/maps/search/gas+station"
)

// Opens the station's own Maps page, which shows its price and a Directions button.
private fun openStation(context: Context, station: GasStation) {
    val url = "https://www.google.com/maps/search/?api=1&query=${Uri.encode(station.name)}&query_place_id=${station.id}"
    openMaps(context, appUri = url, webUrl = url)
}

// Goes straight to Google Maps (no "Open with" picker); falls back to the browser if Maps isn't installed.
private fun openMaps(context: Context, appUri: String, webUrl: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(appUri)).setPackage(GOOGLE_MAPS_PACKAGE))
    } catch (e: ActivityNotFoundException) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(webUrl)))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, "No maps app or browser found", Toast.LENGTH_SHORT).show()
        }
    }
}
