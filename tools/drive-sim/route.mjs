// Finds a road to drive in a map and says which limit each second of it has. A map is { records, cameras } as the decoders of
// tools/osm-limits and tools/speed-cameras give them (records: micro-degree nodes; oneway 1 along the nodes, 2 against them).
// The hand of traffic is nowhere in here: a one-way road is driven in the direction the data says.
import { cameraAlerts, cameraWindows } from './rules.mjs';

export class CannotRun extends Error {}

const STAND_S = 25; // standing at the start while the app comes up
const TOTAL_S = 290;
const MIN_S = 240;
const MIN_OWN_S = 5;
const MIN_CAMERA_S = 200; // shorter than wanted is taken where only that passes a camera
const MAX_S = 360;
const MIN_STRETCH_S = 15; // a limit held for less cannot be judged
const WANT_CHANGES = 3;
const WANT_ALERTS = 2;
const MAX_TURN_DEG = 45;
const START_CLEAR_M = 6;
const CELL = 2000; // micro-degrees

/** What the app shows on a road: 50 for an untagged one outside Malaysia, nothing for one inside (OsmLimits.lookup). */
export function appLimit(r) {
  return r.limit || (r.my ? null : 50);
}

const M_PER_MICRO = 0.111195;
const cosAt = (micro) => Math.cos((micro / 1e6) * (Math.PI / 180));
const metres = (a, b) => Math.hypot((b[0] - a[0]) * M_PER_MICRO, (b[1] - a[1]) * M_PER_MICRO * cosAt(a[0]));
const bearing = (a, b) => (Math.atan2((b[1] - a[1]) * cosAt(a[0]), b[0] - a[0]) * (180 / Math.PI) + 360) % 360;
const turn = (a, b) => Math.abs(((a - b + 540) % 360) - 180);
const driveSeconds = (s) => s.len / (Math.max((s.limit ?? 50) - 5, 10) / 3.6);

/** A segment driven from node i to node j of a record. */
function segment(r, i, j) {
  return { r, i, j, from: r.nodes[i], to: r.nodes[j], len: metres(r.nodes[i], r.nodes[j]), limit: appLimit(r), heading: bearing(r.nodes[i], r.nodes[j]) };
}

/** node -> [record, node number] of every road with a limit. */
function nodeIndex(records, untagged = false) {
  const at = new Map();
  for (const r of records) {
    if (!untagged && !r.limit) continue;
    r.nodes.forEach((n, i) => {
      const k = `${n[0]},${n[1]}`;
      const list = at.get(k);
      if (list) list.push([r, i]);
      else at.set(k, [[r, i]]);
    });
  }
  return at;
}

/** Legal segments leaving a node, or with back the legal segments arriving at it (given from the node outwards). */
function options(at, node, back) {
  const out = [];
  for (const [r, i] of at.get(`${node[0]},${node[1]}`) || []) {
    if (i + 1 < r.nodes.length && r.oneway !== (back ? 1 : 2)) out.push(segment(r, i, i + 1));
    if (i > 0 && r.oneway !== (back ? 2 : 1)) out.push(segment(r, i, i - 1));
  }
  return out;
}

const segId = (s) => `${s.r.id}:${s.from}:${s.to}`;
const roadId = (s) => [segId(s), `${s.r.id}:${s.to}:${s.from}`];

/** Goes on as straight as it can from a segment, for at most `seconds`; with back, walks towards where it came from. */
function walk(at, first, seconds, back = false, seen = new Set()) {
  const out = [first];
  roadId(first).forEach((k) => seen.add(k));
  for (let s = first, t = driveSeconds(first); t < seconds;) {
    let best = null;
    let bestScore = Infinity;
    for (const o of options(at, s.to, back)) {
      const angle = turn(o.heading, s.heading);
      if (angle > MAX_TURN_DEG || seen.has(segId(o)) || o.len === 0) continue;
      const score = angle - (o.r.name && o.r.name === s.r.name ? 15 : 0);
      if (score < bestScore) [best, bestScore] = [o, score];
    }
    if (!best) break;
    s = best;
    out.push(s);
    roadId(s).forEach((k) => seen.add(k));
    t += driveSeconds(s);
  }
  return out;
}

