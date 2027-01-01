// Tests for the order mark of the PC's line ("an order" in tools/headless-slots.js): tickets that stand behind all others.
// The same scenes then run on copies of the tools with a planted fault, and each fault must make one of them fail.
// Made-up slots, processes and names; the machine's real line is never touched.
//   node tools/test-line-order.js
'use strict';
const assert = require('assert');
const fs = require('fs');
const path = require('path');
const { EventEmitter } = require('events');
const { tempDirTillExit } = require('./temp.js');
const real = { s: require('./headless-slots.js'), line: require('./line.js') };

for (const k of [real.s.WHOLE_ENV, real.s.SERIES_ENV, real.s.BUILD_ENV, real.s.LINE_ENV, real.s.NOT_AFTER_ENV]) delete process.env[k];

const home = tempDirTillExit('line-order-');
const HOUR = 3600000;
const LATER = 1e12; // what a ticket behind all others has on its time
const THEIRS = 'Blue Teapot: a build';
const OURS = 'our own build';
let over = false; // the scene has ended: whoever still waits stops
const asked = (p) => (p.catch(() => {}), p); // a scene that failed leaves its waiters: stopped then, and no error of their own
const pause = (ms) => new Promise((r) => setTimeout(r, ms));
async function until(what, fn) {
  for (const end = Date.now() + 4000; Date.now() < end; await pause(15)) if (fn()) return;
  throw new Error(`never happened: ${what}`);
}

// A scratch folder with its settings and mark, and made-up processes.
function scene({ s, line }) {
  const scratch = fs.mkdtempSync(path.join(home, 's-'));
  const queue = path.join(scratch, 'slots', 'queue');
  fs.mkdirSync(queue, { recursive: true });
  fs.writeFileSync(path.join(scratch, '.faetouched-headless'), 'test\n');
  const orderFile = path.join(scratch, 'order.json');
  const list = [];
  const start = (pid) => list.some((p) => p.pid === pid) || list.push({ pid, ppid: 1, name: 'node.exe', cmd: 'node C:/x/tools/headless-test.js run' });
  const old = (f) => fs.utimesSync(f, new Date(Date.now() - 60000), new Date(Date.now() - 60000)); // so that the process list judges it
  start(process.pid);
  const e = {
    s, line, scratch, orderFile, start,
    deps: { env: {}, processes: () => list.slice(), alive: (pid) => list.some((p) => p.pid === pid), freemem: () => 25, totalmem: () => 31, log: () => {}, pollMs: 15, quietMs: 0, manyRuns: true, stopped: () => over, commandLine: 'node headless-test.js whole' },
    end: (pid) => list.splice(list.findIndex((p) => p.pid === pid), 1),
    mark: (m = {}) => fs.writeFileSync(orderFile, typeof m === 'string' ? m : JSON.stringify({ project: 'x', name: 'x', since: 1, until: null, names: ['garden'], behind: ['blue teapot', 'red kettle'], ...m })),
    queued: (kind) => fs.readdirSync(queue).filter((f) => f.startsWith(`${kind}-`) && f.endsWith('.json')).sort(),
    // another program's ticket, as every copy of the tool writes it
    ticket: (kind, pid, at, more = {}) => {
      start(pid);
      const f = path.join(queue, `${kind}-${String(at).padStart(15, '0')}-${pid}-aaaaaa.json`);
      fs.writeFileSync(f, JSON.stringify({ toolPid: pid, needGb: 1, id: `${pid}-x`, ...more }));
      old(f);
    },
    lock: (slot, pid) => {
      start(pid);
      const f = s.lockFile(scratch, slot);
      fs.writeFileSync(f, JSON.stringify({ slot, command: 'run', toolPid: pid, reserveGb: 1, ...(/^build-/.test(slot) ? { build: true } : {}), started: new Date().toISOString() }));
      old(f);
    },
    held: () => s.ALL_SLOTS.map((n) => s.lockFile(scratch, n)).filter((f) => fs.existsSync(f)).map((f) => JSON.parse(fs.readFileSync(f, 'utf8'))).filter((l) => l.whole).length,
    run: (kind, what, opts = {}, want = {}, deps = {}) => asked(s.acquireSlot({ scratch, ...opts }, { kind, command: 'run', reserveGb: 1, what, ...want }, { ...e.deps, ...deps })),
    whole: (what, opts = {}, want = {}) => asked(s.acquireAll({ scratch, ...opts }, { what, ...want }, e.deps)),
  };
  fs.writeFileSync(path.join(scratch, 'settings.json'), JSON.stringify({ order: orderFile }));
  return e;
}
const NOW = { noWait: true };
const AHEAD = /1 run\(s\) ahead in the queue/;
const TURN = /a whole-computer turn goes first/;
const WAITING = /1 waiting run\(s\) or build\(s\) go first/;

