// Trellis's own load checks in the browser, message for message, from
// suite/trellis/src/main/java/dev/acemagex/trellis/core/data/TrellisReaders.java: what the mod refuses, what it warns
// of, and the data its rules then run on (rules.ts). The numbers' limits are those of Trellis 0.5.1.
//
// Kept honest the same way as rules.ts: suite/trellis/src/test/resources/preview/readers.json holds what the mod said
// of a list of files, good and bad, and `node tools/test-editors.js` compares.
//
// These are the mod's words, for its log. What the author reads at a field is in problems.ts.
import { DEFAULT_SETTINGS, pairKey, TPS, type GardenData, type Pair, type PestType, type Settings, type Species, type TierDef, type WeedType } from './rules.ts'

export type Json = null | boolean | number | string | Json[] | { [key: string]: Json }
export type JsonObject = { [key: string]: Json }

/** The files of one load, by kind, each by its ID (`<namespace>:<path>`), in load order. */
export interface Files {
  species: Record<string, Json>
  pairs: Record<string, Json>
  pests: Record<string, Json>
  weeds: Record<string, Json>
  tiers: Record<string, Json>
  settings: Record<string, Json>
}
export interface Loaded {
  data: GardenData
  refused: string[]
  warnings: string[]
}

export const MOST = 1_000_000
export const TICK = 1 / TPS
export const ITEM_ID = /^[a-z0-9_.-]+:[a-z0-9_./-]+$/
const MOST_DEFENCE = 100
const MAX_ROUND = 11

const MECHANICS = ['obstacles', 'small_rocks', 'rings', 'medium_rocks', 'short_grass', 'trowel', 'spares', 'tall_grass', 'large_rocks']
const GRADES = ['easy', 'medium', 'hard']
const MOVEMENTS = ['walking', 'flying', 'burrowing']
const PATTERNS = ['plain', 'flee', 'swarm']

class Refused extends Error {}
const no = (why: string): never => {
  throw new Refused(why)
}
const why = (e: unknown) => (e instanceof Error ? e.message : String(e))
const sorted = <V>(m: Map<string, V>) => new Map([...m].sort(([a], [b]) => (a < b ? -1 : a > b ? 1 : 0)))

export function read(files: Files, isItem: (id: string) => boolean = () => true): Loaded {
  const refused: string[] = []
  const warnings: string[] = []
  let settings = DEFAULT_SETTINGS
  let settingsFrom: string | undefined
  for (const [id, e] of Object.entries(files.settings)) {
    try {
      settings = readSettings(e)
      if (settingsFrom !== undefined) warnings.push(`settings ${id} replaces ${settingsFrom} (the last loaded wins)`)
      settingsFrom = id
    } catch (ex) {
      refused.push(`settings ${id}: ${why(ex)}`)
    }
  }
  const each = <T>(what: string, of: Record<string, Json>, one: (id: string, e: Json) => T): Map<string, T> => {
    const out = new Map<string, T>()
    for (const [id, e] of Object.entries(of)) {
      try {
        out.set(id, one(id, e))
      } catch (ex) {
        refused.push(`${what} ${id}: ${why(ex)}`)
      }
    }
    return sorted(out)
  }
  const species = each('species', files.species, (id, e) => {
    const s = readSpecies(id, e)
    if (s.produce === '' || isItem(s.produce)) return s
    warnings.push(`species ${id}: its produce ${s.produce} is no item: its plants leave seeds alone`)
    return { ...s, produce: '' }
  })
  const weeds = each('weed', files.weeds, readWeed)
  const pests = each('pest', files.pests, readPest)
  const pairs = readPairs(files.pairs, species, refused, warnings)
  const tiers = new Map<number, TierDef>()
  for (const [id, e] of Object.entries(files.tiers)) {
    try {
      const t = readTier(e, weeds, pests)
      if (tiers.has(t.tier)) warnings.push(`tier ${id} replaces an earlier file for tier ${t.tier}`)
      tiers.set(t.tier, t)
    } catch (ex) {
      refused.push(`tier ${id}: ${why(ex)}`)
    }
  }
  const data: GardenData = { species, pairs, pests, weeds, tiers: new Map([...tiers].sort(([a], [b]) => a - b)), settings }
  const highest = Math.max(0, ...tiers.keys())
  for (let t = 1; t < highest; t++) if (!tiers.has(t)) warnings.push(`tier ${t} has no file: a plot of that tier cannot begin`)
  for (const t of data.tiers.values()) {
    const not = beginnable(t, data)
    if (not !== null) warnings.push(`tier ${t.tier}: ${not}`)
  }
  return { data, refused, warnings }
}

