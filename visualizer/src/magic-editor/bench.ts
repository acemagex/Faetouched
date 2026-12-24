// The outcome of a staff put together from chosen parts: what Cantrip's own
// pipeline makes of each face (suite/cantrip/.../engine/Pipeline.java), with the
// working of every number. Cantrip's EditorStavesTest resolves the same
// recorded staves and must come to the same spells.
import { isObject, type Json, type JsonObject } from '../components/editor/pointer.ts'
import { compareIds, full, pieceDef, type Kind, type World } from './data.ts'
import { keyOf, type Reading } from './rules.ts'
import { mergedCast } from './tree.ts'

/** What a staff carries, by the IDs of the files. */
export interface Staff {
  frame?: string
  wood?: string
  enchantment?: string
  /** Up to four; an empty one is `{}`. */
  faces: { spell?: string; glyph?: string }[]
}
export const FACES = 4
export const emptyStaff = (): Staff => ({ faces: Array.from({ length: FACES }, () => ({})) })

export type From = 'glyph' | 'frame' | 'wood'
export interface Part {
  from: From
  percent: number
  flat: number
  /** A Heddle rule stands in the file: its number is worked out in play. */
  rule: boolean
}
export interface StatLine {
  stat: string
  base: number
  /** Why the base is not the spell's own: Cantrip's default, or the glyph's flat number on a stat the spell lacks. */
  baseFrom: 'spell' | 'default' | 'glyph'
  parts: Part[]
  value: number
  /** The rule came out below the stat's floor. */
  floored: boolean
}
export type State = 'empty' | 'no_file' | 'repeated' | 'no_glyph' | 'designed' | 'sleeping'
export interface FaceOutcome {
  state: State
  spell?: string
  glyph?: string
  /** The pair that joins them. */
  pair?: string
  tags: string[]
  damageTypes: string[]
  stats: StatLine[]
  /** The spell's tree with the pair's changes in it, as Cantrip runs it. */
  cast?: Json
  triggers: Json[]
  held?: 'windup' | 'stream'
  recharge?: string
}
export interface Reach {
  from: 'frame' | 'wood'
  bonus: JsonObject
  /** Which faces it reaches (0 to 3). */
  faces: number[]
}
export interface Outcome {
  faces: FaceOutcome[]
  reach: Reach[]
  /** What the frame and the wood give the bearer: an element to a percentage. */
  resistances: { element: string; frame: number; wood: number }[]
  breakEffect?: Json
  breakCooldown?: number
}

// ---------- Exact numbers ----------
// Every input is rounded to 0.01 and the rule is worked in whole millionths, so
// no binary noise reaches a rounding (engine/StatResolver.java).

/** Hundredths, halves away from zero. */
export function hundredths(v: number): bigint {
  if (!Number.isFinite(v)) return 0n
  const [digits = '0', power = '0'] = String(Math.abs(v)).split('e')
  const [whole = '0', part = ''] = digits.split('.')
  const places = part.length - Number(power)
  const all = BigInt(whole + part)
  const n = places <= 2 ? all * 10n ** BigInt(2 - places) : half(all, 10n ** BigInt(places - 2))
  return v < 0 ? -n : n
}
/** a / b to the nearest whole, halves up; both positive. */
const half = (a: bigint, b: bigint): bigint => (2n * a + b) / (2n * b)
const MILLION = 1_000_000n

interface StatRule {
  whole: boolean
  floor: number | undefined
}
/** Cantrip's stats with their rounding and floor, from its schema. */
export function statRules(world: Pick<World, 'schemas'>): Map<string, StatRule> {
  const at = pieceDef(world.schemas, 'stats')
  const stats = isObject(at?.schema) && isObject(at.schema.properties) ? at.schema.properties : {}
  return new Map(Object.entries(stats).map(([id, s]) => [id, { whole: isObject(s) && s.type === 'integer', floor: isObject(s) && typeof s.minimum === 'number' ? s.minimum : undefined }]))
}

/** value = base × (100 + the percents) / 100 + the flats; a whole stat rounds up, another to 0.01; then the floor. */
export function resolveStat(rule: StatRule, base: number, parts: readonly Part[]): { value: number; floored: boolean } {
  const sum = (key: 'percent' | 'flat') => parts.reduce((n, p) => n + hundredths(p[key]), 0n)
  const raw = hundredths(base) * (10_000n + sum('percent')) + sum('flat') * 10_000n
  const size = raw < 0n ? -raw : raw
  const value = rule.whole ? Number(raw > 0n ? (raw + MILLION - 1n) / MILLION : raw / MILLION) : (Number(half(size, 10_000n)) / 100) * (raw < 0n ? -1 : 1)
  return rule.floor !== undefined && value < rule.floor ? { value: rule.floor, floored: true } : { value: value === 0 ? 0 : value, floored: false }
}

// ---------- The staff ----------

const texts = (v: Json | undefined): string[] => (Array.isArray(v) ? v.filter((x) => typeof x === 'string') : [])
const amount = (v: Json | undefined): { n: number; rule: boolean } => (typeof v === 'number' ? { n: v, rule: false } : { n: 0, rule: v !== undefined })
const partOf = (from: From, change: JsonObject): Part => {
  const percent = amount(change.percent)
  const flat = amount(change.flat)
  return { from, percent: percent.n, flat: flat.n, rule: percent.rule || flat.rule }
}