/** Cuts a path so that every limit on it holds long enough to be judged and the whole takes no longer than wanted. */
function trim(path) {
  const stretches = [];
  for (const s of path) {
    const last = stretches.at(-1);
    if (last && last.limit === s.limit) {
      last.segs.push(s);
      last.t += driveSeconds(s);
    } else stretches.push({ limit: s.limit, segs: [s], t: driveSeconds(s) });
  }
  while (stretches.length && stretches[0].t < MIN_STRETCH_S) stretches.shift();
  const out = [];
  let total = STAND_S;
  let changes = -1;
  for (const st of stretches) {
    if (st.t < MIN_STRETCH_S || total >= TOTAL_S) break;
    let t = 0;
    for (const s of st.segs) {
      if (total >= TOTAL_S && t >= MIN_STRETCH_S) break;
      out.push(s);
      t += driveSeconds(s);
      total += driveSeconds(s);
    }
    changes++;
  }
  return { segs: out, total, changes: Math.max(changes, 0) };
}

/** One fix a second along the segments, five under the limit, standing first. */
export function fixesOf(segs) {
  const fix = (pos, kmh, s) => ({ lat: pos[0] / 1e6, lon: pos[1] / 1e6, kmh, heading: s.heading, limit: s.limit });
  const out = [];
  for (let t = 0; t < STAND_S; t++) out.push(fix(segs[0].from, 0, segs[0]));
  let k = 0;
  let pos = segs[0].from;
  let v = 0;
  while (k < segs.length) {
    const target = Math.max((segs[k].limit ?? 50) - 5, 10) / 3.6;
    v = v < target ? Math.min(target, v + 3) : Math.max(target, v - 3);
    let go = v;
    let s = segs[k];
    while (go > 0 && k < segs.length) {
      s = segs[k];
      const left = metres(pos, s.to);
      if (left <= go) {
        go -= left;
        pos = s.to;
        k++;
      } else {
        pos = [pos[0] + ((s.to[0] - pos[0]) * go) / left, pos[1] + ((s.to[1] - pos[1]) * go) / left];
        go = 0;
      }
    }
    out.push(fix(pos, v * 3.6, s));
  }
  return out;
}

/** { value, from, to } in seconds: each limit from the first fix on its road to the first fix on the next. */
export function expectedLimits(fixes) {
  const start = Math.max(0, fixes.findIndex((f) => f.kmh > 0));
  const out = [];
  for (let i = start; i < fixes.length; i++) {
    const last = out.at(-1);
    if (last && last.value === fixes[i].limit) last.to = i + 1;
    else {
      if (last) last.to = i;
      out.push({ value: fixes[i].limit, from: i, to: i + 1 });
    }
  }
  return out;
}

/** Alerts that can be told apart in pictures. */
function separate(alerts) {
  let n = 0;
  let end = -Infinity;
  for (const a of alerts) {
    if (a.from > end + 6) n++;
    end = Math.max(end, a.to);
  }
  return n;
}

/** False with a camera that has under 5 s no earlier one explains: nobody could tell its alert apart (D24). */
function provable(alerts) {
  return cameraWindows(alerts.map((a) => ({ from: a.from, to: a.to, id: a.camera.id })))
    .every((w) => w.to - Math.max(w.from, w.explained) >= MIN_OWN_S);
}

const cellOf = (lat, lon) => `${Math.floor(lat / CELL)},${Math.floor(lon / CELL)}`;

function grid(records) {
  const cells = new Map();
  for (const r of records) {
    for (let i = 0; i + 1 < r.nodes.length; i++) {
      const [a, b] = [r.nodes[i], r.nodes[i + 1]];
      for (let y = Math.floor(Math.min(a[0], b[0]) / CELL); y <= Math.floor(Math.max(a[0], b[0]) / CELL); y++) {
        for (let x = Math.floor(Math.min(a[1], b[1]) / CELL); x <= Math.floor(Math.max(a[1], b[1]) / CELL); x++) {
          const k = `${y},${x}`;
          if (!cells.has(k)) cells.set(k, []);
          cells.get(k).push([r, i]);
        }
      }
    }
  }
  return cells;
}

