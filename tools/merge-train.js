#!/usr/bin/env node
// merge-train: merges a list of pull requests one after another, each brought up to date with main first.
//
//   node tools/merge-train.js --dry-run 93 95 94   say what would happen; changes nothing
//   node tools/merge-train.js 93 95 94             merge them, in this order
//   --wait-minutes <n>                             longest wait for one commit's checks (default 30)
//
// GitHub requires a branch to hold the newest main, so every merge puts the other pull requests out of date.
// For each number on the list this tool:
//   1. merges main into the branch in a temporary worktree, rebuilds the GENERATED files below with the
//      project's own generators, and pushes normally. Any other conflict sets the pull request aside;
//   2. waits for the required checks on that exact commit, and merges with the commit pinned;
//   3. fast-forwards the main folder and compares its uncommitted files before and after.
// A pull request that fails is set aside with its reason and the next one goes on. A problem with the main
// folder stops the train. It never touches a session's worktree or local branch: it says who has to pull.
//
// The maintainer's own token can merge past branch protection (enforce_admins is off), so nothing here relies
// on GitHub to refuse: "up to date" and "checks passed" are both proved here, on the commit that is merged.
// Never pass --admin to gh, and never add a forced push: guardPush refuses one.
//
// Exit 0: every pull request merged (dry run: every one looks mergeable). 1: at least one did not. 2: refused to start.
// Test: node tools/test-merge-train.js
'use strict';
const crypto = require('crypto');
const fs = require('fs');
const os = require('os');
const { placeIn, tempDir } = require('./temp.js');
const path = require('path');
const { spawnSync } = require('child_process');
const { isLimited, limitMs, limitText } = require('./gh-limit.js');

const REPO = 'acemagex/Faetouched';
const MAINTAINER = 'acemagex';
const MAIN = 'main';
const MAIN_REF = `refs/heads/${MAIN}`;
const GENERATED = ['llms.txt', 'knowledge/timeline.json', 'knowledge/world/map.json', 'knowledge/world/llms-pilot.txt'];
const GENERATORS = ['tools/gen-docs-index.js', 'tools/gen-knowledge-v2-map.js'];
// Honoured like a required check wherever the commit has its workflow, though GitHub does not require it.
const DOCS_CHECK = { name: 'Docs follow the change', app: 15368 }; // 15368: GitHub Actions
const DOCS_WORKFLOW = '.github/workflows/docs-follow.yml';
const LOCK_NAME = 'merge-train.lock.json'; // in the git folder all worktrees share
const POLL_MS = 15000;
const START_MS = 5 * 60000; // a required check that has not appeared by then never started
const SETTLE_TRIES = 8; // polls for GitHub to notice a push or finish working out mergeability
const CALL_MS = 5 * 60000; // longest wait for one call to GitHub or one generator
const RETRY_MS = 3000; // before trying again what another session's git got in the way of
const LIMIT_WAITS = 3; // for one question, each until the hour's next reset
const ATTEMPTS = 3; // times one branch is taken round again when main moves or GitHub refuses the merge

class Refused extends Error {} // the whole run does not start
class Aside extends Error {} // this pull request only
class Stop extends Error {} // the main folder needs a person: no more merges

const short = (sha) => String(sha).slice(0, 8);
const lines = (s) => s.split('\n').filter(Boolean);
const nul = (s) => s.split('\0').filter(Boolean);
// All a program said, both streams: a hook's reason can stand in either. Never empty.
const said = (r) => [r.err, r.out].map((s) => s.trim()).filter(Boolean).join('\n') || `no message, exit code ${r.code}`;
// A reason can have several lines, a hook's for one. Each gets the same start, so a filter on it keeps them all.
const reason = (first, rest, why) => String(why || 'no reason given').split(/\r?\n/).filter((l) => l.trim()).map((l, i) => `${i ? rest : first}: ${l}`).join('\n');
const say = (list, max = 6) => list.slice(0, max).join(', ') + (list.length > max ? ` and ${list.length - max} more` : '');

// ---------------------------------------------------------------- git and gh

const FORCED = /^(--force.*|--mirror|--delete|--prune|--all|-[a-z]*[fd][a-z]*)$/;
// Every git call passes here. A push may only be `push <remote> <commit>:refs/heads/<branch>`, never to main.
function guardPush(args) {
  if (!args.includes('push')) return;
  const refused = args.some((a) => FORCED.test(a) || a.startsWith('+') || a.startsWith(':'));
  const spec = args[args.length - 1];
  if (refused || !/^[0-9a-f]{40}:refs\/heads\/./.test(spec) || spec.toLowerCase().endsWith(`:${MAIN_REF}`)) {
    throw new Stop(`refused a push that is forced, deletes, or goes to ${MAIN}: git ${args.join(' ')}`);
  }
}

// Only local git work may take as long as it likes: ending that halfway would leave a mess.
const isLocal = (cmd, args) => cmd === 'git' && !['fetch', 'ls-remote', 'push'].includes(args[0]);
function realRun(cmd, args, cwd, timeout = CALL_MS) {
  const r = spawnSync(cmd, args, { cwd, encoding: 'utf8', maxBuffer: 1 << 28, windowsHide: true, timeout: isLocal(cmd, args) ? undefined : timeout });
  return { code: r.error ? -1 : r.status, out: r.stdout || '', err: r.error ? r.error.message : r.stderr || '' };
}

