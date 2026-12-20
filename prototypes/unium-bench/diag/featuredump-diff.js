// B-109 diagnosis: compares two feature-order dumps written by the overlay's /b109dump (diag-run.js, one per launch):
// the biome order of the overworld biome source, each biome's own feature lists, and every placed feature's index in
// its generation step (the index seeds its random source). Prints the first differences of each kind and how many
// feature indices changed. Not yet run on two dumps (only one launch made a dump before the series was stopped).
//   node featuredump-diff.js <dump a .json> <dump b .json>
const fs = require('fs');
const [fa, fb] = process.argv.slice(2);
const A = JSON.parse(fs.readFileSync(fa, 'utf8')), B = JSON.parse(fs.readFileSync(fb, 'utf8'));
const firstDiff = (x, y) => { for (let i = 0; i < Math.max(x.length, y.length); i++) if (x[i] !== y[i]) return i; return -1; };
const bi = firstDiff(A.biomes, B.biomes);
console.log(`biomes: ${A.biomes.length} / ${B.biomes.length}; ${bi < 0 ? 'same order' : `first difference at ${bi}: ${A.biomes[bi]} / ${B.biomes[bi]}`}`);
let lists = 0;
for (const b of A.biomes) {
  const x = A.perBiome[b], y = B.perBiome[b];
  if (!y) { console.log(`  ${b}: only in a`); continue; }
  for (let s = 0; s < Math.max(x.length, y.length); s++) {
    const d = firstDiff(x[s] || [], y[s] || []);
    if (d >= 0) { lists++; if (lists <= 15) console.log(`  ${b} step ${s}: ${(x[s] || []).length} / ${(y[s] || []).length} features, first difference at ${d}: ${(x[s] || [])[d]} / ${(y[s] || [])[d]}`); }
  }
}
console.log(`biome feature lists that differ: ${lists}`);
for (let s = 0; s < Math.max(A.steps.length, B.steps.length); s++) {
  const ia = A.stepIndex[s] || {}, ib = B.stepIndex[s] || {};
  const keys = new Set([...Object.keys(ia), ...Object.keys(ib)]);
  let changed = 0;
  const ex = [];
  for (const k of keys) if (ia[k] !== ib[k]) { changed++; if (ex.length < 3) ex.push(`${k} ${ia[k]} -> ${ib[k]}`); }
  console.log(`step ${s}: ${(A.steps[s] || []).length} / ${(B.steps[s] || []).length} entries; ${changed} of ${keys.size} feature indices differ${ex.length ? ' (' + ex.join('; ') + ')' : ''}`);
}