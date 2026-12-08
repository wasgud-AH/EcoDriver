package com.example.ecodriver.ui

import android.app.Application
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ecodriver.data.EcoDb
import com.example.ecodriver.data.ObdService
import com.example.ecodriver.data.Trip
import com.example.ecodriver.data.TripRecorder
import com.example.ecodriver.data.TripState
import com.example.ecodriver.data.demoModeEnabled
import com.example.ecodriver.data.ensureActiveVehicle
import com.example.ecodriver.data.needsDevicePick
import com.example.ecodriver.data.runBluetoothObdSession
import com.example.ecodriver.data.runDemoObdSession
import com.example.ecodriver.data.saveObdAddress
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch

class ObdViewModel(app: Application) : AndroidViewModel(app) {
    private var sessionJob: Job? = null

    // Unfinished trip found on launch (app killed mid-drive). Shown as a dialog.
    var unfinishedTrip by mutableStateOf<Trip?>(null)
        private set

    init {
        EcoDb.init(app)
        viewModelScope.launch {
            val vehicleId = ensureActiveVehicle()
            unfinishedTrip = EcoDb.db.trips().unfinished(vehicleId)
        }
    }

    fun connect() {
        val old = sessionJob
        sessionJob = viewModelScope.launch {
            old?.cancelAndJoin()          // wait for demo/real session to fully clean up
            if (demoModeEnabled) runDemoObdSession()
            else {
                // Started after the old session's cleanup, whose stop() would otherwise end it
                ObdService.start(getApplication())
                try {
                    runBluetoothObdSession(getApplication())
                } finally {
                    ObdService.stop(getApplication())
                }
            }
        }
    }

    // The ViewModel outlives activity recreation (rotation), so a running session and trip are kept
    fun connectIfIdle() {
        if (sessionJob?.isActive != true) connect()
    }

    fun disconnect() {
        sessionJob?.cancel()
    }

    fun pickDevice(address: String) {
        saveObdAddress(getApplication(), address)
        needsDevicePick = false
        connect()
    }

    /** Finishes the current trip and freezes the dashboard until startTrip() is called. */
    fun endTrip() {
        viewModelScope.launch {
            TripRecorder.finish()
            TripState.reset(SystemClock.elapsedRealtime())
        }
    }

    /** Starts a new trip. If one is somehow still active, finish it first. */
    fun startTrip() {
        viewModelScope.launch {
            if (TripRecorder.isActive) TripRecorder.finish()
            TripState.reset(SystemClock.elapsedRealtime())
            TripRecorder.start()
        }
    }

    /** Crash recovery: seal the unfinished trip with endMs = now. */
    fun keepUnfinishedTrip() {
        val t = unfinishedTrip ?: return
        viewModelScope.launch {
            EcoDb.db.trips().update(t.copy(endMs = System.currentTimeMillis()))
            unfinishedTrip = null
        }
    }

    /** Crash recovery: throw away the unfinished trip and its samples/events. */
    fun discardUnfinishedTrip() {
        val t = unfinishedTrip ?: return
        viewModelScope.launch {
            EcoDb.db.trips().deleteById(t.id)
            unfinishedTrip = null
        }
    }
}
