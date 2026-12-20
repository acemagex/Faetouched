'use strict'
const { ripeAt } = require('./core')
// A prompt player. Each second, with `acts` acts (a click; planting costs two, for the picker):
// brushes planned pairs, plants crossbreed seeds on their planned cells, harvests groups, prepares
// and plants the starting cells, waters, scythes weeds. Walking is not modelled.
// water: 'none' never waters; 'min' waters only a plant about to dry (or a dry one), as the page's
// steady-state table assumes (each such watering still boosts, by the page's rule); 'balanced' also
// spends charges beyond those soon needed on growth (defended plant first, then the plant furthest
// from ripe); 'focus' as balanced, but in a defence only the defended and pollinating plants are watered.
// spares: buy spare can charges (4 mana) for a defended plant, keeping 30 mana per brush still to come.
// scythe: 'prompt' (weeds touching a plant first, then the one that spreads soonest), 'random', 'none'.
// neglectUntil: no weed is scythed before this second.
class Player {
  constructor(s, plan, opts) {
    this.s = s; this.plan = plan
    this.o = Object.assign({ water: 'balanced', spares: false, scythe: 'prompt', neglectUntil: 0, acts: 2 }, opts)
    this.done = new Set()
    this.ripeSince = new Map()
  }
  kept(p) { return this.plan.brushes.some((B, i) => !this.done.has(i) && (B.a === p || B.b === p)) }
  manaReserve() { return this.s.o.brush * this.plan.brushes.filter((B, i) => !this.done.has(i)).length }
  prio(p) { const pl = p.top; return pl.defended ? 3 : pl.poll ? 2 : 1 }
  ttd(p) { return p.top.dry ? 0 : p.top.timer / this.s.drain(p) }
  step() {
    const s = this.s
    this.b = this.o.acts
    this.plan.brushes.forEach((B, i) => {
      if (this.done.has(i) || this.b < 1) return
      if (s.brushOk(B.a, B.b) && s.brush(B.a, B.b)) { this.done.add(i); this.b-- }
    })
    for (const sp in this.plan.cross) {
      if (this.b < 1 || !(s.hand[sp] > 0)) continue
      const t = this.plan.cross[sp]
      if (t.top && t.top.kind === 'plant') continue
      if (t.top && (t.top.kind === 'weed' || t.top.kind === 'grass')) { if (s.scythe(t)) { this.b--; s.ev.cellCuts = (s.ev.cellCuts || 0) + 1 } continue }
      if (t.top || !t.tilled) { if (s.till(t)) this.b--; continue }
      if (s.plant(t, sp)) this.b -= 2
    }
    this.harvestStep()
    this.setupStep()
    if (this.o.water !== 'none') this.waterStep()
    this.scytheStep()
  }
  component(p) {
    const s = this.s, sp = p.top.sp, seen = new Set([p]), q = [p]
    while (q.length) {
      const t = q.pop()
      for (const n of s.nbrs(t)) if (!seen.has(n) && n.top && n.top.kind === 'plant' && n.top.sp === sp) { seen.add(n); q.push(n) }
    }
    return [...seen]
  }
  harvestStep() {
    const s = this.s
    for (const p of s.plants()) {
      if (!s.harvestable(p)) { this.ripeSince.delete(p); continue }
      if (!this.ripeSince.has(p)) this.ripeSince.set(p, s.t)
      if (this.b < 1 || this.kept(p)) continue
      const comp = this.component(p).filter(t => !this.kept(t))
      const all = comp.every(t => s.harvestable(t))
      if (all || s.t - this.ripeSince.get(p) >= 15) { s.harvest(p); this.b-- }
    }
  }
  setupStep() {
    const s = this.s
    const open = this.plan.cells.filter(c => !c.planted)
    for (const c of open) if (c.t.top && c.t.top.kind === 'plant') c.planted = true
    for (const c of open) {
      if (this.b < 2 || c.planted) continue
      if (c.t.tilled && c.t.top === null && s.plant(c.t, c.sp)) { c.planted = true; this.b -= 2 }
    }
    for (const c of open) {
      if (this.b < 1 || c.planted) continue
      const t = c.t
      if (t.top && (t.top.kind === 'grass' || t.top.kind === 'weed')) { if (s.scythe(t)) this.b--; continue }
      if (t.top && t.top.kind === 'rock') { if (s.till(t)) this.b--; continue }
      if (!t.tilled && s.till(t)) this.b--
    }
    if (s.ev.setupDone === undefined && this.plan.cells.every(c => c.planted)) s.ev.setupDone = s.t
  }
  buySpare() {
    const s = this.s
    if (!this.o.spares || s.ch.can.n > 0) return false
    if (s.mana - s.o.spare < this.manaReserve()) return false
    return s.spare('can')
  }
  waterStep() {
    const s = this.s
    const ps = s.plants()
    const inDefence = ps.some(p => p.top.defended)
    const higherSoon = (q, except) => ps.filter(p => p !== except && !p.top.dry && this.prio(p) > q && this.ttd(p) <= 6).length
    const cand = ps.filter(p => p.top.dry || p.top.timer <= s.drain(p))
    cand.sort((a, b) => (this.prio(b) - this.prio(a)) || ((a.top.dry ? 1 : 0) - (b.top.dry ? 1 : 0)))
    for (const p of cand) {
      if (this.b < 1) break
      const q = this.prio(p)
      if (this.o.water === 'focus' && inDefence && q < 2) continue
      if (s.ch.can.n < 1 && !(q >= 3 && this.buySpare())) continue
      if (s.ch.can.n <= higherSoon(q, p)) continue
      if (s.water(p)) this.b--
    }
    if (this.o.water === 'min' || this.o.water === 'none') return
    let guard = 0
    while (this.b >= 1 && guard++ < 30) {
      const targets = ps.filter(p => p.top && !p.top.dry && !p.top.poll && p.top.prog < ripeAt(p.top.sp))
      if (!targets.length) break
      targets.sort((a, b) => (this.prio(b) - this.prio(a)) || ((ripeAt(b.top.sp) - b.top.prog) - (ripeAt(a.top.sp) - a.top.prog)))
      const t = targets[0]
      const q = this.prio(t)
      const focus = this.o.water === 'focus' && q >= 3
      const soon = ps.filter(p => p !== t && p.top && !p.top.dry && (!focus || this.prio(p) >= 2) && this.ttd(p) <= 8).length
      if (s.ch.can.n < 1 && !(q >= 3 && this.buySpare())) break
      if (s.ch.can.n <= soon) break
      if (s.water(t)) this.b--; else break
    }
  }
  scytheStep() {
    const s = this.s
    if (this.o.scythe === 'none' || s.t < this.o.neglectUntil) return
    let guard = 0
    while (this.b >= 1 && s.ch.scythe.n >= 1 && guard++ < 10) {
      const ws = s.weeds()
      if (!ws.length) break
      let w
      if (this.o.scythe === 'random') w = s.pick(ws)
      else {
        const touch = (t) => s.nbrs(t).some(n => n.top && n.top.kind === 'plant') ? 1 : 0
        ws.sort((a, b) => (touch(b) - touch(a)) || (a.top.next - b.top.next))
        w = ws[0]
      }
      if (s.scythe(w)) this.b--; else break
    }
  }
}
module.exports = { Player }
