// Tests tools/mods-restart.js (B-074) with fake sessions and processes; never ends a real process.
// Run with: node tools/test-mods-restart.js
'use strict';
const assert = require('assert');
const { findTarget, isDesktopCli, isSpare, run } = require('./mods-restart.js');

let passed = 0;
const pending = [];
const test = (name, fn) => {
  const r = fn();
  if (r && typeof r.then === 'function') pending.push(r.then(() => { passed++; }, (e) => { e.message = name + ': ' + e.message; throw e; }));
  else passed++;
};

const BS = String.fromCharCode(92);
const win = (...parts) => parts.join(BS);
const CLI = win('C:', 'Users', 'Ace', 'AppData', 'Local', 'Claude-Data', 'claude_abc', 'claude-code', '2.1.331', '8ceec14ae60c', 'claude.exe');
const SID = '11111111-2222-3333-4444-555555555555';
const spareCmd = CLI + ' --output-format stream-json --verbose --await-claim --model=claude-opus-5-5';
const resumeCmd = CLI + ' --output-format stream-json --resume=' + SID;

const procs = (cmd = spareCmd, exe = CLI) => [
  { pid: 100, ppid: 10, name: 'claude.exe', exe, cmd },
  { pid: 200, ppid: 100, name: 'bash.exe', exe: 'C:/Program Files/Git/usr/bin/bash.exe', cmd: 'bash -c node' },
  { pid: 300, ppid: 200, name: 'node.exe', exe: 'C:/node/node.exe', cmd: 'node tools/mods-guard.js --hook' },
  { pid: 400, ppid: 10, name: 'claude.exe', exe: CLI, cmd: spareCmd },
];
const sessions = (status = 'idle') => [
  { pid: 100, sessionId: SID, status },
  { pid: 400, sessionId: 'other-session', status: 'idle' },
  { pid: 999, sessionId: SID, status: 'idle' }, // a stale file from a dead process
];

test('the desktop CLI path is recognised, others are not', () => {
  assert.ok(isDesktopCli(CLI));
  assert.ok(isDesktopCli(CLI.toLowerCase()));
  assert.ok(!isDesktopCli(win('C:', 'Users', 'Ace', '.local', 'bin', 'claude.exe')));
  assert.ok(!isDesktopCli(win('C:', 'node', 'node.exe')));
  assert.ok(!isDesktopCli(''));
});
test('--await-claim is matched as a flag only', () => {
  assert.ok(isSpare(spareCmd));
  assert.ok(isSpare(CLI + ' --await-claim'));
  assert.ok(!isSpare(resumeCmd));
  assert.ok(!isSpare(CLI + ' --await-claimed'));
  assert.ok(!isSpare(''));
});
test('target: the spare-born CLI that is the hook\'s ancestor', () => {
  const t = findTarget({ sessions: sessions(), procs: procs(), sessionId: SID, selfPid: 300 });
  assert.strictEqual(t.ok, true, t.reason);
  assert.strictEqual(t.pid, 100);
});
test('target: refused without --await-claim (a resumed or direct process)', () => {
  const t = findTarget({ sessions: sessions(), procs: procs(resumeCmd), sessionId: SID, selfPid: 300 });
  assert.strictEqual(t.ok, false);
  assert.match(t.reason, /await-claim/);
});
test('target: refused when the exe is not the desktop CLI', () => {
  const t = findTarget({ sessions: sessions(), procs: procs(spareCmd, win('C:', 'tools', 'claude.exe')), sessionId: SID });
  assert.strictEqual(t.ok, false);
  assert.match(t.reason, /not the desktop app/);
});
test('target: refused when not an ancestor of the hook', () => {
  const t = findTarget({ sessions: sessions(), procs: procs(), sessionId: SID, selfPid: 400 });
  assert.strictEqual(t.ok, false);
  assert.match(t.reason, /ancestor/);
});
test('target: refused with no live session file, or another session\'s', () => {
  assert.strictEqual(findTarget({ sessions: [{ pid: 999, sessionId: SID }], procs: procs(), sessionId: SID }).ok, false);
  assert.strictEqual(findTarget({ sessions: sessions(), procs: procs(), sessionId: 'nobody' }).ok, false);
  assert.strictEqual(findTarget({ sessions: sessions(), procs: procs(), sessionId: '' }).ok, false);
});
test('target: refused when two live processes claim the session', () => {
  const s = [{ pid: 100, sessionId: SID }, { pid: 400, sessionId: SID }];
  assert.match(findTarget({ sessions: s, procs: procs(), sessionId: SID }).reason, /several/);
});
test('target: refused when the session file names another pid than asked', () => {
  assert.match(findTarget({ sessions: sessions(), procs: procs(), sessionId: SID, pid: 400 }).reason, /not 400/);
});