function readPairs(files: Record<string, Json>, species: ReadonlyMap<string, Species>, refused: string[], warnings: string[]): Pair[] {
  const pairs: Pair[] = []
  const keys = new Set<string>()
  for (const [id, e] of Object.entries(files)) {
    // a file's pairs join the table only once the whole file has read: a malformed entry anywhere refuses it whole
    const mine: Pair[] = []
    const myKeys = new Set<string>()
    const myWarnings: string[] = []
    const myRefusals: string[] = []
    try {
      const o = object(e)
      known(o, 'format', 'pairs')
      format(o)
      const list = array(o, 'pairs')
      if (list === null || list.length === 0) no('no pairs')
      list!.forEach((pe, k) => {
        const where = `pairs ${id}[${k}]`
        const po = object(pe)
        known(po, 'parents', 'child')
        const par = array(po, 'parents')
        if (par === null || par.length !== 2) return void myRefusals.push(`${where}: parents must be two species`)
        if (!primitive(par[0]) || !primitive(par[1])) no(`[${k}]: a parent is not an ID`)
        const a = String(par[0])
        const b = String(par[1])
        const c = string(po, 'child')
        if (a === b) return void myRefusals.push(`${where}: both parents are ${a}`)
        if (!species.has(a) || !species.has(b) || !species.has(c)) return void myRefusals.push(`${where}: a parent or the child is no species (${a}, ${b} -> ${c})`)
        const key = pairKey(a, b)
        if (keys.has(key) || myKeys.has(key)) return void myRefusals.push(`${where}: the pair ${a} x ${b} is listed twice`)
        myKeys.add(key)
        mine.push({ a, b, child: c })
        const higher = Math.max(species.get(a)!.tier, species.get(b)!.tier)
        const tier = species.get(c)!.tier
        if (tier < higher) myWarnings.push(`${where}: ${c} is tier ${tier}, below its higher parent's ${higher}`)
      })
      pairs.push(...mine)
      for (const k of myKeys) keys.add(k)
      refused.push(...myRefusals)
      warnings.push(...myWarnings)
    } catch (ex) {
      refused.push(`pairs ${id}: ${why(ex)}`)
    }
  }
  return pairs
}

/** Null when some four different species can begin a plot of this tier and reach its round; otherwise why not. */
function beginnable(t: TierDef, data: GardenData): string | null {
  const parents = new Set(data.pairs.flatMap((p) => [p.a, p.b]))
  const upTo = [...data.species.values()].filter((s) => s.tier <= t.tier).map((s) => s.id)
  const own = (id: string) => data.species.get(id)!.tier === t.tier
  // only a parent in some pair adds to a round; a set of four may hold species that add nothing: fill up with them
  const pool = upTo.filter((id) => parents.has(id) || own(id))
  for (const id of upTo) if (pool.length < 4 && !pool.includes(id)) pool.push(id)
  if (pool.length < 4) return 'fewer than four species of its tier or lower'
  pool.sort()
  if (!pool.some(own)) return 'no species of its own: no four seeds begin a plot of this tier'
  const n = pool.length
  for (let a = 0; a < n; a++)
    for (let b = a + 1; b < n; b++)
      for (let c = b + 1; c < n; c++)
        for (let d = c + 1; d < n; d++) {
          const four = [pool[a], pool[b], pool[c], pool[d]]
          if (four.some(own) && bestRound(four, data) >= t.rounds) return null
        }
  return `no four species of its tier or lower reach its ${t.rounds} round(s) through the pair table`
}

