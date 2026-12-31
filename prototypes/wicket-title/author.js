// Whether the author's game is open. Prism runs it as javaw.exe, and so does Wicket its castle: a program without a window. The
// castle of our own test game is told apart by its parent, which is that game. Its command line tells nothing: with the whole pack
// Sodium comes into the castle too, and writes over it because of a fault in NVIDIA's driver.
// Any other javaw.exe counts as the author's at once: their game goes first. A look that fails or finds nothing at all is only
// believed the third time in a row.
//
//   node author.js       tries the rule on made-up lists
'use strict';
const { javawPids } = require('../../tools/game-pause.js');
const { listProcesses } = require('../../tools/headless-slots.js');

/** parent: gives the test game's pid, or nothing before it runs. The answer is '' or what was seen. The full list is taken only for a javaw.exe it doesn't know yet. */
function watcher(parent, { pids = javawPids, processes = listProcesses, say = console.log } = {}) {
  const ours = new Set();
  let unsure = 0;
  const doubt = (what) => {
    say(`javaw.exe, look ${++unsure} of 3 that tells nothing: ${what}`);
    return unsure >= 3 ? what : '';
  };
  return () => {
    const now = pids() || [];
    for (const p of ours) if (!now.includes(p)) ours.delete(p); // Windows gives the number to another program
    const strange = now.filter((p) => !ours.has(p));
    if (!strange.length) { unsure = 0; return ''; }
    let list;
    try { list = processes(); } catch (e) { return doubt(`pid ${strange.join(', ')}, the list of programs failed: ${e.message}`); }
    if (!list.length) return doubt(`pid ${strange.join(', ')}, the list of programs is empty`);
    unsure = 0;
    const game = parent();
    for (const pid of strange) {
      const p = list.find((x) => x.pid === pid);
      if (!p) continue; // it has ended since
      const what = `pid ${pid}, parent ${p.ppid}: ${String(p.cmd || 'no command line').slice(0, 300)}`;
      if (!game || p.ppid !== game) { say(`a javaw.exe that isn't our castle, ${what}`); return what; }
      say(`our own castle, ${what}`);
      ours.add(pid);
    }
    return '';
  };
}
module.exports = { watcher };

if (require.main === module) {
  const assert = require('assert');
  const castle = { pid: 7, ppid: 5, cmd: 'net.caffeinemc.sodium / net.minecraft.client.main.Main /' }, author = { pid: 8, ppid: 3, cmd: 'C:\\jdk\\bin\\javaw.exe -cp NewLaunch.jar org.prismlauncher.EntryPoint' };
  let list = [], looks = 0, broken = '', game;
  const processes = () => { looks++; if (broken === 'fails') throw new Error('busy'); return broken ? [] : list; };
  const seen = watcher(() => game, { pids: () => list.map((p) => p.pid), processes, say: () => {} }), plays = () => !!seen();
  const next = (l) => { list = []; plays(); list = l; }; // nothing runs in between, so nothing is known any more
  assert.strictEqual(plays(), false, 'nothing runs');
  list = [castle];
  assert.strictEqual(plays(), true, 'any javaw.exe before our game runs');
  game = 5;
  looks = 0;
  assert.deepStrictEqual([plays(), plays()], [false, false], 'our castle');
  assert.strictEqual(looks, 1, 'a known one is not looked at again');
  list = [castle, author];
  assert.strictEqual(plays(), true, "the author's game beside our castle");
  next([{ ...author, pid: 7 }]);
  assert.strictEqual(plays(), true, "the author's game with our castle's old number");
  next([{ pid: 9, ppid: 3, cmd: null }]);
  assert.strictEqual(plays(), true, 'a stranger without a command line');
  for (const how of ['fails', 'is empty']) {
    next([author]);
    broken = how;
    assert.deepStrictEqual([plays(), plays(), plays()], [false, false, true], `a list that ${how}, three times`);
    broken = '';
    next([{ ...castle, pid: 12 }]);
    broken = how;
    assert.deepStrictEqual([plays(), plays()], [false, false], `a list that ${how}, twice`);
    broken = '';
    assert.strictEqual(plays(), false, 'and then shows our castle');
  }
  console.log('ok: our castle is told from the author\'s game');
}