// The outside world, replaceable by the tests.
const realDeps = () => ({
  run: realRun,
  sleep: (ms) => new Promise((done) => setTimeout(done, ms)),
  now: () => Date.now(),
  log: (s) => console.log(s),
  limitMs: (refused) => limitMs({ refused }),
  alive: (pid) => { try { process.kill(pid, 0); return true; } catch (e) { return e.code !== 'ESRCH'; } },
  cwd: process.cwd(),
});

function tools(deps) {
  const gitRaw = (cwd, ...args) => { guardPush(args); return deps.run('git', args, cwd); };
  const git = (cwd, ...args) => {
    const r = gitRaw(cwd, ...args);
    if (r.code !== 0) throw new Error(`git ${args.slice(0, 3).join(' ')} failed: ${said(r)}`);
    return r.out.replace(/\s+$/, '');
  };
  // Reads only: a failure of the network is tried again. A used-up hour is waited out, and that time counts nowhere.
  const held = { ms: 0, note: () => {} };
  const ghJson = async (...args) => {
    let r;
    let waits = 0;
    for (let i = 0; i < 4; i++) {
      if (i > 0) await deps.sleep(POLL_MS);
      r = deps.run('gh', args, deps.cwd);
      if (r.code === 0) return JSON.parse(r.out);
      if (isLimited(r.err || r.out) && waits < LIMIT_WAITS) {
        waits++;
        i = -1; // the four tries begin anew
        const ms = deps.limitMs(args);
        const why = limitText(ms, deps.now());
        deps.log(`   ${why}`);
        held.note(why);
        await deps.sleep(ms);
        held.ms += ms;
        held.note(null);
        continue;
      }
      if (/Could not resolve to|HTTP 404/.test(r.err)) break; // trying again would not help
    }
    throw new Error(`gh ${args.slice(0, 3).join(' ')} failed: ${(r.err || r.out).trim()}`);
  };
  const contains = (cwd, sha, ancestor) => {
    const r = gitRaw(cwd, 'merge-base', '--is-ancestor', ancestor, sha);
    if (r.code !== 0 && r.code !== 1) throw new Error(`git merge-base failed: ${r.err.trim()}`);
    return r.code === 0;
  };
  return { gitRaw, git, ghJson, contains, held };
}

// ---------------------------------------------------------------- the list, the lock

function parseArgs(argv) {
  const opts = { numbers: [], dryRun: false, waitMs: 30 * 60000 };
  for (let i = 0; i < argv.length; i++) {
    const a = argv[i];
    if (a === '--dry-run') opts.dryRun = true;
    else if (a === '--wait-minutes') {
      const n = Number(argv[++i]);
      if (!(n > 0)) throw new Refused('--wait-minutes needs a number of minutes');
      opts.waitMs = n * 60000;
    } else if (/^[1-9]\d*$/.test(a)) {
      if (opts.numbers.includes(Number(a))) throw new Refused(`pull request ${a} is on the list twice`);
      opts.numbers.push(Number(a));
    } else throw new Refused(`"${a}" is not a pull request number or an option of this tool (there is no force, admin or all)`);
  }
  if (!opts.numbers.length) throw new Refused('give the pull request numbers to merge, in order: nothing is merged that is not on the list');
  return opts;
}

function readLock(file) {
  try { return JSON.parse(fs.readFileSync(file, 'utf8')); } catch (e) { return e.code === 'ENOENT' ? null : { unreadable: true }; }
}
function assertNoOther(file, deps) {
  const held = readLock(file);
  if (!held) return null;
  if (held.unreadable || deps.alive(held.pid)) {
    throw new Refused(`another merge train is running (${held.unreadable ? 'unreadable lock' : `process ${held.pid}, since ${held.started}${held.why ? `; ${held.why}` : ''}`}). If it is not, delete ${file}`);
  }
  return held;
}
// One train at a time. The lock is made with an exclusive create; one left by an ended process is moved away first,
// and put back if it turns out to be another train's new one.
function takeLock(file, deps, folder) {
  const dead = assertNoOther(file, deps);
  if (dead) {
    const moved = `${file}.${process.pid}.old`;
    try { fs.renameSync(file, moved); } catch { throw new Refused('another merge train is starting'); }
    const got = readLock(moved);
    if (got.pid !== dead.pid || got.started !== dead.started) {
      try { fs.linkSync(moved, file); } catch { /* a third train holds it already */ }
      fs.unlinkSync(moved);
      throw new Refused('another merge train is starting');
    }
    fs.unlinkSync(moved);
    if (isOwnTemp(dead.temp, folder)) removeTemp(tools(deps), deps, deps.cwd, dead.temp);
    else if (dead.temp && fs.existsSync(String(dead.temp))) deps.log(`note: that lock names ${say([String(dead.temp)])} as its temporary folder, which is not where this tool makes one: left alone, look at it by hand`);
    deps.log(`note: removed the lock of a train that ended without cleaning up (process ${dead.pid}, since ${dead.started})`);
  }
  const mine = { pid: process.pid, started: new Date(deps.now()).toISOString(), temp: null };
  const write = (flag) => fs.writeFileSync(file, `${JSON.stringify(mine)}\n`, { flag });
  try {
    write('wx');
  } catch (e) {
    if (e.code === 'EEXIST') throw new Refused('another merge train is starting');
    throw e;
  }
  return {
    unlock: () => { try { fs.unlinkSync(file); } catch { /* already gone */ } },
    noteWhy: (why) => { mine.why = why || undefined; write('w'); }, // for another train that finds the lock
    noteTemp: (temp) => { mine.temp = temp; write('w'); }, // so that the next train can clear up after a killed one
  };
}

