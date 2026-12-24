// A garden's rules in the browser: the twin of GardenSession.java, Purchases.java and Rng.java
// (suite/trellis/src/main/java/dev/acemagex/trellis/core/rules/). Same order, same rounding, same random numbers, so
// that a garden played here comes out as it would in the game. Whoever changes one changes the other: the recorded
// cases in suite/trellis/testing/twin-cases/ are played by both and fail on a difference.
//
// Left out, since no case and no preview needs them: the board generator, the view for clients, the checkpoint. A
// pest's walk is the game's own (its entity finds the way); here a pest eats where it is told to.
import { byText, childOf, mechanicsAt, TPS, type GardenData, type Mechanic, type Species, type TierDef } from './defs.ts'

const MASK = (1n << 64n) - 1n
/** Harvests add fractions, and a double can end this little under the whole number it stands for. */
const MANA_HAIR = 1e-9

/** SplitMix64 on one 64-bit number, which JavaScript's own numbers cannot hold. */
export class Rng {
  state: bigint
  constructor(seed: bigint) {
    this.state = seed & MASK
  }
  /** Unsigned; Java's is the same bits, signed. */
  nextLong(): bigint {
    this.state = (this.state + 0x9e3779b97f4a7c15n) & MASK
    let z = this.state
    z = ((z ^ (z >> 30n)) * 0xbf58476d1ce4e5b9n) & MASK
    z = ((z ^ (z >> 27n)) * 0x94d049bb133111ebn) & MASK
    return z ^ (z >> 31n)
  }
  nextDouble(): number {
    return Number(this.nextLong() >> 11n) * 2 ** -53
  }
  nextInt(bound: number): number {
    const b = BigInt(bound)
    const r = BigInt.asIntN(64, this.nextLong()) % b
    return Number(r < 0n ? r + b : r)
  }
  pick<T>(from: readonly T[]): T | undefined {
    return from.length ? from[this.nextInt(from.length)] : undefined
  }
  /** `weights` sorted by key, as the mod's are. */
  pickWeighted(weights: ReadonlyMap<string, number>): string | undefined {
    let total = 0
    for (const w of weights.values()) total += w
    if (total <= 0) return undefined
    let r = this.nextInt(total)
    let last: string | undefined
    for (const [key, w] of weights) {
      last = key
      r -= w
      if (r < 0) return key
    }
    return last
  }
}

export type Mode = 'mattock' | 'watering_can' | 'scythe' | 'fist'
export type At = { x: number; z: number }

/** What a gardener does. `pest` and `eat` are the world's side: a pest comes, and begins to eat a plant. */
export type Act =
  | ({ do: 'use'; mode: Mode } & At)
  | { do: 'brush'; a: At; b: At }
  | { do: 'trowel'; from: At; to: At }
  | ({ do: 'plant'; species: string; bred: boolean } & At)
  | { do: 'buy'; what: 'summon' | 'raise' | 'spare' | 'trowel'; mode?: Mode }
  | ({ do: 'pest'; type: string } & At)
  | ({ do: 'eat'; pest: number } & At)
  | { do: 'leave'; pest: number }
  | { do: 'hit'; pest: number }

export type Plant = {
  species: string
  /** Growth in ticks, 0 to fully grown. */
  prog: number
  /** Ticks of water left. */
  water: number
  dryTicks: number
  dry: boolean
  enchanted: boolean
  magical: boolean
  bred: boolean
  round: number
  defended: boolean
  poll: Poll | null
}
export type Poll = { a: number; b: number; child: string; left: number; round: number }
export type Weed = { type: string; health: number }
export type Cell = {
  edge: boolean
  tilled: boolean
  ring: boolean
  /** Rock 1 to 3, grass 1 short or 2 tall, an obstacle: what stands there beside weeds and plants. */
  rock: number
  grass: number
  obstacle: boolean
  weed: Weed | null
  weedNext: number
  plant: Plant | null
}
export type Pest = { type: string; x: number; z: number; health: number; under: boolean; eating: number | null; meal: number; gone: boolean }
export type Seed = { species: string; bred: boolean; round: number; count: number }
type Charge = { cap: number; raises: number; spares: number; due: number[] }

