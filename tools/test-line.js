// Tests for the lean line (tools/line.js, line-wait.sh): the order, the one place that counts once, the runner's death,
// the exit codes. Made-up slots in a scratch folder of their own; no server, and the machine's real line is never touched.
//   node tools/test-line.js
'use strict';
const assert = require('assert');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { EventEmitter } = require('events');
const { spawn, spawnSync } = require('child_process');
const line = require('./line.js');
const s = require('./headless-slots.js');
const game = require('./game-pause.js');

for (const k of [s.WHOLE_ENV, s.SERIES_ENV, s.BUILD_ENV, s.LINE_ENV, game.BESIDE_ENV]) delete process.env[k];

let passed = 0;
const roots = [];
async function test(name, fn) {
  try {
    await fn();
    passed++;
    console.log(`ok - ${name}`);
  } catch (e) {
    process.exitCode = 1;
    console.error(`FAIL ${name}\n  ${e.stack}`);
  }
}
const newScratch = () => {
  const scratch = fs.mkdtempSync(path.join(os.tmpdir(), 'line-test-'));
  roots.push(scratch);
  fs.mkdirSync(path.join(scratch, 'slots', 'queue'), { recursive: true });
  fs.writeFileSync(path.join(scratch, '.faetouched-headless'), 'test\n');
  return scratch;
};
const START = Date.parse('2026-12-24T20:00:00Z');
const queue = (scratch) => fs.readdirSync(path.join(scratch, 'slots', 'queue')).filter((f) => f.endsWith('.json')).sort();
const wait = (ms) => new Promise((r) => setTimeout(r, ms));
async function until(what, fn, ms = 30000) {
  for (const end = Date.now() + ms; Date.now() < end; await wait(50)) if (fn()) return;
  throw new Error(`never: ${what}`);
}

// A runner whose clock and jobs the test moves by hand.
function world() {
  const scratch = newScratch();
  const w = { scratch, at: START, started: [], state: { running: new Map() }, dead: new Set() };
  w.deps = { runs: (job) => !w.dead.has(job.pid), now: () => w.at, alive: (pid) => Number.isInteger(pid) && !w.dead.has(pid),
    start: (_, job) => {
      assert.ok(w.job(job.id).started, 'written down before it starts, or a runner that dies here leaves it to be started twice');
      const child = Object.assign(new EventEmitter(), { pid: 900000 + w.started.length, id: job.id });
      w.started.push(child);
      return child;
    } };
  w.add = (given, command = ['node', 'x.js']) => {
    w.at += 1000;
    return line.add(scratch, command, { kind: 'build', ...given }, { now: () => w.at, env: {} }).id;
  };
  w.pass = (ms = 5000) => {
    w.at += ms;
    line.pass(scratch, w.state, w.deps);
    return w.started.map((c) => c.id);
  };
  w.job = (id) => line.jobs(scratch).find((j) => j.id === id);
  w.claim = (id) => fs.rmSync(path.join(scratch, 'slots', 'queue', queue(scratch).find((f) => f.includes(`-l${id}.`))));
  return w;
}

