// The plot the author sets plants on, and what becomes of it: the garden's own rules (rules.ts) run over it from start to
// end, a second at a time, with someone tending it as far as the author says. The slider only picks one of the moments.
//
// The mod decides everything that happens to a plant. What is the preview's own, and no rule of Trellis: who waters when
// (`Tend`), and that no pest comes by itself, since its way there is the game's path finding.
import { bestRound } from './readers.ts'
import {
  brushPrice, childOf, drain, GardenSession, group, harvestable, harvestGain, leaves, neighbours, pairKey, pollTicks, ripe, secs, shownMana, stageOf, TPS, CAN, SCYTHE,
  type Board, type Cell, type GardenData, type Pest, type Plant, type TierDef,
} from './rules.ts'

/** What stands on a tile at the start. */
export interface Tile {
  /** `bred`: it grows from a seed bred in this garden, which counts one round up for each generation. */
  plant?: { id: string; bred: number }
  ring?: true
  weed?: string
  /** A pest reaches the plant and starts to eat at this second. */
  pest?: { type: string; at: number }
}
export interface Care {
  /** `thirsty`: only when it runs low. `always`: as often as the can allows, since water speeds growth. */
  water: 'never' | 'thirsty' | 'always'
  /** Crossbreeds two ripe neighbours that have a child, once each. */
  cross: boolean
  harvest: boolean
  weeds: boolean
}
export interface Plot {
  /** The tiles inside the edge. */
  width: number
  depth: number
  /** By `x,z`, from 0 at the back left. */
  tiles: Record<string, Tile>
  care: Care
  /** New weeds come, as many as the tier sends. */
  weedsCome: boolean
  /** Null: the highest tier among the plants brought, as in the game. */
  tier: number | null
  /** Null: what the settings give. */
  mana: number | null
  /** Null: the tier's own time. */
  minutes: number | null
  /** Where weeds come and spread is chance: another number, other luck. */
  luck: number
}
/** The least a side may have in the game (BeginCheck.MIN_INTERIOR), and the most that is easily seen here: the game goes to 24. */
export const LEAST = 4
export const MOST = 9
export const EMPTY_PLOT: Plot = {
  width: 5,
  depth: 4,
  tiles: {},
  care: { water: 'thirsty', cross: true, harvest: false, weeds: false },
  weedsCome: false,
  tier: null,
  mana: null,
  minutes: null,
  luck: 1,
}
export const tileKey = (x: number, z: number) => `${x},${z}`

/** Two plants that breed side by side, one beside its own kind, a weed: something to look at before the author sets their own. */
export function startPlot(data: GardenData): Plot {
  const tier = (id: string) => data.species.get(id)?.tier ?? 99
  const pair = [...data.pairs].sort((p, q) => Math.max(tier(p.a), tier(p.b)) - Math.max(tier(q.a), tier(q.b)))[0]
  const any = [...data.species.keys()]
  const [a, b] = pair ? [pair.a, pair.b] : [any[0], any[1] ?? any[0]]
  if (a === undefined) return EMPTY_PLOT
  const tiles: Plot['tiles'] = { '1,1': { plant: { id: a, bred: 0 } }, '2,1': { plant: { id: b, bred: 0 } }, '0,1': { plant: { id: a, bred: 0 } }, '1,2': { plant: { id: a, bred: 0 }, ring: true } }
  const weed = [...data.weeds.keys()][0]
  if (weed) tiles['3,1'] = { weed }
  const price = pair ? brushPrice(data, pair.child) : 0
  return { ...EMPTY_PLOT, tiles, mana: price > data.settings.startMana ? price : null }
}

// ---- a run -----------------------------------------------------------------------------------------------------------

/** One moment, whole: what the rules of a moment are asked of (`Board`), and the garden's purse. */
export interface Frame extends Board {
  mana: number
  can: number
  hand: { id: string; bred: number; count: number }[]
}
export type EventKind = 'ripe' | 'dry' | 'wilted' | 'eaten' | 'cross' | 'seed' | 'harvest' | 'weed' | 'cut' | 'pest' | 'won'
export interface Happening {
  second: number
  kind: EventKind
  /** The tile it is about, as an index of the board. */
  tile: number | null
  text: string
}
export interface Run {
  frames: Frame[]
  events: Happening[]
  tier: TierDef
  /** The highest round any plant of the plot can reach by breeding. */
  reach: number
  /** Seconds. */
  length: number
  won: string[] | null
  /** Plants of the plot the garden does not know (taken out, or with a mistake in their file). */
  unknown: string[]
}

