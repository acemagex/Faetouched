// The background review queue for task branches (B-048).
//
// Every commit on a `task/<id>` branch is added to the queue by the post-commit
// hook. A background model-router:reviewer takes the oldest entry of a branch
// (`next`), reviews that commit against its parent, and records PASS or FAIL
// (`record`). Fixes for a FAIL go in as new commits with a `Review-fix: <hash>`
// line in the message; when such a commit passes its own (delta) review, the
// failed commit counts as cleared. Merging into main is refused while any
// commit of the branch is unreviewed or failed (`check`, and the
// reference-transaction hook through `gate-ref`).
//
// The queue lives in the git common dir (<repo>/.git/faetouched-review/), so
// every worktree shares it and git never tracks it: events.jsonl, append-only,
// one JSON object per line; the state is folded from it.
//
// Usage (from any worktree of the repository):
//   node tools/review-queue.js enqueue [<commit>]        (post-commit hook) queue a task-branch commit
//   node tools/review-queue.js next --branch task/B-048  claim the branch's oldest entry; prints the reviewer's brief
//   node tools/review-queue.js record <hash> PASS|FAIL [--findings "<text>"]   (the reviewer) record the verdict
//   node tools/review-queue.js status [--branch <b>] [--all]   entries and their state
//   node tools/review-queue.js check <branch>            exit 1 while a commit in main..<branch> isn't cleared
//   node tools/review-queue.js waive <hash> --reason "<why>"   the author only (not from Claude unless the author said "skip the review")
//   node tools/review-queue.js ack-bypass                the author: silence the notice of plain-git merges seen so far
//   node tools/review-queue.js gate-ref                  (reference-transaction hook) stdin: "<old> <new> <ref>" lines
'use strict';
const fs = require('fs');
const path = require('path');
const { execFileSync } = require('child_process');

const ZERO = /^0+$/;
const CLAIM_MS = 60 * 60 * 1000;
const MAIN = 'main';

function git(args, cwd = process.cwd(), opts = {}) {
  return execFileSync('git', args, { cwd, encoding: 'utf8', stdio: ['ignore', 'pipe', opts.quiet ? 'ignore' : 'pipe'], maxBuffer: 1 << 26 }).replace(/\s+$/, '');
}
function gitOk(args, cwd) {
  try { return git(args, cwd, { quiet: true }); } catch { return null; }
}

function stateDir(cwd = process.cwd()) {
  const common = path.resolve(cwd, git(['rev-parse', '--git-common-dir'], cwd));
  const dir = path.join(common, 'faetouched-review');
  fs.mkdirSync(dir, { recursive: true });
  return dir;
}

function withLock(dir, fn) {
  const lock = path.join(dir, 'lock');
  const start = Date.now();
  for (;;) {
    try { fs.mkdirSync(lock); break; } catch (e) {
      if (e.code !== 'EEXIST') throw e;
      try { if (Date.now() - fs.statSync(lock).mtimeMs > 30000) { fs.rmdirSync(lock); continue; } } catch { /* raced */ }
      if (Date.now() - start > 10000) throw new Error(`queue lock held: ${lock}`);
      const until = Date.now() + 50; while (Date.now() < until) { /* spin briefly */ }
    }
  }
  try { return fn(); } finally { try { fs.rmdirSync(lock); } catch { /* gone */ } }
}

function readEvents(dir) {
  const f = path.join(dir, 'events.jsonl');
  if (!fs.existsSync(f)) return [];
  return fs.readFileSync(f, 'utf8').split('\n').filter((l) => l.trim()).map((l) => { try { return JSON.parse(l); } catch { return null; } }).filter(Boolean);
}
function appendEvent(dir, ev) {
  fs.appendFileSync(path.join(dir, 'events.jsonl'), JSON.stringify({ ...ev, at: new Date().toISOString() }) + '\n');
}

function session() {
  return (process.env.CLAUDE_CODE_SESSION_ID || '').slice(0, 8) || (process.env.CLAUDECODE === '1' ? 'claude' : 'human');
}

// ---------- folding ----------

