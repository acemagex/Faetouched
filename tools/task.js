// One worktree and branch per task (B-048; GitHub PR workflow since 2026-12-19).
//
// A worktree is a second working folder of the same repository, with its own
// branch checked out: an agent or contributor works and commits there while the
// main folder (the Prism instance the game runs from) stays clean on main.
//
// Primary GitHub Issue / PR commands (equal for Claude, Antigravity, and contributors):
//   node tools/task.js gh-new <issue#>          label status:in-progress, sync Project #1, make .tasks/gh-<N> on task/gh-<N>-<slug>
//   node tools/task.js gh-pr <issue#>           run tools/verify.js --changed, push branch, open PR closing #<N>
//   node tools/task.js gh-status                show active task worktrees, open PRs, and in-progress / agent-ready issues
//   node tools/task.js gh-remove <issue#> --yes safely remove merged worktree & branch after PR lands
//
// Older commands by backlog number, for worktrees without a GitHub issue:
//   node tools/task.js new|status|remove <B-NNN>
// Nothing here merges: a branch reaches main only through a pull request.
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

function hasProtectedOrigin(cwd) {
  const url = gitOk(['remote', 'get-url', 'origin'], cwd) || '';
  return /github\.com[:/]acemagex\/Faetouched(?:\.git)?$/i.test(url);
}

function cmdNew(id, cwd) {
  checkId(id);
  if (hasProtectedOrigin(cwd)) {
    console.log('task: note — `task.js new B-NNN` is the legacy backlog workflow. For GitHub Issues use: node tools/task.js gh-new <issue#>');
  }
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
    `Work and commit there with absolute paths or git -C, not a cd into it (a cd moves the session's folder there).`,
    `The game still runs from ${main} on ${MAIN}: changes reach it only through a pull request (push ${branch}, then gh pr create) and a pull of ${MAIN} there.`,
    'Ignored files (mod jars, reference/source, node_modules) exist only in the main folder: read them there.',
  ].join('\n'));
  return 0;
}

function cmdStatus(id, cwd) {
  const list = worktrees(cwd).filter((w) => (w.branch || '').startsWith('task/') && (!id || w.branch === `task/${id}`));
  if (!list.length) { console.log(`task: no task worktrees${id ? ` for ${id}` : ''}.`); return 0; }
  for (const w of list) {
    const ahead = gitOk(['rev-list', '--count', `${MAIN}..${w.branch}`], cwd);
    const behind = gitOk(['rev-list', '--count', `${w.branch}..${MAIN}`], cwd);
    const dirty = gitOk(['status', '--porcelain'], w.path);
    console.log(`${w.branch.padEnd(12)} ${ahead} ahead, ${behind} behind ${MAIN}${dirty ? '; uncommitted changes' : ''}`);
    console.log(`             ${w.path}`);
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

// Run from outside the task's folder, once its pull request is merged and main pulled.
// --yes stays as a deliberate step; the commands refuse anything unmerged.
function cmdRemove(id, args, cwd) {
  checkId(id);
  if (!args.includes('--yes')) throw new Error('rerun with --yes to remove the worktree and branch (git refuses an unmerged branch or a folder with stray files)');
  const problem = removeTask(id, cwd);
  if (problem) throw new Error(problem);
  return 0;
}

// GitHub Issue bridge (equal workflow for Claude, Antigravity, and external contributors):
//   node tools/task.js gh-new <issue#>          fetch issue title, label status:in-progress, sync Project #1, make .tasks/gh-<N> on task/gh-<N>-<slug>
//   node tools/task.js gh-pr  <issue#>          verify clean tree + tools/verify.js --changed, push feature branch, open PR closing #<N>
//   node tools/task.js gh-status                show active worktrees, open PRs, and in-progress / agent-ready GitHub Issues
//   node tools/task.js gh-remove <issue#> --yes remove merged .tasks/gh-<N> worktree and local branch safely
function slugify(s) {
  return String(s || '').toLowerCase().replace(/^\[[^\]]+\]\s*/, '').replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '').slice(0, 36) || 'work';
}

function syncProjectReadiness(num, { statusName, readinessName }, cwd) {
  try {
    const itemsRes = spawnSync('gh', ['project', 'item-list', '1', '--owner', 'acemagex', '--limit', '100', '--format', 'json'], { cwd, encoding: 'utf8' });
    if (itemsRes.status !== 0 || !itemsRes.stdout) return;
    const item = (JSON.parse(itemsRes.stdout).items || []).find((it) => it.content && String(it.content.number) === String(num));
    if (!item) return;
    const projRes = spawnSync('gh', ['project', 'view', '1', '--owner', 'acemagex', '--format', 'json'], { cwd, encoding: 'utf8' });
    const fieldsRes = spawnSync('gh', ['project', 'field-list', '1', '--owner', 'acemagex', '--format', 'json'], { cwd, encoding: 'utf8' });
    if (projRes.status !== 0 || fieldsRes.status !== 0) return;
    const projectId = JSON.parse(projRes.stdout).id;
    const fields = JSON.parse(fieldsRes.stdout).fields || [];
    const setOpt = (fieldName, optName) => {
      if (!optName) return;
      const f = fields.find((x) => x.name === fieldName);
      const opt = f && (f.options || []).find((o) => o.name === optName);
      if (!f || !opt) return;
      spawnSync('gh', ['project', 'item-edit', '--project-id', projectId, '--id', item.id, '--field-id', f.id, '--single-select-option-id', opt.id], { cwd, encoding: 'utf8' });
    };
    setOpt('Status', statusName);
    setOpt('Readiness', readinessName);
  } catch {
    // Non-fatal: external contributors or tokens without project scope still work cleanly.
  }
}

