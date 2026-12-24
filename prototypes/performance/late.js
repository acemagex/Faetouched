// Every late frame of a run on a line of its own: in which block it fell, how far into it, how long it took, and what the drawing thread
// was mostly doing meanwhile. For runs with few late frames, where a rate a minute hides that one cause or one moment made them all.
//   node prototypes/performance/late.js <run> [run ...] [--over 50] [--phase start-of-name] [--thread render]
'use strict';
const fs = require('fs');
const path = require('path');
const env = require('./env.js');

const argv = process.argv.slice(2);
const opt = (name, other) => { const i = argv.indexOf('--' + name); return i < 0 ? other : argv.splice(i, 2)[1]; };
const over = Number(opt('over', 50)), only = opt('phase', ''), thread = opt('thread', 'render');
if (!argv.length) env.fail('late.js <run> [run ...] [--over 50] [--phase start-of-name] [--thread render]');

function starts(dir) {
  const names = fs.readFileSync(path.join(dir, 'columns.txt'), 'utf8').split(/\r?\n/)[0].split(' ')[1].split(',');
  const buf = fs.readFileSync(path.join(dir, 'frames.bin')), w = names.length * 8, at = names.indexOf('start') * 8;
  const little = buf.readBigInt64LE(0) > 0n && buf.readBigInt64LE(0) < 1n << 60n, out = [];
  for (let i = 0; i < Math.floor(buf.length / w); i++) out.push(Number(little ? buf.readBigInt64LE(i * w + at) : buf.readBigInt64BE(i * w + at)));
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
  const s = starts(dir), count = new Map();
  console.log(`\n${run}: frames over ${over} ms`);
  phases.forEach((p, i) => {
    const to = i + 1 < phases.length ? phases[i + 1].from : Infinity;
    if (!p.name.startsWith(only) || p.name === 'start' || p.name === '-') return;
    for (let k = 0; k + 1 < s.length; k++) {
      const ms = (s[k + 1] - s[k]) / 1e6;
      if (s[k] < p.from || s[k] >= to || ms <= over) continue;
      const seen = new Map();
      for (const x of samples) if (x.at >= s[k] && x.at <= s[k + 1]) { const t = (x.state === 'BLOCKED' ? 'BLOCKED ' : '') + who(stacks.get(x.stack) || []); seen.set(t, (seen.get(t) || 0) + 1); }
      const top = [...seen].sort((a, b) => b[1] - a[1]), all = top.reduce((n, t) => n + t[1], 0);
      if (top.length) count.set(top[0][0], (count.get(top[0][0]) || 0) + 1);
      console.log(`  block ${String(i).padStart(3)} ${p.name.padEnd(10)} +${((s[k] - p.from) / 1e9).toFixed(1).padStart(5)} s ${ms.toFixed(0).padStart(6)} ms  ${top.slice(0, 2).map((t) => `${Math.round(100 * t[1] / all)}% ${t[0]}`).join(' | ') || 'no sample'}`);
    }
  });
  console.log('  most seen: ' + [...count].sort((a, b) => b[1] - a[1]).map((c) => `${c[1]} x ${c[0]}`).join(' | '));
}
