// Tests for a whole-computer turn: acquireAll in tools/headless-slots.js and `headless-test.js whole`. The jam of
// 2026-12-23 (three takers, each holding part) is made with the old way first, then the same three with the new one.
// No server or client is started, and the machine's real slots and processes are never looked at.
//   node tools/test-headless-whole.js
const assert = require('assert');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawn } = require('child_process');
const s = require('./headless-slots.js');

delete process.env[s.WHOLE_ENV]; // these tests may themselves run inside a whole turn
delete process.env[s.BUILD_ENV];

let passed = 0;
let failed = 0;
const roots = [];
const tmp = () => {
  const d = fs.mkdtempSync(path.join(os.tmpdir(), 'whole-test-'));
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
  const deps = { processes: () => list.slice(), freemem: () => 25, totalmem: () => 31, log: (x) => said.push(x), pollMs: 15, manyRuns: true, commandLine: 'node headless-test.js whole' };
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

  await test('a Minecraft client outside the slots: no turn starts, nothing is held or held up for it, and slots lists it', async () => {
    const e = setUp([java(5001, CLIENT)]);
    await assert.rejects(whole(e, 'now', { wait: undefined, noWait: true }), /a Minecraft client runs outside the slots \(pid 5001\)/);
    const w = whole(e, 'later');
    await until('it says so', () => e.said.some((x) => /client runs outside/.test(x)));
    assert.deepStrictEqual(locksIn(e.scratch), []);
    (await run(e, 'build', { wait: undefined, noWait: true })).release();
    assert.match(s.status(e.scratch, e.deps), /a Minecraft client runs outside the slots: pid 5001[^]*waiting for the whole computer: pid \d+ \(later\)/);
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
    s.writeSettings(e.scratch, 1);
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

  await test('a run inside a turn works in the turn\'s slots, two at most in two bare ones, and queues once the turn is over', async () => {
    const e = setUp();
    const t = await whole(e, 'measure');
    const inner = Object.assign({}, e, { deps: Object.assign({}, e.deps, { env: { [s.WHOLE_ENV]: t.id } }) });
    const a = await run(inner, 'bare');
    const b = await run(inner, 'bare');
    assert.deepStrictEqual([a.slot, b.slot], ['bare', 'bare-2']);
    await assert.rejects(run(inner, 'bare', { wait: undefined, noWait: true }), /every bare slot of this whole turn is in use/);
    a.update({ serverPid: 7001 });
    const l = locksIn(e.scratch).find((x) => x.slot === 'bare');
    assert.deepStrictEqual([l.whole, l.serverPid, l.started, l.reserveGb], [t.id, 7001, t.since, 3.5]);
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

  // ---- the command itself, in processes of its own. FAKE stands in for Windows' process list (and ps): every pid named
  // in a lock or ticket that is alive counts as this tool, so what else runs on this machine changes nothing.
  const FAKE = path.join(tmp(), 'fake.js');
  fs.writeFileSync(FAKE, `
const cp = require('child_process'); const fs = require('fs'); const path = require('path');
const real = cp.spawnSync; const dir = process.env.WHOLE_TEST_SLOTS;
cp.spawnSync = (cmd, args, o) => {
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
  const start = (scratch, args) => {
    const c = spawn(process.execPath, ['--require', FAKE, path.join(__dirname, 'headless-test.js'), 'whole', '--scratch', scratch, ...args], { env: Object.assign({}, process.env, { WHOLE_TEST_SLOTS: path.join(scratch, 'slots') }), stdio: ['ignore', 'pipe', 'pipe'] });
    c.text = '';
    c.stdout.on('data', (d) => (c.text += d));
    c.stderr.on('data', (d) => (c.text += d));
    c.done = new Promise((r) => c.on('close', r));
    return c;
  };
  const once = (text, re) => assert.strictEqual((text.match(re) || []).length, 1, text);

  await test('whole: one line when it holds everything, one when it lets go; its command runs in between and gives the exit code', async () => {
    const scratch = tmp();
    const code = `console.log('OLDER COPIES BUILD UNDER '+process.env.FAETOUCHED_BUILD_SLOT);const fs=require('fs');const n=fs.readdirSync(process.argv[1]).filter(f=>/(lock|build)\\.json$/.test(f)).length;require(process.argv[2]).withBuildSlot('b',a=>console.log('SLOTS '+n+' build args '+a),{scratch:process.argv[3],freemem:()=>20,totalmem:()=>31});process.exit(7)`;
    const c = start(scratch, ['--what', 'a test', '--minutes', '1', '--', process.execPath, '-e', code, path.join(scratch, 'slots'), path.join(__dirname, 'headless-slots.js'), scratch]);
    assert.strictEqual(await c.done, 7, c.text);
    once(c.text, /WHOLE COMPUTER HELD since .* for up to 1 min: a test/g);
    once(c.text, /WHOLE COMPUTER LET GO after .* its command ended \(exit code 7\)/g);
    assert.match(c.text, /OLDER COPIES BUILD UNDER whole/);
    assert.match(c.text, /HELD[^]*SLOTS 8 build args -Dfaetouched\.build=build-1[^]*LET GO/);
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

  await test('whole: at its time limit and at its stop file it ends the command, with what that started, and lets go', async () => {
    for (const by of ['time', 'file']) {
      const scratch = tmp();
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

  await test('whole: a killed holder leaves slots that the next one takes, and three started together take turns', async () => {
    const scratch = tmp();
    const dead = start(scratch, ['--what', 'dies', '--minutes', '5']);
    await until('it holds', () => /HELD/.test(dead.text));
    dead.kill('SIGKILL');
    await dead.done;
    assert.strictEqual(locksIn(scratch).length, 8, 'nothing cleaned up after it');
    const log = path.join(scratch, 'slots', 'turns.txt');
    const code = `const fs=require('fs');fs.appendFileSync(process.argv[1],'in ');setTimeout(()=>fs.appendFileSync(process.argv[1],'out '),300)`;
    const three = [1, 2, 3].map((n) => start(scratch, ['--what', `taker ${n}`, '--minutes', '1', '--', process.execPath, '-e', code, log]));
    assert.deepStrictEqual(await Promise.all(three.map((c) => c.done)), [0, 0, 0], three.map((c) => c.text).join('\n'));
    assert.strictEqual(fs.readFileSync(log, 'utf8'), 'in out in out in out ');
    assert.deepStrictEqual(locksIn(scratch), []);
  });

  for (const d of roots) fs.rmSync(d, { recursive: true, force: true });
  console.log(`${passed} tests passed${failed ? `, ${failed} FAILED` : ''}`);
  process.exitCode = failed ? 1 : 0;
})();
