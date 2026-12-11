package com.example.bodytemp3.nfc

/**
 * Pure ISO 15693 / NXP NTAG 5 link / TI TMP117 command framing and response decoding,
 * faithfully matching Manawyrm/ntag5_thermometer (ntag5_sensor.c).
 *
 * Nothing is written to the tag's non-volatile memory or configuration:
 * the TMP117 config register and NTAG 5 SRAM are volatile.
 */
object Ntag5Protocol {

    const val ISO15693_UID_SIZE = 8
    const val ISO15693_UID_PREFIX: Byte = 0xE0.toByte()
    const val NXP_MANUFACTURER: Byte = 0x04

    // ISO 15693 flags
    const val ISO15693_FLAG_ERROR: Int = 0x01
    const val ISO15693_FLAGS_SELECTED: Byte = 0x12 // High data rate (0x02) | Selected (0x10)
    const val ISO15693_FLAGS_ADDRESSED: Byte = 0x22 // High data rate (0x02) | Addressed (0x20)

    // ISO 15693 / NTAG 5 link custom commands
    const val ISO15693_CMD_SELECT: Byte = 0x25
    const val NTAG5_CMD_READ_CONFIG: Byte = 0xC0.toByte()
    const val NTAG5_CMD_READ_SRAM: Byte = 0xD2.toByte()
    const val NTAG5_CMD_WRITE_I2C: Byte = 0xD4.toByte()
    const val NTAG5_CMD_READ_I2C: Byte = 0xD5.toByte()

    // NTAG 5 configuration registers & masks
    const val NTAG5_CONFIG_EH: Byte = 0x3D
    const val NTAG5_EH_ENABLED_MASK: Int = 0x01
    const val NTAG5_I2C_READ_STOP: Int = 0x80

    // TI TMP117 behind NTAG 5 I2C master
    const val TMP117_ADDRESS: Int = 0x48
    const val TMP117_REG_TEMPERATURE: Byte = 0x00
    const val TMP117_REG_CONFIG: Byte = 0x01
    const val TMP117_CONFIG_ONE_SHOT: Int = 0x0C00
    const val TMP117_RESET_VALUE: Int = 0x8000

    // Timing constants from ntag5_sensor.c
    const val ONE_SHOT_WAIT_MS: Long = 50L
    const val MEASURE_INTERVAL_MS: Long = 1000L

