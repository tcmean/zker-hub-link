// Reads the speed sign from raw screen crops (RGBA rows) and draws the picture strips (DECISIONS D8).
import fs from 'node:fs';
import path from 'node:path';
import zlib from 'node:zlib';
import { crc32 } from '../osm-limits/osm-limits.mjs';

export const THRESHOLD = 0.92;

export function frameFromRaw(buf, w) {
  if (!buf.length || buf.length % (w * 4)) throw new Error('a screen crop must be whole rows');
  return { w, h: buf.length / (w * 4), data: buf };
}

function rgb(f, x, y) {
  if (x < 0 || y < 0 || x >= f.w || y >= f.h) return [0, 0, 0];
  const o = (Math.round(y) * f.w + Math.round(x)) * 4;
  return [f.data[o], f.data[o + 1], f.data[o + 2]];
}
const luma = ([r, g, b]) => 0.299 * r + 0.587 * g + 0.114 * b;

/** The sign's centre and radius from its red ring, or null. */
export function findSign(f) {
  const cols = new Uint32Array(f.w);
  const rows = new Uint32Array(f.h);
  for (let y = 0, o = 0; y < f.h; y++) {
    for (let x = 0; x < f.w; x++, o += 4) {
      if (f.data[o] > 170 && f.data[o + 1] < 90 && f.data[o + 2] < 90) {
        cols[x]++;
        rows[y]++;
      }
    }
  }
  const x0 = cols.findIndex((n) => n >= 3);
  const x1 = cols.findLastIndex((n) => n >= 3);
  const y0 = rows.findIndex((n) => n >= 3);
  const width = x1 - x0 + 1;
  if (x0 < 0 || y0 < 0 || width < 80 || width > 260) return null;
  const r = width / 2;
  return { cx: x0 + r, cy: y0 + r, r };
}

/** Which points of the sign's face are dark (the digits), or null when there is no light face. */
export function digits(f, sign) {
  if (!sign) return null;
  const [nx, ny] = [55, 30];
  const out = new Uint8Array(nx * ny);
  let light = 0;
  for (let j = 0; j < ny; j++) {
    for (let i = 0; i < nx; i++) {
      const l = luma(rgb(f, sign.cx + sign.r * 0.67 * ((2 * i) / (nx - 1) - 1), sign.cy + sign.r * 0.37 * ((2 * j) / (ny - 1) - 1)));
      out[j * nx + i] = l < 110 ? 1 : 0;
      // The face of a road without a limit is grey
      if (l > 120) light++;
    }
  }
  return light >= out.length / 2 ? out : null;
}

export function likeness(a, b) {
  let both = 0;
  let either = 0;
  for (let i = 0; i < a.length; i++) {
    both += a[i] & b[i];
    either += a[i] | b[i];
  }
  return either ? both / either : 0;
}

/** The value whose reference the face matches, or null: unread is never a value. */
export function match(mask, refs) {
  if (!mask) return null;
  let best = null;
  let score = THRESHOLD;
  for (const [value, ref] of Object.entries(refs)) {
    const s = likeness(mask, ref);
    if (s >= score) [best, score] = [value === 'dash' ? value : Number(value), s];
  }
  return best;
}

/** White points under the sign, where the outline of the camera badge lies. */
function whites(f, sign) {
  const half = Math.round(sign.r * 0.45);
  const top = Math.round(sign.r * 1.15);
  const bottom = Math.round(sign.r * 1.4);
  const out = [];
  for (let dy = top; dy <= bottom; dy++) {
    for (let dx = -half; dx <= half; dx++) out.push(luma(rgb(f, sign.cx + dx, sign.cy + dy)) > 220 ? 1 : 0);
  }
  return out;
}

/** The badge's points: white in every picture that has it, in none that does not. */
export function badgeReference(withBadge, without) {
  const on = withBadge.map((f) => whites(f, findSign(f)));
  const off = without.map((f) => whites(f, findSign(f)));
  const ref = on[0].map((_, i) => (on.every((m) => m[i]) && !off.some((m) => m[i]) ? 1 : 0));
  if (ref.filter(Boolean).length < 30) throw new Error('the camera badge cannot be told apart from the empty screen');
  return ref;
}

export function hasBadge(f, sign, ref) {
  const seen = whites(f, sign);
  let want = 0;
  let got = 0;
  ref.forEach((v, i) => {
    want += v;
    got += v & seen[i];
  });
  return got >= want * 0.8;
}

export function png(w, h, rgba) {
  const chunk = (type, data) => {
    const body = Buffer.concat([Buffer.from(type, 'latin1'), data]);
    const out = Buffer.alloc(body.length + 8);
    out.writeUInt32BE(data.length, 0);
    body.copy(out, 4);
    out.writeUInt32BE(crc32(body), body.length + 4);
    return out;
  };
  const head = Buffer.alloc(13);
  head.writeUInt32BE(w, 0);
  head.writeUInt32BE(h, 4);
  head.set([8, 6, 0, 0, 0], 8);
  const lines = Buffer.alloc(h * (w * 4 + 1));
  for (let y = 0; y < h; y++) rgba.copy(lines, y * (w * 4 + 1) + 1, y * w * 4, (y + 1) * w * 4);
  return Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', head), chunk('IDAT', zlib.deflateSync(lines)), chunk('IEND', Buffer.alloc(0))]);
}

