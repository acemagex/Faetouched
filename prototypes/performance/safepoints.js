// Java's own log of its stops of the whole game (-Xlog:safepoint, perf-gc.log of a run), on the recorder's clock. For stopped.js and snag.js.
'use strict';
const fs = require('fs');
const path = require('path');

/** The starts of all frames (row 0, frames.bin) or ticks (row 1, ticks.bin) of a run, in ms of nanoTime. */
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

/**
 * All stops, in ms of nanoTime. The log's clock and the recorder's differ by some tens of milliseconds: the shift is the one at which the memory
 * pauses fall into the longest frames.
 */
function read(dir, frames) {
  const clock = /^clock (\d+),(\d+)/m.exec(fs.readFileSync(path.join(dir, 'columns.txt'), 'utf8'));
  if (!clock) return null;
  const zero = Number(clock[1]) / 1e6 - Number(clock[2]);
  const stops = [];
  for (const l of fs.readFileSync(path.join(dir, 'perf-gc.log'), 'utf8').split(/\r?\n/)) {
    const m = /^\[(\d+)ns\].*Safepoint "(\w+)".*Reaching safepoint: (\d+) ns.* Total: (\d+) ns/.exec(l);
    if (m) stops.push({ kind: m[2] === 'ThreadDump' ? 'spark' : /^(G1|Collect)/.test(m[2]) ? 'memory' : 'other', to: zero + Number(m[1]) / 1e6, ms: Number(m[4]) / 1e6, reach: Number(m[3]) / 1e6 });
  }
  const pauses = stops.filter((s) => s.kind === 'memory' && s.ms > 10 && s.to > frames[0] && s.to < frames[frames.length - 1]);
  let shift = 0, best = -1;
  for (let d = -100; d <= 100; d += 1) {
    let sum = 0;
    for (const p of pauses) { const i = find(frames, p.to + d - p.ms / 2); if (i + 1 < frames.length) sum += Math.min(60, frames[i + 1] - frames[i]); }
    if (sum > best) { best = sum; shift = d; }
  }
  for (const s of stops) { s.to += shift; s.from = s.to - s.ms; }
  return { stops, shift, pauses: pauses.length };
}

module.exports = { starts, find, read };
