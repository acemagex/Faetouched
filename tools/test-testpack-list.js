// Tests tools/testpack-list.ps1 on a small fixture pack (B-164): the two kinds of warning still write the lists
// and exit 0, -Strict turns them into errors that write nothing, and a real error writes nothing (the control).
// Run with: node tools/test-testpack-list.js   (Windows: it runs the script with powershell.exe)
'use strict';
const assert = require('assert');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawnSync } = require('child_process');

const SCRIPT = path.join(__dirname, 'testpack-list.ps1');
const START = '<!-- drop-lists:start -->';
const END = '<!-- drop-lists:end -->';
const PLAYBOOK = `# Test pack\n\n${START}\nold lists\n${END}\n`;

let passed = 0;
function test(name, fn) { fn(); passed++; console.log('ok - ' + name); }

function concept(title, tier, section) {
  const front = `---\ntype: Mod\ntitle: ${title}\ndescription: x\ntags: [x]\nmods: {}\nintegrates: []\ntestpack: ${tier}\nstatus: draft\n---\n\n# What it adds\n\nx\n`;
  return front + (section ? `\n# Test pack\n\n\`${tier}\`: x\n` : '');
}
function jar(id, file) { return { name: id, mod_ids: [id], enabled: true, file, required_by: [], bundled_ids: [] }; }

// A fixture pack: concepts by key ({ tier, section }), enabled jars, the script copied into its tools/.
function fixture(concepts, jars) {
  const root = fs.mkdtempSync(path.join(os.tmpdir(), 'testpack-list-'));
  made.push(root);
  for (const d of ['tools', 'knowledge/mods', 'knowledge/playbooks', 'reference']) fs.mkdirSync(path.join(root, d), { recursive: true });
  fs.copyFileSync(SCRIPT, path.join(root, 'tools', 'testpack-list.ps1'));
  for (const [key, c] of Object.entries(concepts)) fs.writeFileSync(path.join(root, 'knowledge/mods', key + '.md'), concept(key.toUpperCase(), c.tier, c.section));
  fs.writeFileSync(path.join(root, 'reference/mod-meta.json'), JSON.stringify(jars));
  fs.writeFileSync(path.join(root, 'knowledge/playbooks/test-pack.md'), PLAYBOOK);
  return root;
}
function run(root, ...flags) {
  const r = spawnSync('powershell.exe', ['-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', path.join(root, 'tools', 'testpack-list.ps1'), ...flags], { encoding: 'utf8' });
  const lines = (r.stdout || '').split(/\r?\n/).filter((l) => l.trim());
  return { code: r.status, lines, last: lines[lines.length - 1] || '', err: r.stderr || '' };
}
const playbookOf = (root) => fs.readFileSync(path.join(root, 'knowledge/playbooks/test-pack.md'), 'utf8');
const made = [];
process.on('exit', () => { for (const d of made) fs.rmSync(d, { recursive: true, force: true }); });

const base = { a: { tier: 'light', section: true }, b: { tier: 'full', section: true } };
const baseJars = [jar('a', 'a-1.0.jar'), jar('b', 'b-1.0.jar')];

test('a clean pack writes the lists, exits 0 and counts no warnings', () => {
  const root = fixture(base, baseJars);
  const r = run(root, '-Write');
  assert.strictEqual(r.code, 0, r.lines.join('\n') + r.err);
  assert.strictEqual(r.last, 'testpack-list: 0 warning(s)');
  assert.ok(playbookOf(root).includes('- [B](/mods/b.md) (full): `b-1.0.jar`'));
  assert.ok(!playbookOf(root).includes('old lists'));
});

const warned = { a: { tier: 'light', section: true }, b: { tier: 'full', section: true }, c: { tier: 'test', section: false } };
const warnedJars = [jar('a', 'a-1.0.jar'), jar('b', 'b-1.0.jar'), jar('c', 'c-1.0.jar'), jar('spike', 'spike-0.1.0.jar')];

test('a missing section and a jar with no concept are warnings: lists written, exit 0, counted last', () => {
  const root = fixture(warned, warnedJars);
  const r = run(root, '-Write');
  assert.strictEqual(r.code, 0, r.lines.join('\n') + r.err);
  assert.strictEqual(r.last, 'testpack-list: 2 warning(s)');
  assert.ok(r.lines.some((l) => l.startsWith('warning: c.md: needs exactly one')));
  assert.ok(r.lines.some((l) => l.startsWith('warning: no concept for enabled jar spike-0.1.0.jar')));
  const text = playbookOf(root);
  assert.ok(text.includes('- [C](/mods/c.md) (test): `c-1.0.jar`'), 'the concept without a section is still listed by its frontmatter tier');
  assert.ok(!text.includes('spike-0.1.0.jar'), 'a jar with no concept is not listed');
});

test('-Strict turns the warnings into errors: nothing written, exit 1', () => {
  const root = fixture(warned, warnedJars);
  const r = run(root, '-Write', '-Strict');
  assert.strictEqual(r.code, 1);
  assert.strictEqual(r.last, 'testpack-list: 2 error(s), 0 warning(s), nothing written');
  assert.strictEqual(playbookOf(root), PLAYBOOK);
});

test('control: a real error (an unknown tier) writes nothing and exits 1, beside a warning', () => {
  const root = fixture(Object.assign({}, warned, { d: { tier: 'huge', section: true } }), warnedJars.concat([jar('d', 'd-1.0.jar')]));
  const r = run(root, '-Write');
  assert.strictEqual(r.code, 1);
  assert.ok(r.lines.some((l) => l.startsWith("error: d.md: testpack 'huge'")));
  assert.ok(r.lines.some((l) => l.startsWith('warning: c.md: needs exactly one')), 'warnings are printed beside errors');
  assert.strictEqual(r.last, 'testpack-list: 1 error(s), 2 warning(s), nothing written');
  assert.strictEqual(playbookOf(root), PLAYBOOK);
});

console.log(`${passed} passed`);
