'use strict'
// Tier 1 experiments: N seeded boards per case, Dewcap/Glimmerbean/Thimbleroot/Hushmoss, 10 x 10
// interior, 15-minute timer (900 s, the player always present so world time = simulation time).
const { run } = require('./plans')
const { pct } = require('./core')
const N = Number(process.argv[2] || 300)
const f = (a) => a.length ? `p10 ${pct(a, 0.1)} / med ${pct(a, 0.5)} / p90 ${pct(a, 0.9)}` : '-'
function batch(label, sOpts, pOpts, every, start) {
  const wins = [], setup = [], brush = [], seed = [], def = [], tills = [], weedMax = [], manaEnd = [], cuts = []
  let lost = 0
  for (let i = 1; i <= N; i++) {
    const r = run(1, Object.assign({ seed: i }, sOpts), pOpts, every, start)
    const e = r.s.ev
    if (r.s.win === null) { lost++; manaEnd.push(Math.round(r.s.mana)) } else wins.push(r.s.win)
    if (e.setupDone !== undefined) setup.push(e.setupDone)
    if (e.brush_moonbell !== undefined) brush.push(e.brush_moonbell)
    if (e.seed_moonbell !== undefined) seed.push(e.seed_moonbell)
    if (e.plant_moonbell !== undefined && e.grown_moonbell !== undefined) def.push(e.grown_moonbell - e.plant_moonbell)
    tills.push(r.s.st.tills); weedMax.push(r.s.st.weedMax); cuts.push(e.cellCuts || 0)
  }
  console.log(`== ${label}: won ${N - lost}/${N}`)
  console.log(`  win s ${f(wins)} | setup ${f(setup)} | brush ${f(brush)} | seed ${f(seed)} | defence ${f(def)}`)
  console.log(`  tills ${f(tills)} | weed max ${f(weedMax)} | weeds cut off the Moonbell's cell ${f(cuts)}` + (manaEnd.length ? ` | mana at loss ${f(manaEnd)}` : ''))
}
batch('page model: water only when due, prompt scythe', {}, { water: 'min' })
batch('balanced boosts, prompt scythe', {}, { water: 'balanced' })
batch('focus the can on the Moonbell, prompt scythe', {}, { water: 'focus' })
batch('focus + spare charges, prompt scythe', {}, { water: 'focus', spares: true })
batch('slow: acts one second in 6, balanced', {}, { water: 'balanced' }, 6)
batch('slow and late: one second in 6, starts at 180 s, balanced', {}, { water: 'balanced' }, 6, 180)
batch('NEVER scythe weeds, water when due', {}, { water: 'min', scythe: 'none' })
batch('NEVER scythe weeds, balanced', {}, { water: 'balanced', scythe: 'none' })
batch('NEVER scythe, slow and late (one second in 6 from 180 s)', {}, { water: 'balanced', scythe: 'none' }, 6, 180)
batch('never water', {}, { water: 'none' })
batch('never scythe, G9(b): a plant dry 30 s dies', { dryDeath: 30 }, { water: 'balanced', scythe: 'none' })
for (const T of [120, 240]) batch(`neglect weeds until ${T} s, then prompt; balanced`, {}, { water: 'balanced', neglectUntil: T })