const SCENES = {
  'one that stands behind came first and waits for one that came later; without the mark it goes': async (m) => {
    for (const kind of ['pack', 'bare', 'build']) {
      const e = scene(m);
      e.ticket(kind, 4001, Date.now() + HOUR);
      (await e.run(kind, THEIRS, NOW)).release(); // control: no file yet
      e.mark();
      await assert.rejects(e.run(kind, THEIRS, NOW), AHEAD, kind);
      await assert.rejects(e.run(kind, 'RED KETTLE and more', NOW), AHEAD, 'in capitals or not');
      (await e.run(kind, `${OURS}, not blue teapot's`, NOW)).release(); // only the beginning counts
      assert.deepStrictEqual(e.queued(kind).length, 1, 'nothing of ours is left in the queue');
    }
  },

  'two that stand behind keep their order': async (m) => {
    const e = scene(m);
    e.mark();
    e.ticket('build', 4001, Date.now() + HOUR + LATER);
    (await e.run('build', THEIRS, NOW)).release();
    e.ticket('build', 4002, Date.now() - HOUR + LATER);
    await assert.rejects(e.run('build', THEIRS, NOW), AHEAD);
  },

  'a build that stands behind lets a whole turn go first that came later, and one that it waited out': async (m) => {
    const e = scene(m);
    fs.writeFileSync(path.join(e.scratch, 'slots', 'whole-last.json'), JSON.stringify({ id: 'x', ended: Date.now() + 2 * HOUR })); // all who wait did so when the last turn ended
    e.ticket('whole', 4100, Date.now() + HOUR);
    (await e.run('build', THEIRS, NOW)).release(); // control
    e.mark();
    await assert.rejects(e.run('build', THEIRS, NOW), TURN);
    (await e.run('build', OURS, NOW)).release();
  },

  'a whole turn that stands behind waits for a build and a turn that came later': async (m) => {
    const e = scene(m);
    e.ticket('build', 4001, Date.now() + HOUR);
    (await e.whole(THEIRS, NOW)).release(); // control
    e.mark();
    await assert.rejects(e.whole(THEIRS, NOW), WAITING);
    e.end(4001);
    e.ticket('whole', 4100, Date.now() + HOUR);
    await assert.rejects(e.whole(THEIRS, NOW), /1 whole turn\(s\) ahead/);
    (await e.whole(THEIRS, NOW, { first: true })).release(); // at the author's word, whoever asks
  },

  'a build that stands behind does not wait for a turn that does and came later': async (m) => {
    const e = scene(m);
    e.mark();
    e.ticket('whole', 4100, Date.now() + HOUR + LATER);
    (await e.run('build', THEIRS, NOW)).release();
  },

  'of two that stand behind, a build that waited when the last turn ended goes before the next turn': async (m) => {
    const e = scene(m);
    e.mark();
    e.ticket('whole', 4100, Date.now() - HOUR + LATER);
    await assert.rejects(e.run('build', THEIRS, NOW), TURN, 'control');
    fs.writeFileSync(path.join(e.scratch, 'slots', 'whole-last.json'), JSON.stringify({ id: 'x', ended: Date.now() + HOUR }));
    (await e.run('build', THEIRS, NOW)).release();
  },

  'a turn that stands behind and already collects gives all back for one of ours, and for no other': async (m) => {
    const e = scene(m);
    e.mark();
    e.lock('pack-1', 4005);
    const turn = e.whole(THEIRS, { wait: 1 });
    const most = e.s.ALL_SLOTS.length - 1;
    await until('it collects', () => e.held() === most);
    e.ticket('build', 4001, Date.now() - HOUR + LATER); // stands behind too
    await pause(150);
    assert.strictEqual(e.held(), most);
    e.ticket('build', 4002, Date.now());
    await until('it gives its slots back', () => e.held() === 0);
    (await e.run('build', OURS, NOW, { ticketAt: Date.now() - HOUR })).release();
    e.end(4002);
    e.end(4001);
    await until('it collects again', () => e.held() === most);
    e.end(4005);
    (await turn).release();
    assert.deepStrictEqual(e.queued('whole'), []);
  },

  'a mark set, cleared or run out while a build waits counts for it, and what runs is left alone': async (m) => {
    const e = scene(m);
    for (const n of e.s.BUILD_SLOTS) e.lock(n, 4005);
    const came = Date.now();
    const got = [];
    const theirs = asked(e.run('build', THEIRS, { wait: 1 }).then((h) => (got.push('theirs'), h)));
    await until('it waits', () => e.queued('build').length === 1);
    const at = () => e.s.ticketTime(e.queued('build')[0]);
    assert.ok(at() < came + HOUR);
    e.mark();
    await until('it moves behind', () => e.queued('build').length === 1 && at() > came + LATER - HOUR);
    fs.rmSync(e.orderFile);
    await until('it is back', () => e.queued('build').length === 1 && at() < came + HOUR);
    e.mark({ until: Date.now() + 1500 });
    await until('it moves behind again', () => e.queued('build').length === 1 && at() > came + LATER - HOUR);
    await until('the mark runs out', () => e.queued('build').length === 1 && at() < came + HOUR);
    e.mark();
    await until('behind once more', () => e.queued('build').length === 1 && at() > came + LATER - HOUR);
    const ours = asked(e.run('build', OURS, { wait: 1 }).then((h) => (got.push('ours'), h)));
    await until('both wait', () => e.queued('build').length === 2);
    fs.rmSync(e.s.lockFile(e.scratch, 'build-2'));
    const h = await ours;
    await pause(100);
    assert.deepStrictEqual(got, ['ours'], 'the one slot that came free is ours');
    h.release();
    (await theirs).release();
    assert.deepStrictEqual(e.queued('build'), []);
  },

  'the same for a whole turn that waits': async (m) => {
    const e = scene(m);
    e.lock('pack-1', 4005);
    const turn = e.whole(THEIRS, { wait: 1 });
    await until('it waits', () => e.queued('whole').length === 1);
    const came = e.s.ticketTime(e.queued('whole')[0]);
    e.mark();
    await until('it moves behind', () => (e.queued('whole')[0] || '').includes(String(came + LATER)));
    fs.rmSync(e.orderFile);
    await until('it is back', () => (e.queued('whole')[0] || '').includes(`-${String(came).padStart(15, '0')}-`));
    e.end(4005);
    (await turn).release();
  },

  'one that comes back to its place is put behind once': async (m) => {
    const e = scene(m);
    e.mark();
    const h = await e.run('build', THEIRS, NOW);
    assert.ok(Math.abs(h.ticketAt - Date.now()) < HOUR, `the time it came: ${h.ticketAt}`);
    h.release();
    for (const n of e.s.BUILD_SLOTS) e.lock(n, 4005);
    const back = e.run('build', THEIRS, { wait: 1 }, { ticketAt: h.ticketAt });
    await until('it waits', () => e.queued('build').length === 1);
    await pause(60); // some looks later
    assert.strictEqual(e.s.ticketTime(e.queued('build')[0]), h.ticketAt + LATER);
    e.end(4005);
    (await back).release();
  },

  'no mark, a broken one, one that has run out or says something else: the order of arrival': async (m) => {
    for (const mark of [null, '{ "behind": ["blue tea', '', 'null', '[]', { until: Date.now() - 1 }, { until: undefined }, { until: 'tomorrow' }, { behind: undefined }, { behind: 'blue teapot' }, { behind: [] }, { behind: ['', ' ', null, 7] }, { behind: ['garden'] }]) {
      const e = scene(m);
      if (mark !== null) e.mark(mark);
      e.ticket('build', 4001, Date.now() + HOUR);
      (await e.run('build', THEIRS, NOW)).release();
      e.end(4001);
      e.ticket('build', 4002, Date.now() - HOUR);
      await assert.rejects(e.run('build', THEIRS, NOW), AHEAD, 'an older one still goes first');
    }
    const e = scene(m);
    e.ticket('build', 4001, Date.now() + HOUR);
    for (const order of [undefined, 7, '', path.join(e.scratch, 'slots')]) { // the last is a folder
      fs.writeFileSync(path.join(e.scratch, 'settings.json'), JSON.stringify({ order }));
      (await e.run('build', THEIRS, NOW)).release();
    }
    e.mark();
    fs.writeFileSync(path.join(e.scratch, 'settings.json'), JSON.stringify({ order: 'order.json', packSlots: 2 }));
    await assert.rejects(e.run('build', THEIRS, NOW), AHEAD, 'a path beside the settings');
    e.s.writeSettings(e.scratch, { packSlots: 1 });
    assert.strictEqual(e.s.readSettings(e.scratch).order, 'order.json', 'slots --pack-slots keeps it');
  },

  'a ticket of an older copy keeps the place it has, whatever its label': async (m) => {
    const e = scene(m);
    e.mark();
    e.ticket('build', 4001, Date.now() - HOUR, { what: THEIRS });
    await assert.rejects(e.run('build', OURS, NOW), AHEAD);
    assert.match(e.s.status(e.scratch, e.deps), /waiting for a build slot: pid 4001 \(Blue Teapot: a build\), gives up: not known/);
  },

  'a job of the lean line stands behind, moves with the mark, and leaves nothing in the queue': async (m) => {
    const e = scene(m);
    const w = { at: Date.now() - HOUR, state: { running: new Map() }, started: [] };
    const deps = { now: () => w.at, alive: () => true, runs: () => true, start: (_, job, ticket) => {
      const child = Object.assign(new EventEmitter(), { pid: 900000 + w.started.length, id: job.id, ticket });
      w.started.push(child);
      return child;
    } };
    const add = (what) => e.line.add(e.scratch, ['node', 'x.js'], { kind: 'build', what }, { now: () => w.at, env: {} }).id;
    const pass = () => { w.at += 5000; e.line.pass(e.scratch, w.state, deps); return w.started.map((c) => c.id); };
    e.mark();
    e.ticket('build', 4001, Date.now() + HOUR);
    const [a, b] = [add(THEIRS), add('Red Kettle')];
    assert.deepStrictEqual(pass(), []);
    assert.ok(e.queued('build').filter((f) => /-l/.test(f)).every((f) => e.s.ticketTime(f) > LATER * 2.5), 'both behind');
    e.line.cancel(e.scratch, b);
    assert.deepStrictEqual(pass(), []);
    assert.strictEqual(e.queued('build').length, 2, 'the cancelled one has left the queue');
    fs.rmSync(e.orderFile);
    assert.deepStrictEqual(pass(), [a]);
    assert.strictEqual(e.queued('build').length, 2, 'moved, not doubled');
    w.started[0].emit('exit', 0);
    assert.strictEqual(e.queued('build').length, 1);
  },

  'what a job of the lean line starts stands where the job does, whatever it calls itself': async (m) => {
    const e = scene(m);
    e.ticket('build', 4001, Date.now() + HOUR);
    const ask = (n) => e.run('build', 'x.js in some folder', NOW, {}, { env: { [e.s.LINE_ENV]: JSON.stringify({ kind: 'build', what: THEIRS, at: Date.now() - HOUR + LATER, ticket: path.join(e.scratch, 'none'), claim: path.join(e.scratch, `claim-${n}`) }) } });
    const h = await ask(1);
    assert.ok(h.ticketAt < Date.now(), 'the time the job came');
    h.release();
    e.mark();
    await assert.rejects(ask(2), AHEAD);
    await assert.rejects(ask(2), AHEAD, 'its second slot too');
  },
};

