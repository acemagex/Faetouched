// Step 4 balancer: carve each over-share biome's slices (s4-table.json) out of the rule that feeds it most, and write
// the full injector set (main folder + twilight/) to an overlay, or with --pack into the pack (no deletions needed:
// every changed file is rewritten in place, new ones are balance_*.json).
// Sources of a biome B: every pack rule whose replacement is B (area from the runs), and, for B placed directly by its
// mod, an identity source "B on its own climate box" (a replace_partially rule with B as its target).
const fs = require('fs'); const path = require('path');
const dir = path.dirname(__filename);
const R = 'C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/';
const INJ = R + 'minecraft/kubejs/data/faetouched/lithostitched/biome_injector';
const table = JSON.parse(fs.readFileSync(path.join(dir, 's4-table.json'), 'utf8')); delete table._note;
const { eq, rows } = JSON.parse(fs.readFileSync(path.join(dir, 's4-rows.json'), 'utf8'));
const x = Object.fromEntries(rows.map((r) => [r.b, r.x]));
const load = (t) => Object.fromEntries(JSON.parse(fs.readFileSync(R + 'minecraft/local/size-tests/' + t + '/biome-share.json', 'utf8')).biomes.map((b) => [b.biome, b.percent]));
const slots = load('share-slots');
// Step 3's slice estimates (equal-mass slices, calibrated; the second confirming run matched them within one biome).
const HAND = JSON.parse(fs.readFileSync(path.join(dir, 'hand-result.json'), 'utf8')).pieces;
// Read every pack rule.
const files = {};
for (const sub of ['', 'twilight']) for (const f of fs.readdirSync(path.join(INJ, sub))) { const p = path.join(INJ, sub, f); if (fs.statSync(p).isFile()) files[(sub ? sub + '/' : '') + f] = JSON.parse(fs.readFileSync(p, 'utf8')); }
const SIGMA = 0.36;
const erf = (v) => { const t = 1 / (1 + 0.3275911 * Math.abs(v)); const y = 1 - (((((1.061405429 * t - 1.453152027) * t) + 1.421413741) * t - 0.284496736) * t + 0.254829592) * t * Math.exp(-v * v); return v >= 0 ? y : -y; };
const MU = { 'terralith:brushland': 0.29, 'terralith:forested_highlands': -0.17, 'minecraft:old_growth_spruce_taiga': -0.31, 'terralith:highlands': -0.04, 'terralith:yellowstone': -0.03, 'minecraft:snowy_plains': -0.045 };
const cdf = (v, mu) => 0.5 * (1 + erf((v - mu) / (SIGMA * Math.SQRT2)));
const inv = (p, mu, lo, hi) => { let a = lo, b = hi; for (let i = 0; i < 60; i++) { const m = (a + b) / 2; if (cdf(m, mu) < p) a = m; else b = m; } return (a + b) / 2; };
const wOf = (j) => (j.parameters && j.parameters.weirdness && Object.keys(j.parameters).length === 1 ? [j.parameters.weirdness.min_inclusive, j.parameters.weirdness.max_inclusive] : null);
// Free weirdness of a target: [-2, 2] minus its weirdness partial rules (other partials, e.g. temperature, block it).
function freeOf(t) {
  let iv = [[-2, 2]];
  for (const j of Object.values(files)) { if (j.type !== 'lithostitched:replace_partially' || !j.targets.includes(t)) continue; const w = wOf(j); if (!w) return []; iv = iv.flatMap(([a, b]) => (w[1] < a || w[0] > b ? [[a, b]] : [...(w[0] > a ? [[a, +(w[0] - 0.0001).toFixed(4)]] : []), ...(w[1] < b ? [[+(w[1] + 0.0001).toFixed(4), b]] : [])])); }
  return iv.filter(([a, b]) => b - a > 0.001);
}
const measured = (b) => x[b] * eq; // % of samples
const out = { ...files }; const notes = []; const forecast = { ...x };
let nNew = 0;
const newFile = (j) => { const f = `balance_${String(++nNew).padStart(2, '0')}.json`; out[f] = j; return f; };
const partial = (t, r, a, b) => ({ type: 'lithostitched:replace_partially', dimension: 'minecraft:overworld', targets: [t], replacement: r, parameters: { weirdness: { min_inclusive: +a.toFixed(4), max_inclusive: +b.toFixed(4) } } });
for (const [B, gifts] of Object.entries(table)) {
  if (!(B in x)) throw new Error('not a kept land biome: ' + B);
  for (const [r] of gifts) if (!(r in x)) throw new Error('not a kept land biome: ' + r);
  // Sources: rules feeding B, with estimated areas.
  const src = [];
  for (const [f, j] of Object.entries(out)) {
    if (j.replacement !== B) continue;
    for (const t of j.targets) {
      const w = wOf(j);
      if (j.type === 'lithostitched:replace_partially' && !w) continue;
      let area;
      if (!w) area = slots[t] || 0; // full rule: the target's slot area
      else if (f.startsWith('twilight/')) area = measured(B); // each Twilight biome comes from its one partial rule
      else { const hp = HAND.find((p) => p.target === t && p.to === B && p.ranges && Math.abs(p.ranges[0] - w[0]) < 1e-3 && Math.abs(p.ranges[1] - w[1]) < 1e-3); if (!hp) throw new Error(`no step 3 estimate for ${f}`); area = hp.area; }
      src.push({ f, t, w, area, kind: w ? 'partial' : 'full' });
    }
  }
  const fed = src.reduce((s, v) => s + v.area, 0);
  if (measured(B) - fed > 0.05 * eq) src.push({ f: null, t: B, w: [-2, 2], area: measured(B) - fed, kind: 'direct' });
  src.sort((a, b) => b.area - a.area);
  const s = src[0];
  const carve = gifts.reduce((t, [, u]) => t + u, 0) * eq;
  if (carve > 0.9 * s.area) notes.push(`${B}: carving ${(carve / eq).toFixed(2)} from a source of ${(s.area / eq).toFixed(2)} (${s.t}, ${s.kind}): too much, capped`);
  const scale = Math.min(1, (0.9 * s.area) / carve);
  // The weirdness interval to carve from.
  const mu = MU[s.t] || 0;
  let lo, hi;
  if (s.kind === 'full') { const fr = freeOf(s.t); if (!fr.length) { notes.push(`${B}: ${s.t} has no free weirdness range, skipped`); continue; } [lo, hi] = fr.sort((a, b) => (cdf(b[1], mu) - cdf(b[0], mu)) - (cdf(a[1], mu) - cdf(a[0], mu)))[0]; }
  else [lo, hi] = s.w;
  const pLo = cdf(lo, mu); const pHi = cdf(hi, mu); const pTot = pHi - pLo;
  // Area per unit of probability within [lo, hi]: the source area spread over its mass (a full rule's area covers all its free range).
  const areaPerP = s.kind === 'full' ? s.area / freeOf(s.t).reduce((t, [a, b]) => t + cdf(b, mu) - cdf(a, mu), 0) : s.area / pTot;
  let p = pLo; const pieces = [];
  for (const [r, u] of gifts) { const dp = (u * eq * scale) / areaPerP; const a = p; p = Math.min(pHi, p + dp); pieces.push([r, a, p]); forecast[r] += ((p - a) * areaPerP) / eq; forecast[B] -= ((p - a) * areaPerP) / eq; }
  const cut = (q) => (q <= pLo + 1e-12 ? lo : q >= pHi - 1e-12 ? hi : inv(q, mu, Math.max(-2, lo), Math.min(2, hi)));
  const ranges = pieces.map(([r, a, b]) => [r, cut(a), cut(b) - 0.0001]);
  const keepFrom = cut(p);
  // Write: carved pieces as new partial rules on the source's target; the source keeps the rest.
  for (const [r, a, b] of ranges) newFile(partial(s.t, r, a === lo ? lo : a, b));
  if (s.kind === 'partial' && s.f) { const j = JSON.parse(JSON.stringify(out[s.f])); j.parameters.weirdness.min_inclusive = +keepFrom.toFixed(4); out[s.f] = j; }
  // full: B's full rule on s.t stays and covers what the partials leave; direct: B stays where nothing replaces it.
  notes.push(`${B} (${x[B].toFixed(2)} -> ${forecast[B].toFixed(2)}): from ${s.t} [${s.kind}${s.f ? ' ' + s.f : ''}] w ${lo}..${hi}: ` + ranges.map(([r, a, b]) => `${r} [${a.toFixed(3)},${b.toFixed(3)}]`).join(', ') + ` | ${B} keeps from ${keepFrom.toFixed(3)}`);
}
const v = Object.values(forecast);
const EX = ['terralith:skylands_winter', 'terralith:skylands_spring', 'terralith:skylands_summer', 'terralith:mirage_isles', 'minecraft:mushroom_fields'];
console.log(notes.join('\n'));
console.log('\nforecast over 109:', JSON.stringify({ within: v.filter((q) => q >= 0.5 && q <= 2).length, under: v.filter((q) => q < 0.5).length, over: v.filter((q) => q > 2).length, over15: v.filter((q) => q > 1.5).length }), 'exempt under:', EX.filter((b) => forecast[b] < 0.5).length);
const sorted = Object.entries(forecast).sort((a, b) => a[1] - b[1]);
console.log('lowest:', sorted.slice(0, 12).map(([b, q]) => `${b} ${q.toFixed(2)}`).join(', '));
console.log('highest:', sorted.slice(-12).reverse().map(([b, q]) => `${b} ${q.toFixed(2)}`).join(', '));
// Write.
const pack = process.argv.includes('--pack');
const dest = pack ? INJ : path.join(dir, 'share-overlays', 's4', 'kubejs/data/faetouched/lithostitched/biome_injector');
if (!pack && fs.existsSync(path.join(dir, 'share-overlays', 's4'))) throw new Error('s4 overlay exists');
if (process.argv.includes('--write') || pack) {
  fs.mkdirSync(path.join(dest, 'twilight'), { recursive: true });
  for (const [f, j] of Object.entries(out)) { if (pack && files[f] && JSON.stringify(files[f]) === JSON.stringify(j)) continue; fs.writeFileSync(path.join(dest, f), JSON.stringify(j, null, 2) + '\n'); }
  if (!pack) fs.writeFileSync(path.join(dir, 'share-overlays', 's4', 'config-edits.json'), '[]');
  console.log('written to', dest, Object.keys(out).length, 'files,', nNew, 'new');
}
fs.writeFileSync(path.join(dir, 's4-forecast.json'), JSON.stringify(forecast, null, 1));
