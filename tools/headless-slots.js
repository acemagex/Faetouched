// Slots for tools/headless-test.js (B-143): a lock around each run's whole life, a queue for runs that find their
// slot taken, two small slots for bare runs, up to three pack slots and three build slots behind one memory rule.
//
// Layout in the scratch folder (default ~/faetouched-headless):
//   server/                    the NeoForge install `setup` makes. Before B-143 every run used this folder; this tool
//                              no longer starts a server in it (copies of the tool from before B-143 still do), only
//                              takes the installed libraries and the EULA line from it.
//   slots/<slot>/server/       a slot's own server folder: pack-1, pack-2, pack-3 (runs and hold), bare and bare-2 (--bare runs).
//                              Its libraries/ are hard links to server/libraries (copies where links fail).
//   slots/<slot>.lock.json     who holds the slot: made with an exclusive create, removed when the run ends.
//   slots/build-<n>.build.json a Gradle build (INF-4): withBuildSlot takes it round each Gradle call of suite.js, fixes.js
//                              and the mutant tools, so a long mutant run gives way between its builds: to other builds,
//                              and to a server run that waits for memory the builds hold. No folder. The ending is its
//                              own because copies of this tool from before INF-4 remove a .lock.json they don't know.
//   slots/queue/<kind>-*.json  runs waiting for a slot of that kind, served oldest first.
//   slots/.mutex               held for a few milliseconds while a run looks at the slots and takes one.
//   settings.json              {"packSlots": N}: the author's cap on pack slots, 1 to 3 (default 3);
//                              `node tools/headless-test.js slots --pack-slots N` writes it.
//
// A lock counts while its tool (a node running headless-test.js) or its server (a NeoForge dedicated server) still
// runs, told by command line, since Windows reuses pids; a command line that can't be read counts as running. A lock
// whose processes are both gone is stale and is removed, with a note.
//
// The memory rule, for a new slot (numbers below; "reserve" is a server's heap plus NONHEAP_GB):
//   1. budget: the reserves of every headless server running or starting (this tool's slots, and any other NeoForge
//      dedicated server on the machine, by the -Xmx of its command line), plus the new one, stay within the machine's
//      memory less KEEP_TOTAL_GB;
//   2. now: the free memory, less what those servers may still take (each one's reserve less the memory its process
//      holds now, its working set; a whole reserve for a slot whose server has not started), is at least the new
//      reserve plus KEEP_FREE_GB. A Java server grows its heap as it goes, so this counts the growth still to come.
//      A hold (beside the game) keeps its own spare instead of KEEP_FREE_GB: its heap plus 2 GB, as headless-test.js
//      checks for it.
// On 2026-12-12 the machine had 31.1 GB, 19.2 free with no server running: a 6 GB pack run (reserve 7.5) fits at once;
// a second needs 11.5 free after the first's growth still to come (with 18 GB free, once the first holds about
// 1 GB); a third waits for more free memory; the budget (31.1 - 8 = 23.1) holds three pack runs (22.5) and nothing
// more. A bare run (2 GB heap, reserve 3.5) wants 7.5 free.
// A build counts as a server of BUILD_RESERVE_GB, less what its processes hold now, and keeps BUILD_KEEP_FREE_GB.
// Measured on 2026-12-22: `suite.js check` of 12 mods held 2.2 GB at its peak (for two seconds, as the compilers start,
// its processes had asked Windows for 8 GB and held 1.8). A Gradle started by hand takes no slot: only the free memory
// shows it.
const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawnSync } = require('child_process');

const NONHEAP_GB = 1.5; // a server's memory beyond its heap (metaspace, threads, code cache, buffers)
const KEEP_TOTAL_GB = 8; // the machine's memory kept out of every headless budget (Windows, the author's programs)
const KEEP_FREE_GB = 4; // free memory left over after a new server takes its reserve
const MAX_PACK_SLOTS = 3;
const BARE_SLOTS = ['bare', 'bare-2'];
const BUILD_SLOTS = ['build-1', 'build-2', 'build-3'];
const BUILD_RESERVE_GB = 2.5;
const BUILD_KEEP_FREE_GB = 2;
const BUILD_ENV = 'FAETOUCHED_BUILD_SLOT'; // set while this process holds a build slot, so a call inside takes no second one
const BUILD_MARKER = 'faetouched.build'; // -Dfaetouched.build=<slot> on every Gradle a build slot starts
const SCRATCH_MARKER = '.faetouched-headless'; // headless-test.js's: only a folder it made holds slots
const MUTEX_STALE_MS = 60000;
const BROKEN_MS = 10000; // a lock or ticket unreadable for this long was left by a process killed while writing it
const POLL_MS = 5000;
const SETTINGS = 'settings.json';
// Each slot's own server port (B-144), on 127.0.0.1 as every run is; a hold keeps 25565 (headless-test.js).
const SLOT_PORTS = { 'pack-1': 25571, 'pack-2': 25572, 'pack-3': 25573, bare: 25574, 'bare-2': 25576 }; // not 25575, the game's own rcon port
const SLOT_MARKER = 'faetouched.slot'; // -Dfaetouched.slot=<slot> on every server this tool starts
const SERVER_ARGS = /libraries[\\/]net[\\/]neoforged[\\/]neoforge[\\/][^\\/\s]+[\\/](win|unix)_args\.txt/i;
const LOCK_FILE = /\.(lock|build)\.json$/;
const TOOL_LINE = /headless-test\.js/;

