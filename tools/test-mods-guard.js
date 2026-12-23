// Tests tools/mods-guard.js (B-061, B-074). Run with: node tools/test-mods-guard.js
// Never ends a real process: the hook runs with fake processes and FAETOUCHED_MODS_GUARD_NO_SPAWN.
'use strict';
const assert = require('assert');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawn, spawnSync } = require('child_process');
// Markers go to the system temp folder: a private one, so no run sees an earlier run's.
const privateTemp = fs.mkdtempSync(path.join(os.tmpdir(), 'mods-guard-temp-'));
for (const k of ['TEMP', 'TMP', 'TMPDIR']) process.env[k] = privateTemp;
process.on('exit', () => fs.rmSync(privateTemp, { recursive: true, force: true }));
const { assess, modsLoaded, decideHold, markerPath, SHORT, WAIT_PENDING_MS } = require('./mods-guard.js');

// Every hook run below inherits these: never start a real restart helper or spare watcher, and
// keep state out of the real folder (a run without them started a real watcher, 2026-11-27).
process.env.FAETOUCHED_MODS_GUARD_NO_SPAWN = '1';
process.env.FAETOUCHED_MODS_GUARD_WAIT_MS = '1'; // the wait for a status file has its own test
process.env.FAETOUCHED_MODS_GUARD_DIR = fs.mkdtempSync(path.join(os.tmpdir(), 'mods-guard-state-'));

let passed = 0;
const test = (name, fn) => { fn(); passed++; };

const missing = { CLAUDECODE: '1' };

test('silent when the mods are loaded', () => {
  assert.strictEqual(assess({ env: missing, expected: true, loaded: true, relocated: true, seen: false }), null);
});
test('silent outside Claude Code (Antigravity, a terminal)', () => {
  assert.strictEqual(assess({ env: {}, expected: true, loaded: false, relocated: true, seen: false }), null);
});
test('silent in a folder that is no project for the mods (no .claude/knowledge.json)', () => {
  assert.strictEqual(assess({ env: missing, expected: false, loaded: false, relocated: true, seen: false }), null);
});
test('full warning names the spare when the transcript is relocated', () => {
  const t = assess({ env: missing, expected: true, loaded: false, relocated: true, seen: false });
  assert.match(t, /did not load/);
  assert.match(t, /spare process/);
  assert.match(t, /first reply/);
});
test('full warning says cause unknown when not relocated', () => {
  assert.match(assess({ env: missing, expected: true, loaded: false, relocated: false, seen: false }), /cause unknown/);
});
test('short reminder once the warning was given', () => {
  assert.strictEqual(assess({ env: missing, expected: true, loaded: false, relocated: true, seen: true }), SHORT);
});
// What counts as proof that the mods loaded. The process started at 1000.
const facts = (more) => ({ env: missing, marked: false, files: [], sessionId: 'me', startedAt: 1000, spare: null, ...more });
test('loaded: a status file that names this session, written since its process started', () => {
  assert.strictEqual(modsLoaded(facts({ files: [{ session: 'other', mtime: 1500 }, { session: 'me', mtime: 1001 }] })), true);
  assert.strictEqual(modsLoaded(facts({ files: [{ session: 'me', mtime: 999 }] })), false, 'left by an earlier process of this session');
  assert.strictEqual(modsLoaded(facts({ files: [{ session: 'me', mtime: 5 }], startedAt: null })), true, 'start unknown: the name is enough');
});
test('loaded: with another session\'s newer files, only when this process is known not to be a spare', () => {
  const files = [{ session: 'other', mtime: 2000 }];
  assert.strictEqual(modsLoaded(facts({ files, spare: false })), true);
  assert.strictEqual(modsLoaded(facts({ files, spare: true })), false);
  assert.strictEqual(modsLoaded(facts({ files, spare: null })), false);
  assert.strictEqual(modsLoaded(facts({ files: [{ session: 'other', mtime: 999 }], spare: false })), false, 'older files prove nothing');
  assert.strictEqual(modsLoaded(facts({ files, spare: false, startedAt: null })), false);
});
test('loaded: no files means missing; a mark or the router\'s variable means loaded, an empty one does not', () => {
  assert.strictEqual(modsLoaded(facts({ spare: false })), false);
  assert.strictEqual(modsLoaded(facts({ files: [{ session: undefined, mtime: 2000 }], sessionId: undefined })), false);
  assert.strictEqual(modsLoaded(facts({ marked: true })), true);
  assert.strictEqual(modsLoaded(facts({ env: { CLAUDE_COMMIT_GATE: '{}' } })), true);
  assert.strictEqual(modsLoaded(facts({ env: { CLAUDE_COMMIT_GATE: '' } })), false);
});
test('marker path keeps only safe characters', () => {
  assert.strictEqual(markerPath(''), null);
  assert.ok(markerPath('../../x').endsWith(path.sep + 'x'));
});
test('after a restart that ran, the warning says so', () => {
  assert.match(assess({ env: missing, expected: true, loaded: false, relocated: true, seen: false, restarted: 'killed' }), /cold restart already ran/);
});
test('after a restart that did not happen, the warning names its state', () => {
  assert.match(assess({ env: missing, expected: true, loaded: false, relocated: null, seen: false, restarted: 'gave-up' }), /did not happen: "gave-up"/);
});