function fold(events) {
  const entries = new Map();
  let seq = 0;
  for (const ev of events) {
    if (ev.type === 'enqueue') {
      if (entries.has(ev.hash)) continue;
      entries.set(ev.hash, { ...ev, seq: seq++, claim: null, results: [], waived: null });
      continue;
    }
    const e = entries.get(ev.hash);
    if (!e) continue;
    if (ev.type === 'claim') e.claim = { by: ev.by, at: ev.at };
    else if (ev.type === 'release') e.claim = null;
    else if (ev.type === 'result') { e.results.push(ev); e.claim = null; }
    else if (ev.type === 'waive') e.waived = ev;
  }
  return entries;
}

const CLEARED = new Set(['pass', 'cleared', 'waived']);

function stateOf(e, entries, now = Date.now(), seen = new Set()) {
  if (e.waived) return 'waived';
  const last = e.results[e.results.length - 1];
  if (last && last.verdict === 'PASS') return 'pass';
  if (last && last.verdict === 'FAIL') {
    if (seen.has(e.hash)) return 'fail';
    seen.add(e.hash);
    return fixesFor(e, entries, now, seen).length ? 'cleared' : 'fail';
  }
  if (e.claim && now - Date.parse(e.claim.at) < CLAIM_MS) return 'reviewing';
  return 'pending';
}

// Later commits of the same branch that name `e` in a Review-fix line and
// passed. Whether such a fix is really part of what is merged is checked by
// `evaluate` (the fix must be an ancestor of the new tip).
function fixesFor(e, entries, now = Date.now(), seen = new Set([e.hash])) {
  const out = [];
  for (const f of entries.values()) {
    // A fix that failed and was itself fixed (cleared) counts too: a fix chain
    // A <- B <- C clears A once C passes. `evaluate` checks every link is merged.
    if (f.branch === e.branch && f.seq > e.seq && (f.fixes || []).some((h) => e.hash.startsWith(h)) && ['pass', 'cleared'].includes(stateOf(f, entries, now, seen))) out.push(f.hash);
  }
  return out;
}

// ---------- commands ----------

function commitInfo(hash, cwd) {
  const raw = git(['show', '-s', '--format=%H%n%P%n%an%n%B', hash], cwd);
  const [full, parents, author, ...body] = raw.split('\n');
  const message = body.join('\n').trim();
  const fixes = [...message.matchAll(/^Review-fix:\s*([0-9a-f]{7,40})\s*$/gim)].map((m) => m[1].toLowerCase());
  const lines = message.split('\n').filter((l) => !/^(Review-fix|Co-Authored-By|Signed-off-by):/i.test(l));
  const subject = lines[0] || '';
  const brief = lines.join(' ').replace(/\s+/g, ' ').trim().slice(0, 600);
  return { hash: full, parents: parents ? parents.split(' ') : [], author, subject, brief, fixes };
}

function cmdEnqueue(args, cwd) {
  const branch = gitOk(['symbolic-ref', '--short', '-q', 'HEAD'], cwd);
  if (!branch || !branch.startsWith('task/')) return 0;
  const info = commitInfo(args[0] || 'HEAD', cwd);
  const dir = stateDir(cwd);
  withLock(dir, () => {
    if (fold(readEvents(dir)).has(info.hash)) return;
    appendEvent(dir, { type: 'enqueue', hash: info.hash, parents: info.parents, branch, item: branch.slice(5), subject: info.subject, brief: info.brief, fixes: info.fixes, author: info.author, session: session() });
  });
  const entries = fold(readEvents(dir));
  const pending = [...entries.values()].filter((e) => e.branch === branch && !CLEARED.has(stateOf(e, entries)) && onBranch(e, cwd)).length;
  console.log(`review-queue: ${info.hash.slice(0, 9)} queued for review on ${branch} (${pending} not yet cleared). Start a background model-router:reviewer with the review-queue brief in knowledge/maintainer/task-branches.md ("A task, step by step"), naming this worktree (${cwd}) and ${branch}.`);
  return 0;
}

