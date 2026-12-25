// Does Snag see the small steady stutter? Lays its list of late pictures (logs/snag/<start>.tsv) beside every frame perfrecord.jar measured in
// the same run, beside the hitches the driver planted, and compares the stretches with Snag on and off. Scene: scenes/snag-stutter.txt.
//   node prototypes/performance/stutter.js <run> [run ...]
// A picture is handed over right before the swap, so both are compared from one such moment to the next.
'use strict';
const fs = require('fs');
const path = require('path');
const env = require('./env.js');

const runs = process.argv.slice(2);
if (!runs.length) env.fail('stutter.js <run> [run ...]');
const SCREENS = [60, 120, 144], KEPT = 63, LATE = 8;
// what each plant has to be called, and whether the driver's own mod has to stand beside it
const WANTED = { drawing: [['WORKING'], true], helper: [['LOCK'], true], wait: [['WAITING'], true], file: [['DISK'], true], card: [['CARD'], true], call: [['OUTSIDE'], true] };
const lines = (f) => fs.readFileSync(f, 'utf8').split(/\r?\n/).filter(Boolean);
const mid = (a) => (a.length ? [...a].sort((x, y) => x - y)[a.length >> 1] : NaN);
const percent = (part, all) => (all ? Math.round((100 * part) / all) : 0) + '%';

function tape(dir) {
  const file = fs.readdirSync(path.join(dir, 'snag')).filter((f) => f.endsWith('.tsv')).sort().pop();
  const all = lines(path.join(dir, 'snag', file)), seconds = [], late = [];
  for (const l of all) {
    const c = l.split('\t');
    if (c[0] === 'S') seconds.push({ at: +c[1], ms: +c[2], pictures: +c[3], late: +c[6], missed: [+c[7], +c[8], +c[9]], state: c[19] });
    if (c[0] === 'L') late.push({ at: +c[1], ms: +c[2] / 1000, usual: +c[3] / 1000, ran: +c[4] / 1000, exact: c[5] === '1', looks: +c[12], main: c[13], pieces: c[14].split(';').filter(Boolean).map((p) => { const [left, time] = [p.slice(0, p.lastIndexOf('=')), +p.slice(p.lastIndexOf('=') + 1)], [why, mod, line] = left.split('/'); return { why, mod, line, ms: time / 1000 }; }), state: c[18] });
  }
  return { seconds, late, remarks: all.filter((l) => l.startsWith('# ') && !l.startsWith('# S\t') && !l.startsWith('# L\t')) };
}

/** The other recorder's pictures: when each was handed over (clock time), what it took, and whether it was late by the same rule. */
function pictures(dir) {
  const names = lines(path.join(dir, 'columns.txt')).find((l) => l.startsWith('frames ')).slice(7).split(','), row = names.length * 8;
  const b = fs.readFileSync(path.join(dir, 'frames.bin')), at = (i, c) => Number(b.readBigInt64LE(i * row + names.indexOf(c) * 8)) / 1e6;
  const phases = lines(path.join(dir, 'phases.csv')).slice(1).map((l) => l.split(',')).map((c) => ({ id: +c[0], name: c[1], ns: +c[2] / 1e6, clock: +c[3] }));
  const name = new Map(phases.map((p) => [p.id, p.name])), shift = phases[0].clock - phases[0].ns, out = [], last = [];
  let before = NaN;
  for (let i = 0; i + 1 < Math.floor(b.length / row); i++) {
    const over = at(i + 1, 'start') - at(i, 'limiter') - at(i, 'swap'), ms = over - before, phase = at(i, 'phase') * 1e6;
    if (ms > 0) {
      const usual = last.length >= 32 ? mid(last) : 16;
      out.push({ end: over + shift, ms, usual, phase, name: name.get(phase) || '?', late: ms > Math.max(LATE, 2 * usual), missed: SCREENS.map((hz) => Math.max(0, Math.floor((over * hz) / 1000) - Math.floor((before * hz) / 1000) - 1)) });
      last.push(ms);
      if (last.length > KEPT) last.shift();
    }
    before = over;
  }
  return out;
}

