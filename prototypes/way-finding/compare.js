#!/usr/bin/env node
'use strict'
// What three rules are worth, each against the trial without it: leaving a corner late, sweeping finely, looking for leaps only
// where they are needed.   node prototypes/way-finding/compare.js [lands of each kind, 40]
const { Land, LESHY, straight, search, searchLean, pull, follow } = require('./way.js')
const { lands } = require('./trial.js')

const runs = Number(process.argv[2]) || 40, mean = (a) => (a.length ? a.reduce((x, y) => x + y, 0) / a.length : 0)
const timed = (f) => { const t0 = process.hrtime.bigint(), r = f(); return { r, ms: Number(process.hrtime.bigint() - t0) / 1e6 } }
for (const [name, make] of Object.entries(lands)) {
  const late = [], early = [], always = [], lean = []
  let legs = 0, cut = 0, stuck = 0, twice = 0
  for (let s = 1; s <= runs; s++) {
    const land = new Land(96, 96, make(s)), a = [10, 12 + (s * 37) % 70], z = [82, 12 + (s * 53) % 70]
    const all = timed(() => search(land, LESHY, a, z, { any: false })), few = timed(() => searchLean(land, LESHY, a, z))
    if (!all.r.found || !few.r.found) continue
    always.push({ ms: all.ms, ticks: all.r.ticks }); lean.push({ ms: few.ms, ticks: few.r.ticks })
    if (few.r.twice) twice++
    const way = pull(land, LESHY, all.r.legs), l = follow(land, LESHY, way, a), e = follow(land, LESHY, way, a, { early: true })
    if (l.ticks >= 20000) stuck++; else if (e.ticks < 20000) { late.push(l); early.push(e) }
    // the legs a sweep by the half block would allow, looked at again by the eighth
    for (const g of pull(land, LESHY, all.r.legs, 2)) if (g.how === 'walk') { legs++; if (straight(land, LESHY, ...g.from, ...g.to) === null) cut++ }
  }
  const of = (a, k) => mean(a.map((x) => x[k])).toFixed(1)
  console.log(`${name}, ${always.length} trips`)
  console.log(`  corners: left early ${of(early, 'bumps')} scrapes in ${(mean(early.map((x) => x.ticks)) / 20).toFixed(1)} s; left late ${of(late, 'bumps')} in ${(mean(late.map((x) => x.ticks)) / 20).toFixed(1)} s${stuck ? `; STUCK ${stuck}` : ''}`)
  console.log(`  sweep by the half block: ${cut} of ${legs} legs cut a corner`)
  console.log(`  leaps looked for always ${of(always, 'ms')} ms, ways of ${(mean(always.map((x) => x.ticks)) / 20).toFixed(1)} s; only where needed ${of(lean, 'ms')} ms, ${(mean(lean.map((x) => x.ticks)) / 20).toFixed(1)} s, searched twice on ${twice}`)
}
