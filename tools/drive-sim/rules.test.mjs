import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import { cameraAlerts, theme } from './rules.mjs';
import { cam, K, M } from './testmaps.mjs';

// Due north at 36 km/h (10 m a second) from 600 m south of the origin.
const drive = (limit = 60) => Array.from({ length: 120 }, (_, i) => ({ lat: (1300000 + (i * 10 - 599.5) * M) / 1e6, lon: 103.8, heading: 0, kmh: 36, limit }));

test('the constants are those of Theme.java', () => {
  const java = fs.readFileSync(new URL('../../app/src/com/zkerhub/link/app/Theme.java', import.meta.url), 'utf8');
  assert.deepEqual(theme(java), K);
});

test('a camera facing the car alerts at 150 m below 80 km/h', () => {
  const [a] = cameraAlerts(drive(), [cam(0, 0, 0)], K);
  assert.equal(a.from, 45); // 150 m south
  assert.equal(a.to, 61); // 15 m past is the last kept: 10 m past
});

test('300 m from a limit of 80', () => {
  assert.equal(cameraAlerts(drive(80), [cam(0, 0, 0)], K)[0].from, 30);
  assert.equal(cameraAlerts(drive(70), [cam(0, 0, 0)], K)[0].from, 45);
});

test('a camera facing away is silent', () => {
  assert.equal(cameraAlerts(drive(), [cam(0, 0, 180)], K).length, 0);
  assert.equal(cameraAlerts(drive(), [cam(0, 0, 46)], K).length, 0);
  assert.equal(cameraAlerts(drive(), [cam(0, 0, 45)], K).length, 1);
});

test('a camera of unknown direction alerts', () => {
  assert.equal(cameraAlerts(drive(), [cam(0, 0, null)], K).length, 1);
});

test('a camera outside the 40 m corridor is silent', () => {
  assert.equal(cameraAlerts(drive(), [cam(0, 45, 0)], K).length, 0);
  assert.equal(cameraAlerts(drive(), [cam(0, 35, 0)], K).length, 1);
});

test('a camera once ahead is held up to 50 m to the side, and not taken up there', () => {
  const east = (metres) => 103.8 + (metres * M) / 1e6;
  const fixes = drive().map((f, i) => ({ ...f, lon: i < 50 ? f.lon : east(-10) }));
  // 45 m to the side from fix 50 on: kept when seen before, not taken up new
  assert.equal(cameraAlerts(fixes, [cam(0, 35, 0)], K)[0].to, 61);
  assert.equal(cameraAlerts(fixes.slice(50), [cam(0, 35, 0)], K).length, 0);
});

test('an alert says when the car gets to the camera', () => {
  assert.equal(cameraAlerts(drive(), [cam(0, 0, 0)], K)[0].reach, 59);
});
