#!/usr/bin/env node
'use strict'
// Is a place good for a creature that is not there yet? The same ways of going as the search (way.js), asked from every
// place in a circle at once: how much of it can be reached from the middle AND come back from.
//   node prototypes/way-finding/judge.js [lands of each kind]
const { Heap, Land, LESHY, straight, arc, search } = require('./way.js')
const { lands } = require('./trial.js')

// Bodies beside the Leshy's: what a body file would say, with everything left out that it has not.
const BODIES = {
  leshy: LESHY,
  humanoid: { half: 0.3, turn: 20, paces: { walk: 0.12, jog: 0.12, sprint: 0.2 }, step: 1, drop: 3, steep: { rise: 99, within: 8 }, ways: ['walk'] },
  hound: { half: 0.45, turn: 12, paces: { walk: 0.1, jog: 0.2, sprint: 0.35 }, step: 1, drop: 3, steep: { rise: 99, within: 8 }, ways: ['walk', 'leap'],
    leap: { near: 2, far: 5, up: 1, down: 4, ticks: (far) => 8 + far * 3 } },
}

// Every way out of every place in the circle: the map of a sphere. Made once, kept while the land stands.
function map(land, b, [cx, cz], radius) {
  const ways = b.ways || ['walk', 'climb', 'leap'], places = new Map(), W = land.w + 1
  let edges = 0
  const inside = (x, z) => Math.hypot(x - cx, z - cz) <= radius && x > 0 && z > 0 && x < land.w && z < land.d
  for (let z = Math.ceil(cz - radius); z <= cz + radius; z++) for (let x = Math.ceil(cx - radius); x <= cx + radius; x++) {
    if (!inside(x, z)) continue
    const out = [], y = land.floor(x, z, b.half)
    let cut = false
    for (const [dx, dz] of [[1, 0], [1, 1], [0, 1], [-1, 1], [-1, 0], [-1, -1], [0, -1], [1, -1]]) {
      if (!inside(x + dx, z + dz)) continue
      const t = straight(land, b, x, z, x + dx, z + dz)
      if (t !== null) { out.push([(z + dz) * W + x + dx, t, 'walk']); continue }
      cut = true
      if (ways.includes('climb') && (dx === 0 || dz === 0) && inside(x + 2 * dx, z + 2 * dz)) {
        const up = land.floor(x + 2 * dx, z + 2 * dz, b.half) - y
        if (b.down && -up > b.drop && -up <= b.down.most) out.push([(z + 2 * dz) * W + x + 2 * dx, b.down.ticks, 'down'])
        if (up > b.step && up <= b.climb.up && land.floor(x + dx, z + dz, b.half) - y <= up) out.push([(z + 2 * dz) * W + x + 2 * dx, b.climb.ticks, 'climb'])
      }
    }
    if (cut && ways.includes('leap')) for (let a = 0; a < 16; a++) for (let far = b.leap.near + 1; far <= b.leap.far; far += 2) {
      const tx = Math.round(x + Math.cos(a * Math.PI / 8) * far), tz = Math.round(z + Math.sin(a * Math.PI / 8) * far)
      if (!inside(tx, tz)) continue
      const t = arc(land, b, x, z, tx, tz, x === cx && z === cz)
      if (t !== null) out.push([tz * W + tx, t, 'leap'])
    }
    edges += out.length
    places.set(z * W + x, out)
  }
  return { places, edges, W }
}

const flood = (next, from) => { const seen = new Set([from]), todo = [from]; while (todo.length) for (const n of next(todo.pop())) if (!seen.has(n)) { seen.add(n); todo.push(n) } return seen }

