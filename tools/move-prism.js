#!/usr/bin/env node
// Moves Prism Launcher's data folder (instances, Java, libraries, accounts) to another place on this PC, with every git
// worktree of the instances in it. Windows only. How to use it: knowledge/maintainer/moving-prism.md
//
//   node tools/move-prism.js --to <folder>          a dry run: says what it would do and what is in the way
//   node tools/move-prism.js --to <folder> --go     does it, or goes on where it stopped
//   node tools/move-prism.js --to <folder> --undo   puts the old folder back in its place
//
//   --from <folder>     what to move (default: Prism's data folder, as tools/prism-data.js finds it)
//   --variable <name>   the user variable to set (default PRISMLAUNCHER_DATA_DIR; '' sets none)
//   --purge             with --go on an unfinished copy: take out of it what is gone from the old folder since
//   --stop-after <step> for the test: ends after that step (STEPS and UNDO_STEPS below)
//
// How far it got stands in <from>.move.json, written before each act that matters, never guessed from the folders: a real
// folder at the old place beside a copy at the new one is an unfinished copy or a move that was undone after weeks of
// work, and only in the first case may anything be copied. It copies only while that record says "copying".
// The old folder becomes <from>.old and stays until its owner removes it. The log is <from>.move.log.
// Git comes before the link at the old place: with it there, `git worktree repair` finds nothing wrong and changes nothing.
// Test: node tools/test-move-prism.js
'use strict';
const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawn, spawnSync } = require('child_process');
const { Worker, isMainThread, parentPort, workerData } = require('worker_threads');
const { VARIABLE, prismData } = require('./prism-data.js');

const STEPS = ['rights', 'copy', 'compare', 'renaming', 'rename', 'worktrees', 'linking', 'link', 'settings', 'variable'];
const UNDO_STEPS = ['undo-link', 'undo-rename', 'undo-variable'];
const GB = 2 ** 30; // as Windows counts
const gb = (n) => (n >= GB / 10 ? `${(n / GB).toFixed(1)} GB` : `${(n / 2 ** 20).toFixed(1)} MB`);
const slash = (p) => p.split('\\').join('/');
const same = (a, b) => path.resolve(a).toLowerCase() === path.resolve(b).toLowerCase();
const inside = (p, dir) => (slash(path.resolve(p)) + '/').toLowerCase().startsWith((slash(path.resolve(dir)) + '/').toLowerCase());
const lstat = (p) => { try { return fs.lstatSync(p); } catch { return null; } };
const real = (p) => { try { return fs.realpathSync(p); } catch { return p; } };

class Stop extends Error {}

function parseArgs(argv) {
  const o = { from: null, to: null, go: false, undo: false, purge: false, variable: VARIABLE, stopAfter: null };
  for (let i = 0; i < argv.length; i++) {
    const a = argv[i];
    const value = () => { if (argv[i + 1] === undefined) throw new Stop(`${a} needs a value`); return argv[++i]; };
    if (a === '--from') o.from = value();
    else if (a === '--to') o.to = value();
    else if (a === '--variable') o.variable = value();
    else if (a === '--stop-after') o.stopAfter = value();
    else if (a === '--go') o.go = true;
    else if (a === '--undo') o.undo = true;
    else if (a === '--purge') o.purge = true;
    else throw new Stop(`unknown option ${a}`);
  }
  if (!o.to) throw new Stop('say where to: --to <folder>');
  if (o.go && o.undo) throw new Stop('--go or --undo, not both');
  if (o.purge && !o.go) throw new Stop('--purge goes with --go');
  if (o.stopAfter && ![...STEPS, ...UNDO_STEPS].includes(o.stopAfter)) throw new Stop(`no step "${o.stopAfter}"`);
  for (const k of ['from', 'to']) if (o[k] && !path.isAbsolute(o[k])) throw new Stop(`--${k} needs a full path`);
  return o;
}

/** The two folders, and whether the old one is the one that Prism uses (then Prism, Claude and Java must be closed). */
function folders(o, env = process.env) {
  const usual = prismData({ env: { APPDATA: env.APPDATA } }).dir;
  const set = prismData({ env }).dir;
  const to = path.resolve(o.to);
  let from = path.resolve(o.from || set);
  if (!o.from && same(from, to)) from = usual; // the variable is set already: this is a second start
  if (inside(to, from) || inside(from, to)) throw new Stop('one folder lies in the other');
  return { from, to, prisms: same(from, usual) || same(from, set), old: `${from}.old`, record: `${from}.move.json`, logFile: `${from}.move.log`, tool: `${from}.move-tool` };
}

/** Runs PowerShell code; paths go in as variables of the environment, so no quoting can break them. */
function ps(code, env = {}) {
  const text = `$ErrorActionPreference='Stop'; $ProgressPreference='SilentlyContinue'; [Console]::OutputEncoding=[Text.Encoding]::UTF8; ${code}`;
  const r = spawnSync('powershell.exe', ['-NoProfile', '-NonInteractive', '-EncodedCommand', Buffer.from(text, 'utf16le').toString('base64')],
    { encoding: 'utf8', env: { ...process.env, ...env }, windowsHide: true, maxBuffer: 1 << 28 });
  if (r.status !== 0) throw new Stop(`PowerShell failed: ${(r.stderr || (r.error && r.error.message) || '').trim().slice(0, 600)}`);
  return r.stdout.trim();
}

