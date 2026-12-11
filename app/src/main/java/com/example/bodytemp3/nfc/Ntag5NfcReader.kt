package com.example.bodytemp3.nfc

import android.nfc.Tag
import android.nfc.TagLostException
import android.nfc.tech.NfcV
import java.io.IOException

/**
 * Live sensor state emitted by the NTAG 5 NFC reader.
 */
sealed interface Ntag5SensorState {
    data object NfcUnavailable : Ntag5SensorState
    data object NfcDisabled : Ntag5SensorState
    data object WaitingForTag : Ntag5SensorState

    data class Reading(
        val tagId: String,
        val skinTempCelsius: Float,
        val timestampMillis: Long
    ) : Ntag5SensorState

    data class TagRemoved(
        val lastTagId: String,
        val lastSkinTempCelsius: Float,
        val lastTimestampMillis: Long
    ) : Ntag5SensorState

    data class NotASensor(val tagId: String) : Ntag5SensorState
    data class NoPower(val tagId: String) : Ntag5SensorState
    data class NoValue(val tagId: String) : Ntag5SensorState
}

/**
 * Performs continuous temperature readings from an NXP NTAG 5 link + TI TMP117 patch
 * over Android's ISO 15693 (NfcV) interface.
 */
class Ntag5NfcReader {

    /**
     * Connects to [tag], validates that it is an NXP NTAG 5 link with Energy Harvesting enabled,
     * and continuously measures skin temperature every ~1s until the tag leaves the field or
     * [shouldContinue] returns false.
     */
    fun readContinuously(
        tag: Tag,
        shouldContinue: () -> Boolean,
        onState: (Ntag5SensorState) -> Unit
    ) {
        val normalizedUid = Ntag5Protocol.normalizeUid(tag.id)
        if (normalizedUid == null) {
            onState(Ntag5SensorState.NotASensor(""))
            return
        }

        if (!normalizedUid.isNxp) {
            onState(Ntag5SensorState.NotASensor(normalizedUid.displayId))
            return
        }

        val nfcV = NfcV.get(tag)
        if (nfcV == null) {
            onState(Ntag5SensorState.NotASensor(normalizedUid.displayId))
            return
        }

        var lastSkinTemp: Float? = null
        var lastTimestamp = 0L

        try {
            nfcV.connect()

            // Primary path: SELECT tag then use Selected flag (0x12), exact match to original app.
            // Fallback path: if controller/tag rejects SELECT, use Addressed flag (0x22 + UID).
            val selectRx = safeTransceive(nfcV, Ntag5Protocol.buildSelectCommand(normalizedUid.uidLsbFirst))
            val addressedUid: ByteArray? = if (selectRx != null && !Ntag5Protocol.isResponseError(selectRx)) {
                null
            } else {
                normalizedUid.uidLsbFirst
            }

            // Read Energy Harvesting configuration register (0x3D)
            val ehRx = safeTransceive(nfcV, Ntag5Protocol.buildReadEhConfigCommand(addressedUid))
            if (ehRx == null) {
                onState(Ntag5SensorState.WaitingForTag)
                return
            }
            if (Ntag5Protocol.isResponseError(ehRx) || ehRx.size < 2) {
                onState(Ntag5SensorState.NotASensor(normalizedUid.displayId))
                return
            }
            if (!Ntag5Protocol.isEnergyHarvestingEnabled(ehRx)) {
                onState(Ntag5SensorState.NoPower(normalizedUid.displayId))
                return
            }

            // Continuously trigger one-shot measurements while tag stays in the NFC field
            while (shouldContinue() && nfcV.isConnected) {
                val measureResult = measureOnce(nfcV, addressedUid)
                when (measureResult) {
                    is MeasureOutcome.Ok -> {
                        val now = System.currentTimeMillis()
                        lastSkinTemp = measureResult.skinCelsius
                        lastTimestamp = now
                        onState(
                            Ntag5SensorState.Reading(
                                tagId = normalizedUid.displayId,
                                skinTempCelsius = measureResult.skinCelsius,
                                timestampMillis = now
                            )
                        )
                        sleepInterruptibly(Ntag5Protocol.MEASURE_INTERVAL_MS, shouldContinue)
                    }

                    MeasureOutcome.NoValue -> {
                        onState(Ntag5SensorState.NoValue(normalizedUid.displayId))
                        sleepInterruptibly(Ntag5Protocol.MEASURE_INTERVAL_MS, shouldContinue)
                    }

                    MeasureOutcome.TagError -> {
                        onState(Ntag5SensorState.NotASensor(normalizedUid.displayId))
                        return
                    }

                    MeasureOutcome.TagLost -> {
                        break
                    }
                }
            }
        } catch (_: TagLostException) {
            // Normal when user pulls the phone away from the patch
        } catch (_: IOException) {
            // Link lost or transceive error
        } finally {
            try {
                nfcV.close()
            } catch (_: IOException) {
                // Ignore close failures
            }
        }

        val prevTemp = lastSkinTemp
        if (prevTemp != null) {
            onState(
                Ntag5SensorState.TagRemoved(
                    lastTagId = normalizedUid.displayId,
                    lastSkinTempCelsius = prevTemp,
                    lastTimestampMillis = lastTimestamp
                )
            )
        } else {
            onState(Ntag5SensorState.WaitingForTag)
        }
    }