const slotsDir = (scratch) => path.join(scratch, 'slots');
const lockFile = (scratch, slot) => path.join(slotsDir(scratch), `${slot}${/^build-/.test(slot) ? '.build.json' : '.lock.json'}`);
const slotServer = (scratch, slot) => path.join(slotsDir(scratch), slot, 'server');
const queueDir = (scratch) => path.join(slotsDir(scratch), 'queue');
const gb = (n) => `${Number(n).toFixed(1)} GB`;

// ---------------------------------------------------------------- settings

function readSettings(scratch) {
  const f = path.join(scratch, SETTINGS);
  if (!fs.existsSync(f)) return { packSlots: MAX_PACK_SLOTS, file: f, given: false };
  let j;
  try {
    j = JSON.parse(fs.readFileSync(f, 'utf8'));
  } catch (e) {
    throw new Error(`${f} can't be read (${e.message}): fix or delete it`);
  }
  const n = j.packSlots === undefined ? MAX_PACK_SLOTS : j.packSlots;
  if (!Number.isInteger(n) || n < 1 || n > MAX_PACK_SLOTS) throw new Error(`${f}: packSlots is a whole number from 1 to ${MAX_PACK_SLOTS}, not ${JSON.stringify(n)}`);
  return { packSlots: n, file: f, given: true };
}

function writeSettings(scratch, packSlots) {
  if (!Number.isInteger(packSlots) || packSlots < 1 || packSlots > MAX_PACK_SLOTS) throw new Error(`--pack-slots is a whole number from 1 to ${MAX_PACK_SLOTS}`);
  const f = path.join(scratch, SETTINGS);
  fs.writeFileSync(f, `${JSON.stringify({ packSlots, set: new Date().toISOString() }, null, 2)}\n`);
  return f;
}

function slotNames(kind, settings) {
  if (kind === 'bare') return BARE_SLOTS;
  if (kind === 'build') return BUILD_SLOTS;
  return Array.from({ length: settings.packSlots }, (_, i) => `pack-${i + 1}`);
}

// ---------------------------------------------------------------- processes

// Java, node and cmd processes (gradlew.bat runs in a cmd) with their parents, command lines and the memory they hold
// ({ pid, ppid, name, cmd, memGb }, memGb from the working set). Throws if they can't be listed.
function listProcesses() {
  if (process.platform === 'win32') {
    const script = "Get-CimInstance Win32_Process -Filter \"Name='java.exe' OR Name='javaw.exe' OR Name='node.exe' OR Name='cmd.exe'\" | Select-Object ProcessId,ParentProcessId,Name,CommandLine,WorkingSetSize | ConvertTo-Json -Compress";
    const r = spawnSync('powershell', ['-NoProfile', '-NonInteractive', '-Command', script], { encoding: 'utf8', maxBuffer: 1 << 26 });
    if (r.status !== 0) throw new Error(`Get-CimInstance failed (exit ${r.status}): ${(r.stderr || '').trim().slice(0, 200)}`);
    const text = (r.stdout || '').trim();
    if (!text) return [];
    const j = JSON.parse(text);
    return (Array.isArray(j) ? j : [j]).map((p) => ({ pid: p.ProcessId, ppid: p.ParentProcessId, name: p.Name, cmd: p.CommandLine, memGb: Number(p.WorkingSetSize || 0) / 2 ** 30 }));
  }
  const r = spawnSync('ps', ['-axo', 'pid=,ppid=,rss=,args='], { encoding: 'utf8', maxBuffer: 1 << 26 });
  if (r.status !== 0) throw new Error(`ps failed (exit ${r.status})`);
  return r.stdout.split('\n').filter((l) => /java|node/.test(l)).map((l) => {
    const m = /^\s*(\d+)\s+(\d+)\s+(\d+)\s+(.*)$/.exec(l);
    return m ? { pid: Number(m[1]), ppid: Number(m[2]), name: /java/.test(m[4]) ? 'java' : 'node', cmd: m[4], memGb: Number(m[3]) / 2 ** 20 } : null;
  }).filter(Boolean);
}

