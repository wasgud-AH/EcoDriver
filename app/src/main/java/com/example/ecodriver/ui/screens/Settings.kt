package com.example.ecodriver.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ecodriver.data.demoModeEnabled
import com.example.ecodriver.data.saveObdAddress
import com.example.ecodriver.data.savedObdAddress
import com.example.ecodriver.data.setDemoMode
import com.example.ecodriver.ui.ObdViewModel
import com.example.ecodriver.ui.components.EcoCard
import com.example.ecodriver.ui.components.EcoTitle
import com.example.ecodriver.ui.components.GreenButton
import com.example.ecodriver.ui.components.ScreenPadding
import com.example.ecodriver.ui.theme.Background
import com.example.ecodriver.ui.theme.ButtonGreen
import com.example.ecodriver.ui.theme.TextPrimary
import com.example.ecodriver.ui.theme.TextSecondary

@Composable
fun SettingsScreen(obdViewModel: ObdViewModel) {
    val context = LocalContext.current
    var needsRestart by remember { mutableStateOf(false) }
    var address by remember { mutableStateOf(savedObdAddress(context)) }
    SettingsContent(
        address = address,
        onForget = {
            obdViewModel.disconnect() // drop the old adapter so Connect shows the device list
            saveObdAddress(context, null)
            address = null
            Toast.makeText(context, "OBD device forgotten. Tap Connect to pick another.", Toast.LENGTH_SHORT).show()
        },
        demoMode = demoModeEnabled,
        needsRestart = needsRestart,
        onDemoModeChange = { setDemoMode(it); needsRestart = true },
        onRestart = {
            obdViewModel.disconnect()
            obdViewModel.connect()
            needsRestart = false
        },
    )
}

@Composable
private fun SettingsContent(
    address: String?,
    onForget: () -> Unit,
    demoMode: Boolean,
    needsRestart: Boolean,
    onDemoModeChange: (Boolean) -> Unit,
    onRestart: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().background(Background).verticalScroll(rememberScrollState()).padding(ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        EcoTitle("Settings")
        EcoCard(Modifier.fillMaxWidth()) {
            Text("OBD adapter", color = TextSecondary, fontSize = 14.sp)
            Text(address ?: "No adapter saved", color = TextPrimary, fontSize = 18.sp)
        }
        GreenButton("Forget OBD device", Modifier.fillMaxWidth(), enabled = address != null, onClick = onForget)
        EcoCard(Modifier.fillMaxWidth()) {
            Text("Demo", color = TextSecondary, fontSize = 14.sp)
            Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text("Demo mode", color = TextPrimary, fontSize = 16.sp)
                    Text(
                        "Plays scripted fake data instead of the Bluetooth adapter, so you can show the app without a car.",
                        color = TextSecondary, fontSize = 14.sp,
                    )
                }
                Switch(
                    checked = demoMode,
                    onCheckedChange = onDemoModeChange,
                    colors = SwitchDefaults.colors(checkedTrackColor = ButtonGreen),
                )
            }
        }
        if (needsRestart) {
            Text("Restart the session to apply.", color = TextSecondary, fontSize = 14.sp)
            GreenButton("Restart session now", Modifier.fillMaxWidth(), onClick = onRestart)
        }
    }
}

@Preview(widthDp = 390, heightDp = 700)
@Composable
private fun SettingsPreview() {
    SettingsContent(address = "00:1D:A5:68:98:8B", onForget = {}, demoMode = true, needsRestart = true, onDemoModeChange = {}, onRestart = {})
}
