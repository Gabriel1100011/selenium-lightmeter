# Selenium — Technical & Design Documentation

> [!NOTE]
> **Selenium** (`com.selenium.lightmeter`, `v1.3` / `versionCode = 4`) is an offline-first native Android light meter and analog film photography companion built with Kotlin, Jetpack Compose, CameraX/Camera2, Room, and Preferences DataStore (`minSdk = 26`, `targetSdk = 35`).

---

## 1. Product Vision & System Architecture

Selenium pairs modern smartphone imaging and ambient-light hardware with the ergonomics, legibility, and material craft of 1970s mechanical light meters and 35mm SLRs. It is **100% offline**, with zero analytics, zero network permissions, and zero Google Play Services hard dependencies.

| Dimension | Specification |
| :--- | :--- |
| **App Name / Package** | **Selenium** (`com.selenium.lightmeter`) |
| **Version** | `v1.3` (`versionCode = 4`) |
| **Platform & SDK** | Native Android (Kotlin 2.x, Jetpack Compose), `minSdk = 26`, `targetSdk = 35`, `compileSdk = 35` |
| **Orientation & Layout** | Portrait-locked, 30% Viewfinder Bay / 70% Instrument Bay over a 4-action bottom bar (`METER`, `FILM LOG`, `TOOLS`, `SETTINGS`) |
| **Metering Sources** | Dual-mode via `REF / INC` rocker switch: **Reflected** (rear camera + live zoomed viewfinder) and **Incident** (ambient light sensor) |
| **Metering Triggers** | Continuous live metering + **Hold/Lock** shutter-release button + hardware **Volume Up/Down** trigger + **Center-Weighted / Tap-to-Spot** metering |
| **Themes & Workflows** | 3 tactile 1970s faceplates (**Chrome SLR**, **SR-T 102 Black**, **Black & Brass**) sharing a unified `MeterUiState` |
| **Scales & Calibration** | Full (default), 1/2, and 1/3 stops; ISO `6–12800`, Aperture `f/1.0–f/64`, Shutter `1/8000s–60s`; Exposure Comp `-3 to +3 EV`; independent Reflected & Incident calibration offsets (`±3.0 EV` in `0.1 EV` steps) |
| **Companion Tools** | Live focal-length viewfinder zoom (`35 / 45 / 50 / 135mm`), **Reciprocity Timer** (18 film stocks + custom $p$), **Manual Flash Calculator** (user-saved flash library + Guide Number aperture solver), **Film Roll Notebook** with optional reference JPEG, offline GPS tagging, and `.csv`/`.txt` export |
| **Privacy & Feedback** | 100% offline, zero telemetry, Android `LocationManager` GPS, lazy runtime permissions, procedural `SoundPool` clicks & `Vibrator` haptics |

```mermaid
flowchart TD
    subgraph Hardware["Hardware Inputs"]
        Cam["Rear Camera\n(CameraX + Camera2 Interop)"]
        ALS["Ambient Light Sensor\n(Sensor.TYPE_LIGHT)"]
        Vol["Volume Up / Down Keys"]
        GPS["Android LocationManager\n(Offline GPS)"]
    end

    subgraph Engine["Metering & Domain Engines"]
        Ref["ReflectedCameraMeter\n(CaptureResult + Y-Plane ROI)"]
        Inc["IncidentLightMeter\n(ISO 2720 Lux to EV100)"]
        Damp["EMA Damping Filter\n+ Hold/Lock Latch"]
        Exp["ExposureMath & StopScales\n(Full / Half / Third Stops)"]
        Recip["ReciprocityEngine\n(18 Stocks + Custom p)"]
        Flash["FlashMath\n(Guide Number Aperture Solver)"]
    end

    subgraph Storage["Local Persistence"]
        DS["Preferences DataStore\n(selenium_settings)"]
        DB["Room Database v2\n(selenium_notebook.db)"]
        FS["App Private Storage\n(frame_thumbs / exports / selenium_sfx)"]
    end

    subgraph UI["Jetpack Compose Interface"]
        Meter["METER Tab\n(Viewfinder Bay + 3 Faceplates)"]
        Log["FILM LOG Tab\n(Rolls, Frames, CSV/TXT Export)"]
        Tools["TOOLS Tab\n(Reciprocity Timer + Flash Calc)"]
        Settings["SETTINGS Modal Sheet"]
    end

    Cam --> Ref
    ALS --> Inc
    Ref --> Damp
    Inc --> Damp
    Vol --> Damp
    Damp --> Exp
    Exp --> Meter
    Exp --> Recip
    Exp --> Flash
    DS --> Exp
    DS --> Meter
    GPS --> Log
    DB --> Log
    DB --> Tools
    FS --> Log
    Recip --> Tools
    Flash --> Tools
    Settings --> DS
```

