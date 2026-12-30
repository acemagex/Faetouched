// Tests for the pause while the author's game is open (tools/game-pause.js and its use in headless-slots.js,
// headless-test.js and whole-run.js). No server, build or game is started and the machine's real processes are never
// looked at: a plain node process stands in for the game, another for a server.
//   node tools/test-game-pause.js
process.env.FAETOUCHED_GAME_TIMES = '100,600,1500'; // look, grace, quiet: the real ones take minutes
const assert = require('assert');
const fs = require('fs');
const { tempDir, tempOutside } = require('./temp.js');
const os = require('os');
const path = require('path');
const { spawn } = require('child_process');
const game = require('./game-pause.js');
const s = require('./headless-slots.js');
const h = require('./headless-test.js');
const turns = require('./whole-run.js');

for (const k of [s.WHOLE_ENV, s.BUILD_ENV, game.BESIDE_ENV]) delete process.env[k];
const QUIET = 5 * 60000; // for the tests with a clock of their own

let passed = 0;
let failed = 0;
const roots = [];
const tmp = (make = tempDir) => {
  const d = make('game-test-');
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
async function until(what, fn, ms = 20000, text = () => '') {
  for (const end = Date.now() + ms; Date.now() < end; await pause(20)) if (fn()) return;
  throw new Error(`never happened: ${what}\n${text()}`);
}
const CLIENT = 'javaw net.minecraft.client.main.Main --assetIndex 17';
const client = (pid, ppid = 1) => ({ pid, ppid, name: 'javaw.exe', cmd: CLIENT });
const tool = (pid) => ({ pid, ppid: 1, name: 'node.exe', cmd: `node C:/x/tools/headless-test.js run ${path.basename(__filename)}` });
// A machine with a clock of its own: steps[n] runs after the nth wait.
const machine = (more = []) => {
  const m = { scratch: tmp(), list: [tool(process.pid), ...more], lists: 0, looks: 0, sleeps: 0, t: 1e12, steps: {}, said: [] };
  m.end = (pid) => { m.list = m.list.filter((p) => p.pid !== pid); };
  const slept = (ms) => { m.t += ms; m.sleeps++; if (m.steps[m.sleeps]) m.steps[m.sleeps](m); if (m.sleeps > 5000) throw new Error('waits for ever'); };
  m.deps = {
    processes: () => { m.lists++; return m.list; }, alive: (pid) => m.list.some((p) => p.pid === pid), now: () => m.t, sleep: async (ms) => slept(ms), sleepSync: slept,
    javaw: () => { m.looks++; return m.list.filter((p) => p.name === 'javaw.exe').map((p) => p.pid); },
    log: (x) => m.said.push(x), freemem: () => 25, totalmem: () => 31, env: {}, quietMs: QUIET, manyRuns: true,
  };
  return m;
};
const want = (kind, more = {}) => ({ kind, command: 'run', what: `a ${kind} run`, reserveGb: 1, ...more });
const lock = (m, slot, toolPid) => fs.writeFileSync(s.lockFile(m.scratch, slot), JSON.stringify({ slot, command: 'run', toolPid, reserveGb: 1, started: new Date().toISOString() }));
const look = (m) => s.gameLook(m.scratch, m.deps);

(async () => {
  await test('nothing starts while the game is open; it goes on five quiet minutes after, having listed the processes three times', async () => {
    for (const kind of ['pack', 'bare', 'build', 'place', 'whole']) {
      const m = machine([client(5001)]);
      let started = false;
      m.steps[30] = () => { assert.ok(!started, kind); m.end(5001); };
      const wait = 60;
      const h2 = kind === 'whole' ? await s.acquireAll({ scratch: m.scratch, wait }, { what: 'x' }, { ...m.deps, commandLine: 'node headless-test.js whole' })
        : await s.acquireSlot({ scratch: m.scratch, wait }, kind === 'place' ? want('pack', { command: 'hold', place: { minutes: 5 } }) : want(kind), m.deps);
      started = true;
      h2.release();
      assert.strictEqual(m.sleeps, 30 + QUIET / s.POLL_MS, kind);
      assert.ok(m.lists <= 3, `${kind}: ${m.lists} lists`);
      await assert.rejects(s.acquireSlot({ scratch: (m.end(5001), m.list.push(client(5002)), m.scratch), noWait: true }, want('bare'), m.deps), /author's game is open \(pid 5002\)/);
    }
  });

  await test('a game started again within the five minutes is found before anything starts', async () => {
    const m = machine([client(5001)]);
    m.steps[5] = () => m.end(5001);
    m.steps[20] = () => m.list.push(client(5002));
    m.steps[200] = () => m.end(5002);
    (await s.acquireSlot({ scratch: m.scratch, wait: 60 }, want('build'), m.deps)).release();
    assert.strictEqual(m.sleeps, 200 + QUIET / s.POLL_MS);
  });

  await test('the line keeps its order, and an evening of play does not use up the wait', async () => {
    const m = machine([client(5001)]);
    s.BUILD_SLOTS.slice(1).forEach((n) => lock(m, n, process.pid));
    const order = [];
    const one = async (name, at) => {
      const hh = await s.acquireSlot({ scratch: m.scratch, wait: 10 }, want('build', { ticketAt: at }), m.deps);
      order.push(name);
      await m.deps.sleep(1000);
      hh.release();
    };
    const evening = 6 * 3600000;
    const from = m.t;
    const watch = async () => { while (m.t - from < evening) await m.deps.sleep(60000); m.end(5001); };
    await Promise.all([one('third', 3000), one('first', 1000), one('second', 2000), watch()]);
    assert.deepStrictEqual(order, ['first', 'second', 'third']);
    assert.ok(m.t - from > evening);
    // the control: a wait for anything else does end
    const full = machine();
    s.BARE_SLOTS.forEach((n) => lock(full, n, process.pid));
    await assert.rejects(s.acquireSlot({ scratch: full.scratch, wait: 10 }, want('bare'), full.deps), /gave up waiting for a bare slot after 10 min/);
  });

  await test('waiting for the game costs one process list every five minutes for all waiters together', async () => {
    const m = machine([client(5001)]);
    const all = Array.from({ length: 15 }, () => s.acquireSlot({ scratch: m.scratch, wait: 10 }, want('build'), { ...m.deps, stopped: () => m.t > 1e12 + 3600000 }));
    const ends = await Promise.allSettled(all);
    assert.ok(ends.every((e) => /stopped/.test(e.reason)));
    assert.ok(m.lists <= 15 + 13, `${m.lists} lists in an hour`); // each looks once as it arrives
  });

  await test('a pid that Windows gave to another program holds nothing up for good', async () => {
    const m = machine([client(5001)]);
    m.steps[3] = () => { m.list = [tool(process.pid), { pid: 5001, ppid: 1, name: 'notepad.exe', cmd: 'notepad' }]; };
    (await s.acquireSlot({ scratch: m.scratch, wait: 60 }, want('bare'), m.deps)).release();
    assert.ok(m.sleeps * s.POLL_MS <= game.RECHECK_MS + QUIET + s.POLL_MS, String(m.sleeps));
  });

  await test('a held server and --allow-client start beside the game, ahead of a line that stands still', async () => {
    const m = machine([client(5001), tool(4001)]);
    fs.writeFileSync(path.join(m.scratch, 'slots', 'queue', `pack-${'1'.padStart(15, '0')}-4001-aaaaaa.json`), JSON.stringify({ toolPid: 4001, needGb: 1 }));
    (await s.acquireSlot({ scratch: m.scratch, noWait: true }, want('pack', { besideGame: true }), m.deps)).release();
    (await s.acquireSlot({ scratch: m.scratch, noWait: true }, want('pack'), { ...m.deps, env: { [game.BESIDE_ENV]: 'the author asked' } })).release();
    m.end(5001);
    m.t += QUIET + 1;
    game.standing(m.scratch, m.deps); // notes the closing
    m.t += QUIET + 1;
    await assert.rejects(s.acquireSlot({ scratch: m.scratch, noWait: true }, want('pack', { besideGame: true }), m.deps), /1 run\(s\) ahead/, 'with no game the line counts');
  });

  await test('a hidden test client that a slot\'s holder started is not the author\'s game', async () => {
    const m = machine([tool(4001), client(5001, 4001)]);
    lock(m, 'pack-1', 4001);
    (await s.acquireSlot({ scratch: m.scratch, noWait: true }, want('build'), m.deps)).release();
    assert.strictEqual(look(m), null);
    const lists = m.lists;
    m.t += game.LOOK_MS + 1;
    assert.strictEqual(look(m), null);
    assert.strictEqual(m.lists, lists, 'and once known it is not asked about again');
    m.list.push(client(5002));
    m.t += game.LOOK_MS + 1;
    assert.match(look(m).why, /game is open \(pid 5002\)/);
    // the check of a run that holds its slot
    const opts = { scratch: m.scratch, pack: 'C:/pack', mods: 'C:/pack/minecraft/mods' };
    assert.throws(() => h.checkNoClient(opts, m.deps), (e) => e.clientOpen && /pid 5002\)/.test(e.message));
    m.end(5002);
    h.checkNoClient(opts, m.deps);
  });

  await test('the look for a game that opens beside running work: one for all tools in ten seconds, and no list without a new javaw', () => {
    const m = machine();
    for (let i = 0; i < 20; i++) assert.strictEqual(look(m), null);
    assert.deepStrictEqual([m.looks, m.lists], [1, 0]);
    m.list.push(client(5001));
    assert.strictEqual(look(m), null);
    m.t += game.LOOK_MS;
    assert.ok(look(m).open);
    for (let i = 0; i < 20; i++) assert.ok(look(m).open);
    assert.deepStrictEqual([m.looks, m.lists], [2, 1]);
    assert.strictEqual(s.gameLook(path.join(m.scratch, 'nothing here'), m.deps), null, 'a clone without the test folder never pauses');
  });

  await test('a mutant set pauses before its next piece, gives its slot back meanwhile, and goes on at its old place for the rest of its time', () => {
    const m = machine();
    const deps = { ...m.deps, scratch: m.scratch, keep: true };
    m.list[0].cmd = `node ${__filename}`;
    const locks = () => fs.readdirSync(path.join(m.scratch, 'slots')).filter((f) => f.endsWith('.build.json')).length;
    const pieces = [];
    const piece = (n) => s.withBuildSlot(`piece ${n}`, () => { pieces.push([n, m.t]); m.t += 15000; }, deps);
    piece(1);
    const ticketAt = m.t - 15000;
    m.list.push(client(5001));
    let sawTicket = null;
    m.steps[3] = () => { assert.deepStrictEqual([pieces.length, locks()], [1, 0]); sawTicket = fs.readdirSync(path.join(m.scratch, 'slots', 'queue'))[0]; };
    m.steps[10] = () => m.end(5001);
    piece(2);
    assert.strictEqual(m.sleeps, 10 + QUIET / s.POLL_MS);
    assert.ok(sawTicket.includes(String(ticketAt)), `${sawTicket} is not of ${ticketAt}`);
    assert.match(m.said.join('\n'), /paused before piece 2: the author's game is open/);
    // 4 minutes in all: 15 s before the pause, so 225 s after it, 15 pieces with the second
    const lists = m.lists;
    for (let n = 3; n <= 16; n++) piece(n);
    assert.strictEqual(m.lists, lists, 'the slot is kept');
    assert.strictEqual(locks(), 0, 'its time over, it is given back');
  });

  await test('slots says in its first line that everything stands still, and when it goes on', () => {
    const m = machine([client(5001)]);
    assert.match(s.status(m.scratch, m.deps), /^EVERYTHING STANDS STILL: the author's game is open \(pid 5001\)/);
    assert.doesNotMatch(s.status(m.scratch, m.deps), /may start now/, 'and does not contradict itself');
    m.end(5001);
    assert.match(s.status(m.scratch, m.deps), /^EVERYTHING STANDS STILL: the author's game closed at \d\d:\d\d: nothing starts before \d\d:\d\d/);
    m.t += QUIET;
    assert.match(s.status(m.scratch, m.deps), /^pack slots[^]*a new build may start now/);
  });

  await test('whileGame waits as long as the look finds the game', async () => {
    let left = 3;
    const said = [];
    await turns.whileGame('x', { look: () => (left-- > 0 ? { open: true, why: 'the game' } : null), sleep: async () => {}, log: (x) => said.push(x) });
    assert.deepStrictEqual([left, said], [-1, ['paused: the game']]);
  });

  // ---- what a review of the first version found (2026-12-23)
  const OPTS = (m) => ({ scratch: m.scratch, pack: 'C:/pack', mods: 'C:/pack/minecraft/mods' });
  await test('only what Prism started is the author\'s game: no tool that names the pack folder, and no test client cut loose from its slot', async () => {
    const m = machine([
      { pid: 5001, ppid: 1, name: 'java.exe', cmd: 'java -jar vineflower.jar C:/pack/minecraft/mods/x.jar' },
      { pid: 5002, ppid: 1, name: 'javap.exe', cmd: 'javap -cp C:/pack/minecraft/mods/x.jar a.B' },
      { pid: 5003, ppid: 77, name: 'java.exe', cmd: 'java net.minecraft.client.main.Main --gameDir C:/copy --assetIndex 17' },
    ]);
    h.checkNoClient(OPTS(m), m.deps);
    assert.strictEqual(look(m), null);
    (await s.acquireSlot({ scratch: m.scratch, noWait: true }, want('build'), m.deps)).release();
    assert.match(s.status(m.scratch, m.deps), /^pack slots[^]*a test client runs outside the slots: pid 5003/);
    await assert.rejects(s.acquireAll({ scratch: m.scratch, noWait: true }, { what: 'x' }, { ...m.deps, commandLine: 'node headless-test.js whole' }), /a test client runs outside the slots \(pid 5003\)/);
    m.list.push({ pid: 5004, ppid: 1, name: 'java.exe', cmd: 'java -cp NewLaunch.jar org.prismlauncher.EntryPoint' });
    await assert.rejects(s.acquireSlot({ scratch: m.scratch, noWait: true }, want('build'), m.deps), /author's game is open \(pid 5004\)/, 'whatever Java Prism uses');
  });

  await test('a game that ended while the list was made is not noted', () => {
    const m = machine();
    assert.strictEqual(game.record(m.scratch, [client(5001)], m.deps), null);
    assert.ok(!fs.existsSync(game.stateFile(m.scratch)));
  });

  await test('at the author\'s word a whole turn and a place start beside the game too, ahead of the line', async () => {
    const m = machine([client(5001), tool(4001)]);
    for (const kind of ['pack', 'whole']) fs.writeFileSync(path.join(m.scratch, 'slots', 'queue', `${kind}-${'1'.padStart(15, '0')}-4001-aaaaaa.json`), JSON.stringify({ id: 'z', toolPid: 4001, needGb: 1 }));
    const deps = { ...m.deps, commandLine: 'node headless-test.js whole', env: { [game.BESIDE_ENV]: 'the author asked' } };
    (await s.acquireAll({ scratch: m.scratch, noWait: true }, { what: 'x' }, deps)).release();
    (await s.acquireSlot({ scratch: m.scratch, noWait: true }, want('pack', { command: 'hold', place: { minutes: 5 } }), deps)).release();
    await assert.rejects(s.acquireAll({ scratch: m.scratch, noWait: true }, { what: 'x' }, { ...deps, env: {} }), /whole turn\(s\) ahead|author's game is open/);
  });

  await test('running work sees a game that is started again within the five minutes', () => {
    const m = machine([client(5001)]);
    assert.ok(look(m).open);
    m.end(5001);
    assert.strictEqual(look(m).open, false);
    m.list.push(client(5002));
    m.t += game.LOOK_MS + 1;
    assert.match(look(m).why, /game is open \(pid 5002\)/);
  });

  await test('a pid once known as another program\'s is forgotten when that ends', () => {
    const m = machine([{ pid: 5001, ppid: 1, name: 'javaw.exe', cmd: 'javaw -jar other.jar' }]);
    assert.strictEqual(look(m), null);
    m.end(5001);
    m.t += game.LOOK_MS + 1;
    const lists = m.lists;
    assert.strictEqual(look(m), null);
    assert.strictEqual(m.lists, lists, 'which takes no list');
    m.list.push(client(5001));
    m.t += game.LOOK_MS + 1;
    assert.ok(look(m).open);
  });

  await test('a waiter that may run beside the game and lacks memory lists the processes every five minutes only', async () => {
    const m = machine([client(5001)]);
    await assert.rejects(s.acquireSlot({ scratch: m.scratch, wait: 60 }, want('pack', { besideGame: true }), { ...m.deps, freemem: () => 2 }), /gave up waiting/);
    assert.ok(m.lists <= 15, `${m.lists} lists in an hour`);
  });

  await test('a look noted in the future (the clock was set back) is made again', () => {
    const m = machine([client(5001)]);
    fs.writeFileSync(game.stateFile(m.scratch), JSON.stringify({ pid: 5001, since: m.t, checked: m.t + 9e6 }));
    assert.strictEqual(game.standing(m.scratch, m.deps).due, true);
    assert.ok(!game.standing(m.scratch, m.deps).due, 'by the first who asks, not by all');
  });

  await test('a server whose game opened while its folder was made is not started', async () => {
    const m = machine();
    fs.writeFileSync(game.stateFile(m.scratch), JSON.stringify({ pid: process.pid, since: Date.now(), checked: Date.now() }));
    await assert.rejects(h.runServer({ scratch: m.scratch }, {}, { exe: 'nothing-to-start' }, m.scratch, null), (e) => e.gameOpened === true);
  });

  // ---- with real processes and short times (FAETOUCHED_GAME_TIMES above)
  // Stands in for tasklist and the process list: every live pid named in a lock or ticket is this tool, and the pid in
  // game.txt, while it lives, is a game client.
  const FAKE = path.join(tmp(), 'fake.js');
  fs.writeFileSync(FAKE, `
const cp = require('child_process'); const fs = require('fs'); const path = require('path');
const os = require('os'); os.freemem = () => 25 * 2 ** 30; os.totalmem = () => 31 * 2 ** 30;
const real = cp.spawnSync; const dir = process.env.GAME_TEST_SLOTS;
const live = (p) => { try { process.kill(p, 0); return true; } catch (e) { return false; } };
cp.spawnSync = (cmd, args, o) => {
  if (!['powershell', 'ps', 'tasklist'].includes(cmd)) return real(cmd, args, o);
  let g = 0;
  try { g = Number(fs.readFileSync(path.join(dir, '..', 'game.txt'), 'utf8')); } catch (e) {}
  if (!g || !live(g)) g = 0;
  if (cmd === 'tasklist') return { status: 0, stdout: g ? '"javaw.exe","' + g + '","Console","1","1 K"' : '', stderr: '' };
  const pids = new Set([process.pid]);
  for (const d of [dir, path.join(dir, 'queue')]) for (const f of fs.readdirSync(d).filter((x) => x.endsWith('.json'))) {
    try { pids.add(JSON.parse(fs.readFileSync(path.join(d, f), 'utf8')).toolPid); } catch (e) {}
  }
  const list = [...pids].filter((p) => p && live(p) && p !== g).map((p) => [p, 'node.exe', 'node headless-test.js']);
  if (g) list.push([g, 'javaw.exe', '${CLIENT}']);
  return { status: 0, stderr: '', stdout: cmd === 'ps' ? list.map((p) => p[0] + ' 1 1000 ' + p[2]).join(String.fromCharCode(10)) : JSON.stringify(list.map((p) => ({ ProcessId: p[0], ParentProcessId: 1, Name: p[1], CommandLine: p[2], WorkingSetSize: 0 }))) };
};
`);
  const real = () => {
    const scratch = tmp(tempOutside);
    fs.mkdirSync(path.join(scratch, 'server', 'libraries'), { recursive: true }); // the install a slot's folder is made from
    const r = { scratch, kids: [] };
    r.game = () => {
      const g = spawn(process.execPath, ['-e', 'setInterval(() => {}, 1000)'], { stdio: 'ignore' });
      fs.writeFileSync(path.join(scratch, 'game.txt'), String(g.pid));
      r.kids.push(g);
      return g;
    };
    r.start = (args) => {
      const c = spawn(process.execPath, ['--require', FAKE, ...args], { env: { ...process.env, GAME_TEST_SLOTS: path.join(scratch, 'slots') }, stdio: ['ignore', 'pipe', 'pipe'] });
      r.kids.push(c);
      c.text = '';
      for (const o of [c.stdout, c.stderr]) o.on('data', (d) => (c.text += d));
      c.done = new Promise((ok) => c.on('close', ok));
      return c;
    };
    r.end = () => r.kids.forEach((c) => c.kill('SIGKILL'));
    return r;
  };
  const TOOL = path.join(__dirname, 'headless-test.js');
  // Runs a stand-in server through the run's own way: slot, watch, stop, and the run made again.
  const SERVER = path.join(path.dirname(FAKE), 'server.js');
  fs.writeFileSync(SERVER, `
const h = require(process.argv[2]); const fs = require('fs'); const path = require('path');
const [, , , scratch, ms, allow] = process.argv;
const opts = { scratch, memory: 1, timeout: 5, bare: true, extraMods: [], allowClient: allow === 'allow', pack: 'C:/pack', mods: 'C:/pack/minecraft/mods' };
const code = "console.log('START');const e=setTimeout(()=>{console.log('Done (1.0s)! For help');},"+ms+");process.stdin.on('data',()=>process.exit(0))";
let n = 0;
h.inSlotAgain(opts, 'bare', async () => {
  const dir = path.join(scratch, 'run-' + ++n); fs.mkdirSync(dir, { recursive: true });
  opts.serverDir = dir;
  const r = await h.runServer(opts, {}, { exe: process.execPath, args: ['-e', code] }, dir, null);
  console.log('VERDICT of run ' + n + ' exit ' + r.exit + ' killed ' + r.killed);
}).catch((e) => { console.log('ERROR ' + e.stack); process.exitCode = 1; });
`);

  await test('a server run that is not done when the grace is over is stopped and made again after the game; its verdict is of a whole run', async () => {
    const r = real();
    try {
      const c = r.start([SERVER, TOOL, r.scratch, '1800']);
      await until('the server runs', () => fs.existsSync(path.join(r.scratch, 'run-1', 'console.log')) && /START/.test(fs.readFileSync(path.join(r.scratch, 'run-1', 'console.log'), 'utf8')), 20000, () => c.text);
      const g = r.game();
      await until('it is stopped', () => /stopped for the author's game: this run gave no verdict/.test(c.text));
      assert.ok(!/Done/.test(fs.readFileSync(path.join(r.scratch, 'run-1', 'console.log'), 'utf8')), 'stopped, not left to end by itself');
      await until('it gave its slot back', () => !fs.readdirSync(path.join(r.scratch, 'slots')).some((f) => f.endsWith('.lock.json')));
      await pause(400);
      assert.ok(!fs.existsSync(path.join(r.scratch, 'run-2')), 'nothing starts beside the game');
      g.kill('SIGKILL');
      assert.strictEqual(await c.done, 0, c.text);
      assert.deepStrictEqual(c.text.match(/VERDICT.*/g), ['VERDICT of run 2 exit 0 killed null'], c.text);
    } finally {
      r.end();
    }
  });

  await test('a server run that ends within the grace keeps its verdict, and one with --allow-client is left alone', async () => {
    for (const [ms, allow] of [['400', 'no'], ['1800', 'allow']]) {
      const r = real();
      try {
        const c = r.start([SERVER, TOOL, r.scratch, ms, allow]);
        await until('the server runs', () => fs.existsSync(path.join(r.scratch, 'run-1', 'console.log')), 20000, () => c.text);
        r.game();
        assert.strictEqual(await c.done, 0, c.text);
        assert.deepStrictEqual(c.text.match(/VERDICT.*/g), ['VERDICT of run 1 exit 0 killed null'], c.text);
      } finally {
        r.end();
      }
    }
  });

  await test('a whole turn ends two minutes into the game; one that pauses by itself keeps its turn, and its clock stands still', async () => {
    const r = real();
    try {
      const plain = r.start([TOOL, 'whole', '--scratch', r.scratch, '--what', 'x', '--minutes', '1', '--', process.execPath, '-e', 'setInterval(() => {}, 1000)']);
      await until('it holds', () => /HELD/.test(plain.text));
      const g = r.game();
      assert.strictEqual(await plain.done, 1, plain.text);
      assert.match(plain.text, /LET GO .*the author's game opened/);
      g.kill('SIGKILL');
      await pause(1700); // the quiet time, which another turn would wait for anyway
      // 0.15 min = 9 s; the pieces take 3 s, twice that on a busy PC, beside a pause of about 9 s
      const code = "const t=require(process.argv[1]);(async()=>{for(let i=0;i<10;i++){await t.whileGame(process.argv[2]);console.log('piece');await new Promise(r=>setTimeout(r,300))}process.exit(5)})()";
      const pauses = r.start([TOOL, 'whole', '--scratch', r.scratch, '--what', 'y', '--minutes', '0.15', '--pauses', '--', process.execPath, '-e', code, path.join(__dirname, 'whole-run.js'), r.scratch]);
      const pieces = () => (pauses.text.match(/^piece$/gm) || []).length;
      await until('two pieces', () => pieces() >= 2);
      const g2 = r.game();
      await until('it says so', () => /stands still until it has closed/.test(pauses.text) && /^paused: /m.test(pauses.text));
      const n = pieces();
      await pause(8000);
      assert.strictEqual(pieces(), n, 'no piece beside the game');
      g2.kill('SIGKILL');
      assert.strictEqual(await pauses.done, 5, pauses.text);
      assert.match(pauses.text, /the turn goes on/);
      assert.strictEqual(pieces(), 10);
    } finally {
      r.end();
    }
  });

  // ---- another heavy game (settings "otherGames")
  const POE = 'C:/Program Files (x86)/Steam/steamapps/common/Path of Exile 2/PathOfExileSteam.exe'.split('/').join(path.sep === '/' ? '/' : '\\');
  const poe = (pid = 6001, more = {}) => ({ pid, ppid: 1, name: 'PathOfExileSteam.exe', exe: POE, cmd: null, memGb: 7, ...more });
  const chosen = (otherGames, more = []) => {
    const m = machine(more);
    if (otherGames) s.writeSettings(m.scratch, { otherGames });
    m.low = [];
    m.deps.setGentle = (on, root) => m.low.push([on, root]);
    m.deps.heavy = () => { m.heavies = (m.heavies || 0) + 1; return m.list.filter((p) => p.memGb >= 1 && !/^java/.test(p.name)).map((p) => p.pid); };
    return m;
  };
  const now = (m, kind, more) => s.acquireSlot({ scratch: m.scratch, noWait: true }, want(kind, more), m.deps);
  const wholeNow = (m, more = {}, opts = { noWait: true }) => s.acquireAll({ scratch: m.scratch, ...opts }, { what: 'x', ...more }, { ...m.deps, commandLine: 'node headless-test.js whole' });

  await test('a heavy game is told by its folder and memory, not a launcher, SteamVR, the ShipCoop runs\' game or a small one', () => {
    const at = (exe, more) => ({ pid: 1, name: path.win32.basename(exe), exe, memGb: 3, ...more });
    const steam = 'D:\\SteamLibrary\\steamapps\\common\\';
    const yes = [poe(), at(`${steam}The Witcher 3\\bin\\x64\\witcher3.exe`), at('C:\\XboxGames\\Halo\\Content\\halo.exe'), at('C:\\Program Files\\Epic Games\\Control\\Control.exe')];
    const no = [poe(1, { memGb: 0.4 }), at(`${steam}SteamVR\\bin\\vrcompositor.exe`), at(`${steam}wallpaper_engine\\wallpaper64.exe`), at(`${steam}Hardspace Shipbreaker\\Shipbreaker.exe`),
      at('C:\\Program Files\\Epic Games\\UE_5.6\\Engine\\UnrealEditor.exe'), at('C:\\Program Files\\Epic Games\\Launcher\\x\\EpicGamesLauncher.exe'), at('C:\\Program Files (x86)\\Steam\\steam.exe'), at('C:\\x\\chrome.exe'), { pid: 1, name: 'MsMpEng.exe', exe: null, memGb: 2 }];
    assert.deepStrictEqual(game.otherGames([...yes, ...no]), yes);
    const own = { pid: 1, name: 'odd.exe', exe: null, memGb: 2 };
    assert.deepStrictEqual(game.otherGames([own, poe()], { games: ['Odd.exe'], notGames: ['pathofexilesteam.exe'] }), [own]);
  });

  await test('off unless chosen: nothing waits, nothing is lowered, nothing looks for it; slots only says that it is there', async () => {
    const m = chosen(null, [poe()]);
    (await now(m, 'pack', { reserveGb: 7.5 })).release();
    (await wholeNow(m)).release();
    assert.strictEqual(look(m), null);
    assert.deepStrictEqual([m.heavies, m.low], [undefined, []]);
    assert.strictEqual(fs.existsSync(game.stateFile(m.scratch, game.OTHER)), false);
    assert.match(s.status(m.scratch, m.deps), /^another heavy game is open \(PathOfExileSteam\.exe, pid 6001\): nothing is done about it/);
  });

  await test('still: as beside Minecraft, five quiet minutes included', async () => {
    const m = chosen('still', [poe()]);
    m.steps[30] = () => m.end(6001);
    (await s.acquireSlot({ scratch: m.scratch, wait: 60 }, want('build'), m.deps)).release();
    assert.strictEqual(m.sleeps, 30 + QUIET / s.POLL_MS);
    assert.ok(m.said.some((l) => /author's game is open \(PathOfExileSteam\.exe, pid 6001\)/.test(l)), m.said.join('\n'));
    m.list.push(poe(6002));
    await assert.rejects(now(m, 'bare'), /PathOfExileSteam\.exe, pid 6002/);
    await assert.rejects(wholeNow(m, { pauses: true }), /PathOfExileSteam/);
    assert.match(s.status(m.scratch, m.deps), /^EVERYTHING STANDS STILL: the author's game is open \(PathOfExileSteam/);
    m.t += 60000;
    assert.match(s.gameLook(m.scratch, { ...m.deps, small: true }).why, /PathOfExileSteam/);
    assert.deepStrictEqual(m.low, []);
  });

  await test('gentle: small work starts at the lowest priority; a client, a whole turn and much memory wait until the game closes, no longer', async () => {
    const m = chosen('gentle', [poe()]);
    for (const [kind, reserveGb] of [['build', 2.5], ['bare', 1.75]]) (await now(m, kind, { reserveGb })).release();
    assert.deepStrictEqual(m.low, [[true, process.pid], [true, process.pid]]);
    await assert.rejects(now(m, 'pack', { reserveGb: 7.5 }), /PathOfExileSteam/);
    await assert.rejects(now(m, 'bare', { what: 'anneal, its looks', client: true }), /PathOfExileSteam/);
    (await now(m, 'build', { what: 'compile the client driver' })).release(); // the label says nothing
    m.low.pop();
    await assert.rejects(wholeNow(m), /PathOfExileSteam/);
    (await wholeNow(m, { pauses: true })).release();
    assert.match(s.status(m.scratch, m.deps), /^WORKING GENTLY: the author's game is open \(PathOfExileSteam\.exe, pid 6001, since \d\d:\d\d\): builds/);
    m.sleeps = 0;
    m.steps[30] = () => m.end(6001);
    (await s.acquireSlot({ scratch: m.scratch, wait: 60 }, want('pack', { reserveGb: 7.5 }), m.deps)).release();
    assert.strictEqual(m.sleeps, 30);
  });

  await test('gentle: a build waits behind no older server run that says it starts a client, or whose older copy says so in its label', async () => {
    for (const [fields, waits] of [[{ what: 'x', client: true }, false], [{ what: 'a hidden client', client: false }, true], [{ what: 'a hidden client' }, false], [{ what: 'x' }, true]]) {
      const m = chosen('gentle', [poe(), tool(4001)]);
      m.deps.freemem = () => 5; // too little for the server beside it, enough for a build
      fs.writeFileSync(path.join(m.scratch, 'slots', 'queue', `bare-${'1'.padStart(15, '0')}-4001-aaaaaa.json`), JSON.stringify({ toolPid: 4001, needGb: 4, slots: 3, ...fields }));
      const build = now(m, 'build');
      if (waits) await assert.rejects(build, /an older server run goes first/, JSON.stringify(fields));
      else (await build).release();
    }
  });

  await test('gentle: what waits for the game to close holds up no small work, and goes first again afterwards', async () => {
    const m = chosen('gentle', [poe()]);
    const order = [];
    const take = async (name, p) => { const x = await p; order.push(name); x.release(); };
    const all = [
      take('whole', wholeNow(m, {}, { wait: 60 })),
      take('server', s.acquireSlot({ scratch: m.scratch, wait: 60 }, want('pack', { reserveGb: 7.5, ticketAt: 1000 }), m.deps)),
    ];
    await m.deps.sleep(1);
    all.push(take('build', s.acquireSlot({ scratch: m.scratch, wait: 60 }, want('build', { reserveGb: 2.5 }), m.deps)));
    all.push(take('pausing turn', wholeNow(m, { pauses: true }, { wait: 60 })));
    for (let i = 0; i < 20; i++) await m.deps.sleep(1000);
    assert.deepStrictEqual([...order].sort(), ['build', 'pausing turn']);
    m.end(6001);
    await Promise.all(all);
    assert.deepStrictEqual(order.slice(2), ['server', 'whole']);
  });

  await test('gentle, for work that runs already: small work is lowered and raised again, big work is told to end', () => {
    const m = chosen('gentle');
    const ask = (small) => { m.t += game.OTHER_LOOK_MS; return s.gameLook(m.scratch, { ...m.deps, small, root: 77 }); };
    assert.strictEqual(ask(true), null);
    m.list.push(poe());
    assert.strictEqual(ask(true), null);
    assert.deepStrictEqual(m.low, [[false, 77], [true, 77]]);
    assert.match(ask(false).why, /PathOfExileSteam/);
    const lists = m.lists;
    for (let i = 0; i < 5; i++) ask(true);
    assert.strictEqual(m.lists, lists, 'an open game is not looked for again at each look');
    m.end(6001);
    assert.strictEqual(ask(true), null);
    assert.deepStrictEqual(m.low[m.low.length - 1], [false, 77]);
    // Minecraft beside it: everything stands still, whatever was chosen for the other
    m.list.push(client(5001));
    m.t += 60000;
    assert.match(ask(true).why, /pid 5001/);
  });

  await test('the lowest priority reaches a process and what it started, later children too, and goes away again', async () => {
    const { PRIORITY_LOW, PRIORITY_NORMAL } = os.constants.priority;
    const code = `const { spawn } = require('child_process'); const kid = () => console.log(spawn(process.execPath, ['-e', 'setInterval(() => {}, 1000)']).pid); kid(); process.stdin.on('data', kid);`;
    const child = spawn(process.execPath, ['-e', code], { stdio: ['pipe', 'pipe', 'inherit'] });
    const kids = [];
    child.stdout.on('data', (d) => kids.push(...String(d).trim().split(/\s+/).map(Number)));
    try {
      await until('the first child', () => kids.length === 1);
      s.setGentle(true, child.pid);
      assert.deepStrictEqual([child.pid, kids[0]].map((p) => os.getPriority(p)), [PRIORITY_LOW, PRIORITY_LOW]);
      child.stdin.write('x');
      await until('the second child', () => kids.length === 2);
      assert.strictEqual(os.getPriority(kids[1]), PRIORITY_LOW);
      assert.strictEqual(os.getPriority(process.pid), PRIORITY_NORMAL);
      s.setGentle(false, child.pid);
      assert.deepStrictEqual([child.pid, ...kids].map((p) => os.getPriority(p)), [PRIORITY_NORMAL, PRIORITY_NORMAL, PRIORITY_NORMAL]);
    } finally {
      for (const p of [...kids, child.pid]) process.kill(p);
    }
  });

  await test('the choice is kept beside the cap on pack slots, and a wrong word is refused', () => {
    const { scratch } = machine();
    assert.strictEqual(s.readSettings(scratch).otherGames, 'off');
    s.writeSettings(scratch, { packSlots: 2 });
    s.writeSettings(scratch, { otherGames: 'gentle' });
    assert.deepStrictEqual([s.readSettings(scratch).packSlots, s.readSettings(scratch).otherGames], [2, 'gentle']);
    assert.throws(() => s.writeSettings(scratch, { otherGames: 'slow' }), /off, gentle or still/);
    assert.strictEqual(h.parseArgs(['slots', '--other-games', 'still']).otherGames, 'still');
    assert.throws(() => h.parseArgs(['run', '--other-games', 'still']), /for the slots command/);
  });

  await test('--pauses is refused without a command, and for anything but whole', async () => {
    const r = real();
    for (const args of [['whole', '--what', 'x', '--minutes', '1', '--pauses'], ['run', '--pauses']]) assert.strictEqual(await r.start([TOOL, ...args, '--scratch', r.scratch]).done, 2, args.join(' '));
  });

  for (const d of roots) fs.rmSync(d, { recursive: true, force: true, maxRetries: 5 });
  console.log(`${passed} tests passed${failed ? `, ${failed} FAILED` : ''}`);
  process.exitCode = failed ? 1 : 0;
})();
