// A note from the Magic tab as a draft. The tab holds the author's own labels
// and texts, so a line is taken over only where it plainly is one of the file's
// fields: the label is the field's name (or a stat's) and the text reads as what
// the field holds. Everything else stays beside the draft, word for word.
import { isObject, setAt, toPointer, type Json, type JsonObject, type Path } from '../components/editor/pointer.ts'
import { shapeAt, startValue, validate, type Located, type Shape } from '../components/editor/schema.ts'
import type { MagicEntry, SectionKey } from '../shared/magic.ts'
import { full, kindWord, pieceDef, schemaOf, short, WORDS, type Kind, type World } from './data.ts'
import { fileKindOf, gameThingOf } from './rules.ts'

/** What a note of each kind can become; the first is the usual one. */
export const BECOMES: Record<SectionKey, readonly Kind[]> = {
  frames: ['frame'],
  woods: ['wood'],
  gems: ['gem', 'spell'],
  glyphs: ['glyph', 'pair'],
  enchantments: ['enchantment'],
  curios: ['curio_source', 'curio_result', 'named_effect'],
}

export interface NoteLine {
  label: string
  text: string
  /** Where it went, or why it stayed. */
  where: string
}
export interface FromNote {
  /** The note's id in the Magic tab: `gem-3`. */
  note: string
  taken: NoteLine[]
  left: NoteLine[]
}
export interface NoteDraft {
  kind: Kind
  id: string
  name: string
  value: JsonObject
  from: FromNote
}

