// Tests for a wait that runs out (tools/headless-slots.js, headless-test.js): it says so in its last line, ends with a
// code of its own, and `slots` shows beforehand when it will. Each has a control. No server is started and the
// machine's real slots are never looked at; the last test starts the real commands on made-up slots (about a minute).
//   node tools/test-headless-gave-up.js
'use strict';
const assert = require('assert');
const fs = require('fs');
const { tempDir, tempOutside } = require('./temp.js');
const path = require('path');
const { spawn } = require('child_process');
const s = require('./headless-slots.js');
const game = require('./game-pause.js');

for (const k of [s.WHOLE_ENV, s.SERIES_ENV, s.BUILD_ENV, game.BESIDE_ENV]) delete process.env[k]; // these tests may run inside one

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
const newScratch = (make = tempDir) => {
  const scratch = make('gave-up-test-');
  roots.push(scratch);
  fs.mkdirSync(path.join(scratch, 'slots', 'queue'), { recursive: true });
  fs.writeFileSync(path.join(scratch, '.faetouched-headless'), 'test\n');
  return scratch;
};
const put = (file, body) => {
  fs.writeFileSync(file, JSON.stringify(body));
  fs.utimesSync(file, new Date(Date.now() - 60000), new Date(Date.now() - 60000)); // judged by the process list
};
const node = (pid) => ({ pid, ppid: 1, name: 'node.exe', cmd: 'node C:/x/tools/headless-test.js run', cpu: 1 });
const START = Date.parse('2026-12-24T20:00:00Z');
const POLL = 60000; // a minute a step: with the real 5 s this file takes six minutes

// Every slot is held by pid 4001. The clock is made up: a sleep moves it, and steps[n] runs before the nth.
function machine() {
  const scratch = newScratch();
  const m = { scratch, t: START, sleeps: 0, steps: {}, list: [node(process.pid), node(4001)] };
  const sleep = async (ms) => {
    m.sleeps++;
    if (m.steps[m.sleeps]) m.steps[m.sleeps]();
    m.t += ms;
  };
  m.deps = { processes: () => m.list.slice(), alive: (pid) => m.list.some((p) => p.pid === pid), freemem: () => 25, totalmem: () => 31, log: () => {}, now: () => m.t, sleep, pollMs: POLL, env: {}, quietMs: 0, manyRuns: true, commandLine: 'node headless-test.js whole' };
  for (const slot of s.ALL_SLOTS) put(s.lockFile(scratch, slot), { slot, command: 'run', toolPid: 4001, reserveGb: 0, started: new Date(START).toISOString() });
  m.queue = path.join(scratch, 'slots', 'queue');
  m.ticket = (kind, pid, at, more = {}) => {
    put(path.join(m.queue, `${kind}-${String(at).padStart(15, '0')}-${pid}-aaaaaa.json`), { toolPid: pid, needGb: 1, slots: 3, ...more });
    if (!m.list.some((p) => p.pid === pid)) m.list.push(node(pid));
  };
  m.mine = () => fs.readdirSync(m.queue).map((f) => JSON.parse(fs.readFileSync(path.join(m.queue, f), 'utf8'))).find((x) => x.toolPid === process.pid);
  return m;
}
const slot = (kind, more = {}) => (m, opts) => s.acquireSlot({ scratch: m.scratch, ...opts }, { kind, command: 'run', heapGb: 1, what: 'x', ...more }, m.deps);
const KINDS = {
  run: [slot('pack'), 240],
  bare: [slot('bare'), 240],
  build: [slot('build', { reserveGb: 1 }), 240],
  place: [slot('pack', { command: 'hold', place: { minutes: 5 }, reserveGb: 1 }), 240],
  series: [slot('bare', { command: 'series', series: { minutes: 5 } }), 900],
  whole: [(m, opts) => s.acquireAll({ scratch: m.scratch, ...opts }, { what: 'x' }, m.deps), 900],
};
const failure = (promise) => promise.then(() => assert.fail('it got its slot'), (e) => e);
const last = (e) => e.message.split('\n').pop();

