'use strict'
const { Session } = require('./core')
const { Player } = require('./player')
// Tier 1: a 2 x 4 block [D* G* T T / H H D G], D* and G* kept for the brush; the block placed where it
// needs the fewest acts to prepare (pre-tilled tiles free); the Moonbell on a pre-tilled tile outside it.
function tier1Plan(s) {
  const rows = [['dewcap', 'glimmerbean', 'thimbleroot', 'thimbleroot'], ['hushmoss', 'hushmoss', 'dewcap', 'glimmerbean']]
  let best = null
  for (const vert of [false, true]) {
    const h = vert ? 4 : 2, w = vert ? 2 : 4
    for (let y = 1; y + h <= s.side - 1; y++) for (let x = 1; x + w <= s.side - 1; x++) {
      let cost = s.rand() * 0.5
      for (let r = 0; r < h; r++) for (let c = 0; c < w; c++) {
        const t = s.at(x + c, y + r)
        cost += t.top ? 2 : (t.tilled ? 0 : 1)
      }
      if (!best || cost < best.cost) best = { cost, x, y, vert }
    }
  }
  const cells = []
  for (let r = 0; r < 2; r++) for (let c = 0; c < 4; c++) {
    const t = best.vert ? s.at(best.x + r, best.y + c) : s.at(best.x + c, best.y + r)
    cells.push({ t, sp: rows[r][c] })
  }
  const block = new Set(cells.map(c => c.t))
  const d = (a, b) => Math.abs(a.x - b.x) + Math.abs(a.y - b.y)
  const free = s.tiles.filter(t => !t.edge && !block.has(t) && t.top === null)
  free.sort((a, b) => ((b.tilled ? 1 : 0) - (a.tilled ? 1 : 0)) || (d(a, cells[0].t) - d(b, cells[0].t)))
  const prepActs = best.cost
  return { cells, cross: { moonbell: free[0] }, brushes: [{ a: cells[0].t, b: cells[1].t }], prepActs }
}
// Tier 2 (G, B, H, E): G* B* . H* E* on row y0; Sunthistle under G*, Ashblossom under B* (beside it);
// singles G, B, H, E spaced on row y0 + 3; Wyrdrose's cell at (x0 + 3, y0 + 2).
function tier2Plan(s) {
  const x0 = 4, y0 = 5, A = (x, y) => s.at(x, y)
  const cells = [
    { t: A(x0, y0), sp: 'glimmerbean' }, { t: A(x0 + 1, y0), sp: 'brindlewort' },
    { t: A(x0 + 3, y0), sp: 'hushmoss' }, { t: A(x0 + 4, y0), sp: 'emberpod' },
    { t: A(x0, y0 + 3), sp: 'glimmerbean' }, { t: A(x0 + 2, y0 + 3), sp: 'brindlewort' },
    { t: A(x0 + 4, y0 + 3), sp: 'hushmoss' }, { t: A(x0 + 6, y0 + 3), sp: 'emberpod' },
  ]
  const cross = { sunthistle: A(x0, y0 + 1), ashblossom: A(x0 + 1, y0 + 1), wyrdrose: A(x0 + 3, y0 + 2) }
  const brushes = [{ a: cells[0].t, b: cells[1].t }, { a: cells[2].t, b: cells[3].t }, { a: cross.sunthistle, b: cross.ashblossom }]
  return { cells, cross, brushes }
}
// Tier 3 (G, B, A, S brought in; A and S level 0): G* B* on row 5; Sunthistle at (5,6) between G* and A*;
// Wyrdrose at (6,8) beside S* (7,8); Faerune at (9,6); singles on row 10.
function tier3Plan(s) {
  const A = (x, y) => s.at(x, y)
  const cells = [
    { t: A(5, 5), sp: 'glimmerbean' }, { t: A(6, 5), sp: 'brindlewort' },
    { t: A(5, 7), sp: 'ashblossom' }, { t: A(7, 8), sp: 'starglass' },
    { t: A(4, 10), sp: 'glimmerbean' }, { t: A(6, 10), sp: 'brindlewort' },
    { t: A(8, 10), sp: 'ashblossom' }, { t: A(10, 10), sp: 'starglass' },
  ]
  const cross = { sunthistle: A(5, 6), wyrdrose: A(6, 8), faerune: A(9, 6) }
  const brushes = [{ a: cells[0].t, b: cells[1].t }, { a: cross.sunthistle, b: cells[2].t }, { a: cross.wyrdrose, b: cells[3].t }]
  return { cells, cross, brushes }
}
const TIERS = {
  1: {},
  2: { side: 14, difficulty: 14, species: ['glimmerbean', 'brindlewort', 'hushmoss', 'emberpod'], tierLevel: 2, timer: 1500, weedInterval: 30 },
  3: { side: 16, difficulty: 23, species: ['glimmerbean', 'brindlewort', 'ashblossom', 'starglass'], tierLevel: 3, timer: 2100, weedInterval: 25, weedTypes: ['creepvine', 'thornrush'] },
}
// A prompt player also readies the crossbreeds' cells (clear, till) with acts left over.
function prep(s, p, plan) {
  for (const sp in plan.cross) {
    const t = plan.cross[sp]
    if (p.b < 1 || (t.top && t.top.kind === 'plant')) continue
    if (t.top && (t.top.kind === 'grass' || (t.top.kind === 'weed' && p.o.scythe !== 'none'))) { if (s.scythe(t)) p.b--; continue }
    if (t.top && t.top.kind === 'rock') { if (s.till(t)) p.b--; continue }
    if (!t.top && !t.tilled && s.till(t)) p.b--
  }
}
function demand(s) {
  // waterings a minute to keep every plant from drying at its current drain (pollinating doubled)
  let d = 0, touch = 0
  for (const p of s.plants()) { d += 60 * s.drain(p) / require('./core').SP[p.top.sp].water; touch += s.drain(p) - (p.top.poll ? 2 : 1) > 0 ? 1 : 0 }
  return { d, touch }
}
// A player brushing a planned pair waters whichever parent is dry in the same moment, then brushes.
function coordinate(s, p, plan) {
  plan.brushes.forEach((B, i) => {
    if (p.done.has(i) || p.b < 1 || s.mana < s.o.brush) return
    const ok = (t) => t.top && t.top.kind === 'plant' && !t.top.poll && !t.top.defended && t.top.prog >= 3 * require('./core').SP[t.top.sp].growth
    if (!ok(B.a) || !ok(B.b)) return
    const dry = [B.a, B.b].filter(t => t.top.dry)
    if (dry.length > s.ch.can.n) return
    for (const t of dry) s.water(t)
    if (s.brush(B.a, B.b)) { p.done.add(i); p.b-- }
  })
}
// every k: the player acts one second in k; start: no act before that second.
function run(tier, sOpts, pOpts, every, start) {
  every = every || 1; start = start || 0
  const s = new Session(Object.assign({}, TIERS[tier], sOpts))
  const plan = tier === 1 ? tier1Plan(s) : tier === 2 ? tier2Plan(s) : tier3Plan(s)
  const p = new Player(s, plan, pOpts)
  const minutes = []
  while (s.t < s.o.timer && s.win === null) {
    if (s.t >= start && s.t % every === 0) { p.b = p.o.acts; coordinate(s, p, plan); p.step(); prep(s, p, plan) }
    s.tick()
    if (s.t % 60 === 0) { const dm = demand(s); minutes.push({ t: s.t, weeds: s.weeds().length, demand: dm.d, touched: dm.touch, mana: s.mana }) }
  }
  return { s, p, plan, minutes }
}
module.exports = { tier1Plan, tier2Plan, tier3Plan, run, TIERS }