// Locks with heldGb, the memory each one's server holds now.
const withHeld = (locks, processes) => locks.map((l) => Object.assign({}, l, { heldGb: l.build ? treeGb(processes, [l.toolPid, ...wrappers(l, processes).map((p) => p.pid)]) : heldGb(processes, l.serverPid) }));

// The memory the Java processes among and under these pids hold now.
function treeGb(processes, roots) {
  const seen = new Set(roots);
  let sum = processes.filter((p) => seen.has(p.pid) && /java/i.test(p.name || '')).reduce((n, p) => n + (p.memGb || 0), 0);
  for (let grew = true; grew;) {
    grew = false;
    for (const p of processes) {
      if (seen.has(p.pid) || !seen.has(p.ppid)) continue;
      seen.add(p.pid);
      grew = true;
      if (/java/i.test(p.name || '')) sum += p.memGb || 0;
    }
  }
  return sum;
}

// The memory a lock's server holds now (0 while it has none).
function heldGb(processes, pid) {
  const p = Number.isInteger(pid) && processes.find((x) => x.pid === pid);
  return p ? p.memGb || 0 : 0;
}

// Whether a pid in the list runs a command line passing the test. A listed process whose command line is null (not
// readable, as for another user's process) counts as running.
function runsAs(processes, pid, test) {
  if (!Number.isInteger(pid) || pid <= 0) return false;
  const p = processes.find((x) => x.pid === pid);
  if (!p) return false;
  return p.cmd === null || p.cmd === undefined ? true : test(String(p.cmd));
}

// Whether a command line is the tool that wrote a lock or ticket: the script it names (builds), else headless-test.js.
const isTool = (l) => (c) => (l.tool ? c.includes(l.tool) : TOOL_LINE.test(c));

// The Gradle wrappers started under this build lock's slot (they last as long as their build, even if the tool is killed).
const wrappers = (lock, processes) => (lock.build ? processes.filter((p) => /java/i.test(p.name || '') && new RegExp(`-D${BUILD_MARKER}=${lock.slot}(?![\\w-])`).test(String(p.cmd || ''))) : []);

function lockAlive(lock, processes) {
  return wrappers(lock, processes).length > 0 || runsAs(processes, lock.toolPid, isTool(lock)) || runsAs(processes, lock.serverPid, (c) => SERVER_ARGS.test(c));
}

// The heap a Java command line asks for, in GB (-Xmx6G, -Xmx6144M, -Xmx6g), or null.
function xmxGb(cmd) {
  const m = /-Xmx(\d+(?:\.\d+)?)([gGmMkK]?)\b/.exec(String(cmd || ''));
  if (!m) return null;
  const n = Number(m[1]);
  const unit = m[2].toLowerCase();
  return unit === 'g' ? n : unit === 'm' ? n / 1024 : unit === 'k' ? n / 1024 / 1024 : n / 2 ** 30;
}

// NeoForge dedicated servers this tool's slots don't account for: started by a copy of the tool from before B-143
// (in <scratch>/server), or by anything else. Each with the reserve it is counted at.
function unmanagedServers(processes, locks) {
  const ours = new Set(locks.map((l) => l.serverPid).filter(Boolean));
  return processes.filter((p) => /java/i.test(p.name || '') && SERVER_ARGS.test(String(p.cmd || '')) && !String(p.cmd).includes(`-D${SLOT_MARKER}=`) && !ours.has(p.pid))
    .map((p) => ({ pid: p.pid, reserveGb: (xmxGb(p.cmd) || 6) + NONHEAP_GB, heldGb: p.memGb || 0 }));
}

// ---------------------------------------------------------------- locks

function readLock(file) {
  try {
    return JSON.parse(fs.readFileSync(file, 'utf8'));
  } catch (e) {
    if (e.code === 'ENOENT') return null;
    // Made with an exclusive create and written in one call, so a half-written lock is only seen for a moment.
    return { unreadable: e.message };
  }
}

// A lock or queue file's age in ms, or null if it has gone.
function ageOf(file) {
  try {
    return Date.now() - fs.statSync(file).mtimeMs;
  } catch (e) {
    return null;
  }
}

// Reads a lock or queue file; an unreadable one is read once more after 50 ms (a read can fail for a moment on
// Windows while another process writes or scans it), and counts as broken only if both reads fail.
function readTwice(file) {
  const first = readLock(file);
  if (!first || !first.unreadable) return first;
  spinWait(50);
  return readLock(file);
}

// Whether a file was written after the process list was taken (listedAt, Date.now() before listing): its writer may
// be missing from the list, so it can't be judged stale from it.
const newerThanList = (file, listedAt) => {
  const age = ageOf(file);
  return listedAt !== undefined && age !== null && Date.now() - age >= listedAt;
};