function lintCommit(hash, cwd) {
  let lint;
  try { lint = require('./kubejs-lint'); } catch { return '(kubejs-lint not found)'; }
  const files = (gitOk(['diff-tree', '--no-commit-id', '--name-only', '-r', '--diff-filter=ACMR', '-m', '--first-parent', hash], cwd) || '').split('\n').filter((f) => f && lint.isKubeScript(path.join(cwd, f)));
  if (!files.length) return 'no KubeJS scripts in this commit.';
  const byName = lint.indexTable(lint.loadTable());
  const out = [];
  for (const f of files) {
    const src = gitOk(['show', `${hash}:${f}`], cwd);
    if (src == null) continue;
    for (const h of lint.lintSource(src, byName, f)) out.push(`${h.file}:${h.line}: .${h.name}() - ${h.message}`);
  }
  return out.length ? out.join('\n') : `clean (${files.length} script(s)).`;
}

function cmdNext(args, cwd) {
  const branch = opt(args, '--branch');
  if (!branch) throw new Error('next needs --branch task/<id>');
  const dir = stateDir(cwd);
  let picked = null;
  let busy = null;
  withLock(dir, () => {
    const entries = fold(readEvents(dir));
    const mine = [...entries.values()].filter((e) => e.branch === branch).sort((a, b) => a.seq - b.seq);
    for (const e of mine) {
      // An amended or rebased-away commit is no longer on the branch: skip it.
      if (!run0(['merge-base', '--is-ancestor', e.hash, branch], cwd)) continue;
      const s = stateOf(e, entries);
      if (CLEARED.has(s) || s === 'fail') continue;
      if (s === 'reviewing') { busy = e; return; }
      picked = e;
      appendEvent(dir, { type: 'claim', hash: e.hash, by: session() });
      return;
    }
  });
  if (busy) { console.log(`review-queue: ${busy.hash.slice(0, 9)} on ${branch} is being reviewed (claimed by ${busy.claim.by} at ${busy.claim.at}); reviews go in order, so stop here.`); return 4; }
  if (!picked) { console.log(`review-queue: nothing to review on ${branch}.`); return 3; }
  const entries = fold(readEvents(dir));
  const e = picked;
  const merge = e.parents.length > 1;
  const diffCmd = merge ? `git show --cc ${e.hash}` : `git diff ${e.parents[0] || '4b825dc642cb6eb9a060e54bf8d69288fbee4904'} ${e.hash}`;
  const fixed = (e.fixes || []).map((h) => [...entries.values()].find((f) => f.hash.startsWith(h))).filter(Boolean);
  const lines = [
    `REVIEW-QUEUE JOB ${e.hash}`,
    `Branch ${e.branch} (backlog ${e.item}); committed by ${e.author}${e.session ? `, session ${e.session}` : ''}.`,
    `Commit message: ${e.brief}`,
    '',
    'Review only this commit, in this worktree (or with git -C on it):',
    `  git show --stat ${e.hash}`,
    `  ${diffCmd}`,
    merge ? 'It is a merge: review only how conflicts were resolved (the --cc diff), not the merged branches.' : 'Earlier and later commits of the branch get their own reviews: judge this diff, and read other files only for context.',
    'Apply the repository\'s CLAUDE.md and the files it imports, as usual. Read files at this commit (git show <hash>:<path>) when the worktree has moved on.',
    '',
    'KubeJS method renames and hides are checked by tools/kubejs-lint.js; its result for this commit is below. Don\'t re-derive them from the KubeJS jar or the rules file: report a lint warning only if the receiver really is the vanilla class, and spend the review on judgement (logic, IDs, versions, knowledge rules).',
    `kubejs-lint: ${(() => { try { return lintCommit(e.hash, cwd); } catch (err) { return `couldn't run (${err.message}): check KubeJS renames by hand.`; } })()}`,
  ];
  if (fixed.length) {
    lines.push('', 'This is a delta review: the commit says it fixes earlier findings. PASS only if each finding below is fixed (by this commit or one between) and the fix adds no new problem; keep the review to that.');
    for (const f of fixed) {
      const r = f.results[f.results.length - 1];
      lines.push(`Findings on ${f.hash.slice(0, 9)} (${f.subject}):`, r ? r.findings || '(none recorded)' : '(not yet reviewed)');
    }
  }
  lines.push('', 'When done, record the verdict (this is what the merge gate reads), then reply as usual:',
    `  node tools/review-queue.js record ${e.hash} PASS`,
    `  node tools/review-queue.js record ${e.hash} FAIL --findings "1. file:line problem; 2. ..."`,
    'Record exactly once. If you cannot finish, run: node tools/review-queue.js record ' + e.hash + ' RELEASE');
  console.log(lines.join('\n'));
  return 0;
}

