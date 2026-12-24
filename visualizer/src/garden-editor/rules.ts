// The garden's rules in the browser: Trellis's own, line for line where it matters, from
// suite/trellis/src/main/java/dev/acemagex/trellis/core/rules/GardenSession.java (with Rng.java, Defs.java,
// GardenData.java). The names are the same, so the two can be read side by side.
//
// This is a copy, and copies drift. What keeps it honest: suite/trellis/src/test/resources/preview/garden.json holds
// gardens played by the mod's own code. The mod's PreviewGardensTest fails when the mod no longer plays them so, and
// `node tools/test-editors.js` (part of tools/verify.js) fails when this file does not. Change a rule in the mod,
// record the cases again, then change it here.
//
// Left out, because no plot in the preview needs it: the board generator, rocks and grass, the mattock, the trowel,
// purchases, the checkpoint, and pests arriving and walking (their way is the game's path finding). A pest that has reached its plant
// eats here as it does there.
//
// Plain TypeScript with no imports from npm: Node runs it as it is.

export const TPS = 20
/** Harvests add fractions, and a double can end this little under the whole number it stands for. */
const MANA_HAIR = 1e-9

// ---- the data (Defs.java, GardenData.java) ------------------------------------------------------------------

export interface Species {
  id: string
  tier: number
  difficulty: number
  plot: number
  water: number
  growth: number
  hardiness: number
  fertility: number
  mana: number
  wilt: number
  model: string
  produce: string
}
export interface WeedType {
  id: string
  grade: string
  fertility: number
  health: number
  damage: number
  model: string
}
export interface PestType {
  id: string
  grade: string
  movement: string
  speed: number
  health: number
  strength: number
  pattern: string
  group: number
  model: string
}
export interface TierDef {
  tier: number
  introduces: string[]
  timer: number
  rounds: number
  weeds: ReadonlyMap<string, number>
  weedInterval: number
  pests: ReadonlyMap<string, number>
  pestInterval: number
  pestCap: number
  defenceMultiplier: number
}
export interface Prices {
  summon: number
  raise: number
  spare: number
  trowel: number
  trowelUses: number
  brushPerDifficulty: number
}
export interface Settings {
  startMana: number
  startSeeds: number
  party: number
  /** Mattock, watering can, scythe. */
  caps: readonly [number, number, number]
  refill: number
  maxCap: number
  waterBoost: number
  prices: Prices
  harvestStep: number
  harvestMax: number
  eatSeconds: number
  weedTilesCap: number
}
export const DEFAULT_SETTINGS: Settings = {
  startMana: 10,
  startSeeds: 2,
  party: 4,
  caps: [3, 4, 3],
  refill: 15,
  maxCap: 8,
  waterBoost: 5,
  prices: { summon: 8, raise: 10, spare: 4, trowel: 12, trowelUses: 3, brushPerDifficulty: 6 },
  harvestStep: 0.25,
  harvestMax: 3,
  eatSeconds: 8,
  weedTilesCap: 196,
}

export interface Pair {
  a: string
  b: string
  child: string
}
export interface GardenData {
  /** Sorted by ID, as the mod's TreeMap is. */
  species: ReadonlyMap<string, Species>
  pairs: readonly Pair[]
  pests: ReadonlyMap<string, PestType>
  weeds: ReadonlyMap<string, WeedType>
  tiers: ReadonlyMap<number, TierDef>
  settings: Settings
}

export const pairKey = (a: string, b: string) => (a <= b ? `${a}|${b}` : `${b}|${a}`)

/** The child two species give, or undefined. */
export function childOf(data: GardenData, a: string, b: string): string | undefined {
  const key = pairKey(a, b)
  // a later pair of the same two would win in the mod's map; the readers refuse one, so there is none
  return data.pairs.find((p) => pairKey(p.a, p.b) === key)?.child
}

// ---- the board's random source (Rng.java): SplitMix64 on one long ---------------------------------------------

