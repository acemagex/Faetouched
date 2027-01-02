// Tests for tools/whole-run.js and the gas control's turn in the queue (prototypes/gases/tests/control-par.js).
// The control is a copy in a temp folder with a stand-in for sim-test5.js, and the queue is in a temp folder too, with a
// made-up process list: the machine's real slots and processes are never looked at.
//   node tools/test-whole-run.js
'use strict';
const assert = require('assert');
const fs = require('fs');
const { tempOutside } = require('./temp.js');
const path = require('path');
const { spawn } = require('child_process');
const slots = require('./headless-slots.js');

delete process.env[slots.WHOLE_ENV]; // these tests may themselves run inside a whole turn
delete process.env[slots.BUILD_ENV];
for (const k of ['ONLY', 'LAST', 'WORKERS', 'CONTROL_REQUESTER']) delete process.env[k];

const ROOT = path.resolve(__dirname, '..');
const GASES = path.join(ROOT, 'prototypes', 'gases', 'tests');
const SCRIPTS = path.join(ROOT, 'prototypes', 'gases', 'engine');
const pause = (ms) => new Promise((r) => setTimeout(r, ms));
async function until(what, fn, ms = 40000) {
  for (const end = Date.now() + ms; Date.now() < end; await pause(50)) if (fn()) return;
  throw new Error(`never happened: ${what}`);
}
const alive = (pid) => { try { process.kill(pid, 0); return true; } catch (e) { return false; } };

const base = tempOutside('whole-run-'); // holds the scratch folders of the real command
fs.symlinkSync(__dirname, path.join(base, 'tools'), 'junction');
const tests = path.join(base, 'prototypes', 'gases', 'tests');
fs.mkdirSync(tests, { recursive: true });
for (const f of fs.readdirSync(GASES).filter((x) => x.endsWith('.js'))) fs.copyFileSync(path.join(GASES, f), path.join(tests, f));
// The stand-in: notes its pid, its parent and how many slots are taken as it starts; HANG=1 keeps it running.
fs.writeFileSync(path.join(tests, 'sim-test5.js'), `
const fs = require('fs'); const dir = process.env.RUN_TEST_SLOTS;
const n = fs.readdirSync(dir).filter((f) => /(lock|build)[.]json$/.test(f)).length;
fs.appendFileSync(process.env.RUN_TEST_LOG, process.pid + ' ' + process.ppid + ' ' + n + String.fromCharCode(10));
if (process.env.HANG) setTimeout(() => {}, 60000); else process.exit(1);
`);
// Stands in for the process list: every live pid named in a lock or ticket is this tool; GAME=1 adds a game client,
// under a pid that always lives.
const FAKE = path.join(base, 'fake.js');
fs.writeFileSync(FAKE, `
const cp = require('child_process'); const fs = require('fs'); const path = require('path');
const real = cp.spawnSync; const dir = process.env.RUN_TEST_SLOTS;
cp.spawnSync = (cmd, args, o) => {
  if (cmd === 'tasklist') return { status: 0, stdout: '', stderr: '' };
  if (cmd !== 'powershell' && cmd !== 'ps') return real(cmd, args, o);
  const pids = new Set([process.pid]);
  for (const d of [dir, path.join(dir, 'queue')]) for (const f of fs.readdirSync(d).filter((x) => x.endsWith('.json'))) {
    try { pids.add(JSON.parse(fs.readFileSync(path.join(d, f), 'utf8')).toolPid); } catch (e) {}
  }
  const list = [...pids].filter((p) => { try { process.kill(p, 0); return true; } catch (e) { return false; } }).map((p) => [p, 'node.exe', 'node headless-test.js']);
  if (process.env.GAME) list.push([process.platform === 'win32' ? 4 : 1, 'javaw.exe', 'javaw -Xmx8G net.minecraft.client.main.Main --assetIndex 17']);
  const stdout = cmd === 'ps' ? list.map((p) => p[0] + ' 1 1000 ' + p[2]).join(String.fromCharCode(10)) : JSON.stringify(list.map((p) => ({ ProcessId: p[0], ParentProcessId: 1, Name: p[1], CommandLine: p[2], WorkingSetSize: 0 })));
  return { status: 0, stdout, stderr: '' };
};
`);

