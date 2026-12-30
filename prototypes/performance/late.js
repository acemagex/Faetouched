// Every late frame of a run on a line of its own: in which block it fell, how far into it, how long it took, and what the drawing thread
// was mostly doing meanwhile. For runs with few late frames, where a rate a minute hides that one cause or one moment made them all.
//   node prototypes/performance/late.js <run> [run ...] [--over 50] [--phase start-of-name] [--thread render]
// With --ticks it lists the world's long ticks instead, with the server thread's own processor time and its wait for land in each.
//   node prototypes/performance/late.js <run> --ticks --over 1000 [--top 4]
// Each look counts for the time until the next one, since the recorder looks less often the longer a stall lasts.
'use strict';
const fs = require('fs');
const path = require('path');
const env = require('./env.js');

const argv = process.argv.slice(2);
const opt = (name, other) => { const i = argv.indexOf('--' + name); return i < 0 ? other : argv.splice(i, 2)[1]; };
const flag = (name) => { const i = argv.indexOf('--' + name); return i >= 0 && argv.splice(i, 1).length > 0; };
opt('work'); // env.js reads it, and it is no run
const ticks = flag('ticks');
const over = Number(opt('over', 50)), only = opt('phase', ''), thread = opt('thread', ticks ? 'server' : 'render'), show = Number(opt('top', 2));
if (!argv.length) env.fail('late.js <run> [run ...] [--over 50] [--phase start-of-name] [--thread render] [--ticks] [--top 2]');

/** The rows of frames.bin or ticks.bin as objects, by the names in columns.txt. */
function rows(dir, kind) {
  const line = fs.readFileSync(path.join(dir, 'columns.txt'), 'utf8').split(/\r?\n/).find((l) => l.startsWith(kind + ' '));
  if (!line) env.fail(`${dir}: no columns for ${kind}`);
  const names = line.split(' ')[1].split(','), buf = fs.readFileSync(path.join(dir, kind + '.bin')), w = names.length * 8;
  const little = buf.readBigInt64LE(0) > 0n && buf.readBigInt64LE(0) < 1n << 60n, out = [];
  for (let i = 0; i < Math.floor(buf.length / w); i++) out.push(Object.fromEntries(names.map((n, k) => [n, Number(little ? buf.readBigInt64LE(i * w + k * 8) : buf.readBigInt64BE(i * w + k * 8))])));
  return out;
}

/** The innermost line that says who asked: not Java's own, not a wrapper of the graphics library, not a hook's generated name. */
const plain = /^(java|jdk|sun|com\.google|org\.lwjgl|com\.mojang\.blaze3d)/;
function who(lines) {
  const clean = lines.map((l) => l.trim().replace(/^[\w.]+\//, '').replace(/:-?\d+$/, ''));
  const asked = clean.find((l) => l && !plain.test(l)) || '';
  const inner = (clean[0] || '').split('.').slice(-2).join('.');
  return inner === asked.split('.').slice(-2).join('.') ? asked : `${inner} < ${asked}`;
}

for (const run of argv) {
  const dir = fs.existsSync(path.join(run, 'columns.txt')) ? run : path.join(env.work(), 'runs', run);
  const phases = fs.readFileSync(path.join(dir, 'phases.csv'), 'utf8').split(/\r?\n/).slice(1).filter(Boolean).map((l) => l.split(',')).map((p) => ({ name: p[1], from: Number(p[2]) }));
  const stacks = new Map();
  let id = null;
  for (const l of fs.readFileSync(path.join(dir, 'stacks.txt'), 'utf8').split(/\r?\n/)) { if (l[0] === '#') { id = l.slice(1).trim(); stacks.set(id, []); } else if (id !== null && l) stacks.get(id).push(l); }
  const samples = fs.readFileSync(path.join(dir, 'samples.csv'), 'utf8').split(/\r?\n/).slice(1).filter(Boolean).map((l) => l.split(',')).filter((c) => c[2] === thread).map((c) => ({ at: Number(c[0]), stack: c[5], state: c[6] }));
  const all = rows(dir, ticks ? 'ticks' : 'frames'), count = new Map();
  const long = ticks
    ? all.map((r) => ({ from: r.start, to: r.start + r.length, note: `ran ${(r.cpu / 1e6).toFixed(0).padStart(5)} ms, waited for land ${(r.chunkWait / 1e6).toFixed(0).padStart(5)} ms  ` }))
    : all.slice(0, -1).map((r, k) => ({ from: r.start, to: all[k + 1].start, note: '' }));
  console.log(`\n${run}: ${ticks ? 'ticks' : 'frames'} over ${over} ms`);
  phases.forEach((p, i) => {
    const end = i + 1 < phases.length ? phases[i + 1].from : Infinity;
    if (!p.name.startsWith(only) || p.name === 'start' || (p.name === '-' && !ticks)) return;
    for (const f of long) {
      const ms = (f.to - f.from) / 1e6;
      if (f.from < p.from || f.from >= end || ms <= over) continue;
      const seen = new Map(), looks = samples.filter((x) => x.at >= f.from && x.at <= f.to);
      looks.forEach((x, n) => {
        const t = (x.state === 'BLOCKED' ? 'BLOCKED ' : '') + who(stacks.get(x.stack) || []);
        seen.set(t, (seen.get(t) || 0) + Math.max(1, (n + 1 < looks.length ? looks[n + 1].at : f.to) - x.at));
      });
      const top = [...seen].sort((a, b) => b[1] - a[1]), sum = top.reduce((n, t) => n + t[1], 0);
      if (top.length) count.set(top[0][0], (count.get(top[0][0]) || 0) + 1);
      console.log(`  block ${String(i).padStart(3)} ${p.name.padEnd(10)} +${((f.from - p.from) / 1e9).toFixed(1).padStart(5)} s ${ms.toFixed(0).padStart(6)} ms  ${f.note}${top.slice(0, show).map((t) => `${Math.round(100 * t[1] / sum)}% ${t[0]}`).join(' | ') || 'no sample'}`);
    }
  });
  console.log('  most seen: ' + [...count].sort((a, b) => b[1] - a[1]).map((c) => `${c[1]} x ${c[0]}`).join(' | '));
}
