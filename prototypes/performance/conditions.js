// How the computer stood during each part of a run, and whether that part counts.
//   node prototypes/performance/conditions.js <run> [run ...] [--phase name] [--all]
//   node prototypes/performance/conditions.js --gate [--busy 40] [--free 12.5]     is the computer fit for a timed run now? Looks for up to six
//       minutes. A run whose two halves take turns (alternate.js) may start on a busier computer: both halves see the same load.
//   node prototypes/performance/conditions.js --pair <run a> <run b> --phase name      may these two be compared?
// From Windows' own figures (machine.csv, each second) and the other programs' processor use (programs.csv, every ten seconds).
// The limits were set on 2026-12-23 from the first runs, before any matched pair was read.
'use strict';
const fs = require('fs');
const os = require('os');
const path = require('path');
const env = require('./env.js');
const { big } = require('./others.js');

/** Beyond one of these a part of a run does not count. */
const LIMIT = {
  others: 5,      // processors taken by other programs, mean
  freeGb: 3,      // free memory, the lowest second
  pages: 5000,    // pages of 4 KB read back from disk a second, mean
};
/** Two runs are alike when they differ by no more than this. */
const ALIKE = {
  others: 1.5,    // processors
  freeGb: 2,      // mean free memory
};

function changed(run, what) {
  const dir = fs.existsSync(path.join(run, 'run.json')) ? run : path.join(env.work(), 'runs', run);
  return JSON.parse(fs.readFileSync(path.join(dir, 'run.json'), 'utf8')).changed.includes(what);
}

/** Before a start: the game takes about 8.5 GB, and a start of its own must leave the limits above within reach. */
const START = { busy: 40, freeGb: 12.5 }; // percent of the processor, GB (a run that began with 11.6 GB fell to 2.2)
const PATIENCE = 6; // minutes

async function gate() {
  const load = () => os.cpus().reduce((s, c) => { const all = Object.values(c.times).reduce((x, y) => x + y, 0); return [s[0] + all - c.times.idle, s[1] + all]; }, [0, 0]);
  let last = '';
  const others = big();
  if (others.length) { // it won't close within minutes, so the turn goes back at once
    console.log('LET GO: too big to measure beside: ' + others.join('; '));
    process.exitCode = 7;
    return;
  }
  for (const end = Date.now() + PATIENCE * 60000; Date.now() < end;) {
    const a = load();
    await new Promise((r) => setTimeout(r, 20000));
    const b = load(), busy = 100 * (b[0] - a[0]) / (b[1] - a[1]), freeGb = os.freemem() / 2 ** 30;
    last = `${busy.toFixed(0)}% of the processor in use (at most ${START.busy}), ${freeGb.toFixed(1)} GB free (at least ${START.freeGb})`;
    if (busy <= START.busy && freeGb >= START.freeGb) { console.log('fit: ' + last); return; }
  }
  console.log('LET GO: the computer is not fit for a timed run: ' + last);
  process.exitCode = 5;
}

const argv = process.argv.slice(2);
const flag = (name) => { const i = argv.indexOf('--' + name); if (i >= 0) argv.splice(i, 1); return i >= 0; };
const opt = (name) => { const i = argv.indexOf('--' + name); return i < 0 ? undefined : argv.splice(i, 2)[1]; };