/** Something that happened, for the preview's story. */
export type Happening = { tick: number; what: 'grown' | 'dry' | 'died' | 'eaten' | 'weed' | 'bred' | 'won' | 'harvest'; at: number; id: string; mana?: number }

export type Setup = {
  width: number
  depth: number
  tier: number
  four: string[]
  seed: bigint
  mana?: number
  trowelUses?: number
  hand?: Seed[]
}

export const empty = (edge: boolean): Cell => ({ edge, tilled: false, ring: false, rock: 0, grass: 0, obstacle: false, weed: null, weedNext: 0, plant: null })

export class Garden {
  readonly data: GardenData
  readonly tierDef: TierDef
  readonly tier: number
  readonly width: number
  readonly depth: number
  readonly four: string[]
  readonly rng: Rng
  readonly mechanics: Set<Mechanic>
  readonly cells: Cell[]
  readonly charges: Charge[]
  hand: Seed[]
  readonly pests: Pest[] = []
  polls: Poll[] = []
  readonly grown = new Set<string>()
  readonly happened: Happening[] = []
  tick = 0
  mana: number
  trowelUses: number
  weedAcc = 0
  pestAcc = 0
  bestRound = 0
  over = false
  won = false
  private touched = new Set<number>()
  private touchedTick = -1

  constructor(data: GardenData, setup: Setup) {
    const def = data.tiers.get(setup.tier)
    if (!def) throw new Error(`tier ${setup.tier} has no file`)
    this.data = data
    this.tierDef = def
    this.tier = setup.tier
    this.width = setup.width
    this.depth = setup.depth
    this.four = [...setup.four]
    this.rng = new Rng(setup.seed)
    this.mechanics = mechanicsAt(data, setup.tier)
    this.cells = Array.from({ length: setup.width * setup.depth }, (_, i) => {
      const x = i % setup.width
      const z = Math.floor(i / setup.width)
      return empty(x === 0 || z === 0 || x === setup.width - 1 || z === setup.depth - 1)
    })
    this.charges = data.settings.caps.map((cap) => ({ cap, raises: 0, spares: 0, due: [] }))
    this.mana = setup.mana ?? data.settings.startMana
    this.trowelUses = setup.trowelUses ?? 0
    this.hand = (setup.hand ?? []).map((s) => ({ ...s }))
    this.sortHand()
  }

  // ---- setting a board up ----------------------------------------------------------------------------------------

  /** A plant put straight on a tile, tilled with it; `grown` as a share of the whole way, 0 to 1. */
  put(i: number, species: string, more: { grown?: number; bred?: boolean; round?: number } = {}): Plant {
    const c = this.cells[i]!
    const s = this.species(species)
    const ripe = this.ripe(species)
    const bred = more.bred ?? false
    const prog = Math.round(ripe * (more.grown ?? 0))
    const p: Plant = {
      species,
      prog,
      water: secs(s.water),
      dryTicks: 0,
      dry: false,
      enchanted: c.ring,
      magical: bred,
      bred,
      round: more.round ?? (bred ? 1 : 0),
      defended: bred && prog < ripe,
      poll: null,
    }
    c.tilled = true
    c.weed = null
    c.plant = p
    return p
  }

  putWeed(i: number, type: string) {
    const c = this.cells[i]!
    const w = this.data.weeds.get(type)
    if (!w) throw new Error(`no weed ${type}`)
    c.weed = { type, health: w.health }
    c.weedNext = this.tick + secs(w.fertility)
  }

  // ---- reading ---------------------------------------------------------------------------------------------------

  species(id: string): Species {
    const s = this.data.species.get(id)
    if (!s) throw new Error(`no species ${id}`)
    return s
  }

  index(t: At): number {
    return t.z * this.width + t.x
  }

