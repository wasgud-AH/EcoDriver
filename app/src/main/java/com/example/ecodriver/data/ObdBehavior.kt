package com.example.ecodriver.data

import android.util.Log
import com.github.eltonvs.obd.command.AdaptiveTimingMode
import com.github.eltonvs.obd.command.ObdProtocols
import com.github.eltonvs.obd.command.Switcher
import com.github.eltonvs.obd.command.at.ResetAdapterCommand
import com.github.eltonvs.obd.command.at.SelectProtocolCommand
import com.github.eltonvs.obd.command.at.SetAdaptiveTimingCommand
import com.github.eltonvs.obd.command.at.SetEchoCommand
import com.github.eltonvs.obd.command.at.SetHeadersCommand
import com.github.eltonvs.obd.command.at.SetLineFeedCommand
import com.github.eltonvs.obd.command.at.SetSpacesCommand
import com.github.eltonvs.obd.command.control.TroubleCodesCommand
import com.github.eltonvs.obd.command.control.VINCommand
import com.github.eltonvs.obd.command.engine.RPMCommand
import com.github.eltonvs.obd.command.ObdCommand
import com.github.eltonvs.obd.command.control.*
import com.github.eltonvs.obd.command.egr.*
import com.github.eltonvs.obd.command.engine.*
import com.github.eltonvs.obd.command.fuel.*
import com.github.eltonvs.obd.command.pressure.*
import com.github.eltonvs.obd.command.temperature.*
import com.github.eltonvs.obd.connection.ObdDeviceConnection
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.CancellationException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

private const val TAG = "ObdBehavior"

// Latest RPM reading, shown by ConnectionStatus
var rpmText by mutableStateOf("-")
var vin by mutableStateOf("-")

// Every other PID, keyed by the library's command name
val obdValues = mutableStateMapOf<String, String>()

// Read once per connection: these don't change during a drive
private val onceCommands = listOf(
    TroubleCodesCommand(), PendingTroubleCodesCommand(), PermanentTroubleCodesCommand(),
    DTCNumberCommand(), MILOnCommand(), FuelTypeCommand(),
    DistanceMILOnCommand(), DistanceSinceCodesClearedCommand(),
    TimeSinceMILOnCommand(), TimeSinceCodesClearedCommand(),
)

// Read every loop, next to RPM
private val fastCommands = listOf(
    SpeedCommand(), ThrottlePositionCommand(), LoadCommand(),
    MassAirFlowCommand(), FuelConsumptionRateCommand(),
)

// Read every 10th loop (~every few seconds)
private val slowCommands = listOf(
    EngineCoolantTemperatureCommand(), AirIntakeTemperatureCommand(),
    AmbientAirTemperatureCommand(), OilTemperatureCommand(),
    FuelLevelCommand(), EthanolLevelCommand(), ModuleVoltageCommand(),
    BarometricPressureCommand(), IntakeManifoldPressureCommand(), FuelPressureCommand(),
    FuelRailPressureCommand(), FuelRailGaugePressureCommand(),
    AbsoluteLoadCommand(), RelativeThrottlePositionCommand(), RuntimeCommand(), TimingAdvanceCommand(),
    FuelTrimCommand(FuelTrimCommand.FuelTrimBank.SHORT_TERM_BANK_1),
    FuelTrimCommand(FuelTrimCommand.FuelTrimBank.LONG_TERM_BANK_1),
    FuelTrimCommand(FuelTrimCommand.FuelTrimBank.SHORT_TERM_BANK_2),
    FuelTrimCommand(FuelTrimCommand.FuelTrimBank.LONG_TERM_BANK_2),
    CommandedEquivalenceRatioCommand(),
    CommandedEgrCommand(), EgrErrorCommand(),
)

// Failed reads in a row per command; unsupported PIDs get skipped so they don't slow the loop
private val failures = mutableMapOf<String, Int>()

suspend fun readObd(inputStream: InputStream, outputStream: OutputStream) {
    val obdConnection = ObdDeviceConnection(inputStream, outputStream)
    failures.clear()

    // Recommended low-noise ELM327 setup
    obdConnection.run(ResetAdapterCommand())
    obdConnection.run(SetEchoCommand(Switcher.OFF))
    obdConnection.run(SetLineFeedCommand(Switcher.OFF))
    obdConnection.run(SetSpacesCommand(Switcher.OFF))
    obdConnection.run(SetHeadersCommand(Switcher.OFF))
    obdConnection.run(SetAdaptiveTimingCommand(AdaptiveTimingMode.AUTO_1))
    obdConnection.run(SelectProtocolCommand(ObdProtocols.AUTO))

    // First PID makes the adapter search for the car's protocol, which can take ~10 s
    readOrNull { obdConnection.run(RPMCommand(), maxRetries = 20) }

    // Read once: these don't change during a drive
    val vinresponse = readOrNull { obdConnection.run(VINCommand()) }
    vin = vinresponse?.value?.ifBlank { null } ?: "n/a"
    onceCommands.forEach { obdConnection.readInto(it) }
    Log.d(TAG, "VIN: ${vin}, once-read: $obdValues")

    var tick = 0
    while (currentCoroutineContext().isActive) {
        val rpm = readOrNull { obdConnection.run(RPMCommand()) }
        if (rpm != null) {
            ecuStatus = ConnectionState.Connected
            rpmText = "${rpm.value} ${rpm.unit}"
            fastCommands.forEach { obdConnection.readInto(it) }
            if (tick++ % 10 == 0) slowCommands.forEach { obdConnection.readInto(it) }
        } else {
            ecuStatus = ConnectionState.Connecting
        }
        delay(250)
    }
}

// Stores a reading in obdValues; stops asking for a PID after 3 failed reads in a row
private suspend fun ObdDeviceConnection.readInto(cmd: ObdCommand) {
    val fails = failures[cmd.name] ?: 0
    if (fails >= 3) return
    // 1 retry, not the library's 5: unsupported PIDs would otherwise stall the loop (and RPM) for seconds
    val r = readOrNull { run(cmd, maxRetries = 1) }
    if (r == null) {
        failures[cmd.name] = fails + 1
        return
    }
    failures.remove(cmd.name)
    obdValues[cmd.name] = "${r.value} ${r.unit}".trim()
}

// Null when the car answers with an error (NO DATA, UNABLE TO CONNECT...) or a reply
// the library can't parse (too short, two ECUs answering at once...).
// Socket errors and cancellation still throw and end the session in runBluetoothObdSession.
private inline fun <T> readOrNull(block: () -> T): T? = try {
    block()
} catch (e: IOException) {
    throw e
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Log.w(TAG, "OBD read failed: ${e.message}")
    null
}
