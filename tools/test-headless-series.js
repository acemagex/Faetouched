// Tests for a series (`headless-test.js series`): one bare slot, kept for many short runs in a row. Each rule has a
// control, the same scene without what the rule looks at. No server is started, and the machine's real slots are never
// looked at; the two tests of the command itself start small Node programs only.
//   node tools/test-headless-series.js
'use strict';
const assert = require('assert');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawn } = require('child_process');
const s = require('./headless-slots.js');
const game = require('./game-pause.js');
const { parseArgs } = require('./headless-test.js');

for (const k of [s.WHOLE_ENV, s.SERIES_ENV, s.BUILD_ENV, game.BESIDE_ENV]) delete process.env[k]; // these tests may run inside one

let passed = 0;
let failed = 0;
const roots = [];
async function test(name, fn) {
  try {
    await fn();
    passed++;
    console.log(`ok - ${name}`);
  } catch (e) {
    failed++;
    console.error(`FAIL ${name}\n  ${e.stack}`);
  }
}
const pause = (ms) => new Promise((r) => setTimeout(r, ms));
async function until(what, fn, ms = 30000) {
  for (const end = Date.now() + ms; Date.now() < end; await pause(20)) if (fn()) return;
  throw new Error(`never happened: ${what}`);
}

const TOOL = 'node C:/x/tools/headless-test.js run';
const node = (pid, cmd = TOOL, ppid = 1) => ({ pid, ppid, name: 'node.exe', cmd, cpu: 1 });
// One test process stands in for every run; e.list is the machine's programs.
function setUp(procs = []) {
  const scratch = fs.mkdtempSync(path.join(os.tmpdir(), 'series-test-'));
  roots.push(scratch);
  fs.mkdirSync(path.join(scratch, 'slots', 'queue'), { recursive: true });
  fs.writeFileSync(path.join(scratch, '.faetouched-headless'), 'test\n');
  const e = { scratch, list: [node(process.pid), ...procs], said: [], free: 25 };
  e.deps = { processes: () => e.list.slice(), alive: (pid) => e.list.some((p) => p.pid === pid), freemem: () => e.free, totalmem: () => 31, log: (x) => e.said.push(x), pollMs: 15, quietMs: 0, manyRuns: true, commandLine: 'node headless-test.js whole', env: {}, javaw: () => [], heavy: () => [] };
  return e;
}
const put = (file, body) => {
  fs.writeFileSync(file, JSON.stringify(body));
  fs.utimesSync(file, new Date(Date.now() - 60000), new Date(Date.now() - 60000)); // judged by the process list
};
const lock = (e, slot, pid, more = {}) => put(s.lockFile(e.scratch, slot), { slot, command: 'run', toolPid: pid, reserveGb: 1, started: new Date().toISOString(), ...more });
const ticket = (e, kind, pid, at = Date.now(), more = {}) => put(path.join(e.scratch, 'slots', 'queue', `${kind}-${String(at).padStart(15, '0')}-${pid}-aaaaaa.json`), { toolPid: pid, needGb: 1, slots: 3, ...more });
const tickets = (e) => fs.readdirSync(path.join(e.scratch, 'slots', 'queue'));
const read = (e, slot) => (fs.existsSync(s.lockFile(e.scratch, slot)) ? JSON.parse(fs.readFileSync(s.lockFile(e.scratch, slot), 'utf8')) : null);
const NOW = { noWait: true };
const series = (e, opts = NOW, want = {}) => s.acquireSlot({ scratch: e.scratch, ...opts }, { kind: 'bare', command: 'series', heapGb: 1, series: { minutes: 20 }, what: 'faults', ...want }, e.deps);
const run = (e, id, opts = NOW, want = {}) => s.acquireSlot({ scratch: e.scratch, ...opts }, { kind: 'bare', command: 'run', heapGb: 1, what: 'one fault', ...want }, { ...e.deps, env: id ? { [s.SERIES_ENV]: id } : {} });

