// Compares two states that take turns within one run (A B B A or B A A B, over and over).
//   node prototypes/performance/alternate.js <run> [run ...] --a <phase> --b <phase> [--skip 0.5]
// Each round of four blocks gives one ratio B/A. The range is where 95% of 4000 resamplings of the rounds fall: if it holds 1.00,
// this run cannot tell the two apart. The first part of a second of each block is left out, as the switch itself falls into it.
// Other phases between the four blocks do no harm, so a round may step through more than two states: 3 5 7 10 10 7 5 3.
// The last lines are the server's: whether what helps the picture costs the world.
'use strict';
const fs = require('fs');
const path = require('path');
const env = require('./env.js');

const argv = process.argv.slice(2);
const opt = (name, other) => { const i = argv.indexOf('--' + name); return i < 0 ? other : argv.splice(i, 2)[1]; };
const a = opt('a'), b = opt('b'), skip = Number(opt('skip', 0.5)) * 1e9;
opt('work'); // env.js reads it, and it is no run
if (!argv.length || !a || !b) env.fail('alternate.js <run> [run ...] --a <phase> --b <phase> [--skip seconds]');

function table(dir, line, file) {
  const names = fs.readFileSync(path.join(dir, 'columns.txt'), 'utf8').split(/\r?\n/)[line].split(' ')[1].split(',');
  const buf = fs.readFileSync(path.join(dir, file)), w = names.length * 8;
  if (buf.length < w) env.fail(path.basename(dir) + ' has no rows in ' + file + ': the game did not get that far');
  const little = buf.readBigInt64LE(0) > 0n && buf.readBigInt64LE(0) < 1n << 60n;
  const at = (i, c) => Number(little ? buf.readBigInt64LE(i * w + c * 8) : buf.readBigInt64BE(i * w + c * 8));
  return { n: Math.floor(buf.length / w), at: (i, name) => at(i, names.indexOf(name)) };
}
function frames(dir) {
  const t = table(dir, 0, 'frames.bin'), out = [];
  for (let i = 0; i + 1 < t.n; i++) out.push({ start: t.at(i, 'start'), ms: (t.at(i + 1, 'start') - t.at(i, 'start')) / 1e6, cpu: t.at(i, 'cpu') / 1e6 });
  return out;
}
function ticks(dir) {
  const t = table(dir, 1, 'ticks.bin'), out = [];
  for (let i = 0; i < t.n; i++) out.push({ start: t.at(i, 'start'), ms: t.at(i, 'length') / 1e6, land: t.at(i, 'chunkWait') / 1e6, fresh: t.at(i, 'chunksNew') });
  return out;
}

const median = (v) => v.slice().sort((x, y) => x - y)[v.length >> 1];
const sum = (v) => v.reduce((s, x) => s + x, 0);
function measure(fs1) {
  const ms = fs1.map((f) => f.ms), total = sum(ms);
  return { n: ms.length, total, median: median(ms), mean: total / ms.length, cpu: sum(fs1.map((f) => f.cpu)) / ms.length, over50: ms.filter((x) => x > 50).length * 60000 / total, over100: ms.filter((x) => x > 100).length * 60000 / total };
}

// a small generator with a fixed start, so that the same run gives the same range every time
let seed = 12345;
const random = () => { seed = (Math.imul(seed, 1103515245) + 12345) & 0x7fffffff; return seed / 0x80000000; };
function range(ratios) {
  const logs = ratios.map(Math.log), means = [];
  for (let i = 0; i < 4000; i++) { let s = 0; for (let k = 0; k < logs.length; k++) s += logs[Math.floor(random() * logs.length)]; means.push(s / logs.length); }
  means.sort((x, y) => x - y);
  return [Math.exp(sum(logs) / logs.length), Math.exp(means[100]), Math.exp(means[3899])];
}

