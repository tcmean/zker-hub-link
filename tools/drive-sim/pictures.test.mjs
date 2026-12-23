import test from 'node:test';
import assert from 'node:assert/strict';
import { findSign, digits, match, badgeReference, hasBadge, frameFromRaw, png, THRESHOLD } from './pictures.mjs';
import { signFrame } from './testmaps.mjs';

const W = 400, H = 300;
/** A dark screen with a red ring, a light face and a block of "digits"; with a badge line under it when asked. */
function frame(shape, badge = false) {
  const data = Buffer.alloc(W * H * 4, 16);
  const px = (x, y, c) => data.set([...c, 255], (y * W + x) * 4);
  for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
    const d = Math.hypot(x - 200, y - 120);
    if (d <= 82) px(x, y, d > 67 ? [212, 35, 41] : [230, 233, 236]);
  }
  for (const [x0, y0, x1, y1] of shape) for (let y = y0; y < y1; y++) for (let x = x0; x < x1; x++) px(200 + x, 120 + y, [20, 22, 28]);
  if (badge) for (let y = 222; y < 225; y++) for (let x = 140; x < 260; x++) px(x, y, [255, 255, 255]);
  return { w: W, h: H, data };
}
const seven = [[-30, -22, 0, -14], [-12, -14, -2, 24], [8, -22, 34, 24]];
const five = [[-34, -22, -4, -14], [-34, -14, -24, 4], [-34, 16, -4, 24], [8, -22, 34, 24]];
const refs = () => ({ 70: digits(frame(seven), findSign(frame(seven))), 50: digits(frame(five), findSign(frame(five))) });

test('the sign is found by its red ring', () => {
  const s = findSign(frame(seven));
  assert.ok(Math.abs(s.cx - 200) <= 1 && Math.abs(s.cy - 120) <= 1 && Math.abs(s.r - 82) <= 1, JSON.stringify(s));
});

test('digits are read against the references and anything under the threshold is unread', () => {
  const read = (f) => match(digits(f, findSign(f)), refs());
  assert.equal(read(frame(seven)), 70);
  assert.equal(read(frame(five)), 50);
  assert.equal(read(frame([[-30, -22, 30, 24]])), null);
  assert.equal(read(frame([])), null);
  assert.ok(THRESHOLD >= 0.9);
});

test('no sign, nothing read', () => {
  assert.equal(findSign({ w: W, h: H, data: Buffer.alloc(W * H * 4) }), null);
});

test('the camera badge is compared with the reference made from pictures with and without it', () => {
  const ref = badgeReference([frame(seven, true)], [frame(seven)]);
  assert.equal(hasBadge(frame(five, true), findSign(frame(five)), ref), true);
  assert.equal(hasBadge(frame(five), findSign(frame(five)), ref), false);
});

test('a raw screen crop is turned back into rows', () => {
  const cut = Buffer.alloc(2 * 4 * 3);
  cut[8] = 9;
  const f = frameFromRaw(cut, 2);
  assert.deepEqual([f.w, f.h, f.data[8]], [2, 3, 9]);
  assert.throws(() => frameFromRaw(cut.subarray(0, 7), 2), /whole rows/);
});

test('strips are PNG files', () => {
  assert.equal(png(2, 2, Buffer.alloc(16)).toString('latin1', 1, 4), 'PNG');
});

test('the dimmed sign of a road without a limit is found and its dash read', () => {
  // The colours the app draws then, measured on the emulator
  const dim = signFrame([[-20, -4, 20, 4]], false, { ring: [174, 82, 88], face: [133, 135, 140], ink: [74, 76, 80] });
  assert.ok(findSign(dim));
  const refs = { dash: digits(dim, findSign(dim)) };
  assert.equal(match(digits(dim, findSign(dim)), refs), 'dash');
  assert.equal(match(digits(frame(seven), findSign(frame(seven))), refs), null);
});
