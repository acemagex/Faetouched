// Tests .githooks/prepare-commit-msg and pre-applypatch: a Claude session's commit on
// main is refused, everything else goes through. Real git and this checkout's real hooks,
// in scratch repositories only.
// Run with: node tools/test-main-guard.js
'use strict';
const assert = require('assert');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawnSync } = require('child_process');

const ROOT = path.join(__dirname, '..');
const HOOKS = path.join(ROOT, '.githooks');
// What pre-commit runs, so a scratch commit goes through the real secret scan too.
const SCANS = ['tools/secret-scan.ps1', 'tools/check-repo-hygiene.js', '.secret-scan-ignore'];
let passed = 0;
const test = (name, fn) => {
  try { fn(); } catch (err) { console.error(`FAILED: ${name}`); throw err; }
  passed++;
};

const scratch = fs.mkdtempSync(path.join(os.tmpdir(), 'main-guard-test-'));
// Neither this session's Claude variables nor a git variable of a hook that runs this test may leak in.
const base = Object.fromEntries(Object.entries(process.env).filter(([k]) => !/^(CLAUDE|GIT_)/.test(k)));
Object.assign(base, { GIT_CONFIG_NOSYSTEM: '1', GIT_CONFIG_GLOBAL: path.join(scratch, 'no-config'), GIT_EDITOR: 'true' });
const AUTHOR = {};
const CLAUDE = { CLAUDECODE: '1' };

