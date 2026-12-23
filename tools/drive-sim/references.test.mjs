// The committed reference pictures (DECISIONS D13).
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import crypto from 'node:crypto';
import { fileURLToPath } from 'node:url';
import path from 'node:path';
import { loadReferences, readPng, findSign, digits, match } from './pictures.mjs';
import { REFERENCE_VALUES } from './maps.mjs';

const dir = fileURLToPath(new URL('references', import.meta.url));
const sha = (data) => crypto.createHash('sha256').update(data).digest('hex');

test('the reference pictures are the ones checked by eye', () => {
  // A new set is looked at before this line changes
  const listed = fs.readdirSync(dir).sort().map((name) => `${name} ${sha(fs.readFileSync(path.join(dir, name)))}\n`).join('');
  assert.equal(sha(listed), 'f7110b9c17c3f9649fa3c87fcec0c30a985303910e07a4975925ad3e89c8051a');
});

test('every value a map can hold has a picture that is read as itself and as nothing else', () => {
  const refs = loadReferences(dir);
  for (const value of [...REFERENCE_VALUES, 'dash']) {
    const frame = readPng(fs.readFileSync(path.join(dir, `sign-${value}.png`)));
    const mask = digits(frame, findSign(frame));
    assert.equal(match(mask, refs.values), value);
    const others = Object.fromEntries(Object.entries(refs.values).filter(([v]) => v !== String(value)));
    assert.equal(match(mask, others), null, `${value} looks like another`);
  }
});
