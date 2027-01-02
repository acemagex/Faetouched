#!/usr/bin/env node
// The lean line: a job that waits is a file here, not a program. One small runner holds the tickets of all of them and
// starts a job's own command once it is the first of its kind in the line. That command then takes its slot itself, at
// the time of its ticket, by the rules of tools/headless-slots.js: order, memory, whole turns and the author's game are
// decided there as for every other run, and older copies of the tool see an ordinary ticket.
//
//   node tools/line.js add [--what "<text>"] [--kind <kind>] [--wait <minutes>] [--not-after <HH:MM>] [--minutes <n>] -- <command>
//       --wait limits only the wait in this line. The command, once started, waits for its slot by its own --wait, so a
//       job for the night can still begin by day. --not-after holds for both waits: past that time it doesn't begin.
//       --minutes, 3 at most: a build that says so may go between two whole turns once it has waited 15 minutes, and is
//       ended when they are over ("a short build" in tools/headless-slots.js).
//   node tools/line.js longer <job> --until <HH:MM> | --minutes <n> [--anyone]
//       it gives up later (at that time, or n minutes later than now planned) and keeps its place. Only for a job that
//       waits, and only for the session that added it (--anyone: another's too). Times are this computer's.
//   node tools/line.js list                  every job of the last day, and where it stands
//   node tools/line.js show <job>            how it ended and the end of its output; its exit code
//   node tools/line.js cancel <job>          takes it out of the line, or ends it if it runs
//   sh tools/line-wait.sh <job> [<job>...]   sleeps until the first of them has ended, then says so: for a session that
//                                            wants to be woken (run it in the background)
//
// Files, in <scratch>/slots/line: <job>.json (the job: once it is added, only the runner writes it), <job>.log (its
// output), <job>.end.json (its exit code), <job>.cancel and <job>.longer (what the runner is asked to do with it),
// runner.json (the runner, written every pass). A runner that dies is started again by the next call or by
// line-wait.sh; a job it had started then ends without a known exit code, which counts as a failure, never as a pass.
'use strict';
const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawn, spawnSync } = require('child_process');
const slots = require('./headless-slots.js');
const game = require('./game-pause.js');

const VERSION = 6; // raise it when the runner changes: a runner of an older version makes way once nothing of its runs
const PASS_MS = 5000;
const DEAD_MS = 60000; // a runner that has not written for so long is gone
const REST_MS = 10 * 60000; // without a job for so long, the runner ends
const UNCLAIMED_MS = 2 * 60000; // a command that has not asked for its slot by then stops holding a place for it
const KEEP_DAYS = 7;
const KINDS = ['pack', 'bare', 'build', 'whole'];
const BUILDERS = /^(suite|fixes|build-in-slot|jobs|github-twin|[a-z]+-mutants)\.js$/;
const KEPT_ENV = /^(path|java_home|gradle_user_home|msys_no_pathconv)$/i; // never all of it: it may hold a secret
const ANSWER_MS = 30000; // so long `longer` waits for the runner's word
const NOT_KNOWN = 70; // the exit code of a job whose own is not known

const lineDir = (scratch) => path.join(scratch, 'slots', 'line');
const file = (scratch, id, ending) => path.join(lineDir(scratch), `${id}.${ending}`);
const runnerFile = (scratch) => path.join(lineDir(scratch), 'runner.json');
const read = (f) => {
  try {
    return JSON.parse(fs.readFileSync(f, 'utf8'));
  } catch (e) {
    return null;
  }
};

// Written beside the file and moved over it. Tried for two seconds, since Windows refuses it while someone reads the
// file; then it throws, and the runner's next pass tries again: a result must not get lost without a word.
function put(f, value) {
  const temp = `${f}.${process.pid}.tmp`;
  fs.writeFileSync(temp, `${JSON.stringify(value)}\n`);
  for (let left = 40; ; left--) {
    try {
      return fs.renameSync(temp, f);
    } catch (e) {
      if (!left || !['EPERM', 'EACCES', 'EBUSY'].includes(e.code)) throw e;
      Atomics.wait(new Int32Array(new SharedArrayBuffer(4)), 0, 0, 50);
    }
  }
}

