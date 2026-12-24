// Everything of ours stands still while the author's game is open (their word, 2026-12-23): from about 4 busy processor
// threads beside it, new land begins to hitch. tools/headless-slots.js and headless-test.js ask here.
//
// "The author's game" is a Minecraft client that Prism started (headless-slots.js, authorsGame), so a hidden test client
// is not one. One look finds it and writes slots/game.json; from then on every waiter only asks whether that
// pid still lives, which costs nothing:
//   { pid, since, checked }     it is open; `checked` is the last full look, repeated by one waiter every RECHECK_MS,
//                               since Windows gives a closed game's pid to other programs
//   { pid, since, closed }      it closed then (or that was noticed then); nothing starts for QUIET_MS, so that a game
//                               that is only started again isn't met by eight builds
// slots/game-look.json          the last cheap look for a game that opens beside running work: { at, others }, `others`
//                               being javaw processes already known to be something else.
// slots/game-other.json, game-other-look.json   the same two for another heavy game (kind 'other' below), which counts only
//                               once the author has chosen what it does: settings.json, "otherGames".
'use strict';
const fs = require('fs');
const path = require('path');
const { spawnSync } = require('child_process');

// LOOK_MS: all tools together look this often at most. GRACE_MS: what runs when the game opens may still end by itself this
// long. QUIET_MS: see `closed` above. The variable is for the tests only.
const [LOOK_MS, GRACE_MS, QUIET_MS] = (process.env.FAETOUCHED_GAME_TIMES || '10000,120000,300000').split(',').map(Number);
const RECHECK_MS = 5 * 60000;
const BESIDE_ENV = 'FAETOUCHED_BESIDE_GAME'; // set to a reason, only at the author's word: this work runs beside the game

// ---- another heavy game (the author, 2026-12-23: Path of Exile 2 beside a test that used the whole processor).
// OFF: nothing is done, and nothing looks for one. STILL: as for Minecraft. GENTLE: small work goes on at the lowest
// priority; whatever needs much memory, a client or a whole turn waits.
const [OFF, GENTLE, STILL] = ['off', 'gentle', 'still'];
const OTHER = 'other';
const OTHER_LOOK_MS = 3 * LOOK_MS;
const HEAVY_GB = 1;
const LIBRARY = /[\\/](steamapps[\\/]common|Epic Games|GOG Galaxy[\\/]Games|GOG Games|XboxGames|Riot Games|EA Games|Ubisoft Game Launcher[\\/]games|Grinding Gear Games)[\\/]([^\\/]+)[\\/]/i;
// In those folders and no game being played. Hardspace: Shipbreaker is what the ShipCoop test runs start.
const NO_GAME = /^(wallpaper_engine|SteamVR|Steamworks Shared|Steam Controller Configs|Launcher|UE_[\d.]+|Hardspace Shipbreaker)$/i;

/** The heavy games in a process list ({ pid, name, exe, memGb }). games, notGames: program names the settings add or leave out. */
function otherGames(processes, { games = [], notGames = [] } = {}) {
  const among = (names, p) => names.some((n) => n.toLowerCase() === String(p.name || '').toLowerCase());
  return processes.filter((p) => {
    if (!(p.memGb >= HEAVY_GB) || among(notGames, p)) return false;
    const m = LIBRARY.exec(p.exe || '');
    return among(games, p) || Boolean(m) && !NO_GAME.test(m[2]);
  });
}

// The pids of every program that holds as much memory as a heavy game, Java's left out: ours, or Minecraft.
function heavyPids() {
  if (process.platform !== 'win32') return null;
  const r = spawnSync('tasklist', ['/FI', `MEMUSAGE ge ${HEAVY_GB * 2 ** 20}`, '/FO', 'CSV', '/NH'], { encoding: 'utf8', windowsHide: true });
  if (r.status !== 0) return null;
  return [...r.stdout.matchAll(/^"([^"]+)","(\d+)"/gm)].filter((m) => !/^javaw?\.exe$/i.test(m[1])).map((m) => Number(m[2]));
}

const stateFile = (scratch, kind) => path.join(scratch, 'slots', kind ? `game-${kind}.json` : 'game.json');
const lookFile = (scratch, kind) => path.join(scratch, 'slots', kind ? `game-${kind}-look.json` : 'game-look.json');
const called = (name) => (name && !/^javaw?(\.exe)?$/i.test(name) ? `${name}, ` : ''); // a game other than Minecraft by its program

function read(file) {
  try {
    return JSON.parse(fs.readFileSync(file, 'utf8'));
  } catch (e) {
    return null; // none yet, or being replaced at this moment: the next look reads it
  }
}

// Whole or not at all: many processes read it. A write that loses to another process's at the same moment is dropped,
// since both write what they both see.
function write(file, value) {
  const temp = `${file}.${process.pid}.tmp`;
  try {
    fs.writeFileSync(temp, `${JSON.stringify(value)}\n`);
    fs.renameSync(temp, file);
  } catch (e) {
    try {
      fs.rmSync(temp, { force: true });
    } catch (e2) {
      // a scanner holds it: it stays behind, which harms nothing
    }
  }
}

function pidAlive(pid) {
  try {
    process.kill(pid, 0);
    return true;
  } catch (e) {
    return e.code === 'EPERM';
  }
}

const clock = (ms) => new Date(ms).toTimeString().slice(0, 5);

