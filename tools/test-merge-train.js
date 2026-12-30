// Tests tools/merge-train.js. Nothing here can reach GitHub: `gh` is a fake kept in memory, and `git` is a thin
// fake over real git in scratch repositories (a bare one stands for GitHub), so conflicts, pushes and
// fast-forwards behave as they really do while a test can make any one call fail or act in between.
// Run with: node tools/test-merge-train.js   (WORKERS=<n> processes, 8 unless set; ONLY=<part of a name> runs those tests)
'use strict';
const assert = require('assert');
const fs = require('fs');
const os = require('os');
const { placeIn, tempDir } = require('./temp.js');
const path = require('path');
const { spawn, spawnSync } = require('child_process');
const { train, guardPush, realRun, GENERATED, LOCK_NAME } = require('./merge-train.js');

// Hundreds of short git processes: the tests are dealt out to a few processes, each with a temp folder of its own.
const SHARD = process.env.MERGE_TRAIN_SHARD; // "<index>/<count>" inside such a process
const tests = [];
const test = (name, fn) => tests.push([name, fn]);
const base = Object.fromEntries(Object.entries(process.env).filter(([k]) => !/^(CLAUDE|GIT_)/.test(k)));
const top = fs.realpathSync.native(tempDir('mtt-'));
Object.assign(base, { GIT_CONFIG_NOSYSTEM: '1', GIT_CONFIG_GLOBAL: path.join(top, 'gitconfig') });
fs.writeFileSync(path.join(top, 'gitconfig'), '[user]\n\tname = test\n\temail = test@example.invalid\n[core]\n\tautocrlf = false\n[gc]\n\tauto = 0\n');
const exec = (cmd, args, cwd) => {
  const r = spawnSync(cmd, args, { cwd, env: base, encoding: 'utf8' });
  return { code: r.status, out: r.stdout || '', err: r.stderr || '' };
};
const git = (cwd, ...args) => {
  const r = exec('git', args, cwd);
  assert.strictEqual(r.code, 0, `git ${args.join(' ')}: ${r.err}${r.out}`);
  return r.out.trim();
};
const write = (dir, rel, text) => {
  fs.mkdirSync(path.dirname(path.join(dir, rel)), { recursive: true });
  fs.writeFileSync(path.join(dir, rel), text);
};
const commit = (dir, files, msg = 'work') => {
  for (const [f, text] of Object.entries(files)) write(dir, f, text);
  git(dir, 'add', '-A');
  git(dir, 'commit', '-q', '-m', msg);
  return git(dir, 'rev-parse', 'HEAD');
};
const VERIFY = 'Verify docs';
const BUILD = 'Build suite';
// Small stand-ins for the two generators: each output lists the docs folder, so two branches that add a doc conflict.
const generator = (outs) => `const fs=require('fs'),path=require('path');const r=path.resolve(__dirname,'..');
const l=fs.readdirSync(path.join(r,'docs')).sort().join('\\n')+'\\n';for(const o of ${JSON.stringify(outs)})fs.writeFileSync(path.join(r,o),l);`;

