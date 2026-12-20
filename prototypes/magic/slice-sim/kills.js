'use strict';
// Kill times: fastest found by directed random play, for the bare staff and the fullest staves.
const { fight, show } = require('./slice.js');
let seed = 99; const rnd = () => { seed = (seed * 1103515245 + 12345) & 0x7fffffff; return seed / 0x7fffffff; };
const pick = a => a[Math.floor(rnd() * a.length)];
const F = (...a) => a.map(x => ({ s: x.slice(0, 2), l: x.slice(2) }));
const ALL = ['O1', 'O2', 'O3', 'R1', 'R2', 'R3', 'R4'];
const L = {
  'bare, four spells': { faces: F('S1', 'S2', 'S3', 'S4'), frame: '', wood: '', ench: '', cur: [] },
  'glyphs only': { faces: F('S1L1', 'S2L4', 'S3L2', 'S4L5'), frame: '', wood: '', ench: '', cur: [] },
  'F1 W1 N1, no curios': { faces: F('S1L1', 'S2L4', 'S3L2', 'S4L5'), frame: 'F1', wood: 'W1', ench: 'N1', cur: [] },
  'F1 W1 N1, one pair O2 R1': { faces: F('S1L1', 'S2L4', 'S3L2', 'S4L5'), frame: 'F1', wood: 'W1', ench: 'N1', cur: ['O2', 'R1'] },
  'F1 W1 N1, all curios': { faces: F('S1L1', 'S2L4', 'S3L2', 'S4L5'), frame: 'F1', wood: 'W1', ench: 'N1', cur: ALL },
  'F2 W2 N1 summoner': { faces: F('S5L1', 'S2L4', 'S3L2', 'S4L4'), frame: 'F2', wood: 'W2', ench: 'N1', cur: [] },
};
for (const en of ['E1', 'E2', 'BOSS']) for (const k in L) {
  const t = [];
  for (let i = 0; i < 20000; i++) { const s = fight(L[k], en, 1, 1200, can => pick(can), {}); t.push(s.kill < 0 ? 9999 : s.kill); }
  t.sort((a, b) => a - b);
  console.log(en.padEnd(5), k.padEnd(28), 'fastest', t[0], 'ticks, median', t[t.length >> 1], 'not killed', t.filter(x => x === 9999).length);
}
for (const k in L) { let t = 0; for (let i = 0; i < 4000; i++) t += fight(L[k], 'BOSS', 1, 200, can => pick(can), { immortal: true }).total; console.log('10 s on E4', k.padEnd(28), (t / 4000).toFixed(0)); }
