// Expected against seen (DECISIONS D6, D8, D10; cameras D24). Times are seconds of the drive.
import { cameraWindows } from './rules.mjs';

const LATE_S = 8;
const ALERT_LATE_S = 5; // from the start of a camera's window, or of its own time
const ALERT_SETTLE_S = 3; // only then does a picture without the badge count against a camera
const GAP_S = 8;

const shownFor = (value) => value ?? 'dash'; // no limit: the sign shows a dash

function judgeLimit(e, previous, frames) {
  const value = shownFor(e.value);
  const own = frames.filter((f) => f.t >= e.from - 2 && f.t < e.to - 1);
  const first = own.find((f) => f.limit === value);
  const after = own.filter((f) => f.t > e.from + LATE_S);
  // The value before, lingering until the new one comes, is lateness and not a wrong value
  const wrong = after.find((f) => f.limit !== null && f.limit !== value && !(first && f.t < first.t && f.limit === previous));
  const row = { value, at: e.from, until: Math.min(e.to, e.from + LATE_S), seen: first ? value : null, delay: first ? Math.max(0, Math.round(first.t - e.from)) : null };
  if (wrong) return { ...row, seen: wrong.limit, status: 'wrong' };
  if (!first) return { ...row, status: 'unread' };
  if (first.t > e.from + LATE_S) return { ...row, status: 'late' };
  const blind = after.some((f, i) => i > 0 && f.limit === null && after[i - 1].limit === null);
  return { ...row, status: blind ? 'unread' : 'right' };
}

/**
 * One window of cameraWindows(). Its own time is what no earlier camera explains: only a badge seen then is this camera's.
 */
function judgeCamera(e, windows, frames) {
  const own = (t) => t > e.explained && t <= e.to
    && (t >= e.from || (t >= e.from - 1 && !windows.some((o) => o !== e && o.to >= e.from - 3 && o.to < e.from)));
  const begin = Math.max(e.from, e.explained);
  const readable = frames.filter((f) => f.camera !== null && f.t >= e.from - 1 && f.t <= e.to);
  const against = (f) => own(f.t) && !f.camera && f.t >= begin + ALERT_SETTLE_S;
  const first = readable.find((f) => own(f.t) && f.camera);
  const row = { type: e.type, at: e.from, until: e.to, seen: !!first, delay: first ? Math.max(0, Math.round(first.t - e.from)) : null };
  if (!first) {
    if (e.to - e.from >= ALERT_SETTLE_S && !readable.some((f) => f.t >= e.from)) return { ...row, status: 'unread' };
    return { ...row, status: readable.some(against) ? 'missing' : 'cannot be told apart' };
  }
  if (first.t > begin + ALERT_LATE_S || (e.reach !== undefined && e.reach - begin >= ALERT_SETTLE_S && first.t >= e.reach)) return { ...row, status: 'late' };
  // Away in two pictures in a row, before the last second: the alert did not stay
  const after = readable.filter((f) => own(f.t) && f.t > first.t && f.t <= e.to - 1);
  const out = after.some((f, i) => i > 0 && against(f) && against(after[i - 1]));
  return { ...row, status: out ? 'went out early' : 'right' };
}

/** Stretches of the drive with more than 8 s between two pictures that could be read. */
function gaps(frames, start, end) {
  const times = [start, ...frames.filter((f) => f.limit !== null && f.t > start && f.t < end).map((f) => f.t), end];
  return times.slice(1).map((t, i) => ({ from: times[i], to: t })).filter((g) => g.to - g.from > GAP_S)
    .map((g) => ({ from: Math.round(g.from), to: Math.round(g.to) }));
}

/** An item nobody watched for a while is not known to be right; a wrong value that was read stays wrong. */
const unseen = (row, blind) => (row.status !== 'wrong' && blind.some((g) => g.from < row.until && g.to > row.at) ? { ...row, status: 'unread' } : row);

/**
 * expected: { limits, cameras, seconds }; frames: { t, limit (km/h, 'dash', null: unread), camera (null: unread) }, in time
 * order.
 */
export function judge(expected, frames, failures = []) {
  const end = expected.seconds ?? expected.limits.at(-1)?.to ?? 0;
  const blind = gaps(frames, expected.limits[0]?.from ?? 0, end - 1);
  const limits = expected.limits.map((e, i) => unseen(judgeLimit(e, i ? shownFor(expected.limits[i - 1].value) : undefined, frames), blind));
  const windows = cameraWindows(expected.cameras);
  const cameras = windows.map((e) => unseen(judgeCamera(e, windows, frames), blind));
  const unexpected = [];
  let last = null;
  for (const f of frames) {
    if (f.camera === true && !windows.some((e) => f.t >= e.from - 3 && f.t <= e.to + 4)) {
      if (last) last.to = Math.round(f.t);
      else unexpected.push((last = { from: Math.round(f.t), to: Math.round(f.t) }));
    } else last = null;
  }
  return {
    limits, cameras, unexpected, failures, gaps: blind, frames: frames.length, unreadable: frames.filter((f) => f.limit === null).map((f) => Math.round(f.t)),
  };
}

export function exitCode(r) {
  const bad = r.failures.length || r.unexpected.length || r.gaps.length || [...r.limits, ...r.cameras].some((row) => !['right', 'cannot be told apart'].includes(row.status));
  return bad ? 1 : 0;
}

export function report(r, title = 'Drive') {
  const lines = [`## ${title}: ${exitCode(r) ? 'FINDINGS' : 'all right'}`, ''];
  for (const f of r.failures) lines.push(`FAIL ${f}`, '');
  for (const g of r.gaps) lines.push(`Unread from ${g.from} s to ${g.to} s: no picture could be read for more than 8 s.`, '');
  lines.push('| item | expected | at s | seen | s after | result |', '|---|---|---|---|---|---|');
  const dash = (v) => (v === null ? '-' : v);
  for (const l of r.limits) lines.push(`| limit | ${l.value} | ${l.at} | ${dash(l.seen)} | ${dash(l.delay)} | ${l.status} |`);
  for (const c of r.cameras) {
    lines.push(`| camera | ${c.type || 'alert'} until ${c.until} s | ${c.at} | ${c.seen ? 'alert' : '-'} | ${dash(c.delay)} | ${c.status} |`);
  }
  for (const u of r.unexpected) lines.push(`| camera | none | ${u.from} | alert until ${u.to} s | - | should not be there |`);
  lines.push('', `Pictures: ${r.frames}; limit unreadable in ${r.unreadable.length}${r.unreadable.length ? ` (at ${r.unreadable.join(', ')} s)` : ''}.`, '');
  return lines.join('\n');
}
