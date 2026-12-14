# BioTemp

Android NFC thermometer & wellness tracking app for NXP **NTAG 5 link (ISO 15693)** + **TI TMP117** body temperature patches (such as BeUno patches), based on the protocol from [Manawyrm/ntag5_thermometer](https://github.com/Manawyrm/ntag5_thermometer).

## Screenshots

| Measure (Live NTAG 5 · °C) | Insights & 3x/Day Trends | History & Animated Diagram (°F) |
| :---: | :---: | :---: |
| ![BioTemp Measure Screen](screenshots/measure_screen.png) | ![BioTemp Insights Screen](screenshots/insights_screen.png) | ![BioTemp History Diagram Screen](screenshots/history_screen.png) |

## Features
- **NTAG 5 / TMP117 NFC Reader**: Continuous ISO 15693 (`NfcV`) readings over Android NFC Reader Mode (no non-volatile writes to the patch) with piecewise linear skin-to-body estimation for **Arm**, **Chest**, **Abdomen**, and **Custom** wear locations.
- **Celsius & Fahrenheit**: Instant `°C` / `°F` toggle across live readings, skin sensor readout, deltas, statistics, diagram, exports, and history.
- **Animated Temperature Diagram**: Interactive tap/drag curve with a slow glowing blue tracer dot gliding along the curve to the latest measurement and normal-range band (`36.5–37.5 °C` / `97.7–99.5 °F`).
- **Personal Baseline & Shift Alerts**: Calculates your rolling personal & time-of-day baseline and highlights upward or downward shifts.
- **Circadian Rhythm (3x / Day)**: Tracks Morning, Afternoon, and Evening averages, today's 3-slot check-in progress, mini circadian wave, and daily swing.
- **Fever & Recovery Tracker + Symptom/Medication Tags**: Tracks elevated/fever episodes, peak readings, 24h+ fever-free recovery, and quick symptom/medication tags (`Feeling Good`, `Headache`, `Fatigue`, `Chills`, `Sore Throat`, `Cough`, `Body Aches`, `Medication`, `Post-Workout`).
- **Morning Recovery & Strain Signal**: Monitors consecutive morning resting temperatures against your morning baseline.
- **Optional Basal / Cycle Tracking (BBT)**: Toggleable waking basal coverline & 3-over-6 thermal shift tracker.
- **3x Daily Scan Reminders**: Customizable Morning, Afternoon, and Evening reminder notifications.
- **Doctor-Ready PDF & CSV Export**: One-tap printable A4 PDF summary (with baseline, stats, vector chart, and log table) or raw CSV export.
- **Black & Blue Dark Design**: Pure black OLED-friendly background with electric blue and cyan accents.

> **Note:** BioTemp provides personal trend insights for wellness tracking and clinician review — it is not a medical diagnostic device.

## Install APK
Download `BioTemp.apk` from the [Releases](https://github.com/DiDi-0101/BioTemp/releases) section and install it on your Android device (Android 7.0 / API 24 or higher).

## Build from Source
```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
```
The built APK is located at `app/build/outputs/apk/debug/app-debug.apk`.
