// The one other test client that may run beside this one. In a client's turn (tools/headless-test.js client) the PC's line names it, and
// nobody else is let past. In a whole turn there is none, but for the trial of two at once (prototypes/two-clients):
//   --beside <folder>    the neighbour's work folder (its --work)
//
// Each runner notes its pid in its own work folder. Whatever descends from the neighbour's is let past: its client, the server it was
// lent, its tools. A command line is no proof, since Sodium writes over it in a running game. The author's game is asked for elsewhere, by
// its name (javaw.exe), and no neighbour changes that.
//
//   node neighbour.js    tries the rule on made-up lists
'use strict';
const fs = require('fs');
const path = require('path');
const { listProcesses, neighbours } = require('../../tools/headless-slots.js');

const NOTE = 'runner.json';
const noted = (folder) => { try { const n = JSON.parse(fs.readFileSync(path.join(folder, NOTE), 'utf8')); return { pid: n.pid, began: Date.parse(n.began) }; } catch { return null; } };

/** The pids of a process and of all that descend from it. One older than its parent isn't its child: Windows gave the number away again. */
function family(processes, root) {
  const at = new Map(processes.map((p) => [p.pid, p])), seen = new Set(at.has(root) ? [root] : []);
  for (let before = -1; before !== seen.size;) {
    before = seen.size;
    for (const p of processes) if (seen.has(p.ppid) && !(p.born < at.get(p.ppid).born)) seen.add(p.pid);
  }
  return seen;
}

/** Says in the work folder that this process plays there, until it ends. */
function note(work) {
  const file = path.join(work, NOTE);
  fs.writeFileSync(file, JSON.stringify({ pid: process.pid, began: new Date().toISOString() }));
  process.on('exit', () => { if (noted(work)?.pid === process.pid) fs.rmSync(file, { force: true }); });
}

/** The folder after --beside, taken out of the arguments, or null. It may not be this runner's own. */
function folder(argv, work, fail) {
  const i = argv.indexOf('--beside');
  if (i < 0) return null;
  const [, given] = argv.splice(i, 2);
  if (!given || given.startsWith('--')) fail('--beside wants the neighbour\'s work folder');
  if (argv.includes('--beside')) fail('--beside names one neighbour, not two');
  if (path.resolve(given).toLowerCase() === path.resolve(work).toLowerCase()) fail('two clients can\'t share a work folder');
  return path.resolve(given);
}

/**
 * Gives a question: is this pid the neighbour's? The list of all programs is taken only for a pid it doesn't know yet, so a guard may ask
 * every few seconds. A runner that was killed leaves its note behind, and Windows gives its number away again: whoever was born after the
 * note was written isn't that runner. With no folder named, the PC's line answers by the same rule. It throws if Windows gives no list: whoever starts anew then refuses, and a run that is under way asks again.
 */
function neighbour(beside, { processes = listProcesses, root = () => noted(beside), line = neighbours() } = {}) {
  if (!beside) return line;
  let known = new Set(), of = null;
  return (pid) => {
    const now = root();
    if (!now) return false;
    if (now.pid !== of?.pid || now.began !== of.began) { known = new Set(); of = now; }
    if (known.has(pid)) return true;
    const list = processes(), runner = list.find((p) => p.pid === now.pid);
    known = runner && !(runner.born > now.began) ? family(list, now.pid) : new Set();
    return known.has(pid);
  };
}

module.exports = { note, folder, neighbour };

if (require.main === module) {
  const assert = require('assert');
  const p = (pid, ppid, born = pid) => ({ pid, ppid, born, name: 'x' });
  let list = [p(10, 1), p(11, 10), p(12, 11), p(13, 10), p(20, 1), p(21, 20)], looks = 0, root = { pid: 10, began: 10 }, broken = false;
  const is = neighbour('there', { root: () => root, processes: () => { looks++; if (broken) throw new Error('busy'); return list; } });
  assert.deepStrictEqual([12, 13, 21, 20, 1].map(is), [true, true, false, false, false], 'its client and its server, and nobody else\'s');
  looks = 0;
  assert.deepStrictEqual([is(12), is(13), looks], [true, true, 0], 'a known one costs no look');
  broken = true;
  assert.throws(() => is(21), 'a list that fails is no answer');
  broken = false;
  list = [...list, p(30, 10, 5)];
  assert.strictEqual(is(30), false, 'older than its parent, so not its child');
  root = { pid: 20, began: 20 };
  assert.deepStrictEqual([is(12), is(21)], [false, true], 'another runner in that folder: the old one\'s programs count no more');
  root = { pid: 20, began: 19 };
  assert.strictEqual(is(21), false, 'a killed runner\'s note, and its number belongs to a later program now');
  root = null;
  assert.strictEqual(is(21), false, 'its runner has ended');
  assert.deepStrictEqual([12, 21].map(neighbour(null, { line: (pid) => pid === 12 })), [true, false], 'no folder named: the line answers');
  delete process.env.FAETOUCHED_CLIENT_TURN;
  assert.strictEqual(neighbour(null)(12), false, 'and outside a client\'s turn it knows no neighbour');
  const stop = (text) => { throw new Error(text); };
  const argv = ['door', '--beside', 'b', '--work', 'a'];
  assert.strictEqual(folder(argv, 'a', stop), path.resolve('b'));
  assert.deepStrictEqual(argv, ['door', '--work', 'a'], 'taken out of the arguments');
  for (const bad of [['--beside'], ['--beside', '--work', 'a'], ['--beside', 'a'], ['--beside', 'b', '--beside', 'c']]) assert.throws(() => folder([...bad], 'a', stop), `${bad}`);
  console.log('ok: only what the named neighbour started is let past');
}