/** A stat left out of a spell that Cantrip gives it all the same (StatDef.DEFAULT_RECOVERY). */
const DEFAULTS: Record<string, number> = { 'cantrip:recovery': 10 }

/** What Cantrip makes of a staff. A file it refuses counts as no file. */
export function outcomeOf(world: World, reading: Reading, staff: Staff): Outcome {
  const read = (kind: Kind, id: string | undefined): JsonObject | undefined => {
    const file = id === undefined ? undefined : world.files.get(kind)?.get(id)
    return isObject(file) && reading.get(keyOf(kind, id!))?.problems.length === 0 ? file : undefined
  }
  const rules = statRules(world)
  const frame = read('frame', staff.frame)
  const wood = read('wood', staff.wood)
  const bonuses = [
    ...listed(frame?.bonuses).map((bonus) => ({ from: 'frame' as const, bonus })),
    ...listed(wood?.bonuses).map((bonus) => ({ from: 'wood' as const, bonus })),
  ]
  const pairs = [...(world.files.get('pair') ?? [])].toSorted(([a], [b]) => compareIds(a, b))

  const faces = Array.from({ length: FACES }, (_, i): FaceOutcome => {
    const { spell: spellId, glyph } = staff.faces[i] ?? {}
    const none = { ...(spellId && { spell: spellId }), ...(glyph && { glyph }), tags: [], damageTypes: [], stats: [], triggers: [] }
    if (!spellId) return { state: 'empty', ...none }
    if (staff.faces.findIndex((f) => f.spell === spellId) !== i) return { state: 'repeated', ...none }
    const spell = read('spell', spellId)
    if (!spell) return { state: 'no_file', ...none }
    const pairId = glyph === undefined ? undefined : pairs.find(([id, p]) => isObject(p) && p.spell === spellId && p.glyph === glyph && read('pair', id))?.[0]
    const pair = read('pair', pairId)

    const tags = [...new Set([...texts(spell.tags), ...texts(pair?.add_tags)])]
    const damageTypes = [...new Set([...texts(spell.damage_types), ...texts(pair?.add_damage_types)])]
    const lines = new Map<string, StatLine>()
    const line = (stat: string, base: number, baseFrom: StatLine['baseFrom']) => void lines.set(stat, { stat, base, baseFrom, parts: [], value: 0, floored: false })
    for (const [stat, base] of Object.entries(isObject(spell.stats) ? spell.stats : {})) line(full(stat), Number(base), 'spell')
    for (const [stat, base] of Object.entries(DEFAULTS)) if (!lines.has(stat)) line(stat, base, 'default')
    // Of `damage` and `cantrip:damage`, one stat, the last holds.
    for (const [stat, change] of new Map(Object.entries(isObject(pair?.stats) ? pair.stats : {}).map(([k, v]) => [full(k), v]))) {
      const part = partOf('glyph', isObject(change) ? change : {})
      const has = lines.get(stat)
      if (has) has.parts.push(part)
      else {
        // A flat number on a stat the spell lacks becomes its base.
        line(stat, part.flat, 'glyph')
        lines.get(stat)!.parts.push({ ...part, flat: 0 })
      }
    }
    for (const { from, bonus } of bonuses) if (applies(bonus, spellId, tags)) lines.get(full(String(bonus.stat)))?.parts.push(partOf(from, bonus))
    for (const l of lines.values()) Object.assign(l, resolveStat(rules.get(l.stat) ?? { whole: false, floor: undefined }, l.base, l.parts))
    const held = lines.has('cantrip:cast_time') ? (spell.channel === 'stream' ? 'stream' : 'windup') : undefined
    return {
      state: glyph === undefined ? 'no_glyph' : pair ? 'designed' : 'sleeping',
      spell: spellId,
      ...(glyph && { glyph }),
      ...(pairId && { pair: pairId }),
      tags,
      damageTypes,
      stats: [...lines.values()],
      cast: pair ? mergedCast(spell.cast!, pair) : spell.cast,
      triggers: Array.isArray(pair?.triggers) ? pair.triggers : [],
      ...(held && { held }),
      recharge: String(spell.recharge),
    }
  })

  const reach = bonuses.map(({ from, bonus }) => ({
    from,
    bonus,
    faces: faces.flatMap((f, i) => (f.spell && f.stats.length > 0 && applies(bonus, f.spell, f.tags) && f.stats.some((l) => l.stat === full(String(bonus.stat))) ? [i] : [])),
  }))
  const given = (part: JsonObject | undefined): JsonObject => (isObject(part?.resistances) ? part.resistances : {})
  const elements = [...new Set([...Object.keys(given(frame)), ...Object.keys(given(wood))])]
  const enchantment = read('enchantment', staff.enchantment)
  return {
    faces,
    reach,
    resistances: elements.map((element) => ({ element, frame: Number(given(frame)[element] ?? 0), wood: Number(given(wood)[element] ?? 0) })),
    ...(enchantment && { breakEffect: enchantment.break_effect, breakCooldown: Number(enchantment.cooldown ?? 0) }),
  }
}

const listed = (v: Json | undefined): JsonObject[] => (Array.isArray(v) ? v.filter(isObject) : [])
const applies = (b: JsonObject, spell: string, tags: readonly string[]): boolean => b.scope === 'global' || (b.scope === 'spell' ? b.spell === spell : tags.includes(String(b.tag)))
