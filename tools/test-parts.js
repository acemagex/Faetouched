// Unit tests for tools/parts.js, and for the mutant tools taking --part. Run with: node tools/test-parts.js
'use strict';

const assert = require('assert');
const fs = require('fs');
const path = require('path');
const { spawnSync } = require('child_process');
const { parsePart, ofPart, beginSo } = require('./parts.js');
const { tempDirTillExit } = require('./temp.js');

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

// A word that a mutant tool doesn't know stops it, and so does --help: Knack's and Trellis's once started the whole set.
// Here nothing can start: whatever would begin a run (a copy of suite/, a program) throws instead.
const block = path.join(tempDirTillExit('parts-'), 'block.js');
fs.writeFileSync(block, `const no = () => { throw new Error('IT STARTED'); };
Object.assign(require('child_process'), { spawn: no, spawnSync: no });
require('fs').cpSync = no;
`);
for (const mod of ['anneal', 'cantrip', 'effluvia', 'handandhearth', 'knack', 'stint', 'trellis']) {
  const run = (...args) => spawnSync(process.execPath, ['--require', block, path.join(__dirname, `${mod}-mutants.js`), ...args], { encoding: 'utf8', timeout: 60000 });
  for (const args of [['--no-such-word'], ['--only'], ['--only', 'no fault begins so']]) {
    const r = run(...args);
    assert.strictEqual(r.status, 2, `${mod} ${args.join(' ')}: ${r.stdout}${r.stderr}`);
    assert.doesNotMatch(r.stdout + r.stderr, /IT STARTED/, `${mod} ${args.join(' ')}`);
  }
  assert.doesNotMatch(run('--help').stderr, /IT STARTED/, `${mod} --help`);
}
console.log('parts: every test passed');
