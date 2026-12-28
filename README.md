# Zker Hub Link

[![Ko-fi](https://img.shields.io/badge/Ko--fi-Buy%20me%20a%20coffee-F16061?style=flat-square&logo=ko-fi&logoColor=white)](https://ko-fi.com/tcmean)

> **New update — [v1.1.2](https://github.com/tcmean/zker-hub-link/releases/tag/v1.1.2)** *(released 23 Dec 2026)*

<p align="center">
  <img src="docs/images/00-whats-new-1.1.2.png" alt="Zker Hub Link v1.1.2 — What's New Since v1.0.0" width="720" />
</p>

A driving companion app for the **Zeekr 7X** head unit (App Lab, Android 12), package `com.zkerhub.link`. It puts a speed limit
sign, speed camera alerts, blind-spot and turn-signal warnings, a power bar, a sprint timer, a charging tracker and gear tones on
the centre screen and on the head-up display (HUD). It also contains a car readings probe that records which signals the car
offers, so more features can be built on them.

The project was originally planned as a car companion app that works alongside **Zker Hub**, the owner's phone app. The link that
would give the phone access to the car's real-time sentry-mode camera views is not realised yet and is still under development.

Zker Hub Link is an independent project, not affiliated with or endorsed by Zeekr, Geely or ECARX. See [Not affiliated](#not-affiliated).

<p align="center">
  <img src="docs/images/01-overview.png" alt="Zker Hub Link — Overview" width="720" />
</p>

---

## Documentation

- **[Zeekr 7X findings](docs/findings/README.md)**: the ECARX / `android.car` signal ids, value codes and findings from probe
  captures, one file per topic.
- **[Probe and build guide](app/README.md)**: how the car readings probe works, its guided steps and QR transfer.
- **[Capture format](app/protocol/car-probe-capture.md)** and **[QR transfer protocol](app/protocol/zkp1-qr-transfer.md)**: wire
  formats of the probe exports.
- **[Changelog](app/res/raw/changelog.txt)**: release-by-release history.

## Zeekr 7X findings

[docs/findings/](docs/findings/README.md) collects what is known about the car's readings. Every finding carries a label:
**measured** (seen on a real car), **community-reported** (from another project or owner) or **unverified**.

## Report a problem

Use the issue forms: see [Reporting a problem](CONTRIBUTING.md#reporting-a-problem). Never report while driving, and remove
VIN, plate, location and account details first. Security problems go through private reporting ([SECURITY.md](SECURITY.md)).

---

## Features

<table>
  <tr>
    <th align="center" width="50%">Speed Limits, Cameras &amp; Map Editor</th>
    <th align="center" width="50%">HUD Layout, Blind Spot &amp; Turn Signals</th>
  </tr>
  <tr>
    <td align="center"><img src="docs/images/02-speed-cameras-map.png" alt="Speed Limits, Cameras &amp; Map Editor" width="420" /></td>
    <td align="center"><img src="docs/images/03-hud-bsm-signals.png" alt="HUD Layout, Blind Spot &amp; Turn Signals" width="420" /></td>
  </tr>
  <tr>
    <th align="center" width="50%">Power Bar &amp; Sprint Timer</th>
    <th align="center" width="50%">Charging, Quick Button &amp; Gear Tones</th>
  </tr>
  <tr>
    <td align="center"><img src="docs/images/04-power-sprint.png" alt="Power Bar &amp; Sprint Timer" width="420" /></td>
    <td align="center"><img src="docs/images/05-charging-quick-gear.png" alt="Charging, Quick Button &amp; Gear Tones" width="420" /></td>
  </tr>
</table>

### Speed limit sign & offline regional maps
- Road speed limits for Singapore and Peninsular Malaysia from a bundled OpenStreetMap database, plus an offline map background and school zone data — works fully offline out of the box.
- Downloadable offline regional packs (**Speed limit → Maps**) for Singapore, Peninsular Malaysia, East Malaysia (Sabah, Sarawak & Labuan), and Australia (VIC, NSW/ACT, QLD, WA), hosted on [tcmean/zker-hub-link-maps](https://github.com/tcmean/zker-hub-link-maps), with automatic GPS region switching (2.5 km border hysteresis) and a region picker in the Map Editor.
- A floating sign on the centre screen that can be dragged anywhere, tucked away to a screen edge, and shown in three looks (flag, ring or plate). Limit changes roll smoothly from one number to the next.
- Over-limit warnings with their own chime and visual looks, and a separate sign on the HUD.
- A map editor to correct a road's limit, with a list of all your edits.
- In-app GitHub release updater (**App → About → Check for updates**) that downloads and SHA-256-verifies release APKs before handing them to Android's package installer.

### Speed camera alerts
- A bundled list of Singapore fixed, red-light and mobile camera sites and OpenStreetMap cameras in Peninsular Malaysia, plus cameras you mark yourself (double-tap the sign or use
  the Quick button).
- Seven alert looks (icon and distance, distance bar, badge on the sign, camera ring, banner, edge glow and more), a rolling
  distance countdown, a chime, an optional repeat until the camera is passed and an optional spoken alert.
- Camera editing on the map: add, move, flip direction, mute or delete.

### Blind-spot warning
- Reads the car's mirror blind-spot warning and mirrors it as an edge glow or bar on the HUD, calm when a vehicle is beside you
  and fast when you signal towards it. Style, length, thickness and strength are adjustable.

### Turn signals on the HUD
- Eight looks (arrow, edge strip, soft glow, sweep, corner glow, neon line, chevron march and more) and several arrow shapes,
  with colour and opacity settings and a live preview.

### Power bar
- An acceleration and regeneration meter driven by pedal depth and power flow, on the screen and on the HUD, in many looks (bar,
  dial, half-moon, LED segments, tape and others).

### HUD layout
- Three HUD modes (standard, dynamic view and navigation). The app detects the car's dynamic-view switch and navigation
  projection and moves each HUD element to its place for that mode, with a switch per element. A screen check shows the HUD
  boundaries.
- A rail of buttons and a circular Quick button that opens a panel of up to eight shortcuts you choose.

### Sprint timer
- Timed acceleration runs (for example 0 to 100 km/h, or a rolling start, in km/h or mph) shown as a capsule or round pod, with an
  optional HUD meter and a saved result.

### Charging tracker
- Tracks AC and DC charging sessions in the background: plug and battery state, voltage, current and power curves, peak power and
  energy, with a history list and an efficiency estimate when you enter the charger's kWh.
- A Share QR code that shows a session summary on your phone (it opens the session page on GitHub Pages).

### Gear tones
- A short tone on each gear change (P, R, N, D), shared or one per gear.

### Car readings probe
- Checks which readings the car gives to an app, guided steps for you to perform in the parked car (shift gears, charge, turn
  signals and so on), a raw capture of every changing value, and a QR transfer of the result to a phone. It is the source of the
  findings in the documentation above.

---

## Planned

These are plans, not promises.

- A link to the Zker Hub phone app for a live sentry-mode camera view.
- Online speed limits (TomTom) as an optional extra source. The app does not use the network today.
- More sprint measures and more capsule and pod looks.
- Charging tracker improvements: better plug and energy readings, delete with undo, and recalculation from the battery capacity.
- Analysis of raw drive captures to find more car readings.

---

## Drive simulator

Drives a real road of a map on an Android emulator and says whether the app showed the right speed limits and camera alerts
(Linux). With an emulator set up and started as its guide says:

```bash
bash tools/drive-sim/drive.sh --apk <file>
```

Setup, options and how to read the result: [tools/drive-sim/README.md](tools/drive-sim/README.md).

---

## Safety and permissions

Every build runs safety checks (`ClassGate`, `ReflectGate` and the plain-JVM tests) before it produces an APK. They enforce:

1. **Exactly nine Android permissions**, with no `WRITE_SETTINGS` or notification listener access:
   `ACCESS_COARSE_LOCATION`, `ACCESS_FINE_LOCATION`, `ACCESS_NETWORK_STATE`, `CAMERA` (availability only, the camera is never
   opened), `FOREGROUND_SERVICE`, `INTERNET` (restricted by `ClassGate` to `GitHubClient` for user-initiated map pack and APK
   downloads from GitHub HTTPS hosts only; the car readings probe remains 100% offline), `QUERY_ALL_PACKAGES`,
   `REQUEST_INSTALL_PACKAGES` (for installing SHA-256-verified app updates via Android's installer) and `SYSTEM_ALERT_WINDOW`.
2. **`ReflectGate`**: every reflection call into ECARX or `android.car` goes through an allow list of read-only getters and event
   callbacks. Any setter or request method is refused.
3. **`ClassGate`**: every compiled class is checked against the allow lists in `app/test/`, so no unintended Android API is used.

---

## Building and installing

### Prerequisites
- **JDK 21** (`JAVA_HOME` or on `PATH`)
- **Android SDK** (`$ANDROID_HOME`, default `~/Android/Sdk`) with build-tools and platform `android-37.0`
- **A signing key** (see below)

### Signing key
`build.sh` never creates a key. Make your own once and point the build at it:
```bash
keytool -genkeypair -keystore ~/my-zker.keystore -alias zker -keyalg RSA -keysize 2048 -validity 10000
export ZKER_KEYSTORE=~/my-zker.keystore
export ZKER_KEYSTORE_PASS=<store password>
export ZKER_KEY_ALIAS=zker            # optional; default is the keystore's only key
export ZKER_KEY_PASS=<key password>   # optional; default is the store password
```
Android only updates an app signed with the same key, so keep the file. Without `ZKER_KEYSTORE`, `build.sh` expects the
maintainer's key at `~/.android/zker-hub-link-debug.keystore` and refuses to build without it.

### TomTom key (optional)
The build reads an optional `tomtom.key=<your key>` from `app/keys.properties` (git-ignored). The app does not use the network
yet, so the key has no effect today; it is reserved for the planned online speed limits.

### Share QR address
The charging Share QR opens the card page on GitHub Pages. The address is committed in
`app/res/raw/charge_share_url.txt`; to use your own page, put its address there (an empty file hides the Share buttons).

### Build the APK
```bash
bash app/build.sh
```
The release APK and `build-info.json` (version, commit hash, dirty flag, size, SHA-256) are written to `app/build/`. Running with `--debug` writes `build-info-debug.json` and leaves `build-info.json` untouched.

Node tests for the tools: `node --test tools/**/*.test.mjs`.

### Offline map packs (`tcmean/zker-hub-link-maps`)
SG + Peninsular MY stay bundled in `app/res/raw/`. Additional/updated regional packs are built with [tools/maps/README.md](tools/maps/README.md) and hosted on [tcmean/zker-hub-link-maps](https://github.com/tcmean/zker-hub-link-maps) (`maps-v1` release). If you fork this repository and want to host your own map packs or app releases, update `MANIFEST_URL` and `RELEASES_URL` in `app/src/com/zkerhub/link/app/GitHubClient.java`.

### Local APK download server
```bash
node tools/apk-share/serve.cjs --minutes 60
```
Serves the latest built APK on `localhost` on port 8787 behind a password, with its SHA-256 shown, for installing through the
head unit's browser.

---

## Safety

- The app is **read-only** toward the car: it reads signals and writes nothing to the vehicle.
- It is **not a safety device**. Speed limits and camera locations can be wrong, out of date or missing. Do not rely on them.
- Obey road rules and signs. The driver alone is responsible for the vehicle.
- Use it at your own risk. There is no warranty (GPL-3.0 sections 15 and 16).
- Check your local law: some places restrict or ban speed-camera alerts.

## Licence

GNU General Public License v3.0 only (GPL-3.0-only), see [LICENSE](LICENSE). Third-party code, font and data keep their own licences, listed in [NOTICE](NOTICE).
Report security problems as described in [SECURITY.md](SECURITY.md); see [CONTRIBUTING.md](CONTRIBUTING.md) to contribute.

## Not affiliated

Zker Hub Link is an independent project, not affiliated with or endorsed by Zeekr, Geely or ECARX. Zeekr and 7X are
trademarks of their owners; names are used only to describe compatibility.

## Credits

Full text and licences are in [NOTICE](NOTICE) and on the app's About page.

- **Code:** QR Code generator library by Project Nayuki, MIT, https://github.com/nayuki/QR-Code-generator
- **Font:** Titillium Web Bold (digits), SIL Open Font License 1.1
- **Map data:** (c) OpenStreetMap contributors, Open Database Licence, https://www.openstreetmap.org/copyright
  (bundled `limits.bin`, `mapbg.bin`, OSM speed-camera nodes in `sg_cameras.bin` for Singapore and Peninsular Malaysia, plus downloadable regional packs for Singapore, Malaysia and Australia built from Geofabrik extracts at https://download.geofabrik.de/)
- **Map pipeline contribution:** Michael Wilson (ZEEKR 7X Australia Facebook group) — Australian map preparation pipeline using Geofabrik extracts and `osmium-tool`.
- **Community feedback and ideas:** Members of the Zeekr 7X SG WhatsApp group; Members of Zeekr Owners Community Malaysia (ZOCM).
- **Singapore data**, Singapore Open Data Licence v1.0, https://data.gov.sg/open-data-licence: Location of Speed Cameras in
  Singapore and Singapore Police Force Mobile Speed Cameras (Singapore Police Force); LTA School Zone (Land Transport Authority)
- **Facts only, no code copied** (signal ids, value codes, layouts learned from their published findings):
  - dts88/zeekr-shortcut-car, GPL-3.0, https://github.com/dts88/zeekr-shortcut-car
  - maxim-saplin/zee-power-toys, MIT, https://github.com/maxim-saplin/zee-power-toys
  - Dantenothing/openavm-recorder, no licence stated, https://github.com/Dantenothing/openavm-recorder
  - kitnipanz/7xdash-companion, GPL-3.0, https://github.com/kitnipanz/7xdash-companion
  - iheeleme/ZeePlay, GPL-3.0, https://github.com/iheeleme/ZeePlay
  - wysie/zeekr-shortcut-car, GPL-3.0, https://github.com/wysie/zeekr-shortcut-car
  - FerixzTanz/CAMCORDER, GPL-3.0, https://github.com/FerixzTanz/CAMCORDER
  - islamamrr/Cityray-ambient, no licence stated, https://github.com/islamamrr/Cityray-ambient
  - jlunnn/CarPiano, MIT, https://github.com/jlunnn/CarPiano
  - lisindima/GeelyDiagnostics, no licence stated, https://github.com/lisindima/GeelyDiagnostics
  - Evilk9088/Navi-Link, no licence stated, https://github.com/Evilk9088/Navi-Link
  - AndyShaman/BYDMate, PolyForm Noncommercial 1.0.0, https://github.com/AndyShaman/BYDMate
  - maxim-saplin/ynavi-zee, no licence stated, https://github.com/maxim-saplin/ynavi-zee
- **Car illustrations:** the charge card's seven Zeekr 7X images were generated with Google Gemini (December 2026) and supplied by the
  project owner; the marks they show belong to their owner. Details in [NOTICE](NOTICE).
- **Landmark photos:** the charge card's 30 Wikimedia Commons photos, each credited by author and licence in [NOTICE](NOTICE).
