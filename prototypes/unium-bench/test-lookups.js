// Tests of lookups.js on small hand-made traces. Run: node prototypes/unium-bench/test-lookups.js
const assert = require('assert');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { load, analyse } = require('./lookups.js');
const SMALL = 1 << 14;
const BIG = 1 << 16;
const HUGE = 1 << 20;

const STEPS = ['OTHER', 'BIOMES', 'SURFACE'];
const OPTS = { center: 0, radius: 384, margin: 256, all: false };

// rows: { x, y, z, start, end, nanos, source, sampler, thread, step, answer }
function trace(rows) {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'lookups-'));
  const b = Buffer.alloc(rows.length * 44);
  rows.forEach((r, i) => {
    [r.x, r.y, r.z, r.start, r.end, r.nanos || 1000, r.source || 1, r.root || 9, r.sampler || 1].forEach((v, k) => b.writeInt32LE(v, i * 44 + 4 * k));
    b.writeUInt16LE(r.thread || 0, i * 44 + 36);
    b.writeUInt16LE(r.step === undefined ? 2 : r.step, i * 44 + 38);
    b.writeInt32LE(r.answer || 0, i * 44 + 40);
  });
  fs.writeFileSync(path.join(dir, 'trace.bin'), b);
  fs.writeFileSync(path.join(dir, 'trace.json'), JSON.stringify({ recordBytes: 44, records: rows.length, answers: ['a', 'b'], steps: STEPS, threads: Array.from({ length: 1 + Math.max(...rows.map((r) => r.thread || 0)) }, (_, i) => `t${i}`) }));
  const t = load(dir);
  fs.rmSync(dir, { recursive: true });
  return t;
}
const run = (rows, o = OPTS) => analyse(trace(rows), o);
let n = 0;
const test = (name, f) => { f(); n++; console.log(`ok ${name}`); };

test('a repeat counts once the first answer is finished, split by thread', () => {
  const r = run([
    { x: 1, y: 2, z: 3, start: 0, end: 1 },
    { x: 1, y: 2, z: 3, start: 2, end: 3 }, // the same thread
    { x: 1, y: 2, z: 3, start: 4, end: 5, thread: 1 }, // another one
    { x: 40, y: 2, z: 3, start: 6, end: 9 }, // two at once: neither can use the other
    { x: 40, y: 2, z: 3, start: 7, end: 8, thread: 1 },
  ]);
  assert.strictEqual(r.total.lookups, 5);
  assert.strictEqual(r.total.position, 2);
  assert.strictEqual(r.total.exactSame, 1);
  assert.strictEqual(r.total.exactOther, 1);
  assert.strictEqual(r.total.exactDiffers, 0);
});

test('another sampler or another source at the same position is no exact repeat, and a differing answer is counted', () => {
  const r = run([
    { x: 1, y: 2, z: 3, start: 0, end: 1, step: 1, sampler: 5, source: 5, answer: 0 },
    { x: 1, y: 2, z: 3, start: 2, end: 3, sampler: 1, source: 1, answer: 1 },
    { x: 1, y: 2, z: 3, start: 4, end: 5, sampler: 1, source: 2, answer: 1 },
    { x: 1, y: 2, z: 3, start: 6, end: 7, sampler: 1, source: 1, answer: 1 },
  ]);
  assert.strictEqual(r.total.position, 3);
  assert.strictEqual(r.total.positionDiffers, 1);
  assert.strictEqual(r.total.exactSame + r.total.exactOther, 1);
  assert.strictEqual(r.steps.BIOMES.lookups, 1);
  assert.strictEqual(r.steps.SURFACE.exactSame, 1);
});

test('a wrong answer on an exact repeat is seen (the control for "0 differ")', () => {
  const r = run([{ x: 1, y: 2, z: 3, start: 0, end: 1, answer: 0 }, { x: 1, y: 2, z: 3, start: 2, end: 3, answer: 1 }]);
  assert.strictEqual(r.total.exactDiffers, 1);
});

test('other dimensions and lookups outside the square do not count as the same position', () => {
  const r = run([
    { x: 1, y: 2, z: 3, start: 0, end: 1 },
    { x: 1, y: 2, z: 3, start: 2, end: 3, root: 8, source: 8 },
    { x: 5000, y: 2, z: 3, start: 4, end: 5 },
  ]);
  assert.strictEqual(r.counted, 2);
  assert.strictEqual(r.total.position, 0);
});

test('a bounded cache forgets: the size bounds what it answers, the unlimited count stays', () => {
  // More positions than the smallest cache holds, asked twice in the same order: an LRU of that size answers none.
  const rows = [];
  const many = SMALL + 1000;
  let tick = 0;
  for (let pass = 0; pass < 2; pass++) for (let i = 0; i < many; i++) rows.push({ x: (i % 256) - 128, y: Math.floor(i / 65536), z: (Math.floor(i / 256) % 256) - 128, start: tick++, end: tick++, thread: pass });
  const r = run(rows);
  assert.strictEqual(r.total.exactSame + r.total.exactOther, many);
  assert.strictEqual(r.total.exactOther, many);
  const c = (kind, entries) => r.caches.find((x) => x.kind === kind && x.entries === entries).hits;
  assert.strictEqual(c('lru', SMALL), 0);
  assert.strictEqual(c('lru', BIG), many);
  assert.ok(c('direct', SMALL) < many && c('direct', SMALL) > 0);
  assert.ok(c('direct', HUGE) > 0.95 * many);
  assert.strictEqual(c('thread', HUGE), 0); // the second pass ran on another thread
});

test('the BIOMES step never fills or uses a cache, and another sampler does not hit', () => {
  const r = run([
    { x: 1, y: 2, z: 3, start: 0, end: 1, step: 1 },
    { x: 1, y: 2, z: 3, start: 2, end: 3 },
    { x: 1, y: 2, z: 3, start: 4, end: 5, sampler: 7 },
    { x: 1, y: 2, z: 3, start: 6, end: 7, sampler: 7 },
  ]);
  assert.strictEqual(r.total.cached, 3);
  assert.ok(r.caches.every((x) => x.hits === 1));
});

test('any number of threads is told apart', () => {
  const rows = [];
  for (let i = 0; i < 100; i++) rows.push({ x: 1, y: 2, z: 3, start: 2 * i, end: 2 * i + 1, thread: i });
  rows.push({ x: 1, y: 2, z: 3, start: 200, end: 201, thread: 97 });
  const r = run(rows);
  assert.strictEqual(r.total.exactOther, 99);
  assert.strictEqual(r.total.exactSame, 1);
});

test('a lookup the machine interrupted counts at most 1 ms in the capped time', () => {
  const r = run([{ x: 1, y: 2, z: 3, start: 0, end: 1 }, { x: 1, y: 2, z: 3, start: 2, end: 3, nanos: 50e6 }, { x: 1, y: 2, z: 3, start: 4, end: 5, nanos: 1e5 }]);
  const c = r.caches[0];
  assert.ok(Math.abs(c.ms - 50.1) < 1e-9 && Math.abs(c.cappedMs - 1.1) < 1e-9);
});

test('a trace whose size does not match its record count is refused', () => {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'lookups-'));
  fs.writeFileSync(path.join(dir, 'trace.bin'), Buffer.alloc(43));
  fs.writeFileSync(path.join(dir, 'trace.json'), JSON.stringify({ recordBytes: 44, records: 1, steps: STEPS }));
  assert.throws(() => load(dir), /trace.bin is 43 bytes/);
  fs.rmSync(dir, { recursive: true });
});
console.log(`${n} tests passed`);