// Each: the file, what stands there, what stands there instead.
const S = 'headless-slots.js';
const FAULTS = {
  'nobody is put behind': [S, '(behind ? FIRST_MS : 0)', '0'],
  'names are compared with their capitals': [S, "String(w || '').toLowerCase()", "String(w || '')"],
  'a name may stand anywhere in the label': [S, '.startsWith(n)', '.includes(n)'],
  'an empty name fits everyone': [S, "n.trim() !== ''", 'true'],
  'a mark never runs out': [S, 'mark.until > now', 'mark.until > 0'],
  'a mark without an end is none': [S, 'mark.until !== null && ', ''],
  'a mark that can\'t be read ends the wait': [S, 'readTwice(path.resolve(path.dirname(settings.file), settings.order))', "JSON.parse(fs.readFileSync(path.resolve(path.dirname(settings.file), settings.order), 'utf8'))"],
  'a ticket is put behind again at each look': [S, '(at >= BEHIND_FROM ? at - FIRST_MS : at)', 'at'],
  'a run tells its place instead of when it came': [S, 'ticketAt: arrival(ticketTime(ticket))', 'ticketAt: ticketTime(ticket)'],
  'a build that waits does not look at the mark again': [S, 'ticket = keepPlace(scratch, ticket, standsBehind(mine, whats, now()), now);', ''],
  'a turn that waits does not look at the mark again': [S, 'ticket = seat(ticket, mine);', ''],
  'a turn that collects gives way to nobody': [S, '(!collects || isBehind(ticket) && !isBehind(t.file))', '!collects'],
  'a turn that collects gives way to everybody': [S, '(!collects || isBehind(ticket) && !isBehind(t.file))', 'true'],
  'a turn gives way but keeps its slots': [S, 'if (first.length) return stop(`${first.length} waiting run(s) or build(s) go first (${first.map((t) => `pid ${t.toolPid}${t.what ? `, ${t.what}` : \'\'}`).join(\'; \')})`);', "if (first.length) return { why: '1 waiting run(s) or build(s) go first' };"],
  'among those behind, the last turn\'s end is forgotten': [S, '(isBehind(wholeFile) ? FIRST_MS : 0)', '0'],
  'the author\'s word does not count for one behind': [S, 'want.first ? name : ', ''],
  'a job\'s label does not count for what it starts': [S, ', env[LINE_ENV] && JSON.parse(env[LINE_ENV]).what]', ']'],
  'the runner does not know the mark': ['line.js', 'slots.standsBehind(slots.readSettings(scratch), [job.what], at)', 'false'],
  'the runner leaves a ticket behind': ['line.js', '[plain, behind].forEach', '[plain].forEach'],
  'the runner forgets that a ticket stands behind': ['line.js', 'fs.existsSync(path.join(queue, behind)) ? behind : plain', 'plain'],
};

