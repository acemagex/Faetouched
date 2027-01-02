// Slots for tools/headless-test.js (B-143): a lock around each run's whole life, a queue for runs that find their
// slot taken, three small slots for bare runs, up to three pack slots and three build slots behind one memory rule.
//
// Layout in the scratch folder (default ~/faetouched-headless):
//   server/                    the NeoForge install `setup` makes. Before B-143 every run used this folder; this tool
//                              no longer starts a server in it (copies of the tool from before B-143 still do), only
//                              takes the installed libraries and the EULA line from it.
//   slots/<slot>/server/       a slot's own server folder: pack-1, pack-2, pack-3 (runs and hold), bare, bare-2 and bare-3 (--bare).
//                              Its libraries/ are hard links to server/libraries (copies where links fail).
//   slots/<slot>.lock.json     who holds the slot: made with an exclusive create, removed when the run ends.
//   slots/build-<n>.build.json a Gradle build (INF-4): withBuildSlot takes it round each Gradle call of suite.js, fixes.js
//                              and the mutant tools, so a long mutant run gives way between its builds: to other builds,
//                              and to a server run that waits for memory the builds hold. No folder. The ending is its
//                              own because copies of this tool from before INF-4 remove a .lock.json they don't know.
//   slots/queue/<kind>-*.json  runs waiting for a slot of that kind, served oldest first.
//   slots/queue/whole-*.json   takers of the whole computer (acquireAll, `headless-test.js whole`), oldest first.
//                              A test client's turn (`headless-test.js client`, "a client's turn" below) has such a ticket too.
//   slots/whole-last.json      when the last whole turn ended: runs that were waiting then go before the next one.
//   slots/idle.json            since when each holder's programs have used no processor time (noteIdle).
//   slots/game.json            the author's game, open or just closed: nothing new starts then (game-pause.js).
//   slots/.mutex               held for a few milliseconds while a run looks at the slots and takes one.
//   settings.json              {"packSlots": N}: the author's cap on pack slots, 1 to 3 (default 3);
//                              `node tools/headless-test.js slots --pack-slots N` writes it. "otherGames": what another
//                              heavy game than Minecraft does (game-pause.js): off, gentle or still, at the author's word.
//                              "order": a file that says whose tickets stand behind all others ("an order" below).
//                              "clients": how many test clients may run at once, 1 or 2 (default 2; `slots --clients`).
//                              "clientBuilds": true lets builds start beside test clients (`slots --client-builds on`),
//                              "clientServers": true bare servers that test (`slots --client-servers on`).
//                              "tightPairs": false keeps 4 GB free beside a pair of test clients even while nobody uses the
//                              computer (`slots --tight-pairs off`); else it is 2 GB then.
//
// A lock counts while its tool (a node running headless-test.js) or its server (a NeoForge dedicated server) still
// runs, told by command line, since Windows reuses pids; a command line that can't be read counts as running. A lock
// whose processes are both gone is stale and is removed, with a note.
//
// The memory rule, for a new slot (numbers below; "reserve" is a server's heap plus NONHEAP_GB, a bare one's plus BARE_NONHEAP_GB):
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
// more. A bare run (1 GB heap, reserve 1.75) wants 5.75 free. Three of 2026-12-23, still with a 2 GB heap, held 0.73, 0.94
// and 1.04 GB at their peaks (one with 0.67 GB had taken 0.41 of heap); booked at 3.5 each, they had kept 20 runs waiting.
// A build counts as a server of BUILD_RESERVE_GB, less what its processes hold now, and keeps BUILD_KEEP_FREE_GB.
// Measured on 2026-12-22: `suite.js check` of 12 mods held 2.2 GB at its peak (for two seconds, as the compilers start,
// its processes had asked Windows for 8 GB and held 1.8). A Gradle started by hand takes no slot: only the free memory
// shows it.
const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawn, spawnSync } = require('child_process');
const game = require('./game-pause.js');

const NONHEAP_GB = 1.5; // a server's memory beyond its heap (metaspace, threads, code cache, buffers)
const BARE_NONHEAP_GB = 0.75; // the same for a bare server, which loads a few small jars
const KEEP_TOTAL_GB = 8; // the machine's memory kept out of every headless budget (Windows, the author's programs)
const KEEP_FREE_GB = 4; // free memory left over after a new server takes its reserve
const PAIR_KEEP_FREE_GB = 2; // the same after a second test client, while nobody uses the computer: two whole packs at once left 3.2 on 2027-01-02, and both passed (whole-computer.md)
const UNUSED_MS = 10 * 60000; // without mouse or keyboard for so long, nobody uses it
const PAIR_LEAST_GB = 1.5; // with less than this free for PAIR_SHORT_MS, the younger of two clients ends
const PAIR_SHORT_MS = 10000;
const MAX_PACK_SLOTS = 3;
const BARE_SLOTS = ['bare', 'bare-2', 'bare-3'];
const BUILD_SLOTS = ['build-1', 'build-2', 'build-3'];
const ALL_SLOTS = [...Array.from({ length: MAX_PACK_SLOTS }, (_, i) => `pack-${i + 1}`), ...BARE_SLOTS, ...BUILD_SLOTS];
const BUILD_RESERVE_GB = 2.5;
const BUILD_KEEP_FREE_GB = 2;
const BUILD_ENV = 'FAETOUCHED_BUILD_SLOT'; // set while this process holds a build slot, so a call inside takes no second one
const BUILD_MARKER = 'faetouched.build'; // -Dfaetouched.build=<slot> on every Gradle a build slot starts
const SCRATCH_MARKER = '.faetouched-headless'; // headless-test.js's: only a folder it made holds slots
const MUTEX_STALE_MS = 60000;
const BUSY_CODES = ['EPERM', 'EACCES', 'EBUSY']; // what Windows answers while another process deletes or scans a file
const BROKEN_MS = 10000; // a lock or ticket unreadable for this long was left by a process killed while writing it
const POLL_MS = 5000;
const RECHECK_MS = 5 * 60000; // a waiter that can tell from the files alone that it still waits lists the processes this often
const SETTINGS = 'settings.json';
// Each slot's own server port (B-144), on 127.0.0.1 as every run is; a hold keeps 25565 (headless-test.js).
const SLOT_PORTS = { 'pack-1': 25571, 'pack-2': 25572, 'pack-3': 25573, bare: 25574, 'bare-2': 25576, 'bare-3': 25577 }; // not 25575, the game's own rcon port
const SLOT_MARKER = 'faetouched.slot'; // -Dfaetouched.slot=<slot> on every server this tool starts
const SERVER_ARGS = /libraries[\\/]net[\\/]neoforged[\\/]neoforge[\\/][^\\/\s]+[\\/](win|unix)_args\.txt/i;
const LOCK_FILE = /\.(lock|build)\.json$/;
const TOOL_LINE = /headless-test\.js/;
// A Minecraft client's command line. Prism gives the game its arguments through stdin, so there only the launcher shows.
const CLIENT_LINE = /forgeclient|--assetIndex|fml\.startup\.client|NewLaunch\.jar|org\.prismlauncher\./i;
const WHOLE_ENV = 'FAETOUCHED_WHOLE_TURN'; // the id of the whole turn whose command this process runs under
const CLIENT_ENV = 'FAETOUCHED_CLIENT_TURN'; // set beside it in a test client's turn, which is not alone: the memory it asked for, in GB
const MAX_CLIENTS = 2; // test clients at once
const WHOLE_LAST = 'whole-last.json';
const SERIES_ENV = 'FAETOUCHED_SERIES'; // the id of the series whose command this process runs under
const MAX_SERIES = BARE_SLOTS.length - 1; // at once: one bare slot stays for single runs
const NOT_AFTER_ENV = 'FAETOUCHED_NOT_AFTER'; // when a job of that line may no longer start (ms), whatever its own --wait says
const BUILD_MINUTES_ENV = 'FAETOUCHED_BUILD_MINUTES'; // how long the build that runs under it says it takes at most ("a short build")
const LINE_ENV = 'FAETOUCHED_LINE'; // the place in the line that a job of the lean line (line.js) waited for as a file

const slotsDir = (scratch) => path.join(scratch, 'slots');
const lockFile = (scratch, slot) => path.join(slotsDir(scratch), `${slot}${/^build-/.test(slot) ? '.build.json' : '.lock.json'}`);
const slotServer = (scratch, slot) => path.join(slotsDir(scratch), slot, 'server');
const queueDir = (scratch) => path.join(slotsDir(scratch), 'queue');
const gb = (n) => `${Number(n).toFixed(1)} GB`;

// ---------------------------------------------------------------- settings

function readSettings(scratch) {
  const f = path.join(scratch, SETTINGS);
  if (!fs.existsSync(f)) return { packSlots: MAX_PACK_SLOTS, otherGames: game.OFF, clients: MAX_CLIENTS, clientBuilds: false, clientServers: false, tightPairs: true, file: f, given: false };
  let j;
  try {
    j = JSON.parse(fs.readFileSync(f, 'utf8'));
  } catch (e) {
    throw new Error(`${f} can't be read (${e.message}): fix or delete it`);
  }
  const n = j.packSlots === undefined ? MAX_PACK_SLOTS : j.packSlots;
  if (!Number.isInteger(n) || n < 1 || n > MAX_PACK_SLOTS) throw new Error(`${f}: packSlots is a whole number from 1 to ${MAX_PACK_SLOTS}, not ${JSON.stringify(n)}`);
  const other = j.otherGames === undefined ? game.OFF : j.otherGames;
  if (![game.OFF, game.GENTLE, game.STILL].includes(other)) throw new Error(`${f}: otherGames is off, gentle or still, not ${JSON.stringify(other)}`);
  const clients = j.clients === undefined ? MAX_CLIENTS : j.clients;
  if (!Number.isInteger(clients) || clients < 1 || clients > MAX_CLIENTS) throw new Error(`${f}: clients is 1 or ${MAX_CLIENTS}, not ${JSON.stringify(clients)}`);
  return { packSlots: n, otherGames: other, games: j.games, notGames: j.notGames, order: j.order, clients, clientBuilds: j.clientBuilds === true, clientServers: j.clientServers === true, tightPairs: j.tightPairs !== false, file: f, given: j.packSlots !== undefined };
}

// Each of two test clients needs a slot of every kind for what its own command starts.
const clientsAtOnce = (settings) => Math.min(settings.clients, settings.packSlots);

// Changes what is given, { packSlots }, { otherGames }, { clients }, { clientBuilds }, { clientServers } or { tightPairs }, and keeps the rest.
function writeSettings(scratch, given) {
  const { packSlots, otherGames, clients } = given;
  if (clients !== undefined && (!Number.isInteger(clients) || clients < 1 || clients > MAX_CLIENTS)) throw new Error(`--clients is 1 or ${MAX_CLIENTS}`);
  if (packSlots !== undefined && (!Number.isInteger(packSlots) || packSlots < 1 || packSlots > MAX_PACK_SLOTS)) throw new Error(`--pack-slots is a whole number from 1 to ${MAX_PACK_SLOTS}`);
  if (otherGames !== undefined && ![game.OFF, game.GENTLE, game.STILL].includes(otherGames)) throw new Error('--other-games is off, gentle or still');
  const f = path.join(scratch, SETTINGS);
  const was = fs.existsSync(f) ? JSON.parse(fs.readFileSync(f, 'utf8')) : {};
  game.write(f, { ...was, ...given, set: new Date().toISOString() });
  return f;
}

function slotNames(kind, settings) {
  if (kind === 'bare') return BARE_SLOTS;
  if (kind === 'build') return BUILD_SLOTS;
  return Array.from({ length: settings.packSlots }, (_, i) => `pack-${i + 1}`);
}

// ---------------------------------------------------------------- processes

// Every process with its parent, command line, the memory it holds, when it started and the processor time it has used
// ({ pid, ppid, name, cmd, memGb, born, cpu }, memGb from the working set, born in ms, cpu in seconds; the last two on Windows): all of them, since a chain of parents may pass through any shell. Throws if they can't be listed.
// UTF-8, since PowerShell's own encoding turns an arrow or a curly quote in anyone's command line into a control
// character or a bare quote, and the JSON can't be read (2026-12-23: it ended waits of hours).
const PS_UTF8 = '[Console]::OutputEncoding = New-Object Text.UTF8Encoding $false; ';
function listProcesses() {
  if (process.platform === 'win32') {
    const script = PS_UTF8 + "Get-CimInstance Win32_Process | Select-Object ProcessId,ParentProcessId,Name,CommandLine,WorkingSetSize,ExecutablePath,CreationDate,KernelModeTime,UserModeTime | ConvertTo-Json -Compress";
    const r = spawnSync('powershell', ['-NoProfile', '-NonInteractive', '-Command', script], { encoding: 'utf8', windowsHide: true, maxBuffer: 1 << 26 });
    if (r.status !== 0) throw new Error(`Get-CimInstance failed (exit ${r.status}): ${(r.stderr || '').trim().slice(0, 200)}`);
    const text = (r.stdout || '').trim();
    if (!text) return [];
    const j = JSON.parse(text);
    return (Array.isArray(j) ? j : [j]).map((p) => ({ pid: p.ProcessId, ppid: p.ParentProcessId, name: p.Name, cmd: p.CommandLine, memGb: Number(p.WorkingSetSize || 0) / 2 ** 30, exe: p.ExecutablePath,
      born: Number((/\d{12,}/.exec(String(p.CreationDate)) || [NaN])[0]), cpu: (Number(p.KernelModeTime || 0) + Number(p.UserModeTime || 0)) / 1e7 }));
  }
  const r = spawnSync('ps', ['-axo', 'pid=,ppid=,rss=,args='], { encoding: 'utf8', maxBuffer: 1 << 26 });
  if (r.status !== 0) throw new Error(`ps failed (exit ${r.status})`);
  return r.stdout.split('\n').map((l) => {
    const m = /^\s*(\d+)\s+(\d+)\s+(\d+)\s+(.*)$/.exec(l);
    return m ? { pid: Number(m[1]), ppid: Number(m[2]), name: /java/.test(m[4]) ? 'java' : /node/.test(m[4]) ? 'node' : 'other', cmd: m[4], memGb: Number(m[3]) / 2 ** 20 } : null;
  }).filter(Boolean);
}

