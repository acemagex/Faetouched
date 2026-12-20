// One worktree and branch per task (B-048).
//
// A worktree is a second working folder of the same repository, with its own
// branch checked out: a session works and commits there while the main folder
// (the Prism instance the game runs from) stays on main. Commits on a task
// branch skip the big-commit gate and go into the review queue instead
// (tools/review-queue.js); the branch merges into main once every commit is
// cleared.
//
// Usage (from the main folder or any worktree):
//   node tools/task.js new B-048        make .tasks/B-048 on a new branch task/B-048 from main
//   node tools/task.js status [B-048]   task worktrees, commits ahead of main, review states
//   node tools/task.js merge B-048      bring main in, check the reviews, fast-forward main to the branch,
//                                       then remove the task's folder and branch (B-067; --keep leaves them)
//                                       (--allow-gate-change, with the author's OK, for a branch that changes the gate: hooks or its tools)
//   node tools/task.js remove B-048 --yes   delete the worktree and the merged branch by hand (after --keep);
//                                       git refuses an unmerged branch or a folder with stray files
'use strict';
const fs = require('fs');
const path = require('path');
const { execFileSync, spawnSync } = require('child_process');

const MAIN = 'main';

// Where the pack's task folders live (B-103): <main folder>/.tasks/B-NNN,
// git-ignored. Every tool takes the place from here (require('./task.js')), so
// nothing else spells it out. Not .claude/worktrees: the desktop app makes its
// own session worktrees there, and since its update of 2026-12-02 it refuses a
// main-folder session's edits inside. The code here finds an existing task's
// folder through `git worktree list` by its branch, never by building this
// path, so a folder made at the old place still works.
const TASKS_DIR = '.tasks';
const OLD_TASKS_DIR = path.join('.claude', 'worktrees'); // before B-103; the app's session worktrees stay there
function taskFolder(main, id) {
  return path.join(main, TASKS_DIR, id);
}
// The main folder that a task folder belongs to, from its path alone:
// <main>/.tasks/<name> or the old <main>/.claude/worktrees/<name>. Null for any
// other path. Pure (no git, no disk), for tools that only know their own path.
function mainOfTaskFolder(p) {
  const parts = path.resolve(p).split(/[\\/]+/);
  while (parts.length > 1 && parts[parts.length - 1] === '') parts.pop();
  const n = parts.length;
  const lower = (s) => String(s).toLowerCase();
  if (n >= 3 && lower(parts[n - 2]) === TASKS_DIR) return parts.slice(0, n - 2).join(path.sep) || path.sep;
  if (n >= 4 && lower(parts[n - 2]) === 'worktrees' && lower(parts[n - 3]) === '.claude') return parts.slice(0, n - 3).join(path.sep) || path.sep;
  return null;
}

function git(args, cwd) {
  return execFileSync('git', args, { cwd, encoding: 'utf8', stdio: ['ignore', 'pipe', 'pipe'], maxBuffer: 1 << 26 }).replace(/\s+$/, '');
}
function gitOk(args, cwd) {
  try { return git(args, cwd); } catch { return null; }
}
function run(args, cwd) {
  const r = spawnSync('git', args, { cwd, encoding: 'utf8' });
  return { code: r.status, out: ((r.stdout || '') + (r.stderr || '')).trim() };
}

