// Tests tools/move-prism.js on small folders of its own, never on Prism's. Windows only.
// Run with: node tools/test-move-prism.js [words]   (about a minute; with words, only the tests whose names hold them)
'use strict';
const assert = require('assert');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawn, spawnSync } = require('child_process');
const { STEPS, UNDO_STEPS, blockers, compare, compareContent, count, extras, fits, folders, lookAgain, parseArgs, roboFailed, settings, standing, strays, table, who } = require('./move-prism.js');

if (process.platform !== 'win32') { console.log('test-move-prism: skipped, the script is for Windows'); process.exit(0); }

const SCRIPT = path.join(__dirname, 'move-prism.js');
const TMP = fs.mkdtempSync(path.join(fs.realpathSync.native(os.tmpdir()), 'move-prism-'));
const NAME = `MOVE_PRISM_TEST_${process.pid}`;
const slash = (p) => p.split('\\').join('/');
const LONG = path.join('assets', 'a'.repeat(120), 'b'.repeat(120), 'c'.repeat(60) + '.txt');

const env = { ...process.env, GIT_CONFIG_GLOBAL: path.join(TMP, 'none'), GIT_CONFIG_NOSYSTEM: '1' };
for (const k of ['GIT_DIR', 'GIT_WORK_TREE', 'GIT_INDEX_FILE', 'PRISMLAUNCHER_DATA_DIR']) delete env[k];
function git(dir, ...args) {
  const r = spawnSync('git', ['-C', dir, ...args], { encoding: 'utf8', env, windowsHide: true });
  return { ok: r.status === 0, out: r.stdout.trim(), err: r.stderr.trim() };
}
const must = (r) => { assert.ok(r.ok, r.err); return r.out; };
const put = (f, text) => { fs.mkdirSync(path.dirname(f), { recursive: true }); fs.writeFileSync(f, text); };
const isLink = (p) => { try { return fs.lstatSync(p).isSymbolicLink(); } catch { return false; } };

/** A small data folder: a pack with worktrees in it (one locked) and beside it, settings, a long path, odd files. */
function build(name) {
  const home = path.join(TMP, name);
  const p = { home, from: path.join(home, 'Roaming', 'PrismLauncher'), to: path.join(home, 'other drive', 'PrismLauncher'), side: path.join(home, 'side') };
  p.pack = path.join(p.from, 'instances', 'Pack');
  p.record = `${p.from}.move.json`;
  p.log = `${p.from}.move.log`;
  p.old = `${p.from}.old`;
  fs.mkdirSync(path.dirname(p.to), { recursive: true });
  put(path.join(p.from, 'prismlauncher.cfg'), 'InstanceDir=instances\nJavaPath=C:/Program Files/some/javaw.exe\n');
  put(path.join(p.from, 'accounts.json'), '{}');
  put(path.join(p.from, 'java', 'jdk', 'bin', 'javaw.exe'), 'not a program');
  put(path.join(p.from, LONG), 'deep');
  put(path.join(p.from, 'icons', 'Gl\u00fchw\u00fcrmchen \u2744.png'), 'x');
  fs.mkdirSync(path.join(p.from, 'empty', 'folder'), { recursive: true });
  put(path.join(p.from, 'read-only.txt'), 'x');
  fs.chmodSync(path.join(p.from, 'read-only.txt'), 0o444);
  put(path.join(p.from, 'instances', 'Pack-test', 'instance.cfg'), `[General]\r\nJavaPath=${slash(p.from)}/java/jdk/bin/javaw.exe\r\nname=Caf\u00e9\r\nnotes=${slash(p.from)}/x\r\n`);
  put(path.join(p.pack, 'file.txt'), 'one\n');
  must(git(p.pack, 'init', '-q', '-b', 'main'));
  for (const [k, v] of [['user.email', 'test@example.invalid'], ['user.name', 'test'], ['core.hooksPath', `${slash(p.pack)}/.githooks`], ['extensions.worktreeConfig', 'true']]) must(git(p.pack, 'config', k, v));
  must(git(p.pack, 'add', 'file.txt'));
  must(git(p.pack, 'commit', '-q', '-m', 'one'));
  p.inner = path.join(p.pack, '.tasks', 'in');
  must(git(p.pack, 'worktree', 'add', '-q', '-b', 'in', p.inner));
  must(git(p.inner, 'config', '--worktree', 'core.hooksPath', `${slash(p.pack)}/.githooks`));
  must(git(p.pack, 'worktree', 'lock', p.inner));
  must(git(p.pack, 'worktree', 'add', '-q', '-b', 'side', p.side));
  must(git(p.pack, 'worktree', 'add', '-q', '-b', 'gone', path.join(p.pack, '.tasks', 'gone')));
  fs.rmSync(path.join(p.pack, '.tasks', 'gone'), { recursive: true });
  put(path.join(p.inner, 'unsaved.txt'), 'not committed');
  return p;
}

