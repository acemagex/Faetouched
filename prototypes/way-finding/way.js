'use strict'
// A throwaway trial of B-225's way-finding: can one search, priced in ticks, give a big body straight legs over block land,
// take one-block slopes head on, and weigh a walk round against a leap or a climb?
//   node prototypes/way-finding/trial.js      the figures in the proposal
//
// The land here is a height for every column (no caves or bridges: the real thing needs several floors to a column). A
// place is a corner where four columns meet, as the game stands a body two blocks wide.

// ---- the land ----

class Land {
  constructor(w, d, height) { this.w = w; this.d = d; this.h = new Float64Array(w * d); this.read = 0; for (let z = 0; z < d; z++) for (let x = 0; x < w; x++) this.h[z * w + x] = height(x, z) }
  at(x, z) { this.read++; return x < 0 || z < 0 || x >= this.w || z >= this.d ? 999 : this.h[z * this.w + x] }
  // what a box of that half width stands on: the highest column under it
  floor(x, z, half) {
    let top = -999
    for (let cz = Math.floor(z - half + 1e-6); cz <= Math.floor(z + half - 1e-6); cz++) for (let cx = Math.floor(x - half + 1e-6); cx <= Math.floor(x + half - 1e-6); cx++) top = Math.max(top, this.at(cx, cz))
    return top
  }
}

// ---- a body, and its ways of going. Every cost is in ticks. ----

const LESHY = {
  half: 0.95, turn: 4, // degrees a tick
  paces: { walk: 0.0453, jog: 0.1576, sprint: 0.3502 },
  step: 1, // it takes a block in its stride, up or down
  drop: 1,
  steep: { rise: 6, within: 8 }, // over this it jogs
  climb: { up: 3, ticks: 50 }, // a placeholder: there is no such clip
  down: { most: 3, ticks: 35 }, // lets itself down by its hands; a placeholder too
  // lead, rear, air, and the landing: 10 ticks on its hands, 25 on its feet (B-224's clips). run: blocks it must be able to run up
  leap: { near: 4, far: 12, up: 4, down: 8, run: 6, ticks: (far, up) => 10 + 18 + Math.max(12, far * 2.2) + (up >= 1.5 ? 25 : 10) },
}

// Sweeps the body along a straight line, an eighth of a block at a time: at a half some legs cut corners (compare.js). null when it cannot walk it; else the ticks it takes, steep parts at a jog.
function straight(land, b, ax, az, bx, bz, fine = 8) {
  const gap = Math.hypot(bx - ax, bz - az)
  if (gap === 0) return 0
  const n = Math.max(1, Math.ceil(gap * fine)), dx = (bx - ax) / n, dz = (bz - az) / n, part = gap / n
  let y = land.floor(ax, az, b.half), ticks = 0
  const back = [y]
  for (let i = 1; i <= n; i++) {
    const to = land.floor(ax + dx * i, az + dz * i, b.half)
    if (to - y > b.step || y - to > b.drop) return null
    y = to
    back.push(y)
    const was = back[Math.max(0, back.length - 1 - Math.round(b.steep.within / part))]
    ticks += part / (Math.abs(y - was) >= b.steep.rise ? b.paces.jog : b.paces.sprint)
  }
  return ticks
}

// A leap from one place to another: clear when the body is above every column under its arc, with room behind it to run up,
// unless it starts where the body stands already (it has just landed, and may leap again).
function arc(land, b, ax, az, bx, bz, standing = false) {
  const y0 = land.floor(ax, az, b.half), y1 = land.floor(bx, bz, b.half), gap = Math.hypot(bx - ax, bz - az)
  if (y1 - y0 > b.leap.up || y0 - y1 > b.leap.down || y1 < -50) return null
  if (b.leap.run && !standing && straight(land, b, ax - (bx - ax) / gap * b.leap.run, az - (bz - az) / gap * b.leap.run, ax, az) === null) return null
  const top = Math.max(y0, y1) + 2, n = Math.ceil(gap * 2)
  for (let i = 1; i < n; i++) {
    const s = i / n, lift = 4 * (top - (y0 + y1) / 2) * s * (1 - s), y = y0 + (y1 - y0) * s + lift
    if (land.floor(ax + (bx - ax) * s, az + (bz - az) * s, b.half) > y + 0.01) return null
  }
  return b.leap.ticks(gap, y1 - y0)
}

// ---- the search ----

const EIGHT = [[1, 0], [1, 1], [0, 1], [-1, 1], [-1, 0], [-1, -1], [0, -1], [1, -1]]