// The loop, with a fake clock: sleep moves time on.
function harness({ statuses, procsAt, kill }) {
  let t = 0;
  let i = 0;
  const lines = [];
  const states = [];
  const kills = [];
  const deps = {
    now: () => t,
    sleep: async (ms) => { t += ms; i++; },
    readSessions: () => {
      const st = typeof statuses === 'function' ? statuses(i) : statuses;
      return st == null ? [] : [{ pid: 100, sessionId: SID, status: st }];
    },
    listProcs: () => (procsAt ? procsAt(i) : procs()),
    log: (l) => lines.push(l),
    writeRestart: (_sid, d) => states.push(d.state),
    kill: kill || ((p) => kills.push(p)),
  };
  return { deps, lines, states, kills };
}

test('run: ends the process once idle has held for the stable time', async () => {
  const h = harness({ statuses: (i) => (i < 3 ? 'busy' : 'idle') });
  const r = await run({ sessionId: SID, pid: 100, deps: h.deps });
  assert.strictEqual(r, 'killed');
  assert.deepStrictEqual(h.kills, [100]);
  assert.deepStrictEqual(h.states, ['killed']);
  assert.ok(h.lines.some(l => /status busy/.test(l)) && h.lines.some(l => /status idle/.test(l)));
});
test('run: idle broken by busy restarts the wait', async () => {
  const seq = ['idle', 'idle', 'busy', 'idle', 'idle', 'idle', 'idle', 'idle', 'idle'];
  const h = harness({ statuses: (i) => seq[Math.min(i, seq.length - 1)] });
  const r = await run({ sessionId: SID, pid: 100, deps: h.deps });
  assert.strictEqual(r, 'killed');
  assert.ok(h.deps.now() >= 3000 + 4000, 'waited a full stable stretch after the busy');
});
test('run: never idle gives up after the limit, no kill', async () => {
  const h = harness({ statuses: 'busy' });
  const r = await run({ sessionId: SID, pid: 100, deps: h.deps });
  assert.strictEqual(r, 'gave-up');
  assert.deepStrictEqual(h.kills, []);
  assert.ok(h.deps.now() >= 120000);
});
test('run: refuses a process that is not spare-born, no kill', async () => {
  const h = harness({ statuses: 'idle', procsAt: () => procs(resumeCmd) });
  assert.strictEqual(await run({ sessionId: SID, pid: 100, deps: h.deps }), 'refused');
  assert.deepStrictEqual(h.kills, []);
});
test('run: re-checks before the kill (pid reused by something else)', async () => {
  const h = harness({ statuses: 'idle', procsAt: (i) => (i < 2 ? procs() : procs(spareCmd, win('C:', 'Windows', 'notepad.exe'))) });
  assert.strictEqual(await run({ sessionId: SID, pid: 100, deps: h.deps }), 'refused');
  assert.deepStrictEqual(h.kills, []);
  assert.ok(h.lines.some(l => /before the kill/.test(l)));
});
test('run: session file gone means the process ended on its own', async () => {
  const h = harness({ statuses: (i) => (i < 1 ? 'idle' : null) });
  assert.strictEqual(await run({ sessionId: SID, pid: 100, deps: h.deps }), 'gone');
  assert.deepStrictEqual(h.kills, []);
});
test('run: a dry run logs and never kills', async () => {
  const h = harness({ statuses: 'idle' });
  assert.strictEqual(await run({ sessionId: SID, pid: 100, dryRun: true, deps: h.deps }), 'dry-run');
  assert.deepStrictEqual(h.kills, []);
  assert.deepStrictEqual(h.states, [], 'a dry run writes no state file');
});
test('run: a failed kill is recorded, not thrown', async () => {
  const h = harness({ statuses: 'idle', kill: () => { throw new Error('EPERM'); } });
  assert.strictEqual(await run({ sessionId: SID, pid: 100, deps: h.deps }), 'failed');
  assert.deepStrictEqual(h.states, ['failed']);
});

Promise.all(pending).then(
  () => console.log(`test-mods-restart: ${passed} passed`),
  (e) => { console.error(e); process.exitCode = 1; },
);
