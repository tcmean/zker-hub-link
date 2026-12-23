// Reads a region pack or the map bundled in an APK with the decoders of the map tools.
import fs from 'node:fs';
import zlib from 'node:zlib';
import { decode as decodeLimits, encode as encodeLimits } from '../osm-limits/osm-limits.mjs';
import { decodeBackground } from '../osm-limits/build-background.mjs';
import { decode as decodeCameras, encode as encodeCameras } from '../speed-cameras/cameras.mjs';

/** The files of a zip: name -> () => Buffer. */
export function readZip(buf) {
  let end = buf.length - 22;
  while (end >= 0 && buf.readUInt32LE(end) !== 0x06054b50) end--;
  if (end < 0) throw new Error('not a zip file');
  const out = new Map();
  for (let i = 0, o = buf.readUInt32LE(end + 16); i < buf.readUInt16LE(end + 10); i++) {
    const [method, size, nameLen, extra, comment, local] = [10, 20, 28, 30, 32, 42].map((at) => (at === 20 || at === 42 ? buf.readUInt32LE(o + at) : buf.readUInt16LE(o + at)));
    const name = buf.toString('utf8', o + 46, o + 46 + nameLen);
    out.set(name, () => {
      const start = local + 30 + buf.readUInt16LE(local + 26) + buf.readUInt16LE(local + 28);
      const data = buf.subarray(start, start + size);
      return method === 8 ? zlib.inflateRawSync(data) : data;
    });
    o += 46 + nameLen + extra + comment;
  }
  return out;
}

function decoded(id, limits, cameras) {
  return { id, records: decodeLimits(limits).records, cameras: decodeCameras(cameras).records };
}

const PACK_FILES = ['pack.json', 'limits.bin', 'cameras.bin', 'mapbg.bin'];
const OUTLINES = new URL('../maps/outlines/', import.meta.url);

/** The whole outline the map builder keeps for a region, or undefined: rings of [lat, lon]. */
function outlineOf(id) {
  const file = new URL(`${id}.json`, OUTLINES);
  return fs.existsSync(file) ? JSON.parse(fs.readFileSync(file, 'utf8')).rings : undefined;
}

export function loadPack(zipPath) {
  const zip = readZip(fs.readFileSync(zipPath));
  const files = Object.fromEntries(PACK_FILES.map((name) => {
    if (!zip.has(name)) throw new Error(`${zipPath} has no ${name}: not a region pack`);
    return [name, zip.get(name)()];
  }));
  const { id, coreBounds, bounds } = JSON.parse(files['pack.json']);
  const [south, west, north, east] = coreBounds;
  if (!/^[a-z0-9-]{1,32}$/.test(id)) throw new Error(`${zipPath}: bad region id`);
  // The region's own borders (coarse, degrees) and the middle of its box: what a border route goes by
  const borders = decodeBackground(files['mapbg.bin']).layers.filter((l) => l.kind === 2 && l.tier === 0).flatMap((l) => l.rings);
  return { ...decoded(id, files['limits.bin'], files['cameras.bin']), borders, centre: [(south + north) / 2, (west + east) / 2], outline: outlineOf(id), coreBounds, bounds, files };
}

export function loadBundled(apkPath) {
  const zip = readZip(fs.readFileSync(apkPath));
  const read = (name) => {
    const entry = zip.get(`res/raw/${name}`);
    if (!entry) throw new Error(`${apkPath} has no bundled ${name}`);
    return entry();
  };
  return decoded('bundled', read('limits.bin'), read('sg_cameras.bin'));
}

const CAL_LON = -30;

/** Every limit a map of the tools can hold. */
export const REFERENCE_VALUES = [...new Set([...Array.from({ length: 30 }, (_, i) => (i + 1) * 5), 8, 23, 32, 48, 49, 59, 64])].sort((a, b) => a - b);

/**
 * A made-up pack in the open ocean, driven to make reference pictures (--renew-references): a road for each value, a place
 * with no road for the dash, then a road with a camera. Returns { maps, fixes, plan: [{ value | camera: true, from, to }] }.
 */
export function calibration(values = REFERENCE_VALUES) {
  const fixes = [];
  const plan = [];
  const hold = (lat, limit, seconds, entry, kmh = 10) => {
    plan.push({ ...entry, from: fixes.length + seconds - 4, to: fixes.length + seconds - 1 });
    for (let i = 0; i < seconds; i++) fixes.push({ lat, lon: CAL_LON, kmh, heading: 0, limit });
  };
  const ways = values.map((v, i) => ({
    id: i + 1,
    tags: { highway: 'primary', maxspeed: String(v) },
    geometry: [{ lat: i * 0.01, lon: CAL_LON }, { lat: i * 0.01 + 0.004, lon: CAL_LON }],
  }));
  // Below the limit, or the sign warns
  values.forEach((v, i) => hold(i * 0.01 + 0.002, v, i ? 8 : 30, { value: v }, v > 10 ? 10 : 3));
  hold(0.007, null, 8, { value: 'dash' });
  const camLat = values.length * 0.01 + 0.012;
  ways.push({ id: 1000, tags: { highway: 'primary', maxspeed: '50' }, geometry: [{ lat: camLat - 0.005, lon: CAL_LON }, { lat: camLat + 0.001, lon: CAL_LON }] });
  hold(camLat - 0.0009, 50, 10, { camera: true });
  hold(camLat - 0.0005, 50, 8, { camera: true });

  const limits = encodeLimits(ways, 20260101).buffer;
  const cameras = encodeCameras([{ lat: camLat, lon: CAL_LON, kind: 'fixed', bearing: 0, src: 4, id: 1n }], { build: 20260101 });
  const bounds = [-0.1, CAL_LON - 0.1, camLat + 0.1, CAL_LON + 0.1];
  const meta = {
    schemaVersion: 1, id: 'zz-cal', name: 'Calibration', country: 'Test', dataDate: 20260101, limitsFormat: 4, camerasFormat: 2,
    bgFormat: 1, roadCount: ways.length, cameraCount: 1, coreBounds: bounds, bounds, coarseBox: bounds, fineBox: bounds, credits: '', landmarks: [],
  };
  const files = { 'pack.json': Buffer.from(JSON.stringify(meta)), 'limits.bin': limits, 'cameras.bin': cameras, 'mapbg.bin': Buffer.from('none') };
  return { maps: [{ id: meta.id, files }], fixes, plan };
}