function run(p, ...args) {
  return new Promise((resolve) => {
    const child = spawn(process.execPath, [p.script || SCRIPT, '--from', p.from, '--to', p.to, '--variable', p.variable || '', ...args], { env, windowsHide: true, cwd: p.cwd || TMP });
    let out = '';
    child.stdout.on('data', (d) => { out += d; });
    child.stderr.on('data', (d) => { out += d; });
    child.on('close', (code) => resolve({ code, out }));
  });
}
async function ok(p, ...args) { const r = await run(p, ...args); assert.strictEqual(r.code, 0, r.out); return r.out; }
async function refused(p, why, ...args) { const r = await run(p, ...args); assert.strictEqual(r.code, 1, r.out); assert.match(r.out, why); return r.out; }

const listing = (dir) => { const n = count(dir); return `${n.files} ${n.dirs} ${n.links.length}`; };
const phase = (p) => JSON.parse(fs.readFileSync(p.record, 'utf8')).phase;

function checkMoved(p) {
  assert.ok(isLink(p.from), 'a link at the old place');
  assert.strictEqual(fs.realpathSync(p.from).toLowerCase(), p.to.toLowerCase());
  assert.ok(fs.statSync(p.old).isDirectory(), 'the old folder is kept');
  assert.strictEqual(listing(p.old), listing(p.to), 'nothing lost');
  assert.strictEqual(fs.readFileSync(path.join(p.to, LONG), 'utf8'), 'deep');
  assert.strictEqual(phase(p), 'done');
  assert.strictEqual(fs.statSync(path.join(p.to, 'read-only.txt')).mode & 0o200, 0, 'still read-only');
  const cfg = fs.readFileSync(path.join(p.to, 'instances', 'Pack-test', 'instance.cfg'), 'utf8');
  assert.strictEqual(cfg, `[General]\r\nJavaPath=${slash(p.to)}/java/jdk/bin/javaw.exe\r\nname=Caf\u00e9\r\nnotes=${slash(p.from)}/x\r\n`);
  assert.match(fs.readFileSync(path.join(p.old, 'instances', 'Pack-test', 'instance.cfg'), 'utf8'), /Roaming\/PrismLauncher\/java/, 'the old one is as it was');
  const pack = path.join(p.to, 'instances', 'Pack');
  const inner = path.join(pack, '.tasks', 'in');
  // The proof that git no longer needs the link: take it away, look, and put it back.
  fs.rmdirSync(p.from);
  try {
    assert.strictEqual(must(git(pack, 'config', 'core.hooksPath')), `${slash(pack)}/.githooks`);
    assert.strictEqual(must(git(inner, 'config', 'core.hooksPath')), `${slash(pack)}/.githooks`, "a worktree's own setting");
    const trees = must(git(pack, 'worktree', 'list', '--porcelain')).split('\n\n').filter((t) => !/tasks\/gone$/m.test(t));
    assert.strictEqual(trees.length, 3);
    assert.ok(trees.every((t) => !t.includes('prunable') && !t.includes('Roaming')), trees.join('\n'));
    assert.strictEqual(must(git(p.side, 'rev-parse', '--abbrev-ref', 'HEAD')), 'side');
    assert.strictEqual(must(git(inner, 'status', '--porcelain')), '?? unsaved.txt');
  } finally {
    fs.symlinkSync(p.to, p.from, 'junction');
  }
}

function checkUndone(p, before) {
  assert.ok(!isLink(p.from) && fs.statSync(p.from).isDirectory() && !fs.existsSync(p.old));
  assert.strictEqual(listing(p.from), before, 'the old folder is as it was');
  assert.ok(!fs.existsSync(p.record), 'the record is set aside');
  assert.ok(slash(must(git(p.side, 'rev-parse', '--git-common-dir'))).startsWith(slash(p.pack)), 'the worktree outside belongs to the old place again');
  assert.strictEqual(must(git(p.inner, 'rev-parse', '--abbrev-ref', 'HEAD')), 'in');
  assert.strictEqual(must(git(p.inner, 'config', 'core.hooksPath')), `${slash(p.pack)}/.githooks`);
}