// ---------------------------------------------------------------- a job

// The session that calls, by the name that SendMessage takes; undefined for a person at a prompt.
const caller = (env) => env.CLAUDE_CODE_HOST_SESSION_ID || env.CLAUDE_CODE_SESSION_ID;

// The next moment, after now, at which this computer's clock shows HH:MM.
function nextTime(option, text, now) {
  const m = /^([01]?\d|2[0-3]):([0-5]\d)$/.exec(text || '');
  if (!m) throw new Error(`${option} is a time of day, as 08:30`);
  const d = new Date(now);
  d.setHours(Number(m[1]), Number(m[2]), 0, 0);
  if (d.getTime() <= now) d.setDate(d.getDate() + 1);
  return d.getTime();
}
const shown = (ms) => `${slots.clockOf(new Date(ms))}${new Date(ms).toDateString() === new Date().toDateString() ? '' : ` on ${new Date(ms).toDateString()}`}`;

// What a command waits for: { kind, needGb, what, series, client }.
function wants(command, given = {}) {
  const late = given.notAfter !== undefined;
  const at = command.findIndex((a) => /\.js$/.test(a));
  const script = at < 0 ? '' : path.basename(command[at]);
  let found = null;
  if (script === 'headless-test.js') {
    const o = require('./headless-test.js').parseArgs(command.slice(at + 1));
    if (!['run', 'series', 'whole', 'client'].includes(o.command)) throw new Error(`"${o.command}" does not wait in this line: start it by itself`);
    if (o.first) throw new Error('a turn that stands first (--first) is started by itself');
    if (o.noWait) throw new Error('--no-wait does not wait: start it by itself');
    const kind = ['whole', 'client'].includes(o.command) ? 'whole' : o.bare || o.command === 'series' ? 'bare' : 'pack';
    const needGb = kind === 'whole' ? undefined : o.memory + (kind === 'bare' ? slots.BARE_NONHEAP_GB : slots.NONHEAP_GB) + slots.KEEP_FREE_GB;
    found = { kind, needGb, what: o.what && kind === 'whole' ? `${o.what} (up to ${o.minutes} min)` : o.what, ...(o.command === 'series' ? { series: true } : {}), ...(o.client ? { client: true } : {}), ...(o.command === 'client' ? { client: { gb: o.gb, folder: o.folder } } : {}), ...(o.pauses ? { pauses: true } : {}), wait: o.wait };
  } else if (BUILDERS.test(script)) found = { kind: 'build' };
  const kind = given.kind || (found && found.kind);
  if (!KINDS.includes(kind)) throw new Error(`what does this command wait for first? Say --kind ${KINDS.join('|')}`);
  if (found && found.kind !== kind) throw new Error(`this command waits for a ${found.kind} slot, not ${kind}`);
  if (given.minutes !== undefined) {
    if (kind !== 'build' || !slots.isShort(given.minutes)) throw new Error(`--minutes is for a build, and ${slots.SHORT_BUILD_MINUTES} at most`);
    if (/-mutants\.js$/.test(script)) throw new Error('a set of planted faults is no short build: leave --minutes out');
  }
  const plain = { build: slots.BUILD_RESERVE_GB + slots.BUILD_KEEP_FREE_GB, bare: 1 + slots.BARE_NONHEAP_GB + slots.KEEP_FREE_GB, pack: 6 + slots.NONHEAP_GB + slots.KEEP_FREE_GB };
  // A copy of the tools from before the lean line would queue again, at the end.
  if (found) {
    const own = path.join(path.dirname(path.resolve(command[at])), 'headless-slots.js');
    if (!fs.existsSync(own) || !fs.readFileSync(own, 'utf8').includes(slots.LINE_ENV)) throw new Error(`${path.dirname(own)} is from before the lean line and would lose its place: bring main into that checkout first`);
    if (late && !fs.readFileSync(own, 'utf8').includes(slots.NOT_AFTER_ENV)) throw new Error(`${path.dirname(own)} does not know --not-after yet and could start later: bring main into that checkout first`);
    if (given.minutes && !fs.readFileSync(own, 'utf8').includes(slots.BUILD_MINUTES_ENV)) throw new Error(`${path.dirname(own)} does not know --minutes yet and would not end in time: bring main into that checkout first`);
  }
  return { needGb: plain[kind], ...found, kind, what: given.what || (found && found.what) || command.slice(Math.max(at, 0)).join(' ').slice(0, 200) };
}

