'use strict'
// Weed catch-up: the tier-1 board (12 x 12, 20 grass, 2 initial Creepvine, 8 plants in the 2 x 4 block
// as obstacles). No scything until T; from T the scythe is used at its full rate (cap 3, 1 per 6 s, no
// walking, unlimited clicks). Caught up = no weed left within `win` seconds of T. Targeting: 'soonest'
// (the weed whose spread comes first: needs its timer, which the page does not show) or 'random'.
const { Session, pct } = require('./core')
const { tier1Plan, TIERS } = require('./plans')
const N = Number(process.argv[2] || 300)
function trial(seed, T, target, defence, extra) {
  const s = new Session(Object.assign({ seed, forceDefence: false }, extra || {}))
  const plan = tier1Plan(s)
  for (const c of plan.cells) { c.t.top = null; c.t.tilled = true; s.plant(c.t, c.sp) }
  let atT = null, cleared = null
  const horizon = T + 600
  while (s.t < horizon) {
    if (s.t === T) { atT = s.weeds().length; if (defence) s.o.forceDefence = true }
    if (s.t >= T) {
      while (s.ch.scythe.n >= 1) {
        const ws = s.weeds()
        if (!ws.length) break
        let w
        if (target === 'random') w = s.pick(ws)
        else { ws.sort((a, b) => a.top.next - b.top.next); w = ws[0] }
        s.scythe(w)
      }
      if (cleared === null && s.weeds().length === 0) cleared = s.t - T
    }
    s.tick()
  }
  return { atT, cleared, end: s.weeds().length }
}
const f = (a) => a.length ? `p10 ${pct(a, 0.1)} / med ${pct(a, 0.5)} / p90 ${pct(a, 0.9)}` : '-'
for (const defence of [false, true]) for (const target of ['soonest', 'random']) {
  console.log(`== targeting ${target}${defence ? ', arrivals x3 from T (a defence)' : ''}`)
  for (const T of [0, 60, 90, 120, 150, 180, 210, 240, 300, 360, 480]) {
    const at = [], cl = [], ends = []; let ok = 0
    for (let i = 1; i <= N; i++) { const r = trial(i, T, target, defence); at.push(r.atT); ends.push(r.end); if (r.cleared !== null) { ok++; cl.push(r.cleared) } }
    console.log(`  neglect ${T} s: weeds at T ${f(at)}; cleared within 600 s: ${ok}/${N}, time ${f(cl)}; weeds 600 s later ${f(ends)}`)
  }
}