  at(i: number): At {
    return { x: i % this.width, z: Math.floor(i / this.width) }
  }

  inside(t: At): boolean {
    return t.x >= 0 && t.z >= 0 && t.x < this.width && t.z < this.depth
  }

  /** West, east, north, south: the mod's order, which the random picks go by. */
  nbrs(i: number): number[] {
    const { x, z } = this.at(i)
    const out: number[] = []
    if (x > 0) out.push(i - 1)
    if (x < this.width - 1) out.push(i + 1)
    if (z > 0) out.push(i - this.width)
    if (z < this.depth - 1) out.push(i + this.width)
    return out
  }

  /** Ticks to fully grown: three steps. */
  ripe(species: string): number {
    return 3 * secs(this.species(species).growth)
  }

  stage(p: Plant): number {
    return Math.min(3, Math.floor(p.prog / Math.max(1, secs(this.species(p.species).growth))))
  }

  /** Nothing stands there: no rock, grass, obstacle, weed or plant. */
  free(i: number): boolean {
    const c = this.cells[i]!
    return !c.rock && !c.grass && !c.obstacle && !c.weed && !c.plant
  }

  regular(c: Charge): number {
    c.due = c.due.filter((t) => t > this.tick)
    return Math.max(0, c.cap - c.due.length)
  }

  available(mode: Mode): number {
    const c = this.charges[chargeIndex(mode)]!
    return this.regular(c) + c.spares
  }

  defenceRuns(): boolean {
    return this.cells.some((c) => c.plant?.defended)
  }

  harvestable(i: number): boolean {
    const p = this.cells[i]!.plant
    return !!p && !p.dry && !p.poll && !p.defended && p.prog >= this.ripe(p.species)
  }

  /** The group a harvest takes: every harvestable plant of the species joined to it side by side. */
  group(start: number): number[] {
    const species = this.cells[start]!.plant!.species
    const out: number[] = []
    const seen = new Set([start])
    const q = [start]
    while (q.length) {
      const i = q.pop()!
      out.push(i)
      for (const n of this.nbrs(i)) {
        if (seen.has(n) || this.cells[n]!.plant?.species !== species || !this.harvestable(n)) continue
        seen.add(n)
        q.push(n)
      }
    }
    return out
  }

  /** What harvesting a group gives, and the multiplier its size earns. */
  worth(group: readonly number[]): { mana: number; multiplier: number } {
    let shares = 0
    for (const i of group) {
      const p = this.cells[i]!.plant!
      shares += this.species(p.species).mana * (p.enchanted ? 2 : 1)
    }
    const multiplier = Math.min(this.data.settings.harvestMax, 1 + this.data.settings.harvestStep * (group.length - 1))
    return { mana: multiplier * shares, multiplier }
  }

  /** Water ticks a plant loses in a tick: twice as many while pollinating, and each weed beside it takes its damage. */
  drain(i: number): number {
    let d = this.cells[i]!.plant!.poll ? 2 : 1
    for (const n of this.nbrs(i)) {
      const w = this.cells[n]!.weed
      if (w) d += this.data.weeds.get(w.type)!.damage
    }
    return d
  }

  /** The share of a meal a pest eats in a tick. */
  mealPerTick(type: string, p: Plant): number {
    const hard = this.species(p.species).hardiness * (p.poll ? 0.5 : 1)
    return this.data.pests.get(type)!.strength / (this.data.settings.eatSeconds * hard * TPS)
  }

  // ---- a tick ----------------------------------------------------------------------------------------------------

  step() {
    if (this.over) return
    this.tick++
    const mult = this.defenceRuns() ? this.tierDef.defenceMultiplier : 1
    this.weeds(mult)
    this.arrivals(mult)
    this.eat()
    this.plants()
    this.pollinations()
    this.defences()
  }

