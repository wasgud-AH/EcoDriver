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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.example.ecodriver.BuildConfig
import com.example.ecodriver.data.GasStation
import com.example.ecodriver.data.GasStationFinder
import com.example.ecodriver.ui.components.CardShape
import com.example.ecodriver.ui.components.EcoCard
import com.example.ecodriver.ui.components.EcoTitle
import com.example.ecodriver.ui.components.GreenButton
import com.example.ecodriver.ui.components.ScreenPadding
import com.example.ecodriver.ui.theme.Amber
import com.example.ecodriver.ui.theme.Background
import com.example.ecodriver.ui.theme.ButtonGreen
import com.example.ecodriver.ui.theme.TextPrimary
import com.example.ecodriver.ui.theme.TextSecondary
import java.util.Locale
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

    GasStationsContent(
        stations = stations,
        loading = loading,
        error = error,
        onOpen = { openStation(context, it) },
        onDirections = { openDirections(context, it) },
        onOpenMaps = { openNearbyGasStations(context) },
    )
}

@Composable
private fun GasStationsContent(
    stations: List<GasStation>,
    loading: Boolean,
    error: String?,
    onOpen: (GasStation) -> Unit,
    onDirections: (GasStation) -> Unit,
    onOpenMaps: () -> Unit,
) {
    LazyColumn(
        Modifier.fillMaxSize().background(Background),
        contentPadding = ScreenPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { EcoTitle("Find gas") }
        when {
            loading -> item {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = ButtonGreen)
                }
            }
            error != null -> item {
                EcoCard(Modifier.fillMaxWidth()) {
                    Text(error, color = TextPrimary)
                    // Backup when the in-app list can't load: Google Maps' own gas search.
                    GreenButton("Open in Google Maps", Modifier.padding(top = 12.dp), onClick = onOpenMaps)
                }
            }
            else -> {
                items(stations, key = { it.id }) { station ->
                    GasStationRow(station, onOpen = { onOpen(station) }, onDirections = { onDirections(station) })
                }
                item {
                    TextButton(onClick = onOpenMaps) { Text("Open in Google Maps", color = ButtonGreen) }
                }
            }
        }
    }
}

@Composable
private fun GasStationRow(station: GasStation, onOpen: () -> Unit, onDirections: () -> Unit) {
    val closed = station.openNow == false
    EcoCard(Modifier.fillMaxWidth().clip(CardShape).clickable(onClick = onOpen)) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(
                    station.name,
                    color = if (closed) TextSecondary else TextPrimary,
                    fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                )
                Text(station.address, color = TextSecondary, fontSize = 13.sp)
            }
            Text(
                String.format(Locale.US, "%.1f mi", station.miles),
                color = if (closed) TextSecondary else TextPrimary,
                fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 12.dp),
            )
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            when (station.openNow) {
                true -> Text("Open now", color = ButtonGreen, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                false -> Text("Closed", color = Amber, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                null -> Text("Hours unknown", color = TextSecondary, fontSize = 14.sp)
            }
            Spacer(Modifier.weight(1f))
            GreenButton("Directions", onClick = onDirections)
        }
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
internal fun GasStationsPreview() {
    GasStationsContent(
        stations = listOf(
            GasStation("1", "Shell", "1450 W Main St, Springfield", 0.0, 0.0, 0.4, true),
            GasStation("2", "Costco Gasoline", "2200 Commerce Dr, Springfield", 0.0, 0.0, 1.8, true),
            GasStation("3", "Speedway", "88 Elm Ave, Springfield", 0.0, 0.0, 2.3, null),
            GasStation("4", "Sunoco", "512 Route 9, Springfield", 0.0, 0.0, 0.9, false),
        ),
        loading = false, error = null, onOpen = {}, onDirections = {}, onOpenMaps = {},
    )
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

// Starts Google Maps driving directions to the station.
private fun openDirections(context: Context, station: GasStation) {
    // Name and address, not lat/lng: with coordinates Maps picks whatever business sits on them (a kiosk inside the station)
    val url = "https://www.google.com/maps/dir/?api=1&destination=${Uri.encode("${station.name}, ${station.address}")}" +
        "&destination_place_id=${station.id}&travelmode=driving"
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
