'use strict'
// Tiers 2 and 3 along the page's paths (pests not modelled: assumed all killed before they eat).
// Prints win time, each defence's length and the mana left, per policy, over N boards.
const { run } = require('./plans')
const { pct } = require('./core')
const N = Number(process.argv[2] || 100)
const ONLY = process.argv[3]
const f = (a) => a.length ? `p10 ${pct(a, 0.1)} / med ${pct(a, 0.5)} / p90 ${pct(a, 0.9)}` : '-'
const CH = { 2: ['sunthistle', 'ashblossom', 'wyrdrose'], 3: ['sunthistle', 'wyrdrose', 'faerune'] }
function batch(tier, label, sOpts, pOpts, every, start) {
  const wins = [], mana = [], wmax = [], defs = {}, spares = []; let lost = 0
  for (let i = 1; i <= N; i++) {
    const r = run(tier, Object.assign({ seed: i }, sOpts), pOpts, every, start)
    if (r.s.win === null) lost++; else wins.push(r.s.win)
    mana.push(Math.round(r.s.mana)); wmax.push(r.s.st.weedMax); spares.push(r.s.st.spares)
    for (const c of CH[tier]) { const a = r.s.ev['plant_' + c], b = r.s.ev['grown_' + c]; if (a !== undefined && b !== undefined) (defs[c] = defs[c] || []).push(b - a) }
  }
  console.log(`== tier ${tier}, ${label}: won ${N - lost}/${N}; win s ${f(wins)}`)
  console.log('  defences: ' + CH[tier].map(c => `${c} ${defs[c] ? pct(defs[c], 0.5) : '-'} s`).join(', ') + `; mana left ${f(mana)}; spares ${f(spares)}; weed max ${f(wmax)}`)
}
for (const tier of [2, 3]) {
  if (ONLY && Number(ONLY) !== tier) continue
  batch(tier, 'water when due, prompt scythe', {}, { water: 'min' })
  batch(tier, 'balanced boosts + spares, prompt scythe', {}, { water: 'balanced', spares: true })
  batch(tier, 'focus + spares, prompt scythe', {}, { water: 'focus', spares: true })
  batch(tier, 'water when due, prompt scythe, acts one second in 6', {}, { water: 'min' }, 6)
  batch(tier, 'water when due, prompt scythe, acts one second in 6, starts at 180 s', {}, { water: 'min' }, 6, 180)
  batch(tier, 'water when due, NEVER scythe', {}, { water: 'min', scythe: 'none' })
  batch(tier, 'water when due, NEVER scythe, pollination runs on while dry', { pollRunsDry: true }, { water: 'min', scythe: 'none' })
  batch(tier, 'balanced + spares, NEVER scythe', {}, { water: 'balanced', spares: true, scythe: 'none' })
}
if (!ONLY || ONLY === '3') {
  batch(3, 'interior 24 x 24, water when due, prompt scythe', { side: 26 }, { water: 'min' })
  batch(3, 'interior 24 x 24, water when due, NEVER scythe', { side: 26 }, { water: 'min', scythe: 'none' })
}
