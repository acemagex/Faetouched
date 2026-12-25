// Who made the world wait for land: for every tick over a limit, the code that asked for a chunk which wasn't finished.
//   node prototypes/performance/asked.js <run|all> [run ...] [--over 200] [--phase start-of-name] [--stack]
// The asker is the first line of the stack above the game's own chunk store that isn't a hook or a helper of the game's.
// Each look counts for the time until the next one. --stack prints the most frequent stack of each asker.
'use strict';
const fs = require('fs');
const path = require('path');
const env = require('./env.js');

const argv = process.argv.slice(2);
const opt = (name, other) => { const i = argv.indexOf('--' + name); return i < 0 ? other : argv.splice(i, 2)[1]; };
const flag = (name) => { const i = argv.indexOf('--' + name); return i >= 0 && argv.splice(i, 1).length > 0; };
const over = Number(opt('over', 200)), only = opt('phase', ''), full = flag('stack');
if (!argv.length) env.fail('asked.js <run|all> [run ...] [--over 200] [--phase start-of-name] [--stack]');

const store = /ServerChunkCache\.getChunk/;
/** Lines between the chunk store and the asker that say nothing about who asked: readers of blocks, hooks, Java's own. */
const reader = /^(java|jdk|sun)|ServerChunkCache|\.level\.(Level|LevelReader|LevelAccessor|ServerLevel|CommonLevelAccessor|BlockGetter|CollisionGetter|BlockCollisions|SignalGetter|EntityGetter|LevelHeightAccessor)\.|\$(mixin|wrap|handler|redirect|modify)|\.wrapOperation\$|mixinextras/;
const clean = (l) => l.trim().replace(/^[\w.]+\//, '').replace(/:-?\d+$/, '');

function rows(dir) {
  const names = fs.readFileSync(path.join(dir, 'columns.txt'), 'utf8').split(/\r?\n/).find((l) => l.startsWith('ticks ')).split(' ')[1].split(',');
  const buf = fs.readFileSync(path.join(dir, 'ticks.bin')), w = names.length * 8;
  if (buf.length < w) return [];
  const little = buf.readBigInt64LE(0) > 0n && buf.readBigInt64LE(0) < 1n << 60n, out = [];
  for (let i = 0; i < Math.floor(buf.length / w); i++) out.push(Object.fromEntries(names.map((n, k) => [n, Number(little ? buf.readBigInt64LE(i * w + k * 8) : buf.readBigInt64BE(i * w + k * 8))])));
  return out;
}

const root = path.join(env.work(), 'runs');
const runs = argv[0] === 'all' ? fs.readdirSync(root).filter((r) => ['columns.txt', 'ticks.bin', 'samples.csv', 'stacks.txt', 'phases.csv'].every((f) => fs.existsSync(path.join(root, r, f)))) : argv;
const total = new Map();
let long = 0, longMs = 0, waited = 0, unseen = 0;
for (const run of runs) {
  const dir = path.join(root, run), read = (f) => fs.readFileSync(path.join(dir, f), 'utf8').split(/\r?\n/);
  const phases = read('phases.csv').slice(1).filter(Boolean).map((l) => l.split(',')).map((p) => ({ name: p[1], from: Number(p[2]) }));
  const stacks = new Map();
  let id = null;
  for (const l of read('stacks.txt')) { if (l[0] === '#') { id = l.slice(1).trim(); stacks.set(id, []); } else if (id !== null && l) stacks.get(id).push(clean(l)); }
  const samples = read('samples.csv').slice(1).filter(Boolean).map((l) => l.split(',')).filter((c) => c[2] === 'server').map((c) => ({ at: Number(c[0]), stack: c[5] })).sort((a, b) => a.at - b.at);
  for (const t of rows(dir)) {
    const ms = t.length / 1e6, at = phases.filter((p) => p.from <= t.start).pop();
    if (ms <= over || !at || at.name === 'start' || !at.name.startsWith(only)) continue;
    long++; longMs += ms; waited += t.chunkWait / 1e6;
    if (t.chunkWait < t.length / 2) continue;
    const looks = samples.filter((x) => x.at >= t.start && x.at <= t.start + t.length), seen = new Map();
    let sum = 0;
    looks.forEach((x, n) => {
      const s = stacks.get(x.stack) || [], in_ = s.map((l, k) => (store.test(l) ? k : -1)).filter((k) => k >= 0).pop();
      if (in_ === undefined) return;
      const d = Math.max(1, (n + 1 < looks.length ? looks[n + 1].at : t.start + t.length) - x.at), rest = s.slice(in_ + 1);
      const who = rest.find((l) => !reader.test(l)) || '(not seen: the stack is cut off)';
      const mod = rest.find((l) => !reader.test(l) && !/^(net\.minecraft|com\.mojang|net\.neoforged|it\.unimi)/.test(l));
      const key = who + (mod && mod !== who ? `   called from ${mod}` : '');
      if (!seen.has(key)) seen.set(key, { ns: 0, stack: s });
      seen.get(key).ns += d; sum += d;
    });
    if (!seen.size) { unseen += t.chunkWait / 1e6; continue; }
    const top = [...seen].sort((a, b) => b[1].ns - a[1].ns)[0];
    for (const [k, v] of seen) {
      if (!total.has(k)) total.set(k, { ms: 0, first: 0, longest: 0, runs: new Set(), stack: v.stack });
      const o = total.get(k);
      o.ms += (t.chunkWait / 1e6) * v.ns / sum; o.runs.add(run);
      if (k === top[0]) { o.first++; o.longest = Math.max(o.longest, ms); }
    }
  }
}
console.log(`${runs.length} run(s): ${long} ticks over ${over} ms, ${(longMs / 1000).toFixed(1)} s in all, ${(waited / 1000).toFixed(1)} s of it waiting for land (${(unseen / 1000).toFixed(1)} s with no look at who asked)`);
console.log('   share  seconds  ticks  longest ms  runs  who asked');
for (const [k, o] of [...total].sort((a, b) => b[1].ms - a[1].ms).slice(0, 25)) {
  console.log(`  ${(100 * o.ms / waited).toFixed(1).padStart(5)}% ${(o.ms / 1000).toFixed(1).padStart(8)} ${String(o.first).padStart(6)} ${o.longest.toFixed(0).padStart(11)} ${String(o.runs.size).padStart(5)}  ${k}`);
  if (full) console.log(o.stack.slice(0, 60).map((l) => '            ' + l).join('\n'));
}