// The slots' locks, stale ones removed (each with a note through log). A lock unreadable on two reads and over
// BROKEN_MS old is a leftover of a process killed while writing it, and is removed too.
function liveLocks(scratch, processes, log, listedAt) {
  const dir = slotsDir(scratch);
  if (!fs.existsSync(dir)) return [];
  const out = [];
  for (const f of fs.readdirSync(dir).filter((x) => LOCK_FILE.test(x))) {
    const file = path.join(dir, f);
    const lock = readTwice(file);
    if (!lock) continue;
    const slot = f.replace(LOCK_FILE, '');
    if (lock.unreadable) {
      const age = ageOf(file);
      if (age === null) continue;
      if (age < BROKEN_MS) {
        out.push({ slot, unreadable: lock.unreadable, toolPid: null, reserveGb: 0 });
        continue;
      }
      fs.rmSync(file, { force: true });
      log(`note: removed ${f}, which could not be read twice (${lock.unreadable})`);
      continue;
    }
    if (lockAlive(lock, processes) || newerThanList(file, listedAt)) out.push(Object.assign({ slot }, lock));
    else {
      fs.rmSync(file, { force: true });
      log(`note: removed a stale lock on slot ${slot} (its ${lock.command || 'run'}, tool pid ${lock.toolPid}${lock.serverPid ? `, server pid ${lock.serverPid}` : ''}, since ${lock.started}, has ended)`);
    }
  }
  return out;
}

function describeLock(l) {
  if (l.unreadable) return `${l.slot}: being written`;
  const since = l.started ? l.started.replace(/^.*T(\d\d:\d\d).*$/, '$1 UTC') : '?';
  return `${l.slot}: ${l.command || 'run'} by pid ${l.toolPid} since ${since}${l.what ? ` (${l.what})` : ''}`;
}

// Runs a function while holding the mutex file. Spins (25 ms) while another holds it; a mutex whose owner has gone or
// which is older than a minute is taken over (a process died inside the few milliseconds it is held).
function withMutex(scratch, fn, deps = {}) {
  const dir = slotsDir(scratch);
  fs.mkdirSync(dir, { recursive: true });
  const file = path.join(dir, '.mutex');
  const now = deps.now || Date.now;
  const started = now();
  const mark = `${process.pid}-${Math.random().toString(36).slice(2)}`;
  for (;;) {
    try {
      fs.writeFileSync(file, `${JSON.stringify({ pid: process.pid, mark, at: now() })}\n`, { flag: 'wx' });
      break;
    } catch (e) {
      if (e.code !== 'EEXIST') throw e;
      // The file's identity first (B-144), then its content, so a takeover can tell the file it judged from a new one.
      let st;
      try {
        st = fs.statSync(file);
      } catch (x) {
        continue; // removed meanwhile: try again
      }
      let held = null;
      try {
        held = JSON.parse(fs.readFileSync(file, 'utf8'));
      } catch (x) {
        /* being written, or just removed */
      }
      const stale = now() - st.mtimeMs > MUTEX_STALE_MS || (held && held.pid !== process.pid && !pidAlive(held.pid));
      if (stale) {
        takeOverMutex(file, held, st);
        continue;
      }
      if (now() - started > 2 * MUTEX_STALE_MS) throw new Error(`${file} has been held for over two minutes: if no headless-test.js is running, delete it`);
      spinWait(25);
    }
  }
  try {
    return fn();
  } finally {
    const held = (() => {
      try {
        return JSON.parse(fs.readFileSync(file, 'utf8'));
      } catch (e) {
        return null;
      }
    })();
    if (held && held.mark === mark) fs.rmSync(file, { force: true });
  }
}

// Removes a stale mutex without removing a live one that replaced it meanwhile: two waiters can both see the same dead
// holder, and the second must not delete what the first made after taking over (a review of 3b221393). The file is
// moved aside (only one mover gets a given file), then read: if it is not the stale one that was seen, it is put back
// with a hard link, which fails if yet another mutex exists by then (that holder is inside; the slot locks' exclusive
// create still keeps each slot to one run).
function takeOverMutex(file, seen, seenStat) {
  const aside = `${file}.stale-${process.pid}-${Math.random().toString(36).slice(2)}`;
  try {
    fs.renameSync(file, aside);
  } catch (e) {
    return; // another waiter moved it first
  }
  let moved = null;
  try {
    moved = JSON.parse(fs.readFileSync(aside, 'utf8'));
  } catch (e) {
    /* unreadable: the stale one, or one being written */
  }
  // The one that was seen only if it reads the same: an unreadable file can't be a readable one that was seen (it is a
  // new holder's, made and not yet written: a review of 29d3d933), and is put back. An unreadable one seen unreadable
  // (B-144) is the same only if it is the same file, by its id and modified time (a rename keeps both): another waiter
  // may have taken the old one over and made a new one, not yet written, in between. A readable one too (a review of
  // a262b418): the file is judged stale by the stat taken first and its content read after, so between the two another
  // waiter may have taken the stale one over and written a new one in full; its content (and mark) is then what was
  // seen, and only the file's identity tells the new one from the one judged.
  let sameFile = true;
  if (seenStat) {
    try {
      const st = fs.statSync(aside);
      sameFile = st.ino === seenStat.ino && st.mtimeMs === seenStat.mtimeMs;
    } catch (e) {
      sameFile = false;
    }
  }
  const same = sameFile && (seen ? Boolean(moved) && moved.mark === seen.mark : !moved);
  if (!same) {
    try {
      fs.linkSync(aside, file);
    } catch (e) {
      /* a newer mutex is there */
    }
  }
  fs.rmSync(aside, { force: true });
}

