'use strict';
const { fight, show } = require('./slice.js');
let seed = 4242; const rnd = () => { seed = (seed * 1103515245 + 12345) & 0x7fffffff; return seed / 0x7fffffff; };
const pick = a => a[Math.floor(rnd() * a.length)];
const ALL = ['O1', 'O2', 'O3', 'R1', 'R2', 'R3', 'R4'];
const F = (...a) => a.map(x => ({ s: x.slice(0, 2), l: x.slice(2) }));
const runs = [
  ['E3', 6, F('S3L2', 'S4L5', 'S1L1', 'S2L4'), 'W1'], ['E3', 6, F('S3L2', 'S4L5', 'S1L1', 'S2L4'), 'W2'], ['E3', 6, F('S3L6', 'S4L5', 'S1L1', 'S2L4'), 'W1'],
  ['E1', 1, F('S3L6', 'S4L4', 'S1L1', 'S2L4'), 'W1'], ['E1', 1, F('S3L6', 'S4L4', 'S1L1', 'S2L4'), 'W2'], ['E2', 1, F('S3L2', 'S4L5', 'S1L1', 'S2L4'), 'W1'], ['E2', 1, F('S3L6', 'S4L5', 'S1L1', 'S2L4'), 'W2'],
];
for (const [en, c, faces, wood] of runs) {
  const best = {}; const lo = { faces, frame: 'F1', wood, ench: 'N1', cur: ALL };
  for (let i = 0; i < 120000; i++) {
    const w = pick([0.5, 0.8, 0.9, 0.95, 0.98]);
    const s = fight(lo, en, c, 330, can => (rnd() < w ? -1 : pick(can)), { immortal: true, unlimited: true });
    for (const k of ['maxHit', 'castTick', 'castTickBE', 'castLife', 'allTick', 'allTickBE', 'free', 'tickActs', 'capDrops']) best[k] = Math.max(best[k] || 0, s[k] || 0);
  }
  console.log(en, 'x' + c, show(lo), JSON.stringify(best));
}
// what a summoner's own hits lose to the limit of 8 when eight minions strike on one tick
for (const l of ['', 'L1']) {
  let d = 0, t = 0;
  for (let i = 0; i < 2000; i++) { const s = fight({ faces: F('S5' + l, 'S1L1', 'S2', 'S3'), frame: 'F2', wood: '', ench: '', cur: [] }, 'BOSS', 1, 400, can => pick(can), { immortal: true }); d += s.capDrops; t += s.total; }
  console.log('summoner', l || '-', 'hits dropped by the limit, mean a 20 s fight', (d / 2000).toFixed(1), 'damage', (t / 2000).toFixed(0));
}
