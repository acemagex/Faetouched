#!/usr/bin/env node
// Plain tests for /vein (minecraft/kubejs/server_scripts/faetouched_vein_command.js, B-171), with stubs for the KubeJS
// and Java pieces it calls. No server: the script's pure parts, as Rhino would run them.
//   node tools/test-vein-command.js
// 1. The shape (tinVeinShape): under 200 seeds, sizes 1, 2, 5, 20 and 64 are each the size asked, hold their start at
//    (0, 0, 0) as the lowest y, are face-connected, and from size 5 up are never a straight line.
// 2. The base (tinVeinBase): a player of full height on a full block gets the block two above the feet; on a bottom slab
//    (feet at y + 0.5) the block above the head is one higher, never the block the head is in; a position with no
//    entity gets its block + 2.
// 3. The placing (tinVeinPlace): cells past the build height are left out and not counted.
// Each check has a control: broken copies of the shape (one that goes below its start, one that steps diagonally, one a
// block short, one with a repeat, one in a straight line) must each be caught by the same checks; the old feet + 2 base on a
// slab, and a copy counting cells past the build height, are each caught by the same check as the live cases.
const fs = require('fs');
const path = require('path');
const vm = require('vm');

const SCRIPT = path.join(__dirname, '..', 'minecraft', 'kubejs', 'server_scripts', 'faetouched_vein_command.js');
const src = fs.readFileSync(SCRIPT, 'utf8');

// a seeded stand-in for java.util.Random's nextInt(n): Java's own steps, but without its retry loop and its power-of-two
// case, so its numbers differ from Java's; the tests need only a repeatable spread, not Java's sequence
function random(seed) {
  let s = BigInt(seed) ^ 0x5DEECE66Dn;
  const mask = (1n << 48n) - 1n;
  return { nextInt: (n) => { s = (s * 0x5DEECE66Dn + 0xBn) & mask; const r = Number(s >> 17n); return r % n } };
}
function pos(x, y, z) {
  return { x, y, z, above: (k) => pos(x, y + k, z), offset: (a, b, c) => pos(x + a, y + b, z + c), toShortString: () => x + ', ' + y + ', ' + z };
}
function load(text) {
  const sandbox = {
    Java: { loadClass: (name) => name.endsWith('BlockPos') ? { containing: (x, y, z) => pos(Math.floor(x), Math.floor(y), Math.floor(z)) }
      : name.endsWith('BuiltInRegistries') ? { BLOCK: { get: () => ({ defaultBlockState: () => 'vein' }) } }
      : name.endsWith('ResourceLocation') ? { parse: (s) => s } : {} },
    ServerEvents: { commandRegistry: () => {} },
    Text: { of: (s) => s },
  };
  vm.createContext(sandbox);
  vm.runInContext(text, sandbox);
  return sandbox;
}

// the shape checks: every problem a shape has (each checked on its own, so one problem never hides another), [] if good
function shapeProblems(cells, size) {
  const out = [];
  const keys = new Set(cells.map((c) => c.join(',')));
  if (cells.length !== size) out.push('size');
  if (keys.size !== cells.length) out.push('a repeat');
  if (!keys.has('0,0,0')) out.push('no start');
  if (Math.min(...cells.map((c) => c[1])) !== 0) out.push('below its start');
  const seen = new Set(['0,0,0']); const q = [[0, 0, 0]];
  while (q.length) {
    const c = q.shift();
    for (const d of [[1, 0, 0], [-1, 0, 0], [0, 1, 0], [0, -1, 0], [0, 0, 1], [0, 0, -1]]) {
      const k = [c[0] + d[0], c[1] + d[1], c[2] + d[2]].join(',');
      if (keys.has(k) && !seen.has(k)) { seen.add(k); q.push(k.split(',').map(Number)); }
    }
  }
  if (seen.size !== keys.size) out.push('not face-connected');
  if (cells.length >= 5) {
    const spread = [0, 1, 2].filter((i) => new Set(cells.map((c) => c[i])).size > 1).length;
    if (spread <= 1) out.push('a straight line');
  }
  return out;
}
// the shapes (200 seeds, sizes 1, 2, 5, 20 and 64) with any problem, or with the one problem named
function shapeFailures(shape, only) {
  let bad = 0;
  for (let seed = 1; seed <= 200; seed++) for (const size of [1, 2, 5, 20, 64]) {
    const p = shapeProblems(shape(size, random(seed)), size);
    if (only ? p.includes(only) : p.length > 0) bad++;
  }
  return bad;
}

let failed = 0;
function expect(name, ok, detail) { console.log((ok ? 'ok    ' : 'FAIL  ') + name + (detail ? ' (' + detail + ')' : '')); if (!ok) failed++; }

