// Tests tools/testpack-list.ps1 on fixture packs (both canonical reference/testpack-tiers.json and legacy fallback).
// Run with: node tools/test-testpack-list.js   (Windows: invokes powershell.exe)
'use strict';
const assert = require('assert');
const fs = require('fs');
const { tempDir } = require('./temp.js');
const path = require('path');
const { spawnSync } = require('child_process');

const SCRIPT = path.join(__dirname, 'testpack-list.ps1');
const START = '<!-- drop-lists:start -->';
const END = '<!-- drop-lists:end -->';
const PLAYBOOK = `# Test pack\n\n${START}\nold lists\n${END}\n`;

let passed = 0;
function test(name, fn) { fn(); passed++; console.log('ok - ' + name); }

function jar(id, file) { return { name: id, mod_ids: [id], enabled: true, file, required_by: [], bundled_ids: [] }; }

function jsonFixture(modsObj, jars, curatedDocs = {}) {
  const root = tempDir('testpack-list-');
  made.push(root);
  for (const d of ['tools', 'knowledge/technical/mods/core-and-tooling', 'knowledge/generated', 'reference']) {
    fs.mkdirSync(path.join(root, d), { recursive: true });
  }
  fs.copyFileSync(SCRIPT, path.join(root, 'tools', 'testpack-list.ps1'));
  for (const [key, content] of Object.entries(curatedDocs)) {
    fs.writeFileSync(path.join(root, 'knowledge/technical/mods/core-and-tooling', key + '.md'), content);
  }
  fs.writeFileSync(path.join(root, 'reference/testpack-tiers.json'), JSON.stringify({ schemaVersion: 1, mods: modsObj }, null, 2));
  fs.writeFileSync(path.join(root, 'reference/mod-meta.json'), JSON.stringify(jars));
  fs.writeFileSync(path.join(root, 'knowledge/generated/testpack-drop-lists.md'), PLAYBOOK);
  return root;
}

function run(root, ...flags) {
  const r = spawnSync('powershell.exe', ['-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', path.join(root, 'tools', 'testpack-list.ps1'), ...flags], { encoding: 'utf8' });
  const lines = (r.stdout || '').split(/\r?\n/).filter((l) => l.trim());
  return { code: r.status, lines, last: lines[lines.length - 1] || '', err: r.stderr || '' };
}
const playbookOf = (root) => fs.readFileSync(path.join(root, 'knowledge/generated/testpack-drop-lists.md'), 'utf8');
const made = [];
process.on('exit', () => { for (const d of made) fs.rmSync(d, { recursive: true, force: true }); });

const baseMods = {
  a: { title: 'A', tier: 'light', integrates: [] },
  b: { title: 'B', tier: 'full', integrates: [] },
};
const baseJars = [jar('a', 'a-1.0.jar'), jar('b', 'b-1.0.jar')];

test('a clean pack writes the lists from testpack-tiers.json, links curated v2 mods, and counts 0 warnings', () => {
  const root = jsonFixture(baseMods, baseJars, { b: '# B\n' });
  const r = run(root, '-Write');
  assert.strictEqual(r.code, 0, r.lines.join('\n') + r.err);
  assert.strictEqual(r.last, 'testpack-list: 0 warning(s)');
  assert.ok(playbookOf(root).includes('- [B](/technical/mods/core-and-tooling/b.md) (full): `b-1.0.jar`'));
  assert.ok(!playbookOf(root).includes('old lists'));
});

const warnedMods = {
  a: { title: 'A', tier: 'light', integrates: [] },
  b: { title: 'B', tier: 'full', integrates: [] },
  c: { title: 'C', tier: 'test', integrates: [] },
};
const warnedJars = [jar('a', 'a-1.0.jar'), jar('b', 'b-1.0.jar'), jar('c', 'c-1.0.jar'), jar('spike', 'spike-0.1.0.jar')];

test('an enabled jar missing from testpack-tiers.json warns, writes lists, and exits 0', () => {
  const root = jsonFixture(warnedMods, warnedJars);
  const r = run(root, '-Write');
  assert.strictEqual(r.code, 0, r.lines.join('\n') + r.err);
  assert.strictEqual(r.last, 'testpack-list: 1 warning(s)');
  assert.ok(r.lines.some((l) => l.startsWith('warning: no tier entry for enabled jar spike-0.1.0.jar')));
  const text = playbookOf(root);
  assert.ok(text.includes('- [C](/generated/mod-catalog.md) (test): `c-1.0.jar`'));
  assert.ok(!text.includes('spike-0.1.0.jar'));
});

test('-Strict turns warnings into errors: nothing written, exit 1', () => {
  const root = jsonFixture(warnedMods, warnedJars);
  const r = run(root, '-Write', '-Strict');
  assert.strictEqual(r.code, 1);
  assert.strictEqual(r.last, 'testpack-list: 1 error(s), 0 warning(s), nothing written');
  assert.strictEqual(playbookOf(root), PLAYBOOK);
});

test('control: an unknown tier writes nothing and exits 1 beside a warning', () => {
  const badMods = Object.assign({}, warnedMods, { d: { title: 'D', tier: 'huge', integrates: [] } });
  const root = jsonFixture(badMods, warnedJars.concat([jar('d', 'd-1.0.jar')]));
  const r = run(root, '-Write');
  assert.strictEqual(r.code, 1);
  assert.ok(r.lines.some((l) => l.startsWith("error: d: tier 'huge'")));
  assert.strictEqual(r.last, 'testpack-list: 1 error(s), 1 warning(s), nothing written');
  assert.strictEqual(playbookOf(root), PLAYBOOK);
});

test('-Fix lowers a mod to the tier of the one that requires it, and the lists follow', () => {
  const mods = { a: baseMods.a, b: { ...baseMods.b, reason: '`full`: a library.' } };
  const root = jsonFixture(mods, [jar('a', 'a-1.0.jar'), { ...jar('b', 'b-1.0.jar'), required_by: ['a'] }]);
  assert.strictEqual(run(root, '-Write').code, 1, 'refused until it is mended');
  const r = run(root, '-Fix');
  assert.strictEqual(r.code, 0, r.lines.join('\n') + r.err);
  assert.ok(r.lines.includes('fixed: b full -> light (required by a)'));
  const tiers = JSON.parse(fs.readFileSync(path.join(root, 'reference/testpack-tiers.json'), 'utf8'));
  assert.deepStrictEqual([Object.keys(tiers), tiers.mods.a.tier, tiers.mods.b.tier], [['schemaVersion', 'mods'], 'light', 'light']);
  assert.strictEqual(run(root, '-Write').code, 0);
  assert.ok(playbookOf(root).includes('light 2, test 0, full 0'), 'the lists say how many each tier holds');
});

console.log(`${passed} passed`);