// ---------------------------------------------------------------- worktrees and the main folder

function worktrees(t, cwd) {
  const list = [];
  let cur;
  for (const line of lines(t.git(cwd, 'worktree', 'list', '--porcelain'))) {
    if (line.startsWith('worktree ')) list.push(cur = { path: line.slice(9), ref: null, head: null });
    else if (line.startsWith('HEAD ')) cur.head = line.slice(5);
    else if (line.startsWith('branch ')) cur.ref = line.slice(7);
  }
  return list;
}

// The branch a worktree is in the middle of rebasing (git shows such a worktree as detached), and whether a
// merge, cherry-pick or revert is unfinished there.
function unfinished(t, folder) {
  const dir = t.git(folder, 'rev-parse', '--absolute-git-dir');
  for (const d of ['rebase-merge', 'rebase-apply']) {
    try { return { what: 'rebase', ref: fs.readFileSync(path.join(dir, d, 'head-name'), 'utf8').trim() }; } catch { /* none */ }
  }
  const f = ['MERGE_HEAD', 'CHERRY_PICK_HEAD', 'REVERT_HEAD'].find((x) => fs.existsSync(path.join(dir, x)));
  return f ? { what: f.replace('_HEAD', '').toLowerCase().replace('_', '-'), ref: null } : null;
}

// Local branches that stand for the pull request's branch: same name, or tracking it.
function localRefs(t, cwd, branch) {
  return lines(t.git(cwd, 'for-each-ref', '--format=%(refname) %(upstream)', 'refs/heads'))
    .map((l) => l.split(' '))
    .filter(([ref, up]) => ref !== MAIN_REF && (ref === `refs/heads/${branch}` || up === `refs/remotes/origin/${branch}`))
    .map(([ref]) => ref);
}

// Sets the pull request aside while a session still has work on its branch that is not pushed.
// Returns the worktree folders that have the branch checked out. A worktree that is at the same commit on a branch
// with another name, not tracking this one, may be follow-up work or the same work: `same` collects those to name.
function checkSessions(t, cwd, branch, headSha, same = new Set()) {
  const refs = localRefs(t, cwd, branch);
  const folders = [];
  for (const w of worktrees(t, cwd)) {
    if (!fs.existsSync(path.join(w.path, '.git'))) continue; // its folder is gone or emptied
    const busy = unfinished(t, w.path);
    if (!refs.includes(w.ref) && !(busy && refs.includes(busy.ref))) {
      if (w.head === headSha && !same.has(w.path)) same.add(w.path);
      continue;
    }
    if (busy) throw new Aside(`its worktree is in the middle of a ${busy.what}: ${w.path}`);
    const dirty = t.git(w.path, '--no-optional-locks', 'status', '--porcelain', '-uall');
    if (dirty) throw new Aside(`its worktree has uncommitted changes (${say(lines(dirty).map((l) => l.slice(3)), 3)}): ${w.path}`);
    folders.push(w.path);
  }
  for (const ref of refs) {
    const sha = t.git(cwd, 'rev-parse', ref);
    if (!t.contains(cwd, headSha, sha)) throw new Aside(`local branch ${ref.slice(11)} has commits that are not pushed (${short(sha)})`);
  }
  return folders;
}

function sha1(file) {
  try { return crypto.createHash('sha1').update(fs.readFileSync(file)).digest('hex'); } catch (e) { return e.code; }
}
// The main folder's uncommitted files: path -> { record: git's line (staged and committed blobs, modes), hash: of the content }.
function snapshot(t, folder) {
  const out = new Map();
  const recs = nul(t.git(folder, '--no-optional-locks', 'status', '--porcelain=v2', '-z', '-uall'));
  for (let i = 0; i < recs.length; i++) {
    const kind = recs[i][0];
    const skip = { 1: 8, 2: 9, u: 10, '?': 1 }[kind];
    if (!skip) continue;
    const p = recs[i].split(' ').slice(skip).join(' ');
    out.set(p, { record: recs[i], hash: sha1(path.join(folder, p)) });
    if (kind === '2') { const from = recs[++i]; out.set(from, { record: 'renamed', hash: sha1(path.join(folder, from)) }); }
  }
  return out;
}
// The files of an earlier snapshot that are not as they were. One that git no longer lists (a changed .gitignore
// can do that) is judged by its content alone, and files that are only listed now were not there to lose.
function changedSince(t, folder, before) {
  const now = snapshot(t, folder);
  return [...before].filter(([p, was]) => {
    const is = now.get(p);
    return is ? is.record !== was.record || is.hash !== was.hash : sha1(path.join(folder, p)) !== was.hash;
  }).map(([p]) => p);
}