function worktrees(cwd) {
  const list = [];
  let cur = null;
  for (const line of git(['worktree', 'list', '--porcelain'], cwd).split('\n')) {
    if (line.startsWith('worktree ')) { cur = { path: line.slice(9) }; list.push(cur); }
    else if (cur && line.startsWith('branch ')) cur.branch = line.slice(7).replace(/^refs\/heads\//, '');
    else if (cur && line === 'detached') cur.detached = true;
  }
  return list;
}

function mainFolder(cwd) {
  const m = worktrees(cwd).find((w) => w.branch === MAIN);
  if (!m) throw new Error(`no worktree has ${MAIN} checked out`);
  return m.path;
}

function checkId(id) {
  if (!/^B-\d{3,}$/.test(id || '')) throw new Error('give the backlog item, e.g. B-048');
  return id;
}

function cmdNew(id, cwd) {
  checkId(id);
  const main = mainFolder(cwd);
  const branch = `task/${id}`;
  const wt = taskFolder(main, id);
  const existing = worktrees(cwd).find((w) => w.branch === branch);
  if (existing) { console.log(`task: ${branch} already has a worktree at ${existing.path}.`); return 0; }
  if (fs.existsSync(wt)) throw new Error(`${wt} exists but isn't a worktree of ${branch}: look at it before reusing the name`);
  const hasBranch = gitOk(['rev-parse', '-q', '--verify', `refs/heads/${branch}`], cwd);
  const r = hasBranch ? run(['worktree', 'add', wt, branch], main) : run(['worktree', 'add', '-b', branch, wt, MAIN], main);
  if (r.code !== 0) throw new Error(`git worktree add failed:\n${r.out}`);
  console.log([
    `task: ${hasBranch ? 'reopened' : 'made'} branch ${branch} in its own folder:`,
    `  ${wt}`,
    `Work and commit there with absolute paths or git -C, not a cd into it (a cd moves the session's folder there). Commits on ${branch} skip the 8-file gate and are queued for review;`,
    `after each commit start a background model-router:reviewer with the review-queue brief in knowledge/playbooks/task-branches.md ("A task, step by step"), naming ${wt} and ${branch}.`,
    `The game still runs from ${main} on ${MAIN}: changes reach it only after node tools/task.js merge ${id}.`,
    'Ignored files (mod jars, reference/source, node_modules) exist only in the main folder: read them there.',
  ].join('\n'));
  return 0;
}

function queueStatus(branch, cwd) {
  const q = require('./review-queue');
  const entries = q.fold(q.readEvents(q.stateDir(cwd)));
  const counts = {};
  for (const e of entries.values()) if (e.branch === branch && q.onBranch(e, cwd)) { const s = q.stateOf(e, entries); counts[s] = (counts[s] || 0) + 1; }
  return Object.entries(counts).map(([k, v]) => `${v} ${k}`).join(', ') || 'nothing queued';
}

function cmdStatus(id, cwd) {
  const list = worktrees(cwd).filter((w) => (w.branch || '').startsWith('task/') && (!id || w.branch === `task/${id}`));
  if (!list.length) { console.log(`task: no task worktrees${id ? ` for ${id}` : ''}.`); return 0; }
  for (const w of list) {
    const ahead = gitOk(['rev-list', '--count', `${MAIN}..${w.branch}`], cwd);
    const behind = gitOk(['rev-list', '--count', `${w.branch}..${MAIN}`], cwd);
    const dirty = gitOk(['status', '--porcelain'], w.path);
    console.log(`${w.branch.padEnd(12)} ${ahead} ahead, ${behind} behind ${MAIN}; reviews: ${queueStatus(w.branch, cwd)}${dirty ? '; uncommitted changes' : ''}`);
    console.log(`             ${w.path}`);
  }
  return 0;
}

// The gate's own code, as committed on main: a branch that changes task.js or
// review-queue.js must not decide its own merge (run from its worktree, the
// branch's copies would). Returns a folder holding main's copies, or null when
// main has none yet (before B-048 landed).
const GATE_TOOLS = ['tools/task.js', 'tools/review-queue.js'];
function mainTools(cwd) {
  const dir = path.join(path.resolve(cwd, git(['rev-parse', '--git-common-dir'], cwd)), 'faetouched-review', `tools-${process.pid}`);
  fs.mkdirSync(dir, { recursive: true });
  for (const f of GATE_TOOLS) {
    const text = gitOk(['show', `${MAIN}:${f}`], cwd);
    if (text == null) { fs.rmSync(dir, { recursive: true, force: true }); return null; }
    fs.writeFileSync(path.join(dir, path.basename(f)), text + '\n');
  }
  return dir;
}

// Paths that make up the commit gate: a branch changing one needs the author's OK.
const GATE_PATHS = ['.githooks', 'tools/task.js', 'tools/review-queue.js', 'tools/secret-scan.ps1', 'tools/commit-gate.ps1'];

// --- Carrying other sessions' uncommitted lines along (B-081) ---
// The fast-forward in the main folder stops when the branch changes a file
// another session has uncommitted edits in, typically a log line a scheduled
// run left in log.md. For shared bookkeeping files only, and only when a
// three-way merge of HEAD (base), their working copy and the branch's version
// is clean and keeps every line they added, the merge goes ahead: their copy is
// saved first (a file and a git object), HEAD's version is put in place for the
// fast-forward, and the merged file, their lines plus the branch's, is written
// straight after. Anything else (a staged file, another kind of file, a
// conflict, a file changed meanwhile) refuses and touches nothing.
const CARRY_FILES = [
  /^knowledge\/(log|now|lessons|lessons-archive|backlog|ideas|reserve|reserve-archive)\.md$/,
  /^knowledge\/(.+\/)?index\.md$/,
  /^\.claude\/routing-log\.md$/,
];
const nulList = (text) => text.split('\0').filter(Boolean);
function blobAt(rev, file, cwd) {
  const r = spawnSync('git', ['cat-file', 'blob', `${rev}:${file}`], { cwd, maxBuffer: 1 << 28 });
  return r.status === 0 ? r.stdout : null;
}
function reviewDir(cwd) {
  return path.join(path.resolve(cwd, git(['rev-parse', '--git-common-dir'], cwd)), 'faetouched-review');
}
// git merge-file on three buffers; null on a conflict.
function mergeFile(ours, base, theirs, union, cwd) {
  const dir = path.join(reviewDir(cwd), `merge-file-${process.pid}`);
  fs.mkdirSync(dir, { recursive: true });
  try {
    const [o, b, t] = ['ours', 'base', 'theirs'].map((n) => path.join(dir, n));
    fs.writeFileSync(o, ours); fs.writeFileSync(b, base); fs.writeFileSync(t, theirs);
    const r = spawnSync('git', ['merge-file', '-p', ...(union ? ['--union'] : []), o, b, t], { cwd, maxBuffer: 1 << 28 });
    if (r.status === 0) return r.stdout;
    if (r.status > 0) return null;
    throw new Error(`git merge-file failed: ${String(r.stderr)}`);
  } finally { fs.rmSync(dir, { recursive: true, force: true }); }
}
// The lines the other session added (in ours, beyond base) that merged lacks.
function missingLines(ours, base, merged) {
  const count = (buf) => { const m = new Map(); for (const l of buf.toString('latin1').split('\n')) m.set(l, (m.get(l) || 0) + 1); return m; };
  const o = count(ours), b = count(base), m = count(merged);
  const lost = [];
  for (const [line, n] of o) if (n - (b.get(line) || 0) > (m.get(line) || 0)) lost.push(line);
  return lost;
}

function carryPlan(main, tip) {
  const head = git(['rev-parse', 'HEAD'], main);
  const changed = new Set(nulList(git(['diff', '-z', '--name-only', '--no-renames', head, tip], main)));
  const staged = nulList(git(['diff', '-z', '--cached', '--name-only', '--no-renames'], main)).filter((f) => changed.has(f));
  if (staged.length) return { problem: `another session has staged ${staged.join(', ')} in ${main}, and this branch changes it too` };
  const dirty = nulList(git(['diff', '-z', '--name-only', '--no-renames'], main)).filter((f) => changed.has(f));
  const other = dirty.filter((f) => !CARRY_FILES.some((re) => re.test(f)));
  if (other.length) return { problem: `${other.join(', ')}: uncommitted changes in ${main} that this branch also changes, and only shared bookkeeping files (log.md, now.md, indexes...) are carried along` };
  const files = [];
  for (const f of dirty) {
    const base = blobAt(head, f, main), theirs = blobAt(tip, f, main);
    if (base == null || theirs == null) return { problem: `${f}: the branch adds or deletes it while it has uncommitted changes in ${main}` };
    const ours = fs.readFileSync(path.join(main, f));
    const union = git(['check-attr', `--source=${tip}`, 'merge', '--', f], main).endsWith(': union');
    const merged = mergeFile(ours, base, theirs, union, main);
    if (merged == null) return { problem: `${f}: another session's uncommitted lines and this branch's changes overlap (a merge conflict)` };
    const lost = missingLines(ours, base, merged);
    if (lost.length) return { problem: `${f}: merging would drop ${lost.length} of another session's uncommitted line(s)` };
    files.push({ path: f, abs: path.join(main, f), ours, base, theirs, merged, union });
  }
  return { head, files };
}

function carryAlong(main, tip, plan) {
  const stamp = new Date().toISOString().replace(/[:.]/g, '-');
  const dir = path.join(reviewDir(main), `carried-${stamp}`);
  fs.mkdirSync(dir, { recursive: true });
  const save = (buf) => {
    const r = spawnSync('git', ['hash-object', '-w', '--stdin'], { cwd: main, input: buf });
    if (r.status !== 0) throw new Error(`git hash-object failed: ${String(r.stderr)}`);
    return String(r.stdout).trim();
  };
  for (const f of plan.files) {
    fs.writeFileSync(path.join(dir, f.path.replace(/[\\/]/g, '__')), f.ours);
    f.saved = save(f.ours);
  }
  const out = [`task: carrying along another session's uncommitted lines in ${plan.files.map((f) => f.path).join(', ')}.`,
    `      Their copies are saved in ${dir}, and as git objects: ${plan.files.map((f) => `${f.path} ${f.saved}`).join(', ')} (git cat-file blob <hash>).`];
  // Last moment: nothing written since the plan, and main hasn't moved.
  if (git(['rev-parse', 'HEAD'], main) !== plan.head) return { code: 1, out: `${out.join('\n')}\ntask: ${MAIN} moved while preparing; nothing was touched. Merge again.` };
  for (const f of plan.files) {
    if (!fs.readFileSync(f.abs).equals(f.ours)) return { code: 1, out: `${out.join('\n')}\ntask: ${f.path} changed while preparing; nothing was touched. Merge again.` };
  }
  let ff;
  try {
    for (const f of plan.files) fs.writeFileSync(f.abs, f.base);
    ff = run(['merge', '--ff-only', '--no-overwrite-ignore', tip], main);
  } catch (err) {
    ff = { code: 1, out: `task: ${err.message}` };
  }
  out.push(ff.out);
  if (ff.code !== 0) {
    // Put their copies back; a file someone wrote meanwhile is left as it is.
    for (const f of plan.files) {
      try {
        const now = fs.existsSync(f.abs) ? fs.readFileSync(f.abs) : null;
        if (now && now.equals(f.ours)) continue;
        if (now && (now.equals(f.base) || now.equals(f.theirs))) { // ours swapped out, or git wrote the branch's version before failing
          fs.writeFileSync(f.abs, f.ours);
          if (now.equals(f.theirs)) out.push(`task: ${f.path}: git wrote the branch's version before stopping; their copy is put back (git status may need a look).`);
        } else out.push(`task: ${f.path} was written to or removed meanwhile and is left as it is; their earlier copy is git object ${f.saved}.`);
      } catch (err) {
        out.push(`task: couldn't put ${f.path} back (${err.message}); their copy is git object ${f.saved} and in the saved folder above.`);
      }
    }
    return { code: 1, out: out.join('\n') };
  }
  let code = 0;
  for (const f of plan.files) {
    const now = fs.readFileSync(f.abs);
    if (!now.equals(f.theirs)) {
      code = 1;
      out.push(`task: ${f.path} was written to while ${MAIN} moved: left as it is (git object ${save(now)}). Merge by hand: their earlier copy is git object ${f.saved}, the merged copy would have been git object ${save(f.merged)}.`);
      continue;
    }
    fs.writeFileSync(f.abs, f.merged);
    if (!fs.readFileSync(f.abs).equals(f.merged)) { code = 1; out.push(`task: ${f.path} didn't read back as written; their copy is git object ${f.saved}.`); continue; }
    out.push(`task: ${f.path}: their uncommitted lines are back on top of ${MAIN}'s new version${f.union ? ' (union merge)' : ''}.`);
  }
  return { code, moved: true, out: out.join('\n') };
}

function cmdMerge(id, rest, cwd) {
  checkId(id);
  // Run main's committed task.js unless this already is it. The marker counts
  // only when it points at a tools-<pid> folder this code makes in the queue
  // folder, so setting it by hand doesn't let a branch's own copy decide.
  // Real paths throughout: a folder opened through a junction or symlink must
  // still recognise itself, or each copy would start another without end.
  const real = (p) => { try { return fs.realpathSync(p); } catch { return null; } };
  const queueDir = real(path.join(path.resolve(cwd, git(['rev-parse', '--git-common-dir'], cwd)), 'faetouched-review'));
  const marker = process.env.FAETOUCHED_MAIN_TOOLS;
  const markerReal = marker ? real(marker) : null;
  const looksMade = !!markerReal && !!queueDir && path.dirname(markerReal) === queueDir && /^tools-\d+$/.test(path.basename(markerReal));
  const isMainCopy = looksMade && real(__dirname) === markerReal;
  if (!isMainCopy) {
    if (looksMade) throw new Error(`main's copy of task.js didn't recognise itself (${marker}); stopping rather than starting another copy`);
    const dir = mainTools(cwd);
    if (dir) {
      try {
        const r = spawnSync(process.execPath, [path.join(dir, 'task.js'), 'merge', id, ...rest], { cwd, stdio: 'inherit', env: { ...process.env, FAETOUCHED_MAIN_TOOLS: dir } });
        return r.status === null ? 1 : r.status;
      } finally { fs.rmSync(dir, { recursive: true, force: true }); }
    }
  }
  const queueTool = path.join(__dirname, 'review-queue.js'); // main's copy beside main's task.js, or this folder's before main has one
  const branch = `task/${id}`;
  const wt = worktrees(cwd).find((w) => w.branch === branch);
  if (!wt) throw new Error(`${branch} has no worktree: node tools/task.js new ${id}`);
  const main = mainFolder(cwd);
  if (gitOk(['status', '--porcelain', '--untracked-files=no'], wt.path)) throw new Error(`${wt.path} has uncommitted changes: commit them (they get reviewed) or set them aside first`);

  // 1. Bring main into the task branch, in the task's worktree, so main can
  //    then simply move forward to the branch (a fast-forward keeps every
  //    reviewed commit's hash). A clean merge needs no review; a conflicted
  //    one stops here, and its resolution is committed and reviewed like any commit.
  if (run(['merge-base', '--is-ancestor', MAIN, branch], cwd).code !== 0) {
    const r = run(['merge', '--no-edit', '-m', `Merge ${MAIN} into ${branch}`, MAIN], wt.path);
    if (r.code !== 0) {
      console.log(`task: merging ${MAIN} into ${branch} stopped:\n${r.out}`);
      console.log(`Resolve the conflicts in ${wt.path} and commit (that commit is queued for review), or run git merge --abort there.`);
      return 1;
    }
    console.log(`task: brought ${MAIN} into ${branch} (clean merge).`);
  }

  // 2. The reviews, for the exact commit that will be merged.
  const tip = git(['rev-parse', branch], cwd);
  const check = spawnSync(process.execPath, [queueTool, 'check', tip], { cwd, encoding: 'utf8' });
  process.stdout.write((check.stdout || '') + (check.status > 1 ? check.stderr || '' : ''));
  if (check.status !== 0) return 1;

  // A branch that changes the commit gate (hooks, this tool, the queue, the
  // scripts pre-commit runs) could stop every session's commits or let its own
  // work through. Such a merge needs the author's OK.
  if (run(['diff', '--quiet', MAIN, tip, '--', ...GATE_PATHS], cwd).code !== 0 && !rest.includes('--allow-gate-change')) {
    console.log(`task: ${branch} changes the commit gate (${GATE_PATHS.join(', ')}). Merge it only with the author's OK: node tools/task.js merge ${id} --allow-gate-change`);
    return 1;
  }

  // 3. Move main forward in the main folder, to the commit just checked (not
  //    the branch name, which could move meanwhile). Other sessions'
  //    uncommitted edits there are kept: git refuses if the branch changes one
  //    of their files, and --no-overwrite-ignore keeps ignored local files
  //    (credentials, caches) that the branch would start tracking. Edits in
  //    shared bookkeeping files (a scheduled run's log line) are carried
  //    along instead (B-081, see carryAlong).
  const carry = carryPlan(main, tip);
  if (carry.problem) {
    console.log(`task: ${MAIN} was not moved: ${carry.problem}\nWait for that session's commit, then merge again (knowledge/playbooks/git-basics.md, "Working beside another session").`);
    return 1;
  }
  const ff = carry.files.length ? carryAlong(main, tip, carry) : run(['merge', '--ff-only', '--no-overwrite-ignore', tip], main);
  console.log(ff.out);
  if (ff.code !== 0 && ff.moved) {
    console.log(`task: ${MAIN} now includes ${branch}, but a carried-along file needs a look (above); the task's folder and branch were kept.`);
    return 1;
  }
  if (ff.code !== 0) {
    console.log(`task: ${MAIN} was not moved. If git named files with local changes, another session is editing them: wait for its commit, or see knowledge/playbooks/git-basics.md "Working beside another session".`);
    return 1;
  }
  console.log(`task: ${MAIN} now includes ${branch}. Pushing to GitHub stays the author's call.`);

  // 4. Clean up (B-067, the author's call, 2026-11-25): the branch is in main
  //    now, so its folder and branch go, through git's own safe commands only
  //    (removeTask). --keep leaves them, for a next slice on the same branch.
  const realOf = (p) => { try { return fs.realpathSync(p).toLowerCase(); } catch { return String(p).toLowerCase(); } };
  const here = realOf(cwd), there = realOf(wt.path);
  if (rest.includes('--keep')) {
    console.log(`task: kept ${wt.path} and ${branch} (--keep). Remove them later: node tools/task.js remove ${id} --yes`);
  } else if (here === there || here.startsWith(there + path.sep)) {
    console.log(`task: kept ${wt.path} and ${branch}: this merge ran from inside that folder, which can't remove itself. From the main folder: node tools/task.js remove ${id} --yes`);
  } else {
    const problem = removeTask(id, cwd);
    if (problem) console.log(`task: left the folder or branch in place: ${problem}\nLook, then: node tools/task.js remove ${id} --yes`);
  }
  return 0;
}

// Removes a task's worktree and branch with git's own safe commands: `worktree
// remove` refuses a folder with uncommitted or untracked files, and `branch -d`
// refuses a branch with commits not in main, so nothing unmerged can be lost.
// Returns null, or the reason it stopped (what was already removed stays removed).
function removeTask(id, cwd) {
  const branch = `task/${id}`;
  const wt = worktrees(cwd).find((w) => w.branch === branch);
  const main = mainFolder(cwd);
  if (wt) {
    const r = run(['worktree', 'remove', wt.path], main);
    if (r.code !== 0) return `git worktree remove refused (uncommitted or untracked files, or a program still using the folder?):\n${r.out}`;
    console.log(`task: removed the folder ${wt.path}.`);
  }
  if (gitOk(['rev-parse', '-q', '--verify', `refs/heads/${branch}`], main)) {
    const r = run(['branch', '-d', branch], main); // -d refuses an unmerged branch
    if (r.code !== 0) return `git branch -d refused (not merged into ${MAIN}?):\n${r.out}`;
    console.log(`task: deleted the branch ${branch} (its commits stay in ${MAIN}).`);
  }
  return null;
}

// By hand, for a merge that kept its folder (--keep, or run from inside it).
// --yes stays as a deliberate step; the commands refuse anything unmerged.
function cmdRemove(id, args, cwd) {
  checkId(id);
  if (!args.includes('--yes')) throw new Error('rerun with --yes to remove the worktree and branch (git refuses an unmerged branch or a folder with stray files)');
  const problem = removeTask(id, cwd);
  if (problem) throw new Error(problem);
  return 0;
}

// GitHub Issue bridge (equal workflow for Claude, Antigravity, and external contributors):
//   node tools/task.js gh-new <issue#>   fetch issue title, label status:in-progress, make .tasks/gh-<N> on task/gh-<N>-<slug>
//   node tools/task.js gh-pr  <issue#>   run tools/verify.js --changed, push feature branch, open PR closing #<N>
//   node tools/task.js gh-status         list open GitHub Issues labelled status:in-progress or agent-ready
function slugify(s) {
  return String(s || '').toLowerCase().replace(/^\[[^\]]+\]\s*/, '').replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '').slice(0, 36) || 'work';
}

