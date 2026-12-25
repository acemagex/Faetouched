// Did the thread run during its long frames and ticks, or did it wait for a processor or another thread?
// node starved.js <run or folder> [phase name]
//
// "processor" is the time the thread really ran. A long frame with little of it was not slow code: the thread was blocked, or
// ready to run while all processors were busy with something else. The states of the samples tell the two apart: BLOCKED and
// (TIMED_)WAITING wait for another thread; RUNNABLE without processor time waited for a processor (or sits in the driver).
'use strict';
const fs = require('fs');
const path = require('path');
const env = require('./env.js');
const given = process.argv[2], only = process.argv[3];
if (!given) { console.log('usage: node starved.js <run or folder> [phase name]'); process.exit(1); }
const dir = fs.existsSync(path.join(given, 'columns.txt')) ? given : path.join(env.work(), 'runs', given);
const read = (f) => fs.readFileSync(path.join(dir, f), 'utf8').split('\n').map((l) => l.replace('\r', '')).filter(Boolean);
const columns = Object.fromEntries(read('columns.txt').map((l) => [l.split(' ')[0], l.split(' ')[1].split(',')]));
const phases = read('phases.csv').slice(1).map((l) => l.split(','));
const ids = new Set(phases.filter((p) => !only || p[1] === only).map((p) => Number(p[0])));

function rows(file, names) {
  const b = fs.readFileSync(path.join(dir, file)), w = names.length * 8, out = [];
  // the recorder writes in the machine's own order; a start time read the wrong way round is absurdly large
  const little = b.length >= 8 && b.readBigInt64LE(0) > 0n && b.readBigInt64LE(0) < 1n << 60n;
  for (let at = 0; at + w <= b.length; at += w) {
    const o = {};
    names.forEach((n, i) => { o[n] = Number(little ? b.readBigInt64LE(at + i * 8) : b.readBigInt64BE(at + i * 8)); });
    out.push(o);
  }
  return out;
}
const frames = rows('frames.bin', columns.frames), ticks = rows('ticks.bin', columns.ticks);
for (let i = 0; i + 1 < frames.length; i++) frames[i].length = frames[i + 1].start - frames[i].start;
frames.pop();

// machine.csv: Windows' own view, a line a second in local time; it is missing in a recording of ordinary play
if (fs.existsSync(path.join(dir, 'machine.csv'))) {
  const spans = phases.map((p, i) => [Number(p[0]), Number(p[3]), i + 1 < phases.length ? Number(phases[i + 1][3]) : Infinity]).filter((s) => ids.has(s[0]));
  const m = read('machine.csv').filter((l) => /^"\d/.test(l)).map((l) => l.split(',').map((x) => x.slice(1, -1))).map((c) => ({ at: new Date(c[0]).getTime(), queue: Number(c[1]), idle: Number(c[2]), pages: Number(c[3]), free: Number(c[4]) }))
    .filter((x) => spans.some((s) => x.at >= s[1] && x.at < s[2]));
  if (m.length) {
    const mean = (k) => m.reduce((a, x) => a + x[k], 0) / m.length, most = (k) => Math.max(...m.map((x) => x[k]));
    const waiting = m.filter((x) => x.queue > 0).length;
    console.log(`machine, ${m.length} s: ${mean('idle').toFixed(0)}% idle (least ${Math.min(...m.map((x) => x.idle)).toFixed(0)}%); threads ready without a processor: mean ${mean('queue').toFixed(1)}, most ${most('queue')}, some in ${(100 * waiting / m.length).toFixed(0)}% of the seconds; pages read back from disk ${mean('pages').toFixed(0)}/s, most ${most('pages').toFixed(0)}; free memory at least ${(Math.min(...m.map((x) => x.free)) / 1024).toFixed(1)} GB`);
  }
}

const samples = read('samples.csv').slice(1).map((l) => l.split(','));
const BINS = [[0, 20], [20, 33], [33, 50], [50, 100], [100, 250], [250, 1000], [1000, Infinity]];
for (const [what, list, thread] of [['frames', frames, 'render'], ['ticks', ticks, 'server']]) {
  console.log(`\n${what}${only ? ' of ' + only : ''}\n${'length ms'.padEnd(12)}${'count'.padStart(8)}${'mean ms'.padStart(10)}${'processor'.padStart(11)}${'share'.padStart(8)}   states of the samples in them`);
  for (const [lo, hi] of BINS) {
    const x = list.filter((f) => ids.has(f.phase) && f.length / 1e6 > lo && f.length / 1e6 <= hi);
    if (!x.length) continue;
    const mean = (k) => x.reduce((a, f) => a + f[k], 0) / x.length / 1e6;
    const states = {};
    let n = 0;
    if (lo >= 50) {
      const spans = x.map((f) => [f.start, f.start + f.length]);
      let at = 0;
      for (const s of samples) {
        if (s[2] !== thread) continue;
        const t = Number(s[0]);
        while (at < spans.length && spans[at][1] < t) at++;
        if (at < spans.length && spans[at][0] <= t) { states[s[6]] = (states[s[6]] || 0) + 1; n++; }
      }
    }
    console.log(`${(hi === Infinity ? '>' + lo : lo + '-' + hi).padEnd(12)}${String(x.length).padStart(8)}${mean('length').toFixed(1).padStart(10)}${mean('cpu').toFixed(1).padStart(11)}${(100 * mean('cpu') / mean('length')).toFixed(0).padStart(7)}%   ${Object.entries(states).sort((a, b) => b[1] - a[1]).map(([s, c]) => `${s} ${(100 * c / n).toFixed(0)}%`).join(', ')}`);
  }
}