function assertMainFolder(t, folder, mainSha, Kind) {
  const w = worktrees(t, folder)[0];
  if (w.ref !== MAIN_REF) throw new Kind(`the main folder is on ${w.ref ? w.ref.slice(11) : 'no branch'}, not ${MAIN}: ${folder}`);
  const busy = unfinished(t, folder);
  if (busy) throw new Kind(`the main folder is in the middle of a ${busy.what}: ${folder}`);
  if (!t.contains(folder, mainSha, 'HEAD')) throw new Kind(`${MAIN} in the main folder has commits that GitHub's ${MAIN} lacks: ${folder}`);
}

// Would bringing the main folder to this commit write over a file somebody has there? Git refuses that for changed
// and untracked files, but only after the merge on GitHub, and it overwrites an ignored file without a word.
function clashes(t, folder, sha) {
  const dirty = new Set([...snapshot(t, folder).keys()].map((p) => p.toLowerCase()));
  const parts = nul(t.git(folder, 'diff', '--name-status', '--no-renames', '-z', 'HEAD', sha));
  const files = [];
  for (let i = 0; i < parts.length; i += 2) files.push({ status: parts[i], p: parts[i + 1] });
  const goes = new Set(files.filter((f) => f.status === 'D').map((f) => f.p.toLowerCase())); // also a name that only changes case
  const isFile = (p) => { try { return !fs.lstatSync(path.join(folder, p)).isDirectory(); } catch { return false; } };
  const inTheWay = (p) => {
    if (fs.existsSync(path.join(folder, p)) && !goes.has(p.toLowerCase())) return true;
    for (let d = path.posix.dirname(p); d !== '.'; d = path.posix.dirname(d)) if (isFile(d) && !goes.has(d.toLowerCase())) return true;
    return false;
  };
  return files.filter((f) => dirty.has(f.p.toLowerCase()) || (f.status === 'A' && inTheWay(f.p))).map((f) => f.p);
}
function assertNoClash(t, folder, sha) {
  const hits = clashes(t, folder, sha);
  if (hits.length) throw new Aside(`it changes files that have uncommitted or untracked copies in the main folder: ${say(hits)}`);
}

async function forwardMainFolder(t, deps, folder, sha) {
  let before;
  let r;
  for (let i = 0; i < 10; i++) {
    if (i) await deps.sleep(RETRY_MS);
    assertMainFolder(t, folder, sha, Stop);
    before = snapshot(t, folder);
    r = t.gitRaw(folder, 'merge', '--ff-only', sha);
    if (r.code === 0 || !/\.lock/.test(r.err)) break; // a lock: another git is busy in the main folder
  }
  let changed = changedSince(t, folder, before);
  if (changed.length) { await deps.sleep(RETRY_MS); changed = changedSince(t, folder, before); } // git status can hiccup on Windows
  if (r.code !== 0) throw new Stop(`the main folder could not be fast-forwarded: ${(r.err || r.out).trim()}`);
  if (changed.length) throw new Stop(`uncommitted files in the main folder changed during the fast-forward (or a program wrote them at that moment): ${say(changed)}`);
  return before.size;
}

// ---------------------------------------------------------------- GitHub

const FIELDS = 'number,title,state,isDraft,isCrossRepository,author,headRefName,headRefOid,baseRefName,mergeStateStatus,mergeCommit';
const viewPr = (t, n) => t.ghJson('pr', 'view', String(n), '--repo', REPO, '--json', FIELDS);

// Why this pull request may not be merged by this tool, or null.
function refusal(pr, n, list) {
  if (!list.includes(n) || pr.number !== n) return `pull request ${pr.number} is not on the list`;
  if (pr.state !== 'OPEN') return `it is ${String(pr.state).toLowerCase()}, not open`;
  if (pr.isCrossRepository !== false) return 'it comes from a fork';
  if (!pr.author || pr.author.login !== MAINTAINER) return `its author is ${pr.author ? pr.author.login : 'unknown'}, not ${MAINTAINER}`;
  if (pr.isDraft !== false) return 'it is a draft';
  if (pr.baseRefName !== MAIN) return `it merges into ${pr.baseRefName}, not ${MAIN}`;
  if (!pr.headRefName || pr.headRefName.toLowerCase() === MAIN) return `its branch is ${pr.headRefName}`;
  return null;
}
function assertAllowed(pr, n, list) {
  const why = refusal(pr, n, list);
  if (why) throw new Aside(why);
}

async function requiredChecks(t) {
  const r = await t.ghJson('api', `repos/${REPO}/branches/${MAIN}/protection/required_status_checks`);
  const checks = (r.checks || []).map((c) => ({ name: c.context, app: c.app_id }));
  if (!checks.length) throw new Refused(`${MAIN} has no required checks on GitHub, so nothing would prove a merge safe`);
  return checks;
}

const checksFor = (t, cwd, required, sha) => (t.gitRaw(cwd, 'cat-file', '-e', `${sha}:${DOCS_WORKFLOW}`).code === 0
  && !required.some((c) => c.name === DOCS_CHECK.name) ? [...required, DOCS_CHECK] : required);