function cmdGhNew(num, cwd) {
  if (!/^\d+$/.test(num || '')) throw new Error('give a numeric GitHub Issue number, e.g. node tools/task.js gh-new 42');
  const main = mainFolder(cwd);
  const view = spawnSync('gh', ['issue', 'view', num, '--json', 'title,url'], { cwd: main, encoding: 'utf8' });
  const info = view.status === 0 ? JSON.parse(view.stdout) : { title: `issue-${num}`, url: `#${num}` };
  const branch = `task/gh-${num}-${slugify(info.title)}`;
  const wt = taskFolder(main, `gh-${num}`);
  const existing = worktrees(cwd).find((w) => w.path === wt || w.branch === branch);
  if (existing) { console.log(`task: issue #${num} already has worktree ${existing.path} (${existing.branch})`); return 0; }
  const hasBranch = gitOk(['rev-parse', '-q', '--verify', `refs/heads/${branch}`], cwd);
  const r = hasBranch ? run(['worktree', 'add', wt, branch], main) : run(['worktree', 'add', '-b', branch, wt, MAIN], main);
  if (r.code !== 0) throw new Error(`git worktree add failed:\n${r.out}`);
  spawnSync('gh', ['issue', 'edit', num, '--add-label', 'status:in-progress', '--remove-label', 'status:ready'], { cwd: main, encoding: 'utf8' });
  console.log(`task: ready for issue #${num} (${info.url})\n  worktree: ${wt}\n  branch:   ${branch}\n  when done: node tools/task.js gh-pr ${num}`);
  return 0;
}

