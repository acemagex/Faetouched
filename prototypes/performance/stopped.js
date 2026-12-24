// How much of the late frames and ticks lies inside a stop of the whole program (Java's "safepoints"), by the kind of stop.
//   node prototypes/performance/stopped.js <run> [run ...] [--phase start-of-name] [--frame 50] [--tick 100]
// A stop has two parts. "Reaching": Java waits until each running thread has come to a halt; one that Windows gives no processor keeps all others
// waiting. "At": the work itself. A stop isn't always the cause: on a full computer both have the same reason. States in turn settle that (scenes/spark.txt).
// The log's clock and the recorder's differ by some tens of milliseconds. The script finds the shift at which the memory pauses fall into the longest frames.
'use strict';
const fs = require('fs');
const path = require('path');
const env = require('./env.js');

const argv = process.argv.slice(2);
const opt = (name, other) => { const i = argv.indexOf('--' + name); return i < 0 ? other : argv.splice(i, 2)[1]; };
const only = opt('phase', ''), overFrame = Number(opt('frame', 50)), overTick = Number(opt('tick', 100));
if (!argv.length) env.fail('stopped.js <run> [run ...] [--phase start-of-name] [--frame 50] [--tick 100]');

/** Starts in ms of nanoTime. */
function starts(dir, row, file) {
  const names = fs.readFileSync(path.join(dir, 'columns.txt'), 'utf8').split(/\r?\n/)[row].split(' ')[1].split(',');
  const buf = fs.readFileSync(path.join(dir, file)), w = names.length * 8, at = names.indexOf('start') * 8, out = [];
  if (buf.length < w) return out;
  const little = buf.readBigInt64LE(0) > 0n && buf.readBigInt64LE(0) < 1n << 60n;
  for (let i = 0; i < Math.floor(buf.length / w); i++) out.push(Number(little ? buf.readBigInt64LE(i * w + at) : buf.readBigInt64BE(i * w + at)) / 1e6);
  return out;
}

/** The last start at or before t. */
function find(s, t) {
  let a = 0, b = s.length - 1;
  while (a < b) { const m = (a + b + 1) >> 1; if (s[m] <= t) a = m; else b = m - 1; }
  return a;
}

for (const run of argv) {
  const dir = path.join(env.work(), 'runs', run);
  const clock = /^clock (\d+),(\d+)/m.exec(fs.readFileSync(path.join(dir, 'columns.txt'), 'utf8'));
  if (!clock) env.fail(`${run}: no clock line`);
  const zero = Number(clock[1]) / 1e6 - Number(clock[2]);
  const stops = [];
  for (const l of fs.readFileSync(path.join(dir, 'perf-gc.log'), 'utf8').split(/\r?\n/)) {
    const m = /^\[(\d+)ns\].*Safepoint "(\w+)".*Reaching safepoint: (\d+) ns.* Total: (\d+) ns/.exec(l);
    if (m) stops.push({ kind: m[2] === 'ThreadDump' ? 'spark' : /^(G1|Collect)/.test(m[2]) ? 'memory' : 'other', to: zero + Number(m[1]) / 1e6, ms: Number(m[4]) / 1e6, reach: Number(m[3]) / 1e6 });
  }
  const frames = starts(dir, 0, 'frames.bin'), ticks = starts(dir, 1, 'ticks.bin');
  const pauses = stops.filter((s) => s.kind === 'memory' && s.ms > 10 && s.to > frames[0] && s.to < frames[frames.length - 1]);
  let shift = 0, best = -1;
  for (let d = -100; d <= 100; d += 1) {
    let sum = 0;
    for (const p of pauses) { const i = find(frames, p.to + d - p.ms / 2); if (i + 1 < frames.length) sum += Math.min(60, frames[i + 1] - frames[i]); }
    if (sum > best) { best = sum; shift = d; }
  }
  for (const s of stops) { s.to += shift; s.from = s.to - s.ms; }
  const marks = fs.readFileSync(path.join(dir, 'phases.csv'), 'utf8').split(/\r?\n/).slice(1).filter(Boolean).map((l) => l.split(',')).map((p) => ({ name: p[1], from: Number(p[2]) / 1e6 }));
  marks.forEach((m, i) => { m.to = i + 1 < marks.length ? marks[i + 1].from : Infinity; });
  console.log(`\n${run} (log's clock moved by ${shift} ms, from ${pauses.length} pauses)`);
  for (const name of new Set(marks.map((m) => m.name))) {
    if (name === '-' || name === 'start' || !name.startsWith(only)) continue;
    const spans = marks.filter((m) => m.name === name);
    const within = (t) => spans.some((m) => t >= m.from && t < m.to);
    const here = stops.filter((s) => within(s.from)), all = spans.reduce((a, m) => a + Math.min(m.to, frames[frames.length - 1]) - m.from, 0);
    const spark = here.filter((s) => s.kind === 'spark');
    const total = (list, f) => list.reduce((a, s) => a + f(s), 0);
    console.log(`  ${name}, ${(all / 1000).toFixed(0)} s: spark's stops ${(100 * total(spark, (s) => s.ms) / all).toFixed(1)}% of the time (${(100 * total(spark, (s) => s.reach) / Math.max(1e-9, total(spark, (s) => s.ms))).toFixed(0)}% of it reaching), ${spark.filter((s) => s.ms > 10).length} over 10 ms, ${spark.filter((s) => s.ms > 50).length} over 50 ms, longest ${Math.max(0, ...spark.map((s) => s.ms)).toFixed(0)} ms`);
    for (const [what, list, over] of [['frames', frames, overFrame], ['ticks', ticks, overTick]]) {
      let n = 0, time = 0, k = 0;
      const inside = { spark: 0, memory: 0, other: 0 }, half = { spark: 0, memory: 0, other: 0 };
      for (let i = 0; i + 1 < list.length; i++) {
        const from = list[i], to = list[i + 1];
        if (to - from <= over || !within(from)) continue;
        n++; time += to - from;
        const mine = { spark: 0, memory: 0, other: 0 };
        while (k < stops.length && stops[k].to < from) k++;
        for (let j = k; j < stops.length && stops[j].from < to; j++) mine[stops[j].kind] += Math.max(0, Math.min(to, stops[j].to) - Math.max(from, stops[j].from));
        for (const key of Object.keys(mine)) { inside[key] += mine[key]; if (mine[key] >= (to - from) / 2) half[key]++; }
      }
      if (n) console.log(`    ${String(n).padStart(5)} late ${what.padEnd(6)} ${(time / 1000).toFixed(1).padStart(6)} s: inside spark's stops ${(100 * inside.spark / time).toFixed(0)}%, memory ${(100 * inside.memory / time).toFixed(0)}%, other ${(100 * inside.other / time).toFixed(0)}%; at least half inside spark's stops: ${half.spark}, memory ${half.memory}`);
    }
  }
}
