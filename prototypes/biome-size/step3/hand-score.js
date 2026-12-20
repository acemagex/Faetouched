// Score the hand-picked table (hand.json: target -> replacements, split into equal weirdness slices of the free range).
// Writes hand-result.json with the per-biome forecast and the pieces (target, replacement, weirdness ranges, est. area).
const fs = require('fs'); const path = require('path');
const dir = path.dirname(__filename);
const R = 'C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched';
const hand = JSON.parse(fs.readFileSync(path.join(dir, 'hand.json'), 'utf8'));
const r = JSON.parse(fs.readFileSync(path.join(dir, 'retarget.json'), 'utf8'));
const rules = JSON.parse(fs.readFileSync(path.join(dir, 'inj-map.json'), 'utf8'));
const { eq, kept, nat, slotArea } = r;
for (const [t, list] of Object.entries(hand)) { if (!(t in slotArea)) throw new Error('not a target: ' + t); for (const c of list) if (!kept.includes(c)) throw new Error('not a kept land biome: ' + c); }
const TW = path.join(R, 'minecraft/kubejs/data/faetouched/lithostitched/biome_injector/twilight');
const taken = {};
for (const f of fs.readdirSync(TW)) { const j = JSON.parse(fs.readFileSync(path.join(TW, f), 'utf8')); if (!j.parameters.weirdness || Object.keys(j.parameters).length > 1) continue; for (const t of j.targets) (taken[t] = taken[t] || []).push([j.parameters.weirdness.min_inclusive, j.parameters.weirdness.max_inclusive]); }
function free(t) {
  let iv = [[-2, 2]];
  for (const [a, b] of taken[t] || []) iv = iv.flatMap(([x, y]) => (b < x || a > y ? [[x, y]] : [...(a > x ? [[x, +(a - 0.0001).toFixed(4)]] : []), ...(b < y ? [[+(b + 0.0001).toFixed(4), y]] : [])]));
  return iv.filter(([x, y]) => y - x > 0.001);
}
// Weirdness taken as normal, sd 0.36 (fitted to the first hand run), with a per-target mean where that run measured a
// two-way split (the target sits off-centre in its table). Slices get equal estimated mass.
const SIGMA = 0.36;
const erf = (x) => { const t = 1 / (1 + 0.3275911 * Math.abs(x)); const y = 1 - (((((1.061405429 * t - 1.453152027) * t) + 1.421413741) * t - 0.284496736) * t + 0.254829592) * t * Math.exp(-x * x); return x >= 0 ? y : -y; };
const cdf = (x, mu) => 0.5 * (1 + erf((x - mu) / (SIGMA * Math.SQRT2)));
const inv = (p, mu, lo, hi) => { let a = lo, b = hi; for (let i = 0; i < 60; i++) { const m = (a + b) / 2; if (cdf(m, mu) < p) a = m; else b = m; } return (a + b) / 2; };
const MEASURED_BELOW_0 = { 'terralith:brushland': 0.21, 'terralith:forested_highlands': 0.68, 'minecraft:old_growth_spruce_taiga': 0.81, 'terralith:highlands': 0.54, 'terralith:yellowstone': 0.53, 'minecraft:snowy_plains': 0.55 };
const muOf = (t) => (t in MEASURED_BELOW_0 ? -SIGMA * Math.SQRT2 * inverf(2 * MEASURED_BELOW_0[t] - 1) : 0);
function inverf(y) { let a = -3, b = 3; for (let i = 0; i < 60; i++) { const m = (a + b) / 2; if (erf(m) < y) a = m; else b = m; } return (a + b) / 2; }
// The first hand run: RU's clover_plains (placed by RU over minecraft:plains, temperature -0.1..0.2) is taken over by
// partial rules on plains, so its natural area joins the plains slot.
const SLOT_OVERRIDE = { 'minecraft:plains': 5.04 };
const NAT_OVERRIDE = { 'regions_unexplored:clover_plains': 0 };
Object.assign(slotArea, SLOT_OVERRIDE); Object.assign(nat, NAT_OVERRIDE);
const mass = ([x, y], mu) => cdf(y, mu) - cdf(x, mu);
const pieces = [];
for (const rule of rules) {
  const list = hand[rule.target];
  if (!list) { pieces.push({ target: rule.target, to: rule.replacement, ranges: null, area: slotArea[rule.target] || 0, changed: false }); continue; }
  const iv = free(rule.target);
  if (list.length === 1) { pieces.push({ target: rule.target, to: list[0], ranges: null, area: slotArea[rule.target], changed: list[0] !== rule.replacement, from: rule.replacement }); continue; }
  if (iv.length !== 1) throw new Error(rule.target + ': free weirdness is not one interval: ' + JSON.stringify(iv));
  const [x, y] = iv[0]; const k = list.length; const mu = muOf(rule.target);
  const p0 = cdf(x, mu); const p1 = cdf(y, mu); const tot = p1 - p0;
  const cut = (i) => +inv(p0 + (tot * i) / k, mu, Math.max(-2, x), Math.min(2, y)).toFixed(4);
  list.forEach((c, i) => {
    const a = i === 0 ? x : cut(i);
    const b = i === k - 1 ? y : +(cut(i + 1) - 0.0001).toFixed(4);
    pieces.push({ target: rule.target, to: c, ranges: [a, b], area: (slotArea[rule.target] * mass([a, b], mu)) / tot, changed: true, from: rule.replacement });
  });
}
const s = { ...nat }; for (const p of pieces) if (s[p.to] !== undefined) s[p.to] += p.area;
const q = kept.map((b) => [b, s[b] / eq]).sort((a, b) => a[1] - b[1]);
const before = kept.map((b) => r.before[b] / eq);
const bands = (v) => ({ within: v.filter((x) => x >= 0.5 && x <= 2).length, under05: v.filter((x) => x < 0.5).length, over2: v.filter((x) => x > 2).length });
const score = (v) => v.reduce((a, x) => a + Math.log(Math.max(x, 0.02)) ** 2, 0);
console.log('before', score(before).toFixed(1), JSON.stringify(bands(before)), ' hand table', score(q.map((x) => x[1])).toFixed(1), JSON.stringify(bands(q.map((x) => x[1]))));
console.log('changed rules:', new Set(pieces.filter((p) => p.changed).map((p) => p.target)).size, 'targets,', pieces.filter((p) => p.changed).length, 'pieces');
console.log('over 1.6x:', q.filter((x) => x[1] > 1.6).reverse().map(([b, v]) => `${b} ${v.toFixed(2)}`).join(', '));
console.log('under 0.5x:', q.filter((x) => x[1] < 0.5).map(([b, v]) => `${b} ${v.toFixed(2)}`).join(', '));
fs.writeFileSync(path.join(dir, 'hand-result.json'), JSON.stringify({ eq, forecast: Object.fromEntries(q), pieces }, null, 1));
