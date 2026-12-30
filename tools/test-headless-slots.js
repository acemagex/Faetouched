// Tests for tools/headless-slots.js (B-143): the slot lock, stale locks, the wait and its timeout, the queue, the cap,
// the memory rule with faked figures, and a race between two processes started at the same moment, with a control
// that turns the guards off and must see two holders. No server is started.
//   node tools/test-headless-slots.js
const assert = require('assert');
const fs = require('fs');
const { tempDir } = require('./temp.js');
const path = require('path');
const cp = require('child_process');
const { spawn, spawnSync } = cp;
// While caught is a list, what the tool starts is written down there and not started.
let caught = null;
cp.spawnSync = (cmd, args, opts) => {
  if (!caught) return spawnSync(cmd, args, opts);
  caught.push({ cmd, hidden: !!(opts && opts.windowsHide) });
  return { status: 0, stdout: '', stderr: '' };
};
const s = require('./headless-slots.js');

let passed = 0;
let failed = 0;
const roots = [];
const tmp = () => {
  const d = tempDir('slots-test-');
  roots.push(d);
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

const TOOL = 'node C:/x/tools/headless-test.js run --flat';
const SERVER = 'java -Xmx6G -Dfaetouched.slot=pack-1 @libraries/net/neoforged/neoforge/21.1.265/win_args.txt nogui';
const me = { pid: process.pid, name: 'node.exe', cmd: TOOL };
const quiet = () => {};
// A clock that moves only when the code under test sleeps.
function fakeClock(start = 1700000000000) {
  const c = { t: start, sleeps: 0 };
  c.now = () => c.t;
  c.sleep = async (ms) => {
    c.sleeps++;
    c.t += ms;
    if (c.onSleep) c.onSleep(c);
  };
  return c;
}
const roomy = { freemem: () => 20, totalmem: () => 31 };
// Files dated a minute back, so the code judges them by the process list (a file newer than the list is kept).
const backdate = (file, ms = 60000) => {
  const t = new Date(Date.now() - ms);
  fs.utimesSync(file, t, t);
};
function writeLock(scratch, slot, lock) {
  fs.mkdirSync(path.join(scratch, 'slots'), { recursive: true });
  fs.writeFileSync(s.lockFile(scratch, slot), JSON.stringify(Object.assign({ slot, command: 'run', toolPid: 999999991, serverPid: null, heapGb: 6, reserveGb: 7.5, started: '2026-12-13T01:00:00.000Z' }, lock)));
  backdate(s.lockFile(scratch, slot));
}

(async () => {
  await test('memory rule: budget and free memory, with faked figures (and controls that must refuse)', () => {
    // A server that holds its whole reserve, and one that has just started (half a GB so far).
    const grown = (slot) => ({ slot, reserveGb: 7.5, heldGb: 7.5 });
    const young = (slot) => ({ slot, reserveGb: 7.5, heldGb: 0.5 });
    // Nothing running, 19.2 free of 31.1 (the machine on 2026-12-12): a pack run fits.
    assert.strictEqual(s.memoryVerdict({ reserveGb: 7.5, locks: [], unmanaged: [], freeGb: 19.2, totalGb: 31.1 }).ok, true);
    // 15 GB free: enough beside a first server that has grown to its reserve (already out of the 15), but not beside
    // one that may still take 7 GB of those 15.
    assert.strictEqual(s.memoryVerdict({ reserveGb: 7.5, locks: [grown('pack-1')], unmanaged: [], freeGb: 15, totalGb: 31.1 }).ok, true);
    const v = s.memoryVerdict({ reserveGb: 7.5, locks: [young('pack-1')], unmanaged: [], freeGb: 15, totalGb: 31.1 });
    assert.strictEqual(v.ok, false);
    assert.match(v.why, /15\.0 GB free, 7\.0 GB of it still to be taken by servers and builds already running or starting/);
    // The same holds for an older copy's server, by the memory its process holds.
    assert.strictEqual(s.memoryVerdict({ reserveGb: 7.5, locks: [], unmanaged: [{ pid: 5, reserveGb: 7.5, heldGb: 0.5 }], freeGb: 15, totalGb: 31.1 }).ok, false);
    // Control: too little free memory.
    assert.match(s.memoryVerdict({ reserveGb: 7.5, locks: [], unmanaged: [], freeGb: 11, totalGb: 31.1 }).why, /11\.0 GB free: a 7\.5 GB server wants 11\.5 GB/);
    // The budget: three pack runs (22.5) fit 31.1 - 8; a fourth server (a bare one, 3.5) does not.
    assert.strictEqual(s.memoryVerdict({ reserveGb: 7.5, locks: [grown('pack-1'), grown('pack-2')], unmanaged: [], freeGb: 30, totalGb: 31.1 }).ok, true);
    const b = s.memoryVerdict({ reserveGb: 3.5, locks: [grown('pack-1'), grown('pack-2'), grown('pack-3')], unmanaged: [], freeGb: 30, totalGb: 31.1 });
    assert.strictEqual(b.ok, false);
    assert.match(b.why, /over the budget of 23\.1 GB/);
    // An older copy's server counts in the budget too.
    assert.strictEqual(s.memoryVerdict({ reserveGb: 7.5, locks: [grown('pack-1'), grown('pack-2')], unmanaged: [{ pid: 5, reserveGb: 7.5, heldGb: 7.5 }], freeGb: 30, totalGb: 31.1 }).ok, false);
    // heldGb reads a lock's server from the process list.
    assert.strictEqual(s.heldGb([{ pid: 7, memGb: 2.5 }], 7), 2.5);
    assert.strictEqual(s.heldGb([{ pid: 7, memGb: 2.5 }], null), 0);
  });

  await test('servers of older copies are found by command line, with their heaps', () => {
    assert.strictEqual(s.xmxGb('java -Xmx6G @x'), 6);
    assert.strictEqual(s.xmxGb('java -Xmx3072m @x'), 3);
    assert.strictEqual(s.xmxGb('java @x'), null);
    const procs = [
      { pid: 10, name: 'java.exe', cmd: 'java -Xmx4G @libraries/net/neoforged/neoforge/21.1.265/win_args.txt nogui' },
      { pid: 11, name: 'java.exe', cmd: SERVER },
      { pid: 12, name: 'java.exe', cmd: 'java -Xmx12G -cp x net.neoforged.fml.startup.Client --assetIndex 17' },
      { pid: 13, name: 'java.exe', cmd: 'java -Xmx6G @libraries/net/neoforged/neoforge/21.1.265/win_args.txt nogui' },
    ];
    assert.deepStrictEqual(s.unmanagedServers(procs, [{ serverPid: 13 }]), [{ pid: 10, reserveGb: 4 + s.NONHEAP_GB, heldGb: 0 }]);
  });

  await test('stale locks are cleared; live ones and unreadable command lines are kept', () => {
    const scratch = tmp();
    const notes = [];
    writeLock(scratch, 'pack-1', { toolPid: 999999991 }); // gone
    writeLock(scratch, 'pack-2', { toolPid: process.pid }); // alive, but now another program (pid reuse)
    writeLock(scratch, 'pack-3', { toolPid: 4242 }); // alive and this tool
    writeLock(scratch, 'bare', { toolPid: 999999992, serverPid: 4343 }); // its tool is gone, its server is not
    const procs = [
      { pid: process.pid, name: 'node.exe', cmd: 'node some-other-script.js' },
      { pid: 4242, name: 'node.exe', cmd: TOOL },
      { pid: 4343, name: 'java.exe', cmd: SERVER },
    ];
    const live = s.liveLocks(scratch, procs, (x) => notes.push(x));
    assert.deepStrictEqual(live.map((l) => l.slot).sort(), ['bare', 'pack-3']);
    assert.strictEqual(fs.existsSync(s.lockFile(scratch, 'pack-1')), false);
    assert.strictEqual(fs.existsSync(s.lockFile(scratch, 'pack-2')), false);
    assert.strictEqual(notes.length, 2);
    assert.match(notes.join('\n'), /removed a stale lock on slot pack-1/);
    // A process whose command line can't be read counts as running: the safe side.
    writeLock(scratch, 'pack-1', { toolPid: 5555 });
    assert.ok(s.liveLocks(scratch, [{ pid: 5555, name: 'node.exe', cmd: null }], quiet).some((l) => l.slot === 'pack-1'));
  });

  await test('a held slot: --no-wait fails at once naming the holder; the wait gives up at its timeout', async () => {
    const scratch = tmp();
    writeLock(scratch, 'bare', { toolPid: 4242, what: 'run --bare heddle.jar' });
    writeLock(scratch, 'bare-2', { toolPid: 4242, what: 'run --bare qualia.jar' });
    writeLock(scratch, 'bare-3', { toolPid: 4242, what: 'run --bare knack.jar' });
    const procs = () => [me, { pid: 4242, name: 'node.exe', cmd: TOOL }];
    const c = fakeClock();
    const deps = Object.assign({ processes: procs, now: c.now, sleep: c.sleep, log: quiet }, roomy);
    await assert.rejects(s.acquireSlot({ scratch, noWait: true }, { kind: 'bare', command: 'run', heapGb: 2 }, deps), /no bare slot now \(--no-wait\): every bare slot is taken \(.*bare: run by pid 4242 .*run --bare heddle\.jar/);
    assert.strictEqual(c.sleeps, 0);
    const said = [];
    await assert.rejects(s.acquireSlot({ scratch, wait: 1 }, { kind: 'bare', command: 'run', heapGb: 2 }, Object.assign({}, deps, { log: (x) => said.push(x) })), /gave up waiting for a bare slot after 1 min/);
    assert.strictEqual(c.sleeps, 12); // 60 s in 5 s polls
    assert.match(said[0], /waiting for a bare slot \(up to 1 min, 0 s so far\): every bare slot is taken/);
    assert.strictEqual(said.length, 1, 'says it once while nothing changes');
    assert.deepStrictEqual(fs.readdirSync(path.join(scratch, 'slots', 'queue')), [], 'the waiter leaves the queue');
  });

  await test('a waiting run takes the slot once its holder is done, and releasing frees it', async () => {
    const scratch = tmp();
    writeLock(scratch, 'pack-1', { toolPid: 4242 });
    let holderAlive = true;
    const procs = () => [me, ...(holderAlive ? [{ pid: 4242, name: 'node.exe', cmd: TOOL }] : [])];
    const c = fakeClock();
    c.onSleep = (k) => {
      if (k.sleeps === 3) holderAlive = false; // the holder ends (killed: its lock stays behind, stale)
    };
    fs.writeFileSync(path.join(scratch, 'settings.json'), JSON.stringify({ packSlots: 1 }));
    const notes = [];
    const h = await s.acquireSlot({ scratch }, { kind: 'pack', command: 'run', heapGb: 6, what: 'run --test-world C1' }, Object.assign({ processes: procs, now: c.now, sleep: c.sleep, log: (x) => notes.push(x) }, roomy));
    assert.strictEqual(h.slot, 'pack-1');
    assert.strictEqual(c.sleeps, 3);
    assert.ok(notes.some((n) => /removed a stale lock on slot pack-1/.test(n)), notes.join('\n'));
    assert.ok(notes.some((n) => /slot pack-1 taken after waiting 15 s/.test(n)), notes.join('\n'));
    const lock = JSON.parse(fs.readFileSync(s.lockFile(scratch, 'pack-1'), 'utf8'));
    assert.strictEqual(lock.toolPid, process.pid);
    assert.strictEqual(lock.what, 'run --test-world C1');
    h.update({ serverPid: 777 });
    assert.strictEqual(JSON.parse(fs.readFileSync(s.lockFile(scratch, 'pack-1'), 'utf8')).serverPid, 777);
    h.release();
    assert.strictEqual(fs.existsSync(s.lockFile(scratch, 'pack-1')), false);
    // A release never removes a lock someone else holds now.
    writeLock(scratch, 'pack-1', { toolPid: 4242 });
    h.release();
    assert.strictEqual(fs.existsSync(s.lockFile(scratch, 'pack-1')), true);
  });

  await test('the cap, the next free slot, the queue order, and memory as a reason to wait', async () => {
    const scratch = tmp();
    const procs = () => [me, { pid: 4242, name: 'node.exe', cmd: TOOL }];
    const deps = Object.assign({ processes: procs, log: quiet }, roomy);
    writeLock(scratch, 'pack-1', { toolPid: 4242 });
    // Three slots by default: the next free one.
    const h = await s.acquireSlot({ scratch, noWait: true }, { kind: 'pack', command: 'run', heapGb: 6 }, deps);
    assert.strictEqual(h.slot, 'pack-2');
    h.release();
    // Capped at 1: pack-2 is no longer offered.
    s.writeSettings(scratch, { packSlots: 1 });
    await assert.rejects(s.acquireSlot({ scratch, noWait: true }, { kind: 'pack', command: 'run', heapGb: 6 }, deps), /every pack slot is taken/);
    assert.throws(() => s.writeSettings(scratch, { packSlots: 4 }), /from 1 to 3/);
    fs.writeFileSync(path.join(scratch, 'settings.json'), '{"packSlots": 0}');
    assert.throws(() => s.readSettings(scratch), /packSlots is a whole number from 1 to 3/);
    s.writeSettings(scratch, { packSlots: 3 });
    // An older waiter (alive) goes first, even with a slot free.
    fs.mkdirSync(path.join(scratch, 'slots', 'queue'), { recursive: true });
    fs.writeFileSync(path.join(scratch, 'slots', 'queue', 'pack-000000000000001-4242-aaaaaa.json'), JSON.stringify({ toolPid: 4242, what: 'run C2' }));
    await assert.rejects(s.acquireSlot({ scratch, noWait: true }, { kind: 'pack', command: 'run', heapGb: 6 }, deps), /1 run\(s\) ahead in the queue for a pack slot \(pid 4242, run C2\)/);
    // A waiter that has gone is dropped from the queue.
    fs.writeFileSync(path.join(scratch, 'slots', 'queue', 'pack-000000000000001-4242-aaaaaa.json'), JSON.stringify({ toolPid: 999999993 }));
    backdate(path.join(scratch, 'slots', 'queue', 'pack-000000000000001-4242-aaaaaa.json'));
    const h2 = await s.acquireSlot({ scratch, noWait: true }, { kind: 'pack', command: 'run', heapGb: 6 }, deps);
    assert.strictEqual(h2.slot, 'pack-2');
    h2.release();
    // Memory: a free slot, but not enough free memory.
    await assert.rejects(s.acquireSlot({ scratch, noWait: true }, { kind: 'pack', command: 'run', heapGb: 6 }, Object.assign({}, deps, { freemem: () => 9 })), /memory: 9\.0 GB free, 7\.5 GB of it still to be taken.*: a 7\.5 GB server wants 11\.5 GB .*held: pack-1/);
    // The bare slot is apart from the pack slots.
    const hb = await s.acquireSlot({ scratch, noWait: true }, { kind: 'bare', command: 'run', heapGb: 2 }, deps);
    assert.strictEqual(hb.slot, 'bare');
    hb.release();
    // A bare server is booked at its heap and what one was measured to take beside it, a pack server at its own figure.
    const booked = async (kind, heapGb) => {
      const x = await s.acquireSlot({ scratch, noWait: true }, { kind, command: 'run', heapGb }, deps);
      x.release();
      return x.lock.reserveGb;
    };
    assert.deepStrictEqual([await booked('bare', 1), await booked('bare', 2), await booked('pack', 6)], [1.75, 2.75, 7.5]);
    // Processes that can't be listed: refused, never taken as "nothing runs".
    await assert.rejects(s.acquireSlot({ scratch, noWait: true }, { kind: 'bare', command: 'run', heapGb: 2 }, Object.assign({}, deps, { processes: () => { throw new Error('Get-CimInstance failed'); } })), /Get-CimInstance failed/);
  });

  await test('three bare runs hold three slots with ports of their own; a fourth waits', async () => {
    const scratch = tmp();
    const deps = Object.assign({ processes: () => [me], log: quiet }, roomy);
    const want = { kind: 'bare', command: 'run', heapGb: 2 };
    const a = await s.acquireSlot({ scratch, noWait: true }, want, deps);
    const b = await s.acquireSlot({ scratch, noWait: true }, want, deps);
    const d = await s.acquireSlot({ scratch, noWait: true }, want, deps);
    assert.deepStrictEqual([a.slot, b.slot, d.slot], ['bare', 'bare-2', 'bare-3']);
    assert.strictEqual(new Set([a.server, b.server, d.server]).size, 3);
    assert.ok(s.BARE_SLOTS.every((n) => s.SLOT_PORTS[n]));
    const ports = Object.values(s.SLOT_PORTS);
    assert.strictEqual(new Set(ports).size, ports.length);
    assert.ok(!ports.includes(25565) && !ports.includes(25575), 'not the game\'s own port or its rcon port');
    await assert.rejects(s.acquireSlot({ scratch, noWait: true }, want, deps), /every bare slot is taken/);
    a.release();
    b.release();
    d.release();
  });

  // ---- build slots (INF-4)
  const BUILD = 'node C:/x/tools/suite.js check';
  const build = { kind: 'build', command: 'build', reserveGb: s.BUILD_RESERVE_GB, keepFreeGb: s.BUILD_KEEP_FREE_GB, tool: 'suite.js', what: 'gradle build' };
  const builder = { pid: process.pid, name: 'node.exe', cmd: BUILD };

  await test('builds: three at most, each lock kept while its own tool runs and dropped after', () => {
    const scratch = tmp();
    const deps = Object.assign({ processes: () => [builder], log: quiet }, roomy);
    const held = [1, 2, 3].map(() => s.acquireSlotSync({ scratch, noWait: true }, build, deps));
    assert.deepStrictEqual(held.map((h) => h.slot), s.BUILD_SLOTS);
    assert.throws(() => s.acquireSlotSync({ scratch, noWait: true }, build, deps), /every build slot is taken/);
    for (const h of held) backdate(h.lockFile);
    assert.strictEqual(s.liveLocks(scratch, [builder], quiet).length, 3);
    // The pid now runs another script: the build is over.
    assert.strictEqual(s.liveLocks(scratch, [{ ...builder, cmd: 'node C:/x/other.js' }], quiet).length, 0);
  });

  await test('builds and servers share one memory rule', async () => {
    const at = (freeGb, scratch = tmp()) => ({ scratch, deps: Object.assign({}, roomy, { processes: () => [builder, { ...me, pid: 4242 }], log: quiet, freemem: () => freeGb }) });
    const low = at(4.4);
    assert.throws(() => s.acquireSlotSync({ scratch: low.scratch, noWait: true }, build, low.deps), /memory: 4\.4 GB free: a 2\.5 GB build wants 4\.5 GB \(2\.0 GB left over\)/);
    // The control: a tenth more and it starts. Then a second one may not count on the memory the first has yet to take.
    const enough = at(4.5);
    s.acquireSlotSync({ scratch: enough.scratch, noWait: true }, build, enough.deps).release();
    const two = at(6.9);
    const first = s.acquireSlotSync({ scratch: two.scratch, noWait: true }, build, two.deps);
    assert.throws(() => s.acquireSlotSync({ scratch: two.scratch, noWait: true }, build, two.deps), /2\.5 GB of it still to be taken by servers and builds/);
    first.release();
    // A starting server's growth holds a build back, and a starting build's holds a server back.
    const server = at(11);
    writeLock(server.scratch, 'pack-1', { toolPid: 4242 });
    assert.throws(() => s.acquireSlotSync({ scratch: server.scratch, noWait: true }, build, server.deps), /7\.5 GB of it still to be taken/);
    const other = at(13);
    const b = s.acquireSlotSync({ scratch: other.scratch, noWait: true }, build, other.deps);
    await assert.rejects(s.acquireSlot({ scratch: other.scratch, noWait: true }, { kind: 'pack', command: 'run', heapGb: 6 }, other.deps), /2\.5 GB of it still to be taken/);
    b.release();
  });

  await test('a queued run from an older copy, which knows only the first bare slot, holds nobody back while that is taken', () => {
    const scratch = tmp();
    const q = path.join(scratch, 'slots', 'queue');
    fs.mkdirSync(q, { recursive: true });
    fs.writeFileSync(path.join(q, `bare-${String(Date.now() - 60000).padStart(15, '0')}-4242-aaaaaa.json`), JSON.stringify({ toolPid: 4242 }));
    const deps = Object.assign({}, roomy, { processes: () => [builder, me, { ...me, pid: 4242 }], log: quiet });
    const bare = { kind: 'bare', reserveGb: 3.5, command: 'run', what: 'x' };
    assert.throws(() => s.acquireSlotSync({ scratch, noWait: true }, bare, deps), /1 run\(s\) ahead/, 'it can take the free first slot');
    writeLock(scratch, 'bare', { toolPid: 4242, reserveGb: 0 });
    s.acquireSlotSync({ scratch, noWait: true }, build, deps).release();
    const h = s.acquireSlotSync({ scratch, noWait: true }, bare, deps);
    assert.strictEqual(h.slot, 'bare-2');
    h.release();
  });

  await test('a queued run that knows two bare slots holds nobody back while both are taken; one that knows all three does', () => {
    const scratch = tmp();
    const q = path.join(scratch, 'slots', 'queue');
    fs.mkdirSync(q, { recursive: true });
    const older = path.join(q, `bare-${String(Date.now() - 60000).padStart(15, '0')}-4242-aaaaaa.json`);
    const deps = Object.assign({}, roomy, { processes: () => [me, { ...me, pid: 4242 }], log: quiet });
    const take = (d = deps) => s.acquireSlotSync({ scratch, noWait: true }, { kind: 'bare', reserveGb: 1.75, command: 'run', what: 'x' }, d);
    fs.writeFileSync(older, JSON.stringify({ toolPid: 4242, needGb: 5.75 }));
    writeLock(scratch, 'bare', { toolPid: 4242, reserveGb: 0 });
    assert.throws(() => take(), /1 run\(s\) ahead/, 'it can take the free second slot');
    writeLock(scratch, 'bare-2', { toolPid: 4242, reserveGb: 0 });
    const h = take();
    assert.strictEqual(h.slot, 'bare-3');
    h.release();
    fs.writeFileSync(older, JSON.stringify({ toolPid: 4242, needGb: 5.75, slots: 3 }));
    assert.throws(() => take(), /1 run\(s\) ahead/, 'it can take the free third slot');
    fs.rmSync(older);
    let ticket = null;
    const looking = () => {
      ticket = JSON.parse(fs.readFileSync(path.join(q, fs.readdirSync(q)[0]), 'utf8'));
      return deps.processes();
    };
    take({ ...deps, processes: looking }).release();
    assert.strictEqual(ticket.slots, 3, 'a ticket says how many slots its copy knows');
  });

  await test('a build whose tool was killed keeps its slot while its Gradle runs', () => {
    const scratch = tmp();
    const h = s.acquireSlotSync({ scratch, noWait: true }, build, Object.assign({ processes: () => [builder], log: quiet }, roomy));
    backdate(h.lockFile);
    const gradle = (slot) => ({ pid: 77, ppid: 76, name: 'java.exe', cmd: `java -jar gradle-wrapper.jar -Dfaetouched.build=${slot} build`, memGb: 1 });
    assert.strictEqual(s.liveLocks(scratch, [gradle('build-1')], quiet).length, 1);
    assert.strictEqual(s.liveLocks(scratch, [gradle('build-12')], quiet).length, 0);
  });

  await test('a build gives way to a server run waiting for memory that builds hold, and to no other', () => {
    const at = (age, ticket, freeGb, setUp = () => {}) => {
      const scratch = tmp();
      const q = path.join(scratch, 'slots', 'queue');
      fs.mkdirSync(q, { recursive: true });
      const gradle = { pid: 77, ppid: 4343, name: 'java.exe', cmd: 'java -Dfaetouched.build=build-1', memGb: 2.5 };
      fs.writeFileSync(s.lockFile(scratch, 'build-1'), JSON.stringify({ slot: 'build-1', build: true, tool: 'suite.js', toolPid: 4343, reserveGb: 2.5 }));
      fs.writeFileSync(path.join(q, `pack-${String(Date.now() - age).padStart(15, '0')}-4242-aaaaaa.json`), JSON.stringify({ toolPid: 4242, ...ticket }));
      setUp(scratch);
      return () => s.acquireSlotSync({ scratch, noWait: true }, build, Object.assign({}, roomy, { processes: () => [builder, gradle, { ...me, pid: 4242 }], log: quiet, freemem: () => freeGb })).release();
    };
    // It needs 11.5 GB and has 10; the running build holds 2.5.
    assert.throws(at(60000, { needGb: 11.5 }, 10), /an older server run goes first \(pid 4242/);
    assert.throws(at(60000, {}, 10), /an older server run/, 'a ticket from an older copy');
    at(-60000, { needGb: 11.5 }, 10)(); // it came later
    at(60000, { needGb: 11.5 }, 8)(); // it would not fit without the build either
    at(60000, { needGb: 11.5 }, 20, (scratch) => ['pack-1', 'pack-2', 'pack-3'].forEach((n) => writeLock(scratch, n, { toolPid: 4242, reserveGb: 0 })))(); // it waits for a slot
  });

  await test('a build\'s memory is that of every Java under its tool, through cmd.exe', () => {
    const procs = [{ pid: 1, ppid: 0, name: 'node.exe', memGb: 0.1 }, { pid: 4, ppid: 3, name: 'java.exe', memGb: 1 }, { pid: 3, ppid: 2, name: 'java.exe', memGb: 0.2 },
      { pid: 2, ppid: 1, name: 'cmd.exe', memGb: 0.01 }, { pid: 9, ppid: 8, name: 'java.exe', memGb: 7 }];
    assert.strictEqual(s.treeGb(procs, [1]), 1.2);
  });

  await test('withBuildSlot: waits for memory, frees the slot after a failure, takes none inside another or without a test folder', () => {
    const scratch = tmp();
    const locks = () => (fs.existsSync(path.join(scratch, 'slots')) ? fs.readdirSync(path.join(scratch, 'slots')).filter((f) => f.endsWith('.build.json')) : []);
    const env = {};
    let free = 1;
    let slept = 0;
    const self = { ...builder, cmd: 'node C:/x/tools/test-headless-slots.js' }; // withBuildSlot names the running script
    const deps = { scratch, env, processes: () => [self], log: quiet, totalmem: () => 31, freemem: () => free, sleepSync: () => { slept++; free = 20; } };
    // No marker: a clone where no test server was set up. Nothing is written.
    assert.deepStrictEqual(s.withBuildSlot('x', () => locks(), deps), []);
    assert.deepStrictEqual(fs.readdirSync(scratch), []);
    fs.writeFileSync(path.join(scratch, '.faetouched-headless'), '');
    const inside = s.withBuildSlot('x', () => [locks(), env.FAETOUCHED_BUILD_SLOT, s.withBuildSlot('y', () => locks(), deps)], deps);
    assert.deepStrictEqual(inside, [['build-1.build.json'], 'build-1', ['build-1.build.json']]);
    assert.strictEqual(slept, 1);
    assert.deepStrictEqual(s.withBuildSlot('x', (mark) => mark, deps), ['-Dfaetouched.build=build-1']);
    assert.throws(() => s.withBuildSlot('x', () => { throw new Error('gradle broke'); }, deps), /gradle broke/);
    assert.deepStrictEqual([locks(), env], [[], {}]);
  });

  await test('withBuildSlot, keep: many short builds share one place for as long as a full build takes, then queue again', () => {
    const scratch = tmp();
    fs.writeFileSync(path.join(scratch, '.faetouched-headless'), '');
    const dir = path.join(scratch, 'slots');
    const locks = () => (fs.existsSync(dir) ? fs.readdirSync(dir).filter((f) => f.endsWith('.build.json')) : []);
    const env = {};
    let t = 1e12;
    let lists = 0;
    const self = { ...builder, cmd: 'node C:/x/tools/test-headless-slots.js' };
    const deps = { scratch, env, keep: true, javaw: () => [], now: () => t, processes: () => { lists++; return [self]; }, log: quiet, totalmem: () => 31, freemem: () => 20, sleepSync: () => {} };
    s.withBuildSlot('x', () => {}, deps);
    const asked = lists;
    assert.deepStrictEqual([locks(), env], [['build-1.build.json'], {}], 'kept between two builds, and a child started then is told of no slot');
    const first = fs.readFileSync(path.join(dir, 'build-1.build.json'), 'utf8');
    t += s.KEEP_MS - 1;
    assert.deepStrictEqual(s.withBuildSlot('x', (mark) => mark, deps), ['-Dfaetouched.build=build-1']);
    assert.strictEqual(lists, asked, 'the second build asked for nothing');
    t += 1;
    s.withBuildSlot('x', () => assert.notStrictEqual(fs.readFileSync(path.join(dir, 'build-1.build.json'), 'utf8'), first), deps);
    assert.ok(lists > asked, 'its time over, it took its place in the queue again');
    s.withBuildSlot('x', () => { t += s.KEEP_MS; }, deps);
    assert.deepStrictEqual(locks(), [], 'given back at once after the build in which its time ran out');
    s.withBuildSlot('x', () => {}, deps);
    assert.throws(() => s.withBuildSlot('x', () => { throw new Error('gradle broke'); }, deps), /gradle broke/);
    assert.deepStrictEqual(locks(), []);
    s.withBuildSlot('x', () => {}, deps);
    s.withBuildSlot('x', () => {}, { ...deps, keep: false });
    assert.deepStrictEqual(locks(), [], 'a call without keep ends it');
    // The process ends with a slot still kept.
    s.withBuildSlot('x', () => {}, deps);
    const mine = process.listeners('exit').filter((f) => f.name === 'dropKept' || (f.listener && f.listener.name === 'dropKept'));
    assert.strictEqual(mine.length, 1);
    mine[0]();
    assert.deepStrictEqual(locks(), []);
  });

  await test('a holder whose programs use no processor time is named; one that works, a held server, a place and a whole turn are not', () => {
    const scratch = tmp();
    const t0 = Date.now();
    writeLock(scratch, 'build-1', { command: 'build', build: true, tool: 'stint-mutants.js', what: 'eight planted faults', toolPid: 50 });
    writeLock(scratch, 'pack-1', { toolPid: 60 });
    writeLock(scratch, 'pack-2', { command: 'hold', toolPid: 70 });
    writeLock(scratch, 'pack-3', { command: 'hold', place: true, toolPid: 80 });
    writeLock(scratch, 'bare', { command: 'whole', whole: 'w', toolPid: 90 });
    const cpu = { gradle: 100, test: 40, server: 10, stranger: 0 };
    const born = t0 - 1e6;
    const procs = () => [
      { pid: 50, ppid: 1, name: 'node.exe', cmd: 'node C:/x/tools/stint-mutants.js', cpu: 1, born },
      { pid: 51, ppid: 50, name: 'java.exe', cmd: 'java -Dfaetouched.build=build-1', cpu: cpu.gradle, born },
      ...(cpu.test === null ? [] : [{ pid: 52, ppid: 51, name: 'java.exe', cmd: 'java worker', cpu: cpu.test, born }]),
      { pid: 53, ppid: 50, name: 'java.exe', cmd: 'java', cpu: (cpu.stranger += 1000), born: born - 5 }, // older than its "parent": another's
      { pid: 60, ppid: 1, name: 'node.exe', cmd: TOOL, cpu: 1, born }, { pid: 61, ppid: 60, name: 'java.exe', cmd: SERVER, cpu: cpu.server, born },
      ...[70, 80, 90].map((pid) => ({ pid, ppid: 1, name: 'node.exe', cmd: TOOL, cpu: 1, born })),
    ];
    const look = (min) => s.liveLocks(scratch, procs(), quiet, t0 + min * 60000);
    const named = (locks) => locks.filter((l) => /SEEMS TO HANG/.test(s.describeLock(l))).map((l) => l.slot);
    assert.deepStrictEqual(named(look(0)), []);
    cpu.server += 30;
    assert.deepStrictEqual(named(look(9)), []);
    cpu.gradle += 2; // a hung Java program ticks a little
    cpu.server += 30;
    const at11 = look(11);
    assert.deepStrictEqual(named(at11), ['build-1']);
    assert.match(s.describeLock(at11.find((l) => l.slot === 'build-1')), /no processor time for 11 min/);
    cpu.test = null; // one of its programs ended: it goes on
    assert.deepStrictEqual(named(look(12)), []);
    cpu.gradle += 60;
    assert.deepStrictEqual(named(look(22)), ['pack-1'], 'the build works again, the server now stands still');
    writeLock(scratch, 'pack-1', { toolPid: 60, started: '2026-12-13T02:00:00.000Z' });
    assert.deepStrictEqual(named(look(23)), [], 'a new run in the same slot starts afresh');
  });

  await test('slots says first which holder seems to hang', () => {
    const scratch = tmp();
    writeLock(scratch, 'build-2', { command: 'build', build: true, tool: 'x.js', what: 'a hung test', toolPid: 50 });
    const procs = [{ pid: 50, ppid: 1, name: 'node.exe', cmd: 'node x.js', cpu: 1, born: Date.now() - 1e7 }];
    s.liveLocks(scratch, procs, quiet, Date.now() - 23 * 60000);
    assert.match(s.status(scratch, { processes: () => procs, log: quiet, ...roomy }), /^SEEMS TO HANG: build-2: .*a hung test.*no processor time for 23 min/);
  });

  await test('a build past its time limit is ended with all it started, and nothing else is; one in time is left alone', () => {
    const scratch = tmp();
    fs.writeFileSync(path.join(scratch, '.faetouched-headless'), '');
    const java = path.join(scratch, process.platform === 'win32' ? 'java.exe' : 'java'); // Node under Java's name: only Java programs count as a build
    try {
      fs.linkSync(process.execPath, java);
    } catch (e) {
      fs.copyFileSync(process.execPath, java);
    }
    const alive = (pid) => { try { process.kill(pid, 0); return true; } catch (e) { return false; } };
    const pidFile = path.join(scratch, 'pid');
    const wait = 'setInterval(() => {}, 1000);';
    const hang = `const c = require('child_process').spawn(process.execPath, ['-e', '${wait}'], { stdio: 'inherit' }); require('fs').writeFileSync(process.argv[1], String(c.pid)); ${wait}`;
    const other = spawn(java, ['-e', wait, 'other'], { stdio: 'ignore' }); // this tool's own, without the slot's mark
    const deps = { scratch, env: {}, processes: () => [{ pid: process.pid, name: 'node.exe', cmd: 'node C:/x/tools/test-headless-slots.js' }], log: quiet, javaw: () => [], totalmem: () => 31, freemem: () => 20 };
    try {
      const t = Date.now();
      const r = s.withBuildSlot('x', (mark) => spawnSync(java, ['-e', hang, '--', pidFile, ...mark], { encoding: 'utf8', timeout: 90000 }), { ...deps, minutes: 0.05 });
      assert.ok(Date.now() - t < 80000, 'the limit ended it, not this test');
      assert.strictEqual(r.timedOut, true);
      assert.strictEqual(alive(Number(fs.readFileSync(pidFile, 'utf8'))), false, 'what it started is gone too');
      assert.strictEqual(alive(other.pid), true);
      assert.deepStrictEqual(fs.readdirSync(path.join(scratch, 'slots')).filter((f) => f.endsWith('.build.json')), []);
      const ok = s.withBuildSlot('x', (mark) => spawnSync(java, ['-e', '0', '--', ...mark]), { ...deps, minutes: 1 });
      assert.deepStrictEqual([ok.status, ok.timedOut], [0, undefined]);
      assert.deepStrictEqual(s.withBuildSlot('x', (mark) => mark, { ...deps, env: { FAETOUCHED_BUILD_SLOT: 'build-2' } }), ['-Dfaetouched.build=build-2'], "a build inside another carries its mark, so that one's limit finds it");
    } finally {
      other.kill();
      spawnSync(process.execPath, ['-e', 'setTimeout(() => {}, 500)']); // Windows keeps the program file for a moment
    }
  });

  await test('a call without Gradle is ended at its limit too: a holder whose script sleeps on lets its slot go', () => {
    const scratch = tmp();
    fs.writeFileSync(path.join(scratch, '.faetouched-headless'), '');
    const alive = (pid) => { try { process.kill(pid, 0); return true; } catch (e) { return false; } };
    const pidFile = path.join(scratch, 'pid');
    const wait = 'setInterval(() => {}, 1000);';
    const sleeps = `const c = require('child_process').spawn(process.execPath, ['-e', '${wait}'], { stdio: 'inherit' }); require('fs').writeFileSync(process.argv[1], String(c.pid)); ${wait}`;
    const before = spawn(process.execPath, ['-e', wait, 'before'], { stdio: 'ignore' }); // begun before the call
    const deps = { scratch, env: {}, processes: () => [{ pid: process.pid, name: 'node.exe', cmd: 'node C:/x/tools/test-headless-slots.js' }], log: quiet, javaw: () => [], totalmem: () => 31, freemem: () => 20 };
    try {
      let lock = null;
      const t = Date.now();
      const r = s.withBuildSlot('x', () => {
        lock = JSON.parse(fs.readFileSync(s.lockFile(scratch, 'build-1'), 'utf8'));
        return spawnSync(process.execPath, ['-e', sleeps, '--', pidFile], { encoding: 'utf8', timeout: 90000 });
      }, { ...deps, minutes: 0.05 });
      assert.ok(Date.now() - t < 80000, 'the limit ended it, not this test');
      assert.strictEqual(r.timedOut, true);
      assert.strictEqual(alive(Number(fs.readFileSync(pidFile, 'utf8'))), false, 'what it started is gone too');
      assert.strictEqual(alive(before.pid), true, 'what was there before the call is left alone');
      assert.ok(!fs.existsSync(s.lockFile(scratch, 'build-1')), 'the slot is free');
      assert.ok(Math.abs(Date.parse(lock.until) - t - 3000) < 5000, `the lock says when its time is over: ${lock.until}`);
    } finally {
      before.kill();
    }
  });

  await test('the limit takes a marked Gradle alone, else what the call began; never the helper, older children or the line\'s runner', () => {
    const p = (pid, ppid, born, cmd = 'x', name = 'node.exe') => ({ pid, ppid, born, cmd, name });
    const list = [p(1, 0, 0), p(50, 1, 10), p(51, 50, 20, 'older'), p(52, 50, 30, 'the helper'), p(53, 52, 40, 'lists the processes'), p(54, 50, 35, 'x', 'powershell.exe'), p(55, 54, 36),
      p(56, 55, 37, 'node C:/x/tools/line.js runner --scratch C:/y'), p(57, 56, 38, 'a job of the line'), p(60, 1, 35, 'a stranger')];
    const ends = (procs) => s.pastLimit(procs, { tool: 50, slot: 'build-1', me: 52 }).its.map((x) => x.pid);
    assert.deepStrictEqual(ends(list), [54, 55]);
    assert.deepStrictEqual(ends([...list, p(58, 54, 39, 'java -Dfaetouched.build=build-1', 'java.exe'), p(59, 58, 40, 'worker', 'java.exe')]), [58, 59]);
    assert.deepStrictEqual(ends([...list.slice(0, 5), p(61, 50, 36, 'java -Dfaetouched.build=build-12', 'java.exe')]), [61], 'another slot\'s mark is no Gradle of this one, but the call began it');
    assert.deepStrictEqual(ends(list.slice(0, 5)), []);
  });

  await test('slots tells a holder that a whole turn waits for it, and everyone who is past its time meanwhile', () => {
    const scratch = tmp();
    const now = Date.now();
    const iso = (min) => new Date(now + min * 60000).toISOString();
    const tool = (pid, cmd = TOOL, ppid = 1) => ({ pid, ppid, name: 'node.exe', cmd, cpu: pid, born: now - 1e7 });
    const procs = [tool(40), tool(50, 'node C:/x/place.js'), { ...tool(51, 'powershell -File y.ps1', 50), name: 'powershell.exe' }, tool(52, TOOL, 51), tool(60, 'node C:/x/suite.js'), tool(70)];
    const build = (slot, toolPid, until, name) => writeLock(scratch, slot, { command: 'build', build: true, tool: name, what: name, toolPid, until });
    build('build-1', 50, iso(-8), 'place.js');
    build('build-2', 60, iso(5), 'suite.js');
    const look = (pid) => s.status(scratch, { processes: () => procs, log: quiet, pid, ...roomy });
    const yours = /^A WHOLE TURN WAITS FOR YOU: the whole turn of pid 40 \(a client\) can't begin while you hold build-1 \(pid 50\)/m;
    const late = /^PAST ITS TIME by 8 min, and the whole turn of pid 40 \(a client\) waits for it: build-1: .*place\.js/m;
    assert.doesNotMatch(look(52), /WHOLE TURN WAITS|PAST ITS TIME/, 'nobody waits');
    writeLock(scratch, 'build-3', { command: 'whole', whole: 'w', collecting: true, what: 'a client', build: true, toolPid: 40 });
    assert.match(look(52), yours);
    assert.match(look(52), late);
    assert.strictEqual(look(52).match(/PAST ITS TIME/g).length, 1, 'build-2 has time left');
    assert.doesNotMatch(look(70), yours, 'one that holds nothing is not meant');
    assert.match(look(70), late);
    writeLock(scratch, 'build-3', { command: 'whole', whole: 'w', collecting: false, what: 'a client', build: true, toolPid: 40 });
    assert.doesNotMatch(look(52), /WHOLE TURN WAITS|PAST ITS TIME/, 'the turn has begun: it waits for no one');
    fs.rmSync(s.lockFile(scratch, 'build-3'));
    fs.mkdirSync(path.join(scratch, 'slots', 'queue'), { recursive: true });
    fs.writeFileSync(path.join(scratch, 'slots', 'queue', `whole-${String(now).padStart(15, '0')}-40-abc.json`), JSON.stringify({ id: 'w', toolPid: 40, what: 'a client' }));
    assert.match(look(52), yours, 'one that has taken nothing yet waits as well');
  });

  await test('slots says of a whole turn who holds the computer and until when, and never that something may start in it', () => {
    const now = Date.now();
    const iso = (min) => new Date(now + min * 60000).toISOString();
    const utc = (min) => iso(min).replace(/^.*T(\d\d:\d\d).*$/, '$1 UTC');
    const node = (pid) => ({ pid, ppid: 1, name: 'node.exe', cmd: TOOL, cpu: pid, born: now - 1e7 });
    const all = ['pack-1', 'pack-2', 'pack-3', ...s.BARE_SLOTS, ...s.BUILD_SLOTS];
    const ticket = (scratch, kind, at, fields) => {
      fs.mkdirSync(path.join(scratch, 'slots', 'queue'), { recursive: true });
      fs.writeFileSync(path.join(scratch, 'slots', 'queue', `${kind}-${String(at).padStart(15, '0')}-40-abc.json`), JSON.stringify({ toolPid: 40, needGb: 1, slots: 3, ...fields }));
    };
    const last = (scratch) => s.status(scratch, { processes: () => [node(40), node(50)], log: quiet, pid: 1, ...roomy }).split('\n').slice(-2);
    const turn = (fields) => {
      const scratch = tmp();
      for (const n of all) writeLock(scratch, n, { command: 'whole', whole: 'w', collecting: false, what: 'a flight (up to 20 min)', toolPid: 40, reserveGb: 0, started: iso(-5), ...fields });
      return scratch;
    };
    const held = (when) => [`memory: 20.0 GB free of 31.0 GB; a new 6 GB pack run would wait: the whole computer is held by pid 40 ${when} (a flight (up to 20 min))`,
      `a new build would wait: the whole computer is held ${when}. Start nothing beside it, not even a light test`];
    assert.deepStrictEqual(last(turn({ ends: iso(15) })), held(`until ${utc(15)} at the latest`));
    assert.deepStrictEqual(last(turn({ ends: iso(-3) })), held(`past its time, ${utc(-3)}`));
    assert.deepStrictEqual(last(turn({})), held(`since ${utc(-5)}`), 'an older copy names no end');
    // The control: with nobody there both may start. Then a turn that waits, full slots, and one that stands in line.
    const free = tmp();
    assert.ok(last(free).every((l) => /may start now$/.test(l)), last(free).join('\n'));
    ticket(free, 'whole', now, { id: 'w', what: 'a flight' });
    for (const l of last(free)) assert.match(l, /would wait: a whole-computer turn goes first \(pid 40, a flight\)$/);
    const full = tmp();
    for (const n of s.BUILD_SLOTS) writeLock(full, n, { command: 'build', build: true, toolPid: 50, reserveGb: 1 });
    assert.match(last(full)[1], /^a new build would wait: every build slot is taken$/);
    fs.rmSync(s.lockFile(full, 'build-2'));
    ticket(full, 'build', now, {});
    assert.match(last(full)[1], /^a new build would wait: 1 run\(s\) ahead in the queue for a build slot$/);
  });

  await test('a whole turn writes when it ends into its locks, and moves it', async () => {
    const scratch = tmp();
    const c = fakeClock();
    const h = await s.acquireAll({ scratch, noWait: true }, { what: 'x', minutes: 20 }, { ...roomy, processes: () => [me], now: c.now, sleep: c.sleep, log: quiet, commandLine: TOOL, env: {}, manyRuns: true });
    const ends = () => [...new Set(s.locksNow(scratch).map((l) => l.ends))];
    assert.deepStrictEqual(ends(), [new Date(c.t + 20 * 60000).toISOString()]);
    h.update({ ends: undefined });
    assert.deepStrictEqual(ends(), [undefined]);
    h.release();
    assert.deepStrictEqual(s.locksNow(scratch), []);
    h.update({ ends: 'x' });
    assert.deepStrictEqual(s.locksNow(scratch), [], 'nothing comes back after the end');
  });

  await test('a slot folder: libraries hard-linked (or copied) from the install, the EULA line carried, nothing redone', () => {
    const scratch = tmp();
    const lib = path.join(scratch, 'server', 'libraries', 'net', 'neoforged', 'neoforge', '21.1.265');
    fs.mkdirSync(lib, { recursive: true });
    fs.writeFileSync(path.join(lib, 'win_args.txt'), '-p libraries/a.jar');
    fs.writeFileSync(path.join(scratch, 'server', 'libraries', 'a.jar'), 'jar');
    fs.writeFileSync(path.join(scratch, 'server', 'eula.txt'), 'eula=true\n');
    const a = s.prepareSlotFolder(scratch, 'pack-2');
    assert.strictEqual(a.server, path.join(scratch, 'slots', 'pack-2', 'server'));
    assert.strictEqual(a.linked + a.copied, 2);
    assert.strictEqual(fs.readFileSync(path.join(a.server, 'libraries', 'net', 'neoforged', 'neoforge', '21.1.265', 'win_args.txt'), 'utf8'), '-p libraries/a.jar');
    assert.strictEqual(fs.readFileSync(path.join(a.server, 'eula.txt'), 'utf8'), 'eula=true\n');
    const b = s.prepareSlotFolder(scratch, 'pack-2');
    assert.strictEqual(b.linked + b.copied, 0);
  });

  await test('the mutex: a leftover from a process that died is taken over', () => {
    const scratch = tmp();
    fs.mkdirSync(path.join(scratch, 'slots'), { recursive: true });
    fs.writeFileSync(path.join(scratch, 'slots', '.mutex'), JSON.stringify({ pid: 999999994, mark: 'x', at: 0 }));
    assert.strictEqual(s.withMutex(scratch, () => 'in'), 'in');
    assert.strictEqual(fs.existsSync(path.join(scratch, 'slots', '.mutex')), false);
  });

  await test('the mutex: EPERM, which Windows gives while a file is being deleted, is retried, late in a wait too; for good it is an error', () => {
    const scratch = tmp();
    const real = { write: fs.writeFileSync, rm: fs.rmSync };
    const eperm = () => Object.assign(new Error('EPERM: operation not permitted'), { code: 'EPERM' });
    let writes = 0;
    let removals = 0;
    let t = 0;
    try {
      fs.writeFileSync = (f, ...a) => {
        if (String(f).endsWith('.mutex') && writes++ < 3) throw eperm();
        return real.write(f, ...a);
      };
      fs.rmSync = (f, ...a) => {
        if (String(f).endsWith('.mutex') && removals++ < 2) throw eperm();
        return real.rm(f, ...a);
      };
      assert.strictEqual(s.withMutex(scratch, () => 'in', { now: () => (t += 15000) }), 'in');
      assert.ok(writes > 3 && removals > 2);
      assert.strictEqual(fs.existsSync(path.join(scratch, 'slots', '.mutex')), false);
      writes = -1e9;
      assert.throws(() => s.withMutex(scratch, () => 'in', { now: () => (t += 15000) }), /EPERM/);
    } finally {
      fs.writeFileSync = real.write;
      fs.rmSync = real.rm;
    }
  });

  await test('the review of 3b221393: broken tickets and locks, files newer than the process list, a hold\'s own spare', async () => {
    const scratch = tmp();
    const q = path.join(scratch, 'slots', 'queue');
    fs.mkdirSync(q, { recursive: true });
    const procs = () => [me];
    const deps = Object.assign({ processes: procs, log: quiet }, roomy);
    // An empty ticket (a run killed while writing it): kept while young, then dropped instead of blocking for good.
    fs.writeFileSync(path.join(q, 'bare-000000000000001-1-aaaaaa.json'), '');
    await assert.rejects(s.acquireSlot({ scratch, noWait: true }, { kind: 'bare', command: 'run', heapGb: 2 }, deps), /1 run\(s\) ahead in the queue/);
    backdate(path.join(q, 'bare-000000000000001-1-aaaaaa.json'), 60000);
    const h = await s.acquireSlot({ scratch, noWait: true }, { kind: 'bare', command: 'run', heapGb: 2 }, deps);
    assert.strictEqual(h.slot, 'bare');
    assert.deepStrictEqual(fs.readdirSync(q), []);
    h.release();
    // A lock written after the process list was taken is kept, though its pid is not in that list.
    writeLock(scratch, 'pack-1', { toolPid: 4243 });
    const listedAt = Date.now() - 120000; // a list taken before the lock was written
    assert.deepStrictEqual(s.liveLocks(scratch, [], quiet, listedAt).map((l) => l.slot), ['pack-1']);
    assert.deepStrictEqual(s.liveLocks(scratch, [], quiet, Date.now()).map((l) => l.slot), [], 'and judged by the list once it is older than the list');
    // An unreadable lock: held while young, removed once old (it was read twice).
    fs.writeFileSync(s.lockFile(scratch, 'pack-2'), '{"slot":');
    assert.ok(s.liveLocks(scratch, [], quiet).some((l) => l.slot === 'pack-2' && l.unreadable));
    backdate(s.lockFile(scratch, 'pack-2'));
    const notes = [];
    assert.deepStrictEqual(s.liveLocks(scratch, [], (x) => notes.push(x)), []);
    assert.match(notes[0], /could not be read twice/);
    // A hold's spare: 0.5 GB over its reserve instead of 4, so 8 GB free lets a 6 GB hold in and not a run.
    assert.strictEqual(s.memoryVerdict({ reserveGb: 7.5, locks: [], unmanaged: [], freeGb: 8, totalGb: 31.1, keepFreeGb: 0.5 }).ok, true);
    assert.strictEqual(s.memoryVerdict({ reserveGb: 7.5, locks: [], unmanaged: [], freeGb: 8, totalGb: 31.1 }).ok, false);
    // The mutex taken over from a dead holder leaves a live one that replaced it alone.
    const mx = path.join(scratch, 'slots', '.mutex');
    fs.writeFileSync(mx, JSON.stringify({ pid: process.pid, mark: 'live', at: 0 }));
    s.takeOverMutex(mx, { pid: 999999994, mark: 'dead' }); // seen: the dead one; found: a live one
    assert.strictEqual(JSON.parse(fs.readFileSync(mx, 'utf8')).mark, 'live');
    // A new holder's mutex, made and not yet written (empty), is not the readable dead one that was seen: put back.
    fs.writeFileSync(mx, '');
    s.takeOverMutex(mx, { pid: 999999994, mark: 'dead' });
    assert.strictEqual(fs.existsSync(mx), true, 'an empty mutex taken for the dead one must be put back');
    fs.writeFileSync(mx, JSON.stringify({ pid: process.pid, mark: 'live', at: 0 }));
    s.takeOverMutex(mx, { pid: process.pid, mark: 'live' });
    assert.strictEqual(fs.existsSync(mx), false);
    // B-144: a mutex seen unreadable and old is taken over only if it is the same file. The old one, judged from its
    // identity, is removed; a new holder's, made after another waiter took the old one over and not yet written, is
    // put back, though it reads (not at all) the same as the one seen.
    fs.writeFileSync(mx, '');
    const oldStat = fs.statSync(mx);
    s.takeOverMutex(mx, null, oldStat);
    assert.strictEqual(fs.existsSync(mx), false, 'the old unreadable one is removed');
    fs.writeFileSync(mx, '');
    const seenStat = fs.statSync(mx);
    fs.rmSync(mx);
    await new Promise((r) => setTimeout(r, 30));
    fs.writeFileSync(mx, ''); // another file now, made after the one seen
    s.takeOverMutex(mx, null, seenStat);
    assert.strictEqual(fs.existsSync(mx), true, 'a new, unwritten mutex must be put back');
    fs.rmSync(mx);
    // the control: without the seen file's identity (as before B-144), the new one is taken for the old one
    fs.writeFileSync(mx, '');
    s.takeOverMutex(mx, null);
    assert.strictEqual(fs.existsSync(mx), false);
    // a review of a262b418: judged stale by the stat of an old file A, whose content was read only after another waiter
    // took A over and wrote its own B in full, so what was seen is B's mark; B is put back, though it reads the same
    fs.writeFileSync(mx, JSON.stringify({ pid: 999999994, mark: 'a', at: 0 }));
    const statA = fs.statSync(mx);
    fs.rmSync(mx);
    await new Promise((r) => setTimeout(r, 30));
    fs.writeFileSync(mx, JSON.stringify({ pid: process.pid, mark: 'b', at: 1 }));
    s.takeOverMutex(mx, { pid: process.pid, mark: 'b' }, statA);
    assert.strictEqual(fs.existsSync(mx), true, 'a new mutex read in full after the stale one was judged must be put back');
    assert.strictEqual(JSON.parse(fs.readFileSync(mx, 'utf8')).mark, 'b');
    // and the stale one itself, readable, judged by its own stat, is removed
    const statB = fs.statSync(mx);
    s.takeOverMutex(mx, { pid: process.pid, mark: 'b' }, statB);
    assert.strictEqual(fs.existsSync(mx), false);
    assert.deepStrictEqual(fs.readdirSync(path.join(scratch, 'slots')).filter((f) => f.startsWith('.mutex')), []);
  });

  // ---- waiting quietly: a process list costs about 0.6 s of processor time, so a waiter makes one only when it might start
  // A made-up machine: the listed programs live, lists are counted, and each sleep runs the next step, if any.
  const machine = (more = []) => {
    const m = { scratch: tmp(), list: [me, ...more], lists: 0, free: 20, steps: {} };
    const c = fakeClock();
    c.onSleep = (k) => m.steps[k.sleeps] && m.steps[k.sleeps](m);
    m.clock = c;
    m.end = (pid) => (m.list = m.list.filter((p) => p.pid !== pid));
    m.deps = { processes: () => { m.lists++; return m.list; }, alive: (pid) => m.list.some((p) => p.pid === pid), now: c.now, sleep: c.sleep, log: quiet, freemem: () => m.free, totalmem: () => 31 };
    fs.mkdirSync(path.join(m.scratch, 'slots', 'queue'), { recursive: true });
    return m;
  };
  const other = (pid) => ({ ...me, pid });
  const queued = (m, kind, pid, at = 1) => {
    const file = path.join(m.scratch, 'slots', 'queue', `${kind}-${String(at).padStart(15, '0')}-${pid}-aaaaaa.json`);
    fs.writeFileSync(file, JSON.stringify({ toolPid: pid, needGb: 1, id: 'other' }));
    backdate(file);
    return file;
  };
  const turn = (m, pid, collecting, slots = s.ALL_SLOTS) => slots.forEach((n) => writeLock(m.scratch, n, { command: 'whole', whole: 'other', collecting, toolPid: pid, reserveGb: 0 }));
  const bareRun = (m, wait = 3) => s.acquireSlot({ scratch: m.scratch, wait }, { kind: 'bare', command: 'run', heapGb: 1 }, m.deps);
  const buildRun = (m) => s.acquireSlot({ scratch: m.scratch, wait: 3 }, { ...build, tool: 'headless-test.js' }, m.deps);
  const wholeRun = (m) => s.acquireAll({ scratch: m.scratch, wait: 3 }, { what: 'x' }, { ...m.deps, commandLine: 'node headless-test.js whole', env: {} });

  await test('a waiter that plainly waits lists the processes once, not at every look, and starts as soon as it can', async () => {
    const free = (m) => fs.rmSync(path.join(m.scratch, 'slots'), { recursive: true }) || fs.mkdirSync(path.join(m.scratch, 'slots', 'queue'), { recursive: true });
    const cases = {
      'every slot held': [(m) => s.BARE_SLOTS.forEach((n) => writeLock(m.scratch, n, { toolPid: 4242, reserveGb: 1 })), bareRun],
      'behind an older run': [(m) => queued(m, 'bare', 4242), bareRun],
      'behind an older build': [(m) => queued(m, 'build', 4242), buildRun],
      'behind an older whole turn': [(m) => queued(m, 'whole', 4242), wholeRun],
      'a run in a held whole turn': [(m) => turn(m, 4242, false), bareRun],
      'a build in a held whole turn': [(m) => turn(m, 4242, false), buildRun],
      'a whole turn after a held one': [(m) => turn(m, 4242, false), wholeRun],
      'a run behind a turn that collects': [(m) => { queued(m, 'whole', 4242); turn(m, 4242, true, ['pack-1']); }, bareRun],
      'too little free memory': [(m) => { m.free = 2; }, bareRun, (m) => { m.free = 20; }],
    };
    for (const [name, [make, take, undo = free]] of Object.entries(cases)) {
      const m = machine([other(4242)]);
      make(m);
      m.steps[20] = (x) => { assert.strictEqual(x.lists, 1, `${name}: ${x.lists} lists in 20 looks`); undo(x); x.end(4242); };
      const h = await take(m);
      assert.strictEqual(m.clock.sleeps, 20, `${name}: it starts at its next look`);
      assert.strictEqual(m.lists, 2, `${name}: it never takes a slot without a fresh list`);
      h.release();
    }
  });

  await test('a waiter looks properly at once when a holder or the one before it dies, and lists at every look when only that can tell', async () => {
    // The holder is killed: its lock stays behind.
    const killed = machine([other(4242)]);
    s.BARE_SLOTS.forEach((n) => writeLock(killed.scratch, n, { toolPid: 4242, reserveGb: 1 }));
    killed.steps[7] = (m) => m.end(4242);
    (await bareRun(killed)).release();
    assert.deepStrictEqual([killed.clock.sleeps, killed.lists], [7, 2]);
    const first = machine([other(4242)]);
    queued(first, 'bare', 4242);
    first.steps[7] = (m) => m.end(4242);
    (await bareRun(first)).release();
    assert.deepStrictEqual([first.clock.sleeps, first.lists], [7, 2]);
    // Memory still to be taken by a young server: only a list shows how much it holds.
    const grows = machine([other(4242)]);
    writeLock(grows.scratch, 'pack-1', { toolPid: 4242, reserveGb: 18 });
    grows.steps[7] = (m) => fs.rmSync(s.lockFile(m.scratch, 'pack-1'));
    (await bareRun(grows)).release();
    assert.deepStrictEqual([grows.clock.sleeps, grows.lists], [7, 8]);
  });

  await test('a waiter that need not wait is never held by the shortcut', async () => {
    const start7 = async (m, take = bareRun) => {
      (await take(m)).release();
      assert.strictEqual(m.clock.sleeps, 7);
    };
    // One slot comes free, the others stay held.
    const one = machine([other(4242)]);
    s.BARE_SLOTS.forEach((n) => writeLock(one.scratch, n, { toolPid: 4242, reserveGb: 0 }));
    one.steps[7] = (m) => fs.rmSync(s.lockFile(m.scratch, s.BARE_SLOTS[1]));
    await start7(one);
    // Exactly as much memory as it needs.
    const exact = machine();
    exact.free = 5.7;
    exact.steps[7] = (m) => { m.free = 5.75; };
    await start7(exact);
    // The ticket of an older copy, which can't use the second slot, stands before it: the memory it waits for frees at look 7.
    const old = machine([other(4242), other(4343)]);
    writeLock(old.scratch, 'bare', { toolPid: 4242, reserveGb: 18 });
    fs.writeFileSync(queued(old, 'bare', 4343), JSON.stringify({ toolPid: 4343 }));
    old.steps[7] = (m) => writeLock(m.scratch, 'bare', { toolPid: 4242, reserveGb: 0 });
    await start7(old);
    // It runs under a slot's holder, so a turn that collects waits for it, not the other way round.
    const under = machine([other(4242), other(4343), other(4444)]);
    under.list[0] = { ...me, ppid: 4242 };
    writeLock(under.scratch, 'pack-1', { toolPid: 4242, reserveGb: 0 });
    queued(under, 'whole', 4343);
    turn(under, 4343, true, ['bare']);
    const before = queued(under, 'bare', 4444);
    under.steps[7] = () => fs.rmSync(before);
    await start7(under);
    // A folder that can't be read for a moment means a full look, not an error.
    const hiccup = machine([other(4242)]);
    queued(hiccup, 'bare', 4242);
    const real = fs.readdirSync;
    let failed1 = 0;
    hiccup.steps[3] = () => { fs.readdirSync = (d, ...a) => { fs.readdirSync = real; failed1++; throw Object.assign(new Error('EPERM'), { code: 'EPERM', path: d, a }); }; };
    hiccup.steps[7] = (m) => m.end(4242);
    try {
      await start7(hiccup);
    } finally {
      fs.readdirSync = real;
    }
    assert.deepStrictEqual([failed1, hiccup.lists], [1, 3]);
  });

  await test('inside a whole turn a waiter is quiet too, and leaves at once when a slot or the turn ends', async () => {
    const inner = (m) => s.acquireSlot({ scratch: m.scratch, wait: 3 }, { kind: 'bare', command: 'run', heapGb: 1 }, { ...m.deps, env: { [s.WHOLE_ENV]: 'other' } });
    const used = (m, slots, borrower = 4343) => slots.forEach((n) => writeLock(m.scratch, n, { command: 'whole', whole: 'other', toolPid: 4242, reserveGb: 0, borrower, borrowed: {} }));
    const make = () => {
      const m = machine([other(4242), other(4343)]);
      turn(m, 4242, false);
      used(m, s.BARE_SLOTS);
      return m;
    };
    const oneFree = make();
    oneFree.steps[7] = (m) => used(m, [s.BARE_SLOTS[1]], null);
    (await inner(oneFree)).release();
    assert.deepStrictEqual([oneFree.clock.sleeps, oneFree.lists], [7, 2]);
    const killed = make();
    killed.steps[7] = (m) => m.end(4343);
    (await inner(killed)).release();
    assert.deepStrictEqual([killed.clock.sleeps, killed.lists], [7, 2]);
    const low = make();
    used(low, s.BARE_SLOTS, null);
    low.free = 5.7;
    low.steps[7] = (m) => { m.free = 5.75; };
    (await inner(low)).release();
    assert.deepStrictEqual([low.clock.sleeps, low.lists], [7, 2]);
    const over = make();
    over.free = 2;
    over.steps[7] = (m) => { s.ALL_SLOTS.forEach((n) => fs.rmSync(s.lockFile(m.scratch, n))); m.free = 20; };
    const h = await inner(over);
    assert.deepStrictEqual([over.clock.sleeps, h.lock.whole], [7, undefined]);
    h.release();
  });

  await test('a place that stood aside for a client is back in the queue at its next look, though every slot is still held', async () => {
    const m = machine([other(4242), { pid: 4343, name: 'javaw.exe', cmd: 'javaw net.minecraft.client.main.Main --assetIndex 17' }]);
    ['pack-1', 'pack-2', 'pack-3'].forEach((n) => writeLock(m.scratch, n, { toolPid: 4242, reserveGb: 0 }));
    const tickets = () => fs.readdirSync(path.join(m.scratch, 'slots', 'queue')).length;
    m.steps[3] = (x) => { assert.strictEqual(tickets(), 0); x.end(4343); };
    m.steps[4] = () => assert.strictEqual(tickets(), 1);
    m.steps[20] = (x) => { assert.strictEqual(x.lists, 2, 'quiet while the game is open, and again once it is in the queue'); x.end(4242); };
    const h = await s.acquireSlot({ scratch: m.scratch, wait: 3 }, { kind: 'pack', command: 'hold', reserveGb: 1, place: { minutes: 5 } }, { ...m.deps, quietMs: 0 });
    h.release();
    assert.strictEqual(m.clock.sleeps, 20);
  });

  await test('a pid that now belongs to another program fools a waiter only until its next full look', async () => {
    const m = machine([other(4242)]);
    s.BARE_SLOTS.forEach((n) => writeLock(m.scratch, n, { toolPid: 4242, reserveGb: 1 }));
    m.steps[2] = (x) => { x.list = [me, { ...other(4242), cmd: 'node another.js' }]; };
    (await bareRun(m, 20)).release();
    assert.deepStrictEqual([m.clock.sleeps, m.lists], [s.RECHECK_MS / s.POLL_MS, 2]);
  });

  await test('a waiter that gives up looks properly once more, so its reason is the last one', async () => {
    const m = machine([other(4242), other(4343)]);
    s.BARE_SLOTS.forEach((n) => writeLock(m.scratch, n, { toolPid: 4242, reserveGb: 1 }));
    m.steps[5] = (x) => s.BARE_SLOTS.forEach((n) => writeLock(x.scratch, n, { toolPid: 4343, reserveGb: 1, what: 'the later one' }));
    await assert.rejects(bareRun(m, 1), /gave up waiting for a bare slot after 1 min.*the later one/);
    assert.strictEqual(m.lists, 2);
  });

  await test('a held whole turn keeps a slot it left unlocked too (a copy of the tool that knows fewer slots would leave one)', async () => {
    const m = machine([other(4242)]);
    turn(m, 4242, false, s.ALL_SLOTS.filter((n) => n !== s.BARE_SLOTS[s.BARE_SLOTS.length - 1]));
    await assert.rejects(s.acquireSlot({ scratch: m.scratch, noWait: true }, { kind: 'bare', command: 'run', heapGb: 1 }, m.deps), /a whole-computer turn goes first \(pid 4242/);
    m.end(4242); // its holder died: the locks are dropped and the run starts
    (await s.acquireSlot({ scratch: m.scratch, noWait: true }, { kind: 'bare', command: 'run', heapGb: 1 }, m.deps)).release();
  });

  // ---- the races: processes started at the same moment. Each child takes a slot of its kind (bare or pack) with
  // --no-wait and holds it 4 s (at 1.5 s the first had let go before the last looked, on a busy computer); "off" names the guards a control turns off (mutex, queue, exclusive).
  const CHILD = `
const s = require(process.argv[1]);
const fs = require('fs');
const path = require('path');
const scratch = process.argv[2];
const off = process.argv[3].split(',');
const startAt = Number(process.argv[4]);
const kind = process.argv[5];
const totalGb = Number(process.argv[6]);
// Every pid named in a lock or queue file counts as this tool while it is alive.
const processes = () => {
  const pids = new Set([process.pid]);
  for (const dir of [path.join(scratch, 'slots'), path.join(scratch, 'slots', 'queue')]) {
    if (!fs.existsSync(dir)) continue;
    for (const f of fs.readdirSync(dir).filter((x) => x.endsWith('.json'))) {
      try { pids.add(JSON.parse(fs.readFileSync(path.join(dir, f), 'utf8')).toolPid); } catch (e) {}
    }
  }
  return [...pids].filter((p) => { try { process.kill(p, 0); return true; } catch (e) { return e.code === 'EPERM'; } }).map((pid) => ({ pid, name: 'node.exe', cmd: 'node headless-test.js run' }));
};
while (Date.now() < startAt) {}
s.acquireSlot({ scratch, noWait: true }, { kind, command: 'run', heapGb: kind === 'bare' ? 1 : 6 }, {
  processes, freemem: () => 30, totalmem: () => totalGb, log: () => {}, gapMs: 300,
  noMutex: off.includes('mutex'), noQueue: off.includes('queue'), noExclusive: off.includes('exclusive'),
}).then((h) => {
  setTimeout(() => { h.release(); console.log(JSON.stringify({ got: h.slot })); }, 4000);
}, (e) => console.log(JSON.stringify({ err: e.message })));
`;
  const race = (scratch, off, kinds, totalGb = 31) => new Promise((resolve) => {
    const startAt = Date.now() + 1500;
    const results = [];
    for (const kind of kinds) {
      const c = spawn(process.execPath, ['-e', CHILD, path.join(__dirname, 'headless-slots.js'), scratch, off, String(startAt), kind, String(totalGb)], { stdio: ['ignore', 'pipe', 'inherit'] });
      let out = '';
      c.stdout.on('data', (d) => (out += d));
      c.on('close', () => {
        results.push(Object.assign({ kind }, out.trim() ? JSON.parse(out.trim()) : { err: 'no output' }));
        if (results.length === kinds.length) resolve(results);
      });
    }
  });
  const holders = (r) => r.filter((x) => x.got).length;
  // A scratch folder capped at one pack slot, so that every process wants the same one.
  const onePack = () => {
    const d = tmp();
    s.writeSettings(d, { packSlots: 1 });
    return d;
  };

  await test('a turn passes a waiting run that lacks memory only after three minutes of it, not in the moment a game closes', async () => {
    // A turn has ended, its game still holds its memory, and a run that waited all along needs 7.5 GB.
    const make = (needGb) => {
      const m = machine([other(4242)]);
      m.free = 3;
      fs.writeFileSync(path.join(m.scratch, 'slots', 'whole-last.json'), JSON.stringify({ id: 'before', ended: m.clock.now() }));
      m.ticket = queued(m, 'pack', 4242);
      fs.writeFileSync(m.ticket, JSON.stringify({ toolPid: 4242, needGb }));
      m.held = () => fs.readdirSync(path.join(m.scratch, 'slots')).some((f) => /\.lock\.json$/.test(f));
      return m;
    };
    const take = (m, wait = 30) => s.acquireAll({ scratch: m.scratch, wait }, { what: 'x' }, { ...m.deps, quietMs: 0, commandLine: 'node headless-test.js whole', env: {} });
    const looks = s.SHORT_MS / s.POLL_MS;
    const closing = make(7.5);
    closing.steps[4] = (m) => { m.free = 12; };
    closing.steps[looks * 3] = (m) => { assert.ok(!m.held(), 'the run goes first'); m.end(4242); };
    (await take(closing)).release();
    assert.strictEqual(closing.clock.sleeps, looks * 3);
    const lasting = make(7.5);
    (await take(lasting)).release();
    assert.strictEqual(lasting.clock.sleeps, looks);
    // Memory that comes back in between starts the three minutes anew.
    const twice = make(7.5);
    twice.steps[looks - 2] = (m) => { m.free = 12; };
    twice.steps[looks - 1] = (m) => { m.free = 3; };
    (await take(twice)).release();
    assert.strictEqual(twice.clock.sleeps, looks * 2 - 1);
    // So does a pause in the looks, such as a client that runs meanwhile.
    const paused = make(7.5);
    paused.steps[2] = (m) => m.list.push({ pid: 4343, name: 'javaw.exe', cmd: 'javaw net.minecraft.client.main.Main --assetIndex 17' });
    paused.steps[looks + 10] = (m) => m.end(4343);
    (await take(paused)).release();
    assert.strictEqual(paused.clock.sleeps, looks * 2 + 10);
    const never = make(40);
    (await take(never)).release();
    assert.strictEqual(never.clock.sleeps, 0, 'more than the machine has');
  });

  await test('a call waits four hours unless told otherwise', async () => {
    const m = machine([other(4242)]);
    s.BARE_SLOTS.forEach((n) => writeLock(m.scratch, n, { toolPid: 4242, reserveGb: 0 }));
    await assert.rejects(s.acquireSlot({ scratch: m.scratch }, { kind: 'bare', command: 'run', heapGb: 1 }, m.deps), /gave up waiting for a bare slot after 240 min/);
  });

  await test('a waiter survives process lists that cannot be read, and gives up at the fifth in a row', async () => {
    const bad = (m, times) => {
      const good = m.deps.processes;
      let n = 0;
      m.deps.processes = () => { if (times(++n)) throw new Error('Bad control character in string literal in JSON'); return good(); };
      return () => n;
    };
    // Four bad lists, a good one (the slot is held), then at the slot's end four bad ones again.
    for (const take of [bareRun, wholeRun]) {
      const m = machine([other(4242)]);
      s.BARE_SLOTS.forEach((n) => writeLock(m.scratch, n, { toolPid: 4242, reserveGb: 0 }));
      const count = bad(m, (n) => n <= 4 || (n > 5 && n <= 9));
      m.steps[8] = (x) => { s.BARE_SLOTS.forEach((n) => fs.rmSync(s.lockFile(x.scratch, n), { force: true })); };
      if (take === bareRun) {
        (await take(m)).release();
        assert.deepStrictEqual([m.clock.sleeps, count()], [12, 10]);
      } else {
        (await take(m)).release();
        assert.ok(count() >= 10);
      }
    }
    const five = machine();
    bad(five, () => true);
    await assert.rejects(bareRun(five), /Bad control character/);
    assert.strictEqual(five.clock.sleeps, s.LIST_TRIES - 1);
    assert.deepStrictEqual(fs.readdirSync(path.join(five.scratch, 'slots', 'queue')), [], 'its ticket is gone');
    const once = machine();
    bad(once, () => true);
    await assert.rejects(s.acquireSlot({ scratch: once.scratch, noWait: true }, { kind: 'bare', command: 'run', heapGb: 1 }, once.deps), /Bad control character/);
    assert.strictEqual(once.clock.sleeps, 0);
  });

  // The text is made inside PowerShell from its numbers. A real process with such a command line would end the wait of
  // every older copy of the tool on this machine (it did, 2026-12-23: about 20 runs).
  if (process.platform === 'win32') {
    await test('PowerShell hands over arrows, bullets, section signs, curly quotes and accents unbroken', async () => {
      const codes = [0x2192, 0x2022, 0xa7, 0x201c, 0x201d, 0x2019, 0xe9];
      // The old encoding first: a console keeps the UTF-8 an earlier call set, which would hide a missing one.
      const script = `[Console]::OutputEncoding = [Text.Encoding]::GetEncoding(437); ${s.PS_UTF8}[pscustomobject]@{ CommandLine = -join [char[]](${codes.join(',')}) } | ConvertTo-Json -Compress`;
      const r = spawnSync('powershell', ['-NoProfile', '-NonInteractive', '-Command', script], { encoding: 'utf8' });
      assert.deepStrictEqual([...JSON.parse(r.stdout).CommandLine].map((c) => c.codePointAt(0)), codes);
      for (const file of ['headless-slots.js', 'headless-test.js', 'mods-restart.js']) {
        const lines = fs.readFileSync(path.join(__dirname, file), 'utf8').split('\n').filter((l) => /Get-CimInstance Win32_Process.*ConvertTo-Json/.test(l));
        assert.ok(lines.length === 1 && /PS_UTF8|UTF8Encoding/.test(lines[0]), `${file} lists the processes without UTF-8`);
      }
    });
  }

  await test('the race for the three bare slots: never two processes in one (three rounds)', async () => {
    for (let round = 0; round < 3; round++) {
      const got = (await race(tmp(), 'none', ['bare', 'bare', 'bare', 'bare'])).filter((x) => x.got).map((x) => x.got);
      assert.ok(got.length >= 1 && got.length <= 3 && new Set(got).size === got.length, `round ${round}: ${got}`);
    }
  });

  await test('the race for one slot: of three processes started at the same moment, exactly one holds the only slot (three rounds)', async () => {
    for (let round = 0; round < 3; round++) {
      const r = await race(onePack(), 'none', ['pack', 'pack', 'pack']);
      assert.strictEqual(holders(r), 1, `round ${round}: ${JSON.stringify(r)}`);
      for (const x of r.filter((y) => y.err)) assert.match(x.err, /no pack slot now \(--no-wait\)/, JSON.stringify(r));
    }
  });

  await test('controls for one slot: with all three guards off it is double-booked; the exclusive create alone keeps it to one', async () => {
    assert.ok(holders(await race(onePack(), 'mutex,queue,exclusive', ['pack', 'pack', 'pack'])) >= 2, 'with every guard off the slot should be double-booked');
    assert.strictEqual(holders(await race(onePack(), 'mutex,queue', ['pack', 'pack', 'pack'])), 1, 'the lock file\'s exclusive create alone keeps one slot to one run');
  });

  // The mutex's own job: two runs taking different slots (a pack slot and the bare slot) when memory has room for one
  // (a budget of 16.5 - 8 = 8.5 GB: a pack run's 7.5 or a bare run's 1.75, not both). Without the mutex both look at
  // the slots before either writes its lock, so both pass the memory rule.
  await test('the race for memory: a pack run and a bare run at the same moment, room for one: one starts (and its control, the mutex off: both do)', async () => {
    for (let round = 0; round < 2; round++) {
      const r = await race(tmp(), 'none', ['pack', 'bare'], 16.5);
      assert.strictEqual(holders(r), 1, `round ${round}: ${JSON.stringify(r)}`);
      assert.match(r.find((x) => x.err).err, /memory: the headless servers and builds would reserve 9\.3 GB, over the budget of 8\.5 GB/);
    }
    assert.strictEqual(holders(await race(tmp(), 'mutex', ['pack', 'bare'], 16.5)), 2, 'with the mutex off both should pass the memory rule');
  });

  // line.js's runner is detached and has no console, so each program it starts would open a window.
  await test('the list of processes is read without a window', () => {
    const seen = caught = [];
    try { s.listProcesses(); } finally { caught = null; }
    assert.strictEqual(seen.length, 1);
    if (process.platform === 'win32') assert.deepStrictEqual(seen, [{ cmd: 'powershell', hidden: true }]);
  });

  for (const d of roots) fs.rmSync(d, { recursive: true, force: true });
  console.log(`${passed} tests passed${failed ? `, ${failed} FAILED` : ''}`);
  process.exitCode = failed ? 1 : 0;
})();
