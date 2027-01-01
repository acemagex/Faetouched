// Tests for a whole-computer turn (acquireAll in tools/headless-slots.js and `headless-test.js whole`) and for a place
// kept for another program (`headless-test.js place`). The jam of
// 2026-12-23 (three takers, each holding part) is made with the old way first, then the same three with the new one.
// No server or client is started, and the machine's real slots and processes are never looked at.
//   node tools/test-headless-whole.js
const assert = require('assert');
const fs = require('fs');
const { tempDir, tempOutside } = require('./temp.js');
const path = require('path');
const { spawn } = require('child_process');
const s = require('./headless-slots.js');

delete process.env[s.WHOLE_ENV]; // these tests may themselves run inside a whole turn
delete process.env[s.BUILD_ENV];

let passed = 0;
let failed = 0;
const roots = [];
const tmp = (make = tempDir) => {
  const d = make('whole-test-');
  roots.push(d);
  fs.mkdirSync(path.join(d, 'slots', 'queue'), { recursive: true });
  fs.writeFileSync(path.join(d, '.faetouched-headless'), 'test\n');
  return d;
};
async function test(name, fn) {
  try {
    await fn();
    passed++;
  } catch (e) {
    failed++;
    console.error(`FAIL ${name}\n  ${e.stack}`);
  }
}
const pause = (ms) => new Promise((r) => setTimeout(r, ms));
async function until(what, fn, ms = 20000) {
  for (const end = Date.now() + ms; Date.now() < end; await pause(20)) if (fn()) return;
  throw new Error(`never happened: ${what}`);
}

const TOOL = 'node C:/x/tools/headless-test.js run';
const CLIENT = 'javaw -Xmx8G net.minecraft.client.main.Main --assetIndex 17';
const ALL = ['pack-1', 'pack-2', 'pack-3', ...s.BARE_SLOTS, ...s.BUILD_SLOTS];
const node = (pid, cmd = TOOL, ppid = 1) => ({ pid, ppid, name: 'node.exe', cmd });
const java = (pid, cmd, ppid = 1) => ({ pid, ppid, name: 'javaw.exe', cmd, memGb: 1 });
// One test process stands in for every run, so procs is a list each test changes as its programs start and end.
const setUp = (procs = []) => {
  const scratch = tmp();
  const list = [node(process.pid), ...procs];
  const said = [];
  const deps = { processes: () => list.slice(), alive: (pid) => list.some((p) => p.pid === pid), freemem: () => 25, totalmem: () => 31, log: (x) => said.push(x), pollMs: 15, quietMs: 0, manyRuns: true, commandLine: 'node headless-test.js whole' };
  return { scratch, list, said, deps, end: (pid) => list.splice(list.findIndex((p) => p.pid === pid), 1) };
};
const locksIn = (scratch) => ALL.map((n) => s.lockFile(scratch, n)).filter((f) => fs.existsSync(f)).map((f) => JSON.parse(fs.readFileSync(f, 'utf8')));
const queued = (scratch, kind) => fs.readdirSync(path.join(scratch, 'slots', 'queue')).filter((f) => f.startsWith(`${kind}-`)).length;
// Files are dated back, so that they are judged by the process list (a file newer than the list is kept).
const put = (file, body) => {
  fs.writeFileSync(file, JSON.stringify(body));
  fs.utimesSync(file, new Date(Date.now() - 60000), new Date(Date.now() - 60000));
};
const lock = (scratch, slot, pid, more = {}) => put(s.lockFile(scratch, slot), Object.assign({ slot, command: 'run', toolPid: pid, reserveGb: 1, started: new Date().toISOString() }, more));
const ticket = (scratch, kind, pid, at = Date.now()) => put(path.join(scratch, 'slots', 'queue', `${kind}-${String(at).padStart(15, '0')}-${pid}-aaaaaa.json`), { toolPid: pid, needGb: 1 });
const run = (e, kind = 'pack', opts = {}) => s.acquireSlot(Object.assign({ scratch: e.scratch, wait: 1 }, opts), { kind, command: 'run', heapGb: 2, what: 'a plain run' }, e.deps);
const whole = (e, what, opts = {}) => s.acquireAll(Object.assign({ scratch: e.scratch, wait: 1 }, opts), { what }, e.deps);
const first = (e, what, opts = {}) => s.acquireAll(Object.assign({ scratch: e.scratch, wait: 1 }, opts), { what, first: true }, e.deps);