(async () => {
  await test('runs in a series use its slot one after another and never queue; a run outside takes another slot', async () => {
    const e = setUp();
    const h = await series(e);
    assert.deepStrictEqual([h.slot, read(e, 'bare').command, read(e, 'bare').serverPid], ['bare', 'series', null]);
    e.list.push(node(4100));
    ticket(e, 'whole', 4100, 1, { id: '4100-x' }); // older than any run
    const a = await run(e, h.lock.series);
    assert.strictEqual(a.slot, 'bare');
    await assert.rejects(run(e, h.lock.series), /every bare slot of this series is in use/);
    let second = null;
    const waits = run(e, h.lock.series, { wait: 1 }).then((x) => (second = x));
    await pause(80);
    assert.strictEqual(second, null);
    assert.deepStrictEqual(tickets(e).filter((t) => t.startsWith('bare')), []);
    a.release();
    await waits;
    assert.strictEqual(second.slot, 'bare');
    second.release();
    assert.strictEqual(read(e, 'bare').command, 'series', 'the slot stays with the series between two runs');
    const own = read(e, 'bare');
    e.list.push(node(4003));
    lock(e, 'bare', 4003, { command: 'series', series: own.series }); // another program's, or this run would count as started by its holder
    await assert.rejects(run(e, null), /whole-computer turn goes first/, 'control: a single run waits behind the whole turn');
    put(s.lockFile(e.scratch, 'bare'), own);
    e.list.length = 1;
    const single = await run(e, null);
    assert.strictEqual(single.slot, 'bare-2');
    single.release();
    h.release();
    assert.strictEqual(read(e, 'bare'), null);
  });

  await test('two series at most: a third stays out of the queue, so single runs pass it into the last slot', async () => {
    const e = setUp([node(4001), node(4002)]);
    lock(e, 'bare', 4001, { command: 'series', series: 'a' });
    lock(e, 'bare-2', 4002, { command: 'run' });
    const h = await series(e); // control: one series and one run
    assert.strictEqual(h.slot, 'bare-3');
    h.release();
    lock(e, 'bare-2', 4002, { command: 'series', series: 'b' });
    await assert.rejects(series(e), /2 series run already, and the last bare slot is for single runs/);
    let third = null;
    const waits = series(e, { wait: 1 }).then((x) => (third = x));
    await until('it waits', () => e.said.some((x) => /2 series run already/.test(x)));
    assert.deepStrictEqual(tickets(e), []);
    let looks = 0;
    const list = e.list.slice.bind(e.list);
    e.list.slice = () => { looks++; return list(); };
    await pause(120);
    delete e.list.slice;
    assert.strictEqual(looks, 0, 'it waits without listing the processes');
    const single = await run(e, null);
    assert.strictEqual(single.slot, 'bare-3');
    e.list.splice(e.list.findIndex((p) => p.pid === 4001), 1); // the first series ends
    await waits;
    assert.strictEqual(third.slot, 'bare');
    third.release();
    single.release();
  });

  await test('a waiting series has its place in the queue; one that stood aside takes its old place again', async () => {
    const e = setUp([node(4001), node(4002), node(4003)]);
    for (const [i, slot] of s.BARE_SLOTS.entries()) lock(e, slot, 4001 + i);
    let got = null;
    const waits = series(e, { wait: 1 }).then((x) => (got = x));
    await until('it waits', () => e.said.some((x) => /every bare slot is taken/.test(x)));
    assert.strictEqual(tickets(e).length, 1);
    const at = tickets(e)[0];
    for (const pid of [4001, 4002]) lock(e, s.BARE_SLOTS[pid - 4001], pid, { command: 'series', series: String(pid) });
    await until('it stands aside', () => !tickets(e).length);
    lock(e, 'bare', 4001); // one series ended and a single run took its slot: every slot is taken again
    await until('it is back', () => tickets(e).length === 1, 3000);
    assert.strictEqual(tickets(e)[0], at);
    fs.rmSync(s.lockFile(e.scratch, 'bare'));
    await waits;
    got.release();
  });

  await test('a series waits its turn: behind an older bare run and a whole turn, and holds an unlocked one up', async () => {
    const e = setUp([node(4001), node(4100)]);
    ticket(e, 'bare', 4001, 1);
    await assert.rejects(series(e), /1 run\(s\) ahead in the queue/);
    fs.rmSync(path.join(e.scratch, 'slots', 'queue'), { recursive: true });
    fs.mkdirSync(path.join(e.scratch, 'slots', 'queue'));
    ticket(e, 'whole', 4100, 1, { id: '4100-x' });
    await assert.rejects(series(e), /whole-computer turn goes first/);
    e.list.pop();
    const h = await series(e); // control: nobody waits
    await assert.rejects(s.acquireAll({ scratch: e.scratch, noWait: true }, { what: 'x' }, e.deps), /still running: bare: series by pid/);
    h.release();
    (await s.acquireAll({ scratch: e.scratch, noWait: true }, { what: 'x' }, e.deps)).release();
  });

  await test('memory: a series is booked all along, and a larger run in it needs the rest of its own', async () => {
    const e = setUp();
    e.free = 5.7;
    await assert.rejects(series(e), /memory: /);
    e.free = 5.8;
    const h = await series(e);
    assert.strictEqual(read(e, 'bare').reserveGb, 1.75);
    await assert.rejects(run(e, null), /memory: .*1\.8 GB of it still to be taken/, 'an idle series counts');
    const a = await run(e, h.lock.series); // its own memory is not counted against it
    a.release();
    await assert.rejects(run(e, h.lock.series, NOW, { heapGb: 3 }), /memory: /);
    e.free = 8;
    const b = await run(e, h.lock.series, NOW, { heapGb: 3 });
    assert.strictEqual(read(e, 'bare').reserveGb, 3.75);
    b.release();
    assert.strictEqual(read(e, 'bare').reserveGb, 1.75);
    h.release();
  });

  await test('let go in the middle of a run: the run keeps the slot under its own name, later ones queue', async () => {
    const e = setUp();
    const h = await series(e);
    const a = await run(e, h.lock.series);
    a.update({ serverPid: 7001 });
    h.release();
    const l = read(e, 'bare');
    assert.deepStrictEqual([l.command, l.what, l.series, l.until, l.baseGb, l.borrower, l.serverPid], ['run', 'one fault', undefined, undefined, undefined, undefined, 7001]);
    const b = await run(e, h.lock.series);
    assert.strictEqual(b.slot, 'bare-2');
    assert.ok(!e.said.some((x) => /bare-2 taken inside/.test(x)));
    b.release();
    a.release();
    assert.strictEqual(read(e, 'bare'), null);
  });

  await test('a killed holder: its slot is free at once, or passes to the run in it', async () => {
    const e = setUp([node(4005)]);
    lock(e, 'bare', 4001, { command: 'series', series: 'a', baseGb: 1.75, borrower: 4005, borrowed: { command: 'run', what: 'inner' } });
    lock(e, 'bare-2', 4002, { command: 'series', series: 'b' });
    assert.deepStrictEqual(s.liveLocks(e.scratch, e.list, () => {}).map((x) => [x.slot, x.toolPid, x.what, x.series]), [['bare', 4005, 'inner', undefined]]);
    assert.strictEqual(read(e, 'bare-2'), null);
  });

  await test('the author\'s game: a run in a series waits for it to close; one allowed beside it does not', async () => {
    const e = setUp();
    const h = await series(e);
    const prism = { pid: 9001, ppid: 1, name: 'javaw.exe', cmd: 'javaw org.prismlauncher.EntryPoint' };
    e.list.push(prism);
    e.deps.javaw = () => (e.list.includes(prism) ? [9001] : []);
    await assert.rejects(run(e, h.lock.series), /no bare slot inside this series: .*game/i);
    (await run(e, h.lock.series, NOW, { besideGame: true })).release();
    let got = null;
    const waits = run(e, h.lock.series, { wait: 0.002 }).then((x) => (got = x)); // the wait stands still meanwhile
    waits.catch(() => {}); // told by the await below
    await pause(400);
    assert.strictEqual(got, null);
    e.list.pop();
    fs.rmSync(game.lookFile(e.scratch), { force: true }); // the look is kept for some seconds
    await waits;
    got.release();
    h.release();
  });

  await test('a series that does nothing is named as hanging, one that stands still for the game is not', () => {
    const e = setUp([node(4001), node(4002)]);
    const at = Date.now();
    for (const more of [{}, { paused: true }]) {
      lock(e, 'bare', 4001, { command: 'series', series: 'a', ...more });
      fs.rmSync(path.join(e.scratch, 'slots', 'idle.json'), { force: true });
      s.liveLocks(e.scratch, e.list, () => {}, at);
      const l = s.liveLocks(e.scratch, e.list, () => {}, at + s.IDLE_MS)[0];
      assert.strictEqual(/SEEMS TO HANG/.test(s.describeLock(l)), !more.paused);
    }
    lock(e, 'bare', 4001, { command: 'series', series: 'a', what: 'faults', borrowed: { command: 'run', what: 'fault 7' } });
    assert.match(s.status(e.scratch, { ...e.deps }), /bare +series by pid 4001 .*\(faults\), now: fault 7/);
  });

  await test('no series or whole turn inside a series', async () => {
    const e = setUp();
    e.deps.env = { [s.SERIES_ENV]: 'a' };
    await assert.rejects(series(e), /already runs inside a series/);
    await assert.rejects(s.acquireAll({ scratch: e.scratch, noWait: true }, { what: 'x' }, e.deps), /runs inside a series/);
  });

  await test('the command line: a reason, at most 30 minutes, and a command', () => {
    const ok = parseArgs(['series', '--what', 'x', '--minutes', '30', '--', 'node', 'a.js', '--minutes', '99']);
    assert.deepStrictEqual([ok.minutes, ok.memory, ok.run], [30, 1, ['node', 'a.js', '--minutes', '99']]);
    assert.throws(() => parseArgs(['series', '--what', 'x', '--minutes', '31', '--', 'node']), /at most 30/);
    assert.throws(() => parseArgs(['series', '--what', 'x', '--minutes', '5']), /needs -- <command>/);
    assert.throws(() => parseArgs(['series', '--minutes', '5', '--', 'node']), /needs --what/);
    assert.strictEqual(parseArgs(['whole', '--what', 'x', '--minutes', '99']).minutes, 99, 'control');
  });

  // The command itself, with a program that takes a bare slot some times in a row.
  const command = (e, minutes, runs, holdMs) => {
    const script = path.join(e.scratch, 'runs.js');
    fs.writeFileSync(script, `const s = require(${JSON.stringify(path.join(__dirname, 'headless-slots.js'))});
(async () => {
  for (let i = 0; i < ${runs}; i++) {
    const h = await s.acquireSlot({ scratch: ${JSON.stringify(e.scratch)}, wait: 1 }, { kind: 'bare', command: 'run', heapGb: 0.05, keepFreeGb: 0, what: 'run ' + i }, { log: () => {} });
    const l = JSON.parse(require('fs').readFileSync(h.lockFile, 'utf8'));
    console.log('RUN', i, h.slot, l.series ? 'in the series' : 'alone');
    await new Promise((r) => setTimeout(r, ${holdMs}));
    h.release();
  }
  process.exitCode = 7;
})();
`);
    const c = spawn(process.execPath, [path.join(__dirname, 'headless-test.js'), 'series', '--scratch', e.scratch, '--what', 'a test', '--minutes', String(minutes), '--wait', '1', '--', process.execPath, script]);
    let out = '';
    for (const x of [c.stdout, c.stderr]) x.on('data', (d) => (out += d));
    return { child: c, text: () => out, end: new Promise((r) => c.on('close', (code) => r(code))) };
  };
  const free = os.freemem() / 2 ** 30 > 6.5;
  if (!free) console.log('SKIPPED: two tests of the command itself need 6.5 GB of free memory');
  if (free) await test('the command: three runs in one slot, its exit code, and nothing left behind', async () => {
    const e = setUp();
    const c = command(e, 5, 3, 50);
    assert.strictEqual(await c.end, 7, c.text());
    assert.deepStrictEqual(c.text().match(/RUN.*/g), ['RUN 0 bare in the series', 'RUN 1 bare in the series', 'RUN 2 bare in the series']);
    assert.match(c.text(), /SERIES HELD \(bare\) until [\s\S]*SERIES LET GO after .*exit code 7/);
    assert.strictEqual(read(e, 'bare'), null);
    assert.deepStrictEqual(tickets(e), []);
  });
  if (free) await test('the command: when the time is up the run in progress finishes and the next one queues alone; the stop file ends it', async () => {
    const e = setUp();
    const c = command(e, 0.05, 2, 6000);
    assert.strictEqual(await c.end, 7, c.text());
    assert.match(c.text(), /RUN 0 bare in the series[\s\S]*SERIES LET GO after .*min are over[\s\S]*RUN 1 bare alone/);
    const d = command(e, 5, 1, 60000);
    await until('it runs', () => /RUN 0/.test(d.text()));
    fs.writeFileSync(path.join(e.scratch, 'slots', `series-${d.child.pid}.stop`), '');
    assert.strictEqual(await d.end, 1, d.text());
    assert.strictEqual(s.liveLocks(e.scratch, s.listProcesses(), () => {}).length, 0);
  });

  for (const r of roots) fs.rmSync(r, { recursive: true, force: true, maxRetries: 5, retryDelay: 200 });
  console.log(`${passed} tests passed${failed ? `, ${failed} FAILED` : ''}`);
  process.exitCode = failed ? 1 : 0;
})();
