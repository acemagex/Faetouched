// End-to-end test of the task branches, the review queue and the merge gate
// (B-048), in a scratch repository built from this one's hooks and tools.
// Run with: node tools/test-review-queue.js   (about a minute: real git, real hooks)
'use strict';
const assert = require('assert');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawnSync } = require('child_process');

const ROOT = path.join(__dirname, '..');
const scratch = fs.mkdtempSync(path.join(os.tmpdir(), 'review-queue-test-'));
const repo = path.join(scratch, 'repo');
let passed = 0;
const step = (name, fn) => { fn(); passed++; console.log(`ok - ${name}`); };

// Environments: Claude (as the gate sees it) without a review on record, and the author.
const base = { ...process.env };
delete base.CLAUDE_COMMIT_GATE;
const CLAUDE = { ...base, CLAUDECODE: '1', CLAUDE_CODE_SESSION_ID: 'testsess-0000', CLAUDE_COMMIT_GATE: JSON.stringify({ files: 8, waiver: false, reviews: {} }) };
const AUTHOR = { ...base };
delete AUTHOR.CLAUDECODE;
delete AUTHOR.CLAUDE_CODE_SESSION_ID;

function sh(cmd, args, cwd, env = CLAUDE) {
  const r = spawnSync(cmd, args, { cwd, env, encoding: 'utf8' });
  return { code: r.status, out: `${r.stdout || ''}${r.stderr || ''}` };
}
const git = (args, cwd = repo, env) => sh('git', args, cwd, env);
const node = (script, args, cwd = repo, env) => sh(process.execPath, [path.join(cwd, 'tools', script), ...args], cwd, env);
const must = (r, what) => { assert.strictEqual(r.code, 0, `${what} failed:\n${r.out}`); return r.out; };
const write = (dir, rel, text) => { fs.mkdirSync(path.dirname(path.join(dir, rel)), { recursive: true }); fs.writeFileSync(path.join(dir, rel), text); };
function commit(dir, files, message, env) {
  for (const [rel, text] of Object.entries(files)) write(dir, rel, text);
  must(git(['add', '--', ...Object.keys(files)], dir, env), 'git add');
  return git(['commit', '-q', '-m', message], dir, env);
}
const head = (dir = repo) => git(['rev-parse', 'HEAD'], dir).out.trim();

