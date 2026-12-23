'use strict'
// core2.js - Furrow numbers check 2 (B-153, 2026-12-12). A 1-second model of the rules in
// knowledge/archive/apis/suite-garden-legacy.md as revised on the author's answers G1-G15: per-charge refill,
// magical crossbreeds, wilting, the fist's harvest, eleven tiers, weeds on any empty tile, the
// untouchable edge (with fixes a, b, c), pests that walk the board. The analyst's reading, not Furrow's code.
const SP = {
  dewcap: { tier: 1, diff: 1, water: 50, growth: 20, hard: 2, fert: 40, mana: 2 },
  glimmerbean: { tier: 1, diff: 2, water: 45, growth: 20, hard: 1, fert: 45, mana: 3 },
  thimbleroot: { tier: 1, diff: 2, water: 65, growth: 25, hard: 3, fert: 50, mana: 3 },
  hushmoss: { tier: 1, diff: 3, water: 80, growth: 30, hard: 4, fert: 60, mana: 4 },
  brindlewort: { tier: 2, diff: 4, water: 50, growth: 30, hard: 2, fert: 70, mana: 6 },
  emberpod: { tier: 3, diff: 5, water: 40, growth: 35, hard: 3, fert: 80, mana: 7 },
  saltreed: { tier: 5, diff: 4, water: 55, growth: 30, hard: 3, fert: 60, mana: 5 },
  ghostcap: { tier: 6, diff: 5, water: 50, growth: 35, hard: 3, fert: 70, mana: 6 },
  bramblethorn: { tier: 7, diff: 6, water: 45, growth: 35, hard: 4, fert: 75, mana: 7 },
  owlclover: { tier: 8, diff: 7, water: 45, growth: 40, hard: 4, fert: 80, mana: 8 },
  moonbell: { tier: 2, diff: 5, water: 50, growth: 30, hard: 2, fert: 60, mana: 8 },
  fernwhistle: { tier: 3, diff: 6, water: 70, growth: 35, hard: 4, fert: 70, mana: 9 },
  sunthistle: { tier: 4, diff: 7, water: 45, growth: 35, hard: 3, fert: 80, mana: 11 },
  ashblossom: { tier: 9, diff: 8, water: 55, growth: 40, hard: 4, fert: 90, mana: 12 },
  wyrdrose: { tier: 10, diff: 10, water: 45, growth: 45, hard: 4, fert: 100, mana: 16 },
  starglass: { tier: 11, diff: 9, water: 50, growth: 45, hard: 3, fert: 100, mana: 15 },
  faerune: { tier: 11, diff: 12, water: 40, growth: 50, hard: 5, fert: 120, mana: 20 },
}
const PAIRS = [
  ['dewcap', 'glimmerbean', 'moonbell'], ['thimbleroot', 'hushmoss', 'fernwhistle'],
  ['glimmerbean', 'brindlewort', 'sunthistle'], ['hushmoss', 'emberpod', 'ashblossom'],
  ['moonbell', 'fernwhistle', 'starglass'], ['sunthistle', 'ashblossom', 'wyrdrose'],
  ['wyrdrose', 'starglass', 'faerune'],
]
const MAGICAL = new Set(PAIRS.map(p => p[2]))
const WEEDS = {
  creepvine: { fert: 60, health: 1, damage: 1 },
  thornrush: { fert: 40, health: 2, damage: 2 },
  strangleroot: { fert: 30, health: 3, damage: 3 },
}
const PESTS = {
  nibbler: { move: 'walk', speed: 1.5, health: 2, str: 1, group: 1 },
  mothling: { move: 'fly', speed: 3, health: 1, str: 1, group: 1, flee: true },
  grubling: { move: 'burrow', speed: 1, health: 3, str: 2, group: 1 },
  swarmlet: { move: 'walk', speed: 2, health: 1, str: 1, group: 3 },
}
const C1 = [['creepvine', 1]], W8 = [['creepvine', 2], ['thornrush', 1]], W10 = [['creepvine', 2], ['thornrush', 1], ['strangleroot', 1]]
const N1 = [['nibbler', 1]], P7 = [['nibbler', 2], ['mothling', 1]], P10 = [['nibbler', 2], ['mothling', 1], ['grubling', 1], ['swarmlet', 1]]
// The page's tier table. Tiers 8 and 9 give no pest ratio, tier 9 no weed ratio: tier 7's and 8's taken.
const TIERS = {
  1: { timer: 480, rounds: 1, Dt: 8 },
  2: { timer: 540, rounds: 1, Dt: 10 },
  3: { timer: 660, rounds: 1, Dt: 12, pests: N1, pestInt: 40, pestCap: 6 },
  4: { timer: 660, rounds: 1, Dt: 13, pests: N1, pestInt: 40, pestCap: 6 },
  5: { timer: 780, rounds: 1, Dt: 14, weeds: C1, weedInt: 40, pests: N1, pestInt: 40, pestCap: 6 },
  6: { timer: 840, rounds: 1, Dt: 15, weeds: C1, weedInt: 40, pests: N1, pestInt: 40, pestCap: 6 },
  7: { timer: 960, rounds: 1, Dt: 16, weeds: C1, weedInt: 40, pests: P7, pestInt: 30, pestCap: 8 },
  8: { timer: 1020, rounds: 1, Dt: 17, weeds: W8, weedInt: 35, pests: P7, pestInt: 30, pestCap: 8 },
  9: { timer: 1560, rounds: 2, Dt: 18, weeds: W8, weedInt: 35, pests: P7, pestInt: 30, pestCap: 8 },
  10: { timer: 1680, rounds: 2, Dt: 22, weeds: W10, weedInt: 30, pests: P10, pestInt: 25, pestCap: 12 },
  11: { timer: 2400, rounds: 3, Dt: 26, weeds: W10, weedInt: 30, pests: P10, pestInt: 25, pestCap: 12 },
}
function childOf(a, b) {
  for (const [x, y, c] of PAIRS) if ((x === a && y === b) || (x === b && y === a)) return c
  return null
}
function rng(seed) {
  let s = seed >>> 0
  return function () {
    s = (s + 0x6D2B79F5) >>> 0
    let t = s
    t = Math.imul(t ^ (t >>> 15), t | 1)
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61)
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296
  }
}
const DIRS = [[1, 0], [-1, 0], [0, 1], [0, -1]]
const ripeAt = (sp) => 3 * SP[sp].growth
const price = (sp) => 6 * SP[sp].diff
const clamp = (v, a, b) => Math.max(a, Math.min(b, v))
const DEFAULTS = {
  tier: 1, side: 12, seed: 1, species: null, timer: null, refill: 15, caps: { mattock: 3, can: 4, scythe: 3 }, maxCap: 8,
  boost: 5, wilt: 30, mana: 10, seedsEach: 2, spare: 4, raiseBase: 10, defX: 3, edgeRule: 'author',
  weedsOn: true, pestsOn: true, s: null, boostMagical: false, spareRefills: false, trace: false, brushK: 6, defendBrought: false,
}
class Session {
  constructor(opts) {
    const o = this.o = Object.assign({}, DEFAULTS, opts)
    this.T = TIERS[o.tier]
    this.timer = o.timer || this.T.timer
    this.D = o.species.reduce((a, sp) => a + SP[sp].diff, 0)
    this.s = o.s || clamp(this.D / this.T.Dt, 0.75, 1.5)
    this.rand = rng(o.seed * 7919 + 17)
    this.t = 0
    this.mana = o.mana
    this.ch = {}
    for (const m of ['mattock', 'can', 'scythe']) this.ch[m] = { cap: o.caps[m], pend: [], spares: 0, raises: 0 }
    this.hand = {}
    for (const sp of o.species) this.hand[sp] = new Array(o.seedsEach).fill(0)
    this.side = o.side
    this.tiles = []
    for (let y = 0; y < this.side; y++) for (let x = 0; x < this.side; x++) {
      const edge = x === 0 || y === 0 || x === this.side - 1 || y === this.side - 1
      this.tiles.push({ x, y, edge, tilled: false, ring: false, top: null })
    }
    this.edgeTiles = this.tiles.filter(t => t.edge)
    this.plantsL = []; this.weedsL = new Set(); this.pests = []; this.pestId = 0
    this.weedAcc = 0; this.pestAcc = 0; this.polls = []; this.win = null; this.ev = {}; this.log = []; this.player = null
    this.st = { waterings: 0, boosts: 0, spares: { mattock: 0, can: 0, scythe: 0 }, raises: 0, manaSpent: 0, harvestMana: 0,
      weedArrivals: 0, edgeArrivals: 0, weedSpreads: 0, edgeInward: 0, weedMax: 0, innerWeedMax: 0, edgeHalf: null, edgeFull: null,
      scythedWeeds: 0, cuts: 0, tills: 0, deaths: { wilt: 0, eaten: 0, scythed: 0 }, pestArrivals: 0, pestKills: 0, pestCapped: 0,
      pestMax: 0, defenceSecs: 0, touchSecs: 0, brushes: 0, pollFailed: 0, defenceLost: 0 }
    this.generate()
  }
  note(m) { if (this.o.trace) this.log.push(this.t + ' ' + m) }
  at(x, y) { return x < 0 || y < 0 || x >= this.side || y >= this.side ? null : this.tiles[y * this.side + x] }
  nbrs(t) { const out = []; for (const [dx, dy] of DIRS) { const n = this.at(t.x + dx, t.y + dy); if (n) out.push(n) } return out }
  pick(arr) { return arr.length ? arr[Math.floor(this.rand() * arr.length)] : null }
  shuffle(arr) { for (let i = arr.length - 1; i > 0; i--) { const j = Math.floor(this.rand() * (i + 1)); const k = arr[i]; arr[i] = arr[j]; arr[j] = k } return arr }
  isRing(t) { return !t.edge && (t.x === 1 || t.y === 1 || t.x === this.side - 2 || t.y === this.side - 2) }
  pickMix(mix) { let tot = 0; for (const [, w] of mix) tot += w; let r = this.rand() * tot; for (const [k, w] of mix) { r -= w; if (r < 0) return k } return mix[mix.length - 1][0] }
  generate() {
    // The page's shares, each tier keeping what lower tiers introduced; rocks, grass, obstacles and
    // initial weeds scaled by s. Exact counts on shuffled interior tiles.
    const tier = this.o.tier, s = this.s
    let inner = this.shuffle(this.tiles.filter(t => !t.edge))
    const n = inner.length
    if (tier >= 8) {
      const k = Math.round(n * 0.04 * s); let placed = 0
      for (const t of inner) { if (placed >= k) break; if (this.isRing(t)) continue; t.top = { kind: 'obstacle' }; placed++ }
      inner = inner.filter(t => t.top === null)
    }
    let i = 0
    const take = (k, f) => { for (let j = 0; j < k && i < inner.length; j++, i++) f(inner[i]) }
    take(Math.round(n * 0.10), t => { t.tilled = true })
    if (tier >= 2) take(Math.round(n * 0.08 * s), t => { t.top = { kind: 'rock', size: 1 } })
    if (tier >= 3) take(Math.round(n * 0.04 * s), t => { t.top = { kind: 'rock', size: 2 } })
    if (tier >= 6) take(Math.round(n * 0.02 * s), t => { t.top = { kind: 'rock', size: 3 } })
    if (tier >= 4) {
      const g = Math.round(n * 0.20 * s), tall = tier >= 6 ? Math.round(g / 3) : 0
      take(tall, t => { t.top = { kind: 'grass', tall: true } })
      take(g - tall, t => { t.top = { kind: 'grass', tall: false } })
      take(Math.max(1, Math.round(n / 50)), t => { t.ring = true })
    }
    if (tier >= 5 && this.T.weeds) take(Math.min(4, Math.round(n * 0.02 * s)), t => { this.newWeed(t, this.pickMix(this.T.weeds)) })
  }
  newWeed(t, type) {
    const w = WEEDS[type]
    t.top = { kind: 'weed', type, health: w.health, next: this.t + w.fert }
    this.weedsL.add(t)
  }
  clearTop(t) {
    if (t.top && t.top.kind === 'weed') this.weedsL.delete(t)
    if (t.top && t.top.kind === 'plant') { const i = this.plantsL.indexOf(t); if (i >= 0) this.plantsL.splice(i, 1) }
    t.top = null
  }
  drain(p) {
    let d = p.top.poll ? 2 : 1
    for (const n of this.nbrs(p)) if (n.top && n.top.kind === 'weed') d += WEEDS[n.top.type].damage
    return d
  }
  defenceOn() { return this.plantsL.some(p => p.top.defended) }
  avail(m) { const c = this.ch[m]; while (c.pend.length && c.pend[0] <= this.t) c.pend.shift(); return c.cap - c.pend.length + c.spares }
  spend(m) {
    const c = this.ch[m]
    this.avail(m)
    if (c.cap - c.pend.length > 0) { c.pend.push(this.t + this.o.refill); return true }
    if (c.spares > 0) { c.spares--; if (this.o.spareRefills) { c.cap++; c.pend.push(this.t + this.o.refill) } return true }
    return false
  }
  buySpare(m) {
    if (this.o.tier < 2 || this.avail(m) !== 0 || this.mana < this.o.spare) return false
    this.mana -= this.o.spare; this.st.manaSpent += this.o.spare; this.ch[m].spares++; this.st.spares[m]++
    return true
  }
  raisePrice(m) { return this.o.raiseBase * (this.ch[m].raises + 1) }
  price(c) { return this.o.brushK * SP[c].diff }
  raise(m) {
    const c = this.ch[m], p = this.raisePrice(m)
    if (c.cap >= this.o.maxCap || this.mana < p) return false
    this.mana -= p; this.st.manaSpent += p; c.cap++; c.raises++; this.st.raises++
    this.note('raise ' + m + ' to ' + c.cap)
    return true
  }
  tick() {
    this.t++
    const t = this.t
    const def = this.defenceOn()
    const mult = def ? this.o.defX : 1
    if (def) this.st.defenceSecs++
    if (this.T.weeds && this.o.weedsOn) {
      this.weedAcc += (Math.min(this.tiles.length, this.o.weedTilesCap || Infinity) / 100) / this.T.weedInt * this.s * mult
      while (this.weedAcc >= 1) {
        this.weedAcc -= 1
        const e = this.pick(this.tiles.filter(x => x.top === null))
        if (e) { this.newWeed(e, this.pickMix(this.T.weeds)); this.st.weedArrivals++; if (e.edge) this.st.edgeArrivals++ }
      }
      const rule = this.o.edgeRule
      for (const w of [...this.weedsL]) {
        if (!w.top || w.top.kind !== 'weed') { this.weedsL.delete(w); continue }
        if (w.top.next > t) continue
        const W = WEEDS[w.top.type]
        w.top.next += W.fert
        if (w.edge && rule === 'a') continue
        const inward = w.edge && (rule === 'b' || rule === 'c')
        const n = this.pick(this.nbrs(w).filter(x => x.top === null && (!inward || !x.edge)))
        if (!n) continue
        this.newWeed(n, w.top.type); this.st.weedSpreads++
        if (w.edge && !n.edge) this.st.edgeInward++
        if (w.edge && rule === 'b') this.clearTop(w)
      }
    }
    if (this.T.pests && this.o.pestsOn) {
      this.pestAcc += this.s * mult / this.T.pestInt
      while (this.pestAcc >= 1) { this.pestAcc -= 1; this.spawnPests() }
      this.movePests()
    }
    for (const p of this.plantsL.slice()) {
      const pl = p.top
      if (!pl.dry) {
        pl.timer -= this.drain(p)
        if (pl.timer <= 0) { pl.timer = 0; pl.dry = true; pl.dryFor = 0; this.note('dry ' + pl.sp + '@' + p.x + ',' + p.y) }
      } else {
        pl.dryFor++
        if (pl.dryFor >= this.o.wilt) { this.kill(p, 'wilt'); continue }
      }
      if (!pl.dry && !pl.poll) pl.prog = Math.min(ripeAt(pl.sp), pl.prog + 1)
    }
    for (const P of this.polls.slice()) {
      if (!P.a.top.dry && !P.b.top.dry) P.left--
      if (P.left <= 0) this.endPoll(P)
    }
    for (const p of this.plantsL) {
      const pl = p.top
      if (pl.defended && pl.prog >= ripeAt(pl.sp)) {
        pl.defended = false
        if (this.ev['grown_' + pl.sp] === undefined) this.ev['grown_' + pl.sp] = t
        this.note('defended ' + pl.sp + ' grown (level ' + pl.level + ')')
        if (pl.level >= this.T.rounds && this.win === null) this.win = t
      }
    }
    let ew = 0, iw = 0
    for (const w of this.weedsL) { if (w.edge) ew++; else iw++ }
    if (ew + iw > this.st.weedMax) this.st.weedMax = ew + iw
    if (iw > this.st.innerWeedMax) this.st.innerWeedMax = iw
    if (this.st.edgeHalf === null && ew >= this.edgeTiles.length / 2) this.st.edgeHalf = t
    if (this.st.edgeFull === null && ew >= 0.9 * this.edgeTiles.length) this.st.edgeFull = t
    if (this.pests.length > this.st.pestMax) this.st.pestMax = this.pests.length
    if (this.plantsL.some(p => this.nbrs(p).some(n => n.top && n.top.kind === 'weed'))) this.st.touchSecs++
  }
  spawnPests() {
    const type = this.pickMix(this.T.pests), P = PESTS[type]
    if (this.pests.length + P.group > this.T.pestCap) { this.st.pestCapped++; return }
    const e = this.pick(this.edgeTiles)
    for (let i = 0; i < P.group; i++) this.pests.push({ id: ++this.pestId, type, x: e.x, y: e.y, hp: P.health, state: P.move === 'burrow' ? 'under' : 'walk', target: null, eat: 0 })
    this.st.pestArrivals += P.group
  }
  nearestPlant(p) {
    let best = null, bd = Infinity
    for (const q of this.plantsL) { const d = Math.hypot(q.x - p.x, q.y - p.y); if (d < bd) { bd = d; best = q } }
    return best
  }
  pestTile(p) { return this.at(Math.round(p.x), Math.round(p.y)) }
  hittable(p) { return p.state !== 'under' && !this.pestTile(p).edge }
  movePests() {
    const pl = this.player
    for (const p of this.pests.slice()) {
      const P = PESTS[p.type]
      if (P.flee && pl && Math.hypot(p.x - pl.x, p.y - pl.y) <= 3) {
        const dx = p.x - pl.x, dy = p.y - pl.y, d = Math.hypot(dx, dy) || 1
        p.x = clamp(p.x + dx / d * P.speed, 1, this.side - 2); p.y = clamp(p.y + dy / d * P.speed, 1, this.side - 2)
        p.eat = 0; p.state = 'walk'; p.target = null
        continue
      }
      if (!p.target || !p.target.top || p.target.top.kind !== 'plant') {
        p.target = this.nearestPlant(p); p.eat = 0
        if (p.state === 'eat') p.state = P.move === 'burrow' ? 'under' : 'walk'
        if (!p.target) continue
      }
      const tx = p.target.x, ty = p.target.y, d = Math.hypot(tx - p.x, ty - p.y)
      if (p.state !== 'eat') {
        if (d > 1.01) {
          const step = Math.min(P.speed, d - 1)
          p.x += (tx - p.x) / d * step; p.y += (ty - p.y) / d * step
          if (d - step <= 1.01) { p.state = 'eat'; p.eat = 0 }
          continue
        }
        p.state = 'eat'; p.eat = 0
        continue
      }
      const plt = p.target.top
      const hard = SP[plt.sp].hard * (plt.poll ? 0.5 : 1)
      p.eat += P.str / (8 * hard)
      if (p.eat >= 1 - 1e-9) { this.note(p.type + ' ate ' + plt.sp + (plt.defended ? ' (defended)' : '') + (plt.poll ? ' (pollinating)' : '')); this.kill(p.target, 'eaten'); p.target = null; p.eat = 0; p.state = P.move === 'burrow' ? 'under' : 'walk' }
    }
  }
  hit(p) {
    if (!this.hittable(p)) return false
    p.hp--
    if (p.hp <= 0) { this.pests.splice(this.pests.indexOf(p), 1); this.st.pestKills++ }
    return true
  }
  kill(p, cause) {
    const pl = p.top
    if (pl.poll) {
      const P = pl.poll
      this.polls.splice(this.polls.indexOf(P), 1)
      const o = P.a === p ? P.b : P.a
      if (o.top && o.top.kind === 'plant') o.top.poll = null
      this.st.pollFailed++
      this.note('pollination for ' + P.child + ' lost')
    }
    if (pl.defended) { this.st.defenceLost++; this.note('defence of ' + pl.sp + ' lost (' + cause + ')') }
    this.note(cause + ' ' + pl.sp + '@' + p.x + ',' + p.y)
    this.clearTop(p); p.tilled = true; this.st.deaths[cause]++
  }
  water(p) {
    if (p.edge || !p.top || p.top.kind !== 'plant') return false
    if (!this.spend('can')) return false
    this.st.waterings++
    const pl = p.top
    if (pl.dry) { pl.dry = false; pl.dryFor = 0; pl.timer = SP[pl.sp].water; return true }
    pl.timer = SP[pl.sp].water
    const magical = MAGICAL.has(pl.sp) && !this.o.boostMagical
    if (!magical && !pl.poll && pl.prog < ripeAt(pl.sp)) { pl.prog = Math.min(ripeAt(pl.sp), pl.prog + this.o.boost); this.st.boosts++ }
    return true
  }
  harvestable(t) {
    const pl = t.top
    return !!pl && pl.kind === 'plant' && !pl.dry && !pl.poll && !pl.defended && pl.prog >= ripeAt(pl.sp)
  }
  group(p) {
    const sp = p.top.sp, seen = new Set([p]), q = [p], out = []
    while (q.length) {
      const t = q.pop(); out.push(t)
      for (const n of this.nbrs(t)) if (!seen.has(n) && n.top && n.top.kind === 'plant' && n.top.sp === sp && this.harvestable(n)) { seen.add(n); q.push(n) }
    }
    return out
  }
  harvest(p) {
    if (p.edge || !this.harvestable(p)) return 0
    const g = this.group(p), k = g.length
    const shares = g.reduce((a, t) => a + (t.top.ench ? 2 : 1), 0)
    const gain = SP[p.top.sp].mana * Math.min(3, 1 + 0.25 * (k - 1)) * shares
    for (const t of g) t.top.prog = 0
    this.mana += gain; this.st.harvestMana += gain
    this.note('harvest ' + p.top.sp + ' x' + k + ' +' + gain + ' (mana ' + Math.round(this.mana) + ')')
    return gain
  }
  brushOk(a, b) {
    if (!a.top || !b.top || a.top.kind !== 'plant' || b.top.kind !== 'plant') return false
    const c = childOf(a.top.sp, b.top.sp)
    return c !== null && this.harvestable(a) && this.harvestable(b) && this.nbrs(a).includes(b) && this.mana >= this.price(c)
  }
  brush(a, b) {
    if (!this.brushOk(a, b)) return false
    const c = childOf(a.top.sp, b.top.sp)
    this.mana -= this.price(c); this.st.manaSpent += this.price(c); this.st.brushes++
    const P = { a, b, left: (SP[a.top.sp].fert + SP[b.top.sp].fert) / 2, child: c }
    a.top.poll = P; b.top.poll = P; this.polls.push(P)
    if (this.ev['brush_' + c] === undefined) this.ev['brush_' + c] = this.t
    this.note('brush ' + c + ' (mana left ' + Math.round(this.mana) + ')')
    return true
  }
  endPoll(P) {
    P.a.top.poll = null; P.b.top.poll = null
    this.polls.splice(this.polls.indexOf(P), 1)
    const lvl = Math.max(P.a.top.level, P.b.top.level) + 1
    ;(this.hand[P.child] = this.hand[P.child] || []).push(lvl)
    if (this.ev['seed_' + P.child] === undefined) this.ev['seed_' + P.child] = this.t
    this.note('seed ' + P.child + ' level ' + lvl)
  }
  plant(t, sp, bred) {
    if (t.edge || !t.tilled || t.top !== null) return false
    const h = this.hand[sp]
    if (!h || !h.length) return false
    let i = -1
    for (let j = 0; j < h.length; j++) if (i < 0 || (bred ? h[j] > h[i] : h[j] < h[i])) i = j
    const level = h.splice(i, 1)[0]
    const defended = level >= 1 || (this.o.defendBrought && MAGICAL.has(sp))
    t.top = { kind: 'plant', sp, level, prog: 0, timer: SP[sp].water, dry: false, dryFor: 0, poll: null, defended, ench: t.ring }
    this.plantsL.push(t)
    if (defended && this.ev['plant_' + sp] === undefined) this.ev['plant_' + sp] = this.t
    this.note('plant ' + sp + '@' + t.x + ',' + t.y + ' level ' + level + (defended ? ' (defence begins)' : ''))
    return true
  }
  till(t) {
    if (t.edge) return false
    if (t.top && t.top.kind === 'rock') { if (!this.spend('mattock')) return false; t.top.size--; if (t.top.size <= 0) t.top = null; return true }
    if (t.top !== null || t.tilled) return false
    if (!this.spend('mattock')) return false
    t.tilled = true; this.st.tills++; return true
  }
  scythe(t) {
    if (t.edge || !t.top) return false
    const k = t.top.kind
    if (k !== 'grass' && k !== 'weed' && k !== 'plant') return false
    if (!this.spend('scythe')) return false
    this.st.cuts++
    if (k === 'grass') { if (t.top.tall) t.top.tall = false; else t.top = null; return true }
    if (k === 'weed') { t.top.health--; if (t.top.health <= 0) { this.clearTop(t); this.st.scythedWeeds++ } return true }
    this.kill(t, 'scythed'); return true
  }
}
const pct = (arr, q) => { if (!arr.length) return null; const a = arr.slice().sort((x, y) => x - y); return a[Math.min(a.length - 1, Math.floor(q * a.length))] }
module.exports = { SP, PAIRS, MAGICAL, WEEDS, PESTS, TIERS, childOf, rng, Session, ripeAt, price, clamp, DEFAULTS, pct }
