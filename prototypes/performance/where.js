// Where the late render or server thread stood, by its state: the innermost lines of the sampled stacks, with the share of the samples.
//   node prototypes/performance/where.js <run> [run ...] --phase <name> [--thread render] [--state BLOCKED] [--lines 3] [--top 8] [--skip <text>]
// --skip leaves out innermost lines that hold this text (java.lang.Object.wait, for example), so that the caller shows.
'use strict';
const fs = require('fs');
const path = require('path');
const env = require('./env.js');

const argv = process.argv.slice(2);
const opt = (name, other) => { const i = argv.indexOf('--' + name); return i < 0 ? other : argv.splice(i, 2)[1]; };
const phase = opt('phase'), thread = opt('thread', 'render'), state = opt('state'), lines = Number(opt('lines', 3)), top = Number(opt('top', 8)), skip = opt('skip');
if (!argv.length || !phase) env.fail('where.js <run> [run ...] --phase <name> [--thread render|server] [--state BLOCKED] [--lines n] [--top n]');

for (const run of argv) {
  const dir = path.join(env.work(), 'runs', run);
  const read = (f) => fs.readFileSync(path.join(dir, f), 'utf8').split(/\r?\n/);
  const ids = new Set(read('phases.csv').slice(1).map((l) => l.split(',')).filter((p) => p[1] === phase).map((p) => p[0]));
  if (!ids.size) env.fail(`${run}: no phase ${phase}`);
  // ns,phase,thread,kind,ageMs,stack,state
  const samples = read('samples.csv').slice(1).filter(Boolean).map((l) => l.split(',')).filter((s) => ids.has(s[1]) && s[2] === thread);
  const states = new Map();
  for (const s of samples) states.set(s[6], (states.get(s[6]) || 0) + 1);
  const wanted = state ? samples.filter((s) => s[6] === state) : samples, need = new Set(wanted.map((s) => s[5]));
  const stacks = new Map();
  let id = null;
  for (const l of read('stacks.txt')) {
    if (l[0] === '#') { id = l.slice(1); if (need.has(id)) stacks.set(id, []); }
    else if (stacks.has(id) && l) stacks.get(id).push(l.trim());
  }
  const seen = new Map();
  for (const s of wanted) {
    let st = stacks.get(s[5]) || ['?'];
    if (skip) while (st.length > 1 && st[0].includes(skip)) st = st.slice(1);
    const key = st.slice(0, lines).map((l) => l.replace(/^.*\//, '')).join('\n        < ');
    seen.set(key, (seen.get(key) || 0) + 1);
  }
  console.log(`${run} ${phase}, ${thread} thread, ${samples.length} samples of late frames or ticks: ${[...states].sort((a, b) => b[1] - a[1]).map(([k, v]) => `${k} ${(100 * v / samples.length).toFixed(0)}%`).join(', ')}`);
  for (const [k, v] of [...seen].sort((a, b) => b[1] - a[1]).slice(0, top)) console.log(`  ${(100 * v / wanted.length).toFixed(1).padStart(5)}% ${k}`);
}