const U64 = (1n << 64n) - 1n
export class Rng {
  state: bigint
  constructor(state: bigint) {
    this.state = state & U64
  }
  /** The next long, as the 64 bits it is. */
  private next(): bigint {
    this.state = (this.state + 0x9e3779b97f4a7c15n) & U64
    let z = this.state
    z = ((z ^ (z >> 30n)) * 0xbf58476d1ce4e5b9n) & U64
    z = ((z ^ (z >> 27n)) * 0x94d049bb133111ebn) & U64
    return z ^ (z >> 31n)
  }
  nextInt(bound: number): number {
    const n = BigInt(bound)
    return Number(((BigInt.asIntN(64, this.next()) % n) + n) % n)
  }
  pick<T>(from: readonly T[]): T | undefined {
    return from.length === 0 ? undefined : from[this.nextInt(from.length)]
  }
  /** `weights` must be sorted by key. */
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

// ---- what is kept -----------------------------------------------------------------------------------------------

export interface Seed {
  species: string
  bred: boolean
  round: number
}
export interface Poll {
  a: number
  b: number
  child: string
  left: number
  round: number
}
export interface Plant {
  species: string
  /** Growth ticks, 0 to `ripe`. */
  prog: number
  /** Water ticks left. */
  water: number
  dryTicks: number
  dry: boolean
  enchanted: boolean
  magical: boolean
  round: number
  defended: boolean
  poll: Poll | null
}
export interface Weed {
  type: string
  health: number
  /** The tick it spreads next. */
  next: number
}
export interface Cell {
  /** The outermost ring: nothing is planted there. Every other tile of a preview is tilled. */
  edge: boolean
  ring: boolean
  weed: Weed | null
  plant: Plant | null
}
export interface Pest {
  type: string
  /** The tile it eats at, or null. */
  eating: number | null
  /** The share of the meal eaten so far. */
  meal: number
}
/** What the rules of one moment are asked of: a running session, or a moment kept of one. */
export interface Board {
  data: GardenData
  width: number
  depth: number
  tick: number
  cells: Cell[]
  pests: Pest[]
}

// ---- the rules of one moment --------------------------------------------------------------------------------------

export const secs = (seconds: number) => Math.round(seconds * TPS)

export function neighbours(b: Pick<Board, 'width' | 'depth'>, i: number): number[] {
  const x = i % b.width
  const z = Math.floor(i / b.width)
  const out: number[] = []
  if (x > 0) out.push(i - 1)
  if (x < b.width - 1) out.push(i + 1)
  if (z > 0) out.push(i - b.width)
  if (z < b.depth - 1) out.push(i + b.width)
  return out
}

const speciesOf = (data: GardenData, id: string): Species => {
  const s = data.species.get(id)
  if (!s) throw new Error(`no species ${id}`)
  return s
}

/** Growth ticks to fully grown: three steps. */
export const ripe = (data: GardenData, species: string) => 3 * secs(speciesOf(data, species).growth)

export function stageOf(data: GardenData, p: Plant): number {
  return Math.min(3, Math.floor(p.prog / Math.max(1, secs(speciesOf(data, p.species).growth))))
}

/** Water ticks a plant loses in a tick: doubled while pollinating, plus each adjacent weed's damage. */
export function drain(b: Board, i: number): number {
  const p = b.cells[i].plant
  let d = p?.poll ? 2 : 1
  for (const n of neighbours(b, i)) {
    const w = b.cells[n].weed
    if (w) d += b.data.weeds.get(w.type)!.damage
  }
  return d
}

export function harvestable(b: Board, i: number): boolean {
  const p = b.cells[i].plant
  return p !== null && !p.dry && p.poll === null && !p.defended && p.prog >= ripe(b.data, p.species)
}

/** The group a harvest takes: every harvestable plant of the species joined to it, side by side. */
export function group(b: Board, start: number): number[] {
  const species = b.cells[start].plant!.species
  const out: number[] = []
  const seen = new Set([start])
  const queue = [start]
  while (queue.length > 0) {
    const i = queue.pop()!
    out.push(i)
    for (const n of neighbours(b, i)) {
      if (seen.has(n) || b.cells[n].plant?.species !== species || !harvestable(b, n)) continue
      seen.add(n)
      queue.push(n)
    }
  }
  return out
}

/** What a group's size multiplies its mana by. */
export const groupMultiplier = (s: Settings, size: number) => Math.min(s.harvestMax, 1 + s.harvestStep * (size - 1))

/** The mana a group gives: its multiplier times the sum of each plant's mana, an enchanted plant's twice. */
export function harvestGain(b: Board, members: readonly number[]): number {
  let shares = 0
  for (const i of members) {
    const p = b.cells[i].plant!
    shares += speciesOf(b.data, p.species).mana * (p.enchanted ? 2 : 1)
  }
  return groupMultiplier(b.data.settings, members.length) * shares
}

/** The share of a meal a pest eats in a tick: hardiness halved while the plant pollinates. */
export function mealPerTick(data: GardenData, pest: Pest, plant: Plant): number {
  const hard = speciesOf(data, plant.species).hardiness * (plant.poll ? 0.5 : 1)
  return data.pests.get(pest.type)!.strength / (data.settings.eatSeconds * hard * TPS)
}

/** Ticks a pollination of these two takes. */
export const pollTicks = (data: GardenData, a: string, b: string) => Math.round(((speciesOf(data, a).fertility + speciesOf(data, b).fertility) / 2) * TPS)

export const brushPrice = (data: GardenData, child: string) => data.settings.prices.brushPerDifficulty * speciesOf(data, child).difficulty

/** What a plant leaves when it is broken by hand after the garden (TileBlocks.Plant.getDrops). */
export function leaves(data: GardenData, p: Plant): { seeds: number; produce: string } {
  return stageOf(data, p) < 3 ? { seeds: 1, produce: '' } : { seeds: 2, produce: speciesOf(data, p.species).produce }
}

// ---- a session ------------------------------------------------------------------------------------------------------

/** Why a plant is gone. The mod does not say; the preview tells the author. */
export type Lost = 'wilted' | 'eaten' | 'cut'

export interface Watcher {
  /** A tile's shown state changed (GardenHost.place). */
  place?(i: number): void
  lost?(i: number, species: string, why: Lost): void
  /** A pollination ended and gave its seed. */
  seed?(p: Poll): void
  /** The garden is won: the species it unlocks (GardenHost.win), told before the board is cleared. */
  won?(species: string[]): void
}

export interface SessionSetup {
  data: GardenData
  tier: TierDef
  width: number
  depth: number
  seed: bigint
}

interface Charge {
  cap: number
  due: number[]
}
/** The tools a preview uses, by the place of their charges in `Settings.caps`. */
export const CAN = 1
export const SCYTHE = 2
export type Mode = 'watering_can' | 'scythe' | 'fist'

const REFUSE = (why: string) => `trellis.refuse.${why}`

export class GardenSession implements Board {
  readonly data: GardenData
  readonly tier: TierDef
  readonly width: number
  readonly depth: number
  readonly cells: Cell[]
  readonly rng: Rng
  readonly charges: Charge[]
  readonly hand: { seed: Seed; count: number }[] = []
  pests: Pest[] = []
  polls: Poll[] = []
  readonly grown = new Set<string>()
  /** What a win unlocked, once it is won. */
  won: string[] | null = null
  tick = 0
  mana: number
  weedAcc = 0
  bestRound = 0
  over = false
  watcher: Watcher = {}
  private readonly shown: string[]
  private readonly touched = new Set<number>()
  private touchedTick = -1

