// What a shared biome cache (A2 of B-111) could answer: reads a trace of every outermost biome lookup that
// reached Lithostitched's injector source, and counts the repeats. The probe that writes the trace (biome_lookups) and
// its run.js setup (b111-count) are not kept in the code: they are in git at 577e6b7b.
//
//   node prototypes/unium-bench/lookups.js <folder with trace.bin and trace.json> [--center 200008] [--radius 384]
//                                          [--margin 256] [--all] [--json <out.json>]
//
// Only lookups in the benchmark's square are counted (its centre and radius in blocks, plus a margin for what the
// steps ask beyond it); --all counts every record, spawn area included.
//
// Two kinds of repeat, and only the second is one an exact cache may answer:
//   position   the same quart position, in the same dimension, was answered before this lookup was asked
//   exact      and that answer came from the same biome source object and the same climate sampler. The BIOMES step
//              asks a clone of the source with each chunk's own cached sampler, and those answers are not always the
//              plain source's (A3 of B-111), so they may not be reused for the other steps, nor theirs for it.
// "Before" is strict: the first answer was finished (its end tick) before the second lookup started.
//
// The bounded caches replay the trace in order, for every lookup outside the BIOMES step, keyed by position, source
// and sampler. The BIOMES step stays out: each chunk asks its own clone of the source for each position once, so
// nothing it asks is ever asked again in the same way.
//   direct      one table for all threads, one entry a slot, the newest wins (what a lock-free table would be)
//   lru         one for all threads that always drops the least recently used entry (better than any real one)
//   thread      a direct table of that size for each thread
// Time is each lookup's own measured time; a hit saves that less the cache's cost, which is not taken off here.
//
// A lookup the machine interrupted counts with its whole wait, so on a loaded machine read the capped time too: each
// lookup at most 1 ms.
//
// "differ" in the exact columns is not a fault of the count: the source itself gave two answers. The reading that fits
// (the distances were not measured): vanilla's Climate.RTree.search starts from the thread's last result and takes
// another only when it is strictly closer, so where two biomes are equally close the answer depends on what that
// thread asked before (reference/research/unium/speed-additions.md, "A2").
// Self-test: node prototypes/unium-bench/test-lookups.js

const fs = require('fs');
const path = require('path');

const FIELDS = ['x', 'y', 'z', 'start', 'end', 'nanos', 'source', 'root', 'sampler'];
const SIZES = [1 << 8, 1 << 10, 1 << 12, 1 << 14, 1 << 16, 1 << 18, 1 << 20];

function load(dir) {
  const meta = JSON.parse(fs.readFileSync(path.join(dir, 'trace.json'), 'utf8'));
  const file = path.join(dir, 'trace.bin');
  const size = fs.statSync(file).size;
  if (size !== meta.records * meta.recordBytes) throw new Error(`trace.bin is ${size} bytes, trace.json says ${meta.records} records of ${meta.recordBytes}`);
  const n = meta.records;
  const t = { meta, n };
  for (const f of FIELDS) t[f] = new Int32Array(n);
  t.thread = new Uint16Array(n);
  t.step = new Uint8Array(n);
  t.answer = new Int32Array(n);
  const fd = fs.openSync(file, 'r');
  const chunk = Buffer.alloc(meta.recordBytes * 65536);
  let i = 0;
  for (;;) {
    const got = fs.readSync(fd, chunk, 0, chunk.length, null);
    if (!got) break;
    if (got % meta.recordBytes) throw new Error('a torn record');
    for (let o = 0; o < got; o += meta.recordBytes, i++) {
      FIELDS.forEach((f, k) => { t[f][i] = chunk.readInt32LE(o + 4 * k); });
      t.thread[i] = chunk.readUInt16LE(o + 36);
      t.step[i] = chunk.readUInt16LE(o + 38);
      t.answer[i] = chunk.readInt32LE(o + 40);
    }
  }
  fs.closeSync(fd);
  return t;
}

// A position packed into one exact number, with room above it for a group number: `size` is how many there are.
function packer(t, ids) {
  const lo = [Infinity, Infinity, Infinity];
  const hi = [-Infinity, -Infinity, -Infinity];
  for (const i of ids) {
    [t.x[i], t.y[i], t.z[i]].forEach((v, a) => { if (v < lo[a]) lo[a] = v; if (v > hi[a]) hi[a] = v; });
  }
  const [nx, ny, nz] = hi.map((h, a) => (ids.length ? h - lo[a] + 1 : 1));
  const of = (i) => ((t.x[i] - lo[0]) * nz + (t.z[i] - lo[2])) * ny + (t.y[i] - lo[1]);
  of.size = nx * ny * nz;
  return of;
}

// Numbers for values in the order they are first seen, at most `max` of them.
function numbering(max, what) {
  const known = new Map();
  const of = (v) => {
    let n = known.get(v);
    if (n === undefined) {
      n = known.size;
      if (n >= max) throw new Error(`more than ${max} ${what}`);
      known.set(v, n);
    }
    return n;
  };
  of.count = () => known.size;
  return of;
}

