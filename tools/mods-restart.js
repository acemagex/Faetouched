#!/usr/bin/env node
// Ends a spare-born Claude Code process once it is idle, so the desktop app resumes
// the session in a fresh process that loads the Claude Code mods (B-074).
//
// tools/mods-guard.js starts this, detached, after holding back the first prompt of a
// session whose own CLI process carries --await-claim (the desktop app's spare process,
// which never registers plugin hooks; B-061). It:
//   1. finds ~/.claude/sessions/<pid>.json for the session id, and checks that pid is the
//      one mods-guard named;
//   2. checks the process is the desktop app's CLI (claude.exe under Claude-Data\...\claude-code\)
//      and that its command line carries --await-claim;
//   3. waits until the session file's status has been "idle" for STABLE_MS, giving up after
//      MAX_WAIT_MS;
//   4. re-checks 1-2, then ends only that process (no tree kill).
// Every step and refusal goes to the log (logPath()). One restart per session id: the state
// file (restartPath()) says what happened, and mods-guard never starts a second one.
//
//   node tools/mods-restart.js <sessionId> <pid> [--dry-run]   (--dry-run logs, never kills)

'use strict';
const fs = require('fs');
const os = require('os');
const path = require('path');
const { execFileSync } = require('child_process');

const STABLE_MS = 4000;
const POLL_MS = 1000;
const MAX_WAIT_MS = 120000;

function stateDir() {
  return process.env.FAETOUCHED_MODS_GUARD_DIR || path.join(os.homedir(), '.claude', 'faetouched-mods-guard');
}
function safeId(id) {
  return String(id || '').replace(/[^A-Za-z0-9-]/g, '');
}
function logPath() { return path.join(stateDir(), 'restart.log'); }
function restartPath(sessionId) {
  const s = safeId(sessionId);
  return s ? path.join(stateDir(), 'restart-' + s + '.json') : null;
}

function log(line) {
  try {
    fs.mkdirSync(stateDir(), { recursive: true });
    fs.appendFileSync(logPath(), new Date().toISOString() + ' ' + line + '\n');
  } catch { /* logging never stops the work */ }
}

function readRestart(sessionId) {
  const p = restartPath(sessionId);
  if (!p) return null;
  try { return JSON.parse(fs.readFileSync(p, 'utf8')); } catch { return null; }
}
function writeRestart(sessionId, data) {
  const p = restartPath(sessionId);
  if (!p) return;
  try {
    fs.mkdirSync(stateDir(), { recursive: true });
    fs.writeFileSync(p, JSON.stringify({ ...data, at: new Date().toISOString() }));
  } catch { /* the log still has it */ }
}

// ~/.claude/sessions/<pid>.json files (the CLI's own registry).
function readSessions() {
  const dir = process.env.FAETOUCHED_MODS_GUARD_SESSIONS || path.join(os.homedir(), '.claude', 'sessions');
  const out = [];
  let names = [];
  try { names = fs.readdirSync(dir); } catch { return out; }
  for (const n of names) {
    if (!/^\d+\.json$/.test(n)) continue;
    try { out.push(JSON.parse(fs.readFileSync(path.join(dir, n), 'utf8'))); } catch { /* half-written: skip */ }
  }
  return out;
}

// Every process: { pid, ppid, name, exe, cmd }. Win32 only (Get-CimInstance).
function listProcs(timeout = 8000) {
  if (process.env.FAETOUCHED_MODS_GUARD_FAKE_PROCS) {
    // Tests only: a JSON list in listProcs' shape; pid "SELF" stands for this process.
    return JSON.parse(fs.readFileSync(process.env.FAETOUCHED_MODS_GUARD_FAKE_PROCS, 'utf8'))
      .map(p => (p.pid === 'SELF' ? { ...p, pid: process.pid } : p));
  }
  if (process.platform !== 'win32') return [];
  // UTF-8: PowerShell's own encoding breaks the JSON on an arrow or a curly quote in a command line.
  const ps = '[Console]::OutputEncoding = New-Object Text.UTF8Encoding $false; Get-CimInstance Win32_Process | Select-Object ProcessId,ParentProcessId,Name,ExecutablePath,CommandLine | ConvertTo-Json -Compress';
  const raw = execFileSync('powershell.exe', ['-NoProfile', '-NonInteractive', '-Command', ps], { encoding: 'utf8', windowsHide: true, timeout, maxBuffer: 64 * 1024 * 1024 });
  let list = JSON.parse(raw || '[]');
  if (!Array.isArray(list)) list = [list];
  return list.map(p => ({ pid: p.ProcessId, ppid: p.ParentProcessId, name: p.Name || '', exe: p.ExecutablePath || '', cmd: p.CommandLine || '' }));
}

// The desktop app's CLI: claude.exe under Claude-Data\<profile>\claude-code\<version>\...
function isDesktopCli(exe) {
  const e = String(exe || '').split(String.fromCharCode(92)).join('/').toLowerCase();
  return /\/claude-data\/[^/]+\/claude-code\/.+\/claude\.exe$/.test(e);
}
function isSpare(cmd) {
  return / --await-claim(\s|=|$)/.test(' ' + String(cmd || ''));
}

