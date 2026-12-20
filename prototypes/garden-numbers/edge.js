'use strict'
// edge.js <tiers> <N> [side] [defence]: weed dynamics with no plants and no player. Each second a perfect
// scythe removes every interior weed, counting the cuts it took (health), so what is left is the edge's
// own fill and the load it and the arrivals put on the interior. defence=1 multiplies arrivals by 3 throughout.
const { Session, pct, TIERS } = require('./core2')
const tiers = (process.argv[2] || '5,8,10').split(',').map(Number)
const N = Number(process.argv[3] || 50), side = Number(process.argv[4] || 12), defence = process.argv[5] === '1'
const SPEC = { 5: ['glimmerbean', 'brindlewort', 'saltreed', 'hushmoss'], 8: ['glimmerbean', 'brindlewort', 'owlclover', 'hushmoss'],
  9: ['glimmerbean', 'brindlewort', 'hushmoss', 'ashblossom'], 10: ['glimmerbean', 'brindlewort', 'wyrdrose', 'ashblossom'], 11: ['glimmerbean', 'brindlewort', 'ashblossom', 'starglass'] }
const marks = [120, 240, 360, 480, 600, 900]
for (const tier of tiers) for (const rule of ['author', 'a', 'b', 'c']) {
  const half = [], full = [], cutsAt = {}, edgeAt = {}
  for (const m of marks) { cutsAt[m] = []; edgeAt[m] = [] }
  for (let i = 1; i <= N; i++) {
    const s = new Session({ tier, side, seed: i, species: SPEC[tier], edgeRule: rule, pestsOn: false })
    if (defence) s.defenceOn = () => true
    for (const t of s.tiles) if (!t.edge && t.top && t.top.kind === 'weed') s.clearTop(t)
    let cuts = 0, last = 0
    while (s.t < 900) {
      s.tick()
      for (const t of [...s.weedsL]) if (!t.edge) { cuts += t.top.health; s.clearTop(t) }
      if (marks.includes(s.t)) {
        cutsAt[s.t].push(Math.round(10 * (cuts - last) / ((s.t - (marks[marks.indexOf(s.t) - 1] || 0)) / 60)) / 10)
        last = cuts
        let e = 0; for (const t of s.weedsL) if (t.edge) e++
        edgeAt[s.t].push(e)
      }
    }
    half.push(s.st.edgeHalf === null ? 9999 : s.st.edgeHalf); full.push(s.st.edgeFull === null ? 9999 : s.st.edgeFull)
  }
  console.log(`tier ${tier} rule ${rule}${defence ? ' (defence x3 throughout)' : ''}, side ${side}: edge 50% at med ${pct(half, 0.5)} s, 90% at med ${pct(full, 0.5)} s`)
  console.log('   edge weeds (of ' + (4 * side - 4) + ') ' + marks.map(m => `${m}s:${pct(edgeAt[m], 0.5)}`).join(' ') + ' | interior cuts/min needed ' + marks.map(m => `${m}s:${pct(cutsAt[m], 0.5)}`).join(' '))
}
