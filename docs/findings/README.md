# Zeekr 7X car and head-unit findings

What we have measured and collected about reading data from a **Zeekr 7X** and its **head unit** (Android 12, apps installed through App Lab), organised by topic. It exists so that other developers and owners do not have to repeat the same experiments, and so that every claim says how sure we are and where it came from.

All of our own measurements come from **one Singapore-market 7X**, using a **read-only** probe app (Zker Hub Link). The probe never writes to the car, never opens a camera and never changes a setting. Other markets and firmware versions may differ.

## How to read a row

Each fact is one table row with an id (for example `CH-10`) so it can be cited or corrected. A row gives the reading, its id in hex as the car publishes it, the call that reads it, the values, how it updates, a **label**, a **source**, and notes.

Labels, strictest first:

| Label | Meaning |
|---|---|
| `measured` | We read it on our 7X. The source gives the date and the app version of the capture. |
| `community` | Another project reported it, with a link. We have not confirmed it on our car unless the notes say so. |
| `unverified` | A guess, an inference from a name or a pattern, a single report with no evidence, or something we could not test. |

Where two sources disagree, both are shown and the notes start with **CONFLICT**. Where our earlier notes were wrong or have been withdrawn, the notes say so. A name that appears in the car's ECARX catalogue is **not** proof that the 7X supports the feature: the library is shared across ECARX cars, and the car answers "supported" for almost every id it is asked about (see [value-encodings](value-encodings.md) VE-04 and VE-05).

Dates are written like "8 Dec 2026". "App 0.18.0" means the version of the probe app that made the capture. Raw captures are not published; this folder publishes the facts drawn from them.

Our own measurements come from read-only captures on one Zeekr 7X head unit; the raw captures are not published for privacy (they can hold location, identifiers and account data). A row's source therefore names the capture by date and app version, or "our analysis of the <date> captures", and a reader cannot re-open the file. The method has limits that affect how far a negative result can be trusted: see [limits of our method](apis-and-access-paths.md#limits-of-our-method). External links were not re-checked when this folder was written.

## Contents

| File | Row ids | What is in it |
|---|---|---|
| [drive-and-motion.md](drive-and-motion.md) | DM | Speed, gear, ignition state, pedals, power flow, regeneration |
| [body-and-doors.md](body-and-doors.md) | BD | Doors, locks, sentry, seats, cabin sensors |
| [lights-and-turn-signals.md](lights-and-turn-signals.md) | LT | Indicators, lamps, ambient indicator |
| [climate.md](climate.md) | CL | Cabin temperature; what could not be measured |
| [charging-and-battery.md](charging-and-battery.md) | CH | Plug, charge state, voltage, current, power, limits, battery percent and capacity |
| [adas-and-blind-spot.md](adas-and-blind-spot.md) | AD | Blind-spot lamps, parking sensors, cruise and pilot readings |
| [hud-and-displays.md](hud-and-displays.md) | HD | Displays, the HUD window, HUD switches, where the car draws its own HUD graphics |
| [navigation.md](navigation.md) | NV | Detecting that navigation is guiding; what the car does not publish |
| [cameras.md](cameras.md) | CM | Camera list, the 360 composite, factory 360 signals, encoders |
| [head-unit-environment.md](head-unit-environment.md) | HU | Platform, App Lab container, sleep, window size, notifications, sound |
| [value-encodings.md](value-encodings.md) | VE | "No value" answers (255, 1.4E-45), units, zones, decoded constants |
| [apis-and-access-paths.md](apis-and-access-paths.md) | AP | ECARX getters, `setting_zeekr`, `DimInteraction`, other routes |
| [not-available-or-blocked.md](not-available-or-blocked.md) | NA | What is absent, empty or refused, including the road speed limit |
| [open-questions.md](open-questions.md) | OQ | What we do not know and what would settle it |

The capture file format and the QR transfer protocol used to move captures to a phone are documented in the app folder's `protocol/` directory (`car-probe-capture.md`, `zkp1-qr-transfer.md`), not here.

## Environment

