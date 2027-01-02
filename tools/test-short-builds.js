// Tests for short builds between two whole turns ("a short build" in tools/headless-slots.js): one scene for each part of the
// rule, and one planted fault for each, which must make a scene fail. Made-up slots, processes and time; the machine's real
// line is never touched.
//   node tools/test-short-builds.js
'use strict';
const assert = require('assert');
const fs = require('fs');
const path = require('path');
const { spawnSync } = require('child_process');
const { tempDirTillExit } = require('./temp.js');

const TOOLS = ['headless-slots.js', 'line.js'];
const S = TOOLS[0];
const load = (dir) => ({ s: require(path.join(dir, TOOLS[0])), line: require(path.join(dir, TOOLS[1])), dir });
for (const k of Object.keys(process.env)) if (k.startsWith('FAETOUCHED_')) delete process.env[k];
process.setMaxListeners(0); // every turn lets go when its process ends, and here one process plays them all

const MIN = 60000;
const home = tempDirTillExit('short-builds-');
let over = false; // the scene has ended: whoever still waits stops
const pause = (ms) => new Promise((r) => setTimeout(r, ms));
async function until(what, fn) {
  for (const end = Date.now() + 3000; Date.now() < end; await pause(15)) if (fn()) return;
  throw new Error(`never happened: ${what}`);
}

// A scratch folder and a computer with made-up programs. Tickets of "Other ..." stand behind all others.
function scene({ s }) {
  const scratch = fs.mkdtempSync(path.join(home, 's-'));
  const slots = path.join(scratch, 'slots');
  fs.mkdirSync(path.join(slots, 'queue'), { recursive: true });
  fs.writeFileSync(path.join(scratch, '.faetouched-headless'), 'test\n');
  fs.writeFileSync(path.join(scratch, 'order.json'), JSON.stringify({ behind: ['Other'], until: null }));
  fs.writeFileSync(path.join(scratch, 'settings.json'), JSON.stringify({ order: 'order.json' }));
  const list = [{ pid: process.pid, ppid: 1, name: 'node.exe', cmd: 'node C:/x/tools/headless-test.js line.js', memGb: 0.1 }];
  const e = { scratch, list, shift: 0, got: [] };
  e.deps = { env: {}, processes: () => list.slice(), alive: (pid) => list.some((p) => p.pid === pid), freemem: () => 25, totalmem: () => 31, now: () => Date.now() + e.shift, log: (x) => handOver(x), pollMs: 50, quietMs: 0, manyRuns: true, stopped: () => over, commandLine: 'node headless-test.js whole' };
  // Whoever gets a slot counts as another program from then on: one that holds a slot already would wait behind nobody.
  let pid = 5000;
  const handOver = (said) => {
    const slot = (/^slot (\S+) taken/.exec(said) || [])[1];
    if (!slot) return;
    const lock = JSON.parse(fs.readFileSync(s.lockFile(scratch, slot), 'utf8'));
    list.push({ ...list[0], pid: ++pid });
    fs.writeFileSync(s.lockFile(scratch, slot), JSON.stringify({ ...lock, toolPid: pid }));
  };
  // Each one that waits is known by its name; e.got lists those that have begun, and e[name] is what it holds.
  const wait = (name, p) => p.then((h) => { e.got.push(name); e[name] = h.slot ? { release: () => fs.rmSync(h.lockFile) } : h; }, () => {});
  const tickets = () => fs.readdirSync(path.join(slots, 'queue')).length;
  const queued = async (start) => { const n = tickets(); start(); await until('it is in the queue', () => tickets() > n); };
  e.build = (name, short, what = `Other ${name}`) => queued(() => wait(name, s.acquireSlot({ scratch, wait: 600 }, { kind: 'build', command: 'build', reserveGb: 1, keepFreeGb: 0, what, short }, e.deps)));
  e.turn = (name, first) => queued(() => wait(name, s.acquireAll({ scratch, wait: 600 }, { what: name, first }, { ...e.deps, pollMs: 5 }))); // it looks far more often than a build, so one that doesn't hold back always wins
  e.held = async () => (e.now = await s.acquireAll({ scratch, noWait: true }, { what: 'a timed run' }, e.deps));
  e.status = () => s.status(scratch, e.deps).split('\n');
  return e;
}

