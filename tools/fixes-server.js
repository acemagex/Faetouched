#!/usr/bin/env node
// fixes-server: the job rows-fixes of tools/jobs.js. It builds Faetouched Fixes and its test mod, then runs on bare flat
// servers the row of neoforge_edge_reactions, once with the fix and once with it switched off, the row of flight_speed_limit, and
// that of astages_stopwatch, on and off.
//
//   node tools/fixes-server.js [--only trough|flight|join] [--wait <min>]
//
// The test mod's trough (fixes/src/faultmod/.../Trough.java) is lava with water beside it across chunks 100 to 103,
// unreacted. Only chunk 100 is force-loaded, so 103 is not made, and one block placed beside the lava starts the chain
// of reactions. With the fix the chain stops at the last block before 103, which stays lava with a pending tick; the
// server is restarted on the same world with that tick pending, and only then is 103 made. Without the fix the chain
// runs on at once. Both must end in the very same blocks: the last row of both runs is one and the same text.
//
// Flight: the test mod's guest (Guest.java), a player whose connection goes nowhere, is in while the numbers change, by
// /faetouched_flight and then by a line written into the settings file, and must be sent each change and nothing else. After a
// restart the server goes by what was last set, and tells the guest as they join.
//
// Join: the test mod (LeftRunning.java) leaves AStages' one stopwatch running, as an error in EMI's list does, and a player joins
// twice. With the fix they are in; without it AStages throws and they are put out. AStages comes from CurseForge, so the row runs only
// where the pack's own mods lie, and never on GitHub.
// It accepts no licence, as tools/suite-server.js. Exit: 0 all passed, 1 one failed, 75 no slot in time.

const fs = require('fs');
const { tempDirTillExit } = require('./temp.js');
const path = require('path');
const { spawnSync } = require('child_process');
const { mainFolder } = require('./game-guard.js');

const ROOT = path.resolve(__dirname, '..');
const OFF = 'faetouched.fixes.neoforge_edge_reactions=false';
const ASTAGES = path.join(mainFolder(), 'minecraft', 'mods', 'astages-2.5.3-1.21.1.jar');

const loaded = (cmd) => ({ cmd, waitFor: 'force ?loaded', timeoutMin: 3 });
const wait = (what) => ({ cmd: `trough await ${what}`, waitFor: '\\[trough\\] await ok', failOn: '\\[trough\\] FAIL', timeoutMin: 3 });
/** The trough's blocks must be exactly these: any other row fails the run at once, and says what it is. */
function row(lava, water, pending) {
  const want = `lava=${lava} water=${water} pending=${pending}`;
  return { cmd: 'trough row', waitFor: `\\[trough\\] row ${want}`, failOn: `\\[trough\\] FAIL|\\[trough\\] row (?!${want})`, timeoutMin: 3 };
}

const WATER_UNMADE = 'W{48}u{16}';
const END = row('O{64}', 'W{64}', 'false');

/** The two command lists of one run: before the restart, and after it on the same world. */
function commands(mended) {
  // without the fix the chain made chunk 103 itself, which may have left memory again by the time the row is read
  const stopped = mended ? row('O{47}Lu{16}', WATER_UNMADE, 'true') : row('O{48}(O{16}|u{16})', 'W{48}(W{16}|u{16})', 'false');
  const first = [
    loaded('forceload add 1600 0 1663 0'),
    wait('made 103'),
    { cmd: 'trough build', waitFor: '\\[trough\\] built', failOn: '\\[trough\\] FAIL', timeoutMin: 3 },
    loaded('forceload remove all'),
    wait('unmade 100'),
    wait('unmade 103'),
    loaded('forceload add 1600 0'),
    wait('made 102'),
    wait('unmade 103'),
    row('L{48}u{16}', WATER_UNMADE, 'false'), // nothing has reacted: the trough is as world generation would leave it
    { cmd: 'setblock 1600 -62 7 minecraft:stone', waitFor: 'Changed the block', failOn: 'not loaded|Could not set', timeoutMin: 3 },
    stopped,
  ];
  const second = [wait('made 102'), stopped, loaded('forceload add 1648 0'), wait('made 103'), wait('reacted'), END];
  return { first, second };
}

/** What the guest was sent since last asked: the flight's numbers that are other than they ship, or nothing. */
function heard(numbers, cmd = 'guest heard') {
  const all = numbers && { speed: 12.6, level: 20, dive: 30, climb: 8, begins: 0.75, loses: 0.05, patience: 5, spare: 1.1, ...numbers };
  const text = all ? `FlightMessage[numbers=${Object.entries(all).map(([k, v]) => `${k} ${v}`).join(', ')}]` : 'nothing';
  const want = `${text.replace(/[.[\]]/g, '\\$&')}$`;
  return { cmd, waitFor: `\\[guest\\] heard ${want}`, failOn: `\\[guest\\] FAIL|\\[guest\\] heard (?!${want})`, timeoutMin: 2 };
}