/** Roads within `within` metres of a point that a car with this heading can be on */
function near(cells, p, heading, within) {
  const out = [];
  const cos = cosAt(p[0]);
  for (let dy = -1; dy <= 1; dy++) {
    for (let dx = -1; dx <= 1; dx++) {
      for (const [r, i] of cells.get(cellOf(p[0] + dy * CELL, p[1] + dx * CELL)) || []) {
        const [a, b] = [r.nodes[i], r.nodes[i + 1]];
        const ax = (a[1] - p[1]) * M_PER_MICRO * cos;
        const ay = (a[0] - p[0]) * M_PER_MICRO;
        const vx = (b[1] - a[1]) * M_PER_MICRO * cos;
        const vy = (b[0] - a[0]) * M_PER_MICRO;
        const len2 = vx * vx + vy * vy;
        const t = len2 ? Math.max(0, Math.min(1, -(ax * vx + ay * vy) / len2)) : 0;
        const d = Math.hypot(ax + t * vx, ay + t * vy);
        if (d > within) continue;
        const along = turn(heading, bearing(a, b));
        const diff = r.oneway === 1 ? along : r.oneway === 2 ? 180 - along : Math.min(along, 180 - along);
        if (diff <= MAX_TURN_DEG) out.push({ r, d });
      }
    }
  }
  return out;
}

/**
 * True where another road with another limit lies all but on the driven one for some seconds: the car is on the centre line,
 * so only such a road could rightly be shown instead, and a single crossing is covered by the time the judge allows.
 */
function ambiguous(cells, fixes) {
  // The app keeps the road it first takes while standing until that one is 5 m farther than the driven one
  const moving = fixes.findIndex((f) => f.kmh > 0);
  if (fixes.slice(moving + 4, moving + 9).some((f) => near(cells, [f.lat * 1e6, f.lon * 1e6], f.heading, START_CLEAR_M)
    .some((n) => appLimit(n.r) !== f.limit))) return true;
  const changes = expectedLimits(fixes).map((s) => s.from);
  let run = 0;
  for (let i = 0; i < fixes.length; i += 2) {
    const f = fixes[i];
    const beside = f.kmh > 0 && changes.every((c) => Math.abs(i - c) > 8)
      && near(cells, [f.lat * 1e6, f.lon * 1e6], f.heading, 3).some((n) => appLimit(n.r) !== f.limit);
    run = beside ? run + 1 : 0;
    if (run >= 3) return true;
  }
  return false;
}

/** Cameras that could matter to a path. */
function camerasNear(cameraCells, segs) {
  const out = new Set();
  for (const s of segs) {
    for (let dy = -2; dy <= 2; dy++) {
      for (let dx = -2; dx <= 2; dx++) (cameraCells.get(cellOf(s.to[0] + dy * CELL, s.to[1] + dx * CELL)) || []).forEach((c) => out.add(c));
    }
  }
  return [...out];
}

function cameraGrid(cameras) {
  const cells = new Map();
  for (const c of cameras) {
    const k = cellOf(c.lat * 1e6, c.lon * 1e6);
    if (!cells.has(k)) cells.set(k, []);
    cells.get(k).push(c);
  }
  return cells;
}

