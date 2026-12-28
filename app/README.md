# Zker Hub Link (Phase 0 readings and the speed-limit app)

A read-only Android app for the Zeekr 7X head unit (App Lab). It finds out what a later camera-streaming app could
use, and hands the results to Zker Hub's Reading Lab as an animated QR code. The app only reads: it never writes to the car (see the
safety section in the root README).

## What it does not do

- Open a camera. It reads camera metadata and the camera service's cached availability only.
- Write to the car. `EcarxReader` is the only class that calls the ECARX API, through an allow-list of 7 getters.
  Anything named like a write (`set…`, `request…`, `register…` and so on) is refused even if it were added.
- Use the network. The probe package has no network code, and the speed-limit part has no internet either until stage A5 (the INTERNET permission is off).
- Start, bind to or query another app. 0.5.0 lists the system apps and their services, providers, receivers and
  activities (names, exported flags, required permissions) from package metadata only; user-installed apps are only
  counted. The one new permission is `QUERY_ALL_PACKAGES`, needed to see them on targetSdk 35.
- Run in the background, with one owner-approved exception (0.3.0, widened in 0.4.0, 0.5.0 and 0.6.0): the **turn-signal,
  AC-limit and drive steps** may run one foreground service, `BackgroundWatch`, so the step keeps polling while the app is hidden. The
  notification names the step. It starts 10 s after you tap Start
  watching (a countdown on screen; the **Background watch** switch cancels it or stops the service at any time), shows
  an ongoing notification, and stops at the latest when the step's time limit ends (5 minutes unless you pick 10, 15 or 30 on the step screen, 0.6.0), or when the step ends. The service reads nothing
  itself, is not sticky, has no wake lock, receiver, alarm or boot start, and the notification has no tap action. It
  uses no `foregroundServiceType` (not required on Android 12, the head unit; targetSdk 35 only enforces it on 14+).
  Every other step ends with "app left" if the app is hidden. The screen is kept on only while the QR code is shown,
  and for at most 3 minutes.
- Save anything. The capture is held in memory and is gone when you close the app.

`ProbeTests` checks all of this on every build: it scans the source and the manifest and fails the build otherwise.

## Build

Needs JDK 21 (`JAVA_HOME`, else `java` on PATH; JDK 17 fails the class gate) and the Android SDK (build-tools 36.0.0, platform android-37.0) in `$ANDROID_HOME` (default `~/Android/Sdk`). No Gradle.

```bash
bash app/build.sh   # flags: --debug, --skip-tests, --keep-apks N
```

Output: `app/build/zker-hub-link-<version>-<build>.apk` (or `-debug.apk` with `--debug`; builds before 0.7.2 were named `zker-car-probe-…`), plus `app/build/build-info.json` for release builds or `app/build/build-info-debug.json` for `--debug` builds (leaving `build-info.json` untouched), with its version, commit, debuggable flag, size and SHA-256.
The script runs the tests first and checks that the APK asks for exactly CAMERA, ACCESS_NETWORK_STATE,
FOREGROUND_SERVICE and QUERY_ALL_PACKAGES.

### Version and build number

- **Version** (`versionName`): set by hand in `app/version.properties`. Raise it for every release you install:
  **+0.0.1 for a small change** (0.2.0 → 0.2.1), **+0.1 for a bigger one** such as new checks or steps (0.2.x → 0.3.0).
  0.2.0 added the support check, the Explore and turn-signal steps, the camera watch and the icon. 0.3.0 added the
  turn-signal step's background watch (5-minute limit) and a black QR page. 0.4.0 gave the AC-limit step the same
  background watch and made the support check reach every listed reading ID. 0.5.0 added the drive step, the Android
  car properties, the system app inventory and the unnamed-ID scan. 0.6.0 added the watch length choice (5, 10, 15 or
  30 minutes, widening the background exception from 5 to at most 30 minutes) and answering after the time limit.
- **Build number** (`versionCode`): derived from `app/version.properties` as MAJOR*1000000 + MINOR*10000 + PATCH*100 +
  `build` (1.1.1 with `build=1` gives 1010101; MINOR, PATCH and `build` 0-99). `build` counts the builds of one version:
  raise it by one before every APK handed out, and set it back to 0 with a new `versionName`. It does not depend on git
  history, so a fresh clone builds the same number. App > About shows it.
