package com.example.ecodriver.data

import android.os.SystemClock
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.util.Locale

// Demo Mode: feeds synthetic OBD readings into the same state maps that
// readObd() populates, then calls TripState / TripRecorder on the same 250 ms
// cadence. Downstream code (MPG engine, harsh detection, trip recorder,
// dashboard) can't tell the difference between a real and a demo drive.

private const val LOOP_MS = 250L
private const val LOOP_LENGTH_S = 160.0 // script repeats every 160 s

private data class DemoFrame(
    val rpm: Double,
    val speedKmh: Double,
    val throttlePct: Double,
    val mafGps: Double,
    val fuelRateLph: Double,
    val loadPct: Double,
    val coolantC: Double,
    val mapKpa: Double,
    val stftPct: Double,
    val ltftPct: Double,
    val voltage: Double,
)

/**
 * Scripted 160 s loop:
 *   0–8      idle
 *   8–16     gentle accel 0 → 50 km/h
 *   16–40    cruise 55 km/h
 *   40–48    coast 55 → 45 km/h, 0 fuel   → DFCO fires
 *   48–53    brake 45 → 5 km/h
 *   53–60    idle
 *   60–64    HARSH ACCEL 0 → 50 km/h in 4 s  (~7.8 mph/s)
 *   64–80    cruise 70 km/h
 *   80–83    HARSH BRAKE 70 → 0 km/h in 3 s  (~14.5 mph/s)
 *   83–160   long idle  → IDLE_LONG fires around 143 s
 */
private fun frameAt(tSec: Double, coolantC: Double): DemoFrame {
    val t = tSec % LOOP_LENGTH_S
    val stft = 2.0 * kotlin.math.sin(tSec * 0.7)
    val ltft = 1.5 * kotlin.math.sin(tSec * 0.2)

    return when {
        t < 8.0 -> DemoFrame(
            rpm = 800.0, speedKmh = 0.0, throttlePct = 0.0,
            mafGps = 3.0, fuelRateLph = 0.8, loadPct = 20.0,
            coolantC = coolantC, mapKpa = 30.0,
            stftPct = stft, ltftPct = ltft, voltage = 13.8,
        )
        t < 16.0 -> {
            val p = (t - 8.0) / 8.0
            DemoFrame(
                rpm = lerp(800.0, 2200.0, p), speedKmh = lerp(0.0, 50.0, p),
                throttlePct = 25.0, mafGps = lerp(3.0, 15.0, p),
                fuelRateLph = lerp(0.8, 4.0, p), loadPct = 40.0,
                coolantC = coolantC, mapKpa = lerp(30.0, 55.0, p),
                stftPct = stft, ltftPct = ltft, voltage = 13.9,
            )
        }
        t < 40.0 -> DemoFrame(
            rpm = 1900.0, speedKmh = 55.0, throttlePct = 15.0,
            mafGps = 12.0, fuelRateLph = 3.0, loadPct = 30.0,
            coolantC = coolantC, mapKpa = 45.0,
            stftPct = stft, ltftPct = ltft, voltage = 13.9,
        )
        t < 48.0 -> {
            val p = (t - 40.0) / 8.0
            DemoFrame( // coast: throttle 0 + 0 fuel + speed > 5 km/h → DFCO
                rpm = lerp(1900.0, 1200.0, p), speedKmh = lerp(55.0, 45.0, p),
                throttlePct = 0.0, mafGps = 4.0, fuelRateLph = 0.0,
                loadPct = 15.0, coolantC = coolantC,
                mapKpa = lerp(45.0, 25.0, p),
                stftPct = stft, ltftPct = ltft, voltage = 13.9,
            )
        }
        t < 53.0 -> {
            val p = (t - 48.0) / 5.0
            DemoFrame(
                rpm = lerp(1200.0, 800.0, p), speedKmh = lerp(45.0, 5.0, p),
                throttlePct = 0.0, mafGps = 4.0, fuelRateLph = 0.0,
                loadPct = 18.0, coolantC = coolantC, mapKpa = 25.0,
                stftPct = stft, ltftPct = ltft, voltage = 13.8,
            )
        }
        t < 60.0 -> DemoFrame(
            rpm = 750.0, speedKmh = 0.0, throttlePct = 0.0,
            mafGps = 3.0, fuelRateLph = 0.8, loadPct = 20.0,
            coolantC = coolantC, mapKpa = 30.0,
            stftPct = stft, ltftPct = ltft, voltage = 13.8,
        )
        t < 64.0 -> {
            val p = (t - 60.0) / 4.0 // 0 → 50 km/h in 4 s = ~7.8 mph/s → harsh accel
            DemoFrame(
                rpm = lerp(800.0, 3800.0, p), speedKmh = lerp(0.0, 50.0, p),
                throttlePct = 60.0, mafGps = lerp(3.0, 35.0, p),
                fuelRateLph = lerp(0.8, 12.0, p), loadPct = 70.0,
                coolantC = coolantC, mapKpa = lerp(30.0, 85.0, p),
                stftPct = stft, ltftPct = ltft, voltage = 13.9,
            )
        }
        t < 80.0 -> DemoFrame(
            rpm = 2100.0, speedKmh = 70.0, throttlePct = 18.0,
            mafGps = 18.0, fuelRateLph = 4.5, loadPct = 35.0,
            coolantC = coolantC, mapKpa = 50.0,
            stftPct = stft, ltftPct = ltft, voltage = 13.9,
        )
        t < 83.0 -> {
            val p = (t - 80.0) / 3.0 // 70 → 0 km/h in 3 s = ~14.5 mph/s → harsh brake
            DemoFrame(
                rpm = lerp(2100.0, 800.0, p), speedKmh = lerp(70.0, 0.0, p),
                throttlePct = 0.0, mafGps = 4.0, fuelRateLph = 0.0,
                loadPct = 20.0, coolantC = coolantC, mapKpa = 25.0,
                stftPct = stft, ltftPct = ltft, voltage = 13.8,
            )
        }
        else -> DemoFrame( // long idle — IDLE_LONG fires after 60 s of this
            rpm = 750.0, speedKmh = 0.0, throttlePct = 0.0,
            mafGps = 3.0, fuelRateLph = 0.8, loadPct = 20.0,
            coolantC = coolantC, mapKpa = 30.0,
            stftPct = stft, ltftPct = ltft, voltage = 13.8,
        )
    }
}