/**
 * Why everything stands still now, or null: { why, open }. Starts no process. With { due: true } the caller is the one
 * whose turn it is to look fully and `record` what it finds.
 */
function standing(scratch, { now = Date.now, alive = pidAlive, claim = true, quietMs = QUIET_MS, kind } = {}) {
  const file = stateFile(scratch, kind);
  let g = read(file);
  if (!g || !g.pid) return null;
  if (!g.closed) {
    if (alive(g.pid)) {
      const s = { open: true, why: `the author's game is open (${called(g.name)}pid ${g.pid}, since ${clock(g.since)}): nothing starts beside it` };
      if (claim && !(g.checked <= now() && now() - g.checked < RECHECK_MS)) {
        write(file, { ...g, checked: now() }); // the others see it as checked, so one of them looks, not all
        s.due = true;
      }
      return s;
    }
    g = { pid: g.pid, since: g.since, closed: now() };
    write(file, g);
  }
  const until = g.closed + quietMs;
  if (now() >= until || g.closed > now()) return null;
  return { open: false, until, why: `the author's game closed at ${clock(g.closed)}: nothing starts before ${clock(until)}, in case it is started again` };
}

/** Notes what a full look found (the clients outside the slots) and answers as `standing` does. */
function record(scratch, clients, { now = Date.now, alive = pidAlive, quietMs = QUIET_MS, kind } = {}) {
  const file = stateFile(scratch, kind);
  const g = read(file);
  clients = clients.filter((c) => alive(c.pid)); // the list may be some seconds old
  if (clients.length) {
    const same = g && !g.closed && clients.some((c) => c.pid === g.pid);
    write(file, { pid: same ? g.pid : clients[0].pid, ...(kind ? { name: clients[0].name } : {}), since: same ? g.since : now(), checked: now() });
    // Not read back: the file may have lost to another write, and the list is the better witness.
    return { open: true, why: `the author's game is open (${called(kind && clients[0].name)}pid ${clients.map((c) => c.pid).join(', ')}${same ? `, since ${clock(g.since)}` : ''}): nothing starts beside it` };
  }
  if (g && g.pid && !g.closed) write(file, { pid: g.pid, since: g.since, closed: now() }); // its pid is another program's now
  return standing(scratch, { now, alive, quietMs, kind, claim: false });
}

// The pids of every javaw process: Prism starts the game as one, and Gradle and our servers are java.
function javawPids() {
  if (process.platform !== 'win32') return null;
  const r = spawnSync('tasklist', ['/FI', 'IMAGENAME eq javaw.exe', '/FO', 'CSV', '/NH'], { encoding: 'utf8', windowsHide: true });
  if (r.status !== 0) return null;
  return [...r.stdout.matchAll(/^"javaw\.exe","(\d+)"/gim)].map((m) => Number(m[1]));
}

/**
 * For work that runs already: has the game opened? Cheap: one tasklist every LOOK_MS for all tools together, and the full
 * list (`clients()`, the clients outside the slots) only for a javaw process not seen before. A look that fails finds
 * nothing: whatever starts anew is still held by its own full look.
 */
function look(scratch, { clients, now = Date.now, alive = pidAlive, javaw = javawPids, quietMs = QUIET_MS, kind, lookMs = LOOK_MS } = {}) {
  const s = standing(scratch, { now, alive, quietMs, kind });
  if (s && s.open && !s.due) return s;
  const last = read(lookFile(scratch, kind)) || { at: 0, others: [] };
  if (!(s && s.due) && now() - last.at < lookMs && now() >= last.at) return s;
  write(lookFile(scratch, kind), { ...last, at: now() });
  const found = javaw();
  const others = found ? last.others.filter((pid) => found.includes(pid)) : last.others; // an ended one's pid may be the game's next
  if (others.length < last.others.length) write(lookFile(scratch, kind), { at: now(), others });
  if (!(s && s.due) && found && found.length === others.length) return s;
  let outside;
  try {
    outside = clients();
  } catch (e) {
    return s;
  }
  if (!outside.length) write(lookFile(scratch, kind), { at: now(), others: found || [] });
  return record(scratch, outside, { now, alive, quietMs, kind });
}

/**
 * Watches while something runs. Calls onOpen once when the game opens and onOver once it has been open for graceMs and
 * the work still runs; onClosed when things may go on. Returns the function that ends the watch.
 */
function watch({ look: ask, onOpen = () => {}, onOver = () => {}, onClosed = () => {}, graceMs = GRACE_MS, everyMs = LOOK_MS, now = Date.now, every = setInterval, clear = clearInterval }) {
  let since = null;
  let over = false;
  const timer = every(() => {
    const s = ask();
    if (!s) {
      if (since !== null) onClosed();
      since = null;
      over = false;
    } else if (since === null) {
      since = now();
      onOpen(s);
    } else if (s.open && !over && now() - since >= graceMs) {
      over = true;
      onOver(s);
    }
  }, everyMs);
  return () => clear(timer);
}

module.exports = { OFF, GENTLE, STILL, OTHER, OTHER_LOOK_MS, HEAVY_GB, otherGames, heavyPids, write, standing, record, look, watch, javawPids, stateFile, lookFile, QUIET_MS, RECHECK_MS, LOOK_MS, GRACE_MS, BESIDE_ENV };