/** Starting segments: upstream of every camera, and spread evenly over the whole map. */
function starts(map, at, cells) {
  const out = [];
  for (const c of map.cameras) {
    const p = [c.lat * 1e6, c.lon * 1e6];
    for (const r of new Set((cells.get(cellOf(p[0], p[1])) || []).map(([road]) => road))) {
      if (!r.limit) continue;
      for (let i = 0; i + 1 < r.nodes.length; i++) {
        for (const [a, b] of [[i, i + 1], [i + 1, i]]) {
          if (r.oneway === (a < b ? 2 : 1)) continue;
          const s = segment(r, a, b);
          if (s.len === 0 || metres(p, s.from) > 60 || (c.bearing !== null && turn(c.bearing, s.heading) > MAX_TURN_DEG)) continue;
          // Walk back up the road by several distances; reversed, the last piece is where to start
          for (const seconds of [40, 100, 160, 220]) {
            const last = walk(at, segment(r, b, a), seconds, true).at(-1);
            out.push(segment(last.r, last.j, last.i));
          }
        }
      }
    }
  }
  const tagged = map.records.filter((r) => r.limit >= 40 && r.nodes.length > 1);
  const step = Math.max(1, Math.floor(tagged.length / 3000));
  for (let k = 0; k < tagged.length; k += step) {
    const r = tagged[k];
    if (r.oneway !== 2) out.push(segment(r, 0, 1));
    if (r.oneway !== 1) out.push(segment(r, r.nodes.length - 1, r.nodes.length - 2));
  }
  return out;
}

/** The route found by itself: { fixes, alerts, changes, note }. The same map gives the same route. */
export function autoRoute(map, K) {
  const at = nodeIndex(map.records);
  const cells = grid(map.records);
  const cameraCells = cameraGrid(map.cameras);
  const want = map.cameras.length ? WANT_ALERTS : 0;
  const found = [];
  for (const start of starts(map, at, cells)) {
    const t = trim(walk(at, start, TOTAL_S + 120));
    if (!t.segs.length || t.total > MAX_S) continue;
    const long = t.total >= MIN_S || (t.total >= MIN_CAMERA_S && map.cameras.length > 0);
    let alerts = 0;
    if (map.cameras.length && t.changes > 0) {
      const cameras = camerasNear(cameraCells, t.segs);
      if (cameras.length) alerts = separate(cameraAlerts(fixesOf(t.segs), cameras, K));
    }
    const meets = t.total >= MIN_S && t.changes >= WANT_CHANGES && alerts >= want;
    const score = (meets ? 1e6 : 0) + (long ? 1e5 : t.total * 100) + Math.min(alerts, want) * 1000 + Math.min(t.changes, WANT_CHANGES) * 600
      + Math.min(alerts, 3) * 10 + Math.min(t.changes, 6) - Math.abs(t.total - TOTAL_S) / 1000 + (t.total >= MIN_S ? 100 : 0);
    found.push({ ...t, alerts, meets, score });
  }
  if (!found.length) throw new CannotRun('no road long enough to drive in this map');
  found.sort((a, b) => b.score - a.score);
  const tellable = (c) => !map.cameras.length || provable(cameraAlerts(fixesOf(c.segs), camerasNear(cameraCells, c.segs), K));
  let pick = found.slice(0, 300).find((c) => (!found[0].meets || c.meets) && tellable(c) && !ambiguous(cells, fixesOf(c.segs)));
  const notes = [];
  if (!pick) {
    pick = found.find(tellable);
    if (!pick) throw new CannotRun('no route whose camera alerts can be told apart');
    if (ambiguous(cells, fixesOf(pick.segs))) notes.push('another road with another limit runs close to part of this route');
  }
  if (!pick.meets) {
    notes.push(`wanted ${MIN_S / 60} minutes, ${WANT_CHANGES} limit changes and ${want} camera alerts; the best route found has `
      + `${Math.round(pick.total)} s, ${pick.changes} changes and ${pick.alerts} alerts`);
  }
  return { fixes: fixesOf(pick.segs), alerts: pick.alerts, changes: pick.changes, note: notes.join('; ') };
}

/** The same fixes with the limits of another map's roads: the nearest road, kept while it is within 5 m of the nearest. */
export function matchLimits(map, fixes) {
  const cells = grid(map.records);
  let previous = null;
  return fixes.map((f) => {
    const found = near(cells, [f.lat * 1e6, f.lon * 1e6], f.heading, 20).sort((a, b) => a.d - b.d || a.r.id - b.r.id);
    if (!found.length) {
      previous = null;
      return { ...f, limit: null };
    }
    const kept = found.find((n) => n.r.id === previous && n.d < found[0].d + 5) || found[0];
    previous = kept.r.id;
    return { ...f, limit: appLimit(kept.r) };
  });
}

