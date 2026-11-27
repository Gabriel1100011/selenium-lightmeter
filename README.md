# Selenium — 1970s Analog Light Meter & Film Companion

**Selenium** (`com.selenium.lightmeter`) is an offline-first native Android light meter and analog film photography companion built with Kotlin, Jetpack Compose, CameraX/Camera2, and Room.

## Features

- **Dual Metering Engine**:
  - **Reflected Metering**: Live rear camera viewfinder using Camera2 exposure metadata (`LENS_APERTURE`, `SENSOR_EXPOSURE_TIME`, `SENSOR_SENSITIVITY`) plus Y-plane luminance ROI refinement for **Center-Weighted** and **Tap-to-Spot** metering.
  - **Incident Metering**: Ambient light sensor (`Sensor.TYPE_LIGHT`) calibrated to ISO 2720 ($C = 250\text{ lx}\cdot\text{s}$), with automatic camera release to conserve battery.
- **3 Tactile 1970s Instrument Themes**:
  - **Chrome SLR**: Brushed-chrome fixed aperture arch (`f/1.4`–`f/22`), auto-rotating matte-black shutter dial (`Av`/`Tv`/`M`), recessed ISO hub window, and `0..18 EV` analog galvanometer needle.
  - **Handheld Meter (Luna)**: Matte-black & cream side-mounted half-circle concentric coupled calculator dial (`HalfCircleCoupledDial`), equivalent pairs quick-read ribbon, and ISO half-circle dial.
  - **Black & Brass (AE-1)**: `Av`/`Tv` priority rocker, smoked-glass 70s LED exposure bar, and brass-trimmed side-mounted half-circle dials.
- **Viewfinder Brightline Framelines**: Full-frame equivalent `35mm`, `45mm`, `50mm`, and `135mm` 3:2 rangefinder brightline overlays computed from the device's physical camera sensor & focal length.
- **Reciprocity Calculator & Timer**: Built-in curves for 15+ classic stocks (Ilford, Kodak, Fujifilm, CineStill, Fomapan) plus custom exponent $p$, screen-awake countdown, and 3-2-1 audio/haptic cues.
- **Film Roll Notebook**: Local Room database for tracking rolls and frames with optional viewfinder reference snapshots, offline GPS coordinates, and `.csv`/`.txt` export.
- **100% Offline & Tactile**: Zero analytics, zero Play Services dependencies, Volume Up/Down hardware Hold/Lock trigger, mechanical haptics, and synthesized `SoundPool` clicks.

## Requirements & Build

- **Android Studio / CLI**: JDK 17+ (tested on JDK 21) & Android SDK Platform 35 (`minSdk = 26`, `targetSdk = 35`)

```bash
# Run all unit tests
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug
```

## Documentation

See [docs/selenium_design_spec.md](docs/selenium_design_spec.md) for the full optical mathematics, sensor pipeline, and UI architecture.

## License

[MIT](LICENSE)
