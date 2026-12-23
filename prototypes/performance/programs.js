// Which programs used the processor in one phase of a run, in processors (threads of the machine), next to what the game's own
// threads account for. The rest of the game's share is Java itself: the compilers and the garbage collector.
//   node prototypes/performance/programs.js <run> [run ...] [--phase flynew] [--top 10]
'use strict';
const fs = require('fs');
const os = require('os');
const path = require('path');
const env = require('./env.js');

const argv = process.argv.slice(2);
const opt = (name, other) => { const i = argv.indexOf('--' + name); return i < 0 ? other : argv.splice(i, 2)[1]; };
const phase = opt('phase', 'flynew'), top = Number(opt('top', 10));
if (!argv.length) env.fail('programs.js <run> [run ...] [--phase name] [--top n]');
const cores = os.cpus().length;

for (const run of argv) {
  const dir = path.join(env.work(), 'runs', run);
  const read = (f) => fs.readFileSync(path.join(dir, f), 'utf8').replace(/\r/g, '').split('\n').filter(Boolean).map((l) => l.split(','));
  // a phase may come many times in a run (blocks that take turns): all of them count
  const phases = read('phases.csv').slice(1);
  const spans = phases.map((p, i) => [p[1], Number(p[3]), i + 1 < phases.length ? Number(phases[i + 1][3]) : Infinity]).filter((s) => s[0] === phase);
  if (!spans.length) env.fail(`${run}: no phase ${phase}`);
  const sum = new Map(), times = new Set();
  for (const [t, name, share] of read('programs.csv')) {
    if (!spans.some((s) => Number(t) >= s[1] && Number(t) < s[2])) continue;
    times.add(t);
    sum.set(name, (sum.get(name) || 0) + Number(share) * cores / 100);
  }
  const mean = [...sum].map(([n, v]) => [n, v / times.size]).filter(([n]) => n !== '_total').sort((a, b) => b[1] - a[1]);
  const shown = mean.slice(0, top).map(([n, v]) => `${n} ${v.toFixed(2)}`).join(', ');
  const others = mean.filter(([n]) => n !== 'idle' && n !== 'java').reduce((s, [, v]) => s + v, 0);
  console.log(`${run} ${phase}, ${times.size} looks, in processors of ${cores}: ${shown}\n  all programs but Java and idle: ${others.toFixed(2)}`);
}
