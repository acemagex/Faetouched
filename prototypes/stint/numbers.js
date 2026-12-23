// Phase 2b numbers (B-132): every figure in knowledge/archive/apis/suite-stint-legacy.md, "The numbers", from unrounded values.
// Written by the model-router:analyst that checked them (2026-12-10); kept here so the figures can be repeated.
// Run: node prototypes/stint/numbers.js [b_fair]   (default 0.12, the page's value; 0.10 was the first draft's).
// Copper ore crushing figures (5 + 25%, deepslate 7 + 25%) are Create 6.0.10's recipes; loot is vanilla 1.21.1's copper ore.
const out = [];
const log = (...a) => out.push(a.join(' '));
const SNAP = 1e-9;
const fromScore = (S, th) => { let step = 1; th.forEach((t, i) => { if (S + SNAP >= t) step = i + 1; }); return step; };
const fromScoreNoSnap = (S, th) => { let step = 1; th.forEach((t, i) => { if (S >= t) step = i + 1; }); return step; };
const TH = [0, 0.6, 0.9];
const beats = s => Math.max(12, Math.min(60, s + 4));

log('== N1 beats and duration');
for (const s of [1, 4, 7, 8, 14, 20, 30, 55, 56, 64]) log(`s=${s} n=${beats(s)} T=${beats(s) * 10 / 20}s ticksPerBlock=${(beats(s) * 10 / s).toFixed(3)}`);
// hand mining copper ore: ticks per block = ceil(30*hardness/speed) + 6 (Knack contract check)
const handTicks = (hard, speed) => Math.ceil(30 * hard / speed - 1e-12) + 6;
log('hand copper ore (h3) iron(6):', handTicks(3, 6), 'diamond(8):', handTicks(3, 8), 'netherite(9):', handTicks(3, 9), 'diamond+Eff V (34):', handTicks(3, 34));
log('hand deepslate copper ore (h4.5) iron:', handTicks(4.5, 6), 'diamond:', handTicks(4.5, 8));
// smallest vein where a stint is faster than iron-pick hand mining (21 t/block)
for (const hand of [21, 18, 16, 9, 8]) { let first = null; for (let s = 1; s <= 64; s++) if (beats(s) * 10 < hand * s) { first = s; break; } log(`stint faster than ${hand} t/block from s=${first}`); }

log('== N1 bucket: honest player, every beat hit, worst-case offsets alternating late/early');
function bucket(P, burst, slack, offsetsMs, latencyJitterMs) {
  const interval = P * 50 * (1 - slack); let tokens = burst; let last = null; let refused = 0; let minTokens = burst;
  const times = offsetsMs.map((o, k) => (k + 1) * P * 50 + o + (latencyJitterMs ? latencyJitterMs[k] : 0)).sort((a, b) => a - b);
  for (const t of times) {
    if (last === null) last = t; else { const g = (t - last) / interval; if (g > 0) { tokens = Math.min(burst, tokens + g); last = t; } }
    if (tokens < 1) refused++; else tokens -= 1; minTokens = Math.min(minTokens, tokens);
  }
  return { refused, minTokens };
}
const alt = Array.from({ length: 60 }, (_, k) => (k % 2 ? -100 : 100));
log('P=10 alternating +-100ms:', JSON.stringify(bucket(10, 3, 0.5, alt)));
log('P=8 alternating +-100ms:', JSON.stringify(bucket(8, 3, 0.5, alt)));
// a network stall: hits of beats k..k+m-1 arrive together
for (const m of [2, 3, 4]) { const o = Array.from({ length: 12 }, () => 0); const jit = Array.from({ length: 12 }, (_, k) => (k >= 4 && k < 4 + m ? (4 + m - 1 - k) * 500 : 0)); log(`P=10 stall bunching ${m} hits:`, JSON.stringify(bucket(10, 3, 0.5, o, jit))); }

log('== N1 drift: client beat on real time, server count on game ticks (RUNS_AHEAD: beat > currentBeat+1)');
// hit for beat k arrives at real t = L + k*P*50ms + o + L ; server ticks elapsed = TPS * t (from the start packet leaving)
function firstRefused(n, tps, oneWayMs, offsetTicks) {
  for (let k = 1; k <= n; k++) {
    const tMs = 2 * oneWayMs + k * 500 + offsetTicks * 50;
    const ticks = tps * tMs / 1000; const current = Math.floor(ticks / 10);
    if (k > current + 1) return k;
  }
  return null;
}
for (const tps of [20, 19.5, 19, 18, 15]) {
  const row = [12, 18, 24, 60].map(n => { const k = firstRefused(n, tps, 50, -2); return `n=${n}:${k === null ? 'none' : 'from beat ' + k + ' (' + (n - k + 1) + ' lost)'}`; });
  log(`TPS ${tps}, 50 ms each way, press 2 ticks early:`, row.join('  '));
}
for (const tps of [19.5, 19, 18]) {
  const row = [12, 18, 24, 60].map(n => { const k = firstRefused(n, tps, 50, 0); return `n=${n}:${k === null ? 'none' : (n - k + 1) + ' lost'}`; });
  log(`TPS ${tps}, on the beat:`, row.join('  '));
}

