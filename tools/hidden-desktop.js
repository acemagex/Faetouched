#!/usr/bin/env node
// Runs a test client on a Windows desktop of its own: no window comes up where the author works, and none of it can hold or
// move their mouse. Whatever a program starts there lands there too, so a whole script goes, with the client that it starts.
//
//   node tools/hidden-desktop.js -- <command>     its output and its exit code are the command's own. `node` is this Node; a
//                                                 .bat or .cmd wants `cmd /c` before it
//   node tools/hidden-desktop.js list             the hidden desktops there are, and the windows on them
//   node tools/hidden-desktop.js close [<name>]   a click on the game's cross: Minecraft saves, ends, and its script goes on
//   node tools/hidden-desktop.js end [<name>]     ends all that runs there at once, the script too
//       Both take one desktop, or with no name all of them. They reach only what this tool started.
//
// A script that starts a client itself goes there by two lines, and with --visible among its arguments it stays:
//   const hidden = require('../../tools/hidden-desktop.js');
//   if (hidden.again(argv)) return;      // it has run there, and the exit code is set
//
// The desktop goes when the command ends. If whoever asked is ended first, everything there ends too. Exit code 8: a window
// of ours came up where somebody could see it, and the run was ended for that. One line on stderr says what was seen.
// Exit code 75: a game of the author's is open, so nothing ran. It takes no turn: a client still needs one
// (tools/headless-test.js whole).
// Windows only; elsewhere again() says no, and the script runs as it is. knowledge/guides/testing/hidden-clients.md
'use strict';
const os = require('os');
const path = require('path');
const { spawnSync } = require('child_process');
const slots = require('./headless-slots.js');
const pause = require('./game-pause.js');

const HERE = 'FAETOUCHED_DESKTOP'; // set there, to the desktop's name
const LINE = 'FAETOUCHED_DESKTOP_RUN'; // the command line, on its way to the starter
const SHOWN = 8;
const CLOSE_SECONDS = 60; // so long a game may take to save

/** One argument as Windows programs read it: backslashes count only before a quote. */
function quoted(arg) {
  if (arg !== '' && !/[\s"]/.test(arg)) return arg;
  return `"${arg.replace(/(\\*)"/g, '$1$1\\"').replace(/(\\+)$/, '$1$1')}"`;
}
const commandLine = (args) => args.map((a, i) => quoted(i === 0 && a === 'node' ? process.execPath : a)).join(' ');

/** Calls the C# beside this file. Windows PowerShell compiles it, which takes about a second. */
function starter(call, { env = process.env, stdio = 'inherit' } = {}) {
  const code = path.join(__dirname, 'hidden-desktop.cs').replace(/'/g, "''");
  return spawnSync('powershell.exe', ['-NoProfile', '-NonInteractive', '-Command', `$ErrorActionPreference = 'Stop'; Add-Type -Path '${code}'; ${call}`], { env, stdio, windowsHide: true, encoding: 'utf8' });
}

/** The games that the author has open: their Minecraft, or another heavy one, whatever they chose for builds and servers. */
const played = (processes, settings) => [...new Set([...slots.authorsGame(processes, []), ...pause.otherGames(processes, settings)].map((p) => `${p.name}, pid ${p.pid}`))];

/** Runs a command there and returns its exit code; slots.GAVE_UP, and nothing runs, while the author plays. */
function run(args) {
  const open = process.env[pause.BESIDE_ENV] ? [] : played(slots.listProcesses(), slots.readSettings(path.join(os.homedir(), 'faetouched-headless')));
  if (open.length) {
    console.error(`GAVE UP: never ran, a game is open (${open.join('; ')}), and no client runs beside one`);
    return slots.GAVE_UP;
  }
  const r = starter(`$c = [HiddenDesktop]::Run($env:${LINE}, ${process.pid}); exit $c`, { env: { ...process.env, [LINE]: commandLine(args) } });
  if (r.error) throw r.error;
  return r.status === null ? 1 : r.status;
}

const isHidden = () => !!process.env[HERE];

/**
 * Runs this script once more, on a desktop of its own, and sets its exit code. False when it is there already, when `argv`
 * (its arguments, from which the word is taken) says --visible, or when this isn't Windows: then the script goes on here.
 */
function again(argv) {
  let visible = false;
  for (let at; (at = argv.indexOf('--visible')) >= 0; visible = true) argv.splice(at, 1);
  if (visible || isHidden() || process.platform !== 'win32') return false;
  process.exitCode = run([process.execPath, ...process.argv.slice(1)]);
  return true;
}

/** The hidden desktops: { name, starter (its pid), windows: [{ pid, kind, title }] }. */
function list() {
  const r = starter('[HiddenDesktop]::List()', { stdio: ['ignore', 'pipe', 'pipe'] });
  if (r.status !== 0) throw new Error((r.stderr || String(r.error)).trim());
  return r.stdout.split(/\r?\n/).filter(Boolean).map((l) => {
    const [name, ...windows] = l.split('\t');
    return { name, starter: Number(name.split('-')[1]), windows: windows.filter(Boolean).map((w) => { const [pid, kind, ...title] = w.split(' '); return { pid: Number(pid), kind, title: title.join(' ') }; }) };
  });
}

const sleep = (ms) => Atomics.wait(new Int32Array(new SharedArrayBuffer(4)), 0, 0, ms);
const alive = (pid) => { try { process.kill(pid, 0); return true; } catch (e) { return e.code === 'EPERM'; } };

function main(argv) {
  const [what, name] = argv;
  if (what === '--') {
    if (argv.length < 2) throw new Error('no command after --');
    return isHidden() ? spawnSync(name === 'node' ? process.execPath : name, argv.slice(2), { stdio: 'inherit' }).status : run(argv.slice(1));
  }
  if (!['list', 'close', 'end'].includes(what)) throw new Error('usage: node tools/hidden-desktop.js -- <command> | list | close [<name>] | end [<name>]');
  const all = list().filter((d) => !name || d.name === name);
  if (!all.length) { console.log(name ? `no desktop ${name}` : 'nothing runs on a hidden desktop'); return what === 'list' ? 0 : 1; }
  if (what === 'list') {
    for (const d of all) console.log(`${d.name}: ${d.windows.map((w) => `"${w.title}" (pid ${w.pid})`).join(', ') || 'no window yet'}`);
    return 0;
  }
  if (what === 'end') {
    for (const d of all) { process.kill(d.starter); console.log(`${d.name}: ended`); } // the job goes with its starter, and all of it with the job
    return 0;
  }
  let code = 0;
  for (const d of all) {
    const games = d.windows.filter((w) => w.kind === 'GLFW30').map((w) => w.pid);
    const asked = starter(`[HiddenDesktop]::Close('${d.name}')`, { stdio: ['ignore', 'pipe', 'inherit'] });
    if (asked.status !== 0) return 1;
    if (!Number(asked.stdout)) { console.log(`${d.name}: no game there to close`); code = 1; continue; }
    const end = Date.now() + CLOSE_SECONDS * 1000;
    while (games.some(alive) && Date.now() < end) sleep(250);
    if (games.some(alive)) code = 1;
    console.log(`${d.name}: ${games.some(alive) ? `still open after ${CLOSE_SECONDS} s: node tools/hidden-desktop.js end ${d.name}` : 'closed'}`);
  }
  return code;
}

module.exports = { again, run, list, played, isHidden, quoted, commandLine, HERE, SHOWN };

if (require.main === module) {
  try {
    process.exitCode = main(process.argv.slice(2));
  } catch (e) {
    console.error(e.message);
    process.exitCode = 1;
  }
}