function add(scratch, command, given = {}, deps = {}) {
  const env = deps.env || process.env;
  if (!command.length) throw new Error('nothing follows --: give the command to run');
  for (const k of [slots.WHOLE_ENV, slots.SERIES_ENV, slots.BUILD_ENV]) if (env[k]) throw new Error('this already runs in a slot or a turn: start the command by itself, it uses that one');
  if (!fs.existsSync(path.join(scratch, '.faetouched-headless'))) throw new Error(`no test server was set up in ${scratch}: run "node tools/headless-test.js setup" first`);
  const w = wants(command, given);
  const wait = given.wait === undefined ? (w.wait === undefined ? slots.LONG_WAIT_MIN : w.wait) : given.wait;
  if (!(wait > 0)) throw new Error('--wait is a number of minutes above 0');
  fs.mkdirSync(lineDir(scratch), { recursive: true });
  const at = (deps.now || Date.now)();
  const notAfter = given.notAfter === undefined ? undefined : nextTime('--not-after', given.notAfter, at);
  const id = `${w.kind}-${at.toString(36)}${Math.random().toString(36).slice(2, 5)}`;
  const kept = Object.fromEntries(Object.entries(env).filter(([k]) => KEPT_ENV.test(k)));
  if (notAfter) kept[slots.NOT_AFTER_ENV] = String(notAfter); // here, a runner of an older version passes it on too
  if (given.minutes) kept[slots.BUILD_MINUTES_ENV] = String(given.minutes);
  const job = { id, ...w, command, cwd: process.cwd(), env: kept, at, givesUp: Math.min(at + wait * 60000, notAfter || Infinity), wait, ...(notAfter ? { notAfter } : {}), ...(given.minutes ? { short: given.minutes } : {}), ...(caller(env) ? { by: caller(env) } : {}) };
  fs.writeFileSync(file(scratch, id, 'json'), `${JSON.stringify(job, null, 2)}\n`, { flag: 'wx' });
  return job;
}

// The jobs, oldest first, each with `end` if it has ended.
function jobs(scratch) {
  const dir = lineDir(scratch);
  if (!fs.existsSync(dir)) return [];
  return fs.readdirSync(dir).filter((f) => /^[a-z]+-[a-z0-9]+\.json$/.test(f)).map((f) => read(path.join(dir, f))).filter(Boolean)
    .map((j) => ({ ...j, end: read(file(scratch, j.id, 'end.json')) })).sort((a, b) => a.at - b.at);
}

const save = (scratch, { end, ...job }) => put(file(scratch, job.id, 'json'), job);
function finish(scratch, job, exit, why) {
  fs.rmSync(file(scratch, job.id, 'longer'), { force: true });
  if (why) fs.appendFileSync(file(scratch, job.id, 'log'), `${why}\n`);
  put(file(scratch, job.id, 'end.json'), { exit, at: new Date().toISOString(), ...(why ? { why } : {}) });
}

// ---------------------------------------------------------------- the runner

// Whether the program an earlier runner started still runs: one that got its pid later is another.
function stillRuns(job, state, now) {
  if (!slots.pidAlive(job.pid)) return false;
  if (!state.list || now - state.list.at > 5 * 60000) state.list = { at: now, all: slots.listProcesses() };
  const p = state.list.all.find((x) => x.pid === job.pid);
  return !p || !(p.born > job.started + 60000);
}

