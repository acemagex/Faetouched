#!/usr/bin/env node
// Restarts or warns a Claude Code session that runs without the Claude Code mods (B-061, B-074).
//
// The desktop app starts some sessions from a pre-started spare process; such a
// session loads no plugin hooks (no [session] note, ID guard, command checks or
// usage meter), silently. Hooks in
// .claude/settings.json still fire there, so this one runs on every prompt
// (UserPromptSubmit).
//
// The test (modsLoaded below): each mod writes .claude/<mod>.status.json when a session
// starts, naming the session, so a file that names this one, written since its process
// started, proves the mods loaded. A folder has one file per mod, so a second session there
// overwrites it; when the files are newer than this process but name another session, the
// process decides: spare-born (--await-claim) means missing, anything else means loaded. The
// answer is kept per process, since /clear changes the session id and writes no new file.
// Known gap: a plain process whose plugins failed passes as loaded when another session in the
// same folder wrote the files after it started. Only a sign of its own per process would tell.
// CLAUDE_COMMIT_GATE, which model-router sets while it routes, still counts as loaded.
// A folder without .claude/knowledge.json is no project for the mods: the guard says nothing.
//
// When the mods are missing on a session's first prompt and the session's own CLI
// process carries --await-claim (the spare case, checked by tools/mods-restart.js's
// findTarget), the prompt is held back ({"decision":"block"}, with the text shown back
// to the author) and tools/mods-restart.js is started, detached, to end that process
// once it is idle; the app then resumes the session in a fresh process, which loads the
// mods (B-074). One restart per session; every other case gets today's warnings. (The
// transcript's "relocated" records can't be the test: they appear only after the first
// prompt, 2026-11-27.)
//
// On every prompt it also starts tools/spare-watch.js (B-075) if none runs and the spare block
// (B-077: a file in place of the app's spare folder, so no spare ever starts) is missing; the
// watcher ends spares as they start. The hold above is the last fallback.
//
// All of this is the maintainer's own automation: on a clone that has not opted in
// (tools/maintainer.js, ADR 0020) the hook does nothing at all.
//
// Any error ends quietly with exit 0, never holding a prompt.
//
//   node tools/mods-guard.js --hook   UserPromptSubmit hook (JSON on stdin)
//   node tools/mods-guard.js --check  prints what the hook would say here, or "mods loaded"

'use strict';
const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawn } = require('child_process');
const restart = require('./mods-restart.js');
const { isMaintainer } = require('./maintainer.js');

const PLAYBOOK = 'knowledge/maintainer/knowledge-tools.md';
const STATUS_FILES = ['okf-knowledge', 'model-router', 'companion', 'game-watch'].map((n) => n + '.status.json');
const STATUS_WAIT_MS = 1000; // how long the first prompt waits for a status file (the hook has 10 s)
const WAIT_PENDING_MS = 150000; // a restart still "pending" this long is treated as dead
const PROMPT_ECHO_MAX = 4000;

const FULL = (why) => [
  '[mods-guard] The Claude Code mods did not load in this session' + why + '.',
  'Missing: the [session] note, the ID guard, the command checks and the usage meter (okf-knowledge, model-router, game-watch, companion).',
  'Say so in your first reply, in one plain line, before anything else. Until the session is restarted cold:',
  '- the ID rule and command checks are kept by hand (the agents in .claude/agents/ still work);',
  '- git\'s own hooks still run (the secret scan, no Claude commits on main); hand work that needs the mods to a session started with start_session, which loads them.',
  'Details: ' + PLAYBOOK + ', "Claude Code Plugins & Spare-Process Mitigations" (B-061).',
].join('\n');

const SHORT = '[mods-guard] Reminder: the Claude Code mods are still not loaded in this session (no ID guard, command checks or usage meter; B-061).';

const echo = (prompt) => {
  const p = String(prompt || '');
  if (!p.trim()) return '';
  const cut = p.length > PROMPT_ECHO_MAX ? p.slice(0, PROMPT_ECHO_MAX) + '\n[... cut at ' + PROMPT_ECHO_MAX + ' characters]' : p;
  return '\n\nYour message, to copy and send again:\n\n' + cut;
};