/** The highest round any species reaches from these at round 0 (BeginCheck.bestRound). */
export function bestRound(start: readonly string[], data: Pick<GardenData, 'pairs'>): number {
  const round = new Map(start.map((s) => [s, 0]))
  for (let changed = true; changed; ) {
    changed = false
    for (const p of data.pairs) {
      const a = round.get(p.a)
      const b = round.get(p.b)
      if (a === undefined || b === undefined) continue
      const r = Math.min(MAX_ROUND, Math.max(a, b) + 1)
      const had = round.get(p.child)
      if (had === undefined || had < r) {
        round.set(p.child, r)
        changed = true
      }
    }
  }
  return Math.max(0, ...round.values())
}

// ---- each kind --------------------------------------------------------------------------------------------------

function readSpecies(id: string, e: Json): Species {
  const o = object(e)
  known(o, 'format', 'tier', 'difficulty', 'plot', 'water', 'growth', 'hardiness', 'fertility', 'mana', 'wilt', 'model', 'produce')
  format(o)
  return {
    id,
    tier: intIn(o, 'tier', 1, 11),
    difficulty: intIn(o, 'difficulty', 1, 1_000),
    plot: intIn(o, 'plot', 1, 1_000),
    water: seconds(o, 'water'),
    growth: seconds(o, 'growth'),
    hardiness: positive(o, 'hardiness'),
    fertility: seconds(o, 'fertility'),
    mana: intIn(o, 'mana', 0, MOST),
    wilt: seconds(o, 'wilt'),
    model: 'model' in o ? string(o, 'model') : '',
    produce: 'produce' in o ? itemId(o, 'produce') : '',
  }
}

function readWeed(id: string, e: Json): WeedType {
  const o = object(e)
  known(o, 'format', 'grade', 'fertility', 'health', 'damage', 'model')
  format(o)
  return {
    id,
    grade: oneOf(GRADES, string(o, 'grade'), 'grade'),
    fertility: seconds(o, 'fertility'),
    health: intIn(o, 'health', 1, 4),
    damage: intIn(o, 'damage', 0, 20),
    model: 'model' in o ? string(o, 'model') : '',
  }
}

function readPest(id: string, e: Json): PestType {
  const o = object(e)
  known(o, 'format', 'grade', 'movement', 'speed', 'health', 'strength', 'pattern', 'group', 'model')
  format(o)
  const speed = positive(o, 'speed')
  if (speed > 10) no('speed above 10')
  return {
    id,
    grade: oneOf(GRADES, string(o, 'grade'), 'grade'),
    movement: oneOf(MOVEMENTS, string(o, 'movement'), 'movement'),
    speed,
    health: intIn(o, 'health', 1, 20),
    strength: positive(o, 'strength'),
    pattern: 'pattern' in o ? oneOf(PATTERNS, string(o, 'pattern'), 'pattern') : 'plain',
    group: 'group' in o ? intIn(o, 'group', 1, 8) : 1,
    model: 'model' in o ? string(o, 'model') : '',
  }
}