// B-074: when to hold the prompt back.
const NOW = Date.parse('2026-11-27T21:00:00Z');
const ago = (ms) => new Date(NOW - ms).toISOString();
const ok = { ok: true, pid: 100 };
test('hold: first prompt, mods missing, spare-born target', () => {
  assert.strictEqual(decideHold({ missing: true, seen: false, state: null, now: NOW, target: ok }), 'hold');
});
test('hold: never when the mods are loaded', () => {
  assert.strictEqual(decideHold({ missing: false, seen: false, state: null, now: NOW, target: ok }), null);
});
test('hold: never without a spare-born target (warn instead)', () => {
  assert.strictEqual(decideHold({ missing: true, seen: false, state: null, now: NOW, target: { ok: false, reason: 'x' } }), null);
  assert.strictEqual(decideHold({ missing: true, seen: false, state: null, now: NOW, target: null }), null);
});
test('hold: never after the warning was already given (not the first prompt)', () => {
  assert.strictEqual(decideHold({ missing: true, seen: true, state: null, now: NOW, target: ok }), null);
});
test('hold: a pending restart holds again ("wait"), a stale one does not', () => {
  assert.strictEqual(decideHold({ missing: true, seen: false, state: { state: 'pending', at: ago(5000) }, now: NOW, target: ok }), 'wait');
  assert.strictEqual(decideHold({ missing: true, seen: false, state: { state: 'pending', at: ago(WAIT_PENDING_MS + 1) }, now: NOW, target: ok }), null);
});
test('hold: one restart per session, whatever it ended in', () => {
  for (const s of ['killed', 'refused', 'gave-up', 'gone', 'failed', 'dry-run']) {
    assert.strictEqual(decideHold({ missing: true, seen: false, state: { state: s, at: ago(1000) }, now: NOW, target: ok }), null, s);
  }
});