function git(dir, ...args) {
  const env = { ...process.env };
  for (const k of ['GIT_DIR', 'GIT_WORK_TREE', 'GIT_INDEX_FILE']) delete env[k];
  const r = spawnSync('git', ['-C', dir, ...args], { encoding: 'utf8', env, windowsHide: true, maxBuffer: 1 << 28 });
  return { ok: r.status === 0, out: (r.stdout || '').trimEnd(), err: (r.stderr || (r.error && r.error.message) || '').trim() };
}

// ---------- the record ----------

function readRecord(file) {
  if (!lstat(file)) return null;
  try { return JSON.parse(fs.readFileSync(file, 'utf8')); } catch (e) { throw new Stop(`the record ${file} can't be read (${e.message}). The log beside it says how far it got, and knowledge/maintainer/moving-prism.md has the way back by hand`); }
}

function writeRecord(file, record) {
  const fd = fs.openSync(`${file}.new`, 'w');
  try { fs.writeSync(fd, `${JSON.stringify(record, null, 2)}\n`); fs.fsyncSync(fd); } finally { fs.closeSync(fd); } // on the disk before it has its name
  fs.renameSync(`${file}.new`, file);
}

/**
 * What is to be done next: fresh, copying, renaming (to be checked), renamed (to be linked) or linked.
 * Throws where the folders don't fit the record. "fresh" and "copying" are the only answers that lead to copying.
 */
function standing({ from, to, old, record }, r) {
  const at = lstat(from);
  const link = Boolean(at && at.isSymbolicLink());
  if (link && !(lstat(to) && same(real(from), real(to)))) throw new Stop(`${from} is a link that does not lead to ${to}`);
  if (!r) {
    if (link) throw new Stop(`${from} leads to ${to} already, but no move is on record in ${record}`);
    if (!at) throw new Stop(`${from} does not exist`);
    if (lstat(old)) throw new Stop(`${old} exists already and no move is on record: look at it first`);
    if (lstat(to)) throw new Stop(`${to} exists already and no unfinished copy is on record: this script copies only into a folder that it made itself`);
    return 'fresh';
  }
  if (!same(r.to, to)) throw new Stop(`a move to ${r.to} is on record in ${record}`);
  if (r.phase === 'undoing') throw new Stop('an undo was begun and is not finished: start this with --undo again');
  if (r.phase === 'copying' || r.phase === 'renaming') {
    if (at && !link && !lstat(old)) return 'copying'; // the rename did not happen, so nobody has used the new folder
    if (!at && lstat(old) && r.phase === 'renaming') return 'renaming';
  } else if (link) return 'linked';
  else if (!at && lstat(to)) return 'renamed';
  if (at && !link) {
    throw new Stop(`the move is past the copying ("${r.phase}"), yet ${from} is a real folder again: some program made it anew, or someone put the old one back. Nothing is copied over ${to}. `
      + `Give that folder another name and start this again, or keep it and set ${record} aside`);
  }
  throw new Stop(`the folders do not fit the record (${r.phase}): look at ${from}, ${old} and ${to}`);
}

// ---------- what is in the way ----------

function processes() {
  const out = ps('Get-CimInstance Win32_Process | Select-Object ProcessId,ParentProcessId,Name,ExecutablePath,CommandLine | ConvertTo-Json -Compress');
  return JSON.parse(out).map((p) => ({ pid: p.ProcessId, parent: p.ParentProcessId, name: p.Name || '', text: `${p.ExecutablePath || ''} ${p.CommandLine || ''}` }));
}

/**
 * The programs that must be closed first: those that name the folder and, for Prism's own folder, whatever works in it.
 * One that only has a file open is not found here: the rename fails on it, or the check after the rename sees its work.
 */
function blockers(list, from, prisms, self = process.pid) {
  const mine = new Set([self]);
  for (let p = list.find((x) => x.pid === self); p && !mine.has(p.parent); p = list.find((x) => x.pid === p.parent)) mine.add(p.parent);
  const names = /^(claude|prismlauncher|javaw?)\.exe$/i;
  const folder = slash(path.resolve(from)).toLowerCase();
  return list.filter((p) => {
    // Claude above this very script means that it runs inside the app, so its own ancestors count for the names.
    if (prisms && names.test(p.name)) return true;
    return !mine.has(p.pid) && slash(p.text).toLowerCase().split('//').join('/').includes(folder);
  });
}

/** One line for each program, with what it runs where the name alone says little. */
function described(list) {
  const names = new Map();
  for (const p of list) names.set(p.name, [...(names.get(p.name) || []), p]);
  return [...names].map(([name, all]) => {
    const line = `\n    ${name}: ${all.length} (${all.slice(0, 5).map((p) => p.pid).join(', ')}${all.length > 5 ? ', ...' : ''})`;
    if (/^(claude|prismlauncher)\.exe$/i.test(name)) return line;
    return line + all.slice(0, 5).map((p) => `\n      ${p.pid}: ${p.text.length > 200 ? `...${p.text.slice(-200)}` : p.text}`).join('');
  }).join('');
}