const hash = (key) => {
  let h = Math.imul((key % 4294967296) | 0, 0x9e3779b1) ^ Math.imul(Math.floor(key / 4294967296) | 0, 0x85ebca6b);
  h ^= h >>> 15; h = Math.imul(h, 0x2c1b3c6d); h ^= h >>> 13;
  return h >>> 0;
};

// The lookup each clock tick belongs to: +(i + 1) where lookup i was asked, -(i + 1) where it was answered, 0 for
// ticks of lookups that are not counted.
function ticks(t, ids) {
  let last = 0;
  for (const i of ids) last = Math.max(last, t.end[i]);
  const at = new Int32Array(last + 1);
  for (const i of ids) {
    if (at[t.start[i]] || at[t.end[i]]) throw new Error('two lookups share a clock tick');
    at[t.start[i]] = i + 1;
    at[t.end[i]] = -(i + 1);
  }
  return at;
}

function analyse(t, opts) {
  const c = opts.center >> 2;
  const reach = (opts.radius + opts.margin) >> 2;
  const ids = [];
  for (let i = 0; i < t.n; i++) if (opts.all || (Math.abs(t.x[i] - c) <= reach && Math.abs(t.z[i] - c) <= reach)) ids.push(i);
  ids.sort((a, b) => t.start[a] - t.start[b]);
  const key = packer(t, ids);
  const steps = t.meta.steps;
  const at = ticks(t, ids);

  const biomesStep = steps.indexOf('BIOMES');

  const zero = () => ({ lookups: 0, ms: 0, position: 0, exactSame: 0, exactOther: 0, exactMs: 0, cached: 0, cachedMs: 0, positionDiffers: 0, exactDiffers: 0 });
  const by = steps.map(zero);
  const total = zero();

  const dimOf = numbering(127, 'dimensions');
  const maxGroups = Math.floor(Number.MAX_SAFE_INTEGER / key.size);
  const groupOf = numbering(maxGroups, 'pairs of source and sampler');
  const threadOf = numbering(t.meta.threads.length, 'threads');
  const words = Math.ceil(t.meta.threads.length / 32);
  const lastAt = []; // a dimension's positions -> the lookup answered there last
  const biomes = new Map(); // the BIOMES step's own, apart only because one Map holds at most 16.7 million
  const seen = new Map(); // group and position -> its place in the next two
  const first = new Int32Array(ids.length); // per exact position: the lookup that answered it first,
  const mask = new Int32Array(ids.length * words); // and the threads that have answered it, 32 to a word
  let positions = 0;
  const tally = () => ({ hits: steps.map(() => 0), ms: steps.map(() => 0), capped: 0 });
  const direct = SIZES.map((n) => ({ n, keys: new Float64Array(n).fill(-1), ...tally() }));
  const lru = SIZES.map((n) => ({ n, map: new Map(), ...tally() }));
  const perThread = SIZES.map((n) => ({ n, tables: new Map(), ...tally() }));

  for (let tick = 0; tick < at.length; tick++) {
    if (!at[tick]) continue;
    const starting = at[tick] > 0;
    const i = Math.abs(at[tick]) - 1;
    const k = key(i);
    const ms = t.nanos[i] / 1e6;
    const s = t.step[i];
    const full = groupOf(`${t.root[i]},${t.source[i]},${t.sampler[i]}`) * key.size + k;
    const place = t.step[i] === biomesStep ? biomes.get(full) : seen.get(full);
    const cached = s !== biomesStep;
    const asker = threadOf(t.thread[i]);
    const word = asker >> 5;
    const bit = 1 << (asker & 31);
    const dim = dimOf(t.root[i]);
    if (!lastAt[dim]) lastAt[dim] = new Map();
    const slot = cached ? hash(full) : 0;
    if (starting) {
      const before = lastAt[dim].get(k);
      for (const b of [by[s], total]) {
        b.lookups++;
        b.ms += ms;
        if (cached) { b.cached++; b.cachedMs += ms; }
        if (before !== undefined) { b.position++; if (t.answer[before] !== t.answer[i]) b.positionDiffers++; }
        if (place !== undefined) {
          if (mask[words * place + word] & bit) b.exactSame++; else b.exactOther++;
          b.exactMs += ms;
          if (t.answer[first[place]] !== t.answer[i]) b.exactDiffers++;
        }
      }
      if (cached) {
        const hit = (c2) => { c2.hits[s]++; c2.ms[s] += ms; c2.capped += Math.min(ms, 1); };
        for (const d of direct) if (d.keys[slot % d.n] === full) hit(d);
        for (const l of lru) if (l.map.has(full)) { hit(l); l.map.delete(full); l.map.set(full, 1); }
        for (const p of perThread) { const tab = p.tables.get(t.thread[i]); if (tab && tab[slot % p.n] === full) hit(p); }
      }
      continue;
    }
    lastAt[dim].set(k, i);
    if (place === undefined) { (cached ? seen : biomes).set(full, positions); first[positions] = i; mask[words * positions + word] = bit; positions++; } else mask[words * place + word] |= bit;
    if (cached) {
      for (const d of direct) d.keys[slot % d.n] = full;
      for (const l of lru) { l.map.delete(full); l.map.set(full, 1); if (l.map.size > l.n) l.map.delete(l.map.keys().next().value); }
      for (const p of perThread) {
        let tab = p.tables.get(t.thread[i]);
        if (!tab) p.tables.set(t.thread[i], tab = new Float64Array(p.n).fill(-1));
        tab[slot % p.n] = full;
      }
    }
  }
  const sum = (a) => a.reduce((x, y) => x + y, 0);
  const caches = [];
  for (const [kind, set] of [['direct', direct], ['lru', lru], ['thread', perThread]]) {
    for (const c2 of set) caches.push({ kind, entries: c2.n, hits: sum(c2.hits), ms: sum(c2.ms), cappedMs: c2.capped, hitsByStep: Object.fromEntries(steps.map((n, q) => [n, c2.hits[q]])), msByStep: Object.fromEntries(steps.map((n, q) => [n, c2.ms[q]])) });
  }
  return {
    records: t.n, counted: ids.length, threads: new Set(ids.map((i) => t.thread[i])).size, dimensions: dimOf.count(),
    pairs: groupOf.count(),
    total, steps: Object.fromEntries(steps.map((n, q) => [n, by[q]]).filter(([, b]) => b.lookups)), caches,
  };
}