// The hook end to end, in a scratch project with the mods' config and a relocated transcript.
const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'mods-guard-test-'));
try {
  fs.mkdirSync(path.join(tmp, '.claude'));
  fs.writeFileSync(path.join(tmp, '.claude', 'knowledge.json'), '{}');
  const transcript = path.join(tmp, 't.jsonl');
  fs.writeFileSync(transcript, '{"type":"user"}\n{"type":"relocated","relocatedCwd":"x"}\n');
  const stateDir = path.join(tmp, 'state');
  const sessionsDir = path.join(tmp, 'sessions');
  fs.mkdirSync(sessionsDir);
  const noProcs = path.join(tmp, 'procs-none.json');
  fs.writeFileSync(noProcs, '[]');
  const sessionId = 'test-' + process.pid + '-' + Date.now();
  const input = JSON.stringify({ session_id: sessionId, transcript_path: transcript, cwd: tmp, hook_event_name: 'UserPromptSubmit', prompt: 'build the ward block' });
  const run = (env, stdin = input) => {
    const e = {
      ...process.env,
      FAETOUCHED_MODS_GUARD_DIR: stateDir,
      FAETOUCHED_MODS_GUARD_SESSIONS: sessionsDir,
      FAETOUCHED_MODS_GUARD_FAKE_PROCS: noProcs,
      FAETOUCHED_MODS_GUARD_NO_SPAWN: '1',
      FAETOUCHED_MAINTAINER: '1',
      ...env,
      CLAUDE_PROJECT_DIR: tmp,
    };
    for (const k of Object.keys(e)) if (e[k] === undefined) delete e[k];
    const r = spawnSync(process.execPath, [path.join(__dirname, 'mods-guard.js'), '--hook'], { input: stdin, env: e, encoding: 'utf8' });
    assert.strictEqual(r.status, 0, r.stderr);
    return r.stdout;
  };
  test('hook: silent on a clone that has not opted in, mods missing or not', () => {
    assert.strictEqual(run({ CLAUDECODE: '1', CLAUDE_COMMIT_GATE: undefined, FAETOUCHED_MAINTAINER: '0' }), '');
    assert.ok(!fs.existsSync(markerPath(sessionId)), 'it leaves no marker either');
  });
  test('hook: silent with the gate set', () => {
    assert.strictEqual(run({ CLAUDECODE: '1', CLAUDE_COMMIT_GATE: '{}' }), '');
  });
  test('hook: full warning first, then the reminder', () => {
    const first = JSON.parse(run({ CLAUDECODE: '1', CLAUDE_COMMIT_GATE: undefined }));
    assert.strictEqual(first.hookSpecificOutput.hookEventName, 'UserPromptSubmit');
    assert.match(first.hookSpecificOutput.additionalContext, /spare process/);
    const second = JSON.parse(run({ CLAUDECODE: '1', CLAUDE_COMMIT_GATE: undefined }));
    assert.strictEqual(second.hookSpecificOutput.additionalContext, SHORT);
  });
  test('hook: bad stdin still exits 0', () => {
    const r = spawnSync(process.execPath, [path.join(__dirname, 'mods-guard.js'), '--hook'], { input: 'not json', encoding: 'utf8', env: { ...process.env, FAETOUCHED_MODS_GUARD_SESSIONS: sessionsDir, FAETOUCHED_MODS_GUARD_FAKE_PROCS: noProcs, FAETOUCHED_MAINTAINER: '1', CLAUDE_PROJECT_DIR: tmp } });
    assert.strictEqual(r.status, 0);
  });
  const m = markerPath(sessionId);
  if (m && fs.existsSync(m)) fs.unlinkSync(m);

  // A spare-born session: its CLI (pid 100, --await-claim) is the hook's grandparent.
  const BS = String.fromCharCode(92);
  const cli = ['C:', 'Users', 'Ace', 'AppData', 'Local', 'Claude-Data', 'p', 'claude-code', '2.1.331', 'x', 'claude.exe'].join(BS);
  const spareSid = sessionId + '-spare';
  const spareInput = JSON.stringify({ session_id: spareSid, transcript_path: path.join(tmp, 'none.jsonl'), cwd: tmp, hook_event_name: 'UserPromptSubmit', prompt: 'build the ward block' });
  const spareProcs = path.join(tmp, 'procs-spare.json');
  fs.writeFileSync(spareProcs, JSON.stringify([
    { pid: 100, ppid: 1, name: 'claude.exe', exe: cli, cmd: cli + ' --verbose --await-claim' },
    { pid: 200, ppid: 100, name: 'bash.exe', exe: 'bash.exe', cmd: 'bash' },
    { pid: 'SELF', ppid: 200, name: 'node.exe', exe: 'node.exe', cmd: 'node' },
  ]));
  fs.writeFileSync(path.join(sessionsDir, '100.json'), JSON.stringify({ pid: 100, sessionId: spareSid, status: 'idle' }));
  const stateFile = path.join(stateDir, 'restart-' + spareSid + '.json');
  const spare = (stdinEnv) => run({ CLAUDECODE: '1', CLAUDE_COMMIT_GATE: undefined, FAETOUCHED_MODS_GUARD_FAKE_PROCS: spareProcs, ...stdinEnv }, spareInput);

  test('hook: holds the first prompt of a spare-born session and echoes it', () => {
    const out = JSON.parse(spare());
    assert.strictEqual(out.decision, 'block');
    assert.match(out.reason, /held back/);
    assert.match(out.reason, /send the message again/);
    assert.match(out.reason, /build the ward block/);
    assert.strictEqual(JSON.parse(fs.readFileSync(stateFile, 'utf8')).state, 'pending');
    assert.match(fs.readFileSync(path.join(stateDir, 'restart.log'), 'utf8'), /spare-born CLI pid 100/);
  });
  test('hook: a message sent again while the restart is pending is held again', () => {
    const out = JSON.parse(spare());
    assert.strictEqual(out.decision, 'block');
    assert.match(out.reason, /still restarting/);
  });
  test('hook: after the restart, mods still missing: a warning, never a second hold', () => {
    fs.writeFileSync(stateFile, JSON.stringify({ state: 'killed', pid: 100, at: new Date().toISOString() }));
    const out = JSON.parse(spare());
    assert.strictEqual(out.decision, undefined);
    assert.match(out.hookSpecificOutput.additionalContext, /cold restart already ran/);
    assert.strictEqual(JSON.parse(spare()).hookSpecificOutput.additionalContext, SHORT);
  });
  test('hook: a session that is not spare-born is warned, not held', () => {
    const plainSid = sessionId + '-plain';
    fs.writeFileSync(path.join(sessionsDir, '101.json'), JSON.stringify({ pid: 101, sessionId: plainSid, status: 'idle' }));
    const plainProcs = path.join(tmp, 'procs-plain.json');
    fs.writeFileSync(plainProcs, JSON.stringify([
      { pid: 101, ppid: 1, name: 'claude.exe', exe: cli, cmd: cli + ' --verbose --resume=' + plainSid },
      { pid: 'SELF', ppid: 101, name: 'node.exe', exe: 'node.exe', cmd: 'node' },
    ]));
    const out = JSON.parse(run({ CLAUDECODE: '1', CLAUDE_COMMIT_GATE: undefined, FAETOUCHED_MODS_GUARD_FAKE_PROCS: plainProcs },
      JSON.stringify({ session_id: plainSid, cwd: tmp, prompt: 'hi' })));
    assert.strictEqual(out.decision, undefined);
    assert.ok(out.hookSpecificOutput.additionalContext);
    assert.match(fs.readFileSync(path.join(stateDir, 'restart.log'), 'utf8'), /no restart: pid 101 has no --await-claim/);
    const pm = markerPath(plainSid);
    if (pm && fs.existsSync(pm)) fs.unlinkSync(pm);
  });
  test('hook: with the mods loaded nothing is held or looked up', () => {
    assert.strictEqual(run({ CLAUDECODE: '1', CLAUDE_COMMIT_GATE: '{}', FAETOUCHED_MODS_GUARD_FAKE_PROCS: spareProcs }, spareInput), '');
  });
  // The status files, with a plain (not spare-born) process that started a minute ago.
  const statusFile = path.join(tmp, '.claude', 'okf-knowledge.status.json');
  const started = Date.now() - 60000;
  const procsFor = (pid, args) => {
    const f = path.join(tmp, 'procs-' + pid + '.json');
    fs.writeFileSync(f, JSON.stringify([{ pid, ppid: 1, name: 'claude.exe', exe: cli, cmd: cli + args }, { pid: 'SELF', ppid: pid, name: 'node.exe', exe: 'node.exe', cmd: 'node' }]));
    return f;
  };
  const session = (pid, sid) => fs.writeFileSync(path.join(sessionsDir, pid + '.json'), JSON.stringify({ pid, sessionId: sid, startedAt: started, procStart: 'p' + pid + '-' + sessionId }));
  const ask = (pid, sid, args, env = {}) => run({ CLAUDECODE: '1', CLAUDE_COMMIT_GATE: undefined, CLAUDE_PID: String(pid), FAETOUCHED_MODS_GUARD_FAKE_PROCS: procsFor(pid, args), ...env }, JSON.stringify({ session_id: sid, cwd: tmp, prompt: 'hi' }));
  test('hook: silent when a status file names this session, and after /clear gives it a new id', () => {
    const sid = sessionId + '-named';
    session(110, sid);
    fs.writeFileSync(statusFile, JSON.stringify({ session: sid }));
    assert.strictEqual(ask(110, sid, ' --verbose'), '');
    fs.unlinkSync(statusFile);
    assert.strictEqual(ask(110, sid + '-cleared', ' --verbose'), '', 'the mark is the process\'s, found by CLAUDE_PID');
  });
  test('hook: another session overwrote the files: loaded for a plain process, held for a spare one', () => {
    fs.writeFileSync(statusFile, JSON.stringify({ session: 'someone-else' }));
    session(111, sessionId + '-two');
    assert.strictEqual(ask(111, sessionId + '-two', ' --verbose'), '');
    assert.strictEqual(ask(111, sessionId + '-two', ' --verbose', { FAETOUCHED_MODS_GUARD_FAKE_PROCS: path.join(tmp, 'no-such-list.json') }), '', 'marked: not looked up again');
    session(112, sessionId + '-three');
    assert.strictEqual(JSON.parse(ask(112, sessionId + '-three', ' --verbose --await-claim')).decision, 'block');
  });
  test('hook: a wrong warning corrects itself once the process can be looked up', () => {
    const sid = sessionId + '-heal';
    session(115, sid);
    fs.writeFileSync(statusFile, JSON.stringify({ session: 'someone-else' }));
    assert.match(ask(115, sid, ' --verbose', { FAETOUCHED_MODS_GUARD_FAKE_PROCS: path.join(tmp, 'no-such-list.json') }), /did not load/);
    assert.strictEqual(ask(115, sid, ' --verbose'), '');
  });
  test('hook: the file a dead process left does not hide a spare-born one', () => {
    const sid = sessionId + '-resumed';
    session(105, sid);
    fs.writeFileSync(statusFile, JSON.stringify({ session: sid }));
    assert.strictEqual(ask(105, sid, ' --verbose'), '', 'the first process loaded');
    fs.writeFileSync(path.join(sessionsDir, '119.json'), JSON.stringify({ pid: 119, sessionId: sid, startedAt: Date.now() + 5000, procStart: 'p119' }));
    assert.strictEqual(JSON.parse(ask(119, sid, ' --verbose --await-claim')).decision, 'block');
    session(106, sid); // the file started last names a process this hook does not run in
    assert.strictEqual(ask(106, sid, ' --verbose'), '', 'CLAUDE_PID picks its own file');
    fs.unlinkSync(path.join(sessionsDir, '119.json'));
  });
  test('hook: a claude.exe outside the desktop app is a plain process', () => {
    const sid = sessionId + '-cli';
    session(116, sid);
    const f = path.join(tmp, 'procs-cli.json');
    fs.writeFileSync(f, JSON.stringify([{ pid: 116, ppid: 1, name: 'claude.exe', exe: 'D:/tools/claude.exe', cmd: 'claude' }, { pid: 'SELF', ppid: 116, name: 'node.exe', exe: 'node.exe', cmd: 'node' }]));
    assert.strictEqual(ask(116, sid, '', { FAETOUCHED_MODS_GUARD_FAKE_PROCS: f }), '');
  });
  test('hook: /clear before the first prompt, the registry still on the old id', () => {
    session(117, sessionId + '-before');
    assert.strictEqual(ask(117, sessionId + '-after', ' --verbose'), '', 'plain: loaded');
    session(118, sessionId + '-before2');
    const out = JSON.parse(ask(118, sessionId + '-after2', ' --verbose --await-claim'));
    assert.strictEqual(out.decision, undefined, 'spare: warned, since the restart needs the current id');
    assert.match(out.hookSpecificOutput.additionalContext, /did not load/);
  });
  test('hook: files older than the process prove nothing', () => {
    session(113, sessionId + '-old');
    fs.writeFileSync(statusFile, JSON.stringify({ session: sessionId + '-old' }));
    fs.utimesSync(statusFile, new Date(started - 60000), new Date(started - 60000));
    assert.match(JSON.parse(ask(113, sessionId + '-old', ' --verbose')).hookSpecificOutput.additionalContext, /did not load/);
  });
  test('hook: the first prompt waits for a status file that is still being written', () => {
    const sid = sessionId + '-late';
    session(114, sid);
    fs.unlinkSync(statusFile);
    const late = spawn(process.execPath, ['-e', 'setTimeout(() => require("fs").writeFileSync(process.argv[1], process.argv[2]), 700)', statusFile, JSON.stringify({ session: sid })], { stdio: 'ignore' });
    assert.strictEqual(ask(114, sid, ' --verbose --await-claim', { FAETOUCHED_MODS_GUARD_WAIT_MS: '8000' }), '');
    late.unref();
  });
  const sm = markerPath(spareSid);
  if (sm && fs.existsSync(sm)) fs.unlinkSync(sm);
} finally {
  fs.rmSync(tmp, { recursive: true, force: true });
}

console.log(`test-mods-guard: ${passed} passed`);