    private sealed interface MeasureOutcome {
        data class Ok(val skinCelsius: Float) : MeasureOutcome
        data object NoValue : MeasureOutcome
        data object TagError : MeasureOutcome
        data object TagLost : MeasureOutcome
    }

    private fun measureOnce(nfcV: NfcV, addressedUid: ByteArray?): MeasureOutcome {
        // 1. Start TMP117 one-shot conversion: WRITE_I2C(0x48, [0x01, 0x0C, 0x00])
        val startRx = safeTransceive(nfcV, Ntag5Protocol.buildStartOneShotCommand(addressedUid))
            ?: return MeasureOutcome.TagLost
        if (Ntag5Protocol.isResponseError(startRx)) {
            return MeasureOutcome.TagError
        }

        // 2. Wait 50 ms for TMP117 conversion
        try {
            Thread.sleep(Ntag5Protocol.ONE_SHOT_WAIT_MS)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            return MeasureOutcome.TagLost
        }

        // 3. Point TMP117 register pointer to temperature register (0x00)
        val ptrRx = safeTransceive(nfcV, Ntag5Protocol.buildSelectTempRegCommand(addressedUid))
            ?: return MeasureOutcome.TagLost
        if (Ntag5Protocol.isResponseError(ptrRx)) {
            return MeasureOutcome.TagError
        }

        // 4. Read 2 bytes over I2C with STOP into NTAG 5 SRAM
        val readI2cRx = safeTransceive(nfcV, Ntag5Protocol.buildReadI2cTempCommand(addressedUid))
            ?: return MeasureOutcome.TagLost
        if (Ntag5Protocol.isResponseError(readI2cRx)) {
            return MeasureOutcome.TagError
        }

        // 5. Read NTAG 5 SRAM block 0
        val sramRx = safeTransceive(nfcV, Ntag5Protocol.buildReadSramBlock0Command(addressedUid))
            ?: return MeasureOutcome.TagLost

        return when (val decoded = Ntag5Protocol.decodeTmp117Temperature(sramRx)) {
            is Ntag5Protocol.DecodeTempResult.Temperature -> MeasureOutcome.Ok(decoded.celsius)
            Ntag5Protocol.DecodeTempResult.NoValue -> MeasureOutcome.NoValue
            Ntag5Protocol.DecodeTempResult.InvalidFrame -> MeasureOutcome.TagError
        }
    }

    private fun safeTransceive(nfcV: NfcV, command: ByteArray): ByteArray? {
        return try {
            nfcV.transceive(command)
        } catch (_: TagLostException) {
            null
        } catch (_: IOException) {
            null
        }
    }

    private fun sleepInterruptibly(totalMs: Long, shouldContinue: () -> Boolean) {
        var elapsed = 0L
        val step = 50L
        while (elapsed < totalMs && shouldContinue()) {
            try {
                Thread.sleep(minOf(step, totalMs - elapsed))
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
                return
            }
            elapsed += step
        }
    }
}