function pidAlive(pid) {
  if (!Number.isInteger(pid) || pid <= 0) return false;
  try {
    process.kill(pid, 0);
    return true;
  } catch (e) {
    return e.code === 'EPERM';
  }
}

const spinBuf = new Int32Array(new SharedArrayBuffer(4));
function spinWait(ms) {
  Atomics.wait(spinBuf, 0, 0, ms);
}

// ---------------------------------------------------------------- the queue

// The waiters for a slot of this kind, oldest first. A waiter that has gone is dropped; so is a ticket unreadable on
// two reads and over BROKEN_MS old (a run killed while writing it), which would otherwise stand ahead of every later
// run for good (a review of 3b221393).
function queueEntries(scratch, kind, processes, listedAt) {
  const dir = queueDir(scratch);
  if (!fs.existsSync(dir)) return [];
  const out = [];
  for (const f of fs.readdirSync(dir).filter((x) => x.startsWith(`${kind}-`) && x.endsWith('.json'))) {
    const file = path.join(dir, f);
    const e = readTwice(file);
    if (!e) continue;
    if (e.unreadable) {
      const age = ageOf(file);
      if (age !== null && age < BROKEN_MS) out.push({ file: f, toolPid: null });
      else fs.rmSync(file, { force: true });
    } else if (runsAs(processes, e.toolPid, isTool(e)) || newerThanList(file, listedAt)) out.push(Object.assign({ file: f }, e));
    else fs.rmSync(file, { force: true }); // a waiter that has gone
  }
  return out.sort((a, b) => a.file.localeCompare(b.file));
}

// When a ticket was written (its file name's own figure, whatever its kind).
const ticketTime = (file) => Number((/-(\d{15})-/.exec(file) || [])[1] || 0);

// A ticket from before INF-4 (it names no need) knows only the first bare slot: while that is taken, the free one
// beside it is no use to it, so nobody waits behind it.
const cannotUse = (ticket, kind, locks) => kind === 'bare' && !ticket.needGb && locks.some((l) => l.slot === BARE_SLOTS[0]);

// The server run a build gives way to: one that has waited longer, has a slot free, and would fit once the running
// builds have ended. One that lacks memory for another reason holds no build back.
function serverAhead({ scratch, settings, locks, procs, listedAt, since, freeGb }) {
  const servers = [...locks.filter((l) => !l.build), ...unmanagedServers(procs, locks)];
  const growing = servers.reduce((n, l) => n + Math.max(0, (l.reserveGb || 0) - (l.heldGb || 0)), 0);
  const without = freeGb - growing + locks.filter((l) => l.build).reduce((n, l) => n + (l.heldGb || 0), 0);
  for (const kind of ['pack', 'bare']) {
    if (slotNames(kind, settings).every((n) => locks.some((l) => l.slot === n))) continue;
    const next = queueEntries(scratch, kind, procs, listedAt).filter((e) => !cannotUse(e, kind, locks))[0];
    // a ticket from before INF-4 names no need: a usual run's
    if (next && ticketTime(next.file) < since && without >= (next.needGb || (kind === 'pack' ? 6 : 2) + NONHEAP_GB + KEEP_FREE_GB)) return next;
  }
  return null;
}

// ---------------------------------------------------------------- memory

// Whether a new server of this reserve may start now, given the live locks and unmanaged servers (each with its
// reserveGb and heldGb, the memory its server process holds now); and why not.
function memoryVerdict({ reserveGb, locks, unmanaged, freeGb, totalGb, keepFreeGb = KEEP_FREE_GB, what = 'server' }) {
  const servers = [...locks, ...unmanaged];
  const running = servers.reduce((n, l) => n + (l.reserveGb || 0), 0);
  const budget = totalGb - KEEP_TOTAL_GB;
  if (running + reserveGb > budget + 1e-9) {
    return { ok: false, why: `the headless servers and builds would reserve ${gb(running + reserveGb)}, over the budget of ${gb(budget)} (${gb(totalGb)} less ${KEEP_TOTAL_GB} GB kept)` };
  }
  const growing = servers.reduce((n, l) => n + Math.max(0, (l.reserveGb || 0) - (l.heldGb || 0)), 0);
  const usable = freeGb - growing;
  if (usable < reserveGb + keepFreeGb - 1e-9) {
    return { ok: false, why: `${gb(freeGb)} free${growing ? `, ${gb(growing)} of it still to be taken by servers and builds already running or starting` : ''}: a ${gb(reserveGb)} ${what} wants ${gb(reserveGb + keepFreeGb)} (${gb(keepFreeGb)} left over)` };
  }
  return { ok: true, why: `${gb(freeGb)} free of ${gb(totalGb)}, ${gb(running)} reserved by other headless servers and builds` };
}