/** A program that keeps something open; ready once it has said so. */
function hold(args, options) {
  const child = spawn(...args, { windowsHide: true, stdio: ['ignore', 'pipe', 'ignore'], ...options });
  const stop = () => new Promise((r) => { child.on('exit', r); child.kill(); });
  return new Promise((resolve) => { child.stdout.once('data', () => resolve({ pid: child.pid, stop })); });
}
const sleeper = (options, ...more) => hold([process.execPath, ['-e', "console.log('ready'); setTimeout(() => {}, 170000)", ...more]], options);

const words = process.argv[2] || '';
let passed = 0;
async function test(name, fn) {
  try { await fn(); passed++; } catch (err) { console.error(`FAILED: ${name}\n${err.stack}`); process.exitCode = 1; }
}
const userVariable = () => spawnSync('reg', ['query', 'HKCU\\Environment', '/v', NAME], { encoding: 'utf8', windowsHide: true });
const jobs = [];
const job = (name, fn) => { if (name.includes(words)) jobs.push([name, fn]); };

// ---------- parts ----------

job('options', () => {
  assert.throws(() => parseArgs([]), /--to/);
  assert.throws(() => parseArgs(['--to', 'relative']), /full path/);
  assert.throws(() => parseArgs(['--to', 'D:\\x', '--go', '--undo']), /not both/);
  assert.throws(() => parseArgs(['--to', 'D:\\x', '--purge']), /goes with --go/);
  assert.strictEqual(parseArgs(['--to', 'D:\\x']).go, false, 'a dry run unless asked');
});

job('which folders are meant, before and after the variable is set', () => {
  const at = (o, e) => { const f = folders({ from: null, ...o }, e); return [f.from, f.to, f.prisms]; };
  const usual = 'C:\\R\\PrismLauncher';
  assert.deepStrictEqual(at({ to: 'D:\\P' }, { APPDATA: 'C:\\R' }), [usual, 'D:\\P', true]);
  assert.deepStrictEqual(at({ to: 'D:\\P' }, { APPDATA: 'C:\\R', PRISMLAUNCHER_DATA_DIR: 'D:/P' }), [usual, 'D:\\P', true], 'a second start finds the old place');
  assert.deepStrictEqual(at({ to: 'E:\\P' }, { APPDATA: 'C:\\R', PRISMLAUNCHER_DATA_DIR: 'D:\\P' }), ['D:\\P', 'E:\\P', true], 'a later move away from the new place counts as Prism\'s too');
  assert.deepStrictEqual(at({ from: 'C:\\other', to: 'D:\\P' }, { APPDATA: 'C:\\R' }), ['C:\\other', 'D:\\P', false]);
  assert.throws(() => at({ to: 'C:\\R\\PrismLauncher\\x' }, { APPDATA: 'C:\\R' }), /lies in the other/);
});

job("robocopy's table is read by its shape, and its exit codes", () => {
  const t = table('  Verzeichnisse :        12         3         9         0         0         0\r\n    Dateien :  5  4  1  0  0  0\r\n  Bytes :  999  900  99  0  0  7\r\n   Zeiten :   0:00:00   0:00:00\r\n');
  assert.deepStrictEqual([t.dirs.total, t.files.copied, t.bytes.total, t.bytes.extras], [12, 4, 999, 7]);
  assert.throws(() => table('something else'), /could not be read/);
  assert.deepStrictEqual([0, 1, 3, 7, 8, 9, 16, null].map(roboFailed), [false, false, false, false, true, true, true, true]);
  assert.deepStrictEqual([fits(111, 100), fits(109, 100), fits(0, 0)], [true, false, true], 'a tenth to spare');
});

job('what must be closed first', () => {
  const from = 'C:\\Data\\PrismLauncher';
  const list = [
    { pid: 1, parent: 0, name: 'claude.exe', text: 'C:\\x\\claude.exe' },
    { pid: 2, parent: 1, name: 'powershell.exe', text: 'powershell C:/Data/PrismLauncher/instances/x/tools/move-prism.js' },
    { pid: 3, parent: 2, name: 'node.exe', text: 'node C:\\Data\\PrismLauncher\\tools\\move-prism.js' },
    { pid: 4, parent: 0, name: 'node.exe', text: 'node c:/data/prismlauncher/instances/x/serve.js' },
    { pid: 5, parent: 0, name: 'javaw.exe', text: 'C:\\jdk\\javaw.exe -jar other.jar' },
    { pid: 6, parent: 0, name: 'notepad.exe', text: 'notepad.exe D:\\note.txt' },
  ];
  assert.deepStrictEqual(blockers(list, from, true, 3).map((p) => p.pid), [1, 4, 5], "Claude counts even above the script, the script's own shell does not");
  assert.deepStrictEqual(blockers(list, from, false, 3).map((p) => p.pid), [4], 'another folder: only what names it');
});

