// How busy the computer is while the author plays: a light count from outside, every 10 seconds, for about 0.5% of one processor.
//   node beside.js <label> <hours>       waits for the game, counts until it closes, writes runs/<label>/beside.csv
//   node beside.js --read <label>        sums it up
// It uses Windows' performance counters (typeperf) and no WMI. It reads no file of the game, changes nothing and stops nothing but
// its own typeperf. That one knows only the programs that run when it starts, so it is started anew every ten minutes; what
// shorter-lived programs take shows as "unnamed": all that was busy, less the game and every program known by name.
// Its rows are longer than its heading when a program starts just between the two; no name is sure then, and it is started again.
'use strict';
const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawn, spawnSync } = require('child_process');
const env = require('./env.js');

const EVERY = 10, SAMPLES = 60; // seconds, samples for each typeperf
const GAME = process.env.FAETOUCHED_PERF_GAME || 'javaw';
const COUNTERS = ['\\Processor(_Total)\\% Idle Time', '\\Memory\\Available MBytes', '\\Memory\\Pages Input/sec', '\\Paging File(_Total)\\% Usage', '\\System\\Processor Queue Length', '\\Process(*)\\% Processor Time'];
const cores = os.cpus().length;
const clock = () => new Date().toLocaleTimeString('en-GB');
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
const cells = (line) => line.split('","').map((c) => c.split('"').join('').trim());

/** One typeperf; resolves to 'over', 'on', or 'again' when its columns don't match its heading. */
function chunk(file, end) {
  return new Promise((done) => {
    const p = spawn('typeperf.exe', [...COUNTERS, '-si', String(EVERY), '-sc', String(SAMPLES)], { stdio: ['ignore', 'pipe', 'ignore'], windowsHide: true });
    let head = null, rest = '', gone = 0, odd = false;
    const row = (line) => {
      const c = cells(line);
      if (!head) {
        if (!c[0].startsWith('(PDH-CSV')) return;
        head = c.map((n) => { const m = /\\process\(([^)#]*)(?:#\d+)?\)\\/i.exec(n); return m ? m[1].toLowerCase() : ''; });
        return;
      }
      if (c.length < 7 || odd) return; // its closing words
      if (c.length !== head.length) { odd = true; p.kill(); return; }
      const by = new Map();
      let seen = false;
      for (let i = 6; i < c.length; i++) {
        const v = Number(c[i]);
        if (c[i] === '' || !(v >= 0) || v > 100 * cores || head[i] === '_total' || head[i] === 'idle') continue; // once a program that ended read 664 processors
        if (head[i] === GAME) seen = true;
        by.set(head[i], (by.get(head[i]) || 0) + v / 100);
      }
      gone = seen ? 0 : gone + 1;
      if (gone >= 2 || Date.now() > end) { p.kill(); return; }
      if (!seen) return;
      const busy = cores * (1 - Number(c[1]) / 100), game = by.get(GAME);
      by.delete(GAME);
      const named = [...by.values()].reduce((x, y) => x + y, 0);
      const others = [...by].filter(([, v]) => v >= 0.02).sort((x, y) => y[1] - x[1]).map(([n, v]) => `${n}=${v.toFixed(2)}`).join(' ');
      fs.appendFileSync(file, [new Date().toISOString(), busy.toFixed(2), game.toFixed(2), named.toFixed(2), (busy - game - named).toFixed(2), ...[2, 3, 4, 5].map((i) => Number(c[i]).toFixed(1)), others].join(',') + '\n');
    };
    p.stdout.on('data', (d) => {
      const lines = (rest + d).split(/\r?\n/);
      rest = lines.pop();
      lines.filter(Boolean).forEach(row);
    });
    p.on('close', () => done(gone > 0 || Date.now() > end ? 'over' : odd ? 'again' : 'on'));
  });
}

async function count(label, hours) {
  if (!/^[\w.-]+$/.test(label || '') || !(hours > 0 && hours <= 12)) env.fail('beside.js <label> <hours, at most 12>');
  const dir = path.join(env.work(), 'runs', label), file = path.join(dir, 'beside.csv'), end = Date.now() + hours * 3600000;
  if (fs.existsSync(dir)) env.fail(`runs/${label} is there already`);
  os.setPriority(os.constants.priority.PRIORITY_BELOW_NORMAL); // its typeperf inherits this
  const open = () => (spawnSync('tasklist', ['/FI', `IMAGENAME eq ${GAME}.exe`, '/NH'], { encoding: 'utf8', windowsHide: true }).stdout || '').toLowerCase().includes(GAME + '.exe');
  console.log(`${clock()} waiting for the game, at most ${hours} h`);
  while (!open()) { if (Date.now() > end) { console.log(`${clock()} no game in that time`); return; } await sleep(30000); }
  fs.mkdirSync(dir, { recursive: true });
  fs.writeFileSync(file, 'time,busy,game,named,unnamed,freeMb,pagesIn,pageFile,queue,others\n');
  console.log(`${clock()} the game runs`);
  for (let last = 'on', odd = 0; last !== 'over';) {
    last = await chunk(file, end);
    odd = last === 'again' ? odd + 1 : 0;
    if (odd) await sleep(Math.min(60, 2 ** odd) * 1000); // a start costs about 0.4 s of processor time
    if (odd && !open()) last = 'over';
  }
  console.log(`${clock()} over: ${fs.readFileSync(file, 'utf8').split('\n').length - 2} samples in ${file}`);
}

function read(label) {
  const rows = fs.readFileSync(path.join(env.work(), 'runs', label, 'beside.csv'), 'utf8').split('\n').slice(1).filter(Boolean).map((l) => l.split(','));
  if (!rows.length) env.fail('no samples');
  const col = (i, f = (x) => x) => rows.map((r) => f(Number(r[i]), r)).sort((a, b) => a - b);
  const at = (s, q) => s[Math.min(s.length - 1, Math.floor(q * s.length))].toFixed(1).padStart(9);
  const line = (name, s) => console.log(name.padEnd(34) + (s.reduce((a, b) => a + b, 0) / s.length).toFixed(1).padStart(9) + [0, 0.1, 0.5, 0.9, 0.999].map((q) => at(s, q)).join(''));
  console.log(`${label}: ${rows.length} samples of ${EVERY} s, ${rows[0][0].slice(11, 19)} to ${rows[rows.length - 1][0].slice(11, 19)} UTC, ${cores} processors`);
  console.log(''.padEnd(34) + ['mean', 'least', '10%', 'middle', '90%', 'most'].map((h) => h.padStart(9)).join(''));
  line('processors busy in all', col(1));
  line('the game', col(2));
  line('all other programs', col(1, (b, r) => b - Number(r[2])));
  line('free memory, GB', col(5, (v) => v / 1024));
  line('pages read back a second', col(6));
  line('page file used, %', col(7));
  line('threads waiting for a processor', col(8));
  const sums = new Map();
  for (const r of rows) for (const part of r[9].split(' ').filter(Boolean)) { const i = part.lastIndexOf('='); sums.set(part.slice(0, i), (sums.get(part.slice(0, i)) || 0) + Number(part.slice(i + 1))); }
  sums.set('(short-lived, unnamed)', rows.reduce((a, r) => a + Number(r[4]), 0));
  console.log('largest others: ' + [...sums].sort((a, b) => b[1] - a[1]).slice(0, 12).map(([n, v]) => `${n} ${(v / rows.length).toFixed(2)}`).join(', '));
}

const argv = process.argv.slice(2);
if (argv[0] === '--read') read(argv[1]); else count(argv[0], Number(argv[1] || 4));