for (const run of runs) {
  const dir = path.join(env.work(), 'runs', run), t = tape(dir), p = pictures(dir);
  console.log(`\n${run}: ${t.late.length} late pictures on Snag's list, ${t.seconds.length} seconds; ${t.remarks.join(' | ')}`);

  const groups = new Map();
  for (const x of p) { if (!groups.has(x.name)) groups.set(x.name, []); groups.get(x.name).push(x); }
  console.log('phase        seconds  pict./s  middle ms  late/s   found   not on the other\'s list | missed refreshes a second at 60/120/144: other recorder, Snag');
  for (const [name, all] of groups) {
    if (name === 'start' || name === '-') continue;
    // stretches of this phase, so that Snag's own list can be cut the same way
    const stretches = [];
    all.forEach((x, i) => { if (!i || x.phase !== all[i - 1].phase) stretches.push([x.end - x.ms, x.end]); else stretches[stretches.length - 1][1] = x.end; });
    const inside = (clock) => stretches.some(([a, z]) => clock >= a && clock <= z);
    const seconds = all.reduce((a, x) => a + x.ms, 0) / 1000, late = all.filter((x) => x.late);
    const its = t.late.filter((l) => inside(l.at + l.ms) && !/loading|away/.test(l.state));
    const same = (l, x) => Math.abs(l.at + l.ms - x.end) < 6 && Math.abs(l.ms - x.ms) < 2 + 0.1 * x.ms;
    const found = late.filter((x) => its.some((l) => same(l, x)));
    // at the edge of the rule the two may differ by a hair
    const extra = its.filter((l) => !late.some((x) => same(l, x)) && l.ms > 1.1 * Math.max(LATE, 2 * l.usual));
    const missedOnes = late.filter((x) => !found.includes(x) && x.ms > 1.1 * Math.max(LATE, 2 * x.usual));
    const s = t.seconds.filter((x) => inside(x.at + 1) && inside(x.at + x.ms - 1)), length = s.reduce((a, x) => a + x.ms, 0) / 1000;
    const rate = (n, sec) => (sec ? (n / sec).toFixed(2) : '-');
    console.log(`${name.padEnd(12)} ${seconds.toFixed(0).padStart(6)} ${(all.length / seconds).toFixed(0).padStart(8)} ${mid(all.map((x) => x.ms)).toFixed(2).padStart(10)} ${rate(late.length, seconds).padStart(7)} ${`${found.length}/${late.length}`.padStart(8)} (clearly missed ${missedOnes.length}) ${String(extra.length).padStart(4)}          | `
      + SCREENS.map((_, i) => rate(all.reduce((a, x) => a + x.missed[i], 0), seconds)).join('/') + ', ' + SCREENS.map((_, i) => rate(s.reduce((a, x) => a + x.missed[i], 0), length)).join('/'));
    if (its.length) {
      const by = new Map(), extraAll = its.reduce((a, l) => a + l.ms - l.usual, 0);
      for (const l of its) for (const q of l.pieces) { const k = q.why === 'WORKING' && q.mod === '?' ? 'WORKING, not looked at' : q.why; by.set(k, (by.get(k) || 0) + q.ms); }
      const mods = new Map();
      for (const l of its) for (const q of l.pieces) if (q.mod !== '?') { const k = `${q.why} ${q.mod} ${q.line}`; mods.set(k, (mods.get(k) || 0) + q.ms); }
      console.log('      extra time: ' + [...by].sort((a, b) => b[1] - a[1]).map(([k, ms]) => `${k} ${percent(ms, extraAll)}`).join(', '));
      if (its.length > 3) console.log('      most: ' + [...mods].sort((a, b) => b[1] - a[1]).slice(0, 6).map(([k, ms]) => `${k} ${percent(ms, extraAll)}`).join(' | '));
    }
  }

  const planted = lines(path.join(dir, 'debug.log')).map((l) => /PLANTED (\w+) (\d+) (\d+)/.exec(l)).filter(Boolean).map((m) => ({ what: m[1], at: +m[2], ms: +m[3] })).filter((x) => x.ms < 100 && WANTED[x.what]);
  if (planted.length) {
    console.log('short plants     found   mainly right   share of the extra time that is right (all of its kind together)');
    for (const what of Object.keys(WANTED)) {
      const mine = planted.filter((x) => x.what === what), [whys, named] = WANTED[what];
      let found = 0, right = 0, good = 0, all = 0;
      const wrong = [];
      for (const x of mine) {
        const l = t.late.filter((y) => y.at <= x.at + 2 && y.at + y.ms >= x.at + x.ms - 2).sort((a, b) => b.ms - a.ms)[0];
        if (!l) { wrong.push(`${x.ms} ms: not found`); continue; }
        found++;
        const ok = l.pieces.filter((q) => whys.includes(q.why) && (!named || q.mod === 'perfdrive')).reduce((a, q) => a + q.ms, 0);
        good += ok; all += l.ms - l.usual;
        if (whys.includes(l.main)) right++;
        else wrong.push(`${l.ms.toFixed(0)} ms ${l.main} (${l.pieces.map((q) => `${q.why} ${q.mod} ${q.ms.toFixed(1)}`).join(', ')}; ran ${l.ran.toFixed(1)}, ${l.looks} looks)`);
      }
      console.log(`  ${what.padEnd(10)} ${String(found).padStart(6)}/${mine.length} ${String(right).padStart(8)}/${mine.length}   ${percent(good, all)}`);
      wrong.slice(0, 6).forEach((w) => console.log('       ' + w));
    }
  }

  const blocks = (n) => { const g = groups.get(n) || [], by = new Map(); for (const x of g) { if (!by.has(x.phase)) by.set(x.phase, []); by.get(x.phase).push(x); } return [...by.values()]; };
  if (groups.has('known-on') && groups.has('known-off')) {
    console.log('Snag on and off, the same stretch again and again:');
    for (const n of ['known-on', 'known-off']) {
      const b = blocks(n).map((g) => { const s = g.reduce((a, x) => a + x.ms, 0) / 1000; return { rate: g.length / s, mid: mid(g.map((x) => x.ms)), late: g.filter((x) => x.late).length / s, extra: g.filter((x) => x.late).reduce((a, x) => a + x.ms - x.usual, 0) / s, missed: g.reduce((a, x) => a + x.missed[0], 0) / s }; });
      const show = (k, d) => b.map((x) => x[k].toFixed(d)).join(' ');
      console.log(`  ${n.padEnd(10)} pictures/s ${show('rate', 0)} | middle ms ${show('mid', 2)} | late/s ${show('late', 2)} | extra ms/s ${show('extra', 1)} | missed at 60 a second ${show('missed', 2)}`);
    }
  }
}