function cmdGhPr(num, cwd) {
  if (!/^\d+$/.test(num || '')) throw new Error('give a numeric GitHub Issue number, e.g. node tools/task.js gh-pr 42');
  const wt = worktrees(cwd).find((w) => (w.branch || '').startsWith(`task/gh-${num}`));
  const dir = wt ? wt.path : cwd;
  const branch = git(['rev-parse', '--abbrev-ref', 'HEAD'], dir);
  if (branch === MAIN) throw new Error('refusing gh-pr from main; switch to a task/feature branch');
  const v = spawnSync(process.execPath, [path.join(dir, 'tools', 'verify.js'), '--changed'], { cwd: dir, stdio: 'inherit' });
  if (v.status !== 0) throw new Error('verify.js --changed failed; fix problems before opening a PR');
  const push = run(['push', '-u', 'origin', branch], dir);
  if (push.code !== 0) throw new Error(`git push failed:\n${push.out}`);
  const pr = spawnSync('gh', ['pr', 'create', '--fill', '--body', `Closes #${num}\n\nVerified with \`node tools/verify.js --changed\`.`], { cwd: dir, stdio: 'inherit' });
  return pr.status || 0;
}

function cmdGhStatus(cwd) {
  const r = spawnSync('gh', ['issue', 'list', '--state', 'open', '--limit', '30'], { cwd, stdio: 'inherit' });
  return r.status || 0;
}

function main(argv) {
  const [cmd, id, ...rest] = argv;
  const cwd = process.cwd();
  switch (cmd) {
    case 'new': return cmdNew(id, cwd);
    case 'status': return cmdStatus(id, cwd);
    case 'merge': return cmdMerge(id, rest, cwd);
    case 'remove': return cmdRemove(id, rest, cwd);
    case 'gh-new': return cmdGhNew(id, cwd);
    case 'gh-pr': return cmdGhPr(id, cwd);
    case 'gh-status': return cmdGhStatus(cwd);
    default:
      console.log('usage: node tools/task.js new|status|merge|remove <B-NNN> | gh-new|gh-pr <issue#> | gh-status');
      return cmd ? 2 : 0;
  }
}

if (require.main === module) {
  try {
    process.exitCode = main(process.argv.slice(2));
  } catch (err) {
    console.error(`task: ${err.message}`);
    process.exitCode = 2;
  }
}

module.exports = { worktrees, mainFolder, TASKS_DIR, OLD_TASKS_DIR, taskFolder, mainOfTaskFolder };