const SCENES = {
  'once it has waited 15 minutes, a short build goes next when a whole turn ends, before one with --first and older builds, and so does a job of the line': async (m) => {
    const e = scene(m);
    await e.held();
    await e.build('ours', undefined, 'an older build of ours');
    await e.build('long', undefined);
    await e.build('short', 1);
    await e.turn('first', true);
    e.shift = 15 * MIN + 1000;
    await pause(100); // all have looked at the new time, and go by the files alone from here
    e.now.release();
    await until('the short build runs', () => e.got.length);
    await pause(150);
    assert.deepStrictEqual(e.got, ['short']);
    e.short.release();
    await until('the turn begins', () => e.got.length > 1);
    assert.deepStrictEqual(e.got, ['short', 'first']);

    // the lean line starts such a job, though an older build stands before it
    const l = scene(m), now = Date.now();
    const write = (f, x) => fs.writeFileSync(path.join(l.scratch, 'slots', f), JSON.stringify(x));
    write('whole-last.json', { id: 'x', ended: now });
    write(`queue/${m.s.ticketName('build', now - 20 * MIN, `${process.pid}-a`)}`, { toolPid: process.pid });
    const started = [];
    const job = (at, minutes) => m.line.add(l.scratch, ['node', 'x.js'], { kind: 'build', what: 'Other job', ...(minutes ? { minutes } : {}) }, { env: {}, now: () => at });
    job(now - 18 * MIN);
    const short = job(now - 16 * MIN, 2);
    assert.strictEqual(short.env[m.s.BUILD_MINUTES_ENV], '2');
    assert.throws(() => job(now, 4), /3 at most/);
    m.line.pass(l.scratch, { running: new Map() }, { alive: l.deps.alive, start: (scratch, j) => (started.push(j.id), { pid: 1, once() {} }) });
    assert.deepStrictEqual(started, [short.id]);
  },

  'the line ends it when its minutes are over, and its last line says that this is no verdict': async (m) => {
    const e = scene(m);
    const file = path.join(e.scratch, 'build.js');
    fs.writeFileSync(file, `
      const s = require(${JSON.stringify(path.join(m.dir, S))});
      const { spawnSync } = require('child_process');
      s.withBuildSlot('x', () => spawnSync(process.execPath, ['-e', 'setTimeout(() => {}, 15000)']), { scratch: ${JSON.stringify(e.scratch)}, processes: () => [{ pid: process.pid, name: 'node.exe', cmd: 'build.js' }], freemem: () => 20, totalmem: () => 31 });
      console.error('what the tool says after it');
    `);
    const from = Date.now();
    const r = spawnSync(process.execPath, [file], { encoding: 'utf8', env: { ...process.env, [m.s.BUILD_MINUTES_ENV]: '0.05' } });
    assert.ok(Date.now() - from < 14000, `it ran on for ${Date.now() - from} ms`);
    const said = r.stderr.trim().split('\n');
    assert.match(said[said.length - 2], /what the tool says after it/);
    assert.match(said[said.length - 1], /^ENDED BY THE LINE: the 0\.05 min .* are over\. That is no verdict/);
    assert.ok(!fs.existsSync(m.s.lockFile(e.scratch, 'build-1')));
  },

  'three go side by side between two turns, and the fourth waits for the end of the next one': async (m) => {
    const e = scene(m);
    await e.held();
    for (const n of ['a', 'b', 'c', 'd']) {
      await e.build(n, 3);
      await pause(3); // one after the other
    }
    await e.turn('second', true);
    await e.turn('third', true);
    e.shift = 16 * MIN;
    e.now.release();
    await until('three run', () => e.got.length === 3);
    e.a.release();
    await pause(150);
    assert.deepStrictEqual(e.got.slice().sort(), ['a', 'b', 'c']);
    e.b.release();
    e.c.release();
    await until('the next turn begins', () => e.got.length === 4);
    assert.strictEqual(e.got[3], 'second');
    e.second.release();
    await until('the fourth runs', () => e.got.length === 5);
    assert.strictEqual(e.got[4], 'd');
  },

  'the slot list says when it goes, and nothing of a build without minutes': async (m) => {
    const e = scene(m);
    await e.held();
    await e.build('long', undefined);
    await e.build('short', 2);
    const row = () => e.status().find((l) => l.startsWith('  waiting for a build slot: '));
    const pid = process.pid, gives = 'gives up \\d\\d:\\d\\d UTC, in \\d+ min';
    const like = (words) => new RegExp(`^  waiting for a build slot: pid ${pid} \\(Other long\\), ${gives}; pid ${pid} \\(Other short\\), a short build \\(2 min\\) that goes ${words}, ${gives}$`);
    assert.match(row(), like('next when a whole turn ends after \\d\\d:\\d\\d UTC'));
    e.shift = 16 * MIN;
    assert.match(row(), like('next when a whole turn ends'));
    fs.writeFileSync(path.join(e.scratch, 'slots', 'whole-last.json'), JSON.stringify({ id: 'x', ended: e.deps.now() }));
    assert.match(row(), like('next, before every whole turn'));
  },

  'while the author\'s game is open nothing starts, and it goes once that has closed': async (m) => {
    const e = scene(m);
    await e.held();
    await e.build('short', 1);
    e.list.push({ pid: 7002, ppid: 1, name: 'javaw.exe', memGb: 6, cmd: 'javaw net.minecraft.client.main.Main --assetIndex 17' });
    e.shift = 16 * MIN;
    await pause(60);
    e.now.release();
    await pause(200);
    assert.deepStrictEqual(e.got, []);
    e.list.pop();
    await until('it runs', () => e.got.length);
  },
};

