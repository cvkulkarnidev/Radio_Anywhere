# Radio Explorer · Android 1.0.0

A native Android radio explorer for a Galaxy S24 and other Android 8+ phones. It deliberately separates **internet stations** from **over-the-air RF reception**. No account, location permission, microphone, advertising SDK, analytics, or root required.

## What is implemented

- Discover: Radio Browser station search by country code (India by default), name, state, language, tag, pagination, cached results and three API mirrors. Custom HTTP(S) stream URLs. Internet required to play these stations; directory listings do not prove a station is on the local FM band.
- Player: Android MediaPlayer for supported stream formats, foreground playback service, notification and media-session stop controls, audio focus handling, wired/Bluetooth disconnect handling, stop/resume-last-station, sleep timer, hardware volume buttons. Resume reconnects rather than timeshifting live broadcasts.
- RF tuner: real receive-only FM via an external RTL-SDR using a compatible standard 8-bit `rtl_tcp` server; manual tuning 87.5–108 MHz, 100 kHz step, complete scan of 206 grid points, threshold, scan cancellation, measured FFT and fixed-center waterfall during tuning, relative channel/noise score, 50/75 µs de-emphasis, mono FM audio. No fabricated stations or spectrum.
- Library: favourite internet and RF stations, last 50 selected stations, clear history, locally persisted configuration.
- Device diagnostics: phone model, Android version, USB-host availability, connected USB devices, known OEM FM app and external driver intent. OEM FM package detection is not proof of a usable tuner.

## Galaxy S24 limitations

SM-S921B is not expected to provide native FM reception. Samsung's official FM SDK is partner-only and needs an actual supported tuner. This project does not use the restricted SDK, hidden APIs or root. It can launch a known OEM radio app if installed, but **does not implement native on-device FM scanning**. No app can create a missing RF receiver. A USB-C OTG adapter and suitable antenna/RTL-SDR are required to receive local broadcasts offline (or a separately hosted receiver). Online station browsing and audio need only the phone and internet. The two modes are not interchangeable.

## Build the APK

The project uses Java 17, Android Gradle Plugin 8.7.3, Gradle 8.9, Android SDK 35 and no third-party app libraries. A Gradle wrapper binary is not bundled because it could not be downloaded here.

**Android Studio:** Open this folder as a project, choose JDK 17 and install SDK platform 35/build tools. Sync using Gradle 8.9 (local installation if requested). Use Build → Build App Bundle(s) / APK(s) → Build APK(s), or the equivalent menu for your Studio version. Output: `app/build/outputs/apk/debug/app-debug.apk`.

**Terminal:** With JDK 17, Gradle 8.9, ANDROID_HOME and SDK 35 configured:

```sh
bash tests/run.sh
gradle :app:assembleDebug :app:lintDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

**GitHub Actions:** Create a repository (private is fine), upload the project contents including `.github/workflows/android.yml` to its root, enable Actions if needed, then run Android build and DSP tests. Download the `RadioExplorer-debug` artifact from the successful build. Unzip and install the APK on Android after allowing installation from the relevant trusted source. The included CI workflow is a configuration, not a completed remote build. Debug signing is intended for personal testing, not Play Store distribution.

## Use on the phone

1. Discover → search `IN`, or leave country empty for worldwide listings. Optionally filter by Karnataka, Hindi, Marathi, Kannada, etc. Tap ▶ to listen; ☆ saves the station. Some stations may be unavailable or have unsupported formats, even when listed. A stream's actual terrestrial frequency may be unknown.
2. To receive real FM, connect a compatible RTL-SDR and antenna with a USB-C OTG adapter. Install a compatible external driver: https://f-droid.org/packages/marto.rtl_tcp_andro/ (or https://play.google.com/store/apps/details?id=marto.rtl_tcp_andro). Driver is separately distributed, not bundled. Grant USB access to that driver.
3. RF tuner → USB + scan (or USB + tune). Default address `127.0.0.1`, port `1234`. Alternatively start a standard rtl_tcp server on a trusted network, enter its address and port, then select Scan or Tune. For newer Android versions, local-network access policies may require additional configuration; localhost avoids this issue.
4. Scan results are energy candidates, not decoded station identities. Select a result to verify by listening. If a USB driver exits after the previous TCP connection closes, use USB + tune with the selected frequency in the manual frequency field to reopen it. RF and internet playback are mutually exclusive; scanning stops playback. If switching modes causes a receiver connection failure, retry after closing/reopening the driver.
5. Signal score is a relative channel power/noise proxy, not calibrated dBm. The scanner uses the 100 kHz grid and a heuristic peak filter; weak/adjacent stations may be missed, spurious carriers may be returned. Manual tune accepts finer frequency increments. FFT/waterfall amplitudes are relative to the strongest bin in each frame. No RDS/stereo decoder or AI classifier is included.

## Architecture

```
MainActivity ── Directory ── Radio Browser HTTPS API
     │         Store ── SharedPreferences
     │
     ├── FmScan ── RtlClient ── external rtl_tcp server ── RTL-SDR
     │       └── Dsp FFT / noise scoring
     │
     └── PlaybackService ── MediaPlayer (internet)
                  └── RtlClient ── Dsp.Fm ── AudioTrack (RF)
                  └── MediaSession / foreground notification / audio focus
