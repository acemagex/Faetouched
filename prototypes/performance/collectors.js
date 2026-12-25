// Two ways of clearing Java's memory beside each other: how even the pictures were, how long the game stood still, how much memory it took.
//   node prototypes/performance/collectors.js <run> [run ...] [+ <run> [run ...]] [--phase name]
// Runs before the plus are one side, those after it the other. Scene: scenes/collectors.txt; needs Snag in the run for the causes.
// A picture is late by Snag's rule: longer than 8 ms and than twice the middle one of the 63 before it.
'use strict';
const fs = require('fs');
const path = require('path');
const env = require('./env.js');

const args = process.argv.slice(2), only = args.includes('--phase') ? args.splice(args.indexOf('--phase'), 2)[1] : null;
const cut = args.indexOf('+'), sides = cut < 0 ? [args] : [args.slice(0, cut), args.slice(cut + 1)];
if (!args.length) env.fail('collectors.js <run> [run ...] [+ <run> [run ...]]');
const SCREENS = [60, 120, 144], KEPT = 63, LATE = 8;
const lines = (f) => (fs.existsSync(f) ? fs.readFileSync(f, 'utf8').split(/\r?\n/).filter(Boolean) : []);
const mid = (a) => (a.length ? [...a].sort((x, y) => x - y)[a.length >> 1] : NaN);
const sum = (a) => a.reduce((x, y) => x + y, 0);
const most = (a) => a.reduce((x, y) => Math.max(x, y), -Infinity), least = (a) => a.reduce((x, y) => Math.min(x, y), Infinity);

function read(run) {
  const dir = path.join(env.work(), 'runs', run), columns = lines(path.join(dir, 'columns.txt'));
  const phases = lines(path.join(dir, 'phases.csv')).slice(1).map((l) => l.split(',')).map((c) => ({ id: +c[0], name: c[1], ns: +c[2] / 1e6, clock: +c[3] }));
  const shift = phases[0].clock - phases[0].ns; // from the program's own clock to the time of day
  const at = (clock) => { let n = null; for (const p of phases) if (p.clock <= clock) n = p; return n; };
  // pictures
  const names = columns.find((l) => l.startsWith('frames ')).slice(7).split(','), row = names.length * 8, b = fs.readFileSync(path.join(dir, 'frames.bin'));
  const value = (i, c) => Number(b.readBigInt64LE(i * row + names.indexOf(c) * 8)) / 1e6;
  const name = new Map(phases.map((p) => [p.id, p.name])), pictures = [], last = [];
  let before = NaN;
  for (let i = 0; i + 1 < Math.floor(b.length / row); i++) {
    const over = value(i + 1, 'start') - value(i, 'limiter') - value(i, 'swap'), ms = over - before;
    if (ms > 0) {
      const usual = last.length >= 32 ? mid(last) : 16;
      pictures.push({ phase: name.get(value(i, 'phase') * 1e6), ms, late: ms > Math.max(LATE, 2 * usual), missed: SCREENS.map((hz) => Math.max(0, Math.floor((over * hz) / 1000) - Math.floor((before * hz) / 1000) - 1)) });
      last.push(ms);
      if (last.length > KEPT) last.shift();
    }
    before = over;
  }
  // Java's own log: every stop of the whole game, and every wait of a thread for memory
  const [ns, up] = columns.find((l) => l.startsWith('clock ')).slice(6).split(',').map(Number), born = ns / 1e6 + shift - up;
  const stops = [], stalls = [], heaps = [];
  for (const l of lines(path.join(dir, 'perf-gc.log'))) {
    const t = /^\[(\d+)ns\]/.exec(l);
    if (!t) continue;
    const clock = born + +t[1] / 1e6;
    let m = /Safepoint "(\w+)".*Reaching safepoint: (\d+) ns.*?At safepoint: (\d+) ns/.exec(l);
    if (m) { stops.push({ clock, what: m[1], ms: (+m[2] + +m[3]) / 1e6 }); continue; }
    m = /Allocation Stall \(([^)]*)\) ([\d.]+)ms/.exec(l);
    if (m) { stalls.push({ clock, who: m[1], ms: +m[2] }); continue; }
    m = /Pause Full|Evacuation Failure: Allocation/.exec(l);
    if (m) heaps.push({ clock, what: m[0] });
  }
  // the computer, second by second
  const machine = lines(path.join(dir, 'machine.csv')).filter((l) => /^"\d/.test(l)).map((l) => l.split('","').map((x) => x.split('"').join(''))).map((c) => ({ clock: new Date(c[0]).getTime(), idle: +c[2], free: +c[4] / 1024, committed: +c[8] / 2 ** 30 }));
  const meter = lines(path.join(dir, 'meter.csv')), head = (meter[0] || '').split(','), committed = meter.slice(1).map((l) => l.split(',')).map((c) => ({ clock: +c[0] / 1e6 + shift, mb: +c[head.indexOf('heapCommittedMb')] }));
  const snagDir = path.join(dir, 'snag'), tsv = fs.existsSync(snagDir) ? fs.readdirSync(snagDir).filter((f) => f.endsWith('.tsv')).sort().pop() : null;
  const seconds = [], late = [];
  for (const c of tsv ? lines(path.join(snagDir, tsv)).map((l) => l.split('\t')) : []) {
    if (c[0] === 'S') seconds.push({ clock: +c[1] + +c[2] / 2, ms: +c[2], newLand: +c[16], heap: +c[21] || 0 });
    if (c[0] === 'L') late.push({ clock: +c[1] + +c[2] / 1000, extra: (+c[2] - +c[3]) / 1000, main: c[13], pieces: c[14].split(';').filter(Boolean).map((p) => [p.split('/')[0], +p.slice(p.lastIndexOf('=') + 1) / 1000]) });
  }
  return { run, dir, phases, at, pictures, stops, stalls, heaps, machine, committed, seconds, late, before: machine.slice(0, 5) };
}

