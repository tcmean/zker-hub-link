// The camera alerts (DECISIONS D24), one test for each row of the table. Times are seconds; one picture a second.
import test from 'node:test';
import assert from 'node:assert/strict';
import { judge, exitCode, report } from './judge.mjs';
import { autoRoute } from './route.mjs';
import { cameraAlerts } from './rules.mjs';
import { cam, road, K } from './testmaps.mjs';

const END = 150;
const win = (from, to, id, reach) => ({ from, to, reach, type: 'fixed', id });
/** Spans of seconds, both ends in: [[26, 34], 40]. */
const inside = (spans, t) => spans.some((s) => (Array.isArray(s) ? t >= s[0] && t <= s[1] : t === s));
const run = (cameras, badge, { unread = [], times = Array.from({ length: END }, (_, t) => t) } = {}) => judge(
  { limits: [{ value: 50, from: 0, to: END }], cameras, seconds: END },
  times.map((t) => (inside(unread, t) ? { t, limit: null, camera: null } : { t, limit: 50, camera: inside(badge, t) })),
);
const states = (r) => r.cameras.map((c) => c.status);
const check = (cameras, badge, want, code, options) => {
  const r = run(cameras, badge, options);
  assert.deepEqual(states(r), want);
  assert.equal(exitCode(r), code);
  return r;
};

test('one window, badge through it: right', () => check([win(25, 34)], [[26, 34]], ['right'], 0));
test('one window, never: missing', () => check([win(25, 34)], [], ['missing'], 1));
test('one window, from 31 on: late', () => check([win(25, 34)], [[31, 34]], ['late'], 1));
test('one window, only at the camera: late', () => check([win(25, 34, 1, 30)], [[30, 34]], ['late'], 1));
test('one window 25-45, badge 26-32 only: went out early', () => check([win(25, 45)], [[26, 32]], ['went out early'], 1));

const near = [win(120, 128, 1), win(131, 139, 2)];
test('two 3 s apart, the first alone: first right, second missing', () => check(near, [[120, 128]], ['right', 'missing'], 1));
test('a trailing picture of the first is no proof for the second', () => {
  check(near, [[120, 128], 129], ['right', 'missing'], 1);
  check(near, [[120, 128], 130], ['right', 'missing'], 1);
  // Past the 2 s after the first, but within 3 s of its end: still not the second's
  const times = Array.from({ length: END }, (_, t) => (t === 130 ? 130.5 : t));
  check(near, [[120, 128], 130.5], ['right', 'missing'], 1, { times });
});
test('two 3 s apart, badge without a break: both right', () => check(near, [[121, 139]], ['right', 'right'], 0));
test('badge until just after the second began: the second is not right', () => check(near, [[121, 131]], ['right', 'went out early'], 1));
test('windows 120-128 and 129-137, badge 120-129: second missing', () => check([win(120, 128, 1), win(129, 137, 2)], [[120, 129]], ['right', 'missing'], 1));

const over = [win(60, 70, 1), win(65, 85, 2)];
test('overlapping, badge 60-71: the second is a finding', () => check(over, [[60, 71]], ['right', 'missing'], 1));
test('overlapping, badge 66-85: the second is right', () => check(over, [[66, 85]], ['late', 'right'], 1));
test('one window inside another: the inner one cannot be told apart, no finding', () => {
  const r = check([win(60, 80, 1), win(65, 72, 2)], [[60, 80]], ['right', 'cannot be told apart'], 0);
  assert.match(report(r), /cannot be told apart/);
});
test('two with the same window: the second cannot be told apart', () => check([win(40, 50, 1), win(40, 50, 2)], [[40, 50]], ['right', 'cannot be told apart'], 0));
test('122-132 and 127-133, badge right: no fault', () => check([win(122, 132, 1), win(127, 133, 2)], [[122, 133]], ['right', 'cannot be told apart'], 0));

test('a window of 4 s: one picture with the badge, none readable, readable without', () => {
  check([win(25, 29)], [26], ['right'], 0);
  check([win(25, 29)], [], ['unread'], 1, { unread: [[25, 29]] });
  check([win(25, 29)], [], ['missing'], 1);
});
test('a window too short to say the badge is away: cannot be told apart', () => check([win(25, 27)], [], ['cannot be told apart'], 0));
test('a window under 3 s in which no picture falls: cannot be told apart', () => {
  const times = Array.from({ length: END }, (_, t) => t).filter((t) => t < 25 || t > 26);
  check([win(25, 26)], [], ['cannot be told apart'], 0, { times });
});
test('the camera is reached within 3 s of its own time: not late', () => {
  check([win(60, 70, 1), win(63, 73, 2, 72)], [[61, 73]], ['right', 'right'], 0);
  check([win(60, 63, 1, 62)], [[62, 63]], ['right'], 0);
  check([win(60, 66, 1, 63)], [[63, 66]], ['late'], 1);
});
test('one picture without the badge or unreadable in the middle: right', () => {
  check([win(25, 45)], [[26, 34], [36, 45]], ['right'], 0);
  check([win(25, 45)], [[26, 45]], ['right'], 0, { unread: [35] });
});
test('a badge with no window: should not be there', () => {
  const r = check([], [70], [], 1);
  assert.deepEqual(r.unexpected, [{ from: 70, to: 70 }]);
});
test('a window cut by the change of map follows the same rules', () => {
  check([win(25, 31, 1)], [[26, 31]], ['right'], 0);
  check([win(25, 31, 1)], [], ['missing'], 1);
});
test('the windows of one camera that touch are one', () => {
  const r = check([win(60, 70, 7), win(71, 80, 7)], [[61, 80]], ['right'], 0);
  assert.deepEqual([r.cameras[0].at, r.cameras[0].until], [60, 80]);
});
test('the route ends inside a window, badge on to the end: right', () => check([win(140, 150)], [[141, 149]], ['right'], 0));
test('120-128 alone, badge 121-123: went out early', () => check([win(120, 128)], [[121, 123]], ['went out early'], 1));
test('a picture 1 s before the window counts when no other window just ended', () => check([win(25, 27)], [24], ['right'], 0));

test('the automatic route does not take a camera with under 5 s of its own', () => {
  const cameras = [cam(1500, 5, null), cam(1502, 5, null)];
  const route = autoRoute({ records: road({ oneway: 1 }), cameras }, K);
  assert.ok(cameraAlerts(route.fixes, cameras, K).length < 2, 'two cameras at one place cannot be told apart');
});