/** Windows Explorer keeps folders of its Quick access open without any window, and its command line does not name them. */
const EXPLORER = 'It may be Windows Explorer, even without a window: "taskkill /f /im explorer.exe" before this and "start explorer.exe" after it (the taskbar is gone meanwhile)';

const inTheWay = (c) => { const b = blockers(processes(), c.from, c.prisms); return b.length ? `close these first (what a build started ends by itself):${described(b)}` : ''; };

/** Counts by reading the folders alone, so that robocopy's own count has something to be held against. */
function count(dir, each = null) {
  const n = { files: 0, dirs: 0, links: [] };
  const stack = [''];
  while (stack.length) {
    const at = stack.pop();
    for (const e of fs.readdirSync(path.join(dir, at), { withFileTypes: true })) {
      const rel = path.join(at, e.name);
      if (e.isSymbolicLink()) n.links.push(path.join(dir, rel));
      else if (e.isDirectory()) { n.dirs++; stack.push(rel); } else { n.files++; if (each) each(rel); }
    }
  }
  return n;
}

const freeSpace = (dir) => { const s = fs.statfsSync(path.parse(dir).root); return Number(s.bavail) * Number(s.bsize); };
const fits = (free, need) => free >= need * 1.1;

// ---------- robocopy ----------

// /IT: a file that differs only in its attributes counts as different.
const ROBO = ['/E', '/COPY:DAT', '/DCOPY:DAT', '/IT', '/MT:16', '/R:2', '/W:2', '/BYTES', '/NFL', '/NDL', '/NP', '/NJH'];
const roboFailed = (code) => code === null || code >= 8;

/** The rows of the closing table (folders, files, bytes), read by their shape: the words are in Windows' language. */
function table(text) {
  const rows = text.split(/\r?\n/).map((l) => /^[^:]+:((?:\s+\d+){6})\s*$/.exec(l)).filter(Boolean)
    .map((m) => { const [total, copied, skipped, mismatch, failed, extras] = m[1].trim().split(/\s+/).map(Number); return { total, copied, skipped, mismatch, failed, extras }; });
  if (rows.length < 3) throw new Stop(`robocopy's table could not be read:\n${text.trim().slice(-800)}`);
  return { dirs: rows[0], files: rows[1], bytes: rows[2] };
}

/** What robocopy would do, without doing it. */
const wouldCopy = (from, to, extra = [], drop = []) => {
  const r = spawnSync('robocopy.exe', [from, to, '/L', ...ROBO.filter((a) => !drop.includes(a)), ...extra], { encoding: 'utf8', windowsHide: true, maxBuffer: 1 << 28 });
  if (roboFailed(r.status)) throw new Stop(`robocopy failed (exit ${r.status}):\n${(r.stdout || '').trim().slice(-1200)}`);
  return { exit: r.status, text: r.stdout };
};
const listed = (from, to) => wouldCopy(from, to, ['/NJS', '/FP', '/NS'], ['/NFL', '/BYTES']).text.split(/\r?\n/).map((l) => l.trim()).filter(Boolean);

/** What the unfinished copy has and the old folder no longer: { rel, files }, a folder that is gone counted with all in it. */
function extras(from, to) {
  const found = [];
  const stack = [''];
  while (stack.length) {
    const at = stack.pop();
    for (const e of fs.readdirSync(path.join(to, at), { withFileTypes: true })) {
      const rel = path.join(at, e.name);
      const here = lstat(path.join(from, rel));
      const dir = e.isDirectory();
      if (!here || here.isDirectory() !== dir) found.push({ rel: dir ? `${rel}${path.sep}` : rel, files: dir ? count(path.join(to, rel)).files : 1 });
      else if (dir) stack.push(rel);
    }
  }
  return found;
}
const extrasText = (list) => `${list.reduce((n, x) => n + x.files, 0)} files in ${list.length} places`;
const extrasLines = (list) => list.map((x) => (x.rel.endsWith(path.sep) ? `${x.rel} (${x.files} files)` : x.rel));

function copy(from, to, bytes, purge, say) {
  return new Promise((resolve, reject) => {
    const start = freeSpace(to);
    const child = spawn('robocopy.exe', [from, to, ...ROBO, ...(purge ? ['/PURGE'] : [])], { windowsHide: true, stdio: ['ignore', 'pipe', 'pipe'] });
    let text = '';
    child.stdout.on('data', (d) => { text += d; });
    child.stderr.on('data', (d) => { text += d; });
    const clock = setInterval(() => say(`   about ${gb(Math.max(0, start - freeSpace(to)))} of ${gb(bytes)} copied`), 15000);
    child.on('error', (e) => { clearInterval(clock); reject(new Stop(`robocopy could not start: ${e.message}`)); });
    child.on('close', (code) => {
      clearInterval(clock);
      if (roboFailed(code)) reject(new Stop(`robocopy could not copy everything (exit ${code}). A file that a program holds open is the usual reason:\n${text.trim().slice(-1200)}`));
      else resolve(table(text));
    });
  });
}