job('the comparison sees each kind of difference', async () => {
  const at = (n) => path.join(TMP, 'compare', n);
  const make = (n) => { fs.mkdirSync(path.join(at(n), 'd'), { recursive: true }); for (const f of ['a', 'b', 'd/c']) { fs.writeFileSync(path.join(at(n), f), 'text'); fs.utimesSync(path.join(at(n), f), 1e9, 1e9); } return at(n); };
  const from = make('from');
  const same = make('same');
  assert.deepStrictEqual(compare(from, same).problems, [], 'the control: no difference');
  assert.deepStrictEqual(await compareContent(from, same), [], 'the control for the content');
  const keepTime = (f) => fs.utimesSync(f, 1e9, 1e9);
  const plant = {
    size: (d) => { fs.writeFileSync(path.join(d, 'a'), 'longer text'); keepTime(path.join(d, 'a')); },
    time: (d) => fs.utimesSync(path.join(d, 'a'), 1e9, 1e9 + 60),
    missing: (d) => fs.unlinkSync(path.join(d, 'd', 'c')),
    extra: (d) => fs.writeFileSync(path.join(d, 'more'), 'x'),
    swapped: (d) => fs.renameSync(path.join(d, 'b'), path.join(d, 'other')),
    folder: (d) => fs.mkdirSync(path.join(d, 'empty')),
    attribute: (d) => fs.chmodSync(path.join(d, 'a'), 0o444),
  };
  for (const [n, change] of Object.entries(plant)) {
    const d = make(n);
    change(d);
    assert.ok(compare(from, d).problems.length, `${n} was not seen`);
  }
  const zeros = make('zeros');
  fs.writeFileSync(path.join(zeros, 'd', 'c'), Buffer.alloc(4));
  keepTime(path.join(zeros, 'd', 'c'));
  assert.deepStrictEqual(compare(from, zeros).problems, [], 'sizes and times can not show it');
  assert.deepStrictEqual(await compareContent(from, zeros), [{ rel: path.join('d', 'c') }]);
  // Past the first block of a big file, and a file that is longer on one side.
  const big = Buffer.alloc(3 * 2 ** 20 + 5, 7);
  for (const d of [from, same]) fs.writeFileSync(path.join(d, 'big'), big);
  assert.deepStrictEqual(await compareContent(from, same), []);
  big[big.length - 1] = 8;
  fs.writeFileSync(path.join(same, 'big'), big);
  assert.deepStrictEqual(await compareContent(from, same), [{ rel: 'big' }]);
  fs.writeFileSync(path.join(same, 'big'), Buffer.alloc(3 * 2 ** 20 + 6, 7));
  assert.deepStrictEqual(await compareContent(from, same), [{ rel: 'big' }]);
  assert.deepStrictEqual((await compareContent(from, make('empty-one') + '-nowhere')).map((f) => f.unread), ['ENOENT', 'ENOENT', 'ENOENT', 'ENOENT']);
});

job('only a fresh or an unfinished copy leads to copying', () => {
  const base = path.join(TMP, 'standing');
  let n = 0;
  // at: what lies at the old place; old and to: whether they are there; phase: the record
  const ask = ({ at, old, to, phase: ph }) => {
    const from = path.join(base, String(n++), 'P');
    const c = { from, to: `${from}-new`, old: `${from}.old`, record: `${from}.move.json` };
    fs.mkdirSync(path.dirname(from), { recursive: true });
    if (to) fs.mkdirSync(c.to);
    if (old) fs.mkdirSync(c.old);
    if (at === 'folder') fs.mkdirSync(from);
    if (at === 'link') fs.symlinkSync(c.to, from, 'junction');
    try { return standing(c, ph ? { from, to: c.to, phase: ph } : null); } catch (e) { return `refused: ${e.message}`; }
  };
  const copying = [];
  for (const at of ['folder', 'link', '']) for (const old of [true, false]) for (const to of [true, false]) for (const ph of [null, 'copying', 'renaming', 'renamed', 'linked', 'done', 'undoing']) {
    if (at === 'link' && !to) continue;
    const answer = ask({ at, old, to, phase: ph });
    if (answer === 'fresh' || answer === 'copying') copying.push(`${at} old=${old} to=${to} ${ph}: ${answer}`);
  }
  assert.deepStrictEqual(copying, [
    'folder old=false to=true copying: copying',
    'folder old=false to=true renaming: copying',
    'folder old=false to=false null: fresh',
    'folder old=false to=false copying: copying',
    'folder old=false to=false renaming: copying',
  ]);
  assert.strictEqual(ask({ at: '', old: true, to: true, phase: 'renaming' }), 'renaming', 'still to be checked');
  assert.strictEqual(ask({ at: '', old: true, to: true, phase: 'renamed' }), 'renamed');
  assert.strictEqual(ask({ at: 'link', old: true, to: true, phase: 'renamed' }), 'linked');
  assert.match(ask({ at: 'folder', old: true, to: true, phase: 'done' }), /real folder again/);
});