- A build with uncommitted changes under `app/` gets `-dirty` in its file name and "(uncommitted changes)" on screen.
  Commit before building an APK for the car.

Every screen shows the version line, for example "Version 0.1.0 · build 3 · 1a2b3c4".

`app/build` keeps the 10 newest APKs and deletes older ones on each build (`--keep-apks N` changes it). The
download page (`tools/apk-share`) serves the newest release build named by `build-info.json` as its main download and lists earlier and debug builds in the collapsed list.

The launcher icon is the Zker Hub Z with a link badge. The Z is drawn from the two paths of Zker Hub's
`ic_launcher_foreground.xml` (credit: Zker Hub, read only), mapped from the 72 of 108 units a launcher shows onto the
whole square, so it is 64 % of the width like Zker Hub's. The background colour is sampled from
`branding/zker-hub-icon-1024.png`. One 512 px PNG in `res/mipmap-nodpi`, so the hdpi head unit never gets a small icon
that App Lab enlarges (which looked blurry in 0.2.0). To remake it: compile and run
`test/com/zkerhub/link/readings/IconGen.java` with `branding/zker-hub-icon-1024.png res` (also writes
`branding/zker-hub-link-icon-1024.png`).

Keep the fixed signing key at `~/.android/zker-hub-link-debug.keystore`; `build.sh` stops if it is missing
and never makes a new one. After signing it also checks the APK's certificate SHA-256 against the fingerprint recorded
in `build.sh` and stops on a mismatch. A new key means the car must uninstall the old probe before installing the new one.

## Using it on the car

1. Park in P with the parking brake on. Close the car's 360 view.
2. Install the APK through App Lab and open **Zker Hub Link**.
3. If the text is hard to read, tap **A+** (top right, home and guided steps) until it is comfortable.
   It starts at 130% and goes up to 250%.
4. Tap **1. Run all checks** (up to about a minute). Each section's readings appear, grouped, as soon as it finishes.
   The last section, **What this car supports**, asks the car which of the reading IDs in its catalogue it supports
   (`isFunctionSupported` / `isSensorSupported`, read-only) and reads each supported one once, per zone where it has
   zones; it also reads the float value only when the plain value says "not available" (255, -1, null or an error).
   It checks every listed ID and stops only after 60 s or at 6000 stored values (`stoppedBy`: `time` or `ceiling` in
   the capture; absent when everything was checked). Explore watches at most the first 3000 values. Names that look private (VIN, location, phone, account…) are never read.
   Three more sections follow (0.5.0), all read-only: **Unnamed IDs (support only)** asks the car whether IDs next to the
   named ones are supported (support questions only, never a value; 20 s or 20,000 questions at most; eight IDs
   that cannot exist are asked too, and the section says `unreliable` if the car says yes to them), **Android car
   properties** reads each property Android's car service lists once (getters only; 20 s; properties that need a
   permission say `!permission`; private-looking names are listed, not read; unnamed text and byte values are not
   read) and **System apps and services** lists system apps with their components (at most 400 apps and 120 KB).