/** What differs between the two sides in names, sizes, times and attributes, as lines to read; none means nothing. */
function compare(from, to) {
  const problems = [];
  const a = count(from);
  const b = count(to);
  if (a.files !== b.files) problems.push(`${a.files} files here, ${b.files} there`);
  if (a.dirs !== b.dirs) problems.push(`${a.dirs} folders here, ${b.dirs} there`);
  if (b.links.length) problems.push(`${b.links.length} links there, such as ${b.links[0]}`);
  const r = wouldCopy(from, to);
  const t = table(r.text);
  if (t.files.total !== a.files) problems.push(`robocopy sees ${t.files.total} files, the folders hold ${a.files}`);
  if (r.exit !== 0 || t.files.copied || t.files.mismatch || t.files.extras || t.dirs.extras) {
    problems.push(`robocopy finds a difference (exit ${r.exit}): ${listed(from, to).slice(0, 10).join(' | ') || 'none listed'}`);
  }
  return { problems, files: a.files, dirs: a.dirs, bytes: t.bytes.total };
}

// ---------- every byte ----------

function sameBytes(a, b, bufferA, bufferB) {
  const fa = fs.openSync(a, 'r');
  try {
    const fb = fs.openSync(b, 'r');
    try {
      for (;;) {
        const n = fs.readSync(fa, bufferA, 0, bufferA.length, null);
        let m = 0;
        while (m < n) { const got = fs.readSync(fb, bufferB, m, n - m, null); if (!got) return false; m += got; }
        if (!n) return fs.readSync(fb, bufferB, 0, 1, null) === 0;
        if (!bufferA.subarray(0, n).equals(bufferB.subarray(0, n))) return false;
      }
    } finally { fs.closeSync(fb); }
  } finally { fs.closeSync(fa); }
}

/** Files whose content differs, which sizes and times can't show: a power cut can leave a file of zeros with both right. */
function compareContent(from, to, say = () => {}) {
  const threads = Math.min(8, Math.max(2, os.availableParallelism() - 2));
  const parts = Array.from({ length: threads }, () => []);
  let i = 0;
  count(from, (rel) => parts[i++ % threads].push(rel));
  const done = new Int32Array(new SharedArrayBuffer(4));
  const clock = setInterval(() => say(`   ${Atomics.load(done, 0)} of ${i} files read`), 30000);
  return Promise.all(parts.map((files) => new Promise((resolve, reject) => {
    const w = new Worker(__filename, { workerData: { movePrism: true, from, to, files, done } });
    let result = null;
    w.on('message', (m) => { result = m; });
    w.on('error', reject);
    w.on('exit', () => (result ? resolve(result) : reject(new Stop('a thread that compares files ended early'))));
  }))).then((all) => { if (Atomics.load(done, 0) !== i) throw new Stop(`only ${Atomics.load(done, 0)} of ${i} files were compared`); return all.flat(); })
    .finally(() => clearInterval(clock));
}

if (!isMainThread && workerData && workerData.movePrism) {
  const { from, to, files, done } = workerData;
  const [a, b] = [Buffer.allocUnsafe(1 << 20), Buffer.allocUnsafe(1 << 20)];
  const different = [];
  for (const rel of files) {
    try { if (!sameBytes(path.join(from, rel), path.join(to, rel), a, b)) different.push({ rel }); } catch (e) { different.push({ rel, unread: e.code || e.message }); }
    Atomics.add(done, 0, 1);
  }
  parentPort.postMessage(different);
}

// ---------- rights ----------

const RIGHTS = `$rules = (Get-Acl -LiteralPath $env:MOVE_FROM).GetAccessRules($true,$true,[Security.Principal.SecurityIdentifier]);`;

/** The new folder gets the old one's rights and takes none from its drive: Prism's folder holds the sign-in. */
function giveRights(from, to) {
  ps(`${RIGHTS} $acl = New-Object Security.AccessControl.DirectorySecurity; $acl.SetAccessRuleProtection($true,$false);
    foreach ($r in $rules) { $acl.AddAccessRule((New-Object Security.AccessControl.FileSystemAccessRule($r.IdentityReference,$r.FileSystemRights,'ContainerInherit,ObjectInherit','None',$r.AccessControlType))) };
    (New-Object IO.DirectoryInfo $env:MOVE_TO).SetAccessControl($acl)`, { MOVE_FROM: from, MOVE_TO: to });
}

const who = (dir) => ps(`${RIGHTS} ($rules | ForEach-Object { "$($_.IdentityReference) $($_.AccessControlType)" } | Sort-Object -Unique) -join '; '`, { MOVE_FROM: dir });

// ---------- git ----------