let count = 0;
// A scratch "GitHub", a main folder on main, and helpers to make pull requests.
function world() {
  const dir = path.join(top, `w${++count}`);
  const hub = path.join(dir, 'hub.git');
  const folder = path.join(dir, 'main');
  fs.mkdirSync(folder, { recursive: true });
  git(dir, 'init', '-q', '--bare', '-b', 'main', hub);
  git(folder, 'init', '-q', '-b', 'main');
  git(folder, 'remote', 'add', 'origin', hub);
  commit(folder, {
    '.gitignore': '/.tasks/\n/ignored.txt\n', 'docs/a.md': 'a\n', 'code.txt': 'one\n', 'settings.txt': 'x\n',
    'tools/gen-docs-index.js': generator(GENERATED.slice(0, 2)), 'tools/gen-knowledge-v2-map.js': generator(GENERATED.slice(2)),
    ...Object.fromEntries(GENERATED.map((g) => [g, 'a.md\n'])),
  }, 'init');
  git(folder, 'push', '-q', '-u', 'origin', 'main');
  const w = { dir, hub, folder, prs: new Map(), checks: new Map(), calls: [], logs: [], time: 0, before: () => {}, fail: () => null };
  w.wt = (branch) => path.join(folder, '.tasks', branch);
  w.hubSha = (ref) => git(hub, 'rev-parse', ref);
  w.conclude = () => 'success'; // what a new commit's checks end with
  w.addPr = (n, branch, files, over = {}) => {
    git(folder, 'worktree', 'add', '-q', '-b', branch, w.wt(branch), over.from || 'main');
    const sha = commit(w.wt(branch), files);
    git(w.wt(branch), 'push', '-q', '-u', 'origin', branch);
    w.prs.set(n, { number: n, title: `PR ${n}`, state: 'OPEN', isDraft: false, isCrossRepository: false, author: { login: 'acemagex' }, headRefName: branch, baseRefName: 'main', mergeCommit: null, ...over.pr });
    w.checks.set(sha, 'success');
    return sha;
  };
  const view = (pr) => {
    const headRefOid = pr.headRefOid || w.hubSha(`refs/heads/${pr.headRefName}`);
    const behind = exec('git', ['merge-base', '--is-ancestor', 'main', headRefOid], hub).code !== 0;
    return { mergeStateStatus: behind ? 'BEHIND' : 'CLEAN', ...pr, headRefOid };
  };
  const ok = (v) => ({ code: 0, out: JSON.stringify(v), err: '' });
  const gh = (args) => {
    if (args[0] === 'pr' && args[1] === 'view') return ok(view(w.prs.get(Number(args[2]))));
    if (args[0] === 'pr' && args[1] === 'list') return ok([...w.prs.values()].filter((p) => p.state === 'OPEN').map(view));
    if (args[0] === 'api' && /required_status_checks$/.test(args[1])) return ok({ checks: w.required || [{ context: VERIFY, app_id: 1 }, { context: BUILD, app_id: 1 }] });
    if (args[0] === 'api') {
      const sha = /commits\/([0-9a-f]{40})\//.exec(args[1])[1];
      if (!w.checks.has(sha)) w.checks.set(sha, w.conclude(sha));
      const c = w.checks.get(sha);
      const run = (id, name, conclusion) => ({ id, name, head_sha: sha, app: { id: 1 }, status: conclusion === 'pending' ? 'in_progress' : 'completed', conclusion });
      return ok({ check_runs: Array.isArray(c) ? c.map((r) => ({ head_sha: sha, app: { id: 1 }, status: 'completed', ...r })) : c === 'missing' ? [run(1, VERIFY, 'success')] : [run(1, VERIFY, 'success'), run(2, BUILD, c)] });
    }
    if (args[0] === 'pr' && args[1] === 'merge') {
      const pr = w.prs.get(Number(args[2]));
      const sha = args[args.indexOf('--match-head-commit') + 1];
      if (view(pr).headRefOid !== sha) return { code: 1, out: '', err: 'head commit does not match' };
      const tree = git(hub, 'rev-parse', `${sha}^{tree}`);
      const m = git(hub, '-c', 'user.name=hub', '-c', 'user.email=hub@example.invalid', 'commit-tree', tree, '-p', 'main', '-p', sha, '-m', `Merge ${pr.number}`);
      git(hub, 'update-ref', 'refs/heads/main', m);
      Object.assign(pr, { state: 'MERGED', mergeCommit: { oid: m }, headRefOid: sha });
      return { code: 0, out: '', err: '' };
    }
    throw new Error(`fake gh does not know: ${args.join(' ')}`);
  };
  w.deps = {
    cwd: folder, now: () => w.time, log: (s) => w.logs.push(s), alive: () => true,
    sleep: async (ms) => { w.time += ms; if (w.onSleep) w.onSleep(); },
    run: (cmd, args, cwd) => {
      w.calls.push([cmd, ...args]);
      w.before(cmd, args, cwd);
      const f = w.fail(cmd, args, cwd);
      if (f) return f;
      if (cmd === 'gh') return gh(args);
      if (cmd === 'git' && args[0] === 'config' && args[2] === 'remote.origin.url') return { code: 0, out: `${w.url || 'https://github.com/acemagex/Faetouched.git'}\n`, err: '' };
      return exec(cmd, args, cwd);
    },
  };
  w.go = async (...argv) => { w.logs.length = 0; w.calls.length = 0; const code = await train(argv.map(String), w.deps); w.text = w.logs.join('\n'); return code; };
  // Everything a dry run must leave alone.
  w.state = () => JSON.stringify([git(folder, 'for-each-ref'), git(hub, 'for-each-ref'), git(folder, 'worktree', 'list', '--porcelain'), git(folder, 'status', '--porcelain', '-uall'), git(folder, 'rev-parse', 'HEAD'), [...w.prs.values()], fs.readdirSync(path.join(folder, '.git')).sort()]);
  w.merges = () => w.calls.filter((c) => c[0] === 'gh' && c[2] === 'merge').map((c) => Number(c[3]));
  w.pushes = () => w.calls.filter((c) => c[0] === 'git' && c[1] === 'push');
  return w;
}
const left = (w) => { const at = placeIn(w.folder); return fs.existsSync(at) ? fs.readdirSync(at) : []; }; // of the trains' own folders

// One pull request that must be set aside, while the next one still merges.
async function setAside(w, why, { pushed = false } = {}) {
  assert.strictEqual(await w.go(1, 2), 1, w.text);
  assert.match(w.text, why);
  assert.match(w.text, /Set aside: 1 /);
  assert.deepStrictEqual(w.merges(), [2], w.text);
  assert.strictEqual(w.pushes().some((p) => p[3].endsWith(`:refs/heads/${w.prs.get(1).headRefName}`)), pushed);
}
const pair = (over) => { const w = world(); w.addPr(1, 'feat/one', { 'one.txt': '1\n' }, over); w.addPr(2, 'feat/two', { 'two.txt': '2\n' }); return w; };

// ---------------------------------------------------------------- it works

