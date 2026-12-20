#!/usr/bin/env node
'use strict'
// The figures for B-225's way-finding.   node prototypes/way-finding/trial.js
const { Land, LESHY, straight, search, pull, follow } = require('./way.js')

// smooth noise from a seed, the same on every machine
function noise(seed) {
  const at = (x, z) => { let h = Math.imul(x, 374761393) + Math.imul(z, 668265263) + Math.imul(seed, 1274126177) | 0; h = Math.imul(h ^ (h >>> 13), 1274126177); return ((h ^ (h >>> 16)) >>> 0) / 4294967296 }
  const mix = (a, b, t) => a + (b - a) * t * t * (3 - 2 * t)
  return (x, z) => { const ix = Math.floor(x), iz = Math.floor(z), fx = x - ix, fz = z - iz; return mix(mix(at(ix, iz), at(ix + 1, iz), fx), mix(at(ix, iz + 1), at(ix + 1, iz + 1), fx), fz) }
}
const hills = (seed, high, wide) => { const n = noise(seed); return (x, z) => Math.floor(64 + high * (n(x / wide, z / wide) + 0.35 * n(x / 9 + 50, z / 9 + 50))) }
// trees: trunks two blocks wide and ten high, some of them
const wooded = (seed, base, share) => { const n = noise(seed + 99); return (x, z) => base(x, z) + (n(Math.floor(x / 2) * 7.3, Math.floor(z / 2) * 7.3) < share ? 10 : 0) }