// One pass over the jobs. state: { running: Map(id -> child), looked (when the last pass was) }. Reads files only.
function pass(scratch, state, deps = {}) {
  const now = deps.now || Date.now;
  const alive = deps.alive || slots.pidAlive;
  const start = deps.start || startJob;
  const runs = deps.runs || stillRuns;
  const queue = path.join(scratch, 'slots', 'queue');
  fs.mkdirSync(queue, { recursive: true });
  const at = now();
  // The waits stand still while the author's game is open, as those of a waiting program do.
  const stood = state.looked && game.standing(scratch, { now, alive, claim: false }) ? at - state.looked : 0;
  state.looked = at;
  const open = jobs(scratch).filter((j) => !j.end);
  for (const job of open) {
    // Its two names: where it came, and behind all others ("an order" in headless-slots.js). One of them is in the queue.
    const plain = slots.ticketName(job.kind, job.at, `${process.pid}-l${job.id}`);
    const behind = slots.placed(plain, true);
    const drop = () => [plain, behind].forEach((f) => fs.rmSync(path.join(queue, f), { force: true }));
    if (job.started) {
      if (!state.running.has(job.id)) {
        if (runs(job, state, at)) continue; // an earlier runner's: it goes on, and its output is in the log
        drop();
        finish(scratch, job, NOT_KNOWN, 'ENDED, exit code not known: the runner that had started it was gone');
      } else if (at - job.started > UNCLAIMED_MS) drop();
      continue;
    }
    if (fs.existsSync(file(scratch, job.id, 'cancel'))) {
      drop();
      finish(scratch, job, 130, 'CANCELLED before it started');
      continue;
    }
    // Taken up here, before it may give up or start: `longer` itself never writes the job, so nothing can cross.
    const asked = read(file(scratch, job.id, 'longer'));
    const later = Boolean(asked) && asked.givesUp > job.givesUp;
    if (later) job.givesUp = asked.givesUp;
    if (stood) job.givesUp += stood;
    if (job.notAfter) job.givesUp = Math.min(job.givesUp, job.notAfter);
    if (later || stood) save(scratch, job);
    if (asked) fs.rmSync(file(scratch, job.id, 'longer'), { force: true });
    if (at >= job.givesUp) {
      drop();
      finish(scratch, job, slots.GAVE_UP, `GAVE UP: never ran, waited ${Math.round((at - job.at) / 60000)} min`);
      continue;
    }
    // A series that may not run now keeps out of the queue: single runs would wait behind it (headless-slots.js).
    if (job.series && slots.seriesCrowded(scratch, alive)) {
      drop();
      continue;
    }
    const body = { toolPid: process.pid, tool: path.basename(__filename), line: job.id, what: job.what, since: new Date(job.at).toISOString(), givesUp: new Date(job.givesUp).toISOString(),
      ...(job.kind === 'whole' ? { id: job.id, ...(job.client ? { client: job.client } : {}), ...(job.pauses ? { pauses: true } : {}) } : { slots: slots.slotNames(job.kind, slots.readSettings(scratch)).length, needGb: job.needGb, client: Boolean(job.client), ...(job.short ? { short: job.short } : {}), ...(job.series ? { series: true } : {}) }) };
    const ticket = path.join(queue, slots.keepPlace(scratch, fs.existsSync(path.join(queue, behind)) ? behind : plain, slots.standsBehind(slots.readSettings(scratch), [job.what], at), now));
    if (!fs.existsSync(ticket) || later || stood) put(ticket, body);
    if (!(job.short && slots.shortDue(scratch, path.basename(ticket), alive)) && slots.olderTicket(scratch, job.kind, path.basename(ticket), alive, (e) => slots.cannotUse(e, job.kind, slots.locksNow(scratch)))) continue;
    job.started = at;
    save(scratch, job); // before it starts: never twice
    const child = start(scratch, job, ticket);
    state.running.set(job.id, child);
    job.pid = child.pid;
    save(scratch, job);
    const ended = (exit, why) => {
      if (!state.running.delete(job.id)) return;
      drop();
      fs.rmSync(file(scratch, job.id, 'claim'), { force: true });
      finish(scratch, job, exit, why);
    };
    child.once('error', (e) => ended(2, `could not be started: ${e.message}`));
    child.once('exit', (code, signal) => (code === null ? ended(NOT_KNOWN, `ENDED by ${signal}`) : ended(code)));
  }
  return open.length;
}