  private weeds(mult: number) {
    const def = this.tierDef
    if (!def.weeds.size) return
    const counted = Math.min(this.cells.length, this.data.settings.weedTilesCap)
    this.weedAcc += (counted / 100 / (def.weedInterval * TPS)) * mult
    while (this.weedAcc >= 1) {
      this.weedAcc -= 1
      const free: number[] = []
      for (let i = 0; i < this.cells.length; i++) if (this.free(i)) free.push(i)
      const at = this.rng.pick(free)
      if (at !== undefined) this.newWeed(at, this.rng.pickWeighted(def.weeds)!)
    }
    for (let i = 0; i < this.cells.length; i++) {
      const c = this.cells[i]!
      if (!c.weed || c.weedNext > this.tick) continue
      const type = c.weed.type
      c.weedNext += secs(this.data.weeds.get(type)!.fertility)
      const to = this.rng.pick(this.nbrs(i).filter((n) => this.free(n)))
      if (to !== undefined) this.newWeed(to, type)
    }
  }

  private newWeed(i: number, type: string) {
    this.putWeed(i, type)
    this.happened.push({ tick: this.tick, what: 'weed', at: i, id: type })
  }

  private arrivals(mult: number) {
    const def = this.tierDef
    if (!def.pests.size) return
    this.pestAcc += mult / (def.pestInterval * TPS)
    while (this.pestAcc >= 1) {
      this.pestAcc -= 1
      const type = this.rng.pickWeighted(def.pests)!
      const pt = this.data.pests.get(type)!
      if (this.pests.filter((p) => !p.gone).length + pt.group > def.pestCap) continue
      const edge: number[] = []
      this.cells.forEach((c, i) => {
        if (c.edge && !c.rock && !c.obstacle) edge.push(i)
      })
      const at = this.rng.pick(edge)
      if (at === undefined) continue
      for (let k = 0; k < pt.group; k++) this.addPest(type, this.at(at))
    }
  }

  private addPest(type: string, at: At) {
    const pt = this.data.pests.get(type)
    if (!pt) throw new Error(`no pest ${type}`)
    // two draws for its name, as the mod makes one
    this.rng.nextLong()
    this.rng.nextLong()
    this.pests.push({ type, x: at.x, z: at.z, health: pt.health, under: pt.movement === 'burrowing', eating: null, meal: 0, gone: false })
  }

  private leftMeal(p: Pest) {
    p.eating = null
    p.meal = 0
    p.under = this.data.pests.get(p.type)!.movement === 'burrowing'
  }

  private eat() {
    for (const p of this.pests) {
      if (p.gone || p.eating === null) continue
      const plant = this.cells[p.eating]!.plant
      if (!plant) {
        this.leftMeal(p)
        continue
      }
      const at = p.eating
      const meal = p.meal + this.mealPerTick(p.type, plant)
      if (meal >= 1 - 1e-9) {
        this.leftMeal(p)
        this.kill(at, 'eaten')
      } else {
        p.meal = meal
      }
    }
  }

  private plants() {
    for (let i = 0; i < this.cells.length; i++) {
      const p = this.cells[i]!.plant
      if (!p) continue
      if (!p.dry) {
        p.water -= this.drain(i)
        if (p.water <= 0) {
          p.water = 0
          p.dry = true
          p.dryTicks = 0
          this.happened.push({ tick: this.tick, what: 'dry', at: i, id: p.species })
        }
      } else {
        p.dryTicks++
        if (p.dryTicks >= secs(this.species(p.species).wilt)) {
          this.kill(i, 'died')
          continue
        }
      }
      if (!p.dry && !p.poll) {
        const ripe = this.ripe(p.species)
        if (p.prog < ripe && p.prog + 1 >= ripe) this.happened.push({ tick: this.tick, what: 'grown', at: i, id: p.species })
        p.prog = Math.min(ripe, p.prog + 1)
      }
    }
  }