function readTier(e: Json, weeds: ReadonlyMap<string, WeedType>, pests: ReadonlyMap<string, PestType>): TierDef {
  const o = object(e)
  known(o, 'format', 'tier', 'introduces', 'timer', 'rounds', 'weeds', 'weed_interval', 'pests', 'pest_interval', 'pest_cap', 'defence_multiplier', 'defense_multiplier', 'board')
  format(o)
  if ('defence_multiplier' in o && 'defense_multiplier' in o) no('"defence_multiplier" and "defense_multiplier" are two spellings of one key: give one of them')
  const defence = 'defense_multiplier' in o ? 'defense_multiplier' : 'defence_multiplier'
  const introduces = (array(o, 'introduces') ?? []).map((m) => (primitive(m) ? oneOf(MECHANICS, String(m), 'mechanic') : no('introduces must list words')))
  const wmix = mix(o, 'weeds', weeds, 'weed')
  const pmix = mix(o, 'pests', pests, 'pest')
  if (wmix.size > 0 && !('weed_interval' in o)) no('weeds with no weed_interval')
  if (pmix.size > 0 && (!('pest_interval' in o) || !('pest_cap' in o))) no('pests with no pest_interval or pest_cap')
  // looked at with a mix or without one: a number written for a mix that was forgotten is not passed over
  const weedEvery = 'weed_interval' in o ? seconds(o, 'weed_interval') : 0
  const pestEvery = 'pest_interval' in o ? seconds(o, 'pest_interval') : 0
  const pestCap = 'pest_cap' in o ? intIn(o, 'pest_cap', 1, 64) : 0
  const mult = defence in o ? number(o, defence) : 3
  if (mult < 1) no(`${defence} below 1`)
  if (mult > MOST_DEFENCE) no(`${defence} above ${MOST_DEFENCE}`)
  const out: TierDef = {
    tier: intIn(o, 'tier', 1, 11),
    introduces,
    timer: seconds(o, 'timer'),
    rounds: intIn(o, 'rounds', 1, 11),
    weeds: wmix,
    weedInterval: wmix.size === 0 ? 0 : weedEvery,
    pests: pmix,
    pestInterval: pmix.size === 0 ? 0 : pestEvery,
    pestCap: pmix.size === 0 ? 0 : pestCap,
    defenceMultiplier: mult,
  }
  if ('board' in o) board(object(o.board))
  return out
}

function readSettings(e: Json): Settings {
  const o = object(e)
  known(o, 'format', 'start_mana', 'start_seeds', 'party', 'charges', 'refill', 'max_cap', 'water_boost', 'prices', 'harvest', 'eat_seconds', 'weed_tiles_cap', 'board')
  format(o)
  const d = DEFAULT_SETTINGS
  const caps: [number, number, number] = [...d.caps]
  if ('charges' in o) {
    const c = object(o.charges)
    known(c, 'mattock', 'watering_can', 'scythe')
    ;(['mattock', 'watering_can', 'scythe'] as const).forEach((name, i) => {
      if (!(name in c)) return
      const m = object(c[name])
      known(m, 'cap')
      caps[i] = intIn(m, 'cap', 1, 32)
    })
  }
  const maxCap = 'max_cap' in o ? intIn(o, 'max_cap', 1, 32) : d.maxCap
  for (const c of caps) if (c > maxCap) no('a starting cap above max_cap')
  let prices = d.prices
  if ('prices' in o) {
    const q = object(o.prices)
    known(q, 'summon', 'raise', 'spare', 'trowel', 'trowel_uses', 'brush_per_difficulty')
    prices = {
      summon: opt(q, 'summon', prices.summon, 0),
      raise: opt(q, 'raise', prices.raise, 0),
      spare: opt(q, 'spare', prices.spare, 0),
      trowel: opt(q, 'trowel', prices.trowel, 0),
      trowelUses: opt(q, 'trowel_uses', prices.trowelUses, 1),
      brushPerDifficulty: opt(q, 'brush_per_difficulty', prices.brushPerDifficulty, 0),
    }
  }
  let step = d.harvestStep
  let max = d.harvestMax
  if ('harvest' in o) {
    const h = object(o.harvest)
    known(h, 'step', 'max')
    if ('step' in h) step = nonNegative(h, 'step')
    if ('max' in h) max = nonNegative(h, 'max')
    if (max < 1) no('harvest.max below 1')
  }
  const out: Settings = {
    startMana: 'start_mana' in o ? intIn(o, 'start_mana', 0, MOST) : d.startMana,
    startSeeds: 'start_seeds' in o ? intIn(o, 'start_seeds', 1, 16) : d.startSeeds,
    party: 'party' in o ? intIn(o, 'party', 1, 16) : d.party,
    caps,
    refill: 'refill' in o ? seconds(o, 'refill') : d.refill,
    maxCap,
    waterBoost: 'water_boost' in o ? nonNegative(o, 'water_boost') : d.waterBoost,
    prices,
    harvestStep: step,
    harvestMax: max,
    eatSeconds: 'eat_seconds' in o ? seconds(o, 'eat_seconds') : d.eatSeconds,
    weedTilesCap: 'weed_tiles_cap' in o ? intIn(o, 'weed_tiles_cap', 1, MOST) : d.weedTilesCap,
  }
  if ('board' in o) board(object(o.board))
  return out
}