// Locks with heldGb, the memory each one's server holds now.
const withHeld = (locks, processes) => locks.map((l) => Object.assign({}, l, { heldGb: l.build ? treeGb(processes, [l.borrower || l.toolPid, ...wrappers(l, processes).map((p) => p.pid)]) : heldGb(processes, l.serverPid) }));

// The same for the memory rule, where each test client's turn counts once, at what it asked for, less what its Java programs
// hold now. but: the turn that asks, whose own slots count as they are.
const memoryHolders = (locks, processes, but) => [
  ...withHeld(locks.filter((l) => !(l.whole && l.client) || l.whole === but), processes),
  ...clientTurns(locks).filter((l) => l.whole !== but).map((l) => ({ ...l, reserveGb: l.client.gb, heldGb: treeGb(processes, [l.toolPid]) })),
];

// The processes among and under these pids. One that is older than its parent is not its child: Windows gave the pid of
// its dead parent to another program.
function tree(processes, roots) {
  const seen = new Map(processes.filter((p) => roots.includes(p.pid)).map((p) => [p.pid, p]));
  for (let grew = true; grew;) {
    grew = false;
    for (const p of processes) {
      if (seen.has(p.pid) || !seen.has(p.ppid) || p.born < seen.get(p.ppid).born) continue;
      seen.set(p.pid, p);
      grew = true;
    }
  }
  return [...seen.values()];
}

// The memory the Java processes among them hold now.
const treeGb = (processes, roots) => tree(processes, roots).filter((p) => /java/i.test(p.name || '')).reduce((n, p) => n + (p.memGb || 0), 0);

// ---- a holder that hangs. On 2026-12-23 a test stood still from 22:54 to 01:55 and kept its build slot, and everyone
// waited. So each full look adds up the processor time of a holder's programs; one that has used next to none for IDLE_MS
// is named by `slots` and in what the waiters print. It is only named: ending it is up to the session it belongs to.
const IDLE_MS = 10 * 60000;
const IDLE_SHARE = 0.005; // of one processor: a Java program that hangs still ticks a little
const idleFile = (scratch) => path.join(slotsDir(scratch), 'idle.json');

// Gives each lock idleMs. Not a held server, a place, a whole turn or a series paused for the author's game, which may rightly do nothing.
function noteIdle(scratch, locks, processes, at) {
  const was = readLock(idleFile(scratch)) || {};
  const seen = {};
  for (const l of locks) {
    const roots = [l.borrower || l.toolPid, l.serverPid, ...wrappers(l, processes).map((p) => p.pid)];
    const its = tree(processes, roots);
    if (l.unreadable || l.command === 'hold' || l.place || l.paused || l.whole && !l.borrower || !its.length || its.some((p) => p.cpu === undefined)) continue;
    const cpu = its.reduce((n, p) => n + p.cpu, 0);
    const key = `${roots[0]} ${(l.borrowed || l).started}`;
    const w = was[l.slot];
    // A sum that fell: one of its programs has ended, so it goes on.
    const still = w && w.key === key && w.at <= at && cpu >= w.cpu && cpu - w.cpu <= 1 + IDLE_SHARE * (at - w.at) / 1000;
    seen[l.slot] = still ? w : { key, cpu, at };
    l.idleMs = at - seen[l.slot].at;
  }
  if (JSON.stringify(seen) !== JSON.stringify(was)) game.write(idleFile(scratch), seen);
  return locks;
}
const hangs = (l) => l.idleMs >= IDLE_MS;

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
  if (!p || (p.name && !/^(javaw?|node|cmd)(\.exe)?$/i.test(p.name))) return false; // another program that got the pid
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
  const ours = new Set([...locks.map((l) => l.serverPid).filter(Boolean), ...tree(processes, clientTurns(locks).map((l) => l.toolPid)).map((p) => p.pid)]); // what a test client's turn started counts with it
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
    if ((lock.whole || lock.series) && lent(lock, processes) && !runsAs(processes, lock.toolPid, isTool(lock)) && !newerThanList(file, listedAt)) {
      const own = handOver(lock); // its whole turn or series was killed, the run inside it was not
      fs.writeFileSync(file, `${JSON.stringify(own, null, 2)}\n`);
      out.push(own);
    } else if (lockAlive(lock, processes) || newerThanList(file, listedAt)) out.push(Object.assign({ slot }, lock));
    else {
      fs.rmSync(file, { force: true });
      log(`note: removed a stale lock on slot ${slot} (its ${lock.command || 'run'}, tool pid ${lock.toolPid}${lock.serverPid ? `, server pid ${lock.serverPid}` : ''}, since ${lock.started}, has ended)`);
    }
  }
  return noteIdle(scratch, out, processes, listedAt === undefined ? Date.now() : listedAt);
}

// Whether a run inside a whole turn or a series works in this slot now: its process, or the server it started, still runs.
const lent = (l, processes) => Boolean(l.borrower) && (processes ? processes.some((p) => p.pid === l.borrower) || runsAs(processes, l.serverPid, (c) => SERVER_ARGS.test(c)) : pidAlive(l.borrower) || pidAlive(l.serverPid));

// The lock of a run that outlives the whole turn or series it began in: its own from now on.
function handOver(l) {
  const { whole, client, collecting, ends, series, baseGb, until, paused, yields, ran, givesWay, borrower, borrowed, ...rest } = l;
  return Object.assign(rest, borrowed, { toolPid: borrower });
}