/** "Ember's Heart" as the last part of an ID: `embers_heart`. */
export const slug = (name: string): string =>
  name
    .normalize('NFKD')
    .replace(/[\u0300-\u036f'’]/g, '')
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '_')
    .replace(/^_+|_+$/g, '')

/** The first free ID of a kind: `faetouched:ember`, then `faetouched:ember_2`. */
export function freeId(taken: (id: string) => boolean, kind: Kind, name: string, namespace = 'faetouched'): string {
  const base = `${namespace}:${slug(name) || `new_${kind}`}`
  if (!taken(base)) return base
  for (let n = 2; ; n++) if (!taken(`${base}_${n}`)) return `${base}_${n}`
}

/** `names`: the names of the files as the game shows them, by `<kind> <id>`. */
export function draftFromNote(world: World, names: ReadonlyMap<string, string>, entry: MagicEntry, kind: Kind, taken: (id: string) => boolean): NoteDraft {
  const at = schemaOf(world.schemas, kind)
  let value = emptyFile(world, kind)
  const from: FromNote = { note: entry.id, taken: [], left: [] }
  const shape = shapeAt(world.schemas, [at], value)
  const stats = Object.keys((pieceDef(world.schemas, 'stats')?.schema as { properties?: object })?.properties ?? {}).map(short)

  const filled = new Set<string>()
  for (const { label, text } of entry.fields) {
    const key = slug(label)
    const put = (path: Path, next: Json, where: string) => {
      // Two lines of one label: the first stands in the file, and the second is not to push it out unseen.
      if (filled.has(toPointer(path))) return stay('An earlier line is in this field already.')
      filled.add(toPointer(path))
      value = setAt(value, path, next, [...shape.fields.keys()]) as JsonObject
      from.taken.push({ label, text, where })
    }
    const stay = (where: string) => void from.left.push({ label, text, where })
    if (text.trim() === '') {
      if (label.trim() !== '') stay('Nothing is written there yet.')
      continue
    }
    const field = shape.fields.has(key) ? key : [...shape.fields.keys()].find((k) => k === `${key}s` || `${k}s` === key)
    if (field !== undefined && field !== 'format') {
      const read = readText(world, names, shape.fields.get(field)!, text.trim())
      if (read !== undefined) put([field], read, field)
      else stay(`Cantrip has a field “${field}”, and this text is not what it holds.`)
    } else if (stats.includes(key) && shape.fields.has('stats') && kind === 'spell') {
      const n = numberIn(text)
      if (n === undefined) stay(`Cantrip has the stat “${key}”, and this text is no plain number.`)
      else put(['stats', key], n, `stats / ${key}`)
    } else if (stats.includes(key) && shape.fields.has('bonuses')) {
      const bonus = /^([+-]?\d+(?:\.\d+)?)\s*(%?)$/.exec(text.trim())
      if (!bonus) stay(`Cantrip has the stat “${key}”, and this text is no plain number or percentage.`)
      else put(['bonuses', Array.isArray(value.bonuses) ? value.bonuses.length : 0], { scope: 'global', stat: key, [bonus[2] ? 'percent' : 'flat']: Number(bonus[1]) }, 'a bonus for every spell')
    } else stay(`A ${kindWord(kind)} file has no field for this.`)
  }
  return { kind, id: freeId(taken, kind, entry.name), name: entry.name.trim(), value, from }
}

/** A new file with nothing in it but what every such file has. */
export function emptyFile(world: World, kind: Kind): JsonObject {
  const at = schemaOf(world.schemas, kind)
  const start = startValue(world.schemas, [at]) as JsonObject
  // An empty text is no answer: the field says "needed" instead.
  return Object.fromEntries(Object.entries(start).filter(([, v]) => v !== '' && !(isObject(v) && Object.values(v).every((x) => x === '')) && !(Array.isArray(v) && v.every((x) => x === '' || (isObject(x) && Object.values(x).every((y) => y === ''))))))
}

const numberIn = (text: string): number | undefined => (/^[+-]?\d+(\.\d+)?$/.test(text.trim()) ? Number(text) : undefined)

/** The text as the value a field holds, or undefined where it is not one. */
function readText(world: World, names: ReadonlyMap<string, string>, at: readonly Located[], text: string): Json | undefined {
  const shape = shapeAt(world.schemas, at, undefined)
  const fits = (v: Json | undefined): Json | undefined => (v !== undefined && at.every((s) => validate(world.schemas, s, v, WORDS).length === 0) ? v : undefined)
  if (shape.types[0] === 'array' && shape.items) {
    const parts = text.split(/[,;\n]/).map((p) => p.trim()).filter((p) => p !== '')
    const game = shape.defs.includes('items') || shape.defs.includes('blocks')
    const read = parts.map((p) => (game ? gameId(world, p) : one(world, names, shapeAt(world.schemas, shape.items!, undefined), p)))
    return read.some((r) => r === undefined) ? undefined : fits(read as Json[])
  }
  return fits(one(world, names, shape, text))
}

function one(world: World, names: ReadonlyMap<string, string>, shape: Shape, text: string): Json | undefined {
  if (shape.choices) return shape.choices.find((c) => String(c).toLowerCase() === text.toLowerCase().replaceAll(' ', '_'))
  if (shape.types[0] === 'integer' || shape.types[0] === 'number') return numberIn(text)
  if (shape.types[0] === 'boolean') return { yes: true, true: true, no: false, false: false }[text.toLowerCase()]
  const kind = fileKindOf(shape.defs)
  if (kind) {
    const files = world.files.get(kind)
    if (files?.has(full(text))) return full(text)
    const named = [...(files?.keys() ?? [])].filter((id) => names.get(`${kind} ${id}`)?.toLowerCase() === text.toLowerCase() || id.split(':')[1] === slug(text))
    return named.length === 1 ? named[0] : undefined
  }
  if (gameThingOf(shape.defs)) return gameId(world, text)
  if (shape.types[0] === 'string') return text
  // "all", "none" or a number
  if (shape.forms) return numberIn(text) ?? text.toLowerCase()
  return undefined
}

/** `Amethyst Shard` as `minecraft:amethyst_shard`, if the game has it. */
function gameId(world: World, text: string): string | undefined {
  if (/^#?[a-z0-9_.-]+:[a-z0-9_./-]+$/.test(text)) return text
  const id = `minecraft:${slug(text)}`
  return world.has('item', id) || world.has('block', id) ? id : undefined
}
