#!/usr/bin/env node
// Restarts or warns a Claude Code session that runs without the Claude Code mods (B-061, B-074).
//
// The desktop app starts some sessions from a pre-started spare process; such a
// session loads no plugin hooks or agents (no [session] note, model-router
// agents, ID guard or command checks), silently. Hooks in
// .claude/settings.json still fire there, so this one runs on every prompt
// (UserPromptSubmit).
//
// The test: model-router sets CLAUDE_COMMIT_GATE in the process environment when
// it loads in a project with .claude/routing.json, before the first prompt; it was
// the only Claude variable a spare-born session lacked (2026-11-24). No routing
// config means meter-only mode, which sets nothing: then the guard says nothing.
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
const WAIT_PENDING_MS = 150000; // a restart still "pending" this long is treated as dead
const PROMPT_ECHO_MAX = 4000;

const FULL = (why) => [
  '[mods-guard] The Claude Code mods did not load in this session' + why + '.',
  'Missing: the [session] note, the model-router:* agents and [router] notes, the ID guard and the command checks (okf-knowledge, model-router, game-watch, companion).',
  'Say so in your first reply, in one plain line, before anything else. Until the session is restarted cold:',
  '- reviews come from a general-purpose subagent briefed with the reviewer\'s checks, and the ID rule and command checks are kept by hand;',
  '- git\'s own hooks still run (the secret scan, no Claude commits on main); hand work that needs the mods to a session started with start_session, which loads them.',
  'Details: ' + PLAYBOOK + ', "Claude Code Plugins & Spare-Process Mitigations" (B-061).',
].join('\n');

const SHORT = '[mods-guard] Reminder: the Claude Code mods are still not loaded in this session (no ID guard, command checks or model-router agents; B-061).';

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

// Decides what to say. Pure, for the tests.
//   env: the environment; hasRouting: .claude/routing.json exists;
//   relocated: the transcript has a "relocated" record (null when unknown);
//   seen: the full warning was already given in this session;
//   restarted: the state of this session's cold restart (B-074), or null when none was tried.
function assess({ env, hasRouting, relocated, seen, restarted }) {
  if (env.CLAUDECODE !== '1') return null;
  if (!hasRouting) return null;
  if (env.CLAUDE_COMMIT_GATE) return null;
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
  const hasRouting = fs.existsSync(path.join(dir, '.claude', 'routing.json'));
  // B-075: keep the spare watcher running, so the next new session cold-starts with the mods.
  if (process.env.CLAUDECODE === '1' && hasRouting && process.env.FAETOUCHED_MODS_GUARD_NO_SPAWN !== '1') {
    try { require('./spare-watch.js').ensureRunning(); } catch { /* the guard goes on */ }
  }
  // Cheap checks first: files and processes are read only when the mods are missing.
  if (!assess({ env: process.env, hasRouting, relocated: null, seen: true })) return 0;
  const sessionId = input.session_id;
  const marker = markerPath(sessionId);
  const seen = marker ? fs.existsSync(marker) : false;
  const state = restart.readRestart(sessionId);

  // B-074: hold the first prompt of a spare-born session and restart it.
  let target = null;
  if (!state && !seen && sessionId) {
    try {
      target = restart.findTarget({ sessions: restart.readSessions(), procs: restart.listProcs(), sessionId, selfPid: process.pid });
    } catch (e) {
      target = { ok: false, reason: 'lookup failed: ' + (e && e.message) };
    }
    restart.log('[' + restart.safeId(sessionId).slice(0, 8) + '] hook: mods missing on the first prompt; ' + (target.ok ? 'spare-born CLI pid ' + target.pid : 'no restart: ' + target.reason));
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
  const text = assess({ env: process.env, hasRouting, relocated: seen ? null : transcriptRelocated(input.transcript_path), seen, restarted });
  if (!text) return 0;
  if (marker && !seen) {
    try { fs.mkdirSync(path.dirname(marker), { recursive: true }); fs.writeFileSync(marker, new Date().toISOString()); } catch { /* the warning still goes out */ }
  }
  process.stdout.write(JSON.stringify({ hookSpecificOutput: { hookEventName: 'UserPromptSubmit', additionalContext: text } }));
  return 0;
}

function runCheck() {
  if (!isMaintainer()) {
    console.log('off here: this clone has not opted in to the maintainer automation (node tools/maintainer.js)');
    return 0;
  }
  const dir = projectDir(null);
  const hasRouting = fs.existsSync(path.join(dir, '.claude', 'routing.json'));
  const text = assess({ env: process.env, hasRouting, relocated: null, seen: false });
  console.log(text || (process.env.CLAUDECODE === '1' ? 'mods loaded (or no .claude/routing.json here)' : 'not a Claude Code shell (CLAUDECODE is not 1)'));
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

module.exports = { assess, decideHold, markerPath, FULL, SHORT, HOLD, WAIT, WAIT_PENDING_MS };
