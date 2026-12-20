// Tests tools/commit-gate.ps1 in a scratch repository (B-061: sessions without the mods).
// Run with: node tools/test-commit-gate.js   (Windows: needs powershell.exe and git)
'use strict';
const assert = require('assert');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawnSync } = require('child_process');

const GATE = path.join(__dirname, 'commit-gate.ps1');
let passed = 0;
const test = (name, fn) => { fn(); passed++; };

const repo = fs.mkdtempSync(path.join(os.tmpdir(), 'commit-gate-test-'));
const git = (...args) => {
  const r = spawnSync('git', args, { cwd: repo, encoding: 'utf8' });
  if (r.status !== 0) throw new Error(`git ${args.join(' ')}: ${r.stderr}`);
  return r.stdout;
};
// Runs the gate with exactly the Claude variables given (the rest of the environment kept).
const gate = (vars) => {
  const env = { ...process.env };
  delete env.CLAUDECODE;
  delete env.CLAUDE_COMMIT_GATE;
  Object.assign(env, vars);
  const r = spawnSync('powershell.exe', ['-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', GATE], { cwd: repo, env, encoding: 'utf8' });
  return { code: r.status, out: (r.stdout || '') + (r.stderr || '') };
};
const stage = (n) => {
  for (let i = 0; i < n; i++) fs.writeFileSync(path.join(repo, `f${i}.txt`), `x${Date.now()}${i}`);
  git('add', '-A');
};

try {
  git('init', '-q');
  git('config', 'user.email', 'test@example.invalid');
  git('config', 'user.name', 'test');
  git('config', 'core.hooksPath', 'no-hooks');
  fs.writeFileSync(path.join(repo, 'seed.txt'), 'seed');
  git('add', '-A');
  git('commit', '-q', '-m', 'seed');

  stage(9);
  test('the author outside Claude Code: never gated', () => {
    assert.strictEqual(gate({}).code, 0);
  });
  test('no routing config and no gate state: meter-only, not gated', () => {
    assert.strictEqual(gate({ CLAUDECODE: '1' }).code, 0);
  });

  fs.mkdirSync(path.join(repo, '.claude'));
  fs.writeFileSync(path.join(repo, '.claude', 'routing.json'), '{}');
  git('add', '-A');
  test('routing config, no gate state, big commit: blocked as mods missing', () => {
    const r = gate({ CLAUDECODE: '1' });
    assert.strictEqual(r.code, 1, r.out);
    assert.match(r.out, /mods did not load/);
    assert.match(r.out, /start_session/);
  });
  test('mods loaded, no review: blocked with the review message', () => {
    const r = gate({ CLAUDECODE: '1', CLAUDE_COMMIT_GATE: '{"files":8,"waiver":false,"reviews":{}}' });
    assert.strictEqual(r.code, 1, r.out);
    assert.match(r.out, /no review is on record/);
  });
  test('mods loaded, waiver: passes', () => {
    assert.strictEqual(gate({ CLAUDECODE: '1', CLAUDE_COMMIT_GATE: '{"files":8,"waiver":true,"reviews":{}}' }).code, 0);
  });

  git('commit', '-q', '-m', 'big');
  stage(2);
  test('routing config, no gate state, small commit: passes', () => {
    assert.strictEqual(gate({ CLAUDECODE: '1' }).code, 0);
  });
} finally {
  fs.rmSync(repo, { recursive: true, force: true });
}

console.log(`test-commit-gate: ${passed} passed`);
