// Mod totals from a /biome share report: land share per namespace, per-biome ratio to an equal share.
// node modtotals.js <biome-share.json> [--json out.json]
const fs = require('fs');
const file = process.argv[2];
const r = JSON.parse(fs.readFileSync(file, 'utf8'));
const WATER = /(^|[:_])(ocean|river|beach|shore|sea)(s)?($|_)/;
const CAVE = /^(alexscaves:|minecraft:(dripstone_caves|lush_caves|deep_dark)|yungscavebiomes:|regions_unexplored:(bioshroom_caves|ancient_delta|redstone_caves|prismachasm|scorching_caves|spires)|terralith:(cave\/))/;
const rows = r.biomes.map((b) => ({ ...b, ns: b.biome.split(':')[0], kind: CAVE.test(b.biome) ? 'cave' : WATER.test(b.biome.split(':')[1]) ? 'water' : 'land' }));
const land = rows.filter((b) => b.kind === 'land');
const landPct = land.reduce((s, b) => s + b.percent, 0);
const n = land.length;
const eq = 100 / n; // equal share of land, in % of land
const out = { file, samples: r.samples, y: r.y, landPct: +landPct.toFixed(2), landBiomes: n, equalShareOfLand: +eq.toFixed(3), water: rows.filter((b) => b.kind === 'water').reduce((s, b) => s + b.percent, 0).toFixed(2), cave: rows.filter((b) => b.kind === 'cave').map((b) => b.biome + ' ' + b.percent) };
const byNs = {};
for (const b of land) { const s = (byNs[b.ns] = byNs[b.ns] || { ns: b.ns, biomes: 0, landShare: 0 }); s.biomes++; s.landShare += (100 * b.percent) / landPct; }
out.namespaces = Object.values(byNs).map((s) => ({ ...s, landShare: +s.landShare.toFixed(2), fairShare: +((100 * s.biomes) / n).toFixed(2), ratio: +(s.landShare / ((100 * s.biomes) / n)).toFixed(2), perBiome: +(s.landShare / s.biomes).toFixed(3) })).sort((a, b) => b.landShare - a.landShare);
const ratio = (b) => (100 * b.percent) / landPct / eq;
const band = { under025: 0, under05: 0, within: 0, over2: 0, over4: 0 };
for (const b of land) { const q = ratio(b); if (q < 0.25) band.under025++; if (q < 0.5) band.under05++; else if (q <= 2) band.within++; else band.over2++; if (q > 4) band.over4++; }
out.bands = band;
out.top = land.slice().sort((a, b) => b.percent - a.percent).slice(0, 12).map((b) => `${b.biome} ${ratio(b).toFixed(2)}x`);
out.bottom = land.slice().sort((a, b) => a.percent - b.percent).slice(0, 12).map((b) => `${b.biome} ${ratio(b).toFixed(2)}x`);
console.log(JSON.stringify(out, null, 1));
const j = process.argv.indexOf('--json'); if (j > 0) fs.writeFileSync(process.argv[j + 1], JSON.stringify({ ...out, land: land.map((b) => ({ biome: b.biome, ratio: +ratio(b).toFixed(3), percent: b.percent })) }, null, 1));