log('== N3 smallest h');
for (const n of [12, 18, 24, 60]) {
  let fair = null, clean = null;
  for (let h = 0; h <= n; h++) { const c = fromScore(h / n, TH); if (c >= 2 && fair === null) fair = h; if (c >= 3 && clean === null) clean = h; }
  log(`n=${n} fair h>=${fair} (${(fair / n).toFixed(4)}) misses allowed ${n - fair}; clean h>=${clean} (${(clean / n).toFixed(4)}) misses allowed ${n - clean}`);
}
let exact = 0, mism = 0;
for (let n = 1; n <= 60; n++) for (let h = 0; h <= n; h++) {
  const S = h / n;
  if (fromScore(S, TH) !== fromScoreNoSnap(S, TH)) mism++;
  if (h * 10 === 9 * n || h * 10 === 6 * n) { exact++; if (fromScoreNoSnap(S, TH) !== (h * 10 === 9 * n ? 3 : 2)) log('boundary low without SNAP:', h, n); if (fromScore(S, TH) !== (h * 10 === 9 * n ? 3 : 2)) log('boundary low WITH SNAP:', h, n); }
}
log(`exact boundary cases h/n in {0.6,0.9}, n<=60: ${exact}; cases where SNAP changes the step: ${mism}`);
// accumulated score (sum of 1/n per hit) at the boundary
let accLow = 0; for (let n = 1; n <= 60; n++) for (let h = 0; h <= n; h++) { if (h * 10 !== 9 * n && h * 10 !== 6 * n) continue; let S = 0; for (let i = 0; i < h; i++) S += 1 / n; if (fromScoreNoSnap(S, TH) < (h * 10 === 9 * n ? 3 : 2)) accLow++; if (fromScore(S, TH) < (h * 10 === 9 * n ? 3 : 2)) log('accumulated low WITH SNAP', h, n); }
log(`accumulated-sum scores that would land low without SNAP: ${accLow} (SNAP rescues all)`);

log('== N2 precision alternative');
// all beats hit; |o|/W uniform in [0,1] -> mean s_i = 0.75
log('precision, every beat hit, offsets uniform over window: S = 0.75 -> step', fromScore(0.75, TH));
log('precision needs mean |o| <= ', (2 * (1 - 0.9) * 2).toFixed(2), 'ticks =', (2 * (1 - 0.9) * 2 * 50).toFixed(0), 'ms for clean with every beat hit; <=', (2 * (1 - 0.6) * 2 * 50).toFixed(0), 'ms for fair');

log('== N4 vanilla copper ore, expected raw copper per block');
for (const L of [0, 1, 2, 3]) {
  let tot = 0, cnt = 0;
  for (let base = 2; base <= 5; base++) {
    if (L === 0) { tot += base; cnt++; continue; }
    for (let r = 0; r < L + 2; r++) { const i = Math.max(0, r - 1); tot += base * (i + 1); cnt++; }
  }
  log(`Fortune ${L}: ${(tot / cnt).toFixed(6)} raw/block, multiplier ${(tot / cnt / 3.5).toFixed(6)}`);
}

log('== N6 smelter');
const B_FAIR = process.argv[2] === undefined ? 0.12 : Number(process.argv[2]);
if (!(B_FAIR >= 0 && B_FAIR < 0.25)) { console.log('b_fair must be a number from 0 up to 0.25'); process.exit(1); }
log('b(fair) =', B_FAIR);
const B = { rough: 0, fair: B_FAIR, clean: 0.25 };
const e = (r, c) => Math.floor(9 * (0.5 * r / 100 + B[c]));
const M = (r, c) => 1 + e(r, c) / 9;
const U = (r, c) => 1 + 0.5 * r / 100 + B[c];
let fairNothing = [], maxLoss = 0, sumLoss = 0, nearInt = [];
for (let r = 0; r <= 100; r++) {
  if (e(r, 'fair') === e(r, 'rough')) fairNothing.push(r);
  for (const c of ['rough', 'fair', 'clean']) { const x = 9 * (0.5 * r / 100 + B[c]); const loss = x - Math.floor(x); maxLoss = Math.max(maxLoss, loss); sumLoss += loss; if (Math.abs(x - Math.round(x)) < 1e-9 && x > 0) nearInt.push(`${r}/${c}:${x}`); }
}
log(`fair == rough (fair worth 0 nuggets) at ${fairNothing.length} of 101 r values: ${fairNothing.join(',')}`);
log(`floor loss per raw: max ${maxLoss.toFixed(4)} nugget, mean ${(sumLoss / 303).toFixed(4)} nugget (${(sumLoss / 303 / 9 * 100).toFixed(2)}% of an ingot)`);
log(`9x lands on a whole number at: ${nearInt.join(' ') || 'none (no float boundary risk)'}`);
let gmin = 9, gmax = 0, gminr, gmaxr, dmin = 9, dmax = 0;
for (let r = 0; r <= 100; r++) { const g = M(r, 'clean') / M(r, 'rough'); if (g < gmin) { gmin = g; gminr = r; } if (g > gmax) { gmax = g; gmaxr = r; } const d = e(r, 'clean') - e(r, 'rough'); dmin = Math.min(dmin, d); dmax = Math.max(dmax, d); }
log(`rough->clean gain: min +${((gmin - 1) * 100).toFixed(2)}% at r=${gminr}, max +${((gmax - 1) * 100).toFixed(2)}% at r=${gmaxr}; extra nuggets per raw ${dmin} to ${dmax}`);
let fcmin = 9; for (let r = 0; r <= 100; r++) fcmin = Math.min(fcmin, e(r, 'clean') - e(r, 'fair')); log('fair->clean extra nuggets per raw, min', fcmin);
log('max floored multiplier', M(100, 'clean').toFixed(6), 'max unfloored', U(100, 'clean'));
// expectations over r uniform 0..100
const avg = f => { let t = 0; for (let r = 0; r <= 100; r++) t += f(r); return t / 101; };
for (const c of ['rough', 'fair', 'clean']) log(`E[M | ${c}] over r uniform = ${avg(r => M(r, c)).toFixed(6)}  (M at r=50: ${M(50, c).toFixed(6)}; unfloored mean ${avg(r => U(r, c)).toFixed(6)})`);

