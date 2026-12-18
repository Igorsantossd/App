package com.example

import com.example.data.model.PixKeyType
import com.example.domain.LoanCalculator
import com.example.domain.PixBrCodeGenerator
import com.example.domain.PixKeyValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainLogicTest {

    @Test
    fun simulatePrice_producesBalancedSchedule() {
        val sim = LoanCalculator.simulatePrice(
            principalAmount = 1000.0,
            monthlyRatePercent = 2.5,
            installmentsCount = 12
        )
        assertEquals(12, sim.schedule.size)
        assertTrue(sim.installmentAmount > 0.0)
        assertTrue(sim.totalPayable > 1000.0)
        assertTrue(sim.cetAnnualPercent > 0.0)
        assertEquals(0.0, sim.schedule.last().remainingBalance, 0.01)
    }

    @Test
    fun pixPayload_containsValidBcbHeaderAndCrc16() {
        val payload = PixBrCodeGenerator.generatePayload(
            pixKey = "contato@credpix.com.br",
            merchantName = "CREDPIX FINANCEIRA",
            merchantCity = "SAO PAULO",
            amount = 150.50,
            txId = "CPTEST123P01",
            description = "Parcela 1/12"
        )
        assertTrue(payload.startsWith("000201"))
        assertTrue(payload.contains("br.gov.bcb.pix"))
        assertTrue(payload.contains("5303986"))
        assertTrue(payload.contains("5406150.50"))
        assertTrue(payload.contains("5802BR"))
        val body = payload.dropLast(4)
        val crc = payload.takeLast(4)
        assertEquals(PixBrCodeGenerator.computeCrc16(body), crc)
    }

    @Test
    fun pixKeyValidator_checksCpfAndEmail() {
        assertNull(PixKeyValidator.validate(PixKeyType.EMAIL, "cliente@exemplo.com"))
        assertNotNull(PixKeyValidator.validate(PixKeyType.EMAIL, "invalido"))
        assertNull(PixKeyValidator.validate(PixKeyType.CPF, "52998224725"))
        assertNotNull(PixKeyValidator.validate(PixKeyType.CPF, "11111111111"))
    }
}