/** A route given as [lat, lon] points, driven in straight lines between them. */
export function pointsRoute(map, points) {
  if (points.length < 2) throw new CannotRun('a route needs at least two points');
  const micro = points.map(([lat, lon]) => [lat * 1e6, lon * 1e6]);
  const lines = micro.slice(1).map((b, i) => {
    const a = micro[i];
    return { from: a, to: b, heading: bearing(a, b), len: metres(a, b) };
  }).filter((s) => s.len > 0);
  if (!lines.length) throw new CannotRun('the points of the route are all the same');
  // The speed follows the limit under the car, so the lines are cut into short pieces and matched first
  const pieces = [];
  for (const s of lines) {
    const n = Math.ceil(s.len / 20);
    const along = (k) => [s.from[0] + ((s.to[0] - s.from[0]) * k) / n, s.from[1] + ((s.to[1] - s.from[1]) * k) / n];
    for (let k = 0; k < n; k++) pieces.push({ from: along(k), to: along(k + 1), heading: s.heading });
  }
  const matched = matchLimits(map, pieces.map((p) => ({ lat: (p.from[0] + p.to[0]) / 2e6, lon: (p.from[1] + p.to[1]) / 2e6, heading: p.heading })));
  if (matched.every((m) => m.limit === null)) throw new CannotRun('no road of the map lies under the route points');
  const fixes = fixesOf(pieces.map((p, i) => ({ ...p, limit: matched[i].limit })));
  return { fixes, note: '' };
}

// The border route (DECISIONS D17)
const BEFORE_M = 2800; // where it starts, back from the border: at most 3000
const AFTER_M = 4200; // how far it goes on: at least 4000
const BORDER_MAX_S = 600;
const BORDER_TURN_DEG = 100; // checkpoints and ramps bend more than a road does
const CROSSINGS = 400;
const SAME_BORDER_M = 600; // two packs' coarse lines of one border
const CLEAR_M = 500; // the end of the route is at least this far from the border line

/** Shortest legal ways by length from a node, until `stop(node, length)` or `longest`; with back, against the traffic. */
function spread(at, first, longest, back, stop, allowed) {
  const heap = [{ len: 0, node: first.to, seg: first, prev: null }];
  const pop = () => {
    const top = heap[0];
    const last = heap.pop();
    if (heap.length) {
      let i = 0;
      for (;;) {
        let c = 2 * i + 1;
        if (c >= heap.length) break;
        if (c + 1 < heap.length && heap[c + 1].len < heap[c].len) c++;
        if (heap[c].len >= last.len) break;
        heap[i] = heap[c];
        i = c;
      }
      heap[i] = last;
    }
    return top;
  };
  const push = (e) => {
    let i = heap.push(e) - 1;
    while (i > 0 && heap[(i - 1) >> 1].len > e.len) {
      heap[i] = heap[(i - 1) >> 1];
      i = (i - 1) >> 1;
    }
    heap[i] = e;
  };
  const seen = new Set();
  let farthest = null;
  while (heap.length) {
    const e = pop();
    if (seen.has(`${e.node}`)) continue;
    seen.add(`${e.node}`);
    farthest = e;
    if (stop(e.node, e.len)) return { end: e, farthest };
    for (const o of options(at, e.node, back)) {
      if (o.len === 0 || turn(o.heading, e.seg.heading) > BORDER_TURN_DEG || seen.has(`${o.to}`) || e.len + o.len > longest || !allowed(o)) continue;
      push({ len: e.len + o.len, node: o.to, seg: o, prev: e });
    }
  }
  return { end: null, farthest };
}

const chain = (e) => {
  const out = [];
  for (let x = e; x.prev; x = x.prev) out.push(x.seg);
  return out;
};

