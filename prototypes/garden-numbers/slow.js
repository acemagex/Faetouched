'use strict'
// Slow and neglectful tier-1 players, and the long-run water demand under weeds.
// every k: the player acts only one second in k (2 acts then); start d: no act before second d.
const { Session, pct, SP } = require('./core')
const { Player } = require('./player')
const { tier1Plan } = require('./plans')
const N = Number(process.argv[2] || 300)
function run1(sOpts, pOpts, every, start) {
  const s = new Session(Object.assign({}, sOpts))
  const plan = tier1Plan(s)
  const p = new Player(s, plan, pOpts)
  const mins = []
  while (s.t < s.o.timer && s.win === null) {
    if (s.t >= start && s.t % every === 0) p.step()
    s.tick()
    if (s.t % 60 === 0) {
      let need = 0, dry = 0
      const ps = s.plants()
      for (const q of ps) { need += 60 * s.drain(q) / SP[q.top.sp].water; if (q.top.dry) dry++ }
      mins.push({ t: s.t, weeds: s.weeds().length, need, dry, plants: ps.length, mana: s.mana })
    }
  }
  return { s, mins }
}
const f = (a) => a.length ? `p10 ${pct(a, 0.1)} / med ${pct(a, 0.5)} / p90 ${pct(a, 0.9)}` : '-'
function batch(label, sOpts, pOpts, every, start) {
  const wins = []; let lost = 0; const wmax = []
  for (let i = 1; i <= N; i++) {
    const r = run1(Object.assign({ seed: i }, sOpts), pOpts, every, start)
    if (r.s.win === null) lost++; else wins.push(r.s.win)
    wmax.push(r.s.st.weedMax)
  }
  console.log(`== ${label}: won ${N - lost}/${N}; win s ${f(wins)}; weed max ${f(wmax)}`)
}
for (const sc of ['prompt', 'none']) for (const [every, start] of [[1, 0], [3, 0], [6, 0], [10, 0], [3, 120], [6, 180]]) {
  batch(`scythe ${sc}, acts every ${every} s, starts at ${start} s, balanced`, {}, { water: 'balanced', scythe: sc }, every, start)
}
// Long run: the brush priced out of reach, so the session runs 15 minutes; never scythe; per minute.
const rows = {}
for (let i = 1; i <= 100; i++) {
  const r = run1({ seed: i, brush: 1e9 }, { water: 'balanced', scythe: 'none' }, 1, 0)
  for (const m of r.mins) (rows[m.t] = rows[m.t] || []).push(m)
}
console.log('== long run, never scythe, brush out of reach (100 boards), medians per minute:')
for (const t of Object.keys(rows)) {
  const a = rows[t]
  console.log(`  t=${t}: weeds ${pct(a.map(m => m.weeds), 0.5)}, water need/min ${pct(a.map(m => Math.round(m.need * 10) / 10), 0.5)} (can gives 10), dry plants ${pct(a.map(m => m.dry), 0.5)} of ${pct(a.map(m => m.plants), 0.5)}, mana ${pct(a.map(m => Math.round(m.mana)), 0.5)}`)
}