const FAULTS = {
  'a turn with --first does not wait for it': [S, '(due.includes(t) || !want.first && goesBefore(', '(!want.first && goesBefore('],
  'its stated minutes are not kept': [S, '!deps.keep && Number(env[BUILD_MINUTES_ENV]) || 0;', '0;'],
  'nobody counts who has gone in this gap': [S, 'if (due) countShort(scratch);', ''],
  'the slot list does not know that it has waited long enough': [S, '${time < from ? ` after', '${true ? ` after'],
  'it starts beside the author\'s game': [S, 'const beside = Boolean(want.besideGame ||', 'const beside = Boolean(want.short || want.besideGame ||'],
};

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

async function play(fn, m) {
  over = false;
  try {
    await fn(m);
  } finally {
    over = true;
    await pause(60);
  }
}

(async () => {
  let failed = 0;
  const real = load(__dirname);
  for (const [name, fn] of Object.entries(SCENES)) {
    await play(fn, real).then(() => console.log(`ok - ${name}`), (e) => {
      failed++;
      console.error(`FAIL ${name}\n  ${e.stack}`);
    });
  }
  const scenes = Object.entries(SCENES);
  let caught = 0;
  for (const [n, [name, fault]] of Object.entries(FAULTS).entries()) { // each belongs to the scene of its number
    const bites = await play(scenes[n][1], planted(fault, n)).then(() => false, () => true);
    if (bites) caught++;
    console.log(`${bites ? 'caught' : 'MISSED'} - ${name}`);
  }
  console.log(`${scenes.length} scenes, ${caught} of ${Object.keys(FAULTS).length} planted faults caught`);
  process.exitCode = failed || caught < Object.keys(FAULTS).length ? 1 : 0;
  process.on('exit', () => fs.rmSync(home, { recursive: true, force: true, maxRetries: 5, retryDelay: 200 }));
})();