(async () => {
  await test('the old way jams: three takers that take the slots one by one each end with a part, and all give up', async () => {
    const e = setUp();
    const parts = {};
    const taker = async (name) => {
      parts[name] = [];
      try {
        for (const n of ALL) {
          const kind = n.replace(/-\d$/, '');
          parts[name].push(await s.acquireSlot({ scratch: e.scratch, wait: 0.01 }, { kind, command: name, reserveGb: 0, keepFreeGb: 0, what: name }, e.deps));
        }
        return 'held everything';
      } catch (x) {
        return x.slotBusy ? 'stuck' : x.message;
      }
    };
    const ends = await Promise.all(['gap', 'workshop', 'portals'].map(taker));
    assert.deepStrictEqual(ends, ['stuck', 'stuck', 'stuck']);
    assert.ok(Object.values(parts).filter((p) => p.length > 0 && p.length < ALL.length).length >= 2, 'at least two hold a part');
    for (const h of Object.values(parts).flat()) h.release();
  });

  await test('the same three with acquireAll: each has everything in turn, oldest first, and never two at once', async () => {
    const e = setUp();
    const order = [];
    let holding = 0;
    const taker = async (name) => {
      const t = await whole(e, name);
      assert.strictEqual(++holding, 1, 'two turns at once');
      const locks = locksIn(e.scratch);
      assert.deepStrictEqual(locks.map((l) => l.slot), ALL);
      assert.deepStrictEqual([...new Set(locks.map((l) => l.started))], [t.since], 'every lock says the same time');
      assert.deepStrictEqual([...new Set(locks.map((l) => l.what))], [name]);
      assert.ok(locks.every((l) => l.collecting === false && !l.tool), 'older copies judge a lock with no "tool" by headless-test.js in the command line');
      order.push(name);
      await pause(60);
      holding--;
      t.release();
    };
    const all = [];
    for (const n of ['gap', 'workshop', 'portals']) {
      all.push(taker(n));
      await pause(5);
    }
    await Promise.all(all);
    assert.deepStrictEqual(order, ['gap', 'workshop', 'portals']);
    assert.deepStrictEqual(locksIn(e.scratch), []);
    assert.strictEqual(queued(e.scratch, 'whole'), 0);
  });

  await test('while it collects, running ones finish and new runs and builds wait; "since" is when it holds everything', async () => {
    const e = setUp([node(4001)]);
    lock(e.scratch, 'pack-2', 4001);
    const w = whole(e, 'quiet');
    await until('the free slots are taken', () => locksIn(e.scratch).filter((l) => l.whole).length === ALL.length - 1);
    assert.ok(locksIn(e.scratch).filter((l) => l.whole).every((l) => l.collecting));
    assert.match(e.said.join('\n'), /still running: pack-2: run by pid 4001/);
    await assert.rejects(run(e, 'bare', { wait: undefined, noWait: true }), /slot/);
    await assert.rejects(run(e, 'build', { wait: undefined, noWait: true }), /slot/);
    const ended = Date.now();
    e.end(4001);
    const t = await w;
    assert.ok(Date.parse(t.since) >= ended);
    t.release();
  });

  await test('a newer run waits for a taker that has not begun to collect; an older one goes before it', async () => {
    const e = setUp([node(4001), node(4002), node(4003)]);
    for (const n of ['pack-1', 'pack-2', 'pack-3']) lock(e.scratch, n, 4001);
    ticket(e.scratch, 'pack', 4002, Date.now() - 1000); // an older run that waits for a pack slot
    const w = whole(e, 'quiet');
    await until('it says who goes first', () => e.said.some((x) => /1 waiting run\(s\) or build\(s\) go first \(pid 4002\)/.test(x)));
    assert.strictEqual(locksIn(e.scratch).filter((l) => l.whole).length, 0, 'it holds nothing meanwhile');
    await assert.rejects(run(e, 'bare', { wait: undefined, noWait: true }), /a whole-computer turn goes first/);
    ticket(e.scratch, 'build', 4003, Date.now() - 500);
    e.end(4002);
    e.end(4003);
    e.end(4001);
    (await w).release();
  });

  await test('after a whole turn the runs that were waiting go first, before the next whole turn', async () => {
    const e = setUp();
    const order = [];
    const first = await whole(e, 'one');
    const second = whole(e, 'two').then((t) => (order.push('whole'), t));
    await until('the second is queued', () => queued(e.scratch, 'whole') === 1);
    await pause(5);
    const plain = ['pack', 'build'].map((k) => run(e, k).then((h) => (order.push(k), h)));
    await until('the runs are queued', () => queued(e.scratch, 'pack') + queued(e.scratch, 'build') === 2);
    await pause(60);
    assert.deepStrictEqual(order, []);
    first.release();
    const held = await Promise.all(plain);
    await pause(60);
    assert.deepStrictEqual(order.slice().sort(), ['build', 'pack'], 'the second turn waits for them to finish');
    for (const h of held) h.release();
    (await second).release();
    assert.strictEqual(order[2], 'whole');
  });

  const FIRST_CASES = [4001, 4002, 4003, 4101];
  // Everybody who may go before a turn: runs and builds from before it and from before the last turn's end, and an older turn.
  const crowd = (e) => {
    const now = Date.now();
    put(path.join(e.scratch, 'slots', 'whole-last.json'), { id: 'x', ended: now + 60000 });
    ticket(e.scratch, 'pack', 4001, now - 1000);
    ticket(e.scratch, 'bare', 4002, now + 30000);
    ticket(e.scratch, 'build', 4003, now - 1000);
    put(path.join(e.scratch, 'slots', 'queue', `whole-${String(now - 5000).padStart(15, '0')}-4101-old.json`), { id: '4101-old', toolPid: 4101, what: 'an older turn' });
  };

  await test('a turn that stands first goes before every run, build and turn that waits; without it, it waits for them', async () => {
    const e = setUp(FIRST_CASES.map((p) => node(p)));
    crowd(e);
    await assert.rejects(whole(e, 'usual', { noWait: true }), /1 whole turn\(s\) ahead/, 'control');
    fs.rmSync(path.join(e.scratch, 'slots', 'queue', fs.readdirSync(path.join(e.scratch, 'slots', 'queue')).find((f) => f.startsWith('whole-'))));
    await assert.rejects(whole(e, 'usual', { noWait: true }), /3 waiting run\(s\) or build\(s\) go first/, 'control');
    crowd(e);
    const h = await first(e, 'chosen', { noWait: true });
    assert.strictEqual(locksIn(e.scratch).filter((l) => l.whole === h.id).length, ALL.length);
    h.release();
  });

  await test('one that stands first: what runs ends normally, nobody slips in meanwhile, and slots says so', async () => {
    for (const isFirst of [true, false]) {
      const e = setUp([node(4005)]);
      ALL.forEach((n) => lock(e.scratch, n, 4005)); // nothing is free, so it can't begin to collect
      put(path.join(e.scratch, 'slots', 'whole-last.json'), { id: 'x', ended: Date.now() + 60000 }); // every run that waits did so then
      let got = null;
      const waits = (isFirst ? first : whole)(e, 'chosen').then((h) => (got = h));
      await until('it waits', () => queued(e.scratch, 'whole') === 1);
      assert.strictEqual(/\(chosen\), FIRST IN THE LINE/.test(s.status(e.scratch, e.deps)), isFirst);
      await pause(60);
      assert.strictEqual(got, null, 'what runs is left alone');
      const t = fs.readdirSync(path.join(e.scratch, 'slots', 'queue')).find((f) => f.startsWith('whole-'));
      const text = fs.readFileSync(path.join(e.scratch, 'slots', 'queue', t), 'utf8');
      // Seen by a run the moment a slot comes free, before the turn has looked: the same scene, with the turn held still.
      const still = setUp([node(4005), node(4100)]);
      put(path.join(still.scratch, 'slots', 'whole-last.json'), { id: 'x', ended: Date.now() + 60000 });
      put(path.join(still.scratch, 'slots', 'queue', t), { ...JSON.parse(text), toolPid: 4100 });
      const slips = run(still, 'pack', { wait: undefined, noWait: true });
      if (isFirst) await assert.rejects(slips, /a whole-computer turn goes first/);
      else (await slips).release(); // control
      ALL.forEach((n) => fs.rmSync(s.lockFile(e.scratch, n), { force: true }));
      await waits;
      got.release();
    }
  });

  await test('two that stand first keep their order, and one makes a turn that already collects give its slots back', async () => {
    const e = setUp([node(4005)]);
    lock(e.scratch, 'pack-1', 4005);
    const order = [];
    const usual = whole(e, 'usual').then((h) => { order.push('usual'); return h; });
    await until('it collects', () => locksIn(e.scratch).filter((l) => l.what === 'usual').length === ALL.length - 1);
    const a = first(e, 'a').then((h) => { order.push('a'); return h; });
    await until('a collects', () => locksIn(e.scratch).filter((l) => l.what === 'a').length === ALL.length - 1);
    const b = first(e, 'b').then((h) => { order.push('b'); return h; });
    await until('b waits', () => queued(e.scratch, 'whole') === 3);
    const times = fs.readdirSync(path.join(e.scratch, 'slots', 'queue')).filter((f) => f.startsWith('whole-')).map((f) => Number(f.split('-')[1])).sort((x, y) => x - y);
    assert.ok(times[0] < times[1] && times[1] < times[2] - 1e11, `a before b, both long before any real time: ${times}`);
    e.end(4005);
    (await a).release();
    (await b).release();
    (await usual).release();
    assert.deepStrictEqual(order, ['a', 'b', 'usual']);
  });

  await test('a place does not go before one that stands first, even while a held server keeps that from starting', async () => {
    for (const isFirst of [true, false]) {
      const e = setUp([node(4005), node(4100)]);
      lock(e.scratch, 'pack-1', 4005, { command: 'hold' });
      put(path.join(e.scratch, 'slots', 'whole-last.json'), { id: 'x', ended: Date.now() + 60000 });
      put(path.join(e.scratch, 'slots', 'queue', 'whole-000000000000005-4100-x.json'), { id: '4100-x', toolPid: 4100, ...(isFirst ? { first: true } : {}) });
      const p = s.acquireSlot({ scratch: e.scratch, noWait: true }, { kind: 'pack', command: 'hold', place: { minutes: 5 }, reserveGb: 1, what: 'x' }, e.deps);
      if (isFirst) await assert.rejects(p, /a whole-computer turn goes first/);
      else (await p).release();
    }
  });

  await test('--first is for whole only', () => {
    const { parseArgs } = require('./headless-test.js');
    assert.strictEqual(parseArgs(['whole', '--what', 'x', '--minutes', '5', '--first']).first, true);
    assert.throws(() => parseArgs(['series', '--what', 'x', '--minutes', '5', '--first', '--', 'node']), /--first is for whole/);
  });

  await test('a turn whose process died: its slots are free, and the runs that waited still go first', async () => {
    const e = setUp([node(4001), node(4002)]);
    for (const n of ALL) lock(e.scratch, n, 4001, { command: 'whole', whole: '4001-x', reserveGb: 0 });
    fs.writeFileSync(path.join(e.scratch, 'slots', 'whole-last.json'), JSON.stringify({ id: '4001-x' }));
    const w = whole(e, 'next');
    await until('it waits', () => e.said.some((x) => /still running: [\w-]+: whole by pid 4001/.test(x)));
    await pause(5);
    ticket(e.scratch, 'pack', 4002);
    await pause(5);
    e.end(4001);
    await until('the waiting run goes first', () => e.said.some((x) => /go first \(pid 4002\)/.test(x)));
    e.end(4002);
    (await w).release();
  });

  await test('a Minecraft client outside the slots: no turn, run or build starts, nothing is held, and slots says so', async () => {
    const e = setUp([java(5001, CLIENT)]);
    await assert.rejects(whole(e, 'now', { wait: undefined, noWait: true }), /the author's game is open \(pid 5001\)/);
    const w = whole(e, 'later');
    await until('it says so', () => e.said.some((x) => /game is open/.test(x)));
    assert.deepStrictEqual(locksIn(e.scratch), []);
    for (const k of ['pack', 'bare', 'build']) await assert.rejects(run(e, k, { wait: undefined, noWait: true }), /the author's game is open/, k);
    assert.match(s.status(e.scratch, e.deps), /^EVERYTHING STANDS STILL: the author's game is open \(pid 5001, since [\d:]+\)[^]*waiting for the whole computer: pid \d+ \(later\)/);
    e.end(5001);
    (await w).release();
    // one that opens while a turn collects makes it give the slots back
    e.list.push(node(4001));
    lock(e.scratch, 'pack-1', 4001);
    const w2 = whole(e, 'again');
    await until('it collects', () => locksIn(e.scratch).filter((l) => l.whole).length === ALL.length - 1);
    e.list.push(java(5002, 'java -jar x.jar --launchTarget neoforgeclientdev'));
    await until('it gives them back', () => !locksIn(e.scratch).some((l) => l.whole));
    e.end(5002);
    e.end(4001);
    (await w2).release();
    // a client that a slot's holder started, and a dedicated server, are not listed
    const locks = [{ slot: 'pack-1', toolPid: 4001 }];
    for (const c of ['javaw -Xmx8G -cp D:/PrismLauncher/jars/NewLaunch.jar org.prismlauncher.EntryPoint', 'java net.neoforged.fml.startup.Client']) assert.strictEqual(s.clientsOutside([java(6005, c)], []).length, 1, c);
    const procs = [node(4001), { pid: 6000, ppid: 4001, name: 'cmd.exe', cmd: 'cmd /c gradlew' }, java(6001, CLIENT, 6000), java(6002, 'java @libraries/net/neoforged/neoforge/21.1.265/win_args.txt --launchTarget neoforgeserver'), java(6003, CLIENT, 6003)];
    assert.deepStrictEqual(s.clientsOutside(procs, locks).map((p) => p.pid), [6003]);
  });

  await test('an older script that holds a part and waits for the rest goes first: the turn gives its slots back', async () => {
    const e = setUp([node(4001), node(4002)]);
    lock(e.scratch, 'pack-1', 4001);
    lock(e.scratch, 'bare', 4002);
    const w = whole(e, 'quiet');
    await until('it collects', () => locksIn(e.scratch).filter((l) => l.whole).length === ALL.length - 2);
    ticket(e.scratch, 'pack', 4001); // the older script now wants a second slot
    await until('it gives them back', () => !locksIn(e.scratch).some((l) => l.whole));
    assert.match(e.said.join('\n'), /pid 4001 holds a slot and waits for another/);
    e.end(4001);
    e.end(4002);
    (await w).release();
  });

  await test('a run under a slot\'s holder, through a shell, is not held up by a turn', async () => {
    const e = setUp([node(4001), { pid: 4002, ppid: 4001, name: 'bash.exe', cmd: 'bash x.sh' }]);
    e.list[0].ppid = 4002;
    lock(e.scratch, 'pack-1', 4001);
    ticket(e.scratch, 'whole', 4001, Date.now() - 1000);
    (await run(e, 'bare', { wait: undefined, noWait: true })).release();
  });

  await test('a held server, and a run that would lack memory on an empty machine, do not make a turn idle the rest', async () => {
    const e = setUp([node(4001), node(4002)]);
    lock(e.scratch, 'pack-1', 4001, { command: 'hold' });
    const w = whole(e, 'quiet');
    await until('it waits for the hold', () => e.said.some((x) => /a held server is up/.test(x)));
    assert.strictEqual(locksIn(e.scratch).length, 1);
    (await run(e, 'build', { wait: undefined, noWait: true })).release();
    put(path.join(e.scratch, 'slots', 'queue', 'pack-000000000000001-4002-aaaaaa.json'), { toolPid: 4002, needGb: 40 });
    e.end(4001);
    (await w).release();
  });

  await test('a process that holds a slot cannot wait for another, nor take the whole computer', async () => {
    const e = setUp();
    e.deps.manyRuns = false;
    s.writeSettings(e.scratch, { packSlots: 1 });
    const h = await run(e);
    await assert.rejects(run(e), /holds a slot already and would wait for another .*headless-test\.js whole/);
    await assert.rejects(whole(e, 'x'), /already holds a slot/);
    h.release();
    (await run(e)).release();
    (await whole(e, 'x')).release();
  });

  await test('acquireAll refuses a program whose locks an older copy would drop, and a turn inside a turn', async () => {
    const e = setUp();
    await assert.rejects(s.acquireAll({ scratch: e.scratch }, { what: 'x' }, Object.assign({}, e.deps, { commandLine: 'node run.js' })), /headless-test\.js whole/);
    await assert.rejects(s.acquireAll({ scratch: e.scratch }, { what: 'x' }, Object.assign({}, e.deps, { env: { [s.WHOLE_ENV]: '1' } })), /already runs inside a whole turn/);
    assert.deepStrictEqual(fs.readdirSync(path.join(e.scratch, 'slots', 'queue')), []);
  });

  await test('--no-wait, a time-out and a stop while waiting leave no slot and no ticket behind', async () => {
    const e = setUp([node(4001)]);
    lock(e.scratch, 'pack-1', 4001);
    await assert.rejects(whole(e, 'x', { wait: undefined, noWait: true }), /not free now \(--no-wait\): still running/);
    await assert.rejects(whole(e, 'x', { wait: 0.001 }), /gave up waiting/);
    await assert.rejects(s.acquireAll({ scratch: e.scratch }, { what: 'x' }, Object.assign({}, e.deps, { stopped: () => true })), /stopped while it waited/);
    assert.deepStrictEqual(locksIn(e.scratch).map((l) => l.slot), ['pack-1']);
    assert.deepStrictEqual(fs.readdirSync(path.join(e.scratch, 'slots', 'queue')), []);
  });

  await test('a run inside a turn works in the turn\'s slots, three at most in three bare ones, and queues once the turn is over', async () => {
    const e = setUp();
    const t = await whole(e, 'measure');
    const inner = Object.assign({}, e, { deps: Object.assign({}, e.deps, { env: { [s.WHOLE_ENV]: t.id } }) });
    const a = await run(inner, 'bare');
    const b = await run(inner, 'bare');
    const c = await run(inner, 'bare');
    assert.deepStrictEqual([a.slot, b.slot, c.slot], ['bare', 'bare-2', 'bare-3']);
    await assert.rejects(run(inner, 'bare', { wait: undefined, noWait: true }), /every bare slot of this whole turn is in use/);
    c.release();
    a.update({ serverPid: 7001 });
    const l = locksIn(e.scratch).find((x) => x.slot === 'bare');
    assert.deepStrictEqual([l.whole, l.serverPid, l.started, l.reserveGb], [t.id, 7001, t.since, 2.75]);
    a.release();
    (await run(inner, 'bare', { wait: undefined, noWait: true })).release();
    t.release();
    b.update({ serverPid: 7002 });
    const kept = locksIn(e.scratch);
    assert.deepStrictEqual(kept.map((x) => [x.slot, x.command, x.toolPid, x.serverPid, x.whole, x.borrower]), [['bare-2', 'run', process.pid, 7002, undefined, undefined]], 'a run that outlives its turn keeps its slot');
    b.release();
    assert.deepStrictEqual(locksIn(e.scratch), []);
    // the same when the turn's process was killed: the lock passes to the run, and the turn counts as ended
    e.list.push(node(4005));
    lock(e.scratch, 'bare', 4001, { command: 'whole', whole: '4001-x', borrower: 4005, borrowed: { command: 'run', what: 'inner' } });
    assert.deepStrictEqual(s.liveLocks(e.scratch, e.list, () => {}).map((x) => [x.slot, x.toolPid, x.what, x.whole]), [['bare', 4005, 'inner', undefined]]);
    e.end(4005);
    fs.utimesSync(s.lockFile(e.scratch, 'bare'), new Date(0), new Date(0));
    assert.deepStrictEqual(s.liveLocks(e.scratch, e.list, () => {}), []);
    const after = await run(inner, 'bare');
    assert.ok(!after.lock.whole);
    after.release();
  });

  // ---- a place for a program that isn't ours
  const WHAT = 'a place beside others for the ShipCoop run';
  const place = (e, opts = {}, want = {}) => s.acquireSlot(Object.assign({ scratch: e.scratch, wait: 1 }, opts), Object.assign({ kind: 'pack', command: 'hold', place: { minutes: 30 }, reserveGb: 8, what: WHAT }, want), e.deps);
  const NOW = { wait: undefined, noWait: true };

  await test('a place: its line gives --what word for word, runs and builds go on beside it, and its memory counts', async () => {
    const e = setUp();
    const p = await place(e);
    assert.match(s.status(e.scratch, e.deps), /pack-1 {2}place by pid \d+ since \d\d:\d\d UTC \(a place beside others for the ShipCoop run\), until \d\d:\d\d UTC/);
    assert.strictEqual(Date.parse(p.lock.until) - Date.parse(p.lock.started), 30 * 60000);
    const beside = [await run(e, 'pack', NOW), await run(e, 'build', NOW)];
    assert.strictEqual(beside[0].slot, 'pack-2');
    for (const h of beside) h.release();
    e.deps.freemem = () => 15; // enough for a run (3.5 and 4 to spare), not with the place's 8 to come
    await assert.rejects(run(e, 'pack', NOW), /memory: 15\.0 GB free, 8\.0 GB of it still to be taken/);
    p.release();
    (await run(e, 'pack', NOW)).release();
    e.deps.freemem = () => 11.9;
    await assert.rejects(place(e, NOW), /memory:/);
    await assert.rejects(place(e, {}, { reserveGb: 24 }), /can never fit/); // of 31, less 8 kept
    assert.strictEqual(queued(e.scratch, 'pack'), 0);
  });

  await test('a place and a whole turn: the turn waits without holding anything up, and no second place goes before it', async () => {
    const e = setUp();
    const p = await place(e);
    assert.strictEqual(p.lock.command, 'hold', 'what a whole turn of an older copy waits for without collecting');
    const w = whole(e, 'client run');
    await until('the turn waits', () => e.said.some((x) => /a place is held for another program \(pack-1: place/.test(x)));
    assert.strictEqual(locksIn(e.scratch).length, 1);
    await pause(5);
    const order = [];
    const second = place(e).then((h) => (order.push('place'), h));
    await until('the second place waits', () => e.said.some((x) => /waiting for a pack slot.*a whole-computer turn goes first/.test(x)));
    assert.strictEqual(queued(e.scratch, 'pack'), 0, 'it stands aside');
    for (const k of ['pack', 'build']) (await run(e, k, NOW)).release();
    p.release();
    const t = await w;
    order.push('whole');
    await pause(60);
    assert.deepStrictEqual(order, ['whole'], 'no place beside a whole turn');
    t.release();
    (await second).release();
    await assert.rejects(s.acquireSlot({ scratch: e.scratch }, { kind: 'pack', command: 'hold', place: { minutes: 1 }, reserveGb: 1 }, Object.assign({}, e.deps, { env: { [s.WHOLE_ENV]: '1' } })), /inside a whole turn/);
  });

  await test('a place waits in line like a run: behind an older run, before a newer one and before a newer whole turn', async () => {
    const e = setUp([node(4001), node(4002)]);
    ticket(e.scratch, 'pack', 4001, Date.now() - 1000);
    const p = place(e);
    await until('it is queued', () => queued(e.scratch, 'pack') === 2);
    assert.match(e.said.join('\n'), /1 run\(s\) ahead in the queue/);
    await pause(5);
    await assert.rejects(run(e, 'pack', NOW), /2 run\(s\) ahead in the queue/);
    const w = whole(e, 'quiet');
    await until('the turn lets both go first', () => e.said.some((x) => /2 waiting run\(s\) or build\(s\) go first/.test(x)));
    e.end(4001);
    (await p).release();
    (await w).release();
  });

  await test('a place never starts while a Minecraft client runs, whoever started it', async () => {
    const e = setUp([node(4001)]);
    lock(e.scratch, 'bare', 4001);
    for (const c of [java(5001, 'javaw -cp D:/PrismLauncher/jars/NewLaunch.jar org.prismlauncher.EntryPoint'), java(5001, CLIENT, 4001), java(5001, null)]) {
      e.list.push(c);
      await assert.rejects(place(e, NOW), /(a Minecraft client runs, or .*|the author's game is open) \(pid 5001/, String(c.cmd));
      e.end(5001);
    }
    e.list.push(java(5001, CLIENT));
    const p = place(e);
    await until('it waits', () => e.said.some((x) => /game is open/.test(x)));
    assert.strictEqual(locksIn(e.scratch).length, 1);
    e.end(5001);
    const h = await p;
    e.list.push(java(5002, CLIENT)); // one that opens later does not end it
    assert.strictEqual(locksIn(e.scratch).filter((l) => l.place).length, 1);
    h.release();
  });

  await test('a place whose process died is free, and one stopped while it waits leaves no slot and no ticket', async () => {
    const e = setUp([node(4001, 'node C:/x/tools/headless-test.js place --what x')]);
    lock(e.scratch, 'pack-1', 4001, { command: 'hold', place: true, reserveGb: 30 });
    await assert.rejects(run(e, 'pack', NOW), /memory/);
    await assert.rejects(s.acquireSlot({ scratch: e.scratch }, { kind: 'pack', command: 'hold', place: { minutes: 1 }, reserveGb: 8 }, Object.assign({}, e.deps, { stopped: () => true })), /stopped while it waited/);
    assert.strictEqual(queued(e.scratch, 'pack'), 0);
    e.end(4001);
    (await run(e, 'pack', NOW)).release();
    assert.deepStrictEqual(locksIn(e.scratch), []);
  });

  // ---- the command itself, in processes of its own. FAKE stands in for Windows' process list (and ps): every pid named
  // in a lock or ticket that is alive counts as this tool, so what else runs on this machine changes nothing.
  const FAKE = path.join(tmp(), 'fake.js');
  fs.writeFileSync(FAKE, `
require('os').freemem = () => 25 * 2 ** 30; require('os').totalmem = () => 31 * 2 ** 30;
const cp = require('child_process'); const fs = require('fs'); const path = require('path');
const real = cp.spawnSync; const dir = process.env.WHOLE_TEST_SLOTS;
cp.spawnSync = (cmd, args, o) => {
  if (cmd === 'tasklist') return { status: 0, stdout: '', stderr: '' };
  if (cmd !== 'powershell' && cmd !== 'ps') return real(cmd, args, o);
  const pids = new Set([process.pid]);
  for (const d of [dir, path.join(dir, 'queue')]) for (const f of fs.readdirSync(d).filter((x) => x.endsWith('.json'))) {
    try { pids.add(JSON.parse(fs.readFileSync(path.join(d, f), 'utf8')).toolPid); } catch (e) {}
  }
  const live = [...pids].filter((p) => { try { process.kill(p, 0); return true; } catch (e) { return false; } });
  const stdout = cmd === 'ps' ? live.map((p) => p + ' 1 1000 node headless-test.js').join('\\n') : JSON.stringify(live.map((p) => ({ ProcessId: p, ParentProcessId: 1, Name: 'node.exe', CommandLine: 'node headless-test.js', WorkingSetSize: 0 })));
  return { status: 0, stdout, stderr: '' };
};
`);
  const start = (scratch, args, command = 'whole') => {
    const c = spawn(process.execPath, ['--require', FAKE, path.join(__dirname, 'headless-test.js'), command, '--scratch', scratch, ...args], { env: Object.assign({}, process.env, { WHOLE_TEST_SLOTS: path.join(scratch, 'slots') }), stdio: ['ignore', 'pipe', 'pipe'] });
    c.text = '';
    c.stdout.on('data', (d) => (c.text += d));
    c.stderr.on('data', (d) => (c.text += d));
    c.done = new Promise((r) => c.on('close', r));
    return c;
  };
  const once = (text, re) => assert.strictEqual((text.match(re) || []).length, 1, text);

  await test('whole: one line when it holds everything, one when it lets go; its command runs in between and gives the exit code', async () => {
    const scratch = tmp(tempOutside);
    const code = `console.log('OLDER COPIES BUILD UNDER '+process.env.FAETOUCHED_BUILD_SLOT);const fs=require('fs');const n=fs.readdirSync(process.argv[1]).filter(f=>/(lock|build)\\.json$/.test(f)).length;require(process.argv[2]).withBuildSlot('b',a=>console.log('SLOTS '+n+' build args '+a),{scratch:process.argv[3],freemem:()=>20,totalmem:()=>31});process.exit(7)`;
    const c = start(scratch, ['--what', 'a test', '--minutes', '1', '--', process.execPath, '-e', code, path.join(scratch, 'slots'), path.join(__dirname, 'headless-slots.js'), scratch]);
    assert.strictEqual(await c.done, 7, c.text);
    once(c.text, /WHOLE COMPUTER HELD since .* for up to 1 min: a test/g);
    once(c.text, /WHOLE COMPUTER LET GO after .* its command ended \(exit code 7\)/g);
    assert.match(c.text, /OLDER COPIES BUILD UNDER whole/);
    assert.match(c.text, /HELD[^]*SLOTS 9 build args -Dfaetouched\.build=build-1[^]*LET GO/);
    assert.deepStrictEqual(locksIn(scratch), []);
    const bad = start(scratch, ['--what', 'x', '--minutes', '1', '--', 'no-such-program-here']);
    assert.strictEqual(await bad.done, 2);
    assert.match(bad.text, /LET GO .*could not start/);
    fs.writeFileSync(path.join(scratch, 'slots', 'x.cmd'), 'exit 0');
    const cmd = start(scratch, ['--what', 'x', '--minutes', '1', '--', path.join(scratch, 'slots', 'x.cmd')]);
    assert.strictEqual(await cmd.done, 2);
    assert.match(cmd.text, /LET GO .*could not start/);
    for (const args of [['--minutes', '1'], ['--what', 'x'], ['--what', 'x', '--minutes', '999'], ['--what', 'x', '--minutes', '1', '--']]) assert.strictEqual(await start(scratch, args).done, 2, args.join(' '));
  });

  // Whoever changes one of these breaks a script that nobody here sees. The text stands whole, so a word added at the end of
  // a row counts as a change too.
  await test('the words that scripts outside this repository read stay as they are', async () => {
    const scratch = tmp(tempOutside);
    const holder = start(scratch, ['--what', 'a flight', '--minutes', '5', '--', process.execPath, '-e', "console.log('TURN '+process.env.FAETOUCHED_WHOLE_TURN);setInterval(()=>{},1000)"]);
    let next = null;
    try {
      await until('its command runs', () => /TURN /.test(holder.text));
      assert.strictEqual(/TURN (.*)/.exec(holder.text)[1], locksIn(scratch)[0].whole, 'FAETOUCHED_WHOLE_TURN holds the turn that a command runs in');
      next = start(scratch, ['--what', 'the next', '--minutes', '7']);
      await until('the next one waits', () => queued(scratch, 'whole') === 1);
      const slots = start(scratch, [], 'slots');
      assert.strictEqual(await slots.done, 0, slots.text);
      const lines = slots.text.split(/\r?\n/);
      for (const n of ALL) assert.ok(lines.some((l) => new RegExp(`^  ${n} +whole by pid ${holder.pid} since \\d\\d:\\d\\d UTC \\(a flight \\(up to 5 min\\)\\)$`).test(l)), `${n}:\n${slots.text}`);
      assert.ok(lines.some((l) => l.startsWith(`  waiting for the whole computer: pid ${next.pid} (the next (up to 7 min)), `)), slots.text);
    } finally {
      for (const c of [next, holder]) if (c) c.kill('SIGKILL');
    }
    const e = setUp([java(6001, 'java -Xmx1G @libraries/net/neoforged/neoforge/21.1.268/win_args.txt nogui'), { ...java(6002, 'java net.minecraft.client.main.Main --assetIndex 17'), name: 'java.exe' }]);
    fs.writeFileSync(s.lockFile(e.scratch, 'bare'), '{');
    const shown = () => s.status(e.scratch, e.deps).split('\n');
    const calm = shown();
    assert.ok(calm.includes('  pack-1  free'), calm.join('\n'));
    assert.ok(calm.includes('  bare    being written'), calm.join('\n'));
    assert.ok(calm.some((l) => l.startsWith('  other NeoForge server pid 6001, ')), calm.join('\n'));
    assert.ok(calm.some((l) => l.startsWith('  a test client runs outside the slots: pid 6002 ')), calm.join('\n'));
    e.list.push(java(5001, CLIENT));
    assert.ok(shown()[0].startsWith('EVERYTHING STANDS STILL: '), shown().join('\n'));
  });

  await test('whole: at its time limit and at its stop file it ends the command, with what that started, and lets go', async () => {
    for (const by of ['time', 'file']) {
      const scratch = tmp(tempOutside);
      const pidFile = path.join(scratch, 'slots', 'grandchild.txt');
      const code = `const g=require('child_process').spawn(process.execPath,['-e','setInterval(()=>{},1000)'],{stdio:'ignore',detached:process.platform==='win32'});require('fs').writeFileSync(process.argv[1],String(g.pid));setInterval(()=>{},1000)`;
      const c = start(scratch, ['--what', by, '--minutes', by === 'time' ? '0.2' : '5', '--', process.execPath, '-e', code, pidFile]);
      await until('the command runs', () => fs.existsSync(pidFile) && fs.readFileSync(pidFile, 'utf8'));
      const grandchild = Number(fs.readFileSync(pidFile, 'utf8'));
      if (by === 'file') fs.writeFileSync(/create (.*\.stop)\)/.exec(c.text)[1], '');
      assert.strictEqual(await c.done, 1, c.text);
      once(c.text, by === 'time' ? /LET GO .* its 0\.2 min are over/g : /LET GO .* its stop file appeared/g);
      assert.throws(() => process.kill(grandchild, 0), 'what the command started has ended');
      assert.deepStrictEqual(fs.readdirSync(path.join(scratch, 'slots')).filter((f) => /lock|build|stop/.test(f)), []);
    }
  });

  await test('client: two run at once, a third is told why not; a killed one leaves its slots to the other, and a stop file ends that', async () => {
    const scratch = tmp(tempOutside);
    const play = (name, more = []) => start(scratch, ['--what', name, '--minutes', '5', '--gb', '0.1', '--folder', path.join(scratch, name), ...more, '--', process.execPath, '-e', `console.log('IN A TURN OF '+process.env.FAETOUCHED_CLIENT_TURN);setTimeout(()=>{},30000)`], 'client');
    const a = play('a');
    await until('the first holds', () => /IN A TURN/.test(a.text));
    once(a.text, /CLIENT TURN HELD since .* for up to 5 min: a \(to end it early, create .*client-\d+\.stop\)/g);
    assert.match(a.text, /IN A TURN OF 0\.1/);
    const b = play('b');
    await until('the second holds', () => /IN A TURN/.test(b.text));
    const c = play('c', ['--no-wait']);
    assert.strictEqual(await c.done, 2, c.text);
    assert.match(c.text, /2 test clients run, and no more may at once/);
    assert.deepStrictEqual([...new Set(locksIn(scratch).map((l) => l.toolPid))].sort(), [a.pid, b.pid].sort());
    a.kill('SIGKILL');
    await until('the second has all slots', () => {
      try {
        const l = locksIn(scratch);
        return l.length === ALL.length && l.every((x) => x.toolPid === b.pid);
      } catch (e) {
        return false; // being written
      }
    });
    fs.writeFileSync(/create (.*\.stop)\)/.exec(b.text)[1], '');
    assert.strictEqual(await b.done, 1, b.text);
    once(b.text, /CLIENT TURN LET GO .* its stop file appeared/g);
    assert.deepStrictEqual(locksIn(scratch), []);
  });

  await test('whole --first: the command goes before a turn that queued earlier', async () => {
    const scratch = tmp(tempOutside);
    const log = path.join(scratch, 'slots', 'turns.txt');
    const holder = start(scratch, ['--what', 'holds', '--minutes', '5']);
    await until('it holds', () => /HELD/.test(holder.text));
    const code = 'require("fs").appendFileSync(process.argv[1],process.argv[2])';
    const take = (what, more = []) => start(scratch, ['--what', what, '--minutes', '1', ...more, '--', process.execPath, '-e', code, log, `${what} `]);
    const usual = take('usual');
    await until('it waits', () => queued(scratch, 'whole') === 1);
    const chosen = take('chosen', ['--first']);
    await until('both wait', () => queued(scratch, 'whole') === 2);
    holder.kill('SIGKILL');
    assert.deepStrictEqual(await Promise.all([usual.done, chosen.done]), [0, 0], usual.text + chosen.text);
    assert.strictEqual(fs.readFileSync(log, 'utf8'), 'chosen usual ');
  });
  await test('whole: a killed holder leaves slots that the next one takes, and three started together take turns', async () => {
    const scratch = tmp(tempOutside);
    const dead = start(scratch, ['--what', 'dies', '--minutes', '5']);
    await until('it holds', () => /HELD/.test(dead.text));
    dead.kill('SIGKILL');
    await dead.done;
    assert.strictEqual(locksIn(scratch).length, s.ALL_SLOTS.length, 'nothing cleaned up after it');
    const log = path.join(scratch, 'slots', 'turns.txt');
    const code = `const fs=require('fs');fs.appendFileSync(process.argv[1],'in ');setTimeout(()=>fs.appendFileSync(process.argv[1],'out '),300)`;
    const three = [1, 2, 3].map((n) => start(scratch, ['--what', `taker ${n}`, '--minutes', '1', '--', process.execPath, '-e', code, log]));
    assert.deepStrictEqual(await Promise.all(three.map((c) => c.done)), [0, 0, 0], three.map((c) => c.text).join('\n'));
    assert.strictEqual(fs.readFileSync(log, 'utf8'), 'in out in out in out ');
    assert.deepStrictEqual(locksIn(scratch), []);
  });

  await test('place: one line when it begins and one when it ends, by time or stop file; a killed one frees its slot', async () => {
    const scratch = tmp(tempOutside);
    const args = (minutes, what = WHAT) => ['--what', what, '--minutes', minutes, '--memory', '1', '--wait', '1'];
    const timed = start(scratch, args('0.05'), 'place');
    assert.strictEqual(await timed.done, 0, timed.text);
    once(timed.text, /^PLACE HELD since \S+Z, until \S+Z: a place beside others for the ShipCoop run \(pack-1, 1 GB; to end it early, create .*\.stop\)$/gm);
    once(timed.text, /^PLACE LET GO after .* its 0\.05 min are over$/gm);
    assert.doesNotMatch(timed.text, /WHOLE COMPUTER/i);
    const byFile = start(scratch, args('5'), 'place');
    await until('it holds', () => /PLACE HELD/.test(byFile.text));
    assert.deepStrictEqual(locksIn(scratch).map((l) => [l.slot, l.what, l.reserveGb, l.place, l.command]), [['pack-1', WHAT, 1, true, 'hold']]);
    fs.writeFileSync(path.join(scratch, 'slots', `place-${byFile.pid}.stop`), '');
    assert.strictEqual(await byFile.done, 0, byFile.text);
    once(byFile.text, /LET GO .* its stop file appeared/g);
    assert.deepStrictEqual(fs.readdirSync(path.join(scratch, 'slots')).filter((f) => /lock|stop/.test(f)), []);
    const dead = start(scratch, args('5'), 'place');
    await until('it holds', () => /PLACE HELD/.test(dead.text));
    dead.kill('SIGKILL');
    await dead.done;
    assert.strictEqual(locksIn(scratch).length, 1, 'nothing cleaned up after it');
    const next = start(scratch, ['--what', 'after', '--minutes', '1', '--', process.execPath, '-e', '0']);
    assert.strictEqual(await next.done, 0, next.text);
    for (const bad of [['--what', 'x', '--minutes', '1'], ['--what', 'x', '--memory', '1'], ['--minutes', '1', '--memory', '1'], args('999'), args('1', 'the whole computer')]) assert.strictEqual(await start(scratch, bad, 'place').done, 2, bad.join(' '));
  });

  for (const d of roots) fs.rmSync(d, { recursive: true, force: true });
  console.log(`${passed} tests passed${failed ? `, ${failed} FAILED` : ''}`);
  process.exitCode = failed ? 1 : 0;
})();