// Both tools, copied into a folder of their own with one thing changed.
function planted([file, from, to], n) {
  const dir = path.join(home, `fault-${n}`);
  fs.mkdirSync(dir);
  for (const f of [S, 'line.js']) {
    let text = fs.readFileSync(path.join(__dirname, f), 'utf8');
    if (f === file) {
      assert.strictEqual(text.split(from).length, 2, `stands there once: ${from}`);
      text = text.split(from).join(to);
    }
    text = text.replace(/require\('\.\/([\w-]+\.js)'\)/g, (all, x) => `require(${JSON.stringify(x === S ? path.join(dir, x) : path.join(__dirname, x))})`);
    fs.writeFileSync(path.join(dir, f), text);
  }
  return { s: require(path.join(dir, S)), line: require(path.join(dir, 'line.js')) };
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
  for (const [name, fn] of Object.entries(SCENES)) {
    try {
      await play(fn, real);
      console.log(`ok - ${name}`);
    } catch (e) {
      failed++;
      console.error(`FAIL ${name}\n  ${e.stack}`);
    }
  }
  const all = Object.entries(FAULTS);
  let caught = 0;
  for (const [n, [name, fault]] of failed ? [] : all.entries()) {
    const m = planted(fault, n);
    let by = null;
    for (const [what, fn] of Object.entries(SCENES)) {
      by = await play(fn, m).then(() => null, () => what);
      if (by) break;
    }
    if (by) caught++;
    else failed++;
    console.log(by ? `caught - ${name}: ${by}` : `MISSED - ${name}`);
  }
  console.log(`${Object.keys(SCENES).length} scenes, ${caught} of ${all.length} planted faults caught`);
  process.exitCode = failed ? 1 : 0;
})();