let count = 0;
function setUp() {
  const scratch = path.join(base, `scratch-${++count}`);
  fs.mkdirSync(path.join(scratch, 'slots', 'queue'), { recursive: true });
  fs.writeFileSync(path.join(scratch, '.faetouched-headless'), 'test\n');
  const log = path.join(scratch, 'log.txt');
  fs.writeFileSync(log, '');
  return {
    scratch, log,
    runs: () => fs.readFileSync(log, 'utf8').split('\n').filter(Boolean).map((l) => l.split(' ').map(Number)),
    taken: () => fs.readdirSync(path.join(scratch, 'slots')).filter((f) => /(lock|build)\.json$/.test(f)).length,
    waiting: () => fs.readdirSync(path.join(scratch, 'slots', 'queue')).length,
  };
}
function start(e, script, args, env = {}) {
  const c = spawn(process.execPath, [script, ...args], { stdio: ['ignore', 'pipe', 'pipe'],
    env: { ...process.env, NODE_OPTIONS: `--require "${FAKE.split(path.sep).join('/')}"`, RUN_TEST_SLOTS: path.join(e.scratch, 'slots'), RUN_TEST_LOG: e.log, ...env } });
  c.text = '';
  c.stdout.on('data', (d) => (c.text += d));
  c.stderr.on('data', (d) => (c.text += d));
  c.done = new Promise((r) => c.on('close', r));
  return c;
}
const control = (e, env, ...args) => start(e, path.join(tests, 'control-par.js'), [path.join(SCRIPTS, 'server_scripts', 'faetouched_gases.js'),
  path.join(SCRIPTS, 'startup_scripts', 'faetouched_gases.js'), '--scratch', e.scratch, ...args], { WORKERS: '4', ...env });

let passed = 0;
async function test(name, fn) {
  try { await fn(); passed++; } catch (e) { process.exitCode = 1; console.error(`FAIL ${name}\n  ${e.stack}`); }
}

