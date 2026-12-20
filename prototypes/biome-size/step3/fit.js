// Fit each namespace's land per region group from the probes, then search region weights for even mod totals.
// Model: percent_i (of all samples) = sum_g a_ig * p_g, p_g = w_g / W, groups V (vanilla/Terralith), BOP (10:8:2 tied),
// BWG (three equal), Y (YUNG's cave region: a modified vanilla overworld, weight 3, hard-coded).
const fs = require('fs'); const path = require('path');
const dir = path.dirname(__filename);
const runs = [
  ['p0-base', { V: 6, BOP: 20, BWG: 24 }],
  ['p1-v24', { V: 24, BOP: 20, BWG: 24 }],
  ['p2-bopx2', { V: 6, BOP: 40, BWG: 24 }],
  ['p3-bwghalf', { V: 6, BOP: 20, BWG: 12 }],
];
const Y = 3;
const G = ['V', 'BOP', 'BWG', 'Y'];
const p = (w) => { const W = w.V + w.BOP + w.BWG + Y; return [w.V / W, w.BOP / W, w.BWG / W, Y / W]; };
const data = runs.map(([tag, w]) => { const m = JSON.parse(fs.readFileSync(path.join(dir, `mt-${tag}.json`), 'utf8')); return { tag, w, m }; });
const nsList = data[0].m.namespaces.map((n) => n.ns);
const biomes = Object.fromEntries(data[0].m.namespaces.map((n) => [n.ns, n.biomes]));
const pct = (m, ns) => { const n = m.namespaces.find((x) => x.ns === ns); return n ? (n.landShare * m.landPct) / 100 : 0; };
// Solve the 4x4 system per namespace (Gaussian elimination); also water+other as one more "namespace" to keep land% honest.
function solve(A, b) {
  const n = A.length; const M = A.map((r, i) => [...r, b[i]]);
  for (let c = 0; c < n; c++) {
    let piv = c; for (let r = c + 1; r < n; r++) if (Math.abs(M[r][c]) > Math.abs(M[piv][c])) piv = r;
    [M[c], M[piv]] = [M[piv], M[c]];
    for (let r = 0; r < n; r++) if (r !== c) { const f = M[r][c] / M[c][c]; for (let k = c; k <= n; k++) M[r][k] -= f * M[c][k]; }
  }
  return M.map((r, i) => r[n] / r[i]);
}
const A = data.map((d) => p(d.w));
const a = {};
for (const ns of nsList) a[ns] = solve(A, data.map((d) => pct(d.m, ns)));
console.log('fitted percent of each group\'s area that is this namespace\'s land:');
for (const ns of nsList) console.log('  ' + ns.padEnd(20) + G.map((g, k) => `${g} ${a[ns][k].toFixed(1)}`).join('  '));
// Check: predicted vs measured for each run.
for (const d of data) console.log(d.tag, nsList.map((ns) => `${ns.split('_')[0].slice(0, 8)} ${pct(d.m, ns).toFixed(1)}/${a[ns].reduce((s, v, k) => s + v * p(d.w)[k], 0).toFixed(1)}`).join(' '));
// Search: V, BOP total, BWG total on a grid; score = sum over namespaces of log(share/fair)^2 weighted by biome count.
const totalB = Object.values(biomes).reduce((s, v) => s + v, 0);
function evalW(w) {
  const pp = p(w); const pr = Object.fromEntries(nsList.map((ns) => [ns, Math.max(0.01, a[ns].reduce((s, v, k) => s + v * pp[k], 0))]));
  const land = Object.values(pr).reduce((s, v) => s + v, 0);
  let score = 0; const rows = [];
  for (const ns of nsList) { const share = (100 * pr[ns]) / land; const fair = (100 * biomes[ns]) / totalB; const r = share / fair; score += biomes[ns] * Math.log(r) ** 2; rows.push(`${ns} ${share.toFixed(1)}% (fair ${fair.toFixed(1)}, x${r.toFixed(2)})`); }
  return { score, rows, land };
}
let best = null;
for (let V = 2; V <= 200; V += 2) for (let B = 4; B <= 80; B += 2) for (let W = 3; W <= 60; W += 3) {
  const e = evalW({ V, BOP: B, BWG: W }); if (!best || e.score < best.e.score) best = { w: { V, BOP: B, BWG: W }, e };
}
for (const w of [{ V: 24, BOP: 20, BWG: 24 }, { V: 24, BOP: 20, BWG: 12 }, { V: 48, BOP: 20, BWG: 12 }, { V: 60, BOP: 16, BWG: 6 }, { V: 100, BOP: 16, BWG: 6 }]) { const e = evalW(w); console.log(JSON.stringify(w), 'score', e.score.toFixed(1), '|', e.rows.join('; ')); }
console.log('\nnow:', evalW({ V: 6, BOP: 20, BWG: 24 }).rows.join('; '));
console.log('best:', JSON.stringify(best.w), 'score', best.e.score.toFixed(2)); console.log('  ' + best.e.rows.join('\n  '));
