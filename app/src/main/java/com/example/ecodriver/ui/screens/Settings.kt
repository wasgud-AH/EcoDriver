package com.example.ecodriver.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ecodriver.data.demoModeEnabled
import com.example.ecodriver.data.setDemoMode
import com.example.ecodriver.ui.ObdViewModel

@Composable
fun SettingsScreen(obdViewModel: ObdViewModel) {
    var needsRestart by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineSmall)
        Text(
            "More options will live here later.",
            style = MaterialTheme.typography.bodyMedium,
        )

        HorizontalDivider()

        Text("Demo", style = MaterialTheme.typography.titleMedium)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Demo Mode", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "Replaces the Bluetooth OBD session with scripted fake data so you can show the app without a car or adapter.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Switch(
                checked = demoModeEnabled,
                onCheckedChange = { on ->
                    setDemoMode(on)
                    needsRestart = true
                },
            )
        }

        if (needsRestart) {
            Text(
                "Restart the session to apply.",
                style = MaterialTheme.typography.bodySmall,
            )
            Button(onClick = {
                obdViewModel.disconnect()
                obdViewModel.connect()
                needsRestart = false
            }) {
                Text("Restart session now")
            }
        }
    }
}