// ---------------------------------------------------------------- taking a slot

// Takes a slot of this kind ('pack', 'bare' or 'build') for the caller's whole run, waiting its turn if none is free, and
// returns { slot, server, release }. want: { kind, command, heapGb, what, port }. opts: { scratch, wait (minutes),
// noWait }; want.keepFreeGb replaces KEEP_FREE_GB (a hold keeps its own spare). deps (tests): processes, freemem,
// totalmem, now, sleep, log, pollMs; and for the race tests' controls only, gapMs (a pause between looking and
// taking) and noMutex, noQueue and noExclusive, which turn the three guards off one by one: the mutex, the queue and
// the lock file's exclusive create.
async function acquireSlot(opts, want, deps = {}) {
  const sleep = deps.sleep || ((ms) => new Promise((r) => setTimeout(r, ms)));
  const steps = slotSteps(opts, want, deps);
  for (;;) {
    const s = steps.next();
    if (s.done) return s.value;
    await sleep(s.value);
  }
}

// The same for a caller that can't wait asynchronously (the builds): it blocks the process between looks.
function acquireSlotSync(opts, want, deps = {}) {
  const steps = slotSteps(opts, want, deps);
  for (;;) {
    const s = steps.next();
    if (s.done) return s.value;
    (deps.sleepSync || spinWait)(s.value);
  }
}