---

## 2. Core Functionalities

### 2.1 Dual Metering Engine

The upper bay ([`ViewfinderBay.kt`](../app/src/main/java/com/selenium/lightmeter/ui/components/ViewfinderBay.kt)) toggles between **Reflected** and **Incident** metering via a vintage `REF / INC` rocker switch.

#### Reflected Metering (Rear Camera)
Implemented in [`ReflectedCameraMeter.kt`](../app/src/main/java/com/selenium/lightmeter/sensors/ReflectedCameraMeter.kt) and [`ExposureMath.kt`](../app/src/main/java/com/selenium/lightmeter/domain/ExposureMath.kt):
1. **Hardware AE Metadata Extraction**: Via CameraX `Camera2Interop.Extender` and a `CameraCaptureSession.CaptureCallback`, Selenium reads each frame's `LENS_APERTURE` ($N$), `SENSOR_EXPOSURE_TIME` ($t$), and `SENSOR_SENSITIVITY` ($\text{ISO}$) to compute baseline scene luminance at ISO 100:
   $$EV_{100,\text{frame}} = \log_2\!\left(\frac{N^2}{t}\right) - \log_2\!\left(\frac{\text{ISO}}{100}\right)$$
2. **Zero-Allocation Y-Plane Luminance ROI**: A low-resolution (`320×240`, `STRATEGY_KEEP_ONLY_LATEST`) `ImageAnalysis` pipeline samples the YUV_420_888 Y-plane on a 48×48 grid without allocating bitmaps, converts sRGB luma to linear reflectance, rotates portrait viewfinder coordinates into sensor buffer coordinates, and refines $EV_{100}$ by $\Delta EV = \log_2(Y_{\text{roi}} / Y_{\text{frame}})$ clamped to `[-4.0, +4.0]`:
   - **Center-Weighted (`CENTER`)**: 65% weight on the central 25%-radius circular zone + 35% weight on the full frame mean.
   - **Tap-to-Spot (`SPOT`)**: Tapping anywhere in the viewfinder repositions the spot reticle (6%-radius ROI), triggers a CameraX `FocusMeteringAction` (`FLAG_AE | FLAG_AF`), and meters the tapped zone. Double-tapping resets to center.
3. **Live Focal-Length Viewfinder Zoom**: Queries `CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE` and `LENS_INFO_AVAILABLE_FOCAL_LENGTHS` to compute the rear camera's 35mm-equivalent focal length $f_{\text{eq}}$. Cycling `FRAME` (`OFF`, `35mm`, `45mm`, `50mm`, `135mm`) calls `FramelineMath.computeZoomRatio` and sets `CameraControl.setZoomRatio(targetMm / f_eq)` (clamped to `minZoomRatio..maxZoomRatio`), zooming both the live preview and metering stream.

#### Incident Metering (Ambient Light Sensor)
Implemented in [`IncidentLightMeter.kt`](../app/src/main/java/com/selenium/lightmeter/sensors/IncidentLightMeter.kt):
- Registers `Sensor.TYPE_LIGHT` at `SENSOR_DELAY_UI` only while Incident mode is active and unbinds the rear camera pipeline to conserve battery.
- Converts illuminance $E$ (lux) using the ISO 2720 flat-receptor constant $C = 250\text{ lx}\cdot\text{s}$:
  $$EV_{100,\text{incident}} = \log_2\!\left(\frac{E \cdot 100}{C}\right) = \log_2\!\left(\frac{E}{2.5}\right)$$
- Gracefully detects missing ambient light sensors and offers a one-tap switch back to Reflected mode.

