#!/usr/bin/env node
// Pools measured by difference: two /biome patches grids of the same square and seed, one with pools, one without.
// Samples whose biome differs are pool ground; each 8-connected group of them is one pool (two touching pools merge).
//
//   node prototypes/biome-pools/pool-diff.js <with-pools biome-patches.json> <without biome-patches.json> [--floor 50]
//
// Reports: pool count, share of the square's land in pools, each pool's equal-area width and inscribed radius
// (Chebyshev distance transform, in blocks), how many pools miss the floor (inscribed radius under --floor), and the
// pool biomes seen. Pool biomes that equal the host don't show (nothing changed there), as intended.
'use strict';
const fs = require('fs');

function usage(m) { if (m) console.error(m); console.error('usage: node prototypes/biome-pools/pool-diff.js <with.json> <without.json> [--floor 50]'); process.exit(2); }
const args = process.argv.slice(2);
const pos = args.filter((a, i) => !a.startsWith('--') && args[i - 1] !== '--floor');
let floor = 50; const fi = args.indexOf('--floor'); if (fi >= 0) floor = Number(args[fi + 1]);
if (pos.length !== 2) usage();
const read = (f) => { const j = JSON.parse(fs.readFileSync(f, 'utf8')); return { ...j, grid: j.rows.map((r) => r.split(',').map((c) => j.palette[parseInt(c, 36)])) }; };
const A = read(pos[0]); const B = read(pos[1]);
if (A.step !== B.step || A.half !== B.half || String(A.centre) !== String(B.centre)) usage('the two grids must cover the same square at the same step');
const H = A.grid.length; const W = A.grid[0].length; const step = A.step;
const WATER = /(ocean|river|beach|shore)/;
const diff = A.grid.map((row, y) => row.map((b, x) => b !== B.grid[y][x]));
let land = 0; for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) if (!WATER.test(B.grid[y][x])) land++;
// Chebyshev distance to the nearest non-pool sample (two passes).
const INF = 1e9; const dt = diff.map((row) => row.map((d) => (d ? INF : 0)));
for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) if (dt[y][x]) { let m = dt[y][x]; for (const [dy, dx] of [[-1, -1], [-1, 0], [-1, 1], [0, -1]]) { const yy = y + dy, xx = x + dx; m = Math.min(m, yy < 0 || xx < 0 || xx >= W ? 1 : dt[yy][xx] + 1); } dt[y][x] = m; }
for (let y = H - 1; y >= 0; y--) for (let x = W - 1; x >= 0; x--) if (dt[y][x]) { let m = dt[y][x]; for (const [dy, dx] of [[1, 1], [1, 0], [1, -1], [0, 1]]) { const yy = y + dy, xx = x + dx; m = Math.min(m, yy >= H || xx < 0 || xx >= W ? 1 : dt[yy][xx] + 1); } dt[y][x] = m; }
// Components.
const seen = diff.map((r) => r.map(() => false)); const pools = [];
for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
  if (!diff[y][x] || seen[y][x]) continue;
  const q = [[y, x]]; seen[y][x] = true; let n = 0, inr = 0, edge = false; const bs = {};
  while (q.length) { const [cy, cx] = q.pop(); n++; inr = Math.max(inr, dt[cy][cx]); bs[A.grid[cy][cx]] = (bs[A.grid[cy][cx]] || 0) + 1; if (cy === 0 || cx === 0 || cy === H - 1 || cx === W - 1) edge = true;
    for (let dy = -1; dy <= 1; dy++) for (let dx = -1; dx <= 1; dx++) { const yy = cy + dy, xx = cx + dx; if (yy >= 0 && xx >= 0 && yy < H && xx < W && diff[yy][xx] && !seen[yy][xx]) { seen[yy][xx] = true; q.push([yy, xx]); } } }
  const top = Object.entries(bs).sort((a, b) => b[1] - a[1])[0][0];
  pools.push({ n, width: 2 * Math.sqrt((n * step * step) / Math.PI), inscribed: (inr - 0.5) * step, edge, biome: top, biomes: Object.keys(bs).length });
}
const big = pools.filter((p) => p.n >= 4); // groups under 4 samples are edge noise (border shifts of a sample or two)
const inner = big.filter((p) => !p.edge);
const med = (a) => { const s = [...a].sort((x, y) => x - y); return s.length ? s[Math.floor(s.length / 2)] : 0; };
const poolSamples = pools.reduce((s, p) => s + p.n, 0);
console.log(`square ${A.half * 2} blocks at ${A.centre}, step ${step}: ${pools.length} differing groups, ${big.length} of 4+ samples (${inner.length} not touching the edge)`);
console.log(`pool ground: ${(100 * poolSamples / land).toFixed(1)}% of the square's land (${poolSamples} samples)`);
console.log(`pools (4+ samples, not on the edge): median width ${med(inner.map((p) => p.width)).toFixed(0)} blocks, median inscribed radius ${med(inner.map((p) => p.inscribed)).toFixed(0)}; under the ${floor}-block floor: ${inner.filter((p) => p.inscribed < floor).length} of ${inner.length}`);
console.log(`groups of more than one biome (pools merged with a neighbour or with a host change): ${inner.filter((p) => p.biomes > 1).length}`);
console.log('widths:', inner.map((p) => p.width.toFixed(0)).sort((a, b) => a - b).join(' '));
const bc = {}; for (const p of inner) bc[p.biome] = (bc[p.biome] || 0) + 1;
console.log(`${Object.keys(bc).length} pool biomes seen:`, Object.entries(bc).sort((a, b) => b[1] - a[1]).slice(0, 15).map(([b, c]) => b + ' ' + c).join(', '));
