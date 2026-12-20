'use strict'
// sloppy2.js: tier-1 sloppy profiles; share won within 480 s (the page) and 540 s (9 min), wilt 30 and 45
const { run } = require('./plans2')
const N = Number(process.argv[2] || 200)
for (const [water, k, p] of [['dry', 15, 0.25], ['dry', 20, 0], ['dry', 20, 0.25], ['dry', 10, 0.5], ['min', 15, 0.25], ['min', 20, 0.25], ['min', 30, 0], ['min', 10, 0.5]]) {
  const out = []
  for (const wilt of [30, 45]) {
    let a = 0, b = 0
    for (let i = 1; i <= N; i++) {
      const r = run('1', { seed: i, wilt, timer: 1440 }, { every: k, start: 30, water, miss: p, acts: 6 })
      if (r.s.win !== null && r.s.win <= 480) a++
      if (r.s.win !== null && r.s.win <= 540) b++
    }
    out.push(`wilt ${wilt}: ${Math.round(100 * a / N)}% in 8 min, ${Math.round(100 * b / N)}% in 9 min`)
  }
  console.log(`water ${water}, look every ${k} s, miss ${p}: ` + out.join('; '))
}