function cmdRecord(args, cwd) {
  const [hashArg, verdictArg] = args;
  const verdict = (verdictArg || '').toUpperCase();
  if (!hashArg || !['PASS', 'FAIL', 'RELEASE'].includes(verdict)) throw new Error('usage: record <hash> PASS|FAIL|RELEASE [--findings "<text>"]');
  const findings = opt(args, '--findings');
  if (verdict === 'FAIL' && !findings) throw new Error('a FAIL needs --findings "<numbered problems with file:line>"');
  const dir = stateDir(cwd);
  return withLock(dir, () => {
    const entries = fold(readEvents(dir));
    const e = [...entries.values()].find((x) => x.hash.startsWith(hashArg.toLowerCase()));
    if (!e) throw new Error(`${hashArg} is not in the queue`);
    if (stateOf(e, entries) !== 'reviewing') throw new Error(`${e.hash.slice(0, 9)} is ${stateOf(e, entries)}, not claimed for review: only the reviewer that ran \`next\` records it`);
    if (verdict === 'RELEASE') { appendEvent(dir, { type: 'release', hash: e.hash, by: session() }); console.log(`review-queue: released ${e.hash.slice(0, 9)}.`); return 0; }
    appendEvent(dir, { type: 'result', hash: e.hash, verdict, findings: findings || '', by: session() });
    console.log(`review-queue: ${e.hash.slice(0, 9)} ${verdict} recorded.`);
    return 0;
  });
}

function cmdWaive(args, cwd) {
  const hashArg = args[0];
  const reason = opt(args, '--reason');
  if (!hashArg || !reason) throw new Error('usage: waive <hash> --reason "<why>"');
  if (process.env.CLAUDECODE === '1' && !waiverOn()) throw new Error('only the author waives a review: from Claude, only after the author says "skip the review" in a message');
  const dir = stateDir(cwd);
  return withLock(dir, () => {
    const e = [...fold(readEvents(dir)).values()].find((x) => x.hash.startsWith(hashArg.toLowerCase()));
    if (!e) throw new Error(`${hashArg} is not in the queue`);
    appendEvent(dir, { type: 'waive', hash: e.hash, reason, by: session() });
    console.log(`review-queue: ${e.hash.slice(0, 9)} waived (${reason}).`);
    return 0;
  });
}

function label(e, entries) {
  const s = stateOf(e, entries);
  if (s === 'cleared') return `cleared (fixed by ${fixesFor(e, entries)[0].slice(0, 9)})`;
  if (s === 'reviewing') return `reviewing (${e.claim.by})`;
  if (s === 'fail') return 'FAIL';
  return s;
}

function cmdStatus(args, cwd) {
  const branch = opt(args, '--branch');
  const all = args.includes('--all');
  const entries = fold(readEvents(stateDir(cwd)));
  // Commits no longer on their branch (amended, rebased away, branch deleted) are listed only with --all.
  const list = [...entries.values()].filter((e) => (!branch || e.branch === branch) && (all || ((branch || !CLEARED.has(stateOf(e, entries))) && onBranch(e, cwd)))).sort((a, b) => a.seq - b.seq);
  // Bypasses since the author last acknowledged them (ack-bypass).
  const evs = readEvents(stateDir(cwd));
  const lastAck = evs.map((ev) => ev.type).lastIndexOf('ack-bypass');
  const bypasses = evs.slice(lastAck + 1).filter((ev) => ev.type === 'bypass');
  if (bypasses.length) {
    const last = bypasses[bypasses.length - 1];
    console.log(`review-queue: ${bypasses.length} plain-git merge(s) put unreviewed task commits on ${MAIN}; latest ${last.at} (${last.from.slice(0, 9)}..${last.to.slice(0, 9)}, session ${last.session}). Tell the author (who silences this with: node tools/review-queue.js ack-bypass).`);
  }
  if (!list.length) { console.log(`review-queue: ${branch ? `nothing queued on ${branch}` : 'every queued commit is cleared'}${all || branch ? '' : ' (--all lists them)'}.`); return 0; }
  for (const e of list) {
    console.log(`${e.hash.slice(0, 9)}  ${e.branch.padEnd(12)} ${label(e, entries).padEnd(28)} ${e.subject.slice(0, 70)}`);
    const last = e.results[e.results.length - 1];
    if (last && last.verdict === 'FAIL' && stateOf(e, entries) === 'fail') console.log(`           findings: ${last.findings.replace(/\s+/g, ' ').slice(0, 400)}`);
  }
  return 0;
}

