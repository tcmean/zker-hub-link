# drive-sim

Drives a real road of a map on an Android emulator and says whether the app showed the right speed limits and camera alerts.
It plays a route into Android's GPS test provider, takes pictures of the screen, reads the sign and the camera badge, and
compares them with what the map's own data says. Nothing is downloaded or published, and the app is not changed.

```bash
bash tools/drive-sim/drive.sh --apk <file> [--compare <file>] [--pack <region zip> ...] [--route <points.csv>] [--out <folder>] [--serial <id>]
```

| Option | Meaning |
|---|---|
| `--apk` | the APK to drive |
| `--compare` | a second APK, driven on the same route (reports in `apk/` and `compare/`) |
| `--pack` | a region pack (`tools/maps/dist/<region>.zip` or a published one). Without it, the map bundled in the APK. Twice: a route from the first region over the border into the second |
| `--route` | `lat,lon` per line, driven in straight lines, instead of a route found by itself |
| `--out` | where pictures and reports go (default `~/.cache/zkl-drive/runs/<time>`). Must be new or empty |
| `--serial` | which emulator, when several devices are connected |
| `--renew-references` | with `--apk` alone: writes new reference pictures into a new folder, to be checked by eye. It never replaces the committed ones |

Exit code: **0** every limit and camera right and nothing unread; **1** a finding (late, wrong, unread, missing, early gone out or unwanted
alert, app crash or ANR); **2** the run could not be done.

Takes about 8 minutes per APK.

## What you need

- Linux, with `bash` and `tar`
- node (run with node 22.22.1)
- a JDK, version 17 or later (`javac`, from `JAVA_HOME` or the `PATH`)
- the Android SDK (`ANDROID_HOME`, else `~/Android/Sdk`) with Platform-Tools (`adb`), Build-Tools (`d8`), one SDK platform
  (`android.jar`) and the Android Emulator
- this repository: the tool reads the map decoders in `tools/` and the app's `Theme.java`

## Make the emulator

It must be **API 34**, system image **"Google APIs"** (not "Google Play": the tool needs `su`), and show **3200x2000 at
density 320**, which is what the reference pictures were made with. The commands of this part and the Android Studio steps
follow Android's documentation; **they were not run for this guide**.

In Android Studio: **Device Manager** > **Create Virtual Device** > **Medium Phone** > system image API 34 "Google APIs".

Or on the command line (`sdkmanager` and `avdmanager` are in `cmdline-tools/latest/bin` of the SDK):

```bash
sdkmanager "platform-tools" "emulator" "build-tools;35.0.0" "platforms;android-34" "system-images;android-34;google_apis;x86_64"
avdmanager create avd -n drive-sim -k "system-images;android-34;google_apis;x86_64" -d medium_phone
```

## Start it

Start it from Android Studio, or with `"$HOME/Android/Sdk/emulator/emulator" -avd drive-sim`. Once it has booted, set the
size and density (the emulator keeps them). `adb` is in the SDK's `platform-tools` folder, which is not on the `PATH` unless
you put it there:

```bash
"$HOME/Android/Sdk/platform-tools/adb" shell wm size 3200x2000
"$HOME/Android/Sdk/platform-tools/adb" shell wm density 320
```

`wm size` and `wm density` without a value then show `Override size: 3200x2000` and `Override density: 320` under the
physical values. The tool checks this and refuses anything else. **Setting these two on a new Medium Phone was not run**;
the tool was run on an emulator with a 2400x1274 screen and these overrides.

## Get an APK and region packs