const flight = (args, waitFor) => ({ cmd: `faetouched_flight${args}`, waitFor, failOn: 'Unknown or incomplete|Incorrect argument', timeoutMin: 2 });

function flightCommands() {
  const first = [
    heard({}, 'guest join'),
    flight('', 'climb 8: '),
    heard(null), // a look sends nothing
    flight(' speed 10', 'speed 10: '),
    heard({ speed: 10 }),
    flight(' level 1000', 'level 1000: '),
    flight(' climb 0', 'must not be less than 1'),
    heard({ speed: 10, level: 1000 }),
    flight(' speed 10', 'speed 10: '),
    heard(null), // nor does the same again
    flight(' back', 'climb 8: '),
    heard({}),
    { cmd: 'guest writes dive 25.0', waitFor: 'goes by: speed 12\\.6, level 20, dive 25,', failOn: '\\[guest\\] FAIL', timeoutMin: 2 },
    heard({ dive: 25 }),
    flight(' speed 15', 'speed 15: '),
    heard({ speed: 15, dive: 25 }),
  ];
  return { first, second: [flight('', 'speed 15: '), heard({ speed: 15, dive: 25 }, 'guest join')] };
}

/** A player joins while AStages' stopwatch runs. Joining again shows that the first join did not end it. */
function joinCommands(mended) {
  const cameIn = 'the player is in, shared one running: true', out = 'put out: java\\.lang\\.IllegalStateException: This stopwatch is already running';
  const join = { cmd: 'stopwatch join', waitFor: `\\[stopwatch\\] .*${mended ? cameIn : out}`, failOn: `\\[stopwatch\\] (FAIL|.*${mended ? 'put out' : 'player is in'})`, timeoutMin: 2 };
  const leave = { cmd: 'stopwatch leave', waitFor: '\\[stopwatch\\] left running', failOn: '\\[stopwatch\\] FAIL', timeoutMin: 2 };
  return { first: [leave, join], second: [leave, join] };
}

function run(script, args) {
  return spawnSync(process.execPath, [path.join(__dirname, script), ...args], { cwd: ROOT, stdio: 'inherit' }).status;
}

function main() {
  const args = process.argv.slice(2);
  const only = args[0] === '--only' ? args.splice(0, 2)[1] : null;
  if ((only !== null && !['trough', 'flight', 'join'].includes(only)) || (args.length && (args.length !== 2 || args[0] !== '--wait' || !/^\d+$/.test(args[1])))) {
    console.error('usage: node tools/fixes-server.js [--only trough|flight|join] [--wait <min>]');
    return 2;
  }
  if (run('fixes.js', ['gradle', 'jar', 'faultJar']) !== 0) return 2;
  const version = /^mod_version=(.+?)\s*$/m.exec(fs.readFileSync(path.join(ROOT, 'fixes', 'gradle.properties'), 'utf8'))[1];
  const jars = [path.join(ROOT, 'fixes', 'build', 'libs', `faetouched_fixes-${version}.jar`), path.join(ROOT, 'fixes', 'build', 'faultmod', 'faetouched_faults.jar')];
  const dir = tempDirTillExit('fixes-server-');
  let failed = false;
  const runs = [
    { name: 'mend on', row: 'trough', lists: commands(true) },
    { name: 'mend off', row: 'trough', lists: commands(false), more: ['--jvm-prop', OFF] },
    { name: 'flight', row: 'flight', lists: flightCommands() },
    { name: 'join', row: 'join', lists: joinCommands(true), more: ['--extra-mod', ASTAGES] },
    { name: 'join, fix off', row: 'join', lists: joinCommands(false), more: ['--extra-mod', ASTAGES, '--jvm-prop', 'faetouched.fixes.astages_stopwatch=false'] },
  ];
  for (const { name, row: of, lists: { first, second }, more = [] } of runs) {
    if (only !== null && only !== of) continue;
    if (of === 'join' && !fs.existsSync(ASTAGES)) {
      console.log(`fixes-server: ${name}: not run, AStages' jar is not here`);
      failed = failed || only === 'join';
      continue;
    }
    const files = [first, second].map((list, i) => {
      const file = path.join(dir, `${name.replace(/\W+/g, '-')}-${i + 1}.json`);
      fs.writeFileSync(file, `${JSON.stringify(list, null, 2)}\n`);
      return file;
    });
    const status = run('headless-test.js', ['run', '--bare', '--flat', '--pack', ROOT, '--mods', path.join(mainFolder(), 'minecraft', 'mods'),
      ...jars.flatMap((j) => ['--extra-mod', j]), '--commands', files[0], '--then', files[1], '--timeout', '15', ...args,
      ...more]);
    if (status === 75) return 75;
    console.log(`fixes-server: ${name}: ${status === 0 ? 'passes' : 'fails'}`);
    failed = failed || status !== 0;
  }
  return failed ? 1 : 0;
}

if (require.main === module) process.exit(main());

module.exports = { commands, flightCommands, joinCommands };