#### Signal Damping, Calibration, Compensation & Hardware Hold
Implemented in [`MeterViewModel.kt`](../app/src/main/java/com/selenium/lightmeter/ui/MeterViewModel.kt) and [`MainActivity.kt`](../app/src/main/java/com/selenium/lightmeter/MainActivity.kt):
- **Effective Target EV**:
  $$EV_{\text{target}} = EV_{100} + \text{CalOffset}_{\text{mode}} + \log_2\!\left(\frac{\text{ISO}}{100}\right) - \text{ExpComp}$$
- **EMA Damping Filter**: Smooths incoming readings (`0.74 * prev + 0.26 * raw`) to mimic analog galvanometer inertia and eliminate single-frame flicker, snapping immediately on sudden jumps exceeding `3.5 EV`.
- **Hold / Lock Latch**: Freezes `heldEv100` while letting the user explore equivalent aperture/shutter combinations. Triggered via the on-screen **Shutter Hold Button** or physical **Volume Up / Volume Down** keys while on the Meter tab.
- **Stop Scales ([`StopScales.kt`](../app/src/main/java/com/selenium/lightmeter/domain/StopScales.kt))**: Supports **Full (1 EV)**, **1/2 EV**, and **1/3 EV** increments across `ISO 6–12800`, `f/1.0–f/64`, `1/8000s–60s`, and Exposure Comp `-3.0` to `+3.0 EV` (tapping `EC` resets to `0`).
- **Independent Calibration**: Separate Reflected and Incident offsets (`-3.0` to `+3.0 EV` in `0.1 EV` increments) with one-tap `RESET`.

---

### 2.2 Tools Tab: Reciprocity Timer & Manual Flash Calculator

The third bottom-bar tab (`TOOLS`, [`ToolsScreen.kt`](../app/src/main/java/com/selenium/lightmeter/ui/tools/ToolsScreen.kt)) provides a segmented switcher between two analog companion calculators.

#### Reciprocity Failure Calculator & Countdown Timer
Implemented in [`ReciprocityEngine.kt`](../app/src/main/java/com/selenium/lightmeter/domain/ReciprocityEngine.kt) and [`ReciprocityTimerScreen.kt`](../app/src/main/java/com/selenium/lightmeter/ui/timer/ReciprocityTimerScreen.kt):
- **Auto-Surfacing Trigger**: Whenever the metered shutter speed exceeds `1s`, a `RECIP >1s ▸` badge appears on the active faceplate; tapping it loads the metered duration and jumps directly to the Reciprocity tool.
- **Built-In Film Stock Library (18 Stocks + Custom)**: Includes empirical Schwarzschild power-law exponents ($t_{\text{corr}} = t^p$) for Ilford (`HP5 Plus 400`, `FP4 Plus 125`, `Delta 100`, `Delta 400`, `Pan F Plus 50`, `XP2 Super 400`), Kodak (`Tri-X 400`, `T-Max 100`, `T-Max 400`, `Portra 400`, `Portra 160`, `Ektar 100`, `Gold 200`), Fujifilm (`Neopan Acros 100 II` piecewise model, `Provia 100F`, `Velvia 50`), CineStill (`800T`), Foma (`Fomapan 100`, `Fomapan 400`), plus a **Custom Exponent** slider ($p \in [1.0, 2.2]$).
- **Precision Countdown Timer**: Monotonic `SystemClock.elapsedRealtime()` countdown with `keepScreenOn`, `3–2–1` audio/haptic ticks, and a completion beep.

#### Manual Flash Guide Number Calculator
Implemented in [`FlashMath.kt`](../app/src/main/java/com/selenium/lightmeter/domain/FlashMath.kt) and [`FlashCalculatorScreen.kt`](../app/src/main/java/com/selenium/lightmeter/ui/tools/FlashCalculatorScreen.kt):
- **Saved Custom Flash Library**: Stored in Room (`manual_flashes` table via `MIGRATION_1_2` in [`SeleniumDatabase.kt`](../app/src/main/java/com/selenium/lightmeter/data/db/SeleniumDatabase.kt)). Users add, edit, select, and delete named manual flashes with their **ISO 100 Guide Number (meters)**; the selected flash persists in DataStore (`activeFlashId`).
- **Guide Number Aperture Solver**: Automatically syncs to the active Meter **ISO** and **Stop Increment** (`1`, `1/2`, or `1/3` stops):
  $$GN_{\text{eff}} = GN_{100} \cdot \sqrt{\frac{\text{ISO}}{100}} \cdot \sqrt{P}, \qquad N_{\text{exact}} = \frac{GN_{\text{eff}}}{d}$$
