package com.example.ecodriver


import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import com.example.ecodriver.ui.components.EcoDriverTopBar
import com.example.ecodriver.ui.navigation.EcoDriverNavHost
import com.example.ecodriver.ui.theme.EcoDriverTheme
import androidx.activity.viewModels
import com.example.ecodriver.ui.ObdViewModel
import android.util.Log
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.result.contract.ActivityResultContracts
import com.example.ecodriver.ui.components.UnfinishedTripDialog

class MainActivity : ComponentActivity() {
    private val obdViewModel: ObdViewModel by viewModels()

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        Log.d("MainActivity", "permissions $results")
        // Missing from results = already granted. Notifications are optional: the session runs without them.
        if (results[Manifest.permission.BLUETOOTH_CONNECT] != false) startObdSession()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            EcoDriverTheme {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = MaterialTheme.colorScheme.primary,
                    topBar = { EcoDriverTopBar(obdViewModel) }
                ) { innerPadding ->
                    EcoDriverNavHost(obdViewModel, modifier = Modifier.padding(innerPadding))
                }
                obdViewModel.unfinishedTrip?.let { trip ->
                    UnfinishedTripDialog(
                        trip = trip,
                        onKeep = { obdViewModel.keepUnfinishedTrip() },
                        onDiscard = { obdViewModel.discardUnfinishedTrip() },
                    )
                }
            }
        }

        val missing = buildList {
            if (Build.VERSION.SDK_INT >= 31) add(Manifest.permission.BLUETOOTH_CONNECT)
            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS) // trip notification
        }.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isEmpty()) startObdSession() else permissionLauncher.launch(missing.toTypedArray())
    }

    private fun startObdSession() {
        obdViewModel.connectIfIdle()
    }

}