/** Metres from a micro-degree point to a segment, and whether two segments cross. */
function metresTo(p, a, b) {
  const cos = cosAt(p[0]);
  const [ax, ay] = [(a[1] - p[1]) * M_PER_MICRO * cos, (a[0] - p[0]) * M_PER_MICRO];
  const [vx, vy] = [(b[1] - a[1]) * M_PER_MICRO * cos, (b[0] - a[0]) * M_PER_MICRO];
  const len2 = vx * vx + vy * vy;
  const t = len2 ? Math.max(0, Math.min(1, -(ax * vx + ay * vy) / len2)) : 0;
  return Math.hypot(ax + t * vx, ay + t * vy);
}
const turnOf = (a, b, c) => Math.sign((b[1] - a[1]) * (c[0] - a[0]) - (b[0] - a[0]) * (c[1] - a[1]));
const cross = (a, b, c, d) => turnOf(a, b, c) !== turnOf(a, b, d) && turnOf(c, d, a) !== turnOf(c, d, b);

const LINE_CELL = 20000; // micro-degrees

/** Border lines in cells: `near(from, to)` gives the pieces that could matter to that segment. */
function lineGrid(pieces) {
  const cells = new Map();
  const each = (a, b, f) => {
    for (let y = Math.floor(Math.min(a[0], b[0]) / LINE_CELL); y <= Math.floor(Math.max(a[0], b[0]) / LINE_CELL); y++) {
      for (let x = Math.floor(Math.min(a[1], b[1]) / LINE_CELL); x <= Math.floor(Math.max(a[1], b[1]) / LINE_CELL); x++) f(`${y},${x}`);
    }
  };
  for (const piece of pieces) {
    each(piece[0], piece[1], (k) => {
      if (!cells.has(k)) cells.set(k, []);
      cells.get(k).push(piece);
    });
  }
  return (a, b, margin = 0) => {
    const out = new Set();
    each([Math.min(a[0], b[0]) - margin, Math.min(a[1], b[1]) - margin], [Math.max(a[0], b[0]) + margin, Math.max(a[1], b[1]) + margin],
      (k) => (cells.get(k) || []).forEach((p) => out.add(p)));
    return [...out];
  };
}

const piecesOf = (lines = []) => lines.flatMap((l) => l.slice(1).map((q, i) => [[l[i][0] * 1e6, l[i][1] * 1e6], [q[0] * 1e6, q[1] * 1e6]]));

/** True for a micro-degree point inside one of the rings ([lat, lon] in degrees). */
function inside(rings, p) {
  const [y, x] = [p[0] / 1e6, p[1] / 1e6];
  return rings.some((ring) => ring.reduce((odd, [yi, xi], i) => {
    const [yj, xj] = ring[(i + ring.length - 1) % ring.length];
    return (yi > y) !== (yj > y) && x < ((xj - xi) * (y - yi)) / (yj - yi) + xi ? !odd : odd;
  }, false));
}

/**
 * Where a drive from the first map into the second can cross, and what keeps it over there: { crossings, before, after,
 * clear }. before/after say whether a segment is on the starting side and on the far side.
 */
function borderOf(a, b, records) {
  // A region whose whole outline the builder keeps (tools/maps/outlines) says exactly where its border is
  const outlined = a.outline ? a : b.outline ? b : null;
  if (outlined) {
    const startsIn = outlined === a;
    const on = (node) => inside(outlined.outline, node) === startsIn;
    const crossings = [];
    for (const r of records) {
      for (let i = 0; i + 1 < r.nodes.length; i++) {
        for (const [from, to] of [[i, i + 1], [i + 1, i]]) {
          if (r.oneway !== (from < to ? 2 : 1) && on(r.nodes[from]) && !on(r.nodes[to])) crossings.push(segment(r, from, to));
        }
      }
    }
    return { crossings, before: (s) => on(s.from) && on(s.to), after: (s) => !on(s.from) && !on(s.to), clear: () => true };
  }
  const theirs = lineGrid(piecesOf(b.borders));
  const margin = SAME_BORDER_M / M_PER_MICRO;
  // The pieces of the first map's border that the second has too: their common border
  const common = piecesOf(a.borders).filter(([p, q]) => {
    const middle = [(p[0] + q[0]) / 2, (p[1] + q[1]) / 2];
    return theirs(middle, middle, margin * 2).some(([u, v]) => metresTo(middle, u, v) <= SAME_BORDER_M);
  });
  const lines = lineGrid(common);
  const over = (s) => lines(s.from, s.to).some(([p, q]) => cross(s.from, s.to, p, q));
  const towards = a.centre && b.centre ? bearing([a.centre[0] * 1e6, a.centre[1] * 1e6], [b.centre[0] * 1e6, b.centre[1] * 1e6]) : null;
  const crossings = [];
  for (const r of records) {
    for (let i = 0; i + 1 < r.nodes.length; i++) {
      for (const [from, to] of [[i, i + 1], [i + 1, i]]) {
        if (r.oneway === (from < to ? 2 : 1)) continue;
        const s = segment(r, from, to);
        // Towards the second map's middle, not back from it
        if (s.len && (towards === null || turn(s.heading, towards) <= 70) && over(s)) crossings.push(s);
      }
    }
  }
  const clear = (n) => lines(n, n, CLEAR_M / M_PER_MICRO * 2).every(([p, q]) => metresTo(n, p, q) >= CLEAR_M);
  return { crossings, before: (s) => !over(s), after: (s) => !over(s), clear };
}

