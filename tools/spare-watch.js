#!/usr/bin/env node
// Ends the Claude desktop app's spare processes as they start, so new sessions cold-start
// and load the Claude Code mods (B-075).
//
// The app parks a pre-started CLI (claude.exe with --await-claim, the "spare") for the next
// new session; a session that claims it never registers plugin hooks (B-061). The app's own
// code (7.37095) discards a spare whose process exits before it is claimed and cold-starts the
// session instead ("not claimed (spare_exited) - cold start"), makes spares only for a
// new-session draft, and stops making them after 3 failures in 10 minutes. So this watcher
// listens for new claude.exe processes (a WMI creation event, no admin needed) and ends each
// one that is the desktop app's CLI with --await-claim and was created moments ago: a spare
// that young can't have been claimed yet. It never sweeps processes that already exist, so
// spare-born sessions already open are left alone (B-074's hold and restart covers those).
//
// One watcher at a time (a lock file with its pid). Started by tools/mods-guard.js on any
// prompt while the spare block (below, B-077) is missing; a hidden launcher in the user's
// Startup folder can also start one at logon (--install-task; a real scheduled task needs admin
// rights), retired with B-077. Logs to restart.log beside B-074's.
//
//   node tools/spare-watch.js                  run (exits at once if another watcher runs)
//   node tools/spare-watch.js --status         is a watcher running, is the logon start there
//   node tools/spare-watch.js --install-task   add the logon start "Faetouched spare watch.vbs" (Startup folder)
//   node tools/spare-watch.js --remove-task    remove it (to the Recycle Bin)
//   node tools/spare-watch.js --dry-run        run, log what it would end, end nothing
//   node tools/spare-watch.js --stop           end the running watcher (after an update of this file)
//   node tools/spare-watch.js --block          put an empty read-only file in place of the app's
//                                              claude-code-spare folder: no spare ever starts (B-077)
//   node tools/spare-watch.js --unblock        remove that file (to the Recycle Bin)
//
// Since B-077 the block is the main defence: while it is in place no watcher is started, and the
// watcher is the fallback for when an app update gets around the block.
//
// A started watcher always runs the main checkout's copy (never a task worktree's) from the
// state folder, so it holds no project folder open; it touches its lock every 30 s, and a lock
// untouched for 2 minutes counts as a dead watcher's (pids get reused after a reboot).

'use strict';
const fs = require('fs');
const path = require('path');
const { spawn, execFileSync } = require('child_process');
const restart = require('./mods-restart.js');

const MAX_AGE_MS = 15000;      // only spares this young are ended
const TASK_NAME = 'Faetouched spare watch';
const RESTART_LIMIT = 5;       // listener restarts allowed within RESTART_WINDOW_MS
const RESTART_WINDOW_MS = 600000;
const HEARTBEAT_MS = 30000;    // the watcher touches its lock this often
const STALE_MS = 120000;       // a lock untouched this long is a dead watcher's

// The main checkout's copy of this script: a session in a task worktree must not start a
// watcher that runs (and holds open) the worktree's copy.
// Task folders sit at .tasks/B-NNN (B-103) or, made before it, .claude/worktrees/B-NNN;
// tools/task.js knows both.
function mainScript(file = path.resolve(__filename)) {
  const toolsDir = path.dirname(file);
  if (path.basename(toolsDir) !== 'tools') return file;
  const mainRoot = require('./task.js').mainOfTaskFolder(path.dirname(toolsDir));
  if (mainRoot) {
    const main = path.join(mainRoot, 'tools', path.basename(file));
    if (fs.existsSync(main)) return main;
  }
  return file;
}

const log = (line) => restart.log('[spare-watch ' + process.pid + '] ' + line);
const lockPath = () => path.join(restart.stateDir(), 'spare-watch.lock');

// Whether to end a newly created process. Pure, for the tests.
//   p: { exe, cmd, created (ISO) }; now: ms.
function shouldEnd(p, now) {
  if (!p) return { end: false, why: 'no process' };
  if (!restart.isDesktopCli(p.exe)) return { end: false, why: 'not the desktop CLI' };
  if (!restart.isSpare(p.cmd)) return { end: false, why: 'no --await-claim' };
  const created = Date.parse(p.created || '');
  if (!Number.isFinite(created)) return { end: false, why: 'creation time unknown' };
  const age = now - created;
  if (age > MAX_AGE_MS) return { end: false, why: 'created ' + Math.round(age / 1000) + ' s ago, too old to be unclaimed for sure' };
  return { end: true, why: 'spare created ' + age + ' ms ago' };
}

