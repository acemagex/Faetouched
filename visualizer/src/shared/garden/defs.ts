// The garden's data and its reader, as Trellis has them: the twin of TrellisReaders.java, Defs.java and
// GardenData.java (suite/trellis/src/main/java/dev/acemagex/trellis/core/). It refuses and warns with the mod's own
// words, so what the editor shows is what the game's log would say. The recorded cases in
// suite/trellis/testing/twin-cases/ hold both to one answer (node tools/test-garden-twin.js; TwinCasesTest).
//
// No dependencies: Node runs this file as it is, in the checks and in the dev server.

export type Json = null | boolean | number | string | Json[] | { [key: string]: Json }
export type JsonObject = { [key: string]: Json }

export const TPS = 20
/** The most any number may be. */
export const MOST = 1_000_000
const TICK = 1 / TPS
const MOST_DEFENCE = 100
const ITEM_ID = /^[a-z0-9_.-]+:[a-z0-9_./-]+$/

export const CHARGED = ['mattock', 'watering_can', 'scythe'] as const
export type Charged = (typeof CHARGED)[number]
export const MECHANICS = ['obstacles', 'small_rocks', 'rings', 'medium_rocks', 'short_grass', 'trowel', 'spares', 'tall_grass', 'large_rocks'] as const
export type Mechanic = (typeof MECHANICS)[number]
export const GRADES = ['easy', 'medium', 'hard'] as const
export const MOVEMENTS = ['walking', 'flying', 'burrowing'] as const
export const PATTERNS = ['plain', 'flee', 'swarm'] as const

