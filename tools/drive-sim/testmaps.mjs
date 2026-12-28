// Small made-up maps for the tests (not a test file itself).
export const M = 1 / 111195e-6; // micro-degrees per metre
/** A record from points in metres north/east of (1.3, 103.8). */
export function rec(id, limit, points, { oneway = 0, my = false, name = '' } = {}) {
  return { id, limit, oneway, my, name, nodes: points.map(([n, e]) => [Math.round(1300000 + n * M), Math.round(103800000 + e * M)]) };
}
export function cam(north, east, bearing, type = 'fixed') {
  return { lat: (1300000 + north * M) / 1e6, lon: (103800000 + east * M) / 1e6, bearing, type, red: type === 'red-light', id: BigInt(north * 1000 + east) };
}
/** A straight road north with a limit per 800 m: 70, 60, 50, 80, 60. */
export function road(opts) {
  return [70, 60, 50, 80, 60].map((l, i) => rec(i + 1, l, [[i * 800, 0], [i * 800 + 400, 0], [(i + 1) * 800, 0]], opts));
}
export const K = { corridor: 40, corridorHyst: 10, tol: 45, passed: 15, zoneHyst: 30, expresswayKmh: 80, triggerExpressway: 300, triggerOther: 150 };

// Made-up sign pictures: blocks standing for digits, as [left, top, right, bottom] from the sign's centre.
export const SHAPES = {
  seven: [[-30, -22, 0, -14], [-12, -14, -2, 24], [8, -22, 34, 24]],
  five: [[-34, -22, -4, -14], [-34, -14, -24, 4], [-34, 16, -4, 24], [8, -22, 34, 24]],
};

/** A 400 x 300 dark screen with a red ring, a light face, the blocks, and a badge line under it when asked. */
export function signFrame(shape, badge = false, { ring = [212, 35, 41], face = [230, 233, 236], ink = [20, 22, 28] } = {}) {
  const [w, h] = [400, 300];
  const data = Buffer.alloc(w * h * 4, 16);
  const px = (x, y, c) => data.set([...c, 255], (y * w + x) * 4);
  for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
    const d = Math.hypot(x - 200, y - 120);
    if (d <= 82) px(x, y, d > 67 ? ring : face);
  }
  for (const [x0, y0, x1, y1] of shape) for (let y = y0; y < y1; y++) for (let x = x0; x < x1; x++) px(200 + x, 120 + y, ink);
  if (badge) for (let y = 222; y < 225; y++) for (let x = 140; x < 260; x++) px(x, y, [255, 255, 255]);
  return { w, h, data };
}
