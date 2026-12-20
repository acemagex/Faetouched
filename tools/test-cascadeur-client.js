#!/usr/bin/env node
'use strict';
// Tests what tools/cascadeur.js and tools/cascadeur-sheet.js do without Cascadeur: node tools/test-cascadeur-client.js
// (that a call reaches it can only be seen with it running: node tools/cascadeur.js scene '{"action":"list"}')
const assert = require('assert');
const { scriptCode, solved } = require('./cascadeur.js');
const { framesOf, join } = require('./cascadeur-sheet.js');

let passed = 0;
function test(name, fn) {
  try { fn(); passed++; console.log(`  PASS: ${name}`); } catch (e) { console.error(`  FAIL: ${name}\n${e.stack}`); process.exitCode = 1; }
}

test('frames are read from a list, ranges and steps', () => {
  assert.deepStrictEqual(framesOf('3,10-12,20-30:5'), [3, 10, 11, 12, 20, 25, 30]);
  assert.ok(framesOf('3,x').some((f) => !(f >= 0)), 'a word is no frame'); // the tool refuses these
});

test('pictures are laid in rows, in reading order', () => {
  const one = (v) => ({ w: 2, h: 1, px: Buffer.from([v, v, v, 255, v, v, v, 255]) });
  const sheet = join([one(1), one(2), one(3)], 2); // a gap of 4 between them
  assert.deepStrictEqual([sheet.w, sheet.h], [8, 6]);
  const at = (x, y) => sheet.px[(y * sheet.w + x) * 4];
  assert.deepStrictEqual([at(0, 0), at(6, 0), at(0, 5), at(6, 5)], [1, 2, 3, 255]);
  assert.throws(() => join([one(1), { w: 1, h: 1, px: Buffer.alloc(4) }], 2), /differ in size/);
});

test('a script is handed its arguments whole, quotes and backslashes too', () => {
  const args = { name: 'a "quoted" \\ name', n: [1, 2] }, code = scriptCode('x.py', args);
  const line = code.split('\n').find((l) => l.startsWith('ARGS = json.loads('));
  // the Python literal is also a JSON string: read it back twice
  assert.deepStrictEqual(JSON.parse(JSON.parse(line.slice('ARGS = json.loads('.length, -1))), args);
  assert.ok(/__file__ = "[^"\\]*\/x\.py"/.test(code));
});

test('physics has finished only once the whole solve has', () => {
  assert.strictEqual(solved('Trajectory smoothness solved\nSecondary motion solved\n'), false);
  assert.strictEqual(solved('Fix collisions solved\nAutophysics core finished\n'), true);
});

console.log(`\n${passed} passed`);