const HOLD = (prompt) =>
  'Faetouched: the Claude Code mods did not load in this session (the desktop app started it from its spare process), so this message was held back: Claude has not seen it. '
  + 'The session is restarting in a fresh process now. Wait about 10 seconds, then send the message again (B-074).' + echo(prompt);

const WAIT = (prompt) =>
  'Faetouched: the session is still restarting to load the Claude Code mods, so this message was held back too. Wait a few seconds and send it again (B-074).' + echo(prompt);

// Whether the mods loaded in this session. Pure, for the tests.
//   env: the environment; marked: an earlier prompt of this process already found them;
//   files: the status files, [{ session, mtime }]; sessionId: this session;
//   startedAt: when its process started (ms), or null when unknown;
//   spare: true or false when the process was looked up, null when it was not or could not be.
function modsLoaded({ env, marked, files, sessionId, startedAt, spare }) {
  if (env.CLAUDE_COMMIT_GATE || marked) return true;
  if (files.some((f) => sessionId && f.session === sessionId && (!startedAt || f.mtime >= startedAt))) return true;
  return spare === false && !!startedAt && files.some((f) => f.mtime >= startedAt);
}

// Decides what to say. Pure, for the tests.
//   env: the environment; expected: .claude/knowledge.json exists; loaded: modsLoaded();
//   relocated: the transcript has a "relocated" record (null when unknown);
//   seen: the full warning was already given in this session;
//   restarted: the state of this session's cold restart (B-074), or null when none was tried.
function assess({ env, expected, loaded, relocated, seen, restarted }) {
  if (env.CLAUDECODE !== '1') return null;
  if (!expected || loaded) return null;
  if (seen) return SHORT;
  const why = restarted === 'killed'
    ? ' (a cold restart already ran for this session and did not bring them back, so it is not the known spare-process case; note it in knowledge/lessons/agent-tools.md)'
    : restarted
      ? ' (a cold restart was tried and did not happen: "' + restarted + '"; the reason is in ~/.claude/faetouched-mods-guard/restart.log; note it in knowledge/lessons/agent-tools.md)'
      : relocated === true
      ? ' (it was started from the desktop app\'s spare process: its transcript has "relocated" records)'
      : relocated === false
        ? ' (cause unknown: its transcript has no "relocated" record, so it is not the known spare-process case; note it in knowledge/lessons/agent-tools.md)'
        : '';
  return FULL(why);
}

// Whether to hold this prompt back (B-074). Pure, for the tests.
//   missing: assess() found the mods missing; seen: the warning was already given;
//   state: the restart state file ({ state, at }) or null; now: ms;
//   target: findTarget()'s answer, or null when not looked up.
// Returns 'hold' (start a restart), 'wait' (a restart is under way), or null (warn as before).
function decideHold({ missing, seen, state, now, target }) {
  if (!missing) return null;
  if (state) {
    const age = now - Date.parse(state.at || 0);
    return state.state === 'pending' && age >= 0 && age < WAIT_PENDING_MS ? 'wait' : null;
  }
  if (seen) return null;
  return target && target.ok ? 'hold' : null;
}

function projectDir(input) {
  return process.env.CLAUDE_PROJECT_DIR || (input && input.cwd) || process.cwd();
}

function transcriptRelocated(p) {
  if (!p) return null;
  try {
    return fs.readFileSync(p, 'utf8').includes('"type":"relocated"');
  } catch {
    return null;
  }
}

// One marker file per session, so the full warning is given once.
function markerPath(sessionId) {
  const safe = String(sessionId || '').replace(/[^A-Za-z0-9-]/g, '');
  if (!safe) return null;
  return path.join(os.tmpdir(), 'faetouched-mods-guard', safe);
}

