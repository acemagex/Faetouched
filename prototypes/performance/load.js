// A steady load on the processors, made on purpose: so many threads of ordinary rank that only count, as a compiler or another busy program
// would. For the question what other programs cost the game: the same flight with the load and without, by turns.
//   node prototypes/performance/load.js <threads> <minutes> --when <file> -- command ...
// They work only while that file is there (step "marker on" of a scene) and end with the command, at the latest after <minutes>.
// <threads> may be a list, 2,4,8,8,4,2: each time the file appears the next number of it is taken, and after the last the first again.
// Use it only inside a turn for the whole computer.
'use strict';
const fs = require('fs');
const os = require('os');
const { spawn } = require('child_process');
const { Worker, isMainThread, workerData } = require('worker_threads');

if (!isMainThread) {
  // shared[0]: how many work now; -1 = go home
  const { shared, mine } = workerData;
  let x = 1;
  for (;;) {
    const n = Atomics.load(shared, 0);
    if (n === -1) break;
    if (mine >= n) { Atomics.wait(shared, 0, n); continue; }
    for (let i = 0; i < 2e6; i++) x = (Math.imul(x, 1103515245) + 12345) | 0; // a few milliseconds
  }
  shared[1] = x; // so that the counting is not thrown away as useless
} else {
  const env = require('./env.js');
  const cut = process.argv.indexOf('--');
  const args = process.argv.slice(2, cut < 0 ? undefined : cut), at = args.indexOf('--when'), when = at < 0 ? null : args.splice(at, 2)[1], command = cut < 0 ? [] : process.argv.slice(cut + 1);
  const levels = String(args[0]).split(',').map(Number), minutes = Number(args[1]);
  if (!levels.every((n) => Number.isInteger(n) && n >= 1 && n <= os.cpus().length) || !(minutes > 0 && minutes <= 30) || !when || !command.length) env.fail('load.js <threads[,threads ...]> <1-30 minutes> --when <file> -- command ...');

  const shared = new Int32Array(new SharedArrayBuffer(8)), begun = Date.now();
  const workers = Array.from({ length: Math.max(...levels) }, (_, mine) => new Worker(__filename, { workerData: { shared, mine } }));
  const spells = []; // [threads, second it began, second it ended]
  const set = (n) => {
    if (Atomics.load(shared, 0) === n) return;
    Atomics.store(shared, 0, n);
    Atomics.notify(shared, 0);
  };
  const second = () => (Date.now() - begun) / 1000;
  const rest = () => { if (spells.length && spells[spells.length - 1][2] === null) spells[spells.length - 1][2] = second(); };
  const look = setInterval(() => {
    const on = fs.existsSync(when), working = Atomics.load(shared, 0) > 0;
    if (on && !working) { const n = levels[spells.length % levels.length]; spells.push([n, second(), null]); set(n); } else if (!on && working) { rest(); set(0); }
  }, 100);
  const end = (code) => {
    clearInterval(look);
    clearTimeout(late);
    rest();
    set(-1);
    for (const w of workers) w.terminate();
    console.log('load: ' + (spells.map(([n, from, to]) => `${n} threads for ${(to - from).toFixed(0)} s`).join(', ') || 'never asked for'));
    const asked = spells.reduce((s, [n, from, to]) => s + n * (to - from), 0), got = process.cpuUsage();
    console.log(`load: ${((got.user + got.system) / 1e6).toFixed(0)} s of processor time taken, ${asked.toFixed(0)} s asked for`); // less when the processors were full
    process.exitCode = code;
  };
  const late = setTimeout(() => { clearInterval(look); rest(); set(0); console.log('load: its time is over, it rests until the command ends'); }, minutes * 60000);
  const c = spawn(command[0], command.slice(1), { stdio: 'inherit' });
  c.on('error', (e) => { console.error(e.message); end(1); });
  c.on('exit', (code) => end(code === null ? 1 : code));
}