/**
 * Over the border from the first pack to the second, along roads either has: starting within 3 km of it, at least 4 km on,
 * at most 10 minutes. Returns { fixes, crossing (the second of the border), note }.
 */
export function borderRoute(a, b) {
  const inA = new Set(a.records.map((r) => r.id));
  const records = [...a.records, ...b.records.filter((r) => !inA.has(r.id))];
  const at = nodeIndex(records, true);
  const { crossings, before, after, clear } = borderOf(a, b, records);
  let best = null;
  let joined = false;
  const every = Math.max(1, Math.floor(crossings.length / CROSSINGS));
  for (let k = 0; k < crossings.length; k += every) {
    const over = crossings[k];
    const ahead = spread(at, over, AFTER_M + 3000, false, (n, len) => len >= AFTER_M && clear(n), after);
    const reversed = segment(over.r, over.j, over.i);
    const used = new Set();
    if (ahead.end) chain(ahead.end).forEach((s) => used.add(`${s.to}`));
    const behind = spread(at, reversed, Math.max(0, BEFORE_M - over.len), true, () => false, (s) => !used.has(`${s.to}`) && before(s));
    const back = chain(behind.farthest).map((s) => segment(s.r, s.j, s.i));
    if (!ahead.end || !back.length) continue;
    joined = true;
    const segs = [...back, over, ...chain(ahead.end).reverse()];
    const seconds = STAND_S + segs.reduce((t, s) => t + driveSeconds(s), 0);
    if (seconds > BORDER_MAX_S - 5) continue;
    // Fewest limits too short to be judged, then most road with a limit, then quickest
    const stretches = [];
    for (const s of segs) {
      if (stretches.at(-1)?.limit === s.limit) stretches.at(-1).t += driveSeconds(s);
      else stretches.push({ limit: s.limit, t: driveSeconds(s) });
    }
    const short = stretches.filter((s) => s.t < MIN_STRETCH_S).length;
    const tagged = stretches.filter((s) => s.limit !== null).reduce((t, s) => t + s.t, 0) / (seconds - STAND_S);
    const score = -short * 1000 + Math.round(tagged * 10) * 100 - seconds / 10;
    if (!best || score > best.score) best = { segs, score, short, over: segs.indexOf(over) };
  }
  if (!best && joined) throw new CannotRun(`no road joins the two packs within ${BORDER_MAX_S / 60} minutes of driving`);
  if (!best) throw new CannotRun('no road joins the two packs');
  const fixes = fixesOf(best.segs);
  // The second at which the driven distance reaches the border
  const reach = best.segs.slice(0, best.over).reduce((t, s) => t + s.len, 0);
  let driven = 0;
  const crossing = fixes.findIndex((f, i) => {
    if (i) driven += metres([fixes[i - 1].lat * 1e6, fixes[i - 1].lon * 1e6], [f.lat * 1e6, f.lon * 1e6]);
    return driven >= reach;
  });
  const note = best.short ? `${best.short} limits on this route hold for under ${MIN_STRETCH_S} s` : '';
  return { fixes, crossing, note };
}