  /** An empty board, tilled inside its edge. */
  constructor(o: SessionSetup) {
    // Pests come and walk by the game's own path finding, which is not here: a tier that sends them is not played.
    if (o.tier.pests.size > 0) throw new Error('the preview plays no tier that sends pests by itself')
    this.data = o.data
    this.tier = o.tier
    this.width = o.width
    this.depth = o.depth
    this.rng = new Rng(o.seed)
    this.mana = o.data.settings.startMana
    this.charges = o.data.settings.caps.map((cap) => ({ cap, due: [] }))
    this.cells = Array.from({ length: o.width * o.depth }, (_, i) => {
      const x = i % o.width
      const z = Math.floor(i / o.width)
      const edge = x === 0 || z === 0 || x === o.width - 1 || z === o.depth - 1
      return { edge, ring: false, weed: null, plant: null }
    })
    this.shown = this.cells.map((_, i) => this.state(i))
  }

  // ---- a tick

  /** One tick of the simulation's time. */
  step(): void {
    if (this.over) return
    this.tick++
    const mult = this.defenceRuns() ? this.tier.defenceMultiplier : 1
    this.weeds(mult)
    this.eat()
    this.plants()
    this.pollinations()
    this.defences()
  }

  defenceRuns(): boolean {
    return this.cells.some((c) => c.plant?.defended)
  }