// Decides which process to end, or why none. Pure, for the tests.
//   sessions: the session files; procs: listProcs(); sessionId: the session;
//   pid: the pid mods-guard named (optional); selfPid: when given, the target must be an
//   ancestor of this process (the hook runs as the CLI's grandchild).
function findTarget({ sessions, procs, sessionId, pid, selfPid }) {
  if (!sessionId) return { ok: false, reason: 'no session id' };
  const byPid = new Map(procs.map(p => [p.pid, p]));
  const mine = sessions.filter(s => s && s.sessionId === sessionId && byPid.has(s.pid));
  if (mine.length === 0) return { ok: false, reason: 'no live session file for ' + sessionId };
  if (mine.length > 1) return { ok: false, reason: 'several live processes for ' + sessionId + ': ' + mine.map(s => s.pid).join(', ') };
  const session = mine[0];
  if (pid != null && session.pid !== pid) return { ok: false, reason: 'session file names pid ' + session.pid + ', not ' + pid };
  const proc = byPid.get(session.pid);
  if (!isDesktopCli(proc.exe)) return { ok: false, ...(proc.cmd && !isSpare(proc.cmd) ? { spare: false } : {}), reason: 'pid ' + session.pid + ' is not the desktop app\'s CLI (' + (proc.exe || proc.name || 'unknown') + ')' };
  if (!isSpare(proc.cmd)) return { ok: false, spare: false, reason: 'pid ' + session.pid + ' has no --await-claim: not a spare-born process' };
  if (selfPid != null) {
    let cur = byPid.get(selfPid);
    let found = false;
    for (let i = 0; cur && i < 30; i++) {
      if (cur.pid === session.pid) { found = true; break; }
      cur = byPid.get(cur.ppid);
    }
    if (!found) return { ok: false, reason: 'pid ' + session.pid + ' is not an ancestor of this hook' };
  }
  return { ok: true, pid: session.pid, session };
}

const sleep = (ms) => new Promise(r => setTimeout(r, ms));

// The helper's loop. deps are injectable for the tests (never a real kill there).
async function run({ sessionId, pid, dryRun, deps = {} }) {
  const d = {
    readSessions, listProcs, log, writeRestart, sleep,
    now: () => Date.now(),
    kill: (p) => process.kill(p),
    stableMs: STABLE_MS, pollMs: POLL_MS, maxWaitMs: MAX_WAIT_MS,
    ...deps,
  };
  const tag = '[' + safeId(sessionId).slice(0, 8) + ' pid ' + pid + ']';
  // A dry run never writes the state file: it would count as this session's one restart.
  const refuse = (state, reason) => { d.log(tag + ' ' + state + ': ' + reason); if (!dryRun) d.writeRestart(sessionId, { state, pid, reason }); return state; };
  d.log(tag + ' start' + (dryRun ? ' (dry run)' : ''));

  let t = findTarget({ sessions: d.readSessions(), procs: d.listProcs(), sessionId, pid });
  if (!t.ok) return refuse('refused', t.reason);
  d.log(tag + ' matched: desktop CLI with --await-claim');

  const start = d.now();
  let idleSince = null;
  let last = null;
  for (;;) {
    const s = d.readSessions().find(x => x && x.pid === pid && x.sessionId === sessionId);
    if (!s) return refuse('gone', 'session file gone (the process ended on its own?)');
    const status = s.status || 'unknown';
    if (status !== last) { d.log(tag + ' status ' + status + (status === 'idle' ? ', waiting ' + d.stableMs + ' ms' : ', waiting for idle')); last = status; }
    if (status === 'idle') {
      if (idleSince == null) idleSince = d.now();
      if (d.now() - idleSince >= d.stableMs) break;
    } else {
      idleSince = null;
    }
    if (d.now() - start >= d.maxWaitMs) return refuse('gave-up', 'not idle for ' + d.stableMs + ' ms within ' + d.maxWaitMs + ' ms (last status ' + status + ')');
    await d.sleep(d.pollMs);
  }

  // Re-check right before the kill: the pid must still be the same spare-born CLI.
  t = findTarget({ sessions: d.readSessions(), procs: d.listProcs(), sessionId, pid });
  if (!t.ok) return refuse('refused', 'before the kill: ' + t.reason);
  if (dryRun) return refuse('dry-run', 'would end pid ' + pid + ' now');
  try {
    d.kill(pid);
  } catch (e) {
    return refuse('failed', 'kill failed: ' + (e && e.message));
  }
  d.log(tag + ' ended pid ' + pid + '; the app resumes the session in a fresh process on the next message');
  d.writeRestart(sessionId, { state: 'killed', pid });
  return 'killed';
}

if (require.main === module) {
  const args = process.argv.slice(2);
  const dryRun = args.includes('--dry-run');
  const [sessionId, pidArg] = args.filter(a => !a.startsWith('--'));
  const pid = Number(pidArg);
  if (!sessionId || !Number.isInteger(pid) || pid <= 0) {
    log('[usage] bad arguments: ' + JSON.stringify(args));
    console.error('usage: node tools/mods-restart.js <sessionId> <pid> [--dry-run]');
    process.exitCode = 2;
  } else {
    run({ sessionId, pid, dryRun }).then(
      (state) => { if (dryRun) console.log(state); },
      (e) => { log('[' + safeId(sessionId).slice(0, 8) + '] error: ' + (e && e.stack || e)); writeRestart(sessionId, { state: 'failed', pid, reason: String(e && e.message) }); },
    );
  }
}

module.exports = { findTarget, isDesktopCli, isSpare, run, readSessions, listProcs, readRestart, writeRestart, restartPath, logPath, stateDir, log, safeId };
