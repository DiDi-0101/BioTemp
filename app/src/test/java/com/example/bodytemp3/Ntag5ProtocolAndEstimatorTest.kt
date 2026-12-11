package com.example.bodytemp3

import com.example.bodytemp3.nfc.BodyTempEstimator
import com.example.bodytemp3.nfc.BodyTempLocation
import com.example.bodytemp3.nfc.Ntag5Protocol
import com.example.bodytemp3.nfc.TemperatureUnit
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Ntag5ProtocolAndEstimatorTest {

    @Test
    fun `ISO 15693 NTAG5 command frames match Manawyrm ntag5_thermometer specification`() {
        val uidLsbFirst = byteArrayOf(
            0xD4.toByte(), 0xC3.toByte(), 0xB2.toByte(), 0xA1.toByte(),
            0x50, 0x01, 0x04, 0xE0.toByte()
        )

        // 22 25 <UID>
        assertArrayEquals(
            byteArrayOf(0x22, 0x25) + uidLsbFirst,
            Ntag5Protocol.buildSelectCommand(uidLsbFirst)
        )

        // 12 C0 04 3D 00
        assertArrayEquals(
            byteArrayOf(0x12, 0xC0.toByte(), 0x04, 0x3D, 0x00),
            Ntag5Protocol.buildReadEhConfigCommand()
        )

        // 12 D4 04 48 02 01 0C 00
        assertArrayEquals(
            byteArrayOf(0x12, 0xD4.toByte(), 0x04, 0x48, 0x02, 0x01, 0x0C, 0x00),
            Ntag5Protocol.buildStartOneShotCommand()
        )

        // 12 D4 04 48 00 00
        assertArrayEquals(
            byteArrayOf(0x12, 0xD4.toByte(), 0x04, 0x48, 0x00, 0x00),
            Ntag5Protocol.buildSelectTempRegCommand()
        )

        // 12 D5 04 C8 01
        assertArrayEquals(
            byteArrayOf(0x12, 0xD5.toByte(), 0x04, 0xC8.toByte(), 0x01),
            Ntag5Protocol.buildReadI2cTempCommand()
        )

        // 12 D2 04 00 00
        assertArrayEquals(
            byteArrayOf(0x12, 0xD2.toByte(), 0x04, 0x00, 0x00),
            Ntag5Protocol.buildReadSramBlock0Command()
        )
    }

    @Test
    fun `UID normalization handles Android LSB-first and displays MSB-first hex`() {
        val androidTagId = byteArrayOf(
            0xD4.toByte(), 0xC3.toByte(), 0xB2.toByte(), 0xA1.toByte(),
            0x50, 0x01, 0x04, 0xE0.toByte()
        )
        val normalized = Ntag5Protocol.normalizeUid(androidTagId)
        assertNotNull(normalized)
        assertEquals("E0040150A1B2C3D4", normalized!!.displayId)
        assertTrue(normalized.isNxp)
        assertArrayEquals(androidTagId, normalized.uidLsbFirst)
    }

    @Test
    fun `TMP117 SRAM temperature decoding handles normal, negative, and reset values`() {
        // 36.5 °C => 36.5 * 128 = 4672 = 0x1240
        val rxNormal = byteArrayOf(0x00, 0x12, 0x40, 0x00, 0x00)
        val decoded = Ntag5Protocol.decodeTmp117Temperature(rxNormal)
        assertTrue(decoded is Ntag5Protocol.DecodeTempResult.Temperature)
        assertEquals(36.5f, (decoded as Ntag5Protocol.DecodeTempResult.Temperature).celsius, 0.001f)

        // -1.5 °C => -192 = 0xFF40
        val rxNeg = byteArrayOf(0x00, 0xFF.toByte(), 0x40)
        val decodedNeg = Ntag5Protocol.decodeTmp117Temperature(rxNeg)
        assertTrue(decodedNeg is Ntag5Protocol.DecodeTempResult.Temperature)
        assertEquals(-1.5f, (decodedNeg as Ntag5Protocol.DecodeTempResult.Temperature).celsius, 0.001f)

        // 0x8000 => reset value / no conversion happened
        val rxReset = byteArrayOf(0x00, 0x80.toByte(), 0x00)
        assertEquals(Ntag5Protocol.DecodeTempResult.NoValue, Ntag5Protocol.decodeTmp117Temperature(rxReset))

        // ISO 15693 error flag set (0x01)
        val rxErr = byteArrayOf(0x01, 0x12, 0x40)
        assertEquals(Ntag5Protocol.DecodeTempResult.InvalidFrame, Ntag5Protocol.decodeTmp117Temperature(rxErr))
    }

    @Test
    fun `energy harvesting config flag detection works`() {
        assertTrue(Ntag5Protocol.isEnergyHarvestingEnabled(byteArrayOf(0x00, 0x01)))
        assertTrue(Ntag5Protocol.isEnergyHarvestingEnabled(byteArrayOf(0x00, 0x05)))
        assertFalse(Ntag5Protocol.isEnergyHarvestingEnabled(byteArrayOf(0x00, 0x00)))
        assertFalse(Ntag5Protocol.isEnergyHarvestingEnabled(byteArrayOf(0x01, 0x01)))
    }

    @Test
    fun `body temperature estimator matches piecewise linear model`() {
        // Arm at 34.5 °C: -0.137 * 34.5 + 41.6 = 36.8735
        assertEquals(36.8735f, BodyTempEstimator.estimate(34.5f, BodyTempLocation.ARM), 0.001f)
        // Abdomen uses arm curve
        assertEquals(36.8735f, BodyTempEstimator.estimate(34.5f, BodyTempLocation.ABDOMEN), 0.001f)
        // Chest at 35.5 °C: 0.511 * 35.5 + 19.1 = 37.2405
        assertEquals(37.2405f, BodyTempEstimator.estimate(35.5f, BodyTempLocation.CHEST), 0.001f)
        // Outside modeled range: returned unchanged
        assertEquals(25.0f, BodyTempEstimator.estimate(25.0f, BodyTempLocation.ARM), 0.001f)
        assertEquals(38.5f, BodyTempEstimator.estimate(38.5f, BodyTempLocation.CHEST), 0.001f)
    }

    @Test
    fun `Celsius and Fahrenheit conversions and formatting are accurate`() {
        assertEquals(98.6f, TemperatureUnit.FAHRENHEIT.fromCelsius(37.0f), 0.001f)
        assertEquals(37.0f, TemperatureUnit.FAHRENHEIT.toCelsius(98.6f), 0.001f)
        assertEquals("37.00°C", TemperatureUnit.CELSIUS.format(37.0f, 2))
        assertEquals("98.60°F", TemperatureUnit.FAHRENHEIT.format(37.0f, 2))
    }
}