/** The repositories among the instances, each with git's records of its worktrees: { record, tree }. */
function repositories(data) {
  const found = [];
  const instances = path.join(data, 'instances');
  if (!fs.existsSync(instances)) return found;
  for (const e of fs.readdirSync(instances, { withFileTypes: true })) {
    const dir = path.join(instances, e.name);
    if (!e.isDirectory() || !fs.existsSync(path.join(dir, '.git', 'HEAD'))) continue;
    const records = path.join(dir, '.git', 'worktrees');
    const trees = !fs.existsSync(records) ? [] : fs.readdirSync(records).map((n) => path.join(records, n))
      .filter((record) => fs.existsSync(path.join(record, 'gitdir')))
      .map((record) => ({ record, tree: path.dirname(path.resolve(record, fs.readFileSync(path.join(record, 'gitdir'), 'utf8').trim())) }));
    found.push({ dir, trees });
  }
  return found;
}

/** A worktree has a file named .git. A folder of that name is a repository of its own, made where a worktree used to be. */
const isWorktree = (tree) => { const s = lstat(path.join(tree, '.git')); return Boolean(s && s.isFile()); };

/** Full paths into a folder that stand in git's settings, those of each worktree included: { file, key, value, once }. */
function settingsInto(dir, folder) {
  const found = [];
  const records = path.join(dir, '.git', 'worktrees');
  const files = [path.join(dir, '.git', 'config'), path.join(dir, '.git', 'config.worktree'),
    ...(fs.existsSync(records) ? fs.readdirSync(records).map((n) => path.join(records, n, 'config.worktree')) : [])].filter((f) => fs.existsSync(f));
  for (const file of files) {
    const r = git(dir, 'config', '--file', file, '--list', '-z');
    if (!r.ok) { found.push({ file, key: `git can not read it (${r.err})` }); continue; }
    const all = r.out.split('\0').filter(Boolean).map((l) => { const at = l.indexOf('\n'); return [l.slice(0, at), l.slice(at + 1)]; });
    for (const [key, value] of all) {
      if (path.isAbsolute(value) && inside(value, folder)) found.push({ file, key, value, once: all.filter(([k]) => k === key).length === 1 });
    }
  }
  return found;
}

/** What it can not change it logs; strays() names it then, now and on every later start. */
function repointSettings(dir, from, to, say, log) {
  let changed = 0;
  for (const { file, key, value, once } of settingsInto(dir, from)) {
    if (!value) continue;
    const r = once ? git(dir, 'config', '--file', file, key, slash(path.join(to, path.relative(from, path.resolve(value))))) : { ok: false, err: 'it has several values' };
    if (r.ok) changed++; else log(`${file}: ${key} could not be changed: ${r.err}`);
  }
  if (changed) say(`   ${path.basename(dir)}: ${changed} of git's settings have the new place`);
}

/** What in git still leads elsewhere: worktrees whose two pointers, read as text, don't name each other at the place where the data is now, and settings. */
function strays(data, elsewhere) {
  const bad = [];
  for (const { dir, trees } of repositories(data)) {
    for (const { file, key, value } of settingsInto(dir, elsewhere)) bad.push(`${file}: ${key}${value ? ` still says "${value}"` : ''}`);
    for (const { record, tree } of trees) {
      const file = path.join(tree, '.git');
      if (inside(tree, elsewhere)) {
        const moved = path.join(data, path.relative(elsewhere, tree));
        if (isWorktree(moved)) bad.push(`${path.join(record, 'gitdir')} should say "${slash(moved)}/.git", but names the other place`);
        continue; // a worktree that is at neither place was gone before
      }
      if (!isWorktree(tree)) continue;
      let text = '';
      try { text = fs.readFileSync(file, 'utf8'); } catch (e) { bad.push(`${file} can not be read (${e.code})`); continue; }
      const m = /^gitdir: (.*)$/m.exec(text);
      const points = m ? path.resolve(tree, m[1].trim()) : '';
      if (!points || inside(points, elsewhere) || !same(real(points), real(record))) bad.push(`${file} should say "gitdir: ${slash(record)}", but says "${m ? m[1].trim() : 'nothing git can read'}"`);
      else if (git(tree, 'rev-parse', '--is-inside-work-tree').out !== 'true') bad.push(`git does not work in ${tree} (repository ${dir})`);
    }
  }
  return bad;
}

/** Writes the place where the data is now (`to`) into git's records, and gives what is still wrong as a list. */
function repairWorktrees(from, to, say, log) {
  for (const { dir, trees } of repositories(to)) {
    repointSettings(dir, from, to, say, log);
    const now = trees.map(({ tree }) => (inside(tree, from) ? path.join(to, path.relative(from, tree)) : tree));
    const there = now.filter(isWorktree);
    // A few at a time: Windows allows a command line of 32,767 characters.
    for (let i = 0; i < there.length; i += 40) {
      const r = git(dir, 'worktree', 'repair', ...there.slice(i, i + 40));
      log(`git worktree repair in ${dir}: ${r.ok ? 'done' : 'FAILED'}\n${r.out}\n${r.err}`);
    }
    say(`   ${path.basename(dir)}: ${there.length} worktrees repaired, ${now.length - there.length} whose folder was already gone`);
  }
  return strays(to, from);
}

// ---------- settings ----------

