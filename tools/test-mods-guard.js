// Tests tools/mods-guard.js (B-061, B-074). Run with: node tools/test-mods-guard.js
// Never ends a real process: the hook runs with fake processes and FAETOUCHED_MODS_GUARD_NO_SPAWN.
'use strict';
const assert = require('assert');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawnSync } = require('child_process');
const { assess, decideHold, markerPath, SHORT, WAIT_PENDING_MS } = require('./mods-guard.js');

// Every hook run below inherits these: never start a real restart helper or spare watcher, and
// keep state out of the real folder (a run without them started a real watcher, 2026-11-27).
process.env.FAETOUCHED_MODS_GUARD_NO_SPAWN = '1';
process.env.FAETOUCHED_MODS_GUARD_DIR = fs.mkdtempSync(path.join(os.tmpdir(), 'mods-guard-state-'));

let passed = 0;
const test = (name, fn) => { fn(); passed++; };

const loaded = { CLAUDECODE: '1', CLAUDE_COMMIT_GATE: '{"files":8,"waiver":false,"reviews":{}}' };
const missing = { CLAUDECODE: '1' };

test('silent when the mods are loaded', () => {
  assert.strictEqual(assess({ env: loaded, hasRouting: true, relocated: true, seen: false }), null);
});
test('silent outside Claude Code (Antigravity, a terminal)', () => {
  assert.strictEqual(assess({ env: {}, hasRouting: true, relocated: true, seen: false }), null);
});
test('silent without .claude/routing.json (meter-only mode sets no gate)', () => {
  assert.strictEqual(assess({ env: missing, hasRouting: false, relocated: true, seen: false }), null);
});
test('full warning names the spare when the transcript is relocated', () => {
  const t = assess({ env: missing, hasRouting: true, relocated: true, seen: false });
  assert.match(t, /did not load/);
  assert.match(t, /spare process/);
  assert.match(t, /first reply/);
});
test('full warning says cause unknown when not relocated', () => {
  assert.match(assess({ env: missing, hasRouting: true, relocated: false, seen: false }), /cause unknown/);
});
test('short reminder once the warning was given', () => {
  assert.strictEqual(assess({ env: missing, hasRouting: true, relocated: true, seen: true }), SHORT);
});
test('an empty gate variable counts as missing', () => {
  assert.ok(assess({ env: { CLAUDECODE: '1', CLAUDE_COMMIT_GATE: '' }, hasRouting: true, relocated: null, seen: false }));
});
test('marker path keeps only safe characters', () => {
  assert.strictEqual(markerPath(''), null);
  assert.ok(markerPath('../../x').endsWith(path.sep + 'x'));
});
test('after a restart that ran, the warning says so', () => {
  assert.match(assess({ env: missing, hasRouting: true, relocated: true, seen: false, restarted: 'killed' }), /cold restart already ran/);
});
test('after a restart that did not happen, the warning names its state', () => {
  assert.match(assess({ env: missing, hasRouting: true, relocated: null, seen: false, restarted: 'gave-up' }), /did not happen: "gave-up"/);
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

// The hook end to end, in a scratch project with a routing config and a relocated transcript.
const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'mods-guard-test-'));
try {
  fs.mkdirSync(path.join(tmp, '.claude'));
  fs.writeFileSync(path.join(tmp, '.claude', 'routing.json'), '{}');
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
    const r = spawnSync(process.execPath, [path.join(__dirname, 'mods-guard.js'), '--hook'], { input: 'not json', encoding: 'utf8', env: { ...process.env, FAETOUCHED_MAINTAINER: '1', CLAUDE_PROJECT_DIR: tmp } });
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
  const sm = markerPath(spareSid);
  if (sm && fs.existsSync(sm)) fs.unlinkSync(sm);
} finally {
  fs.rmSync(tmp, { recursive: true, force: true });
}

console.log(`test-mods-guard: ${passed} passed`);
