// Unit tests for tools/parts.js, and for the mutant tools taking --part. Run with: node tools/test-parts.js
'use strict';

const assert = require('assert');
const path = require('path');
const { spawnSync } = require('child_process');
const { parsePart, ofPart, beginSo } = require('./parts.js');

const list = Array.from({ length: 23 }, (_, i) => i);
for (const of of [1, 2, 7, 23]) {
  const parts = Array.from({ length: of }, (_, i) => ofPart(list, `${i + 1}/${of}`));
  assert.deepStrictEqual(parts.flat().sort((a, b) => a - b), list, 'each entry once');
  const sizes = parts.map((p) => p.length);
  assert.ok(Math.max(...sizes) - Math.min(...sizes) <= 1, 'even parts');
}
assert.strictEqual(ofPart(list, undefined), list);
assert.throws(() => ofPart([1, 2], '3/3'), /part 3\/3 of 2 is empty/);
for (const bad of [undefined, '', '0/2', '3/2', '1', '1/2/3', 'a/b', '1/0', ' 1/2', '1/100']) assert.throws(() => parsePart(bad), /--part takes/, String(bad));

const names = ['a cut', 'a cut, twice', 'a hit', 'one more'];
assert.strictEqual(beginSo(names, undefined), names);
assert.deepStrictEqual(beginSo(names, 'a c'), ['a cut', 'a cut, twice']);
assert.deepStrictEqual(beginSo(names, 'a h,o'), ['a hit', 'one more'], 'either beginning');
assert.deepStrictEqual(beginSo(names, 'a cut, t'), ['a cut, twice'], 'a comma of the name itself');
assert.deepStrictEqual(beginSo(names, 'a,a c'), names.slice(0, 3), 'each name once');
assert.deepStrictEqual(beginSo(names, 'x'), []);
for (const bad of ['a h,x', 'a h,', ',']) assert.throws(() => beginSo(names, bad), /no name begins with/, bad);

// Each mutant tool reads --part before it builds anything.
for (const mod of ['cantrip', 'knack', 'stint', 'trellis']) {
  const r = spawnSync(process.execPath, [path.join(__dirname, `${mod}-mutants.js`), '--part', '9/2'], { encoding: 'utf8', timeout: 60000 });
  assert.notStrictEqual(r.status, 0, mod);
  assert.match(r.stderr, /--part takes <number>\/<how many>/, mod);
}
console.log('parts: every test passed');