/** JavaPath lines that point into the folder. Other lines that name it are told, not changed. */
function settings(from, to, say) {
  const problems = [];
  const instances = path.join(to, 'instances');
  const files = [path.join(to, 'prismlauncher.cfg'), ...(fs.existsSync(instances) ? fs.readdirSync(instances).map((n) => path.join(instances, n, 'instance.cfg')) : [])];
  const old = `${slash(path.resolve(from))}/`.toLowerCase();
  for (const file of files.filter((f) => fs.existsSync(f))) {
    const lines = fs.readFileSync(file, 'latin1').split('\n'); // byte for byte, whatever the encoding
    let changed = 0;
    for (let i = 0; i < lines.length; i++) {
      const m = /^([^=]+)=(.*)$/s.exec(lines[i]);
      const value = m ? slash(m[2]).split('//').join('/') : '';
      const at = value.toLowerCase().indexOf(old);
      if (at < 0) continue;
      if (m[1] === 'JavaPath' && at === 0) { lines[i] = `JavaPath=${slash(path.resolve(to))}/${value.slice(old.length)}`; changed++; }
      else say(`   ${path.relative(to, file)}: "${m[1]}" still names the old folder; the link there keeps it working`);
    }
    if (!changed) continue;
    try {
      fs.accessSync(file, fs.constants.W_OK);
      fs.writeFileSync(`${file}.new`, lines.join('\n'), 'latin1');
      fs.renameSync(`${file}.new`, file);
      say(`   ${path.relative(to, file)}: JavaPath has the new place`);
    } catch (e) { problems.push(`${file}: JavaPath could not be changed (${e.code}); the link at the old place keeps it working`); }
  }
  return problems;
}

const setVariable = (name, value) => ps(`[Environment]::SetEnvironmentVariable($env:MOVE_NAME, $(if ($env:MOVE_VALUE) { $env:MOVE_VALUE } else { $null }), 'User')`, { MOVE_NAME: name, MOVE_VALUE: value || '' });

// ---------- the move ----------

function dryRun(c) {
  const at = standing(c, readRecord(c.record));
  const say = console.log;
  say(`Dry run: nothing is changed.\n  from ${c.from}\n  to   ${c.to}\n  state: ${at}`);
  if (at === 'fresh' || at === 'copying') {
    const n = count(c.from);
    const t = table(wouldCopy(c.from, c.to).text);
    say(`  ${n.files} files in ${n.dirs} folders, ${gb(t.bytes.total)}, of which ${gb(t.bytes.copied)} still to copy; ${gb(freeSpace(c.to))} free there`);
    if (!fits(freeSpace(c.to), t.bytes.copied)) say('  IN THE WAY: not enough space there');
    if (n.links.length) say(`  IN THE WAY: ${n.links.length} links inside, such as ${n.links.slice(0, 3).join(', ')}`);
    if (t.files.extras || t.dirs.extras) say(`  IN THE WAY: ${extrasText(extras(c.from, c.to))} of the unfinished copy are gone from the old folder since (--purge takes them out)`);
    say(`  rights to carry over: ${who(c.from)}`);
  }
  for (const r of repositories(at === 'fresh' || at === 'copying' ? c.from : c.to)) say(`  ${path.basename(r.dir)}: a repository with ${r.trees.length} worktrees, ${r.trees.filter((t) => inside(t.tree, c.from) || inside(t.tree, c.to)).length} of them inside`);
  if (c.standsInside) say(`  IN THE WAY: ${c.standsInside}`);
  const closing = inTheWay(c);
  if (closing) say(`  IN THE WAY: ${closing}`);
  say(`Steps: ${STEPS.filter((s) => !s.endsWith('ing')).join(', ')}. Start it with --go to do them.`);
  return 0;
}

/** The script may lie in the folder that it moves: it goes on from a copy beside it, which is still there after a stop. */
function fromBeside(c) {
  fs.mkdirSync(c.tool, { recursive: true });
  for (const f of ['move-prism.js', 'prism-data.js']) fs.copyFileSync(path.join(__dirname, f), path.join(c.tool, f));
  const { o } = c;
  const r = spawnSync(process.execPath, [path.join(c.tool, 'move-prism.js'), '--from', c.from, '--to', c.to, '--variable', o.variable, '--go', ...(o.purge ? ['--purge'] : []), ...(o.stopAfter ? ['--stop-after', o.stopAfter] : [])], { stdio: 'inherit' });
  return r.status === null ? 1 : r.status;
}

/**
 * By the old path nobody can write any more, so what was saved during the comparison shows now. In the same run the
 * folder gets its name back, to be copied again. After a crash somebody may have worked in the new one: then nothing is changed.
 */
function lookAgain({ from, to, old }, sameRun, record) {
  const { problems } = compare(old, to);
  if (!problems.length) return;
  const what = `\n  ${problems.join('\n  ')}`;
  let back = false;
  if (sameRun) try { fs.renameSync(old, from); back = true; } catch { /* a program has it open: as after a crash */ }
  if (back) {
    record('copying');
    throw new Stop(`something was written to ${from} while it was compared. The folder has its name back; close what wrote there and start this again:${what}`);
  }
  throw new Stop(`${old} and ${to} differ, and nothing is changed. If nobody has worked in ${to}, something was saved just before the rename: give ${old} its name ${path.basename(from)} back and start this again. `
    + `If somebody has, look at both sides first: starting again would copy the old files over that work:${what}`);
}