private fun lerp(a: Double, b: Double, t: Double): Double {
    val c = t.coerceIn(0.0, 1.0)
    return a + (b - a) * c
}

/** Mirrors readObd()'s setup + loop + teardown, but writes fake values instead of reading hardware. */
suspend fun runDemoObdSession() {
    elmStatus = ConnectionState.Connected
    ecuStatus = ConnectionState.Connecting

    TripState.reset(SystemClock.elapsedRealtime())
    TripRecorder.start()
    obdValues.clear()
    obdNumbers.clear()
    obdUnits.clear()

    val startMs = SystemClock.elapsedRealtime()
    var coolantC = 60.0

    delay(500) // brief "handshake" so the UI sees Connecting → Connected, like a real adapter
    ecuStatus = ConnectionState.Connected

    try {
        while (currentCoroutineContext().isActive) {
            val now = SystemClock.elapsedRealtime()
            val tSec = (now - startMs) / 1000.0
            coolantC = (coolantC + 0.3).coerceAtMost(92.0) // warms up over ~110 s

            writeFrame(frameAt(tSec, coolantC))

            if (TripRecorder.isActive) TripState.update(now)
            TripRecorder.tick(now)
            delay(LOOP_MS)
        }
    } finally {
        withContext(NonCancellable) { TripRecorder.finish() }
        elmStatus = ConnectionState.Disconnected
        ecuStatus = ConnectionState.Disconnected
        rpmText = "-"
        obdValues.clear()
        obdNumbers.clear()
        obdUnits.clear()
    }
}

private fun writeFrame(f: DemoFrame) {
    put(Pid.RPM, f.rpm, "%.0f", "rpm")
    put(Pid.SPEED, f.speedKmh, "%.0f", "km/h")
    put(Pid.THROTTLE, f.throttlePct, "%.1f", "%")
    put(Pid.MAF, f.mafGps, "%.1f", "g/s")
    put(Pid.FUEL_RATE, f.fuelRateLph, "%.2f", "L/h")
    put(Pid.LOAD, f.loadPct, "%.1f", "%")
    put(Pid.COOLANT, f.coolantC, "%.0f", "°C")
    put(Pid.MAP, f.mapKpa, "%.0f", "kPa")
    put(Pid.STFT_B1, f.stftPct, "%.1f", "%")
    put(Pid.LTFT_B1, f.ltftPct, "%.1f", "%")
    put(Pid.VOLTAGE, f.voltage, "%.1f", "V")
    rpmText = String.format(Locale.US, "%.0f rpm", f.rpm)
}

private fun put(key: String, value: Double, format: String, unit: String) {
    obdValues[key] = String.format(Locale.US, format, value)
    obdNumbers[key] = value
    obdUnits[key] = unit
}
