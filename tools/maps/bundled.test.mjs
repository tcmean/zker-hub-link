// The bundled data agrees with itself: bundled_maps.json adds up to the records of limits.bin and the cameras of sg_cameras.bin.
// Run: node --test tools/maps/bundled.test.mjs
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { countByCountry } from './compare.mjs';
import { decode } from '../speed-cameras/cameras.mjs';

const raw = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '../../app/res/raw');

test('bundled_maps.json adds up to the bundled files', () => {
    const { schemaVersion, parts } = JSON.parse(fs.readFileSync(path.join(raw, 'bundled_maps.json'), 'utf8'));
    assert.equal(schemaVersion, 1);
    assert.deepEqual(parts.map((p) => [p.id, p.name]), [['sg', 'Singapore'], ['my-peninsular', 'Peninsular Malaysia']]);
    const limits = fs.readFileSync(path.join(raw, 'limits.bin'));
    const roads = countByCountry(limits);
    assert.deepEqual(parts.map((p) => p.roadCount), [roads.sg, roads.my]);
    assert.equal(roads.sg + roads.my, limits.readUInt32LE(16));
    const cameras = decode(fs.readFileSync(path.join(raw, 'sg_cameras.bin')));
    assert.equal(parts[0].cameraCount + parts[1].cameraCount, cameras.records.length);
    for (const p of parts) assert.equal(p.dataDate, limits.readUInt32LE(8));
});