  private empty(i: number): boolean {
    return this.cells[i].weed === null && this.cells[i].plant === null
  }

  private weeds(mult: number): void {
    if (this.tier.weeds.size === 0) return
    const counted = Math.min(this.cells.length, this.data.settings.weedTilesCap)
    this.weedAcc += (counted / 100 / (this.tier.weedInterval * TPS)) * mult
    while (this.weedAcc >= 1) {
      this.weedAcc -= 1
      const empty: number[] = []
      for (let i = 0; i < this.cells.length; i++) if (this.empty(i)) empty.push(i)
      const at = this.rng.pick(empty)
      if (at !== undefined) this.newWeed(at, this.rng.pickWeighted(this.tier.weeds)!)
    }
    for (let i = 0; i < this.cells.length; i++) {
      const w = this.cells[i].weed
      if (w === null || w.next > this.tick) continue
      w.next += secs(this.data.weeds.get(w.type)!.fertility)
      const to = this.rng.pick(neighbours(this, i).filter((n) => this.empty(n)))
      if (to !== undefined) this.newWeed(to, w.type)
    }
  }

  newWeed(i: number, type: string): void {
    const t = this.data.weeds.get(type)!
    this.cells[i].weed = { type, health: t.health, next: this.tick + secs(t.fertility) }
    this.sync(i)
  }

  private eat(): void {
    for (const p of [...this.pests]) {
      if (p.eating === null) continue
      const plant = this.cells[p.eating].plant
      if (plant === null) {
        leftMeal(p)
        continue
      }
      const meal = p.meal + mealPerTick(this.data, p, plant)
      if (meal >= 1 - 1e-9) {
        const at = p.eating
        leftMeal(p)
        this.kill(at, 'eaten')
      } else {
        p.meal = meal
      }
    }
  }

  private plants(): void {
    for (let i = 0; i < this.cells.length; i++) {
      const p = this.cells[i].plant
      if (p === null) continue
      if (!p.dry) {
        p.water -= drain(this, i)
        if (p.water <= 0) {
          p.water = 0
          p.dry = true
          p.dryTicks = 0
        }
      } else {
        p.dryTicks++
        if (p.dryTicks >= secs(speciesOf(this.data, p.species).wilt)) {
          this.kill(i, 'wilted')
          continue
        }
      }
      if (!p.dry && p.poll === null) p.prog = Math.min(ripe(this.data, p.species), p.prog + 1)
      this.sync(i)
    }
  }

  private pollinations(): void {
    for (const p of [...this.polls]) {
      const a = this.cells[p.a].plant!
      const b = this.cells[p.b].plant!
      if (!a.dry && !b.dry) p.left--
      if (p.left <= 0) {
        this.polls = this.polls.filter((q) => q !== p)
        a.poll = null
        b.poll = null
        this.give({ species: p.child, bred: true, round: p.round }, 1)
        this.sync(p.a)
        this.sync(p.b)
        this.watcher.seed?.(p)
      }
    }
  }

