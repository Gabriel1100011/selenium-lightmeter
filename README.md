# Selenium

**Selenium** (`com.selenium.lightmeter`) is an offline-first native Android light meter and film photography companion built with Kotlin, Jetpack Compose, Camera2/CameraX, Room, and Preferences DataStore.

## Technical Overview

- **Reflected Metering (`ReflectedCameraMeter`)**: Live CameraX preview with `Camera2Interop` capture metadata (`LENS_APERTURE`, `SENSOR_EXPOSURE_TIME`, `SENSOR_SENSITIVITY`) and YUV_420_888 Y-plane luminance ROI refinement for **Center-Weighted** (65% central 25% zone / 35% surround) and **Tap-to-Spot** (`FocusMeteringAction`) metering.
- **Incident Metering (`IncidentLightMeter`)**: Uses `Sensor.TYPE_LIGHT` calibrated to ISO 2720 ($C = 250\text{ lx}\cdot\text{s}$), releasing the camera pipeline while active.
- **Exposure & Calibration (`ExposureMath`, `StopScales`)**: Full, 1/2, and 1/3-stop scales (`ISO 6–12800`, `f/1.0–f/64`, `1/8000s–60s`), `-3 to +3 EV` compensation, independent Reflected/Incident calibration offsets (`±3.0 EV` in `0.1 EV` steps), and EMA damping ($\alpha = 0.26$) with Hold/Lock + hardware Volume key trigger.
- **3 Instrument Faceplates**: **Chrome SLR** (fixed aperture arch, rotating shutter ring, `0–18 EV` galvanometer needle), **SR-T 102 Black** (1973 Minolta SR-T 102 black enamel, `CLC` lollipop follow-needle gauge, dual side dials), and **Black & Brass** (`Av`/`Tv` priority rocker + LED bar), all sharing `MeterUiState`.
- **Live Focal-Length Zoom & Companion Tools**: Sensor-derived 35mm-equivalent viewfinder zoom (`35 / 45 / 50 / 135mm`), **Tools** tab with **Reciprocity Timer** (18 film stocks + custom $p$) and **Manual Flash Calculator** (user-saved flash library + Guide Number aperture solver), plus a Room-backed Film Roll Notebook with optional JPEG thumbnails, offline `LocationManager` GPS coordinates, and `.csv`/`.txt` export.
- **Zero Telemetry & Offline**: No analytics, no network permissions, no Play Services hard dependencies; procedural `SoundPool` clicks and `Vibrator` haptics.

## Build & Test

- **Requirements**: JDK 17+ and Android SDK Platform 35 (`minSdk = 26`, `targetSdk = 35`)

```bash
# Run unit tests (29 tests)
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug
```

Prebuilt APKs are published on [GitHub Releases](https://github.com/Gabriel1100011/selenium-lightmeter/releases) on `v*` tags via [`.github/workflows/android.yml`](.github/workflows/android.yml).

## Documentation

See [docs/selenium_design_spec.md](docs/selenium_design_spec.md) for the full optical mathematics, sensor pipeline, and UI architecture.

## License

[MIT](LICENSE)
