// The app's camera rules (CameraAhead.java) applied to a driven route, with the constants read from Theme.java. Defaults of the
// app: distance by road ("auto"), a camera of unknown direction warns both ways, every category on.

const M_PER_DEG = 111195;
const MIN_HEADING_KMH = 5;

const TOKENS = {
  corridor: 'CAM_CORRIDOR_M', corridorHyst: 'CAM_CORRIDOR_HYST_M', tol: 'CAM_BEARING_TOL_DEG', passed: 'CAM_PASSED_M',
  zoneHyst: 'CAM_ZONE_HYST_M', expresswayKmh: 'CAM_EXPRESSWAY_MIN_KMH', triggerExpressway: 'CAM_TRIGGER_EXPRESSWAY_M',
  triggerOther: 'CAM_TRIGGER_OTHER_M',
};

export function theme(java) {
  return Object.fromEntries(Object.entries(TOKENS).map(([key, name]) => {
    const m = new RegExp(`\\b${name} = (\\d+);`).exec(java);
    if (!m) throw new Error(`Theme.java has no ${name}`);
    return [key, Number(m[1])];
  }));
}

/**
 * fixes: one a second, { lat, lon, heading, kmh, limit (null: none) }. Returns one { camera, from, to, reach } (fix numbers,
 * both in; reach: where the car gets to the camera) for each time a camera is ahead.
 */
export function cameraAlerts(fixes, cameras, K) {
  const out = [];
  for (const camera of cameras) {
    let open = null;
    let passed = false;
    const window = Math.max(K.triggerExpressway, K.triggerOther) + K.zoneHyst;
    fixes.forEach((f, i) => {
      const cos = Math.cos((f.lat * Math.PI) / 180);
      const dx = (camera.lon - f.lon) * M_PER_DEG * cos;
      const dy = (camera.lat - f.lat) * M_PER_DEG;
      // Below the speed that gives a heading the last state is held
      if (f.kmh >= MIN_HEADING_KMH) {
        let ahead = false;
        if (Math.abs(dy) > window || Math.abs(dx) > window) {
          passed = false;
        } else if (!passed) {
          const h = (f.heading * Math.PI) / 180;
          const along = dx * Math.sin(h) + dy * Math.cos(h);
          const cross = Math.abs(dx * Math.cos(h) - dy * Math.sin(h));
          const dist = Math.hypot(dx, dy);
          let diff = camera.bearing === null ? 0 : Math.abs(f.heading - camera.bearing) % 360;
          if (diff > 180) diff = 360 - diff;
          const trigger = f.limit === null || f.limit >= K.expresswayKmh ? K.triggerExpressway : K.triggerOther;
          if (open) {
            if (along < -K.passed || cross > K.corridor + K.corridorHyst) passed = true;
            else ahead = diff <= K.tol && dist <= trigger + K.zoneHyst;
          } else {
            ahead = along > 0 && cross <= K.corridor && diff <= K.tol && dist <= trigger;
          }
        }
        if (ahead && !open) open = { camera, from: i, to: i };
        // The second at which the car is level with the camera
        const h = (f.heading * Math.PI) / 180;
        if (ahead && open.reach === undefined && dx * Math.sin(h) + dy * Math.cos(h) <= f.kmh / 3.6) open.reach = i;
        if (!ahead && open) {
          out.push(open);
          open = null;
        }
      }
      if (open) open.to = i;
    });
    if (open) out.push(open);
  }
  return out.sort((a, b) => a.from - b.from || a.to - b.to);
}

/**
 * The windows of cameras ({ from, to, reach, id }, fix numbers, both in) as they are judged (D24): the touching windows of one
 * camera are one; in the order of their start, each with `explained`, the second until which a badge can belong to an earlier
 * one (its window and 2 s after), -Infinity with none.
 */
export function cameraWindows(list) {
  const joined = [];
  for (const c of [...list].sort((a, b) => a.from - b.from)) {
    const same = c.id === undefined ? undefined : joined.find((w) => w.id === c.id && c.from <= w.to + 1);
    if (!same) {
      joined.push({ ...c });
      continue;
    }
    same.to = Math.max(same.to, c.to);
    same.reach ??= c.reach;
  }
  return joined.map((w, i) => ({ ...w, explained: Math.max(-Infinity, ...joined.slice(0, i).map((e) => e.to + 2)) }));
}

// Which map the app chooses along a route (RegionSelector.java), for downloaded packs with the bundled map off.
const SWITCH_HYSTERESIS_M = 2500;
const CHANGE_S = 15;

const inBox = ([south, west, north, east], lat, lon) => lat >= south && lat <= north && lon >= west && lon <= east;
const area = ([south, west, north, east]) => (north - south) * (east - west);
const insideM = ([south, west, north, east], lat, lon) => Math.min(
  Math.min(lat - south, north - lat) * M_PER_DEG,
  Math.min(lon - west, east - lon) * M_PER_DEG * Math.max(0.1, Math.cos((lat * Math.PI) / 180)),
);

function pick(packs, active, { lat, lon }) {
  const smallest = (box) => packs.filter((p) => inBox(p[box], lat, lon)).sort((a, b) => area(a.coreBounds) - area(b.coreBounds))[0];
  const core = smallest('coreBounds');
  const other = core && core !== active ? core : null;
  if (inBox(active.coreBounds, lat, lon)) return other && area(other.coreBounds) < area(active.coreBounds) * 0.5 ? other : active;
  if (inBox(active.bounds, lat, lon)) return other && insideM(other.coreBounds, lat, lon) >= SWITCH_HYSTERESIS_M ? other : active;
  return core || smallest('bounds') || active;
}

/** The changes the app's rule asks for on a route that starts on the first pack: [{ id, t }]. */
export function mapChanges(packs, fixes) {
  let active = packs[0];
  return fixes.flatMap((fix, t) => {
    const want = pick(packs, active, fix);
    if (want === active) return [];
    active = want;
    return [{ id: want.id, t }];
  });
}

/**
 * The changes seen on the emulator (the map the app stores, with its second) against those the rule asks for.
 * Returns { failures, note }.
 */
export function changeFindings(asked, seen, first) {
  let id = first;
  const changes = seen.filter((s) => {
    const changed = s.id !== id;
    id = s.id;
    return changed;
  });
  const failures = [];
  const notes = [];
  for (const a of asked) {
    // A second's grace for the two clocks
    const i = changes.findIndex((c) => c.id === a.id && c.t >= a.t - 1);
    if (i < 0) {
      failures.push(`the app did not change to the map of ${a.id} (its rule asks for it at ${a.t} s)`);
      continue;
    }
    const [c] = changes.splice(i, 1);
    if (c.t > a.t + CHANGE_S) failures.push(`the app changed to ${c.id} at ${Math.round(c.t)} s, more than ${CHANGE_S} s after its rule asks (at ${a.t} s)`);
    else notes.push(`The app changed to ${c.id} at ${Math.round(c.t)} s; its rule asks for it at ${a.t} s.`);
  }
  failures.push(...changes.map((c) => `the app changed to ${c.id} at ${Math.round(c.t)} s, which its rule does not ask for`));
  if (!asked.length && !failures.length) notes.push('Maps: no map change expected on this route.');
  return { failures, note: notes.map((n) => `${n}\n`).join('') };
}