function figures(r, phase) {
  const p = r.pictures.filter((x) => x.phase === phase), s = sum(p.map((x) => x.ms)) / 1000, min = s / 60;
  const its = (list) => list.filter((x) => { const q = r.at(x.clock); return q && q.name === phase; });
  const stops = its(r.stops), stalls = its(r.stalls), m = its(r.machine), late = its(r.late), land = its(r.seconds), extra = sum(late.map((l) => l.extra));
  const by = (...why) => (extra ? (100 * sum(late.flatMap((l) => l.pieces.filter(([w]) => why.includes(w)).map(([, t]) => t)))) / extra : NaN);
  return {
    'pictures a second': p.length / s,
    'middle picture, ms': mid(p.map((x) => x.ms)),
    'late pictures a minute': p.filter((x) => x.late).length / min,
    'no new picture at 60 Hz, a minute': sum(p.map((x) => x.missed[0])) / min,
    'at 120 Hz': sum(p.map((x) => x.missed[1])) / min,
    'at 144 Hz': sum(p.map((x) => x.missed[2])) / min,
    'over 20 ms, a minute': p.filter((x) => x.ms > 20).length / min,
    'over 50 ms, a minute': p.filter((x) => x.ms > 50).length / min,
    'over 100 ms, a minute': p.filter((x) => x.ms > 100).length / min,
    'longest picture, ms': most(p.map((x) => x.ms)),
    'stops of the game, a minute': stops.length / min,
    'their time, ms a minute': sum(stops.map((x) => x.ms)) / min,
    'longest stop, ms': stops.length ? most(stops.map((x) => x.ms)) : 0,
    'waits for memory (stalls)': stalls.length,
    'their time, ms': sum(stalls.map((x) => x.ms)),
    'extra time: memory, %': by('MEMORY', 'STANDSTILL'),
    'extra time: own work, %': by('WORKING'),
    'extra time: no processor, %': by('STARVED'),
    'extra time: locks and waits, %': by('LOCK', 'WAITING'),
    'new chunks a second': sum(land.map((x) => x.newLand)) / (sum(land.map((x) => x.ms)) / 1000),
    'processors in use': m.length ? 16 * (1 - sum(m.map((x) => x.idle)) / m.length / 100) : NaN,
    'Java memory reserved, GB': most(its(r.committed).map((x) => x.mb)) / 1024,
    'Windows: promised memory, GB': m.length ? most(m.map((x) => x.committed)) : NaN,
    'Windows: least free, GB': m.length ? least(m.map((x) => x.free)) : NaN,
  };
}

const show = (x) => (!Number.isFinite(x) ? '-' : Math.abs(x) >= 100 ? x.toFixed(0) : Math.abs(x) >= 10 ? x.toFixed(1) : x.toFixed(2));
const all = sides.map((s) => s.map(read)), flat = all.flat();
for (const r of flat) {
  const m = r.machine, f = r.before;
  console.log(`${r.run}: before the start ${f.length ? `${show(sum(f.map((x) => x.free)) / f.length)} GB free, ${show(sum(f.map((x) => x.committed)) / f.length)} GB promised` : '-'}; least free ${m.length ? show(least(m.map((x) => x.free))) : '-'} GB; ${r.stalls.length} stalls, ${r.heaps.length} full or failed collections in the whole run`);
}
const phases = [...new Set(flat.flatMap((r) => r.phases.map((p) => p.name)))].filter((n) => !['start', '-'].includes(n) && (!only || n === only));
for (const phase of phases) {
  const got = all.map((side) => side.map((r) => figures(r, phase)));
  console.log(`\n## ${phase}\n${''.padEnd(36)}${all.map((side) => side.map((r) => r.run.slice(-9).padStart(10)).join('') + '    middle').join('  |')}`);
  for (const k of Object.keys(got[0][0])) console.log(k.padEnd(36) + got.map((side) => side.map((f) => show(f[k]).padStart(10)).join('') + show(mid(side.map((f) => f[k]).filter(Number.isFinite))).padStart(10)).join('  |'));
}
