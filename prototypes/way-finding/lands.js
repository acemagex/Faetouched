'use strict';
// This trial beside Instinct's way-finding, over the same trips: from (10, z) to (82, z) on each land, as compare.js has them.
//   node prototypes/way-finding/lands.js [lands of each kind] > suite/instinct/src/test/resources/way/trial.txt
// what it finds on each land, for Instinct's tests to hold themselves against (WayAgreementTest). A line is: kind | seed | a sum over
// the land's heights | from x | from z | to x | to z | and for walking, for walking and climbing, and for those with leaps: whether a
// way was found, and its ticks from place to place, before it is pulled straight.
//   node prototypes/way-finding/lands.js --walks [lands of each kind]
// how the walks went, to set beside the first table of `node tools/instinct.js way` (trial.js averages only the trips that all its
// kinds of search make, which on terraces are the 14 easiest of 200).
const { Land, LESHY, search, pull, follow } = require('./way.js');
const { lands } = require('./trial.js');

const walks = process.argv.includes('--walks');
const runs = Number(process.argv.slice(2).find((a) => Number(a) > 0)) || 8;
const mean = (a) => a.reduce((x, y) => x + y, 0) / a.length;
for (const [name, make] of Object.entries(lands)) {
  const rows = [];
  for (let s = 1; s <= runs; s++) {
    const land = new Land(96, 96, make(s));
    const a = [10, 12 + (s * 37) % 70], z = [82, 12 + (s * 53) % 70];
    if (walks) {
      let r, legs, ms = Infinity;
      for (let k = 0; k < 2; k++) { // twice, for the first often pays for what is not its own
        const t0 = process.hrtime.bigint();
        r = search(land, LESHY, a, z, { any: false });
        legs = r.found ? pull(land, LESHY, r.legs) : [];
        ms = Math.min(ms, Number(process.hrtime.bigint() - t0) / 1e6);
      }
      rows.push({ found: r.found, legs: legs.length, moves: legs.filter((l) => l.how !== 'walk').length, places: r.looked, ms, ...(r.found ? follow(land, LESHY, legs, a) : {}) });
      continue;
    }
    let sum = 0;
    for (const h of land.h) sum = (sum * 31 + h) % 1000003;
    const out = [name, s, sum, ...a, ...z];
    for (const ways of [['walk'], ['walk', 'climb'], ['walk', 'climb', 'leap']]) {
      const r = search(land, LESHY, a, z, { any: false, ways });
      out.push(r.found, r.found ? r.ticks.toFixed(3) : 0);
    }
    console.log(out.join('|'));
  }
  if (!walks) continue;
  const there = rows.filter((r) => r.found), of = (k) => mean(there.map((r) => r[k]));
  console.log(`${name.padEnd(22)} way found ${there.length}/${rows.length}  legs ${of('legs').toFixed(1)}  ${(of('ticks') / 20).toFixed(1)} s  moves ${of('moves').toFixed(2)}  bumps ${of('bumps').toFixed(2)}  turned ${of('turned').toFixed(0)}  places ${mean(rows.map((r) => r.places)).toFixed(0)}  ${mean(rows.map((r) => r.ms)).toFixed(2)} ms`);
}
