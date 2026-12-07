package com.example.ecodriver.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.ecodriver.ui.theme.EvenDarkerGrey
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Spacer
import com.example.ecodriver.data.ConnectionState
import com.example.ecodriver.data.TripRecorder
import com.example.ecodriver.data.TripState
import com.example.ecodriver.data.elmStatus
import com.example.ecodriver.data.elapsedText
import com.example.ecodriver.ui.ObdViewModel

@Composable
fun EcoDriverTopBar(
    obdViewModel: ObdViewModel,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().statusBarsPadding().height(56.dp)
            .background(color = EvenDarkerGrey),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
    ) {
        Text(
            text = "EcoDriver",
            modifier = Modifier.padding(horizontal = 16.dp),
            style = MaterialTheme.typography.titleLarge,
            color = Color.White,
        )
        Spacer(Modifier.weight(1f))
        if (elmStatus == ConnectionState.Connected) {
            TripStatus(obdViewModel)
        }
    }
}

@Composable
private fun TripStatus(obdViewModel: ObdViewModel) {
    val active = TripRecorder.isActive
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 8.dp)) {
        if (active) {
            val elapsed = (TripState.nowMs - TripState.startMs).coerceAtLeast(0L)
            Text(
                text = elapsedText(elapsed),
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
            )
        }
        TextButton(onClick = {
            if (active) obdViewModel.endTrip() else obdViewModel.startTrip()
        }) {
            Text(
                text = if (active) "End Trip" else "Start Trip",
                color = Color.White,
            )
        }
    }
}