function startJob(scratch, job, ticket) {
  const env = Object.fromEntries(Object.entries(process.env).filter(([k]) => !/^(claude|faetouched)/i.test(k) && !Object.keys(job.env).some((n) => n.toLowerCase() === k.toLowerCase())));
  const out = fs.openSync(file(scratch, job.id, 'log'), 'a');
  try {
    const [program, ...args] = job.command;
    return spawn(program === 'node' ? process.execPath : program, args, { cwd: job.cwd, windowsHide: true, stdio: ['ignore', out, out],
      env: { ...env, ...job.env, [slots.LINE_ENV]: JSON.stringify({ kind: job.kind, what: job.what, at: slots.ticketTime(ticket), ticket, claim: file(scratch, job.id, 'claim') }) } });
  } finally {
    fs.closeSync(out);
  }
}

const runnerAt = (scratch) => {
  const r = read(runnerFile(scratch));
  return r && slots.pidAlive(r.pid) && Date.now() - r.seen < DEAD_MS ? r : null;
};

function runnerMain(scratch, passMs = PASS_MS) {
  const me = { pid: process.pid, version: VERSION, tools: __dirname };
  // Two started at the same moment: the one that writes last under the mutex sees the other and ends.
  const mine = slots.withMutex(scratch, () => {
    const r = runnerAt(scratch);
    if (r && r.pid !== process.pid) return false;
    game.write(runnerFile(scratch), { ...me, seen: Date.now() });
    return true;
  });
  if (!mine) return;
  const state = { running: new Map() };
  let last = Date.now();
  const end = () => {
    clearInterval(timer);
    fs.rmSync(runnerFile(scratch), { force: true });
    for (const f of fs.readdirSync(path.join(scratch, 'slots', 'queue'))) if (f.includes(`-${process.pid}-l`)) fs.rmSync(path.join(scratch, 'slots', 'queue', f), { force: true });
  };
  const look = () => {
    try {
      const r = read(runnerFile(scratch));
      if (r && r.pid !== process.pid) return clearInterval(timer); // taken for dead (the computer slept), and replaced
      game.write(runnerFile(scratch), { ...me, ...(r && r.newer ? { newer: true } : {}), seen: Date.now() });
      if (r && r.newer && !state.running.size) return end();
      if (pass(scratch, state)) last = Date.now();
      else if (Date.now() - last > REST_MS) end();
    } catch (e) {
      console.error(`${new Date().toISOString()} ${e.stack}`); // the next pass tries again
    }
  };
  const timer = setInterval(look, passMs);
  look();
}

// Starts the runner unless one runs. An older one is asked to make way.
function wake(scratch) {
  const r = runnerAt(scratch);
  if (r) {
    if (r.version < VERSION && !r.newer) game.write(runnerFile(scratch), { ...r, newer: true });
    return r.pid;
  }
  fs.mkdirSync(lineDir(scratch), { recursive: true });
  const log = fs.openSync(path.join(lineDir(scratch), 'runner.log'), 'a');
  const child = spawn(process.execPath, [__filename, 'runner', '--scratch', scratch], { cwd: scratch, detached: true, windowsHide: true, stdio: ['ignore', log, log] });
  child.unref();
  fs.closeSync(log);
  return child.pid;
}

// ---------------------------------------------------------------- the commands