job('JavaPath changes only at the border of a folder, and a file that can not be written is told', () => {
  const from = path.join(TMP, 'settings', 'Prism');
  const to = path.join(TMP, 'settings', 'New');
  const file = (n) => path.join(to, 'instances', n, 'instance.cfg');
  put(file('mine'), `JavaPath=${slash(from)}/java/x.exe\n`);
  put(file('neighbour'), `JavaPath=${slash(from)}Other/java/x.exe\n`);
  put(file('locked'), `JavaPath=${slash(from)}/java/x.exe\n`);
  fs.chmodSync(file('locked'), 0o444);
  const problems = settings(from, to, () => {});
  assert.strictEqual(fs.readFileSync(file('mine'), 'utf8'), `JavaPath=${slash(to)}/java/x.exe\n`);
  assert.strictEqual(fs.readFileSync(file('neighbour'), 'utf8'), `JavaPath=${slash(from)}Other/java/x.exe\n`);
  assert.strictEqual(problems.length, 1);
  assert.match(problems[0], /locked.*could not be changed/);
});

// ---------- the whole way ----------

job('dry run, move, second start, undo, and no move over newer work', async () => {
  const p = build('whole');
  p.variable = NAME;
  const before = listing(p.from);
  const dry = await ok(p);
  assert.match(dry, /Dry run: nothing is changed/);
  assert.match(dry, /Pack: a repository with 3 worktrees, 2 of them inside/);
  assert.strictEqual(listing(p.from), before);
  assert.deepStrictEqual([p.to, p.record, p.log].map((f) => fs.existsSync(f)), [false, false, false], 'a dry run writes nothing');
  assert.strictEqual(userVariable().status, 1);

  const out = await ok(p, '--go');
  assert.match(out, /"notes" still names the old folder/);
  assert.match(out, /Pack: 2 worktrees repaired, 1 whose folder was already gone/);
  checkMoved(p);
  assert.ok(userVariable().stdout.includes(p.to), 'the variable is set');

  assert.ok(!/Copying/.test(await ok(p, '--go')), 'nothing is copied twice');
  checkMoved(p);

  put(path.join(p.to, 'newer.txt'), 'made after the move');
  await ok(p, '--undo');
  checkUndone(p, before);
  assert.ok(fs.existsSync(path.join(p.to, 'newer.txt')), 'the new one stays');
  assert.strictEqual(userVariable().status, 1, 'the variable is gone');
  await refused(p, /no unfinished copy is on record/, '--go');
  await refused(p, /no move is on record/, '--undo');
});

job('the new folder is private though its parent is open to everyone', async () => {
  const p = build('private');
  spawnSync('icacls', [path.dirname(p.to), '/grant', '*S-1-5-32-545:(OI)(CI)RX', '*S-1-5-11:(OI)(CI)M'], { windowsHide: true });
  assert.match(who(path.dirname(p.to)), /S-1-5-32-545 /, 'the control: a new folder there would be open');
  await ok(p, '--go');
  assert.strictEqual(who(p.to), who(p.old));
  for (const f of [p.to, path.join(p.to, 'accounts.json')]) assert.ok(!/S-1-5-(11|32-545) /.test(who(f)), who(f));
});

for (const step of STEPS.slice(0, -1)) {
  job(`stopped after "${step}", it goes on from there`, async () => {
    const p = build(`stop-${step}`);
    const first = await refused(p, new RegExp(`stopped after "${step}"[^]*To go on: node .* --go`), '--go', '--stop-after', step);
    assert.ok(first.includes(p.log), 'says where the log is');
    assert.match(fs.readFileSync(p.log, 'utf8'), /STOPPED: stopped after/);
    assert.strictEqual(fs.existsSync(p.old), STEPS.indexOf(step) >= STEPS.indexOf('renaming'));
    await ok(p, '--go');
    checkMoved(p);
  });
}

for (const step of UNDO_STEPS) {
  job(`an undo stopped after "${step}" copies nothing over newer work, and goes on`, async () => {
    const p = build(step);
    const before = listing(p.from);
    await ok(p, '--go');
    put(path.join(p.to, 'accounts.json'), 'A WEEK OF NEW WORK');
    await refused(p, /stopped after/, '--undo', '--stop-after', step);
    await refused(p, /start this with --undo again/, '--go');
    assert.strictEqual(fs.readFileSync(path.join(p.to, 'accounts.json'), 'utf8'), 'A WEEK OF NEW WORK');
    await ok(p, '--undo');
    checkUndone(p, before);
    await refused(p, /no unfinished copy is on record/, '--go');
    assert.strictEqual(fs.readFileSync(path.join(p.to, 'accounts.json'), 'utf8'), 'A WEEK OF NEW WORK');
  });
}

