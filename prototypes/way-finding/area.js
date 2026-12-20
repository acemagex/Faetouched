#!/usr/bin/env node
'use strict'
// A guardian's area: a sphere cut off by the surface, and the places in it a player can stand where the guardian cannot get at
// them. Throwaway, for B-225 and B-227; made-up land only.   node prototypes/way-finding/area.js [lands of each kind]
const assert = require('assert')
const { Land, straight } = require('./way.js')
const { BODIES, judge } = require('./judge.js')
const { lands } = require('./trial.js')

// "The surface" over a place is the LOWEST bare ground within 8 blocks of it. top(x, z) is the height of the land as it is
// generated, with no trees, water or buildings (in the game: the chunk generator's getBaseHeight, which loads nothing).
// Why the lowest: straight down from the top of a cliff or an arch, its face and the ground beneath would count as deep.
const GRID = 4, ROUND = 8
const surface = (top) => (x, z) => {
  const gx = Math.round(x / GRID) * GRID, gz = Math.round(z / GRID) * GRID
  let low = Infinity
  for (let a = -ROUND; a <= ROUND; a += GRID) for (let b = -ROUND; b <= ROUND; b += GRID) low = Math.min(low, top(gx + a, gz + b))
  return low
}
// under: it lives on the surface, and its area goes so deep below. free: it lives below, and leaves so many blocks on top.
function area({ centre, radius, under, free }, top) {
  if ((under === undefined) === (free === undefined)) throw new Error('say "under" or "free", one of the two')
  const s = surface(top)
  return (x, y, z) => Math.hypot(x - centre[0], y - centre[1], z - centre[2]) <= radius && (under !== undefined ? y >= s(x, z) - under : y < s(x, z) - free)
}

// Where a player who may not build can stand, coming in from the rim, and the guardian cannot get at them: no place of its
// own ground is within 3.5 blocks with the player at most 2 higher (the Leshy's grab).
const PLAYER = { half: 0.3, turn: 360, paces: { walk: 0.2, jog: 0.2, sprint: 0.28 }, step: 1, drop: 20, steep: { rise: 99, within: 8 }, ways: ['walk', 'leap'], leap: { near: 1, far: 4, up: 1, down: 20, ticks: (far) => far * 4 } }
function perches(land, guardian, centre, radius) {
  const g = judge(land, guardian, centre, radius), p = judge(land, PLAYER, centre, radius).map, W = p.W, X = (i) => i % W, Z = (i) => Math.floor(i / W)
  const flood = (m, from, back) => {
    let next = (i) => (m.places.get(i) || []).map((e) => e[0])
    if (back) { const b = new Map(); for (const [i, out] of m.places) for (const [n] of out) { if (!b.has(n)) b.set(n, []); b.get(n).push(i) } next = (i) => b.get(i) || [] }
    const seen = new Set(from), todo = [...from]
    while (todo.length) for (const n of next(todo.pop())) if (!seen.has(n)) { seen.add(n); todo.push(n) }
    return seen
  }
  const c = [centre[1] * W + centre[0]], home = flood(g.map, c, true), ground = [...flood(g.map, c, false)].filter((i) => home.has(i)), mine = new Set(ground)
  const rim = [...p.places.keys()].filter((i) => Math.hypot(X(i) - centre[0], Z(i) - centre[1]) > radius - 2), theirs = flood(p, rim, false)
  // pits: they can come in and, with nothing to dig or build, not out again
  const free = flood(p, rim, true), pits = [...theirs].filter((i) => !free.has(i)).length
  let out = 0
  for (const i of theirs) {
    const x = X(i), z = Z(i), y = land.floor(x, z, PLAYER.half)
    let got = false
    for (let a = -3; a <= 3 && !got; a++) for (let b = -3; b <= 3 && !got; b++) if (Math.hypot(a, b) <= 3.5 && mine.has((z + b) * W + x + a) && Math.abs(y - land.floor(x + a, z + b, guardian.half)) <= 2) got = true
    if (!got) out++
  }
  return { share: g.share, perches: out / theirs.size, pits: pits / theirs.size }
}

module.exports = { area, surface, perches }

if (require.main === module) {
  const flat = () => 64, C = [0, 64, 0], on = (top, o = {}) => area({ centre: C, radius: 48, under: 15, ...o }, top), below = (top, y = 30) => area({ centre: [0, y, 0], radius: 40, free: 5 }, top)
  const cliff = (x) => (x < 10 ? 64 : 104), arch = (w) => (x, z) => (Math.abs(x - 20) < w / 2 ? 90 : 64)
  const rows = [
    ['level ground: a block of it, and 15 under it', on(flat)(5, 49, 5), true],
    ['a mine 16 under it is nobody\'s', on(flat)(5, 48, 5), false],
    ['beyond the radius', on(flat)(49, 64, 0), false],
    ['the middle of a cliff\'s face, 20 under its top', on(cliff)(11, 84, 0), true],
    ['deep in that cliff, 30 blocks in, 20 under its top', on(cliff)(36, 84, 0), false],
    ['the ground under an arch 12 wide and 26 high', on(arch(12))(20, 64, 0), true],
    ['the ground under a roof of land 40 wide (a limit of the rule)', on(arch(40))(20, 64, 0), false],
    ['one who lives below: the top 5 are free', below(flat)(0, 60, 0), false],
    ['one who lives below: the 6th is its own', below(flat)(0, 58, 0), true],
    ['one who lives in a cliff: the cliff\'s face is free', below(cliff, 80)(12, 80, 0), false],
    ['one who lives in a cliff: 20 blocks in is its own', below(cliff, 80)(30, 80, 0), true],
  ]
  for (const [what, got, want] of rows) { assert.strictEqual(got, want, what); console.log(`  ${got ? 'inside ' : 'outside'} ${what}`) }
  assert.throws(() => area({ centre: C, radius: 9 }, flat))
  const runs = Number(process.argv[2]) || 10
  console.log(`\nPlaces a player can stand and it cannot get at them, of all a player can come to in a circle of 40; ${runs} lands of each kind`)
  for (const [name, make] of Object.entries(lands)) for (const who of ['leshy', 'humanoid']) {
    const r = []
    for (let s = 1; s <= runs; s++) r.push(perches(new Land(96, 96, make(s)), BODIES[who], [48, 48], 40))
    const pc = (k) => (100 * r.reduce((n, x) => n + x[k], 0) / runs).toFixed(1).padStart(5)
    console.log(`  ${name.padEnd(20)} ${who.padEnd(9)} its ground ${pc('share')}%  out of its reach ${pc('perches')}%  worst ${(100 * Math.max(...r.map((x) => x.perches))).toFixed(0)}%${who === 'leshy' ? `  pits they cannot leave ${pc('pits')}%, worst ${(100 * Math.max(...r.map((x) => x.pits))).toFixed(0)}%` : ''}`)
  }
}