function describeLock(l) {
  if (l.unreadable) return `${l.slot}: being written`;
  const since = l.started ? l.started.replace(/^.*T(\d\d:\d\d).*$/, '$1 UTC') : '?';
  const until = l.until ? `, until ${l.until.replace(/^.*T(\d\d:\d\d).*$/, '$1 UTC')}` : '';
  return `${l.slot}: ${l.place ? 'place' : l.command || 'run'} by pid ${l.toolPid} since ${since}${l.what ? ` (${l.what}${l.whole && l.client ? `, ${gb(l.client.gb)}` : ''})` : ''}${until}${l.series && l.borrowed ? `, now: ${l.borrowed.what || l.borrowed.command}` : ''}${hangs(l) ? `, SEEMS TO HANG: no processor time for ${Math.round(l.idleMs / 60000)} min` : ''}`;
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
      // Windows answers EPERM for a moment while another process removes the file: retried as long as a held mutex is
      // (it ended a client run that had queued for 15 minutes, 2026-12-23).
      if (BUSY_CODES.includes(e.code) && now() - started <= 2 * MUTEX_STALE_MS) {
        spinWait(25);
        continue;
      }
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
    // Retried too: a mutex left behind would hold everyone up until it counts as stale.
    for (let tries = 0; tries < 40; tries++) {
      try {
        if (JSON.parse(fs.readFileSync(file, 'utf8')).mark === mark) fs.rmSync(file, { force: true });
        break;
      } catch (e) {
        if (!BUSY_CODES.includes(e.code)) break; // gone, or another's
        spinWait(25);
      }
    }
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
const ticketName = (kind, at, rest) => `${kind}-${String(at).padStart(15, '0')}-${rest}.json`;

// ---- an order, at the author's word: some tickets stand behind all others, whenever they came. The settings name a file,
// "order": "<path>", which holds { behind: ["<name>", ...], until: <ms>, or null for no end } (more in it is for people).
// A ticket stands behind if its `what` begins with one of the names, in capitals or not. No file, one that can't be read
// or a mark that has run out: the order of arrival.
//
// It is the time in the ticket's name that says so, later than any real one, since every copy of this tool goes by the
// names: if an old and a new copy disagreed about who is first, each could wait for the other for ever. So each waiter
// looks at the mark at every look and renames its own ticket when that has changed; one of an older copy keeps its place.
const FIRST_MS = 1e12; // taken off the time of a ticket that stands first: before every real one, and two such keep their order; put on one that stands behind
const BEHIND_FROM = 2.4e12; // no real ticket's time: the year 2046
const isBehind = (file) => ticketTime(file) >= BEHIND_FROM;
const arrival = (at) => (at >= BEHIND_FROM ? at - FIRST_MS : at); // when it came, wherever it stands

// What a slot is asked for goes by its own label and by that of the job of the lean line it belongs to, if any.
const labels = (want, env) => [want.what, env[LINE_ENV] && JSON.parse(env[LINE_ENV]).what];
function standsBehind(settings, whats, now) {
  if (typeof settings.order !== 'string' || !settings.order) return false;
  const mark = readTwice(path.resolve(path.dirname(settings.file), settings.order));
  if (!mark || !Array.isArray(mark.behind)) return false;
  if (mark.until !== null && !(typeof mark.until === 'number' && mark.until > now)) return false;
  const names = mark.behind.filter((n) => typeof n === 'string' && n.trim() !== '').map((n) => n.trim().toLowerCase());
  return whats.some((w) => names.some((n) => String(w || '').toLowerCase().startsWith(n)));
}

// A ticket's name where it came, or behind all others.
const placed = (ticket, behind) => ticket.replace(/-\d{15}-/, `-${String(arrival(ticketTime(ticket)) + (behind ? FIRST_MS : 0)).padStart(15, '0')}-`);

// Moves a waiting ticket to where the mark wants it now, and returns its name. Under the mutex, so that nobody who takes a
// slot just then misses it. One that isn't in the queue (it stood aside) only gets its name.
function keepPlace(scratch, ticket, behind, now = Date.now) {
  const to = placed(ticket, behind);
  if (to === ticket) return ticket;
  const at = (f) => path.join(queueDir(scratch), f);
  try {
    withMutex(scratch, () => fs.existsSync(at(ticket)) && fs.renameSync(at(ticket), at(to)), { now });
    return to;
  } catch (e) {
    if (!BUSY_CODES.includes(e.code)) throw e;
    return ticket; // someone reads it just now: the next look tries again
  }
}

// A ticket of an older copy knows fewer bare slots: the first two if it does not say how many (`slots`), only the first
// if it names no need either (before INF-4). While those are taken, a free one is no use to it, so nobody waits behind it.
function cannotUse(ticket, kind, locks) {
  if (kind !== 'bare') return false;
  const known = ticket.slots || (ticket.needGb ? 2 : 1);
  return known < BARE_SLOTS.length && BARE_SLOTS.slice(0, known).every((n) => locks.some((l) => l.slot === n));
}

// The server run a build gives way to: one that has waited longer, has a slot free, and would fit once the running
// builds have ended. One that lacks memory for another reason holds no build back.
function serverAhead({ scratch, settings, locks, procs, listedAt, since, freeGb, gentle }) {
  const servers = [...locks.filter((l) => !l.build), ...unmanagedServers(procs, locks)];
  const growing = servers.reduce((n, l) => n + Math.max(0, (l.reserveGb || 0) - (l.heldGb || 0)), 0);
  const without = freeGb - growing + locks.filter((l) => l.build).reduce((n, l) => n + (l.heldGb || 0), 0);
  for (const kind of ['pack', 'bare']) {
    if (slotNames(kind, settings).every((n) => locks.some((l) => l.slot === n))) continue;
    const next = queueEntries(scratch, kind, procs, listedAt).filter((e) => !cannotUse(e, kind, locks) && !(gentle && !smallTicket(e)))[0];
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

// What a slot's holder is counted at: its heap and what a server of its kind takes beside it, unless it says otherwise.
const reserveOf = (want) => (want.reserveGb === undefined ? want.heapGb + (want.kind === 'bare' ? BARE_NONHEAP_GB : NONHEAP_GB) : want.reserveGb);

// ---------------------------------------------------------------- taking a slot

// Takes a slot of this kind ('pack', 'bare' or 'build') for the caller's whole run, waiting its turn if none is free, and
// returns { slot, server, release }. want: { kind, command, heapGb, what, port }. opts: { scratch, wait (minutes),
// noWait }; want.client says that it starts a game client, whatever its label; want.besideGame lets it start while the author's game is open (a held server, --allow-client); want.ticketAt
// is when an earlier ticket came, for a run that comes back to where it stood in the line; want.keepFreeGb replaces
// KEEP_FREE_GB (a hold keeps its own spare); want.place ({ minutes }) holds the slot for a program that isn't ours (below, "a place"); want.series ({ minutes }) holds a bare one for many runs
// in a row (below, "a series"). deps.stopped() ends the wait when it answers true. deps (tests): processes, freemem,
// totalmem, now, sleep, log, pollMs, env, and manyRuns (one process stands in for several runs); and for the race tests' controls only, gapMs (a pause between looking and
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

// ---- working gently beside another heavy game (settings "otherGames": "gentle"; game-pause.js)
const SMALL_GB = 2.75; // a build or a bare server; more is much memory beside a game
const isSmall = (want, reserveGb) => reserveGb <= SMALL_GB && !want.client;
// A ticket of an older copy says nothing of it: that copy goes by its label, and holds itself back by it.
const smallTicket = (t) => (t.needGb || 0) <= SMALL_GB + KEEP_FREE_GB && !(t.client === undefined ? /\bclients?\b/i.test(t.what || '') : t.client);

// How another heavy game bears on work: { gentle, bars }, bars being why this work may not run now (standing's answer).
function bears(settings, s, small) {
  if (!s) return { gentle: false, bars: null };
  if (settings.otherGames === game.STILL) return { gentle: false, bars: s };
  return { gentle: s.open, bars: s.open && !small ? s : null };
}
const otherClock = (clock) => ({ ...clock, kind: game.OTHER });

// Gives this process and all it started the lowest priority, or the usual one again. A program started later inherits the
// lowest one on Windows.
function setGentle(on, root, processes = listProcesses) {
  const { PRIORITY_LOW, PRIORITY_NORMAL } = os.constants.priority;
  try {
    if ((os.getPriority(root) === PRIORITY_LOW) === on) return;
    for (const p of [{ pid: root }, ...tree(processes(), [root])]) {
      try {
        os.setPriority(p.pid, on ? PRIORITY_LOW : PRIORITY_NORMAL);
      } catch (e) {
        // ended meanwhile
      }
    }
  } catch (e) {
    // it has ended, or the list could not be read: the next look tries again
  }
}

// How many slots this process holds in a scratch folder.
const here = new Map();
const heldHere = (scratch) => here.get(scratch) || 0;

// ---- waiting quietly. A process list costs about 0.6 s of processor time (a PowerShell start, the WMI service, the virus
// scanner), and 20 waiters each making one every 5 s cost 2 processors (measured 2026-12-23, beside a timed flight). So a
// waiter that the files and a look at a few pids show to be waiting still makes none: behind an older waiter, with every
// slot held, in a held whole turn, or with too little free memory for it whatever runs. It never takes a slot on this alone, and a pid that Windows gave to another program
// can fool it only until its next full look (RECHECK_MS).

// The live whole turn whose locks stand in the slots: a held one, or with "collecting" one that still collects. beside: a
// test client's turn counts only while it collects, since this one may start beside it.
function turnStanding(scratch, alive, { collecting = false, but = null, beside = false } = {}) {
  for (const n of ALL_SLOTS) {
    const l = readLock(lockFile(scratch, n));
    if (l && l.whole && l.whole !== but && (collecting || !l.collecting) && !(beside && l.client && !l.collecting) && alive(l.toolPid)) return l;
  }
  return null;
}

// Whether an older ticket of this kind stands before this one, its program alive.
function olderTicket(scratch, kind, ticket, alive, skip = () => false) {
  return fs.readdirSync(queueDir(scratch)).some((f) => {
    if (!f.startsWith(`${kind}-`) || !f.endsWith('.json') || f >= ticket) return false;
    const e = readLock(path.join(queueDir(scratch), f));
    return Boolean(e) && alive(e.toolPid) && !skip(e);
  });
}

// How long a call waits unless told otherwise. A turn of the whole computer and the builds queued before one's own take
// over an hour together: at 60 minutes, at least six sessions lost their place in one day (2026-12-23).
const WAIT_MIN = 240;
// A whole turn and a series wait for a night's line, which is longer than that: one gave up unseen (2026-12-24).
const LONG_WAIT_MIN = 900;

// The exit code of a command whose wait ran out: no test failed (1), and nothing was refused or broken (2).
const GAVE_UP = 75;

// ahead: how many live tickets stand before this one, of its own kind or of whole turns (a turn waits for every kind).
function aheadOf(scratch, kind, ticket, alive) {
  const kinds = kind === 'whole' ? ['whole', 'pack', 'bare', 'build'] : [kind, 'whole'];
  const dir = queueDir(scratch);
  if (!fs.existsSync(dir)) return 0;
  return fs.readdirSync(dir).filter((f) => {
    if (!f.endsWith('.json') || !kinds.some((k) => f.startsWith(`${k}-`)) || f === ticket || ticketTime(f) > ticketTime(ticket)) return false;
    const e = readLock(path.join(dir, f));
    return Boolean(e) && alive(e.toolPid);
  }).length;
}

// The last line stands by itself in the message, so that every tool that prints the message ends with it.
// began: an earlier piece of the same command ran, so "never ran" would be untrue.
function gaveUp(why, { minutes, ahead, began }) {
  return Object.assign(new Error(`${why}\nGAVE UP: ${began ? 'not finished' : 'never ran'}, waited ${minutes} min, ${ahead} ahead`), { slotBusy: true, gaveUp: true, exit: GAVE_UP });
}

// A ticket says when its wait ends (`slots` shows it). Written anew when the wait has stood still for a game: beside the
// ticket and then moved over it, so that nobody reads half of it.
function moveGiveUp(ticketFile, at) {
  try {
    const t = readLock(ticketFile);
    if (!t) return;
    fs.writeFileSync(`${ticketFile}.new`, `${JSON.stringify({ ...t, givesUp: new Date(at).toISOString() })}\n`);
    fs.renameSync(`${ticketFile}.new`, ticketFile);
  } catch (e) {
    fs.rmSync(`${ticketFile}.new`, { force: true }); // someone reads it just now: only what `slots` shows is off
  }
}

// The process list for a waiter: null when it can't be had just now, so that one bad list doesn't end a wait of hours.
// The fifth in a row does, and so does the only one of a call that won't wait.
const LIST_TRIES = 5;
function steadyList(processes, log, waits) {
  let bad = 0;
  return () => {
    try {
      const list = processes();
      bad = 0;
      return list;
    } catch (e) {
      bad++;
      if (!waits || bad >= LIST_TRIES) throw e;
      log(`note: the list of processes could not be read (${e.message}); next try at the next look (${bad} of ${LIST_TRIES})`);
      return null;
    }
  };
}
const NO_LIST = { why: 'the list of processes could not be read' };

// A file that can't be read just now means a full look, not an error.
function orLook(plain) {
  try {
    return Boolean(plain());
  } catch (e) {
    return false;
  }
}

// Whether a run or build plainly waits still. behindWhole: its last full look put it behind a whole turn. beside: it is a
// build or a bare server that may start beside test clients.
function plainlyWaits({ scratch, kind, names, ticket, alive, behindWhole, passes, beside }) {
  const locks = names.map((n) => readLock(lockFile(scratch, n)));
  if (locks.every((l) => l && !(beside && l.whole && l.client) && (alive(l.toolPid) || alive(l.serverPid)))) return true;
  if (turnStanding(scratch, alive, { collecting: behindWhole, beside })) return true;
  return !passes && olderTicket(scratch, kind, ticket, alive, (e) => cannotUse(e, kind, locks.filter(Boolean)));
}

// As many series as may run at once do.
const seriesCrowded = (scratch, alive = pidAlive) => BARE_SLOTS.map((n) => readLock(lockFile(scratch, n))).filter((l) => l && l.series && [l.toolPid, l.borrower, l.serverPid].some((p) => p && alive(p))).length >= MAX_SERIES;

// The place a job of the lean line has waited for as a file: { at, leave }, or null. It counts once, for the first slot
// of its kind that the job asks for, in whichever of its programs. leave: its ticket goes, once this program's own stands.
function placeFromLine(kind, env) {
  if (!env[LINE_ENV]) return null;
  const l = JSON.parse(env[LINE_ENV]);
  if (l.kind !== kind) return null;
  try {
    fs.writeFileSync(l.claim, `${process.pid}\n`, { flag: 'wx' });
  } catch (e) {
    if (e.code === 'EEXIST') return null;
    throw e;
  }
  return { at: arrival(l.at), notAfter: Number(env[NOT_AFTER_ENV]) || Infinity, leave: () => fs.rmSync(l.ticket, { force: true }) };
}
const giveUpAt = (line, at) => new Date(Math.min(at, line ? line.notAfter : Infinity));
const clockOf = (at) => `${String(at.getHours()).padStart(2, '0')}:${String(at.getMinutes()).padStart(2, '0')}`;
// Looked at before each try, by the clock: time that the author's game took is not given back here.
function tooLate(line, { scratch, kind, ticket, alive, now, started }) {
  if (!line || now() < line.notAfter) return;
  const minutes = Math.round((now() - started) / 60000);
  throw gaveUp(`gave up waiting for ${kind === 'whole' ? 'the whole computer' : `a ${kind} slot`}: it may not start after ${clockOf(new Date(line.notAfter))} (--not-after)`, { minutes, ahead: aheadOf(scratch, kind, ticket, alive) });
}

// Yields the milliseconds to wait before it looks again; returns the slot.
function* slotSteps(opts, want, deps) {
  const scratch = opts.scratch;
  const turn = (deps.env || process.env)[WHOLE_ENV];
  if (turn && want.place) throw new Error('this already runs inside a whole turn, which leaves no place for another program');
  if (turn) {
    const borrowed = yield* borrowSteps(opts, want, deps, turn, 'whole');
    if (borrowed) return borrowed;
  }
  const series = (deps.env || process.env)[SERIES_ENV];
  if (want.series && (turn || series)) throw new Error('this already runs inside a series or a whole turn, whose slots its runs use: start them without another series');
  if (series && want.kind === 'bare') {
    const borrowed = yield* borrowSteps(opts, want, deps, series, 'series');
    if (borrowed) return borrowed;
  }
  const log = deps.log || ((s) => console.error(s));
  const now = deps.now || Date.now;
  const processes = deps.processes || listProcesses;
  const freemem = deps.freemem || (() => os.freemem() / 2 ** 30);
  const totalmem = deps.totalmem || (() => os.totalmem() / 2 ** 30);
  const waitMs = opts.noWait ? 0 : (opts.wait === undefined ? want.series ? LONG_WAIT_MIN : WAIT_MIN : opts.wait) * 60000;
  const reserveGb = reserveOf(want);
  const owner = want.tool ? { tool: want.tool } : {};
  // It could never start, and its ticket would hold up every pack run for its whole wait.
  if (want.place && reserveGb > totalmem() - KEEP_TOTAL_GB) throw new Error(`a place of ${gb(reserveGb)} can never fit: this machine has ${gb(totalmem())}, ${KEEP_TOTAL_GB} GB of it kept free of servers and places`);
  const settings = readSettings(scratch);
  const names = slotNames(want.kind, settings);
  fs.mkdirSync(queueDir(scratch), { recursive: true });
  const line = want.ticketAt ? null : placeFromLine(want.kind, deps.env || process.env);
  const came = want.ticketAt || line && line.at || now();
  const whats = labels(want, deps.env || process.env);
  let ticket = keepPlace(scratch, ticketName(want.kind, came, `${process.pid}-${Math.random().toString(36).slice(2, 8)}`), standsBehind(settings, whats, now()), now);
  let ticketFile = path.join(queueDir(scratch), ticket);
  // One exclusive create with its content: an empty ticket is left only by a run killed inside this call, and the
  // queue drops it after BROKEN_MS.
  const started = now();
  let stood = 0; // ms spent standing still for the author's game: an evening of it must not use up the wait
  const queueUp = () => {
    fs.writeFileSync(ticketFile, `${JSON.stringify({ toolPid: process.pid, ...owner, slots: names.length, needGb: reserveGb + (want.keepFreeGb === undefined ? KEEP_FREE_GB : want.keepFreeGb), what: want.what, client: Boolean(want.client), ...(want.short ? { short: want.short } : {}), ...(want.series ? { series: true, ...(want.series.id ? { away: true } : {}) } : {}), since: new Date(started).toISOString(), ...(waitMs > 0 ? { givesUp: giveUpAt(line, started + stood + waitMs).toISOString() } : {}) })}\n`, { flag: 'wx' });
    if (line) line.leave();
  };
  if (!want.place && !want.series) queueUp(); // these do so in their first look, unless they have to stand aside
  // As many series as may run at once do. One more stays out of the queue, or single runs would wait behind it (those of
  // older copies too, which know nothing of a series) while the slot kept for them is free.
  const crowded = () => Boolean(want.series) && seriesCrowded(scratch, alive);
  let lastWhy = '';
  let lastSaid = 0;
  const alive = deps.alive || pidAlive;
  const least = want.place ? 0 : reserveGb + (want.keepFreeGb === undefined ? KEEP_FREE_GB : want.keepFreeGb); // a place has more to look at than memory
  let full = null; // the last look with a process list: { at, why, behindWhole }
  const listed = steadyList(processes, log, waitMs > 0);
  const beside = Boolean(want.besideGame || (deps.env || process.env)[game.BESIDE_ENV]);
  const clock = { now, alive, quietMs: deps.quietMs };
  const small = isSmall(want, reserveGb);
  const lower = deps.setGentle || setGentle;
  let told = 0; // what of it the ticket counts
  const waited = () => now() - started - stood;
  try {
    for (;;) {
      tooLate(line, { scratch, kind: want.kind, ticket, alive, now, started });
      const mine = readSettings(scratch); // each time: the author may choose while it waits
      ticket = keepPlace(scratch, ticket, standsBehind(mine, whats, now()), now);
      ticketFile = path.join(queueDir(scratch), ticket);
      const besideClients = want.command !== 'hold' && besideAClient(mine, want.kind);
      const watchOther = mine.otherGames !== game.OFF;
      const g = game.standing(scratch, clock) || watchOther && bears(mine, game.standing(scratch, otherClock(clock)), small).bars;
      const stands = Boolean(g) && !g.due && !beside;
      const still = stands || full && now() - full.at < RECHECK_MS && waited() < waitMs && !deps.noQueue
        && (!want.place && !want.series || fs.existsSync(ticketFile) !== crowded()) // one that stood aside looks each time, to be back in the queue at once
        && (crowded() || freemem() < least - 1e-9 || orLook(() => plainlyWaits({ scratch, kind: want.kind, names, ticket, alive, behindWhole: full.behindWhole, passes: g && beside || want.short && shortDue(scratch, ticket, alive), beside: besideClients })));
      const listedAt = Date.now(); // files written after this may belong to processes the list misses
      const procs = still ? null : listed();
      const attempt = () => {
        const locks = liveLocks(scratch, procs, log, listedAt);
        const open = game.record(scratch, authorsGame(procs, locks), clock);
        if (open && !beside) return { why: open.why, game: true };
        const other = bears(mine, watchOther && game.record(scratch, game.otherGames(procs, mine), otherClock(clock)), small);
        if (other.bars && !beside) return { why: other.bars.why, game: true };
        const gentle = other.gentle && !beside;
        const passes = Boolean(open || other.bars && !other.gentle); // nobody who waits can start now, so what runs beside the game waits behind no one
        if (want.place) {
          const aside = placeMustWait({ scratch, ticket, locks, procs, listedAt, now, passes });
          if (aside) {
            fs.rmSync(ticketFile, { force: true });
            return { why: aside };
          }
          if (!fs.existsSync(ticketFile)) queueUp();
        }
        if (want.series) {
          const others = locks.filter((l) => l.series);
          if (others.length >= MAX_SERIES) {
            fs.rmSync(ticketFile, { force: true });
            return { why: `${MAX_SERIES} series run already, and the last bare slot is for single runs (${others.map(describeLock).join('; ')})` };
          }
          if (!fs.existsSync(ticketFile)) queueUp();
        }
        const queue = queueEntries(scratch, want.kind, procs, listedAt);
        const shorts = want.kind === 'build' ? shortsDue(scratch, queue, lastWholeEnd(scratch, locks, now)) : [];
        const due = shorts.some((e) => e.file === ticket);
        const before = (e) => (due ? shorts.includes(e) && arrival(ticketTime(e.file)) < arrival(ticketTime(ticket)) : e.file < ticket || shorts.includes(e));
        const ahead = deps.noQueue || passes ? [] : queue.filter((e) => e.file !== ticket && before(e) && !cannotUse(e, want.kind, locks)); // noQueue: the tests' control only
        const held = locks.filter((l) => names.includes(l.slot));
        const free = names.filter((n) => !locks.some((l) => l.slot === n));
        const shared = !free.length && besideClients ? spareOfClient(locks, names, procs) : null;
        if (!free.length && !shared) return { why: `every ${want.kind} slot is taken (${held.map(describeLock).join('; ')})${ahead.length ? `; ${ahead.length} run(s) ahead in the queue` : ''}` };
        if (ahead.length) return { why: `${ahead.length} run(s) ahead in the queue for a ${want.kind} slot (${ahead.map((e) => `pid ${e.toolPid}${e.what ? `, ${e.what}` : ''}`).join('; ')})` };
        // A held turn holds every slot, one it left unlocked too (a copy of this tool that knows fewer slots would).
        const whole = locks.find((l) => l.whole && !l.collecting && !(besideClients && l.client)) || !passes && wholeAhead({ scratch, ticket, locks, procs, listedAt, now, gentle, due });
        if (whole) return { behindWhole: true, why: `${whole.client ? 'a test client' : 'a whole-computer turn'} goes first (pid ${whole.toolPid}${whole.what ? `, ${whole.what}` : ''})` };
        const first = want.kind === 'build' && !due && serverAhead({ scratch, settings, locks: withHeld(locks, procs), procs, listedAt, since: ticketTime(ticket), freeGb: freemem(), gentle });
        if (first) return { why: `an older server run goes first (pid ${first.toolPid}${first.what ? `, ${first.what}` : ''})` };
        const mem = memoryVerdict({ reserveGb, locks: memoryHolders(locks, procs), unmanaged: unmanagedServers(procs, locks), freeGb: freemem(), totalGb: totalmem(), keepFreeGb: want.keepFreeGb, what: want.kind === 'build' ? 'build' : 'server' });
        if (!mem.ok) return { why: `memory: ${mem.why}${held.length ? `; held: ${held.map(describeLock).join('; ')}` : ''}` };
        if (deps.gapMs) spinWait(deps.gapMs); // tests: widen the window between looking and taking
        const slot = free[0] || shared;
        const at = now();
        const lock = { slot, command: want.command, what: want.what, toolPid: process.pid, ...owner, ...(want.kind === 'build' ? { build: true } : {}), serverPid: null, port: want.port || null, heapGb: want.heapGb, reserveGb, started: new Date(at).toISOString(), ...(want.place ? { place: true, until: new Date(at + want.place.minutes * 60000).toISOString() } : {}), ...(want.series ? { series: want.series.id || `${process.pid}-${Math.random().toString(36).slice(2, 10)}`, yields: true, baseGb: reserveGb, until: new Date(at + want.series.minutes * 60000).toISOString() } : {}), memory: mem.why };
        fs.writeFileSync(lockFile(scratch, slot), `${JSON.stringify(lock, null, 2)}\n`, { flag: deps.noExclusive || shared ? 'w' : 'wx' });
        if (due) countShort(scratch);
        return { slot, lock, mem, gentle, shared };
      };
      let got;
      try {
        got = stands ? { why: g.why, game: true } : still ? full : !procs ? NO_LIST : deps.noMutex ? attempt() : withMutex(scratch, attempt, { now });
      } catch (e) {
        if (e.code !== 'EEXIST') throw e;
        got = { why: 'another run took the slot at the same moment' };
      }
      if (procs) full = { at: now(), why: got.why, behindWhole: got.behindWhole };
      if (got.slot) {
        const server = slotServer(scratch, got.slot);
        const file = lockFile(scratch, got.slot);
        if (want.kind !== 'build' || now() - started > 1000) log(`slot ${got.slot} taken${now() - started > 1000 ? ` after waiting ${Math.round((now() - started) / 1000)} s` : ''} (memory: ${got.mem.why})`);
        if (got.gentle) lower(true, process.pid, () => procs);
        let released = false;
        here.set(scratch, heldHere(scratch) + 1);
        const release = () => {
          if (released) return;
          released = true;
          here.set(scratch, heldHere(scratch) - 1);
          const drop = () => {
            const l = readTwice(file);
            if (!l || l.toolPid !== process.pid || want.series && l.series !== got.lock.series) return;
            if (l.series && lent(l)) fs.writeFileSync(file, `${JSON.stringify(handOver(l), null, 2)}\n`); // the run in it goes on alone
            else if (!got.shared || !leaveToClient(scratch, got.slot, null, alive)) fs.rmSync(file, { force: true });
          };
          if (want.series || got.shared) withMutex(scratch, drop, { now });
          else drop();
        };
        const update = (fields) => {
          if (want.series) { // the run in it writes there too
            withMutex(scratch, () => {
              const l = readTwice(file);
              if (l && l.series === got.lock.series) fs.writeFileSync(file, `${JSON.stringify(Object.assign(l, fields), null, 2)}\n`);
            }, { now });
            return;
          }
          Object.assign(got.lock, fields);
          fs.writeFileSync(file, `${JSON.stringify(got.lock, null, 2)}\n`);
        };
        process.once('exit', release);
        const done = () => { release(); process.removeListener('exit', release); };
        return { slot: got.slot, server, lockFile: file, lock: got.lock, release: done, update, ticketAt: arrival(ticketTime(ticket)) };
      }
      // Holding one slot while waiting for another is how such programs block each other for good (2026-12-23).
      if (waitMs > 0 && !deps.manyRuns && heldHere(scratch)) throw Object.assign(new Error(`this process holds a slot already and would wait for another (${got.why}): to have the whole computer, use node tools/headless-test.js whole`), { slotBusy: true });
      if (deps.stopped && deps.stopped()) throw Object.assign(new Error(`stopped while it waited for a ${want.kind} slot`), { stopped: true });
      if (waitMs <= 0) throw Object.assign(new Error(`no ${want.kind} slot now (--no-wait): ${got.why}`), { slotBusy: true });
      if (waited() >= waitMs) throw gaveUp(`gave up waiting for a ${want.kind} slot after ${Math.round(waited() / 60000)} min (--wait): ${got.why}`, { minutes: Math.round(waited() / 60000), ahead: aheadOf(scratch, want.kind, ticket, alive), began: want.began });
      if (got.why !== lastWhy || now() - lastSaid >= 5 * 60000) {
        log(`waiting for a ${want.kind} slot (up to ${Math.round(waitMs / 60000)} min, ${Math.round((now() - started) / 1000)} s so far): ${got.why}`);
        lastWhy = got.why;
        lastSaid = now();
      }
      if (line) line.leave(); // one that stands aside has queued nothing
      const from = now();
      yield deps.pollMs || POLL_MS;
      if (got.game) stood += now() - from;
      else if (stood !== told) moveGiveUp(ticketFile, giveUpAt(line, started + (told = stood) + waitMs));
    }
  } finally {
    fs.rmSync(ticketFile, { force: true });
  }
}

// ---------------------------------------------------------------- the whole computer

// One turn with every slot, for work that must run with nothing beside it (a timed run, a scripted client, a quiet gap).
// Three scripts that each took the slots one by one jammed the machine on 2026-12-23: each held some and waited for the
// rest. The rules that prevent it:
//   - a taker has one ticket (queue/whole-*.json), and only the oldest one collects; the others hold nothing;
//   - runs and builds that queued before it, or that were waiting when the last whole turn ended, go first (goesBefore);
//     later ones wait until it has had its turn (wholeAhead). A series goes first only if it queued before it: five of
//     them, waiting since the last turn's end, kept a turn from its start and every build behind it idle (2026-12-24);
//   - one asked for with `first` (only at the author's word) stands before all of them: its ticket carries a time before
//     any other's, which older copies understand too, and nobody who only waits goes before it but a short build that is due;
//   - one that stands behind ("an order") gives back what it has collected while anyone who doesn't waits;
//   - while it collects it takes each slot that comes free, since older copies of this tool know nothing of its ticket
//     but do respect a lock. It gives them all back while a Minecraft client runs outside the slots, while a server is
//     held for a person (hold), or while a program
//     holds a slot and queues for another (an older script taking slots one by one);
//   - the locks' "started" is set on all of them together, once it holds everything.
// Older copies drop a lock whose process does not name headless-test.js, so acquireAll refuses to run in any other
// program: scripts go through `headless-test.js whole ... -- <command>`.

// ---- a client's turn (`headless-test.js client`): a test client that measures no time says how much memory it takes, and then
// a second one may run beside it. Nothing else does, save builds and bare servers if the settings say so ("clientBuilds", "clientServers").
//
// To an older copy of this tool it is a whole turn in every respect, so that none of them starts anything beside it: its ticket
// is a whole turn's, its locks say "whole", and while any client runs every slot is locked. The first client takes all the slots, as
// a whole turn does. The second takes over one of each kind from it, for what its own command starts. When either ends, the
// other gets its locks; when either is killed, the other takes them within a second (`keep`), and until then its own lock is
// a held turn's, behind which every copy since 2026-12-24 waits whatever slot is free.
//
// Only a client knows better, by "client" in the lock: { gb, folder }. It goes by the same line as whole turns, so it starts
// beside another one only when no turn, run or build that came before it waits, and one that came later goes before it if it
// was waiting when the last client ended, as between two whole turns. So clients that keep coming hold nobody up for long.
const besideAClient = (settings, kind) => kind === 'build' && settings.clientBuilds || kind === 'bare' && settings.clientServers;
const standsBeside = (settings, l) => !l.whole && besideAClient(settings, l.slot.replace(/-\d+$/, '')); // the same of one that runs
const clientTurns = (locks) => [...new Map(locks.filter((l) => l.whole && l.client && !l.collecting).map((l) => [l.whole, l])).values()];

const turnLock = ({ slot, what, whole, client, collecting, toolPid, started, ends }) => `${JSON.stringify({ slot, command: client ? 'client' : 'whole', what, whole, ...(client ? { client } : {}), collecting, toolPid, ...(/^build-/.test(slot) ? { build: true } : {}), serverPid: null, port: null, reserveGb: 0, started, ends }, null, 2)}\n`;

// A slot among these that a client's turn can spare: the last one that none of its own programs uses, if it keeps another.
function spareOfClient(locks, names, processes) {
  for (const t of clientTurns(locks)) {
    const idle = locks.filter((l) => l.whole === t.whole && names.includes(l.slot) && !(l.borrower && pidAlive(l.borrower)) && !lent(l, processes)).map((l) => l.slot).sort();
    if (idle.length > 1) return idle[idle.length - 1];
  }
  return null;
}

// How long nobody has touched mouse or keyboard, in milliseconds, or null if Windows doesn't say. What a remote control program
// passes on counts as touched; hidden clients, builds and scripts don't.
function unusedMs() {
  if (process.platform !== 'win32') return null;
  const code = 'using System; using System.Runtime.InteropServices; public static class LastInput { struct Info { public uint Size; public uint Time; } '
    + '[DllImport(~user32.dll~)] static extern bool GetLastInputInfo(ref Info i); '
    + 'public static long Ms() { Info i = new Info(); i.Size = 8; return GetLastInputInfo(ref i) ? (long)unchecked((uint)Environment.TickCount - i.Time) : -1; } }';
  const r = spawnSync('powershell', ['-NoProfile', '-NonInteractive', '-Command', `Add-Type -TypeDefinition ('${code}'.Replace('~', [string][char]34)); [LastInput]::Ms()`], { encoding: 'utf8', windowsHide: true, timeout: 15000 });
  const text = (r.stdout || '').trim();
  return r.status === 0 && /^\d+$/.test(text) ? Number(text) : null;
}
function awayMs(deps) {
  try {
    const ms = (deps.unusedMs || unusedMs)();
    return Number.isFinite(ms) ? ms : null;
  } catch (e) {
    return null;
  }
}
const inUse = (away) => `${KEEP_FREE_GB} GB stay free ${away === null ? 'since Windows does not say whether the PC is in use' : 'while the PC is in use'}`;

// For the holder of a client's turn: a question to ask every second, whether it has to end for want of memory. Only the younger of two
// does, once less than PAIR_LEAST_GB has been free for PAIR_SHORT_MS: the two fitted when it started, and something else came.
function memoryGuard(scratch, whole, deps = {}) {
  const freemem = deps.freemem || (() => os.freemem() / 2 ** 30);
  const now = deps.now || Date.now;
  let since = null;
  return () => {
    const free = freemem();
    const turns = free < PAIR_LEAST_GB ? clientTurns(locksNow(scratch)).filter((l) => l.whole === whole || (deps.alive || pidAlive)(l.toolPid)) : [];
    const age = (l) => `${l.started} ${l.whole}`;
    const me = turns.find((l) => l.whole === whole);
    if (!me || turns.length < 2 || turns.some((l) => age(l) > age(me))) {
      since = null;
      return '';
    }
    if (since === null) since = now();
    return now() - since >= PAIR_SHORT_MS ? `only ${gb(free)} free for ${PAIR_SHORT_MS / 1000} s beside another test client, and it is the younger one. That is no verdict on what it tested: start it again` : '';
  };
}

// Gives a slot to a client's turn that goes on, if there is one. Under the mutex.
function leaveToClient(scratch, slot, but, alive) {
  const heir = clientTurns(locksNow(scratch)).find((l) => l.whole !== but && alive(l.toolPid));
  if (heir) fs.writeFileSync(lockFile(scratch, slot), turnLock({ ...heir, slot }));
  return Boolean(heir);
}

// Why a client can't start beside those that run, or null.
function noRoom({ client, turns, others, settings, processes }) {
  const alone = others.find((l) => !(l.whole && l.client && !l.collecting) && !standsBeside(settings, l));
  if (alone) return `still running: ${describeLock(alone)}`;
  const server = unmanagedServers(processes, others)[0];
  if (server) return `still running: a NeoForge server outside the slots, pid ${server.pid}`;
  const who = turns.map((t) => `pid ${t.toolPid}${t.what ? `, ${t.what}` : ''}`).join('; ');
  if (turns.length >= clientsAtOnce(settings)) return `${turns.length === 1 ? 'a test client runs' : `${turns.length} test clients run`}, and no more may at once (${who})`;
  const same = turns.find((t) => t.client.folder === client.folder);
  return same ? `another test client plays in the same folder (pid ${same.toolPid}): ${client.folder}` : null;
}

// For a script that starts a test client, and refuses to beside another one: gives a question, is this pid the neighbour's that
// the line knows? That is all that runs under the other client's turn. In a whole turn, or in none, there is no neighbour. A
// command line is no proof: Sodium writes over it in a running game. Nor is a number alone: a program born after the turn began
// only got the number of one that was killed. The author's game is a javaw.exe, which every script
// asks for by itself. It throws if Windows gives no list: no answer is not a yes.
function neighbours(scratch = path.join(os.homedir(), 'faetouched-headless'), deps = {}) {
  const env = deps.env || process.env;
  const processes = deps.processes || listProcesses;
  let known = new Set(); // the list is taken only for a pid that isn't known yet, so a guard may ask every few seconds
  let of = '';
  return (pid) => {
    if (!env[CLIENT_ENV]) return false;
    const turns = clientTurns(locksNow(scratch)).filter((l) => l.whole !== env[WHOLE_ENV] && (deps.alive || pidAlive)(l.toolPid));
    const now = turns.map((l) => l.whole).join();
    if (now !== of) known = new Set();
    of = now;
    if (turns.length && !known.has(pid)) {
      const list = processes();
      const roots = turns.filter((l) => !list.some((p) => p.pid === l.toolPid && p.born > Date.parse(l.started))).map((l) => l.toolPid);
      known = new Set(tree(list, roots).map((p) => p.pid));
    }
    return known.has(pid);
  };
}

// Minecraft clients that no slot's holder started, by command line.
function clientsOutside(processes, locks) {
  const holders = new Set(locks.map((l) => l.toolPid).filter(Boolean));
  return processes.filter((p) => /java/i.test(p.name || '') && CLIENT_LINE.test(String(p.cmd || '')) && !startedUnder(processes, p.pid, holders));
}

// The author's game among them: Prism starts it, as javaw.exe with its own launcher class. Our test clients are java.exe,
// so one that outlives its slot, or was cut loose from it, never holds everything up (a reviewer, 2026-12-23).
const PRISM_LINE = /NewLaunch\.jar|org\.prismlauncher\./i;
const authorsGame = (processes, locks) => clientsOutside(processes, locks).filter((p) => /javaw/i.test(p.name || '') || PRISM_LINE.test(p.cmd));
const locksNow = (scratch) => ALL_SLOTS.map((n) => readTwice(lockFile(scratch, n))).filter((l) => l && !l.unreadable);

// For work that runs already: why it should pause for the author's game, or null. Cheap (game-pause.js, `look`).
// deps.small: beside another heavy game this work may go on gently; then its programs (those under deps.root, or this
// process) get the lowest priority, and the usual one back afterwards.
function gameLook(scratch, deps = {}) {
  if ((deps.env || process.env)[game.BESIDE_ENV] || !fs.existsSync(path.join(scratch, SCRATCH_MARKER))) return null;
  const clients = () => authorsGame((deps.processes || listProcesses)(), locksNow(scratch));
  const clock = { now: deps.now, alive: deps.alive, quietMs: deps.quietMs };
  const s = game.look(scratch, { ...clock, clients, javaw: deps.javaw });
  if (s) return s;
  const settings = readSettings(scratch);
  const lower = (on) => (deps.setGentle || setGentle)(on, deps.root || process.pid, deps.processes);
  if (settings.otherGames === game.OFF) return null;
  const other = game.look(scratch, { ...otherClock(clock), clients: () => game.otherGames((deps.processes || listProcesses)(), settings), javaw: deps.heavy || game.heavyPids, lookMs: game.OTHER_LOOK_MS });
  const { gentle, bars } = bears(settings, other, deps.small);
  if (settings.otherGames === game.GENTLE) lower(gentle);
  return bars;
}

// Whether a process is one of these pids or runs somewhere under one of them.
function startedUnder(processes, pid, pids) {
  for (let at = pid, steps = 0; Number.isInteger(at) && at > 0 && steps < 50; steps++) {
    if (pids.has(at)) return true;
    const p = processes.find((x) => x.pid === at);
    at = p ? p.ppid : null;
  }
  return false;
}

const plainTickets = (scratch, processes, listedAt) => ['pack', 'bare', 'build'].flatMap((k) => queueEntries(scratch, k, processes, listedAt));

// The tickets of programs that hold a slot, or run under one that does, and queue for another.
function partHolders(tickets, locks, processes) {
  const holders = new Set(locks.filter((l) => !l.whole).map((l) => l.toolPid).filter(Boolean));
  return tickets.filter((t) => startedUnder(processes, t.toolPid, holders));
}

// When the last whole turn ended, in ms (0: none). A turn whose process died wrote no end: it ended when that is noticed.
function lastWholeEnd(scratch, locks, now) {
  const file = path.join(slotsDir(scratch), WHOLE_LAST);
  const last = readTwice(file);
  if (!last || last.unreadable) return 0;
  if (last.ended) return last.ended;
  if (locks.some((l) => l.whole === last.id)) return last.between || 0; // between: a client ended, and this one beside it goes on
  const ended = now();
  fs.writeFileSync(file, `${JSON.stringify({ id: last.id, ended })}\n`);
  return ended;
}

// ---- a short build, at the author's word (2027-01-02): one that says it takes at most SHORT_BUILD_MINUTES ("short" in its ticket,
// kept by limitBuild) and has waited GAP_WAIT_MS when a whole turn ends goes next: before every waiting whole turn, one with
// `first` too, before the other builds and older servers, and also if it stands behind ("an order"). As many as there are build
// slots may, then nobody more until the next whole turn has ended: how many did stands as "gap" beside that end.
const SHORT_BUILD_MINUTES = 3;
const GAP_WAIT_MS = 15 * 60000;
const isShort = (minutes) => minutes > 0 && minutes <= SHORT_BUILD_MINUTES;

// Those of these tickets that go next, oldest first.
function shortsDue(scratch, tickets, lastEnd) {
  const due = lastEnd ? tickets.filter((t) => t.file.startsWith('build-') && isShort(t.short) && arrival(ticketTime(t.file)) <= lastEnd - GAP_WAIT_MS) : [];
  if (!due.length) return due;
  const { gap = 0 } = readTwice(path.join(slotsDir(scratch), WHOLE_LAST)) || {};
  return due.sort((a, b) => arrival(ticketTime(a.file)) - arrival(ticketTime(b.file))).slice(0, Math.max(0, BUILD_SLOTS.length - gap));
}
function countShort(scratch) {
  const file = path.join(slotsDir(scratch), WHOLE_LAST);
  const last = readTwice(file);
  if (last && !last.unreadable) fs.writeFileSync(file, `${JSON.stringify({ ...last, gap: (last.gap || 0) + 1 })}\n`);
}
// The same for one that waits, from the files alone.
function shortDue(scratch, ticket, alive = pidAlive) {
  const last = readLock(path.join(slotsDir(scratch), WHOLE_LAST)) || {};
  const dir = queueDir(scratch);
  const tickets = fs.readdirSync(dir).filter((f) => f.startsWith('build-') && f.endsWith('.json')).map((f) => ({ ...readLock(path.join(dir, f)), file: f })).filter((t) => t.file === ticket || alive(t.toolPid));
  return shortsDue(scratch, tickets, last.ended || last.between).some((t) => t.file === ticket);
}

// A held server is up for hours, for a person, and a place for another program: a whole turn waits for either to end
// without holding anything up.
const isHold = (l) => l.command === 'hold';

// Of two that stand behind, one that waited when the last turn ended goes first too, as of any other two.
const goesBefore = (ticketFile, wholeFile, lastEnd) => ticketTime(ticketFile) < Math.max(ticketTime(wholeFile), lastEnd + (isBehind(wholeFile) ? FIRST_MS : 0));

// The whole turn a run or build waits behind, or null. No ticket: one that is asked for only now.
function wholeAhead({ scratch, ticket, locks, procs, listedAt, now, gentle, due }) {
  const front = queueEntries(scratch, 'whole', procs, listedAt).filter((e) => !gentle || e.pauses)[0];
  if (!front) return null;
  if (partHolders([{ toolPid: process.pid }], locks, procs).length) return null; // it runs under a slot's holder, who waits for it
  if (locks.some((l) => l.whole && l.whole === front.id)) return front; // it has begun to collect
  if (due) return null;
  if (clientsOutside(procs, locks).length || locks.some(isHold)) return null; // it can't start now, so nothing waits for it
  return ticket && !front.first && goesBefore(ticket, front.file, lastWholeEnd(scratch, locks, now)) ? null : front;
}

// ---- a place (`headless-test.js place`): one pack slot for a program that isn't ours, beside our builds and servers.
// Its lock says command "hold", so a whole turn of an older copy of this tool, too, waits for it without taking the free
// slots; "place" tells it from a held server. It counts at its whole reserve all along: nothing here knows which
// processes are that program's, so what it already uses is counted a second time through the free memory.

// Why a place must stay out of the queue for now, or null: a ticket that can't be served would hold up the runs behind
// it. It keeps its ticket's time, so it comes back to where it stood.
function placeMustWait({ scratch, ticket, locks, procs, listedAt, now, passes }) {
  if (passes) return null; // beside the author's game, at their word
  const clients = [...clientsOutside(procs, []), ...procs.filter((p) => /java/i.test(p.name || '') && !p.cmd)]; // one that can't be read may be the game
  if (clients.length) return `a Minecraft client runs, or a Java program that can't be told from one (pid ${clients.map((p) => p.pid).join(', ')})`;
  // Behind an older whole turn, even while another place or a hold keeps that from starting: else places could follow
  // each other for ever and it would never have its turn.
  const front = locks.some(isHold) && queueEntries(scratch, 'whole', procs, listedAt)[0];
  if (front && (front.first || !goesBefore(ticket, front.file, lastWholeEnd(scratch, locks, now)))) return `a whole-computer turn goes first (pid ${front.toolPid}${front.what ? `, ${front.what}` : ''})`;
  return null;
}

const SHORT_MS = 3 * 60000;
const SHORT_GAP_MS = 30000;

// Takes every slot for the caller, waiting its turn, and returns { id, slots, since, release, update }. opts: { scratch, wait
// (minutes, default LONG_WAIT_MIN), noWait }; want: { what, minutes, first, pauses } (minutes: how long it may hold them,
// for `slots` to show; first: it stands
// before everyone who waits; pauses: its command stops between small pieces, so it may
// work gently beside another heavy game; client: { gb, folder }, "a client's turn" above: then keep() is to be called every second). deps (tests): as for acquireSlot, and commandLine; stopped() ends
// the wait when it answers true.
async function acquireAll(opts, want, deps = {}) {
  const scratch = opts.scratch;
  const log = deps.log || ((s) => console.error(s));
  const now = deps.now || Date.now;
  const sleep = deps.sleep || ((ms) => new Promise((r) => setTimeout(r, ms)));
  const processes = deps.processes || listProcesses;
  const freemem = deps.freemem || (() => os.freemem() / 2 ** 30);
  const totalmem = deps.totalmem || (() => os.totalmem() / 2 ** 30);
  if (!TOOL_LINE.test(deps.commandLine || process.argv.join(' '))) throw new Error('the whole computer is taken with: node tools/headless-test.js whole --what "<why>" --minutes <n> -- <command> (older copies of the tool drop the locks of any other program)');
  if ((deps.env || process.env)[WHOLE_ENV]) throw new Error('this already runs inside a whole turn: a second one would wait for the first for ever');
  if ((deps.env || process.env)[SERIES_ENV]) throw new Error('this runs inside a series, whose slot a whole turn would wait for for ever');
  if (!deps.manyRuns && heldHere(scratch)) throw new Error('this process already holds a slot: let it go before taking the whole computer');
  const client = want.client;
  if (client && client.gb > totalmem() - KEEP_TOTAL_GB) throw new Error(`a test client of ${gb(client.gb)} can never fit: this machine has ${gb(totalmem())}, ${KEEP_TOTAL_GB} GB of it kept free of servers and clients`);
  const waitMs = opts.noWait ? 0 : (opts.wait === undefined ? LONG_WAIT_MIN : opts.wait) * 60000;
  const names = ALL_SLOTS; // whatever the cap
  fs.mkdirSync(queueDir(scratch), { recursive: true });
  const id = `${process.pid}-${Math.random().toString(36).slice(2, 10)}`;
  const line = want.first ? null : placeFromLine('whole', deps.env || process.env);
  const whats = labels(want, deps.env || process.env);
  const seat = (name, settings) => (want.first ? name : keepPlace(scratch, name, standsBehind(settings, whats, now()), now));
  let ticket = seat(ticketName('whole', line ? line.at : now() - (want.first ? FIRST_MS : 0), id), readSettings(scratch));
  let ticketFile = path.join(queueDir(scratch), ticket);
  const lastFile = path.join(slotsDir(scratch), WHOLE_LAST);
  const giveBack = () => {
    for (const n of names) {
      const l = readTwice(lockFile(scratch, n));
      if (!l || l.whole !== id) continue;
      if (lent(l)) fs.writeFileSync(lockFile(scratch, n), `${JSON.stringify(handOver(l), null, 2)}\n`);
      else if (!client || l.collecting || !leaveToClient(scratch, n, id, clock.alive)) fs.rmSync(lockFile(scratch, n), { force: true });
    }
  };
  const lockText = (slot, started, collecting, ends) => turnLock({ slot, what: want.what, whole: id, client, collecting, toolPid: process.pid, started, ends });
  // Since when each waiting run has lacked memory, by ticket, over looks that follow each other closely.
  let short = new Map();
  let shortSeen = 0;
  // Whether a run would lack memory even with every server and build ended, and has for SHORT_MS. A game that is just
  // closing still holds its memory: judged by one look, that let a turn follow a turn past everyone who waited.
  const cannotFit = (t, most) => {
    if (!(t.needGb > most)) {
      short.delete(t.file);
      return false;
    }
    if (!short.has(t.file)) short.set(t.file, now());
    return waitMs <= 0 || t.needGb > totalmem() || now() - short.get(t.file) >= SHORT_MS;
  };
  const beside = Boolean((deps.env || process.env)[game.BESIDE_ENV]);
  const clock = { now, alive: deps.alive || pidAlive, quietMs: deps.quietMs };
  let stood = 0; // as in slotSteps
  let told = 0;
  const queueUp = () => fs.writeFileSync(ticketFile, `${JSON.stringify({ id, toolPid: process.pid, what: want.what, ...(client ? { client } : {}), ...(want.pauses ? { pauses: true } : {}), ...(want.first ? { first: true } : {}), since: new Date(started).toISOString(), ...(waitMs > 0 ? { givesUp: giveUpAt(line, started + stood + waitMs).toISOString() } : {}) })}\n`, { flag: 'wx' });
  // A client that lacks memory which no run of ours holds steps out of the queue after SHORT_MS, or it would hold up everybody for
  // its whole wait. It keeps its ticket's time, so it comes back to where it stood.
  const needs = client ? client.gb + KEEP_FREE_GB : 0;
  let lacksSince = null;
  let aside = false;
  let inUseUntil = 0; // before then nobody can have been away for long enough, so Windows is not asked again
  const attempt = (procs, listedAt) => {
    const locks = liveLocks(scratch, procs, log, listedAt);
    const others = locks.filter((l) => l.whole !== id);
    const stop = (why) => {
      giveBack();
      return { why };
    };
    const theirs = authorsGame(procs, locks);
    const open = game.record(scratch, theirs, clock);
    const mine = readSettings(scratch);
    const other = bears(mine, mine.otherGames !== game.OFF && game.record(scratch, game.otherGames(procs, mine), otherClock(clock)), want.pauses);
    const gentle = other.gentle && !beside;
    const passes = Boolean(open || other.bars && !other.gentle) && beside; // as in slotSteps: nobody who waits can start now
    // All there would be with every server, build and other client ended.
    const most = freemem() + [...memoryHolders(others, procs), ...unmanagedServers(procs, locks)].reduce((n, l) => n + (l.heldGb || 0), 0);
    const lacks = () => {
      if (lacksSince === null) lacksSince = now();
      if (now() - lacksSince >= SHORT_MS) {
        aside = true;
        fs.rmSync(ticketFile, { force: true });
      }
      return stop(`memory: ${gb(most)} would be free with everything of ours ended: a ${gb(client.gb)} test client wants ${gb(needs)} (${KEEP_FREE_GB} GB left over)`);
    };
    if (aside && needs > most) return lacks();
    if (aside) {
      queueUp();
      aside = false;
      lacksSince = null;
    }
    const ahead = queueEntries(scratch, 'whole', procs, listedAt).filter((e) => e.file < ticket && (!gentle || e.pauses));
    if (ahead.length && !passes) return stop(`${ahead.length} whole turn(s) ahead in the queue (${ahead.map((e) => `pid ${e.toolPid}${e.what ? `, ${e.what}` : ''}`).join('; ')})`);
    if (open && !passes) return { ...stop(open.why), game: true };
    if (other.bars && !beside) return { ...stop(other.bars.why), game: true };
    const clients = clientsOutside(procs, locks).filter((p) => !theirs.includes(p));
    if (clients.length) return stop(`a test client runs outside the slots (pid ${clients.map((p) => p.pid).join(', ')})`);
    const hold = others.find(isHold);
    if (hold) return stop(`a ${hold.place ? 'place is held for another program' : 'held server is up'} (${describeLock(hold)})`);
    const waiting = plainTickets(scratch, procs, listedAt);
    const part = partHolders(waiting, others, procs);
    if (part.length) return stop(`pid ${part[0].toolPid} holds a slot and waits for another${part[0].what ? ` (${part[0].what})` : ''}: it goes first`);
    const lastEnd = lastWholeEnd(scratch, locks, now);
    // Once it has begun to collect, nobody goes before it any more: one of them could be waiting for a slot it holds. Only
    // one that stands behind gives its slots back then, for those who don't.
    // Nor does one that would lack memory even with every server and build ended: it could hold up the machine for its whole wait.
    if (now() - shortSeen > SHORT_GAP_MS) short = new Map();
    shortSeen = now();
    const collects = others.length < locks.length;
    const due = shortsDue(scratch, waiting, lastEnd);
    const first = passes ? [] : waiting.filter((t) => (!collects || isBehind(ticket) && !isBehind(t.file)) && (due.includes(t) || !want.first && goesBefore(t.file, ticket, t.series ? 0 : lastEnd)) && !(gentle && !smallTicket(t)) && !cannotFit(t, most));
    if (first.length) return stop(`${first.length} waiting run(s) or build(s) go first (${first.map((t) => `pid ${t.toolPid}${t.what ? `, ${t.what}` : ''}`).join('; ')})`);
    const since = new Date(now()).toISOString();
    const ends = want.minutes ? new Date(now() + want.minutes * 60000).toISOString() : undefined; // not `until`, which a slot's row shows
    if (client && needs > most) return lacks();
    lacksSince = null;
    const turns = client ? clientTurns(others) : [];
    if (turns.length) {
      const why = noRoom({ client, turns, others, settings: mine, processes: procs });
      if (why) return stop(why);
      const room = { reserveGb: client.gb, locks: memoryHolders(others, procs), unmanaged: unmanagedServers(procs, locks), freeGb: freemem(), totalGb: totalmem(), what: 'test client' };
      let mem = memoryVerdict(room);
      if (!mem.ok && mine.tightPairs) { // asked only when the answer decides
        const tight = memoryVerdict({ ...room, keepFreeGb: PAIR_KEEP_FREE_GB });
        if (tight.ok) {
          const away = now() < inUseUntil ? 0 : awayMs(deps);
          if (away >= UNUSED_MS) mem = tight;
          else {
            if (now() >= inUseUntil) inUseUntil = now() + (away === null ? 60000 : UNUSED_MS - away);
            mem.why += `: ${inUse(away)}`;
          }
        }
      }
      if (!mem.ok) return stop(`memory: ${mem.why}`); // the other one ends within its minutes, so the ticket stays
      const spare = [slotNames('pack', mine), BARE_SLOTS, BUILD_SLOTS].map((kind) => spareOfClient(others, kind, procs));
      if (!spare.every(Boolean)) return stop(`the other test client uses too many slots just now (pid ${turns.map((t) => t.toolPid).join(', ')})`);
      for (const n of spare) fs.writeFileSync(lockFile(scratch, n), lockText(n, since, false, ends));
      return { since, ends };
    }
    const turn = others.find((l) => l.whole);
    const busy = [...others.filter((l) => !l.whole || l === turn).map(describeLock), ...unmanagedServers(procs, locks).map((u) => `a NeoForge server outside the slots, pid ${u.pid}`)];
    if (busy.length && waitMs <= 0) return { why: `still running: ${busy.join('; ')}` };
    for (const n of names.filter((x) => !locks.some((l) => l.slot === x))) {
      try {
        fs.writeFileSync(lockFile(scratch, n), lockText(n, new Date(now()).toISOString(), true), { flag: 'wx' });
      } catch (e) {
        if (e.code !== 'EEXIST') throw e;
        busy.push(`${n}: taken at the same moment`);
      }
    }
    if (busy.length) return { why: `still running: ${busy.join('; ')}` };
    fs.writeFileSync(lastFile, `${JSON.stringify({ id })}\n`);
    for (const n of names) fs.writeFileSync(lockFile(scratch, n), lockText(n, since, false, ends));
    return { since, ends };
  };

  const started = now();
  let held = false;
  let lastWhy = '';
  let lastSaid = 0;
  const cleanUp = () => {
    try {
      const other = client && clientTurns(locksNow(scratch)).find((l) => l.whole !== id && clock.alive(l.toolPid));
      if (held) fs.writeFileSync(lastFile, `${JSON.stringify(other ? { id: other.whole, between: now() } : { id, ended: now() })}\n`);
    } catch (e) {
      log(`note: ${WHOLE_LAST} could not be written (${e.message}): the next look at the slots notes the end instead`);
    }
    held = false;
    try {
      withMutex(scratch, giveBack, { now });
    } catch (e) {
      giveBack();
    }
    fs.rmSync(ticketFile, { force: true });
  };
  process.once('exit', cleanUp);
  const release = () => {
    process.removeListener('exit', cleanUp);
    cleanUp();
  };
  // For a client: takes what another client left that was killed, and any slot that stands free, so that all stay locked.
  const keep = () => {
    if (!client || !held) return;
    const left = () => names.filter((n) => {
      const l = readLock(lockFile(scratch, n));
      return !l || l.whole && l.client && !l.collecting && l.whole !== id && !clock.alive(l.toolPid) && !lent(l);
    });
    if (!left().length) return;
    withMutex(scratch, () => {
      for (const n of left()) {
        if (fs.existsSync(lockFile(scratch, n))) fs.writeFileSync(lastFile, `${JSON.stringify({ id, between: now() })}\n`);
        fs.writeFileSync(lockFile(scratch, n), lockText(n, held.since, false, held.ends));
      }
    }, { now });
  };
  const update = (fields) => withMutex(scratch, () => { // a run in the turn writes there too
    for (const n of names) {
      const l = readTwice(lockFile(scratch, n));
      if (l && l.whole === id) fs.writeFileSync(lockFile(scratch, n), `${JSON.stringify(Object.assign(l, fields), null, 2)}\n`);
    }
  }, { now });
  try {
    queueUp();
    if (line) line.leave();
    // Quiet as a run is: behind an older taker or in another's turn, while it holds nothing itself.
    const alive = deps.alive || pidAlive;
    const holdsNone = () => !names.some((n) => (readLock(lockFile(scratch, n)) || {}).whole === id);
    // Whatever can let a client in must show here too: else it is seen only at the next full look, minutes later.
    const fits = () => freemem() >= needs || readSettings(scratch).tightPairs && freemem() >= client.gb + PAIR_KEEP_FREE_GB && now() >= inUseUntil;
    const mayJoin = () => Boolean(client) && fits() && clientTurns(locksNow(scratch)).length < clientsAtOnce(readSettings(scratch));
    const plainly = () => (olderTicket(scratch, 'whole', ticket, alive) || turnStanding(scratch, alive, { but: id, beside: mayJoin() }) || aside && freemem() < needs) && holdsNone();
    let full = null;
    const listed = steadyList(processes, log, waitMs > 0);
    for (;;) {
      tooLate(line, { scratch, kind: 'whole', ticket, alive, now, started });
      const mine = readSettings(scratch);
      ticket = seat(ticket, mine);
      ticketFile = path.join(queueDir(scratch), ticket);
      const g = game.standing(scratch, clock) || mine.otherGames !== game.OFF && bears(mine, game.standing(scratch, otherClock(clock)), want.pauses).bars;
      const stands = Boolean(g) && !g.due && !beside && holdsNone(); // one that has begun to collect gives its slots back first
      const still = stands || full && now() - full.at < RECHECK_MS && now() - started - stood < waitMs && !(g && beside) && orLook(plainly);
      const listedAt = Date.now();
      const procs = still ? null : listed();
      const got = stands ? { why: g.why, game: true } : still ? full : !procs ? NO_LIST : withMutex(scratch, () => attempt(procs, listedAt), { now });
      if (procs) full = { at: now(), why: got.why };
      if (got.since) {
        held = got;
        fs.rmSync(ticketFile, { force: true });
        return { id, slots: names, since: got.since, release, update, keep };
      }
      const its = client ? 'a test client\'s turn' : 'the whole computer';
      if (deps.stopped && deps.stopped()) throw Object.assign(new Error(`stopped while it waited for ${its}`), { stopped: true });
      if (waitMs <= 0) throw Object.assign(new Error(`${its} is not free now (--no-wait): ${got.why}`), { slotBusy: true });
      if (now() - started - stood >= waitMs) {
        const minutes = Math.round((now() - started - stood) / 60000);
        throw gaveUp(`gave up waiting for ${its} after ${minutes} min (--wait): ${got.why}`, { minutes, ahead: aheadOf(scratch, 'whole', ticket, alive) });
      }
      if (got.why !== lastWhy || now() - lastSaid >= 5 * 60000) {
        log(`waiting for ${its} (up to ${Math.round(waitMs / 60000)} min, ${Math.round((now() - started) / 1000)} s so far): ${got.why}`);
        lastWhy = got.why;
        lastSaid = now();
      }
      const from = now();
      await sleep(deps.pollMs || POLL_MS);
      if (got.game) stood += now() - from;
      else if (stood !== told) moveGiveUp(ticketFile, giveUpAt(line, started + (told = stood) + waitMs));
    }
  } catch (e) {
    release();
    throw e;
  }
}

// ---- a series (`headless-test.js series`): one bare slot, kept for many short runs in a row, since each planted fault that
// queued by itself waited behind every whole turn. Its lock is a bare run's to everyone else, older copies of this tool
// too: it counts at its reserve in the memory rule even between two runs, a whole turn waits for it, and one that waits
// lets no new series start (its ticket is a bare run's). At most MAX_SERIES at once.
//
// It gives way (2026-12-24): when a whole turn has begun to collect and nothing but series keeps it waiting, the next run in
// the series starts no server but marks the lock (givesWay). The holder then lets the slot go, queues anew behind that
// turn, and comes back under the same id; its runs wait meanwhile, told by series-<id>.away.json that it will. So no
// server is cut short, and a turn only ever starts sooner. Each time it has a slot at least one run goes first, so it
// always gets on. A series of an older copy ("yields" is missing) does not give way, and then neither do the others.
const awayFile = (scratch, id) => path.join(slotsDir(scratch), `series-${id}.away.json`);
const turnWants = (locks, procs) => locks.some((l) => l.whole && l.collecting) && locks.every((l) => l.whole && l.collecting || l.yields) && !unmanagedServers(procs, locks).length;

// For the holder of a series: whether a run in it has asked to give way; and letting the slot go for that.
const asksToGiveWay = (handle) => {
  const l = readTwice(handle.lockFile);
  return Boolean(l) && l.series === handle.lock.series && Boolean(l.givesWay) && !l.borrower;
};
function giveWay(scratch, handle) {
  const file = awayFile(scratch, handle.lock.series);
  game.write(file, { toolPid: process.pid, since: new Date().toISOString() }); // before the lock goes: its runs must see one of the two
  handle.release();
  return () => fs.rmSync(file, { force: true });
}

// A run started by the command of a whole turn works in one of that turn's slots (nothing else could be free), and a bare
// run started by a series' command in its slot, one after another. by: 'whole' or 'series'. Returns
// null once that is over: the run then queues like any other.
function* borrowSteps(opts, want, deps, id, by) {
  const scratch = opts.scratch;
  const log = deps.log || ((s) => console.error(s));
  const now = deps.now || Date.now;
  const waitMs = opts.noWait ? 0 : (opts.wait === undefined ? WAIT_MIN : opts.wait) * 60000;
  const reserveGb = reserveOf(want);
  const names = slotNames(want.kind, readSettings(scratch));
  const its = by === 'whole' ? 'this whole turn' : 'this series';
  // A turn answers for the author's game itself; in a series each run does, as it does alone.
  const minds = by === 'series' && !want.besideGame;
  let stood = 0;
  const started = now();
  let said = '';
  // Quiet as outside a turn: while every slot of its kind in this turn is in use, or too little memory is free.
  const alive = deps.alive || pidAlive;
  const least = reserveGb + (want.keepFreeGb === undefined ? KEEP_FREE_GB : want.keepFreeGb);
  const plainly = () => {
    const turn = names.map((n) => readLock(lockFile(scratch, n))).filter((l) => l && l[by] === id);
    return turn.length > 0 && ((deps.freemem || (() => os.freemem() / 2 ** 30))() < least - 1e-9 || turn.every((l) => alive(l.borrower) || alive(l.serverPid)));
  };
  const awayNow = () => {
    const a = readTwice(awayFile(scratch, id));
    return a && (a.unreadable || alive(a.toolPid)) ? a : null;
  };
  let full = null;
  const listed = steadyList(deps.processes || listProcesses, log, waitMs > 0);
  for (;;) {
    let from = now();
    const stop = minds && gameLook(scratch, { ...deps, small: isSmall(want, reserveGb) });
    const still = stop || full && now() - full.at < RECHECK_MS && now() - started - stood < waitMs && orLook(() => plainly() || full.away && awayNow() && !names.some((n) => (readLock(lockFile(scratch, n)) || {})[by] === id));
    const listedAt = Date.now();
    const procs = still ? null : listed();
    const got = stop ? { why: stop.why, game: true } : still ? full : !procs ? NO_LIST : withMutex(scratch, () => {
      const locks = liveLocks(scratch, procs, log, listedAt);
      const turn = names.map((n) => locks.find((l) => l.slot === n)).filter((l) => l && l[by] === id);
      if (!turn.length) {
        const gone = by === 'series' && awayNow();
        return gone && (gone.unreadable || runsAs(procs, gone.toolPid, isTool(gone))) ? { why: 'the series gave way to a whole turn and comes back after it', game: true, away: true } : { over: true };
      }
      const lock = turn.find((l) => !(l.borrower && pidAlive(l.borrower)) && !lent(l, procs));
      if (!lock) return { why: `every ${want.kind} slot of ${its} is in use` };
      if (lock.yields && waitMs > 0 && (lock.givesWay || lock.ran && turnWants(locks, procs))) {
        if (!lock.givesWay) fs.writeFileSync(lockFile(scratch, lock.slot), `${JSON.stringify(Object.assign({}, lock, { idleMs: undefined, givesWay: new Date(now()).toISOString() }), null, 2)}\n`);
        return { why: 'the series gives way to a whole turn', game: true };
      }
      const mem = memoryVerdict({
        reserveGb,
        locks: memoryHolders(locks.filter((l) => l !== lock), procs, id),
        unmanaged: unmanagedServers(procs, locks),
        freeGb: (deps.freemem || (() => os.freemem() / 2 ** 30))(),
        totalGb: (deps.totalmem || (() => os.totalmem() / 2 ** 30))(),
        keepFreeGb: want.keepFreeGb,
      });
      if (!mem.ok) return { why: `memory: ${mem.why}` };
      const taken = Object.assign({}, lock, { idleMs: undefined, borrower: process.pid, borrowed: { command: want.command, what: want.what, started: new Date(now()).toISOString(), ...(want.tool ? { tool: want.tool } : {}) }, serverPid: null, heapGb: want.heapGb, reserveGb, port: want.port || null });
      fs.writeFileSync(lockFile(scratch, lock.slot), `${JSON.stringify(taken, null, 2)}\n`);
      return { lock: taken, mem };
    }, { now });
    if (procs) full = { at: now(), ...got };
    if (got.over) return null;
    if (got.lock) {
      const file = lockFile(scratch, got.lock.slot);
      if (want.kind !== 'build') log(`slot ${got.lock.slot} taken inside ${its} (memory: ${got.mem.why})`);
      // Changes the lock as it now stands: the turn may have ended meanwhile and left the lock to this run.
      const change = (inTurn, alone) => withMutex(scratch, () => {
        const l = readTwice(file);
        if (l && l[by] === id && l.borrower === process.pid) fs.writeFileSync(file, `${JSON.stringify(Object.assign(l, inTurn), null, 2)}\n`);
        else if (l && !l[by] && l.toolPid === process.pid) {
          if (alone) fs.writeFileSync(file, `${JSON.stringify(Object.assign(l, alone), null, 2)}\n`);
          else fs.rmSync(file, { force: true });
        }
      }, { now });
      const update = (fields) => change(fields, fields);
      const free = () => change({ ...(by === 'series' ? { ran: true } : {}), borrower: null, borrowed: undefined, serverPid: null, heapGb: undefined, reserveGb: got.lock.baseGb || 0, port: null }, null);
      process.once('exit', free);
      const release = () => {
        process.removeListener('exit', free);
        free();
      };
      return { slot: got.lock.slot, server: slotServer(scratch, got.lock.slot), lockFile: file, lock: got.lock, update, release };
    }
    if (got.game) { // the look itself too: on a busy computer it takes seconds
      const at = now();
      stood += at - from;
      from = at;
    }
    if (now() - started - stood >= waitMs) {
      const why = `no ${want.kind} slot inside ${its}: ${got.why}`;
      if (waitMs <= 0) throw Object.assign(new Error(why), { slotBusy: true });
      throw gaveUp(why, { minutes: Math.round((now() - started - stood) / 60000), ahead: 0, began: want.began });
    }
    if (got.why !== said) {
      log(`waiting for a ${want.kind} slot inside ${its}: ${got.why}`);
      said = got.why;
    }
    yield deps.pollMs || POLL_MS;
    if (got.game) stood += now() - from;
  }
}

// ---------------------------------------------------------------- builds

// Runs fn (one Gradle call) while holding a build slot, waiting up to WAIT_MIN for one. fn gets the arguments to add to
// Gradle's, which mark it as this slot's. Nothing is taken where no test
// server was ever set up (CI, a contributor's clone), or inside a tool that holds a build slot already.
// deps.keep: for a tool that runs many short builds in a row (a mutant set). It keeps its slot from one call to the next
// until KEEP_MS have passed, about what one full build takes, and queues again then. With a place in the queue for each
// 15-second build, 47 of them waited 20 minutes each (2026-12-23). The slot goes when the process ends.
const KEEP_MS = 4 * 60000;
// deps.minutes: how long one call may take; then its Gradle (or, without one, all that it has
// started) is ended and the result says timedOut. The call blocks this
// process, so a small helper of its own keeps the time (limitMain). A mutant set gives each piece PIECE_MINUTES.
// At most SHORT_BUILD_MINUTES, from deps.minutes or BUILD_MINUTES_ENV, make it a short build: it may go between two whole turns, and
// at its limit all that it has started ends, and the tool itself if it still holds the slot. Not with deps.keep, which holds on.
const BUILD_MINUTES = 60;
const PIECE_MINUTES = 15;
const LIMIT_ARG = '--end-build-after';
const overText = (minutes) => `ENDED BY THE LINE: the ${Number(minutes)} min that this build had stated are over. That is no verdict on what it built or tested: start it again with more time, or without stated minutes`;
function limitBuild(scratch, slot, minutes, short) {
  const child = spawn(process.execPath, [__filename, LIMIT_ARG, String(minutes * 60000), String(process.pid), slot, scratch, ...(short ? [String(short)] : [])], { stdio: ['ignore', 'ignore', 'inherit'], windowsHide: true });
  child.on('error', (e) => console.error(`note: this build has no time limit (${e.message})`));
  child.unref();
  return () => child.kill();
}

// What the limit ends: the Gradle that carries this slot's mark and runs under this tool, with all that it started; the tool
// itself then goes on and can say what failed. Without one, all that the call has started: a script held its slot past its
// limit in a PowerShell, which carries no mark, and two whole turns lost their time (2026-12-25). What the tool had started
// before the call is older than the helper (pid me) and is left alone, and so is the lean line's runner, which serves everyone.
function pastLimit(procs, { tool, slot, me, short }) {
  const gradle = tree(procs, wrappers({ build: true, slot }, tree(procs, [tool])).map((p) => p.pid));
  if (gradle.length && !short) return { what: `the Gradle in ${slot}`, its: gradle };
  const helper = procs.find((p) => p.pid === me);
  const begun = procs.filter((p) => p.ppid === tool && p.pid !== me && !(helper && p.born < helper.born)).map((p) => p.pid);
  const runner = new Set(tree(procs, procs.filter((p) => /line\.js"?\s+runner\b/.test(String(p.cmd || ''))).map((p) => p.pid)).map((p) => p.pid));
  return { what: `what pid ${tool} had started in ${slot}`, its: [...new Set([...gradle, ...tree(procs, begun).filter((p) => !runner.has(p.pid))])] };
}

// The helper: keeps the priority beside another heavy game, and ends the call at its limit.
function limitMain([ms, tool, slot, scratch, short]) {
  const end = Date.now() + Number(ms);
  let ended = false;
  setInterval(() => {
    if (!pidAlive(Number(tool))) process.exit();
    if (Date.now() < end) return gameLook(scratch, { small: true, root: Number(tool) }); // for the priority: a build finishes in any case
    const procs = listProcesses();
    const { what, its } = pastLimit(procs, { tool: Number(tool), slot, me: process.pid, short });
    const itself = short && (ended || !its.length); // a short build's tool that does not let go though its programs have ended
    const limit = `time limit of ${Math.round(Number(ms) / 6000) / 10} min`;
    if (itself) console.error(overText(short));
    else if (its.length) console.error(`ended after its ${limit}: ${what}, ${its.length} process(es): ${its.map((p) => `${p.name} ${p.pid}`).join(', ')}`);
    else console.error(`the ${limit} is over, and nothing is left to end: pid ${tool} itself works on and still holds ${slot}`);
    for (const p of itself ? [...its, { pid: Number(tool) }] : its) {
      try {
        process.kill(p.pid, 'SIGKILL');
      } catch (e) {
        if (e.code !== 'ESRCH') console.error(`note: pid ${p.pid} could not be ended (${e.message})`);
      }
    }
    if (!short || itself) process.exit();
    ended = true;
  }, Math.min(5000, Number(ms)));
}
// Between two calls it also pauses for the author's game: it gives its slot back, so that a server the author holds has the
// memory, and queues at its old place in the line for the rest of its time.
let kept = null; // { slot, until, scratch }
let began = false; // whether this process has had a slot already: a mutant set that gives up later did run in part
function dropKept() {
  const k = kept;
  kept = null;
  if (k) k.slot.release();
}
function withBuildSlot(what, fn, deps = {}) {
  const env = deps.env || process.env;
  const scratch = deps.scratch || path.join(os.homedir(), 'faetouched-headless');
  const before = env[BUILD_ENV];
  // "whole" is there for older copies of the tool, which can't use a turn's slots: this one takes one of them properly.
  if ((before && !(before === 'whole' && env[WHOLE_ENV])) || !fs.existsSync(path.join(scratch, SCRATCH_MARKER))) return fn(BUILD_SLOTS.includes(before) ? [`-D${BUILD_MARKER}=${before}`] : []);
  const tool = path.basename(process.argv[1] || 'node');
  const now = deps.now || Date.now;
  const stated = deps.minutes || !deps.keep && Number(env[BUILD_MINUTES_ENV]) || 0;
  const short = !deps.keep && isShort(stated) ? stated : undefined;
  if (kept && (kept.scratch !== scratch || now() >= kept.until)) dropKept();
  let back = null; // { ticketAt, left }
  const turn = env[WHOLE_ENV]; // a whole turn answers for all that runs in it (headless-test.js)
  const stop = kept && !turn && gameLook(scratch, { ...deps, small: true });
  if (stop) {
    (deps.log || console.error)(`paused before ${what}: ${stop.why}`);
    back = { ticketAt: kept.slot.ticketAt, left: kept.until - now() };
    dropKept();
  }
  if (!kept) {
    const slot = acquireSlotSync({ scratch, wait: deps.wait }, { kind: 'build', command: 'build', reserveGb: BUILD_RESERVE_GB, keepFreeGb: BUILD_KEEP_FREE_GB, tool, what, began, short, ...(back ? { ticketAt: back.ticketAt } : {}) }, deps);
    began = true;
    kept = { slot, scratch, until: now() + (back ? back.left : KEEP_MS) };
    process.removeListener('exit', dropKept);
    process.once('exit', dropKept);
  }
  const { slot } = kept;
  let done = false;
  env[BUILD_ENV] = slot.slot;
  const minutes = stated || BUILD_MINUTES;
  const from = Date.now();
  const inTime = limitBuild(scratch, slot.slot, minutes, short);
  let passed = false;
  try {
    if (!turn) slot.update({ until: new Date(now() + minutes * 60000).toISOString() }); // for `slots` alone: a turn that waits can see who is late
  } catch (e) {
    // someone reads the lock just now
  }
  try {
    const result = fn([`-D${BUILD_MARKER}=${slot.slot}`]);
    done = true;
    passed = Boolean(result) && result.status === 0;
    if (result && (result.status || result.signal) && Date.now() - from >= minutes * 60000) result.timedOut = true;
    return result;
  } finally {
    inTime();
    if (short && !passed && Date.now() - from >= minutes * 60000) process.once('exit', () => fs.writeSync(2, `${overText(short)}\n`)); // after all that the tool still says
    if (before) env[BUILD_ENV] = before;
    else delete env[BUILD_ENV];
    if (!deps.keep || !done || now() >= kept.until) dropKept();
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

// Scripts outside this repository read some of these words, and the name FAETOUCHED_WHOLE_TURN: a change breaks them unseen.
// tools/test-headless-whole.js names them ("the words that scripts outside this repository read").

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
  L.push(`pack slots: ${settings.packSlots} of ${MAX_PACK_SLOTS}${settings.given ? ` (set in ${settings.file})` : ' (the default; cap with: node tools/headless-test.js slots --pack-slots <1-3>)'}; bare slots: ${BARE_SLOTS.length}; build slots: ${BUILD_SLOTS.length}; test clients at once: ${clientsAtOnce(settings)}${settings.clientBuilds ? ', with builds beside them' : ''}${settings.clientServers ? ', with bare servers beside them' : ''}`);
  for (const n of [...slotNames('pack', settings), ...BARE_SLOTS, ...BUILD_SLOTS]) {
    const l = locks.find((x) => x.slot === n);
    L.push(`  ${n.padEnd(7)} ${l ? describeLock(l).replace(/^[^:]+: /, '') : 'free'}`);
  }
  for (const l of locks.filter((x) => /^pack-/.test(x.slot) && !slotNames('pack', settings).includes(x.slot))) L.push(`  ${l.slot.padEnd(7)} ${describeLock(l).replace(/^[^:]+: /, '')} (above the cap: it finishes, no new run takes it)`);
  for (const u of unmanaged) L.push(`  other NeoForge server pid ${u.pid}, counted at ${gb(u.reserveGb)} (an older copy of the tool, or started by hand)`);
  const theirs = authorsGame(procs, locks);
  const open = game.record(scratch, theirs, { alive: deps.alive, now: deps.now, quietMs: deps.quietMs });
  for (const p of clientsOutside(procs, locks).filter((c) => !theirs.includes(c))) L.push(`  a test client runs outside the slots: pid ${p.pid} (no whole turn or place starts beside it)`);
  // Whoever holds a slot and waits for a whole turn to end waits for ever: the turn waits for that slot (2026-12-25).
  const turn = locks.find((l) => l.whole && l.collecting) || queueEntries(scratch, 'whole', procs, listedAt)[0];
  if (turn) {
    const at = (deps.now || Date.now)();
    const its = `the ${turn.client ? 'test client' : 'whole turn'} of pid ${turn.toolPid}${turn.what ? ` (${turn.what})` : ''}`;
    const over = (l) => Math.floor((at - Date.parse(l.until)) / 60000);
    for (const l of locks.filter((x) => !x.whole && x.until && over(x) >= 1)) L.unshift(`PAST ITS TIME by ${over(l)} min, and ${its} waits for it: ${describeLock(l)}. If it is yours, end it; if not, tell its session`);
    for (const l of locks.filter((x) => !x.whole && x.toolPid && startedUnder(procs, deps.pid || process.pid, new Set([x.toolPid])))) L.unshift(`A WHOLE TURN WAITS FOR YOU: ${its} can't begin while you hold ${l.slot} (pid ${l.toolPid}). Finish and let the slot go; never wait in it for the turn to end`);
  }
  for (const l of locks.filter(hangs)) L.unshift(`SEEMS TO HANG: ${describeLock(l)}. If it is yours, look at it and end it; if not, tell its session`);
  const others = game.otherGames(procs, settings);
  const other = bears(settings, settings.otherGames !== game.OFF && game.record(scratch, others, otherClock({ alive: deps.alive, now: deps.now, quietMs: deps.quietMs })), false);
  if (settings.otherGames === game.OFF && others.length) L.unshift(`another heavy game is open (${others.map((p) => `${p.name}, pid ${p.pid}`).join('; ')}): nothing is done about it (--other-games is off)`);
  if (other.gentle) L.unshift(`WORKING GENTLY: ${other.bars.why.replace(/: nothing starts.*/, '')}: builds and bare servers at the lowest priority; no client, no whole turn, nothing over ${SMALL_GB} GB`);
  else if (other.bars && !open) L.unshift(`EVERYTHING STANDS STILL: ${other.bars.why}`);
  if (open) L.unshift(`EVERYTHING STANDS STILL: ${open.why}`);
  const still = open || other.bars && !other.gentle;
  const time = (deps.now || Date.now)();
  const clock = (iso) => iso.replace(/^.*T(\d\d:\d\d).*$/, '$1 UTC');
  const until = (e) => (!e.givesUp ? 'gives up: not known (an older copy)' : `gives up ${e.givesUp.replace(/^.*T(\d\d:\d\d).*$/, '$1 UTC')}, in ${Math.max(0, Math.round((Date.parse(e.givesUp) - time) / 60000))} min`);
  const shorts = shortsDue(scratch, queueEntries(scratch, 'build', procs, listedAt), lastWholeEnd(scratch, locks, () => time));
  const shortText = (e) => {
    const from = arrival(ticketTime(e.file)) + GAP_WAIT_MS;
    return `, a short build (${e.short} min) that goes ${shorts.some((x) => x.file === e.file) ? 'next, before every whole turn' : `next when a whole turn ends${time < from ? ` after ${clock(new Date(from).toISOString())}` : ''}`}`;
  };
  if (still) L.push('  the waits below stand still too: each gives up later by as long as this lasts');
  for (const k of ['whole', 'pack', 'bare', 'build']) {
    const all = queueEntries(scratch, k, procs, listedAt);
    const q = k === 'whole' ? all.filter((e) => !e.client) : all;
    const c = all.filter((e) => !q.includes(e));
    if (c.length) L.push(`  waiting as a test client: ${c.map((e) => `pid ${e.toolPid}${e.what ? ` (${e.what}, ${gb(e.client.gb)})` : ''}, ${until(e)}`).join('; ')}`);
    if (q.length) L.push(`  waiting for ${k === 'whole' ? 'the whole computer' : `a ${k} slot`}: ${q.map((e) => `pid ${e.toolPid}${e.what ? ` (${e.what})` : ''}${e.first ? ', FIRST IN THE LINE at the author\'s word' : ''}${e.away ? ', a series that gave way to a whole turn' : ''}${k === 'build' && isShort(e.short) ? shortText(e) : ''}, ${until(e)}`).join('; ')}`);
  }
  const soon = still ? 'would have the memory, once things go on' : 'may start now';
  // Why one asked for now would wait whatever the memory: slotSteps' own questions, in its order. A session read "a new
  // build may start now" in another's whole turn, and three light tests ran into measurements (2026-12-30).
  const held = locks.find((l) => l.whole && !l.collecting && !l.client);
  const clients = clientTurns(locks);
  const till = (l) => (!l.ends ? `since ${clock(l.started)}` : Date.parse(l.ends) > time ? `until ${clock(l.ends)} at the latest` : `past its time, ${clock(l.ends)}`);
  const heldTill = held && till(held);
  const clientsRun = `${clients.length === 1 ? 'a test client runs' : `${clients.length} test clients run`} (${clients.map((l) => `pid ${l.toolPid} ${till(l)}`).join('; ')})`;
  const mustWait = (kind) => {
    if (still) return null;
    if (held) return kind === 'build' ? `the whole computer is held ${heldTill}. Start nothing beside it, not even a light test` : `the whole computer is held by pid ${held.toolPid} ${heldTill}${held.what ? ` (${held.what})` : ''}`;
    const besideClients = besideAClient(settings, kind);
    if (clients.length && kind !== 'client' && !besideClients) return `${clientsRun}. Start nothing beside ${clients.length === 1 ? 'it' : 'them'} but a second test client`;
    const first = wholeAhead({ scratch, ticket: null, locks, procs, listedAt, now: () => time, gentle: other.gentle });
    if (first) return `${first.client ? 'a test client' : 'a whole-computer turn'} goes first (pid ${first.toolPid}${first.what ? `, ${first.what}` : ''})`;
    if (kind === 'client') {
      if (clients.length >= clientsAtOnce(settings)) return `${clientsRun}, and no more may at once`;
      const busy = locks.find((l) => !(l.whole && l.client) && !(clients.length && standsBeside(settings, l)));
      return busy ? `still running: ${describeLock(busy)}` : null;
    }
    if (slotNames(kind, settings).every((n) => locks.some((l) => l.slot === n)) && !(besideClients && spareOfClient(locks, BUILD_SLOTS, procs))) return `every ${kind} slot is taken`;
    const ahead = queueEntries(scratch, kind, procs, listedAt).filter((e) => !cannotUse(e, kind, locks)).length;
    if (ahead) return `${ahead} run(s) ahead in the queue for a ${kind} slot`;
    const server = kind === 'build' && serverAhead({ scratch, settings, locks: withHeld(locks, procs), procs, listedAt, since: time, freeGb, gentle: other.gentle });
    return server ? `an older server run goes first (pid ${server.toolPid}${server.what ? `, ${server.what}` : ''})` : null;
  };
  const verdict = (why, mem) => (why ? `would wait: ${why}` : mem.ok ? soon : `would wait: ${mem.why}`);
  const holders = memoryHolders(locks, procs);
  const next = memoryVerdict({ reserveGb: 6 + NONHEAP_GB, locks: holders, unmanaged, freeGb, totalGb });
  const sum = (of) => [...holders, ...unmanaged].reduce((n, l) => n + of(l), 0);
  const clientWaits = mustWait('client');
  const away = clients.length && !clientWaits && !still && settings.tightPairs ? awayMs(deps) : 0;
  const keep = away >= UNUSED_MS ? PAIR_KEEP_FREE_GB : KEEP_FREE_GB;
  const room = Math.floor(10 * Math.min(freeGb - keep - sum((l) => Math.max(0, (l.reserveGb || 0) - (l.heldGb || 0))), totalGb - KEEP_TOTAL_GB - sum((l) => l.reserveGb || 0))) / 10;
  L.push(`a new test client ${other.gentle && !held ? 'waits for the game to close' : `${verdict(clientWaits, { ok: room > 0, why: `no memory to spare (${clients.length && settings.tightPairs && keep === KEEP_FREE_GB ? inUse(away) : `${keep} GB stay free`})` })}${room > 0 && !clientWaits && !still ? `, with up to ${gb(room)}` : ''}`}`);
  L.push(`memory: ${gb(freeGb)} free of ${gb(totalGb)}; a new 6 GB pack run ${other.gentle && !held ? 'waits for the game to close' : verdict(mustWait('pack'), next)}`);
  const build = memoryVerdict({ reserveGb: BUILD_RESERVE_GB, locks: holders, unmanaged, freeGb, totalGb, keepFreeGb: BUILD_KEEP_FREE_GB, what: 'build' });
  L.push(`a new build ${verdict(mustWait('build'), build)}`);
  return L.join('\n');
}

module.exports = {
  LINE_ENV, NOT_AFTER_ENV, BUILD_MINUTES_ENV, SHORT_BUILD_MINUTES, GAP_WAIT_MS, isShort, shortDue, clockOf, ticketTime, ticketName, standsBehind, placed, keepPlace, pidAlive, olderTicket, cannotUse, seriesCrowded,
  BARE_SLOTS, BUILD_SLOTS, BUILD_RESERVE_GB, BUILD_KEEP_FREE_GB, NONHEAP_GB, BARE_NONHEAP_GB, ALL_SLOTS, KEEP_TOTAL_GB, KEEP_FREE_GB, PAIR_KEEP_FREE_GB, UNUSED_MS, PAIR_LEAST_GB, PAIR_SHORT_MS, unusedMs, memoryGuard, BROKEN_MS, RECHECK_MS, MAX_PACK_SLOTS, SLOT_MARKER, SLOT_PORTS, POLL_MS,
  readSettings, writeSettings, slotNames, listProcesses, heldGb, runsAs, lockAlive, xmxGb, unmanagedServers, liveLocks, LIST_TRIES, PS_UTF8, WAIT_MIN, LONG_WAIT_MIN, GAVE_UP, SHORT_MS,
  asksToGiveWay, giveWay, awayFile,
  authorsGame, locksNow, gameLook, setGentle, SMALL_GB, describeLock, withMutex, takeOverMutex, queueEntries, memoryVerdict, acquireAll, clientsOutside, neighbours, clientTurns, WHOLE_ENV, CLIENT_ENV, SERIES_ENV, MAX_SERIES, BUILD_ENV, acquireSlot, acquireSlotSync, withBuildSlot, pastLimit, KEEP_MS, PIECE_MINUTES, IDLE_MS, tree, treeGb, prepareSlotFolder, slotServer, lockFile, status,
};

if (require.main === module) {
  if (process.argv[2] === LIMIT_ARG) limitMain(process.argv.slice(3));
  else {
    console.error('nothing to run here: the slots are shown by node tools/headless-test.js slots');
    process.exitCode = 2;
  }
}