job('undo before the link was made', async () => {
  const p = build('undo-early');
  const before = listing(p.from);
  await refused(p, /stopped after/, '--go', '--stop-after', 'copy');
  await refused(p, /unfinished copy, which you can remove/, '--undo');
  await refused(p, /stopped after/, '--go', '--stop-after', 'worktrees');
  await ok(p, '--undo');
  checkUndone(p, before);
});

job('a new folder at the old place weeks later is never copied over the new one', async () => {
  const p = build('weeks-later');
  await ok(p, '--go');
  put(path.join(p.to, 'accounts.json'), 'newer');
  fs.rmdirSync(p.from);
  for (const oldIsGone of [false, true]) {
    if (oldIsGone) fs.rmSync(p.old, { recursive: true });
    put(path.join(p.from, 'accounts.json'), 'made anew');
    put(path.join(p.from, 'prismlauncher.cfg'), 'made anew');
    fs.mkdirSync(path.join(p.from, 'instances'), { recursive: true });
    await refused(p, /real folder again[^]*Give that folder another name/, '--go');
    assert.strictEqual(fs.readFileSync(path.join(p.to, 'accounts.json'), 'utf8'), 'newer');
    fs.renameSync(p.from, `${p.from}-anew-${oldIsGone}`);
    await ok(p, '--go');
    assert.ok(isLink(p.from), 'the advice brings the link back');
    if (!oldIsGone) fs.rmdirSync(p.from);
  }
  await refused(p, /is gone, so there is nothing to put back/, '--undo');
});

job('what is saved between the comparison and the rename: the folder gets its name back in the same run', () => {
  const c = { from: path.join(TMP, 'look', 'P'), to: path.join(TMP, 'look', 'new'), old: path.join(TMP, 'look', 'P.old') };
  const phases = [];
  for (const d of [c.old, c.to]) { put(path.join(d, 'a'), 'x'); fs.utimesSync(path.join(d, 'a'), 1e9, 1e9); }
  lookAgain(c, true, (ph) => phases.push(ph)); // the control: no difference, nothing done
  put(path.join(c.old, 'saved-late.txt'), 'x');
  assert.throws(() => lookAgain(c, true, (ph) => phases.push(ph)), /something was written to .* while it was compared[^]*saved-late/);
  assert.ok(fs.existsSync(path.join(c.from, 'saved-late.txt')) && !fs.existsSync(c.old));
  assert.deepStrictEqual(phases, ['copying']);
});

job('after a crash at the rename, work in the new folder is not copied over', async () => {
  const p = build('crash');
  await refused(p, /stopped after/, '--go', '--stop-after', 'renaming');
  const before = fs.readFileSync(path.join(p.to, 'accounts.json'), 'utf8');
  put(path.join(p.to, 'accounts.json'), 'NEW WORK');
  for (let i = 0; i < 2; i++) await refused(p, /differ, and nothing is changed[^]*look at both sides first[^]*accounts\.json/, '--go');
  assert.strictEqual(fs.readFileSync(path.join(p.to, 'accounts.json'), 'utf8'), 'NEW WORK');
  assert.strictEqual(fs.readFileSync(path.join(p.old, 'accounts.json'), 'utf8'), before);
});

job('after a crash at the rename, what was saved in the old folder comes along as the message says', async () => {
  const p = build('late');
  await refused(p, /stopped after/, '--go', '--stop-after', 'renaming');
  put(path.join(p.old, 'saved-late.txt'), 'x');
  await refused(p, /give .*PrismLauncher\.old its name PrismLauncher back[^]*saved-late/, '--go');
  fs.renameSync(p.old, p.from);
  await ok(p, '--go');
  checkMoved(p);
  assert.ok(fs.existsSync(path.join(p.to, 'saved-late.txt')));
});

job('a wrong copy with the right size and time is found and copied again', async () => {
  const p = build('content');
  const [from, to] = [p.from, p.to].map((d) => path.join(d, 'java', 'jdk', 'bin', 'javaw.exe'));
  fs.utimesSync(from, 1e9, 1e9); // a time that can be set again exactly
  await refused(p, /stopped after/, '--go', '--stop-after', 'copy');
  fs.writeFileSync(to, Buffer.alloc(fs.statSync(from).size));
  fs.utimesSync(to, 1e9, 1e9);
  await refused(p, /1 files differ in their content[^]*javaw\.exe/, '--go');
  assert.ok(fs.existsSync(p.pack) && !fs.existsSync(p.old));
  await ok(p, '--go');
  checkMoved(p);
});