/** Reads back a PNG written by png() (8 bit RGBA, unfiltered lines). */
export function readPng(buf) {
  const w = buf.readUInt32BE(16);
  const h = buf.readUInt32BE(20);
  const parts = [];
  for (let o = 8; o < buf.length; o += buf.readUInt32BE(o) + 12) {
    if (buf.toString('latin1', o + 4, o + 8) === 'IDAT') parts.push(buf.subarray(o + 8, o + 8 + buf.readUInt32BE(o)));
  }
  const lines = zlib.inflateSync(Buffer.concat(parts));
  if (buf[24] !== 8 || buf[25] !== 6 || lines.length !== h * (w * 4 + 1)) throw new Error('not a reference picture of this tool');
  const data = Buffer.alloc(w * h * 4);
  for (let y = 0; y < h; y++) {
    if (lines[y * (w * 4 + 1)] !== 0) throw new Error('not a reference picture of this tool');
    lines.copy(data, y * w * 4, y * (w * 4 + 1) + 1, (y + 1) * (w * 4 + 1));
  }
  return { w, h, data };
}

/** The part of a picture with the sign and the badge under it, at full size: what a reference keeps. */
export function cutSign(f, sign) {
  const [w, h] = [Math.round(sign.r * 2.5), Math.round(sign.r * 2.9)];
  const data = Buffer.alloc(w * h * 4, 255);
  for (let y = 0; y < h; y++) {
    for (let x = 0; x < w; x++) data.set(rgb(f, sign.cx - sign.r * 1.25 + x, sign.cy - sign.r * 1.2 + y), (y * w + x) * 4);
  }
  return { w, h, data };
}

/**
 * The committed references: sign-<km/h or dash>.png, badge-*.png (with the camera badge). They are made once, checked by eye
 * and never taken from the APK under test (DECISIONS D13).
 */
export function loadReferences(dir) {
  const values = {};
  const without = [];
  const withBadge = [];
  for (const name of fs.readdirSync(dir).sort()) {
    const sign = /^sign-(\d+|dash)\.png$/.exec(name);
    if (!sign && !/^badge-\d+\.png$/.test(name)) continue;
    const frame = readPng(fs.readFileSync(path.join(dir, name)));
    if (!sign) {
      withBadge.push(frame);
      continue;
    }
    values[sign[1]] = digits(frame, findSign(frame));
    if (!values[sign[1]]) throw new Error(`reference ${name} shows no sign`);
    without.push(frame);
  }
  if (!without.length || !withBadge.length) throw new Error(`no reference pictures in ${dir}`);
  return { values, badge: badgeReference(withBadge, without) };
}

// 3 x 5 digits, a row of bits per line; '-' for nothing, 'C' for a camera
const FONT = { 0: '75557', 1: '26227', 2: '71747', 3: '71717', 4: '55711', 5: '74717', 6: '74757', 7: '71111', 8: '75757', 9: '75717', '-': '00700', C: '74447', ' ': '00000' };

const CELL_W = 110;
const CELL_H = 134;
const COLS = 10;
const PER_SHEET = 80;

/**
 * The sign of every picture as a grid: time (white), then expected (blue) and read (yellow). `cells` come from `cell()`.
 * Returns PNG buffers.
 */
export function strips(cells) {
  const out = [];
  for (let start = 0; start < cells.length; start += PER_SHEET) {
    const part = cells.slice(start, start + PER_SHEET);
    const w = COLS * CELL_W;
    const h = Math.ceil(part.length / COLS) * CELL_H;
    const sheet = Buffer.alloc(w * h * 4, 60);
    for (let i = 3; i < sheet.length; i += 4) sheet[i] = 255;
    const text = (s, x, y, color) => [...s].forEach((ch, k) => {
      (FONT[ch] || FONT[' ']).split('').forEach((bits, row) => {
        for (let col = 0; col < 3; col++) {
          if (!(Number(bits) & (4 >> col))) continue;
          for (let dy = 0; dy < 2; dy++) for (let dx = 0; dx < 2; dx++) sheet.set(color, ((y + row * 2 + dy) * w + x + k * 8 + col * 2 + dx) * 4);
        }
      });
    });
    part.forEach((c, n) => {
      const x = (n % COLS) * CELL_W;
      const y = Math.floor(n / COLS) * CELL_H;
      text(c.time, x + 2, y + 2, [255, 255, 255, 255]);
      text(c.expected, x + 2, y + 13, [0, 220, 255, 255]);
      text(c.read, x + 56, y + 13, [255, 255, 0, 255]);
      for (let row = 0; row < 110; row++) c.image.copy(sheet, ((y + 24 + row) * w + x) * 4, row * CELL_W * 4, (row + 1) * CELL_W * 4);
    });
    out.push(png(w, h, sheet));
  }
  return out;
}

/** The half-size cut around the sign (or where it was last) for a strip. */
export function crop(f, sign) {
  const image = Buffer.alloc(CELL_W * 110 * 4, 255);
  for (let y = 0; y < 110; y++) {
    for (let x = 0; x < CELL_W; x++) image.set(rgb(f, sign.cx + 2 * x - 120, sign.cy + 2 * y - 100), (y * CELL_W + x) * 4);
  }
  return image;
}