// The required checks on one commit: { state: 'passed' | 'failed' | 'pending' | 'missing', text }.
async function checkState(t, required, sha) {
  const r = await t.ghJson('api', `repos/${REPO}/commits/${sha}/check-runs?per_page=100`);
  const found = required.map((c) => {
    const runs = (r.check_runs || []).filter((x) => x.head_sha === sha && x.name === c.name && (!(c.app > 0) || (x.app && x.app.id === c.app)));
    const run = runs.sort((a, b) => b.id - a.id)[0];
    return { name: c.name, state: !run ? 'missing' : run.status !== 'completed' ? 'pending' : run.conclusion === 'success' ? 'passed' : 'failed', conclusion: run && run.conclusion };
  });
  const state = ['failed', 'missing', 'pending', 'passed'].find((s) => found.some((f) => f.state === s));
  const text = found.filter((f) => f.state === state).map((f) => `${f.name}${f.state === 'failed' ? ` (${f.conclusion})` : ''}`).join('; ');
  return { state, text, cancelledOnly: state === 'failed' && found.every((f) => f.state !== 'failed' || f.conclusion === 'cancelled') };
}

async function waitForChecks(t, deps, required, sha, waitMs) {
  const start = deps.now();
  const heldBefore = t.held.ms;
  let last = null;
  for (;;) {
    const c = await checkState(t, required, sha);
    if (c.state === 'passed') return;
    if (c.state === 'failed') throw new Aside(`a required check failed on ${short(sha)}: ${c.text}`);
    const waited = deps.now() - start - (t.held.ms - heldBefore);
    if (c.state === 'missing' && waited >= START_MS) throw new Aside(`a required check is missing on ${short(sha)}: ${c.text}`);
    if (waited >= waitMs) throw new Aside(`the required checks on ${short(sha)} did not finish in ${Math.round(waitMs / 60000)} minutes: ${c.text}`);
    if (c.state !== last) deps.log(`   checks on ${short(sha)}: ${c.state} (${c.text})`);
    last = c.state;
    await deps.sleep(POLL_MS);
  }
}

// Merging a branch built on another open pull request's branch would merge that one too, listed or not.
async function assertNotStacked(t, cwd, n, headSha, mainSha) {
  const open = await t.ghJson('pr', 'list', '--repo', REPO, '--state', 'open', '--limit', '500', '--json', 'number,headRefOid');
  for (const o of open) {
    if (o.number === n) continue;
    if (t.gitRaw(cwd, 'cat-file', '-e', `${o.headRefOid}^{commit}`).code !== 0) continue; // not here, so not in this branch
    if (t.contains(cwd, headSha, o.headRefOid) && !t.contains(cwd, mainSha, o.headRefOid)) {
      throw new Aside(`its branch contains pull request ${o.number}, which is still open: merge or close that one first`);
    }
  }
}

// The newest main and branch on GitHub, by commit. It fetches the objects without moving any ref (--refmap=), so a
// session that fetches at the same moment is not in the way. What still fails is tried again.
async function fetchTips(t, deps, cwd, branch) {
  const refs = [MAIN_REF, ...(branch ? [`refs/heads/${branch}`] : [])];
  let why;
  for (let i = 0; i < 5; i++) {
    if (i) await deps.sleep(RETRY_MS);
    const ls = t.gitRaw(cwd, 'ls-remote', 'origin', ...refs);
    why = ls;
    if (ls.code !== 0) continue;
    const tips = new Map(lines(ls.out).map((l) => l.trim().split('\t').reverse()));
    for (const r of refs) if (!tips.get(r)) throw new Aside(`${r} does not exist on GitHub`);
    const shas = refs.map((r) => tips.get(r));
    const here = () => shas.every((s) => t.gitRaw(cwd, 'cat-file', '-e', `${s}^{commit}`).code === 0);
    if (!here()) why = t.gitRaw(cwd, 'fetch', '--quiet', '--no-tags', '--no-write-fetch-head', '--refmap=', 'origin', ...refs);
    if (here()) return { mainSha: shas[0], headSha: shas[1] };
  }
  throw new Error(`could not fetch from GitHub: ${(why.err || why.out).trim()}`);
}

// ---------------------------------------------------------------- one pull request

// Merges main into the branch's commit in a throwaway worktree and returns the new commit.
function bringUpToDate(t, deps, cwd, branch, headSha, mainSha, temp) {
  t.git(cwd, 'worktree', 'add', '--quiet', '--detach', temp, headSha);
  const m = t.gitRaw(temp, 'merge', '--no-ff', '--no-commit', mainSha);
  const conflicts = nul(t.git(temp, 'diff', '--name-only', '--diff-filter=U', '-z'));
  if (m.code !== 0 && !conflicts.length) throw new Aside(`git could not merge ${MAIN} into it: ${said(m)}`);
  const other = conflicts.filter((f) => !GENERATED.includes(f));
  if (other.length) throw new Aside(`it conflicts with ${MAIN} in ${say(other)}`);
  if (conflicts.length) t.git(temp, 'checkout', '--theirs', '--', ...conflicts); // only so that no conflict marks remain
  for (const g of GENERATORS) {
    const r = deps.run(process.execPath, [path.join(temp, g), '--write'], temp);
    if (r.code !== 0) throw new Aside(`${g} failed after merging ${MAIN} in: ${said(r).slice(0, 2000)}`);
  }
  t.git(temp, 'add', '--', ...GENERATED);
  const stray = [...nul(t.git(temp, 'diff', '--name-only', '-z')), ...nul(t.git(temp, 'ls-files', '--others', '--exclude-standard', '-z'))];
  if (stray.length) throw new Aside(`the generators also changed ${say(stray)}, which this tool does not rebuild: bring ${MAIN} into the branch by hand`);
  t.git(temp, 'commit', '--quiet', '-m', `Merge remote-tracking branch 'origin/${MAIN}' into ${branch}`);
  return t.git(temp, 'rev-parse', 'HEAD');
}