job('a file deleted after an unfinished copy is told, and leaves the copy only when asked', async () => {
  const p = build('purge');
  await refused(p, /stopped after/, '--go', '--stop-after', 'copy');
  fs.unlinkSync(path.join(p.from, 'icons', 'Gl\u00fchw\u00fcrmchen \u2744.png'));
  fs.rmSync(path.join(p.from, 'assets'), { recursive: true });
  await refused(p, /2 files in 2 places went[^]*assets. \(1 files\)[^]*--purge/, '--go');
  assert.match(await ok(p), /IN THE WAY: 2 files in 2 places/);
  assert.strictEqual(fs.readdirSync(path.join(p.to, 'icons')).length, 1, 'not taken out unasked');
  assert.match(await ok(p, '--go', '--purge'), /Taking 2 files in 2 places out/);
  assert.deepStrictEqual(extras(p.old, p.to), []);
  assert.ok(isLink(p.from) && listing(p.old) === listing(p.to));
});

job('a folder that a program stands in is not renamed, and the next start finishes', async () => {
  const p = build('held');
  const before = listing(p.from);
  const icons = (d) => path.join(d, 'icons');
  let holder = await sleeper({ cwd: icons(p.from) }); // its command line does not name the folder
  await refused(p, /can't be renamed .*Nothing is changed.*Windows Explorer/, '--go');
  assert.ok(fs.statSync(p.pack).isDirectory() && !fs.existsSync(p.old));
  await holder.stop();
  await ok(p, '--go');
  checkMoved(p);
  holder = await sleeper({ cwd: icons(p.old) });
  await refused(p, /The link is back/, '--undo');
  checkMoved(p);
  await holder.stop();
  await ok(p, '--undo');
  checkUndone(p, before);
});

job('a file that a program has locked stops the copy, and the next start finishes', async () => {
  const p = build('locked');
  const code = "$f = [IO.File]::Open($env:LOCKED, 'Open', 'ReadWrite', 'None'); 'ready'; Start-Sleep 170";
  const holder = await hold(['powershell.exe', ['-NoProfile', '-Command', code]], { env: { ...env, LOCKED: path.join(p.from, 'accounts.json') } });
  await refused(p, /robocopy could not copy everything/, '--go');
  assert.ok(!fs.existsSync(p.old));
  await holder.stop();
  await ok(p, '--go');
  checkMoved(p);
});

job('a program that names the folder, or a window in it, stops it before anything is written', async () => {
  const p = build('named');
  const user = await sleeper({}, slash(p.from));
  await refused(p, new RegExp(`close these first[^]*node\\.exe: 1 \\(${user.pid}\\)[^]*${user.pid}: .*setTimeout`), '--go');
  await user.stop();
  await refused({ ...p, cwd: p.pack }, /this window stands in/, '--go');
  assert.deepStrictEqual([p.to, p.record, p.log].map((f) => fs.existsSync(f)), [false, false, false]);
});

job('a program started while it copies is seen before the rename', async () => {
  const p = build('started-late');
  const moving = refused(p, /nothing was renamed; close these first/, '--go');
  while (!fs.existsSync(p.log)) await new Promise((r) => { setTimeout(r, 10); }); // the first look is over once the log begins
  const user = await sleeper({}, slash(p.from));
  await moving;
  assert.ok(fs.statSync(p.pack).isDirectory() && !fs.existsSync(p.old));
  await user.stop();
  await ok(p, '--go');
  checkMoved(p);
});

job('a clone where a worktree used to be stops neither the move nor the undo', async () => {
  const p = build('clone');
  const before = listing(p.from);
  for (const [tree, name] of [[path.join(p.home, 'was-outside'), 'x'], [path.join(p.pack, '.tasks', 'was-inside'), 'y']]) {
    must(git(p.pack, 'worktree', 'add', '-q', '-b', name, tree));
    fs.rmSync(tree, { recursive: true });
    must(git(p.home, 'init', '-q', tree));
  }
  const full = listing(p.from);
  assert.notStrictEqual(full, before);
  assert.match(await ok(p, '--go'), /2 worktrees repaired, 3 whose folder was already gone/);
  await ok(p, '--undo');
  checkUndone(p, full);
});

job('a git setting that could not be changed is told on every start', async () => {
  const p = build('setting');
  const lock = path.join(p.pack, '.git', 'worktrees', 'in', 'config.worktree.lock');
  put(lock, '');
  for (let i = 0; i < 2; i++) await refused(p, /LOOK AT .*config\.worktree: core\.hookspath still says[^]*Moved, but 1 things/, '--go');
  fs.unlinkSync(path.join(p.to, path.relative(p.from, lock)));
  must(git(path.join(p.to, path.relative(p.from, p.inner)), 'config', '--worktree', 'core.hooksPath', `${slash(p.to)}/instances/Pack/.githooks`));
  await ok(p, '--go');
});

job('an emptied record and a link that leads elsewhere stop the undo', async () => {
  const p = build('odd');
  await ok(p, '--go');
  const record = fs.readFileSync(p.record);
  fs.writeFileSync(p.record, '');
  for (const way of ['--go', '--undo']) await refused(p, /can't be read[^]*moving-prism\.md/, way);
  fs.writeFileSync(p.record, record);
  fs.rmdirSync(p.from);
  fs.symlinkSync(p.side, p.from, 'junction');
  await refused(p, /is a link to .*side.*did not make it/, '--undo');
  assert.ok(isLink(p.from));
});

job('a link inside stops it', async () => {
  const p = build('link');
  fs.symlinkSync(p.side, path.join(p.from, 'icons', 'elsewhere'), 'junction');
  await refused(p, /1 links inside/, '--go');
  assert.ok(!fs.existsSync(p.to));
});

job('started from inside the folder, it can still be gone on with after a stop', async () => {
  const p = build('from-inside');
  for (const f of ['move-prism.js', 'prism-data.js']) { put(path.join(p.pack, 'tools', f), ''); fs.copyFileSync(path.join(__dirname, f), path.join(p.pack, 'tools', f)); }
  p.script = path.join(p.pack, 'tools', 'move-prism.js');
  const out = await refused(p, /stopped after "rename"/, '--go', '--stop-after', 'rename');
  assert.ok(!fs.existsSync(p.script), 'the way it was started leads nowhere now');
  p.script = /To go on: node "([^"]+)"/.exec(out)[1];
  await ok(p, '--go');
  checkMoved(p);
});