export type Species = {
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
export type WeedType = { id: string; grade: string; fertility: number; health: number; damage: number; model: string }
export type PestType = { id: string; grade: string; movement: string; speed: number; health: number; strength: number; pattern: string; group: number; model: string }
export type TierDef = {
  tier: number
  introduces: Mechanic[]
  timer: number
  rounds: number
  weeds: Map<string, number>
  weedInterval: number
  pests: Map<string, number>
  pestInterval: number
  pestCap: number
  defenceMultiplier: number
}
export type Settings = {
  startMana: number
  startSeeds: number
  party: number
  caps: [number, number, number]
  refill: number
  maxCap: number
  waterBoost: number
  prices: { summon: number; raise: number; spare: number; trowel: number; trowelUses: number; brushPerDifficulty: number }
  harvestStep: number
  harvestMax: number
  eatSeconds: number
  weedTilesCap: number
}
export type Pair = { a: string; b: string; child: string }
export type GardenData = {
  species: Map<string, Species>
  weeds: Map<string, WeedType>
  pests: Map<string, PestType>
  pairs: Pair[]
  tiers: Map<number, TierDef>
  settings: Settings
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

export const KINDS = ['species', 'pairs', 'pest', 'weed', 'tier', 'settings'] as const
export type Kind = (typeof KINDS)[number]
/** The files of one load by kind, each by its ID, in load order. */
export type GardenFiles = Record<Kind, Map<string, Json>>

export function emptyFiles(): GardenFiles {
  return { species: new Map(), pairs: new Map(), pest: new Map(), weed: new Map(), tier: new Map(), settings: new Map() }
}

/** What is wrong with a file: the field it stands in ("" for the file as a whole), and the mod's own words. */
export type Problem = { field: string; message: string }
/** The same, with the file. `refused`: the file (or the pair) is left out; else a warning, and it loads. */
export type Finding = Problem & { kind: Kind; id: string; refused: boolean }

export type Loaded = { data: GardenData; findings: Finding[]; refused: string[]; warnings: string[] }

/** As Java's String order, which the mod's sorted maps go by: by UTF-16 units, as JavaScript compares strings. */
export const byText = (a: string, b: string) => (a < b ? -1 : a > b ? 1 : 0)
export const sorted = (ids: Iterable<string>) => [...ids].sort(byText)

/** Java writes a double with a decimal point; the only one in the reader's messages. */
const ONE_TICK = String(TICK)

const isObject = (v: Json | undefined): v is JsonObject => typeof v === 'object' && v !== null && !Array.isArray(v)

/** One file being read: it goes on past a fault, so that the editor shows every one at its field; the mod tells the first. */
class Reading {
  readonly problems: Problem[] = []
  readonly o: JsonObject
  readonly at: string

  constructor(raw: Json | undefined, at = '', problems?: Problem[]) {
    if (problems) this.problems = problems
    this.at = at
    if (!isObject(raw)) {
      this.say('', 'not an object')
      this.o = {}
    } else {
      this.o = raw
    }
  }

  say(field: string, message: string) {
    this.problems.push({ field: [this.at, field].filter(Boolean).join('.'), message })
  }

  has(key: string) {
    return Object.hasOwn(this.o, key)
  }

  known(...keys: string[]) {
    for (const k of Object.keys(this.o)) if (!keys.includes(k)) this.say(k, `unknown key "${k}"`)
  }

  format() {
    if (this.o['format'] !== 1) this.say('format', 'format must be 1')
  }

  text(key: string): string {
    const v = this.o[key]
    if (v === undefined || v === null || typeof v === 'object') {
      this.say(key, `missing ${key}`)
      return ''
    }
    return String(v)
  }

  item(key: string): string {
    const id = this.text(key)
    if (id !== '' || this.has(key)) {
      if (!ITEM_ID.test(id)) this.say(key, `${key} must be an item's ID with its namespace, such as minecraft:wheat, and is "${id}"`)
    }
    return id
  }

  /** NaN when it is no number, which is told once. */
  number(key: string): number {
    const v = this.o[key]
    if (typeof v !== 'number') {
      this.say(key, `missing number ${key}`)
      return NaN
    }
    return v
  }

  positive(key: string): number {
    const v = this.number(key)
    if (Number.isNaN(v)) return v
    if (!(v > 0)) {
      this.say(key, `${key} must be above 0`)
      return NaN
    }
    return this.atMost(v, key)
  }

  seconds(key: string): number {
    const v = this.positive(key)
    if (v < TICK) this.say(key, `${key} must be at least ${ONE_TICK} (one tick)`)
    return v
  }

  nonNegative(key: string): number {
    const v = this.number(key)
    if (Number.isNaN(v)) return v
    if (!(v >= 0)) {
      this.say(key, `${key} must be 0 or more`)
      return NaN
    }
    return this.atMost(v, key)
  }

  private atMost(v: number, key: string): number {
    if (v > MOST) {
      this.say(key, `${key} must be at most ${MOST}`)
      return NaN
    }
    return v
  }

  intIn(key: string, lo: number, hi: number): number {
    const v = this.number(key)
    return Number.isNaN(v) ? v : this.whole(v, key, key, lo, hi)
  }

  whole(v: number, field: string, what: string, lo: number, hi: number): number {
    if (!Number.isInteger(v)) this.say(field, `${what} must be a whole number`)
    else if (v < lo || v > hi) this.say(field, `${what} must be ${lo} to ${hi}`)
    return v
  }

  opt(key: string, dflt: number, lo: number): number {
    return this.has(key) ? this.intIn(key, lo, MOST) : dflt
  }

  share(key: string) {
    if (!this.has(key)) return
    const v = this.number(key)
    if (v < 0 || v > 1) this.say(key, `${key} must be 0 to 1`)
  }

  oneOf<T extends string>(key: string, all: readonly T[], what = key): T {
    const before = this.problems.length
    const v = this.text(key)
    if (this.problems.length === before && !(all as readonly string[]).includes(v)) this.say(key, `unknown ${what} "${v}"`)
    return v as T
  }

  mix(key: string, known: ReadonlySet<string>, what: string): Map<string, number> {
    const out = new Map<string, number>()
    if (!this.has(key)) return out
    const weights = this.o[key]
    if (!isObject(weights)) {
      this.say(key, 'not an object')
      return out
    }
    for (const [type, w] of Object.entries(weights)) {
      const field = `${key}.${type}`
      if (!known.has(type)) this.say(field, `${key} names ${type}, which is no ${what} type`)
      else if (typeof w !== 'number') this.say(field, `${key}: ${type} must be a number`)
      else out.set(type, this.whole(w, field, `${key}: ${type}`, 1, MOST))
    }
    return new Map([...out].sort((a, b) => byText(a[0], b[0])))
  }

  board() {
    if (!this.has('board')) return
    const b = new Reading(this.o['board'], 'board', this.problems)
    b.known('small_rocks', 'medium_rocks', 'large_rocks', 'grass', 'tall_grass_part', 'obstacles', 'rings_per', 'weeds_per_100', 'weeds_max', 'tilled')
    for (const k of ['small_rocks', 'medium_rocks', 'large_rocks', 'grass', 'tall_grass_part', 'obstacles']) b.share(k)
    b.opt('rings_per', 0, 1)
    if (b.has('weeds_per_100')) b.nonNegative('weeds_per_100')
    b.opt('weeds_max', 0, 0)
    b.share('tilled')
  }
}

type Read<T> = { value: T; problems: Problem[] }

export function readSpecies(id: string, raw: Json): Read<Species> {
  const r = new Reading(raw)
  if (r.problems.length) return { value: {} as Species, problems: r.problems }
  r.known('format', 'tier', 'difficulty', 'plot', 'water', 'growth', 'hardiness', 'fertility', 'mana', 'wilt', 'model', 'produce')
  r.format()
  return {
    value: {
      id,
      tier: r.intIn('tier', 1, 11),
      difficulty: r.intIn('difficulty', 1, 1000),
      plot: r.intIn('plot', 1, 1000),
      water: r.seconds('water'),
      growth: r.seconds('growth'),
      hardiness: r.positive('hardiness'),
      fertility: r.seconds('fertility'),
      mana: r.intIn('mana', 0, MOST),
      wilt: r.seconds('wilt'),
      model: r.has('model') ? r.text('model') : '',
      produce: r.has('produce') ? r.item('produce') : '',
    },
    problems: r.problems,
  }
}

function readWeed(id: string, raw: Json): Read<WeedType> {
  const r = new Reading(raw)
  if (r.problems.length) return { value: {} as WeedType, problems: r.problems }
  r.known('format', 'grade', 'fertility', 'health', 'damage', 'model')
  r.format()
  return {
    value: {
      id,
      grade: r.oneOf('grade', GRADES),
      fertility: r.seconds('fertility'),
      health: r.intIn('health', 1, 4),
      damage: r.intIn('damage', 0, 20),
      model: r.has('model') ? r.text('model') : '',
    },
    problems: r.problems,
  }
}

function readPest(id: string, raw: Json): Read<PestType> {
  const r = new Reading(raw)
  if (r.problems.length) return { value: {} as PestType, problems: r.problems }
  r.known('format', 'grade', 'movement', 'speed', 'health', 'strength', 'pattern', 'group', 'model')
  r.format()
  const speed = r.positive('speed')
  if (speed > 10) r.say('speed', 'speed above 10')
  return {
    value: {
      id,
      grade: r.oneOf('grade', GRADES),
      movement: r.oneOf('movement', MOVEMENTS),
      speed,
      health: r.intIn('health', 1, 20),
      strength: r.positive('strength'),
      pattern: r.has('pattern') ? r.oneOf('pattern', PATTERNS) : 'plain',
      group: r.has('group') ? r.intIn('group', 1, 8) : 1,
      model: r.has('model') ? r.text('model') : '',
    },
    problems: r.problems,
  }
}

function readTier(raw: Json, weeds: ReadonlySet<string>, pests: ReadonlySet<string>): Read<TierDef> {
  const r = new Reading(raw)
  if (r.problems.length) return { value: {} as TierDef, problems: r.problems }
  r.known('format', 'tier', 'introduces', 'timer', 'rounds', 'weeds', 'weed_interval', 'pests', 'pest_interval', 'pest_cap', 'defence_multiplier', 'defense_multiplier', 'board')
  r.format()
  if (r.has('defence_multiplier') && r.has('defense_multiplier')) {
    r.say('defense_multiplier', '"defence_multiplier" and "defense_multiplier" are two spellings of one key: give one of them')
  }
  const defence = r.has('defense_multiplier') ? 'defense_multiplier' : 'defence_multiplier'
  const introduces: Mechanic[] = []
  if (r.has('introduces')) {
    const list = r.o['introduces']
    if (!Array.isArray(list)) r.say('introduces', 'introduces must be a list')
    else for (const m of list) {
      if (!(MECHANICS as readonly string[]).includes(String(m))) r.say('introduces', `unknown mechanic "${String(m)}"`)
      else if (!introduces.includes(m as Mechanic)) introduces.push(m as Mechanic)
    }
  }
  const wmix = r.mix('weeds', weeds, 'weed')
  const pmix = r.mix('pests', pests, 'pest')
  if (wmix.size && !r.has('weed_interval')) r.say('weed_interval', 'weeds with no weed_interval')
  if (pmix.size && (!r.has('pest_interval') || !r.has('pest_cap'))) r.say(r.has('pest_interval') ? 'pest_cap' : 'pest_interval', 'pests with no pest_interval or pest_cap')
  const mult = r.has(defence) ? r.number(defence) : 3
  if (mult < 1) r.say(defence, `${defence} below 1`)
  if (mult > MOST_DEFENCE) r.say(defence, `${defence} above ${MOST_DEFENCE}`)
  const value: TierDef = {
    tier: r.intIn('tier', 1, 11),
    introduces,
    timer: r.seconds('timer'),
    rounds: r.intIn('rounds', 1, 11),
    weeds: wmix,
    weedInterval: wmix.size && r.has('weed_interval') ? r.seconds('weed_interval') : 0,
    pests: pmix,
    pestInterval: pmix.size && r.has('pest_interval') ? r.seconds('pest_interval') : 0,
    pestCap: pmix.size && r.has('pest_cap') ? r.intIn('pest_cap', 1, 64) : 0,
    defenceMultiplier: mult,
  }
  r.board()
  return { value, problems: r.problems }
}

function readSettings(raw: Json): Read<Settings> {
  const r = new Reading(raw)
  if (r.problems.length) return { value: DEFAULT_SETTINGS, problems: r.problems }
  r.known('format', 'start_mana', 'start_seeds', 'party', 'charges', 'refill', 'max_cap', 'water_boost', 'prices', 'harvest', 'eat_seconds', 'weed_tiles_cap', 'board')
  r.format()
  const d = DEFAULT_SETTINGS
  const caps: [number, number, number] = [...d.caps]
  if (r.has('charges')) {
    const c = new Reading(r.o['charges'], 'charges', r.problems)
    c.known(...CHARGED)
    CHARGED.forEach((name, i) => {
      if (!c.has(name)) return
      const m = new Reading(c.o[name], `charges.${name}`, r.problems)
      m.known('cap')
      caps[i] = m.intIn('cap', 1, 32)
    })
  }
  const maxCap = r.has('max_cap') ? r.intIn('max_cap', 1, 32) : d.maxCap
  if (caps.some((c) => c > maxCap)) r.say('charges', 'a starting cap above max_cap')
  let prices = d.prices
  if (r.has('prices')) {
    const q = new Reading(r.o['prices'], 'prices', r.problems)
    q.known('summon', 'raise', 'spare', 'trowel', 'trowel_uses', 'brush_per_difficulty')
    prices = {
      summon: q.opt('summon', d.prices.summon, 0),
      raise: q.opt('raise', d.prices.raise, 0),
      spare: q.opt('spare', d.prices.spare, 0),
      trowel: q.opt('trowel', d.prices.trowel, 0),
      trowelUses: q.opt('trowel_uses', d.prices.trowelUses, 1),
      brushPerDifficulty: q.opt('brush_per_difficulty', d.prices.brushPerDifficulty, 0),
    }
  }
  let harvestStep = d.harvestStep
  let harvestMax = d.harvestMax
  if (r.has('harvest')) {
    const h = new Reading(r.o['harvest'], 'harvest', r.problems)
    h.known('step', 'max')
    if (h.has('step')) harvestStep = h.nonNegative('step')
    if (h.has('max')) harvestMax = h.nonNegative('max')
    if (harvestMax < 1) h.say('max', 'harvest.max below 1')
  }
  const value: Settings = {
    startMana: r.has('start_mana') ? r.intIn('start_mana', 0, MOST) : d.startMana,
    startSeeds: r.has('start_seeds') ? r.intIn('start_seeds', 1, 16) : d.startSeeds,
    party: r.has('party') ? r.intIn('party', 1, 16) : d.party,
    caps,
    refill: r.has('refill') ? r.seconds('refill') : d.refill,
    maxCap,
    waterBoost: r.has('water_boost') ? r.nonNegative('water_boost') : d.waterBoost,
    prices,
    harvestStep,
    harvestMax,
    eatSeconds: r.has('eat_seconds') ? r.seconds('eat_seconds') : d.eatSeconds,
    weedTilesCap: r.has('weed_tiles_cap') ? r.intIn('weed_tiles_cap', 1, MOST) : d.weedTilesCap,
  }
  r.board()
  return { value, problems: r.problems }
}

export const pairKey = (a: string, b: string) => (byText(a, b) <= 0 ? `${a}|${b}` : `${b}|${a}`)

/**
 * All of a load's files, read as the mod reads them. `isItem`: whether the game has an item of this ID; left out, every
 * item is taken to exist. `begin: false` leaves out the slow warning on tiers no four seeds can begin.
 */
export function readGarden(files: GardenFiles, options: { isItem?: (id: string) => boolean; begin?: boolean } = {}): Loaded {
  const isItem = options.isItem ?? (() => true)
  const findings: Finding[] = []
  const refused: string[] = []
  const warnings: string[] = []
  const refuse = (kind: Kind, id: string, problems: Problem[]) => {
    for (const p of problems) findings.push({ ...p, kind, id, refused: true })
    refused.push(`${kind} ${id}: ${problems[0]!.message}`)
  }
  const warn = (kind: Kind, id: string, field: string, message: string) => {
    findings.push({ kind, id, field, message, refused: false })
    warnings.push(message)
  }

  let settings = DEFAULT_SETTINGS
  let settingsFrom: string | undefined
  for (const [id, raw] of files.settings) {
    const r = readSettings(raw)
    if (r.problems.length) {
      refuse('settings', id, r.problems)
      continue
    }
    settings = r.value
    if (settingsFrom !== undefined) warn('settings', id, '', `settings ${id} replaces ${settingsFrom} (the last loaded wins)`)
    settingsFrom = id
  }

  const species = new Map<string, Species>()
  for (const [id, raw] of files.species) {
    const r = readSpecies(id, raw)
    if (r.problems.length) {
      refuse('species', id, r.problems)
      continue
    }
    const leaves = r.value.produce === '' || isItem(r.value.produce)
    if (!leaves) warn('species', id, 'produce', `species ${id}: its produce ${r.value.produce} is no item: its plants leave seeds alone`)
    species.set(id, leaves ? r.value : { ...r.value, produce: '' })
  }
  const weeds = new Map<string, WeedType>()
  for (const [id, raw] of files.weed) {
    const r = readWeed(id, raw)
    if (r.problems.length) refuse('weed', id, r.problems)
    else weeds.set(id, r.value)
  }
  const pests = new Map<string, PestType>()
  for (const [id, raw] of files.pest) {
    const r = readPest(id, raw)
    if (r.problems.length) refuse('pest', id, r.problems)
    else pests.set(id, r.value)
  }

  const pairs: Pair[] = []
  const keys = new Set<string>()
  for (const [id, raw] of files.pairs) readPairs(id, raw)

  function readPairs(id: string, raw: Json) {
    // as the mod: a file's pairs are kept aside, and join the table only once the whole file has read
    const r = new Reading(raw)
    if (!r.problems.length) {
      r.known('format', 'pairs')
      r.format()
      const list = r.o['pairs']
      if (r.has('pairs') && !Array.isArray(list)) r.say('pairs', 'pairs must be a list')
      else if (!Array.isArray(list) || !list.length) r.say('pairs', 'no pairs')
    }
    if (r.problems.length) return refuse('pairs', id, r.problems)
    const mine: Pair[] = []
    const myKeys = new Set<string>()
    const said: { field: string; message: string; refused: boolean }[] = []
    const list = r.o['pairs'] as Json[]
    for (let k = 0; k < list.length; k++) {
      const where = `pairs ${id}[${k}]`
      const field = `pairs.${k}`
      const p = new Reading(list[k], field)
      if (!p.problems.length) p.known('parents', 'child')
      if (p.problems.length) return refuse('pairs', id, p.problems)
      const par = p.o['parents']
      if (p.has('parents') && !Array.isArray(par)) return refuse('pairs', id, [{ field: `${field}.parents`, message: 'parents must be a list' }])
      if (!Array.isArray(par) || par.length !== 2) {
        said.push({ field: `${field}.parents`, message: `${where}: parents must be two species`, refused: true })
        continue
      }
      if (par.some((x) => x === null || typeof x === 'object')) return refuse('pairs', id, [{ field: `${field}.parents`, message: `[${k}]: a parent is not an ID` }])
      const a = String(par[0])
      const b = String(par[1])
      const c = p.text('child')
      if (p.problems.length) return refuse('pairs', id, p.problems)
      if (a === b) {
        said.push({ field: `${field}.parents`, message: `${where}: both parents are ${a}`, refused: true })
        continue
      }
      if (!species.has(a) || !species.has(b) || !species.has(c)) {
        const f = !species.has(a) || !species.has(b) ? 'parents' : 'child'
        said.push({ field: `${field}.${f}`, message: `${where}: a parent or the child is no species (${a}, ${b} -> ${c})`, refused: true })
        continue
      }
      const key = pairKey(a, b)
      if (keys.has(key) || myKeys.has(key)) {
        said.push({ field: `${field}.parents`, message: `${where}: the pair ${a} x ${b} is listed twice`, refused: true })
        continue
      }
      myKeys.add(key)
      mine.push({ a, b, child: c })
      const higher = Math.max(species.get(a)!.tier, species.get(b)!.tier)
      const tier = species.get(c)!.tier
      if (tier < higher) said.push({ field: `${field}.child`, message: `${where}: ${c} is tier ${tier}, below its higher parent's ${higher}`, refused: false })
    }
    pairs.push(...mine)
    for (const k of myKeys) keys.add(k)
    for (const s of said) {
      findings.push({ kind: 'pairs', id, ...s })
      ;(s.refused ? refused : warnings).push(s.message)
    }
  }

  const tiers = new Map<number, TierDef>()
  for (const [id, raw] of files.tier) {
    const r = readTier(raw, new Set(weeds.keys()), new Set(pests.keys()))
    if (r.problems.length) {
      refuse('tier', id, r.problems)
      continue
    }
    if (tiers.has(r.value.tier)) warn('tier', id, 'tier', `tier ${id} replaces an earlier file for tier ${r.value.tier}`)
    tiers.set(r.value.tier, r.value)
  }
  const data: GardenData = {
    species: new Map(sorted(species.keys()).map((id) => [id, species.get(id)!])),
    weeds: new Map(sorted(weeds.keys()).map((id) => [id, weeds.get(id)!])),
    pests: new Map(sorted(pests.keys()).map((id) => [id, pests.get(id)!])),
    pairs,
    tiers: new Map([...tiers].sort((a, b) => a[0] - b[0])),
    settings,
  }
  const numbers = [...data.tiers.keys()]
  const last = numbers.at(-1) ?? 0
  for (let t = 1; t < last; t++) if (!data.tiers.has(t)) warn('tier', '', '', `tier ${t} has no file: a plot of that tier cannot begin`)
  if (options.begin !== false) {
    for (const t of data.tiers.values()) {
      const why = beginnable(t, data)
      if (why !== null) warn('tier', '', '', `tier ${t.tier}: ${why}`)
    }
  }
  return { data, findings, refused, warnings }
}

/** What two species give together, in either order. */
export function childOf(data: GardenData, a: string, b: string): string | undefined {
  const key = pairKey(a, b)
  return data.pairs.find((p) => pairKey(p.a, p.b) === key)?.child
}

export const isCrossbreed = (data: GardenData, id: string) => data.pairs.some((p) => p.child === id)

/** Every mechanic introduced at this tier or below. */
export function mechanicsAt(data: GardenData, tier: number): Set<Mechanic> {
  const out = new Set<Mechanic>()
  for (const t of data.tiers.values()) if (t.tier <= tier) for (const m of t.introduces) out.add(m)
  return out
}

/** The highest round any species reaches from these at round 0 (BeginCheck.bestRound). */
export function bestRound(start: readonly string[], pairs: readonly Pair[]): number {
  const round = new Map(start.map((s) => [s, 0]))
  for (let changed = true; changed; ) {
    changed = false
    for (const p of pairs) {
      const a = round.get(p.a)
      const b = round.get(p.b)
      if (a === undefined || b === undefined) continue
      const r = Math.min(11, Math.max(a, b) + 1)
      const had = round.get(p.child)
      if (had === undefined || had < r) {
        round.set(p.child, r)
        changed = true
      }
    }
  }
  return Math.max(0, ...round.values())
}

/** Null when some four species can begin a plot of this tier and reach its round; else why not. */
function beginnable(t: TierDef, data: GardenData): string | null {
  const parents = new Set(data.pairs.flatMap((p) => [p.a, p.b]))
  const upTo = [...data.species.values()].filter((s) => s.tier <= t.tier).map((s) => s.id)
  const pool = upTo.filter((s) => parents.has(s) || data.species.get(s)!.tier === t.tier)
  for (const s of sorted(upTo)) if (pool.length < 4 && !pool.includes(s)) pool.push(s)
  if (pool.length < 4) return 'fewer than four species of its tier or lower'
  pool.sort(byText)
  const own = (s: string) => data.species.get(s)!.tier === t.tier
  if (!pool.some(own)) return 'no species of its own: no four seeds begin a plot of this tier'
  const n = pool.length
  for (let a = 0; a < n; a++)
    for (let b = a + 1; b < n; b++)
      for (let c = b + 1; c < n; c++)
        for (let d = c + 1; d < n; d++) {
          const four = [pool[a]!, pool[b]!, pool[c]!, pool[d]!]
          if (four.some(own) && bestRound(four, data.pairs) >= t.rounds) return null
        }
  return `no four species of its tier or lower reach its ${t.rounds} round(s) through the pair table`
}