async function go(c) {
  const { from, to, old, o, say, done } = c;
  let at = standing(c, readRecord(c.record));
  const again = at === 'renaming';
  if (at === 'fresh' || at === 'copying') {
    if (!fs.existsSync(path.join(from, 'instances')) || !fs.existsSync(path.join(from, 'prismlauncher.cfg'))) throw new Stop(`${from} does not look like Prism's data folder`);
    if (inside(__dirname, from)) return fromBeside(c);
  }
  const closing = inTheWay(c);
  if (closing) throw new Stop(closing);
  const record = (phase, more = {}) => writeRecord(c.record, { from, to, ...more, phase, at: new Date().toISOString() });

  if (at === 'fresh' || at === 'copying') {
    const n = count(from);
    if (n.links.length) throw new Stop(`${n.links.length} links inside, such as ${n.links.slice(0, 3).join(', ')}: robocopy would copy what they point to`);
    const plan = table(wouldCopy(from, to).text);
    if (at === 'copying' && (plan.files.extras || plan.dirs.extras)) {
      const gone = extras(from, to);
      c.log(`gone from ${from} since the copy was begun: ${extrasText(gone)}\n${extrasLines(gone).join('\n')}`);
      if (!o.purge) {
        throw new Stop(`since the copy was begun, ${extrasText(gone)} went from ${from} that the unfinished copy still has, which may be the last one of them (all are in the log):\n  ${extrasLines(gone).slice(0, 10).join('\n  ')}\n`
          + 'If they were meant to go, start this again with --purge as well: it takes them out of the copy');
      }
      say(`Taking ${extrasText(gone)} out of the unfinished copy, as asked`);
    }
    if (!fits(freeSpace(to), plan.bytes.copied)) throw new Stop(`not enough space on ${path.parse(to).root} for ${gb(plan.bytes.copied)}`);
    record('copying');
    say(`${at === 'fresh' ? 'Moving' : 'Going on with'} ${from} to ${to}: ${n.files} files, ${gb(plan.bytes.total)}`);
    fs.mkdirSync(to, { recursive: true });
    giveRights(from, to);
    if (who(from) !== who(to)) throw new Stop(`the rights differ: ${who(from)} here, ${who(to)} there`);
    say(`1. ${to} has the old folder's rights`);
    done('rights');
    say(`2. Copying ${gb(plan.bytes.copied)}`);
    const t = await copy(from, to, plan.bytes.copied, o.purge, say);
    say(`   ${t.files.copied} files copied, ${t.files.skipped} were there already`);
    done('copy');
    say('3. Comparing both sides: names, sizes, times and attributes, then every byte');
    const d = compare(from, to);
    if (d.problems.length) throw new Stop(`the two sides differ, so nothing was renamed:\n  ${d.problems.join('\n  ')}`);
    const content = await compareContent(from, to, say);
    if (content.length) {
      const wrong = content.filter((f) => !f.unread);
      for (const f of wrong) fs.rmSync(path.join(to, f.rel)); // out of the unfinished copy, so that the next start copies them
      throw new Stop(`${wrong.length} files differ in their content and ${content.length - wrong.length} could not be read, so nothing was renamed. The wrong copies are removed; start this again:\n  ${content.slice(0, 20).map((f) => (f.unread ? `${f.rel} (${f.unread})` : f.rel)).join('\n  ')}`);
    }
    say(`   the same: ${d.files} files in ${d.dirs} folders, ${gb(d.bytes)}`);
    done('compare');
    const late = inTheWay(c);
    if (late) throw new Stop(`nothing was renamed; ${late}`);
    record('renaming');
    try { fs.renameSync(from, old); } catch (e) {
      record('copying');
      throw new Stop(`${from} can't be renamed (${e.code}): some program still has it open. Nothing is changed there; close it and start this again. ${EXPLORER}`);
    }
    done('renaming');
    at = 'renaming';
  }
  if (at === 'renaming') {
    lookAgain(c, !again, record);
    record('renamed');
    say(`4. The old folder is now ${old}, and nothing was written to it in the meantime`);
    done('rename');
    at = 'renamed';
  }
  if (at === 'renamed') {
    say("5. Git's worktrees");
    for (const p of repairWorktrees(from, to, say, c.log)) say(`   LOOK AT ${p}`);
    done('worktrees');
    fs.symlinkSync(to, from, 'junction');
    done('linking');
    if (!same(real(from), real(to))) throw new Stop(`the link at ${from} does not lead to ${to}`);
    say(`6. A link at the old place leads to ${to}`);
  }
  record('linked');
  done('link');
  say('7. Settings that hold the old path');
  const problems = settings(from, to, say);
  done('settings');
  if (o.variable) setVariable(o.variable, to);
  say(o.variable ? `8. The user variable ${o.variable} is ${to}` : '8. No variable set, as asked');
  done('variable');
  // Looked at on every start, so that a problem can't be forgotten once the link hides it.
  problems.push(...strays(to, from));
  record('done', { problems });
  for (const p of problems) say(`   LOOK AT ${p}`);
  say(problems.length ? `Moved, but ${problems.length} things need a look (above and in ${c.logFile}).` : `Moved. Programs started from now on see the new place, and the link leads the ones that were open meanwhile to it, this window included. ${old} is untouched.`);
  return problems.length ? 1 : 0;
}