function readStatusFiles(dir) {
  const out = [];
  for (const n of STATUS_FILES) {
    const p = path.join(dir, '.claude', n);
    try { out.push({ mtime: fs.statSync(p).mtimeMs, session: JSON.parse(fs.readFileSync(p, 'utf8')).session }); } catch { /* absent or half-written */ }
  }
  return out;
}

// This session's own CLI, from ~/.claude/sessions. A process that ended can leave its file, so
// of several with this session id the one CLAUDE_PID names wins, then the latest started.
// None has the id just after /clear: then CLAUDE_PID alone.
function findSession(sessionId) {
  const all = restart.readSessions().filter(Boolean);
  const own = (s) => String(s.pid) === process.env.CLAUDE_PID;
  const named = all.filter((s) => sessionId && s.sessionId === sessionId).sort((a, b) => (b.startedAt || 0) - (a.startedAt || 0));
  return named.find(own) || named[0] || all.find(own) || null;
}

const processMarker = (s) => (s && s.pid ? markerPath('loaded-' + s.pid + '-' + (s.procStart || s.startedAt || '')) : null);
function writeMarker(p) {
  if (!p) return;
  try { fs.mkdirSync(path.dirname(p), { recursive: true }); fs.writeFileSync(p, new Date().toISOString()); } catch { /* asked again next time */ }
}

// What modsLoaded needs, without looking at any process.
function gather(dir, sessionId) {
  const session = findSession(sessionId);
  const marker = processMarker(session);
  return { env: process.env, sessionId, session, startedAt: (session && session.startedAt) || null, marker, marked: !!marker && fs.existsSync(marker), files: readStatusFiles(dir), spare: null };
}
// Looks this session's process up, under the id the registry has: just after /clear that can
// still be the old one, and then nothing is ended. { ok, pid, reason, spare }, spare as in modsLoaded.
function lookUp(facts, sessionId) {
  try {
    const known = (facts.session && facts.session.sessionId) || sessionId;
    const t = restart.findTarget({ sessions: restart.readSessions(), procs: restart.listProcs(6000), sessionId: known, selfPid: process.pid });
    const spare = t.ok ? true : t.spare === false ? false : null;
    return t.ok && known !== sessionId ? { ok: false, spare, reason: 'the registry still has the id ' + known } : { ...t, spare };
  } catch (e) {
    return { ok: false, spare: null, reason: 'lookup failed: ' + (e && e.message) };
  }
}
const pause = (ms) => Atomics.wait(new Int32Array(new SharedArrayBuffer(4)), 0, 0, ms);

// Starts tools/mods-restart.js, detached, so it outlives this hook.
function startHelper(sessionId, pid) {
  if (process.env.FAETOUCHED_MODS_GUARD_NO_SPAWN === '1') {
    restart.log('[' + restart.safeId(sessionId).slice(0, 8) + ' pid ' + pid + '] hook: helper not started (FAETOUCHED_MODS_GUARD_NO_SPAWN)');
    return;
  }
  const child = spawn(process.execPath, [path.join(__dirname, 'mods-restart.js'), sessionId, String(pid)], {
    detached: true, stdio: 'ignore', windowsHide: true,
  });
  child.on('error', (e) => restart.log('[' + restart.safeId(sessionId).slice(0, 8) + ' pid ' + pid + '] hook: helper spawn failed: ' + (e && e.message)));
  child.unref();
}

function block(reason) {
  process.stdout.write(JSON.stringify({ decision: 'block', reason }));
  return 0;
}

