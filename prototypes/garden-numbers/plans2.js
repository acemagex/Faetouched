'use strict'
// plans2.js - each tier's example seed set and layout, the plan builder and the run loop.
// Cells: [dx, dy, species]; cross: crossbreed cells; brushes in order [[a], [b], child].
const { Session, pct, SP } = require('./core2')
const { Player } = require('./player2')
const C8 = (a, b, c, d, e, f, g, h) => [[0, 0, a], [1, 0, b], [2, 0, c], [3, 0, d], [0, 1, e], [1, 1, f], [2, 1, g], [3, 1, h]]
const R1 = (child) => [[[0, 0], [1, 0], child]]
const SPECS = {
  // tier 1: D G T H, Moonbell (D x G)
  1: { tier: 1, species: ['dewcap', 'glimmerbean', 'thimbleroot', 'hushmoss'], w: 4, h: 3,
    cells: C8('dewcap', 'glimmerbean', 'thimbleroot', 'thimbleroot', 'hushmoss', 'hushmoss', 'dewcap', 'glimmerbean'), cross: { moonbell: [1, 2] }, brushes: R1('moonbell') },
  // tier 2: G B D H, the page's path Sunthistle (G x B); '2m' the same set by Moonbell (D x G)
  2: { tier: 2, species: ['glimmerbean', 'brindlewort', 'dewcap', 'hushmoss'], w: 4, h: 3,
    cells: C8('glimmerbean', 'brindlewort', 'dewcap', 'dewcap', 'hushmoss', 'hushmoss', 'glimmerbean', 'brindlewort'), cross: { sunthistle: [1, 2] }, brushes: R1('sunthistle') },
  '2m': { tier: 2, species: ['glimmerbean', 'brindlewort', 'dewcap', 'hushmoss'], w: 4, h: 3,
    cells: C8('dewcap', 'glimmerbean', 'brindlewort', 'brindlewort', 'hushmoss', 'hushmoss', 'dewcap', 'glimmerbean'), cross: { moonbell: [1, 2] }, brushes: R1('moonbell') },
  // tier 3: H E D B, Ashblossom (H x E)
  3: { tier: 3, species: ['hushmoss', 'emberpod', 'dewcap', 'brindlewort'], w: 4, h: 3,
    cells: C8('hushmoss', 'emberpod', 'dewcap', 'dewcap', 'brindlewort', 'brindlewort', 'hushmoss', 'emberpod'), cross: { ashblossom: [1, 2] }, brushes: R1('ashblossom') },
  // tier 4: Sunthistle (brought, magical) D G H, Moonbell
  4: { tier: 4, species: ['dewcap', 'glimmerbean', 'sunthistle', 'hushmoss'], w: 4, h: 3,
    cells: C8('dewcap', 'glimmerbean', 'sunthistle', 'sunthistle', 'hushmoss', 'hushmoss', 'dewcap', 'glimmerbean'), cross: { moonbell: [1, 2] }, brushes: R1('moonbell') },
  // tiers 5 to 8: the tier's base species with G, B, H; Sunthistle (G x B)
  5: { tier: 5, species: ['glimmerbean', 'brindlewort', 'saltreed', 'hushmoss'], w: 4, h: 3,
    cells: C8('glimmerbean', 'brindlewort', 'saltreed', 'saltreed', 'hushmoss', 'hushmoss', 'glimmerbean', 'brindlewort'), cross: { sunthistle: [1, 2] }, brushes: R1('sunthistle') },
  6: { tier: 6, species: ['glimmerbean', 'brindlewort', 'ghostcap', 'hushmoss'], w: 4, h: 3,
    cells: C8('glimmerbean', 'brindlewort', 'ghostcap', 'ghostcap', 'hushmoss', 'hushmoss', 'glimmerbean', 'brindlewort'), cross: { sunthistle: [1, 2] }, brushes: R1('sunthistle') },
  7: { tier: 7, species: ['glimmerbean', 'brindlewort', 'bramblethorn', 'hushmoss'], w: 4, h: 3,
    cells: C8('glimmerbean', 'brindlewort', 'bramblethorn', 'bramblethorn', 'hushmoss', 'hushmoss', 'glimmerbean', 'brindlewort'), cross: { sunthistle: [1, 2] }, brushes: R1('sunthistle') },
  8: { tier: 8, species: ['glimmerbean', 'brindlewort', 'owlclover', 'hushmoss'], w: 4, h: 3,
    cells: C8('glimmerbean', 'brindlewort', 'owlclover', 'owlclover', 'hushmoss', 'hushmoss', 'glimmerbean', 'brindlewort'), cross: { sunthistle: [1, 2] }, brushes: R1('sunthistle') },
  // tier 9: A G B H; Sunthistle, then Wyrdrose (Sunthistle x Ashblossom)
  9: { tier: 9, species: ['glimmerbean', 'brindlewort', 'hushmoss', 'ashblossom'], w: 4, h: 3,
    cells: [[0, 0, 'glimmerbean'], [1, 0, 'brindlewort'], [2, 0, 'hushmoss'], [3, 0, 'hushmoss'], [1, 1, 'ashblossom'], [2, 1, 'glimmerbean'], [3, 1, 'brindlewort'], [0, 2, 'ashblossom']],
    cross: { sunthistle: [0, 1], wyrdrose: [2, 2] }, brushes: [[[0, 0], [1, 0], 'sunthistle'], [[0, 1], [1, 1], 'wyrdrose']] },
  // tier 10: W (brought) G B A; the same path
  10: { tier: 10, species: ['glimmerbean', 'brindlewort', 'wyrdrose', 'ashblossom'], w: 4, h: 3,
    cells: [[0, 0, 'glimmerbean'], [1, 0, 'brindlewort'], [2, 0, 'wyrdrose'], [3, 0, 'wyrdrose'], [1, 1, 'ashblossom'], [2, 1, 'glimmerbean'], [3, 1, 'brindlewort'], [0, 2, 'ashblossom']],
    cross: { sunthistle: [0, 1], wyrdrose: [2, 2] }, brushes: [[[0, 0], [1, 0], 'sunthistle'], [[0, 1], [1, 1], 'wyrdrose']] },
  // tier 11: G B A S; Sunthistle, Wyrdrose, then Faerune (Wyrdrose x Starglass)
  11: { tier: 11, species: ['glimmerbean', 'brindlewort', 'ashblossom', 'starglass'], w: 4, h: 3,
    cells: [[0, 0, 'glimmerbean'], [1, 0, 'brindlewort'], [2, 0, 'starglass'], [1, 1, 'ashblossom'], [3, 1, 'starglass'], [0, 2, 'ashblossom'], [1, 2, 'glimmerbean'], [3, 2, 'brindlewort']],
    cross: { sunthistle: [0, 1], wyrdrose: [2, 1], faerune: [2, 2] }, brushes: [[[0, 0], [1, 0], 'sunthistle'], [[0, 1], [1, 1], 'wyrdrose'], [[2, 1], [3, 1], 'faerune']] },
}
// Place the cluster near the board's centre, at least two tiles in from the edge, where it costs
// fewest acts to prepare (pre-tilled tiles free, obstacles excluded).
function makePlan(s, spec) {
  const all = spec.cells.map(c => [c[0], c[1]]).concat(Object.values(spec.cross))
  const side = s.side, m = 2
  let best = null
  for (const vert of [false, true]) {
    const W = vert ? spec.h : spec.w, H = vert ? spec.w : spec.h
    for (let oy = 1 + m; oy + H <= side - 1 - m; oy++) for (let ox = 1 + m; ox + W <= side - 1 - m; ox++) {
      if (Math.abs(ox + W / 2 - side / 2) > 3 || Math.abs(oy + H / 2 - side / 2) > 3) continue
      let cost = s.rand() * 0.5
      for (const [dx, dy] of all) {
        const t = vert ? s.at(ox + dy, oy + dx) : s.at(ox + dx, oy + dy)
        const top = t.top
        if (top && top.kind === 'obstacle') { cost += 1000; continue }
        cost += top ? (top.kind === 'rock' ? top.size + 1 : top.kind === 'grass' ? (top.tall ? 3 : 2) : top.kind === 'weed' ? top.health + 1 : 0) : (t.tilled ? 0 : 1)
      }
      if (!best || cost < best.cost) best = { cost, ox, oy, vert }
    }
  }
  const T = ([dx, dy]) => best.vert ? s.at(best.ox + dy, best.oy + dx) : s.at(best.ox + dx, best.oy + dy)
  const brushes = spec.brushes.map(([a, b, child]) => ({ a: T(a), b: T(b), child }))
  const bset = new Set(); for (const B of brushes) { bset.add(B.a); bset.add(B.b) }
  const cells = spec.cells.map(c => { const t = T([c[0], c[1]]); return { t, sp: c[2], brush: bset.has(t) } })
  cells.sort((a, b) => (3 * SP[b.sp].growth - 3 * SP[a.sp].growth) || (b.brush - a.brush))
  const cross = {}; for (const sp in spec.cross) cross[sp] = T(spec.cross[sp])
  const ts = all.map(T)
  return { cells, cross, brushes, cx: ts.reduce((a, t) => a + t.x, 0) / ts.length, cy: ts.reduce((a, t) => a + t.y, 0) / ts.length, cost: best.cost }
}
function run(key, sOpts, pOpts) {
  const spec = SPECS[key]
  const s = new Session(Object.assign({ tier: spec.tier, species: spec.species }, sOpts))
  const plan = makePlan(s, spec)
  const p = new Player(s, plan, pOpts || {})
  const every = p.o.every, start = p.o.start
  while (s.t < s.timer && s.win === null) {
    if (s.t >= start && (s.t - start) % every === 0) p.decide(); else p.drift()
    s.tick()
  }
  return { s, p, plan }
}
const f = (a) => a.length ? `p10 ${pct(a, 0.1)} / med ${pct(a, 0.5)} / p90 ${pct(a, 0.9)}` : '-'
module.exports = { SPECS, makePlan, run, f }
if (require.main === module) {
  // node plans2.js <spec> <seed> [sessionJSON] [playerJSON]: one traced run
  const key = process.argv[2] || '1', seed = Number(process.argv[3] || 1)
  const so = process.argv[4] ? JSON.parse(process.argv[4]) : {}, po = process.argv[5] ? JSON.parse(process.argv[5]) : {}
  const r = run(key, Object.assign({ seed, trace: true }, so), po)
  for (const l of r.s.log) console.log(l)
  console.log('win', r.s.win, 'timer', r.s.timer, 's', r.s.s.toFixed(3), 'D', r.s.D, 'mana', Math.round(r.s.mana), 'busy', r.p.busy, 'walked', Math.round(r.p.walked))
  console.log(JSON.stringify(r.s.st))
}
