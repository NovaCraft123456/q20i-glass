# Q20i Glass

`com.nova.q20iglass` — a Kotlin / Jetpack Compose companion for the Anker Soundcore Q20i.

Q20i Glass puts ambient-mode control, an Echo Music shortcut and system media volume in a Liquid Glass bottom sheet. A hidden settings panel opens after seven taps on the headphone icon in the popup header.

## APK

- Release artifact: `E:\Q20iGlass\release\Q20iGlass-debug.apk`
- Build variant: debug (signed with the local Android debug keystore)
- Application ID: `com.nova.q20iglass`
- Version: `1.0.0` (versionCode 1)
- minSdk 31, targetSdk / compileSdk 37

## Features

### Main popup

- Transparent `PopupActivity` hosted sheet at ~94% screen width and **58% of usable height** (safe-drawing insets respected; no popup-size preference).
- Liquid Glass surface: gradient glass fill, top sheen, gradient rim, accent glow and opacity driven by settings; best-effort platform blur-behind on the window.
- Original Canvas render of matte-black over-ear headphones (no bundled product photography or third-party artwork).
  - Auto-spin with slow / normal / fast speed.
  - Horizontal drag-to-rotate with velocity tracking; release eases angular velocity back into auto-spin. No visible drag hint.
- Three-stop scrubbable ambient slider in display order **ANC · Normal · Transparency**, with haptic ticks at stop crossings and a spring settle.
  - Wire codes stay separate: ANC `0x00`, Transparency `0x01`, Normal `0x02`.
  - The UI highlights the requested mode while a command is pending. A mode is marked confirmed **only** when a parsed RX frame with category `0x06` reports the requested mode code.
  - A 3-second confirmation timeout reports failure and restores the previously confirmed mode; no confirmation is fabricated.
- Green `Connected` pill only while the RFCOMM link is open; otherwise it shows Connecting / Permission / Not connected.
- `Echo Music` pill: tries `com.echo.music`, then `com.google.android.apps.youtube.music`; if neither launches, shows a clear inline message.
- System media volume slider on `AudioManager.STREAM_MUSIC`, with a `ContentObserver` and lifecycle refresh.
- Battery text is shown only if a reported battery percentage exists in `DeviceState`. No percentage is estimated. The current documented frames do not include a battery value, so it stays hidden.
- Close (X), scrim tap, and back gesture dismiss the sheet with a slide-out animation.

### Hidden settings (7 taps on the headphone icon)

No settings button is visible. Seven taps within the rolling tap window open the settings view, which expands the sheet to **94% of usable height**. There is no popup-size setting.

- **Appearance**: 4 glass themes (Arctic, Ocean, Violet, Midnight), 6 accent colors, glass opacity, glow intensity, animation speed (Slow / Normal / Fast), auto-rotate, finger rotation, Restore defaults.
- **Audio**: Mono / Stereo / Widen Stereo, reverb toggle, 6 reverb presets (Studio, Small Room, Living Room, Hall, Cathedral, Open Space), room size / wet / dry / decay / damping sliders, sound booster (−6…+6 dB), peak limiter. Clearly labelled as a local DSP preview.
- **Presets**: live 8-band curve graph, **Custom EQ** editor (8 bands, ±12 dB), and **20 preset tiles** with sparklines. All curves are Q20i Glass's own preview curves, not factory Soundcore preset bytes.
- **Advanced**: connection popup, overlay-permission shortcut, Low Idle Activity, haptic feedback, battery display, disabled **Mic mute** row labelled unsupported, About dialog, Diagnostics dialog, Reset to Defaults.

### Background behaviour

- `BluetoothMonitorService`: `connectedDevice` foreground service started for a target Q20i ACL connect when Low Idle Activity is off. Observes shared state; no polling. Stops after the link ends or fails, or if `startForeground` is refused.
- `BtConnectReceiver`: manifest receiver for `ACL_CONNECTED` / `ACL_DISCONNECTED`. On a target connect it optionally starts the monitor service and either opens the popup (only with overlay permission) or posts a tappable notification. With Low Idle Activity enabled it does neither; the link opens only while the popup is open and closes when it finishes.
- `Q20iTileService`: Quick Settings tile showing active/inactive from the shared link state and opening the popup on tap (PendingIntent on Android 14+).
- No periodic Bluetooth scanning, polling, or scheduled jobs.

## Bluetooth / Soundcore protocol