function runHook() {
  let input = {};
  try { input = JSON.parse(fs.readFileSync(0, 'utf8') || '{}'); } catch { input = {}; }
  if (!isMaintainer()) return 0;
  const dir = projectDir(input);
  const expected = fs.existsSync(path.join(dir, '.claude', 'knowledge.json'));
  // B-075: keep the spare watcher running, so the next new session cold-starts with the mods.
  if (process.env.CLAUDECODE === '1' && expected && process.env.FAETOUCHED_MODS_GUARD_NO_SPAWN !== '1') {
    try { require('./spare-watch.js').ensureRunning(); } catch { /* the guard goes on */ }
  }
  const sessionId = input.session_id;
  // Cheap checks first: processes are read only when no file shows the mods.
  if (!assess({ env: process.env, expected, loaded: false, seen: true })) return 0;
  let facts = gather(dir, sessionId);
  const marker = markerPath(sessionId);
  const seen = marker ? fs.existsSync(marker) : false;
  const state = restart.readRestart(sessionId);
  // The mods may still be starting when the first prompt arrives.
  const until = Date.now() + Number(process.env.FAETOUCHED_MODS_GUARD_WAIT_MS || STATUS_WAIT_MS);
  while (!modsLoaded(facts) && !seen && Date.now() < until) { pause(150); facts = gather(dir, sessionId); }
  if (modsLoaded(facts)) { if (!facts.marked) writeMarker(facts.marker); return 0; }

  // B-074: hold the first prompt of a spare-born session and restart it.
  let target = null;
  // After a warning it looks again only when the answer could change it (a newer status file).
  if (sessionId && (!seen || modsLoaded({ ...facts, spare: false }))) {
    target = lookUp(facts, sessionId);
    if (modsLoaded({ ...facts, spare: target.spare })) {
      restart.log('[' + restart.safeId(sessionId).slice(0, 8) + '] hook: loaded, by its process (another session wrote the status files since)');
      writeMarker(facts.marker);
      return 0;
    }
    if (!seen) restart.log('[' + restart.safeId(sessionId).slice(0, 8) + '] hook: mods missing on the first prompt; ' + (target.ok ? 'spare-born CLI pid ' + target.pid : 'no restart: ' + target.reason));
  }
  const hold = decideHold({ missing: true, seen, state, now: Date.now(), target });
  if (hold === 'wait') return block(WAIT(input.prompt));
  if (hold === 'hold') {
    try {
      restart.writeRestart(sessionId, { state: 'pending', pid: target.pid });
      startHelper(sessionId, target.pid);
      return block(HOLD(input.prompt));
    } catch (e) {
      restart.writeRestart(sessionId, { state: 'failed', pid: target.pid, reason: 'helper did not start: ' + (e && e.message) });
      restart.log('[' + restart.safeId(sessionId).slice(0, 8) + '] hook: helper did not start, warning instead: ' + (e && e.message));
    }
  }

  const restarted = (restart.readRestart(sessionId) || {}).state || null;
  const text = assess({ env: process.env, expected, loaded: false, relocated: seen ? null : transcriptRelocated(input.transcript_path), seen, restarted });
  if (!text) return 0;
  if (!seen) writeMarker(marker);
  process.stdout.write(JSON.stringify({ hookSpecificOutput: { hookEventName: 'UserPromptSubmit', additionalContext: text } }));
  return 0;
}

function runCheck() {
  if (!isMaintainer()) {
    console.log('off here: this clone has not opted in to the maintainer automation (node tools/maintainer.js)');
    return 0;
  }
  const dir = projectDir(null);
  const expected = fs.existsSync(path.join(dir, '.claude', 'knowledge.json'));
  const sessionId = process.env.CLAUDE_CODE_SESSION_ID;
  const facts = gather(dir, sessionId);
  if (process.env.CLAUDECODE === '1' && expected && !modsLoaded(facts)) {
    facts.spare = lookUp(facts, sessionId).spare;
  }
  const text = assess({ env: process.env, expected, loaded: modsLoaded(facts), relocated: null, seen: false });
  console.log(text || (process.env.CLAUDECODE === '1' ? 'mods loaded (or no .claude/knowledge.json here)' : 'not a Claude Code shell (CLAUDECODE is not 1)'));
  return 0;
}

if (require.main === module) {
  let code = 0;
  try {
    code = process.argv.includes('--hook') ? runHook() : runCheck();
  } catch {
    code = 0;
  }
  process.exitCode = code;
}

module.exports = { assess, modsLoaded, decideHold, markerPath, FULL, SHORT, HOLD, WAIT, WAIT_PENDING_MS };