for (const run of argv) {
  const dir = fs.existsSync(path.join(run, 'columns.txt')) ? run : path.join(env.work(), 'runs', run);
  const rows = frames(dir), tickRows = ticks(dir);
  const phases = fs.readFileSync(path.join(dir, 'phases.csv'), 'utf8').split(/\r?\n/).slice(1).filter(Boolean).map((l) => l.split(','));
  const blocks = [];
  phases.forEach((p, i) => {
    if (p[1] !== a && p[1] !== b) return;
    const from = Number(p[2]) + skip, to = i + 1 < phases.length ? Number(phases[i + 1][2]) : Infinity;
    blocks.push({ side: p[1] === a ? 'a' : 'b', seconds: (to - from) / 1e9, ticks: tickRows.filter((k) => k.start >= from && k.start < to), frames: rows.filter((f) => f.start >= from && f.start + f.ms * 1e6 <= to) });
  });
  if (!blocks.length || blocks.length % 4) env.fail(`${run}: ${blocks.length} blocks of ${a} and ${b}, not a whole number of rounds of four`);
  const rounds = [];
  for (let i = 0; i < blocks.length; i += 4) {
    const four = blocks.slice(i, i + 4), of = (s) => four.filter((x) => x.side === s).flatMap((x) => x.frames);
    const order = four.map((x) => x.side).join('');
    if (order !== 'abba' && order !== 'baab') env.fail(`${run}: round ${i / 4 + 1} is ${order}, not abba or baab`);
    rounds.push({ a: measure(of('a')), b: measure(of('b')) });
  }
  const all = (s) => measure(blocks.filter((x) => x.side === s).flatMap((x) => x.frames)), A = all('a'), B = all('b');
  console.log(`\n${run}: ${a} (A) against ${b} (B), ${rounds.length} rounds, ${A.n} and ${B.n} frames`);
  for (const [k, label, digits] of [['median', 'median frame, ms', 3], ['mean', 'mean frame, ms', 3], ['cpu', 'render thread at work in a frame, ms', 3]]) {
    const [r, lo, hi] = range(rounds.map((x) => x.b[k] / x.a[k]));
    console.log(`  ${label.padEnd(38)} A ${A[k].toFixed(digits)}  B ${B[k].toFixed(digits)}  B/A ${r.toFixed(3)} (${lo.toFixed(3)} to ${hi.toFixed(3)})`);
  }
  for (const [k, label] of [['over50', 'frames over 50 ms a minute'], ['over100', 'frames over 100 ms a minute']]) {
    const more = rounds.filter((x) => x.b[k] > x.a[k]).length, fewer = rounds.filter((x) => x.b[k] < x.a[k]).length;
    const count = (m) => Math.round(m[k] * m.total / 60000);
    console.log(`  ${label.padEnd(38)} A ${A[k].toFixed(1)} (${count(A)} in ${(A.total / 1000).toFixed(0)} s)  B ${B[k].toFixed(1)} (${count(B)} in ${(B.total / 1000).toFixed(0)} s)  B more in ${more} rounds, fewer in ${fewer}`);
  }
  const server = (s) => {
    const x = blocks.filter((y) => y.side === s), k = x.flatMap((y) => y.ticks), secs = sum(x.map((y) => y.seconds)), long = k.map((y) => y.ms).sort((p, q) => p - q);
    const fresh = sum(x.map((y) => (y.ticks.length ? y.ticks[y.ticks.length - 1].fresh - y.ticks[0].fresh : 0))); // chunksNew is a running total
    return `${(k.length / secs).toFixed(1)} ticks a second, median ${(long[long.length >> 1] || 0).toFixed(1)} ms, mean ${(sum(long) / k.length).toFixed(1)} ms, ${(long.filter((y) => y > 50).length * 60 / secs).toFixed(0)} a minute over 50 ms, longest ${(long[long.length - 1] || 0).toFixed(0)} ms, ${(fresh / secs).toFixed(1)} new chunks a second; without the waits for unfinished land mean ${(sum(k.map((y) => y.ms - y.land)) / k.length).toFixed(1)} ms, ${k.filter((y) => y.ms - y.land > 50).length} instead of ${long.filter((y) => y > 50).length} over 50 ms`;
  };
  console.log(`  server A ${server('a')}\n  server B ${server('b')}`);
}