function describe(job) {
  const minutes = (ms) => `${Math.max(0, Math.round(ms / 60000))} min`;
  const state = job.end ? `ended, exit ${job.end.exit}${job.end.why ? ` (${job.end.why})` : ''}` : job.started ? `started ${minutes(Date.now() - job.started)} ago, pid ${job.pid} (it may still wait for memory or a turn: see its log)` : `waits since ${minutes(Date.now() - job.at)}, gives up in ${minutes(job.givesUp - Date.now())}`;
  return `${job.id}  ${state}${job.notAfter && !job.end ? `, not after ${shown(job.notAfter)}` : ''}: ${job.what}${job.by ? ` [${job.by}]` : ''}`;
}

function one(scratch, id) {
  const job = /^[a-z]+-[a-z0-9]+$/.test(id || '') && jobs(scratch).find((j) => j.id === id);
  if (!job) throw new Error(`no job ${id}: see node tools/line.js list`);
  return job;
}

function cancel(scratch, id) {
  const job = one(scratch, id);
  if (job.end) return `${id} has ended already`;
  fs.writeFileSync(file(scratch, id, 'cancel'), '');
  if (!job.started) return `${id} leaves the line at the runner's next look`;
  if (process.platform === 'win32') spawnSync('taskkill', ['/T', '/F', '/PID', String(job.pid)], { windowsHide: true });
  else process.kill(job.pid);
  return `${id} was running, pid ${job.pid}: ended`;
}

// Asks the runner to let a job wait longer, and says what it answered. deps (tests): now, env, wake, nap.
async function longer(scratch, id, given, deps = {}) {
  const now = deps.now || Date.now;
  const nap = deps.nap || (() => new Promise((r) => setTimeout(r, 500)));
  const waits = () => {
    const job = one(scratch, id);
    if (job.end) throw new Error(`${id} has ended already (exit ${job.end.exit}): nothing changed`);
    if (job.started) throw new Error(`${id} has started, and waits by its own command's --wait now: nothing changed`);
    if (fs.existsSync(file(scratch, id, 'cancel'))) throw new Error(`${id} was cancelled: nothing changed`);
    return job;
  };
  if ((given.until === undefined) === (given.minutes === undefined)) throw new Error('longer takes one of --until <HH:MM> and --minutes <n>');
  if (given.minutes !== undefined && !(given.minutes > 0 && given.minutes < Infinity)) throw new Error('--minutes is a number above 0');
  const job = waits();
  if (job.by && job.by !== caller(deps.env || process.env) && !given.anyone) throw new Error(`${id} was added by another session, ${job.by}: ask it, or say --anyone`);
  const to = given.until === undefined ? job.givesUp + given.minutes * 60000 : nextTime('--until', given.until, now());
  if (to <= job.givesUp) throw new Error(`${id} waits until ${shown(job.givesUp)} already: nothing changed`);
  if (job.notAfter && to > job.notAfter) throw new Error(`${id} may not start after ${shown(job.notAfter)} (--not-after): nothing changed`);
  const request = file(scratch, id, 'longer');
  put(request, { givesUp: to });
  const pid = (deps.wake || wake)(scratch);
  const r = read(runnerFile(scratch));
  if (r && r.pid === pid && r.version < VERSION) return { taken: false, said: `NOT YET: the runner (pid ${pid}) is of an older version, which can't do this. It makes way once nothing that it started runs; the next one takes this up first. Until then ${id} still gives up at ${shown(job.givesUp)}` };
  const end = now() + ANSWER_MS;
  do {
    await nap();
    let is;
    try {
      is = waits();
    } catch (e) { // it started, ended or was cancelled in between
      fs.rmSync(request, { force: true });
      throw e;
    }
    if (is.givesUp >= to) return { taken: true, said: `${id} keeps its place and gives up at ${shown(is.givesUp)}` };
    if (!fs.existsSync(request) && one(scratch, id).givesUp < to) throw new Error('someone else changed it at the same moment: look at it with list, and ask again');
  } while (now() < end);
  return { taken: false, said: `NOT YET: the runner has not answered. The request stands; see node tools/line.js list` };
}

