// Every kind of stop of the whole program (Java's "safepoints") by phase: how many a second, how long, and their share of the time.
//   node prototypes/performance/stops.js <run> [run ...] [--phase <name>]
// "ThreadDump" is a program asking for another thread's stack: spark's background profiler, and a debugger or recorder that asks the same way.
'use strict';
const fs = require('fs');
const path = require('path');
const env = require('./env.js');

const argv = process.argv.slice(2);
const opt = (name) => { const i = argv.indexOf('--' + name); return i < 0 ? undefined : argv.splice(i, 2)[1]; };
const only = opt('phase');
if (!argv.length) env.fail('stops.js <run> [run ...] [--phase <name>]');
for (const run of argv) {
  const dir = path.join(env.work(), 'runs', run);
  const read = (f) => fs.readFileSync(path.join(dir, f), 'utf8').split(/\r?\n/);
  const clock = /^clock (\d+),(\d+)/m.exec(fs.readFileSync(path.join(dir, 'columns.txt'), 'utf8'));
  if (!clock) env.fail(`${run}: no clock line`);
  const zero = Number(clock[1]) / 1e6 - Number(clock[2]); // nanoTime at the start of the program, in ms
  const marks = read('phases.csv').slice(1).filter(Boolean).map((l) => l.split(',')).map((p) => ({ name: p[1], from: Number(p[2]) / 1e6 - zero }));
  const phases = new Map();
  marks.forEach((m, i) => { m.to = i + 1 < marks.length ? marks[i + 1].from : Infinity; });
  let last = 0;
  for (const l of read('perf-gc.log')) {
    const m = /^\[(\d+)ns\].*Safepoint "(\w+)".* Total: (\d+) ns/.exec(l);
    if (!m) continue;
    const at = Number(m[1]) / 1e6, ms = Number(m[3]) / 1e6;
    last = at;
    const mark = marks.find((x) => at >= x.from && at < x.to);
    if (!mark || mark.name === '-' || (only && mark.name !== only)) continue;
    const p = phases.get(mark.name) || new Map();
    phases.set(mark.name, p);
    const k = p.get(m[2]) || []; k.push(ms); p.set(m[2], k);
  }
  for (const [name, kinds] of phases) {
    const seconds = marks.filter((x) => x.name === name).reduce((a, x) => a + (Math.min(x.to, last) - x.from) / 1000, 0);
    console.log(`${run} ${name}, ${seconds.toFixed(0)} s`);
    for (const [kind, all] of [...kinds].sort((a, b) => b[1].reduce((x, y) => x + y, 0) - a[1].reduce((x, y) => x + y, 0)).slice(0, 6)) {
      all.sort((a, b) => a - b);
      const sum = all.reduce((a, b) => a + b, 0);
      console.log(`  ${kind.padEnd(34)} ${(all.length / seconds).toFixed(1).padStart(6)} a second, middle ${all[all.length >> 1].toFixed(3)} ms, mean ${(sum / all.length).toFixed(3)}, longest ${all[all.length - 1].toFixed(1)}, ${(sum / seconds / 10).toFixed(2)}% of the time`);
    }
  }
}
