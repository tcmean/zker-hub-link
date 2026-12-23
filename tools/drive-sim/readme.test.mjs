// What the README must tell (DECISIONS D18).
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';

test('the README says what routes leave out', () => {
  const part = fs.readFileSync(new URL('README.md', import.meta.url), 'utf8').split('## What routes leave out')[1] ?? '';
  for (const word of [/split/, /without a limit/, /HUD/, /[Ss]ound/, /car signals/]) assert.match(part, word);
});