5. Tap **2. Camera details** and allow the camera permission. This only reads more camera details.
6. Tap **3. Guided steps** and do the ones you can: gear P→R→P with the brake held, factory 360 open and close,
   Sentry on and off, driver door open and close, and, only while AC charging, change the current limit
   32 → 16 → 8 → back, about 15 s apart (tap Start watching first and wait for "Background watch on": then you can
   open the car's charging settings and the step keeps running; it ends by itself at its time limit, 5 minutes unless you pick another length). You make every change with the car's own controls; the probe only watches,
   and lists each change it sees as it happens. Every step also watches Camera2 availability (registering the
   callback opens no camera), so the capture shows whether a camera turns "unavailable" while the factory view uses it.
   The last step, **turn signal at low speed**, is the only one where the car moves: start it while parked, drive
   below 30 km/h somewhere safe, use the left then right turn signal, and don't touch the screen until you have parked
   again. It logs speed in 5 km/h steps and stops by itself at its time limit. Its **Background watch** switch (on
   by default) counts down 10 s, then keeps the step running if the app is hidden ("stops in m:ss" shows the time
   left); switch it off to stay on this screen instead. Hiding the app during the countdown or with the switch off
   ends the step ("app left"). Swiping the app away or the system killing it ends the step and loses the capture.
   **Drive: watch everything** (0.5.0) needs **Run all checks** first. Start it while parked, then drive past a few
   speed-limit signs and park before answering. It has the same background watch switch, countdown and time limit as
   the turn-signal step. It logs the usual signals (speed in 5 km/h steps) and every supported reading's changes, the
   speed-sign, limit and navigation readings first and with their own larger limits; at most 30 change lines per other
   reading (100 for signs), the rest counted in `probe:driveDropped`. It polls once a second. While it runs it listens
   for the map app's `AUTONAVI_STANDARD_BROADCAST_SEND` broadcast (community-known, unverified on this car) with one
   receiver registered in code and removed when the step ends: place, route and person keys are dropped, at most 300
   lines. It is the only step that registers a receiver.
   **Watch length and late answers** (0.6.0). The drive, turn-signal and AC-limit steps have a **Watch length** choice
   (5, 10, 15 or 30 minutes; it opens at 5 each time and is fixed once you tap Start). The time left shows while it
   runs, and the notification and the switch name the chosen length. If the time limit ends a step before you answered,
   the question stays on screen with "Watching stopped at the time limit. Answer when you're parked.": tap your
   answer once and it is saved as one extra marker (`late: true`). Nothing is watched again. It is lost if you start
   another step, leave the step screen, send the capture, close the app, or the screen is recreated (text size or
   display change); the step then stays at `timeout`. The time limit is also checked when the app is shown again, in
   case the timer was delayed while the head unit slept (whether timers count during sleep is not verified on the car).
   **Explore: one control at a time** (parked) watches every supported value. Start it, use one control with the
   car's own buttons (headlights, a window, a seat, the fan…), then tap what you used. Repeat it once per control.
   It logs only what changes, so each change can be named in a readings catalogue
   (`node tools/car-catalogue/catalogue-doc.mjs <full capture> <output.md>`).
7. Tap **Send to phone (summary)**, or **(full)** for the whole ECARX catalogue, and scan it with Zker Hub.
   Use "Scan car probe" in Reading Lab.
8. Close the app. After the next head-unit restart, check that App Lab is still there, and tell us.

If anything on the car looks wrong, close the app, lock the car and walk away until the screen goes dark, then
come back.

## Layout

| Path | What |
|---|---|
| `src/com/zkerhub/link/readings/MainActivity.java` | Car screen: buttons, guided steps, QR loop |
| `src/com/zkerhub/link/readings/ResultBoard.java`, `Highlights.java` | Grouped, readable readings on the car screen |
| `src/com/zkerhub/link/readings/Probes.java` | Read-only sections: platform, device, cameras, codecs, GL, vehicle, catalogue |
| `src/com/zkerhub/link/readings/EcarxReader.java` | The only ECARX caller; getters only |
| `src/com/zkerhub/link/readings/CarPropertiesReader.java` | The only `android.car` caller; getters only, with its own allow-list |
| `src/com/zkerhub/link/readings/MapBroadcasts.java` | The drive step's one receiver, its privacy filter and counts |
| `src/com/zkerhub/link/readings/UnnamedScan.java` | Support questions on unnamed IDs; cannot read a value |
| `src/com/zkerhub/link/readings/VehicleSignals.java` | Known signal IDs, each credited, unverified on this car |
| `src/com/zkerhub/link/readings/GuidedSession.java` | Step definitions, change polling (500 ms; 1000 ms in the drive step), the watch length and the late answer |
| `src/com/zkerhub/link/readings/Capture.java` | JSON Lines capture (`protocol/car-probe-capture.md`) |
| `src/com/zkerhub/link/readings/QrFrames.java`, `Base45.java` | ZKP1 transfer (`protocol/zkp1-qr-transfer.md`) |
| `src/io/nayuki/qrcodegen/` | QR encoder, vendored, MIT (see `../NOTICE`) |
| `test/com/zkerhub/link/readings/ProbeTests.java` | Plain-JVM tests, including the read-only scan |
| `test/com/zkerhub/link/readings/FixtureGen.java` | Makes the Reading Lab test fixtures (synthetic capture) |
| `test/com/zkerhub/link/readings/ScreenMockups.java` | Draws the report's screen pictures from the app's own text code |
| `version.properties` | The version name |