```

RF processing: unsigned interleaved I/Q → 300 kHz offset mixing → complex FIR low-pass → decimation 5× (240 kHz) → phase discriminator → 15 kHz audio FIR → decimation 5× (48 kHz) → de-emphasis → mono PCM. Spectrum uses a Hann window and 4096-point FFT. Scanner tests 206 grid points in 69 tuner changes using five FFT snapshots per tuning. The driver connection has finite socket timeouts and is closed on scan cancellation or stop.

## Verification and known gaps

Executed here: `bash tests/run.sh` (15 passing assertions), Java parser syntax validation of eight app files, manifest/styles/icon XML parsing. Tests use synthetic signals and a loopback mock server; no live RF or online playback was tested. Android SDK/Gradle and network downloads were unavailable in this environment, so the app has **not been Android-compiled, linted, installed or device-tested**. A signed or installable APK is not included. CI and the manual checklist below are the next validation steps. Actual realtime performance, notifications, foreground service lifecycle, Android 17 behavior and driver interop are unverified. This is a first implementation, not a production-certified application.

Manual smoke tests: cold launch and directory search, cache with airplane mode, valid/invalid custom stream, favourites and restart persistence, playback through background/screen off, incoming call and headset removal, notification stop and sleep timer, USB attach/denial/disconnect, complete scan, scan cancellation, tuning and waterfall, incorrect server address, switching between streaming and RF. Validate real signals against a known receiver and assess thermal/battery use. Check logs with `adb logcat` and resolve issues before distribution.

Privacy/security: the online directory sees the search filters and IP address; streams and rtl_tcp hosts see network connections. Plain HTTP is allowed because some radio streams and local servers do not provide encryption. Only use trusted stream URLs and trusted SDR servers/networks. No recording or transmission. Follow local regulations.

## Technical references

- Samsung Galaxy FM Radio SDK: https://developer.samsung.com/galaxy-fm-radio/overview.html
- Radio Browser API: https://docs.radio-browser.info/
- External Android rtl_tcp driver protocol: https://github.com/signalwareltd/rtl_tcp_andro-

## Version 2.0
The home screen uses a bundled direct-stream catalog derived from the CC0 [Akashvani catalog](https://github.com/codito/akashvani), retrieved 2026-12-08. Broadcaster listing: https://akashvani.gov.in/radio/live.php . Local stations are actual online feeds, not inferred FM frequencies. Streams may be off air or geographically limited. Media3 ExoPlayer handles HLS and progressive streams with a bounded retry. Search remains a separate Radio Browser directory. External SDR tools are under Settings. No phone-only FM reception is claimed.

## Version 2.1
The build discovers independent/community/commercial directory entries and tests candidate URLs with FFprobe. Only audio-positive independent entries are bundled; the build artifact `non-akashvani-stream-report` contains the results. A passing audio probe does not certify brand ownership or that a feed is an exact local FM simulcast. City pages show national online stations separately. Local Android Studio builds can run `python3 tests/prepare_catalog.py` first (requires FFprobe and internet). Existing Akashvani catalog remains unchanged.