function judge(land, b, centre, radius) {
  const m = map(land, b, centre, radius), at = centre[1] * m.W + centre[0], back = new Map()
  for (const [i, out] of m.places) for (const [n] of out) { if (!back.has(n)) back.set(n, []); back.get(n).push(i) }
  const there = flood((i) => (m.places.get(i) || []).map((e) => e[0]), at), home = flood((i) => back.get(i) || [], at)
  const both = [...there].filter((i) => home.has(i)), used = { walk: 0, climb: 0, down: 0, leap: 0 }
  for (const i of both) for (const [, , how] of m.places.get(i)) used[how]++
  // room for a run-up: places with ten clear blocks in a line some way
  let run = 0
  for (const i of both.filter((_, k) => k % 9 === 0)) { const x = i % m.W, z = Math.floor(i / m.W); if ([0, 1, 2, 3].some((a) => straight(land, b, x, z, x + Math.round(10 * Math.cos(a * Math.PI / 4)), z + Math.round(10 * Math.sin(a * Math.PI / 4))) !== null)) run++ }
  return { map: m, share: both.length / m.places.size, oneWay: (there.size - both.length) / m.places.size, run: run / Math.max(1, Math.ceil(both.length / 9)), used }
}

// The same question answered from the kept map: the shortest way in ticks, over ways already worked out.
function kept(m, from, to, b) {
  const X = (i) => i % m.W, Z = (i) => Math.floor(i / m.W), goal = to[1] * m.W + to[0], s = from[1] * m.W + from[0], cost = new Map([[s, 0]]), done = new Set(), open = new Heap()
  const h = (i) => Math.hypot(X(i) - to[0], Z(i) - to[1]) / b.paces.sprint
  open.push(0, s)
  while (open.a.length) {
    const i = open.pop()[1]
    if (done.has(i)) continue
    if (i === goal) return { ticks: cost.get(i), looked: done.size }
    done.add(i)
    for (const [n, t] of m.places.get(i) || []) { const c = cost.get(i) + t; if (!done.has(n) && c < (cost.has(n) ? cost.get(n) : Infinity)) { cost.set(n, c); open.push(c + h(n), n) } }
  }
  return null
}

module.exports = { BODIES, judge, kept }

if (require.main === module) {
  const runs = Number(process.argv[2]) || 40, radius = 40, mean = (a) => a.reduce((x, y) => x + y, 0) / a.length
  console.log(`A circle of ${radius} blocks, ${runs} lands of each kind. Share: ground it can reach and come back from; one way: can reach and not come back`)
  for (const [name, make] of Object.entries(lands)) {
    console.log('\n' + name)
    for (const [who, b] of Object.entries(BODIES)) {
      const got = [], same = []
      for (let s = 1; s <= runs; s++) {
        const land = new Land(96, 96, make(s)), centre = [48, 48], t0 = process.hrtime.bigint(), j = judge(land, b, centre, radius), ms = Number(process.hrtime.bigint() - t0) / 1e6
        got.push({ ...j, ms })
        if (who === 'leshy') { // does the judgement agree with the search in play?
          const places = [...j.map.places.keys()], to = places[(s * 7919) % places.length], goal = [to % j.map.W, Math.floor(to / j.map.W)]
          const t1 = process.hrtime.bigint(), k = kept(j.map, centre, goal, b), us = Number(process.hrtime.bigint() - t1) / 1000
          const t2 = process.hrtime.bigint(), f = search(land, b, centre, goal, { any: false }), fs = Number(process.hrtime.bigint() - t2) / 1000
          same.push({ agree: !!k === f.found, kept: us, fresh: fs })
        }
      }
      const good = got.filter((g) => g.share >= 0.6).length
      console.log(`  ${who.padEnd(9)} share ${(100 * mean(got.map((g) => g.share))).toFixed(0).padStart(3)}%  one way ${(100 * mean(got.map((g) => g.oneWay))).toFixed(0).padStart(3)}%  room to run ${(100 * mean(got.map((g) => g.run))).toFixed(0).padStart(3)}%  good (60% or more) ${String(good).padStart(2)}/${runs}  ways out ${Math.round(mean(got.map((g) => g.map.edges)))}  ${mean(got.map((g) => g.ms)).toFixed(0)} ms`
        + (same.length ? `  | kept map and search agree ${same.filter((x) => x.agree).length}/${runs}; a route from the map ${(mean(same.map((x) => x.kept)) / 1000).toFixed(2)} ms, searched afresh ${(mean(same.map((x) => x.fresh)) / 1000).toFixed(2)}` : ''))
    }
  }
}
