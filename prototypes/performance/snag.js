// Did Snag, the hitch recorder in the game, find what was there? Lays its lines in debug.log beside the planted hitches (the driver's PLANTED
// lines) and beside every frame perfrecord.jar measured in the same run. Scene: scenes/snag.txt.
//   node prototypes/performance/snag.js <run> [run ...]
'use strict';
const fs = require('fs');
const path = require('path');
const env = require('./env.js');
const safepoints = require('./safepoints.js');

const runs = process.argv.slice(2);
if (!runs.length) env.fail('snag.js <run> [run ...]');
// what each planted hitch has to be called: verdict, and whether the driver's own mod has to be named
const WANTED = { drawing: ['WORKING', true], helper: ['LOCK', true], world: ['WORKING', true], memory: ['MEMORY', false], wait: ['WAITING', true], file: ['DISK', true], busy: ['STARVED', false] };

function frames(dir) {
  const names = fs.readFileSync(path.join(dir, 'columns.txt'), 'utf8').split(/\r?\n/)[0].split(' ')[1].split(',');
  const buf = fs.readFileSync(path.join(dir, 'frames.bin')), w = names.length * 8, at = names.indexOf('start') * 8;
  const little = buf.readBigInt64LE(0) > 0n && buf.readBigInt64LE(0) < 1n << 60n, out = [];
  for (let i = 0; i < Math.floor(buf.length / w); i++) out.push(Number(little ? buf.readBigInt64LE(i * w + at) : buf.readBigInt64BE(i * w + at)));
  return out;
}
const median = (a) => a.length ? [...a].sort((x, y) => x - y)[a.length >> 1] : NaN;

for (const run of runs) {
  const dir = fs.existsSync(path.join(run, 'columns.txt')) ? run : path.join(env.work(), 'runs', run);
  const log = fs.readFileSync(path.join(dir, 'debug.log'), 'utf8').split(/\r?\n/);
  const found = log.map((l) => /HITCH (\w+) at (\d+) for (\d+) ms: (\w+) (\S+) \((\d+)% of (\d+) looks\)( loading)?(?: stopped (-?\d+) ms)?/.exec(l)).filter(Boolean)
    .map((m) => ({ kind: m[1], at: Number(m[2]), ms: Number(m[3]), why: m[4], mod: m[5], shows: Number(m[6]), looks: Number(m[7]), loading: !!m[8], stopped: m[9] === undefined ? -1 : Number(m[9]) }));
  const planted = log.map((l) => /PLANTED (\w+) (\d+) (\d+)/.exec(l)).filter(Boolean).map((m) => ({ what: m[1], at: Number(m[2]), ms: Number(m[3]) }));
  console.log(`\n${run}: ${found.length} hitches found by Snag, ${planted.length} planted`);

  let right = 0;
  for (const p of planted) {
    const kind = p.what === 'world' ? 'WORLD' : 'PICTURE';
    const hit = found.filter((f) => f.kind === kind && f.at < p.at + p.ms && f.at + f.ms > p.at).sort((a, b) => b.ms - a.ms)[0];
    const [why, named] = WANTED[p.what];
    const ok = hit && hit.why === why && (named ? hit.mod === 'perfdrive' : true);
    if (ok) right++;
    console.log(`  ${ok ? 'right' : 'WRONG'} ${p.what.padEnd(8)} ${String(p.ms).padStart(4)} ms -> ${hit ? `${hit.ms} ms ${hit.why} ${hit.mod} (${hit.shows}% of ${hit.looks} looks)` : 'not found'}`);
  }
  if (planted.length) console.log(`  ${right} of ${planted.length} planted hitches found and named right`);

  // the other recorder's frames, in the phases without planted ones
  const phases = fs.readFileSync(path.join(dir, 'phases.csv'), 'utf8').split(/\r?\n/).slice(1).filter(Boolean).map((l) => l.split(',')).map((p) => ({ name: p[1], from: Number(p[2]), clock: Number(p[3]) }));
  const s = frames(dir), by = new Map();
  phases.forEach((p, i) => {
    if (p.name === 'start' || p.name === '-') return;
    const to = i + 1 < phases.length ? phases[i + 1].from : Infinity, lengths = [];
    const mine = found.filter((f) => f.kind === 'PICTURE' && !f.loading && f.why !== 'ON_PURPOSE' && f.at >= p.clock - 1 && (to === Infinity || f.at < p.clock + (to - p.from) / 1e6));
    let late = 0, missed = 0;
    for (let k = 0; k + 1 < s.length; k++) {
      if (s[k] < p.from || s[k] >= to) continue;
      const ms = (s[k + 1] - s[k]) / 1e6, at = p.clock + (s[k] - p.from) / 1e6;
      lengths.push(ms);
      if (ms <= 51) continue; // the two look at the clock at slightly different moments
      late++;
      // the two start a frame at different places in it, so one wait can be cut into two frames differently: what counts is that Snag has the time
      const its = found.reduce((a, f) => a + (f.kind === 'PICTURE' ? Math.max(0, Math.min(f.at + f.ms, at + ms) - Math.max(f.at, at)) : 0), 0);
      if (2 * its < ms) missed++;
    }
    const o = by.get(p.name) || { late: 0, missed: 0, mine: 0, medians: [], seconds: 0, why: new Map() };
    o.late += late; o.missed += missed; o.mine += mine.length; o.medians.push(median(lengths)); o.seconds += lengths.reduce((a, b) => a + b, 0) / 1000;
    for (const f of mine) { const t = `${f.why} ${f.mod}`; o.why.set(t, (o.why.get(t) || 0) + 1); }
    by.set(p.name, o);
  });
  console.log('  phase        seconds  frames >51 ms  Snag found  missed by Snag  median frame (each block)');
  for (const [name, o] of by) {
    console.log(`  ${name.padEnd(12)} ${o.seconds.toFixed(0).padStart(6)} ${String(o.late).padStart(12)} ${String(o.mine).padStart(12)} ${String(o.missed).padStart(12)}     ${o.medians.map((m) => m.toFixed(2)).join(' ')}`);
    if (o.why.size) console.log('      ' + [...o.why].sort((a, b) => b[1] - a[1]).map((e) => `${e[1]} x ${e[0]}`).join(', '));
  }
  // Snag's time in stops of the whole game beside the one in Java's own log
  const told = found.filter((f) => f.stopped >= 0);
  const java = told.length && fs.existsSync(path.join(dir, 'perf-gc.log')) ? safepoints.read(dir, s.map((x) => x / 1e6)) : null;
  if (java && phases.length) {
    let mine = 0, its = 0, far = 0;
    for (const f of told) {
      const from = phases[0].from / 1e6 + f.at - phases[0].clock, to = from + f.ms;
      const sum = java.stops.reduce((a, x) => a + Math.max(0, Math.min(to, x.to) - Math.max(from, x.from)), 0);
      mine += f.stopped; its += sum;
      if (Math.abs(sum - f.stopped) > 5 + 0.1 * f.ms) far++;
    }
    console.log(`  stops of the whole game inside its ${told.length} hitches: Snag ${(mine / 1000).toFixed(2)} s, Java's log ${(its / 1000).toFixed(2)} s; ${far} hitch(es) differ by more than 5 ms and a tenth of their length`);
  }
  const threads = log.filter((l) => l.includes('Snag watcher') && l.includes('CPU'));
  for (const l of threads) console.log('  ' + l.slice(0, 200));
}