class Heap {
  constructor() { this.a = [] }
  push(f, v) { const a = this.a; let i = a.length; a.push([f, v]); while (i > 0) { const p = (i - 1) >> 1; if (a[p][0] <= a[i][0]) break; [a[p], a[i]] = [a[i], a[p]]; i = p } }
  pop() { const a = this.a, top = a[0], end = a.pop(); if (a.length) { a[0] = end; let i = 0; for (;;) { let c = 2 * i + 1; if (c >= a.length) break; if (c + 1 < a.length && a[c + 1][0] < a[c][0]) c++; if (a[i][0] <= a[c][0]) break; [a[i], a[c]] = [a[c], a[i]]; i = c } } return top }
}

// ways: which of walk, climb and leap it may use. most: places looked at before it gives the best so far.
function search(land, b, from, to, { ways = ['walk', 'climb', 'leap'], most = 20000, any = true } = {}) {
  const W = land.w + 1, id = (x, z) => z * W + x, X = (i) => i % W, Z = (i) => Math.floor(i / W)
  const cost = new Map(), prev = new Map(), kind = new Map(), done = new Set(), open = new Heap()
  const reach = (x, z) => Math.hypot(to[0] - x, to[1] - z) / b.paces.sprint
  const s = id(...from), goal = id(...to)
  cost.set(s, 0); open.push(reach(...from), s)
  let looked = 0, best = s, bestLeft = reach(...from)
  const offer = (i, n, c, how, f) => { if (c < (cost.has(n) ? cost.get(n) : Infinity)) { cost.set(n, c); prev.set(n, i); kind.set(n, how); open.push(c + f, n) } }
  while (open.a.length && looked < most) {
    const i = open.pop()[1]
    if (done.has(i)) continue
    done.add(i); looked++
    const x = X(i), z = Z(i), g = cost.get(i), y = land.floor(x, z, b.half), left = reach(x, z)
    if (left < bestLeft) { bestLeft = left; best = i }
    if (i === goal) break
    let cut = false
    for (const [dx, dz] of EIGHT) {
      const nx = x + dx, nz = z + dz
      if (nx < 1 || nz < 1 || nx >= land.w || nz >= land.d) continue
      const n = id(nx, nz), one = straight(land, b, x, z, nx, nz)
      if (one === null) {
        cut = true
        if (ways.includes('climb') && (dx === 0 || dz === 0)) { // a ledge square ahead: up and onto it
          const tx = x + dx * 2, tz = z + dz * 2, up = land.floor(tx, tz, b.half) - y
          if (up > b.step && up <= b.climb.up && land.floor(nx, nz, b.half) - y <= up && tx > 0 && tz > 0 && tx < land.w && tz < land.d) offer(i, id(tx, tz), g + b.climb.ticks, 'climb', reach(tx, tz))
          if (b.down && -up > b.drop && -up <= b.down.most && tx > 0 && tz > 0 && tx < land.w && tz < land.d) offer(i, id(tx, tz), g + b.down.ticks, 'down', reach(tx, tz))
        }
        continue
      }
      if (done.has(n)) continue
      // any angle (Theta*): if the place before this one sees the next in a straight line, the leg runs on from there
      const p = prev.get(i)
      if (any && p !== undefined && kind.get(i) === 'walk') {
        const all = straight(land, b, X(p), Z(p), nx, nz)
        if (all !== null && cost.get(p) + all <= g + one) { offer(p, n, cost.get(p) + all, 'walk', reach(nx, nz)); continue }
      }
      offer(i, n, g + one, 'walk', reach(nx, nz))
    }
    if (cut && ways.includes('leap')) { // only where walking is cut short, 16 ways
      for (let a = 0; a < 16; a++) for (const far of [5, 7, 9, 12]) {
        const tx = Math.round(x + Math.cos(a * Math.PI / 8) * far), tz = Math.round(z + Math.sin(a * Math.PI / 8) * far)
        if (tx < 1 || tz < 1 || tx >= land.w || tz >= land.d || done.has(id(tx, tz))) continue
        if (reach(tx, tz) > left) continue // never away from where it is going
        const t = arc(land, b, x, z, tx, tz, i === s)
        if (t !== null) offer(i, id(tx, tz), g + t, 'leap', reach(tx, tz))
      }
    }
  }
  const end = done.has(goal) ? goal : best, legs = []
  for (let i = end; i !== s; i = prev.get(i)) legs.unshift({ how: kind.get(i), from: [X(prev.get(i)), Z(prev.get(i))], to: [X(i), Z(i)] })
  return { found: end === goal, ticks: cost.get(end), legs, looked }
}

// Looks for leaps only where the other ways give none, or one half as long again as the straight line at a sprint.
function searchLean(land, b, from, to) {
  const r = search(land, b, from, to, { any: false, ways: ['walk', 'climb'] })
  if (r.found && r.ticks <= 1.5 * Math.hypot(to[0] - from[0], to[1] - from[1]) / b.paces.sprint) return r
  return { ...search(land, b, from, to, { any: false }), twice: true }
}

