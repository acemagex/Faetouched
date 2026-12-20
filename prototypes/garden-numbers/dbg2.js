'use strict'
// dbg2.js <spec> <seed> [sessionJSON] [playerJSON] [step]: board state every `step` seconds
const { Session, SP } = require('./core2')
const { Player } = require('./player2')
const { SPECS, makePlan } = require('./plans2')
const key = process.argv[2] || '11', seed = Number(process.argv[3] || 1)
const so = process.argv[4] ? JSON.parse(process.argv[4]) : {}, po = process.argv[5] ? JSON.parse(process.argv[5]) : {}
const step = Number(process.argv[6] || 30)
const spec = SPECS[key]
const s = new Session(Object.assign({ tier: spec.tier, species: spec.species, seed }, so))
const plan = makePlan(s, spec)
const p = new Player(s, plan, po)
let lastCuts = 0, lastW = 0, lastBusy = 0
while (s.t < s.timer && s.win === null) {
  if (s.t >= p.o.start && (s.t - p.o.start) % p.o.every === 0) p.decide(); else p.drift()
  s.tick()
  if (s.t % step === 0) {
    let ew = 0, iw = 0, touch = 0, need = 0, dry = 0
    for (const w of s.weedsL) { if (w.edge) ew++; else iw++ }
    for (const q of s.plantsL) { const dr = s.drain(q); need += 60 * dr / SP[q.top.sp].water; if (dr > (q.top.poll ? 2 : 1)) touch++; if (q.top.dry) dry++ }
    console.log(`t=${s.t} weeds edge ${ew}/${s.edgeTiles.length} inner ${iw}; plants ${s.plantsL.length} touched ${touch} dry ${dry}; water need ${need.toFixed(1)}/min (can ${4 * s.ch.can.cap}/min); cuts ${s.st.cuts - lastCuts} waterings ${s.st.waterings - lastW} busy ${p.busy - lastBusy}/${step}; pests ${s.pests.length}; mana ${Math.round(s.mana)}; def ${s.defenceOn()}`)
    lastCuts = s.st.cuts; lastW = s.st.waterings; lastBusy = p.busy
  }
}
console.log('win', s.win, JSON.stringify(s.st))
