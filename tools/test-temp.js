// Tests tools/temp.js, and that nothing else uses the system's folder for temporary files. Run with: node tools/test-temp.js
'use strict';
const assert = require('assert');
const fs = require('fs');
const path = require('path');
const { spawnSync } = require('child_process');
const { placeIn, tempRoot, tempDir, tempDirTillExit } = require('./temp.js');
const { listRepoFiles } = require('./check-knowledge-v2.js');

const ROOT = path.join(__dirname, '..');
let passed = 0;
const test = (name, fn) => { try { fn(); passed++; } catch (e) { console.error(`FAIL ${name}: ${e.message}`); process.exitCode = 1; } };
const git = (cwd, env, ...args) => spawnSync('git', args, { cwd, env, encoding: 'utf8' });
const own = tempDirTillExit('temp-test-');

test('the folder is the one beside the tools, whatever the current folder and the system say', () => {
  assert.strictEqual(tempRoot(), path.join(fs.realpathSync.native(ROOT), 'local', 'temp'));
  const copy = path.join(own, 'a copy', 'tools');
  fs.mkdirSync(copy, { recursive: true });
  fs.copyFileSync(path.join(__dirname, 'temp.js'), path.join(copy, 'temp.js'));
  const r = spawnSync(process.execPath, ['-p', `require(${JSON.stringify(path.join(copy, 'temp.js'))}).tempDir('x-')`], { cwd: own, encoding: 'utf8', env: { ...process.env, TEMP: own, TMP: own, TMPDIR: own } });
  assert.strictEqual(path.dirname(r.stdout.trim()), path.join(own, 'a copy', 'local', 'temp'), r.stderr);
  assert.ok(fs.statSync(r.stdout.trim()).isDirectory());
});

test('each call gives a new folder, in the checkout that is named too', () => {
  const [a, b] = [tempDir('n-', own), tempDir('n-', own)];
  assert.notStrictEqual(a, b);
  assert.strictEqual(path.dirname(a), placeIn(own));
});

test('tempDirTillExit removes its folder when the process ends, after an error too', () => {
  for (const end of ['', 'process.exit(3)', 'throw new Error("x")']) {
    const r = spawnSync(process.execPath, ['-e', `const d = require(${JSON.stringify(path.join(__dirname, 'temp.js'))}).tempDirTillExit('gone-'); require('fs').writeFileSync(d + '/f', 'x'); console.log(d); ${end}`], { encoding: 'utf8' });
    const dir = r.stdout.trim();
    assert.ok(path.basename(dir).startsWith('gone-'), r.stderr);
    assert.ok(!fs.existsSync(dir), `${end || 'a plain end'}: ${dir}`);
  }
});

test('git finds no repository in there but one made there, and finds this one from outside', () => {
  const dir = path.join(own, 'plain', 'deep');
  fs.mkdirSync(dir, { recursive: true });
  assert.notStrictEqual(git(dir, process.env, 'rev-parse', '--show-toplevel').status, 0);
  // the control: without the helper's word to git the same folder counts as part of this repository
  const { GIT_CEILING_DIRECTORIES: up, ...bare } = process.env;
  assert.ok(up.includes('local/temp'));
  assert.strictEqual(git(dir, bare, 'rev-parse', '--show-toplevel').status, 0);
  assert.strictEqual(git(path.join(own, 'plain'), process.env, 'init', '-q').status, 0);
  assert.strictEqual(git(dir, process.env, 'rev-parse', '--show-prefix').stdout.trim(), 'deep/');
  assert.strictEqual(git(__dirname, process.env, 'rev-parse', '--show-prefix').stdout.trim(), 'tools/');
});

test('git ignores the folder, and the walk over the whole repository passes it over', () => {
  assert.strictEqual(git(ROOT, process.env, 'check-ignore', '-q', 'local/temp/x').status, 0);
  const tree = path.join(own, 'tree');
  for (const f of ['local/temp/a.md', 'minecraft/local/b.md', 'c.md']) { fs.mkdirSync(path.dirname(path.join(tree, f)), { recursive: true }); fs.writeFileSync(path.join(tree, f), ''); }
  assert.deepStrictEqual(listRepoFiles(tree).sort(), ['c.md', 'minecraft/local/b.md']);
});

// Every line that still asks for the system's folder, and why it must. A new one belongs in local/temp instead.
const STAY = {
  'tools/histogram.js': [2, 'starts Claude and its own long run outside every project, so that no project\'s rules load and no worktree is held open'],
  'tools/temp.js': [1, 'tempOutside, for a scratch folder that tools/headless-test.js would refuse inside the pack'],
  'tools/mods-guard.js': [1, 'a session that changes to another checkout must find its marker again'],
  'tools/merge-train.js': [1, 'recognises the folder of a train from before 2026-12-30'],
  'tools/test-merge-train.js': [1, 'plants such a folder'],
  'tools/suite.js': [1, 'refuses a copy straight in the system\'s folder too'],
  'tools/test-command-checks.js': [2, 'made-up command lines'],
};
test('nothing else uses the system\'s folder', () => {
  const asks = /\btmpdir\(\)|GetTemp(?:Path|FileName)|New-TemporaryFile|\$env:TE?MP\b|\$\{TMPDIR|\bmktemp\b|\btempfile\.|\benv\.(?:TE?MP|TMPDIR)\b/;
  for (const line of ['os.tmpdir()', '[IO.Path]::GetTempPath()', 'T="${TMPDIR:-/tmp}"', 'process.env.TEMP']) assert.match(line, asks);
  const files = git(ROOT, process.env, 'ls-files', '-z', '--cached', '--others', '--exclude-standard', '--', 'tools', 'prototypes', 'visualizer', '.githooks').stdout.split('\0').filter((f) => /\.(?:[cm]?[jt]sx?|ps1|sh|py)$|^\.githooks\//.test(f));
  assert.ok(files.length > 300, `${files.length} files`);
  const found = {};
  for (const f of files) {
    if (f === 'tools/test-temp.js' || !fs.existsSync(path.join(ROOT, f))) continue;
    const n = fs.readFileSync(path.join(ROOT, f), 'utf8').split('\n').filter((l) => asks.test(l)).length;
    if (n) found[f] = n;
  }
  assert.deepStrictEqual(found, Object.fromEntries(Object.keys(found).sort().map((f) => [f, (STAY[f] || [0])[0]])), 'use tools/temp.js');
  assert.deepStrictEqual(Object.keys(STAY).filter((f) => !found[f]), [], 'no longer there: take it off the list');
});

process.on('exit', () => console.log(`test-temp: ${passed} passed`));