function undo(c) {
  const { from, to, old, o, say, done } = c;
  const r = readRecord(c.record);
  if (!r) throw new Stop(`no move is on record in ${c.record}: nothing to undo`);
  if (!same(r.to, to)) throw new Stop(`a move to ${r.to} is on record in ${c.record}`);
  const at = lstat(from);
  const link = Boolean(at && at.isSymbolicLink());
  if (r.phase !== 'undoing') {
    if (at && !link && !lstat(old)) throw new Stop(`${from} was not renamed, so there is nothing to undo. ${to} is ${r.phase === 'copying' || r.phase === 'renaming' ? 'an unfinished copy, which you can remove' : 'where the work since the move is'}`);
    if (!lstat(old)) throw new Stop(`${old} is gone, so there is nothing to put back`);
  }
  if (at && !link && lstat(old)) throw new Stop(`${from} is a real folder again, made by some program since the move. Give it another name and start this again`);
  if (!at && !lstat(old)) throw new Stop(`neither ${from} nor ${old} is there`);
  if (link && !same(fs.readlinkSync(from), to)) throw new Stop(`${from} is a link to ${fs.readlinkSync(from)}, not to ${to}: this script did not make it`);
  const closing = inTheWay(c);
  if (closing) throw new Stop(closing);
  writeRecord(c.record, { ...r, phase: 'undoing', at: new Date().toISOString() }); // from here on, no start copies anything
  if (link) fs.rmdirSync(from); // takes the link away, never what it leads to
  done('undo-link');
  if (lstat(old)) {
    try { fs.renameSync(old, from); } catch (e) {
      if (link) { fs.symlinkSync(to, from, 'junction'); writeRecord(c.record, r); }
      throw new Stop(`${old} can't be renamed (${e.code}): some program has it open. ${link ? 'The link is back, so everything works as before; ' : ''}close it and start this again. ${EXPLORER}`);
    }
  }
  say(`${from} is the old folder again`);
  done('undo-rename');
  if (o.variable) { setVariable(o.variable, null); say(`The user variable ${o.variable} is gone`); }
  done('undo-variable');
  const problems = repairWorktrees(to, from, say, c.log);
  for (const p of problems) say(`   LOOK AT ${p}`);
  say(`Work done since the move is only in ${to}, which stays as it is. To move again, give that folder another name first.`);
  fs.renameSync(c.record, `${c.record}.undone-${Date.now()}`);
  return problems.length ? 1 : 0;
}

async function main(argv) {
  const o = parseArgs(argv);
  if (process.platform !== 'win32') throw new Stop('this script is for Windows');
  const c = { ...folders(o), o };
  c.standsInside = inside(process.cwd(), c.from) ? `this window stands in ${process.cwd()}, a folder that must be renamed: go elsewhere first (cd \\)` : '';
  process.chdir(path.parse(c.from).root);
  if (!o.undo && !fs.existsSync(path.dirname(c.to))) throw new Stop(`${path.dirname(c.to)} does not exist`);
  if (!o.go && !o.undo) return dryRun(c);
  if (c.standsInside) throw new Stop(c.standsInside);

  c.log = (line) => fs.appendFileSync(c.logFile, `${new Date().toISOString()} ${line}\n`);
  c.say = (line) => { console.log(line); c.log(line); };
  c.done = (step) => { c.log(`step done: ${step}`); if (o.stopAfter === step) throw new Stop(`stopped after "${step}", as asked`); };
  try {
    return o.undo ? undo(c) : await go(c);
  } catch (e) {
    if (!lstat(c.record)) throw e; // refused before anything was begun
    c.log(`STOPPED: ${e instanceof Stop ? e.message : e.stack}`);
    const beside = path.join(c.tool, 'move-prism.js');
    const script = fs.existsSync(beside) ? beside : __filename;
    const rest = o.variable === VARIABLE ? '' : ` --variable "${o.variable}"`;
    e.message += `\nThe log: ${c.logFile}\nTo go on: node "${script}" --from "${c.from}" --to "${c.to}"${rest} ${o.undo ? '--undo' : '--go'}`;
    throw e;
  }
}

module.exports = { STEPS, UNDO_STEPS, Stop, blockers, compare, compareContent, count, extras, fits, folders, lookAgain, main, parseArgs, repositories, roboFailed, settings, standing, strays, table, who };

if (isMainThread && require.main === module) {
  main(process.argv.slice(2)).then((code) => { process.exitCode = code; }, (e) => {
    console.error(e instanceof Stop ? `STOPPED: ${e.message}` : `STOPPED by an error that was not foreseen: ${e.message}\n${e.stack}`);
    process.exitCode = 1;
  });
}