- **Tactile Controls & Readout**:
  - 8 full-stop **Flash Power** buttons (`1/1` down to `1/128`).
  - **Subject Distance (meters)** slider (`0.5–30.0 m`), fine steppers (`-0.5`, `-0.1`, `+0.1`, `+0.5`), and preset chips (`1m`–`15m`).
  - Displays the snapped **Recommended Aperture**, **Exact f-number**, **EV deviation** (`EXACT MATCH` or `±EV`), **Effective GN**, and **OVER MAX / UNDER MIN** range alerts.

---

### 2.3 Film Roll Notebook & Exporter

Implemented in [`FilmLogScreen.kt`](../app/src/main/java/com/selenium/lightmeter/ui/notebook/FilmLogScreen.kt), [`LogFrameSheet.kt`](../app/src/main/java/com/selenium/lightmeter/ui/notebook/LogFrameSheet.kt), [`LocationHelper.kt`](../app/src/main/java/com/selenium/lightmeter/sensors/LocationHelper.kt), and [`RollExporter.kt`](../app/src/main/java/com/selenium/lightmeter/data/RollExporter.kt):
- **Roll Management**: Supports 6 analog formats (`35mm 36/24 exp`, `120 6×4.5 / 6×6 / 6×7`, `Large Format`), storing roll name, stock, Box ISO, Rated ISO, and camera body, with one-tap **`ISO → METER`** sync.
- **Frame Logging**: Logs frame number, timestamp, EV100, metering mode, ISO, aperture, shutter, exposure comp, reciprocity seconds, active focal length, notes, optional viewfinder JPEG thumbnail (`frame_thumbs/`), and optional offline GPS via `LocationManager` (`3.5s` timeout + last-known fallback).
- **Export & Share**: Exports RFC-4180-escaped `.csv` (`<roll>_selenium.csv`) or formatted `.txt` (`SELENIUM FILM NOTEBOOK — <roll>`) via `FileProvider` ShareSheet.

---

### 2.4 Tactile Haptics, Procedural Audio & Settings

- **Procedural Audio & Haptics ([`TactileFeedback.kt`](../app/src/main/java/com/selenium/lightmeter/sensors/TactileFeedback.kt))**: Synthesizes 5 damped metallic transient 22.05 kHz 16-bit mono WAV clips at startup (cached in `selenium_sfx/`) played through a 4-stream `SoundPool` (`DIAL_DETENT`, `APERTURE_RING`, `MECHANICAL_SWITCH`, `SHUTTER_HOLD`, `TIMER_BEEP`), paired with `VibrationEffect` haptics.
- **Settings Sheet ([`SettingsSheet.kt`](../app/src/main/java/com/selenium/lightmeter/ui/settings/SettingsSheet.kt))**: Houses `+ LOG FRAME`, 3-theme selector (`Chrome`, `SR-T 102`, `Brass`), stop increment selector, independent Reflected/Incident calibration sliders, haptic/audio/GPS toggles, and hardware Volume-key instructions.

---

## 3. Design Aesthetics & Visual Language

### 3.1 Aesthetic Philosophy: Tactile 1970s Instrument Craft

Selenium uses **functional analog skeuomorphism** modeled after 1970s Japanese and German optical instruments:
- **Physical Materiality**: Every faceplate is backed by `Modifier.leatheretteTexture` (a staggered-dot vulcanite pebble pattern in [`AnalogGauges.kt`](../app/src/main/java/com/selenium/lightmeter/ui/components/AnalogGauges.kt)). Top plates use directional metallic gradients; meter windows sit recessed inside dark bezels with inner top-edge glass drop shadows; the **Shutter Hold Button** renders a threaded collar, concave radial-shaded cap, cable-release bore, and glowing red `HOLD` jewel LED.
- **Analog Motion Physics**: Galvanometer needles animate with underdamped Compose `spring` physics (`dampingRatio = 0.58–0.68`, `StiffnessLow`) for authentic needle settle.
- **Anti-Overlap Engraved Typography**: Technical readouts and scales use bold `FontFamily.Monospace`, contrasted with `FontFamily.Serif` for stamped camera nameplates (`SELENIUM`, `MINOLTA SR-T 102`). Side-mounted half-circle dials use `HalfCircleDialGeometry` ([`RotaryDial.kt`](../app/src/main/java/com/selenium/lightmeter/ui/components/RotaryDial.kt)) to keep labels upright, collision-free, and smoothly faded before the bezel slot.
- **Consistent Semantic Color Coding**: Flash sync (`1/60`) and active controls use vintage orange; slow shutter speeds (`≥ 1s`) and balanced exposure locks use emerald green; out-of-range warnings illuminate in red.