// ---------- the merge gate ----------

function waiverOn() {
  try { return JSON.parse(process.env.CLAUDE_COMMIT_GATE || '{}').waiver === true; } catch { return false; }
}

// Commits in from..to that main would gain, oldest first, minus what GitHub's
// main already has (a pull is never gated).
function rangeCommits(from, to, cwd) {
  const args = ['rev-list', '--reverse', '--topo-order', '--parents', to];
  if (from && !ZERO.test(from)) args.push(`^${from}`);
  if (gitOk(['rev-parse', '-q', '--verify', 'refs/remotes/origin/main'], cwd)) args.push('^refs/remotes/origin/main');
  const out = git(args, cwd);
  return out ? out.split('\n').map((l) => { const [hash, ...parents] = l.split(' '); return { hash, parents }; }) : [];
}

// Commits made on a task branch: those on the first-parent line of a
// refs/heads/task/* tip and not reachable from `base` (main's old tip). A
// rebase or a commit with hooks off leaves such commits unqueued, and they
// must not pass as "never queued". First parents only, so direct main commits
// that `task.js merge` brought into a branch don't count as task commits.
function taskCommits(base, cwd) {
  const out = gitOk(['rev-list', '--first-parent', '--branches=task/*', '--not', base], cwd);
  return new Set(out ? out.split('\n') : []);
}

// Returns problems (strings); empty means main may move to `tip`. Queued
// (task-branch) commits must be cleared, whoever made them; a FAIL counts as
// cleared only if a passing fix for it is part of `tip`. A never-queued commit
// passes when it isn't on a task branch: a direct commit to main went through
// the pre-commit gate, and other branches (reserve/<date> runs, the author's
// own) keep their old rules. Never-queued non-merge commits on a task branch
// (in `onTask`, or every commit when `strictUnqueued`, as `check` runs on a
// task branch) are reported.
function evaluate(commits, tip, cwd, strictUnqueued, onTask = new Set()) {
  const entries = fold(readEvents(stateDir(cwd)));
  const problems = [];
  const subject = (h) => gitOk(['show', '-s', '--format=%s', h], cwd) || '';
  const inTip = (h) => run0(['merge-base', '--is-ancestor', h, tip], cwd);
  for (const c of commits) {
    const e = entries.get(c.hash);
    if (e) {
      const s = stateOf(e, entries);
      if (s === 'cleared' && !fixesFor(e, entries).some(inTip)) problems.push(`${c.hash.slice(0, 9)} FAILED review, and its passing fix (${fixesFor(e, entries)[0].slice(0, 9)}) is not part of what would be merged: ${subject(c.hash)}`);
      else if (!CLEARED.has(s)) problems.push(`${c.hash.slice(0, 9)} ${s === 'fail' ? 'FAILED review' : s === 'reviewing' ? 'is still being reviewed' : 'is not yet reviewed'}: ${subject(c.hash)}`);
    } else if (c.parents.length < 2 && (strictUnqueued || onTask.has(c.hash))) {
      problems.push(`${c.hash.slice(0, 9)} is on a task branch but was never queued for review (a rebase, or hooks off; run node tools/review-queue.js enqueue ${c.hash.slice(0, 9)} in the task's worktree): ${subject(c.hash)}`);
    } else if (c.parents.length >= 2 && (strictUnqueued || onTask.has(c.hash)) && !cleanMerge(c, cwd)) {
      // An unqueued merge needs no review only if it is exactly what git's own
      // merge gives: `-X ours`, `-s ours` or a hand edit would silently undo
      // main's changes when main fast-forwards to it.
      const why = c.parents.length > 2 ? 'a merge of more than two branches, which this check can\'t compare with a clean merge,' : 'a merge that differs from a clean merge of its parents (conflicts resolved, -X ours, or an edit)';
      problems.push(`${c.hash.slice(0, 9)} is ${why} and was never queued: run node tools/review-queue.js enqueue ${c.hash.slice(0, 9)} in the task's worktree: ${subject(c.hash)}`);
    }
  }
  return problems;
}

