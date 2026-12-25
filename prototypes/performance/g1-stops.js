// What G1's stops consist of: per young stop the size of the new memory, what was copied, and the time of each step.
//   node prototypes/performance/g1-stops.js <run folder> [...]: groups the stops of the measured parts by how much was copied and by how much new memory there was.
'use strict';
const fs = require('fs');
const mid = (a) => (a.length ? [...a].sort((x, y) => x - y)[a.length >> 1] : NaN);
const REGION = 8;
for (const d of process.argv.slice(2)) {
  const [, n, up] = /clock (\d+),(\d+)/.exec(fs.readFileSync(d + '/columns.txt', 'utf8'));
  const ph = fs.readFileSync(d + '/phases.csv', 'utf8').trim().split(/\r?\n/).slice(1).map((l) => l.split(',')).map((c) => ({ name: c[1], from: (+c[2] - +n) / 1e6 + +up }));
  const inPhase = (at) => { let x = 'before'; for (const p of ph) if (p.from <= at) x = p.name; return x; };
  const by = new Map();
  for (const l of fs.readFileSync(d + '/perf-gc.log', 'utf8').split(/\r?\n/)) {
    const g = /^\[(\d+)ns\].*?GC\((\d+)\)(.*)$/.exec(l);
    if (!g) continue;
    const s = by.get(g[2]) || by.set(g[2], { at: +g[1] / 1e6 }).get(g[2]), t = g[3];
    let m;
    if ((m = /(Pre Evacuate|Merge Heap Roots|Evacuate Collection Set|Post Evacuate)[^:]*: ([\d.]+)ms/.exec(t))) s[m[1] === 'Evacuate Collection Set' && /Post|Pre/.test(t) ? 'x' : m[1]] = +m[2];
    if ((m = /Eden regions: (\d+)->/.exec(t))) s.eden = +m[1] * REGION;
    if ((m = /Survivor regions: (\d+)->(\d+)/.exec(t))) { s.surv = +m[2] * REGION; s.before = +m[1] * REGION; }
    if ((m = /Old regions: (\d+)->(\d+)/.exec(t))) s.old = (+m[2] - +m[1]) * REGION;
    if ((m = /Pause Young \(([^)]*)\).*\) (\d+)M->.* ([\d.]+)ms/.exec(t))) { s.kind = m[1]; s.ms = +m[3]; }
  }
  const all = [...by.values()].filter((s) => s.ms && s.eden).map((s) => ({ ...s, phase: inPhase(s.at), copied: s.surv + Math.max(0, s.old) }));
  const young = all.filter((s) => s.kind !== 'Mixed' && /newland|known|still|full/.test(s.phase));
  console.log(`${d.split('/').pop()}: ${young.length} stops; middle: ${mid(young.map((s) => s.ms))} ms, copying ${mid(young.map((s) => s['Evacuate Collection Set'] ?? s['Evacuate'] ?? NaN))} ms, new memory ${mid(young.map((s) => s.eden))} MB, copied ${mid(young.map((s) => s.copied))} MB`);
  const table = (key, cuts) => {
    let low = 0;
    for (const c of [...cuts, Infinity]) {
      const some = young.filter((s) => s[key] >= low && s[key] < c);
      if (some.length > 3) console.log(`   ${key} ${low}-${c} MB: ${some.length} stops, middle ${mid(some.map((s) => s.ms)).toFixed(1)} ms, new memory ${mid(some.map((s) => s.eden))} MB, copied ${mid(some.map((s) => s.copied))} MB`);
      low = c;
    }
  };
  table('copied', [50, 100, 150, 200, 300, 400]);
  table('eden', [500, 1000, 1500, 2000, 2500, 3000, 3500]);
  for (const p of ['newland', 'known', 'still', 'fullknown', 'fullnew']) {
    const some = young.filter((s) => s.phase === p);
    if (some.length) console.log(`   ${p}: ${some.length} stops, middle ${mid(some.map((s) => s.ms)).toFixed(1)} ms, ${some.filter((s) => s.ms > 14).length} over 14 ms, new memory ${mid(some.map((s) => s.eden))} MB, copied ${mid(some.map((s) => s.copied))} MB`);
  }
}