// The PowerShell listener: one JSON line per new process with the given image name.
function listenerScript(imageName, ownerPid) {
  return [
    "$ErrorActionPreference = 'Stop'",
    "$q = \"SELECT * FROM __InstanceCreationEvent WITHIN 1 WHERE TargetInstance ISA 'Win32_Process' AND TargetInstance.Name = '" + imageName + "'\"",
    'Register-CimIndicationEvent -Query $q -SourceIdentifier fsw | Out-Null',
    "[Console]::Out.WriteLine('{\"ready\":true}'); [Console]::Out.Flush()",
    'while ($true) {',
    '  $e = Wait-Event -SourceIdentifier fsw -Timeout 30',
    '  if ($null -eq $e) { if (-not (Get-Process -Id ' + ownerPid + ' -ErrorAction SilentlyContinue)) { exit 0 }; continue }',
    '  $t = $e.SourceEventArgs.NewEvent.TargetInstance',
    "  $o = [ordered]@{ pid = $t.ProcessId; ppid = $t.ParentProcessId; exe = $t.ExecutablePath; cmd = $t.CommandLine; created = $t.CreationDate.ToUniversalTime().ToString('o') }",
    '  [Console]::Out.WriteLine(($o | ConvertTo-Json -Compress)); [Console]::Out.Flush()',
    '  Remove-Event -EventIdentifier $e.EventIdentifier',
    '}',
  ].join('\n');
}

function encoded(script) {
  return Buffer.from(script, 'utf16le').toString('base64');
}

// Starts the listener; calls onProcess for each new process, onExit when it ends.
function startListener(imageName, onProcess, onExit, onReady) {
  const ps = spawn('powershell.exe', ['-NoProfile', '-NonInteractive', '-EncodedCommand', encoded(listenerScript(imageName, process.pid))], { windowsHide: true, stdio: ['ignore', 'pipe', 'pipe'] });
  let buf = '';
  ps.stdout.setEncoding('utf8');
  ps.stdout.on('data', (d) => {
    buf += d;
    let i;
    while ((i = buf.indexOf('\n')) >= 0) {
      const line = buf.slice(0, i).trim();
      buf = buf.slice(i + 1);
      if (!line) continue;
      let o;
      try { o = JSON.parse(line); } catch { log('listener said: ' + line.slice(0, 200)); continue; }
      if (o.ready) { if (onReady) onReady(); continue; }
      onProcess(o);
    }
  });
  let err = '';
  ps.stderr.setEncoding('utf8');
  ps.stderr.on('data', (d) => { err += d; });
  // 'error' and 'exit' can both fire for one failure: report the end once.
  let ended = false;
  const end = (code, why) => { if (ended) return; ended = true; onExit(code, why); };
  ps.on('exit', (code) => end(code, err.trim().slice(0, 500)));
  ps.on('error', (e) => end(-1, String(e && e.message)));
  return ps;
}

function pidAlive(pid) {
  try { process.kill(pid, 0); return true; } catch (e) { return e && e.code === 'EPERM'; }
}

const sleepSync = (ms) => Atomics.wait(new Int32Array(new SharedArrayBuffer(4)), 0, 0, ms);
const readLock = () => { try { return fs.readFileSync(lockPath(), 'utf8').trim(); } catch { return null; } };

// Takes the lock, or returns the pid of the watcher that holds it (-1: couldn't tell).
// The lock is created with 'wx' (only one creator wins); a stale lock (dead pid, or a pid that
// is no longer a watcher) is removed only after reading it twice unchanged, and the winner checks
// a moment later that the lock still names it, so two starters can't both keep running.
function takeLock() {
  const p = lockPath();
  fs.mkdirSync(path.dirname(p), { recursive: true });
  for (let i = 0; i < 3; i++) {
    try {
      fs.writeFileSync(p, String(process.pid), { flag: 'wx' });
      sleepSync(300);
      if (readLock() === String(process.pid)) return null;
      return -1;
    } catch (e) {
      if (e.code !== 'EEXIST') throw e;
      const seen = readLock();
      const other = Number(seen);
      if (!seen) { sleepSync(300); continue; } // being written by another starter
      if (other === process.pid) return null;
      if (other && pidAlive(other) && isWatcher(other)) return other;
      sleepSync(300);
      if (readLock() !== seen) continue; // someone else took it meanwhile
      try { fs.unlinkSync(p); } catch { /* raced: retry */ }
    }
  }
  return -1;
}

// A pid holds the lock only if it is still a node process running this script (pids get reused).
function isWatcher(pid) {
  try {
    const procs = restart.listProcs();
    const p = procs.find(x => x.pid === pid);
    return !!p && /node(\.exe)?$/i.test(p.name || '') && /spare-watch\.js/.test(p.cmd || '');
  } catch {
    return true; // can't tell: assume it runs, rather than start a second one
  }
}

function releaseLock() {
  try { if (Number(fs.readFileSync(lockPath(), 'utf8')) === process.pid) fs.unlinkSync(lockPath()); } catch { /* gone */ }
}