  private pollinations() {
    for (const p of [...this.polls]) {
      const a = this.cells[p.a]!.plant!
      const b = this.cells[p.b]!.plant!
      if (!a.dry && !b.dry) p.left--
      if (p.left > 0) continue
      this.polls = this.polls.filter((o) => o !== p)
      a.poll = null
      b.poll = null
      this.addSeed(p.child, true, p.round, 1)
      this.happened.push({ tick: this.tick, what: 'bred', at: p.a, id: p.child })
    }
  }

  private defences() {
    let won = false
    this.cells.forEach((c, i) => {
      const p = c.plant
      if (!p?.defended || p.prog < this.ripe(p.species)) return
      p.defended = false
      this.grown.add(p.species)
      this.bestRound = Math.max(this.bestRound, p.round)
      if (p.round >= this.tierDef.rounds) {
        won = true
        this.happened.push({ tick: this.tick, what: 'won', at: i, id: p.species })
      }
    })
    if (!won) return
    this.won = true
    this.over = true
    for (const c of this.cells) {
      c.weed = null
      if (c.plant) c.plant.poll = null
    }
    for (const p of this.pests) p.gone = true
    this.polls = []
  }

  // ---- acts ------------------------------------------------------------------------------------------------------

  /** Null when it was done; else why not, by the mod's own key. */
  act(act: Act): string | null {
    // the world's side, which the rules hear of and never refuse
    if (act.do === 'pest') return this.addPest(act.type, act), null
    if (act.do === 'eat' || act.do === 'leave') return this.report(act), null
    if (this.over) return 'trellis.refuse.over'
    if (this.touchedTick !== this.tick) {
      this.touched.clear()
      this.touchedTick = this.tick
    }
    const tiles = tilesOf(act)
    for (const t of tiles) {
      if (!this.inside(t)) return 'trellis.refuse.outside'
      if (this.touched.has(this.index(t))) return 'trellis.refuse.busy'
    }
    const no = this.apply(act)
    if (no === null) for (const t of tiles) this.touched.add(this.index(t))
    return no
  }

  private apply(act: Exclude<Act, { do: 'pest' | 'eat' | 'leave' }>): string | null {
    switch (act.do) {
      case 'use':
        return this.use(act.mode, this.index(act))
      case 'brush':
        return this.brush(act.a, act.b)
      case 'trowel':
        return this.trowel(this.index(act.from), this.index(act.to))
      case 'plant':
        return this.plant(this.index(act), act.species, act.bred)
      case 'buy':
        return this.buy(act.what, act.mode)
      case 'hit':
        return this.hit(this.pests[act.pest])
    }
  }

  private report(act: Extract<Act, { do: 'eat' | 'leave' }>) {
    const p = this.pests[act.pest]
    if (!p || p.gone || this.over) return
    if (act.do === 'leave') {
      p.eating = null
      p.meal = 0
      return
    }
    if (!this.inside(act)) return
    const i = this.index(act)
    if (!this.cells[i]!.plant || p.eating === i) return
    p.under = false
    p.eating = i
    p.meal = 0
  }

  private use(mode: Mode, i: number): string | null {
    const c = this.cells[i]!
    const p = c.plant
    switch (mode) {
      case 'mattock':
        if (c.rock) {
          if (!this.spend(0)) return 'trellis.refuse.no_charge'
          c.rock--
          return null
        }
        if (c.edge) return 'trellis.refuse.edge'
        if (!this.free(i) || c.tilled) return 'trellis.refuse.mattock'
        if (!this.spend(0)) return 'trellis.refuse.no_charge'
        c.tilled = true
        return null
      case 'watering_can': {
        if (!p) return 'trellis.refuse.can'
        if (!this.spend(1)) return 'trellis.refuse.no_charge'
        const ripe = this.ripe(p.species)
        if (p.dry) {
          p.dry = false
          p.dryTicks = 0
        } else if (!p.magical && !p.poll && p.prog < ripe) {
          p.prog = Math.min(ripe, p.prog + secs(this.data.settings.waterBoost))
        }
        p.water = secs(this.species(p.species).water)
        return null
      }
      case 'scythe':
        if (!p && !c.grass && !c.weed) return 'trellis.refuse.scythe'
        if (!this.spend(2)) return 'trellis.refuse.no_charge'
        if (p) this.kill(i)
        else if (c.grass) c.grass--
        else if (c.weed!.health > 1) c.weed!.health--
        else c.weed = null
        return null
      case 'fist': {
        if (!this.harvestable(i)) return 'trellis.refuse.harvest'
        const group = this.group(i)
        const gain = this.worth(group).mana
        for (const n of group) this.cells[n]!.plant!.prog = 0
        this.mana += gain
        this.happened.push({ tick: this.tick, what: 'harvest', at: i, id: p!.species, mana: gain })
        return null
      }
    }
  }

