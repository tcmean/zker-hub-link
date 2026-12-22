# Open questions

Things we do not know yet, with what would settle each. Contributions that answer any of these are very welcome (see the [README](README.md)). All rows are `unverified` by definition.

| ID | Reading | Hex id | Read with | Values / encoding | Update behaviour | Label | Source | Notes |
|---|---|---|---|---|---|---|---|---|
| OQ-01 | Is `0x24120400` the live battery percentage? | `0x24120400` | customize, global zone | Read as 0.1 % battery percentage in an 11 Dec 2026 DC charge and as a "discharge limit" on 8 Dec; values fit both | n/a | unverified | see CH-21 | Settle by logging it beside the car screen's battery percentage over a charge and a drive. |
| OQ-02 | What is `0x20240C00`? | `0x20240C00` | `getFunctionValue` | Whole-number 98 to 100; rose while driving | n/a | unverified | see CH-22 | Log with the car screen's percentage across a discharge. |
| OQ-03 | What is `0xA0008005`? | `0xA0008005` | `getFunctionValue` | Read as the live pack voltage (735 on 17 Dec 2026): 148.5 Ah x 735 = 109147.5 = `getCarInfoFloat(0x00200200)` exactly; no current reading or screen figure yet confirms it as volts | n/a | unverified | see CH-26, DM-34 | The exact product settles the range reading against it; a second source would settle the volts. |
| OQ-04 | Where is the AC charging current limit stored? | n/a | n/a | The car's settings page shows 32 A; no reading equals 32 | n/a | unverified | see CH-25 | Watch all charging ids while the limit is changed; the probe must keep watching while the car's settings page is open (a background watch now allows that). |
| OQ-05 | Does any id carry the road speed limit? | n/a | n/a | None found | n/a | unverified | see NA-01 to NA-08 | Listeners on the sensor and function managers, the `car_signal` route and other zones are untried. |
| OQ-06 | Do listeners deliver data that polling misses? | n/a | n/a | Cityray: about 10 per second; our probe polls and blocks listeners | n/a | unverified | see VE-30 | Record every pushed value with its time on the 7X. |
| OQ-07 | Does the `car_signal` route exist on the 7X? | n/a | `getCarManager("car_signal")` | n/a | n/a | unverified | see AP-09 | List its methods and ids. |
| OQ-08 | What does `getSupportedFunctionZones` return? | n/a | n/a | Empty for 6,052 asks, yet zones 1 and 4 work for doors | n/a | unverified | see VE-16 | Read every zone the car lists, and zones 1 to 4 when the list is empty. |
| OQ-09 | How often does the car refresh speed under hard acceleration? | `0x00100100` | n/a | At most every 38 ms seen; true period not known | n/a | unverified | see DM-03 | A fast read log with a high-rate reference. |
| OQ-10 | Does an indicator pulse appear on any id? | `0x21051100`, `0x21051200` | n/a | Steady 1 seen; the ambient-indicator pair disagrees by 7.8 s | n/a | unverified | see LT-01 to LT-04 | A log at 100 ms or better with a record of what the driver did. |
| OQ-11 | Does the factory 360 view take a camera, and does the 7X publish value 0 (small window)? | `0x2031FE00` | n/a | Not seen | n/a | unverified | see CM-06, CM-20 | Repeat the 360 steps with the availability watch on, and drive below 30 km/h with a turn signal on. |
| OQ-12 | Does App Lab survive a head-unit restart with our app installed? | n/a | n/a | Community reports App Lab vanishing | n/a | unverified | see HU-21 | |
| OQ-13 | Does the head unit stay awake while charging? | n/a | n/a | n/a | n/a | unverified | see CH-28 | Log power state across a charge. |
| OQ-14 | Do the parking-radar distances ever publish? | `0x23020100` to `0x23021100` | n/a | 255 | n/a | unverified | see AD-12 | Stand near an obstacle with the car's parking screen on. |
| OQ-15 | Can an app open sockets and listen inside App Lab? | n/a | n/a | n/a | n/a | unverified | see HU-07, AP-15 | |
| OQ-16 | Do timers keep counting during head-unit sleep? | n/a | n/a | n/a | n/a | unverified | see HU-13 | |
| OQ-17 | Which regeneration setting is active and what is its strength reading? | n/a | n/a | No reading found | n/a | unverified | see DM-33 | Record every supported current, torque, power and regen id at 100 ms or better through lift-offs, light and hard braking, in each regen setting, with photos of the car's regen bar. |
| OQ-18 | What do the 48 readings our name filter skipped contain? | n/a | n/a | Never read (ventilation, driving, saving, lateral and longitudinal acceleration, accumulated discharge capacity) | n/a | unverified | see CL-03 | Match whole words only. |
| OQ-19 | Is the `0x2420A000` series useful? | `0x24209000`, `0x2420A000` | n/a | Above 100, unit unknown | n/a | unverified | see CH-24 | |
| OQ-20 | Do the plug-state codes `...20D`, `...20E`, `...20F`, `...204`, `...205` occur? | `0x24130200` | n/a | Names only | n/a | unverified | see CH-02 | Capture a charge ending in "done", a pause, a fault and a wallbox without power. |
| OQ-21 | What do the door readings show with the boot, the bonnet and the other doors open? | `0x21020100`, `0x4004` | n/a | Boot zone 0; bonnet not read through ECARX | n/a | unverified | see BD-18 to BD-20 | Parked, open and close each one in turn during a raw capture, noting the time. The probe must first add zone `0x10000000`. |
| OQ-22 | Does the rear fog reading go to 1? | `0x21050500` | n/a | 0 | n/a | unverified | see LT-10 | Parked, switch the rear fog light on and off during a capture. |
| OQ-23 | Does anything readable mark Waze or CarPlay guidance? | n/a | n/a | No event for Waze in one test; CarPlay untested | n/a | unverified | see NV-05, NV-06 | Parked, start and stop guidance in each app about 20 s apart, noting the times. |