function runningWatcher() {
  try {
    const other = Number(fs.readFileSync(lockPath(), 'utf8'));
    return other && pidAlive(other) && isWatcher(other) ? other : null;
  } catch {
    return null;
  }
}

function run({ dryRun }) {
  const other = takeLock();
  if (other) { if (other > 0) log('another watcher runs (pid ' + other + '); exiting'); else log('could not take the lock; exiting'); return; }
  // Never hold a project or worktree folder open (Windows locks a process's working folder).
  try { process.chdir(restart.stateDir()); } catch { /* stays where it is */ }
  // Heartbeat: the lock's modified time says the watcher is alive (pids get reused after a reboot).
  const beat = setInterval(() => { try { const t = new Date(); fs.utimesSync(lockPath(), t, t); } catch { /* lock gone */ } }, HEARTBEAT_MS);
  beat.unref();
  const cleanup = () => releaseLock();
  process.on('exit', cleanup);
  for (const sig of ['SIGINT', 'SIGTERM', 'SIGBREAK']) process.on(sig, () => { cleanup(); process.exit(0); });
  log('started' + (dryRun ? ' (dry run)' : '') + ', listening for new claude.exe processes');
  const starts = [];
  const begin = () => {
    starts.push(Date.now());
    startListener(process.env.FAETOUCHED_SPARE_WATCH_IMAGE || 'claude.exe', (p) => {
      const d = shouldEnd(p, Date.now());
      if (!d.end) { if (restart.isDesktopCli(p.exe)) log('pid ' + p.pid + ' left alone: ' + d.why); return; }
      if (dryRun) { log('dry run: would end pid ' + p.pid + ' (' + d.why + ')'); return; }
      try { process.kill(p.pid); log('ended pid ' + p.pid + ' (' + d.why + '); the next new session cold-starts'); } catch (e) { log('could not end pid ' + p.pid + ': ' + (e && e.message)); }
    }, (code, err) => {
      log('listener ended (code ' + code + ')' + (err ? ': ' + err : ''));
      const recent = starts.filter(t => Date.now() - t < RESTART_WINDOW_MS);
      if (recent.length >= RESTART_LIMIT) { log('listener failed ' + recent.length + ' times in 10 minutes; giving up'); process.exit(1); }
      setTimeout(begin, 5000);
    }, () => log('listener ready'));
  };
  begin();
}

// --- Starting at logon ---------------------------------------------------------------------
// A scheduled task with a logon trigger needs admin rights (schtasks: "Access is denied",
// 2026-11-27), so the watcher starts from the user's Startup folder instead: a hidden launcher
// (wscript runs no console window) with full paths, listed in Task Manager's Startup apps.

function launcherPath() {
  return path.join(process.env.APPDATA || path.join(require('os').homedir(), 'AppData', 'Roaming'), 'Microsoft', 'Windows', 'Start Menu', 'Programs', 'Startup', TASK_NAME + '.vbs');
}
function launcherText(nodeExe, script) {
  const q = (s) => s.split('"').join('""');
  return 'CreateObject("WScript.Shell").Run """' + q(nodeExe) + '"" ""' + q(script) + '""", 0, False\r\n';
}

function installTask() {
  const vbs = launcherPath();
  fs.mkdirSync(path.dirname(vbs), { recursive: true });
  fs.writeFileSync(vbs, launcherText(process.execPath, mainScript()));
  log('logon start installed: ' + vbs);
  console.log('Installed the logon start: ' + vbs);
}

// Deletes through tools/recycle.ps1 (the project's only way to delete files).
function recycle(p) {
  execFileSync('powershell.exe', ['-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', path.join(__dirname, 'recycle.ps1'), p], { stdio: 'inherit', windowsHide: true });
}

function removeTask() {
  const vbs = launcherPath();
  if (!fs.existsSync(vbs)) { console.log('no logon start installed'); return; }
  recycle(vbs);
  log('logon start removed (recycled): ' + vbs);
}

// --- The spare block (B-077) ---------------------------------------------------------------
// The app (7.37095) prepares <profile>\claude-code-spare as the very first step of making a
// spare, before any process starts, and its folder helper throws on a plain file there
// ("Refusing non-directory at private dir path") without deleting it. The refusal is silent in
// the app and counts toward its 3-in-10-minutes back-off. So an empty read-only file in place
// of that folder means no spare ever starts, and the watcher has nothing to do: while every
// profile is blocked, ensureRunning() starts no watcher. If an app update ever removes the file
// or moves the folder, the block reads as missing and the watcher comes back on the next prompt.

const SPARE_DIR = 'claude-code-spare';

function claudeDataDir() {
  return process.env.FAETOUCHED_CLAUDE_DATA_DIR
    || path.join(process.env.LOCALAPPDATA || path.join(require('os').homedir(), 'AppData', 'Local'), 'Claude-Data');
}