const lands = {
  'open rolling hills': (s) => hills(s, 14, 34),
  'steep hills': (s) => hills(s, 34, 30),
  'wooded hills': (s) => wooded(s, hills(s, 14, 34), 0.05),
  'terraces 3 high': (s) => { const h = hills(s, 22, 40); return (x, z) => Math.floor(h(x, z) / 3) * 3 },
  'a gorge 7 wide': (s) => { const h = hills(s, 10, 40), n = noise(s + 5); return (x, z) => { const mid = 48 + 14 * (n(0.5, z / 20) - 0.5); return Math.abs(x - mid) < 3.5 ? 40 : h(x, z) } },
}
const mean = (a) => a.reduce((x, y) => x + y, 0) / a.length
const at = (a, q) => [...a].sort((x, y) => x - y)[Math.min(a.length - 1, Math.floor(a.length * q))]
const kinds = {
  'eight ways, walking': (l, f, t) => { const r = search(l, LESHY, f, t, { ways: ['walk'], any: false }); return r },
  'eight ways, then pulled straight': (l, f, t) => { const r = search(l, LESHY, f, t, { ways: ['walk'], any: false }); r.legs = pull(l, LESHY, r.legs); return r },
  'any angle, walking': (l, f, t) => { const r = search(l, LESHY, f, t, { ways: ['walk'] }); r.legs = pull(l, LESHY, r.legs); return r },
  'any angle, with climb and leap': (l, f, t) => { const r = search(l, LESHY, f, t); r.legs = pull(l, LESHY, r.legs); return r },
  'eight ways and climb only, pulled': (l, f, t) => { const r = search(l, LESHY, f, t, { any: false, ways: ['walk', 'climb'] }); r.legs = pull(l, LESHY, r.legs); return r },
  'eight ways, climb and leap, pulled': (l, f, t) => { const r = search(l, LESHY, f, t, { any: false }); r.legs = pull(l, LESHY, r.legs); return r },
}
module.exports = { lands }
if (require.main !== module) return // judge.js wants only the lands
const runs = Number(process.argv[2]) || 60
for (const [name, make] of Object.entries(lands)) {
  console.log(`\n${name}: ${runs} lands of 96 x 96, about 70 blocks to go`)
  const rows = {}, tries = []
  for (let s = 1; s <= runs; s++) {
    const land = new Land(96, 96, make(s)), n = noise(s + 1000)
    const spot = (x0) => { for (let k = 0; k < 60; k++) { const x = x0 + Math.floor(n(k, 1.5) * 8), z = 10 + Math.floor(n(k, 7.5) * 76), y = land.floor(x, z, 0.95); if (y < 110 && y > 50 && [[1, 0], [-1, 0], [0, 1], [0, -1]].every(([a, b]) => straight(land, LESHY, x, z, x + a, z + b) !== null)) return [x, z] } return null }
    const a = spot(8), b = spot(78)
    if (a && b) tries.push([land, a, b])
  }
  for (const [k, f] of Object.entries(kinds)) rows[k] = tries.map(([land, a, b]) => { land.read = 0; const t0 = process.hrtime.bigint(), r = f(land, a, b), us = Number(process.hrtime.bigint() - t0) / 1000; return { ...r, us, read: land.read, go: r.found ? follow(land, LESHY, r.legs, a) : null } })
  // legs, turns and times are compared over the trips that every kind makes, or that the last one makes where some make none
  let both = tries.map((_, i) => i).filter((i) => Object.values(rows).every((r) => r[i].found))
  const few = both.length === 0
  if (few) both = tries.map((_, i) => i)
  for (const [k, r] of Object.entries(rows)) {
    if (few && !r.every((x) => x.found)) { console.log(`  ${k.padEnd(36)} gets there ${String(r.filter((x) => x.found).length).padStart(2)}/${tries.length}  places ${mean(r.map((x) => x.looked)).toFixed(0).padStart(5)}  ${(mean(r.map((x) => x.us)) / 1000).toFixed(1).padStart(5)} ms`); continue }
    const g = both.map((i) => r[i].go)
    const lost = r.filter((x) => x.go && x.go.ticks >= 20000).length
    if (lost) console.log(`  STUCK on ${lost} of the trips below`) // the follower never came to the end
    console.log(`  ${k.padEnd(36)} gets there ${String(r.filter((x) => x.found).length).padStart(2)}/${tries.length}  legs ${mean(both.map((i) => r[i].legs.length)).toFixed(1).padStart(5)}  turned ${mean(g.map((x) => x.turned)).toFixed(0).padStart(4)} deg  ${(mean(g.map((x) => x.ticks)) / 20).toFixed(1).padStart(5)} s  bumps ${mean(g.map((x) => x.bumps)).toFixed(1).padStart(5)}  places ${mean(r.map((x) => x.looked)).toFixed(0).padStart(5)}  ${(mean(r.map((x) => x.us)) / 1000).toFixed(1).padStart(5)} ms, 9 in 10 under ${(at(r.map((x) => x.us), 0.9) / 1000).toFixed(1)}  leaps ${r.reduce((n, x) => n + x.legs.filter((l) => l.how === 'leap').length, 0)} climbs ${r.reduce((n, x) => n + x.legs.filter((l) => l.how === 'climb').length, 0)} let down ${r.reduce((n, x) => n + x.legs.filter((l) => l.how === 'down').length, 0)}`)
  }
  console.log(`  (times, legs and turns over the ${both.length} trips that all of them make)`)
}
// straight up a slope of one-block steps, slantwise: one leg?
const slope = new Land(60, 60, (x) => 64 + Math.max(0, Math.min(20, x - 15)))
const back = (l) => pull(slope, LESHY, l)
const r = search(slope, LESHY, [8, 10], [45, 37], { ways: ['walk'] })
console.log(`\na slope of twenty steps, taken slantwise: ${back(r.legs).length} leg(s), ${follow(slope, LESHY, back(r.legs), [8, 10]).turned} degrees turned`)
const old = search(slope, LESHY, [8, 10], [45, 37], { ways: ['walk'], any: false })
const oldLegs = old.legs.filter((l, i) => i === 0 || Math.atan2(l.to[1] - l.from[1], l.to[0] - l.from[0]) !== Math.atan2(old.legs[i - 1].to[1] - old.legs[i - 1].from[1], old.legs[i - 1].to[0] - old.legs[i - 1].from[0])).length
console.log(`the same in eight ways: ${oldLegs} straight piece(s), ${follow(slope, LESHY, old.legs, [8, 10]).turned} degrees turned`)