// Only a folder that this tool made: the path comes from a lock file. It makes them in the main folder's local/temp, from
// whichever checkout it is run, since the lock is shared; until 2026-12-30 it made them in the system's folder.
const isOwnTemp = (p, folder) => typeof p === 'string' && path.basename(p) === 'wt' && /^merge-train-\w+$/.test(path.basename(path.dirname(p)))
  && [placeIn(folder), path.resolve(os.tmpdir())].includes(path.resolve(path.dirname(path.dirname(p))));
function removeTemp(t, deps, cwd, temp) {
  if (!fs.existsSync(temp)) return;
  t.gitRaw(cwd, 'worktree', 'remove', '--force', temp); // this tool's own folder only
  try { fs.rmSync(path.dirname(temp), { recursive: true, force: true, maxRetries: 5, retryDelay: 200 }); } catch (e) { deps.log(`note: could not remove ${temp}: ${e.message}`); }
  t.gitRaw(cwd, 'worktree', 'prune');
}

// GitHub's own view of the commit just before the merge: 'ok', or 'behind' when main has moved.
async function settle(t, deps, folder, n, list, sha) {
  let pr;
  for (let i = 0; i < SETTLE_TRIES; i++) {
    if (i) await deps.sleep(POLL_MS);
    pr = await viewPr(t, n);
    assertAllowed(pr, n, list);
    if (pr.headRefOid !== sha) continue;
    // GitHub can still say BEHIND for a while after a push, so main itself decides.
    if (pr.mergeStateStatus === 'BEHIND' && !t.contains(folder, sha, (await fetchTips(t, deps, folder, null)).mainSha)) return 'behind';
    if (['CLEAN', 'UNSTABLE', 'HAS_HOOKS'].includes(pr.mergeStateStatus)) return 'ok';
  }
  if (pr.headRefOid !== sha) throw new Aside(`its branch changed while it was being checked (now ${short(pr.headRefOid)}, checked ${short(sha)})`);
  throw new Aside(`GitHub says it cannot be merged (${pr.mergeStateStatus})`);
}

async function mergeOne(t, deps, ctx, n) {
  const { folder, list, required } = ctx;
  const res = { number: n, title: '', pushed: null, folders: [], merged: false, why: '' };
  ctx.results.push(res);
  const pr = await viewPr(t, n);
  res.title = pr.title;
  assertAllowed(pr, n, list);
  const branch = pr.headRefName;
  deps.log(`== ${n} ${pr.title} (${branch})`);

  const same = new Set();
  let again = null; // why the last attempt did not end in a merge
  for (let attempt = 1; ; attempt++) {
    if (attempt > ATTEMPTS) throw new Aside(`${again} (tried ${ATTEMPTS} times)`);
    if (again) deps.log(`   ${again}: once more`);
    const { mainSha, headSha } = await fetchTips(t, deps, folder, branch);
    assertMainFolder(t, folder, mainSha, Stop);
    res.folders = checkSessions(t, folder, branch, headSha, same);
    noteSame(deps, same, branch);
    await assertNotStacked(t, folder, n, headSha, mainSha);
    let sha = headSha;
    if (!t.contains(folder, headSha, mainSha)) {
      const now = await checkState(t, checksFor(t, folder, required, headSha), headSha);
      if (now.state === 'failed' && !now.cancelledOnly) throw new Aside(`a required check already failed on ${short(headSha)}: ${now.text}`);
      const temp = path.join(tempDir('merge-train-', folder), 'wt');
      ctx.temp = temp;
      ctx.lock.noteTemp(temp);
      try {
        sha = bringUpToDate(t, deps, folder, branch, headSha, mainSha, temp);
        assertNoClash(t, folder, sha);
        checkSessions(t, folder, branch, headSha); // again: making the merge took time
        const p = t.gitRaw(temp, 'push', 'origin', `${sha}:refs/heads/${branch}`);
        const landed = p.code === 0 || (await fetchTips(t, deps, folder, branch)).headSha === sha; // the answer can get lost
        if (!landed) throw new Aside(`the push was refused (did its session push at the same time?): ${said(p)}`);
      } finally {
        removeTemp(t, deps, folder, temp);
        ctx.temp = null;
        ctx.lock.noteTemp(null);
      }
      res.pushed = sha;
      deps.log(`   brought up to date with ${MAIN} ${short(mainSha)} and pushed ${short(sha)}`);
    } else {
      assertNoClash(t, folder, sha);
      deps.log(`   already up to date at ${short(sha)}`);
    }

    await waitForChecks(t, deps, checksFor(t, folder, required, sha), sha, ctx.waitMs);
    if ((await settle(t, deps, folder, n, list, sha)) === 'behind') { again = `${MAIN} moved`; continue; }

    // The last look, straight before the merge.
    const tips = await fetchTips(t, deps, folder, branch);
    if (tips.headSha !== sha) throw new Aside(`its branch changed while it was being checked (now ${short(tips.headSha)}, checked ${short(sha)})`);
    if (!t.contains(folder, sha, tips.mainSha)) { again = `${MAIN} moved`; continue; }
    assertMainFolder(t, folder, tips.mainSha, Stop);
    checkSessions(t, folder, branch, sha);
    assertNoClash(t, folder, sha);

    const m = deps.run('gh', ['pr', 'merge', String(n), '--repo', REPO, '--merge', '--match-head-commit', sha], folder);
    let after;
    try { after = await mergedView(t, deps, n, m.code === 0); } catch (e) { throw new Stop(`it is not known whether ${n} was merged: ${e.message}`); }
    if (after.state !== 'MERGED') {
      if (m.code === 0) throw new Stop(`GitHub took the merge of ${n} but still shows it as ${after.state}: look at it there`);
      again = `GitHub refused the merge: ${said(m)}`; // it can be for a moment only
      continue;
    }
    res.merged = true;
    try {
      await afterMerge(t, deps, folder, n, sha, after, tips.mainSha);
    } catch (e) {
      throw e instanceof Stop ? e : new Stop(`${n} is merged, but the main folder may not be up to date: ${e.message}`);
    }
    return;
  }
}

