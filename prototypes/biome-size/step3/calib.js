// Calibrate weirdness slice masses from the hand run: for each sliced target, each piece's measured gain
// (measured share of its replacement minus that biome's natural area and its other unchanged sources).
const fs = require('fs'); const path = require('path');
const dir = path.dirname(__filename);
const RS = 'C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/minecraft/local/size-tests/';
const load = (t) => Object.fromEntries(JSON.parse(fs.readFileSync(RS + t + '/biome-share.json', 'utf8')).biomes.map((b) => [b.biome, b.percent]));
const h = load('share-hand');
const res = JSON.parse(fs.readFileSync(path.join(dir, 'hand-result.json'), 'utf8'));
const r = JSON.parse(fs.readFileSync(path.join(dir, 'retarget.json'), 'utf8'));
const other = {}; for (const p of res.pieces) if (!p.ranges) other[p.to] = (other[p.to] || 0) + p.area;
const used = {}; for (const p of res.pieces) if (p.ranges) used[p.to] = (used[p.to] || 0) + 1;
// Normal CDF.
const erf = (x) => { const t = 1 / (1 + 0.3275911 * Math.abs(x)); const y = 1 - (((((1.061405429 * t - 1.453152027) * t) + 1.421413741) * t - 0.284496736) * t + 0.254829592) * t * Math.exp(-x * x); return x >= 0 ? y : -y; };
const cdf = (x, s) => 0.5 * (1 + erf(x / (s * Math.SQRT2)));
const rows = [];
for (const t of new Set(res.pieces.filter((p) => p.ranges).map((p) => p.target))) {
  const ps = res.pieces.filter((p) => p.target === t);
  const gains = ps.map((p) => (used[p.to] === 1 ? (h[p.to] || 0) - (r.nat[p.to] || 0) - (other[p.to] || 0) : NaN));
  const tot = gains.reduce((s, g) => s + g, 0);
  console.log(t, 'slot', r.slotArea[t].toFixed(2), 'measured gains', gains.map((g) => g.toFixed(2)).join(' '), 'sum', tot.toFixed(2));
  ps.forEach((p, i) => rows.push({ t, a: p.ranges[0], b: p.ranges[1], frac: gains[i] / tot, lo: ps[0].ranges[0], hi: ps[ps.length - 1].ranges[1] }));
}
// Fit sigma: predicted fraction of a slice = mass(a,b)/mass(lo,hi) under N(0, s).
let best = null;
for (let s = 0.1; s <= 1.2; s += 0.01) {
  let e = 0; for (const x of rows) { if (!isFinite(x.frac)) continue; const m = (A, B) => cdf(B, s) - cdf(A, s); const pr = m(x.a, x.b) / m(x.lo, x.hi); e += (pr - x.frac) ** 2; }
  if (!best || e < best.e) best = { s, e };
}
console.log('best sigma', best.s.toFixed(2), 'sq err', best.e.toFixed(3));
for (const x of rows) { const s = best.s; const m = (A, B) => cdf(B, s) - cdf(A, s); console.log(`  ${x.t} [${x.a},${x.b}] measured ${x.frac.toFixed(2)} fit ${(m(x.a, x.b) / m(x.lo, x.hi)).toFixed(2)}`); }
console.log('clover_plains: base', r.before['regions_unexplored:clover_plains'], 'natural', r.nat['regions_unexplored:clover_plains'], 'hand run', h['regions_unexplored:clover_plains'] || 0);