// Joins walking legs where one straight line does as well: for a plain eight-way route, or what Theta* left.
function pull(land, b, legs, fine = 8) {
  const out = []
  for (let i = 0; i < legs.length; i++) {
    if (legs[i].how !== 'walk') { out.push(legs[i]); continue }
    let j = i, sum = straight(land, b, ...legs[i].from, ...legs[i].to), last = i
    while (++j < legs.length && legs[j].how === 'walk') {
      sum += straight(land, b, ...legs[j].from, ...legs[j].to)
      const all = straight(land, b, ...legs[i].from, ...legs[j].to, fine)
      if (all !== null && all <= sum + 1) last = j
    }
    out.push({ how: 'walk', from: legs[i].from, to: legs[last].to })
    i = last
  }
  return out
}

// ---- the body on its way: it turns so many degrees a tick and no more, and aims at a point a little ahead on its route ----

function follow(land, b, legs, from, { ahead = 4, most = 20000, yaw0 = null, early = false } = {}) {
  let [x, z] = from, yaw = yaw0, ticks = 0, bumps = 0, turned = 0, gone = 0, slow = 0
  const off = (a, c) => ((c - a + 540) % 360) - 180
  for (let i = 0; i < legs.length; i++) {
    const l = legs[i]
    const toYaw = Math.atan2(l.to[1] - l.from[1], l.to[0] - l.from[0]) * 180 / Math.PI
    if (yaw === null) yaw = toYaw
    if (l.how !== 'walk') { const t = l.how === 'climb' ? b.climb.ticks : l.how === 'down' ? b.down.ticks : b.leap.ticks(Math.hypot(l.to[0] - l.from[0], l.to[1] - l.from[1]), land.floor(...l.to, b.half) - land.floor(...l.from, b.half)); ticks += t + Math.abs(off(yaw, toYaw)) / b.turn; yaw = toYaw; [x, z] = l.to; continue }
    const next = legs[i + 1] && legs[i + 1].how === 'walk' ? legs[i + 1] : null
    for (;;) {
      const left = Math.hypot(l.to[0] - x, l.to[1] - z)
      // a leg is left early only if the body can go straight on to the next one's end from here (AtlasEngineCa/Pathfinding's
      // rule, the idea only): else a wide body turns before it is past the corner and scrapes along it
      if (ticks > most || left < 0.4 || (next && left < Math.min(ahead, 2) && (early || straight(land, b, x, z, ...next.to) !== null))) break
      // the point to aim at: so far ahead along this leg, or round the corner onto the next
      const len = Math.hypot(l.to[0] - l.from[0], l.to[1] - l.from[1]), ux = (l.to[0] - l.from[0]) / len, uz = (l.to[1] - l.from[1]) / len
      const along = Math.max(0, (x - l.from[0]) * ux + (z - l.from[1]) * uz) + ahead
      let px, pz
      if (along <= len || !next) { const s = Math.min(along, len); px = l.from[0] + ux * s; pz = l.from[1] + uz * s } else {
        const nl = Math.hypot(next.to[0] - next.from[0], next.to[1] - next.from[1]), s = Math.min(along - len, nl)
        px = next.from[0] + (next.to[0] - next.from[0]) / nl * s; pz = next.from[1] + (next.to[1] - next.from[1]) / nl * s
      }
      if (straight(land, b, x, z, px, pz) === null) { px = l.to[0]; pz = l.to[1] } // the corner cannot be cut here
      else if (next && along > len && Math.hypot(px - x, pz - z) < 1) break // a sharp corner: it stands on the next leg already
      const want = off(yaw, Math.atan2(pz - z, px - x) * 180 / Math.PI), d = Math.max(-b.turn, Math.min(b.turn, want))
      yaw += d; turned += Math.abs(d); ticks++
      // it slows for a corner, and goes no faster than the pace whose turning circle still meets the point: else it goes round it for ever
      const meets = Math.hypot(px - x, pz - z) * b.turn * Math.PI / 180 / (2 * Math.max(0.01, Math.sin(Math.min(90, Math.abs(want)) * Math.PI / 180)))
      const pace = Math.abs(want) > 45 ? 0 : Math.min(Math.abs(want) > 12 ? b.paces.jog : b.paces.sprint, meets)
      if (pace < b.paces.sprint) slow++
      const nx = x + Math.cos(yaw * Math.PI / 180) * pace, nz = z + Math.sin(yaw * Math.PI / 180) * pace, y = land.floor(x, z, b.half)
      if (Math.abs(land.floor(nx, nz, b.half) - y) > b.step) { bumps++; if (Math.abs(want) < 5) { x += (l.to[0] - x) * 0.05; z += (l.to[1] - z) * 0.05 } continue }
      gone += pace; x = nx; z = nz
    }
  }
  return { ticks: Math.round(ticks), turned: Math.round(turned), bumps, blocks: Math.round(gone), slow }
}

module.exports = { Heap, Land, LESHY, straight, arc, search, searchLean, pull, follow }
