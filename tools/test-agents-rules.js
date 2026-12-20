#!/usr/bin/env node
// Tests for tools/agents-rules.js on throwaway fixture repos in the OS temp
// folder: node tools/test-agents-rules.js
'use strict';
const assert = require('assert');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { run, build } = require('./agents-rules.js');

let failures = 0;
function test(name, fn) {
  try { fn(); console.log(`ok   ${name}`); }
  catch (err) { failures++; console.log(`FAIL ${name}: ${err.message}`); }
}

const made = [];
function fixture(rules, { lessons = '---\ntype: Lessons\n---\n\n# Lessons\n\n- one\n' } = {}) {
  const root = fs.mkdtempSync(path.join(os.tmpdir(), 'agents-rules-'));
  made.push(root);
  fs.mkdirSync(path.join(root, 'knowledge'));
  fs.mkdirSync(path.join(root, '.claude', 'rules'), { recursive: true });
  fs.writeFileSync(path.join(root, 'knowledge', 'lessons.md'), lessons);
  for (const [name, text] of Object.entries(rules)) {
    const file = path.join(root, '.claude', 'rules', name);
    fs.mkdirSync(path.dirname(file), { recursive: true });
    fs.writeFileSync(file, text);
  }
  return root;
}
const twinText = (root, name) => fs.readFileSync(path.join(root, '.agents', 'rules', name), 'utf8');
const kube = '---\npaths:\n  - "minecraft/kubejs/**"\n  - "prototypes/**/kubejs/**"\n---\n\n# KubeJS lessons\n\n- a\n';

test('writes then checks clean', () => {
  const root = fixture({ 'kubejs.md': kube });
  assert.ok(run(root, false).ok);
  const r = run(root, true);
  assert.ok(r.ok, r.lines.join('; '));
  const t = twinText(root, 'kubejs.md');
  assert.match(t, /^trigger: model_decision$/m);
  assert.match(t, /minecraft\/kubejs\/\*\*, prototypes\/\*\*\/kubejs\/\*\*/);
  assert.match(t, /^@\[KubeJS lessons\]\(\.\.\/\.\.\/\.claude\/rules\/kubejs\.md\)$/m);
  assert.match(twinText(root, 'lessons.md'), /^trigger: always_on$/m);
});

test('the description is valid quoted YAML even with ": " inside', () => {
  const root = fixture({ 'kubejs.md': kube });
  run(root, false);
  const line = twinText(root, 'kubejs.md').split('\n').find((l) => l.startsWith('description: '));
  const value = JSON.parse(line.slice('description: '.length));
  assert.ok(value.includes('matching: '));
});

test('a stale twin and a missing twin fail the check', () => {
  const root = fixture({ 'kubejs.md': kube, 'node.md': '---\npaths:\n  - "tools/**/*.js"\n---\n# Node\n' });
  run(root, false);
  fs.appendFileSync(path.join(root, '.agents', 'rules', 'kubejs.md'), 'x');
  fs.unlinkSync(path.join(root, '.agents', 'rules', 'node.md'));
  const r = run(root, true);
  assert.ok(!r.ok);
  assert.ok(r.lines.some((l) => l.includes('kubejs.md: out of date')));
  assert.ok(r.lines.some((l) => l.includes('node.md: missing')));
});

test('an orphaned twin fails; the hand-written rule does not', () => {
  const root = fixture({ 'kubejs.md': kube });
  run(root, false);
  fs.writeFileSync(path.join(root, '.agents', 'rules', 'zz.md'), 'x');
  fs.writeFileSync(path.join(root, '.agents', 'rules', 'antigravity.md'), 'hand');
  const r = run(root, true);
  assert.ok(!r.ok);
  assert.ok(r.lines.some((l) => l.includes('zz.md: no source')));
  assert.ok(!r.lines.some((l) => l.includes('antigravity.md')));
});

test('a changed paths list makes the twin stale', () => {
  const root = fixture({ 'kubejs.md': kube });
  run(root, false);
  fs.writeFileSync(path.join(root, '.claude', 'rules', 'kubejs.md'), kube.replace('  - "prototypes/**/kubejs/**"\n', ''));
  assert.ok(!run(root, true).ok);
});