// GitHub's view after the merge command. It can lag behind, so a merge it took is waited for; after a failed
// command one more look tells a lost answer from a refusal.
async function mergedView(t, deps, n, took) {
  let pr;
  for (let i = 0; i < (took ? SETTLE_TRIES : 2); i++) {
    if (i) await deps.sleep(POLL_MS);
    pr = await viewPr(t, n);
    if (pr.state === 'MERGED' && pr.mergeCommit) break;
  }
  return pr;
}

async function afterMerge(t, deps, folder, n, sha, pr, checkedMain) {
  const newMain = (await fetchTips(t, deps, folder, null)).mainSha;
  if (!t.contains(folder, newMain, sha)) throw new Stop(`GitHub says ${n} is merged, but ${MAIN} (${short(newMain)}) does not hold ${short(sha)}`);
  const kept = await forwardMainFolder(t, deps, folder, newMain);
  deps.log(`   merged; the main folder is at ${short(newMain)}, its ${kept} uncommitted files unchanged`);
  t.gitRaw(folder, 'fetch', '--quiet', '--no-tags', '--no-write-fetch-head', 'origin', MAIN_REF); // origin/main follows; only for show
  if (!pr.mergeCommit) throw new Stop(`GitHub does not name the merge commit of ${n}, so what it was merged onto is not known`);
  const base = t.git(folder, 'rev-parse', `${pr.mergeCommit.oid}^1`);
  if (base !== checkedMain) throw new Stop(`something else reached ${MAIN} at the same moment (${short(base)}), so the two were never checked together: look at the checks on ${MAIN} before going on`);
}

function noteSame(deps, same, branch) {
  for (const f of same) if (!same.told) deps.log(`   note: another branch is at the same commit, so look whether its work belongs to ${branch}: ${f}`);
  same.told = true;
}

// What a real run would meet, from GitHub's and git's present state. Writes git objects at most: no ref, no
// worktree, no push. Each pull request is tried on top of the ones before it on the list.
async function previewOne(t, deps, ctx, n) {
  const { folder, list, required } = ctx;
  const res = { number: n, title: '', pushed: null, folders: [], merged: false, why: '' };
  ctx.results.push(res);
  const pr = await viewPr(t, n);
  res.title = pr.title;
  deps.log(`== ${n} ${pr.title} (${pr.headRefName})`);
  assertAllowed(pr, n, list);
  const { mainSha, headSha } = await fetchTips(t, deps, folder, pr.headRefName);
  const same = new Set();
  res.folders = checkSessions(t, folder, pr.headRefName, headSha, same);
  noteSame(deps, same, pr.headRefName);
  const base = ctx.predicted || mainSha;
  await assertNotStacked(t, folder, n, headSha, base);
  const c = await checkState(t, checksFor(t, folder, required, headSha), headSha);
  if (c.state === 'failed' && !c.cancelledOnly) throw new Aside(`a required check failed on ${short(headSha)}: ${c.text}`);
  const m = t.gitRaw(folder, 'merge-tree', '--write-tree', '--name-only', '--no-messages', '-z', headSha, base);
  if (m.code !== 0 && m.code !== 1) throw new Error(`git merge-tree failed: ${m.err.trim()}`);
  const [tree, ...conflicts] = nul(m.out);
  const other = conflicts.filter((f) => !GENERATED.includes(f));
  if (other.length) throw new Aside(`it conflicts with ${ctx.predicted ? `${MAIN} plus the pull requests before it` : MAIN} in ${say(other)}`);
  const next = t.git(folder, 'commit-tree', tree, '-p', base, '-p', headSha, '-m', `dry run of ${n}`);
  assertNoClash(t, folder, next);
  const fresh = t.contains(folder, headSha, base);
  if (fresh && c.state === 'missing') deps.log(`   warning: up to date, but a required check is missing: ${c.text}`);
  deps.log(fresh ? `   up to date at ${short(headSha)}, checks ${c.state}: would merge once they pass`
    : `   would merge ${MAIN} in${conflicts.length ? ` (rebuilding ${say(conflicts)})` : ''}, push, wait for new checks, then merge`);
  if (checksFor(t, folder, required, next).length > checksFor(t, folder, required, headSha).length) deps.log(`   it would then also need the check "${DOCS_CHECK.name}", which has not run on it yet`);
  if (!fresh && res.folders.length) deps.log(`   its session would have to pull: ${say(res.folders)}`);
  ctx.predicted = next;
  res.merged = true;
}

