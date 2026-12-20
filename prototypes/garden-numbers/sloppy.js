'use strict'
// sloppy.js <key> <N>: a trying but sloppy player who looks at the board every k seconds (from 30 s), waters
// only what it sees dry (or, 'min', what will dry before its next look), misses each needed act with
// probability p on each look, and never boosts on purpose; against wilt 30, 45 and 60 s.
const { pct, TIERS } = require('./core2')
const { run, f } = require('./plans2')
const key = process.argv[2] || '1', N = Number(process.argv[3] || 200)
const tierNo = Number(String(key).replace(/[^0-9]/g, ''))
const timer = TIERS[tierNo].timer
for (const water of ['dry', 'min']) for (const wilt of [30, 45, 60]) for (const [k, p] of [[5, 0], [10, 0], [15, 0], [20, 0], [25, 0], [30, 0], [10, 0.25], [15, 0.25], [20, 0.25], [10, 0.5]]) {
  const wins = []; let inTime = 0; const wl = [], pf = [], dl = []
  for (let i = 1; i <= N; i++) {
    const r = run(key, { seed: i, wilt, timer: 3 * timer }, { every: k, start: 30, water, miss: p, acts: 6 })
    if (r.s.win !== null) { wins.push(r.s.win); if (r.s.win <= timer) inTime++ }
    wl.push(r.s.st.deaths.wilt); pf.push(r.s.st.pollFailed); dl.push(r.s.st.defenceLost)
  }
  console.log(`tier ${key} water ${water} wilt ${wilt} look every ${k} s miss ${p}: won in ${timer} s ${Math.round(100 * inTime / N)}%; finish ${f(wins)}; wilts med ${pct(wl, 0.5)} p90 ${pct(wl, 0.9)}; pollinations lost p90 ${pct(pf, 0.9)}; defences lost p90 ${pct(dl, 0.9)}`)
}
