// Tests tools/export-files.js on a synthetic export folder: a namespace file left behind by a removed
// mod is skipped once meta.json no longer lists it; an export without a namespace list reads everything.
// Run with: node tools/test-export-files.js
'use strict';
const assert = require('assert');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { exportFiles } = require('./export-files');

const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'export-files-test-'));
let n = 0;
function test(name, fn) { fn(); n++; console.log('ok ' + n + ' - ' + name); }
const write = (rel, data) => { fs.mkdirSync(path.dirname(path.join(dir, rel)), { recursive: true }); fs.writeFileSync(path.join(dir, rel), JSON.stringify(data)); };

write('recipes/minecraft.json', { 'minecraft:stick': { type: 'minecraft:crafting_shaped' } });
write('recipes/create.json', {});
write('recipes/feywild.json', { 'feywild:old': {} });
write('recipes/notes.txt', 'not json');
write('loot/minecraft.json', {});
write('loot/feywild.json', {});
write('meta.json', { exported_at: '2026-11-23T19:02:27Z', format: 1, sections: { recipes: { count: 1, namespaces: ['create', 'minecraft'] }, loot: { count: 0 } } });

test('skips a namespace meta.json no longer lists, and non-JSON files', () => {
  const r = exportFiles(dir, 'recipes');
  assert.deepStrictEqual(r.files.map((f) => path.basename(f)), ['create.json', 'minecraft.json']);
  assert.deepStrictEqual(r.stale, ['feywild']);
});

test('a section with no namespace list reads every file (older exports)', () => {
  const r = exportFiles(dir, 'loot');
  assert.deepStrictEqual(r.files.map((f) => path.basename(f)), ['feywild.json', 'minecraft.json']);
  assert.deepStrictEqual(r.stale, []);
});

test('a missing section folder gives no files', () => {
  assert.deepStrictEqual(exportFiles(dir, 'biomes').files, []);
});

test('no meta.json reads every file', () => {
  fs.unlinkSync(path.join(dir, 'meta.json'));
  assert.strictEqual(exportFiles(dir, 'recipes').files.length, 3);
});

fs.rmSync(dir, { recursive: true, force: true });
console.log('all ' + n + ' tests passed');
