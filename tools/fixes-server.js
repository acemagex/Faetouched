#!/usr/bin/env node
// fixes-server: the job rows-fixes of tools/jobs.js. It builds Faetouched Fixes and its test mod, then runs the server
// row of neoforge_edge_reactions on a bare flat server, once with the fix and once with it switched off.
//
//   node tools/fixes-server.js [--wait <min>]
//
// The test mod's trough (fixes/src/faultmod/.../Trough.java) is lava with water beside it across chunks 100 to 103,
// unreacted. Only chunk 100 is force-loaded, so 103 is not made, and one block placed beside the lava starts the chain
// of reactions. With the fix the chain stops at the last block before 103, which stays lava with a pending tick; the
// server is restarted on the same world with that tick pending, and only then is 103 made. Without the fix the chain
// runs on at once. Both must end in the very same blocks: the last row of both runs is one and the same text.
// It accepts no licence, as tools/suite-server.js. Exit: 0 both passed, 1 one failed, 75 no slot in time.

const fs = require('fs');
const { tempDirTillExit } = require('./temp.js');
const path = require('path');
const { spawnSync } = require('child_process');
const { mainFolder } = require('./game-guard.js');

const ROOT = path.resolve(__dirname, '..');
const OFF = 'faetouched.fixes.neoforge_edge_reactions=false';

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

function run(script, args) {
  return spawnSync(process.execPath, [path.join(__dirname, script), ...args], { cwd: ROOT, stdio: 'inherit' }).status;
}

function main() {
  const args = process.argv.slice(2);
  if (args.length && (args.length !== 2 || args[0] !== '--wait' || !/^\d+$/.test(args[1]))) {
    console.error('usage: node tools/fixes-server.js [--wait <min>]');
    return 2;
  }
  if (run('fixes.js', ['gradle', 'jar', 'faultJar']) !== 0) return 2;
  const version = /^mod_version=(.+?)\s*$/m.exec(fs.readFileSync(path.join(ROOT, 'fixes', 'gradle.properties'), 'utf8'))[1];
  const jars = [path.join(ROOT, 'fixes', 'build', 'libs', `faetouched_fixes-${version}.jar`), path.join(ROOT, 'fixes', 'build', 'faultmod', 'faetouched_faults.jar')];
  const dir = tempDirTillExit('fixes-server-');
  let failed = false;
  for (const [name, mended] of [['mend on', true], ['mend off', false]]) {
    const { first, second } = commands(mended);
    const files = [first, second].map((list, i) => {
      const file = path.join(dir, `${mended ? 'on' : 'off'}-${i + 1}.json`);
      fs.writeFileSync(file, `${JSON.stringify(list, null, 2)}\n`);
      return file;
    });
    const status = run('headless-test.js', ['run', '--bare', '--flat', '--pack', ROOT, '--mods', path.join(mainFolder(), 'minecraft', 'mods'),
      ...jars.flatMap((j) => ['--extra-mod', j]), '--commands', files[0], '--then', files[1], '--timeout', '15', ...args,
      ...(mended ? [] : ['--jvm-prop', OFF])]);
    if (status === 75) return 75;
    console.log(`fixes-server: ${name}: ${status === 0 ? 'passes' : 'fails'}`);
    failed = failed || status !== 0;
  }
  return failed ? 1 : 0;
}

if (require.main === module) process.exit(main());

module.exports = { commands };