- APK: from the releases of [tcmean/zker-hub-link](https://github.com/tcmean/zker-hub-link/releases). The reference
  pictures were made with 1.1.1; older releases were not tried.
- Region packs (only for `--pack`): the `<region>.zip` files of the `maps-v1` release of
  [tcmean/zker-hub-link-maps](https://github.com/tcmean/zker-hub-link-maps/releases/tag/maps-v1).

## Run it

With one emulator connected and nothing else:

```bash
bash tools/drive-sim/drive.sh --apk zker-hub-link-<version>.apk
bash tools/drive-sim/drive.sh --apk zker-hub-link-<version>.apk --pack sg.zip
```

With several devices, name the emulator with `--serial <id>` (`"$HOME/Android/Sdk/platform-tools/adb" devices` lists them). The tool never runs on a phone or a
car. It never starts, stops or restarts an emulator, and never starts or stops the adb server by itself; the one exception is
`adb` itself, which replaces a running server of another version. Before it changes anything it only reads, and ends
with exit 2 and one line saying what to do if the device is not ready or not the kind above, or already has
`com.zkerhub.link` or `/data/local/tmp/sim`. It removes neither by itself: uninstalling the app loses its data. It also ends
there, naming it, if `javac`, `d8` or `android.jar` is missing.

The tool remembers which emulator it started on (AVD name and Android ID) and asks again before every command. If that one
has gone, or another has taken its serial, nothing more is sent and the run ends with exit 2. Two commands in a row that
reach their time limit count as gone too.

## Read the result

The report is printed, and the output folder (printed last) holds it as `report.md`, with `strip-*.png` (the sign of every
picture), `route.csv`, `expected.json` and `seen.json`. The exit code is the verdict, see above.

Two findings can come from the emulator rather than the app. Runs on a just-booted emulator have ended with the app "not
responding" right after it opened, and runs have had unread stretches because pictures came too slowly. Run it again, on
the emulator that is by now settled, before taking either as real.

## What is left afterwards

The emulator runs on. The app and the tool's files are removed, mock location is taken back and the compatibility change is
reset, also after an error or Ctrl-C (a second Ctrl-C is ignored while it cleans). The clean-up looks at what is left, twice;
anything it cannot remove or check is named and ends with exit 2. **What stays changed:** stay-awake is switched off and
location is switched on, whatever they were before; the screen size and density you set stay.

## A helper that starts and stops emulators

With both `DRIVE_SIM_EMU` (path of a program with the commands `start wait stop install adb`) and `DRIVE_SIM_AVD` (the AVD
name) set, the tool starts that emulator through it, refuses one that already runs, and stops it at the end. One of the two
alone is an error, and `--serial` does not go with them.

## How it judges

- Route: about 5 minutes, at 5 km/h under the limit, after 25 s standing. It asks for at least 3 limit changes and, where the
  map has cameras, 2 alerts. A map that cannot give that gets the best route there is, and the report says what it has.
- Limit: right when the new value shows within 8 s of the point where the road changes; later is **late**, another value
  outside that window is **wrong**. A road without a limit is judged by the dash (outside Malaysia's kind of map an untagged
  road shows 50, as the app does).
- Unread: never seen; two unreadable pictures in a row after the window; or more than 8 s between two readable pictures,
  which is listed and makes every change or alert in it unread.
- Camera: expected only by the app's own rules (`CameraAhead`, constants from `Theme.java`): 40 m either side, 45 degrees,
  150 m, or 300 m from a limit of 80. The badge must come within 5 s and before the car is at the camera, else it is **late**,
  and must stay: two pictures in a row without it are **went out early**. While an earlier camera can explain the badge (its
  time and 2 s after), it proves nothing for the next one, whose 5 s start after that; a camera with no time of its own is
  listed as **cannot be told apart**, which is no finding. The route it picks itself gives each camera at least 5 s of its own.
- Pictures are compared with the committed reference pictures in `references/`, made once from 1.1.1 (1010101) and checked by
  eye; never with pictures of the APK under test. A sign that matches none is unread. `strip-*.png` holds the sign of every
  picture (white: second, blue: expected, yellow: read; C: camera).
- A failed screen capture (a picture of nothing, or fewer than one picture in 5 s) ends the run with exit 2.

## Border routes (two packs)

Starts within 3 km of the border, goes at least 4 km on, at most 10 minutes. The border is the whole outline of a region where
the map builder keeps one (`tools/maps/outlines/<id>.json`, Singapore), else the border lines both packs carry (simplified to
about 300 m, so approximate). The change of map (the choice the app stores) is judged by the app's own rule, worked
out from each pack's `coreBounds` and `bounds`: asked for, it must come within 15 s; not asked for, none may come. Until the
app changes, the first map's limits and cameras count.

## What routes leave out

A route found by itself avoids, so a fault there is not seen:
- a start where carriageways split (a road with another limit within 6 m in the first seconds);
- stretches that lie within 3 m of a road with another limit for 6 s or more;
- limits held for under 15 s, and turns over 45 degrees;
- roads without a limit (`--route` drives them, and border routes may). Singapore's default of 50 on untagged roads is
  therefore seldom driven.

No route can show the HUD, sound (chimes and spoken alerts) or real car signals (the car's speed, gear, sleep).

## Adding a region

Nothing. A pack built from a new entry in `tools/maps/regions.json` is given with `--pack`.

## What it cannot show

How the car's GPS behaves, downloading a pack inside the app, and the camera's distance figure. On the API 34 emulator the
drive service only runs after the compatibility change 254662522 is switched off for the app; the car runs Android 12 and
needs no such step.
