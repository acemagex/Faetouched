// Tests tools/task.js's local commands (new, status, remove) and its folder helpers in a
// scratch repository. The gh-* commands talk to GitHub and are not run here.
// Run with: node tools/test-task.js
'use strict';
const assert = require('assert');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawnSync } = require('child_process');
const T = require('./task.js');

const TASK = path.join(__dirname, 'task.js');
let passed = 0;
const test = (name, fn) => {
  try { fn(); } catch (err) { console.error(`FAILED: ${name}`); throw err; }
  passed++;
};

const scratch = fs.realpathSync.native(fs.mkdtempSync(path.join(os.tmpdir(), 'task-test-')));
const repo = path.join(scratch, 'repo');
const env = Object.fromEntries(Object.entries(process.env).filter(([k]) => !/^(CLAUDE|GIT_)/.test(k)));
const run = (cmd, args, cwd) => {
  const r = spawnSync(cmd, args, { cwd, env, encoding: 'utf8' });
  return { code: r.status, out: (r.stdout || '') + (r.stderr || '') };
};
const git = (args, cwd = repo) => run('git', ['-c', 'user.name=test', '-c', 'user.email=test@example.invalid', '-c', 'core.hooksPath=no-hooks', ...args], cwd);
const task = (args, cwd = repo) => run(process.execPath, [TASK, ...args], cwd);
const must = (r) => { assert.strictEqual(r.code, 0, r.out); return r.out; };
const commit = (dir, file) => {
  fs.writeFileSync(path.join(dir, file), `${file}\n`);
  must(git(['add', '--', file], dir));
  must(git(['commit', '-q', '-m', file], dir));
};
const folder = (id) => path.join(repo, '.tasks', id);
const branchExists = (id) => git(['rev-parse', '-q', '--verify', `refs/heads/task/${id}`]).code === 0;

try {
  fs.mkdirSync(repo);
  must(git(['init', '-q', '-b', 'main']));
  fs.writeFileSync(path.join(repo, '.gitignore'), '/.tasks/\n/.claude/worktrees/\n');
  must(git(['add', '--', '.gitignore']));
  must(git(['commit', '-q', '-m', 'init']));

  test('taskFolder and mainOfTaskFolder agree, the old place included', () => {
    assert.strictEqual(T.taskFolder(repo, 'B-919'), folder('B-919'));
    assert.strictEqual(T.mainOfTaskFolder(folder('B-919')), path.resolve(repo));
    assert.strictEqual(T.mainOfTaskFolder(path.join(repo, '.claude', 'worktrees', 'B-919')), path.resolve(repo));
    assert.strictEqual(T.mainOfTaskFolder(repo), null);
    assert.strictEqual(T.mainOfTaskFolder(path.join(folder('B-919'), 'tools')), null);
  });

  test('new makes a worktree on its branch and points at a pull request; again, it says where it is', () => {
    const out = must(task(['new', 'B-900']));
    assert.match(out, /pull request/);
    assert.doesNotMatch(out, /queue|task\.js merge/);
    assert.strictEqual(must(git(['symbolic-ref', '--short', 'HEAD'], folder('B-900'))).trim(), 'task/B-900');
    assert.match(must(task(['new', 'B-900'])), /already has a worktree/);
  });

  test('status counts commits and uncommitted changes', () => {
    commit(folder('B-900'), 'a.txt');
    assert.match(must(task(['status', 'B-900'])), /task\/B-900 +1 ahead, 0 behind main\r?\n/);
    fs.writeFileSync(path.join(folder('B-900'), 'a.txt'), 'changed\n');
    assert.match(must(task(['status', 'B-900'])), /uncommitted changes/);
    must(git(['checkout', '-q', '--', 'a.txt'], folder('B-900')));
  });

  test('merge is gone: the command is refused and main stays', () => {
    const before = must(git(['rev-parse', 'main']));
    const r = task(['merge', 'B-900']);
    assert.strictEqual(r.code, 2, r.out);
    assert.match(r.out, /usage:/);
    assert.strictEqual(must(git(['rev-parse', 'main'])), before);
  });

  test('remove needs --yes, and never deletes an unmerged branch', () => {
    assert.match(task(['remove', 'B-900']).out, /rerun with --yes/);
    const r = task(['remove', 'B-900', '--yes']);
    assert.notStrictEqual(r.code, 0, r.out);
    assert.match(r.out, /branch -d refused/);
    assert.ok(branchExists('B-900'));
  });

  test('remove stops on a stray file, and deletes a merged task\'s folder and branch', () => {
    must(task(['new', 'B-901']));
    const stray = path.join(folder('B-901'), 'stray.txt');
    fs.writeFileSync(stray, 'nobody committed this\n');
    assert.match(task(['remove', 'B-901', '--yes']).out, /worktree remove refused/);
    assert.ok(fs.existsSync(stray) && branchExists('B-901'));
    fs.rmSync(stray);
    must(task(['remove', 'B-901', '--yes']));
    assert.ok(!fs.existsSync(folder('B-901')) && !branchExists('B-901'));
  });

  test('a worktree at the old .claude/worktrees place is found by its branch and removed', () => {
    const old = path.join(repo, '.claude', 'worktrees', 'B-920');
    must(git(['worktree', 'add', '-q', '-b', 'task/B-920', old, 'main']));
    assert.match(must(task(['new', 'B-920'])), /already has a worktree at .*worktrees/);
    must(task(['remove', 'B-920', '--yes']));
    assert.ok(!fs.existsSync(old) && !branchExists('B-920'));
  });
} finally {
  fs.rmSync(scratch, { recursive: true, force: true, maxRetries: 5, retryDelay: 200 });
}

console.log(`test-task: ${passed} passed`);
