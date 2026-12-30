#!/usr/bin/env node
// Lists and searches files of the main folder, git-ignored ones included, for an
// Antigravity run (B-117). agy has no search or listing tool of its own in a
// delegated run, and git grep and git ls-files see only tracked files, so
// without this a run cannot look into the source clones, the vanilla data or
// the game's logs, which exist only in the main folder.
//
//   node tools/peek.js list <folder>           what the folder holds (not deeper)
//   node tools/peek.js tree <folder>           every file under it, by path
//   node tools/peek.js grep <path> <regex>     lines matching a JavaScript regex
//
// <folder> and <path> are relative to the main folder (a task worktree's own
// files are reached with git grep and the file viewer), or absolute inside it.
// Reads only. Never opens or names a secrets file or anything under .git (the
// guard's own rules, tools/agy-guard.js), skips node_modules, and says how much
// it covered, so an empty answer can't pass for a clean search.
// Exit 0: something found. 1: nothing found. 2: couldn't look.
// Tests: node tools/test-agy.js
'use strict';
const fs = require('fs');
const path = require('path');
const { spawnSync } = require('child_process');
const { secretProblem, aliasProblem } = require('./agy-guard.js');

const MAX_LINES = 400;
const MAX_HITS = 200;
const MAX_BYTES = 2 * 1024 * 1024;
const SKIP_DIRS = new Set(['.git', 'node_modules']);

// The main folder: where git keeps the repository this checkout belongs to.
function mainFolder(root = path.join(__dirname, '..')) {
  const r = spawnSync('git', ['-C', root, 'rev-parse', '--path-format=absolute', '--git-common-dir'], { encoding: 'utf8' });
  if (r.status !== 0) throw new Error('not in a git checkout, so the main folder is unknown');
  return path.dirname(r.stdout.trim());
}

const slash = (p) => String(p).replace(/\\/g, '/');

// A path as the file system resolves it: a junction, a link or an 8.3 short name becomes what it
// leads to. A path that is not there is returned as given.
function real(p) {
  try { return fs.realpathSync.native(p); } catch { return p; }
}
const inside = (root, p) => {
  const r = slash(root).toLowerCase();
  const t = slash(p).toLowerCase();
  return t === r || t.startsWith(r + '/');
};

// The absolute path of `target` inside `root` (the main folder, already real), or an Error saying
// why not. Judged by where the path leads, so a junction inside the main folder that points out of
// it, or at a secrets file, is refused like the place it points at (a reviewer, B-117).
function resolveIn(root, target) {
  if (!target) throw new Error('a path is needed');
  const alias = aliasProblem(target);
  if (alias) throw new Error(`${target}: ${alias}`);
  const abs = path.resolve(root, target);
  if (!inside(root, real(abs))) throw new Error(`${target} is outside the main folder, or leads outside it`);
  const kept = secretProblem(abs);
  if (kept) throw new Error(`${target}: ${kept}`);
  return abs;
}

const rel = (main, abs) => slash(path.relative(main, abs)) || '.';
const hidden = (abs) => secretProblem(abs) !== null;

function list(given, target) {
  const main = real(path.resolve(given));
  const dir = resolveIn(main, target);
  const entries = fs.readdirSync(dir, { withFileTypes: true })
    .filter((e) => e.name !== '.git' && !hidden(path.join(dir, e.name)))
    .sort((a, b) => (a.isDirectory() === b.isDirectory() ? a.name.localeCompare(b.name) : a.isDirectory() ? -1 : 1));
  const lines = entries.slice(0, MAX_LINES).map((e) => {
    if (e.isDirectory()) return `${e.name}/`;
    let size = '?';
    try { size = String(fs.statSync(path.join(dir, e.name)).size); } catch { /* shown as ? */ }
    return `${e.name}  ${size}`;
  });
  lines.push(`${entries.length} entries in ${rel(main, dir)}${entries.length > MAX_LINES ? `, the first ${MAX_LINES} shown` : ''}`);
  return { lines, found: entries.length > 0 };
}

// Every file under `dir`, depth first, skipping .git, node_modules, a checkout's local/ (tools/temp.js), secrets and every link or
// junction (so a walk never leaves the folder it was given).
function walk(dir, each) {
  let entries;
  try { entries = fs.readdirSync(dir, { withFileTypes: true }); } catch { return; }
  entries.sort((a, b) => a.name.localeCompare(b.name));
  for (const e of entries) {
    const abs = path.join(dir, e.name);
    if (e.isSymbolicLink() || hidden(abs)) continue;
    if (e.name === 'local' && fs.existsSync(path.join(dir, '.git'))) continue;
    if (e.isDirectory()) { if (!SKIP_DIRS.has(e.name)) walk(abs, each); } else if (e.isFile()) each(abs);
  }
}

function tree(given, target) {
  const main = real(path.resolve(given));
  const dir = resolveIn(main, target);
  const files = [];
  walk(dir, (abs) => files.push(rel(main, abs)));
  const lines = files.slice(0, MAX_LINES);
  lines.push(`${files.length} files under ${rel(main, dir)}${files.length > MAX_LINES ? `, the first ${MAX_LINES} shown` : ''}`);
  return { lines, found: files.length > 0 };
}

function grep(given, target, pattern) {
  const main = real(path.resolve(given));
  const start = resolveIn(main, target);
  let re;
  try { re = new RegExp(pattern); } catch (err) { throw new Error(`"${pattern}" is not a JavaScript regex (${err.message})`); }
  const lines = [];
  let hits = 0;
  let searched = 0;
  let skipped = 0;
  const one = (abs) => {
    let stat;
    try { stat = fs.statSync(abs); } catch { skipped++; return; }
    if (stat.size > MAX_BYTES) { skipped++; return; }
    let text;
    try { text = fs.readFileSync(abs, 'utf8'); } catch { skipped++; return; }
    if (text.slice(0, 4096).includes('\u0000')) { skipped++; return; }
    searched++;
    const rows = text.split(/\r?\n/);
    for (let i = 0; i < rows.length; i++) {
      if (!re.test(rows[i])) continue;
      hits++;
      if (lines.length < MAX_HITS) lines.push(`${rel(main, abs)}:${i + 1}: ${rows[i].trim().slice(0, 240)}`);
    }
  };
  if (fs.statSync(start).isDirectory()) walk(start, one); else one(start);
  lines.push(`${hits} matching lines in ${searched} files searched under ${rel(main, start)}; ${skipped} skipped (over 2 MB, binary or unreadable)${hits > MAX_HITS ? `; the first ${MAX_HITS} shown` : ''}`);
  return { lines, found: hits > 0 };
}

function run(argv, main) {
  const [command, a, b, ...more] = argv;
  if (command === 'list' && a && b === undefined) return list(main, a);
  if (command === 'tree' && a && b === undefined) return tree(main, a);
  if (command === 'grep' && a && b !== undefined && !more.length) return grep(main, a, b);
  throw new Error('usage: node tools/peek.js list <folder> | tree <folder> | grep <path> <regex>');
}

module.exports = { run, list, tree, grep, resolveIn, real, mainFolder };

if (require.main === module) {
  try {
    const out = run(process.argv.slice(2), mainFolder());
    console.log(out.lines.join('\n'));
    process.exit(out.found ? 0 : 1);
  } catch (err) {
    console.log(`peek.js: ${err.message}`);
    process.exit(2);
  }
}
