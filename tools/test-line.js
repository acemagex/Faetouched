// Tests for the lean line (tools/line.js, line-wait.sh): the order, the one place that counts once, the runner's death,
// the exit codes. Made-up slots in a scratch folder of their own; no server, and the machine's real line is never touched.
//   node tools/test-line.js
'use strict';
const assert = require('assert');
const fs = require('fs');
const { tempDir, tempRoot } = require('./temp.js');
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
  const scratch = tempDir('line-test-');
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
    assert.deepStrictEqual([list[0].line, list[0].needGb, list[0].slots, list[0].what, list[0].client], [a, 4.5, 3, 'x', false]);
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

  // The world's runner looks once per nap of `longer`; before (once): what happens just before that look.
  const asks = (w, by = 'me', before = () => {}) => {
    let first = true;
    return { now: () => w.at, env: { CLAUDE_CODE_HOST_SESSION_ID: by }, wake: () => 1, nap: () => {
      if (first) before();
      first = false;
      w.pass();
    } };
  };
  const block = (w) => fs.writeFileSync(path.join(w.scratch, 'slots', 'queue', `build-${String(START).padStart(15, '0')}-77-abc.json`), JSON.stringify({ toolPid: 77, slots: 3 }));

  await test('longer moves only when a job gives up: its place, its ticket and all else stay', async () => {
    const w = world();
    block(w);
    const [a, b] = [w.add({ wait: 10 }), w.add({ wait: 10 })];
    w.pass();
    const [before, tickets] = [w.job(a), queue(w.scratch)];
    const r = await line.longer(w.scratch, a, { minutes: 30 }, asks(w));
    assert.ok(r.taken, r.said);
    assert.deepStrictEqual(w.job(a), { ...before, givesUp: before.givesUp + 30 * 60000 });
    assert.deepStrictEqual(queue(w.scratch), tickets, 'the same tickets, in the same order');
    const ticket = JSON.parse(fs.readFileSync(path.join(w.scratch, 'slots', 'queue', tickets.find((f) => f.includes(a))), 'utf8'));
    assert.strictEqual(Date.parse(ticket.givesUp), before.givesUp + 30 * 60000, 'others see it');
    fs.writeFileSync(line.file(w.scratch, a, 'longer'), JSON.stringify({ givesUp: START }));
    w.pass(0);
    assert.strictEqual(w.job(a).givesUp, before.givesUp + 30 * 60000, 'an old request never shortens it');
    w.pass(11 * 60000);
    assert.strictEqual(w.job(b).end.exit, s.GAVE_UP, 'the control: one that nobody lengthened gives up');
    assert.strictEqual(w.job(a).end, null);
    w.pass(30 * 60000);
    assert.strictEqual(w.job(a).end.exit, s.GAVE_UP);
  });

  await test('asked in the last moment, it is taken up before the job gives up, by a runner started later too', async () => {
    const w = world();
    block(w);
    const a = w.add({ wait: 10 });
    w.pass();
    const r = await line.longer(w.scratch, a, { minutes: 5 }, asks(w, 'me', () => {
      w.at = w.job(a).givesUp;
      w.state = { running: new Map() };
    }));
    assert.ok(r.taken, r.said);
    assert.strictEqual(w.job(a).end, null);
  });

  await test('a job that starts, ends or is cancelled in that moment stays as it was, starts once, and the command says so', async () => {
    const w = world();
    const no = (id, why, deps = asks(w)) => assert.rejects(line.longer(w.scratch, id, { minutes: 5 }, deps), why);
    const a = w.add();
    const b = w.add();
    // The runner has read the jobs already when the request comes: it starts a, and never looks at the request.
    const { start } = w.deps;
    w.deps.start = (scratch, job, ticket) => {
      fs.writeFileSync(line.file(scratch, job.id, 'longer'), JSON.stringify({ givesUp: job.givesUp + 60000 }));
      return start(scratch, job, ticket);
    };
    const { givesUp } = w.job(a);
    w.pass();
    w.deps.start = start;
    await no(a, /has started/);
    w.pass();
    assert.strictEqual(w.job(a).givesUp, givesUp);
    assert.deepStrictEqual(w.started.map((c) => c.id), [a], 'never twice');
    // It starts between the request and the look.
    await no(b, /has started/, asks(w, 'me', () => {
      const f = line.file(w.scratch, b, 'longer');
      const request = fs.readFileSync(f);
      fs.rmSync(f);
      w.claim(a);
      w.pass();
      fs.writeFileSync(f, request);
    }));
    assert.ok(!fs.existsSync(line.file(w.scratch, b, 'longer')), 'no request is left behind');
    w.started[0].emit('exit', 0, null);
    await no(a, /has ended/);
    const c = w.add();
    line.cancel(w.scratch, c);
    await no(c, /was cancelled/);
    await no('build-none', /no job/);
    assert.strictEqual(w.started.length, 2);
  });

  await test('another session\'s job is refused without --anyone, and so is a time that is no longer one', async () => {
    const w = world();
    block(w);
    w.at += 1000;
    const { id, givesUp } = line.add(w.scratch, ['node', 'x.js'], { kind: 'build', wait: 10 }, { now: () => w.at, env: { CLAUDE_CODE_HOST_SESSION_ID: 'local_a', CLAUDE_CODE_MESSAGING_TOKEN: 'a secret' } });
    assert.ok(!fs.readFileSync(line.file(w.scratch, id, 'json'), 'utf8').includes('a secret'));
    const ask = (given, by) => line.longer(w.scratch, id, given, asks(w, by));
    await assert.rejects(ask({ minutes: 5 }, 'local_b'), /another session, local_a/);
    await assert.rejects(ask({ minutes: 5 }, undefined), /another session/, 'a prompt without a session is another too');
    assert.strictEqual(w.job(id).givesUp, givesUp);
    assert.ok((await ask({ minutes: 5 }, 'local_a')).taken);
    assert.ok((await ask({ minutes: 5, anyone: true }, 'local_b')).taken);
    assert.strictEqual(w.job(id).givesUp, givesUp + 10 * 60000);
    const old = w.add({ wait: 10 }); // from before the owner was written down
    assert.ok((await line.longer(w.scratch, old, { minutes: 5 }, asks(w, 'local_b'))).taken);
    for (const given of [{}, { until: '25:00' }, { until: '8' }, { minutes: 0 }, { minutes: NaN }, { minutes: 5, until: '08:00' }]) await assert.rejects(ask(given, 'local_a'), /--until|--minutes/);
    const sooner = new Date(w.at + 2 * 60000);
    await assert.rejects(ask({ until: s.clockOf(sooner) }, 'local_a'), /waits until .* already/);
    const until = new Date(w.at + 90 * 60000);
    assert.ok((await ask({ until: s.clockOf(until) }, 'local_a')).taken);
    assert.strictEqual(w.job(id).givesUp, until.setSeconds(0, 0));
  });

  await test('a time of day is the next one, tomorrow\'s if it has passed', () => {
    const now = new Date(2026, 11, 24, 23, 10, 30).getTime();
    assert.strictEqual(line.nextTime('x', '23:11', now), new Date(2026, 11, 24, 23, 11).getTime());
    assert.strictEqual(line.nextTime('x', '08:30', now), new Date(2026, 11, 25, 8, 30).getTime());
    assert.strictEqual(line.nextTime('x', '23:10', now), new Date(2026, 11, 25, 23, 10).getTime());
  });

  await test('an older runner is not taken at its word: the command says NOT YET, and the next runner takes it up', async () => {
    const w = world();
    block(w);
    const a = w.add({ wait: 10 });
    const { givesUp } = w.job(a);
    fs.writeFileSync(line.file(w.scratch, 'runner', 'json'), JSON.stringify({ pid: 5, version: line.VERSION - 1, seen: Date.now() }));
    const r = await line.longer(w.scratch, a, { minutes: 5 }, { ...asks(w), wake: () => 5 });
    assert.deepStrictEqual([r.taken, /NOT YET/.test(r.said)], [false, true]);
    assert.strictEqual(w.job(a).givesUp, givesUp);
    w.pass();
    assert.strictEqual(w.job(a).givesUp, givesUp + 5 * 60000);
  });

  await test('--not-after ends the wait in the line, a game or longer does not move it, and the command is told', async () => {
    const w = world();
    block(w);
    const at = new Date(w.at + 20 * 60000);
    const a = w.add({ wait: 60, notAfter: s.clockOf(at) });
    const limit = at.setSeconds(0, 0);
    assert.deepStrictEqual([w.job(a).givesUp, w.job(a).env[s.NOT_AFTER_ENV]], [limit, String(limit)]);
    await assert.rejects(line.longer(w.scratch, a, { minutes: 5 }, asks(w)), /may not start after/);
    const short = w.add({ wait: 5, notAfter: s.clockOf(at) });
    assert.ok(w.job(short).givesUp < limit);
    w.pass();
    fs.writeFileSync(path.join(w.scratch, 'slots', 'game.json'), JSON.stringify({ pid: 4242, since: w.at, checked: w.at, name: 'x' }));
    assert.ok(game.standing(w.scratch, { ...w.deps, claim: false }), 'the stand-in game is seen');
    w.pass(10 * 60000);
    assert.strictEqual(w.job(a).givesUp, limit);
    w.pass(11 * 60000);
    assert.strictEqual(w.job(a).end.exit, s.GAVE_UP);
    const older = newScratch();
    fs.writeFileSync(path.join(older, 'headless-slots.js'), `// ${s.LINE_ENV}`);
    assert.strictEqual(line.wants(['node', path.join(older, 'suite.js')]).kind, 'build');
    assert.throws(() => line.wants(['node', path.join(older, 'suite.js')], { notAfter: '08:00' }), /does not know --not-after/);
  });

  await test('--not-after holds for the command\'s own wait too, for a slot and for the whole computer, and only for its first', async () => {
    for (const kind of ['build', 'whole']) {
      const scratch = newScratch();
      let t = START;
      for (const slot of s.ALL_SLOTS) fs.writeFileSync(s.lockFile(scratch, slot), JSON.stringify({ slot, command: 'run', toolPid: 4001, reserveGb: 0, started: new Date(START).toISOString() }));
      const procs = [process.pid, 4001].map((pid) => ({ pid, ppid: 1, name: 'node.exe', cmd: 'node C:/x/tools/headless-test.js run', cpu: 1 }));
      const ends = [];
      const ask = async (notAfter) => {
        const env = { [s.LINE_ENV]: JSON.stringify({ kind, at: START, ticket: path.join(scratch, 'none'), claim: path.join(scratch, 'slots', 'claim') }), ...(notAfter ? { [s.NOT_AFTER_ENV]: String(notAfter) } : {}) };
        const deps = { env, processes: () => procs, alive: (pid) => procs.some((p) => p.pid === pid), freemem: () => 25, totalmem: () => 31, log: () => {}, now: () => t, pollMs: 60000, quietMs: 0, manyRuns: true, commandLine: 'node tools/headless-test.js whole', sleep: async (ms) => {
          const q = path.join(scratch, 'slots', 'queue');
          ends.push(...fs.readdirSync(q).map((f) => JSON.parse(fs.readFileSync(path.join(q, f), 'utf8')).givesUp));
          t += ms;
        } };
        const from = t;
        const e = await (kind === 'whole' ? s.acquireAll({ scratch, wait: 60 }, { what: 'x' }, deps) : s.acquireSlot({ scratch, wait: 60 }, { kind, command: 'build', reserveGb: 1 }, deps)).then(() => null, (x) => x);
        assert.ok(e && e.gaveUp, String(e));
        return [(t - from) / 60000, e.message];
      };
      const [minutes, said] = await ask(START + 20 * 60000);
      assert.strictEqual(minutes, 20, kind);
      assert.match(said, /may not start after \d\d:\d\d \(--not-after\)\nGAVE UP: never ran, waited 20 min/);
      assert.strictEqual(ends[0], new Date(START + 20 * 60000).toISOString(), 'its ticket says so');
      assert.strictEqual((await ask(START + 20 * 60000))[0], 60, 'the place is used up: a later wait of the same job is an ordinary one');
      fs.rmSync(path.join(scratch, 'slots', 'claim'));
      assert.strictEqual((await ask(null))[0], 60, 'the control: without it, its own --wait counts');
    }
  });

  await test('what a command waits for, and what does not belong here', () => {
    const older = newScratch();
    fs.writeFileSync(path.join(older, 'headless-slots.js'), '// an older copy');
    const kind = (command, given) => line.wants(command.map((c) => (/^(headless-test|suite)\.js$/.test(c) ? path.join(__dirname, c) : c)), given);
    const whole = kind(['node', 'headless-test.js', 'whole', '--what', 'w', '--minutes', '5', '--', 'node', 'y.js']);
    assert.deepStrictEqual([whole.kind, whole.what], ['whole', 'w (up to 5 min)']);
    const series = kind(['node', 'headless-test.js', 'series', '--what', 'w', '--minutes', '5', '--', 'node', 'y.js']);
    assert.deepStrictEqual([series.client, kind(['node', 'headless-test.js', 'series', '--client', '--what', 'w', '--minutes', '5', '--', 'node', 'y.js']).client], [undefined, true]);
    assert.deepStrictEqual([series.kind, series.series, series.needGb], ['bare', true, 5.75]);
    assert.deepStrictEqual([kind(['node', 'headless-test.js', 'run']).kind, kind(['node', 'headless-test.js', 'run']).needGb], ['pack', 11.5]);
    assert.strictEqual(kind(['node', 'suite.js', 'check']).kind, 'build');
    for (const [command, given, why] of [[['node', 'z.js'], {}, /Say --kind/], [['node', 'headless-test.js', 'hold'], {}, /does not wait/], [['node', 'headless-test.js', 'run', '--no-wait'], {}, /no-wait/],
      [['node', 'headless-test.js', 'whole', '--first', '--what', 'w', '--minutes', '5'], {}, /--first/], [['node', 'suite.js'], { kind: 'pack' }, /waits for a build/], [['node', path.join(tempRoot(), 'suite.js')], {}, /before the lean line/], [['node', path.join(older, 'suite.js')], {}, /before the lean line/]]) assert.throws(() => kind(command, given), why);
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
    // One that waits behind a stand-in ticket is lengthened by the real runner, and the options are kept apart.
    const ahead = path.join(scratch, 'slots', 'queue', `build-${String(START).padStart(15, '0')}-${process.pid}-abc.json`);
    fs.writeFileSync(ahead, JSON.stringify({ toolPid: process.pid, slots: 3, needGb: 1 }));
    const waits = /^(build-\w+) is in the line/.exec(cli('add', '--kind', 'build', '--wait', '5', '--', 'node', script, '0').out)[1];
    const { givesUp } = line.jobs(scratch).find((j) => j.id === waits);
    const longer = cli('longer', waits, '--minutes', '7');
    assert.deepStrictEqual([longer.code, /keeps its place/.test(longer.out)], [0, true], longer.out);
    assert.strictEqual(line.jobs(scratch).find((j) => j.id === waits).givesUp, givesUp + 7 * 60000);
    assert.deepStrictEqual([cli('longer', ids[0], '--minutes', '7').code, cli('longer', waits).code, cli('cancel', waits, '--minutes', '7').code, cli('add', '--kind', 'build', '--anyone', '--', 'node', script, '0').code], [2, 2, 2, 2]);
    assert.strictEqual(cli('cancel', waits).code, 0);
    assert.strictEqual((await sh(waits)).code, 130);
    fs.rmSync(ahead);
    assert.strictEqual((await sh('build-none')).code, 2);
    assert.deepStrictEqual(queue(scratch), []);
    const { pid } = line.runnerAt(scratch);
    process.kill(pid);
    await until('the runner ends', () => !s.pidAlive(pid));
  });

  for (const r of roots) fs.rmSync(r, { recursive: true, force: true, maxRetries: 5, retryDelay: 200 });
  console.log(`line: ${passed} tests passed`);
})();
