// The garden an editor holds: every plant file, the pairs and the names, as one value, so undo is one history and a
// changed place is found by its path (`['species', 'dewcap', 'water']`). Nothing is written from here: `written` gives the
// files' new text, and the comparison and the server take it from there.
//
// Plain TypeScript with nothing from npm: garden.test.ts runs it as it is.
import { diffValues } from '../components/editor/diff.ts'
import { parseJsonText, toJsonText } from '../components/editor/json-text.ts'
import type { History } from '../components/editor/history.ts'
import { insertKey, isObject, sameJson, setAt, type Json, type JsonObject, type Path } from '../components/editor/pointer.ts'
import { nameKey, spelled } from './looks.ts'
import type { Files } from './readers.ts'

/** Files by their path from the repository's root. */
export type Texts = Record<string, string>

/** Where a garden's files are. */
export interface Place {
  /** The namespace of its IDs. */
  ns: string
  /** The folder that holds `species/`, `pairs/`, `weed/`, `pest/`, `tier/` and `settings/`. */
  data: string
  /** The language file with the plants' names, if there is one. */
  lang?: string
  /** The headless test's list of IDs that no registry holds: a new plant goes in it, or that test fails on it. */
  known?: string
}
export const PACK: Place = {
  ns: 'faetouched',
  data: 'minecraft/kubejs/data/faetouched/trellis/',
  lang: 'minecraft/kubejs/assets/faetouched/lang/en_us.json',
  known: 'tools/headless-test.d/trellis.json',
}

/** What the author changes. */
export type Garden = {
  /** Plant files by their name: `dewcap`. */
  species: JsonObject
  /** Pairs files by their name: `crossbreeds`. */
  pairs: JsonObject
  /** The names that have a language line, by plant. */
  names: JsonObject
}
/** What the garden needs besides, and the editor leaves alone: weeds, pests, tiers, settings, by ID. */
export type Rest = Pick<Files, 'weeds' | 'pests' | 'tiers' | 'settings'>

export interface Opened {
  garden: Garden
  rest: Rest
  /** Files that are no JSON: left out, and never written. */
  broken: { file: string; message: string }[]
}

export const SPECIES_KEYS = ['format', 'tier', 'difficulty', 'plot', 'water', 'growth', 'hardiness', 'fertility', 'mana', 'wilt', 'model', 'produce'] as const
const REST: Record<keyof Rest, string> = { weeds: 'weed', pests: 'pest', tiers: 'tier', settings: 'settings' }

export const idOf = (place: Place, name: string) => `${place.ns}:${name}`
/** The plant a full ID names here: `faetouched:dewcap` is `dewcap`; null for another namespace's. */
export const nameOf = (place: Place, id: string): string | null => (id.startsWith(`${place.ns}:`) ? id.slice(place.ns.length + 1) : null)
export const speciesFile = (place: Place, name: string) => `${place.data}species/${name}.json`
export const pairsFile = (place: Place, name: string) => `${place.data}pairs/${name}.json`

/** `['species/dewcap', …]` of a kind's folder, by name. */
function inFolder(place: Place, texts: Texts, kind: string): [name: string, file: string][] {
  const folder = `${place.data}${kind}/`
  return Object.keys(texts)
    .filter((f) => f.startsWith(folder) && f.endsWith('.json'))
    .map((f): [string, string] => [f.slice(folder.length, -5), f])
    .sort(([a], [b]) => (a < b ? -1 : 1))
}

export function openGarden(place: Place, texts: Texts): Opened {
  const broken: Opened['broken'] = []
  const parse = (file: string): Json | undefined => {
    try {
      return parseJsonText(texts[file])
    } catch (e) {
      broken.push({ file, message: e instanceof Error ? e.message : String(e) })
      return undefined
    }
  }
  const kind = (folder: string, key: (name: string) => string): Record<string, Json> => {
    const out: Record<string, Json> = {}
    for (const [name, file] of inFolder(place, texts, folder)) {
      const value = parse(file)
      if (value !== undefined) out[key(name)] = value
    }
    return out
  }
  const names: JsonObject = {}
  const lang = place.lang && texts[place.lang] !== undefined ? parse(place.lang) : undefined
  const species = kind('species', (n) => n)
  if (isObject(lang)) {
    for (const name of Object.keys(species)) {
      const line = lang[nameKey(idOf(place, name))]
      if (typeof line === 'string') names[name] = line
    }
  }
  const rest = Object.fromEntries(Object.entries(REST).map(([k, folder]) => [k, kind(folder, (n) => idOf(place, n))])) as unknown as Rest
  return { garden: { species, pairs: kind('pairs', (n) => n), names }, rest, broken }
}

/** The garden as the mod's own load would be given it (readers.ts). */
export function filesOf(place: Place, garden: Garden, rest: Rest): Files {
  const byId = (of: JsonObject) => Object.fromEntries(Object.entries(of).map(([n, v]) => [idOf(place, n), v]))
  return { species: byId(garden.species), pairs: byId(garden.pairs), ...rest }
}

