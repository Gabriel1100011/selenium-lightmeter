# Selenium — Technical Design Specification

> [!NOTE]
> **Selenium** (named after classic *selenium* photovoltaic cell light meters) is an offline-first native Android light meter and film photography companion built with Kotlin, Jetpack Compose, Camera2/CameraX, and Room.

---

## 1. Product Vision & Core Capabilities

Selenium recreates the tactile joy, legible typography, and mechanical clarity of 1970s analog cameras and handheld light meters while harnessing modern smartphone sensors.

| Dimension | Specification |
| :--- | :--- |
| **App Name / Package** | **Selenium** (`com.selenium.lightmeter`) |
| **Platform & SDK** | Native Android (Kotlin 2.x, Jetpack Compose), `minSdk = 26`, `targetSdk = 35`, `compileSdk = 35` |
| **Orientation & Layout** | Portrait-locked, full-bleed meter-first layout with a 4-action vintage bottom navigation bar (`Meter`, `Film Log`, `Timer`, `Settings`) |
| **Metering Sources** | Dual-mode via vintage rocker switch: **Reflected** (rear camera + live viewfinder) and **Incident** (ambient light sensor) |
| **Metering Triggers** | Continuous live metering + **Hold/Lock** shutter-release button + hardware **Volume Up/Down** trigger + **Center-Weighted / Tap-to-Spot** metering |
| **Dial Workflows & Themes** | 3 tactile 70s skeuomorphic themes, each paired with its iconic exposure workflow |
| **Scales & Calibration** | Full (default), 1/2, and 1/3 stops; ISO `6–12800`, Aperture `f/1.0–f/64`, Shutter `1/8000s–60s`; Exposure Comp `-3 to +3 EV`; independent Reflected & Incident EV calibration offsets |
| **Companion Film Tools** | Tactile haptics & optional analog clicks, 35mm brightline viewfinder framelines (`35 / 45 / 50 / 135mm`), reciprocity calculator & countdown timer, roll-based Film Notebook with optional reference photo, GPS tagging, and CSV/text export |
| **Privacy & Dependencies** | 100% offline, zero analytics, zero Play Services hard dependencies (uses standard Android `LocationManager`), lazy runtime permissions |

---

## 2. Theme & Dial Architecture (3 Iconic 1970s Faceplates)

Every theme shares the exact same underlying exposure state (`MeterUiState`) so switching themes mid-shoot preserves your ISO, reading, hold state, and compensation seamlessly.

### Theme 1: Brushed Chrome SLR — *Fixed Aperture Arch + Rotating Shutter & 0–18 EV Needle*
*Inspired by classic analog handheld/SLR match meters (Sekonic / Nikon FM)*

- **Surface & Materials**: Horizontally brushed satin silver/chrome top deck and center hub, matte black vulcanite leatherette body texture, matte-black anodized rotating shutter ring with condensed tangential markings (white fractional speeds, orange `1/60` sync accent, green slow speeds), and a recessed parchment `ISO` window.
- **Controls**:
  - Top-deck **M / Av / Tv** mode switch, center exposure readout pill (`f/.. • 1/..` + auto/manual status), and **EC** compensation stepper.
  - Recessed **Analog EV Galvanometer Window** (`0 .. 2 .. 4 .. 6 .. 8 .. 10 .. 12 .. 14 .. 16 .. 18 EV`) with a damped, spring-animated crimson needle showing live/held Target EV.
  - **Fixed Brushed-Chrome Upper Aperture Arch** (`f/1.4` – `f/22`): tap or scrub any `f/stop` to highlight the active pair.
  - **Rotating Shutter Ring** (`1/8000s` – `60s`): automatically rotates in `Av` / `Tv` modes to align all equivalent shutter speeds directly beneath their matching apertures; dragging the ring in `M` (or from `Av`) unlocks manual override.
  - **Center Hub Recessed ISO Window**: tap `‹`/`›` or swipe horizontally to adjust film ISO.

### Theme 2: Matte Black & Cream Handheld — *Side-Mounted Half-Circle Coupled Calculator Dial*
*Inspired by the Gossen Luna-Pro & Sekonic L-398*

- **Surface & Materials**: Matte charcoal-black body, warm ivory/cream machined inner aperture ring, satin chrome bezel, crimson index triangle, and vintage condensed monospace scales.
- **Controls**:
  - Large right-edge **Half-Circle Concentric Coupled Dial** (`HalfCircleCoupledDial`): displays aligned Shutter (outer matte-black ring) and Aperture (inner cream ring) combinations with upright anti-overlap labels and radial pairing ticks, plus a quick-read equivalent-pairs ribbon below.
  - Bottom-left flush **ISO Half-Circle Dial** (`HalfCircleDial`) + live EV/pair telemetry card + brass Hold/Lock button.