export interface Words {
  plant(id: string): string
  weed(id: string): string
  pest(id: string): string
}

/** Two acts of the one who tends are this many ticks apart. */
const PACE = 5
/** Water comes when less than this share of it is left, or this many seconds. */
const LOW = 0.15
const LOW_SECONDS = 4

const NO_TIER: Omit<TierDef, 'tier'> = { introduces: [], timer: 600, rounds: 1, weeds: new Map(), weedInterval: 0, pests: new Map(), pestInterval: 0, pestCap: 0, defenceMultiplier: 3 }

/** The tier a plot is played at: the highest among the plants that were brought. */
export function tierOf(data: GardenData, plot: Plot): number {
  if (plot.tier !== null) return plot.tier
  const brought = Object.values(plot.tiles).flatMap((t) => (t.plant && t.plant.bred === 0 ? [data.species.get(t.plant.id)?.tier ?? 1] : []))
  return Math.max(1, ...brought)
}

export const boardIndex = (plot: Pick<Plot, 'width'>, x: number, z: number) => (z + 1) * (plot.width + 2) + x + 1

export function runPlot(data: GardenData, plot: Plot, words: Words): Run {
  const tier = data.tiers.get(tierOf(data, plot)) ?? { ...NO_TIER, tier: tierOf(data, plot) }
  const width = plot.width + 2
  const s = new GardenSession({ data, width, depth: plot.depth + 2, seed: BigInt(plot.luck), tier: { ...tier, pests: new Map(), weeds: plot.weedsCome ? tier.weeds : new Map() } })
  if (plot.mana !== null) s.mana = plot.mana
  const events: Happening[] = []
  const unknown = new Set<string>()
  const second = () => s.tick / TPS
  const say = (kind: EventKind, tile: number | null, text: string) => void events.push({ second: second(), kind, tile, text })
  const pests: { at: number; type: string; tile: number }[] = []

  for (const [key, tile] of Object.entries(plot.tiles)) {
    const [x, z] = key.split(',').map(Number)
    if (!(x >= 0 && x < plot.width && z >= 0 && z < plot.depth)) continue
    const i = boardIndex(plot, x, z)
    if (tile.ring) s.cells[i].ring = true
    if (tile.plant) {
      const { id, bred } = tile.plant
      if (!data.species.has(id)) unknown.add(id)
      else {
        s.give({ species: id, bred: bred > 0, round: bred }, 1)
        s.plant(i, id, bred > 0)
        if (tile.pest && data.pests.has(tile.pest.type)) pests.push({ at: Math.round(tile.pest.at * TPS), type: tile.pest.type, tile: i })
      }
    } else if (tile.weed && data.weeds.has(tile.weed)) s.newWeed(i, tile.weed)
  }

  const calledAt = (i: number) => {
    const p = s.cells[i].plant
    return p ? words.plant(p.species) : ''
  }
  const seen = s.cells.map((c) => ({ dry: false, ripe: false, weed: c.weed?.type ?? null }))
  s.watcher = {
    place(i) {
      const c = s.cells[i]
      const was = seen[i]
      const now = { dry: c.plant?.dry ?? false, ripe: c.plant !== null && stageOf(data, c.plant) === 3, weed: c.weed?.type ?? null }
      if (now.ripe && !was.ripe) say('ripe', i, `${calledAt(i)} is fully grown.`)
      if (now.dry && !was.dry) say('dry', i, `${calledAt(i)} runs dry and stops growing.`)
      if (now.weed !== null && was.weed === null) say('weed', i, `${words.weed(now.weed)} comes up.`)
      seen[i] = now
    },
    lost(i, species, why) {
      if (why === 'wilted') say('wilted', i, `${words.plant(species)} dies: it stood dry too long.`)
      if (why === 'eaten') say('eaten', i, `${words.plant(species)} is eaten up.`)
    },
    seed: (p) => say('seed', p.a, `The crossbreeding ends: one ${words.plant(p.child)} seed.`),
    won: (species) => say('won', null, `The garden is won: ${species.map(words.plant).join(', ')} grew to the end.`),
  }

  const bred = new Set<string>()
  const length = Math.max(1, Math.round(Math.min(plot.minutes === null ? tier.timer : plot.minutes * 60, 3600)))
  const frames: Frame[] = [frameOf(s)]
  while (!s.over && s.tick < length * TPS) {
    s.step()
    if (s.over) break
    for (const p of pests)
      if (p.at === s.tick && s.cells[p.tile].plant) {
        s.pestEats(p.type, p.tile)
        say('pest', p.tile, `${words.pest(p.type)} starts to eat ${calledAt(p.tile)}.`)
      }
    if (s.tick % PACE === 0) tend(s, plot.care, bred, words, say)
    if (s.tick % TPS === 0) frames.push(frameOf(s))
  }
  if (s.over) frames.push(frameOf(s))
  const brought = [...new Set(frames[0].cells.flatMap((c) => (c.plant && !c.plant.magical ? [c.plant.species] : [])))]
  return { frames, events, tier, reach: bestRound(brought, data), length: frames.length - 1, won: s.won, unknown: [...unknown] }
}

