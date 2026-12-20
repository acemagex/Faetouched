'use strict';
// B-210: what a cast does when minions strike many creatures, are killed by them, and stand where their owner's own spells
// reach them (the author, 2026-12-16: 153 C, break effects counted apart; 154 A, a kill of one's own is a kill). Every
// reach is at its widest, as in the rest of the simulator: the line, the burst and the zone cover every creature and every
// minion, and L3's burst too. The last part sets the worst up by hand: a paid S2 + L3 through as many wounded minions as the
// staff can own (two a cast and three charges on F1; the cap of 8 on F2), at creatures broken, cut and chilled. So these are the most, never the usual. Run: node own.js [fights a staff]
const { fight, show } = require('./slice.js');
let seed = 2026; const rnd = () => { seed = (seed * 1103515245 + 12345) & 0x7fffffff; return seed / 0x7fffffff; };
const pick = a => a[Math.floor(rnd() * a.length)];
const N = +process.argv[2] || 20000;
const ALL = ['O1', 'O2', 'O3', 'R1', 'R2', 'R3', 'R4'];
const F = (...a) => a.map(x => ({ s: x.slice(0, 2), l: x.slice(2) }));
const FACES = [F('S5L3', 'S2L3', 'S3L2', 'S4L4'), F('S5L1', 'S2L3', 'S3L2', 'S4L5'), F('S5L3', 'S3L2', 'S1L1', 'S2L4'), F('S5L3', 'S2L3', 'S3', 'S6L6')];
const plain = ['acts', 'casts', 'budget'], own = ['ownOne', 'ownOneBE', 'ownLife', 'ownAll', 'ownAllBE', 'ownActs', 'ownCasts', 'budget'];
for (const among of [false, true]) {
  console.log(among ? '\n== minions among the creatures: casts that kill their own' : '== minions that roam and are bitten; nobody kills their own');
  const keys = among ? own : plain, best = {};
  for (const [en, c] of [['E3', 6], ['BOSS', 1], ['E2', 1]]) {
    for (const faces of FACES) for (const frame of ['F1', 'F2']) for (const wood of ['W1', 'W2']) {
      const lo = { faces, frame, wood, ench: 'N1', cur: ALL };
      for (let i = 0; i < N / 10; i++) {
        const w = pick([0, 0.3, 0.6, 0.9]);
        const s = fight(lo, en, c, 420, can => (rnd() < w ? -1 : pick(can)), { immortal: i % 2 === 0, roam: true, bite: true, among });
        for (const k of keys) if ((s[k] || 0) > (best[k] || [0])[0]) best[k] = [s[k], `${en} x${c} ${i % 2 ? 'mortal' : 'immortal'} ${show(lo)}`];
      }
    }
  }
  // The search rarely has everything ready at once, so the worst is set up by hand below.
  for (const k of keys) console.log(k.padEnd(9), String((best[k] || [0])[0]).padStart(5), ' ', (best[k] || [0, ''])[1]);
}
console.log('\n== by hand: one S2 + L3 through wounded minions, at creatures broken, chilled and cut to Lightning');
for (const [frame, n, s5] of [['F1', 6, 'S5L1'], ['F2', 8, 'S5L1'], ['F2', 6, 'S5L3']]) for (const [en, c] of [['BOSS', 1], ['E3', 6]]) for (const immortal of en === 'E3' ? [true, false] : [true]) {
  const lo = { faces: F('S2L3', s5, 'S1', 'S3'), frame, wood: 'W1', ench: 'N1', cur: ALL };
  let cast = false;
  const s = fight(lo, en, c, 12, () => (cast ? -1 : (cast = true, 0)), { immortal, among: true, begin: (T, make) => { for (const t of T) { t.broke = 90; t.lock = 190; t.shock = 90; t.chill = 90; } make(n); } });
  console.log(`${frame} ${s5} ${n} minions, ${en} x${c} ${immortal ? 'immortal' : 'mortal'}`.padEnd(44), own.map(k => k + ' ' + (s[k] || 0)).join(', '));
}
