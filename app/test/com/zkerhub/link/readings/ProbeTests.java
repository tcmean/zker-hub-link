package com.zkerhub.link.readings;

import com.zkerhub.link.app.CameraTests;
import com.zkerhub.link.app.DriveTests;
import com.zkerhub.link.app.EffectTests;
import com.zkerhub.link.app.HudTests;
import com.zkerhub.link.app.LayoutTests;
import com.zkerhub.link.app.PowerTests;
import com.zkerhub.link.app.SignalTests;
import com.zkerhub.link.app.SignalLookTests;
import android.car.FakeCarHost;
import com.ecarx.fake.FakeEcarx;
import com.ecarx.fake.IConsts;
import com.zeekrlife.fake.FunctionImpl;
import com.zkerhub.link.app.OsmTests;
import io.nayuki.qrcodegen.QrCode;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Plain-JVM tests for the probe's pure-Java parts and its read-only guarantees. No framework: run with
 * {@code java -cp <classes>;<android.jar> com.zkerhub.link.readings.ProbeTests <probe dir>}. Exits 1 on any failure.
 */
public final class ProbeTests {
    private static int passed;
    private static final List<String> failures = new ArrayList<>();
    private static Path probeDir;

    public static void main(String[] args) throws Exception {
        probeDir = Paths.get(args.length > 0 ? args[0] : ".").toAbsolutePath().normalize();
        run("base45 RFC 9285 vectors", ProbeTests::base45Vectors);
        run("base45 round trip and bad input", ProbeTests::base45RoundTrip);
        run("json escaping and numbers", ProbeTests::json);
        run("qr frames round trip, shuffled with repeats", ProbeTests::framesRoundTrip);
        run("qr frames reject tampering and mixed transfers", ProbeTests::framesTamper);
        run("qr frame fits a scannable QR version", ProbeTests::frameQrVersion);
        run("qr 600 frames join shuffled with repeats", ProbeTests::framesLong);
        run("qr frames of two transfer ids are never merged", ProbeTests::framesTwoIds);
        run("qr screen time limit follows frames and speed", ProbeTests::qrHoldTime);
        run("qr same capture keeps the same transfer", ProbeTests::qrMemoReuse);
        run("qr speed is fast 200, medium 330, slow 500 and the hold follows it", ProbeTests::qrSpeeds);
        run("qr density presets, uniform last-frame version, speed slider and compact profile", ProbeTests::qrOptimizations);
        run("clear capture empties the capture and the held transfer", ProbeTests::captureClear);
        run("clear capture frees the read cap so a drive records again", ProbeTests::clearResetsReadCap);
        run("clear capture empties the results board", ProbeTests::boardClear);
        run("qr screen ends on 6 frames-shown passes, speed change keeps them, by fake clock", ProbeTests::qrPassLimit);
        run("clear capture needs a second tap within 5 s and never while a step runs", ProbeTests::clearArm);
        run("capture lines and profiles", ProbeTests::capture);
        run("ecarx reader allows getters only", ProbeTests::allowList);
        run("reflect gate: names, methods, declaring classes, refusals (S45 K2, K11-K17)", ProbeTests::reflectGate);
        run("car sensors: other IDs refused, each failure its own text, no other public member (S57)", ProbeTests::carSensors);
        run("car sensors charging E1: the eight charging ids on the sensor and function paths, the float door for the three floats only, X19 readFloat refuses the neighbours (charge-tracker, T48, X19)", ProbeTests::carSensorsCharging);
        run("car sensors: the nine drive IDs and the eight charging IDs (hud-signals D2 adds the two turn indicators, power-bar D3 the two pedal depths and the power flow), the HUD Dynamic switch through getFunctionValue, the id spelt so the colour rule holds (S129f, refuter 169 A1 A2 I2)", ProbeTests::carSensorsThree);
        run("car sensors: attempts follow reads only, on the backoff, one at a time, no thread left (S60)", ProbeTests::carSensorsOnDemand);
        run("getprop gate: one checked key per process (S45 K20, K21)", ProbeTests::getpropGate);
        run("guided session logs first values and changes", ProbeTests::guided);
        run("charging candidate names", ProbeTests::chargeNames);
        run("guided session reports each change to the screen", ProbeTests::guidedListener);
        run("readable highlights per section", ProbeTests::highlights);
        run("result board groups readings in a fixed order", ProbeTests::board);
        run("signal names and value meanings", ProbeTests::signalMeanings);
        run("camera availability watched during steps, released once", ProbeTests::cameraWatch);
        run("support check and explore step", ProbeTests::supportCheck);
        run("support check: pure stop logic, ceiling boundaries, duplicates", ProbeTests::supportStopLogic);
        run("support check: float read only for 255, -1, null or an error", ProbeTests::supportFloatRule);
        run("explore watches at most 3000, support list not capped", ProbeTests::exploreCap);
        run("AC step: 600 jittering polls stay under the read cap", ProbeTests::acWatchReadBudget);
        run("full capture at the ceiling: size, frames, encode time", ProbeTests::fullCaptureAtCeiling);
        run("text size steps", ProbeTests::textScale);
        run("background watch events: one off per watch, relative to the step", ProbeTests::watchEvents);
        run("source scan: read-only", ProbeTests::sourceScan);
        run("background rules reject a second service or foreground start", ProbeTests::backgroundRules);
        run("manifest: minimal permissions, only the three services", ProbeTests::manifest);
        run("drive step: definition, poll gap, background watch ids", ProbeTests::driveStep);
        run("drive step: navigation and HUD values first, HUD snapshot", ProbeTests::driveNavHudFirst);
        run("drive step: watch set order, cap and first values", ProbeTests::driveWatchSet);
        run("drive step: flood guard, sign reserve, dropped count", ProbeTests::driveFloodGuard);
        run("drive step: polls never overlap; time limit ends a stuck read", ProbeTests::driveTimers);
        run("drive step: every readable value, nav/HUD reserve, Explore still cut", ProbeTests::driveWatchesAll);
        run("drive step: I just did taps (S175 rows 3-8, 11)", ProbeTests::driveTaps);
        run("drive step: poll line, slowest poll, end lines with the cap full", ProbeTests::drivePollLine);
        run("drive step: poll bound to its run, end checked between values", ProbeTests::driveRunBinding);
        run("drive step: tap row wiring in the screen (pins)", ProbeTests::driveTapScreen);
        run("map broadcasts: privacy filter, caps, one unregister", ProbeTests::mapBroadcasts);
        run("map broadcasts: receiver source rules", ProbeTests::receiverRules);
        run("car properties: scan rules and caps", ProbeTests::carProperties);
        run("car properties: allow-list and source rules", ProbeTests::carPropertiesGuards);
        run("unnamed IDs: support queries only, controls, budgets", ProbeTests::unnamedScan);
        run("package inventory: system apps only, caps", ProbeTests::packageInventory);
        run("navigation sweep N-PROBE-1, N-PROBE-2, N-PROBE-5, N-PROBE-6: keys, diff, passes, volatile keys, labels, P rules, step text, read-only sources",
                () -> NavSweepTests.runAll(probeDir));
        run("regen sweep D24, D24a, D24b: name tokens, fixed ids, rounds, round-robin, change-only, caps, time stamps, hidden answers on every background step, finished and late answers, source rules",
                () -> RegenSweepTests.runAll(probeDir));
        run("sign and speed R6, R6a: id list, speed reads and summaries, sign reads and changes, one scheduler, caps, every end, two after-questions, source and screen rules",
                () -> SignSpeedTests.runAll(probeDir));
        run("every value R7, R7a, R7b: id plan, duty cycle and back-off, speed first, support spread, compare rules, snapshot and caps, every end, sign seen, 30,000 ids, source and screen rules",
                () -> EveryValueTests.runAll(probeDir));
        run("raw capture J1 to J21, Z rows: listener gate, raw form, bytes rule, whole-word privacy, duty, budgets, drop order, every end, car_signal, source rules",
                () -> RawCaptureTests.runAll(probeDir));
        run("car readings layout R3: home card grid columns, step page columns, the page itself not scrolling",
                () -> ReadingsLayoutTests.runAll(probeDir));
        run("new sections: highlights and summary size", ProbeTests::newSectionSummaries);
        run("lock rule: no session call inside the watch lock", ProbeTests::lockRule);
        run("late answer: one extra marker, never a second end, never after another step", ProbeTests::lateAnswer);
        run("late answer: race with the time limit, read cap, bad answers", ProbeTests::lateAnswerEdges);
        run("watch length: the exact set, one value per run, deadline by elapsed time", ProbeTests::watchLength);
        run("watch length: service backstop and texts follow the chosen length", ProbeTests::watchLengthTexts);
        run("watch events: capped lines, count on the last one", ProbeTests::watchEventsCap);
        run("screen rules: late controls, picker and limit are wired to the one source", ProbeTests::screenRules);
        run("app rules: the speed-limit package obeys its source rules", ProbeTests::appRules);
        run("app rules: every rule fails on a planted breach", ProbeTests::appRulesNegative);
        run("app rules: the probe never names the app package", ProbeTests::probeIsolation);
        run("class gate: the real classes pass the allowlist", ProbeTests::classGateClean);
        run("class gate: allowlist format", ProbeTests::classGateAllowlistFormat);
        run("class gate: every planted breach fails, clean plants pass", ProbeTests::classGatePlants);
        run("warning engine: S26 rows, refuter-03 items, S27 thresholds, flood, S28 swings",
                com.zkerhub.link.app.EngineTests::all);
        run("offline OSM speed limits", () -> OsmTests.runAll(probeDir));
        run("speed cameras A6: file reader, camera ahead, zone, store and alert engine", () -> CameraTests.runAll(probeDir));
        run("app rules: class-file colour, animation and window-flag checks on the real classes", ProbeTests::appClassRules);
        run("app rules: every class-file check fails on a planted breach", ProbeTests::appClassRulesPlants);
        run("app rules: UI class list and Anim's Theme timings", ProbeTests::uiClassList);
        run("app rules: no keepScreenOn in the resources or the manifest", ProbeTests::resourceRules);
        run("drive frame: effect, controller, chime wave, window flags", () -> DriveTests.runAll(probeDir));
        run("HUD sign: layout, clamp, proportions, shared state, redraws, colours, window", () -> HudTests.runAll(probeDir));
        run("layout page: sign place per HUD mode, Dynamic switch reading, glide, touch, Undo (brief 170, refuter 169 J rows)", () -> LayoutTests.runAll(probeDir));
        run("layout boxes: labels, top-view car, live gear, clamp and touch unchanged (L1)", () -> com.zkerhub.link.app.LayoutBoxTests.runAll(probeDir));
        run("HUD Layout round L8-L10: view and touch, band obstacles, Align all modes, ghosts, L9 defaults", () -> com.zkerhub.link.app.HudLayoutTests.runAll(probeDir));
        run("Layout free move, ring edge, kinds and glide: L11, L11a, L12, D29, D26 fault 4", () -> com.zkerhub.link.app.LayoutFreeTests.runAll(probeDir));
        run("turn-signal arrows on the HUD: feed, places, match switches, drag, Undo, wiring (hud-signals D1 to D6)", () -> SignalTests.runAll(probeDir));
        run("turn-signal looks: edge bands, shapes, sweep, page, demo, Layout drag (hud-edge-glow B1: D4, D4a, D7, D9, D10)", () -> SignalLookTests.runAll(probeDir));
        run("power bar: readings, regeneration codes, smoothing, feed, places, drag, Layout, Settings, wiring (power-bar D3, D4)", () -> PowerTests.runAll(probeDir));
        run("power bar controls: button strip, mini bar, hold nudge, Close, Settings page (power-float-controls C1, C1a, C2, FC1 to FC22)", () -> com.zkerhub.link.app.PowerControlsTests.runAll(probeDir));
        run("power meters: the other nineteen analog meters' plans, Glow while rising, End colour, the keys and the places (power-meters M9)", () -> com.zkerhub.link.app.PowerMetersTests.runAll(probeDir));
        run("power tape meters: the Rail tape, the Tape ladder and the Tape drum, no panel, fade, numerals, bold, Stand out (power-meters M10, M10a, M10b)", () -> com.zkerhub.link.app.PowerTapeTests.runAll(probeDir));
        run("power colour: colour by level through one function in every look, Stand out on the map (power-bar D12, D13)", () -> com.zkerhub.link.app.PowerColourTests.runAll(probeDir));
        run("regen estimate: A Slowing, B Pedal lift, C Blend, D Power, rolling, low-pass, failed speed, history, readout, pins (power-bar D27, D27a, D27b)", () -> com.zkerhub.link.app.RegenEstTests.runAll(probeDir));
        run("power visibility: Visibility sliders, the one lift and R1 to R4 (power-bar D14, D14a)", () -> com.zkerhub.link.app.PowerVisTests.runAll(probeDir));
        run("power opacity: the Opacity sliders, the centre screen's own Look, the Screen page's preview (power-bar D28a, D28b, D30; release-0100 D26 fault 2)", () -> com.zkerhub.link.app.PowerOpacityTests.runAll(probeDir));
        run("power edge looks: bands, cuts around the car, looks, segments, frames, redraws, keys, demo (hud-edge-glow B2, E4-E19)", () -> com.zkerhub.link.app.PowerEdgeTests.runAll(probeDir));
        run("screen check: band geometry, colour order, window params, the switch", com.zkerhub.link.app.ScreenCheckTests::runAll);
        run("warning effects: groups, edge window, geometry, rooms, colours (B-3, K20 to K33)", () -> EffectTests.runAll(probeDir));
        run("settings B-1: stored values, live apply, drag and hide, brand look, car UI numbers",
                () -> com.zkerhub.link.app.SettingsTests.runAll(probeDir));
        run("gear tones G1 to G7: twenty tones, settings, settle, repeat, priorities, the feed's one timer, the page and the home row (refuter-01 T1 to T20)",
                () -> com.zkerhub.link.app.GearToneTests.runAll(probeDir));
        run("chimes B-2: twelve sounds, no click, one track, preview, sound and channel changes (K34 to K41)",
                () -> com.zkerhub.link.app.ChimeTests.runAll(probeDir));
        run("visual B-4: saved looks, cycle hook, Preview, HUD edge room (K44 to K53)",
                () -> com.zkerhub.link.app.LookTests.runAll(probeDir));
        run("HUD preview S144 to S144c: the Preview on the real HUD, the switch, the window side (brief 193, refuter 186 J rows)",
                () -> com.zkerhub.link.app.HudRunTests.runAll(probeDir));
        run("settings screens S83: page order, touch slider, no scroll jump, switches, mockup labels, section reset",
                () -> com.zkerhub.link.app.SettingsScreenTests.runAll(probeDir));
        run("settings fit F4, F4a G1 to G19: the layout rules as pure functions over the width and text size grid",
                () -> com.zkerhub.link.app.FitTests.runAll(probeDir));
        run("notify S173 step 3: the drive notification has Stop, Chime, Exit (ui builder 11)",
                () -> com.zkerhub.link.app.NotifyTests.runAll(probeDir));
        run("rail S93 to S99: collapsible rail, transparent sign part, HUD size 10 to 100, outward glow, sliders",
                () -> com.zkerhub.link.app.RailTests.runAll(probeDir));
        run("UI step 4 S173: nudge bar, hold, detents, bubble, ticks (refuter 07 STEP 4)",
                () -> com.zkerhub.link.app.Step4Tests.runAll(probeDir));
        run("fine-position F1 to F4: the common position control, its hold, targets, stops, Undo and readouts (designer 01 J1 to J23, refuter 01 A1 to A25)",
                () -> com.zkerhub.link.app.PositionTests.runAll(probeDir));
        run("pad-live F11a, F12: HUD cards follow the mode shown and move the HUD live, the screen cards for the sign and the floating bar (brief builder-09 rows P1 to P8)",
                () -> com.zkerhub.link.app.PadLiveTests.runAll(probeDir));
        run("free rail S88, S88a, S136: free drops, the snapping choice, the flat row, the fixed toggle (refuter 172, brief 177)",
                () -> com.zkerhub.link.app.RailFreeTests.runAll(probeDir));
        run("rail off icons S149, S161: HUD, Chime and Visual icons, fade then slash, snooze Z's, the Visual button, shorter buttons",
                () -> com.zkerhub.link.app.RailIconTests.runAll(probeDir));
        run("hidden tab as the sign's flag: edge, geometry inside the window, ring, glow, looks, number box (rail-hidden-tab H1, H1a)",
                () -> com.zkerhub.link.app.TabTests.runAll(probeDir));
        run("quick button: items, panel timer, Undo, snooze, hide everything, stored place (A3c, K54 to K62)",
                () -> com.zkerhub.link.app.QuickTests.runAll(probeDir));
        run("quick hub: tabs, rail tile, panel beside the rail, rail-styled button and rows, power bar and turn signals items (quick-hub Q1 to Q5, rows 1 to 26)",
                () -> com.zkerhub.link.app.QuickHubTests.runAll(probeDir));
        run("corrections A7: edit store, stretch map, search, tap, drive, marks (K66 to K79)",
                () -> com.zkerhub.link.app.CorrectionsTests.runAll(probeDir));
        run("map engine (map redesign B1): stretch edits, untagged lookup, tap and status, rebuild re-matching, memory failure, sizes",
                () -> com.zkerhub.link.app.MapEngineTests.runAll(probeDir));
        run("map page (map redesign B2): Option A layout, auto-pan, background, grey layer, Coverage, budgets, day and night, contrast",
                () -> com.zkerhub.link.app.MapUiTests.runAll(probeDir));
        run("about S119: the Screen line gives px, dpi, px/dp, dp and font scale at 240, 320 and 160 dpi",
                () -> com.zkerhub.link.app.ScreenInfoTests.runAll(probeDir));
        run("DN2 the screen metrics log and the rebuild on a density or font scale change",
                () -> com.zkerhub.link.app.MetricsTests.runAll(probeDir));
        run("driver screen DD2, DD3 (DT1 to DT17): gate, pick, box, fit, fresh reads, one owner, every removal path",
                () -> com.zkerhub.link.app.DriverScreenTests.runAll(probeDir));
        run("DN3 Car readings: the metrics log and the rebuild on a density, font scale or size change, plants", () -> MetricsTests.runAll(probeDir));
        run("one look: the readings look equals the app's Theme, day and night, derived values and units (D1, E1 to E5)", OneLookTests::equalToTheme);
        run("one look: stored key names and theme values are the same on both sides (S152 O11)", OneLookTests::keyNamesPinned);
        run("one look: no colour, size or type face outside the look file (R1 to R4)", () -> OneLookTests.literals(probeDir));
        run("one look: class files hold no colour outside the look file, plants fail (R2)", () -> OneLookTests.classFiles(probeDir));
        run("one look: screens use the look, redraw in place, gate on developer mode, keep the capture out", () -> OneLookTests.screens(probeDir));
        run("S158b: hiding the screen with the watch switch On starts the service at once; Off ends the step", () -> OneLookTests.hidePolicy());
        run("S158d 4: the background watch countdown is 10 s and the confirm wait 5 s", () -> OneLookTests.watchTimes(probeDir));
        run("brief 05: the watch switch starts On on the turn-signal, AC-limit and drive steps (S158a)", () -> OneLookTests.watchDefaults(probeDir));
        run("one look: Car readings is the name, the QR keeps the phone app's menu name (P1, P2)", () -> OneLookTests.names(probeDir));
        run("one look: the theme follows the car, five activities (E9, P4)", () -> OneLookTests.theme(probeDir));
        run("settings structure: five features, stored page keys, Reset sections, hide-until-applicable rows, Now lines (settings-structure SS1 to SS4, refuter-02 rows 1-19)",
                () -> com.zkerhub.link.app.SettingsStructureTests.runAll(probeDir));
        run("settings part B: sizes, own-screen hiding, notes, grids, shares, menu-less features, themes (settings-structure SS5 to SS9, case table B1 to B8)",
                () -> com.zkerhub.link.app.SettingsPartBTests.runAll(probeDir));
        run("UI step 7: hub, feature registry, running-now strip, logo and faint mark (refuter 08 step 7 rows J1-J4, C1-C3)", () -> com.zkerhub.link.app.HubTests.runAll(probeDir));
        run("home D-B (B3): four 376 dp columns, Speed limit over two rows, the chip, the switches, Allow location, reflow (refuter 14 rows H1-H18)", () -> com.zkerhub.link.app.HomeTests.runAll(probeDir));
        run("sprint core (builder-04): the timing model, designer-01 rows 1-20, 25, 27-33, 45, O12, O13, A2-A5, A20, SP12.5",
                () -> com.zkerhub.link.app.SprintCoreTests.runAll(probeDir));
        run("sprint feed (builder-13): the own sampler, Waiting from CarSpeed, the close timer and every stop path, refuter-12 rows F1-F26, O4, O5, O29-O33",
                () -> com.zkerhub.link.app.SprintFeedTests.runAll(probeDir));
        run("sprint layout (builder-16): the overlay's boxes, text fit, size records, place and contrast, refuter-15 rows L1-L21, designer-02 O7, O9-O11, O27, O42",
                () -> com.zkerhub.link.app.SprintLayoutTests.runAll(probeDir));
        run("sprint font (builder-30): the bundled digit face, its width table from the TTF, the fallback, the file copy, refuter-29 rows Z4-Z6, Z10, Z13, designer-04 P1-P7",
                () -> com.zkerhub.link.app.SprintFontTests.runAll(probeDir));
        run("sprint overlay (builder-21): the window, the touch, every end, the Simulated run and the rules, refuter-20 rows V1-V29, designer-02 O1-O3, O6, O8, O12-O41, SP18, SP21",
                () -> com.zkerhub.link.app.SprintOverlayTests.runAll(probeDir));
        run("sprint hud (builder-34): the sweep meter on the HUD, rows H1-H22, H24, Z1-Z3, Z7, Z8, Z10-Z12",
                () -> com.zkerhub.link.app.SprintHudTests.runAll(probeDir));
        run("sprint notice (builder-40): the safety notice, its gate on every real Arm, once per text version, rows Q1-Q21",
                () -> com.zkerhub.link.app.SprintNoticeTests.runAll(probeDir));
        run("settings-tidy A (builder-04): Gear tones rows G1-G9, Sprint as a Settings tab S1-S8, rows Z1-Z12",
                () -> com.zkerhub.link.app.SettingsTidyTests.runAll(probeDir));
        run("release: developer mode taps, What's new first open, changelog", () -> com.zkerhub.link.app.ReleaseTests.runAll(probeDir));
        run("recreate S89a: once per day or night change, state round-trips, the three activities wired",
                () -> com.zkerhub.link.app.RecreateTests.runAll(probeDir));
        run("any-start S180, S186a-c: every screen starts the drive, P ends nothing, the developer switch keeps it through sleep",
                () -> com.zkerhub.link.app.AnyStartTests.runAll(probeDir));
        run("show the sign in P S187, S187a, S187b: the P predicate, the hide, the chime and effects, the HUD and rail wiring, the stored switch (refuter 269, rows P1-P20)",
                () -> com.zkerhub.link.app.ParkTests.runAll(probeDir));
        run("guided setup S135, S150: order, gate, tags, Try a speed, chime test, Undo all, wiring (refuter 02 J rows)",
                () -> com.zkerhub.link.app.WizardTests.runAll(probeDir));
        run("ui size trial and Settings spacing pass: sizes, pitch, header fit, gutters, one recreate, true-size previews, wiring pins (ui-audit U21, refuter 21 rows 1-33, designer 20 rows 1-22)",
                () -> com.zkerhub.link.app.UiSizeTests.runAll(probeDir));
        run("slider default mark (ui-audit U23): value-to-x place, every slider carries its default, drawn under the thumb, dependent defaults follow",
                () -> com.zkerhub.link.app.SliderDefaultTests.runAll(probeDir));
        run("sign rest SF1, SF3, NL1, NL3: fade when not over or the same, hide when no limit, full for every warning, the keys and the wiring (designer-01 F and L rows, refuter-02 rows 1-16, 21-23, 25)",
                () -> com.zkerhub.link.app.SignRestTests.runAll(probeDir));
        run("sign rows SF4: the fade and no-limit rows of Speed limit > Sign and > HUD, their rule, the tile sample, the hold of the pages that adjust the sign (refuter-02 rows 22-24)",
                () -> com.zkerhub.link.app.SignRowsTests.runAll(probeDir));
        run("sign roll SR1-SR7: the number rolls when the limit changes, styles A and B, the gate, the clock, the tab plan, the setting and its Preview (designer-03 section 5, refuter-04 rows 7-20, refuter-02 rows 1-4, 14, 17-21)",
                () -> com.zkerhub.link.app.SignRollTests.runAll(probeDir));
        run("charge tracker E2: ChargeRules, ChargeMath, ChargeLog on a fake clock and scripted reads (designer-02 T2-T33, T43, T47; refuter-03 X3, X5-X14, X18)",
                () -> com.zkerhub.link.app.ChargeTests.runAll(probeDir));
        run("charge tracker E4: the plot's scaling, the ratio and reason texts, the settings bounds, the typed figures, the About and card lines, the Charging card and tab, the wiring (designer-02 T34-T43, T46; refuter-03 X14-X16; C4, C5, C7)",
                () -> com.zkerhub.link.app.ChargeScreenTests.runAll(probeDir));
        run("trip 2 Trip 2 figures (charging-page 03; refuter 01 attacks 22-28): the ranges, the doors, the reset rule, the age, the store, the sampler",
                () -> com.zkerhub.link.app.ChargeTripTests.runAll(probeDir));
        run("charging page 10: what the This charge page shows, time left, glide and digit clock, pill, minute step, typed text, the fit at 849 dp (refuter 01 attacks 17, 20, 25, 29, 32-42, 46, 48, 49; T1-T18, T29-T31)",
                () -> com.zkerhub.link.app.ChargePageTests.runAll(probeDir));
        run("charging page 36: the Layout page's taller Moves buttons and Reset area in the Position title row, the quick button's double tap, the Undo bar's one-row room (briefs 36, 39; CP44, CP48)",
                () -> com.zkerhub.link.app.LayoutFitTests.runAll(probeDir));
        run("charging page 33: the chart opens with two curves, the peak mark and its chip, the touch rule for the line (brief 33; CP42)",
                () -> com.zkerhub.link.app.ChargeChartTests.runAll(probeDir));
        run("charging page 20: History by month, the archive list, the Charges kept setting, the two loss rows (brief 20; T19-T28, T31, CP7, CP8, CP31)",
                () -> com.zkerhub.link.app.ChargeHistoryTests.runAll(probeDir));
        run("charging page 22: the battery size from the car, every charge worked out with the size in use, the texts that say how it was reached (briefs 22 to 25; CP32 to CP36)",
                () -> com.zkerhub.link.app.ChargeSizeTests.runAll(probeDir));
        run("trip 2 probe (charging-page 03; refuter 01 attacks 24, 25, F1, F2): the four ids on a car with no blind-spot id, the doors, 790 properties through the caps and the time limit",
                () -> TripReadTests.runAll(probeDir));
        run("overlimit blink K1-K34, A1-A16: the HUD double blink's schedule, the chime lock, the floor, the levels, the Preview, the setting and its wiring (designer-01 K rows, refuter-02 A rows)",
                () -> com.zkerhub.link.app.DoubleBlinkTests.runAll(probeDir));
        run("offline multi-region maps & in-app GitHub APK updater: sparse MapGeometry, MiniJson, PackMeta, RegionSelector, PackStore, GitHubClient, AppUpdater, ApkFileProvider",
                () -> com.zkerhub.link.app.OfflineMapsAndUpdaterTests.runAll(probeDir));
        run("owner list 1207 a-h: the d / e badge, the double blink speed, the joined tab line, the card gear, the HUD / Screen switch, the turn signal defaults, the chevron march, the limit change preview (designer-01 Q rows, refuter-02 W rows)",
                () -> com.zkerhub.link.app.OwnerListTests.runAll(probeDir));
        run("home cards HC1-HC16, A1-A20: the Charging card's places, the pills' states, big or small, the chart, the figures, the Sign page's group",
                () -> com.zkerhub.link.app.HomeCardsTests.runAll(probeDir));
        run("setting_zeekr BSM reader: ReflectGate allows setting_zeekr only alongside property, SettingZeekr reads LCMA areas 0x1/0x4 through CarSensors",
                ProbeTests::settingZeekrBsm);
        run("HUD blind-spot alert (hud-bsm): LCMA decoding, steady pulse vs fast blink, hazard exclusion, geometry, feed lifecycle, settings and wiring",
                () -> com.zkerhub.link.app.HudBsmTests.runAll(probeDir));
        run("about credits (release): every NOTICE source is on the About page, the short credits name OSM and the datasets, Licence, Safety and Not affiliated cards",
                () -> com.zkerhub.link.app.AboutCreditsTests.runAll(probeDir));
        run("1.1.1: the test builds switch, the bundled map's parts, the edit list states, credits and version (release-1-1-1 brief 03)",
                () -> com.zkerhub.link.app.Update111Tests.runAll(probeDir));
        run("1.1.3: speed limits above 150 km/h, from the map file to the sign (release-1-1-3 brief 01)",
                com.zkerhub.link.app.LimitCapTests::runAll);
        run("1.1.2: Gear tones and the Display pages at full width, the gear tabs, the Layout page's arrangement, one changelog entry (release-1-1-1 briefs 49, 51, 52)",
                () -> com.zkerhub.link.app.DisplayWideTests.runAll(probeDir));
        run("build 1010102: a map without speed cameras, words without regions, the Disable guard, the same camera file again (release-1-1-1 brief 44)",
                () -> com.zkerhub.link.app.NoCamerasTests.runAll(probeDir));
        run("superseded downloads: a broken or older Singapore or Peninsular Malaysia pack is not used over the bundled map (release-1-1-1 brief 13)",
                () -> com.zkerhub.link.app.SupersededTests.runAll(probeDir));
        run("emulator finds: edit texts whole, repaint on return, one number format, no repeated region name (release-1-1-1 brief 15)",
                () -> com.zkerhub.link.app.Emulator15Tests.runAll(probeDir));
        run("the Undo bar of Map and corrections stays away once its time is over (R52, release-1-1-1 brief 20)",
                () -> com.zkerhub.link.app.UndoShowTests.runAll(probeDir));
        run("no map is read or waited for on the main thread (R61, release-1-1-1 brief 31)",
                () -> com.zkerhub.link.app.MapOffMainTests.runAll(probeDir));
        run("the loading text of Map and corrections and the build count (R62 to R64, release-1-1-1 briefs 33, 34)",
                () -> com.zkerhub.link.app.LoadingBuildTests.runAll(probeDir));
        run("review of the map reading: listeners, a switched-off map, memory, the source line, the stored choice (R66, release-1-1-1 brief 36)",
                () -> com.zkerhub.link.app.Rework36Tests.runAll(probeDir));
        run("the Maps page's layout (R67, R68, release-1-1-1 brief 38)",
                () -> com.zkerhub.link.app.Maps38Tests.runAll(probeDir));
        run("the last fixes of 1010101 (R70, release-1-1-1 brief 41)",
                () -> com.zkerhub.link.app.Last41Tests.runAll(probeDir));
        System.out.println();
        System.out.println(passed + " passed, " + failures.size() + " failed");
        for (String f : failures) {
            System.out.println("FAIL " + f);
        }
        System.exit(failures.isEmpty() ? 0 : 1);
    }

    interface Body {
        void run() throws Exception;
    }

    private static void run(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("ok   " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL " + name + ": " + t);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void eq(Object expected, Object actual) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError("expected <" + expected + "> but was <" + actual + ">");
        }
    }

    /* ------------------------------------------------------------------ */

    static void base45Vectors() {
        eq("BB8", Base45.encode("AB".getBytes(StandardCharsets.UTF_8)));
        eq("%69 VD92EX0", Base45.encode("Hello!!".getBytes(StandardCharsets.UTF_8)));
        eq("UJCLQE7W581", Base45.encode("base-45".getBytes(StandardCharsets.UTF_8)));
        eq("ietf!", new String(Base45.decode("QED8WEX0"), StandardCharsets.UTF_8));
    }

    static void base45RoundTrip() {
        Random r = new Random(7);
        for (int n = 0; n < 200; n++) {
            byte[] b = new byte[r.nextInt(300)];
            r.nextBytes(b);
            check(Arrays.equals(b, Base45.decode(Base45.encode(b))), "round trip length " + b.length);
        }
        for (String bad : new String[] {"GGW", "a", "ZZZZ", "abc"}) {
            boolean threw = false;
            try {
                Base45.decode(bad);
            } catch (IllegalArgumentException e) {
                threw = true;
            }
            check(threw, "decode should refuse " + bad);
        }
    }

    static void json() {
        eq("{\"a\":\"x\\\"y\\n\",\"n\":3,\"d\":1.5,\"nan\":\"NaN\",\"z\":null,\"l\":[true,2]}",
                Json.obj().put("a", "x\"y\n").put("n", 3).put("d", 1.5).put("nan", Double.NaN).put("z", null)
                        .put("l", Json.arrOf(true, 2.0)).toString());
        eq("\"\\u0001\"", Json.stringify("\u0001"));
    }

    private static String sampleText(int lines) {
        Random r = new Random(11);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < lines; i++) {
            sb.append("{\"type\":\"read\",\"at\":").append(1760000000000L + i * 500)
                    .append(",\"endpoint\":\"ecarx:function:0x24").append(Integer.toHexString(r.nextInt(0xFFFFFF)))
                    .append("\",\"after\":\"").append(r.nextInt(1000)).append("\"}\n");
        }
        return sb.toString();
    }

    static void framesRoundTrip() {
        String text = sampleText(1500);
        List<String> frames = QrFrames.encode(text, "AB12", QrFrames.DEFAULT_CHUNK_CHARS);
        check(frames.size() > 3, "want several frames, got " + frames.size());
        Pattern alnum = Pattern.compile("[0-9A-Z $%*+\\-./:]+");
        for (String f : frames) {
            check(alnum.matcher(f).matches(), "frame must stay in the QR alphanumeric set");
        }
        List<String> stream = new ArrayList<>(frames);
        stream.addAll(frames.subList(0, 3));
        Collections.shuffle(stream, new Random(3));
        QrFrames.Assembler a = new QrFrames.Assembler();
        for (String f : stream) {
            a.accept(f);
        }
        check(a.complete(), "assembler complete");
        eq(text, a.text());

        List<String> one = QrFrames.encode("short", "ZZ99", 900);
        eq(1, one.size());
        QrFrames.Assembler b = new QrFrames.Assembler();
        check(b.accept(one.get(0)), "single frame accepted");
        eq("short", b.text());
    }

    static void framesTamper() {
        List<String> frames = QrFrames.encode(sampleText(400), "T001", 300);
        QrFrames.Assembler a = new QrFrames.Assembler();
        for (int i = 0; i < frames.size(); i++) {
            String f = frames.get(i);
            if (i == 1) {
                // flip one Base45 character in the payload
                char c = f.charAt(f.length() - 1);
                f = f.substring(0, f.length() - 1) + (c == '0' ? '1' : '0');
            }
            a.accept(f);
        }
        boolean threw = false;
        try {
            a.text();
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        check(threw, "tampered transfer must fail the CRC");

        QrFrames.Assembler b = new QrFrames.Assembler();
        List<String> other = QrFrames.encode(sampleText(50), "T002", 300);
        b.accept(frames.get(0));
        b.accept(other.get(0));
        eq("T002".length(), 4);
        check(b.received() == 1 && b.total() == other.size(), "a new transfer id resets the assembler");
        check(!b.accept("hello"), "non-ZKP1 text is ignored");
        check(!b.accept("ZKP1:T002:0:1:00000000:AA"), "index 0 is refused");
    }

    static void framesLong() {
        String text = sampleText(60000);
        List<String> frames = QrFrames.encode(text, "LG01", QrFrames.DEFAULT_CHUNK_CHARS);
        check(frames.size() >= 600, "want 600 frames or more, got " + frames.size());
        frames = frames.subList(0, frames.size());
        List<String> stream = new ArrayList<>(frames);
        stream.addAll(frames.subList(0, 40));
        stream.addAll(frames.subList(frames.size() - 40, frames.size()));
        Collections.shuffle(stream, new Random(5));
        QrFrames.Assembler a = new QrFrames.Assembler();
        for (String f : stream) {
            a.accept(f);
        }
        check(a.complete(), "assembler complete over " + frames.size() + " frames");
        eq(text, a.text());
    }

    static void framesTwoIds() {
        String textA = sampleText(5000);
        String textB = sampleText(5001);
        List<String> a = QrFrames.encode(textA, "IDAA", 300);
        List<String> b = QrFrames.encode(textB, "IDBB", 300);
        List<String> mixed = new ArrayList<>();
        for (int i = 0; i < Math.min(a.size(), b.size()); i++) {
            mixed.add(a.get(i));
            mixed.add(b.get(i));
        }
        QrFrames.Assembler m = new QrFrames.Assembler();
        for (String f : mixed) {
            m.accept(f);
        }
        check(!m.complete(), "alternating frames of two ids must never complete");
        QrFrames.Assembler one = new QrFrames.Assembler();
        for (String f : a) {
            one.accept(f);
        }
        eq(textA, one.text());
        for (String f : b) {
            one.accept(f);
        }
        eq(textB, one.text());
    }

    static void qrHoldTime() {
        long min = 3 * 60_000;
        long max = 30 * 60_000;
        eq(min, QrFrames.holdMs(10, 200, min, max));
        eq(12 * 60_000L, QrFrames.holdMs(600, 200, min, max));
        eq(max, QrFrames.holdMs(600, 500, min, max));
        eq(max, QrFrames.holdMs(100000, 200, min, max));
        check(QrFrames.holdMs(1, 1, min, max) >= min, "never less than the minimum");
    }

    static void qrMemoReuse() {
        final String[] body = {"one"};
        QrFrames.TextSource src = new QrFrames.TextSource() {
            @Override
            public String text(long now) {
                return body[0] + "@" + (now - now);
            }
        };
        QrFrames.Memo memo = new QrFrames.Memo();
        check(memo.prepare("full", src, 1000, "AAAA", 300), "first show builds");
        String text = memo.text();
        List<String> frames = memo.frames();
        eq("AAAA", memo.id());
        check(!memo.prepare("full", src, 5000, "BBBB", 300), "same capture, same profile reuses");
        eq("AAAA", memo.id());
        check(text == memo.text() && frames == memo.frames(), "reuse keeps the same text and frames");
        check(memo.prepare("summary", src, 6000, "CCCC", 300), "other profile builds");
        eq("CCCC", memo.id());
        check(!memo.prepare("summary", src, 7000, "DDDD", 300), "summary again reuses");
        body[0] = "two";
        check(memo.prepare("summary", src, 8000, "EEEE", 300), "changed capture builds with a new id");
        eq("EEEE", memo.id());
        check(!memo.text().equals(text), "new text");
        // the first profile was replaced: showing it now builds again
        check(memo.prepare("full", src, 9000, "FFFF", 300), "back to the first profile builds");
        eq("FFFF", memo.id());
    }

    static void qrSpeeds() {
        eq(3, QrFrames.SPEED_MS.length);
        eq(200L, QrFrames.SPEED_MS[0]);
        eq(330L, QrFrames.SPEED_MS[1]);
        eq(500L, QrFrames.SPEED_MS[2]);
        eq("Fast", QrFrames.SPEED_NAME[0]);
        eq("Medium", QrFrames.SPEED_NAME[1]);
        eq("Slow", QrFrames.SPEED_NAME[2]);
        long min = 3 * 60_000;
        long max = 30 * 60_000;
        eq(6L * 600 * 330, QrFrames.holdMs(600, QrFrames.SPEED_MS[1], min, max));
        eq(max, QrFrames.holdMs(600, QrFrames.SPEED_MS[2], min, max));
    }

    static void captureClear() {
        Capture c = new Capture(1000, "0.1.0");
        c.section(1100, "platform", 12, "ok", Json.obj().put("displayId", "zeekr"), null);
        c.marker(1200, "s", 0, "i", null, null);
        c.read(1300, "e", "s", null, "1", "2");
        c.section(1400, "gl", 3, "error", Json.obj().put("error", "x"), null);
        check(c.toJsonLines(Capture.Profile.FULL, 2000).contains("\"platform\""), "has the section");
        c.clear(5000);
        eq(0, c.sectionCount());
        String after = c.toJsonLines(Capture.Profile.FULL, 6000);
        check(!after.contains("platform") && !after.contains("\"type\":\"read\"") && !after.contains("\"type\":\"marker\""), "nothing left: " + after);
        check(after.contains("\"reads\":0") && after.contains("\"markers\":0") && after.contains("\"errors\":0"), "counters reset: " + after);

        final Capture cap = c;
        QrFrames.TextSource src = new QrFrames.TextSource() {
            @Override
            public String text(long now) {
                return cap.toJsonLines(Capture.Profile.FULL, now);
            }
        };
        QrFrames.Memo memo = new QrFrames.Memo();
        memo.prepare("full", src, 7000, "AAAA", 300);
        check(!memo.prepare("full", src, 7500, "BBBB", 300), "unchanged keeps the id");
        memo.clear();
        check(memo.text() == null && memo.frames() == null && memo.id() == null, "the held transfer is gone");
        check(memo.prepare("full", src, 8000, "CCCC", 300), "after a clear the same send builds anew");
        eq("CCCC", memo.id());
    }

    static void boardClear() {
        ResultBoard b = new ResultBoard();
        b.finished("platform", "Car system", true, 182, Arrays.asList("Firmware: x"));
        b.step("gear", "Gear", "Yes", 4);
        b.note("n");
        b.status("Done.");
        b.clear();
        check(b.groups().isEmpty(), "no groups after a clear");
        check(!b.status().equals("Done."), "status back to the start: " + b.status());
        b.step("gear", "Gear", "Yes", 1);
        eq(Arrays.asList("Gear: Yes · 1 change"), b.groups().get(0).lines);
    }

    static void clearResetsReadCap() {
        Capture c = new Capture(0, "t");
        final long[] now = {1000};
        final int[] round = {0};
        GuidedSession g = new GuidedSession(c, () -> now[0]);
        List<GuidedSession.Watch> w = new ArrayList<>();
        for (int i = 0; i < 200; i++) {
            w.add(new GuidedSession.Watch("ecarx:function:" + VehicleSignals.hex(0x20001000 + i),
                    () -> new EcarxReader.Reading("r" + round[0], null, 0), true, false));
        }
        int drive = -1;
        for (int i = 0; i < GuidedSession.STEPS.size(); i++) {
            if (GuidedSession.STEPS.get(i).drive) {
                drive = i;
            }
        }
        g.start(drive, Collections.<GuidedSession.Watch>emptyList(), null);
        for (round[0] = 0; round[0] < 40; round[0]++) {
            now[0] += 1000;
            g.poll("drive", w);
        }
        eq(GuidedSession.MAX_READS, g.totalReads());
        g.stop("Skipped");
        c.clear(now[0]);
        check(g.resetReads(), "reset allowed with no step running");
        eq(0, g.totalReads());
        g.start(drive, Collections.<GuidedSession.Watch>emptyList(), null);
        for (round[0] = 100; round[0] < 104; round[0]++) {
            now[0] += 1000;
            g.poll("drive", w);
        }
        String text = c.toJsonLines(Capture.Profile.FULL, now[0]);
        check(text.contains("ecarx:function:" + VehicleSignals.hex(0x20001000)), "the second drive recorded change lines");
        check(g.totalReads() > 0, "reads counted again: " + g.totalReads());
        check(!g.resetReads(), "no reset while a step runs");
        g.stop("Skipped");
    }

    static void qrPassLimit() {
        long min = QrFrames.MIN_MS;
        long max = QrFrames.MAX_MS;
        eq(3 * 60_000L, min);
        eq(30 * 60_000L, max);
        eq(1, QrFrames.pass(1, 600));
        eq(1, QrFrames.pass(600, 600));
        eq(2, QrFrames.pass(601, 600));
        // 600 frames at Slow: 6 passes are 30 min of 500 ms frames; the cap ends it there
        long t = 0;
        int shown = 1;
        while (!QrFrames.done(shown, 600, t, min, max)) {
            t += QrFrames.SPEED_MS[2];
            shown++;
        }
        check(Math.abs(t - max) < 1000, "slow 600 frames ends at 30 min: " + t);
        // 1000 frames at Slow would need 50 min: the 30 min cap ends it
        t = 0;
        shown = 1;
        while (!QrFrames.done(shown, 1000, t, min, max)) {
            t += QrFrames.SPEED_MS[2];
            shown++;
        }
        check(t > max && t < max + 1000 && shown < 6000, "1000 frames at slow end at the 30 min cap: " + t);
        // Fast: 6 passes of 600 frames = 3600 frames = 12 min
        t = 0;
        shown = 1;
        while (!QrFrames.done(shown, 600, t, min, max)) {
            t += QrFrames.SPEED_MS[0];
            shown++;
        }
        eq(3600, shown);
        check(t >= 11 * 60_000L && t <= 13 * 60_000L, "fast 600 frames ends near 12 min: " + t);
        // a small transfer is held at least the 3 min minimum
        t = 0;
        shown = 1;
        while (!QrFrames.done(shown, 5, t, min, max)) {
            t += QrFrames.SPEED_MS[0];
            shown++;
        }
        check(t >= min && t < min + 1000, "5 frames stay the 3 min minimum: " + t);
        // speed change keeps the passes: 4 fast passes, then slow; only the remaining 2 passes take slow time
        t = 0;
        shown = 1;
        while (shown < 4 * 600) {
            t += QrFrames.SPEED_MS[0];
            shown++;
        }
        long afterFast = t;
        check(!QrFrames.done(shown, 600, t, min, max), "4 passes shown is not the end");
        while (!QrFrames.done(shown, 600, t, min, max)) {
            t += QrFrames.SPEED_MS[2];
            shown++;
        }
        eq(6 * 600, shown);
        eq(afterFast + 2L * 600 * QrFrames.SPEED_MS[2], t);
    }

    static void clearArm() {
        Capture.ClearArm arm = new Capture.ClearArm();
        eq(Capture.ClearArm.Result.REFUSED, arm.tap(1000, true));
        eq(Capture.ClearArm.Result.ARMED, arm.tap(2000, false));
        check(arm.armed(2000), "armed");
        check(arm.armed(6999), "still armed inside 5 s");
        check(!arm.armed(7001), "not armed after 5 s");
        eq(Capture.ClearArm.Result.CLEARED, arm.tap(7000, false));
        eq(Capture.ClearArm.Result.ARMED, arm.tap(8000, false));
        eq(Capture.ClearArm.Result.ARMED, arm.tap(13001, false));
        eq(Capture.ClearArm.Result.REFUSED, arm.tap(14000, true));
        check(!arm.armed(14000), "a refused tap disarms");
        eq(Capture.ClearArm.Result.ARMED, arm.tap(15000, false));
        eq(Capture.ClearArm.Result.CLEARED, arm.tap(15001, false));
        eq(Capture.ClearArm.Result.ARMED, arm.tap(15002, false));
    }

    static void frameQrVersion() {
        String text = sampleText(3000);
        List<String> frames = QrFrames.encode(text, "QV01", QrFrames.DEFAULT_CHUNK_CHARS);
        QrCode qr = QrCode.encodeText(frames.get(0), QrCode.Ecc.MEDIUM);
        System.out.println("     full frame of " + frames.get(0).length() + " chars -> QR version " + qr.version
                + " (" + qr.size + " modules), ECC " + qr.errorCorrectionLevel);
        check(qr.version <= 20, "frame needs QR version " + qr.version + ", too dense for a phone camera at 5 fps");
    }

    static void qrOptimizations() {
        // 1. Default density is the densest preset (Max v32, ECC L) and all 4 presets fit cleanly
        eq(0, QrFrames.DEFAULT_DENSITY);
        eq(2780, QrFrames.chunksForDensity(QrFrames.DEFAULT_DENSITY));
        eq(QrCode.Ecc.LOW, QrFrames.eccForDensity(0));
        eq(QrCode.Ecc.MEDIUM, QrFrames.eccForDensity(3));
        String big = sampleText(18_000);
        List<String> denseFrames = QrFrames.encode(big, "DN01", QrFrames.chunksForDensity(0));
        List<String> stdFrames = QrFrames.encode(big, "ST01", QrFrames.chunksForDensity(3));
        check(denseFrames.size() < stdFrames.size(), "Max density uses fewer frames: " + denseFrames.size() + " vs " + stdFrames.size());
        // 2. QrFrames.render locks every frame (including the shorter last frame) to one uniform QR version
        List<QrCode> rendered = QrFrames.render(denseFrames, QrFrames.eccForDensity(0));
        eq(denseFrames.size(), rendered.size());
        int v0 = rendered.get(0).version;
        check(v0 <= 32, "Max preset fits within QR version 32: v" + v0);
        for (int i = 1; i < rendered.size(); i++) {
            eq(v0, rendered.get(i).version);
        }
        // Round-trip through ZKP1 Assembler unchanged (zero phone scanner changes)
        QrFrames.Assembler asm = new QrFrames.Assembler();
        for (String f : denseFrames) {
            asm.accept(f);
        }
        check(asm.complete(), "dense ZKP1 transfer completes");
        eq(big, asm.text());
        // 3. UI speed presets (Fastest < Fast < Medium < Slow < Slowest) + slider range & stepFrame
        eq(5, QrFrames.UI_SPEED_MS.length);
        eq(100L, QrFrames.UI_SPEED_MS[0]);
        eq(200L, QrFrames.UI_SPEED_MS[1]);
        eq(280L, QrFrames.UI_SPEED_MS[2]);
        eq(500L, QrFrames.UI_SPEED_MS[3]);
        eq(800L, QrFrames.UI_SPEED_MS[4]);
        eq("Fastest", QrFrames.UI_SPEED_NAME[0]);
        eq("Slowest", QrFrames.UI_SPEED_NAME[4]);
        eq(80L, QrFrames.clampSpeedMs(10));
        eq(1000L, QrFrames.clampSpeedMs(5000));
        eq(0, QrFrames.nearestSliderIndex(80));
        eq(QrFrames.SLIDER_MS.length - 1, QrFrames.nearestSliderIndex(1000));
        eq(9, QrFrames.stepFrame(0, -1, 10));
        eq(0, QrFrames.stepFrame(9, 1, 10));
        // 4. Compact profile drops dead sentinels & static catalogue constants, preserves live changes/zeekr/dim/dimAndCar and densely remaps keys
        Capture cap = new Capture(1000, "0.20.10");
        cap.section(1100, "catalogue", 10, "ok", Json.obj().put("constantCount", 5000),
                Json.obj().put("constants", Json.obj().put("IFake", Json.obj().put("A", "0x1")))
                        .put("dimAndCar", Json.obj().put("extraCarManagers", "ok"))
                        .put("systemHmiClasses", Json.arrOf("com.zeekr.Hmi")));
        cap.section(1200, "supported", 10, "ok", Json.obj().put("supported", 100), Json.obj().put("bigList", Json.arrOf(1, 2, 3)));
        cap.read(1300, RawCapture.KEYS, RawCapture.STEP_ID, 0L, null,
                "{\"from\":0,\"keys\":[\"ecarx:function:0x00000001\",\"ecarx:function:0x00000002\",\"zeekr:0x0000F128@0x1\",\"dim:root.getShowPresentationOption\"]}");
        cap.read(1301, RawCapture.DISCOVERY, RawCapture.STEP_ID, 1L, null, "{\"kind\":\"zones\",\"rows\":[[0,\"0x1\"]]}");
        cap.read(1302, RawCapture.SNAP, RawCapture.STEP_ID, 2L, null,
                "[[0,\"i:255\"],[1,\"i:42\"],[2,\"i:0\"],[3,\"i:1\"]]");
        cap.read(1303, RawCapture.BATCH, RawCapture.STEP_ID, 3L, null,
                "{\"at\":1303,\"kmh\":\"50.00\",\"r\":[[0,2,\"i:1\"],[10,3,\"i:2\",\"p\"]]}");
        String compact = cap.toJsonLines(Capture.Profile.COMPACT, 2000);
        check(compact.contains("\"profile\":\"compact\""), "session profile is compact");
        check(compact.contains("dimAndCar") && compact.contains("systemHmiClasses"), "compact keeps catalogue dimAndCar and systemHmiClasses");
        check(!compact.contains("IFake"), "compact drops static catalogue.constants");
        check(!compact.contains("bigList"), "compact drops supported.detail");
        check(!compact.contains(RawCapture.DISCOVERY), "compact drops rawDiscovery");
        check(!compact.contains("ecarx:function:0x00000001"), "compact drops dead i:255 sentinel key");
        check(compact.contains("ecarx:function:0x00000002"), "compact keeps live non-sentinel i:42 key");
        check(compact.contains("zeekr:0x0000F128@0x1") && compact.contains("dim:root.getShowPresentationOption"), "compact keeps zeekr and dim keys");
        // Verify remapped batch indices: old 1->0, 2->1, 3->2
        check(compact.contains("[0,1,\\\"i:1\\\"]") && compact.contains("[10,2,\\\"i:2\\\",\\\"p\\\"]"),
                "compact densely remaps batch key indices: " + compact);
    }

    static void capture() {
        Capture c = new Capture(1000, "0.1.0");
        c.section(1100, "platform", 12, "ok", Json.obj().put("displayId", "zeekr"), Json.obj().put("props", Json.obj()));
        c.section(1200, "gl", 3, "error", Json.obj().put("error", "x"), null);
        c.section(1300, "platform", 10, "ok", Json.obj().put("displayId", "zeekr2"), null);
        c.marker(1400, "gear", 0, "Shift", null, "started");
        c.read(1500, "ecarx:sensorEvent:0x00200200", "gear", 100L, null, "2097712");
        String summary = c.toJsonLines(Capture.Profile.SUMMARY, 2000);
        String[] lines = summary.split("\n");
        eq(6, lines.length);
        check(lines[0].startsWith("{\"type\":\"session\",\"v\":1,") && lines[0].contains("\"protocol\":\"car-probe-v1\""), lines[0]);
        check(lines[1].contains("\"section\":\"gl\""), "replaced section moves to the end: " + lines[1]);
        check(lines[2].contains("zeekr2") && !lines[2].contains("detail"), lines[2]);
        check(lines[4].contains("\"changes\":[{\"path\":\"value\",\"before\":null,\"after\":\"2097712\"}]"), lines[4]);
        check(lines[5].startsWith("{\"type\":\"end\"") && lines[5].contains("\"reads\":1") && lines[5].contains("\"markers\":1"), lines[5]);
        String full = new Capture(1, "v").toJsonLines(Capture.Profile.FULL, 2);
        check(full.contains("\"profile\":\"full\""), full);
        Capture d = new Capture(1, "v");
        d.section(2, "platform", 1, "ok", Json.obj(), Json.obj().put("props", 1));
        check(d.toJsonLines(Capture.Profile.FULL, 3).contains("\"detail\":{\"props\":1}"), "full keeps detail");
    }

    public static Object setFunctionValue(int id, int value) {
        throw new AssertionError("must never be reached");
    }

    public static Object getFunctionValue(int id) {
        return id + 1;
    }

    static void allowList() throws Exception {
        for (String m : EcarxReader.ALLOWED) {
            check(EcarxReader.isAllowed(m), m);
            check(m.startsWith("get") || m.startsWith("is") || m.equals("create"), "allow-list holds getters only: " + m);
        }
        for (String m : new String[] {"setFunctionValue", "setCustomizeFunctionValue", "registerFunctionValueWatcher",
                "requestCarPower", "invoke", "", null}) {
            check(!EcarxReader.isAllowed(m), "must refuse " + m);
        }
        ReflectGate.Call set = ReflectGate.get(FakeEcarx.class, "setFunctionValue", int.class, int.class);
        boolean threw = false;
        try {
            EcarxReader.call(null, set, 1, 2);
        } catch (SecurityException e) {
            threw = true;
        }
        check(threw, "call() must refuse a setter");
        eq(6, EcarxReader.call(null, ReflectGate.get(FakeEcarx.class, "getFunctionValue", int.class), 5));
        EcarxReader r = new EcarxReader();
        check(!r.connect(new Object()).equals("connected"), "no ECARX classes on the JVM");
        check(!r.function(1).ok(), "reads fail cleanly when not connected");
    }

    private static void refused(String what, Body body) throws Exception {
        try {
            body.run();
        } catch (SecurityException e) {
            return;
        }
        throw new AssertionError(what + " must be refused with a SecurityException");
    }

    /** DECISIONS S45, attacks K2 and K11-K17, and the "must keep working" list for ReflectGate. */
    static void reflectGate() throws Exception {
        // K2, K12, K17: a refused name throws; it is never "not found" and never false
        for (String bad : new String[] {"java.net.Socket", "java.net.InetAddress", "android.carx.Y", "[Ljava.net.Socket;", "java.lang.ProcessBuilder",
                "java.lang.Runtime", "android.system.Os", "dalvik.system.DexFile", "java.lang.ClassLoader", "android.os.Process",
                "android.car", "com.ecarx", "com.ecarxx.Y", "android.car.Car[", "android.car.A b", "android.car.A;B", "", null}) {
            refused("forName " + bad, () -> ReflectGate.forName(bad));
            refused("load " + bad, () -> ReflectGate.load(bad));
            refused("exists " + bad, () -> ReflectGate.exists(bad));
        }
        eq(false, ReflectGate.nameAllowed("java.net.Socket"));
        eq(true, ReflectGate.nameAllowed("com.ecarx.xui.adaptapi.car.Car"));
        eq(true, ReflectGate.nameAllowed("android.car.Car"));
        // must keep working: the real names are asked for, and an absent class is "not found" (this JVM has neither)
        for (String absent : new String[] {EcarxReader.CAR_CLASS, CarPropertiesReader.CAR_CLASS, CarPropertiesReader.IDS_CLASS}) {
            boolean notFound = false;
            try {
                ReflectGate.forName(absent);
            } catch (ClassNotFoundException e) {
                notFound = true;
            }
            check(notFound, absent + " is absent here, and says so");
            eq(false, ReflectGate.exists(absent));
        }
        eq(false, ReflectGate.exists(ReflectGate.STUB_SERVICE));
        refused("StubService is for exists only", () -> ReflectGate.forName(ReflectGate.STUB_SERVICE));
        eq(false, Probes.classExists("android.car.Car"));
        refused("a probe exists check on another name", () -> Probes.classExists("java.net.Socket"));
        eq(FakeEcarx.class, ReflectGate.forName("com.ecarx.fake.FakeEcarx"));
        eq(FakeEcarx.class, ReflectGate.load("com.ecarx.fake.FakeEcarx"));

        // K11, K15: a method declared outside android.car and com.ecarx, or by Object, is refused at lookup
        refused("Runtime.exec", () -> ReflectGate.get(Runtime.class, "exec", String.class));
        refused("a connectivity manager method", () -> ReflectGate.find(android.net.ConnectivityManager.class, "getActiveNetwork", 0));
        refused("Object.notify", () -> ReflectGate.get(FakeEcarx.class, "notify"));
        refused("Object.wait", () -> ReflectGate.find(FakeEcarx.class, "wait", 0));
        refused("Object.getClass", () -> ReflectGate.get(FunctionImpl.class, "getClass"));
        refused("Object.hashCode", () -> ReflectGate.get(FunctionImpl.class, "hashCode"));
        // K16: a vendor class outside the prefixes works through the interface that declares the method; one declared only there does not
        ReflectGate.Call viaInterface = ReflectGate.get(FunctionImpl.class, "getFunctionValue", int.class);
        eq("impl3", viaInterface.run(new FunctionImpl(), 3));
        ReflectGate.Call byCount = ReflectGate.find(FunctionImpl.class, "getFunctionValue", 1);
        eq("impl4", byCount.run(new FunctionImpl(), 4));
        eq(null, ReflectGate.find(FunctionImpl.class, "noSuchMethod", 0));
        boolean noSuch = false;
        try {
            ReflectGate.get(FunctionImpl.class, "noSuchMethod");
        } catch (NoSuchMethodException e) {
            noSuch = true;
        }
        check(noSuch, "a method that does not exist is NoSuchMethodException");
        refused("a method only the vendor class declares", () -> ReflectGate.get(FunctionImpl.class, "helper"));
        // K13: write-like and unlisted names are refused at the one invoke, even when the lookup passed
        ReflectGate.Call setter = ReflectGate.get(FunctionImpl.class, "setFunctionValue", int.class, int.class);
        refused("setFunctionValue", () -> setter.run(new FunctionImpl(), 1, 2));
        refused("FakeCarHost.setIntProperty", () -> ReflectGate.get(FakeCarHost.class, "setIntProperty", int.class, int.class).run(null, 1, 2));
        // K14: the car manager is only the property service
        ReflectGate.Call manager = ReflectGate.get(FakeCarHost.class, "getCarManager", String.class);
        eq("manager:property", manager.run(null, "property"));
        for (String other : new String[] {"car_navigation", "audio", "", "Property", null}) {
            refused("getCarManager(" + other + ")", () -> manager.run(null, other));
        }
        refused("getCarManager with no argument array", () -> manager.run(null, (Object[]) null));
        // an ECARX name is not allowed on an android.car class, and the other way round
        check(ReflectGate.ecarxAllowed("getSupportedFunctionZones") && !ReflectGate.carAllowed("getSupportedFunctionZones"), "per-prefix lists");
        check(ReflectGate.carAllowed("getCarManager") && !ReflectGate.ecarxAllowed("getCarManager"), "per-prefix lists, car");

        // K15: the catalogue listing still works for a vendor class, without Object's methods
        List<String> sigs = ReflectGate.signatures(FunctionImpl.class);
        check(sigs.contains("getFunctionValue(int)") && sigs.contains("setFunctionValue(int,int)") && sigs.contains("helper()"), "listing: " + sigs);
        for (String objectMethod : new String[] {"notify()", "wait()", "getClass()", "hashCode()", "equals(Object)", "toString()"}) {
            check(!sigs.contains(objectMethod), "listing leaves out " + objectMethod);
        }
        // K7 at run time: only an android.car or com.ecarx type gives up its constants, and only the int ones
        List<ReflectGate.IntConstant> consts = ReflectGate.intConstants(IConsts.class);
        eq(2, consts.size());
        eq("FUNC_A", consts.get(0).name);
        eq(5, consts.get(0).value);
        eq(0x20000001, consts.get(1).value);
        refused("constants of String", () -> ReflectGate.intConstants(String.class));
        // K2 / S45 fix 8: a refusal shows as an error, never as "absent" or "not an ECARX head unit"
        String refusedStatus = new EcarxReader().connect("java.net.Socket", new Object());
        check(refusedStatus.startsWith("error: Refusal: ReflectGate refuses java.net.Socket"), "status: " + refusedStatus);
        eq("class not found (not an ECARX head unit)", new EcarxReader().connect("com.ecarx.nothere.Car", new Object()));
        CarPropertiesReader.Scan refusedScan = CarPropertiesReader.collectNow("java.net.Socket", new Object());
        eq("denied", refusedScan.status);
        check(refusedScan.error.contains("Refusal: ReflectGate refuses java.net.Socket"), "error: " + refusedScan.error);
        eq("absent", CarPropertiesReader.collectNow("android.car.NoSuchCar", new Object()).status);
        // refuter-42: the car's own SecurityException is "no zones" and the support step goes on; a gate refusal still ends it
        EcarxReader carDenies = new EcarxReader();
        eq("connected", carDenies.connect("com.ecarx.fake.FakeCar", new Object()));
        eq(0, carDenies.functionZones(7).length);
        eq("impl7", carDenies.function(7).value);   // the same reader still reads
        EcarxReader rogue = new EcarxReader();
        eq("connected", rogue.connect("com.ecarx.fake.FakeCar$Rogue", new Object()));
        boolean propagated = false;
        try {
            rogue.functionZones(7);
        } catch (ReflectGate.Refusal e) {
            propagated = true;
        }
        check(propagated, "a gate refusal propagates out of functionZones");
        // The old per-reader lists are the gate's lists
        check(EcarxReader.ALLOWED == ReflectGate.ECARX_ALLOWED && CarPropertiesReader.ALLOWED == ReflectGate.CAR_ALLOWED, "one set of lists");
    }

    /**
     * DECISIONS S129f: the door accepts exactly speed, gear and the HUD Dynamic switch (0x27100900, read with getFunctionValue); every
     * other id is refused before the car is asked. The app part keeps the id in Theme, the one file the colour rules leave alone, so
     * no rule is loosened (A2).
     */
    static void carSensorsThree() throws Exception {
        long[] fast = {10, 20, 40};
        CarSensors.Link ok = new CarSensors.Link("com.ecarx.fake.FakeSensorCar$WithFunction", new Object(), fast);
        eq("!error", ok.read(0x00100100));
        awaitReady(ok);
        eq("13.40348", ok.read(0x00100100));
        eq("2097712", ok.read(0x00200200));
        eq("impl" + 0x27100900, ok.read(0x27100900));
        eq("impl" + 0x27030300, ok.read(0x27030300));
        // D1/D2 (hud-signals): the two turn indicators, read as functions; the hazard flashers and every other neighbour stay refused
        eq("impl" + 0x21051100, ok.read(0x21051100));
        eq("impl" + 0x21051200, ok.read(0x21051200));
        // power-bar D3, D4: the two pedal depths are sensors (the sensor path, the speed's value in this fake), the power flow a function; the hazard flashers' neighbours and every other id stay refused
        eq("13.40348", ok.read(0x00101400));
        eq("13.40348", ok.read(0x00101300));
        eq("impl" + 0x24010100, ok.read(0x24010100));
        // Every other id is refused, in the neighbourhood of the three and among the candidates S131 lists, and across a sweep
        List<Integer> others = new ArrayList<>(Arrays.asList(0x27100901, 0x27100800, 0x27100000, 0x27100A00, 0x27100910, 0x27200900, 0x26100900,
                0x00100101, 0x00200201, 0x00100000, 0x00300200, 0x20220600, 0x23020100, 0, -1, Integer.MAX_VALUE, Integer.MIN_VALUE, 0x27100100,
                0x27100500, 0x27100700, 0x27100A01, 0x27101900, 0x27030301, 0x27030200, 0x27030400, 0x27130300, 0x26030300,
                0x21050F00, 0x21051101, 0x21051201, 0x21051000, 0x21051300, 0x21051400, 0x22051100, 0x21041100, 0x20051100, 0x21051180,
                0x00101500, 0x00101401, 0x00101301, 0x00101399, 0x00101300 + 0x10, 0x00101700, 0x00103600, 0x00103100,
                0x24010200, 0x24010101, 0x24010000, 0x24010115, 0x2401010A, 0x24020100, 0x23010100, 0x24010180));
        for (int i = 0; i < 4096; i++) {
            if (0x27030000 + i != 0x27030300) {
                others.add(0x27030000 + i);
            }
            if (0x27100000 + i != 0x27100900) {
                others.add(0x27100000 + i);
            }
            if (0x00100000 + i != 0x00100100 && 0x00100000 + i != 0x00200200 && 0x00100000 + i != 0x00101400 && 0x00100000 + i != 0x00101300
                    && 0x00100000 + i != 0x00100A00 && 0x00100000 + i != CarSensors.ODOMETER) {   // the odometer is the one id added inside this sweep (charging-page 03); Trip 2 motion energy 0x00103200 lies beyond it; TripReadTests pins both and the neighbours
                others.add(0x00100000 + i);
            }
            if (0x24010000 + i != 0x24010100) {
                others.add(0x24010000 + i);
            }
            if (0x21050000 + i != 0x21051100 && 0x21050000 + i != 0x21051200) {
                others.add(0x21050000 + i);
            }
        }
        for (int bad : others) {
            final int id = bad;
            refused("id " + id, () -> ok.read(id));
        }
        // The accepted set, as the source says it, and the constant it uses
        String src = new String(Files.readAllBytes(probeDir.resolve("src/com/zkerhub/link/readings/CarSensors.java")), StandardCharsets.UTF_8)
                .replaceAll("\\s+", "");
        check(src.contains("if(id!=SPEED&&id!=GEAR&&id!=HUD_SR_MODE&&id!=HUD_NAV_INFO&&id!=TURN_LEFT&&id!=TURN_RIGHT&&id!=ACCEL_DEPTH&&id!=BRAKE_DEPTH&&id!=POWER_FLOW&&!chargeRead(id)){thrownewReflectGate.Refusal("), "the door tests the nine drive ids and the charging ids");
        eq(0x21051100, CarSensors.TURN_LEFT);
        eq(0x21051200, CarSensors.TURN_RIGHT);
        eq(0x00101400, CarSensors.ACCEL_DEPTH);
        eq(0x00101300, CarSensors.BRAKE_DEPTH);
        eq(0x24010100, CarSensors.POWER_FLOW);
        // the pedals take the sensor path and the power flow the function path (power-bar r3-1)
        check(src.contains("r=id==SPEED||id==ACCEL_DEPTH||id==BRAKE_DEPTH||id==EV_BATTERY_LEVEL?reader.sensorValue(id):id==GEAR||id==BATTERY_STATE?reader.sensorEvent(id):reader.function(id);"), "pedals by sensorValue, the flow by function");
        eq(1, src.split("id!=SPEED", -1).length - 1);
        eq(0x27100900, CarSensors.HUD_SR_MODE);
        eq(0x27030300, CarSensors.HUD_NAV_INFO);
        eq(0x00100100, CarSensors.SPEED);
        eq(0x00200200, CarSensors.GEAR);
        // A2: the id is kept in Theme; the colour rule is as written and still catches the plain spelling anywhere else
        check(APP_COLOUR.matcher("static final int SR = 0x27100900;").find(), "the plain id trips the colour rule");
        eq("Color\\.(?:rgb|argb|parseColor)\\(|0[xX](?:_*[0-9a-fA-F]){8}|\"#(?:[0-9a-fA-F]{8}|[0-9a-fA-F]{6}|[0-9a-fA-F]{3})\"", APP_COLOUR.pattern());
        Class<?> feed = Class.forName("com.zkerhub.link.app.HudModeFeed");
        java.lang.reflect.Field f = feed.getDeclaredField("SR_MODE");
        f.setAccessible(true);
        eq(0x27100900, f.getInt(null));
        Class<?> theme = Class.forName("com.zkerhub.link.app.Theme");
        java.lang.reflect.Field t = theme.getDeclaredField("CAR_HUD_SR_MODE");
        t.setAccessible(true);
        eq(0x27100900, t.getInt(null));
        // The probe, the app and the allowlist agree: no vehicle write is reachable from the door
        check(!src.contains("setFunctionValue"), "the door never writes");
    }

    /**
     * charge-tracker E1 (T48, X19): {@code read} takes eight charging ids on top of the nine drive ids, {@code readFloat} only the three
     * charging floats, always in the global zone; every neighbour, the estimated time (0x24140300) among them, is refused by both.
     */
    static void carSensorsCharging() throws Exception {
        long[] fast = {10, 20, 40};
        CarSensors.Link ok = new CarSensors.Link("com.ecarx.fake.FakeSensorCar$WithCharge", new Object(), fast);
        eq("!error", ok.read(0x24130200));
        eq("!error", ok.readFloat(0x24140200));
        awaitReady(ok);
        for (int f : new int[] {0x24130200, 0x24130100, 0x24205000, 0x20240C00, 0x24100200, 0x24140500}) {
            eq("impl" + f, ok.read(f));   // functions
        }
        eq("2097712", ok.read(0x00201500));   // the battery state is a discrete sensor, read by event
        eq("13.40348", ok.read(0x00100A00));   // the battery level is a continuous sensor, read by value
        int zone = 0x80000000;
        for (int f : new int[] {0x24140100, 0x24140200, 0x2420C000, 0x24120400, 0x24100200}) {
            eq("cust" + f + "@" + zone, ok.readFloat(f));
        }
        eq(0x24140100, CarSensors.CHARGE_VOLTS);
        eq(0x24140200, CarSensors.CHARGE_AMPS);
        eq(0x2420C000, CarSensors.CHARGE_KW);
        eq(0x24120400, CarSensors.CHARGE_LIVE_SOC);
        eq(0x24100200, CarSensors.CHARGE_TARGET_SOC);
        // the plain door never takes a float-only id, the float door never a plain-only one
        List<Integer> floats = Arrays.asList(0x24140100, 0x24140200, 0x2420C000, 0x24120400, 0x24100200);
        List<Integer> plain = Arrays.asList(0x24130200, 0x24130100, 0x00201500, 0x24205000, 0x20240C00, 0x00100A00, 0x24100200, 0x24140500,
                0x00100100, 0x00200200, 0x27100900, 0x27030300, 0x21051100, 0x21051200, 0x00101400, 0x00101300, 0x24010100);
        for (int f : floats) {
            final int id = f;
            if (!plain.contains(id)) {
                refused("plain read of float id " + id, () -> ok.read(id));
            }
        }
        for (int p : plain) {
            final int id = p;
            if (!floats.contains(id)) {
                refused("float read of id " + id, () -> ok.readFloat(id));
            }
        }
        // X19: the estimated time is a float id, 0x24140300, and is not one of the three; neither door takes it, nor any neighbour
        List<Integer> others = new ArrayList<>(Arrays.asList(0x24140300, 0x24140000, 0x24140400, 0x24140500 + 1, 0x24140101, 0x24140201, 0x2420C001,
                0x2420B000, 0x2420D000, 0x24205001, 0x24130201, 0x24130101, 0x00201501, 0x00201400, 0x00100A01, 0x20240C01, 0x24100201, 0, -1,
                Integer.MAX_VALUE, Integer.MIN_VALUE));
        for (int i = 0; i < 4096; i++) {
            others.add(0x24140000 + i);
            others.add(0x24200000 + i);
            others.add(0x24130000 + i);
            others.add(0x24205000 + i - 2048);
        }
        for (int bad : others) {
            final int id = bad;
            if (!floats.contains(id)) {
                refused("float read of id " + id, () -> ok.readFloat(id));
            }
            if (!plain.contains(id) && !floats.contains(id)) {
                refused("plain read of id " + id, () -> ok.read(id));
            }
        }
        boolean viaPublic = false;
        try {
            CarSensors.readFloat(0x24140300);
        } catch (ReflectGate.Refusal e) {
            viaPublic = true;
        }
        check(viaPublic, "CarSensors.readFloat(0x24140300) throws Refusal");
        eq("!error", CarSensors.readFloat(0x24140200));   // the real link on the JVM has no context
        // failure texts and the zone: the float path is customize in the global zone and nothing else
        CarSensors.Link rogue = new CarSensors.Link("com.ecarx.fake.FakeSensorCar$Rogue", new Object(), fast);
        rogue.readFloat(0x24140200);
        awaitReady(rogue);
        eq("!error", rogue.readFloat(0x24140200));   // a sensor-only car has no function object
        eq("!absent", awaitNotFloat("!error", new CarSensors.Link("com.ecarx.nothere.Car", new Object(), fast), 0x24140200));
        // plain function object with no float getter: an error text, not a crash
        CarSensors.Link noFloat = new CarSensors.Link("com.ecarx.fake.FakeSensorCar$WithFunction", new Object(), fast);
        noFloat.read(0x00100100);
        awaitReady(noFloat);
        eq("!error", noFloat.readFloat(0x24140200));
        String src = new String(Files.readAllBytes(probeDir.resolve("src/com/zkerhub/link/readings/CarSensors.java")), StandardCharsets.UTF_8)
                .replaceAll("\\s+", "");
        check(src.contains("if(!floatRead(id)){thrownewReflectGate.Refusal(")
                && src.contains("returnid==CHARGE_VOLTS||id==CHARGE_AMPS||id==CHARGE_KW||id==CHARGE_LIVE_SOC||id==CHARGE_TARGET_SOC;"), "the float door tests exactly five ids");
        check(src.contains("r=reader.customize(id,EcarxReader.ZONE_GLOBAL);"), "the float door always uses the global zone");
        eq(1, src.split("reader\\.customize\\(", -1).length - 1);
    }

    private static String awaitNotFloat(String pending, CarSensors.Link link, int id) throws Exception {
        String v = link.readFloat(id);
        for (int i = 0; i < 400 && v.equals(pending); i++) {
            Thread.sleep(10);
            v = link.readFloat(id);
        }
        return v;
    }

    /** DECISIONS S57: the one door the app has into the probe package. */
    static void carSensors() throws Exception {
        int speed = 0x00100100;
        int gear = 0x00200200;
        long[] fast = {10, 20, 40};
        CarSensors.Link ok = new CarSensors.Link("com.ecarx.fake.FakeSensorCar", new Object(), fast);
        eq("!error", ok.read(speed));   // the first read starts the connect and does not wait for it
        awaitReady(ok);
        eq("13.40348", ok.read(speed));
        eq("2097712", ok.read(gear));
        // Any other ID is refused by the gate's own refusal, before the car is asked
        for (int bad : new int[] {0x23020100, 0, -1, 0x00100101, 0x00200201, 0x20220600, 0x00100000, 0x00300200}) {
            final int id = bad;
            refused("id " + id, () -> ok.read(id));
            boolean own = false;
            try {
                ok.read(id);
            } catch (ReflectGate.Refusal e) {
                own = true;
            }
            check(own, "id " + id + " throws the gate's Refusal");
        }
        boolean viaPublic = false;
        try {
            CarSensors.read(0x23020100);
        } catch (ReflectGate.Refusal e) {
            viaPublic = true;
        }
        check(viaPublic, "CarSensors.read(0x23020100) throws Refusal");
        // Each failure has its own text
        CarSensors.Link rogue = new CarSensors.Link("com.ecarx.fake.FakeSensorCar$Rogue", new Object(), fast);
        rogue.read(speed);
        awaitReady(rogue);
        eq("!gate", rogue.read(speed));
        eq("!gate", rogue.read(gear));
        eq("!gate", awaitNot("!error", new CarSensors.Link("java.net.Socket", new Object(), fast), speed));
        CarSensors.Link failing = new CarSensors.Link("com.ecarx.fake.FakeSensorCar$Failing", new Object(), fast);
        failing.read(speed);
        awaitReady(failing);
        eq("!error", failing.read(speed));
        eq("!error", failing.read(gear));
        eq("!absent", awaitNot("!error", new CarSensors.Link("com.ecarx.nothere.Car", new Object(), fast), speed));
        eq("!error", new CarSensors.Link("com.ecarx.fake.FakeSensorCar", null, fast).read(speed));   // no context yet
        eq("!error", CarSensors.read(speed));   // the real link on the JVM has no context
        // The only public members are read(int) and readFloat(int) returning String; everything else is package-private
        int publicMethods = 0;
        for (java.lang.reflect.Method m : CarSensors.class.getDeclaredMethods()) {
            if (java.lang.reflect.Modifier.isPublic(m.getModifiers())) {
                check("read".equals(m.getName()) || "readFloat".equals(m.getName()), "public member " + m.getName());
                eq(1, m.getParameterTypes().length);
                eq("int)String", m.getParameterTypes()[0].getName() + ")" + m.getReturnType().getSimpleName());
                publicMethods++;
            }
        }
        eq(2, publicMethods);
        for (java.lang.reflect.Field f : CarSensors.class.getDeclaredFields()) {
            check(!java.lang.reflect.Modifier.isPublic(f.getModifiers()), "no public field " + f.getName());
        }
        // S59: the delays are 2, 4, 8 and then 30 s
        check(Arrays.equals(new long[] {2000, 4000, 8000, 30000}, CarSensors.BACKOFF_MS), "the S59 backoff");
        // S59: a connect that takes a second never holds the caller: read returns "!error" at once, then the value
        CarSensors.Link slow = new CarSensors.Link("com.ecarx.fake.FakeSensorCar$Slow", new Object(), fast);
        long t0 = System.nanoTime();
        eq("!error", slow.read(speed));
        eq("!error", slow.read(gear));
        long ms = (System.nanoTime() - t0) / 1_000_000;
        check(ms < 50, "two reads while connecting took " + ms + " ms");
        check(!slow.ready(), "still connecting");
        awaitReady(slow);
        eq("13.40348", slow.read(speed));
        eq(1, slow.attempts);
        // S59: a failed connect is retried on the backoff, by one worker with one reader, and recovers
        com.ecarx.fake.FakeSensorCar.Flaky.works = false;
        com.ecarx.fake.FakeSensorCar.Flaky.creates = 0;
        CarSensors.Link flaky = new CarSensors.Link("com.ecarx.fake.FakeSensorCar$Flaky", new Object(), new long[] {30, 60, 120});
        for (int i = 0; i < 200 && flaky.attempts < 3; i++) {
            eq("!error", flaky.read(speed));
            Thread.sleep(5);
        }
        check(flaky.attempts >= 3, "retried: " + flaky.attempts);
        int gap = flaky.attempts - com.ecarx.fake.FakeSensorCar.Flaky.creates;   // one create per attempt, none per poll (one may be in flight)
        check(gap >= 0 && gap <= 1, "creates " + com.ecarx.fake.FakeSensorCar.Flaky.creates + " attempts " + flaky.attempts);
        int before = com.ecarx.fake.FakeSensorCar.Flaky.creates;
        for (int i = 0; i < 20; i++) {
            flaky.read(speed);   // polls between attempts add no attempts of their own
        }
        check(com.ecarx.fake.FakeSensorCar.Flaky.creates - before <= 1, "polls do not connect: " + (com.ecarx.fake.FakeSensorCar.Flaky.creates - before));
        com.ecarx.fake.FakeSensorCar.Flaky.works = true;
        awaitReady(flaky);
        eq("13.40348", flaky.read(speed));
        int done = flaky.attempts;
        Thread.sleep(200);
        eq(done, flaky.attempts);   // no more attempts once connected
    }

    /** Reads (a read is what starts an attempt, S60) until the link is connected, up to 4 s. */
    private static void awaitReady(CarSensors.Link link) throws Exception {
        for (int i = 0; i < 400 && !link.ready(); i++) {
            link.read(0x00100100);
            Thread.sleep(10);
        }
        check(link.ready(), "the connect finished");
    }

    /** Waits for the latest attempt's thread to end. */
    private static void settle(CarSensors.Link link) throws Exception {
        Thread t = link.lastWorker();
        if (t != null) {
            t.join(5000);
            check(!t.isAlive(), "the attempt's thread has ended");
        }
        check(!link.attempting(), "no attempt running");
    }

    /** DECISIONS S60: attempts follow reads only; the backoff decides whether a read may start one; no thread is left. */
    static void carSensorsOnDemand() throws Exception {
        int speed = 0x00100100;
        final long[] now = {0};
        CarSensors.Clock clock = new CarSensors.Clock() {
            @Override
            public long now() {
                return now[0];
            }
        };
        com.ecarx.fake.FakeSensorCar.Flaky.works = false;
        com.ecarx.fake.FakeSensorCar.Flaky.creates = 0;
        CarSensors.Link link = new CarSensors.Link("com.ecarx.fake.FakeSensorCar$Flaky", new Object(), CarSensors.BACKOFF_MS, clock);
        // No reads, five simulated minutes: no attempt, no thread
        for (now[0] = 0; now[0] <= 300_000; now[0] += 1000) {
            Thread.sleep(0);
        }
        Thread.sleep(50);
        eq(0, link.attempts);
        eq(0, com.ecarx.fake.FakeSensorCar.Flaky.creates);
        check(link.lastWorker() == null, "no thread was ever made");
        // The first read starts one attempt; it fails; the thread ends
        long base = now[0];
        eq("!error", link.read(speed));
        settle(link);
        eq(1, link.attempts);
        // After a failure, reads before the backoff time start nothing; the first read after it starts exactly one: 2, 4, 8, 30, 30 s
        long[] waits = {2000, 4000, 8000, 30000, 30000};
        int expected = 1;
        for (long w : waits) {
            now[0] += w - 1;
            for (int i = 0; i < 20; i++) {
                link.read(speed);
            }
            Thread.sleep(20);
            eq(expected, link.attempts);
            now[0] += 1;
            for (int i = 0; i < 20; i++) {
                link.read(speed);   // the first starts the attempt; the rest find one running or the backoff not passed
            }
            settle(link);
            expected++;
            eq(expected, link.attempts);
            eq(expected, com.ecarx.fake.FakeSensorCar.Flaky.creates);
        }
        // While an attempt runs, more reads start nothing (the Slow car takes a second)
        CarSensors.Link slow = new CarSensors.Link("com.ecarx.fake.FakeSensorCar$Slow", new Object(), CarSensors.BACKOFF_MS, clock);
        for (int i = 0; i < 50; i++) {
            eq("!error", slow.read(speed));
        }
        check(slow.attempting(), "the slow attempt is running");
        // the attempt's thread counts itself shortly after it starts (how soon depends on load); the connect is still sleeping
        long counted = System.nanoTime() + 10_000_000_000L;
        while (slow.attempts < 1 && System.nanoTime() < counted) {
            Thread.sleep(5);
        }
        check(!slow.ready(), "still connecting");
        eq(1, slow.attempts);
        settle(slow);
        eq("13.40348", slow.read(speed));
        eq(1, slow.attempts);
        // The car works again: the next read after the backoff connects, and after that no attempt is ever made
        com.ecarx.fake.FakeSensorCar.Flaky.works = true;
        now[0] += 30_000;
        link.read(speed);
        settle(link);
        check(link.ready(), "connected");
        eq("13.40348", link.read(speed));
        int made = link.attempts;
        now[0] += 600_000;
        for (int i = 0; i < 10; i++) {
            link.read(speed);
        }
        eq(made, link.attempts);
        // No attempt thread is left anywhere (other links in these tests have stopped being read)
        int alive = 0;
        for (int i = 0; i < 100; i++) {
            alive = 0;
            for (Thread t : Thread.getAllStackTraces().keySet()) {
                if (t.getName().equals("car-sensors-connect") && t.isAlive()) {
                    alive++;
                }
            }
            if (alive == 0) {
                break;
            }
            Thread.sleep(20);
        }
        eq(0, alive);
        check(base > 300_000, "the simulated five minutes passed");
    }

    /** Reads until the answer is something other than {@code pending} (the connect is still running), up to 4 s. */
    private static String awaitNot(String pending, CarSensors.Link link, int id) throws Exception {
        String r = link.read(id);
        for (int i = 0; i < 400 && r.equals(pending); i++) {
            Thread.sleep(10);
            r = link.read(id);
        }
        return r;
    }

    /** DECISIONS S45, attacks K20 and K21, and the "must keep working" list for Getprop. */
    static void getpropGate() throws Exception {
        int before = Getprop.started;
        // K20: nothing but a lower-case dotted key starts a process
        for (String bad : new String[] {"ro.x;nc 1.2.3.4 80", "$(id)", "-Z", "-h", "a b", "", null, "RO.X", "ro.x\n", "ro.x`id`", "ro.x|id", "ro.x&id",
                "../etc/passwd", "ro-x", "ro.x\u0000", "ro.б.x", " ro.x", "ro.x "}) {
            eq(null, Getprop.read(bad));
            eq(null, Probes.getprop(bad));
        }
        eq(before, Getprop.started);
        // K21: there is no way to ask without a key; the only entry point takes one string
        int entries = 0;
        for (Method m : Getprop.class.getDeclaredMethods()) {
            if (m.getName().equals("read")) {
                entries++;
                eq(1, m.getParameterTypes().length);
            }
        }
        eq(1, entries);
        // must keep working: every key the platform check asks for passes, and a good key starts exactly one process
        for (String key : Probes.PROPS) {
            check(Getprop.KEY.matcher(key).matches(), "key passes: " + key);
        }
        eq(23, Probes.PROPS.length);
        String value = Getprop.read("ro.build.type");   // on a PC there is no getprop: the failure text, not an exception
        check(value == null || value.startsWith("!") || value.equals(value.trim()), "a read returns null, a trimmed value or '!' and the error: " + value);
        check(value == null || !value.isEmpty(), "an empty line is null, not an empty string");
        eq(before + 1, Getprop.started);
    }

    static void guided() throws IOException {
        Capture c = new Capture(0, "t");
        final long[] now = {1000};
        GuidedSession g = new GuidedSession(c, new GuidedSession.Clock() {
            @Override
            public long now() {
                return now[0];
            }
        });
        final String[] value = {"P"};
        List<GuidedSession.Watch> watches = Arrays.asList(
                new GuidedSession.Watch("gear", new GuidedSession.Source() {
                    @Override
                    public EcarxReader.Reading read() {
                        return new EcarxReader.Reading(value[0], null, 1);
                    }
                }),
                new GuidedSession.Watch("boom", new GuidedSession.Source() {
                    @Override
                    public EcarxReader.Reading read() {
                        throw new IllegalStateException("bad");
                    }
                }));
        // The session's own poller gets no watches, so this test drives poll() by hand
        g.start(0, Collections.<GuidedSession.Watch>emptyList(), null);
        eq(0, g.poll("gear", watches));
        eq(0, g.poll("gear", watches));
        value[0] = "R";
        now[0] = 1600;
        eq(1, g.poll("gear", watches));
        value[0] = "P";
        eq(1, g.poll("gear", watches));
        g.answer("Yes");
        check(!g.running(), "answer stops the step");
        eq(-1, g.poll("gear", watches));
        String out = c.toJsonLines(Capture.Profile.SUMMARY, 5000);
        check(out.contains("\"endpoint\":\"gear\",\"stepId\":\"gear\",\"sinceMarkerMs\":600,\"changes\":[{\"path\":\"value\",\"before\":\"P\",\"after\":\"R\"}]"), out);
        check(out.contains("\"after\":\"!IllegalStateException: bad\""), "a throwing source is logged, not fatal");
        check(out.contains("\"answer\":\"Yes\""), "answer marker");
        eq(4, g.totalReads());

        List<GuidedSession.Watch> ac = GuidedSession.watchesFor(new EcarxReader(), GuidedSession.STEPS.get(4), Arrays.asList(0x24140300));
        eq(VehicleSignals.ALL.size() + 2, ac.size());
        eq(VehicleSignals.ALL.size(), GuidedSession.watchesFor(new EcarxReader(), GuidedSession.STEPS.get(0), Arrays.asList(1)).size());
        check(GuidedSession.STEPS.get(4).chargeWatch, "AC step watches charging IDs");
        // The driving step logs speed in 5 km/h steps instead of raw speed, so it doesn't log a change every poll
        GuidedSession.Step turn = GuidedSession.STEPS.get(5);
        check(turn.driving && !turn.chargeWatch && turn.maxMs == 300_000, "turn signal step drives, 5 min limit");
        check(turn.instructionFor(300_000).contains("after 5 minutes") && !turn.instructionFor(300_000).contains("10 minutes"), "turn signal text says 5 minutes");
        check(GuidedSession.DEFAULT_WATCH_MS == turn.maxMs, "the default watch length equals the step limit");
        check(GuidedSession.allowsBackgroundWatch(turn), "turn signal step has the background watch");
        // The background watch belongs to exactly eight steps (N-PROBE-5, N-PROBE-6 O1, D24): the three before, the sweep, factory 360, Sentry, explore, the Regen sweep
        GuidedSession.Step acStep = GuidedSession.STEPS.get(4);
        eq("acLimit", acStep.id);
        check(GuidedSession.allowsBackgroundWatch(acStep), "AC step has the background watch");
        check(acStep.maxMs == 300_000 && GuidedSession.DEFAULT_WATCH_MS == acStep.maxMs, "AC step: 5 minutes by default");
        check(acStep.instruction.contains("Background watch on") && acStep.instruction.contains("Start watching")
                && acStep.instructionFor(300_000).contains("after 5 minutes"), "AC step text explains the background watch");
        Set<String> watchIds = new TreeSet<>();
        for (GuidedSession.Step other : GuidedSession.STEPS) {
            if (GuidedSession.allowsBackgroundWatch(other)) {
                watchIds.add(other.id);
            }
        }
        eq(new TreeSet<>(Arrays.asList("acLimit", "drive", "everyValue", "explore", "factory360", "navSweep", "rawCapture", "regenSweep", "sentry", "signSpeed", "turnSignal")), watchIds);
        // A step with the same flags as the two but another id never gets it
        check(!GuidedSession.allowsBackgroundWatch(new GuidedSession.Step("x", "t", "i", "q", true, true, 300_000, "a")),
                "an unknown step id has no background watch");
        // The source names exactly those nine ids in allowsBackgroundWatch (a planted tenth id fails here)
        Path guidedSrc = probeDir.resolve("src/com/zkerhub/link/readings/GuidedSession.java");
        eq(new TreeSet<>(Arrays.asList("acLimit", "drive", "everyValue", "explore", "factory360", "navSweep", "rawCapture", "regenSweep", "sentry", "signSpeed", "turnSignal")), backgroundWatchIds(code(guidedSrc)));
        // The notification names the step it watches
        check(BackgroundWatch.contentText("AC charging current limit", 300_000).contains("AC charging current limit")
                && !BackgroundWatch.contentText("AC charging current limit", 300_000).contains("turn signal"), "notification names the AC step");
        check(BackgroundWatch.contentText("Turn signal at low speed (driving)", 300_000).contains("Turn signal at low speed"),
                "notification names the turn-signal step");
        check(BackgroundWatch.contentText(null, 300_000).contains("5 minutes"), "notification text without a step name still works");
        List<String> turnEndpoints = GuidedSession.watchesFor(new EcarxReader(), turn, null).stream().map(w -> w.endpoint)
                .collect(Collectors.toList());
        check(turnEndpoints.contains("ecarx:sensorValue:0x00100100~kmh5") && !turnEndpoints.contains("ecarx:sensorValue:0x00100100"),
                "driving step watches speed in steps");
        check(turnEndpoints.contains("ecarx:function:0x21051100") && turnEndpoints.contains("ecarx:function:0x21051200"),
                "turn signals watched");
        eq("0", GuidedSession.speedStep("0.0"));
        eq("25", GuidedSession.speedStep("8.0"));
        eq("30", GuidedSession.speedStep("8.34"));
        eq("!no such method", GuidedSession.speedStep("!no such method"));
        eq("speed km/h (5 km/h steps)", VehicleSignals.nameFor("ecarx:sensorValue:0x00100100~kmh5"));
        check(!GuidedSession.STEPS.get(0).driving, "parked steps stay parked");
    }

    static void chargeNames() {
        check(Probes.isChargeCandidate("SETTING_FUNC_CHARGING_CURRENT_LIMIT"), "charging current limit");
        check(Probes.isChargeCandidate("AC_CHARGE_CURRENT_MAX"), "ac charge current");
        check(Probes.isChargeCandidate("FUNC_AC_LIMIT"), "ac limit");
        check(!Probes.isChargeCandidate("AC_MODE"), "air-con mode is not a charge candidate");
        check(!Probes.isChargeCandidate("CHARGE_VIN_LIMIT"), "private names are never read");
        check(!Probes.isChargeCandidate("CURRENT_TEMPERATURE"), "current alone is not enough");
        check(Probes.isChargeDomain(0x24140200) && !Probes.isChargeDomain(0x20240100), "charge domain");
        eq(Arrays.asList(0x24140200, 0x10), Probes.idList(Json.arrOf("0x24140200", Json.obj().put("id", "0x00000010"),
                "0x24140200", "junk")));
        check(Probes.isCompositeSize(1280, 5140) && Probes.isCompositeSize(5120, 1280) && !Probes.isCompositeSize(1280, 1280), "composite sizes");
    }

    static void guidedListener() {
        Capture c = new Capture(0, "t");
        final long[] now = {1000};
        GuidedSession g = new GuidedSession(c, new GuidedSession.Clock() {
            @Override
            public long now() {
                return now[0];
            }
        });
        final List<String> seen = new ArrayList<>();
        final String[] value = {"2097712"};
        String gearEndpoint = VehicleSignals.ALL.get(0).endpoint();
        List<GuidedSession.Watch> watches = Collections.singletonList(new GuidedSession.Watch(gearEndpoint, new GuidedSession.Source() {
            @Override
            public EcarxReader.Reading read() {
                return new EcarxReader.Reading(value[0], null, 1);
            }
        }));
        g.start(0, Collections.<GuidedSession.Watch>emptyList(), new GuidedSession.Listener() {
            @Override
            public void onPoll(String stepId, int changes, long elapsedMs) {
            }

            @Override
            public void onChange(String stepId, String endpoint, String before, String after, long sinceMarkerMs) {
                seen.add(stepId + " " + endpoint + " " + before + ">" + after + " +" + sinceMarkerMs);
            }

            @Override
            public void onTimeout(String stepId) {
            }
        });
        g.poll("gear", watches);
        check(seen.isEmpty(), "first values are not changes");
        value[0] = "2097728";
        now[0] = 3500;
        g.poll("gear", watches);
        eq(Collections.singletonList("gear " + gearEndpoint + " 2097712>2097728 +2500"), seen);
        eq(1, g.stepChanges());
        g.answer("Yes");
        eq(1, g.stepChanges());
    }

    static void highlights() {
        Json.Obj cams = Json.obj().put("permission", false)
                .put("cameras", Json.arrOf(Json.obj().put("id", "2").put("facing", "external").put("largestSurfaceTexture", "1280x5140")))
                .put("compositeId", "2").put("compositeSize", "1280x5140")
                .put("availability", Json.obj().put("states", Json.obj().put("2", "available")));
        String text = String.join("\n", Highlights.of("cameras", cams));
        check(text.contains("Surround composite: camera 2 (1280x5140)"), text);
        check(text.contains("Camera 2: external, largest 1280x5140"), text);
        check(text.contains("In use by the car?: 2 available"), text);
        check(String.join("\n", Highlights.of("cameras", Json.obj())).contains("Surround composite: not found"), "no composite");

        Json.Obj vehicle = Json.obj().put("status", "connected").put("connectMs", 31).put("values", Json.obj()
                .put("gear", Json.obj().put("endpoint", "ecarx:sensorEvent:0x00200200").put("value", "2097712"))
                .put("chargeCurrent", Json.obj().put("endpoint", "x").put("value", null).put("error", "no such method")));
        text = String.join("\n", Highlights.of("vehicle", vehicle));
        check(text.contains("Vehicle interface: connected in 31 ms"), text);
        check(text.contains("gear: P (2097712)"), text);
        check(text.contains("chargeCurrent: error: no such method"), text);

        Json.Obj codecs = Json.obj().put("video/avc", Json.arrOf(Json.obj().put("name", "c2.qti.avc.encoder").put("hardware", true)));
        check(String.join("\n", Highlights.of("codecs", codecs)).contains("H.264 hardware encoder: c2.qti.avc.encoder"), "codec");
        check(Highlights.of("gl", Json.obj().put("error", "eglInitialize failed")).get(0).equals("Error: eglInitialize failed"), "error first");
        check(Highlights.of("newSection", Json.obj().put("k", 1)).get(0).equals("{\"k\":1}"), "unknown section falls back to JSON");
        for (String section : new String[] {"platform", "device", "cameras", "codecs", "gl", "vehicle", "catalogue", "unnamedIds",
                "carProperties", "packages"}) {
            for (String line : Highlights.of(section, Json.obj())) {
                check(line.length() <= Highlights.MAX_LINE, "line too long: " + line);
            }
        }
        check(Highlights.clip(new String(new char[300]).replace('\0', 'x')).length() == Highlights.MAX_LINE, "clip");
    }

    static void board() {
        ResultBoard b = new ResultBoard();
        b.running("vehicle", "Vehicle signals", "(6 of 7)");
        check(b.status().equals("Reading Vehicle signals (6 of 7)…"), b.status());
        b.finished("platform", "Car system", true, 182, Arrays.asList("Firmware: x"));
        b.finished("vehicle", "Vehicle signals", false, 35, Arrays.asList("Error: y"));
        b.note("first");
        b.step("gear", "Gear: P, R, P", "Yes", 4);
        b.step("sentry", "Sentry mode", "stopped after its time limit", 0);
        b.step("gear", "Gear: P, R, P", "No", 1);
        List<String> keys = new ArrayList<>();
        for (ResultBoard.Group g : b.groups()) {
            keys.add(g.key);
        }
        eq(Arrays.asList("platform", "vehicle", "steps", "notes"), keys);
        ResultBoard.Group platform = b.groups().get(0);
        eq("✓ Car system · 182 ms", platform.header());
        eq("✗ Vehicle signals · 35 ms", b.groups().get(1).header());
        eq(Arrays.asList("Gear: P, R, P: No · 1 change", "Sentry mode: stopped after its time limit · 0 changes"), b.groups().get(2).lines);
        for (int i = 0; i < 20; i++) {
            b.note("n" + i);
        }
        eq(ResultBoard.MAX_NOTES, b.groups().get(3).lines.size());
        eq("n19", b.groups().get(3).lines.get(0));
        b.running("platform", "Car system", null);
        eq("▶ Car system · reading…", b.groups().get(0).header());
    }

    static void textScale() {
        eq(130, TextScale.DEFAULT);
        eq(150, TextScale.bigger(130));
        eq(115, TextScale.smaller(130));
        eq(250, TextScale.bigger(250));
        eq(100, TextScale.smaller(100));
        eq(100, TextScale.bigger(90));
        eq(250, TextScale.smaller(300));
        check(Math.abs(TextScale.size(20, 130) - 26f) < 0.001f, "20 sp at 130% is 26 sp");
    }

    static void signalMeanings() {
        String gear = "ecarx:sensorEvent:0x00200200";
        eq("gear", VehicleSignals.nameFor(gear));
        eq("ecarx:function:0x24FFFF01", VehicleSignals.nameFor("ecarx:function:0x24FFFF01"));
        eq("P (2097712)", VehicleSignals.describe(gear, "2097712"));
        eq("R (2097728)", VehicleSignals.describe(gear, "2097728"));
        eq("N (2097680)", VehicleSignals.describe(gear, "2097680"));
        eq("D (2097696)", VehicleSignals.describe(gear, "2097696"));
        eq("5", VehicleSignals.describe(gear, "5"));
        eq("-", VehicleSignals.describe(gear, null));
        eq("not shown (2)", VehicleSignals.describe("ecarx:function:0x2031FE00", "2"));
        eq("!no such method", VehicleSignals.describe("ecarx:function:0x2031FE00", "!no such method"));
        eq("coolantLevel", VehicleSignals.nameFor("ecarx:sensorEvent:0x00200500"));
        eq("camera 2", VehicleSignals.nameFor("camera2:availability:2"));
        eq("camera priority changes", VehicleSignals.nameFor("camera2:accessPrioritiesChanged"));
        eq("background watch", VehicleSignals.nameFor("probe:backgroundWatch"));
        eq("app screen", VehicleSignals.nameFor("probe:screen"));
    }

    static int count(String text, String part) {
        int n = 0;
        for (int i = text.indexOf(part); i >= 0; i = text.indexOf(part, i + 1)) {
            n++;
        }
        return n;
    }

    static void watchEvents() {
        Capture c = new Capture(0, "t");
        final long[] now = {1000};
        WatchEvents w = new WatchEvents(c, () -> now[0], "turnSignal", 1000);
        w.shown();
        check(!w.on() && !w.off("switch"), "nothing to turn on or off before a countdown");
        check(w.countdown() && !w.countdown(), "one countdown at a time");
        check(!w.isOn(), "not on during the countdown");
        now[0] = 11_000;
        check(w.on() && w.isOn() && !w.on(), "on once");
        w.hidden();
        w.polled();
        w.polled();
        w.polled();
        check(w.back(), "back after hidden");
        check(!w.back(), "back only once per hide");
        w.polled();   // visible polls are not counted
        // Switch off and the time limit land together: exactly one off
        check(w.off("switch"), "first off counts");
        check(!w.off("time limit") && !w.off("step ended") && !w.isOn(), "later offs are ignored");
        // Switched on again (same step), then a countdown cancelled before the service started, then a failure
        check(w.countdown() && w.on() && w.off("step ended"), "second watch");
        check(w.countdown() && w.off("switch"), "countdown cancelled");
        check(w.countdown() && w.failed("boom") && !w.off("step ended") && !w.isOn(), "failed ends it, no off after");
        String out = c.toJsonLines(Capture.Profile.SUMMARY, 20_000);
        for (String v : new String[] {"countdown", "on", "off: switch", "off: step ended", "failed: boom", "shown", "hidden",
                "shown · 3 polls while hidden"}) {
            check(out.contains("\"after\":\"" + v + "\""), "capture has " + v + "\n" + out);
        }
        check(out.contains("\"endpoint\":\"probe:backgroundWatch\",\"stepId\":\"turnSignal\",\"sinceMarkerMs\":10000"),
                "read lines are relative to the step marker\n" + out);
        check(!out.contains("\"type\":\"marker\""), "no markers from the watch");
        eq(2, count(out, "\"after\":\"off: switch\""));
        eq(1, count(out, "\"after\":\"off: step ended\""));
        eq(0, count(out, "time limit"));
        // every on is followed by exactly one off before the next countdown
        eq(2, count(out, "\"after\":\"on\""));
        eq("4:59", WatchEvents.mmss(299_000));
        eq("5:00", WatchEvents.mmss(299_001));
        eq("0:00", WatchEvents.mmss(0));
        eq("0:00", WatchEvents.mmss(-5));
        eq(10L, WatchEvents.secondsUp(10_000));
        eq(10L, WatchEvents.secondsUp(9_001));
        eq(1L, WatchEvents.secondsUp(1));
        eq(0L, WatchEvents.secondsUp(-3));
    }

    static void supportCheck() {
        // Which constants are readings, and which support answers mean "this car has it"
        check(Probes.isReadingName("SETTING_FUNC_AVM_SHOW_STATUS") && Probes.isReadingName("BCM_FUNC_DOOR")
                && Probes.isReadingName("SENSOR_TYPE_GEAR"), "reading names");
        check(!Probes.isReadingName("GEAR_PARK") && !Probes.isReadingName("DOOR_PAUSE"), "value names are not readings");
        for (String yes : new String[] {"true", "active", "ACTIVE", "notactive", "FunctionStatus.active", "1"}) {
            check(EcarxReader.saysSupported(new EcarxReader.Reading(yes, null, 0)), "supported: " + yes);
        }
        for (String no : new String[] {"false", "notavailable", "NOT_AVAILABLE", "error", "unsupported", ""}) {
            check(!EcarxReader.saysSupported(new EcarxReader.Reading(no, null, 0)), "not supported: " + no);
        }
        check(!EcarxReader.saysSupported(new EcarxReader.Reading(null, "no such method", 0)), "a failed query is not support");
        check(EcarxReader.isAllowed("isFunctionSupported") && EcarxReader.isAllowed("getSupportedFunctionZones"), "support queries allowed");
        // The support check stops at its budget and needs the catalogue first
        check(Probes.SUPPORT_BUDGET_MS <= 60_000 && Probes.SUPPORT_CEILING <= 6000 && Probes.MAX_EXPLORE_WATCHES <= 3000,
                "support check is bounded");

        // Explore logs only changes, never the hundreds of first values
        Capture c = new Capture(0, "t");
        GuidedSession g = new GuidedSession(c, () -> 1000L);
        GuidedSession.Step explore = GuidedSession.STEPS.get(6);
        check(explore.explore && !explore.driving && "explore".equals(explore.id), "explore step");
        final String[] v = {"0"};
        List<GuidedSession.Watch> w = new ArrayList<>();
        for (int i = 0; i < 300; i++) {
            final int n = i;
            w.add(new GuidedSession.Watch("ecarx:function:" + VehicleSignals.hex(0x20000000 + n),
                    () -> new EcarxReader.Reading(n == 7 ? v[0] : "5", null, 0)));
        }
        g.start(6, Collections.<GuidedSession.Watch>emptyList(), null);
        g.poll("explore", w);
        eq(0, g.totalReads());
        v[0] = "1";
        g.poll("explore", w);
        eq(1, g.totalReads());
        eq(1, g.stepChanges());
        g.stop("Lights");
        check(c.toJsonLines(Capture.Profile.SUMMARY, 2000).contains("\"before\":\"0\",\"after\":\"1\""), "change keeps its before value");
    }

    /* ---- support check: pure stop logic with a fake car and clock (E2, E4-E7) */

    /** A fake car: every ID supported; the plain function value comes from {@code plain} (default "5"). */
    private static final class FakeCar implements Probes.SupportSource {
        final Map<Integer, String> plain = new java.util.HashMap<>();
        final Map<Integer, Integer> zoneCount = new java.util.HashMap<>();
        final Set<Integer> errors = new HashSet<>();
        long now;
        long msPerCall;
        int floatReads;

        @Override
        public EcarxReader.Reading supported(boolean sensor, int id) {
            now += msPerCall;
            return new EcarxReader.Reading("active", null, 0);
        }

        @Override
        public int[] zones(int id) {
            int n = zoneCount.containsKey(id) ? zoneCount.get(id) : 0;
            int[] z = new int[n];
            for (int i = 0; i < n; i++) {
                z[i] = i + 1;
            }
            return z;
        }

        @Override
        public EcarxReader.Reading read(VehicleSignals.Signal s) {
            now += msPerCall;
            if (s.kind == VehicleSignals.Kind.CUSTOMIZE) {
                floatReads++;
                return new EcarxReader.Reading("29.2", null, 0);
            }
            if (s.kind == VehicleSignals.Kind.FUNCTION && errors.contains(s.id)) {
                return new EcarxReader.Reading(null, "no such method", 0);
            }
            String p = plain.containsKey(s.id) ? plain.get(s.id) : "5";
            return new EcarxReader.Reading(p, null, 0);
        }

        GuidedSession.Clock clock() {
            return () -> now;
        }
    }

    private static List<Object[]> listedFunctions(int n) {
        List<Object[]> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            out.add(new Object[] {"IFeature.SETTING_FUNC_" + i, 0x20000000 + i, false});
        }
        return out;
    }

    static void supportStopLogic() {
        // S1: 2259 IDs (some sensors), fast car, every ID checked
        List<Object[]> big = listedFunctions(2159);
        for (int i = 0; i < 100; i++) {
            big.add(new Object[] {"ISensor.SENSOR_TYPE_" + i, 0x00300000 + i, true});
        }
        FakeCar car = new FakeCar();
        Probes.SupportRun run = Probes.checkSupport(big, car, car.clock(), Probes.SUPPORT_BUDGET_MS, Probes.SUPPORT_CEILING);
        eq(2259, run.checked);
        eq(null, run.stoppedBy);
        check(run.stored < Probes.SUPPORT_CEILING, "S1 stays under the ceiling: " + run.stored);

        // S2: the time budget stops it, and says so
        car = new FakeCar();
        car.msPerCall = 10;
        run = Probes.checkSupport(listedFunctions(100), car, car.clock(), 100, 6000);
        eq("time", run.stoppedBy);
        check(run.checked > 0 && run.checked < 100, "time stop is partway: " + run.checked);

        // S3 and item 10: ceiling boundaries (one stored value per ID here)
        car = new FakeCar();
        run = Probes.checkSupport(listedFunctions(10), car, car.clock(), 60_000, 11);
        eq(null, run.stoppedBy);
        eq(10, run.checked);
        run = Probes.checkSupport(listedFunctions(10), car, car.clock(), 60_000, 10);
        eq(null, run.stoppedBy);   // the ceiling is reached exactly at the last ID: nothing was left out
        eq(10, run.checked);
        run = Probes.checkSupport(listedFunctions(10), car, car.clock(), 60_000, 9);
        eq("ceiling", run.stoppedBy);
        eq(9, run.checked);
        eq(9, run.stored);

        // Error values count toward the ceiling, and each error also costs a float read (E5)
        car = new FakeCar();
        for (int i = 0; i < 5; i++) {
            car.errors.add(0x20000000 + i);
        }
        run = Probes.checkSupport(listedFunctions(5), car, car.clock(), 60_000, 6);
        eq("ceiling", run.stoppedBy);
        eq(3, run.checked);
        eq(6, run.stored);
        // One ID whose float read would pass the ceiling: cut at the ceiling and say so
        car = new FakeCar();
        car.errors.add(0x20000000);
        run = Probes.checkSupport(listedFunctions(1), car, car.clock(), 60_000, 1);
        eq("ceiling", run.stoppedBy);
        eq(1, run.stored);

        // S9: the same ID under two names counts once; duplicates left at the end are not "unchecked IDs"
        List<Object[]> dup = new ArrayList<>(listedFunctions(3));
        dup.add(new Object[] {"IOther.FUNC_ALIAS", 0x20000000, false});
        dup.add(new Object[] {"IOther.SENSOR_TYPE_SAME_NUMBER", 0x20000001, true});   // a sensor with the same number is another ID
        eq(4, Probes.uniqueIds(dup));
        car = new FakeCar();
        run = Probes.checkSupport(dup, car, car.clock(), 60_000, 5);   // 3 function values + 2 sensor values
        eq(null, run.stoppedBy);
        eq(4, run.checked);
        List<Object[]> trailing = new ArrayList<>(listedFunctions(3));
        trailing.add(new Object[] {"IOther.FUNC_ALIAS", 0x20000000, false});
        run = Probes.checkSupport(trailing, car, car.clock(), 60_000, 3);
        eq(null, run.stoppedBy);
        eq(3, run.checked);

        // Zones: up to 16, no float read
        car = new FakeCar();
        car.zoneCount.put(0x20000000, 20);
        run = Probes.checkSupport(listedFunctions(1), car, car.clock(), 60_000, 6000);
        eq(16, run.stored);
        eq(0, car.floatReads);
    }

    static void supportFloatRule() {
        // S4/S5/S8: the float is read only when the plain read is 255, -1, null or an error
        String[] reads = {"255", " 255", "255 ", "-1", "null"};
        for (String yes : reads) {
            check(Probes.needsFloat(new EcarxReader.Reading(yes, null, 0)), "float read for '" + yes + "'");
        }
        check(Probes.needsFloat(new EcarxReader.Reading(null, "no such method", 0)), "float read after an error");
        check(Probes.needsFloat(new EcarxReader.Reading(null, null, 0)), "float read for a null value");
        for (String no : new String[] {"255.0", "-1.0", "-65535", "0", "1", "20", "2559", "", "!255", "25", "1255"}) {
            check(!Probes.needsFloat(new EcarxReader.Reading(no, null, 0)), "no float read for '" + no + "'");
        }
        FakeCar car = new FakeCar();
        car.plain.put(0x20000000, "255");   // the charging floats read 255 while charging (22 Oct run)
        car.plain.put(0x20000001, "16");
        Probes.SupportRun run = Probes.checkSupport(listedFunctions(2), car, car.clock(), 60_000, 6000);
        eq(1, car.floatReads);
        eq(3, run.stored);
        List<String> eps = run.found.stream().map(s -> s.endpoint()).collect(Collectors.toList());
        check(eps.contains("ecarx:customize:0x20000000@" + VehicleSignals.hex(EcarxReader.ZONE_GLOBAL))
                && !eps.contains("ecarx:customize:0x20000001@" + VehicleSignals.hex(EcarxReader.ZONE_GLOBAL)), "float for 255 only: " + eps);
    }

    static void exploreCap() {
        // S7/item 12: explore watches at most 3000; the support check's own readable list is not capped
        List<VehicleSignals.Signal> many = new ArrayList<>();
        for (int i = 0; i < 4500; i++) {
            many.add(new VehicleSignals.Signal("n", VehicleSignals.Kind.FUNCTION, 0x20000000 + i, 0, "n"));
        }
        eq(Probes.MAX_EXPLORE_WATCHES, Probes.exploreSignals(many).size());
        eq(10, Probes.exploreSignals(many.subList(0, 10)).size());
        FakeCar car = new FakeCar();
        Probes.SupportRun run = Probes.checkSupport(listedFunctions(4500), car, car.clock(), 60_000, Probes.SUPPORT_CEILING);
        eq(4500, run.found.size());
        eq(null, run.stoppedBy);
    }

    static void acWatchReadBudget() {
        // A6: five minutes of polling (600 polls) with four floats that change every poll stays under the 4000-read cap
        Capture c = new Capture(0, "t");
        final long[] now = {0};
        GuidedSession g = new GuidedSession(c, () -> now[0]);
        final int[] n = {0};
        List<GuidedSession.Watch> w = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            final int k = i;
            w.add(new GuidedSession.Watch("ecarx:customize:0x2414020" + i + "@0x80000000",
                    () -> new EcarxReader.Reading(n[0] + "." + k, null, 0)));
        }
        g.start(4, Collections.<GuidedSession.Watch>emptyList(), null);
        for (int poll = 0; poll < 600; poll++) {
            n[0] = poll;
            now[0] += 500;
            g.poll("acLimit", w);
        }
        check(g.totalReads() < GuidedSession.MAX_READS, "600 jittering polls fit in the read cap: " + g.totalReads());
        eq(4 + 599 * 4, g.totalReads());
        g.stop("test");
    }

    static void fullCaptureAtCeiling() {
        // S6: a FULL capture at the real catalogue size (9120 constants), the support section at the ceiling and 4000
        // guided reads, all synthetic. Car anchor: 3000 values were about 82 KB gzip, 138 frames.
        // "Realistic": names from a word list, IDs clustered like the car's (2259 IDs, 700 of them with 8 zones).
        long[] real = ceilingCapture(false, false);
        System.out.println("     S6 realistic: " + real[0] + " text bytes, " + real[1] + " gzip bytes, " + real[2]
                + " frames, " + real[4] + " broadcast lines, QR encode of all frames " + real[3] + " ms on the JVM");
        check(real[0] < 2 * 1024 * 1024, "full capture under 2 MB text: " + real[0]);
        check(real[2] < 400, "under 400 QR frames: " + real[2]);
        eq(300L, real[4]);
        // "Random": every name and ID random, so gzip can't help; a pessimistic bound, held to the phone's own limits
        long[] worst = ceilingCapture(true, false);
        System.out.println("     S6 random worst case: " + worst[0] + " text bytes, " + worst[1] + " gzip bytes, " + worst[2]
                + " frames, " + worst[4] + " broadcast lines, QR encode of all frames " + worst[3] + " ms on the JVM");
        check(worst[0] < 2 * 1024 * 1024, "random capture under 2 MB text: " + worst[0]);
        check(worst[2] < 900, "random capture under the phone's 900 frames: " + worst[2]);
        eq(300L, worst[4]);
        // W7: the same capture with the drive step run for 30 minutes by the real session
        long[] w7 = ceilingCapture(true, true);
        System.out.println("     W7 random worst case (30-min flooded drive): " + w7[0] + " text bytes, " + w7[1] + " gzip bytes, " + w7[2]
                + " frames, " + w7[4] + " broadcast lines, QR encode of all frames " + w7[3] + " ms on the JVM");
        check(w7[0] < 2 * 1024 * 1024, "30-min flooded drive under 2 MB text: " + w7[0]);
        check(w7[2] < 900, "30-min flooded drive under the phone's 900 frames: " + w7[2]);
        long[] w7Real = ceilingCapture(false, true);
        System.out.println("     W7 realistic (30-min flooded drive): " + w7Real[0] + " text bytes, " + w7Real[1] + " gzip bytes, " + w7Real[2]
                + " frames, " + w7Real[4] + " broadcast lines");
        check(w7Real[0] < 2 * 1024 * 1024, "realistic 30-min flooded drive under 2 MB text: " + w7Real[0]);
        check(w7Real[2] < 900, "realistic 30-min flooded drive under 900 frames: " + w7Real[2]);
    }

    /**
     * Builds the S6 capture and returns {text bytes, gzip bytes, frames, QR encode ms, broadcast lines}. With
     * {@code session} the drive part is the W7 30-minute run; otherwise it is the direct S6 worst case.
     */
    private static long[] ceilingCapture(boolean random, boolean session) {
        Random r = new Random(5);
        long t0 = 1760000000000L;
        Capture c = new Capture(t0, "0.6.0");
        String[] words = new String[400];
        for (int i = 0; i < words.length; i++) {
            StringBuilder w = new StringBuilder();
            for (int k = 3 + r.nextInt(4); k > 0; k--) {
                w.append((char) ('A' + r.nextInt(26)));
            }
            words[i] = w.toString();
        }
        String[] names = new String[9120];
        int[] ids = new int[9120];
        for (int i = 0; i < names.length; i++) {
            names[i] = random ? "SETTING_FUNC_" + Integer.toString(r.nextInt(1 << 24), 36).toUpperCase() + "_" + i
                    : (r.nextBoolean() ? "SETTING_FUNC_" : "BCM_FUNC_") + words[r.nextInt(words.length)] + "_" + words[r.nextInt(words.length)];
            ids[i] = random ? 0x20000000 | r.nextInt(0x0FFFFFFF) : (0x20 + i / 2000) << 24 | (i / 256 % 256) << 16 | (i % 256) << 8;
        }
        Json.Obj constants = Json.obj();
        for (int i = 0; i < 9120; i += 152) {
            Json.Obj fields = Json.obj();
            for (int j = i; j < i + 152 && j < 9120; j++) {
                fields.put(names[j], VehicleSignals.hex(ids[j]));
            }
            constants.put("com.ecarx.xui.adaptapi.car.vehicle.IFeature" + i / 152, fields);
        }
        c.section(t0 + 900, "catalogue", 2400, "ok", Json.obj().put("constantCount", 9120).put("readingIdCount", 2259),
                Json.obj().put("constants", constants));
        // Half the IDs read 255 (so they get a float read too), the rest small integers (large in the random case)
        FakeCar car = new FakeCar();
        List<Object[]> listed = new ArrayList<>();
        int count = random ? 5000 : 2259;
        for (int i = 0; i < count; i++) {
            listed.add(new Object[] {"IFeature." + names[i], ids[i], false});
            car.plain.put(ids[i], r.nextBoolean() ? "255" : String.valueOf(random ? r.nextInt(70000) - 1000 : r.nextInt(100)));
            if (!random && i % 3 == 0 && i < 2100) {
                car.zoneCount.put(ids[i], 8);
            }
        }
        Probes.SupportRun run = Probes.checkSupport(listed, car, car.clock(), 60_000, Probes.SUPPORT_CEILING);
        eq("ceiling", run.stoppedBy);
        eq(Probes.SUPPORT_CEILING, run.stored);
        c.section(t0 + 5000, "supported", 1800, "ok", Json.obj().put("checked", run.checked).put("readable", run.found.size()),
                Json.obj().put("readings", run.rows));
        // 0.5.0: every new section at its cap (C1)
        addNewSectionsAtCaps(c, t0, r, random, names);
        // W7: the drive step run for 30 minutes (the longest choice) by the real session on a fake clock, with every
        // endpoint, every map broadcast and every screen event flooding, so the read cap, the sign reserve and the
        // per-endpoint caps are all reached
        if (session) {
            floodedDrive(c, t0, r, random, ids, count);
        } else {
            // S6: MAX_READS plus the sign reserve, of which 300 are full-length broadcast lines
            int plain = GuidedSession.MAX_READS + GuidedSession.DRIVE_SIGN_RESERVE - GuidedSession.MAX_BROADCAST_LINES;
            for (int i = 0; i < plain; i++) {
                int pick = random ? r.nextInt(0x0FFFFFFF) | 0x20000000 : ids[r.nextInt(count)];
                c.read(t0 + 100_000 + i * 500L, "ecarx:function:" + VehicleSignals.hex(pick), "explore",
                        (long) i * 500, String.valueOf(r.nextInt(random ? 1000 : 3)), String.valueOf(r.nextInt(random ? 1000 : 3)));
            }
            for (int i = 0; i < GuidedSession.MAX_BROADCAST_LINES; i++) {
                c.read(t0 + 3_000_000 + i * 1000L, "broadcast:" + MapBroadcasts.ACTIONS.get(0), "drive", (long) i * 1000,
                        null, randomText(r, random, MapBroadcasts.MAX_LINE_CHARS));
            }
            c.read(t0 + 3_400_000, GuidedSession.DRIVE_DROPPED, "drive", 3_300_000L, null, "400/9999/9999");
            c.read(t0 + 3_400_000, GuidedSession.BROADCAST_DROPPED, "drive", 3_300_000L, null, "9999/9999");
        }
        String text = c.toJsonLines(Capture.Profile.FULL, t0 + 3_000_000);
        int gz = QrFrames.gzip(text).length;
        long encodeStart = System.nanoTime();
        List<String> frames = QrFrames.encode(text, "ST01", QrFrames.DEFAULT_CHUNK_CHARS);
        for (String f : frames) {
            QrCode.encodeText(f, QrCode.Ecc.MEDIUM);
        }
        String needle = "\"broadcast:" + MapBroadcasts.ACTIONS.get(0) + "\"";
        long lines = 0;
        for (int at = text.indexOf(needle); at >= 0; at = text.indexOf(needle, at + 1)) {
            lines++;
        }
        return new long[] {text.length(), gz, frames.size(), (System.nanoTime() - encodeStart) / 1_000_000, lines};
    }

    static void cameraWatch() {
        Capture c = new Capture(0, "t");
        final long[] now = {1000};
        GuidedSession g = new GuidedSession(c, new GuidedSession.Clock() {
            @Override
            public long now() {
                return now[0];
            }
        });
        CameraAvailability a = new CameraAvailability();
        List<GuidedSession.Watch> watches = a.watches(Arrays.asList("0", "2"));
        eq(Arrays.asList("camera2:availability:0", "camera2:availability:2", "camera2:accessPrioritiesChanged"),
                watches.stream().map(w -> w.endpoint).collect(Collectors.toList()));
        eq("!not reported yet", watches.get(1).source.read().text());
        a.set("0", true);
        a.set("2", true);
        final List<String> seen = new ArrayList<>();
        final int[] released = {0};
        g.start(1, Collections.<GuidedSession.Watch>emptyList(), new GuidedSession.Listener() {
            @Override
            public void onPoll(String stepId, int changes, long elapsedMs) {
            }

            @Override
            public void onChange(String stepId, String endpoint, String before, String after, long sinceMarkerMs) {
                seen.add(endpoint + " " + before + ">" + after);
            }

            @Override
            public void onTimeout(String stepId) {
            }
        }, () -> released[0]++);
        g.poll("factory360", watches);
        check(seen.isEmpty(), "first camera states are not changes");
        a.set("2", false);
        a.priorityChanged();
        g.poll("factory360", watches);
        eq(Arrays.asList("camera2:availability:2 available>unavailable", "camera2:accessPrioritiesChanged 0>1"), seen);
        eq(0, released[0]);
        g.stop("Yes");
        eq(1, released[0]);
        g.stop("again");
        eq(1, released[0]);
    }

    /* ------------------------------------------------------------------ read-only guarantees */

    private static List<Path> sources() throws IOException {
        try (Stream<Path> s = Files.walk(probeDir.resolve("src/com/zkerhub/link/readings"))) {
            return s.filter(p -> p.toString().endsWith(".java")).sorted().collect(Collectors.toList());
        }
    }

    private static String code(Path p) throws IOException {
        // Comments may mention forbidden words; only code counts
        // Line endings read either way: the pins and plants below are written with \n
        String s = new String(Files.readAllBytes(p), StandardCharsets.UTF_8).replace("\r\n", "\n").replace('\r', '\n');
        s = s.replaceAll("(?s)/\\*.*?\\*/", " ");
        return s.replaceAll("(?m)//.*$", " ");
    }

    /** Words that must not appear in probe code at all: camera opening, vehicle writes, keep-alive, networking, storage. */
    static final String[] FORBIDDEN_CODE = {
            "openCamera", "createCaptureSession", "setFunctionValue", "setCustomizeFunctionValue", "setBytesFunctionValue", "WakeLock",
            "newWakeLock", "WAKE_LOCK", "RECEIVE_BOOT_COMPLETED", "bindService", "START_STICKY",
            "START_REDELIVER_INTENT",
            "AlarmManager", "JobScheduler", "WorkManager", "android.permission.INTERNET", "java.net.Socket",
            "new Socket", "ServerSocket", "DatagramSocket", "HttpURLConnection", "URLConnection", "openConnection",
            "FileOutputStream", "openFileOutput", "FileWriter", "SharedPreferences", "getSharedPreferences",
            "MediaRecorder", "AudioRecord", "registerListener", "sendBroadcast", "registerCallback",
            "getContentResolver", "ContentProviderClient", "ContentResolver", "MethodHandle", "newProxyInstance",
            "Runtime.getRuntime", "System.loadLibrary", "setAccessible", "su\"", "setprop", "requestNetwork",
            "bindProcessToNetwork"};

    static void sourceScan() throws IOException {
        List<Path> files = sources();
        check(files.size() >= 8, "found probe sources: " + files.size());
        Set<String> invokers = new TreeSet<>();
        Set<String> processes = new TreeSet<>();
        Map<String, String> codeByFile = new TreeMap<>();
        for (Path p : files) {
            String c = code(p);
            String name = p.getFileName().toString();
            codeByFile.put(name, c);
            for (String w : FORBIDDEN_CODE) {
                // One file reads the app's stored Theme setting and developer mode (S152 O11); it may read, never write (OneLookTests.readOnlyPrefs)
                boolean prefsRead = name.equals(OneLookTests.LOOK_FILE) && (w.equals("SharedPreferences") || w.equals("getSharedPreferences"));
                // One file reads the Settings tables (N-PROBE-2); NavSweepTests.settingsIssues makes sure it only reads
                prefsRead |= name.equals("NavSettings.java") && (w.equals("getContentResolver") || w.equals("ContentResolver"));
                // Raw capture (PA2, PA3): the read-only listeners are registered by RawListen through ReflectGate's five exact signatures,
                // and the one Proxy is built inside ReflectGate; registerCallback, the sets and every other word stay forbidden everywhere
                prefsRead |= w.equals("registerListener") && (name.equals("RawListen.java") || name.equals("ReflectGate.java"));
                prefsRead |= w.equals("newProxyInstance") && name.equals("ReflectGate.java");
                check(prefsRead || !c.contains(w), name + " uses forbidden " + w);
            }
            if (c.contains(".invoke(")) {
                invokers.add(name);
            }
            if (c.contains("ProcessBuilder")) {
                processes.add(name);
                Matcher m = Pattern.compile("new ProcessBuilder\\(([^)]*)\\)").matcher(c);
                while (m.find()) {
                    check(m.group(1).trim().startsWith("\"getprop\""), name + " runs a process other than getprop: " + m.group(1));
                }
            }
        }
        eq(Collections.singleton("ReflectGate.java"), invokers);
        eq(Collections.singleton("Getprop.java"), processes);
        // Reflection is named in ReflectGate only (the class gate checks the same on the compiled classes)
        for (Map.Entry<String, String> e : codeByFile.entrySet()) {
            for (String w : new String[] {"Class.forName", ".getMethod(", ".getMethods(", ".getDeclaredFields(", "getClassLoader",
                    "java.lang.reflect.Method", "java.lang.reflect.Field", "ClassLoader"}) {
                check(e.getKey().equals("ReflectGate.java") || !e.getValue().contains(w), e.getKey() + " uses " + w + " outside ReflectGate");
            }
        }
        eq(Collections.<String>emptyList(), foregroundStartIssues(codeByFile));
        eq(Collections.<String>emptyList(), receiverIssues(codeByFile));
        eq(Collections.<String>emptyList(), androidCarIssues(codeByFile));
        eq(Collections.<String>emptyList(), carPropertiesIssues(codeByFile.get("CarPropertiesReader.java") + "\n"
                + codeByFile.get("ReflectGate.java").substring(0, codeByFile.get("ReflectGate.java").indexOf("static final class Listening")) + "\n}"));
        eq(Collections.<String>emptyList(), unnamedScanIssues(codeByFile.get("UnnamedScan.java")));
        eq(Collections.<String>emptyList(), lockIssues(codeByFile.get("MainActivity.java")));
    }

    /**
     * The one background part the owner allowed (turn-signal step, 5 minutes): a single foreground service class that
     * starts once, from its own file, and is never sticky. Returns what breaks that; empty means fine.
     */
    static List<String> foregroundStartIssues(Map<String, String> codeByFile) {
        List<String> issues = new ArrayList<>();
        int starts = 0;
        Pattern target = Pattern.compile("startService\\(\\s*new\\s+Intent\\([^;]*?BackgroundWatch\\.class\\s*\\)\\s*\\)");
        for (Map.Entry<String, String> e : codeByFile.entrySet()) {
            String code = e.getValue();
            // startForegroundService makes stopping before startForeground a crash; the service starts itself instead
            if (code.contains("startForegroundService")) {
                issues.add(e.getKey() + " uses startForegroundService");
            }
            int n = count(code, "startService(");
            starts += n;
            if (n > 0 && !e.getKey().equals("MainActivity.java")) {
                issues.add(e.getKey() + " starts a service");
            }
            if (n > 0 && count(code, "BackgroundWatch.class") != n) {
                issues.add(e.getKey() + " starts a service other than BackgroundWatch");
            }
            Matcher tm = target.matcher(code);
            int targeted = 0;
            while (tm.find()) {
                targeted++;
            }
            if (targeted != n) {
                issues.add(e.getKey() + " has a startService that does not target BackgroundWatch");
            }
            if (!e.getKey().equals("BackgroundWatch.java")
                    && Pattern.compile("extends\\s+(android\\.app\\.)?(Intent)?Service\\b").matcher(code).find()) {
                issues.add(e.getKey() + " is a service");
            }
        }
        if (starts != 1) {
            issues.add("startService of BackgroundWatch must appear exactly once, found " + starts);
        }
        String service = codeByFile.get("BackgroundWatch.java");
        if (service == null) {
            issues.add("BackgroundWatch.java is not scanned");
        } else {
            issues.addAll(startCommandIssues(service));
        }
        return issues;
    }

    /** onStartCommand must exist and every return in it must be literally START_NOT_STICKY. */
    static List<String> startCommandIssues(String service) {
        List<String> issues = new ArrayList<>();
        int at = service.indexOf("onStartCommand(");
        int open = at < 0 ? -1 : service.indexOf('{', at);
        if (open < 0) {
            issues.add("BackgroundWatch has no onStartCommand");
            return issues;
        }
        int depth = 0;
        int end = open;
        for (; end < service.length(); end++) {
            char ch = service.charAt(end);
            if (ch == '{') {
                depth++;
            } else if (ch == '}' && --depth == 0) {
                break;
            }
        }
        Matcher rm = Pattern.compile("\\breturn\\b([^;]*);").matcher(service.substring(open, Math.min(end + 1, service.length())));
        int returns = 0;
        while (rm.find()) {
            returns++;
            if (!rm.group(1).trim().equals("START_NOT_STICKY")) {
                issues.add("onStartCommand must only return START_NOT_STICKY, found: return " + rm.group(1).trim());
            }
        }
        if (returns == 0) {
            issues.add("onStartCommand must return START_NOT_STICKY");
        }
        return issues;
    }

    /** The declared activities must be exactly the five this APK has (SprintSetupActivity went into Settings, settings-tidy S1) (X19, charge-tracker E4: ChargeActivity); a new screen is a new decision. */
    static List<String> activityIssues(String manifest) {
        Set<String> activities = new TreeSet<>();
        Matcher actM = Pattern.compile("<activity\\b[^>]*?android:name=\"([^\"]+)\"").matcher(manifest);
        while (actM.find()) {
            activities.add(actM.group(1));
        }
        Set<String> expected = new TreeSet<>(Arrays.asList("com.zkerhub.link.readings.MainActivity", "com.zkerhub.link.app.SpeedLimitActivity",
                "com.zkerhub.link.app.SettingsActivity", "com.zkerhub.link.app.CorrectionsActivity", "com.zkerhub.link.app.ChargeActivity"));
        return activities.equals(expected) ? Collections.<String>emptyList() : Collections.singletonList("activities are " + activities);
    }

    static final String WATCH_SERVICE = "android:name=\"com.zkerhub.link.readings.BackgroundWatch\"";
    static final String DRIVE_SERVICE = "android:name=\"com.zkerhub.link.app.DriveService\"";
    static final String CHARGE_SERVICE = "android:name=\"com.zkerhub.link.app.ChargeService\"";

    /**
     * The manifest may declare exactly three services (DECISIONS S48 G1, C2). BackgroundWatch: private, no filters, no own
     * process or type. DriveService: private, no filter, no own process, and the one type "location". ChargeService
     * (C2, C5, C6): private, no filter, no own process and no type.
     */
    static List<String> serviceIssues(String manifest) {
        List<String> issues = new ArrayList<>();
        int declared = count(manifest, "<service");
        Matcher sm = Pattern.compile("<service\\b(.*?)(?:/>|>(.*?)</service>)", Pattern.DOTALL).matcher(manifest);
        int found = 0;
        int watches = 0;
        int drives = 0;
        int charges = 0;
        while (sm.find()) {
            found++;
            String attrs = sm.group(1);
            String body = sm.group(2) == null ? "" : sm.group(2);
            boolean watch = attrs.contains(WATCH_SERVICE);
            boolean drive = attrs.contains(DRIVE_SERVICE);
            boolean charge = attrs.contains(CHARGE_SERVICE);
            watches += watch ? 1 : 0;
            drives += drive ? 1 : 0;
            charges += charge ? 1 : 0;
            if (!watch && !drive && !charge) {
                issues.add("unexpected service: " + attrs.trim());
            }
            if (!attrs.contains("android:exported=\"false\"")) {
                issues.add("service must be exported=false");
            }
            if (attrs.contains("android:process")) {
                issues.add("service must have no own process");
            }
            if (watch && attrs.contains("foregroundServiceType")) {
                issues.add("BackgroundWatch must have no foregroundServiceType");
            }
            if (charge && attrs.contains("foregroundServiceType")) {
                issues.add("ChargeService must have no foregroundServiceType (C6: no 8th permission)");
            }
            if (drive && !attrs.contains("android:foregroundServiceType=\"location\"")) {
                issues.add("DriveService must have foregroundServiceType=\"location\" and no other type");
            }
            if (body.contains("<intent-filter")) {
                issues.add("service must have no intent filter");
            }
        }
        if (declared != 3 || found != 3 || watches != 1 || drives != 1 || charges != 1) {
            issues.add("exactly three services expected (BackgroundWatch, DriveService and ChargeService, once each), found " + declared);
        }
        return issues;
    }

    static void backgroundRules() {
        String svc = "<service android:name=\"com.zkerhub.link.readings.BackgroundWatch\" android:exported=\"false\" />";
        String drv = "<service android:name=\"com.zkerhub.link.app.DriveService\" android:exported=\"false\" "
                + "android:foregroundServiceType=\"location\" />";
        String chg = "<service android:name=\"com.zkerhub.link.app.ChargeService\" android:exported=\"false\" />";
        eq(Collections.<String>emptyList(), serviceIssues("<application>" + svc + drv + chg + "</application>"));
        eq(Collections.<String>emptyList(), serviceIssues("<application><service android:name=\"com.zkerhub.link.readings.BackgroundWatch\" "
                + "android:exported=\"false\"></service>" + drv + chg + "</application>"));
        check(!serviceIssues("<application></application>").isEmpty(), "no service at all fails");
        check(!serviceIssues(svc + chg).isEmpty(), "BackgroundWatch alone fails (DriveService is required)");
        check(!serviceIssues(drv + chg).isEmpty(), "DriveService alone fails (BackgroundWatch is required)");
        check(!serviceIssues(svc + svc + drv + chg).isEmpty(), "planted second BackgroundWatch service fails");
        check(!serviceIssues(svc + drv + drv + chg).isEmpty(), "planted second DriveService fails");
        check(!serviceIssues(svc + drv + "<service android:name=\".Other\" android:exported=\"false\"/>" + chg).isEmpty(), "third service fails");
        check(!serviceIssues(svc + "<service android:name=\".Other\" android:exported=\"false\"/>" + chg).isEmpty(), "other service in place of DriveService fails");
        check(!serviceIssues(svc.replace("false", "true") + drv + chg).isEmpty(), "exported service fails");
        check(!serviceIssues("<service android:name=\"com.zkerhub.link.readings.BackgroundWatch\" />" + drv + chg).isEmpty(), "missing exported=false fails");
        check(!serviceIssues(svc.replace("/>", "android:process=\":p\" />") + drv + chg).isEmpty(), "own process fails");
        check(!serviceIssues(svc.replace("/>", "android:foregroundServiceType=\"camera\" />") + drv + chg).isEmpty(), "service type fails");
        check(!serviceIssues(svc.replace("/>", "android:foregroundServiceType=\"location\" />") + drv + chg).isEmpty(),
                "BackgroundWatch gets no type, not even location");
        check(!serviceIssues(svc.replace("/>", "><intent-filter></intent-filter></service>") + drv + chg).isEmpty(), "intent filter fails");
        check(!serviceIssues(svc + drv.replace("false", "true") + chg).isEmpty(), "exported DriveService fails");
        check(!serviceIssues(svc + drv.replace(" android:foregroundServiceType=\"location\"", "") + chg).isEmpty(), "DriveService without a type fails");
        check(!serviceIssues(svc + drv.replace("\"location\"", "\"camera\"") + chg).isEmpty(), "DriveService with another type fails");
        check(!serviceIssues(svc + drv.replace("\"location\"", "\"location|camera\"") + chg).isEmpty(), "DriveService with an extra type fails");
        check(!serviceIssues(svc + drv.replace("/>", "android:process=\":p\" />") + chg).isEmpty(), "DriveService in its own process fails");
        check(!serviceIssues(svc + drv.replace("/>", "><intent-filter></intent-filter></service>") + chg).isEmpty(), "DriveService intent filter fails");
        // E3a (C2, C5, C6, X19): ChargeService is the third and last service: private, no filter, no own process, no type at all
        check(!serviceIssues(svc + drv).isEmpty(), "BackgroundWatch and DriveService alone fail (ChargeService is required)");
        check(!serviceIssues(svc + chg).isEmpty(), "ChargeService without DriveService fails");
        check(!serviceIssues(svc + drv + chg + chg).isEmpty(), "planted second ChargeService fails");
        check(!serviceIssues(svc + drv + chg + "<service android:name=\".Other\" android:exported=\"false\"/>").isEmpty(), "a fourth service fails");
        check(!serviceIssues(svc + drv + "<service android:name=\".Other\" android:exported=\"false\"/>").isEmpty(), "another service in place of ChargeService fails");
        check(!serviceIssues(svc + drv + chg.replace("false", "true")).isEmpty(), "exported ChargeService fails");
        check(!serviceIssues(svc + drv + chg.replace(" android:exported=\"false\"", "")).isEmpty(), "ChargeService without exported=false fails");
        check(!serviceIssues(svc + drv + chg.replace("/>", "android:process=\":p\" />")).isEmpty(), "ChargeService in its own process fails");
        check(!serviceIssues(svc + drv + chg.replace("/>", "><intent-filter></intent-filter></service>")).isEmpty(), "ChargeService intent filter fails");
        for (String type : new String[] {"location", "shortService", "dataSync", "camera", "location|dataSync"}) {
            check(!serviceIssues(svc + drv + chg.replace("/>", "android:foregroundServiceType=\"" + type + "\" />")).isEmpty(),
                    "a ChargeService typed " + type + " fails");
        }
        check(!serviceIssues(svc + drv.replace("\"location\"", "\"location|dataSync\"") + chg).isEmpty(), "DriveService stays one type, location");

        Map<String, String> ok = new TreeMap<>();
        String watch = "class BackgroundWatch extends Service { public int onStartCommand(Intent a, int b, int c) { "
                + "try { go(); } catch (Throwable t) { stopSelf(); } return START_NOT_STICKY; } "
                + "static boolean running() { return running; } }";
        String begin = "startService(new Intent(MainActivity.this, BackgroundWatch.class));";
        ok.put("BackgroundWatch.java", watch);
        ok.put("MainActivity.java", "class MainActivity extends Activity { " + begin + " }");
        eq(Collections.<String>emptyList(), foregroundStartIssues(ok));
        Map<String, String> second = new TreeMap<>(ok);
        second.put("MainActivity.java", ok.get("MainActivity.java") + " " + begin);
        check(!foregroundStartIssues(second).isEmpty(), "second startService fails");
        Map<String, String> elsewhere = new TreeMap<>(ok);
        elsewhere.put("Other.java", begin);
        check(!foregroundStartIssues(elsewhere).isEmpty(), "startService in another file fails");
        Map<String, String> inService = new TreeMap<>(ok);
        inService.put("MainActivity.java", "class MainActivity extends Activity { }");
        inService.put("BackgroundWatch.java", watch + " " + begin);
        check(!foregroundStartIssues(inService).isEmpty(), "startService in BackgroundWatch itself fails");
        Map<String, String> otherTarget = new TreeMap<>(ok);
        otherTarget.put("MainActivity.java", "startService(new Intent(MainActivity.this, Other.class));");
        check(!foregroundStartIssues(otherTarget).isEmpty(), "startService of another class fails");
        Map<String, String> none = new TreeMap<>(ok);
        none.put("MainActivity.java", "class MainActivity extends Activity { }");
        check(!foregroundStartIssues(none).isEmpty(), "no startService fails");
        Map<String, String> foreground = new TreeMap<>(ok);
        foreground.put("MainActivity.java", ok.get("MainActivity.java") + " ctx.startForegroundService(i);");
        check(!foregroundStartIssues(foreground).isEmpty(), "startForegroundService in MainActivity fails");
        foreground.put("MainActivity.java", ok.get("MainActivity.java"));
        foreground.put("BackgroundWatch.java", watch + " ctx.startForegroundService(i);");
        check(!foregroundStartIssues(foreground).isEmpty(), "startForegroundService in BackgroundWatch fails");
        Map<String, String> otherService = new TreeMap<>(ok);
        otherService.put("Other.java", "class Other extends Service { }");
        check(!foregroundStartIssues(otherService).isEmpty(), "a second Service class fails");
        Map<String, String> sticky = new TreeMap<>(ok);
        sticky.put("BackgroundWatch.java", watch.replace("START_NOT_STICKY", "x"));
        check(!foregroundStartIssues(sticky).isEmpty(), "missing START_NOT_STICKY fails");
        Map<String, String> literal = new TreeMap<>(ok);
        literal.put("BackgroundWatch.java", watch.replace("START_NOT_STICKY", "1"));
        check(!foregroundStartIssues(literal).isEmpty(), "return 1; fails");
        Map<String, String> extraReturn = new TreeMap<>(ok);
        extraReturn.put("BackgroundWatch.java", watch.replace("stopSelf();", "stopSelf(); return START_STICKY;"));
        check(!foregroundStartIssues(extraReturn).isEmpty(), "a second, different return in onStartCommand fails");
        Map<String, String> noHandler = new TreeMap<>(ok);
        noHandler.put("BackgroundWatch.java", "class BackgroundWatch extends Service { }");
        check(!foregroundStartIssues(noHandler).isEmpty(), "missing onStartCommand fails");
        Map<String, String> unscanned = new TreeMap<>(ok);
        unscanned.remove("BackgroundWatch.java");
        check(!foregroundStartIssues(unscanned).isEmpty(), "BackgroundWatch.java must be scanned");
    }

    static void manifest() throws IOException {
        String m = new String(Files.readAllBytes(probeDir.resolve("AndroidManifest.xml")), StandardCharsets.UTF_8)
                .replaceAll("(?s)<!--.*?-->", " ");
        Set<String> perms = new TreeSet<>();
        Matcher pm = Pattern.compile("<uses-permission[^>]*android:name=\"([^\"]+)\"").matcher(m);
        while (pm.find()) {
            perms.add(pm.group(1));
        }
        Set<String> expectedPerms = new TreeSet<>(Arrays.asList("android.permission.ACCESS_NETWORK_STATE", "android.permission.CAMERA",
                "android.permission.FOREGROUND_SERVICE", "android.permission.INTERNET",
                "android.permission.QUERY_ALL_PACKAGES", "android.permission.REQUEST_INSTALL_PACKAGES",
                "android.permission.ACCESS_FINE_LOCATION",
                "android.permission.ACCESS_COARSE_LOCATION", "android.permission.SYSTEM_ALERT_WINDOW"));
        eq(expectedPerms, perms);
        // build.sh checks the built APK against the same seven
        String build = new String(Files.readAllBytes(probeDir.resolve("build.sh")), StandardCharsets.UTF_8);
        Matcher bm = Pattern.compile("\\bexpected=\\(([^)]*)\\)").matcher(build);
        check(bm.find(), "build.sh lists the expected permissions");
        Set<String> buildPerms = new TreeSet<>();
        Matcher bp = Pattern.compile("'([^']+)'").matcher(bm.group(1));
        while (bp.find()) {
            buildPerms.add(bp.group(1));
        }
        eq(expectedPerms, buildPerms);
        eq(Collections.<String>emptyList(), serviceIssues(m));
        eq(Collections.<String>emptyList(), activityIssues(m));
        // X19: the activity set is exactly these five; one more, or one fewer, fails
        check(!activityIssues(m.replace("</application>", "<activity android:name=\"com.zkerhub.link.app.OtherActivity\" /></application>")).isEmpty(), "a sixth activity fails");
        check(!activityIssues(m.replace("com.zkerhub.link.app.ChargeActivity", "com.zkerhub.link.app.Other")).isEmpty(), "a missing ChargeActivity fails");
        check(!activityIssues(m.replace("com.zkerhub.link.app.CorrectionsActivity", "com.zkerhub.link.app.Other")).isEmpty(), "a swapped activity fails");
        // S61: one launcher icon, on the Speed Limit screen; the probe screen stays declared and exported without it
        eq(1, count(m, "android.intent.category.LAUNCHER"));
        Matcher launcher = Pattern.compile("<activity\\b[^>]*?android:name=\"([^\"]+)\"[^>]*>\\s*<intent-filter>(?:(?!</activity>).)*?"
                + "android.intent.category.LAUNCHER", Pattern.DOTALL).matcher(m);
        check(launcher.find() && launcher.group(1).equals("com.zkerhub.link.app.SpeedLimitActivity"), "the one LAUNCHER is SpeedLimitActivity");
        check(m.contains("android:label=\"Zker Hub Link\""), "the application label is Zker Hub Link");
        check(Pattern.compile("<activity android:name=\"com\\.zkerhub\\.link\\.readings\\.MainActivity\"[^>]*android:exported=\"true\"").matcher(m).find(), "MainActivity stays exported");
        for (String part : new String[] {"<receiver", "BOOT_COMPLETED", "android:persistent",
                "sharedUserId", "<uses-permission-sdk"}) {
            check(!m.contains(part), "manifest must not contain " + part);
        }
        eq(1, count(m, "<provider"));
        check(Pattern.compile("<provider\\b[^>]*android:name=\"com\\.zkerhub\\.link\\.app\\.ApkFileProvider\"[^>]*android:exported=\"false\"[^>]*android:grantUriPermissions=\"true\"",
                Pattern.DOTALL).matcher(m).find(), "only ApkFileProvider is declared, unexported, with grantUriPermissions");
        check(m.contains("android:allowBackup=\"false\"") && m.contains("android:usesCleartextTraffic=\"false\""), "backup and cleartext off");
        check(!m.contains("android:debuggable=\"true\""), "manifest must not hardcode debuggable=true");
        Set<String> queried = new HashSet<>();
        Matcher qm = Pattern.compile("<package android:name=\"([^\"]+)\"").matcher(m);
        while (qm.find()) {
            queried.add(qm.group(1));
        }
        eq(new HashSet<>(Arrays.asList(Probes.KNOWN_PACKAGES)), queried);
    }

    /* ------------------------------------------------------------------ probe 0.5.0 */

    public static Object getCarManager(String service) {
        return "manager:" + service;
    }

    /** Source-rule helper: the string literals in allowsBackgroundWatch. */
    static Set<String> backgroundWatchIds(String guidedCode) {
        Matcher am = Pattern.compile("allowsBackgroundWatch\\(Step step\\)\\s*\\{(.*?)\\n    \\}", Pattern.DOTALL).matcher(guidedCode);
        check(am.find(), "allowsBackgroundWatch found in source");
        Set<String> literals = new TreeSet<>();
        Matcher lm = Pattern.compile("\"([^\"]*)\"").matcher(am.group(1));
        while (lm.find()) {
            literals.add(lm.group(1));
        }
        return literals;
    }

    private static int countReads(String capture, String endpoint) {
        return count(capture, "\"endpoint\":\"" + endpoint + "\"");
    }

    /** The three numbers of the drive step's dropped-count line. */
    private static int[] droppedCounts(String capture) {
        Matcher m = Pattern.compile("\"endpoint\":\"probe:driveDropped\".*?\"after\":\"(\\d+)/(\\d+)/(\\d+)\"").matcher(capture);
        check(m.find(), "the drive step wrote its dropped count");
        return new int[] {Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3))};
    }

    static final int DRIVE = 7;

    static void driveStep() throws Exception {
        GuidedSession.Step drive = GuidedSession.STEPS.get(DRIVE);
        eq("drive", drive.id);
        eq("Drive: watch everything", drive.title);
        check(drive.drive && drive.driving && !drive.explore && !drive.chargeWatch && drive.maxMs == 300_000, "drive step flags");
        check(drive.maxMs == GuidedSession.DEFAULT_WATCH_MS, "the default watch length equals the drive limit (D3)");
        check(drive.instruction.contains("Run all checks") && drive.instructionFor(300_000).contains("after 5 minutes")
                && drive.instruction.contains("speed-limit signs"), "drive text");
        eq(Arrays.asList("Saw speed signs", "No signs on the route", "Skipped"), drive.answers);
        check(GuidedSession.allowsBackgroundWatch(drive), "drive has the background watch (D2)");
        check(BackgroundWatch.contentText(drive.title, 300_000).contains("Drive: watch everything"), "notification names the step (D2)");
        for (GuidedSession.Step s : GuidedSession.STEPS) {
            check(s.drive == "drive".equals(s.id), "only the drive step is a drive step: " + s.id);
            // G6 / item 5: the 1000 ms gap is the drive step's alone
            eq(s.drive ? 1000L : 500L, GuidedSession.pollMsFor(s));
        }
        eq(500L, GuidedSession.POLL_MS);
        // A planted ninth step id in allowsBackgroundWatch changes the set (item 29)
        String src = code(probeDir.resolve("src/com/zkerhub/link/readings/GuidedSession.java"));
        Set<String> eight = new TreeSet<>(Arrays.asList("acLimit", "drive", "everyValue", "explore", "factory360", "navSweep", "rawCapture", "regenSweep", "sentry", "signSpeed", "turnSignal"));
        eq(eight, backgroundWatchIds(src));
        check(!eight.equals(backgroundWatchIds(src.replace("\"drive\".equals(step.id)", "\"drive\".equals(step.id) || \"gear\".equals(step.id)"))),
                "a planted ninth id is seen");
        // Polls are scheduled with a fixed delay (the next cycle starts after the previous ends); the limit has its own thread
        check(src.contains("scheduleWithFixedDelay") && !src.contains("scheduleAtFixedRate"), "fixed delay between cycles (D5)");
        check(src.contains("limitTimer.schedule(") && src.contains("executor.shutdownNow()"), "limit on its own timer; poll executor shut down now (G4)");
        // The drive step needs the support check first (D1): the screen disables Start and the handler refuses
        String main = code(probeDir.resolve("src/com/zkerhub/link/readings/MainActivity.java"));
        check(Pattern.compile("if \\(step\\.drive && Probes\\.readable\\.isEmpty\\(\\)\\) \\{\\s*live\\.setText\\([^;]*\\);\\s*return;").matcher(main).find(),
                "Start refuses without the support check");
        check(main.contains("needsChecks") && main.contains("startButton.setEnabled(false)"), "Start is disabled without the support check");
    }

    private static List<VehicleSignals.Signal> signals(int n, int signFrom, int signTo) {
        List<VehicleSignals.Signal> many = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            String name = i >= signFrom && i < signTo ? "IFeature.FUNC_TRAFFIC_SIGN_" + i : "IFeature.SETTING_FUNC_" + i;
            many.add(new VehicleSignals.Signal(name, VehicleSignals.Kind.FUNCTION, 0x20000000 + i, 0, name));
        }
        return many;
    }

    static void driveNavHudFirst() throws Exception {
        // S143: INavigation and IHUD values at the very end of 3,529 are still watched, behind the sign names only
        List<VehicleSignals.Signal> many = signals(3529 - 12, 100, 103);
        for (int i = 0; i < 6; i++) {
            String n = (i < 3 ? "INavigation.FUNC_X_" : "IHUD.SETTING_FUNC_X_") + i;
            many.add(new VehicleSignals.Signal(n, VehicleSignals.Kind.FUNCTION, 0x30000000 + i, 0, n));
        }
        for (String n : new String[] {"IOther.FUNC_NAVI_A", "IOther.FUNC_GUIDANCE_B", "IOther.FUNC_HUD_C"}) {
            many.add(new VehicleSignals.Signal(n, VehicleSignals.Kind.FUNCTION, 0x31000000 + many.size(), 0, n));
        }
        many.add(new VehicleSignals.Signal("IHUD.Y", VehicleSignals.Kind.FUNCTION, 0x32000000, 0, "y"));
        many.add(new VehicleSignals.Signal("INavigation.Z", VehicleSignals.Kind.FUNCTION, 0x32000001, 0, "z"));
        many.add(new VehicleSignals.Signal("IHUD.EXCLUDED", VehicleSignals.Kind.FUNCTION, 0x32000002, 0, "e"));
        eq(3529, many.size());
        Set<String> exclude = Collections.singleton(many.get(many.size() - 1).endpoint());
        List<VehicleSignals.Signal> out = Probes.driveSignals(many, exclude);
        eq(3528, out.size());   // S175: every readable value, minus the one excluded
        int first = 0;
        for (VehicleSignals.Signal s : out.subList(0, 14)) {
            first += Probes.isFirstWatched(s.key) ? 1 : 0;
        }
        eq(14, first);
        for (int i = 0; i < 3; i++) {
            check(out.get(i).key.contains("TRAFFIC_SIGN"), "sign names first: " + out.get(i).key);
        }
        check(!Probes.isFirstWatched(out.get(14).key), "then the rest");
        check(!out.contains(many.get(many.size() - 1)), "excluded is dropped");

        // Snapshot: every IHUD value, only reads
        EcarxReader reader = new EcarxReader();
        List<GuidedSession.Watch> snap = Probes.hudSnapshot(reader, many);
        eq(5, snap.size());   // 3 + IHUD.Y + IHUD.EXCLUDED (the snapshot reads all of them)
        for (GuidedSession.Watch w : snap) {
            check(!w.quiet && !w.sign, "snapshot watch is a plain read");
        }
        Capture c = new Capture(0, "t");
        GuidedSession g = new GuidedSession(c, () -> 1000L);
        g.snapshotAtStart(snap);
        g.start(DRIVE, Collections.<GuidedSession.Watch>emptyList(), null);
        String line = GuidedSession.SNAPSHOT_PREFIX + snap.get(0).endpoint;
        for (int i = 0; i < 200 && !c.toJsonLines(Capture.Profile.FULL, 2000L).contains(line); i++) {
            Thread.sleep(10);
        }
        check(c.toJsonLines(Capture.Profile.FULL, 2000L).contains(line), "begin() writes the snapshot line, labelled");
        check(Probes.isHudClass("IHud.HUD_FUNC_THEME_MODE") && Probes.isHudClass("IHUD.X") && !Probes.isHudClass("INavigation.X"), "HUD class ignores case");
        check(Probes.isFirstWatched("IHud.HUD_FUNC_THEME_MODE"), "IHud value is watched first");
        String main = code(probeDir.resolve("src/com/zkerhub/link/readings/MainActivity.java"));
        check(main.replaceAll("\\s+", " ").contains("if (step.drive) { guided.snapshotAtStart(Probes.hudSnapshot(reader, Probes.readable));"), "MainActivity arms the drive-step snapshot");
        g.stop("Skipped");
        String probes = code(probeDir.resolve("src/com/zkerhub/link/readings/Probes.java"));
        check(!probes.contains("setFunctionValue") && !probes.contains(".set("), "no set call in Probes");
    }

    static void driveWatchSet() {
        // D6 / item 3: sign names sit at index 3200 of 3500, past the 3000 cut, and are still watched, first
        List<VehicleSignals.Signal> many = signals(3500, 3200, 3210);
        Set<String> exclude = Collections.singleton(many.get(0).endpoint());
        List<VehicleSignals.Signal> out = Probes.driveSignals(many, exclude);
        eq(3499, out.size());   // S175: no cut in the drive step
        for (int i = 0; i < 10; i++) {
            check(out.get(i).key.contains("TRAFFIC_SIGN"), "sign names first: " + out.get(i).key);
        }
        check(!out.get(10).key.contains("TRAFFIC_SIGN") && !out.contains(many.get(0)), "then the rest, minus the excluded");
        eq(50, Probes.driveSignals(signals(50, 0, 0), Collections.<String>emptySet()).size());
        for (String n : new String[] {"TRAFFIC_SIGN", "TSI", "TSR", "SPEED_LIMIT", "ROAD_SIGH", "ROAD_SPEED", "NAVI_MAP", "HZN",
                "ELECTRONIC_EYE", "INTERVAL_CAMERA"}) {
            check(Probes.isSignName("IX.SETTING_FUNC_" + n + "_1"), "sign pattern " + n);
        }
        check(!Probes.isSignName("IX.SETTING_FUNC_WINDOW_FRONT"), "not a sign name");

        // The watch set: fixed signals first (first values logged), then the wide set (quiet), raw speed not duplicated
        EcarxReader reader = new EcarxReader();
        GuidedSession.Step drive = GuidedSession.STEPS.get(DRIVE);
        List<GuidedSession.Watch> fixed = GuidedSession.watchesFor(reader, drive, null);
        List<VehicleSignals.Signal> readable = new ArrayList<>(signals(100, 5, 8));
        readable.add(VehicleSignals.ALL.get(2));   // raw speed, as the support check would list it
        readable.add(VehicleSignals.ALL.get(0));   // gear, already a fixed signal
        List<GuidedSession.Watch> w = Probes.driveWatches(reader, fixed, readable);
        eq(fixed.size() + 100, w.size());
        for (int i = 0; i < w.size(); i++) {
            check(w.get(i).quiet == (i >= fixed.size()), "fixed watches log first values, the wide set doesn't: " + i);
            check(!w.get(i).endpoint.equals("ecarx:sensorValue:0x00100100"), "raw speed is never watched in the drive step");
        }
        int signs = 0;
        for (GuidedSession.Watch x : w) {
            signs += x.sign ? 1 : 0;
        }
        eq(3, signs);
        // Item 1: the first poll writes exactly the fixed signals' first values
        Capture c = new Capture(0, "t");
        GuidedSession g = new GuidedSession(c, () -> 1000L);
        g.start(DRIVE, Collections.<GuidedSession.Watch>emptyList(), null);
        g.poll("drive", w);
        eq(VehicleSignals.ALL.size(), g.totalReads());
        g.stop("Skipped");
    }

    static void driveFloodGuard() {
        // D4: one endpoint changes 150 times: 30 lines, 120 dropped; a sign endpoint gets 100 lines; said once at the end
        Capture c = new Capture(0, "t");
        final long[] now = {1000};
        final int[] n = {0};
        GuidedSession g = new GuidedSession(c, () -> now[0]);
        List<GuidedSession.Watch> w = new ArrayList<>();
        w.add(new GuidedSession.Watch("ecarx:function:0x20000001", () -> new EcarxReader.Reading("v" + n[0], null, 0), true, false));
        w.add(new GuidedSession.Watch("ecarx:function:0x20000002", () -> new EcarxReader.Reading("s" + n[0], null, 0), true, true));
        g.start(DRIVE, Collections.<GuidedSession.Watch>emptyList(), null);
        for (n[0] = 0; n[0] <= 150; n[0]++) {
            now[0] += 1000;
            g.poll("drive", w);
        }
        g.stop("Saw speed signs");
        String out = c.toJsonLines(Capture.Profile.SUMMARY, 999_999);
        eq(30, countReads(out, "ecarx:function:0x20000001"));
        eq(100, countReads(out, "ecarx:function:0x20000002"));   // the sign group's own cap
        int[] d = droppedCounts(out);
        eq(2, d[0]);
        eq(170, d[1]);   // 120 + 50
        eq(0, d[2]);
        check(out.indexOf("probe:driveDropped") < out.indexOf("\"answer\":\"Saw speed signs\""), "dropped count comes before the end marker");

        // D10 / D11 / item 2: 200 jittering readings fill MAX_READS; later sign changes are still logged
        c = new Capture(0, "t");
        final long[] now2 = {1000};
        final int[] round = {0};
        g = new GuidedSession(c, () -> now2[0]);
        w = new ArrayList<>();
        for (int i = 0; i < 200; i++) {
            w.add(new GuidedSession.Watch("ecarx:function:" + VehicleSignals.hex(0x20001000 + i),
                    () -> new EcarxReader.Reading("r" + round[0], null, 0), true, false));
        }
        w.add(new GuidedSession.Watch("ecarx:function:0x20009999", () -> new EcarxReader.Reading("sign" + round[0], null, 0), true, true));
        g.start(DRIVE, Collections.<GuidedSession.Watch>emptyList(), null);
        for (round[0] = 0; round[0] < 40; round[0]++) {
            now2[0] += 1000;
            g.poll("drive", w);
        }
        check(g.totalReads() > GuidedSession.MAX_READS, "the sign group wrote past MAX_READS: " + g.totalReads());
        check(g.totalReads() <= GuidedSession.MAX_READS + GuidedSession.DRIVE_SIGN_RESERVE, "reserve is bounded: " + g.totalReads());
        g.stop("Skipped");
        out = c.toJsonLines(Capture.Profile.SUMMARY, 999_999);
        eq(39, countReads(out, "ecarx:function:0x20009999"));
        d = droppedCounts(out);   // written although MAX_READS was full
        check(d[2] > 3000, "changes capped by MAX_READS are counted: " + d[2]);
        check(g.totalReads() <= GuidedSession.MAX_READS + GuidedSession.DRIVE_SIGN_RESERVE, "still within the reserve after the end line");

        // H4: the reserve is filled by many sign endpoints; the total stops one short, the end line takes the last slot
        c = new Capture(0, "t");
        final long[] now3 = {1000};
        final int[] round3 = {0};
        g = new GuidedSession(c, () -> now3[0]);
        w = new ArrayList<>();
        for (int i = 0; i < 200; i++) {
            w.add(new GuidedSession.Watch("ecarx:function:" + VehicleSignals.hex(0x20001000 + i),
                    () -> new EcarxReader.Reading("r" + round3[0], null, 0), true, false));
        }
        g.start(DRIVE, Collections.<GuidedSession.Watch>emptyList(), null);
        for (round3[0] = 0; round3[0] < 40; round3[0]++) {
            now3[0] += 1000;
            g.poll("drive", w);
        }
        eq(GuidedSession.MAX_READS, g.totalReads());
        List<GuidedSession.Watch> signs = new ArrayList<>();
        for (int i = 0; i < GuidedSession.DRIVE_SIGN_RESERVE + 200; i++) {
            signs.add(new GuidedSession.Watch("ecarx:function:" + VehicleSignals.hex(0x20100000 + i),
                    () -> new EcarxReader.Reading("sign" + round3[0], null, 0), true, true));
        }
        now3[0] += 1000;
        g.poll("drive", signs);   // first sight is quiet: the values change on the second poll
        round3[0]++;
        now3[0] += 1000;
        g.poll("drive", signs);
        eq(GuidedSession.MAX_READS + GuidedSession.DRIVE_SIGN_RESERVE - 1, g.totalReads());   // one slot stays free
        g.stop("Skipped");
        check(g.totalReads() <= GuidedSession.MAX_READS + GuidedSession.DRIVE_SIGN_RESERVE, "end line fits: " + g.totalReads());
        check(c.toJsonLines(Capture.Profile.SUMMARY, 999_999).contains("probe:driveDropped"), "the dropped count was written");

        // Other steps keep the plain cap and write no dropped count
        c = new Capture(0, "t");
        g = new GuidedSession(c, () -> 1000L);
        g.start(0, Collections.<GuidedSession.Watch>emptyList(), null);
        final int[] k = {0};
        List<GuidedSession.Watch> plain = Collections.singletonList(new GuidedSession.Watch("gear", () -> new EcarxReader.Reading("v" + k[0], null, 0)));
        for (k[0] = 0; k[0] < 100; k[0]++) {
            g.poll("gear", plain);
        }
        eq(100, g.totalReads());
        g.answer("Yes");
        check(!c.toJsonLines(Capture.Profile.SUMMARY, 5).contains("driveDropped"), "only the drive step writes a dropped count");
    }

    static void driveTimers() throws Exception {
        // D5: polls never overlap, and the next cycle starts a full gap after the previous one ended
        Capture c = new Capture(0, "t");
        GuidedSession g = new GuidedSession(c, System::currentTimeMillis);
        final java.util.concurrent.atomic.AtomicInteger inside = new java.util.concurrent.atomic.AtomicInteger();
        final java.util.concurrent.atomic.AtomicInteger most = new java.util.concurrent.atomic.AtomicInteger();
        final List<long[]> cycles = Collections.synchronizedList(new ArrayList<long[]>());
        GuidedSession.Source slow = () -> {
            long start = System.nanoTime();
            most.accumulateAndGet(inside.incrementAndGet(), Math::max);
            try {
                Thread.sleep(120);
            } catch (InterruptedException ignored) {
                // step ended
            }
            inside.decrementAndGet();
            cycles.add(new long[] {start, System.nanoTime()});
            return new EcarxReader.Reading("x", null, 0);
        };
        g.startUnchecked(DRIVE, Collections.singletonList(new GuidedSession.Watch("slow", slow)), null, null, 80, 800);
        long until = System.nanoTime() + 3_000_000_000L;
        while (g.running() && System.nanoTime() < until) {
            Thread.sleep(20);
        }
        check(!g.running(), "the step ended by itself");
        eq("timeout", g.lastEnd());
        eq(1, most.get());
        check(cycles.size() >= 3, "several cycles ran: " + cycles.size());
        for (int i = 0; i + 1 < cycles.size(); i++) {
            long gapMs = (cycles.get(i + 1)[0] - cycles.get(i)[1]) / 1_000_000;
            check(gapMs >= 60, "next cycle starts after the gap: " + gapMs + " ms");
        }

        // D13 / item 6 / G4: a read that never returns can't keep the step alive past its limit; works for every step
        for (int step : new int[] {DRIVE, 0}) {
            c = new Capture(0, "t");
            g = new GuidedSession(c, System::currentTimeMillis);
            final java.util.concurrent.CountDownLatch release = new java.util.concurrent.CountDownLatch(1);
            final java.util.concurrent.atomic.AtomicBoolean interrupted = new java.util.concurrent.atomic.AtomicBoolean();
            final java.util.concurrent.atomic.AtomicInteger finished = new java.util.concurrent.atomic.AtomicInteger();
            final java.util.concurrent.atomic.AtomicInteger timeouts = new java.util.concurrent.atomic.AtomicInteger();
            final java.util.concurrent.CountDownLatch started = new java.util.concurrent.CountDownLatch(1);
            GuidedSession.Source stuck = () -> {
                started.countDown();
                try {
                    release.await(10, java.util.concurrent.TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    interrupted.set(true);
                }
                return new EcarxReader.Reading("x", null, 0);
            };
            long t0 = System.nanoTime();
            g.startUnchecked(step, Collections.singletonList(new GuidedSession.Watch("stuck", stuck)), new GuidedSession.Listener() {
                @Override
                public void onPoll(String stepId, int changes, long elapsedMs) {
                }

                @Override
                public void onChange(String stepId, String endpoint, String before, String after, long sinceMarkerMs) {
                }

                @Override
                public void onTimeout(String stepId) {
                    timeouts.incrementAndGet();
                }
            }, finished::incrementAndGet, 50, 1000);
            until = System.nanoTime() + 5_000_000_000L;
            while (g.running() && System.nanoTime() < until) {
                Thread.sleep(20);
            }
            long ms = (System.nanoTime() - t0) / 1_000_000;
            check(!g.running() && ms < 2000, "step " + step + " ended at its limit despite a stuck read: " + ms + " ms");
            eq("timeout", g.lastEnd());
            eq(1, finished.get());   // D7: the finish chain runs once
            until = System.nanoTime() + 2_000_000_000L;
            while (timeouts.get() == 0 && System.nanoTime() < until) {
                Thread.sleep(10);
            }
            eq(1, timeouts.get());
            until = System.nanoTime() + 2_000_000_000L;
            while (!interrupted.get() && System.nanoTime() < until) {
                Thread.sleep(10);
            }
            check(started.getCount() == 0, "the stuck read started before the limit fired");
            check(interrupted.get(), "the stuck poll thread was shut down now");
            g.stop("again");
            eq(1, finished.get());
            release.countDown();
        }
    }

    private static final class RecordingSink implements MapBroadcasts.Sink {
        final List<String> lines = new ArrayList<>();
        int repeats;

        @Override
        public void line(String endpoint, String before, String value) {
            lines.add(endpoint + " | " + value);
        }

        @Override
        public void repeat() {
            repeats++;
        }
    }

    private static Set<String> keysOf(String line) {
        Set<String> keys = new TreeSet<>();
        for (String part : line.split("; ")) {
            if (part.contains("=")) {
                keys.add(part.substring(0, part.indexOf('=')));
            }
        }
        return keys;
    }

    private static MapBroadcasts.Sink sinkOf(final GuidedSession session) {
        return new MapBroadcasts.Sink() {
            @Override
            public void line(String endpoint, String before, String value) {
                session.broadcastLine(endpoint, before, value);
            }

            @Override
            public void repeat() {
                session.broadcastRepeat();
            }
        };
    }

    static void mapBroadcasts() throws IOException {
        // D8 / item 10: places, routes and people are dropped by key, case-insensitively; only plain values are kept
        Map<String, Object> extras = new java.util.HashMap<>();
        String[] dropped = {"CAR_LATITUDE", "CAR_LONGITUDE", "ENDPOI_ADDRESS", "CUR_ROAD_NAME", "DESTINATION", "CITY", "COORD", "X", "Y",
                "lng", "poi_info", "phone", "location", "address", "car_latitude", "NEXT_ROAD_NAME", "UserId", "ENDPOI_NAME", "adcode"};
        for (String k : dropped) {
            extras.put(k, "secret");
        }
        extras.put("LIMITED_SPEED", 60);
        extras.put("KEY_TYPE", 10001);
        extras.put("EXTRA_STATE", true);
        extras.put("ROUTE_REMAIN_DIS", 1200L);
        extras.put("NESTED", new java.util.HashMap<String, Object>());
        extras.put("EMBEDDED", "{\"lat\": 1}");
        extras.put("ARRAY_TEXT", " [1, 2]");
        extras.put("BIG_TEXT", new String(new char[400]).replace('\0', 'a'));
        String line = MapBroadcasts.format(extras);
        eq(new TreeSet<>(Arrays.asList("BIG_TEXT", "EXTRA_STATE", "KEY_TYPE", "LIMITED_SPEED", "ROUTE_REMAIN_DIS")), keysOf(line));
        check(!line.contains("secret"), "no private value leaks");
        check(line.contains("BIG_TEXT=" + new String(new char[200]).replace('\0', 'a') + "…"), "values are cut at 200 characters");
        check(line.length() <= MapBroadcasts.MAX_LINE_CHARS + 1, "line is capped: " + line.length());
        eq("", MapBroadcasts.format(null));

        // Tap: only the listed action, repeats are counted not written, nothing throws
        RecordingSink sink = new RecordingSink();
        MapBroadcasts.Tap tap = new MapBroadcasts.Tap(sink);
        String action = MapBroadcasts.ACTIONS.get(0);
        tap.accept("OTHER_ACTION", extras);
        tap.accept(null, extras);
        eq(0, sink.lines.size());
        tap.accept(action, Collections.<String, Object>singletonMap("KEY_TYPE", 1));
        tap.accept(action, Collections.<String, Object>singletonMap("KEY_TYPE", 1));
        tap.accept(action, Collections.<String, Object>singletonMap("KEY_TYPE", 2));
        eq(Arrays.asList("broadcast:" + action + " | KEY_TYPE=1", "broadcast:" + action + " | KEY_TYPE=2"), sink.lines);
        eq(1, sink.repeats);
        tap.accept(action, new java.util.HashMap<String, Object>() {
            @Override
            public Set<Map.Entry<String, Object>> entrySet() {
                throw new IllegalStateException("unreadable extras");
            }
        });   // must not throw (item 9)
        tap.close();
        tap.accept(action, Collections.<String, Object>singletonMap("KEY_TYPE", 3));
        eq(2, sink.lines.size());   // item 8: nothing after the tap ends

        // D7: stop unregisters exactly once, from any number of calls, and never throws
        final int[] calls = {0};
        MapBroadcasts mb = new MapBroadcasts(new MapBroadcasts.Tap(sink), () -> {
            calls[0]++;
            throw new IllegalStateException("already unregistered");
        });
        mb.stop();
        mb.stop();
        eq(1, calls[0]);

        // D9 / item 11: 400 distinct broadcasts: 300 lines, 100 counted; they count against MAX_READS and stop with the step
        Capture c = new Capture(0, "t");
        final GuidedSession g1 = new GuidedSession(c, () -> 1000L);
        g1.start(DRIVE, Collections.<GuidedSession.Watch>emptyList(), null);
        MapBroadcasts.Tap real = new MapBroadcasts.Tap(sinkOf(g1));
        for (int i = 0; i < 400; i++) {
            real.accept(action, Collections.<String, Object>singletonMap("SEQ", i));
        }
        real.accept(action, Collections.<String, Object>singletonMap("SEQ", 399));
        eq(300, g1.totalReads());
        g1.stop("Skipped");
        String out = c.toJsonLines(Capture.Profile.SUMMARY, 5);
        eq(300, countReads(out, "broadcast:" + action));
        check(out.contains("\"endpoint\":\"probe:broadcastDropped\"") && out.contains("\"after\":\"100/1\""), "over-cap and repeats counted");
        check(!g1.broadcastLine("broadcast:" + action, null, "late"), "no lines after the step ended");
        eq(302, g1.totalReads());   // 300 broadcasts + the two end lines

        // MAX_READS full: a broadcast is refused and counted
        c = new Capture(0, "t");
        final int[] r2 = {0};
        final GuidedSession g2 = new GuidedSession(c, () -> 1000L);
        g2.start(DRIVE, Collections.<GuidedSession.Watch>emptyList(), null);
        List<GuidedSession.Watch> flood = new ArrayList<>();
        for (int i = 0; i < 200; i++) {
            flood.add(new GuidedSession.Watch("ecarx:function:" + VehicleSignals.hex(0x20001000 + i),
                    () -> new EcarxReader.Reading("r" + r2[0], null, 0), true, false));
        }
        for (r2[0] = 0; r2[0] < 25; r2[0]++) {
            g2.poll("drive", flood);
        }
        eq(GuidedSession.MAX_READS, g2.totalReads());
        check(!g2.broadcastLine("broadcast:x", null, "v"), "broadcasts count against MAX_READS");
        eq(GuidedSession.MAX_READS, g2.totalReads());
        g2.stop("Skipped");
        check(c.toJsonLines(Capture.Profile.SUMMARY, 5).contains("\"after\":\"1/0\""), "the refused broadcast is counted");

        // Item 9 and 12 at the source: the receiver body is guarded, the registration is exported on 33+, started inside a try
        String code = code(probeDir.resolve("src/com/zkerhub/link/readings/MapBroadcasts.java"));
        String mainCode = code(probeDir.resolve("src/com/zkerhub/link/readings/MainActivity.java"));
        check(Pattern.compile("onReceive\\([^)]*\\)\\s*\\{\\s*try \\{.*?\\} catch \\(Throwable ignored\\)", Pattern.DOTALL).matcher(code).find(),
                "onReceive is wrapped in try/catch Throwable");
        check(code.contains("Build.VERSION.SDK_INT >= 33 ? Context.RECEIVER_EXPORTED : 0"), "exported receiver on Android 13+");
        check(Pattern.compile("try \\{\\s*tap\\[0\\] = MapBroadcasts\\.start\\(").matcher(mainCode).find(), "registration is inside a try");
        // Item 7: unregistering has its own try, so the watch below still stops
        check(Pattern.compile("try \\{\\s*if \\(tap\\[0\\] != null\\) \\{\\s*tap\\[0\\]\\.stop\\(\\);\\s*\\}\\s*\\} catch \\(Throwable ignored\\) \\{[^}]*\\}\\s*if \\(events != null\\) \\{\\s*endWatch\\(events\\);")
                .matcher(mainCode).find(), "the finish chain stops the tap in its own try, then the watch");
        // G7: the tap never calls the sink (which takes the session's lock) while holding its own lock
        for (String block : lockBlocks(code, "synchronized (this)")) {
            check(!block.contains("sink."), "the sink is called outside the tap's lock");
        }
    }

    /** What breaks the receiver rules: exactly one registration, in MapBroadcasts, paired, actions only from the constant. */
    static List<String> receiverIssues(Map<String, String> codeByFile) {
        List<String> issues = new ArrayList<>();
        int registrations = 0;
        for (Map.Entry<String, String> e : codeByFile.entrySet()) {
            Matcher m = Pattern.compile("(?<!un)registerReceiver\\w*\\(").matcher(e.getValue());
            while (m.find()) {
                registrations++;
                if (!m.group().equals("registerReceiver(")) {
                    issues.add(e.getKey() + " registers for another user: " + m.group());
                }
                if (!e.getKey().equals("MapBroadcasts.java")) {
                    issues.add(e.getKey() + " registers a receiver");
                }
            }
        }
        if (registrations != 1) {
            issues.add("registerReceiver must appear exactly once, found " + registrations);
        }
        String tap = codeByFile.get("MapBroadcasts.java");
        if (tap == null) {
            issues.add("MapBroadcasts.java is not scanned");
            return issues;
        }
        if (count(tap, "unregisterReceiver(") != 1) {
            issues.add("the registration needs exactly one unregisterReceiver");
        }
        if (Pattern.compile("addAction\\(\\s*\"").matcher(tap).find() || Pattern.compile("new IntentFilter\\(\\s*[^)\\s]").matcher(tap).find()) {
            issues.add("actions must come from MapBroadcasts.ACTIONS, not a literal");
        }
        if (!Pattern.compile("for \\(String action : ACTIONS\\) \\{\\s*filter\\.addAction\\(action\\);").matcher(tap).find()) {
            issues.add("the filter must be built from ACTIONS");
        }
        if (count(tap, "addAction(") != 1) {
            issues.add("exactly one addAction expected");
        }
        if (count(tap, "AUTONAVI_STANDARD_BROADCAST_SEND") != 1) {
            issues.add("the action list is one constant");
        }
        if (!tap.contains("RECEIVER_EXPORTED")) {
            issues.add("the receiver must be exported on Android 13+");
        }
        return issues;
    }

    static void receiverRules() throws IOException {
        Map<String, String> ok = new TreeMap<>();
        for (Path p : sources()) {
            ok.put(p.getFileName().toString(), code(p));
        }
        eq(Collections.<String>emptyList(), receiverIssues(ok));
        String tapCode = ok.get("MapBroadcasts.java");
        // D7 / item 13: planted violations fail
        Map<String, String> second = new TreeMap<>(ok);
        second.put("Other.java", "ctx.registerReceiver(r, f, 0);");
        check(!receiverIssues(second).isEmpty(), "a second registration in another file fails");
        Map<String, String> twice = new TreeMap<>(ok);
        twice.put("MapBroadcasts.java", tapCode + " ctx.registerReceiver(r, f, 0);");
        check(!receiverIssues(twice).isEmpty(), "a second registration in the same file fails");
        Map<String, String> asUser = new TreeMap<>(ok);
        asUser.put("MapBroadcasts.java", tapCode.replace("context.registerReceiver(", "context.registerReceiverAsUser("));
        check(!receiverIssues(asUser).isEmpty(), "registerReceiverAsUser fails");
        Map<String, String> forAll = new TreeMap<>(ok);
        forAll.put("MapBroadcasts.java", tapCode.replace("context.registerReceiver(", "context.registerReceiverForAllUsers("));
        check(!receiverIssues(forAll).isEmpty(), "registerReceiverForAllUsers fails");
        Map<String, String> unpaired = new TreeMap<>(ok);
        unpaired.put("MapBroadcasts.java", tapCode.replace("unregisterReceiver(", "dropReceiver("));
        check(!receiverIssues(unpaired).isEmpty(), "no unregisterReceiver fails");
        Map<String, String> literal = new TreeMap<>(ok);
        literal.put("MapBroadcasts.java", tapCode.replace("filter.addAction(action);", "filter.addAction(\"android.intent.action.BOOT_COMPLETED\");"));
        check(!receiverIssues(literal).isEmpty(), "an action literal fails");
        Map<String, String> filterLiteral = new TreeMap<>(ok);
        filterLiteral.put("MapBroadcasts.java", tapCode.replace("new IntentFilter()", "new IntentFilter(\"x\")"));
        check(!receiverIssues(filterLiteral).isEmpty(), "an IntentFilter action literal fails");
        Map<String, String> notExported = new TreeMap<>(ok);
        notExported.put("MapBroadcasts.java", tapCode.replace("RECEIVER_EXPORTED", "RECEIVER_NOT_EXPORTED"));
        check(!receiverIssues(notExported).isEmpty(), "dropping the export flag fails");
        // No receiver in the manifest, ever
        String manifest = new String(Files.readAllBytes(probeDir.resolve("AndroidManifest.xml")), StandardCharsets.UTF_8);
        check(!manifest.contains("<receiver"), "no manifest receiver");
    }

    /* ---- car properties */

    private static final class FakeCarBackend implements CarPropertiesReader.Backend {
        final List<CarPropertiesReader.Prop> props = new ArrayList<>();
        final Map<Integer, Object> values = new java.util.HashMap<>();
        final Set<Integer> needsPermission = new HashSet<>();
        final List<Integer> readIds = new ArrayList<>();
        SecurityException listFails;
        long now;
        long msPerRead;

        void add(int id, String name, Class<?> type, int areas, Object value) {
            int[] a = new int[areas];
            for (int i = 0; i < areas; i++) {
                a[i] = 1 << i;
            }
            props.add(new CarPropertiesReader.Prop(id, name, type, a));
            values.put(id, value);
        }

        @Override
        public List<CarPropertiesReader.Prop> list() {
            if (listFails != null) {
                throw listFails;
            }
            return props;
        }

        @Override
        public Object read(CarPropertiesReader.Prop p, int area) {
            now += msPerRead;
            readIds.add(p.id);
            if (needsPermission.contains(p.id)) {
                throw new SecurityException("needs CAR_POWERTRAIN");
            }
            return values.get(p.id);
        }

        GuidedSession.Clock clock() {
            return () -> now;
        }
    }

    static void carProperties() throws Exception {
        // P1: no android.car on this JVM: the section says absent and doesn't crash
        CarPropertiesReader.Scan absent = CarPropertiesReader.collect(new Object());
        eq("absent", absent.status);
        eq("absent", Probes.carPropertiesResult(absent).status);

        // P2, P3, G2: permission, private names, unnamed text
        FakeCarBackend car = new FakeCarBackend();
        car.add(0x11600207, "PERF_VEHICLE_SPEED", Float.class, 1, 12.5f);
        car.add(0x11100100, "INFO_VIN", String.class, 1, "WVWZZZ1JZXW000001");
        car.add(0x11400100, "ENV_CABIN_TEMPERATURE", Integer.class, 2, 21);
        car.add(0x21400101, "0x21400101", String.class, 1, "serial-or-token");
        car.add(0x21400102, "0x21400102", Integer.class, 1, 7);
        car.add(0x21400103, "0x21400103", byte[].class, 1, new byte[] {1, 2});
        car.add(0x21400104, "0x21400104", Byte[].class, 1, new Byte[] {1});
        car.add(0x11100200, "INFO_MAKE", String.class, 1, new String(new char[300]).replace('\0', 'z'));
        car.add(0x11100300, "RANGE_REMAINING", int[].class, 1, new int[] {1, 2, 3});
        car.add(0x21400105, null, Integer.class, 1, 9);
        car.add(0x11100400, "CABIN_BLOB", byte[].class, 1, new byte[] {9, 8, 7});   // H3: named bytes
        car.add(0x11100401, "CABIN_BLOB_BOXED", Byte[].class, 1, new Byte[] {5, 6});
        car.needsPermission.add(0x11400100);
        CarPropertiesReader.Scan s = CarPropertiesReader.scan(car, car.clock(), CarPropertiesReader.SCAN_BUDGET_MS);
        eq("ok", s.status);
        eq(12, s.propertyCount);
        check(!car.readIds.contains(0x11100100), "the VIN-named property is listed, not read (P3)");
        check(!car.readIds.contains(0x21400101) && !car.readIds.contains(0x21400103) && !car.readIds.contains(0x21400104),
                "unnamed text and byte arrays are not read (G2)");
        check(car.readIds.contains(0x21400102) && car.readIds.contains(0x21400105), "unnamed numbers are read");
        eq(1, s.skippedPrivate);
        eq(3, s.skippedUnnamed);
        eq(1, s.denied);
        String rows = s.rows.toString();
        check(rows.contains("\"!permission\"") && rows.contains("12.5") && rows.contains("[1, 2, 3]"), "values: " + rows);
        check(rows.contains("byte[3]") && rows.contains("byte[2]") && !rows.contains("9, 8") && !rows.contains("5, 6"),
                "named byte arrays are reported by size only (H3): " + rows);
        check(!rows.contains("WVWZZZ") && !rows.contains("serial-or-token"), "no private value in the rows");
        check(rows.contains("INFO_VIN") && rows.contains("private-looking name"), "the private property is listed by name");
        check(rows.contains("z…") && !rows.contains(new String(new char[130]).replace('\0', 'z')), "values are cut at 120 characters");
        // P2: a refused property doesn't stop the rest, and its other areas are not asked
        eq(1, Collections.frequency(car.readIds, 0x11400100));
        // Item 17: an empty list is not "absent"
        FakeCarBackend empty = new FakeCarBackend();
        CarPropertiesReader.Scan none = CarPropertiesReader.scan(empty, empty.clock(), 1000);
        eq("ok", none.status);
        eq(0, none.propertyCount);
        check(none.reason != null, "an empty list says why");
        // G5: a SecurityException in the listing is "denied", not "absent"
        FakeCarBackend denied = new FakeCarBackend();
        denied.listFails = new SecurityException("no");
        eq("denied", CarPropertiesReader.scan(denied, denied.clock(), 1000).status);
        // Item 16: a blocked connect is cut at the timeout, on a daemon thread
        long t0 = System.nanoTime();
        CarPropertiesReader.Scan timedOut = CarPropertiesReader.withTimeout(() -> {
            Thread.sleep(5000);
            return new CarPropertiesReader.Scan();
        }, 150);
        eq("timeout", timedOut.status);
        check((System.nanoTime() - t0) / 1_000_000 < 2000, "the timeout returned promptly");
        eq("error", CarPropertiesReader.withTimeout(() -> {
            throw new IllegalStateException("boom");
        }, 1000).status);
        check(CarPropertiesReader.HARD_TIMEOUT_MS <= 20_000, "hard timeout is 20 s at most");
        // Item 19: caps on count, areas, value length, array items and the rows together
        FakeCarBackend big = new FakeCarBackend();
        for (int i = 0; i < 700; i++) {
            big.add(0x11000000 + i, "PROP_VALUE_" + i, String.class, 20, new String(new char[500]).replace('\0', 'q'));
        }
        CarPropertiesReader.Scan capped = CarPropertiesReader.scan(big, big.clock(), 60_000);
        check(capped.truncated && capped.rows.size() < CarPropertiesReader.MAX_PROPERTIES, "rows capped: " + capped.rows.size());
        check(capped.rows.toString().length() < CarPropertiesReader.MAX_ROW_CHARS + 5000, "row characters capped: " + capped.rows.toString().length());
        eq(700, capped.propertyCount);
        eq(CarPropertiesReader.MAX_AREAS, big.readIds.size() / capped.rows.size());
        eq("[0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, … 20 items]",
                CarPropertiesReader.format(new int[] {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19}));
        eq("null", CarPropertiesReader.format(null));
        // The time budget stops reading and says so
        FakeCarBackend slow = new FakeCarBackend();
        slow.msPerRead = 1000;
        for (int i = 0; i < 30; i++) {
            slow.add(0x11000000 + i, "PROP_VALUE_" + i, Integer.class, 1, 1);
        }
        CarPropertiesReader.Scan timed = CarPropertiesReader.scan(slow, slow.clock(), 5000);
        eq("time", timed.stoppedBy);
        check(slow.readIds.size() < 30, "stopped partway: " + slow.readIds.size());
    }

    static void carPropertiesGuards() throws Exception {
        // P4: the allow-list is getters only, enforced at the one invoke
        for (String m : CarPropertiesReader.ALLOWED) {
            check(CarPropertiesReader.isAllowed(m), m);
            check(m.startsWith("get") || m.equals("createCar") || m.equals("disconnect") || m.equals("toString"), "allow-list holds getters only: " + m);
        }
        for (String m : new String[] {"setProperty", "setBooleanProperty", "registerCallback", "unregisterCallback", "subscribe",
                "subscribePropertyEvents", "setFloatProperty", "invoke", "", null}) {
            check(!CarPropertiesReader.isAllowed(m), "must refuse " + m);
        }
        ReflectGate.Call set = ReflectGate.get(FakeCarHost.class, "setIntProperty", int.class, int.class);
        boolean threw = false;
        try {
            CarPropertiesReader.call(null, set, 1, 2);
        } catch (SecurityException e) {
            threw = true;
        }
        check(threw, "call() must refuse a setter");
        // Item 15: the car manager is only ever the property service (or setting_zeekr for LCMA blind-spot reads)
        ReflectGate.Call manager = ReflectGate.get(FakeCarHost.class, "getCarManager", String.class);
        eq("manager:property", CarPropertiesReader.call(null, manager, "property"));
        eq("manager:setting_zeekr", CarPropertiesReader.call(null, manager, "setting_zeekr"));
        for (String other : new String[] {"audio", "diagnostic", ""}) {
            threw = false;
            try {
                CarPropertiesReader.call(null, manager, other);
            } catch (SecurityException e) {
                threw = true;
            }
            check(threw, "getCarManager(" + other + ") must be refused");
        }
        // Planted violations in the source fail the rules (the allow-list and the one invoke now live in ReflectGate)
        // ReflectGate without its nested Listening class (the raw capture's listener gate, PA2 and PA3, which has its own tests)
        String gateCode = code(probeDir.resolve("src/com/zkerhub/link/readings/ReflectGate.java"));
        int listening = gateCode.indexOf("static final class Listening");
        check(listening > 0 && gateCode.indexOf("static final class Listening", listening + 1) < 0, "one Listening class in ReflectGate");
        String src = code(probeDir.resolve("src/com/zkerhub/link/readings/CarPropertiesReader.java")) + "\n"
                + gateCode.substring(0, listening) + "\n}";
        eq(Collections.<String>emptyList(), carPropertiesIssues(src));
        String[] plants = {"\"setProperty\"", "\"registerCallback\"", "\"subscribePropertyEvents\"", "\"setIntProperty\"",
                "\"unregisterCallback\""};
        for (String plant : plants) {
            check(!carPropertiesIssues(src.replace("\"toString\"", plant)).isEmpty(), "planted " + plant + " fails");
        }
        check(!carPropertiesIssues(src + " java.lang.reflect.Proxy.newProxyInstance(a, b, c);").isEmpty(), "a Proxy fails");
        check(!carPropertiesIssues(src + " MethodHandle h;").isEmpty(), "a MethodHandle fails");
        check(!carPropertiesIssues(src + " x.invoke(y);").isEmpty(), "a second invoke fails");
        check(!carPropertiesIssues(src + " class Cb implements PropertyEventCallback {}").isEmpty(), "a callback class fails");
        check(!carPropertiesIssues(src.replace("\"property\"", "\"audio\"")).isEmpty(), "another service name fails");
        // disconnect runs in a finally
        check(Pattern.compile("finally \\{\\s*if \\(car != null\\) \\{\\s*try \\{\\s*call\\(car, find\\(car\\.getClass\\(\\), \"disconnect\", 0\\)\\);").matcher(src).find(),
                "disconnect() runs in a finally");
        // android.car is named only by CarPropertiesReader (item 14)
        Map<String, String> files = new TreeMap<>();
        for (Path p : sources()) {
            files.put(p.getFileName().toString(), code(p));
        }
        eq(Collections.<String>emptyList(), androidCarIssues(files));
        Map<String, String> plantedCar = new TreeMap<>(files);
        plantedCar.put("Probes.java", files.get("Probes.java") + " Class.forName(\"android.car.Car\");");
        check(!androidCarIssues(plantedCar).isEmpty(), "android.car class use elsewhere fails");
        plantedCar.put("Probes.java", files.get("Probes.java") + " import android.car.hardware.property.CarPropertyManager;");
        check(!androidCarIssues(plantedCar).isEmpty(), "a CarPropertyManager import elsewhere fails");
        plantedCar.put("Probes.java", files.get("Probes.java") + " car.getCarManager(\"audio\");");
        check(!androidCarIssues(plantedCar).isEmpty(), "getCarManager elsewhere fails");
        check(files.get("Probes.java").contains("classExists(\"android.car.Car\")"), "the existing class-exists check is unchanged");
        Map<String, String> plantedSignal = new TreeMap<>(files);
        plantedSignal.put("EcarxReader.java", files.get("EcarxReader.java") + " CarPropertyManager m;");
        check(!androidCarIssues(plantedSignal).isEmpty(), "EcarxReader may ask for car_signal only: a CarPropertyManager there fails");
    }

    static void settingZeekrBsm() throws Exception {
        eq(0x28070201, CarSensors.BSM_LEFT);
        eq(0x28070202, CarSensors.BSM_RIGHT);
        android.car.FakeSettingZeekrCar.leftValue = 1;
        android.car.FakeSettingZeekrCar.rightValue = 2;
        CarPropertiesReader.SettingZeekr sz = new CarPropertiesReader.SettingZeekr();
        eq("ok", sz.connect("android.car.FakeSettingZeekrCar", new Object()));
        check(sz.connected(), "SettingZeekr connected to FakeSettingZeekrCar");
        eq("1", sz.readSide(true));
        eq("2", sz.readSide(false));
        android.car.FakeSettingZeekrCar.leftValue = 0;
        android.car.FakeSettingZeekrCar.rightValue = 0;
        eq("0", sz.readSide(true));
        eq("0", sz.readSide(false));
        sz.disconnect();
        check(!sz.connected(), "disconnect clears connected");
        // Through CarSensors.Link
        android.car.FakeSettingZeekrCar.leftValue = 1;
        android.car.FakeSettingZeekrCar.rightValue = 2;
        CarSensors.Link link = new CarSensors.Link("com.ecarx.fake.FakeSensorCar", "android.car.FakeSettingZeekrCar",
                new Object(), new long[] {10, 20}, () -> System.nanoTime() / 1_000_000);
        eq("1", awaitNot("!error", link, CarSensors.BSM_LEFT));
        eq("2", link.read(CarSensors.BSM_RIGHT));
        // DimInteraction live HUD navigation projection active state (0x0000FF01/FF02 -> "1", 0x0000FF03 -> "0")
        com.ecarx.xui.adaptapi.diminteraction.FakeDimInteraction.registeredProj = null;
        CarSensors.Link navLink = new CarSensors.Link("com.ecarx.fake.FakeSensorCar", "android.car.FakeSettingZeekrCar",
                "com.ecarx.xui.adaptapi.diminteraction.FakeDimInteraction",
                null, new long[] {10, 20}, () -> System.nanoTime() / 1_000_000);
        eq("0", awaitNot("!error", navLink, CarSensors.HUD_NAV_ACTIVE));
        check(com.ecarx.xui.adaptapi.diminteraction.FakeDimInteraction.registeredProj != null, "DimInteraction projection callback attached");
        com.ecarx.xui.adaptapi.diminteraction.FakeDimInteraction.registeredProj.onProjectionScreenAction(CarSensors.PROJ_HUD_REQUEST);
        eq("1", navLink.read(CarSensors.HUD_NAV_ACTIVE));
        com.ecarx.xui.adaptapi.diminteraction.FakeDimInteraction.registeredProj.onProjectionScreenAction(CarSensors.PROJ_HUD_END);
        eq("0", navLink.read(CarSensors.HUD_NAV_ACTIVE));
        com.ecarx.xui.adaptapi.diminteraction.FakeDimInteraction.registeredProj.onProjectionScreenAction(CarSensors.PROJ_HUD_START);
        eq("1", navLink.read(CarSensors.HUD_NAV_ACTIVE));
    }

    private static final Pattern CAR_PROPERTIES_VERB = Pattern.compile(
            "(?i)^(set|request|control|register|unregister|subscribe|add|remove|start|stop|open|close|write|reset|clear|send|notify|"
                    + "enable|disable|trigger|apply|update|put|delete|execute|perform|call)");

    /** What breaks CarPropertiesReader's rules: write-like names, callbacks, proxies, a second invoke. */
    static List<String> carPropertiesIssues(String code) {
        List<String> issues = new ArrayList<>();
        Matcher lm = Pattern.compile("\"([A-Za-z_]+)\"").matcher(code);
        while (lm.find()) {
            if (CAR_PROPERTIES_VERB.matcher(lm.group(1)).find()) {
                issues.add("write-like name: " + lm.group(1));
            }
        }
        for (String word : new String[] {"Proxy", "MethodHandle", "Callback", "Listener", "getDeclaredMethod", "setAccessible"}) {
            if (code.contains(word)) {
                issues.add("uses " + word);
            }
        }
        if (count(code, ".invoke(") != 1) {
            issues.add("exactly one invoke expected, found " + count(code, ".invoke("));
        }
        if (count(code, "\"property\"") != 1) {
            issues.add("the property service name must appear exactly once");
        }
        return issues;
    }

    /** android.car is named only in CarPropertiesReader (the existing class-exists check and permission names stay). */
    static List<String> androidCarIssues(Map<String, String> codeByFile) {
        List<String> issues = new ArrayList<>();
        Pattern use = Pattern.compile("import\\s+android\\.car|CarPropertyManager|getCarManager|VehiclePropertyIds|createCar|Class\\.forName\\(\\s*\"android\\.car");
        Pattern signalUse = Pattern.compile("import\\s+android\\.car|CarPropertyManager|VehiclePropertyIds|createCar|Class\\.forName\\(\\s*\"android\\.car");
        for (Map.Entry<String, String> e : codeByFile.entrySet()) {
            // EcarxReader asks for the ecarx.car car_signal manager through the gate (raw-capture discovery); the rest of the pattern still applies
            Pattern p = e.getKey().equals("EcarxReader.java") ? signalUse : use;
            if (!e.getKey().equals("CarPropertiesReader.java") && !e.getKey().equals("ReflectGate.java") && p.matcher(e.getValue()).find()) {
                issues.add(e.getKey() + " uses android.car");
            }
        }
        if (!codeByFile.containsKey("CarPropertiesReader.java")) {
            issues.add("CarPropertiesReader.java is not scanned");
        }
        return issues;
    }

    /* ---- unnamed IDs */

    private static final class FakeAsker implements UnnamedScan.Asker {
        final Set<Integer> yesFunctions = new HashSet<>();
        final Set<Integer> yesSensors = new HashSet<>();
        final List<Integer> askedFunctions = new ArrayList<>();
        final List<Integer> askedSensors = new ArrayList<>();
        boolean yesToAll;
        long now;
        long msPerQuery;

        @Override
        public EcarxReader.Reading functionSupported(int id) {
            now += msPerQuery;
            askedFunctions.add(id);
            return new EcarxReader.Reading(yesToAll || yesFunctions.contains(id) ? "active" : "notavailable", null, 0);
        }

        @Override
        public EcarxReader.Reading sensorSupported(int id) {
            now += msPerQuery;
            askedSensors.add(id);
            return new EcarxReader.Reading(yesToAll || yesSensors.contains(id) ? "true" : "false", null, 0);
        }

        GuidedSession.Clock clock() {
            return () -> now;
        }
    }

    static void unnamedScan() throws Exception {
        UnnamedScan.Named named = new UnnamedScan.Named();
        for (int id : new int[] {0x21051100, 0x21051200, 0x20240100}) {
            named.functions.add(id);
            named.all.add(id);
        }
        for (int id : new int[] {0x00200200, 0x80100100}) {   // the second is negative as an int (item 23)
            named.sensors.add(id);
            named.all.add(id);
        }
        named.all.add(0x21050300);   // a named constant that is not a reading: still "named"
        List<VehicleSignals.Signal> readableRef = Probes.readable;
        FakeAsker car = new FakeAsker();
        car.yesFunctions.add(0x21051300);
        car.yesSensors.add(0x80100200);
        UnnamedScan.Run run = UnnamedScan.scan(named, car, car.clock(), UnnamedScan.BUDGET_MS, UnnamedScan.MAX_QUERIES);
        // 8 controls + 31 (group 2105: items 1..0x22 minus 3 named) + 16 + 17 + 16
        eq(8 + 31 + 16 + 17 + 16, run.queried);
        eq(4, run.groups);
        eq(null, run.stoppedBy);
        eq(2, run.supportedCount);
        check(!run.unreliable(), "the controls said no");
        String rows = run.rows.toString();
        check(rows.contains("\"0x21051300 f active\"") && rows.contains("\"0x80100200 s true\""), rows);
        // Only IDs with a zero low byte, in a known group or a control module, and never a named item
        Set<Integer> groupsF = new HashSet<>(Arrays.asList(0x2105, 0x2024));
        Set<Integer> groupsS = new HashSet<>(Arrays.asList(0x0020, 0x8010));
        int namedAsked = 0;
        for (int id : car.askedFunctions) {
            boolean control = (id >>> 24) >= 0x78 && (id >>> 24) <= 0x7F;
            check(control || groupsF.contains(id >>> 16), "function ask in a known group: " + VehicleSignals.hex(id));
            check((id & 0xFF) == 0, "low byte zero: " + VehicleSignals.hex(id));
            namedAsked += named.all.contains(id) || named.functions.contains(id) ? 1 : 0;
        }
        for (int id : car.askedSensors) {
            boolean control = (id >>> 24) >= 0x78 && (id >>> 24) <= 0x7F;
            check(control || groupsS.contains(id >>> 16), "sensor ask in a known group: " + VehicleSignals.hex(id));
            namedAsked += named.all.contains(id) || named.sensors.contains(id) ? 1 : 0;
        }
        eq(0, namedAsked);
        // Item 21: found IDs never join the readable list or any watch
        check(Probes.readable == readableRef, "the support check's readable list is untouched");

        // Item 23: the item byte stays in its byte, whatever the highest named item is
        UnnamedScan.Named top = new UnnamedScan.Named();
        top.functions.add(0x30F5F500);
        top.all.add(0x30F5F500);
        FakeAsker topCar = new FakeAsker();
        UnnamedScan.scan(top, topCar, topCar.clock(), 1000, 1000);
        int last = 0;
        for (int id : topCar.askedFunctions) {
            if ((id >>> 24) == 0x30) {
                check((id >>> 16) == 0x30F5 && (id & 0xFF) == 0, "item byte stays inside its byte: " + VehicleSignals.hex(id));
                last = Math.max(last, (id >>> 8) & 0xFF);
            }
        }
        eq(0xFF, last);
        eq(0xFF, UnnamedScan.lastItem(0xF5));
        eq(0x21, UnnamedScan.lastItem(0x11));
        check(UnnamedScan.groupsOf(Collections.singleton(0x80100100)).containsKey(0x8010), "negative IDs group by unsigned shift");

        // U1: the query budget and the time budget stop it and say so
        car = new FakeAsker();
        run = UnnamedScan.scan(named, car, car.clock(), UnnamedScan.BUDGET_MS, 20);
        eq("queries", run.stoppedBy);
        eq(20, run.queried);
        car = new FakeAsker();
        car.msPerQuery = 1000;
        run = UnnamedScan.scan(named, car, car.clock(), 30_000, UnnamedScan.MAX_QUERIES);
        eq("time", run.stoppedBy);
        check(run.queried >= 30 && run.queried <= 32, "time stop is on the budget: " + run.queried);

        // U3 / item 22: a car that says yes to everything, controls included, is flagged unreliable
        car = new FakeAsker();
        car.yesToAll = true;
        run = UnnamedScan.scan(named, car, car.clock(), UnnamedScan.BUDGET_MS, UnnamedScan.MAX_QUERIES);
        eq(8, run.controlsSupported);
        check(run.unreliable(), "controls said yes: unreliable");
        Json.Obj summary = Probes.unnamedResult(Json.obj(), run, 5).summary;
        eq(Boolean.TRUE, summary.get("unreliable"));
        for (int id : UnnamedScan.controlIds(named)) {
            int module = id >>> 24;
            check(!named.all.contains(id) && module != 0x21 && module != 0x20 && module != 0x80 && module != 0, "control module is unused: " + VehicleSignals.hex(id));
        }
        eq(UnnamedScan.CONTROLS, UnnamedScan.controlIds(named).size());

        // C1 assumption: every one of 20,000 queries comes back supported; the detail still holds 2000 rows
        UnnamedScan.Named wide = new UnnamedScan.Named();
        for (int g = 0; g < 400; g++) {
            wide.functions.add(0x20000000 + (g << 16) + (0x80 << 8));
        }
        car = new FakeAsker();
        car.yesToAll = true;
        run = UnnamedScan.scan(wide, car, car.clock(), UnnamedScan.BUDGET_MS, UnnamedScan.MAX_QUERIES);
        eq(UnnamedScan.MAX_QUERIES, run.queried);
        eq(UnnamedScan.MAX_DETAIL, run.rows.size());
        check(run.detailTruncated && run.supportedCount > UnnamedScan.MAX_DETAIL, "detail is capped, the count is not");

        // Item 20: the named set takes every constant, private-looking names included (not the filtered readable list)
        String probesCode = code(probeDir.resolve("src/com/zkerhub/link/readings/Probes.java"));
        check(Pattern.compile("namedIds\\.all\\.add\\(v\\);\\s*if \\(isReadingName\\(f\\.name\\)\\) \\{\\s*\\(f\\.name\\.startsWith\\(\"SENSOR_TYPE_\"\\)")
                .matcher(probesCode).find(), "named IDs are collected before the private-name filter");
        // U2: the scan can only ask the two support questions (type), and its source names no value read (text)
        eq(2, UnnamedScan.Asker.class.getDeclaredMethods().length);
        String src = code(probeDir.resolve("src/com/zkerhub/link/readings/UnnamedScan.java"));
        eq(Collections.<String>emptyList(), unnamedScanIssues(src));
        for (String plant : new String[] {"car.function(id)", "reader.sensorValue(id)", "x.sensorEvent(id)", "x.customize(id, 0)",
                "x.functionZone(id, 0)", "getFunctionValue", "SupportSource s;", "VehicleSignals.Signal s;", "Probes.readable",
                "GuidedSession.Watch w;"}) {
            check(!unnamedScanIssues(src + " " + plant).isEmpty(), "planted " + plant + " fails");
        }
    }

    /** What breaks "the unnamed scan only asks support questions". */
    static List<String> unnamedScanIssues(String code) {
        List<String> issues = new ArrayList<>();
        Matcher m = Pattern.compile("\\.(function|functionZone|customize|sensorEvent|sensorValue|read)\\(|getFunctionValue|getCustomizeFunctionValue"
                + "|getSensorEvent|getSensorLatestValue|SupportSource|VehicleSignals\\.(Signal|Kind|ALL)|Probes\\.|GuidedSession\\.Watch|\\breadable\\b").matcher(code);
        while (m.find()) {
            issues.add("the unnamed scan touches " + m.group());
        }
        return issues;
    }

    /* ---- package inventory */

    private static final class FakePackages implements Probes.PackageSource {
        final Map<String, Boolean> system = new TreeMap<>();
        final Set<String> failing = new HashSet<>();
        final Set<String> missing = new HashSet<>();
        int components = 3;
        int componentChars = 40;
        long now;
        long msPerDetail;

        @Override
        public List<String> names() {
            return new ArrayList<>(system.keySet());
        }

        @Override
        public boolean system(String name) {
            return system.get(name);
        }

        @Override
        public Json.Obj details(String name) throws Exception {
            now += msPerDetail;
            if (failing.contains(name)) {
                throw new IllegalStateException("binder too large");
            }
            if (missing.contains(name)) {
                return null;
            }
            Json.Arr services = Json.arr();
            for (int i = 0; i < components; i++) {
                services.add("." + new String(new char[componentChars]).replace('\0', (char) ('a' + i % 26)) + " exported");
            }
            return Json.obj().put("name", name).put("version", "1.0").put("services", services);
        }

        GuidedSession.Clock clock() {
            return () -> now;
        }
    }

    static void packageInventory() throws IOException {
        FakePackages src = new FakePackages();
        for (int i = 0; i < 5; i++) {
            src.system.put("com.ecarx.thing" + i, true);
        }
        src.system.put("com.autonavi.amapauto", true);
        for (int i = 0; i < 494; i++) {
            src.system.put("com.android.sys" + String.format("%03d", i), true);
        }
        for (int i = 0; i < 50; i++) {
            src.system.put("com.private.userapp" + i, false);
        }
        src.failing.add("com.android.sys010");
        src.missing.add("com.android.sys011");
        // K1: user-installed apps are counted, never named; K2: 400 packages at most; item 26: a bad package is skipped
        Probes.Result res = Probes.inventory(src, src.clock(), 15_000, Probes.MAX_PACKAGES, Probes.MAX_PACKAGE_BYTES);
        String all = res.summary.toString() + res.detail.toString();
        check(!all.contains("userapp"), "no user-installed app name anywhere (K1)");
        eq(500, res.summary.get("systemCount"));
        eq(50, res.summary.get("userInstalledCount"));
        eq(400, res.summary.get("listed"));
        eq(Boolean.TRUE, res.summary.get("truncated"));
        eq("count", res.summary.get("truncatedBy"));
        eq(2, res.summary.get("failed"));
        Json.Arr listed = (Json.Arr) res.detail.get("packages");
        for (int i = 0; i < 6; i++) {
            check(Probes.CAR_PACKAGE.matcher(((Json.Obj) listed.list.get(i)).get("name").toString()).find(), "the car's own packages come first");
        }
        String carNames = res.summary.get("carPackages").toString();
        check(carNames.contains("com.autonavi.amapauto") && carNames.contains("com.ecarx.thing0"), "car and map packages are named in the summary");
        check(!carNames.contains("com.android.sys"), "only car packages in that list");
        // K2: the size cap holds while building, and keeps the car's packages
        src = new FakePackages();
        for (int i = 0; i < 200; i++) {
            src.system.put((i < 3 ? "com.zeekr.p" : "com.android.q") + String.format("%03d", i), true);
        }
        src.components = 40;
        src.componentChars = 80;
        res = Probes.inventory(src, src.clock(), 15_000, Probes.MAX_PACKAGES, Probes.MAX_PACKAGE_BYTES);
        eq(Boolean.TRUE, res.summary.get("truncated"));
        eq("size", res.summary.get("truncatedBy"));
        int chars = (Integer) res.summary.get("detailChars");
        check(chars <= Probes.MAX_PACKAGE_BYTES && res.detail.toString().length() < Probes.MAX_PACKAGE_BYTES + 2000, "detail within 120 KB: " + chars);
        check(((Integer) res.summary.get("listed")) >= 3 && res.detail.toString().contains("com.zeekr.p002"), "car packages kept under the cap");
        // The time budget stops it too
        src = new FakePackages();
        for (int i = 0; i < 50; i++) {
            src.system.put("com.android.q" + String.format("%03d", i), true);
        }
        src.msPerDetail = 1000;
        res = Probes.inventory(src, src.clock(), 10_000, Probes.MAX_PACKAGES, Probes.MAX_PACKAGE_BYTES);
        eq("time", res.summary.get("truncatedBy"));
        check(((Integer) res.summary.get("listed")) <= 11, "stopped on time: " + res.summary.get("listed"));
        // Component text
        eq(".Svc exported perm=android.permission.BIND", Probes.component("com.x", "com.x.Svc", true, "android.permission.BIND"));
        eq("org.other.Svc", Probes.component("com.x", "org.other.Svc", false, null));
        Json.Arr hundred = Json.arr();
        for (int i = 0; i < 100; i++) {
            hundred.add("c" + i);
        }
        Json.Arr cut = Probes.capped(hundred);
        eq(Probes.MAX_COMPONENTS + 1, cut.size());
        eq("… 40 more", cut.list.get(Probes.MAX_COMPONENTS));
        check(!Probes.isSystem(null), "no application info is not a system app");
        // Item 25: the existing oemVisible list names system apps only (source check; the rest needs a device)
        String probes = code(probeDir.resolve("src/com/zkerhub/link/readings/Probes.java"));
        check(Pattern.compile("if \\(isSystem\\(p\\.applicationInfo\\)\\) \\{\\s*names\\.add\\(p\\.packageName\\);").matcher(probes).find(),
                "oemVisible names only system apps");
    }

    /* ---- summaries and size (C1, C2) */

    private static String randomText(Random r, boolean random, int length) {
        StringBuilder sb = new StringBuilder();
        while (sb.length() < length) {
            if (random) {
                sb.append(Integer.toString(r.nextInt(1 << 30), 36)).append(r.nextBoolean() ? "=" : "; ");
            } else {
                sb.append("LIMITED_SPEED=").append(r.nextInt(3) * 10 + 50).append("; KEY_TYPE=10001; ");
            }
        }
        return sb.substring(0, length);
    }

    /** Each new section built by the real code at its cap, with content that gzip can't shrink when {@code random}. */
    private static void addNewSectionsAtCaps(Capture c, long t0, Random r, boolean random, String[] names) {
        FakeCarBackend car = new FakeCarBackend();
        for (int i = 0; i < 700; i++) {
            String value = random ? randomText(r, true, 120) : String.valueOf(r.nextInt(100));
            car.add(0x11000000 + i, random ? "PROP_" + Integer.toString(r.nextInt(1 << 30), 36).toUpperCase() : names[i], String.class, 20, value);
        }
        Probes.Result props = Probes.carPropertiesResult(CarPropertiesReader.scan(car, car.clock(), 60_000));
        c.section(t0 + 6000, "carProperties", 9000, props.status, props.summary, props.detail);
        FakePackages pk = new FakePackages();
        for (int i = 0; i < 500; i++) {
            pk.system.put(random ? "com." + Integer.toString(r.nextInt(1 << 30), 36) + ".app" + i : "com.android.system.app" + i, true);
        }
        for (int i = 0; i < 100; i++) {
            pk.system.put("com.ecarx.service" + i, true);
        }
        pk.components = 40;
        pk.componentChars = 80;
        Probes.Result pkgs = Probes.inventory(pk, pk.clock(), 15_000, Probes.MAX_PACKAGES, Probes.MAX_PACKAGE_BYTES);
        c.section(t0 + 7000, "packages", 4000, pkgs.status, pkgs.summary, pkgs.detail);
        UnnamedScan.Named named = new UnnamedScan.Named();
        for (int g = 0; g < 400; g++) {
            named.functions.add(0x20000000 + (g << 16) + (0x80 << 8));
        }
        FakeAsker asker = new FakeAsker();
        asker.yesToAll = true;
        UnnamedScan.Run run = UnnamedScan.scan(named, asker, asker.clock(), UnnamedScan.BUDGET_MS, UnnamedScan.MAX_QUERIES);
        Probes.Result unnamed = Probes.unnamedResult(Json.obj().put("status", "connected"), run, 20_000);
        c.section(t0 + 8000, "unnamedIds", 20_000, unnamed.status, unnamed.summary, unnamed.detail);
        System.out.println("     C1 new sections (" + (random ? "random" : "realistic") + "): carProperties " + props.detail.toString().length()
                + " chars, packages " + pkgs.detail.toString().length() + ", unnamedIds " + unnamed.detail.toString().length());
    }

    static void newSectionSummaries() {
        // C2: the three summaries are small; the SUMMARY profile (what the phone gets first) stays small with them
        Random r = new Random(9);
        String mainCode;
        try {
            mainCode = code(probeDir.resolve("src/com/zkerhub/link/readings/MainActivity.java"));
        } catch (IOException e) {
            throw new AssertionError(e);
        }
        Capture c = new Capture(1760000000000L, "0.5.0");
        addNewSectionsAtCaps(c, 1760000000000L, r, true, new String[1000]);
        String summary = c.toJsonLines(Capture.Profile.SUMMARY, 1760000100000L);
        String full = c.toJsonLines(Capture.Profile.FULL, 1760000100000L);
        System.out.println("     C2 summary profile of the three new sections: " + summary.length() + " text bytes; full: " + full.length());
        check(summary.length() < 12_000, "new summaries are small: " + summary.length());
        for (String section : new String[] {"unnamedIds", "carProperties", "packages"}) {
            check(summary.contains("\"section\":\"" + section + "\""), section + " is in the summary profile");
            check(!Highlights.of(section, c.summaryOf(section)).isEmpty(), section + " has highlight lines");
            for (String line : Highlights.of(section, c.summaryOf(section))) {
                check(line.length() <= Highlights.MAX_LINE, "line too long: " + line);
            }
            check(Pattern.compile("case \"" + section + "\":\\s*return \"").matcher(mainCode).find(), section + " has a title");
        }
        check(Highlights.of("unnamedIds", Json.obj().put("unreliable", true)).toString().contains("Warning"), "unreliable scan is flagged on screen");
        check(ResultBoard.ORDER.indexOf("unnamedIds") > ResultBoard.ORDER.indexOf("supported")
                && ResultBoard.ORDER.indexOf("packages") < ResultBoard.ORDER.indexOf(ResultBoard.STEPS), "board order");
    }

    /* ---- lock rule (G7) */

    /** Bodies of every block that starts with {@code header} (such as {@code synchronized (watchLock)}). */
    static List<String> lockBlocks(String code, String header) {
        List<String> out = new ArrayList<>();
        int at = code.indexOf(header);
        while (at >= 0) {
            int open = code.indexOf('{', at);
            int depth = 0;
            int end = open;
            for (; end < code.length(); end++) {
                char ch = code.charAt(end);
                if (ch == '{') {
                    depth++;
                } else if (ch == '}' && --depth == 0) {
                    break;
                }
            }
            out.add(code.substring(open, Math.min(end + 1, code.length())));
            at = code.indexOf(header, end);
        }
        return out;
    }

    /** The session's lock is taken before the watch lock, never inside it. */
    static List<String> lockIssues(String mainCode) {
        List<String> issues = new ArrayList<>();
        List<String> blocks = lockBlocks(mainCode, "synchronized (watchLock)");
        if (blocks.size() != 2) {
            issues.add("expected the two watchLock blocks, found " + blocks.size());
        }
        for (String b : blocks) {
            if (b.contains("guided.") || b.contains("synchronized (guided")) {
                issues.add("a GuidedSession call inside synchronized (watchLock)");
            }
        }
        return issues;
    }

    static void lockRule() throws IOException {
        String main = code(probeDir.resolve("src/com/zkerhub/link/readings/MainActivity.java"));
        eq(Collections.<String>emptyList(), lockIssues(main));
        check(!lockIssues(main.replace("events.off(offReason);", "events.off(guided.lastEnd());")).isEmpty(), "a planted guided call inside the lock fails");
        check(!lockIssues(main.replaceFirst("synchronized \\(watchLock\\) \\{", "synchronized (watchLock) { guided.running();")).isEmpty(),
                "a planted call at the top of the lock fails");
    }

    /* ------------------------------------------------------------------ probe 0.10.3: drive step takes "I just did" taps (S175) */

    private static int endpointLines(String out, String endpoint) {
        return count(out, "\"endpoint\":\"" + endpoint + "\"");
    }

    private static String endpointLine(String out, String endpoint, int n) {
        int seen = 0;
        for (String line : out.split("\n")) {
            if (line.contains("\"endpoint\":\"" + endpoint + "\"") && seen++ == n) {
                return line;
            }
        }
        throw new AssertionError("no line " + n + " for " + endpoint);
    }

    /** {@code n} quiet watches whose value follows {@code tick[0]}: every poll after the first logs a change on each. */
    private static List<GuidedSession.Watch> changing(int n, final int[] tick, boolean sign) {
        List<GuidedSession.Watch> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            final int k = i;
            out.add(new GuidedSession.Watch("ecarx:function:" + VehicleSignals.hex(0x20000000 + i),
                    () -> new EcarxReader.Reading(String.valueOf(tick[0] + k), null, 0), true, sign));
        }
        return out;
    }

    /** Starts the step with nothing for the session's own poller to read: the test polls by hand, so no thread races it. */
    private static void startDrive(Rig r, List<GuidedSession.Watch> ws) {
        r.g.start(DRIVE, Collections.<GuidedSession.Watch>emptyList(), r.listener, r.finished::incrementAndGet, GuidedSession.DEFAULT_WATCH_MS);
    }

    private static String squash(String s) {
        return s.replaceAll("\\s+", "");
    }

    static void driveTaps() throws Exception {
        // The buttons in the ruled order, and the drive step's new instruction (S175c, S175a)
        eq(Arrays.asList("Navigation started", "Navigation ended", "HUD: Standard", "HUD: Dynamic", "HUD: Navigation",
                "Minimap shown", "Arrows shown", "Something else"), GuidedSession.DRIVE_TAPS);
        eq(200, GuidedSession.MAX_DRIVE_TAPS);
        String text = GuidedSession.STEPS.get(DRIVE).instruction;
        check(text.contains("Tap an \"I just did\" button only when stopped, or let a passenger tap.")
                && !text.contains("Don't touch this screen while driving"), "drive instruction: " + text);

        // Row 6: no step running, nothing written
        Rig r = new Rig();
        eq(GuidedSession.TAP_ENDED, r.g.tap("Navigation started"));
        eq(0, endpointLines(r.out(), GuidedSession.DRIVE_TAP));

        // Rows 3 and 4: a tap at 40 s is one read line with the label, the step runs on, later changes are still logged
        final int[] tick = {0};
        List<GuidedSession.Watch> ws = changing(2, tick, false);
        startDrive(r, ws);
        r.g.poll("drive", ws);
        r.advance(40_000);
        int reads = r.g.totalReads();
        eq("Recorded: Navigation started at 0:40 (1)", r.g.tap("Navigation started"));
        String out = r.out();
        eq(1, endpointLines(out, GuidedSession.DRIVE_TAP));
        String line = endpointLine(out, GuidedSession.DRIVE_TAP, 0);
        check(line.contains("\"type\":\"read\"") && line.contains("\"stepId\":\"drive\"") && line.contains("\"sinceMarkerMs\":40000")
                && line.contains("\"before\":null") && line.contains("\"after\":\"Navigation started\""), "tap line: " + line);
        eq(1, markerLines(out, "drive").size());   // a read line, never a marker: no reader takes it for a step start or end
        check(r.g.running() && r.g.lastEnd() == null, "a tap does not end the step");
        eq(reads, r.g.totalReads());               // not a counted read
        eq(1, r.g.driveTaps());
        tick[0] = 5;
        eq(2, r.g.poll("drive", ws));              // changes after a tap are still logged
        eq("Recorded: Navigation started at 0:40 (2)", r.g.tap("Navigation started"));   // the same label twice: two lines
        eq(2, endpointLines(r.out(), GuidedSession.DRIVE_TAP));
        eq(GuidedSession.TAP_ENDED, r.g.tap("Make it so"));   // not one of the labels: nothing written
        eq(2, endpointLines(r.out(), GuidedSession.DRIVE_TAP));
        for (String label : GuidedSession.DRIVE_TAPS) {
            check(r.g.tap(label).startsWith("Recorded: " + label + " at 0:40 ("), label);
        }
        eq(10, r.g.driveTaps());
        // A tap is never an answer, and an answer never ends a running background step (N-PROBE-10): the stop ends it once, and the taps are not among its markers
        eq(GuidedSession.Answered.REFUSED, r.g.answer("Saw speed signs"));
        check(r.g.running(), "a refused answer leaves the step running");
        r.g.stop("Saw speed signs");
        eq(2, markerLines(r.out(), "drive").size());   // started and the answer
        eq(10, endpointLines(r.out(), GuidedSession.DRIVE_TAP));

        // Row 6: after the answer nothing is written, nor after the step stopped for any other reason
        eq(GuidedSession.TAP_ENDED, r.g.tap("HUD: Dynamic"));
        startDrive(r, ws);
        eq(0, r.g.driveTaps());   // begin() reset the count
        r.g.stop("app left");
        eq(GuidedSession.TAP_ENDED, r.g.tap("HUD: Dynamic"));
        eq(10, endpointLines(r.out(), GuidedSession.DRIVE_TAP));

        // Row 5: after the time limit, before the answer: written directly, and the answer can still be given once
        startDrive(r, ws);
        r.advance(300_000);
        check(r.expire() && r.g.lateOpen(DRIVE), "limit passed, answer open");
        int marks = markerLines(r.out(), "drive").size();
        eq("Recorded: Minimap shown at 5:00 (1)", r.g.tap("Minimap shown"));
        eq(marks, markerLines(r.out(), "drive").size());
        check(r.g.lateOpen(DRIVE), "a late tap leaves the late answer open");
        eq(GuidedSession.Answered.LATE, r.g.answer("Skipped"));
        eq(GuidedSession.Answered.REFUSED, r.g.answer("Skipped"));
        eq(GuidedSession.TAP_ENDED, r.g.tap("Minimap shown"));   // answered: closed
        eq(11, endpointLines(r.out(), GuidedSession.DRIVE_TAP));
        eq(1, count(r.out(), "\"late\":true"));                  // exactly the one late answer marker

        // Row 8: the 201st tap is not written and the screen says so; a new run counts from zero again
        startDrive(r, ws);
        for (int i = 1; i <= 200; i++) {
            check(r.g.tap("Something else").startsWith("Recorded: Something else"), "tap " + i);
        }
        int written = endpointLines(r.out(), GuidedSession.DRIVE_TAP);
        eq(GuidedSession.TAP_FULL, r.g.tap("Something else"));
        eq("Not recorded: 200 taps is the limit for one step.", GuidedSession.TAP_FULL);
        eq("Not recorded: the step has ended.", GuidedSession.TAP_ENDED);
        eq(written, endpointLines(r.out(), GuidedSession.DRIVE_TAP));
        r.g.stop("app left");
        startDrive(r, ws);
        check(r.g.tap("Something else").endsWith("(1)"), "the next run counts from one");
        r.g.stop("app left");

        // Row 11: any other step takes no tap and writes no poll line, running or in its late window
        for (int i = 0; i < GuidedSession.STEPS.size(); i++) {
            if (i == DRIVE) {
                continue;
            }
            Rig o = new Rig();
            long max = GuidedSession.STEPS.get(i).maxMs;
            o.g.start(i, Collections.<GuidedSession.Watch>emptyList(), o.listener, null, max);
            eq(GuidedSession.TAP_ENDED, o.g.tap("Navigation started"));
            o.advance(max);
            o.g.enforceDeadline();
            eq(GuidedSession.TAP_ENDED, o.g.tap("Navigation started"));
            o.g.stop(null);
            check(!o.out().contains(GuidedSession.DRIVE_TAP) && !o.out().contains(GuidedSession.DRIVE_POLL),
                    "no tap or poll line in step " + GuidedSession.STEPS.get(i).id);
        }
    }

    static void drivePollLine() throws Exception {
        // Attack 11: the slowest poll is measured on the elapsed clock (the wall clock stands still here)
        final Rig r = new Rig();
        final long[] cost = {250};
        List<GuidedSession.Watch> ws = new ArrayList<>();
        ws.add(new GuidedSession.Watch("ecarx:function:0x20000001", () -> {
            r.elapsed[0] += cost[0];
            return new EcarxReader.Reading("1", null, 0);
        }, true, false));
        ws.add(new GuidedSession.Watch("ecarx:function:0x20000002", () -> new EcarxReader.Reading("2", null, 0), true, false));
        startDrive(r, ws);
        r.g.poll("drive", ws);
        cost[0] = 900;
        r.g.poll("drive", ws);
        cost[0] = 100;
        r.g.poll("drive", ws);
        int reads = r.g.totalReads();
        r.g.stop("Skipped");
        String out = r.out();
        eq(1, endpointLines(out, GuidedSession.DRIVE_POLL));
        String line = endpointLine(out, GuidedSession.DRIVE_POLL, 0);
        check(line.contains("\"stepId\":\"drive\"") && line.contains("\"before\":null") && line.contains("\"after\":\"2/900\""),
                "poll line: " + line);
        eq(reads + 1, r.g.totalReads());   // only the dropped count is counted: the poll line takes no slot
        check(out.indexOf(GuidedSession.DRIVE_DROPPED) < out.indexOf(GuidedSession.DRIVE_POLL), "next to the dropped count");
        eq(1, endpointLines(out, GuidedSession.DRIVE_DROPPED));

        // Written once at the end, by a stop and by the time limit (the late answer adds no second one)
        for (String how : new String[] {"stopped", "timeout"}) {
            Rig q = new Rig();
            startDrive(q, ws);
            q.g.poll("drive", ws);
            if ("timeout".equals(how)) {
                q.advance(300_000);
                q.g.enforceDeadline();
                q.g.stop("Skipped");
            } else {
                q.g.stop(null);
            }
            eq(1, endpointLines(q.out(), GuidedSession.DRIVE_POLL));
        }

        // Row 7: with MAX_READS full, the tap and both end lines are still written
        Rig f = new Rig();
        int[] tick = {0};
        List<GuidedSession.Watch> many = changing(140, tick, false);
        startDrive(f, many);
        for (tick[0] = 0; tick[0] < 32; tick[0]++) {
            f.advance(1000);
            f.g.poll("drive", many);
        }
        eq(GuidedSession.MAX_READS, f.g.totalReads());
        check(f.g.tap("Navigation ended").startsWith("Recorded"), "a tap with MAX_READS full is recorded");
        f.g.stop("Skipped");
        String full = f.out();
        eq(1, endpointLines(full, GuidedSession.DRIVE_DROPPED));
        eq(1, endpointLines(full, GuidedSession.DRIVE_POLL));
        eq(1, endpointLines(full, GuidedSession.DRIVE_TAP));
        eq(GuidedSession.MAX_READS + 1, f.g.totalReads());
    }

    static void driveRunBinding() throws Exception {
        // Attack 9: Cancel then Start: the first run's loop reads nothing and writes nothing
        Rig r = new Rig();
        final int[] reads = {0};
        List<GuidedSession.Watch> ws = new ArrayList<>();
        ws.add(new GuidedSession.Watch("ecarx:function:0x20000001", () -> {
            reads[0]++;
            return new EcarxReader.Reading(String.valueOf(reads[0]), null, 0);
        }, true, false));
        startDrive(r, ws);
        long first = r.g.run();
        r.g.poll(first, "drive", ws);
        r.g.stop(null);
        startDrive(r, ws);
        check(r.g.run() != first, "a new run has a new number");
        int before = reads[0];
        eq(-1, r.g.poll(first, "drive", ws));
        eq(before, reads[0]);   // not even read
        eq(0, r.g.stepChanges());
        eq(0, endpointLines(r.out(), "ecarx:function:0x20000001"));
        r.g.writeSnapshot(first, "drive", ws);   // nor does the first run's snapshot writer
        eq(0, endpointLines(r.out(), "ecarx:function:0x20000001"));
        check(r.g.poll(r.g.run(), "drive", ws) >= 0, "the new run polls");

        // Attack 10: the end is checked between values: the limit, an answer and a stop act within one read, not one poll
        final Rig e = new Rig();
        final int[] second = {0};
        List<GuidedSession.Watch> two = new ArrayList<>();
        two.add(new GuidedSession.Watch("a", () -> {
            e.elapsed[0] += 300_000;   // this read alone uses up the limit
            e.wall[0] += 300_000;
            return new EcarxReader.Reading("1", null, 0);
        }, true, false));
        two.add(new GuidedSession.Watch("b", () -> {
            second[0]++;
            return new EcarxReader.Reading("1", null, 0);
        }, true, false));
        startDrive(e, two);
        eq(-1, e.g.poll("drive", two));
        eq(0, second[0]);
        check(!e.g.running() && "timeout".equals(e.g.lastEnd()), "the limit ended it between two values");
        eq(0, endpointLines(e.out(), "b"));

        for (final String how : new String[] {"answer", "stop"}) {
            final Rig a = new Rig();
            final int[] after = {0};
            List<GuidedSession.Watch> pair = new ArrayList<>();
            pair.add(new GuidedSession.Watch("a", () -> {
                if ("answer".equals(how)) {
                    a.g.stop("Skipped");
                } else {
                    a.g.stop("app left");
                }
                return new EcarxReader.Reading("1", null, 0);
            }, true, false));
            pair.add(new GuidedSession.Watch("b", () -> {
                after[0]++;
                return new EcarxReader.Reading("1", null, 0);
            }, true, false));
            startDrive(a, pair);
            eq(-1, a.g.poll("drive", pair));
            eq(0, after[0]);
            eq(1, endpointLines(a.out(), GuidedSession.DRIVE_POLL));   // written by the ending, not again by the poll
        }
    }

    static void driveWatchesAll() throws Exception {
        // Row 1 / attacks 13, 14: every readable value is watched, the sign/navigation/HUD group first and with the signs'
        // line cap and reserve; private names never get in
        List<VehicleSignals.Signal> many = signals(3529 - 8, 100, 103);
        String[] extra = {"INavigation.FUNC_X", "IHUD.SETTING_FUNC_X", "IOther.FUNC_GUIDANCE_B", "IOther.FUNC_NAVI_A",
                "IOther.FUNC_HUD_C", "IFeature.FUNC_USER_ID", "IFeature.FUNC_VIN_CODE", "IFeature.SETTING_FUNC_PHONE_X"};
        for (String n : extra) {
            many.add(new VehicleSignals.Signal(n, VehicleSignals.Kind.FUNCTION, 0x40000000 + many.size(), 0, n));
        }
        List<GuidedSession.Watch> fixed = new ArrayList<>();
        fixed.add(new GuidedSession.Watch("ecarx:function:0x1", () -> new EcarxReader.Reading("1", null, 0), false, true));
        List<GuidedSession.Watch> out = Probes.driveWatches(null, fixed, many);
        eq(1 + 3529 - 3, out.size());   // the fixed one and every readable one, minus the three private names
        eq(fixed.get(0), out.get(0));
        Set<String> endpoints = new HashSet<>();
        for (GuidedSession.Watch w : out) {
            endpoints.add(w.endpoint);
        }
        for (VehicleSignals.Signal s : many.subList(many.size() - 3, many.size())) {
            check(!endpoints.contains(s.endpoint()), "a private name is not watched: " + s.key);
        }
        int reserved = 0;
        for (GuidedSession.Watch w : out.subList(1, out.size())) {
            reserved += w.sign ? 1 : 0;
        }
        eq(3 + 5, reserved);   // 3 sign names and the 5 navigation, HUD and guidance names
        for (GuidedSession.Watch w : out.subList(1, 9)) {
            check(w.sign, "the first-watched group leads and is reserved: " + w.endpoint);
        }
        check(!out.get(out.size() - 1).sign, "an ordinary value has no reserve");

        // Behaviour: a navigation value is still written once MAX_READS is full (the reserve)
        Rig r = new Rig();
        int[] tick = {0};
        List<GuidedSession.Watch> ws = changing(140, tick, false);
        final int[] nav = {0};
        ws.add(new GuidedSession.Watch("ecarx:function:0x4A", () -> new EcarxReader.Reading(String.valueOf(nav[0]), null, 0), true,
                Probes.isFirstWatched("INavigation.FUNC_X")));
        startDrive(r, ws);
        for (tick[0] = 0; tick[0] < 32; tick[0]++) {
            r.advance(1000);
            r.g.poll("drive", ws);
        }
        eq(GuidedSession.MAX_READS, r.g.totalReads());
        nav[0] = 9;
        r.advance(1000);
        r.g.poll("drive", ws);
        eq(1, endpointLines(r.out(), "ecarx:function:0x4A"));
        check(r.g.totalReads() > GuidedSession.MAX_READS, "the reserve took the navigation line");

        // Attack 15: Explore keeps its own cut; the drive path has none and shares no helper with it
        String probes = code(probeDir.resolve("src/com/zkerhub/link/readings/Probes.java"));
        int d = probes.indexOf("static List<VehicleSignals.Signal> driveSignals(");
        int dEnd = probes.indexOf("static List<GuidedSession.Watch> driveWatches(", d);
        check(d > 0 && dEnd > d && !probes.substring(d, dEnd).contains("MAX_EXPLORE_WATCHES"), "no cut in the drive path");
        eq(Probes.MAX_EXPLORE_WATCHES, Probes.exploreSignals(signals(3529, 100, 103)).size());
        int x = probes.indexOf("static List<VehicleSignals.Signal> exploreSignals(");
        int xEnd = probes.indexOf("\n    }\n", x);
        check(x > 0 && probes.substring(x, xEnd).contains("MAX_EXPLORE_WATCHES") && !probes.substring(x, xEnd).contains("driveSignals"),
                "the cut sits in exploreSignals, which does not call the drive path");
    }

    static void driveTapScreen() throws Exception {
        // MainActivity is not on the JVM: source pins (S175a; attacks 4, 5, 6, 18, 19)
        String raw = code(probeDir.resolve("src/com/zkerhub/link/readings/MainActivity.java"));
        String main = squash(raw);
        check(main.contains("finalbooleanhasTaps=step.drive||step.regen;") && main.contains("finalCellGridtaps=hasTaps?newCellGrid(this,ReadingsLook.TAP_GRID_COLUMNS):null;"),
                "the tap row is built for the drive step and the Regen sweep only (19, D24)");
        check(main.contains("GuidedSession.TAP_HEADING") && main.contains("for(finalStringlabel:tapLabels)")
                && main.contains("tapLabels=step.regen?GuidedSession.REGEN_TAPS:GuidedSession.DRIVE_TAPS;"),
                "heading and labels come from the session");
        // U28a: column B holds the question and answers first, then the tap row with its own heading (ReadingsLayoutTests J9 pins the order)
        check(main.indexOf("text(step.question") < main.indexOf("GuidedSession.TAP_HEADING"),
                "the tap row sits under the ending answers, with its own heading (18, U28a)");
        check(main.contains("middle.addView(taps,fullBelow());"), "its own grid, in column B");
        int at = raw.indexOf("guided.tap(label)");
        check(at > 0, "a tap calls guided.tap");
        int click = raw.lastIndexOf("onClick", at);
        check(!raw.substring(click, raw.indexOf("}));", at)).contains("guided.answer("), "a tap never goes through answer()");
        check(main.contains("taps.setVisibility(resumed?View.VISIBLE:View.GONE);"), "built in the resumed path too (6)");
        check(main.contains("taps.setVisibility(View.VISIBLE);"), "shown when Start is tapped");
        check(main.contains("finalbooleanlate=!running&&session.stepIndex==index&&guided.lateOpen(index);")
                && main.contains("finalbooleanresumed=late||running&&session.stepIndex==index;"),
                "a redraw after the limit keeps the answers and the tap row (4)");
        check(main.contains("elseif(session.stepIndex>=0&&guided.lateOpen(session.stepIndex)){openStep(session.stepIndex);"),
                "a screen opened after the limit passed hidden still shows the open question (5)");
        check(main.contains("session.tapMessage=guided.tap(label);"), "the line under the row says what happened");
        eq(2, lockBlocks(raw, "synchronized (watchLock)").size());
    }

    /* ------------------------------------------------------------------ probe 0.6.0: late answer and watch length */

    /** A session on fake clocks (wall time and elapsed time), with counters for the finish chain and the time-limit callback. */
    private static final class Rig {
        final long[] wall = {1_000_000};
        final long[] elapsed = {0};
        final Capture c = new Capture(0, "t");
        final GuidedSession g = new GuidedSession(c, () -> wall[0], () -> elapsed[0]);
        final AtomicInteger finished = new AtomicInteger();
        final AtomicInteger timeouts = new AtomicInteger();
        final GuidedSession.Listener listener = new GuidedSession.Listener() {
            @Override
            public void onPoll(String stepId, int changes, long elapsedMs) {
            }

            @Override
            public void onChange(String stepId, String endpoint, String before, String after, long sinceMarkerMs) {
            }

            @Override
            public void onTimeout(String stepId) {
                timeoutThread = Thread.currentThread();
                timeouts.incrementAndGet();
            }
        };
        volatile Thread timeoutThread;
        int timeoutsAtStart;

        void start(int step, long requestedMs) {
            timeoutsAtStart = timeouts.get();
            g.start(step, Collections.<GuidedSession.Watch>emptyList(), listener, finished::incrementAndGet, requestedMs);
        }

        /** Moves both clocks on by {@code ms}. */
        void advance(long ms) {
            wall[0] += ms;
            elapsed[0] += ms;
        }

        /**
         * The limit has passed: true once the step has ended with a timeout and told the listener, whether this call ended it or
         * the poll thread got there first (it runs on its own thread, so which one wins is not the test's to decide). The count is
         * taken from when the step started, so a poll thread that wins before this is called is still seen. If the timeout ran on
         * the calling thread, enforceDeadline must have said so; one that ends a step and answers false fails.
         */
        boolean expire() {
            boolean mine = g.enforceDeadline();
            long until = System.nanoTime() + 5_000_000_000L;
            while (timeouts.get() <= timeoutsAtStart && System.nanoTime() < until) {
                try {
                    Thread.sleep(5);
                } catch (InterruptedException e) {
                    throw new IllegalStateException(e);
                }
            }
            return timeouts.get() > timeoutsAtStart && !g.running() && mine == (timeoutThread == Thread.currentThread());
        }

        String out() {
            return c.toJsonLines(Capture.Profile.SUMMARY, wall[0]);
        }
    }

    private static final String LATE_MARKER = "\"late\":true";

    /** The markers of one step as raw lines. */
    private static List<String> markerLines(String out, String stepId) {
        List<String> lines = new ArrayList<>();
        for (String line : out.split("\n")) {
            if (line.contains("\"type\":\"marker\"") && line.contains("\"stepId\":\"" + stepId + "\"")) {
                lines.add(line);
            }
        }
        return lines;
    }

    static void lateAnswer() {
        // T1 / A1: the drive step hits its limit; two minutes later the owner taps an answer
        Rig r = new Rig();
        r.start(DRIVE, GuidedSession.DEFAULT_WATCH_MS);
        check(r.g.running() && !r.g.lateOpen(DRIVE), "no late answer while the step runs");
        r.advance(299_999);
        check(!r.g.enforceDeadline(), "one millisecond before the limit nothing ends");
        r.advance(1);
        check(r.expire() && !r.g.enforceDeadline(), "the limit ends it, once");
        check(!r.g.running(), "B3: not running after the limit (so no second end, no service start)");
        eq("timeout", r.g.lastEnd());
        check(r.g.lateOpen(DRIVE) && !r.g.lateOpen(0), "the late answer is open for this step only (item 9)");
        eq(1, r.timeouts.get());
        eq(1, r.finished.get());
        int reads = r.g.totalReads();
        r.advance(120_000);
        long tapAt = r.wall[0];
        eq(GuidedSession.Answered.LATE, r.g.answer("Saw speed signs"));
        // T4: a second tap, quickly, records nothing
        eq(GuidedSession.Answered.REFUSED, r.g.answer("Saw speed signs"));
        eq(GuidedSession.Answered.REFUSED, r.g.answer("No signs on the route"));
        check(!r.g.lateOpen(DRIVE), "buttons go away once answered");
        eq("timeout", r.g.lastEnd());   // item 11: the end reason, and so the one "off", stays "time limit"
        eq(reads, r.g.totalReads());    // item 3: the late path adds no reads
        eq(1, r.finished.get());        // item 3: onFinish ran once
        eq(1, r.timeouts.get());
        String out = r.out();
        eq(1, count(out, LATE_MARKER));
        eq(1, count(out, "\"answer\":\"timeout\""));
        eq(1, count(out, GuidedSession.DRIVE_DROPPED));   // item 3: no second driveDropped
        check(out.contains("\"markers\":3,"), "the end line counts the late marker (item 12): " + out);
        List<String> marks = markerLines(out, "drive");
        eq(3, marks.size());
        String late = marks.get(2);
        check(late.contains("\"stepIndex\":" + DRIVE + ",") && late.contains("\"answer\":\"Saw speed signs\"")
                && late.contains("\"at\":" + tapAt + ",") && late.endsWith(LATE_MARKER + "}"), "late marker: " + late);
        check(!marks.get(0).contains("\"late\"") && !marks.get(1).contains("\"late\""), "late:true only on the late marker (item 12)");
        check(marks.get(0).contains("\"answer\":\"started\",\"limitMs\":300000}"), "start marker carries limitMs (C3): " + marks.get(0));
        check(!marks.get(1).contains("limitMs"), "only the start marker has limitMs: " + marks.get(1));
        eq(-1, r.g.poll("drive", Collections.singletonList(new GuidedSession.Watch("x", () -> new EcarxReader.Reading("1", null, 0)))));   // nothing is watched again
        eq(reads, r.g.totalReads());

        // The same step run again: the first run's late answer is gone (item 6 / 7); the second run gets its own
        r.start(DRIVE, GuidedSession.DEFAULT_WATCH_MS);
        check(!r.g.lateOpen(DRIVE), "starting again clears the pending late answer");
        r.advance(300_000);
        check(r.expire() && r.g.lateOpen(DRIVE), "second run: its own late answer");
        r.advance(5_000);
        eq(GuidedSession.Answered.LATE, r.g.answer("No signs on the route"));
        out = r.out();
        eq(2, count(out, LATE_MARKER));
        eq(2, count(out, "\"answer\":\"timeout\""));
        eq(1, count(out, "\"answer\":\"No signs on the route\""));

        // T3: never answered, the next step starts normally; the old late answer cannot be given any more
        r.start(DRIVE, GuidedSession.DEFAULT_WATCH_MS);
        r.advance(300_000);
        r.g.enforceDeadline();
        check(r.g.lateOpen(DRIVE), "open before the next step");
        r.start(0, 0);
        check(!r.g.lateOpen(DRIVE) && r.g.running(), "the next step started; the late answer is gone");
        eq(GuidedSession.Answered.RECORDED, r.g.answer("Yes"));
        check(markerLines(r.out(), "gear").stream().noneMatch(l -> l.contains(LATE_MARKER)), "T3: no late marker for the next step");
        eq(2, count(r.out(), LATE_MARKER));
        eq(GuidedSession.Answered.REFUSED, r.g.answer("Yes"));   // T6: answered before the limit, nothing late

        // T5 / item 8: ended, exported or cancelled after the limit: the late answer is gone
        for (String how : new String[] {"stop", "clear"}) {
            Rig x = new Rig();
            x.start(5, GuidedSession.DEFAULT_WATCH_MS);
            x.advance(300_000);
            check(x.expire() && x.g.lateOpen(5), how);
            if (how.equals("stop")) {
                x.g.stop("sent to phone");
            } else {
                x.g.clearLate();
            }
            check(!x.g.lateOpen(5), how + ": cleared");
            eq(GuidedSession.Answered.REFUSED, x.g.answer("Yes, both sides"));
            eq(0, count(x.out(), LATE_MARKER));
            eq("timeout", x.g.lastEnd());
        }
        // Cancel / Back is stop("cancelled"): it clears too, even when nothing runs
        Rig y = new Rig();
        y.start(4, GuidedSession.DEFAULT_WATCH_MS);
        y.advance(300_000);
        y.g.enforceDeadline();
        y.g.stop("cancelled");
        eq(GuidedSession.Answered.REFUSED, y.g.answer("32-16-8-32"));

        // T6 / T7: answered normally, or the owner stops the step before the limit: no late answer
        Rig z = new Rig();
        z.start(5, GuidedSession.DEFAULT_WATCH_MS);
        eq(GuidedSession.Answered.REFUSED, z.g.answer("No"));   // a background step hides its question while it runs (N-PROBE-10)
        z.g.stopStep("turnSignal", GuidedSession.FINISHED);
        eq(GuidedSession.Answered.RECORDED, z.g.answer("No"));   // after a Finished tap the answer is a normal one
        check(!z.g.lateOpen(5), "T6: no late controls after a normal answer");
        z.start(5, GuidedSession.DEFAULT_WATCH_MS);
        z.g.stop("app left");
        z.advance(300_000);
        check(!z.g.enforceDeadline() && !z.g.lateOpen(5), "T7: a step stopped some other way never gets a late answer");
    }

    static void lateAnswerEdges() throws Exception {
        // T9 / item 1: a tap at the same moment as the limit is a normal answer or a late one, never both, never lost
        int normal = 0;
        int lateOnes = 0;
        for (int i = 0; i < 400; i++) {
            final Rig x = new Rig();
            x.start(DRIVE, GuidedSession.DEFAULT_WATCH_MS);
            Thread.sleep(3);   // the session's own first poll has run; from here only the two threads below can end the step
            x.advance(300_000);
            final AtomicReference<GuidedSession.Answered> res = new AtomicReference<>();
            final CountDownLatch go = new CountDownLatch(1);
            final int spin = (i % 40) * 150;
            Thread tap = new Thread(() -> {
                try {
                    go.await();
                } catch (InterruptedException ignored) {
                    // test ends
                }
                for (int s = 0; s < spin; s++) {
                    Thread.onSpinWait();
                }
                res.set(x.g.answer("Saw speed signs"));
            });
            final int espin = (i * 7 % 40) * 150;
            Thread limit = new Thread(() -> {
                try {
                    go.await();
                } catch (InterruptedException ignored) {
                    // test ends
                }
                for (int s = 0; s < espin; s++) {
                    Thread.onSpinWait();
                }
                x.g.enforceDeadline();
            });
            tap.start();
            limit.start();
            Thread.sleep(1);
            go.countDown();
            tap.join();
            limit.join();
            String out = x.out();
            // A running background step takes no answer (N-PROBE-10): a tap before the limit is refused, and the limit then leaves the question open
            check(res.get() != GuidedSession.Answered.RECORDED, "a running background step never takes an answer: " + res.get());
            if (res.get() == GuidedSession.Answered.REFUSED) {
                normal++;
                eq(0, count(out, LATE_MARKER));
                eq(1, count(out, "\"answer\":\"timeout\""));
                eq(2, markerLines(out, "drive").size());
                eq(0, count(out, "\"answer\":\"Saw speed signs\""));
                eq(1, x.finished.get());
                check(x.g.lateOpen(DRIVE), "the question stays open for the late answer");
                continue;
            } else {
                lateOnes++;
                eq(1, count(out, LATE_MARKER));
                eq(1, count(out, "\"answer\":\"timeout\""));
                eq(3, markerLines(out, "drive").size());
            }
            eq(1, count(out, "\"answer\":\"Saw speed signs\""));
            eq(1, x.finished.get());
            check(!x.g.lateOpen(DRIVE), "nothing stays open");
        }
        System.out.println("     T9 race: " + normal + " taps were refused first, " + lateOnes + " were late, of 400");

        // Item 12: the reads are at the cap; the late marker is still written (a marker is not a read)
        Rig q = new Rig();
        q.start(0, 0);
        final int[] n = {0};
        List<GuidedSession.Watch> flood = Collections.singletonList(new GuidedSession.Watch("gear", () -> new EcarxReader.Reading("v" + n[0], null, 0)));
        for (int i = 0; i < GuidedSession.MAX_READS + 500; i++) {
            n[0] = i;
            q.advance(10);
            q.g.poll("gear", flood);
        }
        eq(GuidedSession.MAX_READS, q.g.totalReads());
        q.advance(120_000);
        check(q.expire() && q.g.lateOpen(0), "gear step: any step with answers gets a late answer");
        eq(GuidedSession.Answered.LATE, q.g.answer("Yes"));
        String capped = q.out();
        check(capped.contains("\"reads\":" + GuidedSession.MAX_READS + ",\"markers\":3,"), "reads unchanged, three markers: "
                + capped.substring(capped.lastIndexOf("{\"type\":\"end\"")));

        // An answer that is not one of the step's buttons is refused and leaves the late answer open
        Rig b = new Rig();
        b.start(DRIVE, GuidedSession.DEFAULT_WATCH_MS);
        b.advance(300_000);
        b.g.enforceDeadline();
        eq(GuidedSession.Answered.REFUSED, b.g.answer("Bogus"));
        check(b.g.lateOpen(DRIVE), "a refused answer keeps it open");
        eq(GuidedSession.Answered.LATE, b.g.answer("Skipped"));

        // T10 and the screen: the late condition needs a question and buttons; the source has exactly that rule
        String src = code(probeDir.resolve("src/com/zkerhub/link/readings/GuidedSession.java"));
        check(src.contains("(\"timeout\".equals(answer) || finished) && !current.answers.isEmpty()"), "late only for a step with answer buttons (B5, T10)");
        // The late path never goes through finishLocked (item 3)
        Matcher am = Pattern.compile("Answered answer\\(String answer\\) \\{(.*?)\\n    \\}", Pattern.DOTALL).matcher(src);
        check(am.find(), "answer() found");
        String body = am.group(1);
        check(body.indexOf("finishLocked") < body.indexOf("lateRun")
                && count(body, "finishLocked") == 1 && count(body, "capture.marker(") == 1, "answer(): one finishLocked (normal), one marker (late)");

        // E6: a timer that never ran: the poll itself ends a step that is past its deadline
        Rig p = new Rig();
        p.start(5, 600_000);
        p.advance(600_000);
        eq(-1, p.g.poll("turnSignal", flood));
        check(!p.g.running() && "timeout".equals(p.g.lastEnd()) && p.g.lateOpen(5), "poll ends an overdue step");
        eq(1, p.timeouts.get());
    }

    static void watchLength() {
        // C2 / item 4: the exact set, in code, and nothing else
        eq(Arrays.asList(300_000L, 600_000L, 900_000L, 1_800_000L), GuidedSession.WATCH_LENGTHS_MS);
        eq(300_000L, GuidedSession.DEFAULT_WATCH_MS);
        long[] bad = {0, -1, -300_000, 1, 299_999, 120_000, 2_700_000, 3_600_000, 1_800_001, Long.MAX_VALUE, Long.MIN_VALUE};
        for (int i : new int[] {1, 2, 4, 5, 6, DRIVE, 8}) {
            GuidedSession.Step s = GuidedSession.STEPS.get(i);
            check(GuidedSession.allowsBackgroundWatch(s), s.id);
            for (long ok : GuidedSession.WATCH_LENGTHS_MS) {
                eq(ok, GuidedSession.limitFor(s, ok));
            }
            for (long b : bad) {
                eq(GuidedSession.defaultWatchMs(s), GuidedSession.limitFor(s, b));   // item 3: invalid becomes the step's default (5 minutes; the sweep 10)
            }
        }
        // C1 / W5: the other steps keep their own limit, whatever is asked
        for (int i : new int[] {0, 3}) {
            GuidedSession.Step s = GuidedSession.STEPS.get(i);
            check(!GuidedSession.allowsBackgroundWatch(s), s.id);
            for (long asked : new long[] {1_800_000, 300_000, 0, 2_700_000}) {
                eq(s.maxMs, GuidedSession.limitFor(s, asked));
            }
        }

        // W1 / item 1 / item 2: 30 minutes chosen: the run's value is held once and read everywhere
        Rig r = new Rig();
        r.start(5, 1_800_000);
        eq(1_800_000L, r.g.limitMs());
        List<String> m = markerLines(r.out(), "turnSignal");
        check(m.get(0).contains("\"limitMs\":1800000"), "W1: the start marker says 30 minutes: " + m.get(0));
        check(m.get(0).contains("after 30 minutes") && !saysFiveMinutes(m.get(0)), "the instruction in the marker states the chosen length (E4)");
        r.advance(300_000);
        check(!r.g.enforceDeadline() && r.g.running(), "a 30-minute step is still running at 5 minutes (item 1)");
        r.advance(1_499_999);
        check(!r.g.enforceDeadline(), "and at 29:59.999");
        r.advance(1);
        check(r.expire(), "W1: it stops at 30 minutes");
        eq("timeout", r.g.lastEnd());
        // C5: the late answer works the same after a 30-minute run, and its marker states that run's length
        r.advance(60_000);
        eq(GuidedSession.Answered.LATE, r.g.answer("Only one side"));
        String lateLine = markerLines(r.out(), "turnSignal").get(2);
        check(lateLine.contains("\"late\":true") && lateLine.contains("after 30 minutes") && !saysFiveMinutes(lateLine), lateLine);
        // A 30-minute run followed by a 5-minute run: the second shows 5 minutes (item 6)
        r.start(5, 300_000);
        eq(300_000L, r.g.limitMs());
        m = markerLines(r.out(), "turnSignal");
        check(m.get(m.size() - 1).contains("\"limitMs\":300000") && m.get(m.size() - 1).contains("after 5 minutes"), "W3 / 30 then 5: " + m.get(m.size() - 1));
        r.advance(300_000);
        check(r.expire(), "the 5-minute run stops at 5 minutes");
        // Invalid from code: 45 minutes becomes 5
        r.start(5, 2_700_000);
        eq(300_000L, r.g.limitMs());
        r.advance(300_000);
        check(r.expire(), "45 minutes became 5");
        // W4: 15 minutes on the AC step
        r.start(4, 900_000);
        r.advance(899_999);
        check(!r.g.enforceDeadline(), "W4: 15 minutes not yet");
        r.advance(1);
        check(r.expire(), "W4: stops at 15 minutes");
        // W3: the 4-argument start (nothing picked) is the default
        Rig d = new Rig();
        d.g.start(DRIVE, Collections.<GuidedSession.Watch>emptyList(), d.listener, null);
        eq(300_000L, d.g.limitMs());
        d.g.stop("x");
        // E3 / W5: every start marker has limitMs; a step without the picker keeps its own value
        Rig o = new Rig();
        for (int i = 0; i < GuidedSession.STEPS.size(); i++) {
            GuidedSession.Step s = GuidedSession.STEPS.get(i);
            o.start(i, 1_800_000);
            eq(GuidedSession.limitFor(s, 1_800_000), o.g.limitMs());
            o.g.stop("next");
        }
        for (GuidedSession.Step s : GuidedSession.STEPS) {
            String first = markerLines(o.out(), s.id).get(0);
            check(first.contains("\"limitMs\":" + (GuidedSession.allowsBackgroundWatch(s) ? 1_800_000 : s.maxMs)), s.id + ": " + first);
        }
        // E4: the written texts have the placeholder, never a fixed length
        for (GuidedSession.Step s : GuidedSession.STEPS) {
            check(!saysFiveMinutes(s.instruction), s.id + " template has no fixed 5 minutes");
            if (GuidedSession.allowsBackgroundWatch(s)) {
                check(s.instruction.contains("{limit}"), s.id + " template has the placeholder");
                for (long ms : GuidedSession.WATCH_LENGTHS_MS) {
                    String t = s.instructionFor(ms);
                    check(t.contains("after " + (ms / 60_000) + " minutes") && !t.contains("{limit}"), s.id + " " + ms);
                    if (ms != 300_000) {
                        check(!saysFiveMinutes(t), s.id + " " + ms + " does not say 5 minutes: " + t);
                    }
                }
            } else {
                eq(s.instruction, s.instructionFor(600_000));
            }
        }
    }

    private static boolean saysFiveMinutes(String s) {
        return Pattern.compile("(?<![0-9])5 minutes").matcher(s).find();
    }

    static void watchLengthTexts() throws IOException {
        // Item 1 / 6: the service's own backstop is the run's length, passed per start (BackgroundWatch.reset)
        BackgroundWatch.reset("Drive: watch everything", 1_800_000);
        eq(1_800_000L, BackgroundWatch.backstopMs());
        BackgroundWatch.reset("Turn signal", 300_000);
        eq(300_000L, BackgroundWatch.backstopMs());   // a 30-minute run then a 5-minute run
        BackgroundWatch.reset("x", 2_700_000);
        eq(300_000L, BackgroundWatch.backstopMs());   // invalid becomes 5 minutes here too
        BackgroundWatch.reset("x", 0);
        eq(300_000L, BackgroundWatch.backstopMs());
        for (long ms : GuidedSession.WATCH_LENGTHS_MS) {
            BackgroundWatch.reset("x", ms);
            eq(ms, BackgroundWatch.backstopMs());
            String t = BackgroundWatch.contentText("Drive: watch everything", ms);
            check(t.contains("after " + (ms / 60_000) + " minutes") && t.contains("Drive: watch everything"), t);
            check(ms == 300_000 || !saysFiveMinutes(t), "notification does not say 5 minutes: " + t);
        }
        check(!saysFiveMinutes(BackgroundWatch.contentText(null, 900_000)), "no step name, 15 minutes");
        check(BackgroundWatch.contentText(null, 2_700_000).contains("after 5 minutes"), "invalid length in the text becomes 5");
        eq("5 minutes", GuidedSession.minutesText(300_000));
        eq("30 minutes", GuidedSession.minutesText(1_800_000));

        String svc = code(probeDir.resolve("src/com/zkerhub/link/readings/BackgroundWatch.java"));
        check(!svc.contains("MAX_MS") && !svc.contains("300_000") && !svc.contains("300000"), "no fixed 5-minute backstop in the service");
        check(Pattern.compile("handler\\.postDelayed\\(new Runnable\\(\\) \\{.*?\\}, backstopMs\\(\\)\\);", Pattern.DOTALL).matcher(svc).find(),
                "the service backstop is backstopMs(), read at start");
        // No other file hard-codes a watch length: the one source is GuidedSession
        for (Path p : sources()) {
            String name = p.getFileName().toString();
            if (name.equals("GuidedSession.java") || name.equals("Probes.java")) {
                continue;
            }
            String c = code(p);
            check(!c.contains("900_000") && !c.contains("1_800_000") && !c.contains("600_000"), name + " hard-codes a watch length");
        }
        String gs = code(probeDir.resolve("src/com/zkerhub/link/readings/GuidedSession.java"));
        Matcher lm = Pattern.compile("WATCH_LENGTHS_MS\\s*=\\s*Collections\\.unmodifiableList\\(Arrays\\.asList\\(([^;]*)\\)\\);").matcher(gs);
        check(lm.find(), "the list is written as literals");
        eq("300_000L,600_000L,900_000L,1_800_000L", lm.group(1).replaceAll("\\s", ""));
        check(!gs.contains("2_700_000") && !gs.contains("45"), "no 45-minute value in GuidedSession");
    }

    static void watchEventsCap() {
        // E5 / item 9: hide, show and toggle thousands of times; the lines stay at 200 and the rest is counted
        Capture c = new Capture(0, "t");
        final long[] now = {1000};
        WatchEvents w = new WatchEvents(c, () -> now[0], "drive", 1000);
        for (int i = 0; i < 3000; i++) {
            now[0] += 100;
            w.shown();
            w.hidden();
            w.polled();
            w.back();
            w.countdown();
            w.on();
            w.off("switch");
        }
        check(w.countdown() && w.on() && w.off("time limit"), "the state machine still works past the cap");
        check(!w.isOn(), "and ends");
        check(w.summary() && !w.summary(), "one summary line only");
        String out = c.toJsonLines(Capture.Profile.SUMMARY, now[0]);
        eq(WatchEvents.MAX_LINES, count(out, "\"stepId\":\"drive\""));
        eq(WatchEvents.MAX_LINES, count(out, "\"type\":\"read\""));
        String[] lines = out.split("\n");
        String last = lines[lines.length - 2];
        Matcher m = Pattern.compile("\"after\":\"(\\d+) events not written; last watch state: off: time limit\"").matcher(last);
        check(m.find(), "the count and the last state are on the last line: " + last);
        int events = 3000 * 6 + 3;   // per round: shown, hidden, back, countdown, on, off; then countdown, on, off
        eq(events - (WatchEvents.MAX_LINES - 1), Integer.parseInt(m.group(1)));
        // A short watch: nothing dropped, no summary line
        Capture c2 = new Capture(0, "t");
        WatchEvents w2 = new WatchEvents(c2, () -> 5, "turnSignal", 0);
        w2.shown();
        w2.countdown();
        w2.on();
        w2.off("step ended");
        check(!w2.summary(), "nothing dropped, nothing written");
        eq(4, count(c2.toJsonLines(Capture.Profile.SUMMARY, 9), "\"type\":\"read\""));
    }

    /** The screen code can't run on the JVM; these rules read its source. */
    static void screenRules() throws IOException {
        String main = code(probeDir.resolve("src/com/zkerhub/link/readings/MainActivity.java"));
        // The tap uses what answer() reports; a refused or lost tap puts nothing on the board (item 1)
        check(Pattern.compile("GuidedSession\\.Answered result = guided\\.answer\\(a\\);\\s*if \\(result == GuidedSession\\.Answered\\.REFUSED\\) \\{[^}]*return;\\s*\\}\\s*answeredLate\\[0\\] = result == GuidedSession\\.Answered\\.LATE;\\s*board\\.step\\(step\\.id, step\\.title, result == GuidedSession\\.Answered\\.LATE \\? a \\+ \" \\(late\\)\" : a, ")
                .matcher(main).find(), "board entry only for a recorded tap; late ones say (late)");
        // The late answer goes away when the step screen, the list or the home screen is left, and on export (items 8, B2)
        for (String fn : new String[] {"private void showSteps() {", "private void showHome() {", "private void showQr(Capture.Profile profile, boolean same) {"}) {
            int at = main.indexOf(fn);
            check(at >= 0 && main.substring(at, Math.min(main.length(), at + 220)).contains("guided.clearLate();"), fn + " clears the late answer");
        }
        // CP41: every background-watch step ends at the home screen, every other at the steps list; no end of a step calls showSteps() directly
        for (GuidedSession.Step st : GuidedSession.STEPS) {
            check(GuidedSession.endsAtHome(st) == GuidedSession.allowsBackgroundWatch(st), "CP41 " + st.id + " ends at " + (GuidedSession.endsAtHome(st) ? "home" : "the list"));
        }
        int endAt = main.indexOf("private void endStep(int index) {");
        check(endAt >= 0 && main.substring(endAt, endAt + 220).replaceAll("\\s+", "").contains("if(GuidedSession.endsAtHome(GuidedSession.STEPS.get(index))){showHome();}else{showSteps();}"), "CP41 endStep: home or list by the step");
        check(count(main, "showSteps();") == 3, "CP41 showSteps() is called only by endStep, the redraw and All steps: " + count(main, "showSteps();"));
        // After the limit the step screen stays (when it has answer buttons); it is not rebuilt as the list (item 9)
        Matcher tm = Pattern.compile("public void timedOut\\(String stepId\\) \\{(.*?)\\n        \\}", Pattern.DOTALL).matcher(main);
        check(tm.find(), "the time-out handler found");
        String t = tm.group(1);
        check(t.contains("answersRow.getParent() == null") && t.contains("guided.lateOpen(session.stepIndex)") && t.contains("Answer when you're parked."), "late screen rules: " + t);
        // E6: coming back to the app ends an overdue step
        Matcher rm = Pattern.compile("protected void onResume\\(\\) \\{(.*?)\\n    \\}", Pattern.DOTALL).matcher(main);
        check(rm.find() && rm.group(1).contains("guided.enforceDeadline()"), "onResume checks the deadline");
        // C1 / C2 / W6: one picker, only for the three steps, built from the one list; locked on Start; opens at 5 each time
        check(main.contains("GuidedSession.WATCH_LENGTHS_MS") && !main.contains("1_800_000") && !main.contains("900_000")
                && !main.contains("2_700_000"), "the picker reads GuidedSession.WATCH_LENGTHS_MS and has no length of its own");
        int definitions = 0;
        int calls = 0;
        Matcher pm = Pattern.compile("addLengthPicker\\(").matcher(main);
        while (pm.find()) {
            String before = main.substring(Math.max(0, pm.start() - 140), pm.start());
            if (before.endsWith("private CellGrid ")) {
                definitions++;
            } else {
                calls++;
                check(before.contains("if (GuidedSession.allowsBackgroundWatch(step)) {"),
                        "the picker is built only inside allowsBackgroundWatch(step): " + before);
            }
        }
        eq(1, definitions);
        eq(1, calls);
        check(main.contains("final long[] chosenMs = {GuidedSession.defaultWatchMs(step)};") && !main.contains("static long chosen"),
                "W8: the choice is local to the step screen, opens at the step's default (5, the sweep 10), is never saved");
        check(main.contains("}, chosenMs[0]);") && !main.contains("startUnchecked"), "Start passes the chosen length to the session (E1)");
        check(main.contains("stepDeadline = SystemClock.elapsedRealtime() + guided.limitMs();"), "the deadline line uses the run's length");
        check(Pattern.compile("v\\.setEnabled\\(false\\);\\s*lockPicker\\(picker\\);").matcher(main).find(), "W2/E2: Start locks the picker");
        check(Pattern.compile("BackgroundWatch\\.reset\\(watched == null \\? null : watched\\.title, limit\\)").matcher(main).find()
                && main.contains("long limit = guided.limitMs();"), "the service is told the run's length (E1)");
        check(!main.contains("5 min"), "no screen text states a fixed 5 minutes (E4)");
        check(main.contains("guided.limitMs() - elapsedMs") && main.contains("\" left\""), "C3: the step screen shows the time left");
        check(main.contains("new WatchEvents(") && main.contains("events.summary()"), "the watch events' count line is written at the end (E5)");
        // The only code that may skip the length check is the test hook, and no source but GuidedSession names it
        for (Path p : sources()) {
            if (!p.getFileName().toString().equals("GuidedSession.java")) {
                check(!code(p).contains("startUnchecked"), p.getFileName() + " bypasses the length check");
            }
        }
        // Lock rule (item 10): the new calls stay out of the watch lock
        eq(Collections.<String>emptyList(), lockIssues(main));
        for (String call : new String[] {"guided.limitMs()", "guided.clearLate()", "guided.enforceDeadline()", "guided.lateOpen(0)"}) {
            check(!lockIssues(main.replaceFirst("synchronized \\(watchLock\\) \\{", "synchronized (watchLock) { " + call + ";")).isEmpty(),
                    call + " inside the watch lock fails");
        }
        String look = code(probeDir.resolve("src/com/zkerhub/link/readings/ReadingsLook.java"));
        // D-F (U6): the look of the home screen; the watch rules above are unchanged
        eq(Collections.<String>emptyList(), homeLookIssues(main, look));
        String plantHome = main.replace("openStep(index);\n                }\n            });\n            tiles.add", "startNow(index);\n                }\n            });\n            tiles.add");
        check(!homeLookIssues(plantHome, look).isEmpty(), "a watch card that does not open its step fails");
        // U6a: every way into a step connects the car reader first; a card only opens its step
        eq(Collections.<String>emptyList(), stepEntryIssues(main));
        String cardTail = "openStep(index);\n                }\n            });\n            tiles.add";
        check(!stepEntryIssues(main.replace(cardTail, "showStep(index);\n                }\n            });\n            tiles.add")).isEmpty(),
                "a card that calls showStep directly fails");
        check(!homeLookIssues(main.replace(cardTail, "guided.stop(\"card\");\n                    " + cardTail), look).isEmpty(),
                "a card that stops Guided first fails");
        check(!homeLookIssues(main.replace("if (!GuidedSession.allowsBackgroundWatch(s)) {\n                continue;\n            }\n", ""), look).isEmpty(),
                "every step shown as a card fails");
        // U6c: the card's listener body is exactly openStep(index); each of these breaks that
        for (String first : new String[] {"watchSwitched(false);", "endWatch();", "beginCountdown();", "events.off();"}) {
            check(!homeLookIssues(main.replace(cardTail, first + "\n                    " + cardTail), look).isEmpty(), "a card that calls " + first + " first fails");
        }
        check(!homeLookIssues(main.replace(cardTail, "openStep(0);\n                }\n            });\n            tiles.add"), look).isEmpty(),
                "every card opening step 0 fails");
        // U6d: each card opens its own step, and nothing else listens on a card
        eq(Collections.<String>emptyList(), watchCardIssues(main.substring(main.indexOf("card(\"Watches\")"), main.indexOf("card(\"Checks\")"))));
        for (String wrong : new String[] {"final int index = 0;", "final int index = i + 1;", "final int index = GuidedSession.STEPS.size() - 1 - i;"}) {
            check(!homeLookIssues(main.replace("final int index = i;", wrong), look).isEmpty(), "a card whose step is `" + wrong + "` fails");
        }
        check(!homeLookIssues(main.replace("GuidedSession.Step s = GuidedSession.STEPS.get(i);", "GuidedSession.Step s = GuidedSession.STEPS.get(i + 1);"), look).isEmpty(),
                "a card that shows another step's title fails");
        check(!homeLookIssues(main.replace("            tiles.add(row);", "            row.setOnLongClickListener(new View.OnLongClickListener() {\n"
                + "                @Override\n                public boolean onLongClick(View v) {\n                    guided.stop(\"x\");\n                    return true;\n                }\n"
                + "            });\n            tiles.add(row);"), look).isEmpty(), "a long-click on a card that stops a watch fails");
        // U6e: a helper called from the loop (it could add any listener, even on the title) fails
        String titleLine = "row.addView(text(s.title, ReadingsLook.TEXT_PRIMARY_SP, false));";
        check(main.contains(titleLine), "the card's title line is the one pinned");
        check(!homeLookIssues(main.replace(titleLine, titleLine + "\n            decorate(row);"), look).isEmpty(), "a helper called from the card loop fails");
        check(!homeLookIssues(main.replace("            tiles.add(row);", "            tiles.add(row);\n            tidy();"), look).isEmpty(),
                "a call added at the end of the card loop fails");
        String connectBody ="return reader.connected() ? null : reader.connect(getApplicationContext());";
        check(main.contains(connectBody), "connectReader's body is the one pinned");
        check(!stepEntryIssues(main.replace(connectBody, "return null;")).isEmpty(), "a connectReader that never connects fails");
        check(!stepEntryIssues(main.replace("        connectReader();\n        showStep(index);", "        if (index < 0) {\n            connectReader();\n        }\n        showStep(index);")).isEmpty(),
                "an entry that connects only when index < 0 fails");
        check(!stepEntryIssues(main.replace("        connectReader();\n        showStep(index);", "        if (index < 0) connectReader();\n        showStep(index);")).isEmpty(),
                "an entry that connects only when index < 0 (no braces) fails");
        check(!stepEntryIssues(main.replace(connectBody, "return reader.connected() ? null : null;")).isEmpty(), "a connectReader that connects only when connected fails");
        check(!stepEntryIssues(main.replace(connectBody, "return reader.connected() ? reader.connect(getApplicationContext()) : null;")).isEmpty(),
                "a connectReader that connects the wrong way round fails");
        // U6c: the same source with CRLF line endings reads the same, so the plants above still bite
        Path crlf = Files.createTempFile("main-crlf", ".java");
        try {
            Files.write(crlf, new String(Files.readAllBytes(probeDir.resolve("src/com/zkerhub/link/readings/MainActivity.java")), StandardCharsets.UTF_8)
                    .replace("\r\n", "\n").replace("\n", "\r\n").getBytes(StandardCharsets.UTF_8));
            eq(main, code(crlf));
        } finally {
            Files.deleteIfExists(crlf);
        }
        check(!stepEntryIssues(main.replace("        connectReader();\n        showStep(index);", "        showStep(index);")).isEmpty(), "an entry that does not connect fails");
        check(!stepEntryIssues(main.replace("String status = connectReader();", "String status = null;")).isEmpty(), "a steps list that does not connect fails");
        check(!homeLookIssues(main.replace("button(\"‹ Back\"", "button(\"Speed Limit\""), look).isEmpty(), "the old back label fails");
        check(!homeLookIssues(main.replace("setMinimumHeight(dp(ReadingsLook.RESULTS_MIN_HEIGHT_DP))", "setMinimumHeight(0)"), look).isEmpty(),
                "a results area with no minimum height fails");
        check(!homeLookIssues(main.replaceFirst("\"Background watch turns on in \"", "\"Background watch running \""), look).isEmpty(),
                "running shown during the countdown fails");
        check(!homeLookIssues(main.replace("private void showHome() {\n        screen = SCREEN_HOME;\n        guided.clearLate();\n        stopQr();\n        scrolling(false);",
                "private void showHome() {\n        screen = SCREEN_HOME;\n        guided.clearLate();\n        stopQr();\n        scrolling(true);"), look).isEmpty(),
                "a home page that scrolls as a whole fails");
    }

    /**
     * U6d: each Watch card opens its own step. The loop's own lines are pinned (index is the loop's i, the step is STEPS.get(i), the
     * card shows that step's title), then the cards that loop makes are worked out from the real steps: exactly the turn signal, AC
     * limit and drive steps, each opening its place in the steps list. Empty means fine.
     */
    static List<String> watchCardIssues(String cards) {
        List<String> issues = new ArrayList<>();
        String sq = cards.replaceAll("\\s+", "");
        if (!sq.contains("for(inti=0;i<GuidedSession.STEPS.size();i++){finalintindex=i;GuidedSession.Steps=GuidedSession.STEPS.get(i);")
                || !sq.contains("row.addView(text(s.title,ReadingsLook.TEXT_PRIMARY_SP,false));") || count(sq, "finalintindex=") != 1 || count(sq, "STEPS.get(") != 1) {
            issues.add("a watch card must show step i's title and open step i");
        }
        // U6e: the whole loop, exactly, so no helper call, listener or other line can be added to a card
        int loopAt = sq.indexOf("for(inti=0;");
        int loopEnd = sq.indexOf("watches.addView(grid(");
        String loop = loopAt < 0 || loopEnd < loopAt ? "" : sq.substring(loopAt, loopEnd);
        String pinned = "for (int i = 0; i < GuidedSession.STEPS.size(); i++) {\n"
                + "    final int index = i;\n"
                + "    GuidedSession.Step s = GuidedSession.STEPS.get(i);\n"
                + "    if (!GuidedSession.allowsBackgroundWatch(s)) {\n"
                + "        continue;\n"
                + "    }\n"
                + "    LinearLayout row = card(null);\n"
                + "    row.setMinimumHeight(dp(ReadingsLook.BUTTON_HEIGHT_DP));\n"
                + "    row.setGravity(Gravity.CENTER_VERTICAL);\n"
                + "    row.addView(text(s.title, ReadingsLook.TEXT_PRIMARY_SP, false));\n"
                + "    row.setOnClickListener(new View.OnClickListener() {\n"
                + "        @Override\n"
                + "        public void onClick(View v) {\n"
                + "            openStep(index);\n"
                + "        }\n"
                + "    });\n"
                + "    tiles.add(row);\n"
                + "}\n";
        if (!loop.equals(pinned.replaceAll("\\s+", ""))) {
            issues.add("the Watch card loop is not exactly the pinned one");
        }
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < GuidedSession.STEPS.size(); i++) {
            GuidedSession.Step step = GuidedSession.STEPS.get(i);
            if (GuidedSession.allowsBackgroundWatch(step)) {
                ids.add(step.id + "@" + i + ":" + step.title);
            }
        }
        List<String> names = new ArrayList<>();
        for (String id : ids) {
            names.add(id.substring(0, id.indexOf('@')));
        }
        Collections.sort(names);
        if (!names.equals(Arrays.asList("acLimit", "drive", "everyValue", "explore", "factory360", "navSweep", "rawCapture", "regenSweep", "sentry", "signSpeed", "turnSignal"))) {
            issues.add("the watch cards are not the nine background steps: " + ids);
        }
        return issues;
    }

    /** U6a: the one entry into a step, read from the source. Empty means fine. */
    static List<String> stepEntryIssues(String main) {
        List<String> issues = new ArrayList<>();
        int at = main.indexOf("private void openStep(int index) {");
        int end = at < 0 ? -1 : main.indexOf("}", at);
        if (at < 0 || end < at) {
            issues.add("openStep not found");
            return issues;
        }
        String entry = main.substring(at + "private void openStep(int index) {".length(), end).replaceAll("\\s+", "");
        if (!entry.equals("connectReader();showStep(index);")) {
            issues.add("openStep must connect the reader, then show the step");
        }
        // the definition plus the one call inside openStep are the only mentions of showStep
        if (count(main, "showStep(") != 2) {
            issues.add("showStep is called from outside openStep");
        }
        // U6c: connectReader's whole body, so it really connects when the reader is not connected
        int cr = main.indexOf("private String connectReader() {");
        int crEnd = cr < 0 ? -1 : main.indexOf("}", cr);
        String crBody = cr < 0 || crEnd < cr ? "" : main.substring(cr + "private String connectReader() {".length(), crEnd).replaceAll("\\s+", "");
        if (!crBody.equals("returnreader.connected()?null:reader.connect(getApplicationContext());")) {
            issues.add("connectReader must connect the car reader when it is not connected");
        }
        int steps = main.indexOf("private void showSteps() {");
        int stepsEnd = main.indexOf("private void openStep(", steps);
        if (steps < 0 || stepsEnd < steps || !main.substring(steps, stepsEnd).contains("String status = connectReader();")) {
            issues.add("the steps list must connect through connectReader");
        }
        if (count(main, "reader.connect(") != 1) {
            issues.add("the reader is connected in one place only");
        }
        return issues;
    }

    /** D-F: what the Car readings home screen must look like, read from the source (the JVM can't run the activity). Empty means fine. */
    static List<String> homeLookIssues(String main, String look) {
        List<String> issues = new ArrayList<>();
        int at = main.indexOf("private void showHome() {");
        int end = main.indexOf("private LinearLayout card(String title) {");
        if (at < 0 || end < at) {
            issues.add("showHome not found");
            return issues;
        }
        String home = main.substring(at, end);
        if (!home.contains("button(\"‹ Back\"") || !home.contains("finish();") || !home.contains("text(\"Car readings\", ReadingsLook.TEXT_TITLE_SP, true)")) {
            issues.add("top bar is not \"‹ Back\" and \"Car readings\"");
        }
        if (main.contains("\"Speed Limit\"") || main.contains("Zker Hub Link · Car readings")) {
            issues.add("an old title or back label is left");
        }
        int w = home.indexOf("card(\"Watches\")");
        int c = home.indexOf("card(\"Checks\")");
        if (w < 0 || c < w) {
            issues.add("groups are not Watches, then Checks (Send to phone is in the bar, U28a O2)");
        }
        String cards = w >= 0 && c > w ? home.substring(w, c) : "";
        // U6c: the listener body is exactly openStep(index), the card's own step
        int click = cards.indexOf("public void onClick(View v) {");
        int clickEnd = click < 0 ? -1 : cards.indexOf("}", click);
        String clickBody = click < 0 || clickEnd < click ? "" : cards.substring(click + "public void onClick(View v) {".length(), clickEnd).replaceAll("\\s+", "");
        if (!cards.replaceAll("\\s+", " ").contains("if (!GuidedSession.allowsBackgroundWatch(s)) { continue; }") || !clickBody.equals("openStep(index);")
                || cards.contains("showStep(") || cards.contains("guided.") || home.contains("guided.start(") || home.contains("session.beginRun(")
                || home.contains("BackgroundWatch.") || count(cards, "setOnClickListener(") != 1
                || count(cards, "setOn") != 1 || cards.contains("setLongClickable")) {   // no long-click or touch listener on a card
            issues.add("a watch card must only open its step");
        }
        issues.addAll(watchCardIssues(cards));
        if (!home.contains("scrolling(false);") || home.contains("scrolling(true);")) {
            issues.add("the home page is fixed: its columns scroll, not the page (U28a O1)");
        }
        if (!home.contains("results.setMinimumHeight(dp(ReadingsLook.RESULTS_MIN_HEIGHT_DP))")) {
            issues.add("the results area needs its minimum height");
        }
        int minHeight = -1;
        Matcher mm = Pattern.compile("RESULTS_MIN_HEIGHT_DP\\s*=\\s*(\\d+);").matcher(look);
        if (mm.find()) {
            minHeight = Integer.parseInt(mm.group(1));
        }
        if (minHeight <= 0) {
            issues.add("RESULTS_MIN_HEIGHT_DP must be above 0");
        }
        // The countdown says when the watch turns on, in both places that write it; nothing in it says "running"
        if (count(main, "\"Background watch turns on in \" + WatchEvents.secondsUp(") != 2) {
            issues.add("the countdown wording \"turns on in N s\" must appear in both places");
        }
        return issues;
    }

    /**
     * W7: runs the drive step for 30 minutes on fake clocks (1800 polls) with 400 endpoints that change every poll, a map
     * broadcast every poll and screen events every poll, writing into {@code c}.
     */
    private static void floodedDrive(Capture c, long t0, Random r, boolean random, int[] ids, int count) {
        final long[] wall = {t0 + 100_000};
        final long[] elapsed = {0};
        GuidedSession g = new GuidedSession(c, () -> wall[0], () -> elapsed[0]);
        final int[] tick = {0};
        List<GuidedSession.Watch> watches = new ArrayList<>();
        for (int i = 0; i < 400; i++) {
            final int k = i;
            int pick = random ? r.nextInt(0x0FFFFFFF) | 0x20000000 : ids[i % count];
            watches.add(new GuidedSession.Watch("ecarx:function:" + VehicleSignals.hex(pick),
                    () -> new EcarxReader.Reading(String.valueOf(random ? (tick[0] * 7919 + k) % 100_000 : tick[0] + k), null, 0), false, i < 30));
        }
        g.start(DRIVE, Collections.<GuidedSession.Watch>emptyList(), null, null, GuidedSession.WATCH_LENGTHS_MS.get(3));
        eq(1_800_000L, g.limitMs());
        for (int i = 0; i < GuidedSession.MAX_DRIVE_TAPS; i++) {   // S175: the most taps a step takes are in the size check
            g.tap(GuidedSession.DRIVE_TAPS.get(i % GuidedSession.DRIVE_TAPS.size()));
        }
        WatchEvents events = new WatchEvents(c, () -> wall[0], "drive", wall[0]);
        events.shown();
        String broadcast = "broadcast:" + MapBroadcasts.ACTIONS.get(0);
        for (tick[0] = 0; tick[0] < 1799; tick[0]++) {
            wall[0] += 1000;
            elapsed[0] += 1000;
            g.poll("drive", watches);
            g.broadcastLine(broadcast, null, randomText(r, random, MapBroadcasts.MAX_LINE_CHARS));
            events.hidden();
            events.polled();
            events.back();
            events.countdown();
            events.on();
            events.off("switch");
        }
        check(g.running(), "still running one second before 30 minutes");
        wall[0] += 1000;
        elapsed[0] += 1000;
        check(g.enforceDeadline() || !g.running(), "the 30-minute limit ended the drive");
        eq("timeout", g.lastEnd());
        events.off("time limit");
        events.summary();
        check(g.totalReads() >= GuidedSession.MAX_READS && g.totalReads() <= GuidedSession.MAX_READS + GuidedSession.DRIVE_SIGN_RESERVE + 1,
                "the flood reached the read cap and stayed inside the reserve (plus the broadcast count line): " + g.totalReads());
    }

    /* ------------------------------------------------------------------ app part (speed-limit display) */

    /** The app part's own rules (owner, 3 Nov 2026): internet, location, overlay and audio, but never the car or the background. */
    static final String[] APP_FORBIDDEN = {
            "openCamera", "createCaptureSession", "setFunctionValue", "setCustomizeFunctionValue", "WakeLock",
            "newWakeLock", "WAKE_LOCK", "RECEIVE_BOOT_COMPLETED", "START_STICKY", "START_REDELIVER_INTENT",
            "AlarmManager", "JobScheduler", "WorkManager", "MediaRecorder", "AudioRecord", "Socket", "ServerSocket",
            "DatagramSocket", "ProcessBuilder", "Runtime.getRuntime", "MethodHandle", "newProxyInstance", ".invoke(",
            "getDeclaredField", "getField(", "getDeclaredMethod", "getMethod(", "setAccessible", "Class.forName",
            "getDeclaredConstructor", "setKeepScreenOn", "setStreamVolume", "adjustStreamVolume"};
    static final String[] APP_NETWORK = {"HttpURLConnection", "HttpsURLConnection", "URLConnection", "openConnection",
            "openStream", "new URL(", "java.net.URL", "java.net.http"};
    static final Pattern APP_URL_CTOR = Pattern.compile("\\bURL\\s*\\(");
    static final Pattern APP_COLOUR = Pattern.compile("Color\\.(?:rgb|argb|parseColor)\\(|0[xX](?:_*[0-9a-fA-F]){8}"
            + "|\"#(?:[0-9a-fA-F]{8}|[0-9a-fA-F]{6}|[0-9a-fA-F]{3})\"");
    /** Animation and delay: only Anim may name these (DECISIONS S48 G4); the class-file check below is the stronger one. */
    static final String[] APP_ANIM = {"ValueAnimator", "ObjectAnimator", "AnimatorSet", ".animate(", "postDelayed",
            "postOnAnimation", "postAtTime", "Choreographer", "setDuration(", "LayoutTransition", "TimerTask", "new Timer(",
            "setRotation("};
    /** A size written as a number outside Theme (F24). Zero is fine; a name or an expression is fine. */
    static final Pattern APP_SIZE_CALL = Pattern.compile("\\b(?:dp|sp|dip|setTextSize|setStrokeWidth|setMinimumWidth|setMinimumHeight"
            + "|setWidth|setHeight|setElevation|setPadding|setMargins|setLayoutParams)\\s*\\(");
    /** A number written in source: decimal, fraction or hex, with an optional f, d or l. */
    static final Pattern APP_NUMBER = Pattern.compile("(?<![\\w.])(?:0[xX][0-9a-fA-F_]+|\\d[\\d_]*\\.?\\d*|\\.\\d+)[fFdDlL]?(?![\\w.])");

    /** True if a size-setting call has a number other than a plain 0 among its arguments (F24, S55). */
    static boolean sizeLiteral(String code) {
        Matcher m = APP_SIZE_CALL.matcher(code);
        while (m.find()) {
            int depth = 1;
            int end = m.end();
            while (end < code.length() && depth > 0) {
                char ch = code.charAt(end++);
                depth += ch == '(' ? 1 : ch == ')' ? -1 : 0;
            }
            Matcher n = APP_NUMBER.matcher(code.substring(m.end(), end));
            while (n.find()) {
                String t = n.group().replaceAll("[fFdDlL_]$", "");
                if (!t.matches("0+(\\.0*)?")) {
                    return true;
                }
            }
        }
        return false;
    }
    /** The only app files with an exemption, by exact path at the package root. */
    static final String APP_NET_FILE = "TomTomClient.java";
    static final String APP_GITHUB_FILE = "GitHubClient.java";
    static final String APP_APK_PROVIDER_FILE = "ApkFileProvider.java";
    static final String APP_SERVICE_FILE = "DriveService.java";
    /** The two files that may start a foreground service, each for itself (C2, C5). */
    static final Set<String> APP_FOREGROUND_FILES = new HashSet<>(Arrays.asList("DriveService.java", "ChargeService.java"));
    static final String APP_CHARGE_FILE = "ChargeService.java";
    /** What ChargeService may not name (C2, C6): the screen-off ending, the location, windows and receivers belong to the drive. */
    static final String[] APP_CHARGE_FORBIDDEN = {"ACTION_SCREEN_OFF", "LocationManager", "addView", "registerReceiver"};
    static final String APP_THEME_FILE = "Theme.java";
    static final String APP_ANIM_FILE = "Anim.java";

    private static Path appDir() {
        return probeDir.resolve("src/com/zkerhub/link/app");
    }

    /** Like {@link #code}, but a // inside a string literal (https://) is not a comment. */
    static String appCode(String s) {
        StringBuilder out = new StringBuilder();
        int i = 0;
        int n = s.length();
        while (i < n) {
            char c = s.charAt(i);
            if (c == '"' || c == '\'') {
                int j = i + 1;
                while (j < n && s.charAt(j) != c && s.charAt(j) != '\n') {
                    j += s.charAt(j) == '\\' ? 2 : 1;
                }
                j = Math.min(j + 1, n);
                out.append(s, i, j);
                i = j;
            } else if (c == '/' && i + 1 < n && s.charAt(i + 1) == '*') {
                int j = s.indexOf("*/", i + 2);
                i = j < 0 ? n : j + 2;
                out.append(' ');
            } else if (c == '/' && i + 1 < n && s.charAt(i + 1) == '/') {
                while (i < n && s.charAt(i) != '\n') {
                    i++;
                }
            } else {
                out.append(c);
                i++;
            }
        }
        return out.toString();
    }

    private static Map<String, String> appSources() throws IOException {
        Map<String, String> codeByFile = new TreeMap<>();
        if (!Files.isDirectory(appDir())) {
            return codeByFile;
        }
        try (Stream<Path> s = Files.walk(appDir())) {
            for (Path p : s.filter(f -> f.toString().endsWith(".java")).sorted().collect(Collectors.toList())) {
                codeByFile.put(appDir().relativize(p).toString().replace('\\', '/'), appCode(new String(Files.readAllBytes(p), StandardCharsets.UTF_8)));
            }
        }
        return codeByFile;
    }

    /** ChargeService.java and every app file whose class ChargeService names, one level (C12, C13). */
    static Set<String> chargeReach(Map<String, String> codeByFile) {
        Set<String> reach = new HashSet<>();
        String charge = codeByFile.get(APP_CHARGE_FILE);
        for (Map.Entry<String, String> e : codeByFile.entrySet()) {
            String file = e.getKey().substring(e.getKey().lastIndexOf('/') + 1);
            String cls = file.substring(0, file.length() - ".java".length());
            if (e.getKey().equals(APP_CHARGE_FILE)
                    || charge != null && Pattern.compile("\\b" + Pattern.quote(cls) + "\\b").matcher(charge).find()) {
                reach.add(e.getKey());
            }
        }
        return reach;
    }

    /** Ids that appear on more than one plant header, so a later plant cannot silently replace an earlier one. */
    static List<String> duplicatePlantIds(List<String> lines) {
        List<String> dups = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (String line : lines) {
            if (line.startsWith("=== ")) {
                String id = line.substring(4).split("\\s*\\|\\s*")[0];
                if (!seen.add(id)) {
                    dups.add(id);
                }
            }
        }
        return dups;
    }

    /** What breaks the app part's rules in these sources (file name to code, comments stripped). Empty means fine. */
    static List<String> appIssues(Map<String, String> codeByFile) {
        List<String> issues = new ArrayList<>();
        Set<String> chargeReach = chargeReach(codeByFile);
        for (Map.Entry<String, String> e : codeByFile.entrySet()) {
            String name = e.getKey();
            String c = e.getValue();
            for (String w : APP_FORBIDDEN) {
                if (c.contains(w)) {
                    issues.add(name + " uses forbidden " + w);
                }
            }
            Matcher m = Pattern.compile("(?i)\"http[^\"]*").matcher(c);
            while (m.find()) {
                String u = m.group();
                boolean okTomTom = name.equals(APP_NET_FILE) && u.startsWith("\"https://api.tomtom.com/");
                boolean okGitHub = name.equals(APP_GITHUB_FILE)
                        && (u.equals("\"https")
                        || u.startsWith("\"https://github.com/") || u.startsWith("\"https://api.github.com/")
                        || u.startsWith("\"https://raw.githubusercontent.com/")
                        || u.startsWith("\"https://objects.githubusercontent.com/")
                        || u.startsWith("\"https://release-assets.githubusercontent.com/"));
                if (!okTomTom && !okGitHub) {
                    issues.add(name + " has a URL outside allowed hosts: " + u);
                }
            }
            if (!name.equals(APP_NET_FILE) && !name.equals(APP_GITHUB_FILE)) {
                for (String w : APP_NETWORK) {
                    if (c.contains(w)) {
                        issues.add(name + " uses network class " + w + " outside TomTomClient/GitHubClient");
                    }
                }
                if (APP_URL_CTOR.matcher(c).find()) {
                    issues.add(name + " builds a URL outside TomTomClient/GitHubClient");
                }
            }
            if (!APP_FOREGROUND_FILES.contains(name) && c.contains("startForeground")) {
                issues.add(name + " starts a foreground service outside DriveService and ChargeService");
            }
            if (chargeReach.contains(name)) {
                for (String w : APP_CHARGE_FORBIDDEN) {
                    if (c.contains(w)) {
                        issues.add(name + " uses " + w + " (the charging service has no screen-off ending, location, window or receiver)");
                    }
                }
            }
            if (!name.equals(APP_CHARGE_FILE)) {
                int named = count(c, "ChargeService");
                Matcher cm = Pattern.compile("\\bChargeService\\s*\\.\\s*(?:start|stop)\\s*\\(").matcher(c);
                int allowed = 0;
                while (cm.find()) {
                    allowed++;
                }
                if (named != allowed) {
                    issues.add(name + " names ChargeService other than ChargeService.start( or ChargeService.stop( (C13)");
                }
            }
            if (APP_FOREGROUND_FILES.contains(name)) {
                for (String issue : startCommandIssues(c)) {
                    issues.add(name + ": " + issue);
                }
            }
            if (!name.equals(APP_THEME_FILE) && APP_COLOUR.matcher(c).find()) {
                issues.add(name + " has a colour literal outside Theme");
            }
            if (!name.equals(APP_NET_FILE) && !name.equals("AppKeys.java") && c.contains("TOMTOM_KEY")) {
                issues.add(name + " reads TOMTOM_KEY outside TomTomClient");
            }
            if (!name.equals(APP_ANIM_FILE)) {
                for (String w : APP_ANIM) {
                    if (c.contains(w)) {
                        issues.add(name + " uses " + w + " outside Anim");
                    }
                }
            }
            if (!name.equals(APP_THEME_FILE) && sizeLiteral(c)) {
                issues.add(name + " has a size written as a number outside Theme");
            }
            if (c.contains("FLAG_KEEP_SCREEN_ON") || c.toLowerCase(java.util.Locale.ROOT).contains("keepscreenon")) {
                issues.add(name + " keeps the screen on");
            }
            // S186b, S186c: the drive ends on screen off unless the developer switch keeps it (and only when the screen is really off)
            if (name.endsWith(APP_SERVICE_FILE) && c.contains("ACTION_SCREEN_OFF")
                    && !(c.contains("OpenStart.endsOnScreenOff(") && c.contains("isInteractive()") && c.contains("prefs.devMode()")
                    && c.contains("prefs.keepSign()") && c.contains("stopDrive()"))) {
                issues.add(name + " does not end the drive on screen off unless developer mode and the keep-the-sign switch are both on");
            }
            if (name.endsWith("OpenStart.java") && !c.replaceAll("\\s+", "").contains("return!interactive&&!(devMode&&keepSwitch);")) {
                issues.add(name + " screen-off decision is not: screen off and not (developer mode AND the keep-the-sign switch)");
            }
            if (name.endsWith("AppPrefs.java") && !c.contains("prefs.getBoolean(KEEP_SIGN, false)")) {
                issues.add(name + " does not store the keep-the-sign switch off by default");
            }
        }
        return issues;
    }

    /** What breaks the rule that the probe knows nothing of the app part. Empty means fine. */
    static List<String> probeIsolationIssues(Map<String, String> rawByFile) {
        List<String> issues = new ArrayList<>();
        for (Map.Entry<String, String> e : rawByFile.entrySet()) {
            if (e.getValue().replaceAll("\\s+", "").contains("com.zkerhub.link.app")) {
                issues.add(e.getKey() + " names com.zkerhub.link.app");
            }
        }
        return issues;
    }

    static void appRules() throws IOException {
        eq(Collections.<String>emptyList(), appIssues(appSources()));
    }

    private static void breaks(String file, String source, String what) {
        Map<String, String> one = new TreeMap<>();
        one.put(file, appCode(source));
        check(!appIssues(one).isEmpty(), what + " fails");
    }

    static void appRulesNegative() {
        Map<String, String> fine = new TreeMap<>();
        fine.put("Warn.java", appCode("class Warn { int x = 1; /* openCamera */ // WakeLock\n String s = \"a\"; }"));
        fine.put("TomTomClient.java", appCode("class T { String u = \"https://api.tomtom.com/search\"; // x\n"
                + " Object o = new java.net.URL(u); URLConnection c; String k = TOMTOM_KEY; }"));
        fine.put("DriveService.java", appCode("class D { void f() { startForegroundService(i); } int onStartCommand(Intent i, int f, int s) { return START_NOT_STICKY; } }"));
        fine.put("ChargeService.java", appCode("class C { void f() { startForeground(1, n); startForegroundService(i); } int onStartCommand(Intent i, int f, int s) { return START_NOT_STICKY; } }"));
        fine.put("Theme.java", appCode("class Th { int a = 0xFF112233; int b = Color.rgb(1, 2, 3); String s = \"#fff\"; }"));
        fine.put("AppKeys.java", appCode("final class AppKeys { static final String TOMTOM_KEY = \"\"; }"));
        eq(Collections.<String>emptyList(), appIssues(fine));
        for (String w : APP_FORBIDDEN) {
            breaks("Warn.java", "class W { void f() { " + w + " } }", "planted " + w);
        }
        // S73 gate gap: the screen-on call and the stream-volume calls are named in the list, not only caught by the
        // broader keepScreenOn text rule; the issue names the call itself
        for (String w : new String[] {"setKeepScreenOn", "setStreamVolume", "adjustStreamVolume"}) {
            check(Arrays.asList(APP_FORBIDDEN).contains(w), w + " is in APP_FORBIDDEN");
            Map<String, String> plant = Collections.singletonMap("Warn.java", appCode("class W { void f() { v." + w + "(1); } }"));
            check(appIssues(plant).contains("Warn.java uses forbidden " + w), w + " is reported by name: " + appIssues(plant));
        }
        check(!appCode("a // openCamera\nb").contains("openCamera"), "comments are stripped");
        check(appCode("String u = \"https://x\";").contains("https://x"), "// inside a string stays");
        for (String w : APP_NETWORK) {
            breaks("Warn.java", "class W { void f() { " + w + " } }", w + " outside TomTomClient");
        }
        breaks("TomTomClient.java", "class T { String u = \"http://api.tomtom.com/\"; }", "a plain http URL");
        breaks("TomTomClient.java", "class T { String u = \"https://example.com/\"; }", "another host");
        breaks("TomTomClient.java", "class T { String u = \"https://api.tomtom.com.evil.com\"; }", "a host without the slash");
        breaks("Warn.java", "class W { void f() { startForeground(1, n); } }", "startForeground outside DriveService");
        breaks("Warn.java", "class W { void f() { startForegroundService(i); } }", "startForegroundService outside DriveService");
        for (String col : new String[] {"Color.rgb(1,2,3)", "Color.argb(1,2,3,4)", "Color.parseColor(s)", "0xFF112233",
                "0x80ffffff", "\"#abc\"", "\"#aabbcc\"", "\"#80aabbcc\""}) {
            breaks("Warn.java", "class W { Object o = " + col + "; }", "colour " + col + " outside Theme");
        }
        check(appIssues(Collections.singletonMap("Warn.java", appCode("class W { int v = 0xFF; String s = \"#hash\"; }"))).isEmpty(),
                "short hex and non-colour strings are not colours");
        breaks("Warn.java", "class W { String k = TOMTOM_KEY; }", "TOMTOM_KEY outside TomTomClient");
        // brief 07: the bypasses the refuter found
        Map<String, String> dup = new TreeMap<>();
        dup.put("a/Dup.java", appCode("class D { PowerManager.WakeLock w; }"));
        dup.put("b/Dup.java", appCode("class D { }"));
        check(!appIssues(dup).isEmpty(), "same-name files in two folders are both checked");
        breaks("Open.java", "class O { Object o = new java.net.URL(\"https://evil.example.com/\").openStream(); }", "java.net.URL outside TomTomClient");
        breaks("Open.java", "class O { Object o = new URL (u); }", "a spaced URL constructor outside TomTomClient");
        breaks("TomTomClient.java", "class T { String u = \"HTTPS://evil.example.com/\"; }", "an upper-case HTTPS URL");
        breaks("Open.java", "class O { String u = \"https://api.tomtom.com/x\"; }", "a TomTom URL outside TomTomClient");
        breaks("x/DriveService.java", "class D { void f() { startForeground(1, n); } }", "startForeground in a subfolder DriveService");
        // E3a, X19: ChargeService starts a foreground service for itself, and has none of the drive's powers
        breaks("x/ChargeService.java", "class C { void f() { startForeground(1, n); } }", "startForeground in a subfolder ChargeService");
        breaks("Charge.java", "class C { void f() { startForeground(1, n); } }", "startForeground in a file near ChargeService");
        breaks("ChargeServiceX.java", "class C { void f() { startForegroundService(i); } }", "startForegroundService in ChargeServiceX");
        for (String w : new String[] {"ACTION_SCREEN_OFF", "LocationManager", "addView", "registerReceiver"}) {
            breaks("ChargeService.java", "class C { void f() { x = " + w + "; } }", "ChargeService naming " + w);
        }
        breaks("ChargeService.java", "class C { int onStartCommand(Intent i, int f, int s) { return START_STICKY; } }", "a sticky ChargeService");
        breaks("ChargeService.java", "class C { int onStartCommand(Intent i, int f, int s) { return 1; } }", "a literal return in ChargeService");
        breaks("DriveService.java", "class D { int onStartCommand(Intent i, int f, int s) { return 1; } }", "a literal return in DriveService");
        breaks("DriveService.java", "class D { int onStartCommand(Intent i, int f, int s) { if (x) { return START_STICKY; } return START_NOT_STICKY; } }", "a sticky branch in DriveService");
        breaks("ChargeService.java", "class C { }", "a ChargeService with no onStartCommand");
        // C12: the forbidden words count in any file that names ChargeService or that ChargeService names
        Map<String, String> reach = new TreeMap<>();
        String sc = " int onStartCommand(Intent i, int f, int s) { return START_NOT_STICKY; }";
        reach.put("ChargeService.java", appCode("class C { Helper h;" + sc + " }"));
        reach.put("Helper.java", appCode("class Helper { void f() { x = ACTION_SCREEN_OFF; } }"));
        check(!appIssues(reach).isEmpty(), "a helper with ACTION_SCREEN_OFF used by ChargeService fails");
        reach.put("Helper.java", appCode("class Helper { void f() { x = 1; } }"));
        eq(Collections.<String>emptyList(), appIssues(reach));
        reach.put("Caller.java", appCode("class Caller { void f() { ChargeService.start(this); ChargeService.stop(this); w.addView(v); } }"));
        eq(Collections.<String>emptyList(), appIssues(reach));
        for (String member : new String[] {"running()", "ACTION_X", "state", "onStartCommand(i, 0, 0)"}) {
            reach.put("Caller.java", appCode("class Caller { void f() { ChargeService." + member + "; } }"));
            check(!appIssues(reach).isEmpty(), "a caller touching ChargeService." + member + " fails");
        }
        for (String other : new String[] {"import static com.zkerhub.link.app.ChargeService.*; class Caller { }",
                "class Caller { void f(ChargeService s) { s.onStartCommand(null, 0, 0); } }",
                "class Caller { ChargeService s; }", "class Caller { Object o = new ChargeService(); }"}) {
            reach.put("Caller.java", appCode(other));
            check(!appIssues(reach).isEmpty(), "a caller with " + other + " fails");
        }
        reach.remove("Caller.java");
        reach.put("Helper.java", appCode("class Helper { void f() { x = ACTION_SCREEN_OFF; } }"));
        check(!appIssues(reach).isEmpty(), "a helper used by ChargeService with ACTION_SCREEN_OFF still fails");
        check(!duplicatePlantIds(Arrays.asList("=== A | x | y", "body", "=== B | x | y", "=== A | x | y")).isEmpty(), "two plants with one id fail");
        eq(Collections.<String>emptyList(), duplicatePlantIds(Arrays.asList("=== A | x | y", "=== B | x | y")));
        breaks("ChargeService.java", "class C { int g() { return START_REDELIVER_INTENT; } }", "a redelivering ChargeService");
        breaks("x/Theme.java", "class T { int a = 0xFF112233; }", "a colour in a subfolder Theme");
        breaks("x/TomTomClient.java", "class T { Object o = new java.net.URL(u); }", "a network class in a subfolder TomTomClient");
        breaks("Warn.java", "class W { int a = 0xFF_11_22_33; }", "0xFF_11_22_33");
        breaks("Warn.java", "class W { int a = (int) 0xFF112233L; }", "(int) 0xFF112233L");
        // S186b, S186c: the screen-off rule and the switch's default
        String offRule = "class D { int onStartCommand(Intent i, int f, int s) { return START_NOT_STICKY; } void f() { x = ACTION_SCREEN_OFF; boolean awake = pm.isInteractive(); "
                + "if (OpenStart.endsOnScreenOff(awake, prefs.devMode(), prefs.keepSign())) { stopDrive(); } } }";
        check(appIssues(Collections.singletonMap("DriveService.java", appCode(offRule))).isEmpty(), "the screen-off rule passes");
        breaks("DriveService.java", "class D { void f() { x = ACTION_SCREEN_OFF; stopDrive(); } }", "an unconditional stop on screen off");
        breaks("DriveService.java", offRule.replace("prefs.devMode()", "true"), "a switch not ANDed with developer mode");
        breaks("DriveService.java", offRule.replace("pm.isInteractive()", "false"), "a screen-off that ignores isInteractive");
        String endsRule = "class O { static boolean endsOnScreenOff(boolean interactive, boolean devMode, boolean keepSwitch) { return !interactive && !(devMode && keepSwitch); } }";
        check(appIssues(Collections.singletonMap("OpenStart.java", appCode(endsRule))).isEmpty(), "the screen-off decision passes");
        breaks("OpenStart.java", endsRule.replace("!(devMode && keepSwitch)", "!keepSwitch"), "a decision with developer mode ANDed out");
        breaks("OpenStart.java", endsRule.replace("!interactive && ", ""), "a decision that ignores the screen state");
        check(appIssues(Collections.singletonMap("AppPrefs.java", appCode("class A { boolean k() { return prefs.getBoolean(KEEP_SIGN, false); } }"))).isEmpty(),
                "the switch's default off passes");
        breaks("AppPrefs.java", "class A { boolean k() { return prefs.getBoolean(KEEP_SIGN, true); } }", "the switch defaulting on");
        breaks("Warn.java", "class W { Object f = AppKeys.class.getDeclaredField(\"TOMTOM_\" + \"KEY\"); }", "reflection on the key");
        check(!probeIsolationIssues(Collections.singletonMap("A.java", "Object o = com.zkerhub . link . app.Open.class;")).isEmpty(),
                "a spaced name of the app package in the probe fails");
        check(!probeIsolationIssues(Collections.singletonMap("A.java", "import com.zkerhub.link.app.Theme;")).isEmpty(),
                "an import of the app package fails");
        check(!probeIsolationIssues(Collections.singletonMap("A.java", "// see com.zkerhub.link.app")).isEmpty(),
                "naming the app package in a comment fails");
        check(probeIsolationIssues(Collections.singletonMap("A.java", "import com.zkerhub.link.readings.X;")).isEmpty(), "clean probe file passes");
    }

    /* ------------------------------------------------------------------ app part: class-file checks (DECISIONS S48 G3, G4) */

    private static final String APP_PKG = "com/zkerhub/link/app/";
    /** The int constants a non-Theme class may hold with a non-zero top byte: -1 and the int limits (S48 G4, S55). */
    private static final Set<Integer> APP_ALPHA_OK = new HashSet<>(Arrays.asList(-1, Integer.MIN_VALUE, Integer.MAX_VALUE));
    /**
     * The classes that are NOT UI classes (DECISIONS S56). Every other class in com.zkerhub.link.app is a UI class, so
     * a new class is checked automatically. Adding a name here needs a reason in the comment on its line.
     */
    private static final Map<String, String> APP_NON_UI = new TreeMap<>();

    static {
        APP_NON_UI.put("Event", "engine input: times and speeds are data, not looks");
        APP_NON_UI.put("Output", "engine answer");
        APP_NON_UI.put("Settings", "engine settings: ranges and defaults of the settings catalogue");
        APP_NON_UI.put("WarningEngine", "the S26 state machine: thresholds and limits are rules");
        APP_NON_UI.put("OsmLimits", "the map file reader: byte offsets, radii and file-format numbers");
        APP_NON_UI.put("CameraFile", "the camera file reader: byte offsets, record sizes and file-format numbers");
        APP_NON_UI.put("CameraAhead", "camera matching: earth metres per degree, angle turns and unit steps are geometry; every tolerance and distance is a Theme token");
        APP_NON_UI.put("CameraStore", "camera mutes and user-added cameras storage codec: cap of 500, micro-degrees and text format, no looks");
        APP_NON_UI.put("CameraState", "immutable camera alert snapshot shared by rail and HUD: no looks");
        APP_NON_UI.put("CameraEngine", "camera zone, margin, immediate chime and off-switch state machine: rules, no looks");
        APP_NON_UI.put("AppPrefs", "settings storage");
        APP_NON_UI.put("SettingsCodec", "stored keys and the parse of stored values: no looks");
        APP_NON_UI.put("Options", "the non-engine settings: their ranges and defaults, no looks");
        APP_NON_UI.put("Looks", "stored warning looks and saved looks: the text format, the five-look limit and the seeded looks, no drawing");
        APP_NON_UI.put("WarningLook", "immutable warning-look value object and its option enums: no drawing");
        APP_NON_UI.put("Applies", "which dependent Settings rows apply: the row ids of a page are enum values and the rules count nothing on a screen");
        APP_NON_UI.put("SectionKeys", "the stored keys each Settings page owns: its table sizes count keys, they are not sizes on a screen");
        APP_NON_UI.put("AppKeys", "generated by build.sh");
        APP_NON_UI.put("AppBuild", "generated by build.sh: the version name");
        APP_NON_UI.put("DriveController", "joins GPS, OSM and the engine: unit conversion and speed rules, no looks");
        APP_NON_UI.put("CarInputs", "the input interface and the fix value");
        APP_NON_UI.put("OpenStart", "the start-once-per-open decision: no numbers, no looks");
        APP_NON_UI.put("ChimeCatalogue", "the synthesized chimes: note frequencies and pulse counts are sound data, not looks");
        APP_NON_UI.put("GearToneCatalogue", "the twenty gear tones: note frequencies, lengths and attacks are sound data, not looks");
        APP_NON_UI.put("GearToneWave", "renders a gear tone: sample maths and the noise generator's constants");
        APP_NON_UI.put("ChimeFocus", "one sound's audio focus client: asked for once, given back once, no numbers or looks");
        APP_NON_UI.put("GearTones", "the stored gear-tone settings: tone ids, default gap and volume, the repeat mark");
        APP_NON_UI.put("GearToneEngine", "when a gear tone plays: the settle rule and the repeat schedule, no looks");
        APP_NON_UI.put("ChargeReader", "the car's charging ids and the plug and battery codes: data, not looks");
        APP_NON_UI.put("ChargeTrip", "the car's Trip 2 figures: the ranges a reading must be in, the car's 255 for no value and the 24 h age are rules on data, not looks");
        APP_NON_UI.put("ChargeShare", "compact binary and base64url encoder for shareable charging QR payload: wire format, no looks");
        APP_NON_UI.put("DebugChargeSamples", "debug-only sample charging sessions seeded once on first launch of a --debug build");
        APP_NON_UI.put("QrMatrix", "pure-Java ISO 18004 QR code encoder: Reed-Solomon and QR matrix maths, no looks");
        APP_NON_UI.put("CarFeed", "the car's sensor IDs, gear codes and the m/s to km/h factor: data, not looks");
        APP_NON_UI.put("QuickItems", "the 13 quick-button items: volume and margin steps, item counts and list sizes are rules, not looks");
        APP_NON_UI.put("EditStore", "the owner's corrections: limit range 5 to 160, step 5, the cap of 2000 edits and the file format");
        APP_NON_UI.put("MetricsLog", "the developer metrics log: the 20 kept and the digits of a printed number, no look");
        APP_NON_UI.put("StorageInfo", "developer storage and cache size helper: byte units and depth cap, no look");
        APP_NON_UI.put("Corrections", "stretches under a tap, road search and the cap on its results: rules on map data, no looks");
        APP_NON_UI.put("MapGeometry", "map lines from the map file: projection, level tolerances in metres and limit colour groups");
        APP_NON_UI.put("WizardModel", "the guided setup's rules: step order, bit marks, the demo speeds and chime schedule are rules, not looks");
        APP_NON_UI.put("SetupLedger", "the guided setup's Undo-all ledger: bit marks and the stored text format, no looks");
        APP_NON_UI.put("Changelog", "parser of the bundled changelog file: read buffer size and version digit counts are rules, not looks");
        APP_NON_UI.put("MapViewport", "map zoom limits and the tap radius in metres: the maths of what a tap means, no looks");
        APP_NON_UI.put("MapBackground", "the country background file reader: file-format varints, the thinning distances in metres and the Latin-script ranges, no looks");
        APP_NON_UI.put("MiniJson", "pure-Java JSON parser for map manifests and GitHub release metadata: parser states and escapes, no looks");
        APP_NON_UI.put("PackMeta", "offline map pack metadata and geographic bounds: coordinates and byte counts, no looks");
        APP_NON_UI.put("RegionSelector", "GPS-based regional map pack selector with border hysteresis: distances in metres, no looks");
        APP_NON_UI.put("PackStore", "offline map pack storage, safe unzip and atomic swap: byte caps and file I/O, no looks");
        APP_NON_UI.put("MapCache", "shared active map and camera pack holder across DriveService and Map Editor: no looks");
        APP_NON_UI.put("GitHubClient", "HTTPS-only GitHub download client with host allowlist and SHA-256 verification: timeouts and byte caps, no looks");
        APP_NON_UI.put("AppUpdater", "GitHub Releases APK version parser, release notes aggregator and verified downloader: semver and byte caps, no looks");
        APP_NON_UI.put("ApkFileProvider", "read-only ContentProvider serving the single verified update APK to Android's package installer: no looks");
    }
    /** The only numbers a UI class may write: ints -1 to 8, floats and doubles 0, 0.5, 1, 2 and -1, longs 0 and 1. */
    private static final Set<Double> APP_UI_REALS = new HashSet<>(Arrays.asList(0.0, 0.5, 1.0, 2.0, -1.0));
    private static final String[] APP_COLOUR_CLASSES = {"android/graphics/Color", "android/R$color"};
    private static final String[] APP_ANIM_CLASSES = {"android/animation/", "android/view/animation/", "android/transition/",
            "android/view/Choreographer", "android/view/ViewPropertyAnimator", "java/util/Timer", "java/util/TimerTask",
            "java/util/concurrent/ScheduledExecutorService", "java/util/concurrent/ScheduledThreadPoolExecutor"};
    private static final Set<String> APP_DELAY_MEMBERS = new HashSet<>(Arrays.asList("animate", "postDelayed", "postAtTime",
            "postOnAnimation", "postOnAnimationDelayed", "sendMessageDelayed", "sendEmptyMessageDelayed", "sendMessageAtTime",
            "setDuration", "setStartDelay"));
    private static final String[] APP_WINDOW_CLASSES = {"android/view/WindowManager", "android/view/Window"};

    /** True for the class (or a nested class of it) that is declared in {@code base}.java in the app package. */
    private static boolean isAppClass(ClassGate.Parsed c, String base) {
        return (c.self.equals(APP_PKG + base) || c.self.startsWith(APP_PKG + base + "$")) && (base + ".java").equals(c.source);
    }

    /**
     * The compiled-class rules for the app part, which no source regex can fully give (javac inlines constants):
     * a colour is any int constant with a top byte, so Color.RED, -65536, 0xFF&lt;&lt;24|0x112233 and android.R.color ids
     * all show; the colour classes, the animation classes and the delay methods belong to Theme-free code only through
     * {@code Theme} and {@code Anim}; the window classes belong to {@code RailWindow} alone. Empty means fine.
     */
    static List<String> appClassIssues(ClassGate.Parsed c) {
        boolean ui = c.self.startsWith(APP_PKG);
        for (String name : APP_NON_UI.keySet()) {
            ui &= !isAppClass(c, name);
        }
        return appClassIssues(c, ui);
    }

    /** True if a method descriptor has an int, long, float or double (or smaller number) parameter. */
    static boolean numberParam(String desc) {
        for (int i = 1; i < desc.length() && desc.charAt(i) != ')'; i++) {
            char ch = desc.charAt(i);
            if (ch == 'L') {
                i = desc.indexOf(';', i);
            } else if ("IJFDSBC".indexOf(ch) >= 0) {
                return true;
            }
        }
        return false;
    }

    /**
     * Anim's methods take no number at all, whatever their name (S56): only Theme.Timing, a Runnable, a Clock or a state
     * object. The one exception is the framework's own callback {@code doFrame(long)}.
     */
    static List<String> animSignatureIssues(ClassGate.Parsed c) {
        List<String> issues = new ArrayList<>();
        for (String m : c.members) {
            int colon = m.indexOf(':');
            String desc = m.substring(colon + 1);
            if (desc.startsWith("(") && numberParam(desc) && !m.equals("doFrame:(J)V")) {
                issues.add(c.self + ": method " + m.substring(0, colon) + desc + " takes a number (Anim takes a Theme.Timing)");
            }
        }
        return issues;
    }

    /** {@code ui}: the class is a UI class, so its numbers come from Theme (S55). */
    static List<String> appClassIssues(ClassGate.Parsed c, boolean ui) {
        List<String> issues = new ArrayList<>();
        if (!c.self.startsWith(APP_PKG)) {
            return issues;
        }
        boolean theme = isAppClass(c, "Theme");
        boolean anim = isAppClass(c, "Anim");
        boolean window = isAppClass(c, "RailWindow");
        if (!theme) {
            // Pool ints, and bipush/sipush operands (-32768..-2 are opaque colours that never reach the pool)
            for (int v : c.ints) {
                if ((v >>> 24) != 0 && !APP_ALPHA_OK.contains(v)) {
                    issues.add(c.self + ": int constant 0x" + Integer.toHexString(v) + " has an alpha byte (colours live in Theme)");
                }
            }
            for (int v : c.codeInts) {
                if ((v >>> 24) != 0 && !APP_ALPHA_OK.contains(v)) {
                    issues.add(c.self + ": int constant 0x" + Integer.toHexString(v) + " has an alpha byte (colours live in Theme)");
                }
            }
        }
        if (ui && !theme) {
            for (List<Integer> ints : Arrays.asList(c.ints, c.codeInts)) {
                for (int v : ints) {
                    if (v < -1 || v > 8) {
                        issues.add(c.self + ": int constant " + v + " in a UI class (UI classes take numbers from Theme)");
                    }
                }
            }
            for (float v : c.floats) {
                if (!APP_UI_REALS.contains((double) v)) {
                    issues.add(c.self + ": float constant " + v + " in a UI class (UI classes take numbers from Theme)");
                }
            }
            for (double v : c.doubles) {
                // NaN is how javac writes Double.NaN; it is not a size or a time
                if (!Double.isNaN(v) && !APP_UI_REALS.contains(v)) {
                    issues.add(c.self + ": double constant " + v + " in a UI class (UI classes take numbers from Theme)");
                }
            }
            for (long v : c.longs) {
                if (v != 0 && v != 1) {
                    issues.add(c.self + ": long constant " + v + " in a UI class (UI classes take numbers from Theme)");
                }
            }
        }
        if (anim) {
            issues.addAll(animSignatureIssues(c));
        }
        for (int i = 1; i < c.n; i++) {
            String cls = null;
            String member = null;
            if (c.tag[i] == 7) {
                cls = c.utf[c.a[i]];
            } else if (c.tag[i] == 9 || c.tag[i] == 10 || c.tag[i] == 11) {
                cls = c.utf[c.a[c.a[i]]];
                member = c.utf[c.a[c.b[i]]];
            }
            if (cls == null) {
                continue;
            }
            if (!theme) {
                for (String p : APP_COLOUR_CLASSES) {
                    if (cls.equals(p) || cls.startsWith(p + "$")) {
                        issues.add(c.self + ": refers to " + cls + " (colours live in Theme)");
                    }
                }
            }
            if (!anim) {
                for (String p : APP_ANIM_CLASSES) {
                    if (p.endsWith("/") ? cls.startsWith(p) : cls.equals(p) || cls.startsWith(p + "$")) {
                        issues.add(c.self + ": refers to " + cls + " (animation and timing live in Anim)");
                    }
                }
                if (member != null && !cls.startsWith(APP_PKG) && APP_DELAY_MEMBERS.contains(member)) {
                    issues.add(c.self + ": refers to " + cls + "." + member + " (delays and animations live in Anim)");
                }
            }
            if (!window) {
                for (String p : APP_WINDOW_CLASSES) {
                    if (cls.equals(p) || cls.startsWith(p + "$")) {
                        issues.add(c.self + ": refers to " + cls + " (window flags are set in RailWindow only)");
                    }
                }
            }
        }
        return issues;
    }

    static void appClassRules() throws IOException {
        List<Path> files = classFiles(probeDir.resolve("build/classes"));
        int app = 0;
        for (Path p : files) {
            ClassGate.Parsed c = ClassGate.parse(Files.readAllBytes(p));
            if (c.self.startsWith(APP_PKG)) {
                app++;
                eq(Collections.<String>emptyList(), appClassIssues(c));
            }
        }
        check(app >= 15, "app classes checked: " + app);
    }

    /** UI by default: the non-UI list names real classes with a reason, and Anim's timers take a Theme.Timing (S55, S56). */
    static void uiClassList() throws IOException {
        for (Map.Entry<String, String> e : APP_NON_UI.entrySet()) {
            check(Files.exists(probeDir.resolve("build/classes/" + APP_PKG + e.getKey() + ".class")), "non-UI class exists: " + e.getKey());
            check(e.getValue().length() > 10, "non-UI class " + e.getKey() + " has a reason");
        }
        for (String ui : new String[] {"RailView", "RailWindow", "SignRenderer", "ChimePlayer", "ChimeSequencer", "Anim", "DriveService"}) {
            ClassGate.Parsed c = ClassGate.parse(Files.readAllBytes(probeDir.resolve("build/classes/" + APP_PKG + ui + ".class")));
            c.ints.add(5000);
            check(!appClassIssues(c).isEmpty(), ui + " is a UI class without being listed anywhere");
        }
        ClassGate.Parsed eng = ClassGate.parse(Files.readAllBytes(probeDir.resolve("build/classes/" + APP_PKG + "WarningEngine.class")));
        check(appClassIssues(eng).isEmpty(), "the engine is on the non-UI list");
        ClassGate.Parsed every = ClassGate.parse(Files.readAllBytes(probeDir.resolve("build/classes/" + APP_PKG + "Anim$Every.class")));
        check(every.memberDescs.contains("(Lcom/zkerhub/link/app/Theme$Timing;Ljava/lang/Runnable;)V"), "Every takes a Theme.Timing");
        ClassGate.Parsed anim = ClassGate.parse(Files.readAllBytes(probeDir.resolve("build/classes/" + APP_PKG + "Anim.class")));
        check(anim.memberDescs.contains("(Lcom/zkerhub/link/app/Theme$Timing;Ljava/lang/Runnable;)V"), "after takes a Theme.Timing");
    }

    /** Each planted respelling (DECISIONS S48 G4, G3) must fail naming the cause; the clean ones must pass. */
    static void appClassRulesPlants() throws Exception {
        String[][] plants = {
            {"Red", "int c = android.graphics.Color.RED;", "alpha byte"},
            {"Decimal", "int c = -65536;", "alpha byte"},
            {"Rgb", "int c = android.graphics.Color .rgb (1, 2, 3);", "android/graphics/Color"},
            {"Shift", "int c = 0xFF<<24|0x112233;", "alpha byte"},
            {"Hex", "int c = 0xFF112233;", "alpha byte"},
            {"Parse", "int c = android.graphics.Color.parseColor(\"#\" + \"f00\");", "android/graphics/Color"},
            {"AndroidColor", "int c = android.R.color.white;", "alpha byte"},
            {"AndroidColorClass", "Object o = android.R.color.class;", "android/R$color"},
            {"Animator", "Object o = android.animation.ValueAnimator.ofFloat(0f, 1f);", "android/animation/"},
            {"Object", "Object o = new android.animation.ObjectAnimator();", "android/animation/"},
            {"Animate", "Object o = new android.view.View(null).animate();", "animate"},
            {"Delayed", "void f(Runnable r) { new android.os.Handler().postDelayed(r, 1000); }", "postDelayed"},
            {"ViewDelayed", "void f(android.view.View v, Runnable r) { v.postDelayed(r, 1000); }", "postDelayed"},
            {"Frames", "Object o = android.view.Choreographer.getInstance();", "android/view/Choreographer"},
            {"KeepOn", "void f(android.view.WindowManager.LayoutParams p) { p.flags |= android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON; }",
                "WindowManager$LayoutParams"},
            {"KeepOnNew", "Object o = new android.view.WindowManager.LayoutParams();", "WindowManager$LayoutParams"},
            {"AddFlags", "void f(android.view.Window w) { w.addFlags(128); }", "android/view/Window"},
            // S55: opaque colours written as small negative numbers, a folded long, and an alpha-4 flag value
            {"Amber", "void f(android.graphics.Paint p) { p.setColor(-16640); }", "alpha byte"},
            {"LongCast", "int c = (int) 4294901760L;", "alpha byte"},
            {"AlphaFour", "int c = 67108864;", "alpha byte"},
        };
        // Planted as if they were UI classes: every number outside the small set must come from Theme (S55)
        String[][] uiPlants = {
            {"UiColour", "void f(android.graphics.Paint p) { p.setColor(-16640); }", "alpha byte"},
            {"UiHexSize", "void f(android.graphics.Paint p) { p.setTextSize(0x10); }", "UI classes take numbers"},
            {"UiPadding", "void f(android.view.View v) { v.setPadding(48, 48, 48, 48); }", "UI classes take numbers"},
            {"UiIinc", "int f() { int s = 0; s += 48; return s; }", "UI classes take numbers"},
            {"UiWideIinc", "int f() { int t = 0; t += 5000; return t; }", "UI classes take numbers"},
            {"UiNegIinc", "int f() { int t = 0; t -= 300; return t; }", "alpha byte"},
            {"UiFloat", "float x = 0.62f;", "float constant"},
            {"UiDouble", "double d = 3.6;", "double constant"},
            {"UiLong", "long l = 1000L;", "long constant"},
            {"UiWindowFlags", "int f = 32 | 8;", "UI classes take numbers"},
        };
        String[][] clean = {
            {"Minus", "int a = -1; int b = Integer.MAX_VALUE; int c = Integer.MIN_VALUE; int d = 255; int e = 0x00FFFFFF;"},
            {"Immutable", "int f = Theme.PENDING_IMMUTABLE;"},
            {"Themed", "int c = Theme.signRed; long t = Theme.FADE_MS; float w = Theme.RING_WIDTH;"},
        };
        Path tmp = Files.createTempDirectory("app-class-plants");
        Path src = Files.createDirectories(tmp.resolve("src/com/zkerhub/link/app"));
        Path out = Files.createDirectories(tmp.resolve("out"));
        List<String> sourceFiles = new ArrayList<>();
        for (String[] p : plants) {
            Path f = src.resolve("Plant" + p[0] + ".java");
            Files.write(f, ("package com.zkerhub.link.app;\nclass Plant" + p[0] + " { " + p[1] + " }\n").getBytes(StandardCharsets.UTF_8));
            sourceFiles.add(f.toString());
        }
        for (String[] p : uiPlants) {
            Path f = src.resolve("Plant" + p[0] + ".java");
            Files.write(f, ("package com.zkerhub.link.app;\nclass Plant" + p[0] + " { " + p[1] + " }\n").getBytes(StandardCharsets.UTF_8));
            sourceFiles.add(f.toString());
        }
        {
            Path f = src.resolve("CleanUi.java");
            Files.write(f, ("package com.zkerhub.link.app;\nclass CleanUi { int a = 8; int b = -1; int c = 0; float d = 0.5f; float e = 2f; "
                    + "double g = 1.0; long h = 1; int i = Theme.RAIL_WIDTH_DP; long j = Theme.FADE_MS; }\n").getBytes(StandardCharsets.UTF_8));
            sourceFiles.add(f.toString());
        }
        for (String[] p : clean) {
            Path f = src.resolve("Clean" + p[0] + ".java");
            Files.write(f, ("package com.zkerhub.link.app;\nclass Clean" + p[0] + " { " + p[1] + " }\n").getBytes(StandardCharsets.UTF_8));
            sourceFiles.add(f.toString());
        }
        // The real Theme comes from the classpath (build/classes); the plants only read it
        javax.tools.JavaCompiler javac = javax.tools.ToolProvider.getSystemJavaCompiler();
        check(javac != null, "tests run on a JDK");
        java.io.StringWriter err = new java.io.StringWriter();
        List<String> args = new ArrayList<>(Arrays.asList("-source", "8", "-target", "8", "-Xlint:-options", "-encoding", "UTF-8",
                "-classpath", System.getProperty("java.class.path"), "-d", out.toString()));
        args.addAll(sourceFiles);
        int rc = javac.run(null, null, new java.io.PrintStream(new java.io.OutputStream() {
            @Override
            public void write(int b) {
                err.write(b);
            }
        }, true), args.toArray(new String[0]));
        check(rc == 0, "app class plants compile: " + err);
        for (String[] p : plants) {
            ClassGate.Parsed c = ClassGate.parse(Files.readAllBytes(out.resolve("com/zkerhub/link/app/Plant" + p[0] + ".class")));
            boolean named = false;
            for (String issue : appClassIssues(c, false)) {
                named |= issue.contains(p[2]);
            }
            check(named, p[0] + " fails naming " + p[2] + "; got " + appClassIssues(c, false));
        }
        // A class that is listed nowhere is a UI class: setColor(-16640) and setTextSize(0x10) in HudProbe both fail
        {
            ClassGate.Parsed hud = ClassGate.parse(Files.readAllBytes(out.resolve("com/zkerhub/link/app/PlantUiColour.class")));
            check(appClassIssues(hud).toString().contains("alpha byte"), "an unlisted class gets the colour rule: " + appClassIssues(hud));
            ClassGate.Parsed size = ClassGate.parse(Files.readAllBytes(out.resolve("com/zkerhub/link/app/PlantUiHexSize.class")));
            check(appClassIssues(size).toString().contains("UI classes take numbers"), "an unlisted class gets the number rule");
        }
        // iinc: "s += 48" and a wide "t += 5000" are constants too
        for (String[] p : new String[][] {{"UiIinc", "int f() { int s = 0; s += 48; return s; }"},
            {"UiWideIinc", "int f() { int t = 0; t += 5000; return t; }"}}) {
            ClassGate.Parsed c = ClassGate.parse(Files.readAllBytes(out.resolve("com/zkerhub/link/app/Plant" + p[0] + ".class")));
            check(appClassIssues(c).toString().contains("UI classes take numbers"), p[0] + " is seen: " + appClassIssues(c));
        }
        for (String[] p : uiPlants) {
            ClassGate.Parsed c = ClassGate.parse(Files.readAllBytes(out.resolve("com/zkerhub/link/app/Plant" + p[0] + ".class")));
            boolean named = false;
            for (String issue : appClassIssues(c, true)) {
                named |= issue.contains(p[2]);
            }
            check(named, p[0] + " fails as a UI class naming " + p[2] + "; got " + appClassIssues(c, true));
            check(appClassIssues(c, false).isEmpty() || p[0].equals("UiColour") || p[0].equals("UiNegIinc"), p[0] + " is only a UI-class breach");
        }
        eq(Collections.<String>emptyList(),
                appClassIssues(ClassGate.parse(Files.readAllBytes(out.resolve("com/zkerhub/link/app/CleanUi.class"))), true));
        for (String[] p : clean) {
            eq(Collections.<String>emptyList(), appClassIssues(ClassGate.parse(Files.readAllBytes(out.resolve("com/zkerhub/link/app/Clean" + p[0] + ".class"))), false));
        }
        // Source rule: sizes written as numbers in size calls (dp(0.5f) is a legal float for a class file, so the source must catch it)
        for (String bad : new String[] {"dp(0.5f)", "setPadding(48,48,48,48)", "setTextSize(0x10)", "p.setStrokeWidth(2.5f)", "dp (12)"}) {
            check(sizeLiteral("x = " + bad + ";"), bad + " is a size written as a number");
        }
        for (String ok : new String[] {"dp(Theme.PAGE_GAP_DP)", "setPadding(0, 0, 0, dp(Theme.X))", "setTextSize(size * share)", "setPadding(pad, pad, pad, pad)"}) {
            check(!sizeLiteral("x = " + ok + ";"), ok + " is fine");
        }
        // Anim takes no raw duration: a method with a time and a duration (two numbers) is refused; Theme.Timing is the way
        check(!numberParam("(Lcom/zkerhub/link/app/Theme$Timing;Ljava/lang/Runnable;)V"), "a Timing and a Runnable are fine");
        check(numberParam("(Lcom/zkerhub/link/app/Output$State;J)V"), "a long is a number");
        check(numberParam("(J)V") && numberParam("(I)V") && numberParam("(F)V") && numberParam("(D)V") && numberParam("([Ljava/lang/String;I)V"),
                "int, long, float and double are numbers");
        // S56: a new one-number method, whatever its name, is refused by signature (a fake delay(long, Runnable) in the real Anim)
        ClassGate.Parsed realAnim = ClassGate.parse(Files.readAllBytes(probeDir.resolve("build/classes/" + APP_PKG + "Anim.class")));
        eq(Collections.<String>emptyList(), animSignatureIssues(realAnim));
        realAnim.members.add("delay:(JLjava/lang/Runnable;)V");
        check(animSignatureIssues(realAnim).toString().contains("delay"), "Anim.delay(long, Runnable) is refused");
        realAnim.members.remove("delay:(JLjava/lang/Runnable;)V");
        realAnim.members.add("wait:(I)V");
        check(!animSignatureIssues(realAnim).isEmpty(), "any name with an int is refused");
        // The old calls do not compile any more: Anim.after(1000, r), new Anim.Every(250, r), and a number to Fx.update
        for (String call : new String[] {"Anim.after(1000, r);", "Object e = new Anim.Every(250, r);",
            "new Anim.Fx(null).update(Output.State.ON, 5000L);"}) {
            Path f = Files.createDirectories(tmp.resolve("bad")).resolve("BadCall.java");
            Files.write(f, ("package com.zkerhub.link.app;\nclass BadCall { void f(Runnable r) { " + call + " } }\n").getBytes(StandardCharsets.UTF_8));
            java.io.StringWriter e2 = new java.io.StringWriter();
            int rc2 = javac.run(null, null, new java.io.PrintStream(new java.io.OutputStream() {
                @Override
                public void write(int b) {
                    e2.write(b);
                }
            }, true), "-source", "8", "-target", "8", "-Xlint:-options", "-classpath", System.getProperty("java.class.path"), "-d",
                    Files.createDirectories(tmp.resolve("badout")).toString(), f.toString());
            check(rc2 != 0, call + " does not compile (Anim takes a Theme.Timing)");
        }
        // The exemptions are by class and source file together: a forged Theme or Anim in another file gets none
        ClassGate.Parsed real = ClassGate.parse(Files.readAllBytes(probeDir.resolve("build/classes/com/zkerhub/link/app/Theme.class")));
        eq("Theme.java", real.source);
        check(appClassIssues(real).isEmpty(), "the real Theme holds the colours");
        real.source = "Forged.java";
        check(!appClassIssues(real).isEmpty(), "a class named Theme from another source file gets no exemption");
        ClassGate.Parsed anim = ClassGate.parse(Files.readAllBytes(probeDir.resolve("build/classes/com/zkerhub/link/app/Anim.class")));
        check(appClassIssues(anim).isEmpty(), "the real Anim may animate");
        anim.source = "Forged.java";
        check(!appClassIssues(anim).isEmpty(), "a class named Anim from another source file gets no exemption");
        ClassGate.Parsed rail = ClassGate.parse(Files.readAllBytes(probeDir.resolve("build/classes/com/zkerhub/link/app/RailWindow.class")));
        check(appClassIssues(rail).isEmpty(), "the real RailWindow may name the window classes");
        rail.source = "Forged.java";
        check(!appClassIssues(rail).isEmpty(), "a class named RailWindow from another source file gets no exemption");
    }

    /** What keeps the screen on in a resource file or the manifest: android:keepScreenOn, in any spelling of case. */
    static List<String> resourceIssues(Map<String, String> filesByName) {
        List<String> issues = new ArrayList<>();
        for (Map.Entry<String, String> e : filesByName.entrySet()) {
            if (e.getValue().toLowerCase(java.util.Locale.ROOT).contains("keepscreenon")) {
                issues.add(e.getKey() + " uses keepScreenOn");
            }
        }
        return issues;
    }

    static void resourceRules() throws IOException {
        Map<String, String> files = new TreeMap<>();
        files.put("AndroidManifest.xml", new String(Files.readAllBytes(probeDir.resolve("AndroidManifest.xml")), StandardCharsets.UTF_8));
        try (Stream<Path> s = Files.walk(probeDir.resolve("res"))) {
            for (Path p : s.filter(f -> f.toString().endsWith(".xml")).sorted().collect(Collectors.toList())) {
                files.put(probeDir.resolve("res").relativize(p).toString().replace('\\', '/'), new String(Files.readAllBytes(p), StandardCharsets.UTF_8));
            }
        }
        eq(Collections.<String>emptyList(), resourceIssues(files));
        check(!resourceIssues(Collections.singletonMap("layout/a.xml", "<View android:keepScreenOn=\"true\"/>")).isEmpty(), "keepScreenOn in a layout fails");
        check(!resourceIssues(Collections.singletonMap("layout/a.xml", "<View android:KEEPSCREENON=\"true\"/>")).isEmpty(), "keepScreenOn in another case fails");
        check(!resourceIssues(Collections.singletonMap("values/s.xml", "<item name=\"android:keepScreenOn\">true</item>")).isEmpty(), "keepScreenOn in a style fails");
        check(resourceIssues(Collections.singletonMap("layout/a.xml", "<View/>")).isEmpty(), "a clean layout passes");
    }

    static void probeIsolation() throws IOException {
        Map<String, String> raw = new TreeMap<>();
        for (Path p : sources()) {
            raw.put(p.getFileName().toString(), new String(Files.readAllBytes(p), StandardCharsets.UTF_8));
        }
        check(raw.size() >= 8, "found probe sources: " + raw.size());
        eq(Collections.<String>emptyList(), probeIsolationIssues(raw));
    }

    /** Extra allowlist entries for the clean plants only (the real list stays nearly empty until a stage needs more). */
    private static final String[] GATE_TEST_EXTRAS = {"java/lang/Runnable", "java/lang/StringBuilder", "java/lang/Exception",
            "android/app/Service", "android/app/Notification", "android/content/Context", "android/view/View#<init>"};

    /** Library jars on the test classpath (android.jar), for the gate to resolve inherited members. */
    private static List<Path> gateJars() {
        List<Path> jars = new ArrayList<>();
        for (String e : System.getProperty("java.class.path").split(java.io.File.pathSeparator)) {
            if (e.endsWith(".jar")) {
                jars.add(Paths.get(e));
            }
        }
        return jars;
    }

    private static List<Path> classFiles(Path dir) throws IOException {
        try (Stream<Path> s = Files.walk(dir)) {
            return s.filter(f -> f.toString().endsWith(".class")).collect(Collectors.toList());
        }
    }

    private static ClassGate.Allowlist gateAllowlist(String... extra) throws IOException {
        List<String> lines = new ArrayList<>(Files.readAllLines(probeDir.resolve("test/app-allowlist.txt"), StandardCharsets.UTF_8));
        lines.addAll(Arrays.asList(extra));
        return ClassGate.Allowlist.parse(lines);
    }

    /** The probe baseline (DECISIONS S37) as committed, plus extra lines for the clean plants only. */
    private static ClassGate.Allowlist probeBaseline(String... extra) throws IOException {
        List<String> lines = new ArrayList<>(Files.readAllLines(probeDir.resolve("test/probe-allowlist.txt"), StandardCharsets.UTF_8));
        lines.addAll(Arrays.asList(extra));
        return ClassGate.Allowlist.parse(lines);
    }

    /** The QR encoder baseline (DECISIONS S43) as committed. */
    private static ClassGate.Allowlist qrBaseline() throws IOException {
        return ClassGate.Allowlist.read(probeDir.resolve("test/qr-allowlist.txt"));
    }

    /** The real build's classes pass the real allowlist (the build already ran the gate; this ties it to the tests). */
    static void classGateClean() throws IOException {
        ClassGate.Allowlist allow = gateAllowlist();
        ClassGate.Allowlist probeAllow = probeBaseline();
        ClassGate.Allowlist qrAllow = qrBaseline();
        // S186c, S186d: only PowerManager#isInteractive is open; WakeLock (a nested class) stays denied by the gate itself
        check(ClassGate.denied("android/os/PowerManager$WakeLock", "acquire"), "WakeLock#acquire is denied");
        check(ClassGate.denied("android/os/PowerManager$WakeLock", null), "the WakeLock class is denied");
        check(ClassGate.denied("android/os/PowerManager", "newWakeLock"), "PowerManager#newWakeLock is denied");
        check(!ClassGate.denied("android/os/PowerManager", "isInteractive"), "PowerManager#isInteractive is open");
        for (String write : new String[] {"insert", "update", "delete", "call", "bulkInsert", "applyBatch", "openOutputStream"}) {
            check(ClassGate.denied("android/content/ContentResolver", write), "ContentResolver#" + write + " is denied");
        }
        check(!ClassGate.denied("android/content/ContentResolver", "query") && !ClassGate.denied("android/content/ContentResolver", null), "the probe's query and the type itself are not denied by the never-list");
        for (String entry : qrAllow.classes) {
            check(!ClassGate.denied(entry, null), "QR baseline holds no never-list class: " + entry);
        }
        for (String entry : qrAllow.members) {
            check(entry.equals("java/lang/Class#desiredAssertionStatus")
                    || !ClassGate.denied(entry.substring(0, entry.indexOf('#')), entry.substring(entry.indexOf('#') + 1)),
                    "QR baseline holds no never-list method: " + entry);
        }
        for (String entry : probeAllow.classes) {
            check(!entry.startsWith("java/net/") || entry.matches("java/net/(InetAddress|Inet4Address|NetworkInterface)"),
                    "baseline holds no network class: " + entry);
        }
        for (String entry : probeAllow.members) {
            check(!entry.startsWith("java/net/") || entry.matches("java/net/(InetAddress#(getHostAddress|is\\w+Address)"
                    + "|NetworkInterface#(getName|getNetworkInterfaces|isLoopback|isUp|isVirtual))"),
                    "baseline holds no network method: " + entry);
            check(!entry.matches("android/net/\\w+#(getAllByName|getByName|openConnection|bindSocket|getSocketFactory|"
                    + "bindProcess|bindProcessToNetwork)") && !entry.startsWith("android/system/")
                    && !entry.matches("android/media/MediaPlayer#.*"), "baseline holds no connect or lookup method: " + entry);
        }
        int count = 0;
        List<Path> files = classFiles(probeDir.resolve("build/classes"));
        ClassGate.Hierarchy hier = ClassGate.Hierarchy.of(files, gateJars());
        for (Path p : files) {
            eq(Collections.<String>emptyList(), ClassGate.check(Files.readAllBytes(p), allow, probeAllow, qrAllow, hier));
            count++;
        }
        check(count > 20, "classes checked: " + count);
        boolean sawKeys = Files.exists(probeDir.resolve("build/classes/com/zkerhub/link/app/AppKeys.class"));
        check(sawKeys, "the generated AppKeys is covered");
    }

    static void classGateAllowlistFormat() {
        for (String bad : new String[] {"android/os/", "java/lang/*", "java/util/"}) {
            boolean threw = false;
            try {
                ClassGate.Allowlist.parse(Collections.singletonList(bad));
            } catch (IllegalArgumentException e) {
                threw = true;
            }
            check(threw, "allowlist refuses " + bad);
        }
        ClassGate.Allowlist a = ClassGate.Allowlist.parse(Arrays.asList("# note", "java/lang/Object # why", "", "java/lang/Class#getName"));
        check(a.classes.contains("java/lang/Object") && a.members.contains("java/lang/Class#getName") && a.classes.size() == 1,
                "comments and member entries parse");
    }

    /** Every planted breach in test/gate-plants.txt fails the gate naming class and reference; the clean ones pass. */
    static void classGatePlants() throws Exception {
        javax.tools.JavaCompiler javac = javax.tools.ToolProvider.getSystemJavaCompiler();
        check(javac != null, "tests run on a JDK");
        Path tmp = Files.createTempDirectory("gate-plants");
        Path out = Files.createDirectories(tmp.resolve("out"));
        Map<String, String[]> plants = new TreeMap<>();
        List<String> sourceFiles = new ArrayList<>();
        String id = null;
        StringBuilder body = new StringBuilder();
        List<String> lines = Files.readAllLines(probeDir.resolve("test/gate-plants.txt"), StandardCharsets.UTF_8);
        eq(Collections.<String>emptyList(), duplicatePlantIds(lines));
        lines.add("=== END | x | x");
        for (String line : lines) {
            if (line.startsWith("=== ")) {
                if (id != null) {
                    String[] parts = plants.get(id);
                    Path file = tmp.resolve("src").resolve(parts[0]);
                    Files.createDirectories(file.getParent());
                    Files.write(file, body.toString().getBytes(StandardCharsets.UTF_8));
                    sourceFiles.add(file.toString());
                    Matcher pk = Pattern.compile("package\\s+([\\w.]+);\\s*(?:abstract\\s+)?class\\s+([\\w$]+)|package\\s+([\\w.]+);\\s*public\\s+class\\s+([\\w$]+)")
                            .matcher(body);
                    check(pk.find(), id + " declares a package and class");
                    String pkg = pk.group(1) != null ? pk.group(1) : pk.group(3);
                    String cls = pk.group(2) != null ? pk.group(2) : pk.group(4);
                    parts[2] = pkg.replace('.', '/') + "/" + cls;
                }
                String[] h = line.substring(4).split("\\s*\\|\\s*");
                if (h[0].equals("END")) {
                    break;
                }
                id = h[0];
                plants.put(id, new String[] {h[1], h[2], null});
                body.setLength(0);
            } else if (id != null && !line.startsWith("#")) {
                body.append(line).append('\n');
            }
        }
        java.io.StringWriter err = new java.io.StringWriter();
        List<String> args = new ArrayList<>(Arrays.asList("-source", "8", "-target", "8", "-Xlint:-options", "-encoding", "UTF-8",
                "-classpath", System.getProperty("java.class.path"), "-d", out.toString()));
        args.addAll(sourceFiles);
        int rc = javac.run(null, null, new java.io.PrintStream(new java.io.OutputStream() {
            @Override
            public void write(int b) {
                err.write(b);
            }
        }, true), args.toArray(new String[0]));
        check(rc == 0, "plants compile: " + err);
        check(plants.size() >= 48, "plants found: " + plants.size());
        ClassGate.Allowlist allow = gateAllowlist(GATE_TEST_EXTRAS);
        ClassGate.Allowlist probeAllow = probeBaseline();
        ClassGate.Allowlist qrAllow = qrBaseline();
        List<Path> compiled = classFiles(out);
        ClassGate.Hierarchy hier = ClassGate.Hierarchy.of(compiled, gateJars());
        List<String> missed = new ArrayList<>();
        for (Map.Entry<String, String[]> e : plants.entrySet()) {
            String[] p = e.getValue();
            // A plant is its own class file and its own source path; a nested class of the plant is checked with it
            List<String> issues = new ArrayList<>(ClassGate.forgedFileIssues(Collections.singletonList(p[0])));
            for (Path cf : compiled) {
                String name = out.relativize(cf).toString().replace('\\', '/').replaceAll("\\.class$", "");
                if (name.equals(p[2]) || (p[1].equals("-nested") && name.startsWith(p[2] + "$"))) {
                    issues.addAll(ClassGate.check(Files.readAllBytes(cf), allow, probeAllow, qrAllow, hier));
                }
            }
            if (p[1].startsWith("-")) {
                eq(Collections.<String>emptyList(), issues);
                continue;
            }
            // "a && b": one issue must name each part
            for (String part : p[1].split(" && ")) {
                boolean named = false;
                for (String issue : issues) {
                    named |= (issue.startsWith(p[2] + ":") || issue.startsWith(p[0] + ":")) && issue.contains(part);
                }
                if (!named) {
                    missed.add(e.getKey() + " fails naming " + p[2] + " and " + part + "; got " + issues);
                }
            }
        }
        eq(Collections.<String>emptyList(), missed);
    }
}
