// Whether the author's game is open. Prism runs it as javaw.exe, and so does Wicket its castle: a program without a window. The
// castle of our own test game is told apart by its command line, which is nothing but javaw.exe and the file with its arguments.
// Any other javaw.exe counts as the author's at once: their game goes first. A look that finds no command line, or fails, is only believed
// the third time in a row: on a busy computer one of them once ended a run with nobody playing.
//
//   node author.js       tries the rule on made-up lists
'use strict';
const path = require('path');
const { javawPids } = require('../../tools/game-pause.js');
const { listJavaProcesses } = require('../../tools/headless-test.js');

const plain = (s) => String(s || '').split('\\').join('/').toLowerCase();

/** game: the test game's folder. The answer is '' or what was seen. It looks at the command lines only for a javaw.exe it doesn't know yet. */
function watcher(game, { pids = javawPids, processes = listJavaProcesses, say = console.log } = {}) {
  const castle = `@${plain(path.join(game, 'wicket/castle/start.args'))}`, ours = new Set();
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
    const unread = [];
    for (const pid of strange) {
      const p = list.find((x) => x.pid === pid);
      if (!p) continue; // it has ended since
      if (!p.cmd) { unread.push(pid); continue; }
      if (!plain(p.cmd).split('"').join('').endsWith(castle)) { const what = `pid ${pid}: ${p.cmd.slice(0, 300)}`; say(`a javaw.exe that isn't our castle, ${what}`); return what; }
      say(`pid ${pid} is our own castle`);
      ours.add(pid);
    }
    if (unread.length) return doubt(`pid ${unread.join(', ')}, no command line`);
    unsure = 0;
    return '';
  };
}
module.exports = { watcher };

if (require.main === module) {
  const assert = require('assert');
  const game = path.resolve('x/game'), args = path.join(game, 'wicket', 'castle', 'start.args');
  const castle = { pid: 7, cmd: `C:\\jdk\\bin\\javaw.exe @${args}` }, author = { pid: 8, cmd: 'C:\\jdk\\bin\\javaw.exe -Xmx12000m -cp NewLaunch.jar org.prismlauncher.EntryPoint' };
  let list = [], looks = 0, broken = false;
  const seen = watcher(game, { pids: () => list.map((p) => p.pid), processes: () => { looks++; if (broken) throw new Error('busy'); return list; }, say: () => {} }), plays = () => !!seen();
  assert.strictEqual(plays(), false, 'nothing runs');
  list = [castle];
  assert.strictEqual(plays(), false, 'our castle');
  assert.strictEqual(plays(), false);
  assert.strictEqual(looks, 1, 'a known one is not looked at again');
  list = [castle, author];
  assert.strictEqual(plays(), true, "the author's game beside our castle");
  list = [{ pid: 7, cmd: '' }];
  assert.strictEqual(plays(), false, 'still our castle, known by its number');
  list = [];
  plays();
  list = [{ pid: 7, cmd: author.cmd }];
  assert.strictEqual(plays(), true, "the author's game with our castle's old number");
  list = [{ pid: 9, cmd: '' }];
  assert.deepStrictEqual([plays(), plays(), plays()], [false, false, true], 'one that cannot be read, three times');
  list = [];
  plays();
  list = [{ pid: 12, cmd: '' }];
  broken = true;
  assert.deepStrictEqual([plays(), plays()], [false, false], 'a list that fails twice');
  broken = false;
  list = [{ ...castle, pid: 12 }];
  assert.strictEqual(plays(), false, 'and then shows our castle');
  list = [{ pid: 13, cmd: '' }];
  assert.strictEqual(plays(), false, 'which starts the count anew');
  list = [{ pid: 10, cmd: `"C:\\Program Files\\jdk\\bin\\javaw.exe" "@${args}"` }];
  assert.strictEqual(plays(), false, 'our castle with quotes');
  list = [{ pid: 11, cmd: 'C:\\jdk\\bin\\javaw.exe @D:\\play\\wicket\\castle\\start.args' }];
  assert.strictEqual(plays(), true, "a castle of the author's own game");
  console.log('ok: our castle is told from the author\'s game');
}