(async () => {
  await test('one job of a kind is started at a time, in the order they came, and other kinds do not wait for it', () => {
    const w = world();
    const [a, b, c] = [w.add(), w.add(), w.add({ kind: 'bare' })];
    assert.deepStrictEqual(w.pass(), [a, c]);
    assert.strictEqual(queue(w.scratch).length, 3, 'each has a ticket that others see');
    assert.deepStrictEqual(w.pass(), [a, c], 'a has not taken its place yet');
    w.claim(a);
    assert.deepStrictEqual(w.pass(), [a, c, b]);
    w.started[0].emit('exit', 1, null);
    assert.strictEqual(w.job(a).end.exit, 1);
    assert.strictEqual(w.job(b).end, null);
  });

  await test('an older ticket of an ordinary program goes first, a dead one\'s does not', () => {
    const w = world();
    const put = (at, pid) => fs.writeFileSync(path.join(w.scratch, 'slots', 'queue', `build-${String(at).padStart(15, '0')}-${pid}-abc.json`), JSON.stringify({ toolPid: pid, slots: 3, needGb: 4.5 }));
    put(START, 77);
    const a = w.add();
    put(w.at + 1, 78); // younger
    assert.deepStrictEqual(w.pass(), []);
    w.dead.add(77);
    assert.deepStrictEqual(w.pass(), [a]);
  });

  await test('the ticket is one that other copies count: the runner\'s pid and name, the need, the time it came', () => {
    const w = world();
    const a = w.add({ what: 'x' });
    w.add();
    w.pass();
    const list = s.queueEntries(w.scratch, 'build', [{ pid: process.pid, ppid: 1, name: 'node.exe', cmd: 'node C:/x/tools/line.js runner' }]);
    assert.strictEqual(list.length, 2);
    assert.deepStrictEqual([list[0].line, list[0].needGb, list[0].slots, list[0].what], [a, 4.5, 3, 'x']);
    assert.strictEqual(Number(list[0].file.split('-')[1]), START + 1000);
  });

  await test('a job gives up after its wait, which stands still while the author\'s game is open', () => {
    const w = world();
    fs.writeFileSync(path.join(w.scratch, 'slots', 'queue', `build-${String(START).padStart(15, '0')}-77-abc.json`), JSON.stringify({ toolPid: 77, slots: 3 }));
    const b = w.add({ wait: 10 });
    w.pass();
    fs.writeFileSync(path.join(w.scratch, 'slots', 'game.json'), JSON.stringify({ pid: 4242, since: w.at, checked: w.at, name: 'x' }));
    assert.ok(game.standing(w.scratch, { ...w.deps, claim: false }), 'the stand-in game is seen');
    w.pass(30 * 60000);
    assert.strictEqual(w.job(b).end, null, 'the game took that time');
    fs.rmSync(path.join(w.scratch, 'slots', 'game.json'));
    w.pass(5 * 60000);
    assert.strictEqual(w.job(b).end, null);
    w.pass(6 * 60000);
    assert.strictEqual(w.job(b).end.exit, s.GAVE_UP);
    assert.match(fs.readFileSync(line.file(w.scratch, b, 'log'), 'utf8'), /GAVE UP: never ran/);
    assert.deepStrictEqual(w.pass(), [], 'it never ran');
  });

  await test('a command that never asks for its slot stops holding a place; a cancelled job leaves the line', () => {
    const w = world();
    const [a, b, c] = [w.add(), w.add(), w.add()];
    w.pass();
    assert.deepStrictEqual(w.pass(line.UNCLAIMED_MS), [a]);
    line.cancel(w.scratch, b);
    w.pass();
    assert.deepStrictEqual(w.pass(), [a, c]);
    assert.strictEqual(w.job(b).end.exit, 130);
  });

  await test('a series that may not run now has no ticket, so that single runs do not wait behind it', () => {
    const w = world();
    for (const n of ['bare', 'bare-2']) fs.writeFileSync(path.join(w.scratch, 'slots', `${n}.lock.json`), JSON.stringify({ slot: n, series: n, toolPid: 55 }));
    const series = w.add({ kind: 'bare' });
    const f = line.file(w.scratch, series, 'json');
    fs.writeFileSync(f, JSON.stringify({ ...JSON.parse(fs.readFileSync(f, 'utf8')), series: true }));
    const single = w.add({ kind: 'bare' });
    assert.deepStrictEqual(w.pass(), [single]);
    w.claim(single);
    w.dead.add(55);
    assert.deepStrictEqual(w.pass(), [single, series]);
  });

  await test('a new runner goes on with the old one\'s line; what that had started is never counted as passed', () => {
    const w = world();
    const [a, b] = [w.add(), w.add()];
    w.pass();
    w.state = { running: new Map() };
    w.pass();
    assert.strictEqual(w.job(a).end, null, 'it still runs');
    w.dead.add(w.started[0].pid);
    w.pass();
    assert.strictEqual(w.job(a).end.exit, line.NOT_KNOWN);
    w.pass();
    assert.strictEqual(w.started.length, 2, 'a is not started twice');
    assert.strictEqual(w.started[1].id, b);
  });

  await test('what a command waits for, and what does not belong here', () => {
    const older = newScratch();
    fs.writeFileSync(path.join(older, 'headless-slots.js'), '// an older copy');
    const kind = (command, given) => line.wants(command.map((c) => (/^(headless-test|suite)\.js$/.test(c) ? path.join(__dirname, c) : c)), given);
    const whole = kind(['node', 'headless-test.js', 'whole', '--what', 'w', '--minutes', '5', '--', 'node', 'y.js']);
    assert.deepStrictEqual([whole.kind, whole.what], ['whole', 'w (up to 5 min)']);
    const series = kind(['node', 'headless-test.js', 'series', '--what', 'w', '--minutes', '5', '--', 'node', 'y.js']);
    assert.deepStrictEqual([series.kind, series.series, series.needGb], ['bare', true, 5.75]);
    assert.deepStrictEqual([kind(['node', 'headless-test.js', 'run']).kind, kind(['node', 'headless-test.js', 'run']).needGb], ['pack', 11.5]);
    assert.strictEqual(kind(['node', 'suite.js', 'check']).kind, 'build');
    for (const [command, given, why] of [[['node', 'z.js'], {}, /Say --kind/], [['node', 'headless-test.js', 'hold'], {}, /does not wait/], [['node', 'headless-test.js', 'run', '--no-wait'], {}, /no-wait/],
      [['node', 'headless-test.js', 'whole', '--first', '--what', 'w', '--minutes', '5'], {}, /--first/], [['node', 'suite.js'], { kind: 'pack' }, /waits for a build/], [['node', path.join(os.tmpdir(), 'suite.js')], {}, /before the lean line/], [['node', path.join(older, 'suite.js')], {}, /before the lean line/]]) assert.throws(() => kind(command, given), why);
    assert.throws(() => line.add(newScratch(), ['node', 'x.js'], { kind: 'build' }, { env: { [s.SERIES_ENV]: '1' } }), /runs in a slot/);
  });

  await test('the place counts once, for the first slot of its kind, and its ticket stands until the program\'s own does', async () => {
    const scratch = newScratch();
    const ticket = path.join(scratch, 'slots', 'queue', `build-${String(START).padStart(15, '0')}-1-lx.json`);
    fs.writeFileSync(ticket, JSON.stringify({ toolPid: 1, slots: 3 }));
    const env = { [s.LINE_ENV]: JSON.stringify({ kind: 'build', at: START, ticket, claim: path.join(scratch, 'slots', 'claim') }) };
    const listed = [{ pid: 1, ppid: 0, name: 'node.exe', cmd: 'node headless-test.js', cpu: 1 }, { pid: process.pid, ppid: 1, name: 'node.exe', cmd: 'node headless-test.js', cpu: 1 }];
    const take = (kind) => s.acquireSlot({ scratch, noWait: true }, { kind, command: kind, reserveGb: 1 }, { env, processes: () => listed, freemem: () => 30, totalmem: () => 32, log: () => {}, manyRuns: true });
    const bare = await take('bare');
    assert.ok(bare.ticketAt > START && fs.existsSync(ticket), 'another kind leaves it alone');
    bare.release();
    const build = await take('build');
    assert.strictEqual(build.ticketAt, START);
    assert.ok(!fs.existsSync(ticket));
    build.release();
    const again = await take('build');
    assert.ok(again.ticketAt > START, 'a second build queues as anyone does');
    again.release();
  });

  await test('for real: a runner, two jobs that take a build slot, their output and codes, and the light wait', async () => {
    const scratch = newScratch();
    const script = path.join(scratch, 'job.js');
    fs.writeFileSync(script, `const s = require(${JSON.stringify(path.join(__dirname, 'headless-slots.js'))});
const h = s.acquireSlotSync({ scratch: ${JSON.stringify(scratch)}, wait: 1 }, { kind: 'build', command: 'build', reserveGb: 1, tool: 'job.js' }, { freemem: () => 30, totalmem: () => 32, processes: () => s.listProcesses().filter((p) => !/java/i.test(p.name || '')), log: () => {} });
console.log('ran', process.argv[2], h.ticketAt, process.env.CLAUDE_X || 'clean');
h.release();
process.exit(Number(process.argv[2]));\n`);
    process.env.CLAUDE_X = 'a secret';
    const cli = (...a) => {
      const r = spawnSync(process.execPath, [path.join(__dirname, 'line.js'), ...a.slice(0, 1), '--scratch', scratch, ...a.slice(1)], { encoding: 'utf8' });
      return { code: r.status, out: r.stdout + r.stderr };
    };
    const ids = ['3', '0'].map((code) => /^(build-\w+) is in the line/.exec(cli('add', '--kind', 'build', '--', 'node', script, code).out)[1]);
    delete process.env.CLAUDE_X;
    const sh = (id) => new Promise((r) => {
      const c = spawn('sh', [path.join(__dirname, 'line-wait.sh'), id], { env: { ...process.env, LINE_SCRATCH: scratch.replace(/\\/g, '/'), LINE_NAP: '1' }, stdio: ['ignore', 'pipe', 'inherit'] });
      let out = '';
      c.stdout.on('data', (d) => (out += d));
      c.once('exit', (code) => r({ code, out }));
    });
    const [a, b] = await Promise.all(ids.map(sh));
    assert.deepStrictEqual([a.code, b.code], [3, 0]);
    const at = line.jobs(scratch).map((j) => j.at);
    assert.match(a.out, new RegExp(`ran 3 ${at[0]} clean`));
    assert.match(b.out, new RegExp(`ran 0 ${at[1]} clean`));
    assert.strictEqual(cli('show', ids[0]).code, 3);
    assert.match(cli('list').out, new RegExp(`${ids[1]} +ended, exit 0`));
    assert.strictEqual((await sh('build-none')).code, 2);
    assert.deepStrictEqual(queue(scratch), []);
    const { pid } = line.runnerAt(scratch);
    process.kill(pid);
    await until('the runner ends', () => !s.pidAlive(pid));
  });

  for (const r of roots) fs.rmSync(r, { recursive: true, force: true, maxRetries: 5, retryDelay: 200 });
  console.log(`line: ${passed} tests passed`);
})();