  /** Every plant grown under defence this tick is counted before a win is told, so a win unlocks them all. */
  private defences(): void {
    let won = false
    for (let i = 0; i < this.cells.length; i++) {
      const p = this.cells[i].plant
      if (p === null || !p.defended || p.prog < ripe(this.data, p.species)) continue
      p.defended = false
      this.grown.add(p.species)
      this.bestRound = Math.max(this.bestRound, p.round)
      this.sync(i)
      if (p.round >= this.tier.rounds) won = true
    }
    if (!won) return
    this.won = [...this.grown].sort()
    this.watcher.won?.(this.won)
    this.end()
  }

  /** Ends the garden: weeds and pests go, a pollination still running ends with no seed. */
  end(): void {
    if (this.over) return
    this.over = true
    this.cells.forEach((c, i) => {
      if (c.weed === null) return
      c.weed = null
      this.sync(i)
    })
    this.pests = []
    for (const p of this.polls) this.freeParents(p)
    this.polls = []
  }

  // ---- acts: each returns null when it was done, or the reason it was refused (nothing spent)

  private claim(tiles: readonly number[], act: () => string | null): string | null {
    if (this.over) return REFUSE('over')
    if (this.touchedTick !== this.tick) {
      this.touched.clear()
      this.touchedTick = this.tick
    }
    if (tiles.some((t) => this.touched.has(t))) return REFUSE('busy')
    const no = act()
    if (no === null) for (const t of tiles) this.touched.add(t)
    return no
  }

  use(mode: Mode, i: number): string | null {
    return this.claim([i], () => {
      const c = this.cells[i]
      if (mode === 'watering_can') {
        const p = c.plant
        if (p === null) return REFUSE('can')
        if (!this.spend(CAN)) return REFUSE('no_charge')
        if (p.dry) {
          p.dry = false
          p.dryTicks = 0
        } else if (!p.magical && p.poll === null && p.prog < ripe(this.data, p.species)) {
          p.prog = Math.min(ripe(this.data, p.species), p.prog + secs(this.data.settings.waterBoost))
        }
        p.water = secs(speciesOf(this.data, p.species).water)
        this.sync(i)
        return null
      }
      if (mode === 'scythe') {
        if (c.plant !== null) {
          if (!this.spend(SCYTHE)) return REFUSE('no_charge')
          this.kill(i, 'cut')
          return null
        }
        if (c.weed !== null) {
          if (!this.spend(SCYTHE)) return REFUSE('no_charge')
          if (c.weed.health > 1) c.weed.health--
          else c.weed = null
          this.sync(i)
          return null
        }
        return REFUSE('scythe')
      }
      if (!harvestable(this, i)) return REFUSE('harvest')
      this.harvest(i)
      return null
    })
  }

  private harvest(start: number): void {
    const members = group(this, start)
    const gain = harvestGain(this, members)
    for (const i of members) {
      this.cells[i].plant!.prog = 0
      this.sync(i)
    }
    this.mana += gain
  }

  brush(ia: number, ib: number): string | null {
    return this.claim([ia, ib], () => {
      const a = this.cells[ia].plant
      const b = this.cells[ib].plant
      if (a === null || b === null) return REFUSE('brush.plants')
      if (this.cells[ia].edge || this.cells[ib].edge || !neighbours(this, ia).includes(ib)) return REFUSE('brush.adjacent')
      const child = childOf(this.data, a.species, b.species)
      if (child === undefined) return REFUSE('brush.no_child')
      if (!harvestable(this, ia) || !harvestable(this, ib)) return REFUSE('brush.ready')
      if (!this.pay(brushPrice(this.data, child))) return REFUSE('mana')
      const p: Poll = { a: ia, b: ib, child, round: Math.max(a.round, b.round) + 1, left: pollTicks(this.data, a.species, b.species) }
      a.poll = p
      b.poll = p
      this.polls.push(p)
      this.sync(ia)
      this.sync(ib)
      return null
    })
  }