try {
  // --- a scratch repository with this repository's hooks and tools ---
  fs.mkdirSync(repo);
  for (const f of ['.githooks/pre-commit', '.githooks/post-commit', '.githooks/reference-transaction',
    'tools/review-queue.js', 'tools/task.js', 'tools/kubejs-lint.js', 'tools/jar.js', 'tools/secret-scan.ps1',
    'tools/commit-gate.ps1', 'reference/kubejs-remaps.json']) {
    write(repo, f, fs.readFileSync(path.join(ROOT, f)));
  }
  write(repo, '.gitignore', '/.tasks/\n/.claude/worktrees/\n');
  write(repo, '.gitattributes', fs.readFileSync(path.join(ROOT, '.gitattributes'))); // log.md merge=union (B-081)
  must(git(['init', '-q', '-b', 'main']), 'init');
  must(git(['config', 'user.name', 'Test']), 'config');
  must(git(['config', 'user.email', 'test@example.invalid']), 'config');
  must(git(['config', 'core.hooksPath', '.githooks']), 'config');
  must(git(['add', '--', '.']), 'add');
  must(git(['commit', '-q', '-m', 'init'], repo, AUTHOR), 'first commit');

  step('a small direct commit to main still works', () => {
    must(commit(repo, { 'notes.md': 'claim\n' }, 'claim B-900'), 'direct commit');
  });

  let wt;
  step('task new makes a worktree on task/B-900', () => {
    const out = must(node('task.js', ['new', 'B-900']), 'task new');
    wt = path.join(repo, '.tasks', 'B-900');
    assert.ok(fs.existsSync(path.join(wt, 'tools', 'review-queue.js')), out);
    assert.strictEqual(git(['symbolic-ref', '--short', 'HEAD'], wt).out.trim(), 'task/B-900');
  });

  let bad;
  step('a big commit on a task branch passes the gate, warns from the linter and is queued', () => {
    const files = { 'minecraft/kubejs/server_scripts/t.js': 'function now(mob) { return mob.level().getGameTime() }\n' };
    for (let i = 0; i < 9; i++) files[`docs/f${i}.md`] = `file ${i}\n`;
    const r = commit(wt, files, 'Add the test script\n\nNine notes and a script.');
    assert.strictEqual(r.code, 0, r.out);
    assert.match(r.out, /kubejs-lint: .*t\.js:1: warning: \.level\(\)/);
    assert.match(r.out, /queued for review on task\/B-900/);
    bad = head(wt);
    assert.match(must(node('review-queue.js', ['status', '--branch', 'task/B-900'], wt), 'status'), /pending/);
  });

  step('the same big commit on main is still blocked by the commit gate', () => {
    const files = {};
    for (let i = 0; i < 9; i++) files[`main/f${i}.md`] = `m ${i}\n`;
    const r = commit(repo, files, 'big direct commit');
    assert.notStrictEqual(r.code, 0, r.out);
    assert.match(r.out, /commit-gate: blocked/);
    must(git(['reset', '-q', '--', 'main']), 'unstage');
    fs.rmSync(path.join(repo, 'main'), { recursive: true });
  });

  step('merging an unreviewed branch is refused by the helper, and by the hook wherever refusing is free', () => {
    // Another session's edits in the main folder: one staged, one not.
    write(repo, 'notes.md', 'claim\nunstaged edit\n');
    write(repo, 'other.md', 'staged by another session\n');
    must(git(['add', '--', 'other.md']), 'stage other');
    const before = git(['status', '--porcelain']).out;
    const r = node('task.js', ['merge', 'B-900']);
    assert.strictEqual(r.code, 1, r.out);
    assert.match(r.out, /not yet reviewed/);
    assert.strictEqual(git(['status', '--porcelain']).out, before, 'the helper touched nothing');
    // Moves of main that write nothing into the main folder are refused, for any tool:
    // update-ref from the task's worktree and from the main folder itself (forced
    // updates send an all-zero old value).
    const mainBefore = head();
    for (const env of [CLAUDE, AUTHOR]) {
      for (const where of [wt, repo]) {
        const u = git(['update-ref', 'refs/heads/main', 'task/B-900'], where, env);
        assert.notStrictEqual(u.code, 0, `update-ref: ${u.out}`);
        assert.match(u.out, /refused to move main/);
      }
    }
    assert.strictEqual(head(), mainBefore);
    assert.strictEqual(git(['status', '--porcelain']).out, before, 'refusals left the folder as it was');
    // git itself refuses branch -f on a branch checked out elsewhere.
    assert.notStrictEqual(git(['branch', '-f', 'main', 'task/B-900'], wt).code, 0);
    must(git(['reset', '-q', '--', 'other.md']), 'unstage other');
    fs.rmSync(path.join(repo, 'other.md'));
    write(repo, 'notes.md', 'claim\n');
  });

  step('the gate runs main\'s committed script: a half-edited copy on disk doesn\'t matter, a broken committed one fails open', () => {
    const rq = path.join(repo, 'tools', 'review-queue.js');
    const good = fs.readFileSync(rq);
    fs.writeFileSync(rq, 'this is not javascript (\n' + good);
    try {
      const r = commit(repo, { 'notes.md': 'claim\nwhile edited\n' }, 'commit while the script on disk is half-edited');
      assert.strictEqual(r.code, 0, r.out);
      assert.doesNotMatch(r.out, /skipped/);
      // Still refuses with the committed copy, whatever the disk holds.
      assert.match(git(['update-ref', 'refs/heads/main', 'task/B-900']).out, /refused to move main/);
      // A broken copy committed on main: later commits pass with a notice.
      must(commit(repo, { 'tools/review-queue.js': fs.readFileSync(rq) }, 'commit the broken copy'), 'commit broken');
      const r2 = commit(repo, { 'notes.md': 'claim\nafter broken\n' }, 'commit while main\'s copy is broken');
      assert.strictEqual(r2.code, 0, r2.out);
      assert.match(r2.out, /merge gate skipped after an error/);
    } finally { fs.writeFileSync(rq, good); }
    must(commit(repo, { 'tools/review-queue.js': good }, 'restore the script'), 'restore');
    must(commit(repo, { 'notes.md': 'claim\n' }, 'notes back'), 'notes back');
  });

  step('a reviewer claims the oldest entry, gets a brief with the lint result, and records a FAIL', () => {
    assert.match(node('review-queue.js', ['record', bad, 'PASS'], wt).out, /not claimed/);
    const brief = must(node('review-queue.js', ['next', '--branch', 'task/B-900'], wt), 'next');
    assert.match(brief, new RegExp(`REVIEW-QUEUE JOB ${bad}`));
    assert.match(brief, /kubejs-lint: minecraft\/kubejs\/server_scripts\/t\.js:1: \.level\(\)/);
    assert.match(brief, /Nine notes and a script/);
    const busy = node('review-queue.js', ['next', '--branch', 'task/B-900'], wt);
    assert.strictEqual(busy.code, 4, busy.out);
    assert.match(node('review-queue.js', ['record', bad, 'FAIL'], wt).out, /needs --findings/);
    must(node('review-queue.js', ['record', bad, 'FAIL', '--findings', '1. t.js:1 level() is hidden; use mob.level.'], wt), 'record FAIL');
    assert.match(must(node('review-queue.js', ['status', '--branch', 'task/B-900'], wt), 'status'), /FAIL[\s\S]*level\(\) is hidden/);
    const m = node('task.js', ['merge', 'B-900']);
    assert.strictEqual(m.code, 1, m.out);
    assert.match(m.out, /FAILED review/);
  });

  let fix;
  step('the fix is a new commit naming the failed one, and its delta review clears it', () => {
    must(commit(wt, { 'minecraft/kubejs/server_scripts/t.js': 'function now(mob) { return mob.level.getLevelData().getGameTime() }\n' },
      `Fix the test script\n\nReview-fix: ${bad.slice(0, 9)}`), 'fix commit');
    fix = head(wt);
    const brief = must(node('review-queue.js', ['next', '--branch', 'task/B-900'], wt), 'next');
    assert.match(brief, /delta review/);
    assert.match(brief, /level\(\) is hidden; use mob\.level/);
    assert.match(brief, /kubejs-lint: clean/);
    must(node('review-queue.js', ['record', fix, 'PASS'], wt), 'record PASS');
    const st = must(node('review-queue.js', ['status', '--branch', 'task/B-900'], wt), 'status');
    assert.match(st, new RegExp(`${bad.slice(0, 9)}.*cleared \\(fixed by ${fix.slice(0, 9)}\\)`));
  });

  step('a cleared FAIL blocks again when its fix is dropped from the branch', () => {
    must(git(['reset', '-q', '--hard', bad], wt), 'drop the fix');
    const r = node('task.js', ['merge', 'B-900']);
    assert.strictEqual(r.code, 1, r.out);
    assert.match(r.out, /its passing fix .* is not part of what would be merged/);
    assert.notStrictEqual(git(['update-ref', 'refs/heads/main', 'task/B-900'], wt).code, 0, 'update-ref with the fix dropped');
    must(git(['reset', '-q', '--hard', fix], wt), 'put the fix back');
  });

  step('main moved meanwhile: the helper brings it in, then merges; reviewed hashes survive', () => {
    must(commit(repo, { 'notes.md': 'claim\nnow.md line\n' }, 'now.md update'), 'main moves on');
    const r = node('task.js', ['merge', 'B-900']);
    assert.strictEqual(r.code, 0, r.out);
    assert.match(r.out, /brought main into task\/B-900/);
    assert.match(r.out, /clear to merge/);
    assert.strictEqual(git(['merge-base', '--is-ancestor', bad, 'main']).code, 0);
    assert.strictEqual(git(['merge-base', '--is-ancestor', fix, 'main']).code, 0);
    assert.ok(fs.existsSync(path.join(repo, 'minecraft/kubejs/server_scripts/t.js')));
    // B-067: the merged task's folder and branch are removed by the merge itself.
    assert.match(r.out, /removed the folder .*B-900/);
    assert.match(r.out, /deleted the branch task\/B-900/);
    assert.ok(!fs.existsSync(wt), 'the worktree folder is gone');
    assert.notStrictEqual(git(['rev-parse', '-q', '--verify', 'refs/heads/task/B-900']).code, 0, 'the branch is gone');
  });

  step('other branches (like reserve/<date> runs) are never queued and merge as before', () => {
    must(git(['switch', '-q', '-c', 'reserve/2026-11-23', 'main']), 'reserve branch');
    must(commit(repo, { 'side/a.md': 'a\n' }, 'reserve a'), 'reserve a');
    must(commit(repo, { 'side/b.md': 'b\n' }, 'reserve b'), 'reserve b');
    must(git(['switch', '-q', 'main']), 'back to main');
    assert.match(node('review-queue.js', ['status', '--all']).out, /^(?![\s\S]*reserve a)/);
    must(git(['merge', '--ff-only', 'reserve/2026-11-23'], repo, CLAUDE), 'reserve merge');
  });

  step('a branch bringing a broken gate script is still refused (main\'s copy runs)', () => {
    must(node('task.js', ['new', 'B-903']), 'task new B-903');
    const wt4 = path.join(repo, '.tasks', 'B-903');
    must(commit(wt4, { 'tools/review-queue.js': 'syntax error (\n', 'notes.md': 'claim\nchanged by B-903\n' }, 'break the gate and edit notes'), 'B-903 commit');
    // The hook runs in the worktree, where the broken copy is on disk; main's committed copy judges.
    const g = git(['update-ref', 'refs/heads/main', 'task/B-903'], wt4);
    assert.notStrictEqual(g.code, 0, g.out);
    assert.match(g.out, /refused to move main/);
  });

  step('a plain merge in the main folder is let through with a warning and recorded, never undone', () => {
    must(node('task.js', ['new', 'B-904']), 'task new B-904');
    const wt5 = path.join(repo, '.tasks', 'B-904');
    must(commit(wt5, { 'docs/plain.md': 'p\n' }, 'unreviewed, merged by hand'), 'B-904 commit');
    write(repo, 'other.md', 'staged by another session\n');
    must(git(['add', '--', 'other.md']), 'stage other');
    const g = git(['merge', '--ff-only', 'task/B-904']);
    assert.strictEqual(g.code, 0, g.out);
    assert.match(g.out, /WARNING: main gained 1 task commit\(s\) not cleared by review/);
    assert.strictEqual(git(['diff', '--cached', '--name-only']).out.trim(), 'other.md', 'another session\'s staged file untouched');
    assert.match(node('review-queue.js', ['status']).out, /1 plain-git merge\(s\) put unreviewed task commits on main/);
    must(git(['reset', '-q', '--', 'other.md']), 'unstage other');
    fs.rmSync(path.join(repo, 'other.md'));
  });

  step('an unqueued merge that differs from a clean merge (-X ours) needs a review', () => {
    must(node('task.js', ['new', 'B-905']), 'task new B-905');
    const wt6 = path.join(repo, '.tasks', 'B-905');
    must(commit(wt6, { 'notes.md': 'claim\nB-905 version\n' }, 'B-905 edits notes'), 'B-905 commit');
    must(commit(repo, { 'notes.md': 'claim\nmain version\n' }, 'main edits notes'), 'main commit');
    must(git(['merge', '-q', '--no-edit', '-X', 'ours', 'main'], wt6), 'merge main with -X ours');
    // Pretend the task commit passed, so only the merge is in question.
    const h = git(['rev-parse', 'HEAD^1'], wt6).out.trim();
    must(node('review-queue.js', ['next', '--branch', 'task/B-905'], wt6), 'next');
    must(node('review-queue.js', ['record', h, 'PASS'], wt6), 'record');
    const r = node('task.js', ['merge', 'B-905']);
    assert.strictEqual(r.code, 1, r.out);
    assert.match(r.out, /differs from a clean merge/);
  });

  step('a branch that changes the gate (hooks or its tools) merges only with --allow-gate-change', () => {
    must(node('task.js', ['new', 'B-906']), 'task new B-906');
    const wt7 = path.join(repo, '.tasks', 'B-906');
    const hook = fs.readFileSync(path.join(wt7, '.githooks', 'post-commit'), 'utf8');
    must(commit(wt7, { '.githooks/post-commit': hook + '# a comment\n' }, 'touch a hook'), 'hook commit');
    const h = head(wt7);
    must(node('review-queue.js', ['next', '--branch', 'task/B-906'], wt7), 'next');
    must(node('review-queue.js', ['record', h, 'PASS'], wt7), 'record');
    const r = node('task.js', ['merge', 'B-906']);
    assert.strictEqual(r.code, 1, r.out);
    assert.match(r.out, /changes the commit gate/);
    must(node('task.js', ['merge', 'B-906', '--allow-gate-change']), 'merge with --allow-gate-change');
  });

  step('run from a task\'s worktree, merge uses main\'s copies of the gate, not the branch\'s', () => {
    must(node('task.js', ['new', 'B-907']), 'task new B-907');
    const wt8 = path.join(repo, '.tasks', 'B-907');
    const rq = fs.readFileSync(path.join(wt8, 'tools', 'review-queue.js'), 'utf8');
    // The branch's copy of check always says "clear"; its commits stay unreviewed.
    const lenient = rq.replace("const problems = evaluate(commits, git(['rev-parse', branch], cwd), cwd, true);", 'const problems = [];');
    assert.notStrictEqual(lenient, rq, 'the patch applies');
    must(commit(wt8, { 'tools/review-queue.js': lenient }, 'a lenient check'), 'lenient commit');
    const r = node('task.js', ['merge', 'B-907', '--allow-gate-change'], wt8);
    assert.strictEqual(r.code, 1, r.out);
    assert.match(r.out, /not yet reviewed/);
    // Setting the "already main's copy" marker by hand doesn't skip the re-run.
    const forged = node('task.js', ['merge', 'B-907', '--allow-gate-change'], wt8, { ...CLAUDE, FAETOUCHED_MAIN_TOOLS: path.join(wt8, 'tools') });
    assert.strictEqual(forged.code, 1, forged.out);
    assert.match(forged.out, /not yet reviewed/);
  });

  step('a mode-only change: update-ref from the main folder is refused, nothing is written', () => {
    must(node('task.js', ['new', 'B-908']), 'task new B-908');
    const wt9 = path.join(repo, '.tasks', 'B-908');
    must(git(['update-index', '--chmod=+x', '--', 'notes.md'], wt9), 'chmod');
    must(git(['commit', '-q', '-m', 'make notes executable'], wt9), 'mode commit');
    const before = git(['status', '--porcelain']).out;
    const u = git(['update-ref', 'refs/heads/main', 'task/B-908']);
    assert.notStrictEqual(u.code, 0, u.out);
    assert.match(u.out, /refused to move main/);
    assert.strictEqual(git(['status', '--porcelain']).out, before);
  });

  step('a rebase of main in the main folder counts as written: let through with a warning, main stays checked out', () => {
    const r = git(['rebase', 'task/B-908']);
    assert.strictEqual(r.code, 0, r.out);
    assert.match(r.out, /WARNING: main gained/);
    assert.strictEqual(git(['symbolic-ref', 'HEAD']).out.trim(), 'refs/heads/main');
    assert.match(node('review-queue.js', ['status']).out, /2 plain-git merge\(s\)/);
    assert.match(node('review-queue.js', ['ack-bypass'], repo, CLAUDE).out, /only the author/);
    must(node('review-queue.js', ['ack-bypass'], repo, AUTHOR), 'author acknowledges');
    assert.doesNotMatch(node('review-queue.js', ['status']).out, /plain-git merge/);
  });

  step('a fix of a failed fix clears the first FAIL once the chain passes', () => {
    must(node('task.js', ['new', 'B-909']), 'task new B-909');
    const w = path.join(repo, '.tasks', 'B-909');
    const review = (verdict) => {
      must(node('review-queue.js', ['next', '--branch', 'task/B-909'], w), 'next');
      const args = ['record', head(w), verdict];
      if (verdict === 'FAIL') args.push('--findings', '1. wrong');
      must(node('review-queue.js', args, w), 'record');
    };
    must(commit(w, { 'docs/c.md': 'a\n' }, 'A'), 'A'); const A = head(w); review('FAIL');
    must(commit(w, { 'docs/c.md': 'b\n' }, `B\n\nReview-fix: ${A.slice(0, 9)}`), 'B'); const B = head(w); review('FAIL');
    must(commit(w, { 'docs/c.md': 'c\n' }, `C\n\nReview-fix: ${B.slice(0, 9)}`), 'C'); review('PASS');
    const r = node('task.js', ['merge', 'B-909']);
    assert.strictEqual(r.code, 0, r.out);
  });

  step('merging from a folder reached through a junction works (main\'s copy recognises itself)', () => {
    must(node('task.js', ['new', 'B-910']), 'task new B-910');
    const w = path.join(repo, '.tasks', 'B-910');
    must(commit(w, { 'docs/j.md': 'j\n' }, 'via a junction'), 'commit');
    must(node('review-queue.js', ['next', '--branch', 'task/B-910'], w), 'next');
    must(node('review-queue.js', ['record', head(w), 'PASS'], w), 'record');
    const link = path.join(scratch, 'link');
    fs.symlinkSync(repo, link, 'junction');
    const r = spawnSync(process.execPath, [path.join(link, 'tools', 'task.js'), 'merge', 'B-910'], { cwd: link, env: CLAUDE, encoding: 'utf8', timeout: 90000 });
    assert.notStrictEqual(r.error && r.error.code, 'ETIMEDOUT', 'merge through a junction timed out (a re-run loop?)');
    assert.strictEqual(r.status, 0, `${r.stdout}${r.stderr}`);
    fs.unlinkSync(link);
  });

  step('the author\'s "skip the review" waiver lets an unreviewed task branch through', () => {
    must(node('task.js', ['new', 'B-901']), 'task new B-901');
    const wt2 = path.join(repo, '.tasks', 'B-901');
    must(commit(wt2, { 'docs/w.md': 'w\n' }, 'unreviewed'), 'commit');
    assert.notStrictEqual(git(['update-ref', 'refs/heads/main', 'task/B-901'], wt2, CLAUDE).code, 0);
    const waived = { ...CLAUDE, CLAUDE_COMMIT_GATE: JSON.stringify({ files: 8, waiver: true, reviews: {} }) };
    assert.match(node('review-queue.js', ['waive', head(wt2), '--reason', 'x'], repo, CLAUDE).out, /only the author/);
    must(node('review-queue.js', ['waive', head(wt2), '--reason', 'the author\'s test'], repo, AUTHOR), 'author waives');
    const r = node('task.js', ['merge', 'B-901'], repo, waived);
    assert.strictEqual(r.code, 0, r.out);
    must(node('task.js', ['remove', 'B-901', '--yes']), 'remove B-901');
  });

  step('check on a task branch reports a commit the post-commit hook failed to queue', () => {
    must(node('task.js', ['new', 'B-902']), 'task new B-902');
    const wt3 = path.join(repo, '.tasks', 'B-902');
    must(commit(wt3, { 'docs/n.md': 'n\n' }, 'not queued', { ...CLAUDE, GIT_CONFIG_PARAMETERS: "'core.hookspath=/nonexistent'" }), 'commit without hooks');
    const r = node('task.js', ['merge', 'B-902']);
    assert.strictEqual(r.code, 1, r.out);
    assert.match(r.out, /never queued/);
    // The hook too, where refusing is free: a never-queued commit on a task branch (a rebase, hooks off).
    const g = git(['update-ref', 'refs/heads/main', 'task/B-902'], wt3);
    assert.notStrictEqual(g.code, 0, g.out);
    assert.match(g.out, /never queued/);
    must(node('review-queue.js', ['enqueue', head(wt3)], wt3), 'enqueue by hand');
    assert.match(node('review-queue.js', ['status', '--branch', 'task/B-902'], wt3).out, /pending/);
  });

  step('after an amend, next skips the amended-away commit and status hides it', () => {
    const wt3 = path.join(repo, '.tasks', 'B-902');
    const old = head(wt3);
    write(wt3, 'docs/n.md', 'n amended\n');
    must(git(['add', '--', 'docs/n.md'], wt3), 'add');
    must(git(['commit', '-q', '--amend', '--no-edit'], wt3), 'amend');
    const amended = head(wt3);
    assert.notStrictEqual(amended, old);
    const brief = must(node('review-queue.js', ['next', '--branch', 'task/B-902'], wt3), 'next');
    assert.match(brief, new RegExp(`REVIEW-QUEUE JOB ${amended}`));
    const st = node('review-queue.js', ['status', '--branch', 'task/B-902'], wt3).out;
    assert.ok(!st.includes(old.slice(0, 9)), st);
  });

  // A task with one reviewed commit, ready to merge (B-067's cleanup cases).
  const ready = (id) => {
    must(node('task.js', ['new', id]), `task new ${id}`);
    const w = path.join(repo, '.tasks', id);
    must(commit(w, { [`docs/${id}.md`]: `${id}\n` }, `work for ${id}`), `${id} commit`);
    must(node('review-queue.js', ['next', '--branch', `task/${id}`], w), 'next');
    must(node('review-queue.js', ['record', head(w), 'PASS'], w), 'record');
    return w;
  };
  const branchExists = (id) => git(['rev-parse', '-q', '--verify', `refs/heads/task/${id}`]).code === 0;

  step('merge --keep leaves the folder and branch; remove needs --yes, then deletes both', () => {
    const w = ready('B-911');
    const r = node('task.js', ['merge', 'B-911', '--keep']);
    assert.strictEqual(r.code, 0, r.out);
    assert.match(r.out, /kept .*B-911.*--keep/);
    assert.ok(fs.existsSync(w) && branchExists('B-911'));
    assert.match(node('task.js', ['remove', 'B-911']).out, /rerun with --yes/);
    must(node('task.js', ['remove', 'B-911', '--yes']), 'remove');
    assert.ok(!fs.existsSync(w) && !branchExists('B-911'));
  });

  step('task folders: new makes .tasks/<id>; one still at the old .claude/worktrees place merges and is cleaned up (B-103)', () => {
    const T = require(path.join(repo, 'tools', 'task.js'));
    assert.strictEqual(T.taskFolder(repo, 'B-919'), path.join(repo, '.tasks', 'B-919'));
    assert.strictEqual(T.mainOfTaskFolder(path.join(repo, '.tasks', 'B-919')), path.resolve(repo));
    assert.strictEqual(T.mainOfTaskFolder(path.join(repo, '.claude', 'worktrees', 'B-919')), path.resolve(repo));
    assert.strictEqual(T.mainOfTaskFolder(repo), null);
    assert.strictEqual(T.mainOfTaskFolder(path.join(repo, '.tasks', 'B-919', 'tools')), null);
    // A folder made before B-103, by git directly at the old place: found by its branch, not its path.
    const old = path.join(repo, '.claude', 'worktrees', 'B-920');
    must(git(['worktree', 'add', '-q', '-b', 'task/B-920', old, 'main']), 'worktree add at the old place');
    must(commit(old, { 'docs/B-920.md': 'B-920\n' }, 'work for B-920'), 'B-920 commit');
    must(node('review-queue.js', ['next', '--branch', 'task/B-920'], old), 'next');
    must(node('review-queue.js', ['record', head(old), 'PASS'], old), 'record');
    assert.match(node('task.js', ['status', 'B-920']).out, /B-920/);
    assert.match(must(node('task.js', ['new', 'B-920']), 'new on an existing task'), /already has a worktree at .*worktrees/);
    const r = node('task.js', ['merge', 'B-920']);
    assert.strictEqual(r.code, 0, r.out);
    assert.ok(!fs.existsSync(old) && !branchExists('B-920'), r.out);
  });

  step('a merge run from inside the task\'s folder merges but keeps the folder it stands in', () => {
    const w = ready('B-912');
    const r = node('task.js', ['merge', 'B-912'], w);
    assert.strictEqual(r.code, 0, r.out);
    assert.strictEqual(git(['merge-base', '--is-ancestor', 'task/B-912', 'main']).code, 0, 'merged');
    assert.match(r.out, /kept .*B-912.*inside that folder/);
    assert.ok(fs.existsSync(w) && branchExists('B-912'));
    must(node('task.js', ['remove', 'B-912', '--yes']), 'remove from the main folder');
  });

  step('a stray untracked file stops the cleanup, not the merge: folder and branch stay, the merge reports why', () => {
    const w = ready('B-913');
    write(w, 'stray.txt', 'work nobody committed\n');
    const r = node('task.js', ['merge', 'B-913']);
    assert.strictEqual(r.code, 0, r.out);
    assert.strictEqual(git(['merge-base', '--is-ancestor', 'task/B-913', 'main']).code, 0, 'merged');
    assert.match(r.out, /left the folder or branch in place: git worktree remove refused/);
    assert.ok(fs.existsSync(path.join(w, 'stray.txt')), 'the stray file survives');
    assert.ok(branchExists('B-913'));
  });

  step('remove never deletes an unmerged branch (branch -d refuses)', () => {
    must(node('task.js', ['new', 'B-914']), 'task new B-914');
    const w = path.join(repo, '.tasks', 'B-914');
    must(commit(w, { 'docs/u.md': 'unmerged\n' }, 'unmerged work'), 'commit');
    const r = node('task.js', ['remove', 'B-914', '--yes']);
    assert.notStrictEqual(r.code, 0, r.out);
    assert.match(r.out, /branch -d refused/);
    assert.ok(branchExists('B-914'), 'the unmerged branch survives');
  });

  // --- B-081: other sessions' uncommitted edits in the main folder at merge time ---
  const readyWith = (id, files) => {
    must(node('task.js', ['new', id]), `task new ${id}`);
    const w = path.join(repo, '.tasks', id);
    must(commit(w, files, `work for ${id}`), `${id} commit`);
    must(node('review-queue.js', ['next', '--branch', `task/${id}`], w), 'next');
    must(node('review-queue.js', ['record', head(w), 'PASS'], w), 'record');
    return w;
  };
  const LOG = (...entries) => `# Log\n\n${entries.map((e) => `## 2026-11-29\n- ${e}\n\n`).join('')}## 2026-11-28\n- old entry\n`;

  step('B-079 reproduced: a scheduled run\'s uncommitted log line is carried along, main and the branch both added log entries', () => {
    must(commit(repo, { 'knowledge/log.md': LOG(), 'knowledge/now.md': 'line 1\nline 2\n' }, 'the log and now.md'), 'log base');
    const w = readyWith('B-915', { 'knowledge/log.md': LOG('branch entry'), 'docs/b915.md': 'b\n' });
    must(commit(repo, { 'knowledge/log.md': LOG('main entry') }, 'a bookkeeping log entry on main'), 'main log entry');
    // Step 1 by hand: both sides added a log entry at the top, and the union attribute keeps both.
    must(git(['merge', '-q', '--no-edit', 'main'], w), 'main into the branch, no conflict');
    write(repo, 'knowledge/log.md', LOG('scout entry', 'main entry')); // the scout's line, never committed
    // Without carrying along, git refuses exactly as in B-079.
    const plain = git(['merge', '--ff-only', 'task/B-915']);
    assert.notStrictEqual(plain.code, 0, plain.out);
    assert.match(plain.out, /local changes to the following files would be overwritten[\s\S]*knowledge\/log\.md/);
    // The main folder without .gitattributes on disk (as main was before B-081 landed):
    // the clean-merge check still reads the union attribute from the merge commit.
    const attrs = fs.readFileSync(path.join(repo, '.gitattributes'));
    fs.rmSync(path.join(repo, '.gitattributes'));
    assert.notStrictEqual(git(['merge-tree', '--write-tree', 'task/B-915^1', 'task/B-915^2']).code, 0, 'control: without the attribute on disk, merge-tree conflicts');
    const r = node('task.js', ['merge', 'B-915']);
    fs.writeFileSync(path.join(repo, '.gitattributes'), attrs);
    assert.strictEqual(r.code, 0, r.out);
    assert.match(r.out, /clear to merge/, 'the clean union merge needs no review');
    assert.match(r.out, /carrying along another session's uncommitted lines in knowledge\/log\.md/);
    assert.strictEqual(git(['show', 'main:docs/b915.md']).out, 'b\n', 'merged');
    assert.match(r.out, /removed the folder .*B-915/, 'and cleaned up as usual');
    const committed = git(['show', 'main:knowledge/log.md']).out;
    assert.match(committed, /branch entry/); assert.match(committed, /main entry/); assert.doesNotMatch(committed, /scout entry/);
    const working = fs.readFileSync(path.join(repo, 'knowledge/log.md'), 'utf8');
    for (const e of ['scout entry', 'branch entry', 'main entry', 'old entry']) assert.ok(working.includes(`- ${e}\n`), `${e} in the working copy:\n${working}`);
    const diff = git(['diff', '--', 'knowledge/log.md']).out.split('\n');
    assert.deepStrictEqual(diff.filter((l) => /^\+- /.test(l)), ['+- scout entry'], 'the only uncommitted entry left is the scout\'s');
    assert.deepStrictEqual(diff.filter((l) => /^-(?!--)/.test(l)), [], 'no committed line is undone');
    assert.strictEqual(git(['diff', '--cached', '--name-only']).out.trim(), '', 'nothing staged');
    const saved = r.out.match(/knowledge\/log\.md ([0-9a-f]{40})/);
    assert.ok(saved, r.out);
    assert.strictEqual(git(['cat-file', 'blob', saved[1]]).out, LOG('scout entry', 'main entry'), 'their copy saved as a git object');
    write(repo, 'knowledge/log.md', committed); // the scout commits its line later; here it's simply dropped
  });

  step('carrying along refuses, touching nothing: a conflict, a file another session staged, a file that isn\'t bookkeeping', () => {
    const cases = [
      ['B-916', { 'knowledge/now.md': 'line 1\nbranch line 2\n' }, () => write(repo, 'knowledge/now.md', 'line 1\nlocal line 2\n'), /overlap \(a merge conflict\)/],
      ['B-917', { 'knowledge/now.md': 'line 1\nline 2\nbranch line 3\n' }, () => { write(repo, 'knowledge/now.md', 'line 0\nline 1\nline 2\n'); must(git(['add', '--', 'knowledge/now.md']), 'stage'); }, /has staged knowledge\/now\.md/],
      ['B-918', { 'docs/b915.md': 'branch\n' }, () => write(repo, 'docs/b915.md', 'local\n'), /only shared bookkeeping files/],
    ];
    for (const [id, files, local, why] of cases) {
      const w = readyWith(id, files);
      local();
      const before = { head: head(), status: git(['status', '--porcelain']).out, diff: git(['diff', 'HEAD']).out };
      const r = node('task.js', ['merge', id]);
      assert.strictEqual(r.code, 1, `${id}: ${r.out}`);
      assert.match(r.out, why, id);
      assert.match(r.out, /main was not moved/, id);
      assert.deepStrictEqual({ head: head(), status: git(['status', '--porcelain']).out, diff: git(['diff', 'HEAD']).out }, before, `${id} touched nothing`);
      assert.ok(fs.existsSync(w));
      must(git(['reset', '-q', '--', '.']), 'unstage');
      for (const f of Object.keys(files)) write(repo, f, git(['show', `HEAD:${f}`]).out);
    }
  });

  console.log(`${passed} steps passed`);
} finally {
  fs.rmSync(scratch, { recursive: true, force: true });
}
