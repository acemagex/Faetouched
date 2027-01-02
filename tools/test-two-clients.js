// Tests for two test clients at once ("a client's turn" in tools/headless-slots.js, `headless-test.js client`).
// The same scenes then run on copies of the tools with a planted fault, and each fault must make one of them fail. Older copies
// of the line's module, taken from git, must start nothing beside a client; a clone without those commits leaves that scene out.
// Made-up slots, processes and memory; the machine's real line is never touched.
//   node tools/test-two-clients.js
'use strict';
const assert = require('assert');
const fs = require('fs');
const path = require('path');
const { spawnSync } = require('child_process');
const { tempDirTillExit } = require('./temp.js');

const TOOLS = ['headless-slots.js', 'headless-test.js', 'whole-run.js', 'line.js'];
const load = (dir) => ({ s: require(path.join(dir, TOOLS[0])), test: require(path.join(dir, TOOLS[1])), turn: require(path.join(dir, TOOLS[2])), line: require(path.join(dir, TOOLS[3])) });
const real = load(__dirname);
for (const k of Object.keys(process.env)) if (k.startsWith('FAETOUCHED_')) delete process.env[k];
process.setMaxListeners(0); // every turn lets go when its process ends, and here one process plays them all

const home = tempDirTillExit('two-clients-');
let over = false; // the scene has ended: whoever still waits stops
const asked = (p) => (p.catch(() => {}), p); // a scene that failed leaves its waiters
const pause = (ms) => new Promise((r) => setTimeout(r, ms));
async function until(what, fn) {
  for (const end = Date.now() + 3000; Date.now() < end; await pause(15)) if (fn()) return;
  throw new Error(`never happened: ${what}`);
}
const KINDS = ['pack', 'bare', 'build'];
const NOW = { noWait: true };

// A scratch folder, and a computer with made-up programs and memory. Every real turn here has this process's pid; `other` is one
// of another program, which can be killed.
function scene({ s }, settings = {}) {
  const scratch = fs.mkdtempSync(path.join(home, 's-'));
  const slots = path.join(scratch, 'slots');
  const queue = path.join(slots, 'queue');
  fs.mkdirSync(queue, { recursive: true });
  fs.writeFileSync(path.join(scratch, '.faetouched-headless'), 'test\n');
  const list = [];
  const start = (pid, more = {}) => list.some((p) => p.pid === pid) || list.push({ pid, ppid: 1, name: 'node.exe', cmd: 'node C:/x/tools/headless-test.js client', memGb: 0.1, ...more });
  const old = (f) => fs.utimesSync(f, new Date(Date.now() - 60000), new Date(Date.now() - 60000)); // so that the process list judges it
  const write = (slot, body) => {
    fs.writeFileSync(s.lockFile(scratch, slot), JSON.stringify({ slot, reserveGb: 0, started: new Date().toISOString(), ...(/^build-/.test(slot) ? { build: true } : {}), ...body }));
    old(s.lockFile(scratch, slot));
  };
  start(process.pid);
  const e = {
    s, scratch, start, write, unused: () => 0, free: 25, shift: 0, said: [], list,
    end: (pid) => list.splice(list.findIndex((p) => p.pid === pid), 1),
    java: (pid, ppid, memGb, more = {}) => start(pid, { ppid, memGb, name: 'java.exe', cmd: 'java net.minecraft.client.main.Main --assetIndex 17', ...more }),
    locks: () => s.ALL_SLOTS.map((n) => s.lockFile(scratch, n)).filter((f) => fs.existsSync(f)).map((f) => JSON.parse(fs.readFileSync(f, 'utf8'))),
    of: (t) => e.locks().filter((l) => l.whole === t.id).map((l) => l.slot),
    tickets: (kind) => fs.readdirSync(queue).filter((f) => f.startsWith(`${kind}-`) && f.endsWith('.json')),
    ticket: (kind, pid, at, more = {}) => {
      start(pid);
      const f = path.join(queue, `${kind}-${String(at).padStart(15, '0')}-${pid}-aaaaaa.json`);
      fs.writeFileSync(f, JSON.stringify({ toolPid: pid, needGb: 1, id: `${pid}-x`, ...more }));
      old(f);
    },
    last: () => JSON.parse(fs.readFileSync(path.join(slots, 'whole-last.json'), 'utf8')),
    client: (what, gb = 3, opts = {}, folder = what) => asked(s.acquireAll({ scratch, ...opts }, { what, minutes: 10, client: { gb, folder } }, e.deps)),
    whole: (opts = NOW) => asked(s.acquireAll({ scratch, ...opts }, { what: 'a timed run' }, e.deps)),
    run: (kind, opts = NOW, want = {}, env = {}, by = s) => asked(by.acquireSlot({ scratch, ...opts }, { kind, command: 'run', heapGb: 1, reserveGb: 1, keepFreeGb: 0, what: 'a run', ...want }, { ...e.deps, env })),
    // another program's client, which holds every slot
    other: (pid = 5001, gb = 3) => {
      start(pid);
      const t = { id: `${pid}-other` };
      for (const n of s.ALL_SLOTS) write(n, { command: 'client', what: 'the other', whole: t.id, collecting: false, client: { gb, folder: 'theirs' }, toolPid: pid });
      return t;
    },
  };
  e.deps = { env: {}, processes: () => list.slice(), alive: (pid) => list.some((p) => p.pid === pid), freemem: () => e.free, unusedMs: () => e.unused(), totalmem: () => 31, now: () => Date.now() + e.shift, log: (x) => e.said.push(x), pollMs: 15, quietMs: 0, manyRuns: true, stopped: () => over, commandLine: 'node headless-test.js client' };
  e.status = () => s.status(scratch, e.deps).split('\n');
  fs.writeFileSync(path.join(scratch, 'settings.json'), JSON.stringify(settings));
  return e;
}
const sharesAll = (e, ...turns) => {
  assert.strictEqual(e.locks().length, 9, 'every slot is locked');
  for (const t of turns) for (const k of KINDS) assert.ok(e.of(t).some((n) => n.startsWith(k)), `each has a ${k} slot`);
  assert.strictEqual(turns.reduce((n, t) => n + e.of(t).length, 0), 9);
};