### Theme 3: Black Paint & Brass Electronic SLR — *Av / Tv Priority + 70s LED Readout*
*Inspired by the Canon AE-1 & Olympus OM-2*

- **Surface & Materials**: Satin black enamel paint over warm brassed bevels and chamfered edges, flush side-mounted knurled half-circle dials with upright anti-overlap engraving, and a smoked-glass dark telemetry window.
- **Controls**:
  - Mechanical **Av / Tv Priority Lever**.
  - Large right-edge **Half-Circle Control Dial** (controls Aperture in `Av` mode, Shutter Speed in `Tv` mode) + bottom-left **ISO Half-Circle Dial**.
  - **70s Warm Red/Amber LED Readout**: Glowing vintage LED scale & dot indicators displaying the auto-calculated counterpart speed/aperture, plus `OVER` / `UNDER` out-of-range warning LEDs.

---

## 3. Metering Engine & Optical Mathematics

### 3.1 System Architecture

```mermaid
flowchart TD
    subgraph Sensors["Hardware Sensors"]
        Cam["CameraX + Camera2 Interop\n(CaptureResult + Y-Plane Luma)"]
        ALS["SensorManager\n(TYPE_LIGHT Ambient Lux)"]
        Vol["Hardware Volume Keys"]
    end

    subgraph Engine["Metering & Exposure Engine"]
        Ref["ReflectedMeter\n(EV100 + Center/Spot ROI)"]
        Inc["IncidentMeter\n(ISO 2720 Lux -> EV100)"]
        Smooth["EMA CdS Damping Filter\n+ Hold/Lock Latch"]
        Calc["ExposureCalculator\n(Stops, Comp, Calibration, Pairs)"]
        Recip["ReciprocityEngine\n(Film Stock Curves)"]
    end

    subgraph Storage["Local Persistence"]
        DS["Preferences DataStore\n(Theme, Cal, Increments, Frameline)"]
        DB["Room Database\n(FilmRolls & LoggedFrames)"]
        FS["App Files Dir\n(Reference Thumbnails + Exports)"]
    end

    subgraph UI["Jetpack Compose UI"]
        Main["Meter Screen\n(Viewfinder + Active 70s Theme)"]
        Log["Film Roll Notebook"]
        Timer["Reciprocity Timer"]
        Sheets["Settings & Theme / Log Frame Sheets"]
    end

    Cam --> Ref
    ALS --> Inc
    Ref --> Smooth
    Inc --> Smooth
    Vol --> Smooth
    Smooth --> Calc
    Calc --> Recip
    Calc --> Main
    DS --> Calc
    DS --> Main
    Main --> DB
    Main --> FS
    DB --> Log
    Recip --> Timer
```

### 3.2 Reflected Metering (Rear Camera)

1. **Exposure Metadata Extraction**:
   Using CameraX `Camera2Interop.Extender` with a `CameraCaptureSession.CaptureCallback`, Selenium reads each frame's hardware values:
   - `LENS_APERTURE` ($N$)
   - `SENSOR_EXPOSURE_TIME` ($t$, converted from nanoseconds to seconds)
   - `SENSOR_SENSITIVITY` ($\text{ISO}$)

   Frame-level luminance at ISO 100 is computed as:
   $$EV_{100,\text{frame}} = \log_2\!\left(\frac{N^2}{t}\right) - \log_2\!\left(\frac{\text{ISO}}{100}\right)$$

2. **Center-Weighted & Tap-to-Spot ROI Refinement**:
   - An `ImageAnalysis` pipeline (low-res YUV_420_888, `STRATEGY_KEEP_ONLY_LATEST`) inspects the Y (luminance) plane without allocating per-frame bitmaps.
   - **Center-Weighted Mode**: 60% weight on the central 25% circular zone + 40% weight on the surrounding frame.
   - **Spot Mode**: Tapping anywhere in the viewfinder moves the precision spot reticle, triggers a CameraX `FocusMeteringAction` (`FLAG_AE | FLAG_AF`), and measures the mean linearized luminance $Y_{\text{roi}}$ relative to middle gray.

### 3.3 Incident Metering (Ambient Light Sensor)

- Registers `Sensor.TYPE_LIGHT` at `SENSOR_DELAY_UI` only while Incident Mode is active (releasing the camera to save battery).
- Converts illuminance $E$ (in lux) using the ISO 2720 flat-receptor calibration constant $C = 250\text{ lx}\cdot\text{s}$:
  $$EV_{100,\text{incident}} = \log_2\!\left(\frac{E \cdot 100}{C}\right) = \log_2\!\left(\frac{E}{2.5}\right)$$

