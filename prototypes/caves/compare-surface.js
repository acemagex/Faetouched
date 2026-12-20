// Compares two /biome share surface surveys: node prototypes/caves/compare-surface.js <before.json> <after.json>
// Prints the biomes whose share moved by more than 0.05 points, the largest moves first, and the total absolute move.
'use strict';
const fs = require('fs');
const [a, b] = process.argv.slice(2).map((f) => JSON.parse(fs.readFileSync(f, 'utf8')));
if (!a || !b) { console.error('usage: compare-surface.js <before.json> <after.json>'); process.exit(2); }
const map = (s) => Object.fromEntries(s.biomes.map((r) => [r.biome, r.percent]));
const A = map(a), B = map(b);
const ids = [...new Set([...Object.keys(A), ...Object.keys(B)])];
const rows = ids.map((id) => ({ id, before: A[id] || 0, after: B[id] || 0, d: (B[id] || 0) - (A[id] || 0) }));
rows.sort((p, q) => Math.abs(q.d) - Math.abs(p.d));
console.log(`before: ${a.samples} samples, y ${a.y}, ${Object.keys(A).length} biomes; after: ${b.samples}, y ${b.y}, ${Object.keys(B).length} biomes`);
console.log(`total absolute move ${(rows.reduce((s, r) => s + Math.abs(r.d), 0)).toFixed(2)} points`);
for (const r of rows.filter((x) => Math.abs(x.d) > 0.05)) console.log(`${r.id.padEnd(44)} ${r.before.toFixed(2).padStart(6)} -> ${r.after.toFixed(2).padStart(6)}  (${r.d > 0 ? '+' : ''}${r.d.toFixed(2)})`);