// One spare path per app profile (a folder holding claude-code-sessions).
function sparePaths() {
  const root = claudeDataDir();
  let names = [];
  try { names = fs.readdirSync(root, { withFileTypes: true }).filter((d) => d.isDirectory()).map((d) => d.name); } catch { return []; }
  return names.filter((n) => fs.existsSync(path.join(root, n, 'claude-code-sessions'))).map((n) => path.join(root, n, SPARE_DIR));
}

// 'blocked' (a plain file), 'folder', 'missing' or 'other' (a link or anything else).
function blockState(p) {
  let st;
  try { st = fs.lstatSync(p); } catch { return 'missing'; }
  if (st.isSymbolicLink()) return 'other';
  return st.isFile() ? 'blocked' : st.isDirectory() ? 'folder' : 'other';
}

function sparesBlocked() {
  const ps = sparePaths();
  return ps.length > 0 && ps.every((p) => blockState(p) === 'blocked');
}

function blockSpares() {
  const ps = sparePaths();
  if (!ps.length) { console.log('no app profile found in ' + claudeDataDir()); process.exitCode = 1; return; }
  for (const p of ps) {
    const s = blockState(p);
    if (s === 'blocked') { console.log('already blocked: ' + p); continue; }
    if (s === 'other') { console.log('left alone (not a plain folder or file): ' + p); process.exitCode = 1; continue; }
    if (s === 'folder') {
      if (fs.readdirSync(p).length) { console.log('not empty, a spare may be using it (close the app or try again later): ' + p); process.exitCode = 1; continue; }
      recycle(p);
    }
    fs.writeFileSync(p, '', { flag: 'wx' });
    fs.chmodSync(p, 0o444);
    log('spares blocked: ' + p);
    console.log('blocked: ' + p);
  }
}

function unblockSpares() {
  for (const p of sparePaths()) {
    if (blockState(p) !== 'blocked') continue;
    fs.chmodSync(p, 0o666);
    recycle(p);
    log('spare block removed (recycled): ' + p);
  }
}

function taskInstalled() {
  return fs.existsSync(launcherPath());
}

// The hook's cheap test of the lock. Pure, for the tests.
function lockLooksLive({ pid, alive, mtimeMs, now }) {
  return !!pid && !!alive && now - mtimeMs < STALE_MS;
}

// Ends the running watcher (after the full check that it is one), e.g. after an update, so the
// next prompt or logon starts the new code.
function stopWatcher() {
  const w = runningWatcher();
  if (!w) { console.log('no watcher running'); return; }
  process.kill(w);
  log('watcher pid ' + w + ' stopped by --stop');
  console.log('stopped watcher pid ' + w);
}

// Starts a watcher, detached, unless one runs. For tools/mods-guard.js, on every prompt, so it
// only checks that the lock's pid is alive (no process listing); a started watcher checks the
// lock fully and exits if another one holds it.
function ensureRunning() {
  if (process.platform !== 'win32') return false;
  if (sparesBlocked()) return false;
  try {
    const st = fs.statSync(lockPath());
    const other = Number(fs.readFileSync(lockPath(), 'utf8'));
    if (lockLooksLive({ pid: other, alive: other ? pidAlive(other) : false, mtimeMs: st.mtimeMs, now: Date.now() })) return false;
  } catch { /* no lock: start one */ }
  fs.mkdirSync(restart.stateDir(), { recursive: true });
  const child = spawn(process.execPath, [mainScript()], { detached: true, stdio: 'ignore', windowsHide: true, cwd: restart.stateDir() });
  child.on('error', (e) => log('could not start a watcher: ' + (e && e.message)));
  child.unref();
  return true;
}

if (require.main === module) {
  const a = process.argv.slice(2);
  if (a.includes('--install-task')) installTask();
  else if (a.includes('--remove-task')) removeTask();
  else if (a.includes('--stop')) stopWatcher();
  else if (a.includes('--block')) blockSpares();
  else if (a.includes('--unblock')) unblockSpares();
  else if (a.includes('--status')) {
    for (const p of sparePaths()) console.log('spares (' + p + '): ' + blockState(p));
    const w = runningWatcher();
    console.log('watcher: ' + (w ? 'running (pid ' + w + ')' : 'not running'));
    console.log('logon start (' + launcherPath() + '): ' + (taskInstalled() ? 'installed' : 'not installed'));
    console.log('log: ' + restart.logPath());
  } else run({ dryRun: a.includes('--dry-run') });
}

module.exports = { shouldEnd, listenerScript, startListener, launcherText, ensureRunning, runningWatcher, mainScript, lockLooksLive, sparePaths, blockState, sparesBlocked, blockSpares, unblockSpares, MAX_AGE_MS, STALE_MS, TASK_NAME };