test('merges in the listed order, brings the second up to date, rebuilds the generated files, forwards the main folder', async () => {
  const w = world();
  const gen = (list) => Object.fromEntries(GENERATED.map((g) => [g, list]));
  w.addPr(1, 'feat/one', { 'docs/one.md': '1\n', ...gen('a.md\none.md\n') });
  const two = w.addPr(2, 'feat/two', { 'docs/two.md': '2\n', ...gen('a.md\ntwo.md\n') });
  write(w.folder, 'settings.txt', 'the author changed this\n');
  write(w.folder, 'notes/mine.txt', 'untracked\n');
  assert.strictEqual(await w.go(2, 1), 0, w.text);
  assert.deepStrictEqual(w.merges(), [2, 1]);
  assert.strictEqual(git(w.folder, 'rev-parse', 'HEAD'), w.hubSha('main'));
  for (const g of GENERATED) assert.strictEqual(fs.readFileSync(path.join(w.folder, g), 'utf8'), 'a.md\none.md\ntwo.md\n', g);
  assert.strictEqual(fs.readFileSync(path.join(w.folder, 'settings.txt'), 'utf8'), 'the author changed this\n');
  assert.strictEqual(git(w.folder, 'status', '--porcelain', '-uall'), 'M settings.txt\n?? notes/mine.txt');
  assert.match(w.text, /2 uncommitted files unchanged/);
  // the first was up to date, so nothing was pushed to it; the merge pins the commit
  assert.strictEqual(w.pushes().length, 1);
  assert.ok(w.calls.some((c) => c[2] === 'merge' && c[3] === '2' && c[c.indexOf('--match-head-commit') + 1] === two));
  assert.ok(!w.calls.some((c) => c.includes('--admin') || c.includes('--auto')));
  // the session's own worktree and branch are untouched, and it is told to pull
  assert.match(w.text, /Needs a pull.*1's branch.*feat\/one/);
  assert.doesNotMatch(w.text, /Needs a pull.*2's branch/);
  assert.strictEqual(git(w.wt('feat/one'), 'status', '--porcelain'), '');
  assert.notStrictEqual(git(w.wt('feat/one'), 'rev-parse', 'HEAD'), w.hubSha('feat/one'));
  assert.ok(!fs.existsSync(path.join(w.folder, '.git', LOCK_NAME)));
});

test('waits for pending checks on the pushed commit, not the old one', async () => {
  const w = pair();
  let sleeps = 0;
  w.conclude = () => 'pending';
  w.onSleep = () => { if (++sleeps === 3) { w.conclude = () => 'success'; w.checks.set(w.hubSha('feat/two'), 'success'); } };
  assert.strictEqual(await w.go(1, 2), 0, w.text);
  assert.ok(sleeps >= 3);
});

test('main moves while the checks run: brought up to date again', async () => {
  const w = pair();
  const other = path.join(w.dir, 'other');
  git(w.dir, 'clone', '-q', w.hub, other);
  let moved = false;
  w.conclude = () => { if (!moved) { moved = true; git(other, 'pull', '-q'); commit(other, { 'other.txt': 'o\n' }); git(other, 'push', '-q'); } return 'success'; };
  assert.strictEqual(await w.go(1, 2), 0, w.text);
  assert.match(w.text, /main moved: once more/);
  assert.strictEqual(w.pushes().length, 2);
});

test('a dry run changes nothing and predicts conflicts between listed pull requests', async () => {
  const w = world();
  w.addPr(1, 'feat/one', { 'code.txt': 'uno\n' });
  w.addPr(2, 'feat/two', { 'code.txt': 'dos\n' });
  w.addPr(3, 'feat/three', { 'docs/three.md': '3\n' });
  const before = w.state();
  assert.strictEqual(await w.go('--dry-run', 1, 2, 3), 1);
  assert.strictEqual(w.state(), before);
  assert.deepStrictEqual([w.merges(), w.pushes()], [[], []]);
  assert.match(w.text, /Would merge: 1, 3/);
  assert.match(w.text, /Set aside: 2 .*plus the pull requests before it in code\.txt/);
  assert.match(w.text, /its session would have to pull/);
});

// ---------------------------------------------------------------- it refuses to start

const refusedStart = async (w, why, ...argv) => {
  const before = w.state();
  await assert.rejects(w.go(...argv), why);
  assert.strictEqual(w.state(), before);
  assert.deepStrictEqual([w.merges(), w.pushes()], [[], []]);
};
test('no list, a repeated number, or any option it does not have', async () => {
  const w = pair();
  for (const [argv, why] of [[[], /not on the list/], [['--dry-run'], /not on the list/], [[1, 1], /twice/], [[1, '--force'], /no force/], [[1, '--admin'], /no force/], [['--all'], /no force/], [['feat/one'], /not a pull request number/]]) {
    await refusedStart(w, why, ...argv);
  }
});
test('a second copy while one runs, dry run included; a dead one\'s lock is cleared', async () => {
  const w = pair();
  const lock = path.join(w.folder, '.git', LOCK_NAME);
  fs.writeFileSync(lock, '{"pid":4242,"started":"then"}');
  await refusedStart(w, /another merge train is running \(process 4242/, 1);
  await refusedStart(w, /another merge train is running/, '--dry-run', 1);
  fs.writeFileSync(lock, 'half writ');
  await refusedStart(w, /unreadable lock/, 1);
  fs.writeFileSync(lock, '{"pid":4242,"started":"then"}');
  w.deps.alive = () => false;
  assert.strictEqual(await w.go(1), 0, w.text);
  assert.match(w.text, /removed the lock of a train that ended/);
  assert.ok(!fs.existsSync(lock));
});
const LIMITED = { code: 1, out: '', err: 'gh: API rate limit exceeded for user ID 1. (HTTP 403)' };
test('a used-up hour is waited out: nothing is set aside, and a second train is told why the lock is held', async () => {
  const w = pair();
  let left = 0;
  let second;
  let refused = 0;
  const asked = [];
  w.deps.limitMs = (args) => { asked.push(args[0]); return 50 * 60000; };
  // The limit runs out while the first one's checks are looked at, which is longer than the 30 minutes they may take.
  w.checks.set(w.hubSha('feat/one'), 'pending');
  w.fail = (cmd, args) => (cmd === 'gh' && left > 0 && left-- ? (refused++, LIMITED) : null);
  let sleeps = 0;
  w.onSleep = () => {
    if (++sleeps === 1) left = 2;
    if (sleeps === 2) second = train(['2'], w.deps).then(() => 'ran', (e) => e.message);
    if (sleeps === 5) w.checks.set(w.hubSha('feat/one'), 'success');
  };
  assert.strictEqual(await w.go(1, 2), 0, w.text);
  assert.deepStrictEqual([w.merges(), refused, asked], [[1, 2], 2, ['api', 'api']]);
  assert.strictEqual(w.text.match(/used up .*waiting until/g).length, 2, w.text);
  assert.match(await second, /another merge train is running \(process \d+, since [^;]+; GitHub's requests for this hour are used up/);
});
test('the first question of a run may meet the used-up hour too; one that never ends is given up', async () => {
  const w = pair();
  w.deps.limitMs = () => 1000;
  const seen = once(w, (cmd) => cmd === 'gh', LIMITED);
  assert.strictEqual(await w.go(1), 0, w.text);
  assert.ok(seen() > 1);
  w.fail = (cmd) => (cmd === 'gh' ? LIMITED : null);
  w.time = 0;
  await assert.rejects(w.go(2), /rate limit exceeded/);
  assert.strictEqual(w.calls.filter((c) => c[0] === 'gh').length, 3 + 4);
  assert.ok(!fs.existsSync(path.join(w.folder, '.git', LOCK_NAME)));
});
test('the reason is gone from the lock once GitHub answers again', async () => {
  const w = pair();
  const lock = path.join(w.folder, '.git', LOCK_NAME);
  w.deps.limitMs = () => 1000;
  once(w, (cmd) => cmd === 'gh', LIMITED);
  const whys = [];
  w.before = (cmd, args) => { if (cmd === 'gh' && args[1] === 'merge') whys.push(JSON.parse(fs.readFileSync(lock, 'utf8')).why); };
  assert.strictEqual(await w.go(1), 0, w.text);
  assert.deepStrictEqual(whys, [undefined]);
});
test('really two at once: the second is refused and the first finishes', async () => {
  const w = pair();
  w.checks.set(w.hubSha('feat/one'), 'pending');
  let second;
  w.onSleep = () => {
    if (!second) { second = train(['2'], w.deps).then(() => 'ran', (e) => e.message); w.checks.set(w.hubSha('feat/one'), 'success'); }
  };
  assert.strictEqual(await w.go(1), 0, w.text);
  assert.match(await second, /another merge train is running/);
  assert.deepStrictEqual(w.merges(), [1]);
});
test('a main folder that is not on main, or has commits of its own', async () => {
  const w = pair();
  git(w.folder, 'switch', '-q', '-c', 'elsewhere');
  await refusedStart(w, /main folder is on elsewhere, not main/, 1);
  await refusedStart(w, /main folder is on elsewhere, not main/, '--dry-run', 1);
  git(w.folder, 'switch', '-q', 'main');
  commit(w.folder, { 'local.txt': 'l\n' });
  await refusedStart(w, /has commits that GitHub's main lacks/, 1);
});
test('another repository, and a main without required checks', async () => {
  const w = pair();
  w.url = 'https://github.com/somebody/Faetouched.git';
  await refusedStart(w, /origin is/, 1);
  w.url = null;
  w.required = [];
  await refusedStart(w, /no required checks/, 1);
});

// ---------------------------------------------------------------- it sets one aside, and the rest continue

for (const [what, pr, why] of [
  ['from a fork', { isCrossRepository: true }, /comes from a fork/],
  ['by another author', { author: { login: 'somebody' } }, /author is somebody, not acemagex/],
  ['a draft', { isDraft: true }, /is a draft/],
  ['closed', { state: 'CLOSED' }, /is closed, not open/],
  ['into another branch', { baseRefName: 'dev' }, /merges into dev/],
  ['GitHub answering with another number', { number: 7 }, /7 is not on the list/],
]) test(`set aside: ${what}`, () => setAside(pair({ pr }), why));

test('set aside: a check that failed, was cancelled, is missing, or never ends', async () => {
  for (const [c, why] of [['failure', /check failed on .*Build suite \(failure\)/], ['cancelled', /Build suite \(cancelled\)/], ['skipped', /Build suite \(skipped\)/], ['missing', /check is missing on .*Build suite/], ['pending', /did not finish in 30 minutes/]]) {
    const w = pair();
    w.checks.set(w.hubSha('feat/one'), c);
    await setAside(w, why);
  }
});
test('the docs check is honoured on a commit that has its workflow, and not asked of one that does not', async () => {
  const DOCS = '.github/workflows/docs-follow.yml';
  const runs = (docs) => [{ id: 1, name: VERIFY, conclusion: 'success' }, { id: 2, name: BUILD, conclusion: 'success' }, ...docs.map((d) => ({ id: 3, name: 'Docs follow the change', app: { id: 15368 }, ...d }))];
  for (const [docs, why] of [[[{ conclusion: 'failure' }], /check failed on .*Docs follow the change/], [[], /check is missing on .*Docs follow the change/]]) {
    const w = world();
    w.addPr(1, 'feat/one', { [DOCS]: 'x\n' });
    w.addPr(2, 'feat/two', { 'two.txt': '2\n' });
    w.checks.set(w.hubSha('feat/one'), runs(docs));
    await setAside(w, why);
  }
  // a dry run says that a branch will meet the check once main is in it
  const d = world();
  d.addPr(1, 'feat/one', { [DOCS]: 'x\n' });
  d.addPr(2, 'feat/two', { 'two.txt': '2\n' });
  d.checks.set(d.hubSha('feat/one'), runs([{ conclusion: 'success' }]));
  assert.strictEqual(await d.go('--dry-run', 1, 2), 0, d.text);
  assert.strictEqual(d.text.split('would then also need the check').length, 2);
  // the description was edited: a newer run on the same commit passed
  const w = world();
  w.addPr(1, 'feat/one', { [DOCS]: 'x\n' });
  w.checks.set(w.hubSha('feat/one'), runs([{ conclusion: 'failure' }, { id: 4, conclusion: 'success' }]));
  assert.strictEqual(await w.go(1), 0, w.text);
});
test('set aside: checks of the right name from another app, and a newer failure over an older success', async () => {
  const w = pair();
  w.checks.set(w.hubSha('feat/one'), [{ id: 1, name: VERIFY, conclusion: 'success' }, { id: 2, name: BUILD, conclusion: 'success', app: { id: 99 } }]);
  await setAside(w, /missing on .*Build suite/);
  const v = pair();
  v.checks.set(v.hubSha('feat/one'), [{ id: 3, name: VERIFY, conclusion: 'failure' }, { id: 1, name: VERIFY, conclusion: 'success' }, { id: 2, name: BUILD, conclusion: 'success' }]);
  await setAside(v, /check failed on .*Verify docs/);
});
test('set aside: green before main came in, red after; its session is told to pull', async () => {
  const w = pair();
  w.addPr(3, 'feat/three', { 'three.txt': '3\n' });
  w.conclude = (sha) => (exec('git', ['cat-file', '-e', `${sha}:one.txt`], w.hub).code === 0 && exec('git', ['cat-file', '-e', `${sha}:two.txt`], w.hub).code !== 0 ? 'failure' : 'success');
  assert.strictEqual(await w.go(3, 1, 2), 1);
  assert.deepStrictEqual(w.merges(), [3, 2]);
  assert.match(w.text, /Needs a pull.*1's branch.*feat\/one/);
});
test('set aside: a red branch that is behind is not pushed to', async () => {
  const w = pair();
  w.addPr(3, 'feat/three', { 'three.txt': '3\n' });
  w.checks.set(w.hubSha('feat/one'), 'failure');
  assert.strictEqual(await w.go(3, 1, 2), 1);
  assert.match(w.text, /already failed/);
  assert.deepStrictEqual(w.merges(), [3, 2]);
  assert.ok(!w.pushes().some((p) => p[3].endsWith('feat/one')));
});
test('set aside: a conflict outside the generated files; nothing is pushed, no temporary folder is left', async () => {
  const w = world();
  w.addPr(3, 'feat/three', { 'code.txt': 'tres\n', 'docs/three.md': '3\n' });
  w.addPr(1, 'feat/one', { 'code.txt': 'uno\n' });
  w.addPr(2, 'feat/two', { 'two.txt': '2\n' });
  assert.strictEqual(await w.go(3, 1, 2), 1);
  assert.match(w.text, /Set aside: 1 .*conflicts with main in code\.txt/);
  assert.deepStrictEqual(w.merges(), [3, 2]);
  assert.ok(!w.pushes().some((p) => p[3].endsWith('feat/one')));
  assert.deepStrictEqual([fs.existsSync(placeIn(w.folder)), left(w)], [true, []]);
  assert.strictEqual(git(w.folder, 'worktree', 'list').split('\n').length, 4);
});
test('set aside: a commit that a hook refuses; its whole message is shown, each line with the number', async () => {
  const w = pair();
  const hook = path.join(w.folder, '.git', 'hooks', 'pre-commit');
  fs.mkdirSync(path.dirname(hook), { recursive: true });
  fs.writeFileSync(hook, '#!/bin/sh\necho "Possible secrets found:"\necho "  tools/x.js:216: labelled"\necho\necho "Remove them." >&2\nexit 1\n', { mode: 0o755 });
  assert.strictEqual(await w.go(1, 2), 1);
  assert.deepStrictEqual(w.merges(), [1]);
  const end = w.text.slice(w.text.indexOf('\nMerged: 1')).split('\n').filter((l) => /^Set aside: 2/.test(l));
  assert.match(end[0], /^Set aside: 2 PR 2: git commit .* failed: /);
  for (const part of ['Possible secrets found:', 'tools/x.js:216: labelled', 'Remove them.']) assert.ok(end.some((l) => l.includes(part)), w.text);
  assert.strictEqual(w.logs.filter((l) => l.startsWith('   set aside')).join('\n').split('\n').filter((l) => !l.startsWith('   set aside: ')).length, 0, w.text);
});
test('a refusal without a word still gives a reason', async () => {
  const w = pair();
  w.fail = (cmd, args) => (cmd === 'gh' && args[1] === 'merge' && args[2] === '1' ? { code: 7, out: '', err: ' \n' } : null);
  assert.strictEqual(await w.go(1, 2), 1);
  assert.match(w.text, /Set aside: 1 PR 1: GitHub refused the merge: no message, exit code 7/);
});
test('set aside: a generator that fails, or that changes a file outside its four', async () => {
  for (const [text, why] of [['process.exit(3)', /gen-docs-index\.js failed/], ['require("fs").writeFileSync(require("path").join(__dirname,"..","code.txt"),"zz")', /also changed code\.txt/], ['require("fs").writeFileSync(require("path").join(__dirname,"..","new.txt"),"zz")', /also changed new\.txt/]]) {
    const w = world();
    w.addPr(3, 'feat/three', { 'three.txt': '3\n' });
    w.addPr(1, 'feat/one', { 'tools/gen-docs-index.js': text });
    w.addPr(2, 'feat/two', { 'two.txt': '2\n' });
    assert.strictEqual(await w.go(3, 1, 2), 1);
    assert.match(w.text, why);
    assert.deepStrictEqual(w.merges(), [3, 2]);
  }
});
test('set aside: a worktree with uncommitted changes, an untracked file, an unfinished rebase, or unpushed commits', async () => {
  const cases = [
    [(d) => write(d, 'one.txt', 'edited\n'), /uncommitted changes \(one\.txt\)/],
    [(d) => write(d, 'new.txt', 'n\n'), /uncommitted changes \(new\.txt\)/],
    [(d) => { commit(d, { 'one.txt': 'more\n' }); }, /commits that are not pushed/],
    [(d) => { exec('git', ['-c', 'sequence.editor=true', 'rebase', '-x', 'false', 'HEAD~1'], d); assert.strictEqual(git(d, 'status', '--porcelain'), ''); }, /middle of a rebase/],
  ];
  for (const [act, why] of cases) { const w = pair(); act(w.wt('feat/one')); await setAside(w, why); }
});
test('set aside: a session starts editing while the checks run, and one that tracks the branch under another name', async () => {
  const w = pair();
  w.checks.set(w.hubSha('feat/one'), 'pending');
  w.onSleep = () => { write(w.wt('feat/one'), 'one.txt', 'edited\n'); w.checks.set(w.hubSha('feat/one'), 'success'); };
  await setAside(w, /uncommitted changes/);
  const v = pair();
  git(v.wt('feat/one'), 'branch', '-m', 'claude/other-name');
  write(v.wt('feat/one'), 'one.txt', 'edited\n');
  await setAside(v, /uncommitted changes/);
});
test('set aside: the branch gets a new commit while its checks run', async () => {
  const w = pair();
  const old = w.hubSha('feat/one');
  w.checks.set(old, 'pending');
  let done = false;
  w.onSleep = () => { if (done) return; done = true; commit(w.wt('feat/one'), { 'one.txt': 'late\n' }); git(w.wt('feat/one'), 'push', '-q'); w.checks.set(old, 'success'); };
  await setAside(w, /branch changed while it was being checked/);
});
test('set aside: the push is refused because the session pushed first; it is not forced', async () => {
  const w = pair();
  w.addPr(3, 'feat/three', { 'three.txt': '3\n' });
  const other = path.join(w.dir, 'other');
  git(w.dir, 'clone', '-q', '-b', 'feat/one', w.hub, other);
  w.before = (cmd, args) => { if (args[0] === 'push' && args[2].endsWith('feat/one')) { commit(other, { 'late.txt': 'l\n' }); git(other, 'push', '-q'); } };
  assert.strictEqual(await w.go(3, 1, 2), 1);
  assert.match(w.text, /Set aside: 1 .*push was refused/);
  assert.deepStrictEqual(w.merges(), [3, 2]);
  assert.strictEqual(git(w.hub, 'log', '-1', '--format=%H', 'feat/one'), git(other, 'rev-parse', 'HEAD'));
});
test('set aside: built on another open pull request, listed or not', async () => {
  const w = world();
  w.addPr(9, 'feat/base', { 'base.txt': 'b\n' }, { pr: { isDraft: true } });
  w.addPr(1, 'feat/one', { 'one.txt': '1\n' }, { from: 'feat/base' });
  w.addPr(2, 'feat/two', { 'two.txt': '2\n' });
  await setAside(w, /contains pull request 9/);
  const before = w.state();
  assert.strictEqual(await w.go('--dry-run', 1), 1);
  assert.match(w.text, /contains pull request 9/);
  assert.strictEqual(w.state(), before);
});
test('set aside before merging: it changes a file with an uncommitted, untracked or ignored copy in the main folder', async () => {
  for (const f of ['settings.txt', 'untracked.txt', 'ignored.txt']) {
    const w = world();
    git(w.folder, 'worktree', 'add', '-q', '-b', 'feat/one', w.wt('feat/one'), 'main');
    write(w.wt('feat/one'), f, 'theirs\n');
    git(w.wt('feat/one'), 'add', '-f', f);
    git(w.wt('feat/one'), 'commit', '-q', '-m', 'x');
    git(w.wt('feat/one'), 'push', '-q', 'origin', 'feat/one');
    w.checks.set(w.hubSha('feat/one'), 'success');
    w.prs.set(1, { number: 1, title: 'PR 1', state: 'OPEN', isDraft: false, isCrossRepository: false, author: { login: 'acemagex' }, headRefName: 'feat/one', baseRefName: 'main' });
    w.addPr(2, 'feat/two', { 'two.txt': '2\n' });
    write(w.folder, f, 'the author\'s\n');
    await setAside(w, new RegExp(`copies in the main folder: ${f}`));
    assert.strictEqual(fs.readFileSync(path.join(w.folder, f), 'utf8'), 'the author\'s\n');
  }
});
test('GitHub still calling a freshly pushed branch BEHIND is waited out', async () => {
  const w = pair();
  w.prs.get(1).mergeStateStatus = 'BEHIND';
  let n = 0;
  w.onSleep = () => { if (++n === 2) delete w.prs.get(1).mergeStateStatus; };
  assert.strictEqual(await w.go(1), 0, w.text);
  assert.strictEqual(n, 2);
});
test('a pull request that does not exist is set aside at once; a network failure is tried again', async () => {
  const w = pair();
  let n = 0;
  w.fail = (cmd, args) => {
    if (cmd === 'gh' && args[1] === 'view' && args[2] === '1') return { code: 1, out: '', err: 'Could not resolve to a PullRequest' };
    return cmd === 'gh' && args[1] === 'view' && ++n === 1 ? { code: 1, out: '', err: 'timeout' } : null;
  };
  assert.strictEqual(await w.go(1, 2), 1);
  assert.match(w.text, /Set aside: 1 .*Could not resolve/);
  assert.deepStrictEqual(w.merges(), [2]);
  assert.strictEqual(w.time, 15000);
});
test('set aside: GitHub refuses the merge, or calls it blocked', async () => {
  const w = pair();
  w.fail = (cmd, args) => (cmd === 'gh' && args[1] === 'merge' && args[2] === '1' ? { code: 1, out: '', err: 'nope' } : null);
  assert.strictEqual(await w.go(1, 2), 1);
  assert.match(w.text, /Set aside: 1 .*refused the merge: nope/);
  assert.strictEqual(w.prs.get(2).state, 'MERGED');
  await setAside(pair({ pr: { mergeStateStatus: 'BLOCKED' } }), /cannot be merged \(BLOCKED\)/);
});

// ---------------------------------------------------------------- it stops

test('stops when the main folder leaves main or its files change under the fast-forward', async () => {
  const w = pair();
  w.checks.set(w.hubSha('feat/one'), 'pending');
  w.onSleep = () => { git(w.folder, 'switch', '-q', '-c', 'elsewhere'); w.checks.set(w.hubSha('feat/one'), 'success'); };
  assert.strictEqual(await w.go(1, 2), 1);
  assert.deepStrictEqual(w.merges(), []);
  assert.match(w.text, /STOPPED.*on elsewhere, not main[\s\S]*Not tried: 2/);

  const v = pair();
  write(v.folder, 'settings.txt', 'mine\n');
  v.before = (cmd, args) => { if (args[0] === 'merge' && args[1] === '--ff-only') write(v.folder, 'settings.txt', 'lost\n'); };
  assert.strictEqual(await v.go(1, 2), 1);
  assert.deepStrictEqual(v.merges(), [1]);
  assert.match(v.text, /STOPPED.*changed during the fast-forward.*settings\.txt[\s\S]*Not tried: 2/);

  const x = pair();
  x.fail = (cmd, args) => (args[0] === 'merge' && args[1] === '--ff-only' ? { code: 128, out: '', err: 'index.lock exists' } : null);
  assert.strictEqual(await x.go(1, 2), 1);
  assert.match(x.text, /Merged: 1[\s\S]*STOPPED.*could not be fast-forwarded: index\.lock exists[\s\S]*Not tried: 2/);
});
test('stops when something else reached main in the same moment as the merge', async () => {
  const w = pair();
  const other = path.join(w.dir, 'other');
  git(w.dir, 'clone', '-q', w.hub, other);
  w.before = (cmd, args) => { if (cmd === 'gh' && args[1] === 'merge') { commit(other, { 'other.txt': 'o\n' }); git(other, 'push', '-q'); } };
  assert.strictEqual(await w.go(1, 2), 1);
  assert.match(w.text, /STOPPED.*never checked together/);
});
// ---------------------------------------------------------------- other sessions' git, GitHub's lag, and odd files

const once = (w, when, answer) => { let n = 0; w.fail = (cmd, args) => (when(cmd, args) && ++n === 1 ? answer : null); return () => n; };
test('an error right after the merge stops the train and is not reported as success', async () => {
  const w = pair();
  let merged = false;
  w.fail = (cmd, args) => { if (cmd === 'gh' && args[1] === 'merge') merged = true; return merged && args[0] === 'ls-remote' ? { code: 128, out: '', err: 'network down' } : null; };
  assert.strictEqual(await w.go(1, 2), 1);
  assert.match(w.text, /Merged: 1[\s\S]*STOPPED.*1 is merged, but the main folder may not be up to date.*network down[\s\S]*Not tried: 2/);
  const v = pair();
  merged = false;
  v.fail = (cmd, args) => { if (cmd === 'gh' && args[1] === 'merge') merged = true; return merged && args.includes('status') ? { code: 128, out: '', err: 'odd' } : null; };
  assert.strictEqual(await v.go(1), 1, v.text);
  assert.match(v.text, /STOPPED/);
});
test('a fetch that fails for a moment is tried again, and no shared ref is moved while the train runs', async () => {
  const w = pair();
  const n = once(w, (cmd, args) => args[0] === 'ls-remote', { code: 128, out: '', err: 'reset' });
  assert.strictEqual(await w.go(1, 2), 0, w.text);
  assert.ok(n() > 1);
  const v = pair();
  git(v.folder, 'clone', '-q', v.hub, path.join(v.dir, 'other'));
  commit(path.join(v.dir, 'other'), { 'other.txt': 'o\n' });
  git(path.join(v.dir, 'other'), 'push', '-q');
  once(v, (cmd, args) => args[0] === 'fetch', { code: 1, out: '', err: 'cannot lock ref' });
  assert.strictEqual(await v.go(1), 0, v.text);
  assert.ok(v.calls.filter((c) => c[1] === 'fetch' && !c.includes('--refmap=')).length === 1, 'only the last fetch, after the merge, moves origin/main');
  assert.strictEqual(git(v.folder, 'rev-parse', 'origin/main'), v.hubSha('main'));
});
test('a lock held for a moment in the main folder is waited out', async () => {
  const w = pair();
  once(w, (cmd, args) => args[1] === '--ff-only', { code: 128, out: '', err: "fatal: Unable to create '.git/index.lock': File exists." });
  assert.strictEqual(await w.go(1, 2), 0, w.text);
  assert.strictEqual(git(w.folder, 'rev-parse', 'HEAD'), w.hubSha('main'));
});
test('a changed .gitignore hides or shows untracked files without stopping the train', async () => {
  const w = world();
  write(w.folder, 'logs/latest.log', 'l\n');
  write(w.folder, 'ignored.txt', 'i\n');
  w.addPr(1, 'feat/one', { '.gitignore': '/.tasks/\n/logs/\n' });
  assert.strictEqual(await w.go(1), 0, w.text);
  assert.ok(fs.existsSync(path.join(w.folder, 'logs/latest.log')));
});
test('GitHub shows the merge late: waited for; a moment\'s refusal: tried again', async () => {
  const w = pair();
  const real = w.deps.run;
  let hide = 0;
  w.deps.run = (cmd, args, cwd) => {
    const r = real(cmd, args, cwd);
    if (cmd === 'gh' && args[1] === 'merge' && args[2] === '1') hide = 3;
    if (cmd === 'gh' && args[1] === 'view' && args[2] === '1' && hide-- > 0) return { ...r, out: JSON.stringify({ ...JSON.parse(r.out), state: 'OPEN', mergeCommit: null }) };
    return r;
  };
  assert.strictEqual(await w.go(1, 2), 0, w.text);
  const v = pair();
  once(v, (cmd, args) => cmd === 'gh' && args[1] === 'merge', { code: 1, out: '', err: 'Base branch was modified' });
  assert.strictEqual(await v.go(1, 2), 0, v.text);
  assert.match(v.text, /Base branch was modified: once more/);
});
test('a merge or push whose answer got lost still counts', async () => {
  const w = pair();
  const real = w.deps.run;
  w.deps.run = (cmd, args, cwd) => { const r = real(cmd, args, cwd); return args[0] === 'push' || (cmd === 'gh' && args[1] === 'merge') ? { code: -1, out: '', err: 'ETIMEDOUT' } : r; };
  assert.strictEqual(await w.go(1, 2), 0, w.text);
  assert.deepStrictEqual(w.merges(), [1, 2]);
});
test('stops when GitHub took the merge but never shows it', async () => {
  const w = pair();
  w.fail = (cmd, args) => (cmd === 'gh' && args[1] === 'merge' ? { code: 0, out: '', err: '' } : null);
  assert.strictEqual(await w.go(1, 2), 1);
  assert.match(w.text, /STOPPED.*took the merge of 1 but still shows it as OPEN[\s\S]*Not tried: 2/);
});
test('a call to GitHub that never answers is ended', () => {
  const t0 = Date.now();
  const r = realRun(process.execPath, ['-e', 'setTimeout(() => {}, 60000)'], top, 500);
  assert.strictEqual(r.code, -1);
  assert.match(r.err, /ETIMEDOUT/);
  assert.ok(Date.now() - t0 < 20000);
});
test('a worktree that lost its .git file is passed over', async () => {
  const w = pair();
  git(w.folder, 'worktree', 'add', '-q', '-b', 'broken', path.join(w.dir, 'broken'));
  fs.rmSync(path.join(w.dir, 'broken', '.git'));
  assert.strictEqual(await w.go(1), 0, w.text);
});
test('the temporary worktree of a killed train is removed by the next one, and no other folder is', async () => {
  const w = pair();
  const lock = path.join(w.folder, '.git', LOCK_NAME);
  w.deps.alive = () => false;
  const killed = (temp) => { git(w.folder, 'worktree', 'add', '-q', '--detach', temp); fs.writeFileSync(lock, JSON.stringify({ pid: 4242, started: 'then', temp })); return temp; };
  const now = killed(path.join(tempDir('merge-train-', w.folder), 'wt'));
  assert.strictEqual(await w.go(1), 0, w.text);
  assert.ok(!fs.existsSync(path.dirname(now)));
  // a lock from before the trains moved to local/temp
  const older = killed(path.join(fs.mkdtempSync(path.join(os.tmpdir(), 'merge-train-')), 'wt'));
  await w.go(1);
  assert.ok(!fs.existsSync(path.dirname(older)));
  assert.ok(!git(w.folder, 'worktree', 'list').includes('merge-train-'));
  assert.doesNotMatch(w.text, /left alone/);
  // the right name in the wrong place: another checkout's local/temp, or anywhere else
  for (const place of [placeIn(w.wt('feat/two')), w.dir]) {
    const other = killed(path.join(place, 'merge-train-Ab12Cd', 'wt'));
    await w.go(1);
    assert.ok(fs.existsSync(path.join(other, 'code.txt')), place);
    assert.match(w.text, /merge-train-Ab12Cd.*left alone, look at it by hand/);
    assert.ok(!fs.existsSync(lock));
    git(w.folder, 'worktree', 'remove', '--force', other);
  }
  fs.writeFileSync(lock, JSON.stringify({ pid: 4242, started: 'then', temp: w.wt('feat/two') }));
  assert.strictEqual(await w.go(2), 0, w.text);
  assert.ok(fs.existsSync(w.wt('feat/two')));
});
test('set aside: a new folder where the main folder has an ignored file', async () => {
  const w = world();
  w.addPr(1, 'feat/one', { '.gitignore': '/.tasks/\n', 'ignored.txt/new.md': 'n\n' });
  w.addPr(2, 'feat/two', { 'two.txt': '2\n' });
  write(w.folder, 'ignored.txt', 'the author\'s\n');
  await setAside(w, /copies in the main folder: ignored\.txt\/new\.md/);
  assert.strictEqual(fs.readFileSync(path.join(w.folder, 'ignored.txt'), 'utf8'), 'the author\'s\n');
});
test('a file name that only changes case merges', async () => {
  const w = pair();
  const d = w.wt('feat/one');
  git(d, 'mv', 'code.txt', 'Code.txt');
  git(d, 'commit', '-q', '-m', 'case');
  git(d, 'push', '-q');
  w.checks.set(w.hubSha('feat/one'), 'success');
  assert.strictEqual(await w.go(1), 0, w.text);
});
test('a worktree at the same commit under an unrelated branch name is pointed out', async () => {
  const w = pair();
  git(w.folder, 'worktree', 'add', '-q', '-b', 'claude/follow-up', path.join(w.dir, 'fu'), 'feat/one');
  write(path.join(w.dir, 'fu'), 'more.txt', 'm\n');
  assert.strictEqual(await w.go(1), 0, w.text);
  assert.match(w.text, /note: another branch is at the same commit.*feat\/one: .*fu/);
});
test('guardPush refuses every forced, deleting or wide push, and any push to main', () => {
  const sha = 'a'.repeat(40);
  guardPush(['push', 'origin', `${sha}:refs/heads/feat/x`]);
  guardPush(['merge', '--no-ff', sha]);
  for (const a of [['--force', `${sha}:refs/heads/x`], ['-f', `${sha}:refs/heads/x`], ['-uf', `${sha}:refs/heads/x`], ['--force-with-lease=x', `${sha}:refs/heads/x`], ['--force-if-includes', `${sha}:refs/heads/x`], [`+${sha}:refs/heads/x`], ['--mirror'], ['--all'], ['--delete', 'x'], [':refs/heads/x'], [], ['feat/x'], [`${sha}:refs/heads/main`], [`${sha}:refs/heads/Main`]]) {
    assert.throws(() => guardPush(['push', 'origin', ...a]), /refused a push/, a.join(' '));
  }
});

async function parent() {
  const n = Number(process.env.WORKERS) || 8;
  const runs = await Promise.all(Array.from({ length: n }, (_, i) => new Promise((done) => {
    const temp = path.join(top, `s${i}`);
    fs.mkdirSync(temp);
    const c = spawn(process.execPath, [__filename], { env: { ...process.env, MERGE_TRAIN_SHARD: `${i}/${n}`, TEMP: temp, TMP: temp, TMPDIR: temp } });
    let out = '';
    c.stdout.on('data', (d) => { out += d; });
    c.stderr.on('data', (d) => { out += d; });
    c.on('close', (code) => done({ code, out }));
  })));
  fs.rmSync(top, { recursive: true, force: true, maxRetries: 5, retryDelay: 200 });
  const passed = runs.reduce((s, r) => s + Number((/(\d+) passed/.exec(r.out) || [0, 0])[1]), 0);
  const bad = runs.filter((r) => r.code !== 0);
  for (const r of bad) console.error(r.out);
  const want = tests.filter(([name]) => !process.env.ONLY || name.includes(process.env.ONLY)).length;
  console.log(`test-merge-train: ${passed} of ${want} passed`);
  process.exitCode = bad.length || passed !== want ? 1 : 0;
}

if (!SHARD) parent();
else (async () => {
  const [index, of] = SHARD.split('/').map(Number);
  const only = process.env.ONLY;
  let passed = 0;
  let failed = 0;
  try {
    for (const [name, fn] of tests.filter(([x]) => !only || x.includes(only)).filter((_, i) => i % of === index)) {
      try { await fn(); passed++; } catch (e) { failed++; console.error(`FAILED: ${name}\n${e.stack}`); }
    }
  } finally {
    fs.rmSync(top, { recursive: true, force: true, maxRetries: 5, retryDelay: 200 });
  }
  console.log(`test-merge-train: ${passed} passed${failed ? `, ${failed} failed` : ''}`);
  process.exitCode = failed ? 1 : 0;
})();