/** One thing at a time, the most urgent first. */
function tend(s: GardenSession, care: Care, bred: Set<string>, words: Words, say: (kind: EventKind, tile: number | null, text: string) => void): void {
  const plants = s.cells.flatMap((c, i) => (c.plant ? [{ i, p: c.plant }] : []))
  const full = (p: Plant) => secs(s.data.species.get(p.species)!.water)
  if (care.water !== 'never' && s.available(CAN) > 0) {
    const thirst = (i: number, p: Plant) => (p.dry ? -p.dryTicks : p.water / drain(s, i))
    const dry = plants.filter(({ i, p }) => p.dry || p.water <= Math.max(full(p) * LOW, LOW_SECONDS * TPS * drain(s, i))).sort((a, b) => thirst(a.i, a.p) - thirst(b.i, b.p))
    const growing = care.water === 'always' ? plants.filter(({ p }) => !p.magical && p.poll === null && p.prog < ripe(s.data, p.species)).sort((a, b) => a.p.prog - b.p.prog) : []
    // the last charge waits for a plant that needs it
    const at = dry[0] ?? (s.available(CAN) > 1 ? growing[0] : undefined)
    if (at && s.use('watering_can', at.i) === null) return
  }
  if (care.weeds && s.available(SCYTHE) > 0) {
    const at = s.cells.findIndex((c) => c.weed !== null)
    if (at >= 0) {
      const weed = words.weed(s.cells[at].weed!.type)
      if (s.use('scythe', at) === null) {
        if (s.cells[at].weed === null) say('cut', at, `${weed} is cut.`)
        return
      }
    }
  }
  /** Neighbours it could breed with and has not yet. */
  const partners = (i: number, p: Plant) =>
    care.cross ? neighbours(s, i).filter((n) => s.cells[n].plant && childOf(s.data, p.species, s.cells[n].plant!.species) !== undefined && !bred.has(pairKey(String(i), String(n)))) : []
  for (const { i, p } of plants) {
    if (!harvestable(s, i)) continue
    const n = partners(i, p).find((q) => harvestable(s, q))
    if (n === undefined) continue
    const [a, b] = [calledAt(s, i, words), calledAt(s, n, words)]
    const child = childOf(s.data, p.species, s.cells[n].plant!.species)!
    if (s.brush(i, n) !== null) continue
    bred.add(pairKey(String(i), String(n)))
    say('cross', i, `${a} and ${b} are crossbred for ${brushPrice(s.data, child)} mana: ${words.plant(child)} in ${pollTicks(s.data, s.cells[i].plant!.species, s.cells[n].plant!.species) / TPS} s.`)
    return
  }
  if (!care.harvest) return
  for (const { i, p } of plants) {
    if (!harvestable(s, i)) continue
    const patch = patchOf(s, i)
    // the whole patch first, since a bigger group is worth more
    if (patch.some((n) => !settled(s, n))) continue
    // a plant that will breed waits for its partner, once there is mana for it
    if (patch.some((n) => partners(n, s.cells[n].plant!).some((q) => !s.cells[q].plant!.dry && s.mana >= brushPrice(s.data, childOf(s.data, p.species, s.cells[q].plant!.species)!)))) continue
    const members = group(s, i)
    const before = s.mana
    if (s.use('fist', i) === null) say('harvest', i, `${members.length} ${words.plant(p.species)} harvested together: ${round(s.mana - before)} mana.`)
    return
  }
}