    data class NormalizedUid(
        val uidLsbFirst: ByteArray,
        val uidMsbFirst: ByteArray,
        val displayId: String,
        val manufacturerCode: Byte
    ) {
        val isNxp: Boolean get() = manufacturerCode == NXP_MANUFACTURER

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is NormalizedUid) return false
            return uidLsbFirst.contentEquals(other.uidLsbFirst) &&
                uidMsbFirst.contentEquals(other.uidMsbFirst) &&
                displayId == other.displayId &&
                manufacturerCode == other.manufacturerCode
        }

        override fun hashCode(): Int {
            var result = uidLsbFirst.contentHashCode()
            result = 31 * result + uidMsbFirst.contentHashCode()
            result = 31 * result + displayId.hashCode()
            result = 31 * result + manufacturerCode
            return result
        }
    }

    sealed interface DecodeTempResult {
        data class Temperature(val celsius: Float, val rawRegister: Int) : DecodeTempResult
        data object NoValue : DecodeTempResult
        data object InvalidFrame : DecodeTempResult
    }

    /**
     * Android's Tag.getId() returns ISO 15693 UIDs in LSB-first order (ending with 0xE0).
     * Some stacks/tools provide MSB-first order (starting with 0xE0). This handles both safely.
     */
    fun normalizeUid(rawTagId: ByteArray): NormalizedUid? {
        if (rawTagId.size != ISO15693_UID_SIZE) return null
        val isLsbFirst = rawTagId[ISO15693_UID_SIZE - 1] == ISO15693_UID_PREFIX
        val isMsbFirst = rawTagId[0] == ISO15693_UID_PREFIX

        val lsbFirst: ByteArray
        val msbFirst: ByteArray
        if (isLsbFirst || !isMsbFirst) {
            lsbFirst = rawTagId.copyOf()
            msbFirst = rawTagId.reversedArray()
        } else {
            msbFirst = rawTagId.copyOf()
            lsbFirst = rawTagId.reversedArray()
        }

        val displayId = msbFirst.joinToString(separator = "") { "%02X".format(it.toInt() and 0xFF) }
        return NormalizedUid(
            uidLsbFirst = lsbFirst,
            uidMsbFirst = msbFirst,
            displayId = displayId,
            manufacturerCode = msbFirst[1]
        )
    }

    /** `22 25 <UID_LSB_FIRST>` */
    fun buildSelectCommand(uidLsbFirst: ByteArray): ByteArray {
        require(uidLsbFirst.size == ISO15693_UID_SIZE) { "UID must be 8 bytes" }
        return byteArrayOf(ISO15693_FLAGS_ADDRESSED, ISO15693_CMD_SELECT) + uidLsbFirst
    }

    private fun buildCustomPrefix(
        command: Byte,
        addressedUidLsbFirst: ByteArray? = null
    ): ByteArray {
        return if (addressedUidLsbFirst == null) {
            byteArrayOf(ISO15693_FLAGS_SELECTED, command, NXP_MANUFACTURER)
        } else {
            byteArrayOf(ISO15693_FLAGS_ADDRESSED, command, NXP_MANUFACTURER) + addressedUidLsbFirst
        }
    }

    /** `12 C0 04 3D 00` (or addressed variant) — Read NTAG 5 Energy Harvesting config */
    fun buildReadEhConfigCommand(addressedUidLsbFirst: ByteArray? = null): ByteArray =
        buildCustomPrefix(NTAG5_CMD_READ_CONFIG, addressedUidLsbFirst) +
            byteArrayOf(NTAG5_CONFIG_EH, 0x00)

    /** WRITE I2C helper: `[prefix] <i2cAddr> <len-1> <data...>` */
    fun buildWriteI2cCommand(
        data: ByteArray,
        addressedUidLsbFirst: ByteArray? = null
    ): ByteArray {
        require(data.isNotEmpty()) { "I2C write payload must not be empty" }
        return buildCustomPrefix(NTAG5_CMD_WRITE_I2C, addressedUidLsbFirst) +
            byteArrayOf(TMP117_ADDRESS.toByte(), (data.size - 1).toByte()) +
            data
    }

    /** `12 D4 04 48 02 01 0C 00` — Trigger TMP117 one-shot conversion (0x0C00) */
    fun buildStartOneShotCommand(addressedUidLsbFirst: ByteArray? = null): ByteArray =
        buildWriteI2cCommand(
            data = byteArrayOf(
                TMP117_REG_CONFIG,
                ((TMP117_CONFIG_ONE_SHOT shr 8) and 0xFF).toByte(),
                (TMP117_CONFIG_ONE_SHOT and 0xFF).toByte()
            ),
            addressedUidLsbFirst = addressedUidLsbFirst
        )

    /** `12 D4 04 48 00 00` — Point TMP117 pointer register to temperature register (0x00) */
    fun buildSelectTempRegCommand(addressedUidLsbFirst: ByteArray? = null): ByteArray =
        buildWriteI2cCommand(
            data = byteArrayOf(TMP117_REG_TEMPERATURE),
            addressedUidLsbFirst = addressedUidLsbFirst
        )

    /** `12 D5 04 C8 01` — Read 2 bytes from TMP117 over I2C with STOP condition into SRAM */
    fun buildReadI2cTempCommand(addressedUidLsbFirst: ByteArray? = null): ByteArray =
        buildCustomPrefix(NTAG5_CMD_READ_I2C, addressedUidLsbFirst) +
            byteArrayOf((NTAG5_I2C_READ_STOP or TMP117_ADDRESS).toByte(), 0x01)

    /** `12 D2 04 00 00` — Read NTAG 5 SRAM block 0 */
    fun buildReadSramBlock0Command(addressedUidLsbFirst: ByteArray? = null): ByteArray =
        buildCustomPrefix(NTAG5_CMD_READ_SRAM, addressedUidLsbFirst) +
            byteArrayOf(0x00, 0x00)

    fun isResponseError(rx: ByteArray): Boolean =
        rx.isEmpty() || (rx[0].toInt() and ISO15693_FLAG_ERROR) != 0

    fun isEnergyHarvestingEnabled(rx: ByteArray): Boolean =
        !isResponseError(rx) && rx.size >= 2 && (rx[1].toInt() and NTAG5_EH_ENABLED_MASK) != 0

    /**
     * Decodes SRAM block 0 response:
     * rx[0] = ISO 15693 response flags
     * rx[1], rx[2] = big-endian signed 16-bit TMP117 temperature register (1/128 °C per LSB).
     * 0x8000 indicates reset value (no conversion happened).
     */
    fun decodeTmp117Temperature(rx: ByteArray): DecodeTempResult {
        if (isResponseError(rx) || rx.size < 3) {
            return DecodeTempResult.InvalidFrame
        }
        val high = rx[1].toInt() and 0xFF
        val low = rx[2].toInt() and 0xFF
        val rawUnsigned = (high shl 8) or low
        if (rawUnsigned == TMP117_RESET_VALUE) {
            return DecodeTempResult.NoValue
        }
        val signed = rawUnsigned.toShort().toInt()
        val tempCelsius = signed / 128.0f
        return DecodeTempResult.Temperature(celsius = tempCelsius, rawRegister = rawUnsigned)
    }
}