/** What a plant is called in the game: its language line, else its ID spelled out. */
export function shownName(place: Place, garden: Pick<Garden, 'names'>, name: string): string {
  const line = garden.names[name]
  return typeof line === 'string' && line.trim() !== '' ? line.trim() : spelled(idOf(place, name))
}

// ---- pairs: every file's pairs in one list -------------------------------------------------------------------------

export interface PairAt {
  file: string
  index: number
  /** Full IDs as they stand in the file; '' where there is none. */
  parents: [string, string]
  child: string
}
const word = (v: Json | undefined) => (typeof v === 'string' ? v : '')

export function pairsOf(garden: Garden): PairAt[] {
  return Object.entries(garden.pairs).flatMap(([file, value]) => {
    const list = isObject(value) && Array.isArray(value.pairs) ? value.pairs : []
    return list.map((p, index): PairAt => {
      const o = isObject(p) ? p : {}
      const parents = Array.isArray(o.parents) ? o.parents : []
      return { file, index, parents: [word(parents[0]), word(parents[1])], child: word(o.child) }
    })
  })
}

/** A new pair, in the first pairs file (or a first one). */
export function addPair(garden: Garden, a: string, b: string, child: string): Garden {
  const file = Object.keys(garden.pairs)[0] ?? 'crossbreeds'
  const was = garden.pairs[file]
  const list = isObject(was) && Array.isArray(was.pairs) ? was.pairs : []
  const next: JsonObject = { ...(isObject(was) ? was : { format: 1 }), pairs: [...list, { parents: [a, b], child }] }
  return { ...garden, pairs: { ...garden.pairs, [file]: next } }
}

export function removePairs(garden: Garden, gone: (p: PairAt) => boolean): Garden {
  let pairs = garden.pairs
  for (const p of pairsOf(garden).toReversed()) if (gone(p)) pairs = setAt(pairs, [p.file, 'pairs', p.index], undefined) as JsonObject
  return { ...garden, pairs }
}

// ---- plants ----------------------------------------------------------------------------------------------------------

/** A file name from a name: "Dew Cap!" is `dew_cap`. */
export const fileNameFrom = (name: string) =>
  name
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '_')
    .replace(/^_+|_+$/g, '')
    .slice(0, 64)

/** Why a new plant cannot have this file name, or null. */
export function fileNameProblem(garden: Garden, name: string): string | null {
  if (name === '') return 'Needs a file name of small letters and digits.'
  if (!/^[a-z0-9_]{1,64}$/.test(name)) return 'Only small letters, digits and _, at most 64.'
  if (/^(con|prn|aux|nul|com\d|lpt\d)$/.test(name)) return 'Windows keeps this name for itself: no file can have it.'
  if (name in garden.species) return 'There is a plant with this file name already.'
  return null
}

/** A new plant with the traits of `like`, art of its own, and a name. */
export function addPlant(garden: Garden, file: string, name: string, like: JsonObject): Garden {
  const made: JsonObject = { ...like, model: file }
  const sorted = Object.fromEntries([...SPECIES_KEYS.filter((k) => k in made), ...Object.keys(made).filter((k) => !(SPECIES_KEYS as readonly string[]).includes(k))].map((k) => [k, made[k]]))
  return setName({ ...garden, species: { ...garden.species, [file]: sorted } }, file, name)
}

/** The name as it is typed, letter by letter; what its line in the file becomes is `written`'s. */
export function setName(garden: Garden, file: string, name: string): Garden {
  const { [file]: _, ...others } = garden.names
  return { ...garden, names: name === '' ? others : { ...others, [file]: name } }
}

/** Takes a plant out, with its name and every pair it is in. */
export function removePlant(place: Place, garden: Garden, file: string): Garden {
  const id = idOf(place, file)
  const { [file]: _s, ...species } = garden.species
  const { [file]: _n, ...names } = garden.names
  return { ...removePairs(garden, (p) => p.parents.includes(id) || p.child === id), species, names }
}

/** One field changed, as the form does it: `undefined` takes it out, a new one goes where the schema has it. */
export const edited = (garden: Garden, path: Path, next: Json | undefined): Garden => setAt(garden, path, next, SPECIES_KEYS) as Garden

// ---- what a save writes ----------------------------------------------------------------------------------------------

export interface FileChange {
  /** From the repository's root. */
  file: string
  /** `null`: the file is new. */
  before: string | null
  /** `null`: the file goes. */
  after: string | null
}

const KNOWN_AS = 'faetouched:ashblossom'

