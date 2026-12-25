// Every piece of a run by itself: its late frames, the share of its time inside them, and spark's stops of the whole program.
//   node prototypes/performance/pieces.js <run> [run ...] --on <phase> --off <phase>
// A command that switches spark off is run by the game, so on a full computer it arrives late, and a piece called "off" can begin with spark
// still at work. So an "off" piece counts from spark's last stop in it, and an "on" piece from its first. Java's own log says when they were.
// With frames of several seconds the count of late frames says little: "in late frames" is the share of the time that belongs to them.
'use strict';
const fs = require('fs');
const path = require('path');
const env = require('./env.js');
const { starts, find, read } = require('./safepoints.js');

const argv = process.argv.slice(2);
const opt = (name) => { const i = argv.indexOf('--' + name); return i < 0 ? undefined : argv.splice(i, 2)[1]; };
const on = opt('on'), off = opt('off');
if (!argv.length || !on || !off) env.fail('pieces.js <run> [run ...] --on <phase> --off <phase>');

const LATE = 50, REST = 100; // ms: a late frame; what is left out after spark's last stop
const overlap = (a, b, from, to) => Math.max(0, Math.min(b, to) - Math.max(a, from));

/** What happened between two moments. A frame is counted where it begins; its time, "longest" too, only as far as it lies between them. */
function look(frames, stops, from, to) {
  const o = { ms: Math.max(0, to - from), n: 0, late: 0, over100: 0, inLate: 0, inStops: 0, stops: 0, longest: 0 };
  if (!o.ms) return o;
  for (let i = find(frames, from); i + 1 < frames.length && frames[i] < to; i++) {
    const ms = frames[i + 1] - frames[i], here = overlap(frames[i], frames[i + 1], from, to);
    if (ms > LATE) { o.inLate += here; o.longest = Math.max(o.longest, here); }
    if (frames[i] < from) continue;
    o.n++;
    if (ms > LATE) o.late++;
    if (ms > 100) o.over100++;
  }
  for (const s of stops) { const here = overlap(s.from, s.to, from, to); if (here > 0) { o.inStops += here; o.stops++; } }
  return o;
}
const cells = (o) => [(o.ms / 1000).toFixed(1) + ' s', o.n, o.late, (o.ms ? o.late * 60000 / o.ms : 0).toFixed(1), (o.ms ? o.over100 * 60000 / o.ms : 0).toFixed(1), (o.ms ? o.inLate / o.ms * 100 : 0).toFixed(1) + '%',
  o.longest.toFixed(0) + ' ms', o.stops, (o.ms ? o.inStops / o.ms * 100 : 0).toFixed(1) + '%'];
const line = (name, o) => console.log(name.padEnd(30) + cells(o).map((c) => String(c).padStart(12)).join(''));

for (const run of argv) {
  const dir = path.join(env.work(), 'runs', run);
  const frames = starts(dir, 0, 'frames.bin'), log = read(dir, frames);
  if (!log) env.fail(`${run}: no clock line`);
  const spark = log.stops.filter((s) => s.kind === 'spark'), end = frames[frames.length - 1];
  const marks = fs.readFileSync(path.join(dir, 'phases.csv'), 'utf8').split(/\r?\n/).slice(1).filter(Boolean).map((l) => l.split(',')).map((p) => ({ name: p[1], from: Number(p[2]) / 1e6 }));
  const sums = { on: null, off: null }, add = (key, o) => { const s = sums[key]; if (!s) { sums[key] = { ...o }; return; } for (const k in o) s[k] = k === 'longest' ? Math.max(s[k], o[k]) : s[k] + o[k]; };
  console.log(`${run}: the clocks were shifted by ${log.shift} ms, by ${log.pauses} memory pauses`);
  console.log(''.padEnd(30) + ['time', 'frames', 'late', 'late/min', '>100/min', 'in late', 'longest', 'stops', 'in stops'].map((c) => c.padStart(12)).join(''));
  marks.forEach((m, i) => {
    if (m.name !== on && m.name !== off) return;
    const to = Math.min(end, i + 1 < marks.length ? marks[i + 1].from : Infinity);
    const inside = spark.filter((s) => s.to > m.from && s.from < to);
    line(m.name, look(frames, spark, m.from, to));
    let from = m.from;
    if (m.name === off && inside.length) {
      from = Math.min(to, inside[inside.length - 1].to + REST);
      line('  after spark\'s last stop', look(frames, spark, from, to));
    }
    if (m.name === on) {
      from = inside.length ? Math.max(m.from, inside[0].from) : to;
      if (from > m.from + 50) line('  from spark\'s first stop', look(frames, spark, from, to));
    }
    add(m.name === on ? 'on' : 'off', look(frames, spark, from, to));
  });
  const long = frames.slice(0, -1).map((f, i) => ({ f, ms: frames[i + 1] - f })).filter((x) => marks.length > 1 && x.f >= marks[1].from).sort((x, y) => y.ms - x.ms).slice(0, 5);
  console.log('the run\'s longest frames: ' + long.map((x) => `${(x.ms / 1000).toFixed(1)} s, ${(look(frames, spark, x.f, x.f + x.ms).inStops / x.ms * 100).toFixed(0)}% of it in spark's stops`).join('; '));
  for (const key of ['on', 'off']) if (sums[key]) line(`TOGETHER, spark ${key}`, sums[key]);
}