// The issue's fields from `gh issue view`, or null when gh can't read it.
function readIssue(num, fields, cwd) {
  const r = spawnSync('gh', ['issue', 'view', num, '--json', fields], { cwd, encoding: 'utf8' });
  return r.status === 0 ? JSON.parse(r.stdout) : null;
}
const labelNames = (issue) => issue.labels.map((l) => l.name);

// Claims an issue: status:in-progress replaces every other status: label, since
// tools/check-issues.js wants exactly one. Returns null, or why it didn't happen.
// Not fatal: a contributor without label rights still gets a worktree.
const IN_PROGRESS = 'status:in-progress';
function claimLabel(num, issue, cwd) {
  if (!issue) return `could not read issue #${num}, so its labels are unchanged: it should have ${IN_PROGRESS} and no other status: label`;
  const names = labelNames(issue);
  const others = names.filter((l) => l.startsWith('status:') && l !== IN_PROGRESS);
  if (!others.length && names.includes(IN_PROGRESS)) return null;
  const args = ['issue', 'edit', num, '--add-label', IN_PROGRESS, ...others.flatMap((l) => ['--remove-label', l])];
  const r = spawnSync('gh', args, { cwd, encoding: 'utf8' });
  if (r.status === 0) return null;
  const why = (r.stderr || (r.error && r.error.message) || `exit ${r.status}`).trim();
  return `the labels of issue #${num} did not change (${why}). To retry: gh ${args.join(' ')}`;
}

function cmdGhNew(num, cwd) {
  if (!/^\d+$/.test(num || '')) throw new Error('give a numeric GitHub Issue number, e.g. node tools/task.js gh-new 42');
  const main = mainFolder(cwd);
  // Best-effort refresh of origin/main so new branches start current.
  const fetched = run(['fetch', '--quiet', 'origin', MAIN], main);
  const startRef = fetched.code === 0 && gitOk(['rev-parse', '-q', '--verify', `refs/remotes/origin/${MAIN}`], main)
    ? `origin/${MAIN}`
    : MAIN;
  const issue = readIssue(num, 'title,url,labels', main);
  const info = issue || { title: `issue-${num}`, url: `#${num}` };
  const branch = `task/gh-${num}-${slugify(info.title)}`;
  const wt = taskFolder(main, `gh-${num}`);
  const existing = worktrees(cwd).find((w) => w.path === wt || (w.branch || '').startsWith(`task/gh-${num}-`));
  if (existing) { console.log(`task: issue #${num} already has worktree ${existing.path} (${existing.branch})`); return 0; }
  if (fs.existsSync(wt)) throw new Error(`${wt} exists but isn't a worktree of ${branch}: inspect it before reusing`);
  const hasBranch = gitOk(['rev-parse', '-q', '--verify', `refs/heads/${branch}`], cwd);
  const r = hasBranch ? run(['worktree', 'add', wt, branch], main) : run(['worktree', 'add', '-b', branch, wt, startRef], main);
  if (r.code !== 0) throw new Error(`git worktree add failed:\n${r.out}`);
  const labelProblem = claimLabel(num, issue, main);
  syncProjectReadiness(num, { statusName: 'In Progress', readinessName: 'In Progress' }, main);
  console.log([
    `task: ready for issue #${num} (${info.url})`,
    `  worktree: ${wt}`,
    `  branch:   ${branch} (from ${startRef})`,
    `  work with absolute paths or git -C (never cd into the worktree).`,
    `  when done: node tools/task.js gh-pr ${num}`,
  ].join('\n'));
  if (labelProblem) console.error(`task: warning: ${labelProblem}`);
  return 0;
}