// Yields the milliseconds to wait before it looks again; returns the slot.
function* slotSteps(opts, want, deps) {
  const scratch = opts.scratch;
  const log = deps.log || ((s) => console.error(s));
  const now = deps.now || Date.now;
  const processes = deps.processes || listProcesses;
  const freemem = deps.freemem || (() => os.freemem() / 2 ** 30);
  const totalmem = deps.totalmem || (() => os.totalmem() / 2 ** 30);
  const waitMs = opts.noWait ? 0 : (opts.wait === undefined ? 60 : opts.wait) * 60000;
  const reserveGb = want.reserveGb === undefined ? want.heapGb + NONHEAP_GB : want.reserveGb;
  const owner = want.tool ? { tool: want.tool } : {};
  const settings = readSettings(scratch);
  const names = slotNames(want.kind, settings);
  fs.mkdirSync(queueDir(scratch), { recursive: true });
  const ticket = `${want.kind}-${String(now()).padStart(15, '0')}-${process.pid}-${Math.random().toString(36).slice(2, 8)}.json`;
  const ticketFile = path.join(queueDir(scratch), ticket);
  // One exclusive create with its content: an empty ticket is left only by a run killed inside this call, and the
  // queue drops it after BROKEN_MS.
  fs.writeFileSync(ticketFile, `${JSON.stringify({ toolPid: process.pid, ...owner, needGb: reserveGb + (want.keepFreeGb === undefined ? KEEP_FREE_GB : want.keepFreeGb), what: want.what, since: new Date(now()).toISOString() })}\n`, { flag: 'wx' });
  const started = now();
  let lastWhy = '';
  let lastSaid = 0;
  try {
    for (;;) {
      const listedAt = Date.now(); // files written after this may belong to processes the list misses
      const procs = processes();
      const attempt = () => {
        const locks = liveLocks(scratch, procs, log, listedAt);
        const queue = queueEntries(scratch, want.kind, procs, listedAt);
        const ahead = deps.noQueue ? [] : queue.filter((e) => e.file < ticket && !cannotUse(e, want.kind, locks)); // noQueue: the tests' control only
        const held = locks.filter((l) => names.includes(l.slot));
        const free = names.filter((n) => !locks.some((l) => l.slot === n));
        if (!free.length) return { why: `every ${want.kind} slot is taken (${held.map(describeLock).join('; ')})${ahead.length ? `; ${ahead.length} run(s) ahead in the queue` : ''}` };
        if (ahead.length) return { why: `${ahead.length} run(s) ahead in the queue for a ${want.kind} slot (${ahead.map((e) => `pid ${e.toolPid}${e.what ? `, ${e.what}` : ''}`).join('; ')})` };
        const first = want.kind === 'build' && serverAhead({ scratch, settings, locks: withHeld(locks, procs), procs, listedAt, since: ticketTime(ticket), freeGb: freemem() });
        if (first) return { why: `an older server run goes first (pid ${first.toolPid}${first.what ? `, ${first.what}` : ''})` };
        const mem = memoryVerdict({ reserveGb, locks: withHeld(locks, procs), unmanaged: unmanagedServers(procs, locks), freeGb: freemem(), totalGb: totalmem(), keepFreeGb: want.keepFreeGb, what: want.kind === 'build' ? 'build' : 'server' });
        if (!mem.ok) return { why: `memory: ${mem.why}${held.length ? `; held: ${held.map(describeLock).join('; ')}` : ''}` };
        if (deps.gapMs) spinWait(deps.gapMs); // tests: widen the window between looking and taking
        const slot = free[0];
        const lock = { slot, command: want.command, what: want.what, toolPid: process.pid, ...owner, ...(want.kind === 'build' ? { build: true } : {}), serverPid: null, port: want.port || null, heapGb: want.heapGb, reserveGb, started: new Date(now()).toISOString(), memory: mem.why };
        fs.writeFileSync(lockFile(scratch, slot), `${JSON.stringify(lock, null, 2)}\n`, { flag: deps.noExclusive ? 'w' : 'wx' });
        return { slot, lock, mem };
      };
      let got;
      try {
        got = deps.noMutex ? attempt() : withMutex(scratch, attempt, { now });
      } catch (e) {
        if (e.code !== 'EEXIST') throw e;
        got = { why: 'another run took the slot at the same moment' };
      }
      if (got.slot) {
        const server = slotServer(scratch, got.slot);
        const file = lockFile(scratch, got.slot);
        if (want.kind !== 'build' || now() - started > 1000) log(`slot ${got.slot} taken${now() - started > 1000 ? ` after waiting ${Math.round((now() - started) / 1000)} s` : ''} (memory: ${got.mem.why})`);
        let released = false;
        const release = () => {
          if (released) return;
          released = true;
          const l = readLock(file);
          if (l && l.toolPid === process.pid) fs.rmSync(file, { force: true });
        };
        const update = (fields) => {
          Object.assign(got.lock, fields);
          fs.writeFileSync(file, `${JSON.stringify(got.lock, null, 2)}\n`);
        };
        process.once('exit', release);
        const done = () => { release(); process.removeListener('exit', release); };
        return { slot: got.slot, server, lockFile: file, lock: got.lock, release: done, update };
      }
      if (waitMs <= 0) throw Object.assign(new Error(`no ${want.kind} slot now (--no-wait): ${got.why}`), { slotBusy: true });
      if (now() - started >= waitMs) throw Object.assign(new Error(`gave up waiting for a ${want.kind} slot after ${Math.round((now() - started) / 60000)} min (--wait): ${got.why}`), { slotBusy: true });
      if (got.why !== lastWhy || now() - lastSaid >= 5 * 60000) {
        log(`waiting for a ${want.kind} slot (up to ${Math.round(waitMs / 60000)} min, ${Math.round((now() - started) / 1000)} s so far): ${got.why}`);
        lastWhy = got.why;
        lastSaid = now();
      }
      yield deps.pollMs || POLL_MS;
    }
  } finally {
    fs.rmSync(ticketFile, { force: true });
  }
}

// ---------------------------------------------------------------- builds

// Runs fn (one Gradle call) while holding a build slot, waiting up to an hour for one. fn gets the arguments to add to
// Gradle's, which mark it as this slot's. Nothing is taken where no test
// server was ever set up (CI, a contributor's clone), or inside a tool that holds a build slot already.
function withBuildSlot(what, fn, deps = {}) {
  const env = deps.env || process.env;
  const scratch = deps.scratch || path.join(os.homedir(), 'faetouched-headless');
  if (env[BUILD_ENV] || !fs.existsSync(path.join(scratch, SCRATCH_MARKER))) return fn([]);
  const tool = path.basename(process.argv[1] || 'node');
  const slot = acquireSlotSync({ scratch, wait: deps.wait }, { kind: 'build', command: 'build', reserveGb: BUILD_RESERVE_GB, keepFreeGb: BUILD_KEEP_FREE_GB, tool, what }, deps);
  env[BUILD_ENV] = slot.slot;
  try {
    return fn([`-D${BUILD_MARKER}=${slot.slot}`]);
  } finally {
    delete env[BUILD_ENV];
    slot.release();
  }
}

// ---------------------------------------------------------------- the slot's server folder