// Whether a two-parent merge commit has exactly the tree git's own merge of its
// parents gives (git merge-tree exits 1 on conflicts: then it isn't clean).
// Merge attributes (log.md merge=union, B-081) come from the merge commit's own
// tree, not from whatever .gitattributes the folder running this has on disk:
// otherwise the main folder, before it has the attribute, calls a union merge
// unclean. A merge commit that itself changes .gitattributes can't use this to
// pass: git's merge of its parents doesn't contain that change, so the trees differ.
function cleanMerge(c, cwd) {
  if (c.parents.length !== 2) return false;
  const merged = gitOk(['-c', `attr.tree=${c.hash}`, 'merge-tree', '--write-tree', c.parents[0], c.parents[1]], cwd);
  const tree = gitOk(['rev-parse', `${c.hash}^{tree}`], cwd);
  return !!merged && !!tree && merged.split('\n')[0] === tree;
}

// Whether a queued commit is still on its branch (not amended or rebased away).
function onBranch(e, cwd) {
  return run0(['merge-base', '--is-ancestor', e.hash, e.branch], cwd);
}

function run0(args, cwd) {
  try { execFileSync('git', args, { cwd, stdio: 'ignore' }); return true; } catch { return false; }
}

function cmdCheck(args, cwd) {
  const branch = args[0];
  if (!branch) throw new Error('usage: check <branch>');
  const tip = git(['rev-parse', MAIN], cwd);
  const commits = rangeCommits(tip, branch, cwd);
  const problems = evaluate(commits, git(['rev-parse', branch], cwd), cwd, true);
  if (!problems.length) { console.log(`review-queue: ${branch} is clear to merge (${commits.length} commit(s), all reviewed).`); return 0; }
  console.log(`review-queue: ${branch} can't merge into ${MAIN} yet:`);
  problems.forEach((p) => console.log(`  ${p}`));
  return 1;
}

// Whether git has already written the move into this folder's index: true in a
// folder on main where some path that differs between <old> and <new> holds its
// <new> blob in the index (a merge, reset or checkout -B here). Refusing then
// would leave the folder holding the task's files, and undoing that safely in a
// folder other sessions share proved impossible (B-048's reviews), so the gate
// refuses only when nothing was written: a move of main from another folder, or
// an update-ref here. Plain-git merges of task branches in the main folder are
// forbidden by the rules and a command check instead; task.js merge checks first.
function folderTouched(oldv, newv, cwd) {
  if (!onMain(cwd)) return false;
  const raw = gitOk(['diff', '--raw', '--no-renames', '--no-abbrev', '-z', oldv, newv], cwd) || '';
  const parts = raw.split('\0');
  const changes = [];
  for (let i = 0; i + 1 < parts.length; i += 2) {
    const m = /^:(\d+) (\d+) ([0-9a-f]+) ([0-9a-f]+) /.exec(parts[i]);
    if (m) changes.push({ path: parts[i + 1], before: `${m[1]} ${m[3]}`, after: `${m[2]} ${m[4]}`, deleted: /^0+$/.test(m[4]) });
  }
  if (!changes.length) return false;
  const index = new Map();
  for (const rec of (gitOk(['ls-files', '-s', '-z'], cwd) || '').split('\0')) {
    const m = /^(\d+) ([0-9a-f]+) (\d)\t(.*)$/s.exec(rec);
    if (m) index.set(m[4], `${m[1]} ${m[2]}`);
  }
  // Mode and blob together: a mode-only change keeps the blob.
  return changes.some((c) => (c.deleted ? !index.has(c.path) : index.get(c.path) === c.after));
}

// Whether this folder is the one on main: HEAD is main, or a rebase of main is
// in progress (git detaches HEAD and writes files before its last move of main).
function onMain(cwd) {
  if (gitOk(['symbolic-ref', '-q', 'HEAD'], cwd) === `refs/heads/${MAIN}`) return true;
  for (const f of ['rebase-merge/head-name', 'rebase-apply/head-name']) {
    const p = gitOk(['rev-parse', '--git-path', f], cwd);
    try { if (p && fs.readFileSync(path.resolve(cwd, p), 'utf8').trim() === `refs/heads/${MAIN}`) return true; } catch { /* none */ }
  }
  return false;
}

