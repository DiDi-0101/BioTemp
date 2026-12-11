# BioTemp

Android NFC thermometer app for NXP **NTAG 5 link (ISO 15693)** + **TI TMP117** body temperature patches (such as BeUno patches), based on the protocol from [Manawyrm/ntag5_thermometer](https://github.com/Manawyrm/ntag5_thermometer).

## Screenshots

| Measure (Live NTAG 5 · °C) | History & Diagram (°F) |
| :---: | :---: |
| ![BioTemp Measure Screen](screenshots/measure_screen.png) | ![BioTemp History Diagram Screen](screenshots/history_screen.png) |

## Features
- **NTAG 5 / TMP117 NFC Reader**: Continuous ISO 15693 (`NfcV`) readings over Android NFC Reader Mode (no non-volatile writes to the patch).
- **Body Temperature Estimation**: Includes the piecewise linear skin-to-body model for **Arm**, **Chest**, **Abdomen**, and **Custom** wear locations.
- **Celsius & Fahrenheit**: Instant `°C` / `°F` switcher across live readings, skin sensor readout, statistics, diagram, and saved history.
- **Timestamped History & Diagram**: Local Room database storage, manual logging, optional auto-save on NFC tap, time range filters (`24H`, `7D`, `30D`, `All`), `Average`/`Lowest`/`Highest` stats, and an interactive touch/scrub temperature chart with normal range indicator.
- **Black & Blue Dark Design**: Pure black OLED-friendly background with electric blue and cyan accents.

## Install APK
Download `BioTemp.apk` from the [Releases](https://github.com/DiDi-0101/BioTemp/releases) section and install it on your Android device (Android 7.0 / API 24 or higher).

## Build from Source
```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
```
The built APK is located at `app/build/outputs/apk/debug/app-debug.apk`.
