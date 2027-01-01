// For a script whose long run needs the whole computer: it starts itself again inside a turn of
// `tools/headless-test.js whole`, which waits in the machine's queue, never starts while a Minecraft client runs, and
// gives the computer back when the run ends, crashes or is stopped. Nobody is asked first (the author, 2026-12-23:
// "Like all other runs that demand the PC, you are allowed to enforce when they run. I don't want to have to approve.").
//
//   const turn = require('../../../tools/whole-run.js')
//   if (heavy && !turn.inTurn()) process.exitCode = await turn.runInTurn({ script: __filename, args, what, minutes, wait, verdict })
//   else { turn.endWithStarter(cleanUp); ...the run, which prints a line that `verdict` matches and sets process.exitCode... }
//
// The run sets process.exitCode and does not call process.exit: on Windows that can cut off the end of its output, and
// with it the verdict line.
'use strict';
const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawn } = require('child_process');
const { WHOLE_ENV, CLIENT_ENV, GAVE_UP, gameLook } = require('./headless-slots.js');
const { LOOK_MS } = require('./game-pause.js');

const STARTER_ENV = 'FAETOUCHED_TURN_STARTER'; // the pid of the script that asked for the turn, set for its own second start
const MAX_MINUTES = 120; // the longest turn headless-test.js gives
const NOTHING_RAN = 3;
const NO_VERDICT = 4;

const SCRATCH = path.join(os.homedir(), 'faetouched-headless');

/** Returns at once, or when the author's game has been closed for a few minutes. To be awaited before each piece of a long run. */
async function whileGame(scratch = SCRATCH, { look = gameLook, sleep = (ms) => new Promise((r) => setTimeout(r, ms)), log = console.log } = {}) {
  for (let said = false; ; said = true) {
    const s = look(scratch, { small: true }); // beside another heavy game the pieces go on, at the lowest priority
    if (!s) return;
    if (!said) log(`paused: ${s.why}`);
    await sleep(Math.min(5000, LOOK_MS));
  }
}

/** Whether this process already runs inside a turn (this module's, or one its caller took). A test client's turn isn't one: another client may run beside it. */
const inTurn = (env = process.env) => !!env[WHOLE_ENV] && !env[CLIENT_ENV];

/**
 * Runs `node <script> <args>` in a turn and returns the exit code to end with: the script's own once it has printed a
 * line `verdict` matches, 3 when the turn never came (nothing ran), 4 when the run began and gave no verdict.
 * `stderr`: where the line's own words go, which name other work (a file's number), in place of this program's.
 * `client`: { gb, folder } takes a test client's turn instead, which a second one may share (headless-test.js client).
 * `pauses`: the script calls whileGame() between its pieces, so the turn waits for the author's game instead of ending.
 */
function runInTurn({ script, args = [], what, minutes, wait, scratch = SCRATCH, verdict, pauses = false, client = null, stderr = 'inherit' }) {
  const kind = client ? 'client' : 'whole';
  const child = spawn(process.execPath, [path.join(__dirname, 'headless-test.js'), kind, '--scratch', scratch, '--what', what,
    '--minutes', String(Math.min(MAX_MINUTES, minutes)), '--wait', String(wait), ...(pauses ? ['--pauses'] : []), ...(client ? ['--gb', String(client.gb), '--folder', client.folder] : []), '--', process.execPath, script, ...args],
  { stdio: ['ignore', 'pipe', stderr], env: { ...process.env, [STARTER_ENV]: String(process.pid) } });
  let text = '';
  child.stdout.setEncoding('utf8');
  child.stdout.on('data', (d) => {
    text += d;
    process.stdout.write(d);
  });
  // Asked to stop: the turn's own stop file ends it cleanly, waiting or running.
  const stop = () => {
    try {
      fs.writeFileSync(path.join(scratch, 'slots', `${kind}-${child.pid}.stop`), '');
    } catch (e) {
      child.kill();
    }
  };
  const signals = ['SIGINT', 'SIGTERM', 'SIGHUP'];
  for (const s of signals) process.on(s, stop);
  return new Promise((resolve) => {
    let failed = null;
    child.on('error', (e) => (failed = e));
    child.on('close', (code) => {
      for (const s of signals) process.removeListener(s, stop);
      if (!/^(?:WHOLE COMPUTER|CLIENT TURN) HELD /m.test(text)) {
        console.log(`NOTHING RAN: ${what}: the turn never came${failed ? ` (${failed.message})` : code === GAVE_UP ? ' (GAVE UP: the line above says after how long)' : ' (the reason is above)'}`);
        resolve(NOTHING_RAN);
      } else if (code === null || !verdict.test(text)) {
        console.log(`NO VERDICT: ${what}: the run began and did not finish`);
        resolve(NO_VERDICT);
      } else resolve(code);
    });
  });
}

/** In the second start: ends this process (after `cleanUp`) once the one who asked for the turn, or its holder, is gone. */
function endWithStarter(cleanUp = () => {}) {
  if (!process.env[STARTER_ENV]) return;
  const pids = [Number(process.env[STARTER_ENV]), process.ppid];
  const look = () => {
    for (const pid of pids) {
      try {
        process.kill(pid, 0);
      } catch (e) {
        if (e.code === 'EPERM') continue;
        cleanUp();
        process.exit(NO_VERDICT);
      }
    }
  };
  look();
  setInterval(look, 1000).unref();
}

module.exports = { inTurn, whileGame, runInTurn, endWithStarter, STARTER_ENV, MAX_MINUTES, NOTHING_RAN, NO_VERDICT };
