'use strict'
// stuck.js <key> <N> [sessionJSON] [playerJSON]: list seeds not won within 3x the timer, with their last events
const { TIERS } = require('./core2')
const { run } = require('./plans2')
const key = process.argv[2] || '11', N = Number(process.argv[3] || 100)
const so = process.argv[4] ? JSON.parse(process.argv[4]) : {}, po = process.argv[5] ? JSON.parse(process.argv[5]) : {}
const tierNo = Number(String(key).replace(/[^0-9]/g, ''))
for (let i = 1; i <= N; i++) {
  const r = run(key, Object.assign({ seed: i, trace: true }, so, { timer: 3 * TIERS[tierNo].timer }), po)
  if (r.s.win !== null && r.s.win <= TIERS[tierNo].timer) continue
  const ev = r.s.log.filter(l => !/ dry |harvest/.test(l))
  console.log('seed', i, 'win', r.s.win, 'hand', JSON.stringify(r.s.hand), 'mana', Math.round(r.s.mana), 'plants', r.s.plantsL.map(p => p.top.sp + '@' + p.x + ',' + p.y + (p.top.defended ? 'D' : '')).join(' '))
  console.log('   ' + ev.slice(-12).join(' | '))
}