/** The board generator's shares: checked as the mod checks them, and not kept, since the preview generates no board. */
function board(o: JsonObject): void {
  const shares = ['small_rocks', 'medium_rocks', 'large_rocks', 'grass', 'tall_grass_part', 'obstacles', 'tilled']
  known(o, ...shares, 'rings_per', 'weeds_per_100', 'weeds_max')
  for (const key of shares.slice(0, 6)) share(o, key)
  opt(o, 'rings_per', 1, 1)
  if ('weeds_per_100' in o) nonNegative(o, 'weeds_per_100')
  opt(o, 'weeds_max', 0, 0)
  share(o, 'tilled')
}

// ---- small readers ------------------------------------------------------------------------------------------------

function mix(o: JsonObject, key: string, types: ReadonlyMap<string, unknown>, what: string): Map<string, number> {
  const out = new Map<string, number>()
  if (!(key in o)) return out
  for (const [type, w] of Object.entries(object(o[key]))) {
    if (!types.has(type)) no(`${key} names ${type}, which is no ${what} type`)
    if (typeof w !== 'number') no(`${key}: ${type} must be a number`)
    out.set(type, whole(w as number, `${key}: ${type}`, 1, MOST))
  }
  return sorted(out)
}

const primitive = (e: Json | undefined) => typeof e === 'string' || typeof e === 'number' || typeof e === 'boolean'

function object(e: Json | undefined): JsonObject {
  if (e === null || e === undefined || typeof e !== 'object' || Array.isArray(e)) return no('not an object')
  return e
}
function array(o: JsonObject, key: string): Json[] | null {
  if (!(key in o)) return null
  const v = o[key]
  return Array.isArray(v) ? v : no(`${key} must be a list`)
}
function known(o: JsonObject, ...keys: string[]): void {
  for (const k of Object.keys(o)) if (!keys.includes(k)) no(`unknown key "${k}"`)
}
function format(o: JsonObject): void {
  if (o.format !== 1) no('format must be 1')
}
function string(o: JsonObject, key: string): string {
  return primitive(o[key]) ? String(o[key]) : no(`missing ${key}`)
}
function itemId(o: JsonObject, key: string): string {
  const id = string(o, key)
  return ITEM_ID.test(id) ? id : no(`${key} must be an item's ID with its namespace, such as minecraft:wheat, and is "${id}"`)
}
function number(o: JsonObject, key: string): number {
  const v = o[key]
  return typeof v === 'number' ? v : no(`missing number ${key}`)
}
function positive(o: JsonObject, key: string): number {
  const v = number(o, key)
  return v > 0 ? atMost(v, key) : no(`${key} must be above 0`)
}
/** A time: the rules count it in ticks, so one shorter than a tick would be none at all. */
function seconds(o: JsonObject, key: string): number {
  const v = positive(o, key)
  return v < TICK ? no(`${key} must be at least ${TICK} (one tick)`) : v
}
function nonNegative(o: JsonObject, key: string): number {
  const v = number(o, key)
  return v >= 0 ? atMost(v, key) : no(`${key} must be 0 or more`)
}
const atMost = (v: number, key: string) => (v > MOST ? no(`${key} must be at most ${MOST}`) : v)
const intIn = (o: JsonObject, key: string, lo: number, hi: number) => whole(number(o, key), key, lo, hi)
function whole(v: number, what: string, lo: number, hi: number): number {
  if (!Number.isInteger(v)) no(`${what} must be a whole number`)
  if (v < lo || v > hi) no(`${what} must be ${lo} to ${hi}`)
  return v
}
const opt = (o: JsonObject, key: string, dflt: number, lo: number) => (key in o ? intIn(o, key, lo, MOST) : dflt)
function share(o: JsonObject, key: string): void {
  if (!(key in o)) return
  const v = number(o, key)
  if (v < 0 || v > 1) no(`${key} must be 0 to 1`)
}
function oneOf(all: readonly string[], key: string, what: string): string {
  return all.includes(key) ? key : no(`unknown ${what} "${key}"`)
}