// Makes a slot's server folder from the install: libraries/ as hard links (copies where a link fails), and the
// install's eula.txt (the acceptance the author gave the scratch server). Only what is missing or differs is done.
function prepareSlotFolder(scratch, slot) {
  const install = path.join(scratch, 'server');
  const server = slotServer(scratch, slot);
  fs.mkdirSync(server, { recursive: true });
  let linked = 0;
  let copied = 0;
  const walk = (from, to) => {
    fs.mkdirSync(to, { recursive: true });
    for (const e of fs.readdirSync(from, { withFileTypes: true })) {
      const a = path.join(from, e.name);
      const b = path.join(to, e.name);
      if (e.isDirectory()) walk(a, b);
      else if (e.isFile()) {
        const sa = fs.statSync(a);
        if (fs.existsSync(b)) {
          const sb = fs.statSync(b);
          if (sb.size === sa.size && (sb.ino === sa.ino || Math.abs(sb.mtimeMs - sa.mtimeMs) < 2000)) continue;
          fs.rmSync(b, { force: true });
        }
        try {
          fs.linkSync(a, b);
          linked++;
        } catch (x) {
          fs.copyFileSync(a, b);
          fs.utimesSync(b, sa.atime, sa.mtime);
          copied++;
        }
      }
    }
  };
  walk(path.join(install, 'libraries'), path.join(server, 'libraries'));
  const eula = path.join(install, 'eula.txt');
  if (fs.existsSync(eula) && !fs.existsSync(path.join(server, 'eula.txt'))) fs.copyFileSync(eula, path.join(server, 'eula.txt'));
  return { server, linked, copied };
}

// ---------------------------------------------------------------- status

function status(scratch, deps = {}) {
  const listedAt = Date.now();
  const procs = (deps.processes || listProcesses)();
  const log = deps.log || ((s) => console.log(s));
  const settings = readSettings(scratch);
  const locks = liveLocks(scratch, procs, log, listedAt);
  const unmanaged = unmanagedServers(procs, locks);
  const freeGb = (deps.freemem || (() => os.freemem() / 2 ** 30))();
  const totalGb = (deps.totalmem || (() => os.totalmem() / 2 ** 30))();
  const L = [];
  L.push(`pack slots: ${settings.packSlots} of ${MAX_PACK_SLOTS}${settings.given ? ` (set in ${settings.file})` : ' (the default; cap with: node tools/headless-test.js slots --pack-slots <1-3>)'}; bare slots: ${BARE_SLOTS.length}; build slots: ${BUILD_SLOTS.length}`);
  for (const n of [...slotNames('pack', settings), ...BARE_SLOTS, ...BUILD_SLOTS]) {
    const l = locks.find((x) => x.slot === n);
    L.push(`  ${n.padEnd(7)} ${l ? describeLock(l).replace(/^[^:]+: /, '') : 'free'}`);
  }
  for (const l of locks.filter((x) => /^pack-/.test(x.slot) && !slotNames('pack', settings).includes(x.slot))) L.push(`  ${l.slot.padEnd(7)} ${describeLock(l).replace(/^[^:]+: /, '')} (above the cap: it finishes, no new run takes it)`);
  for (const u of unmanaged) L.push(`  other NeoForge server pid ${u.pid}, counted at ${gb(u.reserveGb)} (an older copy of the tool, or started by hand)`);
  for (const k of ['pack', 'bare', 'build']) {
    const q = queueEntries(scratch, k, procs, listedAt);
    if (q.length) L.push(`  waiting for a ${k} slot: ${q.map((e) => `pid ${e.toolPid}${e.what ? ` (${e.what})` : ''}`).join('; ')}`);
  }
  const next = memoryVerdict({ reserveGb: 6 + NONHEAP_GB, locks: withHeld(locks, procs), unmanaged, freeGb, totalGb });
  L.push(`memory: ${gb(freeGb)} free of ${gb(totalGb)}; a new 6 GB pack run ${next.ok ? 'may start now' : `would wait: ${next.why}`}`);
  const build = memoryVerdict({ reserveGb: BUILD_RESERVE_GB, locks: withHeld(locks, procs), unmanaged, freeGb, totalGb, keepFreeGb: BUILD_KEEP_FREE_GB, what: 'build' });
  L.push(`a new build ${build.ok ? 'may start now' : `would wait: ${build.why}`}`);
  return L.join('\n');
}

module.exports = {
  BARE_SLOTS, BUILD_SLOTS, BUILD_RESERVE_GB, BUILD_KEEP_FREE_GB, NONHEAP_GB, KEEP_TOTAL_GB, KEEP_FREE_GB, BROKEN_MS, MAX_PACK_SLOTS, SLOT_MARKER, SLOT_PORTS, POLL_MS,
  readSettings, writeSettings, slotNames, listProcesses, heldGb, runsAs, lockAlive, xmxGb, unmanagedServers, liveLocks,
  describeLock, withMutex, takeOverMutex, queueEntries, memoryVerdict, acquireSlot, acquireSlotSync, withBuildSlot, treeGb, prepareSlotFolder, slotServer, lockFile, status,
};
