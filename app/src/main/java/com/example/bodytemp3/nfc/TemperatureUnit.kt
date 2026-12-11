package com.example.bodytemp3.nfc

import java.util.Locale

enum class TemperatureUnit(val symbol: String, val shortLabel: String) {
    CELSIUS("°C", "C"),
    FAHRENHEIT("°F", "F");

    fun fromCelsius(celsius: Float): Float = when (this) {
        CELSIUS -> celsius
        FAHRENHEIT -> celsius * 9f / 5f + 32f
    }

    fun toCelsius(value: Float): Float = when (this) {
        CELSIUS -> value
        FAHRENHEIT -> (value - 32f) * 5f / 9f
    }

    fun format(celsius: Float, decimals: Int = 2): String {
        val converted = fromCelsius(celsius)
        return String.format(Locale.US, "%.${decimals}f%s", converted, symbol)
    }

    fun formatValueOnly(celsius: Float, decimals: Int = 2): String {
        val converted = fromCelsius(celsius)
        return String.format(Locale.US, "%.${decimals}f", converted)
    }
}