// ---------------------------------------------------------------- the train

async function train(argv, deps) {
  const opts = parseArgs(argv);
  const t = tools(deps);
  const url = t.git(deps.cwd, 'config', '--get', 'remote.origin.url');
  if (!new RegExp(`github\\.com[:/]${REPO}(?:\\.git)?/?$`, 'i').test(url)) throw new Refused(`origin is ${url}, not ${REPO}`);
  const folder = worktrees(t, deps.cwd)[0].path;
  const lockFile = path.join(t.git(folder, 'rev-parse', '--path-format=absolute', '--git-common-dir'), LOCK_NAME);
  const ctx = { folder, list: opts.numbers, waitMs: opts.waitMs, results: [], temp: null, predicted: null, lock: { unlock: () => {}, noteTemp: () => {} } };
  if (opts.dryRun) assertNoOther(lockFile, deps);
  else ctx.lock = takeLock(lockFile, deps, folder);
  if (ctx.lock.noteWhy) t.held.note = ctx.lock.noteWhy; // the lock stays: a branch may be half brought up to date
  const cleanUp = () => { if (ctx.temp) removeTemp(t, deps, folder, ctx.temp); ctx.lock.unlock(); };
  process.once('exit', cleanUp); // Ctrl+C included, through the handlers in the command below
  let stopped = null;
  try {
    ctx.required = await requiredChecks(t);
    assertMainFolder(t, folder, (await fetchTips(t, deps, folder, null)).mainSha, Refused);
    for (const n of opts.numbers) {
      try {
        await (opts.dryRun ? previewOne : mergeOne)(t, deps, ctx, n);
      } catch (e) {
        const res = ctx.results[ctx.results.length - 1];
        res.why = e.message;
        if (e instanceof Stop) { stopped = e.message; deps.log(`   STOPPED: ${e.message}`); break; }
        deps.log(reason('   set aside', '   set aside', e.message));
      }
    }
  } finally {
    process.removeListener('exit', cleanUp);
    cleanUp();
  }
  report(deps, opts, ctx, stopped);
  return !stopped && ctx.results.every((r) => r.merged && !r.why) ? 0 : 1;
}

function report(deps, opts, ctx, stopped) {
  const done = ctx.results.filter((r) => r.merged);
  const aside = ctx.results.filter((r) => !r.merged);
  const left = opts.numbers.filter((n) => !ctx.results.some((r) => r.number === n));
  deps.log(`\n${opts.dryRun ? 'Dry run, nothing changed. Would merge' : 'Merged'}: ${done.map((r) => r.number).join(', ') || 'none'}`);
  for (const r of aside) deps.log(reason(`Set aside: ${r.number} ${r.title}`, `Set aside: ${r.number}`, r.why));
  for (const r of done.filter((x) => x.why && x.why !== stopped)) deps.log(`Problem after merging ${r.number}: ${r.why}`);
  if (stopped) deps.log(`STOPPED, a person must look: ${stopped}`);
  if (left.length) deps.log(`Not tried: ${left.join(', ')}`);
  for (const r of ctx.results.filter((x) => x.pushed && (x.folders.length || !x.merged))) {
    const where = r.folders.length ? say(r.folders) : 'no worktree here has it';
    deps.log(`Needs a pull (git pull --ff-only) before more work on ${r.number}'s branch, now at ${short(r.pushed)}: ${where}`);
  }
}

if (require.main === module) {
  const argv = process.argv.slice(2);
  if (!argv.length || argv.includes('--help') || argv.includes('-h')) {
    console.log('usage: node tools/merge-train.js [--dry-run] [--wait-minutes <n>] <pull request number> ...');
    process.exit(argv.length ? 0 : 2);
  }
  for (const s of ['SIGINT', 'SIGTERM', 'SIGBREAK', 'SIGHUP']) process.on(s, () => process.exit(130));
  train(argv, realDeps()).then((code) => { process.exitCode = code; }, (e) => {
    console.error(`merge-train: ${e instanceof Refused ? 'refused: ' : ''}${e.message}`);
    process.exitCode = 2;
  });
}

module.exports = { train, guardPush, parseArgs, refusal, realRun, GENERATED, LOCK_NAME, REPO, MAINTAINER };