job('more worktrees than go into one call of git', async () => {
  const p = build('many');
  const trees = Array.from({ length: 45 }, (_, i) => path.join(p.pack, '.tasks', `t${i}`));
  for (const t of trees) must(git(p.pack, 'worktree', 'add', '-q', '--no-checkout', '--detach', t));
  assert.match(await ok(p, '--go'), /47 worktrees repaired/);
  fs.rmdirSync(p.from);
  for (const t of trees) must(git(path.join(p.to, path.relative(p.from, t)), 'rev-parse', 'HEAD'));
});

job('a worktree that git could not repair is told on every start, and in the way back too', async () => {
  const p = build('stubborn');
  const pointer = path.join(p.side, '.git');
  fs.chmodSync(pointer, 0o444);
  await refused(p, /Moved, but 1 things need a look/, '--go');
  assert.ok(isLink(p.from), 'the old path works all the same');
  await refused(p, /LOOK AT .*side.*should say "gitdir: .*other drive[^]*Moved, but 1 things/, '--go');
  fs.chmodSync(pointer, 0o666);
  const fd = fs.openSync(pointer, 'r+'); // git hides the file, and Windows refuses to make a hidden one anew
  fs.ftruncateSync(fd);
  fs.writeSync(fd, `gitdir: ${slash(p.to)}/instances/Pack/.git/worktrees/side\n`); // what the message says
  fs.closeSync(fd);
  await ok(p, '--go');
  assert.deepStrictEqual(strays(p.to, p.from), []);
  fs.chmodSync(pointer, 0o444);
  await refused(p, /LOOK AT .*side.*should say "gitdir: .*Roaming/, '--undo');
  fs.chmodSync(pointer, 0o666);
});

(async () => {
  const start = Date.now();
  try {
    // Several at a time: each start of the script waits mostly for PowerShell.
    const queue = jobs.slice();
    await Promise.all(Array.from({ length: 6 }, async () => { while (queue.length) { const [name, fn] = queue.shift(); await test(name, fn); } }));
  } finally {
    if (userVariable().status === 0) spawnSync('reg', ['delete', 'HKCU\\Environment', '/v', NAME, '/f'], { windowsHide: true });
    fs.rmSync(TMP, { recursive: true, force: true, maxRetries: 5, retryDelay: 200 });
  }
  if (!jobs.length) { console.error(`no test has "${words}" in its name`); process.exitCode = 1; }
  if (!process.exitCode) console.log(`test-move-prism: ${passed} passed in ${Math.round((Date.now() - start) / 1000)} s`);
})();
