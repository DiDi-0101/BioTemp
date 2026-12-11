package com.example.bodytemp3.nfc

/**
 * Where the NTAG 5 thermometer patch is worn.
 * Ported directly from Manawyrm/ntag5_thermometer (body_temp_estimator.h/.c).
 */
enum class BodyTempLocation(val displayName: String) {
    ARM("Arm"),
    CHEST("Chest"),
    ABDOMEN("Abdomen"),
    CUSTOM("Custom");

    companion object {
        fun fromNameOrDefault(name: String?): BodyTempLocation =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: ARM
    }
}

/**
 * Estimates core body temperature (°C) from skin temperature (°C) measured by an NTAG 5 / BeUno
 * patch using the piecewise linear model from Manawyrm/ntag5_thermometer.
 *
 * Each segment covers [from, from + 1.0) °C: estimate = slope * skin + offset.
 * Chest uses its own curve; Arm, Abdomen, and Custom share the arm curve.
 * Outside the modeled range (~31–37 °C) the skin temperature is returned unchanged.
 */
object BodyTempEstimator {

    private data class Segment(
        val from: Float,
        val slope: Float,
        val offset: Float
    )

    private val armSegments = listOf(
        Segment(31.0f, -0.143f, 41.6f),
        Segment(32.0f, -0.188f, 42.9f),
        Segment(33.0f, -0.122f, 41.1f),
        Segment(34.0f, -0.137f, 41.6f),
        Segment(35.0f, -0.112f, 40.9f),
        Segment(36.0f, -0.313f, 48.4f)
    )

    private val chestSegments = listOf(
        Segment(32.0f, 2.03f, -29.5f),
        Segment(33.0f, -0.104f, 40.9f),
        Segment(34.0f, -0.139f, 41.8f),
        Segment(35.0f, 0.511f, 19.1f),
        Segment(36.0f, 0.383f, 23.0f)
    )

    fun estimate(skinCelsius: Float, location: BodyTempLocation): Float {
        val segments = if (location == BodyTempLocation.CHEST) chestSegments else armSegments
        for (segment in segments) {
            if (skinCelsius >= segment.from && skinCelsius < segment.from + 1.0f) {
                return segment.slope * skinCelsius + segment.offset
            }
        }
        return skinCelsius
    }
}