const live = load(src);
expect('the shape: 1,000 shapes good', shapeFailures(live.tinVeinShape) === 0, shapeFailures(live.tinVeinShape) + ' bad');

// controls: each broken copy must be caught by the very check that targets it (the problem it is counted for), so a
// check deleted from shapeProblems fails its control even when the broken copy trips another check too
const broken = {
  'below its start': ['if (c[1] < 0) continue', 'if (false) continue', 'below its start'],
  'a diagonal step': ['var steps = [[1, 0, 0],', 'var steps = [[1, 1, 0],', 'not face-connected'],
  'a block short': ['while (cells.length < size &&', 'while (cells.length < size - 1 &&', 'size'],
  'a repeat': ['    if (seen[key]) continue\n', '', 'a repeat'],
  'a straight line': ['var steps = [[1, 0, 0], [-1, 0, 0], [0, 1, 0], [0, -1, 0], [0, 0, 1], [0, 0, -1]]', 'var steps = [[1, 0, 0], [-1, 0, 0]]', 'a straight line'],
};
for (const [name, [from, to, problem]] of Object.entries(broken)) {
  if (src.split(from).length !== 2) { expect('control ' + name, false, 'its text is not in the script exactly once'); continue }
  const bad = shapeFailures(load(src.split(from).join(to)).tinVeinShape, problem);
  expect('control ' + name + ' is caught by its own check (' + problem + ')', bad > 0, bad + ' of 1,000');
}

// the base: the vein's lowest block holds the space just above the head, never the head (its bottom at or above the
// head's top, and less than a block above it); one check, called by the live cases and the control alike
function baseRight(feetY, height, base) { return base.y >= feetY + height - 1e-9 && base.y < feetY + height + 1 }
const player = (y, h) => ({ getPosition: () => ({ x: () => 0.5, y: () => y, z: () => 0.5 }), getEntity: () => ({ getBbHeight: () => h }) });
const block = (y) => ({ getPosition: () => ({ x: () => 0.5, y: () => y, z: () => 0.5 }), getEntity: () => null });
const onFull = live.tinVeinBase(player(64, 1.8));
expect('the base on a full block: two above the feet', baseRight(64, 1.8, onFull) && onFull.y === 66, 'y ' + onFull.y);
const onSlab = live.tinVeinBase(player(64.5, 1.8));
expect('the base on a slab: above the head, not in it', baseRight(64.5, 1.8, onSlab), 'y ' + onSlab.y + ', head top 66.3');
const positioned = live.tinVeinBase(block(64));
expect('the base at a position with no entity: its block + 2', baseRight(64, 1.8, positioned) && positioned.y === 66, 'y ' + positioned.y);
// control: the old rule (feet + 2) puts the slab's base inside the head
const oldRule = load(src.split('return TinVeinBlockPos.containing(v.x(), Math.ceil(v.y() + who.getBbHeight()), v.z())').join('return TinVeinBlockPos.containing(v.x(), v.y(), v.z()).above(2)'));
expect('control: feet + 2 on a slab is caught by the same check', !baseRight(64.5, 1.8, oldRule.tinVeinBase(player(64.5, 1.8))), 'y ' + oldRule.tinVeinBase(player(64.5, 1.8)).y);

// the placing: cells past the build height left out and not counted; one check for the live cases and the control
function placingRight(counted, set, top, size, roomForAll) { return counted === set.length && set.every((p) => p.y < top) && (roomForAll ? counted === size : counted < size) }
const placedAt = [];
const level = (top) => ({ isInWorldBounds: (p) => p.y < top, setBlockAndUpdate: (p) => placedAt.push(p) });
placedAt.length = 0;
const n = live.tinVeinPlace(level(320), pos(0, 300, 0), 'tin', 64, random(7));
expect('placing below the top: all 64 placed', placingRight(n, placedAt, 320, 64, true), n + ' counted, ' + placedAt.length + ' set');
placedAt.length = 0;
const near = live.tinVeinPlace(level(302), pos(0, 300, 0), 'tin', 64, random(7));
expect('placing near the top: only cells inside counted', placingRight(near, placedAt, 302, 64, false), near + ' counted, ' + placedAt.length + ' set');
// control: a copy that counts every cell is caught
placedAt.length = 0;
const counting = load(src.split('    if (!level.isInWorldBounds(at)) continue\n').join(''));
const all = counting.tinVeinPlace(level(302), pos(0, 300, 0), 'tin', 64, random(7));
expect('control: counting cells past the top is caught by the same check', !placingRight(all, placedAt, 302, 64, false), all + ' counted, ' + placedAt.length + ' set');

console.log(failed === 0 ? 'test-vein-command: every check passed' : 'test-vein-command: ' + failed + ' check(s) failed');
process.exit(failed === 0 ? 0 : 1);
