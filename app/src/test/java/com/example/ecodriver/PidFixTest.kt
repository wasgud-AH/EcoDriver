package com.example.ecodriver

import com.example.ecodriver.data.PidFix
import com.github.eltonvs.obd.command.ObdRawResponse
import com.github.eltonvs.obd.command.engine.RuntimeCommand
import com.github.eltonvs.obd.command.fuel.FuelTrimCommand
import com.github.eltonvs.obd.command.fuel.FuelTrimCommand.FuelTrimBank
import org.junit.Assert.assertEquals
import org.junit.Test

class PidFixTest {
    @Test
    fun sendsCorrectedPidAndKeepsName() {
        val ltft = PidFix(FuelTrimCommand(FuelTrimBank.LONG_TERM_BANK_1), "07")
        assertEquals("01 07", ltft.rawCommand)
        assertEquals(FuelTrimCommand(FuelTrimBank.LONG_TERM_BANK_1).name, ltft.name)
    }

    @Test
    fun parsesWithTheBaseCommand() {
        val ltft = PidFix(FuelTrimCommand(FuelTrimBank.LONG_TERM_BANK_1), "07")
        // 0x8A: (138 - 128) * 100 / 128 = +7.8 %
        assertEquals(7.8, ltft.handleResponse(ObdRawResponse("41078A", 0)).value.toDouble(), 0.05)

        val runtime = PidFix(RuntimeCommand(), "1F")
        assertEquals("01 1F", runtime.rawCommand)
        assertEquals(RuntimeCommand().handleResponse(ObdRawResponse("411F0100", 0)).value,
            runtime.handleResponse(ObdRawResponse("411F0100", 0)).value)
    }
}