const git = (cwd, args, who = AUTHOR) => {
  const r = spawnSync('git', ['-c', 'user.name=test', '-c', 'user.email=test@example.invalid', ...args], { cwd, env: { ...base, ...who }, encoding: 'utf8' });
  return { code: r.status, out: (r.stdout || '') + (r.stderr || '') };
};
const must = (r) => { assert.strictEqual(r.code, 0, r.out); return r.out.trim(); };
const head = (cwd, ref = 'HEAD') => must(git(cwd, ['rev-parse', ref]));
const commit = (cwd, file, who, ...flags) => {
  fs.writeFileSync(path.join(cwd, file), `${file} ${passed} ${Math.random()}\n`);
  must(git(cwd, ['add', '--', file]));
  return git(cwd, ['commit', '-q', '-m', `add ${file}`, ...flags], who);
};
const refused = (cwd, r) => {
  assert.notStrictEqual(r.code, 0, `expected a refusal: ${r.out}`);
  assert.match(r.out, /main-guard: refused/);
  assert.match(r.out, /git worktree add -b/, 'names the branch route');
  assert.match(r.out, /gh-pr <issue#>/, 'names the pull request route');
};

const addScans = (dir) => {
  fs.mkdirSync(path.join(dir, 'tools'), { recursive: true });
  for (const f of SCANS) fs.copyFileSync(path.join(ROOT, f), path.join(dir, f));
  must(git(dir, ['add', '--', ...SCANS]));
};

try {
  // The hooks as the maintainer's worktrees see them: an absolute core.hooksPath to this checkout.
  const repo = path.join(scratch, 'repo');
  fs.mkdirSync(repo);
  must(git(repo, ['init', '-q', '-b', 'main']));
  must(git(repo, ['config', 'core.hooksPath', HOOKS]));
  addScans(repo);

  test('the author, outside Claude Code, commits on main', () => {
    must(commit(repo, 'seed.txt', AUTHOR));
    must(commit(repo, 'second.txt', AUTHOR));
  });

  test('a Claude session\'s commit on main is refused and main does not move', () => {
    const before = head(repo);
    refused(repo, commit(repo, 'a.txt', CLAUDE));
    refused(repo, git(repo, ['commit', '-q', '-m', 'x', '--no-verify'], CLAUDE));
    refused(repo, git(repo, ['commit', '-q', '--amend', '--no-edit'], CLAUDE));
    assert.strictEqual(head(repo), before);
  });

  test('the refusal\'s own advice works: a worktree takes the staged change along, and main stays checked out', () => {
    must(git(repo, ['worktree', 'add', '-q', '-b', 'fix/w', '.tasks/w', 'main'], CLAUDE));
    must(git(repo, ['diff', '--cached', '--binary', '--output=.tasks/w.patch'], CLAUDE));
    must(git(repo, ['-C', '.tasks/w', 'apply', '--index', '../w.patch'], CLAUDE));
    must(git(repo, ['-C', '.tasks/w', 'commit', '-q', '-m', 'add a'], CLAUDE));
    assert.match(must(git(repo, ['show', '--stat', '--format=', 'fix/w'])), /a\.txt/);
    assert.strictEqual(must(git(repo, ['symbolic-ref', 'HEAD'])), 'refs/heads/main');
  });

  test('in an ordinary clone, switching to a branch keeps the staged change, and it commits there', () => {
    must(git(repo, ['switch', '-q', '-c', 'fix/a'], CLAUDE));
    must(git(repo, ['commit', '-q', '-m', 'add a'], CLAUDE));
    assert.match(must(git(repo, ['show', '--stat', '--format=', 'HEAD'])), /a\.txt/);
  });

  test('a merge commit, cherry-pick, revert and am on main are refused; the author\'s are not', () => {
    must(git(repo, ['format-patch', '-q', '-1', '-o', path.join(scratch, 'patches'), 'fix/a']));
    const patch = path.join(scratch, 'patches', fs.readdirSync(path.join(scratch, 'patches'))[0]);
    must(git(repo, ['switch', '-q', 'main']));
    must(commit(repo, 'main-moved.txt', AUTHOR)); // so that merging fix/a needs a merge commit
    const before = head(repo);
    const cases = [
      [['merge', '--no-edit', 'fix/a'], ['merge', '--abort']],
      [['cherry-pick', 'fix/a'], ['cherry-pick', '--abort']],
      [['revert', '--no-edit', 'HEAD'], ['restore', '--staged', '--worktree', '.']],
      [['am', patch], ['am', '--abort']],
    ];
    for (const [cmd, wayOut] of cases) {
      refused(repo, git(repo, cmd, CLAUDE));
      git(repo, wayOut, CLAUDE);
      assert.strictEqual(head(repo), before, `${cmd[0]} left main where it was`);
      assert.strictEqual(must(git(repo, ['status', '--porcelain', '--untracked-files=no'])), '', `${cmd[0]}: the way out leaves a clean tree`);
      must(git(repo, cmd, AUTHOR));
      assert.notStrictEqual(head(repo), before, `${cmd[0]} by the author commits`);
      must(git(repo, ['switch', '-q', '-C', 'main', before]));
    }
  });

  test('a Claude session fast-forwards main with git pull', () => {
    const clone = path.join(scratch, 'pull');
    must(git(scratch, ['clone', '-q', repo, clone]));
    must(git(clone, ['config', 'core.hooksPath', HOOKS]));
    must(commit(repo, 'upstream.txt', AUTHOR));
    must(git(clone, ['pull', '-q', '--ff-only'], CLAUDE));
    assert.strictEqual(head(clone), head(repo));
  });

  test('pre-commit still blocks a secret, on main and on a branch, whoever commits', () => {
    // Made at run time, so this file holds no secret-looking text.
    const fake = ['gh', 'p_'].join('') + 'aB3dE5'.repeat(6);
    for (const [branch, who] of [['main', AUTHOR], ['fix/a', AUTHOR], ['fix/a', CLAUDE]]) {
      must(git(repo, ['switch', '-q', branch]));
      const before = head(repo);
      fs.writeFileSync(path.join(repo, 'leak.txt'), `token ${fake}\n`);
      must(git(repo, ['add', '--', 'leak.txt']));
      const r = git(repo, ['commit', '-q', '-m', 'leak'], who);
      assert.notStrictEqual(r.code, 0, r.out);
      assert.match(r.out, /leak\.txt/);
      assert.doesNotMatch(r.out, /main-guard/, 'the scan stopped it, not the guard');
      assert.strictEqual(head(repo), before);
      must(git(repo, ['rm', '-q', '-f', '--', 'leak.txt']));
    }
    must(git(repo, ['switch', '-q', 'main']));
  });

  test('a tag named main, or Main on a case-blind disk, does not get past the guard', () => {
    must(git(repo, ['tag', 'main', 'HEAD']));
    refused(repo, commit(repo, 'tagged.txt', CLAUDE));
    must(git(repo, ['tag', '-d', 'main']));
    if (git(repo, ['switch', '-q', 'Main']).code === 0) refused(repo, git(repo, ['commit', '-q', '-m', 'x'], CLAUDE));
    must(git(repo, ['switch', '-q', 'main']));
    must(git(repo, ['reset', '-q']));
  });

  test('a detached HEAD and a branch whose name only starts with main are not main', () => {
    must(git(repo, ['switch', '-q', '-c', 'main-menu']));
    must(commit(repo, 'b.txt', CLAUDE));
    must(git(repo, ['switch', '-q', '--detach']));
    must(commit(repo, 'c.txt', CLAUDE));
    must(git(repo, ['switch', '-q', 'main']));
  });

  test('a worktree on a branch commits while the main folder is on main', () => {
    const wt = path.join(scratch, 'wt');
    must(git(repo, ['worktree', 'add', '-q', '-b', 'feat/x', wt, 'main']));
    must(commit(wt, 'd.txt', CLAUDE));
    refused(repo, commit(repo, 'e.txt', CLAUDE));
    must(git(repo, ['reset', '-q']));
  });

  // A contributor's clone: the hooks come with it and are off until core.hooksPath is set.
  test('a contributor\'s clone commits with the hooks off, and with them on (relative path, folder with a space)', () => {
    const src = path.join(scratch, 'src');
    fs.mkdirSync(path.join(src, '.githooks'), { recursive: true });
    must(git(src, ['init', '-q', '-b', 'main']));
    for (const f of fs.readdirSync(HOOKS)) {
      fs.copyFileSync(path.join(HOOKS, f), path.join(src, '.githooks', f));
      fs.chmodSync(path.join(src, '.githooks', f), 0o755);
    }
    addScans(src);
    must(git(src, ['add', '--', '.githooks']));
    must(git(src, ['commit', '-q', '-m', 'hooks']));
    const clone = path.join(scratch, 'a clone');
    must(git(scratch, ['clone', '-q', src, clone]));
    must(commit(clone, 'off.txt', AUTHOR));
    must(commit(clone, 'off-claude.txt', CLAUDE)); // no hooks installed, nothing to break
    must(git(clone, ['config', 'core.hooksPath', '.githooks']));
    must(commit(clone, 'on.txt', AUTHOR));
    refused(clone, commit(clone, 'on-claude.txt', CLAUDE));
    must(git(clone, ['switch', '-q', '-c', 'feat/y'], CLAUDE));
    must(git(clone, ['commit', '-q', '-m', 'y'], CLAUDE));
  });
} finally {
  fs.rmSync(scratch, { recursive: true, force: true, maxRetries: 5, retryDelay: 200 });
}

console.log(`test-main-guard: ${passed} passed`);
