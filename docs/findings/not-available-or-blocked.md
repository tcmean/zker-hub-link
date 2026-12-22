# Not available, blocked or empty

What our probe looked for on a Singapore 7X and did not find, or what the car or App Lab refused. "Absent" means not seen in the runs listed; some of these may exist on other markets or under other conditions. Labels: `measured` (on the 7X), `community`, `unverified`.

## Road speed limit and traffic signs

No reading carried a road speed limit in any of our drives (2 Nov, 4 Nov, 8 Dec, 10 Dec, 21 Dec 2026), including drives with the car's own navigation guiding, signs passed, and cruise and lane centring on. All of the readings below are listed as supported, and each stayed at its "no value" answer (255 or 1.4E-45) or at an unchanging setting value.

| ID | Reading | Hex id | Read with | Values / encoding | Update behaviour | Label | Source | Notes |
|---|---|---|---|---|---|---|---|---|
| NA-01 | Traffic-sign recognition, other road signs, offset settings (`TRAFFIC_SIGN_RECOGNITION_ALERT`, `OTHER_ROAD_SIGH_INFO`, `TSI_SETTING_OFFSET_OPTION`, `TSI_LIMIT_OFFSET_ABSOLUTE_VALUE`) | `0x200B0200`, `0x28061000`, `0x28083800`, `0x28083F00` | `getFunctionValue` | 255 | Never changed | measured | our captures 2 Nov, 8 Dec 2026 | Spelling "SIGH" is the car's. |
| NA-02 | Speed-limit settings (`BIG_DATA_SPEED_LIMIT`, `AUTO_ALIGN_SPEED_LIMIT`, `SPEED_LIMIT_OFFSET_ABSOLUTE_VALUE`, `SPEED_LIMIT_WARNING_OFFSET_VALUE` and its MAX, MIN, STEP, SWITCH) | `0x28060A00`, `0x28083400`, `0x28084000`, `0x28060500` to `0x28060900` | `getFunctionValue` | `BIG_DATA_SPEED_LIMIT` reads 1 (looks like an on/off switch, perhaps "use map data"); offset value 0, max 210, the rest 255 | Constant | measured | our captures 2 Nov, 8 Dec 2026 | Settings, not readings of the road. |
| NA-03 | Driver-set limiter (`SPEED_LIMITATION`, `SPEED_LIMITATION_MODE`) | `0x20030100`, `0x20030500` | `getFunctionValue` | 255 | Constant | measured | our captures 2 Nov, 8 Dec 2026 | The driver's own speed limiter, not the road limit. |
| NA-04 | Pilot speed-limit warning offsets | `0xA0003003`, `0xA0003002` | `getFunctionValue` | 0, 0 | Constant | measured | our capture 2 Nov 2026 | |
| NA-05 | Navigation map road info (`NAVI_MAP_CURRENT_ROAD_SPEEDINF`, `NAVI_MAP_LINK_ROAD_INFO`, `NAVI_MAP_ELECTRONIC_EYE_INFO` and `_INFO1`, `NAVI_INTERVAL_CAMERA_SYN_INFO`) | `0x50012500`, `0x50012600`, `0x50010600`, `0x50012400`, `0x50010800` | `getFunctionValue` | 255 | Constant, even with guidance live on 8 Dec | measured | our captures 2 Nov, 8 Dec 2026 | `0x50012500` was the best lead by name and is contradicted by the 8 Dec drive. Read with the [limits of our method](apis-and-access-paths.md#limits-of-our-method): values are stored as text and some ids were only polled about every 11 s. |
| NA-06 | ADAS horizon (`HZN_STS`, `HZN_DATA`, `HZN_EDGE`, `HZN_POSN`, `HZN_PROF_SHO`, `HZN_SEG`, `HZN_POSN_LR`) | `0x50011100` to `0x50011700`, `0x50011900` | `getFunctionValue` | 255 | Constant | measured | our captures 2 Nov, 8 Dec 2026 | Probably structured arrays rather than a number; our reader would show bytes only by name. See the [limits of our method](apis-and-access-paths.md#limits-of-our-method) (arrays stored as text, cut at 120 characters). |
| NA-07 | Traffic-sign recognition feature, speed-limit warning | `0x200B0100`, `0x28060100` to `0x28060400` | `isFunctionSupported` | `TRAFFIC_SIGN_RECOGNITION` `0x200B0100`, `SPEED_LIMIT_WARN` `0x28060100`, `_WARNING_MODE` `0x28060200` (a mode constant 671482371), `ACC_WITH_TSR` `0x28060300`, `_WARNING_OFFSET` `0x28060400`: **not supported** | n/a | measured | our captures 2 Nov, 8 Dec 2026 | Only setting rows exist; no "recognised limit" reading exists even by name. The switch `0x200B0100` itself reads 1 in all nine captures of 10 to 21 Dec 2026, so a 1 there does not mean that signs are being read. |
| NA-08 | Other map-linked candidates | `0x20310C00`, `0x20281100`, `0x20280800` | `getFunctionValue` | 255 | Constant | measured | our capture 8 Dec 2026 | `SPD_CAM_FROM_NAV_MAP`, `STRANAGER_MOD_SPD_LIM`, `ROAD_MISC_SGN`. |
| NA-09 | Official sign recognition in Europe and Australia | n/a | n/a | The 7X has a speed-limit display from traffic-sign recognition there; it is not enabled on Singapore cars. It does not need navigation, so it is camera-based | n/a | unverified | owner reports, 1 Nov 2026 | The feature being off may be a regulatory choice (inference). |
| NA-10 | A published limit id | n/a | n/a | None found. dts88 offers a limit button with downloadable data for Singapore, Malaysia and Hong Kong, source of the limit not stated | n/a | community | dts88 pages (https://github.com/dts88/zeekr-shortcut-car), as read on 8 Dec 2026; wiki not read | No version of dts88's app showed a limit as of 2.93.3-beta (1 Nov 2026). |
| NA-11 | Practical workaround | n/a | n/a | Apps can obtain a limit from offline map data and GPS rather than the car | n/a | unverified | our app development notes, 15 Dec 2026 | Reported as working in our app; not a car finding and not measured here. |

## Other things that were absent or refused

| ID | Reading | Hex id | Read with | Values / encoding | Update behaviour | Label | Source | Notes |
|---|---|---|---|---|---|---|---|---|
| NA-20 | Navigation guidance state | `0x50010100` to `0x50013600` | n/a | Not published through ECARX ids | n/a | measured | see NV-10 | The only working route we found is the `DimInteraction` projection events (NV-01). |
| NA-21 | Parking-radar distances | `0x23020100` to `0x23021100` | n/a | 255 | n/a | measured | see AD-12 | |
| NA-22 | Front sensor blocked warning | n/a | n/a | Not exposed | n/a | measured | see AD-14 | |
| NA-23 | Regeneration strength, battery current, torque, power | n/a | n/a | Not found | n/a | measured | see DM-33 | |
| NA-24 | A live battery percentage with certainty | n/a | n/a | Not found | n/a | measured | see CH-21 and CH-22; the battery size in kWh is no longer missing, see CH-26 | |
| NA-25 | `android.car` properties and vendor extension | n/a | n/a | 0 properties listed; permissions refused | n/a | measured | see HU-08 | |
| NA-26 | Map-app broadcast | n/a | n/a | Nothing received | n/a | measured | see NV-03 | |
| NA-27 | System-app inventory | n/a | n/a | Hidden by the container | n/a | measured | see HU-24 | |
| NA-28 | Hazard flasher state | `0x21050F00` | n/a | 255 parked | n/a | unverified | see LT-03 | |
| NA-29 | `ICarInfo` group | n/a | n/a | 18 Oct catalogue shows 0 of 38 ids readable, but that run never reached this group (so not a measured absence) | n/a | unverified | our run of 18 Oct 2026, app 0.2.1 (never reached `ICarInfo`); see [limits of our method](apis-and-access-paths.md#limits-of-our-method) | Groups the 18 Oct run did not reach, so unmeasured: `ICarInfo`, `INotify`, `ISettings`, `IPartInfos`, `IWpc`, `ISatellite`, `IVendorFuncs` all showed 0 supported only because that run stopped before reaching them. |
| NA-30 | Blind-spot lamp through the standard catalogue | n/a | n/a | Not exposed by the ECARX function or sensor catalogues | n/a | measured | see AD-01 | Readable through `setting_zeekr` instead. |
| NA-31 | Camera concurrency | n/a | n/a | No concurrent camera sets; the composite cannot go through one hardware encoder session | n/a | measured | see CM-05, CM-31 | |
| NA-32 | Live remote view from the car | n/a | n/a | No official remote live view on the 7X in the EU, Australia or Singapore as of Oct 2026 | n/a | community | Zeekr EU connected-services page, https://zeekr.eu/connected, and https://thedriven.io/2026/06/02/zeekr-rolls-out-first-ota-update-for-7x-electric-suv-in-australia/ (EU and Australia parts), as read on 17 Oct 2026; the Singapore part has no URL and is unverified | The EU "Zeekr Guard" is a geofence and alarm service only. |