// What older copies know: the newest without a client's turn, then ever older ones, the last from before there was a whole turn.
const OLD = ['1c54bd6b3', 'ea2b09ba3', '8bdf6848e', '54785e888', 'bed94e02d', '82eb59d57', '4edcb3a99'];
function oldCopies() {
  const git = (commit, f) => spawnSync('git', ['-C', path.join(__dirname, '..'), 'show', `${commit}:tools/${f}`], { encoding: 'utf8', windowsHide: true, maxBuffer: 1 << 26 });
  const got = [];
  for (const commit of OLD) {
    const dir = path.join(home, `old-${commit}`);
    if (!fs.existsSync(dir)) {
      const take = (f) => {
        const r = git(commit, f);
        if (r.status !== 0) return false;
        fs.mkdirSync(dir, { recursive: true });
        fs.writeFileSync(path.join(dir, f), r.stdout);
        return [...r.stdout.matchAll(/require\('\.\/([\w-]+\.js)'\)/g)].every((m) => fs.existsSync(path.join(dir, m[1])) || take(m[1]));
      };
      if (!take(TOOLS[0])) continue;
    }
    got.push({ commit, s: require(path.join(dir, TOOLS[0])) });
  }
  return got;
}
let leftOut = false;

const SCENES = {
  'a second client starts beside the first, a third waits, and whoever ends leaves its slots to the other': async (m) => {
    const e = scene(m);
    const a = await e.client('a');
    sharesAll(e, a);
    const b = await e.client('b', 3, NOW);
    sharesAll(e, a, b);
    await assert.rejects(e.client('c', 3, NOW), /2 test clients run, and no more may at once/);
    a.release();
    sharesAll(e, b);
    const c = await e.client('c', 3, NOW);
    sharesAll(e, b, c);
    c.release();
    sharesAll(e, b);
    b.release();
    assert.deepStrictEqual([e.locks(), e.tickets('whole')], [[], []]);
    (await e.whole()).release();
  },

  'one that waits for room comes in as soon as one of two ends': async (m) => {
    const e = scene(m);
    const [a, b] = [await e.client('a'), await e.client('b')];
    const c = e.client('c', 3, { wait: 1 });
    await until('it waits', () => e.said.some((x) => /no more may at once/.test(x)));
    a.release();
    await until('it runs', () => new Set(e.locks().map((l) => l.whole)).size === 2);
    (await c).release();
    b.release();
  },

  'its memory must fit with 4 GB left over, less what the other may still take': async (m) => {
    const e = scene(m);
    e.free = 6.9;
    await assert.rejects(e.client('a', 3, NOW), /memory: 6\.9 GB would be free .* wants 7\.0 GB/);
    assert.deepStrictEqual(e.locks(), [], 'it holds nothing meanwhile');
    await assert.rejects(e.client('a', 24, NOW), /can never fit/);
    e.free = 9.9; // the other has just begun: its 3 GB are still to come
    e.other();
    await assert.rejects(e.client('b', 3, NOW), /memory: 9\.9 GB free, 3\.0 GB of it still to be taken/);
    e.free = 10;
    (await e.client('b', 3, NOW)).release();
    e.java(5002, 5001, 2); // its game holds 2 of them now
    e.free = 8;
    (await e.client('b', 3, NOW)).release();
    e.free = 7.9;
    await assert.rejects(e.client('b', 3, NOW), /memory/);
  },

  'a second one leaves 2 GB in place of 4 while nobody uses the computer, and Windows is asked only when that decides': async (m) => {
    const e = scene(m), away = m.s.UNUSED_MS;
    let count = 0;
    const idle = (ms) => (e.unused = () => { count++; if (ms === 'throws') throw new Error('no'); return ms; });
    e.other();
    e.java(5002, 5001, 3);
    idle(away);
    for (const [free, ok, asks] of [[7, true, 0], [6.9, true, 1], [5, true, 1], [4.9, false, 0]]) {
      [e.free, count] = [free, 0];
      if (ok) (await e.client('b', 3, NOW)).release();
      else await assert.rejects(e.client('b', 3, NOW), (x) => /memory/.test(x.message) && !/in use/.test(x.message));
      assert.strictEqual(count, asks, `asked with ${free} GB free`);
    }
    e.free = 6;
    assert.ok(e.status().some((l) => l.endsWith('may start now, with up to 4.0 GB')), e.status().join('\n'));
    idle(away - 1);
    await assert.rejects(e.client('b', 3, NOW), /wants 7\.0 GB \(4\.0 GB left over\): 4 GB stay free while the PC is in use/);
    assert.ok(e.status().some((l) => l.endsWith('may start now, with up to 2.0 GB')));
    e.free = 4;
    assert.ok(e.status().some((l) => l.endsWith('no memory to spare (4 GB stay free while the PC is in use)')), e.status().join('\n'));
    e.free = 6;
    for (const bad of [null, NaN, 'throws']) {
      idle(bad);
      await assert.rejects(e.client('b', 3, NOW), /4 GB stay free since Windows does not say/, String(bad));
    }
    idle(away);
    m.s.writeSettings(e.scratch, { tightPairs: false });
    await assert.rejects(e.client('b', 3, NOW), (x) => /memory/.test(x.message) && !/in use/.test(x.message));
    m.s.writeSettings(e.scratch, { tightPairs: true });
    // one that waits comes in as soon as they can have been away for long enough, not at the next full look
    idle(away - 60000);
    let inside = null;
    const b = e.client('b', 3, { wait: 60 }).then((t) => (inside = t));
    asked(b);
    await until('it waits', () => e.said.some((x) => /while the PC is in use/.test(x)));
    idle(away);
    e.shift = 61000;
    await until('it runs', () => inside);
    inside.release();
    // one that looks all the time, since the other may still grow, asks no more often than the answer can change
    const g = scene(m);
    g.other();
    g.free = 8.5;
    let looks = 0;
    g.unused = () => (looks++, 1000);
    const c = g.client('c', 3, { wait: 60 }).then((t) => (inside = t));
    asked(c);
    await until('it waits', () => g.said.some((x) => /while the PC is in use/.test(x)));
    await pause(300);
    assert.strictEqual(looks, 1);
    [inside, g.unused, g.shift] = [null, () => away, away];
    await until('it runs', () => inside);
    inside.release();
    // and alone one keeps 4, whoever is away
    const one = scene(m);
    one.unused = () => away;
    one.free = 6.9;
    await assert.rejects(one.client('a', 3, NOW), /wants 7\.0 GB/);
  },

  'Windows says how long nobody has touched the computer': async (m) => {
    const ms = m.s.unusedMs();
    if (process.platform === 'win32' && !process.env.CI) assert.ok(Number.isInteger(ms) && ms >= 0, String(ms));
    else assert.ok(ms === null || Number.isInteger(ms), String(ms));
  },

  'the younger of two ends when memory gets short, and nobody else does': async (m) => {
    const e = scene(m);
    const a = e.other(), b = await e.client('b', 3, NOW);
    const guard = (t) => m.s.memoryGuard(e.scratch, t.id, e.deps), [old, young] = [guard(a), guard(b)];
    const look = (free, seconds) => { e.free = free; e.shift += seconds * 1000; return [old(), young()]; };
    assert.deepStrictEqual(look(1.4, 0), ['', '']);
    assert.deepStrictEqual(look(1.4, 9), ['', '']);
    assert.deepStrictEqual(look(1.5, 0), ['', ''], 'enough again');
    assert.deepStrictEqual(look(1.4, 5), ['', ''], 'so it counts anew');
    const [none, why] = look(1.4, 10.5);
    assert.strictEqual(none, '');
    assert.match(why, /^only 1\.4 GB free for 10 s beside another test client/);
    e.end(5001);
    assert.deepStrictEqual(look(1, 20), ['', ''], 'alone it goes on');
    assert.deepStrictEqual(look(1, 20), ['', '']);
    b.release();
    // the command that holds the turn ends its own when the guard says so
    const was = { acquireAll: m.s.acquireAll, gameLook: m.s.gameLook, memoryGuard: m.s.memoryGuard }, log = console.log, said = [];
    Object.assign(m.s, { acquireAll: async () => ({ id: 'x', since: 'now', keep() {}, update() {}, release() {} }), gameLook: () => ({ bars: false }), memoryGuard: () => () => 'memory is short' });
    console.log = (x) => said.push(x);
    try {
      const code = await m.test.wholeCommand({ command: 'client', scratch: e.scratch, pack: path.join(home, 'a-pack'), mods: path.join(home, 'an-instance', 'minecraft', 'mods'), gb: 3, folder: home, minutes: 1, what: 'a look', run: [process.execPath, '-e', 'setTimeout(() => {}, 15000)'] });
      assert.strictEqual(code, 1);
    } finally {
      console.log = log;
      Object.assign(m.s, was);
    }
    assert.match(said.join('\n'), /CLIENT TURN LET GO after 0\.\d min: memory is short/);
  },

  'a whole turn stays alone, and clients that keep coming do not hold it up': async (m) => {
    const e = scene(m);
    const w = await e.whole();
    await assert.rejects(e.client('a', 3, NOW), /still running: [\w-]+: whole by pid/);
    w.release();
    const a = await e.client('a');
    await assert.rejects(e.whole(), /still running: [\w-]+: client by pid/);
    e.ticket('whole', 4100, Date.now() - 1000);
    await assert.rejects(e.client('b', 3, NOW), /1 whole turn\(s\) ahead/);
    e.end(4100);
    e.ticket('whole', 4101, Date.now() + 60000); // one that comes later
    const b = await e.client('b', 3, NOW);
    a.release();
    b.release();
  },

  'a run or build that came first goes first, and so does one that waited when a client ended': async (m) => {
    for (const kind of KINDS) {
      const e = scene(m);
      const a = await e.client('a');
      e.ticket(kind, 4001, Date.now() - 1000);
      await assert.rejects(e.client('b', 3, NOW), /1 waiting run\(s\) or build\(s\) go first/, kind);
      e.end(4001);
      const b = await e.client('b', 3, NOW);
      const c = e.client('c', 3, { wait: 1 });
      await until('it waits', () => e.tickets('whole').length === 1);
      await pause(5);
      e.ticket(kind, 4002, Date.now()); // later than c
      await pause(60);
      a.release();
      await until('it lets that one go first', () => e.said.some((x) => /1 waiting run\(s\) or build\(s\) go first \(pid 4002\)/.test(x)));
      sharesAll(e, b);
      e.end(4002);
      (await c).release();
      b.release();
    }
  },

  'no run, build or place starts beside a client, not even in a slot that stands free': async (m) => {
    const e = scene(m);
    const a = await e.client('a');
    for (const kind of KINDS) await assert.rejects(e.run(kind), /slot is taken \(.*client by pid/, kind);
    for (const n of ['pack-2', 'bare-2', 'build-2']) fs.rmSync(m.s.lockFile(e.scratch, n));
    for (const kind of KINDS) await assert.rejects(e.run(kind), /a test client goes first/, kind);
    a.release();
  },

  'the switch for builds lets them in, one slot short of all, and only them': async (m) => {
    const e = scene(m, { clientBuilds: true });
    const a = await e.client('a');
    const [one, two] = [await e.run('build'), await e.run('build')];
    await assert.rejects(e.run('build'), /every build slot is taken/);
    for (const kind of ['pack', 'bare']) await assert.rejects(e.run(kind), /slot is taken/, kind);
    one.release();
    assert.strictEqual(e.locks().length, 9, 'its slot goes back to the client, so no older copy finds it free');
    const b = await e.client('b', 3, NOW); // beside the build that still runs
    two.release();
    sharesAll(e, a, b);
    await assert.rejects(e.run('build', NOW, { reserveGb: 20 }), /memory/);
    e.free = 6.5; // 6 of them are still to come
    await assert.rejects(e.run('build'), /memory: .*6\.0 GB of it still to be taken/);
    e.free = 25;
    e.ticket('whole', 4100, Date.now() - 1000);
    await assert.rejects(e.run('build'), /a whole-computer turn goes first/);
    a.release();
    b.release();
  },

  'the switch for bare servers lets tests in, one slot short of all, and no build, pack run or held server': async (m) => {
    const e = scene(m, { clientServers: true });
    const a = await e.client('a');
    await assert.rejects(e.run('bare', NOW, { command: 'hold' }), /every bare slot is taken/);
    const [one, two] = [await e.run('bare'), await e.run('bare')];
    await assert.rejects(e.run('bare'), /every bare slot is taken/);
    for (const kind of ['pack', 'build']) await assert.rejects(e.run(kind), /slot is taken/, kind);
    one.release();
    assert.strictEqual(e.locks().length, 9, 'its slot goes back to the client, so no older copy finds it free');
    assert.ok(e.status().some((l) => /^a new test client may start now/.test(l)), 'the list says the same');
    const b = await e.client('b', 3, NOW); // beside the test that still runs
    two.release();
    sharesAll(e, a, b);
    e.ticket('whole', 4100, Date.now() - 1000);
    await assert.rejects(e.run('bare'), /a whole-computer turn goes first/);
    a.release();
    b.release();
    e.end(4100);
    (await e.run('bare')).release();
    assert.deepStrictEqual(e.locks(), []);
  },

  'a series of bare tests runs beside a client too, and its slot goes back': async (m) => {
    const e = scene(m, { clientServers: true });
    const a = await e.client('a');
    const r = await e.run('bare', NOW, { command: 'series', series: { minutes: 10 } });
    assert.strictEqual(e.of(a).length, 8);
    const b = await e.client('b', 3, NOW);
    b.release();
    r.release();
    sharesAll(e, a);
    a.release();
  },

  'two never play in one folder': async (m) => {
    const e = scene(m);
    const a = await e.client('a', 3, NOW, 'c:/one');
    await assert.rejects(e.client('b', 3, NOW, 'c:/one'), /plays in the same folder \(pid \d+\): c:\/one/);
    (await e.client('b', 3, NOW, 'c:/two')).release();
    a.release();
  },

  'a run that outlived its turn, or a server outside the slots, keeps a second client out; a server of the first one does not': async (m) => {
    const e = scene(m);
    const server = { cmd: 'java -Xmx1G @libraries/net/neoforged/neoforge/21.1.268/win_args.txt nogui' };
    e.other();
    e.java(5005, 5001, 1, server);
    (await e.client('b', 3, NOW)).release();
    e.java(6001, 1, 1, server);
    await assert.rejects(e.client('b', 3, NOW), /a NeoForge server outside the slots, pid 6001/);
    e.end(6001);
    e.start(4005);
    e.write('bare-3', { command: 'run', toolPid: 4005, reserveGb: 1 });
    await assert.rejects(e.client('b', 3, NOW), /still running: bare-3: run by pid 4005/);
  },

  'when a client is killed the other takes its slots, and nothing starts in between': async (m) => {
    const e = scene(m);
    const a = e.other();
    const b = await e.client('b', 3, NOW);
    sharesAll(e, a, b);
    b.keep();
    sharesAll(e, a, b);
    e.end(5001);
    for (const kind of KINDS) await assert.rejects(e.run(kind), /a test client goes first/, kind); // its look clears the dead one's locks
    await assert.rejects(e.whole(), /still running/);
    b.keep();
    sharesAll(e, b);
    b.release();
    const again = e.other();
    const c = await e.client('c', 3, NOW);
    e.end(5001);
    c.keep(); // before anyone has looked
    sharesAll(e, c);
    assert.deepStrictEqual(e.of(again), []);
    assert.deepStrictEqual([e.last().id, typeof e.last().between], [c.id, 'number'], 'whoever waited when it died goes first');
    c.release();
    assert.deepStrictEqual(e.locks(), []);
  },

  'one that lacks memory which nobody of ours holds steps aside, and comes back to its place': async (m) => {
    const e = scene(m);
    e.free = 5;
    const a = e.client('a', 3, { wait: 60 });
    await until('it waits', () => e.said.some((x) => /memory: 5\.0 GB would be free/.test(x)));
    assert.strictEqual(e.tickets('whole').length, 1);
    await assert.rejects(e.run('build', NOW, { ticketAt: Date.now() + 60000 }), /a test client goes first/);
    e.shift = m.s.SHORT_MS + 1000;
    await until('it steps aside', () => !e.tickets('whole').length);
    (await e.run('build')).release();
    await pause(100);
    assert.strictEqual(e.tickets('whole').length, 0);
    e.free = 20;
    const got = await a;
    got.release();
  },

  'the author\'s game stops a client as it stops a turn, and so does a stranger\'s client': async (m) => {
    const e = scene(m);
    const a = e.other();
    e.java(5002, 5001, 2); // the other one's own game is no stranger
    (await e.client('b', 3, NOW)).release();
    e.java(7001, 1, 2);
    await assert.rejects(e.client('b', 3, NOW), /a test client runs outside the slots \(pid 7001\)/);
    e.end(7001);
    e.java(7002, 1, 6, { name: 'javaw.exe' });
    await assert.rejects(e.client('b', 3, NOW), /the author's game is open \(pid 7002\)/);
    assert.ok(e.status()[0].startsWith('EVERYTHING STANDS STILL'));
    assert.strictEqual(e.of(a).length, 9);
  },

  'the switch puts one at a time back': async (m) => {
    for (const settings of [{ clients: 1 }, { packSlots: 1 }]) {
      const e = scene(m, settings);
      const a = await e.client('a');
      await assert.rejects(e.client('b', 3, NOW), /a test client runs, and no more may at once/);
      a.release();
    }
    const e = scene(m, { packSlots: 2 });
    m.s.writeSettings(e.scratch, { clients: 1 });
    const now = m.s.readSettings(e.scratch);
    assert.deepStrictEqual([now.clients, now.packSlots, now.clientBuilds, now.clientServers, now.tightPairs], [1, 2, false, false, true]);
    for (const clients of [0, 3, '2']) assert.throws(() => m.s.writeSettings(e.scratch, { clients }), /--clients is 1 or 2/);
  },

  'what a client\'s command starts works in its own slots, beside what the other may still take': async (m) => {
    const e = scene(m);
    const a = e.other();
    const b = await e.client('b', 3, NOW);
    const env = { [m.s.WHOLE_ENV]: b.id, [m.s.CLIENT_ENV]: '3' };
    for (const kind of KINDS) {
      const r = await e.run(kind, NOW, {}, env);
      assert.ok(e.of(b).includes(r.slot), kind);
      r.release();
    }
    e.free = 3.9; // 3 of them are the other's
    await assert.rejects(e.run('bare', NOW, {}, env), /memory/);
    e.free = 4;
    const left = await e.run('bare', NOW, {}, env);
    b.release(); // it outlives its turn, and keeps its slot
    assert.deepStrictEqual(e.locks().filter((l) => !l.whole).map((l) => [l.slot, l.client]), [[left.slot, undefined]]);
    assert.strictEqual(e.of(a).length, 8);
    left.release();
  },

  'the line names the neighbour by its process, and nobody else': async (m) => {
    const e = scene(m);
    e.other();
    const b = await e.client('b', 3, NOW);
    e.java(5002, 5001, 2);
    e.java(5003, 5002, 1);
    e.java(8001, process.pid, 2);
    e.java(7001, 1, 2);
    let looks = 0;
    const ask = (env) => m.s.neighbours(e.scratch, { env, alive: e.deps.alive, processes: () => (looks++, e.list.slice()) });
    const is = ask({ [m.s.WHOLE_ENV]: b.id, [m.s.CLIENT_ENV]: '3' });
    assert.deepStrictEqual([5002, 5003, 8001, 7001].map(is), [true, true, false, false], 'its game and what that started; not our own, no stranger');
    looks = 0;
    assert.deepStrictEqual([is(5002), is(5003), looks], [true, true, 0], 'a known one costs no look');
    assert.strictEqual(ask({ [m.s.WHOLE_ENV]: b.id })(5002), false, 'a whole turn has no neighbour');
    assert.strictEqual(ask({})(5002), false, 'nor has who takes no turn');
    const broken = m.s.neighbours(e.scratch, { env: { [m.s.WHOLE_ENV]: b.id, [m.s.CLIENT_ENV]: '3' }, alive: e.deps.alive, processes: () => { throw new Error('busy'); } });
    assert.throws(() => broken(5002), /busy/, 'a list that fails is no answer');
    const late = Object.assign(e.list.find((p) => p.pid === 5001), { born: Date.now() + 60000 });
    assert.strictEqual(ask({ [m.s.WHOLE_ENV]: b.id, [m.s.CLIENT_ENV]: '3' })(5002), false, 'it was killed, and its number belongs to a later program');
    delete late.born;
    e.end(5001);
    assert.strictEqual(is(5002), false, 'its turn is over');
    b.release();
  },

  'the slot list has words of its own for clients, and keeps the old ones': async (m) => {
    const e = scene(m);
    assert.ok(e.status().includes('a new test client may start now, with up to 21.0 GB'));
    const a = await e.client('a look (up to 10 min)');
    const utc = (iso) => `${iso.slice(11, 16)} UTC`;
    const ends = utc(e.locks()[0].ends);
    const row = `client by pid ${process.pid} since ${utc(a.since)} (a look (up to 10 min), 3.0 GB)`;
    let L = e.status();
    assert.match(L[0], /; build slots: 3; test clients at once: 2$/);
    assert.strictEqual(L[1], `  pack-1  ${row}`);
    assert.ok(!L.some((l) => /whole by pid/.test(l)));
    assert.deepStrictEqual(L.slice(-3), [
      'a new test client may start now, with up to 18.0 GB',
      `memory: 25.0 GB free of 31.0 GB; a new 6 GB pack run would wait: a test client runs (pid ${process.pid} until ${ends} at the latest). Start nothing beside it but a second test client`,
      `a new build would wait: a test client runs (pid ${process.pid} until ${ends} at the latest). Start nothing beside it but a second test client`]);
    const b = await e.client('b', 3, NOW);
    e.ticket('whole', 4100, Date.now() - 1000, { what: 'a timed run' });
    e.ticket('whole', 4101, Date.now(), { what: 'another look', client: { gb: 2.5, folder: 'x' } });
    L = e.status();
    assert.ok(L.includes('  waiting for the whole computer: pid 4100 (a timed run), gives up: not known (an older copy)'), L.join('\n'));
    assert.ok(L.includes('  waiting as a test client: pid 4101 (another look, 2.5 GB), gives up: not known (an older copy)'));
    assert.match(L[L.length - 1], /a new build would wait: 2 test clients run \(pid .* at the latest; pid .* at the latest\)\. Start nothing beside them/);
    b.release();
    a.release();
    e.end(4100);
    e.end(4101);
    const w = await e.whole();
    assert.match(e.status()[1], /^ {2}pack-1 {2}whole by pid \d+ since \d\d:\d\d UTC \(a timed run\)$/);
    w.release();
  },

  'older copies start nothing beside a client, whichever ends first or is killed': async (m) => {
    const old = oldCopies();
    leftOut = old.length < OLD.length;
    for (const { commit, s } of old) {
      const e = scene(m);
      const idle = async (when) => {
        for (const kind of KINDS) if (kind !== 'build' || s.BUILD_SLOTS) await assert.rejects(e.run(kind, NOW, { keepFreeGb: undefined }, {}, s), /slot/, `${commit}, ${kind}, ${when}`);
        if (s.acquireAll) await assert.rejects(s.acquireAll({ scratch: e.scratch, noWait: true }, { what: 'old' }, e.deps), /not free now/, `${commit}, a whole turn, ${when}`);
      };
      const a = e.other();
      await idle('one runs');
      const b = await e.client('b', 3, NOW);
      await idle('two run');
      sharesAll(e, a, b);
      e.end(5001);
      b.keep();
      await idle('one was killed');
      sharesAll(e, b);
      const c = await e.client('c', 3, NOW);
      b.release();
      await idle('the other is left');
      if (s.WHOLE_ENV && s.BUILD_SLOTS) { // a runner of that age, in this turn
        const r = await e.run('build', NOW, {}, { [s.WHOLE_ENV]: c.id }, s);
        assert.ok(e.of(c).includes(r.slot), commit);
        r.release();
      }
      c.release();
      assert.deepStrictEqual(e.locks(), [], commit);
      for (const kind of KINDS) if (kind !== 'build' || s.BUILD_SLOTS) (await e.run(kind, NOW, {}, {}, s)).release(); // control: nobody is there
    }
  },

  'the command line says what it needs, and refuses what can\'t have a neighbour': async (m) => {
    const { parseArgs, clientFolder } = m.test;
    const args = (...more) => ['client', '--what', 'x', '--minutes', '5', ...more];
    const o = parseArgs(args('--gb', '2.5', '--folder', home, '--', 'node', 'x.js', '--gb', '9'));
    assert.deepStrictEqual([o.gb, o.run, o.minutes], [2.5, ['node', 'x.js', '--gb', '9'], 5]);
    assert.throws(() => parseArgs(args('--folder', home, '--', 'x')), /--gb/);
    assert.throws(() => parseArgs(args('--gb', '3', '--folder', home)), /client needs -- <command>/);
    assert.throws(() => parseArgs(['whole', '--what', 'x', '--minutes', '5', '--gb', '3']), /for client only/);
    assert.throws(() => parseArgs(args('--gb', '3', '--', 'node', 'x.js')), /client needs --folder/);
    assert.throws(() => parseArgs(args('--gb', '3', '--folder', home, '--', 'node', 'x.js', '--press-accept')), /Wicket's own/);
    assert.strictEqual(parseArgs(['slots', '--clients', '1', '--client-builds', 'on']).clientBuilds, true);
    assert.deepStrictEqual(['on', 'off'].map((x) => parseArgs(['slots', '--client-servers', x]).clientServers), [true, false]);
    assert.throws(() => parseArgs(['slots', '--client-servers', 'yes']), /--client-servers is on or off/);
    assert.throws(() => parseArgs(['run', '--client-servers', 'on']), /for the slots command/);
    assert.strictEqual(parseArgs(['slots', '--tight-pairs', 'off']).tightPairs, false);
    assert.throws(() => parseArgs(['run', '--tight-pairs', 'on']), /for the slots command/);
    assert.throws(() => parseArgs(['run', '--clients', '1']), /for the slots command/);
    // one folder under two names
    const [one, two] = [path.join(home, 'one'), path.join(home, 'two')];
    if (!fs.existsSync(one)) {
      fs.mkdirSync(one);
      fs.symlinkSync(one, two, 'junction');
    }
    assert.strictEqual(clientFolder(['x', '--work', path.join(two, 'not', 'yet')]), clientFolder(['x'], path.join(one, 'not', 'yet')));
    assert.notStrictEqual(clientFolder(['x'], one), clientFolder(['x'], home));
    // a runner says for itself whether it lets a neighbour pass
    const runner = (name, text, line) => {
      const at = path.join(home, name, 'prototypes', 'look');
      fs.mkdirSync(at, { recursive: true });
      fs.mkdirSync(path.join(home, name, 'tools'), { recursive: true });
      fs.writeFileSync(path.join(at, 'run.js'), text);
      fs.writeFileSync(path.join(home, name, 'tools', 'headless-slots.js'), line);
      return ['node', path.join(at, 'run.js')];
    };
    assert.strictEqual(clientFolder(runner('new', 'neighbours();', 'function neighbours() {}')), 'the usual one of prototypes/look/run.js');
    for (const r of [runner('before', 'refuses', 'function neighbours() {}'), runner('oldline', 'neighbour(beside);', '')]) assert.throws(() => clientFolder(r), /merge main into that branch/);
  },

  'the lean line takes a client\'s command, and its ticket says so': async (m) => {
    const e = scene(m);
    e.ticket('whole', 4100, Date.now() - 1000);
    const job = m.line.add(e.scratch, ['node', path.join(__dirname, TOOLS[1]), 'client', '--what', 'a look', '--minutes', '5', '--gb', '3', '--folder', home, '--', 'node', 'x.js'], {}, { env: {} });
    assert.deepStrictEqual([job.kind, job.what, job.client.gb], ['whole', 'a look (up to 5 min)', 3]);
    m.line.pass(e.scratch, { running: new Map() }, { alive: e.deps.alive, start: () => assert.fail('it is not its turn yet') });
    e.list.find((p) => p.pid === process.pid).cmd = 'node C:/x/tools/line.js run'; // whose ticket it is
    for (const f of e.tickets('whole')) fs.utimesSync(path.join(e.scratch, 'slots', 'queue', f), new Date(Date.now() - 60000), new Date(Date.now() - 60000));
    const L = e.status();
    assert.ok(L.some((l) => /^ {2}waiting as a test client: pid \d+ \(a look \(up to 5 min\), 3\.0 GB\), gives up \d\d:\d\d UTC/.test(l)), L.join('\n'));
  },

  'a measurement does not take a client\'s turn for a whole one': async (m) => {
    assert.strictEqual(m.turn.inTurn({ [m.s.WHOLE_ENV]: 'x' }), true);
    assert.strictEqual(m.turn.inTurn({ [m.s.WHOLE_ENV]: 'x', [m.s.CLIENT_ENV]: '3' }), false);
  },
};

const S = TOOLS[0];
const FAULTS = {
  'a third client comes in': [S, 'if (turns.length >= clientsAtOnce(settings)) return', 'if (false) return'],
  'the switch is not looked at': [S, 'Math.min(settings.clients, settings.packSlots)', 'settings.packSlots'],
  'a single pack slot is thought enough for two': [S, 'Math.min(settings.clients, settings.packSlots)', 'settings.clients'],
  'two play in one folder': [S, 't.client.folder === client.folder', 'false'],
  'what the other client takes is not counted': [S, '...clientTurns(locks).filter((l) => l.whole !== but).map(', '...[].map('],
  'what the other client holds already is counted twice': [S, 'heldGb: treeGb(processes, [l.toolPid])', 'heldGb: 0'],
  'nothing is left over': [S, 'const needs = client ? client.gb + KEEP_FREE_GB : 0;', 'const needs = client ? client.gb : 0;'],
  'a pair leaves 2 GB while somebody uses the computer': [S, 'if (away >= UNUSED_MS) mem = tight;', 'if (true) mem = tight;'],
  'a pair leaves 4 GB always': [S, 'if (away >= UNUSED_MS) mem = tight;', 'if (false) mem = tight;'],
  'no answer from Windows counts as away': [S, 'return Number.isFinite(ms) ? ms : null;', 'return Number.isFinite(ms) ? ms : Infinity;'],
  'a question that fails counts as away': [S, '  } catch (e) {\n    return null;\n  }\n}\nconst inUse', '  } catch (e) {\n    return Infinity;\n  }\n}\nconst inUse'],
  'Windows is asked at every look': [S, 'now() < inUseUntil ? 0 : awayMs(deps)', 'awayMs(deps)'],
  'one that waits sees only at the next full look that they have gone': [S, '|| readSettings(scratch).tightPairs && freemem() >= client.gb + PAIR_KEEP_FREE_GB && now() >= inUseUntil;', ';'],
  'the switch for 2 GB is not looked at': [S, 'if (!mem.ok && mine.tightPairs)', 'if (!mem.ok)'],
  'the slot list says 2 GB whoever is there': [S, 'const keep = away >= UNUSED_MS ?', 'const keep = clients.length ?'],
  'the older client ends': [S, 'age(l) > age(me)', 'age(l) < age(me)'],
  'a client alone ends for memory': [S, 'turns.length < 2 || ', ''],
  'a moment without memory is enough': [S, 'now() - since >= PAIR_SHORT_MS', 'true'],
  'enough memory in between is forgotten': [S, '      since = null;\n      return \'\';', '      return \'\';'],
  'nobody asks the guard': [TOOLS[1], 'if (why) end({ why, code: 1, cut: true });', ''],
  'a turn lends its last slot': [S, 'if (idle.length > 1)', 'if (idle.length > 0)'],
  'one that ends frees its slots beside the other': [S, '!client || l.collecting || !leaveToClient(scratch, n, id, clock.alive)', 'true'],
  'nobody takes a killed one\'s slots': [S, 'if (!left().length) return;', 'return;'],
  'a client that ended is no end for those who wait': [S, 'return last.between || 0;', 'return 0;'],
  'a free slot is enough for a build beside a client': [S, 'l.whole && !l.collecting && !(besideClients && l.client)) ||', 'l.whole && !l.collecting && !l.client) ||'],
  'the switch for builds lets everybody in': [S, 'kind === \'build\' && settings.clientBuilds ||', 'settings.clientBuilds ||'],
  'the switch for builds does nothing': [S, 'kind === \'build\' && settings.clientBuilds ||', 'false ||'],
  'the switch for bare servers lets everybody in': [S, '|| kind === \'bare\' && settings.clientServers;', '|| settings.clientServers;'],
  'the switch for bare servers does nothing': [S, '|| kind === \'bare\' && settings.clientServers;', ';'],
  'a server held for a person starts beside a client': [S, 'want.command !== \'hold\' && besideAClient(', 'besideAClient('],
  'a bare test that runs keeps the second client out': [S, ' && !standsBeside(settings, l));\n  if (alone)', ');\n  if (alone)'],
  'the list forgets what may stand beside a client': [S, '!(clients.length && standsBeside(settings, l))', 'true'],
  'a build beside a client frees its slot for older copies': [S, 'else if (!got.shared || !leaveToClient(', 'else if (true || !leaveToClient('],
  'one without memory holds everybody up': [S, 'if (now() - lacksSince >= SHORT_MS) {', 'if (false) {'],
  'one that stepped aside never comes back': [S, 'if (aside && needs > most) return lacks();', 'if (aside) return lacks();'],
  'our own game counts as the neighbour\'s': [S, 'l.whole !== env[WHOLE_ENV] && (deps.alive', '(deps.alive'],
  'a later program with a killed one\'s number counts as the neighbour': [S, 'p.born > Date.parse(l.started)', 'false'],
  'any client is a neighbour': [S, 'return known.has(pid);', 'return true;'],
  'a whole turn has a neighbour': [S, 'if (!env[CLIENT_ENV]) return false;', ''],
  'a run that outlived its turn is not seen': [S, 'if (alone) return `still running: ${describeLock(alone)}`;', ''],
  'the other one\'s server keeps a client out': [S, ', ...tree(processes, clientTurns(locks).map((l) => l.toolPid)).map((p) => p.pid)]);', ']);'],
  'one that waits does not look whether there is room': [S, 'beside: mayJoin() })', 'beside: false })'],
  'its lock does not say "whole", so older copies pass it': [S, 'what, whole, ...(client ? { client } : {}), collecting', 'what, ...(client ? { client, turn: whole } : { whole }), collecting'],
  'the list calls it a whole turn': [S, 'command: client ? \'client\' : \'whole\'', 'command: \'whole\''],
  'a measurement starts in a client\'s turn': [TOOLS[2], ' && !env[CLIENT_ENV]', ''],
  'the lean line forgets that its job is a client': [TOOLS[3], '...(job.client ? { client: job.client } : {}), ...(job.pauses', '...(job.pauses'],
  'Wicket\'s own castle is let in': [TOOLS[1], 'if (run.includes(\'--press-accept\'))', 'if (false)'],
  'an older runner is let in': [TOOLS[1], 'if (script && fs.existsSync(script) && !(', 'if (false && !('],
  'a folder with two names is taken for two': [TOOLS[1], 'real = fs.realpathSync.native(real)', 'real = path.resolve(real)'],
};

// The tools, copied into a folder of their own with one thing changed.
function planted([file, from, to], n) {
  const dir = path.join(home, `fault-${n}`);
  fs.mkdirSync(dir);
  for (const f of TOOLS) {
    let text = fs.readFileSync(path.join(__dirname, f), 'utf8');
    if (f === file) {
      assert.strictEqual(text.split(from).length, 2, `stands there once: ${from}`);
      text = text.split(from).join(to);
    }
    text = text.replace(/require\('\.\/([\w-]+\.js)'\)/g, (all, x) => `require(${JSON.stringify(path.join(TOOLS.includes(x) ? dir : __dirname, x))})`);
    fs.writeFileSync(path.join(dir, f), text);
  }
  return load(dir);
}

const LIMIT_MS = 20000; // a fault may leave somebody waiting for ever
async function play(fn, m) {
  over = false;
  let clock;
  try {
    await Promise.race([fn(m), new Promise((ok, no) => (clock = setTimeout(() => no(new Error(`still waiting after ${LIMIT_MS / 1000} s`)), LIMIT_MS)))]);
  } finally {
    clearTimeout(clock);
    over = true;
    await pause(40);
  }
}

(async () => {
  let failed = 0;
  const good = []; // a scene that fails by itself would catch every fault
  for (const [name, fn] of Object.entries(SCENES)) {
    try {
      await play(fn, real);
      good.push([name, fn]);
      console.log(`ok - ${name}`);
    } catch (e) {
      failed++;
      console.error(`FAIL ${name}\n  ${e.stack}`);
    }
  }
  if (leftOut) console.log(`left out: older copies that this clone's history does not hold (it knows ${oldCopies().length} of ${OLD.length})`);
  const all = Object.entries(FAULTS);
  let caught = 0;
  for (const [n, [name, fault]] of all.entries()) {
    const m = planted(fault, n);
    let by = null;
    for (const [what, fn] of good) {
      by = await play(fn, m).then(() => null, () => what);
      if (by) break;
    }
    if (by) caught++;
    else failed++;
    console.log(by ? `caught - ${name}: ${by}` : `MISSED - ${name}`);
  }
  console.log(`${Object.keys(SCENES).length} scenes, ${caught} of ${all.length} planted faults caught`);
  process.exitCode = failed ? 1 : 0;
  process.on('exit', () => fs.rmSync(home, { recursive: true, force: true, maxRetries: 5, retryDelay: 200 })); // after the turns that a fault left held: letting go makes their folders again
})();
