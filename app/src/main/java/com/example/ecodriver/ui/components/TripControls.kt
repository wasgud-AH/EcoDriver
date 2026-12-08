package com.example.ecodriver.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import com.example.ecodriver.data.Trip
import com.example.ecodriver.data.tripMpgText
import com.example.ecodriver.data.tripMpg
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Dialog shown on launch when a trip was left unfinished (app killed mid-drive). */
@Composable
fun UnfinishedTripDialog(
    trip: Trip,
    onKeep: () -> Unit,
    onDiscard: () -> Unit,
) {
    val whenText = SimpleDateFormat("MMM d, h:mm a", Locale.US)
        .format(Date(trip.startMs))
    val distance = String.format(Locale.US, "%.1f mi", trip.distanceMi)
    val mpg = trip.mpg?.let { String.format(Locale.US, "%.1f MPG", it) } ?: "-- MPG"

    AlertDialog(
        onDismissRequest = { /* require explicit Keep/Discard */ },
        title = { Text("Unfinished trip") },
        text = {
            Text(
                "Your last trip ($whenText) didn't save cleanly — the app was " +
                "closed or killed mid-drive.\n\n" +
                "Distance: $distance\n" +
                "Fuel economy: $mpg\n\n" +
                "Keep it as a saved trip, or discard it?"
            )
        },
        confirmButton = { TextButton(onClick = onKeep) { Text("Keep", fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDiscard) { Text("Discard") } },
    )
}