(async () => {
  await test('over 40 mutants: every slot is taken before the first and free after the last, and the exit code is the control\'s', async () => {
    const e = setUp();
    const c = control(e, { LAST: '41' });
    assert.strictEqual(await c.done, 1, c.text);
    assert.match(c.text, /WHOLE COMPUTER HELD[^]*control: 41 mutants on 4 workers[^]*CONTROL: 41 mutant\(s\) not caught/);
    assert.ok(e.runs().length > 0);
    assert.deepStrictEqual([...new Set(e.runs().map((r) => r[2]))], [9], 'all nine slots were held at each start');
    assert.deepStrictEqual([e.taken(), e.waiting()], [0, 0]);
  });

  await test('40 mutants or fewer run at once, outside the queue, even while the game runs', async () => {
    const e = setUp();
    const c = control(e, { LAST: '40', GAME: '1' });
    assert.strictEqual(await c.done, 1, c.text);
    assert.doesNotMatch(c.text, /WHOLE COMPUTER/);
    assert.ok(e.runs().length > 0 && e.runs().every((r) => r[2] === 0));
  });

  await test('while the game runs a full control never starts: exit 3, nothing ran, and no place in the queue is left', async () => {
    const e = setUp();
    const c = control(e, { LAST: '41', GAME: '1' }, '--wait', '0');
    assert.strictEqual(await c.done, 3, c.text);
    assert.match(c.text, /the author's game is open/);
    assert.match(c.text, /NOTHING RAN/);
    assert.deepStrictEqual([e.runs().length, e.taken(), e.waiting()], [0, 0, 0]);
  });

  for (const how of ['crashes', 'is stopped', 'loses the one who started it']) {
    await test(`a control that ${how} gives the computer back, with no verdict`, async () => {
      const e = setUp();
      const c = control(e, { LAST: '41', HANG: '1' });
      await until('mutants run', () => e.runs().length === 4);
      try {
        assert.strictEqual(e.taken(), 9);
        if (how === 'crashes') process.kill(e.runs()[0][1], 'SIGKILL');
        else if (how === 'is stopped') fs.writeFileSync(/create (.*\.stop)\)/.exec(c.text)[1], '');
        else c.kill('SIGKILL');
        if (how === 'loses the one who started it') {
          // On Windows the turn's holder dies with it and leaves lock files with dead owners: those are free to the next run.
          await until("the mutants' processes have ended", () => !e.runs().some((r) => alive(r[0]) || alive(r[1])));
          const next = control(e, { LAST: '41' }, '--wait', '1');
          assert.strictEqual(await next.done, 1, next.text);
          assert.strictEqual(e.taken(), 0);
          return;
        }
        assert.strictEqual(await c.done, 4, c.text);
        assert.match(c.text, /NO VERDICT/);
        assert.deepStrictEqual([e.taken(), e.waiting()], [0, 0]);
        if (how === 'is stopped') await until("the mutants' processes have ended", () => !e.runs().some((r) => alive(r[0])));
      } finally {
        for (const r of e.runs()) for (const pid of r.slice(0, 2)) if (alive(pid)) process.kill(pid, 'SIGKILL');
      }
    });
  }

  await test('a bad --wait and a run too long for one turn stop before the queue: exit 2', async () => {
    const e = setUp();
    assert.strictEqual(await control(e, { LAST: '41' }, '--wait', 'x').done, 2);
    const slow = control(e, { WORKERS: '1' });
    assert.strictEqual(await slow.done, 2, slow.text);
    assert.match(slow.text, /WORKERS/);
    assert.strictEqual(e.runs().length, 0);
  });

  await test('runInTurn: a pass is exit 0 only with its verdict line, however long the output', async () => {
    const e = setUp();
    const script = path.join(base, 'job.js');
    fs.writeFileSync(script, `
const w = require('./tools/whole-run.js');
if (process.env[w.STARTER_ENV]) { console.log('x'.repeat(3000000)); if (process.argv[2] === 'say') console.log('VERDICT: fine'); }
else w.runInTurn({ script: __filename, args: process.argv.slice(2), what: 'a job', minutes: 1, wait: 1, scratch: ${JSON.stringify(e.scratch)}, verdict: /^VERDICT: /m }).then((c) => { process.exitCode = c; });
`);
    const good = start(e, script, ['say']);
    assert.strictEqual(await good.done, 0, good.text.slice(-500));
    assert.ok(good.text.length > 3000000);
    assert.strictEqual(await start(e, script, ['quiet']).done, 4);
    assert.strictEqual(e.taken(), 0);
  });

  await test('runInTurn: a small client takes a turn of its own kind, with its memory and its folder', async () => {
    const e = setUp();
    const script = path.join(base, 'small.js');
    fs.writeFileSync(script, `
const w = require('./tools/whole-run.js');
if (process.env[w.STARTER_ENV]) console.log('VERDICT: with ' + process.env.FAETOUCHED_CLIENT_TURN + ' GB');
else w.runInTurn({ script: __filename, what: 'a small one', minutes: 1, wait: 1, scratch: ${JSON.stringify(e.scratch)}, client: { gb: 0.1, folder: __dirname }, verdict: /^VERDICT: /m }).then((c) => { process.exitCode = c; });
`);
    const c = start(e, script, []);
    assert.strictEqual(await c.done, 0, c.text);
    assert.match(c.text, /^CLIENT TURN HELD [^]*^VERDICT: with 0\.1 GB$[^]*^CLIENT TURN LET GO/m);
    assert.strictEqual(e.taken(), 0);
  });

  fs.unlinkSync(path.join(base, 'tools')); // the link, never what it leads to
  fs.rmSync(base, { recursive: true, force: true, maxRetries: 5 });
  console.log(`${passed} tests passed${process.exitCode ? ', some failed' : ''}`);
})();