function read(run) {
  const dir = fs.existsSync(path.join(run, 'phases.csv')) ? run : path.join(env.work(), 'runs', run);
  const lines = (f) => fs.existsSync(path.join(dir, f)) ? fs.readFileSync(path.join(dir, f), 'utf8').split(/\r?\n/).filter(Boolean) : [];
  const phases = lines('phases.csv').slice(1).map((l) => l.split(','));
  // "date","queue","idle %","pages read from disk/s","free MB","page faults/s", and since 2026-12-23, 19:05: "page file % used","pages written out/s","committed bytes"
  const machine = lines('machine.csv').filter((l) => /^"\d/.test(l)).map((l) => l.split(',').map((x) => x.slice(1, -1)))
    .map((c) => ({ at: new Date(c[0]).getTime(), queue: Number(c[1]), idle: Number(c[2]), pages: Number(c[3]), freeGb: Number(c[4]) / 1024, faults: Number(c[5]),
      file: c.length > 6 ? Number(c[6]) : NaN, out: c.length > 7 ? Number(c[7]) : NaN, committed: c.length > 8 ? Number(c[8]) / 2 ** 30 : NaN })).filter((x) => Number.isFinite(x.freeGb));
  const programs = lines('programs.csv').map((l) => l.split(',')).map(([t, n, v]) => ({ at: Number(t), name: n, cores: Number(v) * os.cpus().length / 100 }))
    .filter((p) => p.cores <= os.cpus().length); // Windows' counter once gave one program 806% of the whole computer, and a quiet part of a run did not count
  return { run, phases, machine, programs };
}

function part(r, name) {
  const spans = r.phases.map((p, i) => [p[1], Number(p[3]), i + 1 < r.phases.length ? Number(r.phases[i + 1][3]) : Infinity]).filter((s) => s[0] === name);
  const inside = (t) => spans.some((s) => t >= s[1] && t < s[2]);
  const m = r.machine.filter((x) => inside(x.at)), p = r.programs.filter((x) => inside(x.at) && !['idle', '_total'].includes(x.name));
  const looks = new Set(p.map((x) => x.at)).size;
  if (!m.length) return null;
  const mean = (k) => m.reduce((s, x) => s + x[k], 0) / m.length;
  const c = {
    run: r.run, phase: name, seconds: m.length, idle: mean('idle'), queue: mean('queue'), pages: mean('pages'), mostPages: Math.max(...m.map((x) => x.pages)), faults: mean('faults'),
    freeGb: mean('freeGb'), leastGb: Math.min(...m.map((x) => x.freeGb)), looks, file: mean('file'), mostFile: Math.max(...m.map((x) => x.file)), out: mean('out'), committed: mean('committed'),
    others: looks ? p.filter((x) => x.name !== 'java').reduce((s, x) => s + x.cores, 0) / looks : NaN, java: looks ? p.filter((x) => x.name === 'java').reduce((s, x) => s + x.cores, 0) / looks : NaN,
  };
  c.why = [];
  if (!(c.others <= LIMIT.others)) c.why.push(Number.isNaN(c.others) ? 'no look at other programs' : `other programs took ${c.others.toFixed(1)} processors`);
  if (!(c.leastGb >= LIMIT.freeGb)) c.why.push(`only ${c.leastGb.toFixed(1)} GB free`);
  if (!(c.pages <= LIMIT.pages)) c.why.push(`${Math.round(c.pages)} pages a second from disk`);
  return c;
}

const pair = flag('pair'), before = flag('gate'), all = flag('all'), only = opt('phase');
opt('work');
if (!before && (!argv.length || (pair && (argv.length !== 2 || !only)))) env.fail('conditions.js <run> [run ...] [--phase name] [--all], or --pair <run a> <run b> --phase name');

if (before) { START.busy = Number(opt('busy') || START.busy); START.freeGb = Number(opt('free') || START.freeGb); gate(); }
else if (pair) {
  const [a, b] = argv.map((r) => part(read(r), only));
  if (!a || !b) env.fail(`no Windows figures for phase ${only} in one of the two`);
  const why = [...a.why.map((w) => `${a.run}: ${w}`), ...b.why.map((w) => `${b.run}: ${w}`)];
  if (Math.abs(a.others - b.others) > ALIKE.others) why.push(`other programs differ by ${Math.abs(a.others - b.others).toFixed(1)} processors`);
  if (Math.abs(a.freeGb - b.freeGb) > ALIKE.freeGb) why.push(`free memory differs by ${Math.abs(a.freeGb - b.freeGb).toFixed(1)} GB`);
  // the game skips its sounds while the volume is nothing, so a silent run does a little less work (runs before 2026-12-23, 21:00 had sound)
  const differ = (what) => changed(argv[0], what) !== changed(argv[1], what);
  if (differ('muted')) why.push(`one had sound and one was silent`);
  if (differ('hidden desktop')) why.push(`one ran on the hidden desktop, where frames are handed over faster`);
  console.log(`${a.run} and ${b.run}, ${only}: ${why.length ? 'UNDECIDED, not alike: ' + why.join('; ') : 'alike'}`);
  for (const c of [a, b]) {
    const known = (x, digits) => (Number.isFinite(x) ? x.toFixed(digits) : 'not logged');
    console.log(`  ${c.run}: free memory ${c.freeGb.toFixed(1)} GB (least ${c.leastGb.toFixed(1)}), page file ${known(c.file, 1)}% used (most ${known(c.mostFile, 1)}), pages a second in ${c.pages.toFixed(0)} and out ${known(c.out, 0)}, committed ${known(c.committed, 1)} GB, other programs ${c.others.toFixed(1)} processors`);
  }
  process.exitCode = why.length ? 2 : 0;
} else {
  console.log(`limits: other programs at most ${LIMIT.others} processors of ${os.cpus().length} on average, never less than ${LIMIT.freeGb} GB free, at most ${LIMIT.pages} pages a second from disk\n`);
  console.log('run'.padEnd(22) + 'phase'.padEnd(15) + ['s', 'game', 'others', 'idle %', 'waiting', 'free GB', 'least', 'disk pg/s', 'most', 'faults/s'].map((x) => x.padStart(10)).join('') + '  counts');
  for (const name of argv) {
    const r = read(name);
    for (const ph of [...new Set(r.phases.map((p) => p[1]))].filter((x) => only ? x === only : all || !['-', 'start'].includes(x))) {
      const c = part(r, ph);
      if (!c) { console.log(name.padEnd(22) + ph.padEnd(15) + '  no figures from Windows'); continue; }
      console.log(name.padEnd(22) + ph.padEnd(15) + [c.seconds, c.java.toFixed(1), c.others.toFixed(1), c.idle.toFixed(0), c.queue.toFixed(1), c.freeGb.toFixed(1), c.leastGb.toFixed(1), c.pages.toFixed(0), c.mostPages.toFixed(0), c.faults.toFixed(0)].map((x) => String(x).padStart(10)).join('')
        + '  ' + (c.why.length ? 'NO: ' + c.why.join('; ') : 'yes'));
    }
  }
}