  /** Plants a seed from the hand: a bred one of the highest round, a brought one of the lowest. */
  plant(i: number, species: string, bred: boolean): string | null {
    return this.claim([i], () => {
      const c = this.cells[i]
      if (c.edge) return REFUSE('edge')
      if (!this.empty(i)) return REFUSE('plant.tile')
      let from: { seed: Seed; count: number } | undefined
      for (const h of this.hand) {
        if (h.seed.species !== species || h.seed.bred !== bred || h.count <= 0) continue
        if (!from || (bred ? h.seed.round > from.seed.round : h.seed.round < from.seed.round)) from = h
      }
      if (!from) return REFUSE('plant.seed')
      this.give(from.seed, -1)
      c.plant = {
        species,
        prog: 0,
        water: secs(speciesOf(this.data, species).water),
        dryTicks: 0,
        dry: false,
        enchanted: c.ring,
        magical: bred,
        round: from.seed.round,
        defended: bred,
        poll: null,
      }
      this.sync(i)
      return null
    })
  }

  /** A pest has reached this plant and starts to eat it (PestState.Report.Eating). */
  pestEats(type: string, i: number): void {
    if (this.over || this.cells[i].plant === null) return
    this.pests.push({ type, eating: i, meal: 0 })
  }

  // ---- shared helpers

  give(seed: Seed, count: number): void {
    const had = this.hand.find((h) => h.seed.species === seed.species && h.seed.bred === seed.bred && h.seed.round === seed.round)
    if (had) had.count += count
    else this.hand.push({ seed, count })
    if (had && had.count <= 0) this.hand.splice(this.hand.indexOf(had), 1)
  }

  /** Charges of a tool ready now. */
  available(mode: number): number {
    const c = this.charges[mode]
    c.due = c.due.filter((t) => t > this.tick)
    return Math.max(0, c.cap - c.due.length)
  }

  private spend(mode: number): boolean {
    if (this.available(mode) <= 0) return false
    this.charges[mode].due.push(this.tick + secs(this.data.settings.refill))
    return true
  }

  private pay(price: number): boolean {
    if (this.mana + MANA_HAIR < price) return false
    this.mana = Math.max(0, this.mana - price)
    return true
  }

  private freeParents(p: Poll): void {
    for (const t of [p.a, p.b]) {
      const o = this.cells[t].plant
      if (o === null) continue
      o.poll = null
      this.sync(t)
    }
  }

  private kill(i: number, why: Lost): void {
    const p = this.cells[i].plant
    if (p === null) return
    if (p.poll !== null) {
      const poll = p.poll
      this.polls = this.polls.filter((q) => q !== poll)
      this.freeParents(poll)
    }
    this.cells[i].plant = null
    for (const q of this.pests) if (q.eating === i) leftMeal(q)
    this.sync(i)
    this.watcher.lost?.(i, p.species, why)
  }

  /** A tile's shown state in words: the ground, then what stands on it (TileState). */
  state(i: number): string {
    const c = this.cells[i]
    const out = [c.edge ? 'edge' : 'tilled']
    if (c.ring) out.push('ring')
    if (c.plant !== null) {
      const p = c.plant
      out.push('plant', p.species, String(stageOf(this.data, p)))
      if (p.dry) out.push('dry')
      if (p.poll !== null) out.push('pollinating')
      if (p.enchanted) out.push('enchanted')
      if (p.defended) out.push('defended')
      if (p.magical) out.push('magical')
    } else if (c.weed !== null) {
      out.push('weed', c.weed.type, String(c.weed.health))
    }
    return out.join(' ')
  }

  /** Tells the watcher when a tile's shown state changed. */
  sync(i: number): void {
    const now = this.state(i)
    if (this.shown[i] === now) return
    this.shown[i] = now
    this.watcher.place?.(i)
  }
}

/** A pest whose meal ended. The mod also sends a burrowing one back under; the preview has none waiting there. */
function leftMeal(p: Pest): void {
  p.eating = null
  p.meal = 0
}

/** What the view shows of the mana: rounded down, but never for a hair under a whole number. */
export const shownMana = (mana: number) => Math.floor(mana + MANA_HAIR)