- Target matching: bonded device name or alias containing `q20i`, or containing both `soundcore` and `q20`.
- SPP UUID `00001101-0000-1000-8000-00805F9B34FB`; services are requested with SDP (`fetchUuidsWithSdp` + `ACTION_UUID` collection) before opening the socket. Channel selection is delegated to Android's SDP client — no RFCOMM channel is hard-coded. Secure socket is tried first, then insecure as fallback.
- TX frame: `08 EE 00 00 00 | CAT | TYPE | LEN_L | LEN_H | payload | checksum`, where checksum is the low 8 bits of the sum of all preceding bytes and total length is `10 + payload length`.
- RX frame: `09 FF 00 00 01 | CAT | TYPE | LEN_L | LEN_H | payload | checksum`.
- Device-info query: category `0x01`, type `0x01`, empty payload.
- Ambient command: category `0x06`, type `0x81`, 7-byte payload `[mode, scene, 0x01, 0x00, wind, 0x00, 0x03]` with default `ancSubMode=5`, `transparencySubMode=0`, `windReduction=false`.
- Custom EQ command builder (`category 0x03`, `type 0x87`, 8 bands encoded as `value + 120`) exists in `SoundcoreProtocol` for completeness and tests. The app does **not** transmit EQ bytes automatically; local presets are DSP preview curves.
- `SoundcoreFrameParser` incrementally handles arbitrary chunk boundaries, multiple frames per buffer, garbage bytes, bad checksums, bogus oversized lengths, and preserves an incomplete trailing frame until the next read.
- All Bluetooth calls are guarded for missing permission; runtime `BLUETOOTH_CONNECT` is requested from the launcher and from the popup.

### Hardware verification status

**Not verified on physical Q20i hardware.** `adb devices` showed no attached device or emulator during development. The frame layout, checksum, parsing and DSP logic are covered by JVM unit tests; SDP/RFCOMM connectivity, exact ambient-mode acknowledgement behaviour, and whether the headset emits battery/device-info responses can only be confirmed with a real paired Q20i. Diagnostics surfaces missing values as `not reported`.

## Local DSP scope

`DspRack` is a pure-Kotlin preview chain: 8-band peaking EQ → stereo image (Mono / Stereo / Widen Stereo) → stereo algorithmic reverb (pre-delay, 4 damped combs and 2 all-pass diffusers per channel, room size, decay, damping, wet/dry, width) → soft tanh peak limiter with sound-booster gain. All buffers are allocated up front and processing is allocation-free. Settings are mirrored into the rack by `Q20iViewModel`.

It is **not** an audio interception layer for other apps, and no spatial audio, HRTF, head tracking or virtual-room engine is included.

## Root / LSPosed / Vector layer

`RootDetectors.kt` is read-only path/package detection only (presence of common `su`/Magisk paths, LSPosed manager packages or `/data/adb/lspd`, and a module folder name hint under `/data/adb/modules`). It never invokes `su`, never runs root commands, and never modifies Magisk, LSPosed, Vector or headset firmware. Results appear in Diagnostics. The core app works without root.

## Architecture

```
app/src/main/java/com/nova/q20iglass/
  MainApplication.kt          Application + small AppContainer
  MainActivity.kt             Launcher landing + runtime permission request
  PopupActivity.kt            Transparent singleInstance popup host
  bluetooth/
    DeviceState.kt            AmbientMode mapping, phases, ConfirmationState
    SoundcoreProtocol.kt      Frame builder + protocol constants
    SoundcoreFrameParser.kt   Incremental RX parser
    Q20iConnection.kt         SDP, RFCOMM socket, read/write loops
    BluetoothManager.kt       Event-driven coordinator + confirmation timeout
  services/
    BluetoothMonitorService.kt
    BtConnectReceiver.kt
    Q20iTileService.kt
    Q20iNotifications.kt
  data/
    SettingsRepository.kt     DataStore preferences + sanitisation
    PresetRepository.kt       20 local 8-band EQ curves
  audio/
    AudioProcessors.kt        Stereo, reverb, limiter, EQ
    DspRack.kt                Combined local chain
  integration/
    RootDetectors.kt          Read-only Magisk/LSPosed/Vector detection
  ui/
    GlassTheme.kt             Four palettes, accents, typography
    GlassComponents.kt        Glass card/button/switch/slider primitives
    HeadphoneRenderer.kt      Canvas headphone renderer + drag/auto-spin
    AmbientModeScrubber.kt    3-stop scrubbable mode control
    AudioControls.kt          Echo Music launch + system volume
    GlassPopup.kt             Bottom sheet, main panel, 7-tap target
    HiddenSettings.kt         Appearance / Audio / Presets / Advanced tabs
    Q20iViewModel.kt          State wiring, DSP sync, diagnostics
    Haptics.kt                Capability-safe vibration helper
    DisplayMetrics.kt         Sheet geometry / PopupMetrics
```