(async () => {
  for (const [name, [take, minutes]] of Object.entries(KINDS)) {
    await test(`${name}: gives up after ${minutes} min unless told otherwise, with a last line and a code of its own`, async () => {
      const m = machine();
      const e = await failure(take(m, {}));
      assert.strictEqual(last(e), `GAVE UP: never ran, waited ${minutes} min, 0 ahead`);
      assert.deepStrictEqual([e.exit, e.gaveUp, e.slotBusy], [75, true, true]);
      assert.ok(m.t - START >= minutes * 60000 && m.t - START < (minutes + 1) * 60000);
      assert.deepStrictEqual(fs.readdirSync(m.queue), []);
      assert.strictEqual(last(await failure(take(machine(), { wait: 7 }))), 'GAVE UP: never ran, waited 7 min, 0 ahead');
      const now = await failure(take(machine(), { noWait: true })); // control: refused at once, it never waited
      assert.deepStrictEqual([now.gaveUp, now.exit, /GAVE UP/.test(now.message)], [undefined, undefined, false]);
    });
  }

  await test('N ahead: the older ones it waits behind; not younger ones, dead ones or (for a run) other kinds', async () => {
    const line = (m) => {
      m.ticket('whole', 5001, START - 4000);
      m.ticket('bare', 5002, START - 3000);
      m.ticket('build', 5003, START - 2000);
      m.ticket('whole', 5004, START + 60000);
      m.ticket('bare', 5005, START + 60000);
      m.ticket('bare', 5006, START - 1000);
      m.list = m.list.filter((p) => p.pid !== 5006); // gone
      return m;
    };
    assert.match(last(await failure(KINDS.bare[0](line(machine()), { wait: 5 }))), /, 2 ahead$/);
    assert.match(last(await failure(KINDS.whole[0](line(machine()), { wait: 5 }))), /, 3 ahead$/);
  });

  await test('one that ran in part says "not finished"', async () => {
    const e = await failure(slot('build', { began: true })(machine(), { wait: 5 }));
    assert.strictEqual(last(e), 'GAVE UP: not finished, waited 5 min, 0 ahead');
  });

  await test('inside a series a run that finds no slot in time gives up the same way', async () => {
    const m = machine();
    put(s.lockFile(m.scratch, 'bare'), { slot: 'bare', command: 'series', series: 'a', toolPid: 4001, borrower: process.pid, reserveGb: 1, started: new Date(START).toISOString() });
    m.deps.env = { [s.SERIES_ENV]: 'a' };
    const e = await failure(KINDS.bare[0](m, { wait: 5 }));
    assert.strictEqual(last(e), 'GAVE UP: never ran, waited 5 min, 0 ahead');
    assert.strictEqual(e.exit, 75);
  });

  await test('slots shows when each waiting one gives up; an older copy\'s ticket says that it is not known', async () => {
    for (const [name, at] of [['bare', '00:00 UTC, in 240 min'], ['whole', '11:00 UTC, in 900 min'], ['series', '11:00 UTC, in 900 min']]) {
      const m = machine();
      let shown = null;
      m.ticket('build', 5001, START - 1000, { what: 'from before' });
      m.steps[1] = () => { shown = s.status(m.scratch, m.deps); };
      await failure(KINDS[name][0](m, {}));
      assert.ok(shown.includes(`pid ${process.pid} (x), gives up ${at}`), `${name}: ${shown}`);
      assert.match(shown, /pid 5001 \(from before\), gives up: not known \(an older copy\)/);
      assert.doesNotMatch(shown, /stand still too/);
    }
  });

  await test('while everything stands still for the game the time to give up moves with it, and slots says so', async () => {
    for (const [name, minutes] of [['bare', 60], ['whole', 60]]) {
      for (const played of [0, 30]) { // 0: the control, no game
        const m = machine();
        const seen = {};
        const client = { pid: 6001, ppid: 1, name: 'javaw.exe', cmd: 'javaw net.minecraft.client.main.Main --assetIndex 17', cpu: 1 };
        if (played) m.list.push(client);
        const per = Math.round(60000 / POLL);
        m.steps[per] = () => { seen.during = s.status(m.scratch, m.deps); };
        m.steps[per * 30 + 1] = () => { m.list = m.list.filter((p) => p !== client); };
        m.steps[per * 45] = () => { seen.after = m.mine().givesUp; };
        const e = await failure(KINDS[name][0](m, { wait: minutes }));
        assert.strictEqual(/the waits below stand still too: each gives up later/.test(seen.during), played > 0, name);
        const shift = (Date.parse(seen.after) - START) / 60000 - minutes;
        // The end of the game is seen at the next look, which may be five minutes later.
        assert.ok(played ? shift >= played && shift <= played + 6 : shift === 0, `${name}, ${played} min played: moved by ${shift}`);
        assert.ok(Math.abs(m.t - Date.parse(seen.after)) <= 60000, `${name}: it gives up when its ticket says`);
        assert.match(last(e), /waited 60 min/);
        assert.ok(!fs.readdirSync(m.queue).some((f) => f.endsWith('.new')));
      }
    }
  });

  await test('the commands themselves: the last line is GAVE UP and the exit code 75; with --no-wait it is 2', async () => {
    const scratch = newScratch(tempOutside);
    // Stands in for another run of the tool: judged by its command line.
    const holder = path.join(scratch, 'headless-test.js');
    fs.writeFileSync(holder, 'setInterval(() => {}, 1000);\n');
    const other = spawn(process.execPath, [holder, 'run'], { stdio: 'ignore' });
    try {
      for (const name of s.ALL_SLOTS) put(s.lockFile(scratch, name), { slot: name, command: 'run', toolPid: other.pid, reserveGb: 0, started: new Date().toISOString() });
      const start = (args) => new Promise((resolve) => {
        const c = spawn(process.execPath, [path.join(__dirname, 'headless-test.js'), ...args, '--scratch', scratch, '--what', 'x', '--minutes', '1', ...(args[0] === 'place' ? ['--memory', '1'] : ['--', process.execPath, '-e', 'console.log(1234567)'])]);
        let text = '';
        for (const o of [c.stdout, c.stderr]) o.on('data', (d) => (text += d));
        c.on('close', (code) => resolve({ code, text, last: text.trim().split(/\r?\n/).pop() }));
      });
      const all = await Promise.all(['whole', 'series', 'place'].flatMap((c) => [start([c, '--wait', '0.01']), start([c, '--no-wait'])]));
      all.forEach((r, i) => {
        assert.doesNotMatch(r.text, /1234567/, 'its command never ran');
        if (i % 2) assert.deepStrictEqual([r.code, /GAVE UP/.test(r.text)], [2, false], r.text);
        else {
          assert.strictEqual(r.code, 75, r.text);
          assert.match(r.last, /^GAVE UP: never ran, waited \d+ min, \d+ ahead$/, r.text);
        }
      });
    } finally {
      other.kill();
    }
  });

  for (const r of roots) fs.rmSync(r, { recursive: true, force: true, maxRetries: 5 });
  console.log(`${passed} tests passed${process.exitCode ? ', some failed' : ''}`);
})();
