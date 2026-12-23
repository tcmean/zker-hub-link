import test from 'node:test';
import assert from 'node:assert/strict';
import { judge, exitCode, report } from './judge.mjs';

const expected = (cameras = []) => ({ limits: [{ value: 70, from: 10, to: 40 }, { value: 50, from: 40, to: 70 }], cameras });
// One picture every 2 s; limit(t) and camera(t) say what each one showed (null: unreadable).
const frames = (limit, camera = () => false) => Array.from({ length: 35 }, (_, i) => ({ t: i * 2, limit: limit(i * 2), camera: camera(i * 2) }));
const good = (t) => (t < 42 ? 70 : 50);
const run = (limit, camera, cameras) => judge(expected(cameras), frames(limit, camera));
const statuses = (r) => r.limits.map((l) => l.status);

test('right within 8 s of the change', () => {
  const r = run(good);
  assert.deepEqual(statuses(r), ['right', 'right']);
  assert.equal(r.limits[1].delay, 2);
  assert.equal(exitCode(r), 0);
});

test('later than 8 s is late', () => {
  const r = run((t) => (t < 52 ? 70 : 50));
  assert.deepEqual(statuses(r), ['right', 'late']);
  assert.equal(r.limits[1].delay, 12);
  assert.equal(exitCode(r), 1);
});

test('another value outside the window is wrong', () => {
  assert.deepEqual(statuses(run((t) => (t < 42 ? 70 : 60))), ['right', 'wrong']);
  assert.deepEqual(statuses(run((t) => (t === 60 ? 30 : good(t)))), ['right', 'wrong']);
});

test('unreadable never counts as right', () => {
  const r = run((t) => (t < 40 ? 70 : null));
  assert.deepEqual(statuses(r), ['right', 'unread']);
  assert.equal(exitCode(r), 1);
  assert.deepEqual(statuses(run((t) => (t > 50 && t < 60 ? null : good(t)))), ['right', 'unread']);
  assert.deepEqual(statuses(run((t) => (t === 54 ? null : good(t)))), ['right', 'right']);
});

const camAt = [{ from: 20, to: 36, type: 'fixed' }];

test('an alert that shows is right', () => {
  const r = run(good, (t) => t >= 22 && t <= 36, camAt);
  assert.equal(r.cameras[0].status, 'right');
  assert.equal(exitCode(r), 0);
});

test('an alert that never shows is missing', () => {
  const r = run(good, () => false, camAt);
  assert.equal(r.cameras[0].status, 'missing');
  assert.equal(exitCode(r), 1);
});

test('a late alert is late', () => {
  assert.equal(run(good, (t) => t >= 30 && t <= 36, camAt).cameras[0].status, 'late');
});

test('an alert that should not be there', () => {
  const r = run(good, (t) => t >= 60 && t <= 64, []);
  assert.deepEqual(r.unexpected, [{ from: 60, to: 64 }]);
  assert.equal(exitCode(r), 1);
  assert.match(report(r), /should not be there/);
});

test('a camera nobody could read is unread', () => {
  const r = run((t) => (t >= 18 && t <= 38 ? null : good(t)), (t) => (t >= 18 && t <= 38 ? null : false), camAt);
  assert.equal(r.cameras[0].status, 'unread');
});

test('an ANR or crash is a FAIL line of its own', () => {
  const r = judge(expected(), frames(good), ['ANR in com.zkerhub.link']);
  assert.equal(exitCode(r), 1);
  assert.match(report(r), /FAIL .*ANR in com\.zkerhub\.link/);
});

// A picture every second
const every = (limit, camera = () => false, skip = () => false) => Array.from({ length: 70 }, (_, t) => t).filter((t) => !skip(t)).map((t) => ({ t, limit: limit(t), camera: camera(t) }));

test('8 s is in time and 9 s is late', () => {
  assert.equal(judge(expected(), every((t) => (t < 48 ? 70 : 50))).limits[1].status, 'right');
  assert.equal(judge(expected(), every((t) => (t < 49 ? 70 : 50))).limits[1].status, 'late');
});

test('a time with no readable picture for more than 8 s is listed, unread and not all right', () => {
  const limit = (t) => (t < 40 ? 70 : 50);
  const r = judge(expected(), every(limit, () => false, (t) => t > 36 && t < 46));
  assert.deepEqual(r.gaps, [{ from: 36, to: 46 }]);
  assert.equal(r.limits[1].status, 'unread');
  assert.equal(exitCode(r), 1);
  assert.match(report(r), /Unread from 36 s to 46 s/);
  // A gap away from every change still is not all right, and so are pictures that stop before the end
  assert.equal(exitCode(judge(expected(), every(limit, () => false, (t) => t > 52 && t < 64))), 1);
  assert.equal(exitCode(judge(expected(), every(limit, () => false, (t) => t > 55))), 1);
  assert.equal(exitCode(judge(expected(), every(limit, () => false, (t) => t > 40 && t < 47))), 0);
});

test('a camera whose alert falls in a gap is unread even when seen', () => {
  const r = judge(expected(camAt), every((t) => (t < 40 ? 70 : 50), (t) => t >= 21 && t <= 36, (t) => t > 22 && t < 33));
  assert.equal(r.cameras[0].status, 'unread');
});

test('a road without a limit is judged: the dash is expected', () => {
  const roads = { limits: [{ value: 70, from: 10, to: 40 }, { value: null, from: 40, to: 70 }], cameras: [] };
  assert.equal(exitCode(judge(roads, every((t) => (t < 41 ? 70 : 'dash')))), 0);
  assert.equal(judge(roads, every((t) => (t < 41 ? 70 : 90))).limits[1].status, 'wrong');
  assert.equal(judge(roads, every(() => 70)).limits[1].status, 'wrong');
});

test('an alert must be seen within 5 s and before the car is at the camera', () => {
  const at = (first, reach) => judge(expected([{ ...camAt[0], reach }]), every((t) => (t < 41 ? 70 : 50), (t) => t >= first && t <= 36)).cameras[0].status;
  assert.equal(at(25, 33), 'right');
  assert.equal(at(26, 33), 'late');
  assert.equal(at(24, 24), 'late');
  assert.equal(at(23, 24), 'right');
});