function cmdGateRef(cwd) {
  let input = '';
  try { input = fs.readFileSync(0, 'utf8'); } catch { return 0; }
  const updates = input.split('\n').map((l) => l.trim().split(/\s+/)).filter((p) => p.length === 3 && p[2] === `refs/heads/${MAIN}`);
  for (const [given, newv] of updates) {
    if (ZERO.test(newv)) continue; // deleting main
    // A forced update (update-ref, checkout -B, branch -f) sends an all-zero
    // old value; in the prepared phase main still holds the old tip.
    const oldv = ZERO.test(given) ? gitOk(['rev-parse', '-q', '--verify', `refs/heads/${MAIN}`], cwd) : given;
    if (!oldv) continue; // creating main
    if (waiverOn() || gitOk(['config', '--get', 'faetouched.mergeGate'], cwd) === 'off') {
      console.error('review-queue: merge gate skipped (the author\'s waiver).');
      continue;
    }
    const commits = rangeCommits(oldv, newv, cwd);
    if (!commits.length) continue;
    const problems = evaluate(commits, newv, cwd, false, taskCommits(oldv, cwd));
    if (problems.length) {
      if (folderTouched(oldv, newv, cwd)) {
        // Too late to refuse safely: let it through, say so loudly, and record it.
        console.error(`review-queue: WARNING: ${MAIN} gained ${problems.length} task commit(s) not cleared by review, through plain git in this folder:`);
        problems.slice(0, 15).forEach((p) => console.error(`  ${p}`));
        console.error('Merge task branches only with node tools/task.js merge <B-NNN>. Tell the author; the commits still need their reviews (node tools/review-queue.js status).');
        const dir = stateDir(cwd);
        withLock(dir, () => appendEvent(dir, { type: 'bypass', from: oldv, to: newv, problems, session: session() }));
        continue;
      }
      console.error(`review-queue: refused to move ${MAIN}: ${problems.length} commit(s) not cleared by review.`);
      problems.slice(0, 15).forEach((p) => console.error(`  ${p}`));
      console.error('Wait for the queued reviews (node tools/review-queue.js status), fix FAILs in new commits with a "Review-fix: <hash>" line, or ask the author to waive.');
      console.error('Merge with node tools/task.js merge <B-NNN>, which checks before touching any file.');
      return 3; // the hook turns only 3 into a refusal
    }
  }
  return 0;
}

// ---------- main ----------

function opt(args, name) {
  const i = args.indexOf(name);
  return i >= 0 ? args[i + 1] : null;
}

function main(argv) {
  const [cmd, ...args] = argv;
  const cwd = process.cwd();
  switch (cmd) {
    case 'enqueue': return cmdEnqueue(args, cwd);
    case 'next': return cmdNext(args, cwd);
    case 'record': return cmdRecord(args, cwd);
    case 'status': return cmdStatus(args, cwd);
    case 'check': return cmdCheck(args, cwd);
    case 'waive': return cmdWaive(args, cwd);
    case 'ack-bypass': {
      if (process.env.CLAUDECODE === '1' && !waiverOn()) throw new Error('only the author acknowledges plain-git merges');
      const dir = stateDir(cwd);
      withLock(dir, () => appendEvent(dir, { type: 'ack-bypass', by: session() }));
      console.log('review-queue: plain-git merges so far acknowledged.');
      return 0;
    }
    case 'gate-ref':
      // The gate must never lock anyone out by its own failure.
      try { return cmdGateRef(cwd); } catch (err) { console.error(`review-queue: merge gate skipped after an error (${err.message}).`); return 0; }
    default:
      console.log('usage: node tools/review-queue.js enqueue|next|record|status|check|waive|ack-bypass|gate-ref (see the header of this file)');
      return cmd ? 2 : 0;
  }
}

if (require.main === module) {
  try {
    process.exitCode = main(process.argv.slice(2));
  } catch (err) {
    console.error(`review-queue: ${err.message}`);
    process.exitCode = 2;
  }
}

module.exports = { fold, stateOf, evaluate, commitInfo, stateDir, readEvents, onBranch };
