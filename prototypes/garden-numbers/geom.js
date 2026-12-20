'use strict'
// Defence geometry: the share of a player's time that answering arrivals takes, from walking alone.
// Straight-line walks between tile centres; the player waits at a station (the plants' centroid), walks
// to within reach of each arrival and back. Walk 4.317 blocks/s (vanilla walking; sprint 5.612),
// block reach 4.5, entity reach 3, a click 0.25 s. A pest walks straight at its speed to the plant
// nearest its edge tile. Not modelled: pathing around rocks, several arrivals at once, the player's
// other work (harvest, brush, planting), aiming, lag. Arrivals uniform over the edge's tiles.
const V = 4.317, RB = 4.5, RE = 3, CLICK = 0.25
const SP = require('./core').SP
function analyse(label, side, plants, ratesPerMin, weedHits, pest) {
  const edge = []
  for (let y = 0; y < side; y++) for (let x = 0; x < side; x++) if (x === 0 || y === 0 || x === side - 1 || y === side - 1) edge.push({ x, y })
  const st = { x: plants.reduce((a, p) => a + p.x, 0) / plants.length, y: plants.reduce((a, p) => a + p.y, 0) / plants.length }
  const d = (a, b) => Math.hypot(a.x - b.x, a.y - b.y)
  let wc = 0, pc = 0, minWin = Infinity, worst = null
  const arr = []
  for (const e of edge) {
    wc += 2 * Math.max(0, d(st, e) - RB) / V + CLICK * weedHits
    let tgt = plants[0]
    for (const p of plants) if (d(e, p) < d(e, tgt)) tgt = p
    pc += 2 * Math.max(0, d(st, tgt) - RE) / V + CLICK * pest.health
    const walk = d(e, tgt) / pest.speed
    arr.push(walk)
    for (const poll of [false, true]) {
      const hard = SP[tgt.sp].hard * (poll ? 0.5 : 1)
      const win = walk + 8 * hard / pest.strength
      if (win < minWin) { minWin = win; worst = `${tgt.sp}${poll ? ' (pollinating)' : ''} from edge (${e.x},${e.y}): walk ${walk.toFixed(1)} s + eat ${(8 * hard / pest.strength).toFixed(0)} s` }
    }
  }
  wc /= edge.length; pc /= edge.length
  arr.sort((a, b) => a - b)
  const share = (ratesPerMin.weeds * wc + ratesPerMin.pests * pc) / 60
  console.log(`== ${label}: edge ${edge.length} tiles; mean cost per weed ${wc.toFixed(2)} s, per pest ${pc.toFixed(2)} s`)
  console.log(`  pest walk edge->plant: min ${arr[0].toFixed(1)} s, median ${arr[Math.floor(arr.length / 2)].toFixed(1)} s, max ${arr[arr.length - 1].toFixed(1)} s`)
  console.log(`  arrivals ${ratesPerMin.weeds}/min weeds + ${ratesPerMin.pests}/min pests: walking and clicks take ${(100 * share).toFixed(0)}% of the time`)
  console.log(`  tightest window: ${minWin.toFixed(1)} s (${worst})`)
}
module.exports = { analyse }
if (require.main === module) {
  const nib = { speed: 1.5, health: 2, strength: 1 }
  // Tier 2's plan on a 14 x 14 board (12 x 12 interior): the cluster the chain sim uses.
  const t2 = [['glimmerbean', 4, 5], ['brindlewort', 5, 5], ['hushmoss', 7, 5], ['emberpod', 8, 5], ['sunthistle', 4, 6], ['ashblossom', 5, 6],
    ['glimmerbean', 4, 8], ['brindlewort', 6, 8], ['hushmoss', 8, 8], ['emberpod', 10, 8], ['wyrdrose', 7, 7]].map(([sp, x, y]) => ({ sp, x, y }))
  analyse('tier 2 cluster, a defence (weeds and Nibblers x3: 6/min each)', 14, t2, { weeds: 6, pests: 6 }, 1, nib)
  analyse('tier 2 cluster, outside a defence (2/min each)', 14, t2, { weeds: 2, pests: 2 }, 1, nib)
  // The same eleven plants spread over the interior instead.
  const spread = [[1, 1], [6, 1], [12, 1], [1, 6], [12, 6], [1, 12], [6, 12], [12, 12], [4, 4], [9, 9], [6, 6]]
  const t2s = t2.map((p, i) => ({ sp: p.sp, x: spread[i][0], y: spread[i][1] }))
  analyse('tier 2 spread over the interior, a defence', 14, t2s, { weeds: 6, pests: 6 }, 1, nib)
  // Tier 3 on the largest board (24 x 24 interior), cluster in the middle; weeds every 25 s/3, half
  // Thornrush (2 cuts: 1.5 on average); pests every 20 s/3 (Nibbler numbers for all).
  const t3 = t2.map(p => ({ sp: p.sp, x: p.x + 8, y: p.y + 8 }))
  analyse('tier 3, 24 x 24 interior, a defence (7.2 weeds + 9 pests a minute)', 26, t3, { weeds: 7.2, pests: 9 }, 1.5, nib)
  analyse('tier 3, 14 x 14 interior, a defence', 16, t2.map(p => ({ sp: p.sp, x: p.x + 1, y: p.y + 1 })), { weeds: 7.2, pests: 9 }, 1.5, nib)
}
