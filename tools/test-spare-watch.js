// Tests tools/spare-watch.js (B-075). Run with: node tools/test-spare-watch.js
// Never ends a real process: the decision is tested with fakes, and the end-to-end run watches
// ping.exe in a dry run with its state in a scratch folder.
'use strict';
const assert = require('assert');
const fs = require('fs');
const { tempDir } = require('./temp.js');
const path = require('path');
const { spawn, spawnSync } = require('child_process');

const tmp = tempDir('spare-watch-test-');
process.env.FAETOUCHED_MODS_GUARD_DIR = tmp;
// The block tests work on a fake Claude-Data folder, and any watcher a test starts by mistake
// watches ping.exe, never claude.exe.
const dataDir = path.join(tmp, 'Claude-Data');
process.env.FAETOUCHED_CLAUDE_DATA_DIR = dataDir;
process.env.FAETOUCHED_SPARE_WATCH_IMAGE = 'PING.EXE';
const w = require('./spare-watch.js');

let passed = 0;
const test = (name, fn) => { try { fn(); passed++; } catch (e) { e.message = name + ': ' + e.message; throw e; } };

const BS = String.fromCharCode(92);
const CLI = ['C:', 'Users', 'Ace', 'AppData', 'Local', 'Claude-Data', 'claude_abc', 'claude-code', '2.1.331', 'x', 'claude.exe'].join(BS);
const NOW = Date.parse('2026-11-27T22:00:00Z');
const at = (msAgo) => new Date(NOW - msAgo).toISOString();
const spare = (msAgo) => ({ exe: CLI, cmd: CLI + ' --verbose --await-claim --model=x', created: at(msAgo) });

test('a spare created a second ago is ended', () => {
  assert.strictEqual(w.shouldEnd(spare(1100), NOW).end, true);
});
test('an older --await-claim process is left alone (it may be claimed)', () => {
  const d = w.shouldEnd(spare(w.MAX_AGE_MS + 1), NOW);
  assert.strictEqual(d.end, false);
  assert.match(d.why, /too old/);
});
test('a resumed or direct CLI is left alone', () => {
  assert.strictEqual(w.shouldEnd({ ...spare(500), cmd: CLI + ' --resume=abc' }, NOW).end, false);
});
test('another claude.exe (not the desktop app\'s CLI) is left alone', () => {
  assert.strictEqual(w.shouldEnd({ ...spare(500), exe: ['C:', 'Users', 'Ace', '.local', 'bin', 'claude.exe'].join(BS) }, NOW).end, false);
  assert.strictEqual(w.shouldEnd({ ...spare(500), exe: null }, NOW).end, false);
});
test('an unknown creation time is left alone', () => {
  assert.strictEqual(w.shouldEnd({ ...spare(500), created: 'garbage' }, NOW).end, false);
  assert.strictEqual(w.shouldEnd(null, NOW).end, false);
});
test('the listener script names the image and its owner', () => {
  const s = w.listenerScript('claude.exe', 4242);
  assert.match(s, /TargetInstance\.Name = 'claude\.exe'/);
  assert.match(s, /Get-Process -Id 4242/);
});
test('the hidden launcher quotes paths with spaces', () => {
  const t = w.launcherText('C:/Program Files/nodejs/node.exe', 'C:/a b/tools/spare-watch.js');
  assert.strictEqual(t, 'CreateObject("WScript.Shell").Run """C:/Program Files/nodejs/node.exe"" ""C:/a b/tools/spare-watch.js""", 0, False\r\n');
});
test('the hook trusts a lock only with a live pid and a fresh heartbeat', () => {
  const now = 1e12;
  assert.strictEqual(w.lockLooksLive({ pid: 5, alive: true, mtimeMs: now - 1000, now }), true);
  assert.strictEqual(w.lockLooksLive({ pid: 5, alive: true, mtimeMs: now - w.STALE_MS - 1, now }), false, 'stale: pid reused after a reboot');
  assert.strictEqual(w.lockLooksLive({ pid: 5, alive: false, mtimeMs: now, now }), false);
  assert.strictEqual(w.lockLooksLive({ pid: 0, alive: true, mtimeMs: now, now }), false);
});
test('a worktree copy of the script maps to the main checkout\'s', () => {
  const root = path.join(tmp, 'repo');
  fs.mkdirSync(path.join(root, 'tools'), { recursive: true });
  fs.writeFileSync(path.join(root, 'tools', 'spare-watch.js'), '');
  const wt = path.join(root, '.tasks', 'B-999', 'tools', 'spare-watch.js');
  assert.strictEqual(w.mainScript(wt), path.join(root, 'tools', 'spare-watch.js'));
  const oldWt = path.join(root, '.claude', 'worktrees', 'B-998', 'tools', 'spare-watch.js');
  assert.strictEqual(w.mainScript(oldWt), path.join(root, 'tools', 'spare-watch.js'), 'a task folder at the old place (before B-103)');
  const appWt = path.join(root, '.claude', 'worktrees', 'B-997', 'sub', 'tools', 'spare-watch.js');
  assert.strictEqual(w.mainScript(appWt), appWt, 'deeper paths are not task folders');
  assert.strictEqual(w.mainScript(path.join(root, 'tools', 'spare-watch.js')), path.join(root, 'tools', 'spare-watch.js'));
  const lone = path.join(tmp, 'other', '.claude', 'worktrees', 'B-1', 'tools', 'spare-watch.js');
  assert.strictEqual(w.mainScript(lone), lone, 'no main copy: keep the given path');
});
test('ensureRunning starts nothing while the lock names a live process', () => {
  fs.writeFileSync(path.join(tmp, 'spare-watch.lock'), String(process.pid));
  assert.strictEqual(w.ensureRunning(), false);
  fs.unlinkSync(path.join(tmp, 'spare-watch.lock'));
});