/** Every file that would change, with its text before and after; a file with nothing new in it keeps its text to the letter. */
export function written(place: Place, texts: Texts, garden: Garden): FileChange[] {
  const out: FileChange[] = []
  const was = openGarden(place, texts).garden
  const put = (file: string, after: Json | undefined) => {
    const before = texts[file] ?? null
    if (after === undefined) {
      if (before !== null) out.push({ file, before, after: null })
      return
    }
    if (before !== null && sameJson(parseJsonText(before), after)) return
    out.push({ file, before, after: toJsonText(after, before) })
  }
  for (const n of namesOfBoth(was.species, garden.species)) put(speciesFile(place, n), garden.species[n])
  for (const n of namesOfBoth(was.pairs, garden.pairs)) {
    const v = garden.pairs[n]
    // a pairs file with no pair left is one the mod refuses: it goes
    put(pairsFile(place, n), isObject(v) && Array.isArray(v.pairs) && v.pairs.length === 0 ? undefined : v)
  }
  if (place.lang) {
    const file = place.lang
    let lines = texts[file] === undefined ? {} : (parseJsonText(texts[file]) as JsonObject)
    const plants = namesOfBoth(was.names, garden.names).filter((n) => garden.names[n] !== was.names[n])
    for (const n of plants) {
      const key = nameKey(idOf(place, n))
      const typed = garden.names[n]
      const name = typeof typed === 'string' && n in garden.species ? typed.trim() : ''
      // a name that is only the ID spelled out needs no line: the game says it anyway
      if (name === '' || name === spelled(idOf(place, n))) lines = without(lines, key)
      else if (key in lines) lines = { ...lines, [key]: name }
      else lines = afterLast(lines, 'trellis.species.', key, name)
    }
    if (plants.length > 0) put(file, lines)
  }
  if (place.known && texts[place.known] !== undefined) {
    const list = parseJsonText(texts[place.known]) as JsonObject
    let ids = isObject(list.ignoreIds) ? list.ignoreIds : {}
    for (const n of namesOfBoth(was.species, garden.species)) {
      const id = idOf(place, n)
      if (n in garden.species && !(n in was.species) && !(id in ids)) ids = insertKey(ids, id, `a garden plant, as ${KNOWN_AS}`, [...Object.keys(ids), id].sort())
      // a weed or a pest of the same name still needs the line
      const other = [REST.weeds, REST.pests].some((kind) => texts[`${place.data}${kind}/${n}.json`] !== undefined)
      if (!(n in garden.species) && n in was.species && id !== KNOWN_AS && !other) ids = without(ids, id)
    }
    put(place.known, { ...list, ignoreIds: ids })
  }
  return out
}

const namesOfBoth = (a: JsonObject, b: JsonObject) => [...new Set([...Object.keys(a), ...Object.keys(b)])].sort()
const without = (o: JsonObject, key: string): JsonObject => setAt(o, [key], undefined) as JsonObject

/** A new line after the last one that starts so, else at the end. */
function afterLast(lines: JsonObject, start: string, key: string, value: string): JsonObject {
  const all = Object.entries(lines)
  const at = all.findLastIndex(([k]) => k.startsWith(start))
  return Object.fromEntries(all.toSpliced(at < 0 ? all.length : at + 1, 0, [key, value]))
}

/**
 * The author's changes put onto newer files, for when a file changed on disk while the editor was open: every plant,
 * name and pair they touched is theirs, the rest is the files'.
 */
export function rebased(was: Garden, mine: Garden, now: Garden): Garden {
  let out = now
  for (const kind of ['species', 'names'] as const)
    for (const c of diffValues(was[kind], mine[kind])) {
      // a change inside a plant that has since gone is lost with it
      if (c.path.length > 1 && !(c.path[0] in out[kind])) continue
      out = { ...out, [kind]: setAt(out[kind], c.path, c.after, SPECIES_KEYS) as JsonObject }
    }
  // and so is the name of one
  out = { ...out, names: Object.fromEntries(Object.entries(out.names).filter(([n]) => n in out.species)) }
  const key = (p: PairAt) => [[...p.parents].sort().join(' '), p.child].join(' ')
  const keys = (g: Garden) => new Set(pairsOf(g).map(key))
  const [before, after] = [keys(was), keys(mine)]
  out = removePairs(out, (p) => before.has(key(p)) && !after.has(key(p)))
  const there = keys(out)
  for (const p of pairsOf(mine)) if (!before.has(key(p)) && !there.has(key(p))) out = addPair(out, ...p.parents, p.child)
  return out
}

/**
 * The same for every step of the history. Undo then takes back the author's own changes and nothing else: a step that kept
 * the old files' state would put what is new in them back to what it was.
 */
export function rebasedHistory<W extends { garden: Garden }>(h: History<W>, was: Garden, now: Garden): History<W> {
  if (sameJson(was, now)) return h
  const onto = (w: W): W => ({ ...w, garden: rebased(was, w.garden, now) })
  const step = (s: { value: W; what: string }) => ({ ...s, value: onto(s.value) })
  return { ...h, past: h.past.map(step), now: onto(h.now), future: h.future.map(step), group: null }
}
