// Which kinds of thread took the processor, phase by phase, in cores (1.00 = one processor busy all the time).
// node threads.js <run or folder>... [--phase <name>] [--top 15]
'use strict';
const fs = require('fs');
const path = require('path');
const env = require('./env.js');
const argv = process.argv.slice(2), names = [];
let only = '', top = 15;
for (let i = 0; i < argv.length; i++) argv[i] === '--phase' ? only = argv[++i] : argv[i] === '--top' ? top = Number(argv[++i]) : argv[i] === '--work' ? i++ : names.push(argv[i]);
if (!names.length) { console.log('usage: node threads.js <run or folder>... [--phase <name>] [--top 15]'); process.exit(1); }
for (const given of names) {
  const dir = fs.existsSync(path.join(given, 'columns.txt')) ? given : path.join(env.work(), 'runs', given);
  const read = (f) => fs.readFileSync(path.join(dir, f), 'utf8').split('\n').map((l) => l.replace('\r', '')).filter(Boolean);
  const phase = new Map(read('phases.csv').slice(1).map((l) => l.split(',')).map((c) => [c[0], c[1]]));
  const head = read('meter.csv')[0].split(','), at = head.indexOf('threads'), sums = new Map();
  let last = null;
  for (const l of read('meter.csv').slice(1)) {
    const c = l.split(','), p = phase.get(c[1]) || c[1];
    if (!sums.has(p)) sums.set(p, { ns: 0, t: new Map() });
    const s = sums.get(p);
    if (last !== null) s.ns += Number(c[0]) - last;
    last = Number(c[0]);
    // the numbers are milliseconds of processor time since the line before
    for (const part of c[at].split(' ')) { const i = part.lastIndexOf('='); if (i > 0) s.t.set(part.slice(0, i), (s.t.get(part.slice(0, i)) || 0) + Number(part.slice(i + 1))); }
  }
  for (const [p, s] of sums) {
    if (only && p !== only || s.ns < 3e9) continue;
    const list = [...s.t].map(([k, v]) => [k, v / (s.ns / 1e6)]).sort((a, b) => b[1] - a[1]);
    console.log(`${path.basename(given)} ${p}, ${(s.ns / 1e9).toFixed(0)} s, ${list.reduce((a, x) => a + x[1], 0).toFixed(2)} cores in Java threads: ${list.slice(0, top).map(([k, v]) => `${k} ${v.toFixed(2)}`).join(', ')}`);
  }
}
