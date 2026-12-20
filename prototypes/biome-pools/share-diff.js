#!/usr/bin/env node
// Compare two /biome share reports of the same square (with and without pools): how much each biome gained or lost,
// split into Regions Unexplored biomes and the rest, and how evenly the 104 pool biomes gained.
//
//   node prototypes/biome-pools/share-diff.js <with biome-share.json> <without biome-share.json>
'use strict';
const fs = require('fs');
if (process.argv.length !== 4) { console.error('usage: node prototypes/biome-pools/share-diff.js <with.json> <without.json>'); process.exit(2); }
const load = (f) => Object.fromEntries(JSON.parse(fs.readFileSync(f, 'utf8')).biomes.map((b) => [b.biome, b.percent]));
const A = load(process.argv[2]); const B = load(process.argv[3]);
const all = [...new Set([...Object.keys(A), ...Object.keys(B)])];
const d = all.map((b) => [b, (A[b] || 0) - (B[b] || 0)]);
const moved = d.reduce((s, [, v]) => s + Math.abs(v), 0) / 2;
const ru = d.filter(([b]) => b.startsWith('regions_unexplored:'));
const gainers = d.filter(([, v]) => v > 0.005);
console.log(`share moved: ${moved.toFixed(2)}% of samples; biomes gaining >0.005%: ${gainers.length}, losing: ${d.filter(([, v]) => v < -0.005).length}`);
console.log(`RU biomes: net ${ru.reduce((s, [, v]) => s + v, 0).toFixed(2)}%, moved ${ru.reduce((s, [, v]) => s + Math.abs(v), 0).toFixed(2)}%`);
const s = d.sort((a, b) => a[1] - b[1]);
console.log('most lost:', s.slice(0, 6).map(([b, v]) => `${b} ${v.toFixed(2)}`).join(', '));
console.log('most gained:', s.slice(-6).reverse().map(([b, v]) => `${b} ${v.toFixed(2)}`).join(', '));
const g = gainers.map(([, v]) => v).sort((x, y) => x - y);
if (g.length) console.log(`gains: median ${g[Math.floor(g.length / 2)].toFixed(3)}%, range ${g[0].toFixed(3)}..${g[g.length - 1].toFixed(3)}%`);