function cmdGhPr(num, cwd) {
  if (!/^\d+$/.test(num || '')) throw new Error('give a numeric GitHub Issue number, e.g. node tools/task.js gh-pr 42');
  const wt = worktrees(cwd).find((w) => (w.branch || '').startsWith(`task/gh-${num}`));
  const dir = wt ? wt.path : cwd;
  const branch = git(['rev-parse', '--abbrev-ref', 'HEAD'], dir);
  if (branch === MAIN) throw new Error('refusing gh-pr from main; switch to a task/feature branch');
  const dirty = gitOk(['status', '--porcelain'], dir);
  if (dirty) throw new Error(`${dir} has uncommitted or untracked changes; commit or clean them before opening a PR`);
  const v = spawnSync(process.execPath, [path.join(dir, 'tools', 'verify.js'), '--changed'], { cwd: dir, stdio: 'inherit' });
  if (v.status !== 0) throw new Error('verify.js --changed failed; fix problems before opening a PR');
  const push = run(['push', '-u', 'origin', branch], dir);
  if (push.code !== 0) throw new Error(`git push failed:\n${push.out}`);
  const body = [
    `Closes #${num}`,
    '',
    '## Verification',
    '- [x] `node tools/verify.js --changed` passed',
  ].join('\n');
  const pr = spawnSync('gh', ['pr', 'create', '--fill', '--body', body], { cwd: dir, stdio: 'inherit' });
  return pr.status || 0;
}

function cmdGhStatus(cwd) {
  const wts = worktrees(cwd).filter((w) => w.branch && w.branch !== MAIN && w.branch !== 'board/room');
  console.log('=== Local feature/task worktrees ===');
  if (!wts.length) {
    console.log('  (none)');
  } else {
    for (const w of wts) {
      const ahead = gitOk(['rev-list', '--count', `${MAIN}..${w.branch}`], cwd) || '?';
      const behind = gitOk(['rev-list', '--count', `${w.branch}..${MAIN}`], cwd) || '?';
      const dirty = gitOk(['status', '--porcelain'], w.path) ? '; dirty' : '';
      console.log(`  ${w.branch} (${ahead} ahead, ${behind} behind ${MAIN}${dirty}) — ${w.path}`);
    }
  }
  console.log('\n=== Open Pull Requests ===');
  spawnSync('gh', ['pr', 'list', '--state', 'open', '--limit', '20'], { cwd, stdio: 'inherit' });
  console.log('\n=== Open GitHub Issues (status:in-progress & agent-ready) ===');
  const r = spawnSync('gh', ['issue', 'list', '--state', 'open', '--search', 'label:status:in-progress,agent-ready', '--limit', '30'], { cwd, stdio: 'inherit' });
  return r.status || 0;
}

function cmdGhRemove(num, args, cwd) {
  if (!/^\d+$/.test(num || '')) throw new Error('give a numeric GitHub Issue number, e.g. node tools/task.js gh-remove 42 --yes');
  if (!args.includes('--yes')) throw new Error('rerun with --yes to remove the merged worktree and branch (git refuses unmerged branches or stray files)');
  const main = mainFolder(cwd);
  const wt = worktrees(cwd).find((w) => (w.branch || '').startsWith(`task/gh-${num}-`) || w.path === taskFolder(main, `gh-${num}`));
  const branch = wt ? wt.branch : gitOk(['branch', '--list', `task/gh-${num}-*`, '--format=%(refname:short)'], main);
  if (wt) {
    const r = run(['worktree', 'remove', wt.path], main);
    if (r.code !== 0) throw new Error(`git worktree remove refused:\n${r.out}`);
    console.log(`task: removed worktree ${wt.path}.`);
  }
  if (branch) {
    const r = run(['branch', '-d', branch], main);
    if (r.code !== 0) throw new Error(`git branch -d refused (pull main first if PR was just merged):\n${r.out}`);
    console.log(`task: deleted merged branch ${branch}.`);
  }
  if (!wt && !branch) console.log(`task: no local worktree or branch found for issue #${num}.`);
  // A merged "Closes #N" closes the issue. One still open is no longer being worked
  // on, and only a person knows its next status, so say so instead of guessing.
  const issue = readIssue(num, 'state,labels', main);
  if (!issue) console.error(`task: warning: could not read issue #${num}: check that it is closed or has the right status: label.`);
  else if (issue.state === 'OPEN' && labelNames(issue).includes(IN_PROGRESS)) {
    console.log(`task: issue #${num} is still open with ${IN_PROGRESS}: close it, or give it the status: label it should have now.`);
  }
  return 0;
}

function main(argv) {
  const [cmd, id, ...rest] = argv;
  const cwd = process.cwd();
  switch (cmd) {
    case 'new': return cmdNew(id, cwd);
    case 'status': return cmdStatus(id, cwd);
    case 'remove': return cmdRemove(id, rest, cwd);
    case 'gh-new': return cmdGhNew(id, cwd);
    case 'gh-pr': return cmdGhPr(id, cwd);
    case 'gh-status': return cmdGhStatus(cwd);
    case 'gh-remove': return cmdGhRemove(id, rest, cwd);
    default:
      console.log('usage: node tools/task.js gh-new|gh-pr <issue#> | gh-remove <issue#> --yes | gh-status | [older] new|status|remove <B-NNN>');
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
