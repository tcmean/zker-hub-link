// Made-up extracts and a copy of the tools tree for the builder's tests. No network: the data.gov.sg files are planted in
// the copy's caches. MAPS_TEST_ROOT=<tree> runs the tests on another copy of the tools.
import test from 'node:test';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { spawnSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';
import { areaKm2 } from './outline.mjs';

export const root = process.env.MAPS_TEST_ROOT || path.resolve(path.dirname(fileURLToPath(import.meta.url)), '../..');

const tmps = [];
export const tmp = () => { const d = fs.mkdtempSync(path.join(os.tmpdir(), 'maps-test-')); tmps.push(d); return d; };
test.after(() => { for (const d of tmps) fs.rmSync(d, { recursive: true, force: true }); });

// A square "Singapore" of about 11 km a side, 124 km2
export const [S, W, N, E] = [1.30, 103.70, 1.40, 103.80];
export const AREA = 123.6;
export const square = (s, w, n, e) => [[[s, w], [s, e]], [[s, e], [n, e]], [[n, e], [n, w]], [[n, w], [s, w]]];
export const control = [];
for (let i = 1; i <= 5; i++) {
    for (const lat of [1.32, 1.38]) control.push([`in ${i} ${lat}`, lat, W + i * 0.016, true]);
    for (const lat of [1.29, 1.41]) control.push([`out ${i} ${lat}`, lat, W + i * 0.016, false]);
}

export const node = (id, lat, lon, tags = '') => `n${id} v1 ${tags ? 'T' + tags + ' ' : ''}x${lon.toFixed(7)} y${lat.toFixed(7)}`;
let nodeId = 1;
export const way = (id, tags, pts) => `w${id} v1 T${tags} N${pts.map(([lat, lon]) => `n${nodeId++}x${lon.toFixed(7)}y${lat.toFixed(7)}`).join(',')}`;
export const relation = (tags, refs) => `r1 v1 Tboundary=administrative,${tags} M${refs.map((r) => `w${r}@outer`).join(',')}`;

/** A border of one way a side, every piece maritime, as in the real Singapore relation. */
export function border(sides) {
    nodeId = 1000000;
    return [...sides.map((pts, i) => way(500 + i, 'boundary=administrative,maritime=yes', pts)),
        ...(sides.length ? [relation('ISO3166-1=SG', sides.map((_, i) => 500 + i))] : [])].join('\n') + '\n';
}

// 40 untagged Singapore streets, one tagged Johor road
const sgRoads = Array.from({ length: 40 }, (_, i) => way(100 + i, 'highway=residential,name=Street%20%' + i,
    [[1.305 + i * 0.002, 103.72], [1.305 + i * 0.002, 103.722]]));
const johor = way(900, 'highway=primary,maxspeed=60', [[1.45, 103.72], [1.45, 103.73]]);
export const sel = [node(1, 1.35, 103.75, 'highway=speed_camera'), ...sgRoads, johor].join('\n') + '\n';

// The data.gov.sg lists, none empty: one fixed camera, one mobile site, one school zone away from every road
export const SPEED_CSV = 'type_of_speed_camera,location_latitude,location_longitude\nFixed,1.36,103.75\n';
export const MOBILE_JSON = JSON.stringify({ features: [{ geometry: { type: 'Point', coordinates: [103.76, 1.37] }, properties: { OBJECTID: 1 } }] });
export const ZONES_JSON = JSON.stringify({ features: [{ geometry: { type: 'Polygon', coordinates: [[[103.79, 1.39], [103.791, 1.39], [103.791, 1.391], [103.79, 1.39]]] }, properties: {} }] });

/** The borders of countries, one way a side each, for the camera rules: { code: [south, west, north, east] }. */
export function countryBorders(boxes) {
    nodeId = 2000000;
    return Object.entries(boxes).map(([code, box], c) => {
        // the real relation of Malaysia holds both of its parts, whichever region's extract it is read from
        const parts = code === 'MY' && (box === MY_BOX || box === EAST_BOX) ? [MY_BOX, EAST_BOX] : [box];
        const sides = parts.flatMap(([s, w, n, e]) => square(s, w, n, e));
        return [...sides.map((pts, i) => way(700 + 10 * c + i, 'boundary=administrative', pts)),
            `r${2 + c} v1 Tboundary=administrative,ISO3166-1=${code} M${sides.map((_, i) => `w${700 + 10 * c + i}@outer`).join(',')}`].join('\n');
    }).join('\n') + '\n';
}
// Malaysia as far as the fixtures go: north of the square Singapore, the landmarks inside; East Malaysia around its camera
export const MY_BOX = [1.40, 99.6, 6.0, 104.0];
export const EAST_BOX = [0.9, 109.5, 7.4, 119.3];
/** The kept outline of that Malaysia (more-regions N18). */
function keptMalaysia() {
    const rings = [MY_BOX, EAST_BOX].map(([s, w, n, e]) => [[s, w], [s, e], [n, e], [n, w], [s, w]]);
    return JSON.stringify({ date: '2026-12-20', areaKm2: rings.reduce((a, r) => a + areaKm2([r]), 0), rings,
        control: [['Kuala Lumpur', 3.15, 101.7, true], ['Kota Kinabalu', 5.98, 116.07, true], ['Hat Yai', 7.0, 100.47, false], ['Batam', 1.1, 104.05, false]] });
}
export const PENINSULAR_CAMERA = node(3, 1.45, 103.75, 'highway=speed_camera');

export function setup({ sides = square(S, W, N, E), kept } = {}) {
    const repo = tmp();
    const put = (rel, text) => {
        fs.mkdirSync(path.dirname(path.join(repo, rel)), { recursive: true });
        fs.writeFileSync(path.join(repo, rel), text);
    };
    for (const dir of ['tools/maps', 'tools/osm-limits', 'tools/speed-cameras']) {
        for (const f of fs.readdirSync(path.join(root, dir))) {
            if (/\.(mjs|sh|json|yml|md)$/.test(f) && !f.endsWith('.test.mjs')) put(`${dir}/${f}`, fs.readFileSync(path.join(root, dir, f)));
        }
    }
    // Singapore's cameras are checked against its outline (N10d), so its landmarks, the first in the file, must lie in the square
    put('tools/maps/regions.json', fs.readFileSync(path.join(repo, 'tools/maps/regions.json'), 'utf8')
        .replace(/"landmarks": \[[^\]]*\]/, '"landmarks": [{ "name": "the middle", "lat": 1.35, "lon": 103.75 }]'));
    put('tools/maps/outlines/sg.json', kept ?? JSON.stringify({ date: '2026-12-20', areaKm2: AREA, control, rings: [[[S, W], [S, E], [N, E], [N, W], [S, W]]] }));
    put('tools/maps/outlines/my.json', keptMalaysia());
    // the other kept outlines as committed: the sync carries them
    for (const f of ['ae.json', 'be.json', 'dk.json', 'nl.json', 'se.json']) {
        if (fs.existsSync(path.join(root, 'tools/maps/outlines', f))) put(`tools/maps/outlines/${f}`, fs.readFileSync(path.join(root, 'tools/maps/outlines', f)));
    }
    for (const id of ['sg', 'my-peninsular', 'my-east']) {
        put(`tools/maps/.cache/osm-${id}/osm-date.txt`, '2026-12-20T00:00:00Z\n');
        // the builder refuses a camera outside its region, so East Malaysia's is in Borneo
        put(`tools/maps/.cache/osm-${id}/sel.opl`, id === 'my-east' ? sel.replace(node(1, 1.35, 103.75, 'highway=speed_camera'), node(1, 4.5, 115, 'highway=speed_camera'))
            : id === 'my-peninsular' ? `${PENINSULAR_CAMERA}\n${sel}` : sel);
        put(`tools/maps/.cache/osm-${id}/countries.opl`, countryBorders({ MY: id === 'my-east' ? EAST_BOX : MY_BOX }));
        put(`tools/maps/.cache/osm-${id}/coast.opl`, '');
        put(`tools/maps/.cache/osm-${id}/boundary.opl`, border(square(S, W, N, E)));
        if (id !== 'my-east') put(`tools/maps/.cache/osm-${id}/sg-outline.opl`, border(sides));
    }
    put('tools/osm-limits/.cache/lta-school-zone.geojson', ZONES_JSON);
    const cam = 'tools/speed-cameras/.cache/';
    put(cam + 'd_983804de2bc016f53e44031d85d1ec8a.csv', SPEED_CSV);
    put(cam + 'd_e411f01a5ac504f88434d7a02388c9ce.geojson', MOBILE_JSON);
    for (const f of ['d_983804de2bc016f53e44031d85d1ec8a.csv', 'd_e411f01a5ac504f88434d7a02388c9ce.geojson']) {
        put(cam + f + '.meta.json', '{"lastUpdatedAt":"2024-06-06T00:00:00+08:00"}');
    }
    const dist = path.join(repo, 'out');
    const build = (args, to = dist) => spawnSync(process.execPath, [path.join(repo, 'tools/maps/build-pack.mjs'), '--out', to, ...args], { encoding: 'utf8' });
    const json = (f, dir = dist) => JSON.parse(fs.readFileSync(path.join(dir, f), 'utf8'));
    const entry = (id, dir = dist) => json('manifest.json', dir).packs.find((p) => p.id === id);
    return { repo, put, dist, build, json, entry };
}
