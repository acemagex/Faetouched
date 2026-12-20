// Two helpers the suite's tools share: where the main folder is (also from a task worktree) and the refusal to act while
// the game runs. They lived in tools/spike.js, the throwaway test mod's tool (B-092), until B-201 retired the spike and
// moved them here unchanged (the code is in git at the commit before the move).
const path = require('path');
const { spawnSync } = require('child_process');
const { listJavaProcesses, findClientProcesses } = require('./headless-test.js');

const ROOT = path.resolve(__dirname, '..');

// The main folder (where the game runs), also from a task worktree.
function mainFolder() {
  const r = spawnSync('git', ['rev-parse', '--path-format=absolute', '--git-common-dir'], { cwd: ROOT, encoding: 'utf8' });
  if (r.status !== 0) throw new Error(`git rev-parse failed: ${(r.stderr || '').trim()}`);
  return path.dirname(path.resolve(r.stdout.trim()));
}

// Refuse while a Minecraft client of this instance runs: the same check as tools/headless-test.js (its Java processes,
// by command line). The first version went by latest.log's age, and an idle game, its log quiet for over an hour,
// looked closed: the jar was recycled under the running game (2026-12-01). If the processes can't be listed, refuse.
function refuseIfGameRunning(main, list = listJavaProcesses) {
  let procs;
  try {
    procs = list();
  } catch (e) {
    throw new Error(`could not check whether the game is running (${e.message}): close it and try again`);
  }
  const found = findClientProcesses(procs, [main]);
  if (found.length) throw new Error(`the game is running (pid ${found.map((p) => p.pid).join(', ')}): close it first`);
}

module.exports = { mainFolder, refuseIfGameRunning };
