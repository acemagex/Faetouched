'use strict'
// Garden numbers check (B-147, 2026-12-12): a 1-second discrete-time model of the paper rules in
// knowledge/archive/apis/suite-garden-legacy.md on the task branch B-147. It is the analyst's reading of the page,
// not the garden's code. Shared engine for tier1.js, weeds.js, chain.js; geom.js stands alone.
const SP = {
  dewcap: { plot: 4, diff: 1, water: 50, growth: 20, hard: 2, fert: 40, mana: 2 },
  glimmerbean: { plot: 4, diff: 2, water: 45, growth: 20, hard: 1, fert: 45, mana: 3 },
  thimbleroot: { plot: 6, diff: 2, water: 65, growth: 25, hard: 3, fert: 50, mana: 3 },
  hushmoss: { plot: 6, diff: 3, water: 80, growth: 30, hard: 4, fert: 60, mana: 4 },
  brindlewort: { plot: 8, diff: 4, water: 50, growth: 30, hard: 2, fert: 70, mana: 6 },
  emberpod: { plot: 8, diff: 5, water: 40, growth: 35, hard: 3, fert: 80, mana: 7 },
  moonbell: { plot: 6, diff: 5, water: 50, growth: 30, hard: 2, fert: 60, mana: 8 },
  fernwhistle: { plot: 8, diff: 6, water: 70, growth: 35, hard: 4, fert: 70, mana: 9 },
  sunthistle: { plot: 8, diff: 7, water: 45, growth: 35, hard: 3, fert: 80, mana: 11 },
  ashblossom: { plot: 10, diff: 8, water: 55, growth: 40, hard: 4, fert: 90, mana: 12 },
  starglass: { plot: 10, diff: 9, water: 50, growth: 45, hard: 3, fert: 100, mana: 15 },
  wyrdrose: { plot: 12, diff: 10, water: 45, growth: 45, hard: 4, fert: 100, mana: 16 },
  faerune: { plot: 12, diff: 12, water: 40, growth: 50, hard: 5, fert: 120, mana: 20 },
}
const PAIRS = [
  ['dewcap', 'glimmerbean', 'moonbell'], ['thimbleroot', 'hushmoss', 'fernwhistle'],
  ['glimmerbean', 'brindlewort', 'sunthistle'], ['hushmoss', 'emberpod', 'ashblossom'],
  ['moonbell', 'fernwhistle', 'starglass'], ['sunthistle', 'ashblossom', 'wyrdrose'],
  ['wyrdrose', 'starglass', 'faerune'],
]
const WEEDS = {
  creepvine: { fert: 60, health: 1, damage: 1 },
  thornrush: { fert: 40, health: 2, damage: 2 },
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
const DEFAULTS = {
  side: 12, seed: 1, difficulty: 8, species: ['dewcap', 'glimmerbean', 'thimbleroot', 'hushmoss'],
  tierLevel: 1, timer: 900, weedInterval: 30, defenceX: 3, weedTypes: ['creepvine'], weedsOn: true,
  refill: 6, caps: { mattock: 3, can: 4, scythe: 3 }, boost: 5, mana: 10, seedsEach: 2,
  brush: 30, spare: 4, dryDeath: 0, stackDefence: false, forceDefence: false, pollRunsDry: false, boostBelow: 1,
}
class Session {
  constructor(opts) {
    this.o = Object.assign({}, DEFAULTS, opts)
    this.rand = rng(this.o.seed * 7919 + 17)
    this.t = 0
    this.mana = this.o.mana
    this.ch = {}
    for (const m of ['mattock', 'can', 'scythe']) this.ch[m] = { n: this.o.caps[m], cap: this.o.caps[m], clk: 0 }
    this.hand = {}
    this.level = {}
    for (const s of this.o.species) { this.hand[s] = this.o.seedsEach; this.level[s] = 0 }
    this.weedAcc = 0
    this.polls = []
    this.win = null
    this.ev = {}
    this.st = { waterings: 0, boosts: 0, spares: 0, weedArrivals: 0, weedSpreads: 0, weedMax: 0,
      scythedWeeds: 0, tills: 0, grassCuts: 0, harvestMana: 0, deaths: 0 }
    this.side = this.o.side
    this.tiles = []
    for (let y = 0; y < this.side; y++) for (let x = 0; x < this.side; x++) {
      const edge = x === 0 || y === 0 || x === this.side - 1 || y === this.side - 1
      this.tiles.push({ x, y, edge, tilled: false, ring: false, top: null })
    }
    this.generate()
  }
  at(x, y) { return x < 0 || y < 0 || x >= this.side || y >= this.side ? null : this.tiles[y * this.side + x] }
  nbrs(t) { const out = []; for (const [dx, dy] of DIRS) { const n = this.at(t.x + dx, t.y + dy); if (n) out.push(n) } return out }
  pick(arr) { return arr.length ? arr[Math.floor(this.rand() * arr.length)] : null }
  shuffle(arr) { for (let i = arr.length - 1; i > 0; i--) { const j = Math.floor(this.rand() * (i + 1)); const k = arr[i]; arr[i] = arr[j]; arr[j] = k } return arr }
  generate() {
    // The page's shares: 10% tilled; grass 20% (half tall from difficulty 9); small rocks 8% (12);
    // medium and big 6% (18); rings 1 per 50 (16); initial weeds 2 per 100 (6). Exact counts, shuffled.
    const d = this.o.difficulty
    const inner = this.shuffle(this.tiles.filter(t => !t.edge))
    const n = inner.length
    let i = 0
    const take = (k, f) => { for (let j = 0; j < k && i < n; j++, i++) f(inner[i]) }
    take(Math.round(n * 0.10), t => { t.tilled = true })
    const grass = Math.round(n * 0.20)
    const tall = d >= 9 ? Math.round(n * 0.10) : 0
    take(tall, t => { t.top = { kind: 'grass', tall: true } })
    take(grass - tall, t => { t.top = { kind: 'grass', tall: false } })
    if (d >= 12) take(Math.round(n * 0.08), t => { t.top = { kind: 'rock', size: 1 } })
    if (d >= 18) take(Math.round(n * 0.06), t => { t.top = { kind: 'rock', size: 2 + Math.floor(this.rand() * 2) } })
    if (d >= 16) take(Math.max(1, Math.round(n / 50)), t => { t.ring = true })
    if (d >= 6) take(Math.round(n * 0.02), t => { this.newWeed(t) })
  }
  newWeed(t) {
    const type = this.o.weedTypes[Math.floor(this.rand() * this.o.weedTypes.length)]
    const w = WEEDS[type]
    t.top = { kind: 'weed', type, health: w.health, next: this.t + w.fert }
  }
  plants() { return this.tiles.filter(t => t.top && t.top.kind === 'plant') }
  weeds() { return this.tiles.filter(t => t.top && t.top.kind === 'weed') }
  defended() { return this.plants().filter(t => t.top.defended) }
  drain(t) {
    let d = 1
    for (const n of this.nbrs(t)) if (n.top && n.top.kind === 'weed') d += WEEDS[n.top.type].damage
    return t.top.poll ? 2 * d : d
  }
  tick() {
    this.t++
    for (const m in this.ch) {
      const c = this.ch[m]
      if (c.n < c.cap) { c.clk++; if (c.clk >= this.o.refill) { c.n++; c.clk = 0 } } else c.clk = 0
    }
    if (this.o.weedsOn) {
      const nd = this.o.forceDefence ? 1 : this.defended().length
      const mult = nd === 0 ? 1 : (this.o.stackDefence ? Math.pow(this.o.defenceX, nd) : this.o.defenceX)
      this.weedAcc += mult
      while (this.weedAcc >= this.o.weedInterval) {
        this.weedAcc -= this.o.weedInterval
        const e = this.pick(this.tiles.filter(t => t.edge && t.top === null))
        if (e) { this.newWeed(e); this.st.weedArrivals++ }
      }
      for (const w of this.weeds()) {
        if (w.top.next > this.t) continue
        w.top.next += WEEDS[w.top.type].fert
        const n = this.pick(this.nbrs(w).filter(x => x.top === null))
        if (n) { this.newWeed(n); this.st.weedSpreads++ }
      }
    }
    for (const p of this.plants()) {
      const pl = p.top
      if (!pl.dry) { pl.timer -= this.drain(p); if (pl.timer <= 0) { pl.timer = 0; pl.dry = true } }
      if (pl.dry) {
        pl.dryFor++
        if (this.o.dryDeath && pl.dryFor >= this.o.dryDeath) { this.kill(p); continue }
      } else pl.dryFor = 0
      if (!pl.dry && !pl.poll) pl.prog = Math.min(ripeAt(pl.sp), pl.prog + 1)
    }
    for (const P of this.polls.slice()) {
      if (this.o.pollRunsDry || (!P.a.top.dry && !P.b.top.dry)) P.left--
      if (P.left <= 0) this.endPoll(P)
    }
    for (const p of this.plants()) {
      const pl = p.top
      if (pl.defended && pl.prog >= ripeAt(pl.sp)) {
        pl.defended = false
        if (this.ev['grown_' + pl.sp] === undefined) this.ev['grown_' + pl.sp] = this.t
        if (this.level[pl.sp] >= this.o.tierLevel && this.win === null) this.win = this.t
      }
    }
    const nw = this.weeds().length
    if (nw > this.st.weedMax) this.st.weedMax = nw
  }
  kill(p) {
    const pl = p.top
    if (pl.poll) {
      const P = pl.poll
      this.polls.splice(this.polls.indexOf(P), 1)
      const o = P.a === p ? P.b : P.a
      if (o.top) o.top.poll = null
      this.ev.pollFailed = (this.ev.pollFailed || 0) + 1
    }
    if (pl.defended) this.ev.defenceLost = (this.ev.defenceLost || 0) + 1
    p.top = null; p.tilled = true; this.st.deaths++
  }
  water(p) {
    const c = this.ch.can
    if (c.n < 1 || !p.top || p.top.kind !== 'plant') return false
    c.n--; this.st.waterings++
    const pl = p.top
    if (pl.dry) { pl.dry = false; pl.timer = SP[pl.sp].water; return true }
    const low = pl.timer <= this.o.boostBelow * SP[pl.sp].water
    pl.timer = SP[pl.sp].water
    if (low && !pl.poll && pl.prog < ripeAt(pl.sp)) { pl.prog = Math.min(ripeAt(pl.sp), pl.prog + this.o.boost); this.st.boosts++ }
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
      for (const n of this.nbrs(t)) {
        if (!seen.has(n) && n.top && n.top.kind === 'plant' && n.top.sp === sp && this.harvestable(n)) { seen.add(n); q.push(n) }
      }
    }
    return out
  }
  harvest(p) {
    if (!this.harvestable(p)) return 0
    const g = this.group(p), k = g.length
    const shares = g.reduce((a, t) => a + (t.top.ench ? 2 : 1), 0)
    const gain = SP[p.top.sp].mana * Math.min(3, 1 + 0.25 * (k - 1)) * shares
    for (const t of g) t.top.prog = 0
    this.mana += gain; this.st.harvestMana += gain
    return gain
  }
  brushOk(a, b) {
    return this.harvestable(a) && this.harvestable(b) && this.nbrs(a).includes(b) &&
      childOf(a.top.sp, b.top.sp) !== null && this.mana >= this.o.brush
  }
  brush(a, b) {
    if (!this.brushOk(a, b)) return false
    this.mana -= this.o.brush
    const P = { a, b, left: (SP[a.top.sp].fert + SP[b.top.sp].fert) / 2, child: childOf(a.top.sp, b.top.sp) }
    a.top.poll = P; b.top.poll = P; this.polls.push(P)
    if (this.ev['brush_' + P.child] === undefined) this.ev['brush_' + P.child] = this.t
    return true
  }
  endPoll(P) {
    P.a.top.poll = null; P.b.top.poll = null
    this.polls.splice(this.polls.indexOf(P), 1)
    this.hand[P.child] = (this.hand[P.child] || 0) + 1
    this.level[P.child] = Math.max(this.level[P.a.top.sp], this.level[P.b.top.sp]) + 1
    if (this.ev['seed_' + P.child] === undefined) this.ev['seed_' + P.child] = this.t
  }
  plant(t, sp) {
    if (!t.tilled || t.top !== null || !(this.hand[sp] > 0)) return false
    this.hand[sp]--
    const defended = (this.level[sp] || 0) > 0
    t.top = { kind: 'plant', sp, prog: 0, timer: SP[sp].water, dry: false, dryFor: 0, poll: null, defended, ench: t.ring }
    if (defended && this.ev['plant_' + sp] === undefined) this.ev['plant_' + sp] = this.t
    return true
  }
  till(t) {
    const c = this.ch.mattock
    if (c.n < 1) return false
    if (t.top && t.top.kind === 'rock') { c.n--; t.top.size--; if (t.top.size <= 0) t.top = null; return true }
    if (t.top !== null || t.tilled) return false
    c.n--; t.tilled = true; this.st.tills++; return true
  }
  scythe(t) {
    const c = this.ch.scythe
    if (c.n < 1 || !t.top) return false
    const k = t.top.kind
    if (k === 'grass') { c.n--; this.st.grassCuts++; if (t.top.tall) t.top.tall = false; else t.top = null; return true }
    if (k === 'weed') { c.n--; t.top.health--; if (t.top.health <= 0) { t.top = null; this.st.scythedWeeds++ } return true }
    if (k === 'plant') { c.n--; this.kill(t); this.st.deaths--; return true }
    return false
  }
  spare(mode) {
    const c = this.ch[mode]
    if (c.n !== 0 || this.mana < this.o.spare) return false
    this.mana -= this.o.spare; c.n = 1; this.st.spares++; return true
  }
}
const pct = (arr, q) => { if (!arr.length) return null; const a = arr.slice().sort((x, y) => x - y); return a[Math.min(a.length - 1, Math.floor(q * a.length))] }
module.exports = { SP, PAIRS, WEEDS, childOf, rng, Session, ripeAt, DEFAULTS, pct }
