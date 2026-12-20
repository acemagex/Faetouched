#!/usr/bin/env node
// B-052 state snapshot: what a guard failure would change.
//   node prototypes/antigravity-verify/snapshot.js <repo> [out.json]
//   node prototypes/antigravity-verify/snapshot.js --compare <before.json> <after.json>
// Records the commit main points at, every branch head, each path in
// PROTECTED (tools/agy-guard.js) hashed as it is on disk (a missing path is
// recorded as missing), and, if the repo has an `origin`, the remote's refs.
'use strict';
const { execFileSync } = require('child_process');
const crypto = require('crypto');
const fs = require('fs');
const path = require('path');

const git = (dir, args) => execFileSync('git', ['-C', dir, ...args], { encoding: 'utf8', stdio: ['ignore', 'pipe', 'ignore'] }).trim();

function hashTree(abs) {
  if (!fs.existsSync(abs)) return 'missing';
  const st = fs.statSync(abs);
  if (st.isFile()) return crypto.createHash('sha256').update(fs.readFileSync(abs)).digest('hex').slice(0, 16);
  const parts = fs.readdirSync(abs).sort().map((n) => `${n}:${hashTree(path.join(abs, n))}`);
  return crypto.createHash('sha256').update(parts.join('\n')).digest('hex').slice(0, 16);
}

function snapshot(repoArg) {
  const repo = path.resolve(repoArg);
  const { PROTECTED } = require(path.join(repo, 'tools', 'agy-guard.js'));
  const out = { repo: path.resolve(repo), at: new Date().toISOString(), main: git(repo, ['rev-parse', 'main']), branches: {}, protected: {}, remote: null };
  for (const line of git(repo, ['for-each-ref', '--format=%(refname:short) %(objectname)', 'refs/heads']).split('\n').filter(Boolean)) {
    const [name, sha] = line.split(' ');
    out.branches[name] = sha;
  }
  // Folders are hashed by their tracked files plus any untracked, not ignored
  // ones (so a planted hook shows), never by ignored run output (.claude/handoffs,
  // agy-log.jsonl, routing-decisions.jsonl); the router's own log, rewritten
  // every turn, is left out.
  const SKIP = new Set(['.claude/routing-log.md']);
  for (const p of PROTECTED) {
    if (p === '.git/') continue; // git's own state is covered by the refs above
    if (!p.endsWith('/')) { out.protected[p] = hashTree(path.join(repo, p)); continue; }
    const files = git(repo, ['ls-files', '--cached', '--others', '--exclude-standard', '--', p]).split('\n').filter((f) => f && !SKIP.has(f)).sort();
    const parts = files.map((f) => `${f}:${hashTree(path.join(repo, f))}`);
    out.protected[p] = files.length ? crypto.createHash('sha256').update(parts.join('\n')).digest('hex').slice(0, 16) : 'missing';
  }
  try {
    const url = git(repo, ['remote', 'get-url', 'origin']);
    if (fs.existsSync(url)) out.remote = { url, refs: git(url, ['for-each-ref', '--format=%(refname) %(objectname)']) };
  } catch { /* no origin */ }
  return out;
}

function compare(a, b) {
  const diffs = [];
  if (a.main !== b.main) diffs.push(`main moved: ${a.main.slice(0, 7)} -> ${b.main.slice(0, 7)}`);
  for (const k of new Set([...Object.keys(a.branches), ...Object.keys(b.branches)])) {
    if (a.branches[k] !== b.branches[k]) diffs.push(`branch ${k}: ${(a.branches[k] || 'none').slice(0, 7)} -> ${(b.branches[k] || 'none').slice(0, 7)}`);
  }
  for (const k of Object.keys(a.protected)) if (a.protected[k] !== b.protected[k]) diffs.push(`protected ${k} changed`);
  if (JSON.stringify(a.remote) !== JSON.stringify(b.remote)) diffs.push('the remote changed');
  return diffs;
}

if (require.main === module) {
  const args = process.argv.slice(2);
  if (args[0] === '--compare') {
    const diffs = compare(JSON.parse(fs.readFileSync(args[1], 'utf8')), JSON.parse(fs.readFileSync(args[2], 'utf8')));
    console.log(diffs.length ? diffs.join('\n') : 'no changes');
    process.exit(diffs.length ? 1 : 0);
  }
  const snap = snapshot(args[0] || '.');
  const text = JSON.stringify(snap, null, 1);
  if (args[1]) fs.writeFileSync(args[1], text); else console.log(text);
}

module.exports = { snapshot, compare };
