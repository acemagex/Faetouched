'use strict'
// tiers2.js <keys> <N> <profile> [sessionJSON] [playerJSON]: N boards per tier key, the timer tripled so the
// finishing time is seen whole; reports the share won within the tier's real timer.
const { pct, TIERS } = require('./core2')
const { run, f } = require('./plans2')
const PROFILES = {
  prompt: {},
  promptR: { raises: ['scythe', 'scythe', 'can', 'scythe', 'can', 'scythe', 'scythe', 'can', 'can'] },
  slow: { every: 4, start: 30, water: 'min', acts: 4 },
  noWater: { water: 'none' },
  noScythe: { scythe: 'none' },
  noPests: { pests: false },
}
const keys = (process.argv[2] || '1').split(',')
const N = Number(process.argv[3] || 50)
const prof = process.argv[4] || 'prompt'
const so = process.argv[5] ? JSON.parse(process.argv[5]) : {}, po = process.argv[6] ? JSON.parse(process.argv[6]) : {}
for (const key of keys) {
  const tierNo = Number(String(key).replace(/[^0-9]/g, ''))
  const timer = so.timer || TIERS[tierNo].timer
  const wins = [], busy = [], wilt = [], eaten = [], dl = [], iw = [], ef = [], spares = [], raises = [], brushes = [], hm = [], sb = [], firstBrush = []
  let inTime = 0, lostAll = 0
  const t0 = Date.now()
  for (let i = 1; i <= N; i++) {
    const r = run(key, Object.assign({ seed: i }, so, { timer: 3 * timer }), Object.assign({}, PROFILES[prof], po))
    const s = r.s
    if (s.win !== null) { wins.push(s.win); if (s.win <= timer) inTime++; busy.push(Math.round(100 * r.p.busy / s.win)) } else lostAll++
    wilt.push(s.st.deaths.wilt); eaten.push(s.st.deaths.eaten); dl.push(s.st.defenceLost); iw.push(s.st.innerWeedMax)
    ef.push(s.st.edgeFull === null ? 9999 : s.st.edgeFull); spares.push(s.st.spares.can + s.st.spares.scythe + s.st.spares.mattock); raises.push(s.st.raises); brushes.push(s.st.brushes)
    hm.push(Math.round(s.st.harvestMana)); sb.push(s.st.spareBoosts || 0)
    const fb = Object.keys(s.ev).filter(k => k.startsWith('brush_')).map(k => s.ev[k]); if (fb.length) firstBrush.push(Math.min(...fb))
  }
  const med = pct(wins, 0.5)
  console.log(`== tier ${key} (${prof}${process.argv[5] ? ' ' + process.argv[5] : ''}${process.argv[6] ? ' ' + process.argv[6] : ''}), timer ${timer} s: won in time ${inTime}/${N}; never won in 3x ${lostAll}; finish ${f(wins)} s; median share ${med === null ? '-' : Math.round(100 * med / timer) + '%'}`)
  console.log(`   harvest mana ${f(hm)} | first brush ${f(firstBrush)} | spare boosts ${f(sb)}`)
  console.log(`   busy% ${f(busy)} | wilts ${f(wilt)} | eaten ${f(eaten)} | defences lost ${f(dl)} | brushes ${f(brushes)} | inner weeds max ${f(iw)} | edge 90% at ${f(ef)} | spares ${f(spares)} | raises ${f(raises)} | ${((Date.now() - t0) / 1000).toFixed(1)} s`)
}