  private brush(ta: At, tb: At): string | null {
    const ia = this.index(ta)
    const ib = this.index(tb)
    const a = this.cells[ia]!.plant
    const b = this.cells[ib]!.plant
    if (!a || !b) return 'trellis.refuse.brush.plants'
    if (this.cells[ia]!.edge || this.cells[ib]!.edge || Math.abs(ta.x - tb.x) + Math.abs(ta.z - tb.z) !== 1) return 'trellis.refuse.brush.adjacent'
    const child = childOf(this.data, a.species, b.species)
    if (child === undefined) return 'trellis.refuse.brush.no_child'
    if (!this.harvestable(ia) || !this.harvestable(ib)) return 'trellis.refuse.brush.ready'
    if (!this.pay(this.brushPrice(child))) return 'trellis.refuse.mana'
    const p: Poll = { a: ia, b: ib, child, round: Math.max(a.round, b.round) + 1, left: this.brushTicks(a.species, b.species) }
    a.poll = p
    b.poll = p
    this.polls.push(p)
    return null
  }

  brushPrice(child: string): number {
    return this.data.settings.prices.brushPerDifficulty * this.species(child).difficulty
  }

  /** The mean of the two parents' fertility. */
  brushTicks(a: string, b: string): number {
    return Math.round(((this.species(a).fertility + this.species(b).fertility) / 2) * TPS)
  }

  private plant(i: number, species: string, bred: boolean): string | null {
    const c = this.cells[i]!
    if (c.edge) return 'trellis.refuse.edge'
    if (!c.tilled || !this.free(i)) return 'trellis.refuse.plant.tile'
    let seed: Seed | undefined
    for (const s of this.hand) {
      if (s.species !== species || s.bred !== bred || s.count <= 0) continue
      if (!seed || (bred ? s.round > seed.round : s.round < seed.round)) seed = s
    }
    if (!seed) return 'trellis.refuse.plant.seed'
    if (--seed.count <= 0) this.hand = this.hand.filter((s) => s !== seed)
    const p = this.put(i, species, { bred, round: seed.round })
    p.defended = bred
    return null
  }

  private trowel(a: number, b: number): string | null {
    if (!this.mechanics.has('trowel')) return 'trellis.refuse.tier'
    if (this.trowelUses <= 0) return 'trellis.refuse.trowel.none'
    const p = this.cells[a]!.plant
    if (!p) return 'trellis.refuse.trowel.plant'
    if (p.poll) return 'trellis.refuse.trowel.pollinating'
    const to = this.cells[b]!
    if (to.edge) return 'trellis.refuse.edge'
    if (!to.tilled || !this.free(b)) return 'trellis.refuse.plant.tile'
    this.trowelUses--
    this.cells[a]!.plant = null
    this.cells[a]!.tilled = true
    to.plant = p
    for (const q of this.pests) if (!q.gone && q.eating === a) this.leftMeal(q)
    return null
  }

