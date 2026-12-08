package com.example.ecodriver.data

import android.util.Log
import com.github.eltonvs.obd.command.ObdCommand
import com.github.eltonvs.obd.command.ObdRawResponse
import com.github.eltonvs.obd.command.ObdResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.TimeoutException

/**
 * Stands in for the library's ObdDeviceConnection, whose reader sleeps 500 ms whenever no byte is
 * waiting: every PID cost at least 0.5 s, and replies slower than that were cut off and failed.
 * This one reads until the ELM327's '>' prompt and still parses with the library's commands.
 */
class ElmConnection(private val input: InputStream, private val output: OutputStream) {

    /** Throws TimeoutException when the adapter doesn't finish its reply within timeoutMs. */
    suspend fun run(cmd: ObdCommand, timeoutMs: Long = 2_000): ObdResponse = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        while (input.available() > 0) input.read() // leftovers of a timed-out reply would corrupt this one
        output.write("${cmd.rawCommand}\r".toByteArray())
        output.flush()
        val reply = StringBuilder()
        while (true) {
            if (input.available() > 0) {
                val c = input.read()
                if (c < 0) throw IOException("OBD stream closed")
                if (c == '>'.code) break
                reply.append(c.toChar())
            } else {
                if (System.currentTimeMillis() - start > timeoutMs) throw TimeoutException("No reply to ${cmd.rawCommand}")
                delay(5)
            }
        }
        val raw = reply.toString().replace("SEARCHING...", "").trim()
        try {
            cmd.handleResponse(ObdRawResponse(raw, System.currentTimeMillis() - start))
        } catch (e: Exception) {
            Log.w("ElmConnection", "${cmd.rawCommand} -> '$raw'") // the exact reply, to see why a PID fails
            throw e
        }
    }
}