test('a blank line inside paths keeps the later globs', () => {
  const root = fixture({ 'kubejs.md': kube.replace('  - "prototypes', '\n  - "prototypes') });
  run(root, false);
  assert.match(twinText(root, 'kubejs.md'), /prototypes\/\*\*\/kubejs\/\*\*/);
});

test('a BOM and CRLF in a source still parse, and CRLF twins check clean', () => {
  const root = fixture({ 'kubejs.md': String.fromCharCode(0xfeff) + kube.split('\n').join('\r\n') });
  run(root, false);
  // Without BOM stripping the frontmatter isn't found and the twin turns always-on.
  assert.match(twinText(root, 'kubejs.md'), /^trigger: model_decision$/m);
  assert.match(twinText(root, 'kubejs.md'), /prototypes\/\*\*\/kubejs\/\*\*/);
  const file = path.join(root, '.agents', 'rules', 'kubejs.md');
  fs.writeFileSync(file, fs.readFileSync(file, 'utf8').replace(/\n/g, '\r\n'));
  const r = run(root, true);
  assert.ok(r.ok, r.lines.join('; '));
});

test('a rules file without paths gets an always_on twin', () => {
  const root = fixture({ 'general.md': '# General lessons\n\n- b\n' });
  run(root, false);
  assert.match(twinText(root, 'general.md'), /^trigger: always_on$/m);
});

test('a subfolder in .claude/rules is an error, not silently skipped', () => {
  const root = fixture({ 'sub/inner.md': kube });
  assert.throws(() => run(root, true), /subfolders/);
});

test('an always-on source near 24,000 bytes warns', () => {
  const big = '---\ntype: Lessons\n---\n# Lessons\n' + '- ' + 'x'.repeat(23000) + '\n';
  const root = fixture({}, { lessons: big });
  const { warnings } = build(root);
  assert.ok(warnings.some((w) => w.startsWith('warning: knowledge/lessons.md')));
});

test('the check writes nothing', () => {
  const root = fixture({ 'kubejs.md': kube });
  run(root, true);
  assert.ok(!fs.existsSync(path.join(root, '.agents')));
});

test('an inline paths value is an error, not an always-on twin', () => {
  for (const inline of ['paths: ["minecraft/kubejs/**"]', 'paths: minecraft/kubejs/**']) {
    const root = fixture({ 'kubejs.md': `---\n${inline}\n---\n# KubeJS\n` });
    assert.throws(() => run(root, true), /block list/);
  }
});

test('a comment line inside paths keeps the later globs', () => {
  const root = fixture({ 'r.md': '---\npaths:\n  - "a/**"\n  # note\n  - "b/**"\n---\n# R\n' });
  run(root, false);
  assert.match(twinText(root, 'r.md'), /a\/\*\*, b\/\*\*/);
});

test('a trailing comment on a list item stays out of the glob', () => {
  const root = fixture({ 'r.md': '---\npaths:\n  - a/**  # note\n  - "b/**" # quoted\n---\n# R\n' });
  run(root, false);
  assert.match(twinText(root, 'r.md'), /matching: a\/\*\*, b\/\*\* \(/);
});

test('a .claude/rules file with a reserved twin name is an error', () => {
  const root = fixture({ 'command-checks.md': kube });
  assert.throws(() => run(root, true), /name is taken/);
});

test('command checks become an always-on twin that goes stale with the JSON', () => {
  const root = fixture({ 'kubejs.md': kube });
  const json = path.join(root, '.claude', 'knowledge.json');
  fs.writeFileSync(json, JSON.stringify({ commandChecks: [{ id: 'python', action: 'block', pattern: 'x', message: 'No Python here.' }] }));
  run(root, false);
  const t = twinText(root, 'command-checks.md');
  assert.match(t, /^trigger: always_on$/m);
  assert.match(t, /^- \*\*python\*\* \(block\): No Python here\.$/m);
  fs.writeFileSync(json, JSON.stringify({ commandChecks: [{ id: 'python', action: 'block', pattern: 'x', message: 'Changed.' }] }));
  const r = run(root, true);
  assert.ok(r.lines.some((l) => l.includes('command-checks.md: out of date')));
});

for (const dir of made) fs.rmSync(dir, { recursive: true, force: true });
if (failures) { console.log(`${failures} test(s) failed`); process.exit(1); }
console.log('all agents-rules tests passed');
