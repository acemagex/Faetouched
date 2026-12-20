'use strict'
// The recommended fix tested: a watering boosts growth only when the plant's timer is at or below half.
// Same players as tier1.js and chain.js (who still spend charges and spares on watering: pessimistic
// for the player, so the defence lengths are lower bounds on what the rule allows).
const { run } = require('./plans')
const { pct } = require('./core')
const N = Number(process.argv[2] || 100)
const f = (a) => a.length ? `p10 ${pct(a, 0.1)} / med ${pct(a, 0.5)} / p90 ${pct(a, 0.9)}` : '-'
const CH = { 1: ['moonbell'], 2: ['sunthistle', 'ashblossom', 'wyrdrose'], 3: ['sunthistle', 'wyrdrose', 'faerune'] }
function batch(tier, label, sOpts, pOpts) {
  const wins = [], defs = {}; let lost = 0
  for (let i = 1; i <= N; i++) {
    const r = run(tier, Object.assign({ seed: i }, sOpts), pOpts)
    if (r.s.win === null) lost++; else wins.push(r.s.win)
    for (const c of CH[tier]) { const a = r.s.ev['plant_' + c], b = r.s.ev['grown_' + c]; if (a !== undefined && b !== undefined) (defs[c] = defs[c] || []).push(b - a) }
  }
  console.log(`== tier ${tier}, ${label}: won ${N - lost}/${N}; win s ${f(wins)}; defences ` + CH[tier].map(c => `${c} ${defs[c] ? pct(defs[c], 0.5) : '-'} s`).join(', '))
}
for (const tier of [1, 2, 3]) for (const bb of [1, 0.5]) {
  batch(tier, `boostBelow ${bb}, water when due`, { boostBelow: bb }, { water: 'min' })
  batch(tier, `boostBelow ${bb}, focus + spares`, { boostBelow: bb }, { water: 'focus', spares: true })
  batch(tier, `boostBelow ${bb}, balanced + spares`, { boostBelow: bb }, { water: 'balanced', spares: true })
}