function tidy(scratch) {
  for (const j of jobs(scratch).filter((x) => x.end && Date.now() - Date.parse(x.end.at) > KEEP_DAYS * 86400000)) for (const e of ['json', 'log', 'end.json', 'cancel', 'claim', 'longer']) fs.rmSync(file(scratch, j.id, e), { force: true });
}

async function main(argv) {
  const cut = argv.indexOf('--');
  const command = cut < 0 ? [] : argv.slice(cut + 1);
  const mine = cut < 0 ? argv : argv.slice(0, cut);
  const given = {};
  const words = [];
  for (let i = 0; i < mine.length; i++) {
    if (['--what', '--kind', '--wait', '--scratch', '--until', '--minutes', '--not-after'].includes(mine[i])) {
      if (mine[i + 1] === undefined) throw new Error(`${mine[i]} needs a value`);
      given[mine[i] === '--not-after' ? 'notAfter' : mine[i].slice(2)] = mine[++i];
    } else if (mine[i] === '--anyone') given.anyone = true;
    else if (mine[i].startsWith('--')) throw new Error(`unknown option ${mine[i]}`);
    else words.push(mine[i]);
  }
  for (const k of ['wait', 'minutes']) if (given[k] !== undefined) given[k] = Number(given[k]);
  const scratch = path.resolve(given.scratch || path.join(os.homedir(), 'faetouched-headless'));
  const [verb, id] = words;
  for (const k of ['until', 'minutes', 'anyone']) if (given[k] !== undefined && verb !== 'longer' && !(k === 'minutes' && verb === 'add')) throw new Error(`--${k} belongs to longer`);
  if (given.notAfter !== undefined && verb !== 'add') throw new Error('--not-after belongs to add');
  if (verb === 'runner') return runnerMain(scratch);
  if (verb === 'wake') return void wake(scratch);
  if (verb === 'add') {
    tidy(scratch);
    const job = add(scratch, command, given);
    wake(scratch);
    console.log(`${job.id} is in the line for a ${job.kind === 'whole' ? job.client ? 'test client\'s turn' : 'turn of the whole computer' : `${job.kind} slot`}\noutput: ${file(scratch, job.id, 'log')}\nto be woken when it ends, in the background: sh tools/line-wait.sh ${job.id}`);
  } else if (verb === 'list') {
    const r = runnerAt(scratch);
    const all = jobs(scratch).filter((j) => !j.end || Date.now() - Date.parse(j.end.at) < 86400000);
    if (all.some((j) => !j.end)) wake(scratch);
    console.log([r ? `the runner is pid ${r.pid}` : 'no runner runs', ...all.map(describe)].join('\n'));
  } else if (verb === 'show') {
    const job = one(scratch, id);
    if (!job.end) wake(scratch);
    const log = file(scratch, id, 'log');
    console.log(`${describe(job)}\noutput: ${log}`);
    if (fs.existsSync(log)) console.log(fs.readFileSync(log, 'utf8').trimEnd().split('\n').slice(-20).join('\n'));
    process.exitCode = job.end ? job.end.exit : 0;
  } else if (verb === 'cancel') console.log(cancel(scratch, id));
  else if (verb === 'longer') {
    const { taken, said } = await longer(scratch, id, given);
    console.log(said);
    process.exitCode = taken ? 0 : 1;
  }
  else throw new Error('node tools/line.js add [--wait <min>] [--not-after <HH:MM>] [--minutes <n>] -- <command> | list | show <job> | cancel <job> | longer <job> --until <HH:MM>|--minutes <n> [--anyone]\n--wait limits only the wait in the line, not the command\'s own wait after it; --not-after holds for both');
}

module.exports = { add, longer, nextTime, VERSION, wants, jobs, pass, cancel, wake, runnerAt, file, NOT_KNOWN, UNCLAIMED_MS };
if (require.main === module) {
  main(process.argv.slice(2)).catch((e) => {
    console.error(`line: ${e.message}`);
    process.exitCode = 2;
  });
}
