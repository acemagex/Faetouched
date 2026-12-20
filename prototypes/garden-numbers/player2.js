'use strict'
// player2.js - simulated players for core2.js. A player stands on the board, walks 4.317 blocks/s
// (vanilla walking), reaches tiles within 4.5 blocks and pests within 3, and on each decision second
// makes up to `acts` tile acts (planting and brushing cost 2: the picker, two clicks; a purchase 1) and
// up to `hits` fist hits. It decides every `every` seconds from `start`; between decisions it keeps walking.
// water: 'balanced' (water when due, spend charges beyond those soon needed on boosts: next brush's
// parents first, then furthest from ripe), 'min' (only when it would dry before the next decision),
// 'dry' (only plants already dry), 'none'. scythe: 'prompt' or 'none' (grass is still cut). pests: hit or not.
const { SP, MAGICAL, PESTS, PAIRS, childOf, ripeAt, price, rng } = require('./core2')
class Player {
  constructor(s, plan, o) {
    this.s = s; this.plan = plan
    this.o = Object.assign({ acts: 2, hits: 4, every: 1, start: 0, water: 'balanced', scythe: 'prompt', pests: true,
      spares: true, raises: [], speed: 4.317, miss: 0, waitGroup: 15, farWeeds: true, harvest: true }, o)
    this.o.raises = this.o.raises.slice()
    this.o.species0 = s.o.species.slice()
    this.x = plan.cx; this.y = plan.cy
    this.ripeSince = new Map()
    this.goal = null
    this.r = rng(s.o.seed * 104729 + 3)
    this.busy = 0; this.walked = 0; this.acted = 0; this.decisions = 0
    s.player = this
  }
  secured(sp) {
    const s = this.s
    if ((s.hand[sp] || []).some(l => l >= 1)) return true
    if (s.plantsL.some(p => p.top.sp === sp && p.top.level >= 1)) return true
    return s.polls.some(P => P.child === sp)
  }
  complete(sp) { return this.s.plantsL.some(p => p.top.sp === sp && p.top.level >= 1 && p.top.prog >= ripeAt(sp)) }
  kept(t) { return this.plan.brushes.some(B => (B.a === t || B.b === t) && !this.complete(B.child)) }
  nextBrush() { return this.plan.brushes.find(B => !this.secured(B.child)) || null }
  reserveMana() { let r = 0; for (const B of this.plan.brushes) if (!this.secured(B.child)) r += this.s.price(B.child); return r }
  ttd(p) { return p.top.dry ? -1 : p.top.timer / this.s.drain(p) }
  crit(p) { const pl = p.top; return pl.defended ? 4 : pl.poll ? 3 : this.kept(p) ? 2 : 1 }
  dist(t) { return Math.hypot(t.x - this.x, t.y - this.y) }
  component(p) {
    const s = this.s, sp = p.top.sp, seen = new Set([p]), q = [p]
    while (q.length) { const t = q.pop(); for (const n of s.nbrs(t)) if (!seen.has(n) && n.top && n.top.kind === 'plant' && n.top.sp === sp) { seen.add(n); q.push(n) } }
    return [...seen]
  }
  prep(J, t, sp, bred, pri) {
    const top = t.top
    if (top && top.kind === 'plant') return
    if (top && top.kind === 'weed') { if (this.o.scythe !== 'none') J.push({ pri: pri - 1, t, k: 'cut', crit: 0 }); return }
    if (top && top.kind === 'grass') { J.push({ pri: pri - 1, t, k: 'cut', crit: 0 }); return }
    if (top && top.kind === 'rock') { J.push({ pri: pri - 1, t, k: 'till' }); return }
    if (top) return
    if (!t.tilled) { J.push({ pri: pri - 1, t, k: 'till' }); return }
    if (sp) J.push({ pri, t, k: 'plant', sp, bred, cost: 2 })
  }
  crossTile(sp) {
    const s = this.s
    const t = this.plan.cross[sp]
    if (t && t.top && t.top.kind === 'plant' && t.top.sp === sp) return null
    const blocked = (x) => !x || x.edge || (x.top && (x.top.kind === 'plant' || x.top.kind === 'obstacle' || x.top.kind === 'rock' || (x.top.kind === 'weed' && this.o.scythe === 'none')))
    if (!blocked(t)) return t
    const B = this.plan.brushes.find(B => B.a === t || B.b === t)
    const partner = B ? (B.a === t ? B.b : B.a) : null
    let c = s.tiles.filter(x => !blocked(x))
    if (partner) c = c.filter(x => Math.abs(x.x - partner.x) + Math.abs(x.y - partner.y) === 1)
    if (!c.length) { s.note('no tile for ' + sp); return null }
    const cost = (x) => (x.top ? 2 : 0) + (x.tilled ? 0 : 1)
    c.sort((a, b) => (cost(a) - cost(b)) || (Math.hypot(a.x - this.plan.cx, a.y - this.plan.cy) - Math.hypot(b.x - this.plan.cx, b.y - this.plan.cy)))
    const n = c[0]
    if (B) { if (B.a === t) B.a = n; else B.b = n }
    this.plan.cross[sp] = n
    s.note('cross cell for ' + sp + ' moved to ' + n.x + ',' + n.y)
    return n
  }
  // A broken planned pair (a parent lost, no seed to replant it) is re-pointed to any adjacent living pair with
  // the same child; a parent species with no plant and no seed, or a garden with no income left, is summoned
  // (8 mana, weighted 1 / difficulty over the four brought species), and seeds without a free planned cell
  // are planted on extra tiles beside their partner or their own species.
  repair() {
    const s = this.s, o = this.o
    if (o.summons === false) return
    const living = (sp) => s.plantsL.some(p => p.top.sp === sp)
    const inHand = (sp) => (s.hand[sp] || []).some(l => l === 0)
    for (const B of this.plan.brushes) {
      if (this.secured(B.child)) continue
      const par = PAIRS.find(P => P[2] === B.child)
      const okPair = B.a.top && B.b.top && B.a.top.kind === 'plant' && B.b.top.kind === 'plant' && childOf(B.a.top.sp, B.b.top.sp) === B.child
      if (okPair) continue
      const emptyPlanned = [B.a, B.b].filter(t => !(t.top && t.top.kind === 'plant'))
      const refillable = emptyPlanned.every(t => { if (this.blockedCell(t)) return false; const c = this.plan.cells.find(c => c.t === t); return c ? inHand(c.sp) : (s.hand[Object.keys(this.plan.cross).find(k => this.plan.cross[k] === t)] || []).length > 0 })
      if (refillable) continue
      let found = false
      for (const p of s.plantsL) {
        if (found || p.top.poll || p.top.sp !== par[0]) continue
        for (const n of s.nbrs(p)) if (n.top && n.top.kind === 'plant' && !n.top.poll && n.top.sp === par[1]) { B.a = p; B.b = n; found = true; s.note('re-paired ' + B.child + ' on ' + p.x + ',' + p.y); break }
      }
      if (found) continue
      for (const sp of [par[0], par[1]]) if (o.species0.includes(sp) && !living(sp) && !inHand(sp) && s.mana >= 8) { this.summon(); return }
    }
    const income = s.plantsL.some(p => !this.kept(p) && !p.top.defended)
    const nb = this.nextBrush()
    let need = 0; for (const p of s.plantsL) need += 60 * s.drain(p) / SP[p.top.sp].water
    const room = need + 60 * 2 / 45 < 0.8 * 60 / s.o.refill * s.ch.can.cap
    if (room && !income && nb && s.mana < s.price(nb.child) && s.mana >= 8 && !Object.values(s.hand).some(h => h.some(l => l === 0))) this.summon()
  }
  blockedCell(t) { return !!(t.top && (t.top.kind === 'obstacle' || (t.top.kind === 'weed' && this.o.scythe === 'none'))) }
  summon() {
    const s = this.s, pool = this.o.species0
    let tot = 0; for (const sp of pool) tot += 1 / SP[sp].diff
    let r = this.r() * tot, pick = pool[pool.length - 1]
    for (const sp of pool) { r -= 1 / SP[sp].diff; if (r < 0) { pick = sp; break } }
    s.mana -= 8; s.st.manaSpent += 8; s.st.summons = (s.st.summons || 0) + 1
    s.hand[pick].push(0)
    s.note('summon ' + pick + ' (mana ' + Math.round(s.mana) + ')')
  }
  extraTile(sp) {
    const s = this.s
    const par = PAIRS.find(P => (P[0] === sp || P[1] === sp) && this.plan.brushes.some(B => B.child === P[2] && !this.secured(P[2])))
    const partner = par ? (par[0] === sp ? par[1] : par[0]) : null
    const cross = new Set(Object.values(this.plan.cross))
    const near = (t, want) => s.nbrs(t).some(n => n.top && n.top.kind === 'plant' && n.top.sp === want)
    const c = s.tiles.filter(t => !t.edge && !cross.has(t) && (t.top === null || (t.top.kind !== 'plant' && t.top.kind !== 'obstacle' && t.top.kind !== 'rock' && !(t.top.kind === 'weed' && this.o.scythe === 'none'))))
    if (!c.length) return null
    const d = (t) => Math.hypot(t.x - this.plan.cx, t.y - this.plan.cy) + (t.top ? 2 : 0) + (t.tilled ? 0 : 1)
    const score = (t) => d(t) - (partner && near(t, partner) ? 20 : 0) - (near(t, sp) ? 5 : 0)
    c.sort((a, b) => score(a) - score(b))
    return c[0]
  }
  jobs() {
    const s = this.s, o = this.o, J = []
    this.repair()
    const ps = s.plantsL
    const look = o.every + 1
    if (o.water !== 'none') for (const p of ps) {
      const d = this.ttd(p)
      if (d < 0 || (o.water !== 'dry' && d <= look)) J.push({ pri: 90 + this.crit(p) + (d < 0 ? 0.5 : 0), t: p, k: 'water', crit: this.crit(p) })
    }
    for (const B of this.plan.brushes) {
      if (this.secured(B.child)) continue
      // queued when both are ripe even if one is dry: the water jobs (higher priority) run first in the same look
      const ripe = (t) => t.top && t.top.kind === 'plant' && !t.top.poll && !t.top.defended && t.top.prog >= ripeAt(t.top.sp)
      if (ripe(B.a) && ripe(B.b) && s.mana >= s.price(B.child)) J.push({ pri: 89, t: B.a, k: 'brush', B, cost: 2 })
    }
    for (const sp in s.hand) if (s.hand[sp].some(l => l >= 1)) {
      const t = this.crossTile(sp)
      if (t) this.prep(J, t, sp, true, 88)
    }
    const claimed = {}
    for (const c of this.plan.cells) {
      if (c.t.top && c.t.top.kind === 'plant') continue
      if (!s.hand[c.sp] || !s.hand[c.sp].some(l => l === 0)) continue
      if (this.blockedCell(c.t)) continue
      claimed[c.sp] = (claimed[c.sp] || 0) + 1
      this.prep(J, c.t, c.sp, false, c.brush ? 80 : 75)
    }
    if (o.summons !== false) for (const sp in s.hand) {
      const spare = s.hand[sp].filter(l => l === 0).length - (claimed[sp] || 0)
      if (spare <= 0) continue
      if (!this.extra || !this.extra[sp] || (this.extra[sp].top && this.extra[sp].top.kind === 'plant')) { this.extra = this.extra || {}; this.extra[sp] = this.extraTile(sp) }
      if (this.extra[sp]) this.prep(J, this.extra[sp], sp, false, 74)
    }
    if (o.harvest) for (const p of ps) {
      if (!s.harvestable(p)) { this.ripeSince.delete(p); continue }
      if (!this.ripeSince.has(p)) this.ripeSince.set(p, s.t)
      if (this.kept(p)) continue
      if (s.group(p).some(q => this.kept(q))) continue
      const comp = this.component(p).filter(q => !this.kept(q))
      if (comp.every(q => s.harvestable(q)) || s.t - this.ripeSince.get(p) >= o.waitGroup) J.push({ pri: 70, t: p, k: 'harvest' })
    }
    if (o.scythe !== 'none') for (const w of s.weedsL) {
      if (w.edge) continue
      let touch = 0
      for (const n of s.nbrs(w)) if (n.top && n.top.kind === 'plant') touch = Math.max(touch, this.crit(n))
      if (touch) J.push({ pri: touch >= 3 ? 86 : 72, t: w, k: 'cut', crit: touch })
      else if (o.farWeeds) J.push({ pri: 40 - Math.min(9, Math.max(0, w.top.next - s.t) / 10) - Math.min(5, this.dist(w) / 4), t: w, k: 'cut', crit: 0 })
    }
    if (o.water === 'balanced') {
      const H = s.o.refill + 1, soon = (p) => { const d = this.ttd(p); return d >= 0 && d <= H }
      const R = ps.filter(soon).length
      const nb = this.nextBrush()
      const isNext = (p) => (nb && (nb.a === p || nb.b === p)) ? 1 : 0
      const tg = ps.filter(p => { const pl = p.top; return !pl.dry && !pl.poll && pl.prog < ripeAt(pl.sp) && (!MAGICAL.has(pl.sp) || s.o.boostMagical) })
      tg.sort((a, b) => (isNext(b) - isNext(a)) || ((ripeAt(b.top.sp) - b.top.prog) - (ripeAt(a.top.sp) - a.top.prog)))
      // Unripe ordinary plants due within a refill are watered early (the watering is needed anyway and
      // boosts now), soonest first, keeping only charges for unboostable plants about to dry; others get
      // the surplus beyond every plant due within a refill.
      const boostable = new Set(tg)
      const Rnb = ps.filter(p => !boostable.has(p) && this.ttd(p) >= 0 && (this.ttd(p) <= 5 || (this.crit(p) >= 2 && this.ttd(p) <= H))).length
      const early = tg.filter(soon).sort((a, b) => this.ttd(a) - this.ttd(b))
      early.forEach((p, i) => J.push({ pri: 31 - i * 0.01, t: p, k: 'boost', reserve: Rnb }))
      tg.filter(p => !soon(p)).forEach((p, i) => J.push({ pri: 30 - i * 0.01, t: p, k: 'boost', reserve: R }))
    }
    for (const sp in this.plan.cross) {
      const t = this.plan.cross[sp]
      if (t.top && t.top.kind === 'plant') continue
      if (t.tilled && t.top === null) continue
      this.prep(J, t, null, false, 50)
    }
    return J
  }
  spareBoostOk() { const s = this.s; return this.o.spareBoost && s.o.tier >= 2 && s.avail('can') === 0 && s.mana - s.o.spare >= this.reserveMana() + (this.o.spareKeep || 0) }
  canSpare(m, crit) { const s = this.s; return this.o.spares && crit >= 3 && s.o.tier >= 2 && s.avail(m) === 0 && s.mana - s.o.spare >= this.reserveMana() }
  feasible(j) {
    const s = this.s
    switch (j.k) {
      case 'water': return s.avail('can') > 0 || this.canSpare('can', j.crit)
      case 'boost': return s.avail('can') > j.reserve || this.spareBoostOk()
      case 'cut': return s.avail('scythe') > 0 || this.canSpare('scythe', j.crit)
      case 'till': return s.avail('mattock') > 0
      default: return true
    }
  }
  run(j) {
    const s = this.s
    switch (j.k) {
      case 'water': {
        let extra = 0
        if (s.avail('can') < 1) { if (!this.canSpare('can', j.crit) || !s.buySpare('can')) return 0; extra = 1 }
        return s.water(j.t) ? 1 + extra : extra
      }
      case 'boost': {
        let extra = 0
        if (s.avail('can') <= j.reserve) { if (!this.spareBoostOk() || !s.buySpare('can')) return 0; extra = 1; s.st.spareBoosts = (s.st.spareBoosts || 0) + 1 }
        return s.water(j.t) ? 1 + extra : extra
      }
      case 'brush': return s.brushOk(j.B.a, j.B.b) && s.brush(j.B.a, j.B.b) ? 2 : 0
      case 'plant': return s.plant(j.t, j.sp, j.bred) ? 2 : 0
      case 'harvest': return s.harvest(j.t) > 0 ? 1 : 0
      case 'cut': {
        if (!j.t.top || (j.t.top.kind !== 'weed' && j.t.top.kind !== 'grass')) return 0
        let extra = 0
        if (s.avail('scythe') < 1) { if (!this.canSpare('scythe', j.crit) || !s.buySpare('scythe')) return 0; extra = 1 }
        return s.scythe(j.t) ? 1 + extra : extra
      }
      case 'till': return s.till(j.t) ? 1 : 0
    }
    return 0
  }
  eta(p) {
    const P = PESTS[p.type]
    if (!p.target || !p.target.top || p.target.top.kind !== 'plant') return 99
    const pl = p.target.top, eat = 8 * SP[pl.sp].hard * (pl.poll ? 0.5 : 1) / P.str
    if (p.state === 'eat') return (1 - p.eat) * eat
    return Math.max(0, Math.hypot(p.target.x - p.x, p.target.y - p.y) - 1) / P.speed + eat
  }
  walk() {
    const g = this.goal
    if (!g) return 0
    let gx, gy
    if (g.pest) { if (!this.s.pests.includes(g.pest)) { this.goal = null; return 0 } gx = g.pest.x; gy = g.pest.y } else { gx = g.x; gy = g.y }
    const d = Math.hypot(gx - this.x, gy - this.y)
    if (d <= g.stop) return 0
    const step = Math.min(this.o.speed, d - g.stop)
    this.x += (gx - this.x) / d * step; this.y += (gy - this.y) / d * step
    this.walked += step
    return step
  }
  drift() { if (this.walk() > 0.5) this.busy++ }
  decide() {
    const s = this.s, o = this.o
    this.decisions++
    let budget = o.acts, did = 0, hits = 0
    while (o.raises.length && budget >= 1) {
      const m = o.raises[0]
      if (s.ch[m].cap >= s.o.maxCap) { o.raises.shift(); continue }
      if (s.mana - s.raisePrice(m) < this.reserveMana()) break
      if (s.raise(m)) { o.raises.shift(); budget--; did++ } else break
    }
    let J = this.jobs()
    if (o.miss) J = J.filter(() => this.r() >= o.miss)
    J.sort((a, b) => b.pri - a.pri)
    const pests = o.pests ? s.pests.filter(p => s.hittable(p)) : []
    if (pests.length) {
      pests.sort((a, b) => this.eta(a) - this.eta(b))
      this.goal = { pest: pests[0], stop: 2.5 }
    } else {
      const j = J.find(j => this.feasible(j))
      this.goal = j ? { x: j.t.x, y: j.t.y, stop: 4.0 } : { x: this.plan.cx, y: this.plan.cy, stop: 1.5 }
    }
    const moved = this.walk()
    if (o.pests) {
      const near = s.pests.filter(p => s.hittable(p) && Math.hypot(p.x - this.x, p.y - this.y) <= 3)
      near.sort((a, b) => this.eta(a) - this.eta(b))
      for (const p of near) while (hits < o.hits && s.pests.includes(p) && s.hit(p)) hits++
    }
    for (const j of J) {
      if (budget < (j.cost || 1)) continue
      if (this.dist(j.t) > 4.5) continue
      const u = this.run(j)
      budget -= u; did += u
    }
    if (did || hits || moved > 0.5) this.busy++
    this.acted += did
  }
}
module.exports = { Player }