### 3.4 Effective Exposure, Calibration & Compensation

$$EV_{\text{target}} = EV_{100} + \text{CalOffset}_{\text{mode}} + \log_2\!\left(\frac{\text{ISO}}{100}\right) - \text{ExpComp}$$

- **Calibration Offsets**: `reflectedCalibrationEv` and `incidentCalibrationEv` (`-3.0` to `+3.0 EV` in `0.1 EV` increments).
- **Exposure Compensation**: `-3.0` to `+3.0 EV`. Positive compensation (`+1 EV`) lowers $EV_{\text{target}}$ by 1 stop, yielding a 1-stop brighter exposure.
- **CdS Damping Filter**: Exponential moving average ($\alpha = 0.26$) eliminates single-frame flicker.

---

## 4. Viewfinder Framelines & Companion Film Tools

- **Optical Brightline Framelines (`35 / 45 / 50 / 135mm`)**: Queries `CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE` and `LENS_INFO_AVAILABLE_FOCAL_LENGTHS` to compute the rear camera's 35mm-equivalent focal length $f_{\text{eq}}$ and draws illuminated 3:2 brightline brackets scaled to $f_{\text{eq}} / f_{\text{target}}$ (with ratio range `[0.10, 0.92]` so `135mm` renders accurately).
- **Reciprocity Calculator & Timer**: Auto-surfacing `RECIP >1s ▸` badge, 15+ film stock curves + custom $p$, `FLAG_KEEP_SCREEN_ON`, and `SystemClock.elapsedRealtime()` countdown.
- **Roll-Based Film Notebook**: Room database (`FilmRollEntity`, `LoggedFrameEntity`), reference viewfinder JPEG thumbnails, optional offline GPS coordinates, and `.csv`/`.txt` ShareSheet export.

---

## 5. Navigation & Screen Layout

- **Main Meter Screen (Home)**:
  - **Upper Bay (~30% height)**: Framed optical viewfinder (Reflected Mode) with `35 / 45 / 50 / 135mm` brightlines, spot reticle, live `EV / Lux` badge, and `REF / INC` switch.
  - **Lower Instrument Bay (~70% height)**: Active 70s theme faceplate.
- **Bottom Navigation Bar**: `METER` | `FILM LOG` | `TIMER` | `SETTINGS` (houses `+ LOG FRAME`, inline theme selector, stop increments, calibration sliders, haptics, audio, and GPS default).

---

## 6. Project Structure & Verification (`v1.0-beta` / `versionCode = 1`)

### 6.1 Key Source & Test Files
- **Domain**: `ExposureMath.kt`, `StopScales.kt`, `ReciprocityEngine.kt`, `Model.kt` (`FramelineOption`: `OFF`, `35mm`, `45mm`, `50mm`, `135mm`)
- **Sensors**: `ReflectedCameraMeter.kt`, `IncidentLightMeter.kt`, `LocationHelper.kt`, `TactileFeedback.kt`
- **Data**: `SeleniumDatabase.kt`, `SettingsRepository.kt`, `RollExporter.kt`
- **UI Components**:
  - `FixedApertureShutterDial.kt` (`FixedApertureDialMath`, Theme 1 fixed `f/1.4–f/22` arch + rotating shutter ring + recessed ISO hub)
  - `RotaryDial.kt` (`HalfCircleDial`, `HalfCircleCoupledDial`, `HalfCircleDialGeometry` anti-overlap solver)
  - `AnalogGauges.kt` (`GalvanometerEvNeedle` 0–18 EV, `GalvanometerMatchNeedle`, `VintageLedScaleReadout`, `ShutterHoldButton`)
  - `ViewfinderBay.kt` (`FramelineMath`, CameraX viewfinder, spot/center-weighted reticle, Incident Lumisphere)
- **Themes**: `ChromeSlrFaceplate.kt`, `HandheldMeterFaceplate.kt`, `BlackBrassSlrFaceplate.kt`
- **Unit Tests (25 tests)**: `ExposureMathTest.kt` (8), `FixedApertureDialMathTest.kt` (4), `HalfCircleDialGeometryTest.kt` (3), `FramelineMathTest.kt` (2), `ReciprocityEngineTest.kt` (3), `RollExporterTest.kt` (2), `StopScalesTest.kt` (3)

### 6.2 Build & CI
- **Local**: `./gradlew testDebugUnitTest assembleDebug`
- **GitHub Actions** (`.github/workflows/android.yml`): Runs unit tests + debug APK build on `main` pushes/PRs, and automatically publishes `Selenium-<tag>-debug.apk` to GitHub Releases on `v*` tags.