### 3.2 App Icon & Brand Identity

Defined in [`ic_launcher_background.xml`](../app/src/main/res/drawable/ic_launcher_background.xml) and [`ic_launcher_foreground.xml`](../app/src/main/res/drawable/ic_launcher_foreground.xml):
- **Concept**: A minimalist periodic-table tile honoring classic selenium photovoltaic light meters — pairing atomic number **`34`** (top-left), an 8-ray orange **sun emblem** (top-right), and bold centered element symbol **`Se`**.
- **Colors**: Matte charcoal `#1A1816`, warm photographic ivory `#F7F3EA` / `#F4EFE6`, and vintage accent orange `#E45A2B`.
- **Geometry**: Optically centered on the `108dp` adaptive canvas with all vector paths contained cleanly inside the `66dp` safe circle (`r ≤ 31.51`) across circular, squircle, and rounded-square launcher masks.

### 3.3 Spatial Layout & Navigation Ergonomics

- **Portrait-Locked Split Layout**: 30% Upper Viewfinder Bay (framed camera preview or Sekonic-inspired translucent ivory **Incident Lumisphere** with a 17-segment logarithmic orange light arc) over a 70% Lower Instrument Bay.
- **Minimal Bottom Chrome**: A dark `#141312` 4-action bar (`METER`, `FILM LOG`, `TOOLS`, `SETTINGS`); switching themes preserves the active `MeterUiState` seamlessly.

### 3.4 Theme Palette Tokens ([`SeleniumPalette.kt`](../app/src/main/java/com/selenium/lightmeter/ui/SeleniumPalette.kt))

| Visual Token | Theme 1: Chrome SLR | Theme 2: SR-T 102 Black | Theme 3: Black & Brass |
| :--- | :--- | :--- | :--- |
| **Historical Inspiration** | Pentax K1000 / Nikon FM | 1973 Minolta SR-T 102 Black | Canon AE-1 / Olympus OM-2 |
| **Body / Leatherette** | `#181818` / `#1A1A1B` | `#141416` / `#151517` | `#121110` / `#141312` |
| **Top Plate Gradient** | `#DCD9D2` → `#9E9A91` (Brushed Chrome) | `#232326` → `#121214` (Black Enamel) | `#282623` → `#11100E` (Black Paint) |
| **Dial Face & Rim** | `#212122` / `#E7E4DC` | `#1B1B1E` / `#DAD8D2` (Chrome Bezel) | `#181715` / `#504A3F` |
| **Primary / Accent** | `#F3F0E8` / `#E65A2B` | `#F4F3EE` / `#E85D2A` | `#F5EFE2` / `#FF662A` |
| **Trim / Metal Accent** | `#C5A25A` (Warm Brass) | `#D4D2CC` (Satin Chrome) | `#D4B064` (Brassed Edge) |
| **Meter Readout Style** | Warm Parchment `0–18 EV` Needle | Warm Parchment Lollipop Follow-Needle | Smoked-Glass `#0A0908` 11-Dot LED Bar |

### 3.5 The Three 1970s Instrument Faceplates

#### Theme 1: Chrome SLR ([`ChromeSlrFaceplate.kt`](../app/src/main/java/com/selenium/lightmeter/ui/themes/ChromeSlrFaceplate.kt))
- **Materials & Finish**: Horizontally brushed satin chrome top deck and center hub over black vulcanite leatherette and a matte-black anodized rotating shutter ring.
- **Meter Window**: Recessed parchment `GalvanometerEvNeedle` sweeping a crimson pointer across `0–18 EV`.
- **Controls ([`FixedApertureShutterDial.kt`](../app/src/main/java/com/selenium/lightmeter/ui/components/FixedApertureShutterDial.kt))**: Fixed brushed-chrome upper aperture arch (`f/1.4`–`f/22`) over an auto-rotating tangential shutter ring (`1/8000s`–`60s`) that aligns every equivalent shutter speed directly beneath its matching aperture in `Av`/`Tv` modes, or unlocks manual (`M`) override when dragged. Center hub houses the engraved `SELENIUM` nameplate and recessed swipeable/tappable `ISO` window.