const calledAt = (b: Board, i: number, words: Words) => words.plant(b.cells[i].plant!.species)
const settled = (b: Board, i: number) => {
  const p = b.cells[i].plant!
  return p.dry || p.poll !== null || p.defended || harvestable(b, i)
}
/** To a hundredth: enough for a page, and no 0.30000000000000004. */
export const round = (v: number) => Math.round(v * 100) / 100

/** Every plant of one kind joined side by side, ripe or not. */
export function patchOf(b: Board, start: number): number[] {
  const species = b.cells[start].plant!.species
  const out = [start]
  for (const i of out) for (const n of neighbours(b, i)) if (!out.includes(n) && b.cells[n].plant?.species === species) out.push(n)
  return out
}

function frameOf(s: GardenSession): Frame {
  const cells: Cell[] = s.cells.map((c) => ({ edge: c.edge, ring: c.ring, weed: c.weed && { ...c.weed }, plant: c.plant && { ...c.plant, poll: c.plant.poll && { ...c.plant.poll } } }))
  const pests: Pest[] = s.pests.map((p) => ({ ...p }))
  return {
    data: s.data, width: s.width, depth: s.depth, tick: s.tick, cells, pests, mana: s.mana, can: s.available(CAN),
    hand: s.hand.filter((h) => h.seed.bred).map((h) => ({ id: h.seed.species, bred: h.seed.round, count: h.count })),
  }
}

// ---- a harvest at one moment -------------------------------------------------------------------------------------------

export interface Harvest {
  /** In the garden: each ripe group by itself, as one harvest takes it. */
  groups: { id: string; tiles: number[]; each: number; enchanted: number; gain: number }[]
  /** The mana of them all. */
  mana: number
  /** Plants that give nothing now, and why. */
  not: { tile: number; id: string; why: string }[]
  /** When the garden is over and its plants are broken by hand. */
  leaves: { id: string; plants: number; seeds: number; produce: string; items: number }[]
}

export function harvestAt(f: Frame): Harvest {
  const groups: Harvest['groups'] = []
  const not: Harvest['not'] = []
  const left = new Map<string, Harvest['leaves'][number]>()
  const taken = new Set<number>()
  f.cells.forEach((c, i) => {
    const p = c.plant
    if (!p) return
    const out = leaves(f.data, p)
    const sum = left.get(p.species) ?? { id: p.species, plants: 0, seeds: 0, produce: '', items: 0 }
    left.set(p.species, { ...sum, plants: sum.plants + 1, seeds: sum.seeds + out.seeds, produce: out.produce || sum.produce, items: sum.items + (out.produce ? 1 : 0) })
    if (!harvestable(f, i)) {
      not.push({ tile: i, id: p.species, why: p.poll ? 'it is crossbreeding' : p.dry ? 'it is dry' : p.defended ? 'it is defended until it is grown' : 'it is not fully grown' })
      return
    }
    if (taken.has(i)) return
    const tiles = group(f, i)
    for (const t of tiles) taken.add(t)
    groups.push({ id: p.species, tiles, each: f.data.species.get(p.species)!.mana, enchanted: tiles.filter((t) => f.cells[t].plant!.enchanted).length, gain: harvestGain(f, tiles) })
  })
  return { groups, mana: groups.reduce((sum, g) => sum + g.gain, 0), not, leaves: [...left.values()] }
}

export { shownMana }
