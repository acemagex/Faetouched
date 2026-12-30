// Tests for a series (`headless-test.js series`): one bare slot, kept for many short runs in a row. Each rule has a
// control, the same scene without what the rule looks at. No server is started, and the machine's real slots are never
// looked at; the two tests of the command itself start small Node programs only.
//   node tools/test-headless-series.js
'use strict';
const assert = require('assert');
const fs = require('fs');
const { tempDir, tempOutside } = require('./temp.js');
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
function setUp(procs = [], make = tempDir) {
  const scratch = make('series-test-');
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
    const { javaw } = e.deps; // a look that takes longer than the whole wait, as on a busy computer
    e.deps.javaw = () => { for (const end = Date.now() + 200; Date.now() < end;); return javaw(); };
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

  // ---- giving way to a whole turn
  const whole = (e, opts = NOW) => s.acquireAll({ scratch: e.scratch, ...opts }, { what: 'a timed run' }, e.deps);
  const collects = (e, pid, but = []) => s.ALL_SLOTS.filter((n) => !but.includes(n)).forEach((n) => lock(e, n, pid, { command: 'whole', whole: `${pid}-x`, collecting: true, ...(/^build/.test(n) ? { build: true } : {}) }));
  const clear = (e, pid) => s.ALL_SLOTS.filter((n) => (read(e, n) || {}).toolPid === pid).forEach((n) => fs.rmSync(s.lockFile(e.scratch, n)));

  await test('a waiting series goes before a whole turn only if it queued before it; a run also if it waited when the last turn ended', async () => {
    const e = setUp([node(4001)]);
    const now = Date.now();
    put(path.join(e.scratch, 'slots', 'whole-last.json'), { id: 'x', ended: now + 120000 }); // every ticket here waited at that moment
    ticket(e, 'bare', 4001, now + 60000, { series: true });
    (await whole(e)).release();
    put(path.join(e.scratch, 'slots', 'whole-last.json'), { id: 'x', ended: now + 120000 });
    for (const t of tickets(e)) fs.rmSync(path.join(e.scratch, 'slots', 'queue', t));
    ticket(e, 'bare', 4001, now + 60000);
    await assert.rejects(whole(e), /1 waiting run\(s\) or build\(s\) go first/, 'control: a run, or a series of an older copy');
    for (const t of tickets(e)) fs.rmSync(path.join(e.scratch, 'slots', 'queue', t));
    ticket(e, 'bare', 4001, 1, { series: true });
    await assert.rejects(whole(e), /go first/, 'an older series');
  });

  await test('a waiting series says in its ticket that it is one', async () => {
    const e = setUp([node(4001), node(4002), node(4003)]);
    for (const [i, slot] of s.BARE_SLOTS.entries()) lock(e, slot, 4001 + i);
    const waits = series(e, { wait: 1 });
    await until('it waits', () => tickets(e).length === 1);
    assert.strictEqual(JSON.parse(fs.readFileSync(path.join(e.scratch, 'slots', 'queue', tickets(e)[0]), 'utf8')).series, true);
    fs.rmSync(s.lockFile(e.scratch, 'bare'));
    (await waits).release();
  });

  await test('a whole turn waits for nothing but the series: the next run starts no server, the series lets go and comes back, the run goes on in it', async () => {
    const e = setUp([node(4100)]);
    const h = await series(e);
    collects(e, 4100, ['bare']);
    const first = await run(e, h.lock.series, { wait: 1 }); // each time it has the slot one run goes first
    assert.strictEqual(s.asksToGiveWay(h), false);
    first.release();
    let second = null;
    const waits = run(e, h.lock.series, { wait: 0.02 }).then((x) => (second = x)); // 1.2 s, and the time away does not count
    waits.catch(() => {});
    await until('it asks', () => s.asksToGiveWay(h));
    const back = s.giveWay(e.scratch, h);
    assert.strictEqual(read(e, 'bare'), null);
    await until('the run knows', () => e.said.some((x) => /gave way to a whole turn and comes back/.test(x)));
    let looks = 0;
    const list = e.list.slice.bind(e.list);
    e.list.slice = () => { looks++; return list(); };
    await pause(2000);
    delete e.list.slice;
    assert.deepStrictEqual([second, looks, tickets(e)], [null, 0, []], 'it waits without a ticket and without listing the processes');
    clear(e, 4100);
    const h2 = await series(e, NOW, { series: { minutes: 5, id: h.lock.series } });
    back();
    await waits;
    assert.deepStrictEqual([second.slot, second.lock.series], ['bare', h.lock.series]);
    second.release();
    h2.release();
    assert.strictEqual(fs.existsSync(s.awayFile(e.scratch, h.lock.series)), false);
  });

  await test('it does not give way while anything else keeps the turn waiting, nor for a turn that does not collect yet', async () => {
    const cases = {
      'a turn that only queues': (e) => ticket(e, 'whole', 4100, 1, { id: '4100-x' }),
      'a build': (e) => { collects(e, 4100, ['bare', 'build-1']); lock(e, 'build-1', 4001, { build: true }); },
      'a series of an older copy': (e) => { collects(e, 4100, ['bare', 'bare-2']); lock(e, 'bare-2', 4001, { command: 'series', series: 'old' }); },
      'a server outside the slots': (e) => { collects(e, 4100, ['bare']); e.list.push({ pid: 7001, ppid: 1, name: 'java.exe', cmd: 'java @libraries/net/neoforged/neoforge/21.1.265/win_args.txt', memGb: 1 }); },
      'control': (e) => { collects(e, 4100, ['bare', 'bare-2']); lock(e, 'bare-2', 4001, { command: 'series', series: 'new', yields: true }); },
    };
    for (const [name, scene] of Object.entries(cases)) {
      const e = setUp([node(4100), node(4001)]);
      const h = await series(e);
      (await run(e, h.lock.series)).release();
      scene(e);
      let got = null;
      run(e, h.lock.series, { wait: 1 }).then((x) => (got = x), () => {});
      await until(name, () => got || s.asksToGiveWay(h));
      assert.strictEqual(Boolean(got), name !== 'control', name);
      if (got) got.release();
      h.release();
    }
  });

  await test('a series that gave way and was killed: its runs queue alone', async () => {
    const e = setUp([node(4003)]);
    put(s.awayFile(e.scratch, 'gone'), { toolPid: 4003 });
    await assert.rejects(run(e, 'gone'), /gave way to a whole turn/);
    let a = null;
    run(e, 'gone', { wait: 1 }).then((x) => (a = x), () => {});
    await pause(300);
    assert.strictEqual(a, null);
    e.list.pop();
    await until('it goes on at its next look, not at the next full one', () => a, 5000);
    assert.ok(a.slot === 'bare' && !a.lock.series);
    a.release();
  });

  await test('one that gave way queues behind the turn it made way for, and slots says so', async () => {
    const e = setUp();
    e.deps.pollMs = 60;
    const h = await series(e);
    (await run(e, h.lock.series)).release();
    let turn = null;
    const turns = whole(e, { wait: 1 }).then((x) => (turn = x));
    let next = null;
    const runs = run(e, h.lock.series, { wait: 1 });
    runs.then((x) => (next = x), () => {});
    // The run may come before the turn collects: then it works, and the one after it asks.
    await until('it asks', () => { if (next) next.release(); return s.asksToGiveWay(h) || turn; });
    if (!s.asksToGiveWay(h) && !turn) await until('it asks', () => s.asksToGiveWay(h));
    const back = s.giveWay(e.scratch, h);
    let again = null;
    const comes = series(e, { wait: 1 }, { series: { minutes: 5, id: h.lock.series } }).then((x) => (again = x));
    await turns;
    assert.strictEqual(again, null);
    await until('its ticket', () => tickets(e).some((x) => x.startsWith('bare')));
    assert.match(s.status(e.scratch, e.deps), /\(faults\), a series that gave way to a whole turn, gives up/);
    turn.release();
    await comes;
    back();
    if (!next) (await runs).release();
    again.release();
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
    const e = setUp([], tempOutside);
    const c = command(e, 5, 3, 50);
    assert.strictEqual(await c.end, 7, c.text());
    assert.deepStrictEqual(c.text().match(/RUN.*/g), ['RUN 0 bare in the series', 'RUN 1 bare in the series', 'RUN 2 bare in the series']);
    assert.match(c.text(), /SERIES HELD \(bare\) until [\s\S]*SERIES LET GO after .*exit code 7/);
    assert.strictEqual(read(e, 'bare'), null);
    assert.deepStrictEqual(tickets(e), []);
  });
  if (free) await test('the command: when the time is up the run in progress finishes and the next one queues alone; the stop file ends it', async () => {
    const e = setUp([], tempOutside);
    const c = command(e, 0.05, 2, 6000);
    assert.strictEqual(await c.end, 7, c.text());
    assert.match(c.text(), /RUN 0 bare in the series[\s\S]*SERIES LET GO after .*min are over[\s\S]*RUN 1 bare alone/);
    const d = command(e, 5, 1, 60000);
    await until('it runs', () => /RUN 0/.test(d.text()));
    fs.writeFileSync(path.join(e.scratch, 'slots', `series-${d.child.pid}.stop`), '');
    assert.strictEqual(await d.end, 1, d.text());
    assert.strictEqual(s.liveLocks(e.scratch, s.listProcesses(), () => {}).length, 0);
  });

  // A client that runs on this machine, in whoever's turn, would keep the test's own whole turn waiting.
  const quiet = free && !s.clientsOutside(s.listProcesses(), []).length;
  if (!quiet) console.log('SKIPPED: the test of both commands together needs 6.5 GB of free memory and no running Minecraft client');
  if (quiet) await test('both commands: a whole turn starts between two runs of a series, which then goes on in it', async () => {
    const e = setUp([], tempOutside);
    const c = command(e, 5, 3, 9000);
    await until('it runs', () => /RUN 0/.test(c.text()));
    const w = spawn(process.execPath, [path.join(__dirname, 'headless-test.js'), 'whole', '--scratch', e.scratch, '--what', 'a test', '--minutes', '1', '--wait', '2', '--', process.execPath, '-e', 'setTimeout(() => {}, 2000)']);
    let said = '';
    let heldAt = '';
    for (const x of [w.stdout, w.stderr]) x.on('data', (d) => { said += d; if (!heldAt && /WHOLE COMPUTER HELD|HELD/.test(said)) heldAt = c.text(); });
    const left = () => fs.readdirSync(path.join(e.scratch, 'slots')).filter((x) => /away/.test(x)).length;
    await until('it gives way', () => /SERIES GIVES WAY/.test(c.text()), 60000);
    assert.strictEqual(left(), 1);
    await until('it goes on', () => /RUN 1/.test(c.text()), 60000);
    assert.strictEqual(left(), 0, 'the word that it will be back is gone once it is');
    assert.strictEqual(await c.end, 7, c.text() + said);
    assert.deepStrictEqual(heldAt.match(/RUN.*/g), ['RUN 0 bare in the series'], `the turn began after the first run\n${c.text()}\n${said}`);
    assert.match(c.text(), /RUN 0[\s\S]*SERIES GIVES WAY[\s\S]*SERIES GOES ON \(bare\)[\s\S]*RUN 1 bare in the series[\s\S]*RUN 2 bare in the series[\s\S]*SERIES LET GO/);
    assert.deepStrictEqual(fs.readdirSync(path.join(e.scratch, 'slots')).filter((x) => /away|lock|build/.test(x)), []);
  });

  for (const r of roots) fs.rmSync(r, { recursive: true, force: true, maxRetries: 5, retryDelay: 200 });
  console.log(`${passed} tests passed${failed ? `, ${failed} FAILED` : ''}`);
  process.exitCode = failed ? 1 : 0;
})();