#### Theme 2: SR-T 102 Black ([`HandheldMeterFaceplate.kt`](../app/src/main/java/com/selenium/lightmeter/ui/themes/HandheldMeterFaceplate.kt))
- **Materials & Finish**: Satin black enamel top plate with brushed chrome bezels, hairline chrome pinstripe, `MINOLTA SR-T 102` serif engraving, and orange `CLC` (Contrast Light Compensator) badge.
- **Meter Window**: Recessed warm-parchment `LollipopMatchNeedleGauge` sweeping both the crimson-orange **Meter Needle** (`targetEv`) and the circular-tipped **Lollipop Follower Needle** (`dialedEv`) across `0–18 EV`; aligning the lollipop ring over the meter needle turns it green (`OK`, `|ΔEV| ≤ 0.25`).
- **Controls**: Top-deck `M / Av / Tv` lock selector, swipeable/tappable parchment `ASA` window, active exposure readout pill, and symmetrical left (**Aperture**) and right (**Shutter**) side-mounted half-circle dials framing a central chrome shutter-release Hold button.

#### Theme 3: Black & Brass ([`BlackBrassSlrFaceplate.kt`](../app/src/main/java/com/selenium/lightmeter/ui/themes/BlackBrassSlrFaceplate.kt))
- **Materials & Finish**: Satin black enamel paint over warm brassed bevels and engraved brass markings (`#D8BA75`).
- **Meter Window**: Smoked-glass `VintageLedScaleReadout` (`#0A0908`) showing auto-calculated counterpart values in warm amber/red monospace alongside an **11-dot 1970s LED exposure bar** (`-2.5` to `+2.5 EV`) with radial bloom halos and `UNDER` / `OVER` warning diodes.
- **Controls**: Mechanical `Av / Tv` priority rocker switch, large right-edge brass-trimmed half-circle control dial (Aperture in `Av`, Shutter in `Tv`), bottom-left `ASA / ISO` half-circle dial, and brass shutter-release Hold button.

---

## 4. Project Structure, Verification & CI (`v1.3` / `versionCode = 4`)

### 4.1 Key Source & Test Files
- **Domain**: `ExposureMath.kt`, `StopScales.kt`, `ReciprocityEngine.kt`, `FlashMath.kt`, `Model.kt`
- **Sensors**: `ReflectedCameraMeter.kt`, `IncidentLightMeter.kt`, `LocationHelper.kt`, `TactileFeedback.kt`
- **Data**: `SeleniumDatabase.kt` (Room v2 + `MIGRATION_1_2`), `SettingsRepository.kt`, `RollExporter.kt`
- **UI Components**: `FixedApertureShutterDial.kt`, `RotaryDial.kt`, `AnalogGauges.kt`, `ViewfinderBay.kt`
- **Themes**: `ChromeSlrFaceplate.kt`, `HandheldMeterFaceplate.kt` (SR-T 102 Black), `BlackBrassSlrFaceplate.kt`
- **Screens**: `SeleniumRoot.kt`, `FilmLogScreen.kt`, `LogFrameSheet.kt`, `ToolsScreen.kt`, `ReciprocityTimerScreen.kt`, `FlashCalculatorScreen.kt`, `SettingsSheet.kt`
- **Unit Tests (29 tests)**: `ExposureMathTest.kt` (8), `FixedApertureDialMathTest.kt` (4), `HalfCircleDialGeometryTest.kt` (3), `FramelineMathTest.kt` (3), `ReciprocityEngineTest.kt` (3), `FlashMathTest.kt` (3), `StopScalesTest.kt` (3), `RollExporterTest.kt` (2)

### 4.2 Build & CI
- **Local**: `./gradlew testDebugUnitTest assembleDebug`
- **GitHub Actions** (`.github/workflows/android.yml`): Runs unit tests + debug APK build on `main` pushes/PRs, and automatically publishes `Selenium-<tag>-debug.apk` to GitHub Releases on `v*` tags.