log('== N8 worked examples (s=14)');
const raw = 14 * 3.5;
for (const [r, c, label] of [[40, 'fair', 'r40 fair'], [40, 'rough', 'r40 rough'], [40, 'clean', 'r40 clean'], [0, 'clean', 'r0 clean'], [0, 'rough', 'r0 rough'], [100, 'clean', 'r100 clean']]) log(`${label}: e=${e(r, c)} ingots=${(raw * M(r, c)).toFixed(4)} (S at 15/18 = ${(15 / 18).toFixed(4)} -> step ${fromScore(15 / 18, TH)})`);
log('r0 clean/rough', (M(0, 'clean') / M(0, 'rough')).toFixed(6), ' r40 clean/rough', (M(40, 'clean') / M(40, 'rough')).toFixed(6));

log('== N9 ten veins');
const raw10 = 10 * 14 * 3.5;
log(`raw ${raw10}; draft's figure (M at r=50 fair): ${(raw10 * M(50, 'fair')).toFixed(4)}; expectation over r uniform: ${(raw10 * avg(r => M(r, 'fair'))).toFixed(4)}`);
for (const c of ['rough', 'fair', 'clean']) log(`  ten veins ${c}: ${(raw10 * avg(r => M(r, c))).toFixed(2)} ingots`);
const stintTicks = 10 * beats(14) * 10;
log(`stint beat time for ten veins: ${stintTicks} ticks = ${stintTicks / 20} s (walking and finding not counted)`);
for (const [label, t] of [['iron', handTicks(3, 6)], ['diamond', handTicks(3, 8)], ['diamond Eff V', handTicks(3, 34)], ['Tempo strike', 8]]) { const blocks = stintTicks / t; log(`  same ${stintTicks / 20} s hand-mining copper ore, ${label} ${t} t/block: ${blocks.toFixed(2)} blocks, ${(blocks * 3.5).toFixed(2)} raw = ingots`); }
log(`  per block of vein (s=14): stint ${(beats(14) * 10 / 14).toFixed(3)} t/block vs iron hand ${handTicks(3, 6)}`);

log('== Silk Touch + crushing against the graded smelter');
const silkCrush = 5 + 0.25, silkCrushDeep = 7 + 0.25;
log(`copper ore crushed: ${silkCrush} crushed (= ingots) per block; deepslate copper ore: ${silkCrushDeep}`);
for (const c of ['rough', 'fair', 'clean']) { let first = null; for (let r = 0; r <= 100; r++) if (3.5 * M(r, c) >= silkCrush) { first = r; break; } log(`  no-Fortune graded beats silk+crush (${silkCrush}) for ${c}: from r=${first === null ? 'never' : first}`); }
for (const c of ['rough', 'fair', 'clean']) log(`  share of r where silk+crush beats no-Fortune graded, ${c}: ${(avg(r => (3.5 * M(r, c) < silkCrush ? 1 : 0)) * 100).toFixed(1)}%`);
log(`  Fortune III graded worst case (rough r0) ${(7.7).toFixed(2)} vs silk+crush ${silkCrush}`);
log(`  Fortune III multiplier 2.2 vs best floored grade ${M(100, 'clean').toFixed(4)}`);

log('== Price hook: unfloored price vs floored smelter');
let pmax = 0; for (let r = 0; r <= 100; r++) for (const c of ['rough', 'fair', 'clean']) pmax = Math.max(pmax, U(r, c) - M(r, c));
log(`raw sale beats smelt-then-sell by up to ${pmax.toFixed(4)} base per raw, mean ${(avg(r => (U(r, 'rough') - M(r, 'rough') + U(r, 'fair') - M(r, 'fair') + U(r, 'clean') - M(r, 'clean')) / 3)).toFixed(4)}`);

console.log(out.join('\n'));