// The spare block (B-077), on a fake Claude-Data folder. Nothing here recycles: the folders
// the block would replace are either missing or not empty.
const profile = (name) => { fs.mkdirSync(path.join(dataDir, name, 'claude-code-sessions'), { recursive: true }); return path.join(dataDir, name, 'claude-code-spare'); };
test('no app profile: nothing counts as blocked', () => {
  assert.deepStrictEqual(w.sparePaths(), []);
  assert.strictEqual(w.sparesBlocked(), false);
});
test('a folder that holds files is never replaced', () => {
  const p = profile('claude_one');
  fs.mkdirSync(p);
  fs.writeFileSync(path.join(p, 'in-use'), '');
  w.blockSpares();
  assert.strictEqual(process.exitCode, 1);
  process.exitCode = 0;
  assert.strictEqual(w.blockState(p), 'folder');
  assert.strictEqual(w.sparesBlocked(), false);
  fs.rmSync(p, { recursive: true });
});
test('blocking leaves an empty read-only file where the folder goes', () => {
  const p = path.join(dataDir, 'claude_one', 'claude-code-spare');
  assert.strictEqual(w.blockState(p), 'missing');
  w.blockSpares();
  assert.strictEqual(w.blockState(p), 'blocked');
  assert.strictEqual(fs.statSync(p).size, 0);
  assert.throws(() => fs.writeFileSync(p, 'x'), /EPERM|EACCES/);
  assert.strictEqual(w.sparesBlocked(), true);
  w.blockSpares(); // again: already blocked, no error
  assert.notStrictEqual(process.exitCode, 1);
});
test('a folder that isn\'t a profile is ignored', () => {
  fs.mkdirSync(path.join(dataDir, 'not-a-profile'));
  assert.strictEqual(w.sparePaths().length, 1);
});
test('ensureRunning starts no watcher while the spares are blocked', () => {
  assert.strictEqual(w.ensureRunning(), false);
});
test('one unblocked profile is enough to bring the watcher back', () => {
  profile('claude_two');
  assert.strictEqual(w.sparesBlocked(), false);
});
// Let the temp folder be cleaned up later: make the read-only file writable again.
fs.chmodSync(path.join(dataDir, 'claude_one', 'claude-code-spare'), 0o666);

// End to end: one watcher at a time, on ping.exe, dry run.
const script = path.join(__dirname, 'spare-watch.js');
const env = { ...process.env, FAETOUCHED_MODS_GUARD_DIR: tmp, FAETOUCHED_SPARE_WATCH_IMAGE: 'PING.EXE' };
const logText = () => { try { return fs.readFileSync(path.join(tmp, 'restart.log'), 'utf8'); } catch { return ''; } };
const waitFor = (re, ms) => new Promise((resolve, reject) => {
  const t0 = Date.now();
  const tick = () => (re.test(logText()) ? resolve() : Date.now() - t0 > ms ? reject(new Error('timed out waiting for ' + re)) : setTimeout(tick, 200));
  tick();
});

(async () => {
  if (process.platform !== 'win32') { console.log(`test-spare-watch: ${passed} passed (end-to-end skipped: not Windows)`); return; }
  const first = spawn(process.execPath, [script, '--dry-run'], { env, stdio: 'ignore', windowsHide: true });
  try {
    await waitFor(/listener ready/, 20000);
    assert.strictEqual(fs.readFileSync(path.join(tmp, 'spare-watch.lock'), 'utf8'), String(first.pid));
    passed++; // first watcher holds the lock and listens
    const second = spawnSync(process.execPath, [script, '--dry-run'], { env, encoding: 'utf8', timeout: 20000 });
    assert.strictEqual(second.status, 0);
    assert.match(logText(), new RegExp('another watcher runs \\(pid ' + first.pid + '\\)'));
    passed++; // a second watcher exits at once
  } finally {
    first.kill();
  }
  await new Promise(r => setTimeout(r, 500));
  // A killed watcher leaves its lock; the next one sees the pid is dead and takes over.
  const third = spawn(process.execPath, [script, '--dry-run'], { env, stdio: 'ignore', windowsHide: true });
  try {
    await waitFor(new RegExp('\\[spare-watch ' + third.pid + '\\] listener ready'), 20000);
    assert.strictEqual(fs.readFileSync(path.join(tmp, 'spare-watch.lock'), 'utf8'), String(third.pid));
    passed++; // a stale lock is taken over
  } finally {
    third.kill();
  }
  console.log(`test-spare-watch: ${passed} passed`);
})().catch((e) => { console.error(e); process.exitCode = 1; }).finally(() => {
  // A killed watcher's listener can hold the folder for up to 30 s, and nobody else empties local/temp.
  const until = Date.now() + 40000;
  const away = () => { try { fs.rmSync(tmp, { recursive: true, force: true }); } catch (e) { if (Date.now() < until) setTimeout(away, 500); else console.error(`note: could not remove ${tmp}: ${e.message}`); } };
  setTimeout(away, 300);
});
