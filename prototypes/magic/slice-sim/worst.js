'use strict';
const { fight, show, resolve, E } = require('./slice.js');
let seed = 777; const rnd = () => { seed = (seed * 1103515245 + 12345) & 0x7fffffff; return seed / 0x7fffffff; };
const pick = a => a[Math.floor(rnd() * a.length)];
const ALL = ['O1', 'O2', 'O3', 'R1', 'R2', 'R3', 'R4'];
// 1. worst cases, targeted: random waits, F1, every curio, both woods, effect or none
const GL = { S1: ['', 'L1', 'L2', 'L4', 'L5'], S2: ['', 'L3', 'L4'], S3: ['', 'L1', 'L2', 'L4', 'L6'], S4: ['', 'L4', 'L5', 'L6'], S5: ['', 'L1', 'L3'], S6: ['', 'L4', 'L6'] };
for (const [en, c] of [['E1', 1], ['E2', 1], ['E3', 6]]) for (const noC of [false, true]) {
  const best = {};
  for (let i = 0; i < 60000; i++) {
    const ids = Object.keys(GL).sort(() => rnd() - 0.5).slice(0, 4);
    const lo = { faces: ids.map(s => ({ s, l: pick(GL[s]) })), frame: pick(['F1', 'F1', 'F2', '']), wood: pick(['W1', 'W2']), ench: pick(['N1', '']), cur: noC ? [] : ALL };
    const w = pick([0, 0.5, 0.9, 0.97]);
    const s = fight(lo, en, c, 320, can => (rnd() < w ? -1 : pick(can)), { immortal: true });
    for (const k of ['maxHit', 'castTick', 'castTickBE', 'castLife', 'allTick', 'allTickBE', 'free']) if ((s[k] || 0) > ((best[k] || [0])[0])) best[k] = [s[k], show(lo)];
  }
  console.log(`\n== ${en} x${c} ${noC ? 'NO curios' : 'all curios'}`);
  for (const k in best) console.log(k.padEnd(11), String(best[k][0]).padStart(5), ' ', best[k][1]);
}
// 2. what each part adds: damage in 10 s on a 300-health dummy weak to Lightning, random play averaged
const base = { faces: [{ s: 'S1', l: 'L1' }, { s: 'S2', l: 'L4' }, { s: 'S3', l: 'L2' }, { s: 'S4', l: 'L5' }], frame: '', wood: '', ench: '', cur: [] };
const V = {
  'bare staff, no glyphs': { ...base, faces: base.faces.map(f => ({ s: f.s, l: '' })) },
  'glyphs': base, 'glyphs, F1': { ...base, frame: 'F1' }, 'glyphs, F1, W1': { ...base, frame: 'F1', wood: 'W1' },
  'glyphs, F1, W1, N1': { ...base, frame: 'F1', wood: 'W1', ench: 'N1' },
  '... + one pair (O1 R1)': { ...base, frame: 'F1', wood: 'W1', ench: 'N1', cur: ['O1', 'R1'] },
  '... + two sources, two results (O1 O2 R1 R2)': { ...base, frame: 'F1', wood: 'W1', ench: 'N1', cur: ['O1', 'O2', 'R1', 'R2'] },
  '... + every curio': { ...base, frame: 'F1', wood: 'W1', ench: 'N1', cur: ALL },
};
console.log('\n10 s on a 300-health dummy weak to Lightning (immortal, random play, mean of 4000)');
for (const k in V) {
  let t = 0, ch = 0, M = 0; for (let i = 0; i < 4000; i++) { const s = fight(V[k], 'BOSS', 1, 200, can => pick(can), { immortal: true }); t += s.total; ch += s.chains; M = Math.max(M, s.total); }
  console.log(k.padEnd(48), 'mean', (t / 4000).toFixed(0).padStart(4), ' best', M, ' chains', (ch / 4000).toFixed(1));
}
// 3. the same source twice a hit in a crowd, if written without once_per_cast and cooldown and deaf to free hits: actions on
//    one tick (with include_free each chain wakes the other source too, and the count grows much faster: the contract, 2.9)
for (const n of [6, 8, 12, 20]) console.log(`crowd ${n}: two per-hit sources and a break effect each = ${3 * n} actions in a tick, budget 24, dropped ${Math.max(0, 3 * n - 24)}`);
// 4. clarity: share of time held
for (const [d, c] of [[20, 100], [40, 100], [60, 100], [80, 100], [98, 100], [100, 100], [200, 100], [80, 60], [80, 200]]) console.log(`hold ${d} ticks, clarity ${c}: at most ${(100 * d / (d + c)).toFixed(0)}% held, cycle ${(d + c) / 20} s`);
// 5. resolved stats
for (const fr of ['', 'F1', 'F2']) for (const w of ['', 'W1', 'W2']) console.log((fr || '-').padEnd(3), (w || '-').padEnd(3), Object.keys(GL).map(s => { const r = resolve({ s, l: '' }, { frame: fr, wood: w }); return `${s}:${s === 'S5' ? r.n + 'x' + r.md : r.dmg}/${r.ch}${s === 'S4' ? '/' + r.dur : ''}`; }).join('  '));
for (const f of [['S1', 'L1'], ['S1', 'L2'], ['S3', 'L2'], ['S5', 'L1']]) for (const w of ['', 'W1']) { const r = resolve({ s: f[0], l: f[1] }, { frame: f[0] === 'S5' ? 'F2' : 'F1', wood: w }); console.log(f.join('+'), w || '-', 'dmg', r.dmg, r.types.join('+'), 'n', r.n, 'md', r.md); }