  private buy(what: 'summon' | 'raise' | 'spare' | 'trowel', mode: Mode | undefined): string | null {
    const prices = this.data.settings.prices
    const charge = mode === undefined || mode === 'fist' ? undefined : this.charges[chargeIndex(mode)]
    switch (what) {
      case 'summon':
        if (!this.pay(prices.summon)) return 'trellis.refuse.mana'
        this.addSeed(this.summonPick(), false, 0, 1)
        return null
      case 'raise':
        if (!charge) return 'trellis.refuse.mode'
        if (charge.cap >= this.data.settings.maxCap) return 'trellis.refuse.raise.max'
        if (!this.pay(prices.raise * (charge.raises + 1))) return 'trellis.refuse.mana'
        charge.cap++
        charge.raises++
        return null
      case 'spare':
        if (!this.mechanics.has('spares')) return 'trellis.refuse.tier'
        if (!charge) return 'trellis.refuse.mode'
        if (this.regular(charge) + charge.spares > 0) return 'trellis.refuse.spare.have'
        if (!this.pay(prices.spare)) return 'trellis.refuse.mana'
        charge.spares++
        return null
      case 'trowel':
        if (!this.mechanics.has('trowel')) return 'trellis.refuse.tier'
        if (!this.pay(prices.trowel)) return 'trellis.refuse.mana'
        this.trowelUses += prices.trowelUses
        return null
    }
  }

  /** One of the four brought species, the easier the likelier. */
  private summonPick(): string {
    let total = 0
    for (const s of this.four) total += 1 / this.species(s).difficulty
    let r = this.rng.nextDouble() * total
    for (const s of this.four) {
      r -= 1 / this.species(s).difficulty
      if (r < 0) return s
    }
    return this.four.at(-1)!
  }

  private hit(p: Pest | undefined): string | null {
    if (!p || p.gone) return 'trellis.refuse.pest.none'
    if (p.under) return 'trellis.refuse.pest.under'
    if (p.health <= 1) p.gone = true
    else p.health--
    return null
  }

  // ---- shared helpers --------------------------------------------------------------------------------------------

  /** A plant removed: its pollination ends with no seed, its defence with no loss. */
  private kill(i: number, how?: 'died' | 'eaten') {
    const c = this.cells[i]!
    const p = c.plant
    if (!p) return
    if (how) this.happened.push({ tick: this.tick, what: how, at: i, id: p.species })
    if (p.poll) {
      const poll = p.poll
      this.polls = this.polls.filter((o) => o !== poll)
      for (const n of [poll.a, poll.b]) if (this.cells[n]!.plant) this.cells[n]!.plant!.poll = null
    }
    c.plant = null
    c.tilled = true
    for (const q of this.pests) if (!q.gone && q.eating === i) this.leftMeal(q)
  }

  private spend(k: number): boolean {
    const c = this.charges[k]!
    if (this.regular(c) > 0) {
      c.due.push(this.tick + secs(this.data.settings.refill))
      return true
    }
    if (c.spares > 0) {
      c.spares--
      return true
    }
    return false
  }

  private pay(price: number): boolean {
    if (this.mana + MANA_HAIR < price) return false
    this.mana = Math.max(0, this.mana - price)
    return true
  }

  private addSeed(species: string, bred: boolean, round: number, count: number) {
    const s = this.hand.find((h) => h.species === species && h.bred === bred && h.round === round)
    if (s) s.count += count
    else this.hand.push({ species, bred, round, count })
    this.sortHand()
  }

  private sortHand() {
    this.hand.sort((a, b) => byText(a.species, b.species) || Number(a.bred) - Number(b.bred) || a.round - b.round)
  }
}

export const secs = (seconds: number) => Math.round(seconds * TPS)

/** What a plant leaves when it is taken up after its garden (Leaves.java): seeds, and whether its species' `produce` too. */
export const leaves = (stage: number) => (stage < 3 ? { seeds: 1, produce: false } : { seeds: 2, produce: true })

function chargeIndex(mode: Mode): number {
  return mode === 'mattock' ? 0 : mode === 'watering_can' ? 1 : 2
}

function tilesOf(act: Act): At[] {
  switch (act.do) {
    case 'use':
    case 'plant':
      return [act]
    case 'brush':
      return [act.a, act.b]
    case 'trowel':
      return [act.from, act.to]
    default:
      return []
  }
}
