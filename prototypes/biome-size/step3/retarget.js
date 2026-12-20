// Retarget 0012's replacements for an even share per kept land biome, within climate fit limits.
// Inputs: inj-map.json, climate.json, the base run (p0-base) and the slots run (no replacements).
const fs = require('fs'); const path = require('path');
const dir = path.dirname(__filename);
const R = 'C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/minecraft/local/size-tests';
const rules = JSON.parse(fs.readFileSync(path.join(dir, 'inj-map.json'), 'utf8'));
const clim = JSON.parse(fs.readFileSync(path.join(dir, 'climate.json'), 'utf8'));
const load = (t) => Object.fromEntries(JSON.parse(fs.readFileSync(path.join(R, t, 'biome-share.json'), 'utf8')).biomes.map((b) => [b.biome, b.percent]));
const base = load('share-p0-base'); const slots = load('share-slots');
const WATER = /(^|[:_])(ocean|river|beach|shore|sea)(s)?($|_)/;
const CAVE = /^(alexscaves:|minecraft:(dripstone_caves|lush_caves|deep_dark)|yungscavebiomes:|regions_unexplored:(bioshroom_caves|ancient_delta|redstone_caves|prismachasm|scorching_caves|spires)|terralith:(cave\/))/;
const isLand = (b) => !CAVE.test(b) && !WATER.test(b.split(':')[1]);
const targets = new Set(rules.map((r) => r.target));
// Kept land biomes: present in the base run, land, not a target.
const kept = Object.keys(base).filter((b) => isLand(b) && !targets.has(b) && base[b] > 0);
const landTotal = kept.reduce((s, b) => s + base[b], 0);
const eq = landTotal / kept.length;
// Natural area of each kept biome = base minus the slots currently given to it.
const slotArea = Object.fromEntries(rules.map((r) => [r.target, slots[r.target] || 0]));
const nat = Object.fromEntries(kept.map((b) => [b, base[b]]));
for (const r of rules) if (nat[r.replacement] !== undefined) nat[r.replacement] -= slotArea[r.target];
const neg = kept.filter((b) => nat[b] < -0.05); if (neg.length) console.log('WARN natural area below 0 (slot run noise or chained effects):', neg.map((b) => b + ' ' + nat[b].toFixed(2)).join(', '));
for (const b of kept) nat[b] = Math.max(0, nat[b]);
// Fit: temperature within 0.3, downfall within 0.4, snowy, hot and dry must match; a mountain target needs a mountain biome.
function fits(t, c) {
  const a = clim[t]; const b = clim[c]; if (!a || !b) return false;
  if (Math.abs(a.temp - b.temp) > 0.3 || Math.abs(a.down - b.down) > 0.4) return false;
  if (a.snowy !== b.snowy || a.hot !== b.hot || a.dry !== b.dry) return false;
  if (a.mountain && !b.mountain) return false;
  return true;
}
const landRules = rules.filter((r) => isLand(r.target) && kept.includes(r.replacement));
const fixedRules = rules.filter((r) => !landRules.includes(r));
const cand = Object.fromEntries(landRules.map((r) => [r.target, [...new Set([r.replacement, ...kept.filter((c) => fits(r.target, c))])]]));
const assign = Object.fromEntries(landRules.map((r) => [r.target, r.replacement]));
const share = (as) => { const s = { ...nat }; for (const r of fixedRules) if (s[r.replacement] !== undefined) s[r.replacement] += slotArea[r.target]; for (const [t, c] of Object.entries(as)) s[c] += slotArea[t]; return s; };
// Score: sum of squared log ratios, with a floor so empty biomes count as very under.
const score = (s) => kept.reduce((acc, b) => acc + Math.log(Math.max(s[b], eq * 0.02) / eq) ** 2, 0);
const before = share(assign); const s0 = score(before);
// Local search: move single targets, then swap pairs, until no gain.
let improved = true; let cur = s0;
while (improved) {
  improved = false;
  for (const t of Object.keys(assign)) {
    for (const c of cand[t]) {
      if (c === assign[t]) continue;
      const old = assign[t]; assign[t] = c; const sc = score(share(assign));
      if (sc < cur - 1e-9) { cur = sc; improved = true; } else assign[t] = old;
    }
  }
}
const after = share(assign);
const bands = (s) => { const q = kept.map((b) => s[b] / eq); return { within: q.filter((v) => v >= 0.5 && v <= 2).length, under05: q.filter((v) => v < 0.5).length, over2: q.filter((v) => v > 2).length }; };
console.log(`kept land biomes ${kept.length}, equal share ${eq.toFixed(3)}% of samples; land targets ${landRules.length} (+${fixedRules.length} fixed)`);
console.log('slot area total', landRules.reduce((s, r) => s + slotArea[r.target], 0).toFixed(2) + '% of samples; natural land', Object.values(nat).reduce((s, v) => s + v, 0).toFixed(2));
console.log('score before', s0.toFixed(1), JSON.stringify(bands(before)), ' after', cur.toFixed(1), JSON.stringify(bands(after)));
const changes = landRules.filter((r) => assign[r.target] !== r.replacement).map((r) => ({ target: r.target, area: +slotArea[r.target].toFixed(2), from: r.replacement, to: assign[r.target], options: cand[r.target].length }));
console.log(changes.length, 'retargeted:'); for (const c of changes.sort((a, b) => b.area - a.area)) console.log(`  ${c.target} (${c.area}%): ${c.from} -> ${c.to}  [${c.options} fitting]`);
const noFit = landRules.filter((r) => cand[r.target].length === 1).map((r) => r.target); console.log('targets with no other fitting option:', noFit.length);
fs.writeFileSync(path.join(dir, 'retarget.json'), JSON.stringify({ eq, kept, nat, slotArea, assign, changes, before, after }, null, 1));
// Biggest remaining gaps.
const gap = kept.map((b) => [b, after[b] / eq]).sort((a, b) => a[1] - b[1]);
console.log('most under after:', gap.slice(0, 10).map(([b, q]) => `${b} ${q.toFixed(2)}x`).join(', '));
console.log('most over after:', gap.slice(-10).reverse().map(([b, q]) => `${b} ${q.toFixed(2)}x`).join(', '));