## Toolchain deviations

The project was built against the locally available, pre-populated on-`E:` toolchain and caches rather than the initially suggested versions:

| Item | Used | Note |
|---|---|---|
| Android Gradle Plugin | 8.13.0 | compileSdk 37 support; tested-up-to warning for SDK 37 is suppressed via `android.suppressUnsupportedCompileSdk=37` |
| Kotlin / Compose compiler plugin | 2.1.20 | compatible with AGP 8.13 |
| Compose BOM | 2024.10.01 | Compose UI/foundation/animation 1.7.5, Material3 1.3.1 |
| activity-compose | 1.9.3 | `component` + `activity-ktx` provided `by viewModels` |
| lifecycle | 2.9.4 | runtime-compose + viewmodel-ktx |
| DataStore preferences | 1.2.1 | |
| Coroutines | 1.9.0 | |
| JUnit | 4.13.2 | JVM unit tests only |
| JDK | 21 (`E:\Tools\AndroidBuild\jdk21\jdk-21.0.13.1+2`) | supplied via `JAVA_HOME` |
| Android SDK | `E:\Tools\AndroidBuild\sdk` | supplied via untracked `local.properties` / environment |
| Gradle | 8.13 | Gradle wrapper included (`gradlew`, `gradlew.bat`, `gradle/wrapper/*`) |

`lifecycle-viewmodel-compose` was not added; the activity uses `by viewModels` and explicit factory. The validated build used a pre-populated offline cache in `GRADLE_USER_HOME`; `gradle.properties` is portable and contains no machine-specific Java or SDK paths. `local.properties` (SDK path) and the JDK location are supplied by the environment and are not committed.

## Build and test

Prerequisites: JDK 17+ (JDK 21 was used), Android SDK with platform 37 and compatible build-tools, and an `ANDROID_HOME` / `ANDROID_SDK_ROOT` environment variable or a local `local.properties` containing `sdk.dir=...`.

From the project root in PowerShell:

```powershell
$env:JAVA_HOME = '<path-to-jdk-21>'
$env:ANDROID_HOME = '<path-to-android-sdk>'
.\gradlew.bat testDebugUnitTest assembleDebug --console=plain
```

Add `--offline` when the Gradle dependency cache is already populated. The validated local build ran against the JDK 21 / Android SDK / Gradle cache under `E:\Tools\AndroidBuild`, with temp and Android user homes redirected to `E:\Temp\opencode` so no project artifacts were written to `C:`.

Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`; the validated local build artifact was copied to `E:\Q20iGlass\release\Q20iGlass-debug.apk` (not committed to Git).

### Unit tests

34 JVM tests across five suites (run with `testDebugUnitTest`):

- `SoundcoreProtocolTest` — TX header/checksum, little-endian length, device-info query, ambient frame bytes and options, custom EQ encoding and validation, RX encoder.
- `SoundcoreFrameParserTest` — byte-at-a-time and chunked frames, coalesced frames with garbage between, bad-checksum recovery, trailing incomplete frame preservation, multiple frames plus tail, oversized-length noise, reset/empty feed, frame equality.
- `AudioProcessorsTest` — stereo modes and bypass, reverb bypass/dry/wet tail/reset/presets, limiter ceiling and booster, EQ flat/boost/clamping, mono DspRack composition.
- `PresetRepositoryTest` — exactly 20 unique presets, 8 finite in-range bands, lookup/fallback, custom bands clamping.
- `AmbientModeTest` — wire codes, display scrub order (ANC, Normal, Transparency), scrub index mapping/clamping.

## Known limitations

- No physical Q20i was attached; RFCOMM/SDP behaviour and headset acknowledgements are unverified on hardware.
- Battery percentage and firmware info are not parsed from undocumented frames and are never invented; they remain absent (`not reported`) until a documented parser is added.
- Mic mute is disabled and marked unsupported rather than faked.
- Local DSP preview settings are not applied to other apps' audio output and are not written to the headset.
- Root/LSPosed/Vector checks are detection only; on non-rooted or restricted devices they generally report "not accessible".
- Background popup display depends on Android's overlay-permission and background-activity-start rules; when unavailable, the app falls back to a notification (if notifications are allowed).