| Item | Value |
|---|---|
| Car | Zeekr 7X, Singapore market |
| Head unit | ECARX / Zeekr OS, Snapdragon SA8295, Android 12 (API 32), arm64-v8a |
| Firmware | `zeekr_dhu_sa8295_ovs-userdebug 12 SQ3A.220705.003.A1 eng.buildf.20260710.162126 test-keys` |
| App installation | App Lab, a container that spoofs the device as a "Google Pixel 3a" |
| Displays | Main 3200 x 2000 px at 240 dpi; instrument cluster 2560 x 536; HUD 1440 x 480 |
| Window an app gets | 1600 x 849 dp (top bar 67 dp, bottom bar 85 dp), font scale 1.00 |

## How the facts were obtained

- A read-only Android app runs on the head unit. Most steps run while the car is parked; the drive steps keep logging in a foreground service while the app is in the background. It asks the car's ECARX AdaptAPI for values by hex id with getter methods only, and records the changes.
- The library lists 2,364 reading ids. A support check asks the car which it has, and reads each supported id once (floats with a second call). "Explore" runs watch all supported values while someone uses one control. "Drive" runs keep watching in a foreground service while the app is in the background.
- Photos of an on-screen grid were used to measure where the car draws its own HUD graphics.
- Community facts come from other developers' projects, credited below, and are labelled `community`. Only facts are taken from them; none of their code is used.

## Credits

Facts from these projects are credited in the rows that use them.

| Project | Licence | Used for |
|---|---|---|
| [dts88/zeekr-shortcut-car](https://github.com/dts88/zeekr-shortcut-car) | GPL-3.0 | Platform identity, cameras, signal ids, sleep, HUD method, the `setting_zeekr` blind-spot property (PR 174) |
| [maxim-saplin/zee-power-toys](https://github.com/maxim-saplin/zee-power-toys) | MIT | Charging signal ids (Zeekr 001), AdaptAPI surface, sentinels |
| [Dantenothing/openavm-recorder](https://github.com/Dantenothing/openavm-recorder) | no licence stated | Surround-camera composite layout (Australian 7X), GPS in App Lab |
| [kitnipanz/7xdash-companion](https://github.com/kitnipanz/7xdash-companion) | GPL-3.0 | The `setting_zeekr` blind-spot property |
| [iheeleme/ZeePlay](https://github.com/iheeleme/ZeePlay) | GPL-3.0 | Navigation ids written as JSON bytes (Zeekr 001) |
| [wysie/zeekr-shortcut-car](https://github.com/wysie/zeekr-shortcut-car) | GPL-3.0 | Zeekr 009 camera map and notes |
| [FerixzTanz/CAMCORDER](https://github.com/FerixzTanz/CAMCORDER) | GPL-3.0 | Early HUD side-view feature, blind-spot report (repository offline on 1 Nov 2026, online again on 16 Dec 2026) |
| [islamamrr/Cityray-ambient](https://github.com/islamamrr/Cityray-ambient) | not stated | Geely Cityray notes: `car_signal` route, sentinels, push rate |
| [jlunnn/CarPiano](https://github.com/jlunnn/CarPiano) | MIT | App Lab behaviour |
| [lisindima/GeelyDiagnostics](https://github.com/lisindima/GeelyDiagnostics) | not shown | Decimal id family on other Geely cars |
| [Evilk9088/Navi-Link](https://github.com/Evilk9088/Navi-Link), [AndyShaman/BYDMate](https://github.com/AndyShaman/BYDMate) | Navi-Link: not stated; BYDMate: PolyForm Noncommercial 1.0.0 | The Amap broadcast description |
| [mrmees/open-android-auto](https://github.com/mrmees/open-android-auto) | not checked | What a phone sends a car over Android Auto |
| [maxim-saplin/ynavi-zee](https://github.com/maxim-saplin/ynavi-zee) | not stated | Cluster and HUD projection via the Car App Library |

## Correcting or adding a finding

Open an issue or a pull request with: the reading (name and hex id), the call used, the values you saw and when, the car, market and firmware string, the app version, and whether it was parked or driving. Say whether you changed any setting. Please do not post location data, vehicle identification numbers, serial numbers, account details or screenshots showing them. If you can make one of the `unverified` rows `measured`, or show one is wrong, that is the most useful contribution.

## Safety

Everything here was learned by reading. Write methods exist in the car's library; never call them. Do not stream or record the cabin cameras, and do not use these readings to show video to a driver while the car is moving.