function print(r) {
  const pct = (a, b) => (b ? `${(100 * a / b).toFixed(1)}%` : '-');
  const pad = (s, n) => String(s).padStart(n);
  console.log(`${r.counted.toLocaleString('en')} lookups counted of ${r.records.toLocaleString('en')} recorded; ${r.threads} threads, ${r.dimensions} dimension(s), ${r.pairs} pairs of source and sampler`);
  console.log(`\n${'step'.padEnd(11)}${pad('lookups', 12)}${pad('of all', 8)}${pad('time', 8)}${pad('us each', 9)}${pad('position', 10)}${pad('differ', 9)}${pad('exact', 9)}${pad('same thr', 10)}${pad('other', 9)}${pad('exact time', 12)}${pad('differ', 8)}`);
  for (const [n, b] of [...Object.entries(r.steps), ['all', r.total]]) {
    console.log(n.padEnd(11) + pad(b.lookups.toLocaleString('en'), 12) + pad(pct(b.lookups, r.total.lookups), 8) + pad(pct(b.ms, r.total.ms), 8)
      + pad((1000 * b.ms / b.lookups).toFixed(2), 9) + pad(pct(b.position, b.lookups), 10) + pad(b.positionDiffers.toLocaleString('en'), 9)
      + pad(pct(b.exactSame + b.exactOther, b.lookups), 9) + pad(pct(b.exactSame, b.lookups), 10) + pad(pct(b.exactOther, b.lookups), 9)
      + pad(pct(b.exactMs, b.ms), 12) + pad(b.exactDiffers.toLocaleString('en'), 8));
  }
  console.log('\nposition: asked there before, by any source or sampler; exact: by the same two (what an unlimited exact cache answers);');
  console.log('exact time: the share of that step\'s lookup time those repeats took; differ: repeats whose answer was another biome.');
  console.log(`\n${'cache'.padEnd(9)}${pad('entries', 10)}${pad('hits', 12)}${pad('of all', 8)}${pad('of cached', 11)}${pad('lookup time', 13)}${pad('seconds', 9)}${pad('capped', 8)}`);
  for (const c of r.caches) console.log(c.kind.padEnd(9) + pad(c.entries.toLocaleString('en'), 10) + pad(c.hits.toLocaleString('en'), 12) + pad(pct(c.hits, r.total.lookups), 8) + pad(pct(c.hits, r.total.cached), 11) + pad(pct(c.ms, r.total.ms), 13) + pad((c.ms / 1000).toFixed(1), 9) + pad((c.cappedMs / 1000).toFixed(1), 8));
}

if (require.main === module) {
  const o = { center: 200008, radius: 384, margin: 256, all: false };
  let dir = null;
  let json = null;
  const a = process.argv.slice(2);
  for (let i = 0; i < a.length; i++) {
    if (a[i] === '--all') o.all = true;
    else if (a[i] === '--json') json = a[++i];
    else if (['--center', '--radius', '--margin'].includes(a[i])) o[a[i].slice(2)] = Number(a[++i]);
    else dir = a[i];
  }
  if (!dir) { console.error('usage: node prototypes/unium-bench/lookups.js <trace folder> [--center n] [--radius n] [--margin n] [--all] [--json file]'); process.exit(2); }
  const t = load(dir);
  const r = analyse(t, o);
  print(r);
  if (json) fs.writeFileSync(json, JSON.stringify({ options: o, ...r }, null, 2));
}

module.exports = { load, analyse, SIZES };
